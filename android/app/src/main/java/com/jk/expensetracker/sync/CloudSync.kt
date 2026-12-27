package com.jk.expensetracker.sync

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.jk.expensetracker.data.AppDatabase
import com.jk.expensetracker.data.Balance
import com.jk.expensetracker.data.Category
import com.jk.expensetracker.data.Prefs
import com.jk.expensetracker.data.Tx
import com.jk.expensetracker.data.TxStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Optional backup and sync through Firebase (Google sign-in + Firestore).
 *
 * Room stays the copy the app reads from, so everything works offline and without an account.
 * When signed in:
 *  - every local change is written to users/{uid}/... in Firestore (queued while offline),
 *  - changes from the account's other phones arrive through snapshot listeners and are written to Room,
 *  - the first time this phone signs in to an account, its existing entries are uploaded once.
 *
 * Only works when the build included google-services.json. Otherwise [available] is false and nothing here runs.
 */
class CloudSync(private val context: Context, private val db: AppDatabase, private val prefs: Prefs) {

    data class Account(val id: String, val email: String?, val name: String?)

    val available: Boolean = FirebaseApp.getApps(context).isNotEmpty()

    private val _account = MutableStateFlow<Account?>(null)
    val account: StateFlow<Account?> = _account.asStateFlow()

    /** Last sync problem to show in Settings, or null. */
    private val _problem = MutableStateFlow<String?>(null)
    val problem: StateFlow<String?> = _problem.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    /** Remote changes are applied one at a time, in the order they arrive. */
    private val inbox = Channel<suspend () -> Unit>(Channel.UNLIMITED)
    private val listeners = mutableListOf<ListenerRegistration>()
    @Volatile private var attachedId: String? = null

    private val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    private val fs: FirebaseFirestore get() = FirebaseFirestore.getInstance()

    init {
        if (available) {
            scope.launch { for (job in inbox) runCatching { job() }.onFailure { Log.w(TAG, "apply failed", it) } }
            auth.addAuthStateListener { onUser(it.currentUser) }
        }
    }

    // ---- sign in / out ----

    /** Shows Google's account picker. [activity] must be an Activity. Returns false if the user closed it. */
    suspend fun signIn(activity: Context): Boolean {
        check(available) { "Sync isn't set up in this build." }
        val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        check(resId != 0) { "Google sign-in isn't switched on in Firebase yet." }
        val option = GetSignInWithGoogleOption.Builder(context.getString(resId)).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val result = try {
            CredentialManager.create(activity).getCredential(activity, request)
        } catch (e: GetCredentialCancellationException) {
            return false
        }
        val cred = result.credential
        check(cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            "Google didn't return an account."
        }
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        return true
    }

