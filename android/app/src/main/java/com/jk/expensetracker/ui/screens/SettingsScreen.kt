package com.jk.expensetracker.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jk.expensetracker.data.Category
import com.jk.expensetracker.data.DefaultCategories
import com.jk.expensetracker.data.TxType
import com.jk.expensetracker.ui.AppViewModel
import com.jk.expensetracker.ui.components.BackTitle
import com.jk.expensetracker.ui.components.CategoryMark
import com.jk.expensetracker.ui.components.GlassButton
import com.jk.expensetracker.ui.components.GlassChip
import com.jk.expensetracker.ui.components.GlassDialog
import com.jk.expensetracker.ui.components.GlassField
import com.jk.expensetracker.ui.components.GlassSwitch
import com.jk.expensetracker.ui.components.Hint
import com.jk.expensetracker.ui.components.LinkRow
import com.jk.expensetracker.ui.components.Page
import com.jk.expensetracker.ui.components.PrimaryButton
import com.jk.expensetracker.ui.components.QuietButton
import com.jk.expensetracker.ui.components.Reply
import com.jk.expensetracker.ui.components.SectionCard
import com.jk.expensetracker.ui.components.XpIcons
import com.jk.expensetracker.ui.glass.LocalGlass
import com.jk.expensetracker.ui.theme.OrangeDeep
import com.jk.expensetracker.util.Dates
import com.jk.expensetracker.util.Money
import kotlinx.coroutines.launch

private const val TEXTS = "Transaction texts"
private const val CATEGORIES = "Categories"
private const val SYNC = "Sync"
private const val DATA = "Import and export"

private val side = Modifier.padding(horizontal = 22.dp, vertical = 8.dp)

