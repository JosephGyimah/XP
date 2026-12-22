package com.jk.expensetracker.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.jk.expensetracker.ui.components.Page
import com.jk.expensetracker.ui.components.PrimaryButton
import com.jk.expensetracker.ui.components.QuietButton
import com.jk.expensetracker.ui.components.Reply
import com.jk.expensetracker.ui.components.SectionCard
import com.jk.expensetracker.ui.components.XpIcons
import com.jk.expensetracker.ui.theme.OrangeDeep
import com.jk.expensetracker.util.Dates
import com.jk.expensetracker.util.Money
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: AppViewModel, onBack: () -> Unit, onSubscriptions: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cur by vm.currency.collectAsStateWithLifecycle()
    val smsAuto by vm.smsAuto.collectAsStateWithLifecycle()
    val cats by vm.categories.collectAsStateWithLifecycle()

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
                else "Found ${r.added} new transactions in ${r.scanned} texts. Check them in Review."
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

    Page(tabBar = false) {
        BackTitle("Settings", onBack)

        SectionCard(title = "Transaction texts", icon = XpIcons.Message) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Read new texts automatically", style = MaterialTheme.typography.titleSmall)
                    Hint("Mobile Money and bank texts become entries for you to check and save.")
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = smsAuto && granted(Manifest.permission.RECEIVE_SMS),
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
            Spacer(Modifier.height(16.dp))
            Text("Import past texts", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            GlassSwitch(listOf(30 to "30 days", 90 to "90 days", 365 to "1 year"), importDays, { importDays = it })
            Spacer(Modifier.height(10.dp))
            GlassButton("Find transactions in my texts", {
                if (granted(Manifest.permission.READ_SMS)) runImport() else readPermission.launch(Manifest.permission.READ_SMS)
            }, Modifier.fillMaxWidth())
            smsMessage?.let { Reply(it) }
            Spacer(Modifier.height(8.dp))
            Hint(
                "Texts from ordinary phone numbers are ignored, because fake \"I sent you money by mistake\" texts come from them. " +
                    "Everything stays on this phone.",
            )
        }

        SectionCard(title = "Airtime subscriptions", icon = XpIcons.Repeat) {
            Hint("Trivia, caller tunes and other services that take airtime. See them and cancel the ones you don't want.")
            Spacer(Modifier.height(10.dp))
            GlassButton("See my subscriptions", onSubscriptions, Modifier.fillMaxWidth())
        }

        SectionCard(title = "Currency", icon = XpIcons.Coin) {
            Box {
                val c = Money.currencies.firstOrNull { it.code == cur }
                GlassButton(if (c != null) "${c.symbol} · ${c.name}" else cur, { currencyMenu = true }, Modifier.fillMaxWidth(), trailing = XpIcons.Down)
                DropdownMenu(expanded = currencyMenu, onDismissRequest = { currencyMenu = false }) {
                    Money.currencies.forEach { m ->
                        DropdownMenuItem(text = { Text("${m.symbol} · ${m.name}") }, onClick = { vm.setCurrency(m.code); currencyMenu = false })
                    }
                }
            }
        }

        SectionCard(title = "Categories", icon = XpIcons.Tag) {
            Hint("Tap one to rename it, change its colour or delete it.")
            listOf(TxType.EXPENSE to "Money out", TxType.INCOME to "Money in").forEach { (kind, title) ->
                Spacer(Modifier.height(14.dp))
                Text(title, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    cats.filter { it.kind == kind }.forEach { c ->
                        GlassChip(false, { editing = c }, c.name) { CategoryMark(c, 20) }
                    }
                    GlassChip(false, { adding = kind }, "Add category") {
                        Icon(XpIcons.Add, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        SectionCard(title = "Sync across phones", icon = XpIcons.Cloud) {
            when {
                !vm.syncAvailable -> Hint(
                    "Not set up in this version yet. Once it is, you can sign in with Google here to back up your entries and get them on a new phone.",
                )
                account == null -> {
                    Hint("Sign in with Google to back up your entries and categories. Sign in with the same account on a new phone and everything comes back.")
                    Spacer(Modifier.height(10.dp))
                    PrimaryButton(if (signingIn) "Signing in…" else "Sign in with Google", {
                        signingIn = true
                        syncMessage = null
                        scope.launch {
                            syncMessage = vm.signIn(context)
                            signingIn = false
                        }
                    }, Modifier.fillMaxWidth(), enabled = !signingIn)
                }
                else -> {
                    Text("Signed in as ${account?.email ?: account?.name ?: "your Google account"}", style = MaterialTheme.typography.titleSmall)
                    Hint("Your entries sync on their own, also after being offline. The app still works without internet.")
                    Spacer(Modifier.height(10.dp))
                    GlassButton("Sign out", { vm.signOut(); syncMessage = "Signed out. Your entries stay on this phone." })
                }
            }
            (syncMessage ?: syncProblem)?.let { Reply(it) }
        }

        SectionCard(title = "Your data", icon = XpIcons.File) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton("Save as CSV", { exportLauncher.launch("expenses-${Dates.today()}.csv") }, Modifier.weight(1f))
                GlassButton("Import CSV", { importLauncher.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel")) }, Modifier.weight(1f))
            }
            dataMessage?.let { Reply(it) }
            Spacer(Modifier.height(8.dp))
            Hint("Import takes the CSV from the web version (Settings, Copy all as CSV, saved to a file), so you can move your entries here.")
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