    /** Stops syncing. Entries stay on this phone. */
    suspend fun signOut() {
        if (!available) return
        auth.signOut()
        runCatching { CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest()) }
    }

    private fun onUser(user: FirebaseUser?) {
        _account.value = user?.let { Account(it.uid, it.email, it.displayName) }
        if (user?.uid == attachedId) return
        detach()
        if (user != null) attach(user.uid)
    }

    // ---- local changes -> Firestore ----

    fun pushTx(tx: Tx) = write { txDoc(it, tx.uid).set(txToMap(tx)) }
    fun deleteTx(uid: String) = write { txDoc(it, uid).delete() }
    fun pushCategory(c: Category) = write { catDoc(it, c.id).set(catToMap(c)) }
    fun deleteCategory(id: String) = write { catDoc(it, id).delete() }
    fun pushCurrency(code: String) = write { settingsDoc(it).set(mapOf("currency" to code), SetOptions.merge()) }

    fun pushBalance(b: Balance) = write {
        val data = mapOf("balanceMinor" to b.minor, "balanceDay" to b.day, "balanceAt" to b.at, "balanceChanged" to b.changed)
        settingsDoc(it).set(data, SetOptions.merge())
    }

    /** Writes are queued by Firestore while offline and sent later, so they are not awaited. */
    private fun write(block: (String) -> Unit) {
        if (!available) return
        val id = attachedId ?: return
        runCatching { block(id) }.onFailure { Log.w(TAG, "write failed", it) }
    }

    // ---- attach / detach ----

    private fun attach(id: String) {
        attachedId = id
        scope.launch {
            if (!prefs.uploadedFor(id)) {
                runCatching { firstSync(id) }
                    .onSuccess { prefs.setUploadedFor(id); _problem.value = null }
                    .onFailure {
                        Log.w(TAG, "first sync failed", it)
                        _problem.value = "Couldn't reach your backup yet. I'll try again next time the app opens with internet."
                    }
            }
            if (attachedId == id) listen(id)
        }
    }

    private fun detach() {
        listeners.forEach { it.remove() }
        listeners.clear()
        attachedId = null
    }

    /**
     * First sign-in on this phone for this account.
     * Categories already in the account win (so a new phone doesn't overwrite your budgets with the defaults).
     * All entries on this phone are uploaded; entries from the account arrive through the listeners.
     */
    private suspend fun firstSync(id: String) {
        val user = fs.collection("users").document(id)

        val remoteCats = user.collection("categories").get(Source.SERVER).await().documents.mapNotNull { mapToCat(it) }
        val localCats = db.categories().all()
        val batch = Batcher()
        if (remoteCats.isEmpty()) {
            localCats.forEach { batch.set(catDoc(id, it.id), catToMap(it)) }
        } else {
            remoteCats.forEach { db.categories().upsert(it) }
            val remoteIds = remoteCats.map { it.id }.toSet()
            val used = db.txs().all().mapNotNull { it.categoryId }.toSet()
            localCats.filter { it.id !in remoteIds }.forEach {
                if (it.id in used) batch.set(catDoc(id, it.id), catToMap(it)) else db.categories().delete(it.id)
            }
        }

        val settings = settingsDoc(id).get(Source.SERVER).await()
        val remoteCurrency = settings.getString("currency")
        if (remoteCurrency != null) prefs.setCurrency(remoteCurrency)
        else batch.set(settingsDoc(id), mapOf("currency" to prefs.currency.value))

        db.txs().all().forEach { batch.set(txDoc(id, it.uid), txToMap(it)) }
        batch.commit()
    }

    private fun listen(id: String) {
        val user = fs.collection("users").document(id)
        listeners += user.collection("transactions").addSnapshotListener { snap, err ->
            if (err != null) { report(err); return@addSnapshotListener }
            snap?.documentChanges?.forEach { ch ->
                val doc = ch.document
                inbox.trySend {
                    if (ch.type == DocumentChange.Type.REMOVED) db.txs().deleteByUid(doc.id) else applyTx(doc)
                }
            }
        }
        listeners += user.collection("categories").addSnapshotListener { snap, err ->
            if (err != null) { report(err); return@addSnapshotListener }
            snap?.documentChanges?.forEach { ch ->
                val doc = ch.document
                inbox.trySend {
                    if (ch.type == DocumentChange.Type.REMOVED) {
                        db.txs().clearCategory(doc.id)
                        db.categories().delete(doc.id)
                    } else {
                        mapToCat(doc)?.let { db.categories().upsert(it) }
                    }
                }
            }
        }
        listeners += settingsDoc(id).addSnapshotListener { snap, err ->
            if (err != null) { report(err); return@addSnapshotListener }
            if (snap == null) return@addSnapshotListener
            val code = snap.getString("currency")
            if (code != null && code != prefs.currency.value) prefs.setCurrency(code)
            // Newest change wins. One made while signed out goes up now.
            val mine = prefs.balance.value
            val changed = snap.getLong("balanceChanged") ?: 0L
            if (changed > mine.changed) {
                prefs.setBalance(Balance(snap.getLong("balanceMinor"), snap.getString("balanceDay").orEmpty(), snap.getLong("balanceAt") ?: 0L, changed))
            } else if (changed < mine.changed && !snap.metadata.isFromCache) pushBalance(mine)
        }
    }

    private fun report(e: Exception) {
        Log.w(TAG, "listener failed", e)
        _problem.value = "Sync stopped: " + (e.message ?: "unknown error")
    }

    /** Newest change wins, by updatedAt. */
    private suspend fun applyTx(doc: DocumentSnapshot) {
        val remote = mapToTx(doc) ?: return
        val dao = db.txs()
        val local = dao.getByUid(remote.uid)
        if (local != null) {
            if (local.updatedAt >= remote.updatedAt) return
            dao.update(remote.copy(id = local.id))
            return
        }
        // Same text already read on this phone under another id: keep one copy.
        val sameText = remote.smsKey?.let { dao.getBySmsKey(it) }
        if (sameText != null) {
            deleteTx(sameText.uid)
            dao.update(remote.copy(id = sameText.id))
            return
        }
        dao.insertIgnore(remote.copy(id = 0))
    }

    // ---- mapping ----

    private fun txDoc(id: String, uid: String) = fs.collection("users").document(id).collection("transactions").document(uid)
    private fun catDoc(id: String, catId: String) = fs.collection("users").document(id).collection("categories").document(catId)
    private fun settingsDoc(id: String) = fs.collection("users").document(id).collection("meta").document("settings")

    private fun txToMap(t: Tx): Map<String, Any?> = mapOf(
        "type" to t.type,
        "amountMinor" to t.amountMinor,
        "categoryId" to t.categoryId,
        "date" to t.date,
        "note" to t.note,
        "status" to t.status,
        "source" to t.source,
        "counterparty" to t.counterparty,
        "reference" to t.reference,
        "smsSender" to t.smsSender,
        "smsKey" to t.smsKey,
        "smsBody" to t.smsBody,
        "createdAt" to t.createdAt,
        "updatedAt" to t.updatedAt,
    )

    private fun mapToTx(d: DocumentSnapshot): Tx? {
        val date = d.getString("date") ?: return null
        val amount = d.getLong("amountMinor") ?: return null
        return Tx(
            type = d.getString("type") ?: return null,
            amountMinor = amount,
            categoryId = d.getString("categoryId"),
            date = date,
            month = date.take(7),
            note = d.getString("note").orEmpty(),
            status = d.getString("status") ?: TxStatus.CONFIRMED,
            source = d.getString("source") ?: "manual",
            counterparty = d.getString("counterparty"),
            reference = d.getString("reference"),
            smsSender = d.getString("smsSender"),
            smsKey = d.getString("smsKey"),
            smsBody = d.getString("smsBody"),
            createdAt = d.getLong("createdAt") ?: 0L,
            updatedAt = d.getLong("updatedAt") ?: 0L,
            uid = d.id,
        )
    }

    private fun catToMap(c: Category): Map<String, Any?> = mapOf(
        "name" to c.name, "kind" to c.kind, "color" to c.color, "budgetMinor" to c.budgetMinor, "sort" to c.sort,
    )

    private fun mapToCat(d: DocumentSnapshot): Category? {
        val name = d.getString("name") ?: return null
        val kind = d.getString("kind") ?: return null
        return Category(
            id = d.id,
            name = name,
            kind = kind,
            color = d.getLong("color") ?: 0xFF5A6578,
            budgetMinor = d.getLong("budgetMinor") ?: 0L,
            sort = (d.getLong("sort") ?: 0L).toInt(),
        )
    }

    /** Firestore allows up to 500 writes in one batch. */
    private inner class Batcher {
        private var batch = fs.batch()
        private var count = 0
        fun set(ref: DocumentReference, data: Map<String, Any?>) {
            batch.set(ref, data)
            if (++count == 450) commit()
        }
        fun commit() {
            if (count > 0) batch.commit()
            batch = fs.batch()
            count = 0
        }
    }

    private companion object {
        const val TAG = "CloudSync"
    }
}