/** A short list. Each row opens a page of its own. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: AppViewModel, onBack: () -> Unit, onSubscriptions: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cur by vm.currency.collectAsStateWithLifecycle()
    val smsAuto by vm.smsAuto.collectAsStateWithLifecycle()
    val cats by vm.categories.collectAsStateWithLifecycle()

    var open by rememberSaveable { mutableStateOf<String?>(null) } // which row is open
    var currencyMenu by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Category?>(null) }
    var adding by remember { mutableStateOf<String?>(null) } // kind of the category being added
    var smsMessage by remember { mutableStateOf<String?>(null) }
    var dataMessage by remember { mutableStateOf<String?>(null) }
    var importDays by remember { mutableStateOf(90) }
    val account by vm.syncAccount.collectAsStateWithLifecycle()
    val syncProblem by vm.syncProblem.collectAsStateWithLifecycle()
    var syncMessage by remember { mutableStateOf<String?>(null) }
    var signingIn by remember { mutableStateOf(false) }

    fun granted(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED
    val autoOn = smsAuto && granted(Manifest.permission.RECEIVE_SMS)

    val autoPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result[Manifest.permission.RECEIVE_SMS] == true || granted(Manifest.permission.RECEIVE_SMS)) {
            vm.setSmsAuto(true)
            smsMessage = "New transaction texts will show up to check."
        } else {
            vm.setSmsAuto(false)
            smsMessage = "Text permission was not given, so new texts can't be read."
        }
    }
    fun runImport() {
        smsMessage = "Reading texts…"
        scope.launch {
            val r = vm.importTexts(importDays)
            smsMessage = (
                if (r.added == 0) "Looked at ${r.scanned} texts. No new transactions found."
                else "Found ${r.added} new transactions in ${r.scanned} texts. Check them from Home."
                ) + when (r.subscriptions) {
                0 -> ""
                1 -> " Also found 1 airtime subscription."
                else -> " Also found ${r.subscriptions} airtime subscriptions."
            }
        }
    }
    val readPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) runImport() else smsMessage = "Text permission was not given, so past texts can't be read."
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch { vm.writeText(uri, vm.entriesCsv()); dataMessage = "All entries saved." }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val n = vm.importCsv(uri)
            dataMessage = if (n == 0) "No entries found in that file." else "Added $n entries."
        }
    }

    BackHandler(open != null) { open = null }

    key(open) {
        Page(tabBar = false) {
            BackTitle(open ?: "Settings", if (open == null) onBack else ({ open = null }))
            when (open) {
                null -> SectionCard(pad = 8.dp) {
                    LinkRow(TEXTS, if (autoOn) "On" else "Off") { open = TEXTS }
                    LinkRow("Airtime subscriptions", onClick = onSubscriptions)
                    LinkRow(CATEGORIES) { open = CATEGORIES }
                    Box {
                        LinkRow("Currency", Money.symbol(cur)) { currencyMenu = true }
                        DropdownMenu(currencyMenu, { currencyMenu = false }, shape = RoundedCornerShape(22.dp), containerColor = LocalGlass.current.dialog) {
                            Money.currencies.forEach { m ->
                                DropdownMenuItem(text = { Text("${m.symbol}  ${m.name}") }, onClick = { vm.setCurrency(m.code); currencyMenu = false })
                            }
                        }
                    }
                    LinkRow(SYNC, if (account != null) "On" else "Off") { open = SYNC }
                    LinkRow(DATA) { open = DATA }
                }

                TEXTS -> {
                    SectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Read new texts", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                            Switch(
                                checked = autoOn,
                                onCheckedChange = { on ->
                                    if (!on) { vm.setSmsAuto(false); smsMessage = null }
                                    else {
                                        val perms = buildList {
                                            add(Manifest.permission.RECEIVE_SMS)
                                            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                        autoPermission.launch(perms.toTypedArray())
                                    }
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = OrangeDeep, checkedThumbColor = Color.White),
                            )
                        }
                    }
                    SectionCard(title = "Find past ones") {
                        GlassSwitch(listOf(30 to "30 days", 90 to "90 days", 365 to "1 year"), importDays, { importDays = it })
                        Spacer(Modifier.height(10.dp))
                        PrimaryButton("Look in my texts", {
                            if (granted(Manifest.permission.READ_SMS)) runImport() else readPermission.launch(Manifest.permission.READ_SMS)
                        }, Modifier.fillMaxWidth())
                        smsMessage?.let { Reply(it) }
                    }
                    Hint("Only Mobile Money and bank texts are used, never ones from ordinary numbers. They stay on this phone.", side)
                }

                CATEGORIES -> listOf(TxType.EXPENSE to "Money out", TxType.INCOME to "Money in").forEach { (kind, title) ->
                    SectionCard(title = title) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            cats.filter { it.kind == kind }.forEach { c -> GlassChip(false, { editing = c }, c.name) { CategoryMark(c, 20) } }
                            GlassChip(false, { adding = kind }, "Add") {
                                Icon(XpIcons.Add, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                SYNC -> {
                    SectionCard {
                        when {
                            !vm.syncAvailable -> Text("Not set up in this version yet.")
                            account == null -> PrimaryButton(if (signingIn) "Signing in\u2026" else "Sign in with Google", {
                                signingIn = true
                                syncMessage = null
                                scope.launch {
                                    syncMessage = vm.signIn(context)
                                    signingIn = false
                                }
                            }, Modifier.fillMaxWidth(), enabled = !signingIn)
                            else -> {
                                Text(account?.email ?: account?.name ?: "Your Google account", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(12.dp))
                                GlassButton("Sign out", { vm.signOut(); syncMessage = "Signed out. Your entries stay on this phone." }, Modifier.fillMaxWidth())
                            }
                        }
                        (syncMessage ?: syncProblem)?.let { Reply(it) }
                    }
                    Hint("Keeps your entries safe and brings them to a new phone.", side)
                }

                DATA -> {
                    SectionCard {
                        GlassButton("Save as CSV", { exportLauncher.launch("expenses-${Dates.today()}.csv") }, Modifier.fillMaxWidth())
                        Spacer(Modifier.height(10.dp))
                        GlassButton("Import CSV", { importLauncher.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel")) }, Modifier.fillMaxWidth())
                        dataMessage?.let { Reply(it) }
                    }
                    Hint("You can import the CSV that the web version gives you.", side)
                }
            }
        }
    }

    editing?.let { c ->
        CategoryDialog(
            initial = c,
            onDismiss = { editing = null },
            onSave = { name, color -> vm.saveCategory(c.copy(name = name, color = color)); editing = null },
            onDelete = { vm.deleteCategory(c.id); editing = null },
        )
    }
    adding?.let { kind ->
        CategoryDialog(
            initial = null,
            onDismiss = { adding = null },
            onSave = { name, color -> vm.addCategory(name, kind, color); adding = null },
            onDelete = null,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryDialog(
    initial: Category?,
    onDismiss: () -> Unit,
    onSave: (String, Long) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var color by remember { mutableStateOf(initial?.color ?: DefaultCategories.PALETTE.first()) }
    var confirmDelete by remember { mutableStateOf(false) }

    GlassDialog(
        title = if (initial == null) "New category" else "Edit category",
        confirm = "Save",
        onConfirm = { onSave(name.trim(), color) },
        onDismiss = onDismiss,
        confirmEnabled = name.isNotBlank(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            GlassField(name, { name = it }, "Name")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DefaultCategories.PALETTE.forEach { p ->
                    Box(Modifier.size(44.dp).clip(CircleShape).clickable { color = p }, contentAlignment = Alignment.Center) {
                        Box(Modifier.size(36.dp).clip(CircleShape).background(Color(p)), contentAlignment = Alignment.Center) {
                            if (p == color) Box(Modifier.size(14.dp).clip(CircleShape).background(Color.White))
                        }
                    }
                }
            }
            if (onDelete != null) {
                if (!confirmDelete) {
                    QuietButton("Delete category", { confirmDelete = true }, color = MaterialTheme.colorScheme.error)
                } else {
                    Hint("Entries in this category will become uncategorised.")
                    QuietButton("Yes, delete it", onDelete, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
