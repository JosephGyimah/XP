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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.jk.expensetracker.ui.components.Dot
import com.jk.expensetracker.ui.components.ScreenTitle
import com.jk.expensetracker.ui.components.SectionCard
import com.jk.expensetracker.ui.components.catColor
import com.jk.expensetracker.util.Dates
import com.jk.expensetracker.util.Money
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(vm: AppViewModel, onSubscriptions: () -> Unit) {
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

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        ScreenTitle("Settings")

        SectionCard(title = "Transaction texts") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Read new texts automatically")
                    Text(
                        "Mobile Money and bank texts become entries for you to check and save.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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
                )
            }
            Spacer(Modifier.height(12.dp))
            Text("Import past texts", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(30, 90, 365).forEach { d ->
                    DayChip(d, importDays == d) { importDays = d }
                }
            }
            OutlinedButton(onClick = {
                if (granted(Manifest.permission.READ_SMS)) runImport() else readPermission.launch(Manifest.permission.READ_SMS)
            }) { Text("Find transactions in my texts") }
            Spacer(Modifier.height(6.dp))
            Text(
                "Texts from ordinary phone numbers are ignored, because fake \"I sent you money by mistake\" texts come from them. " +
                    "Everything stays on this phone.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            smsMessage?.let { Text(it, Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.secondary) }
            Spacer(Modifier.height(12.dp))
            Text("Airtime subscriptions", style = MaterialTheme.typography.titleSmall)
            Text(
                "Trivia, caller tunes and other services that take airtime. See them and cancel the ones you don't want.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = onSubscriptions) { Text("See my subscriptions") }
        }

        SectionCard(title = "Currency") {
            Box {
                OutlinedButton(onClick = { currencyMenu = true }) {
                    val c = Money.currencies.firstOrNull { it.code == cur }
                    Text(if (c != null) "${c.symbol} · ${c.name}" else cur)
                    Icon(Icons.Filled.ArrowDropDown, null)
                }
                DropdownMenu(expanded = currencyMenu, onDismissRequest = { currencyMenu = false }) {
                    Money.currencies.forEach { c ->
                        DropdownMenuItem(text = { Text("${c.symbol} · ${c.name}") }, onClick = { vm.setCurrency(c.code); currencyMenu = false })
                    }
                }
            }
        }

        listOf(TxType.EXPENSE to "Money out categories", TxType.INCOME to "Money in categories").forEach { (kind, title) ->
            SectionCard(title = title) {
                cats.filter { it.kind == kind }.forEach { c ->
                    Row(
                        Modifier.fillMaxWidth().clickable { editing = c }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Dot(catColor(c), 12); Spacer(Modifier.width(12.dp))
                        Text(c.name)
                    }
                }
                TextButton(onClick = { adding = kind }) {
                    Icon(Icons.Filled.Add, null); Text(" Add category")
                }
            }
        }

        SectionCard(title = "Sync across phones") {
            val muted = MaterialTheme.colorScheme.onSurfaceVariant
            when {
                !vm.syncAvailable -> Text(
                    "Not set up in this version yet. Once it is, you can sign in with Google here to back up your entries and get them on a new phone.",
                    style = MaterialTheme.typography.bodySmall, color = muted,
                )
                account == null -> {
                    Text(
                        "Sign in with Google to back up your entries and categories. Sign in with the same account on a new phone and everything comes back.",
                        style = MaterialTheme.typography.bodySmall, color = muted,
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(enabled = !signingIn, onClick = {
                        signingIn = true
                        syncMessage = null
                        scope.launch {
                            syncMessage = vm.signIn(context)
                            signingIn = false
                        }
                    }) { Text(if (signingIn) "Signing in…" else "Sign in with Google") }
                }
                else -> {
                    Text("Signed in as ${account?.email ?: account?.name ?: "your Google account"}")
                    Text(
                        "Your entries sync on their own, also after being offline. The app still works without internet.",
                        style = MaterialTheme.typography.bodySmall, color = muted,
                    )
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = { vm.signOut(); syncMessage = "Signed out. Your entries stay on this phone." }) { Text("Sign out") }
                }
            }
            (syncMessage ?: syncProblem)?.let { Text(it, Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.secondary) }
        }

        SectionCard(title = "Your data") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { exportLauncher.launch("expenses-${Dates.today()}.csv") }) { Text("Save all as CSV") }
                OutlinedButton(onClick = { importLauncher.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel")) }) { Text("Import CSV") }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Import takes the CSV from the web version (Settings, Copy all as CSV, saved to a file), so you can move your entries here.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            dataMessage?.let { Text(it, Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.secondary) }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayChip(days: Int, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(if (days == 365) "1 year" else "$days days") })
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New category" else "Edit category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DefaultCategories.PALETTE.forEach { p ->
                        Box(
                            Modifier.size(36.dp).clip(CircleShape).background(Color(p)).clickable { color = p },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (p == color) Box(Modifier.size(14.dp).clip(CircleShape).background(Color.White))
                        }
                    }
                }
                if (onDelete != null) {
                    if (!confirmDelete) {
                        TextButton(onClick = { confirmDelete = true }) { Text("Delete category", color = MaterialTheme.colorScheme.error) }
                    } else {
                        Text("Entries in this category will become uncategorised.", style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = onDelete) { Text("Yes, delete it", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { if (name.isNotBlank()) onSave(name.trim(), color) }, enabled = name.isNotBlank()) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
