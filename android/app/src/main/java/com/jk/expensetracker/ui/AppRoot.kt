package com.jk.expensetracker.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.jk.expensetracker.data.Tx
import com.jk.expensetracker.ui.screens.ActivityScreen
import com.jk.expensetracker.ui.screens.BudgetsScreen
import com.jk.expensetracker.ui.screens.EditEntryScreen
import com.jk.expensetracker.ui.screens.OverviewScreen
import com.jk.expensetracker.ui.screens.ReportsScreen
import com.jk.expensetracker.ui.screens.ReviewScreen
import com.jk.expensetracker.ui.screens.SettingsScreen
import com.jk.expensetracker.ui.screens.SubscriptionsScreen
import kotlinx.coroutines.launch

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("overview", "Overview", Icons.Filled.Home),
    Tab("activity", "Activity", Icons.AutoMirrored.Filled.List),
    Tab("reports", "Reports", Icons.Filled.DateRange),
    Tab("budgets", "Budgets", Icons.Filled.Star),
    Tab("settings", "Settings", Icons.Filled.Settings),
)

private fun NavHostController.openTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
fun AppRoot(openTarget: String?, onOpened: () -> Unit, vm: AppViewModel = viewModel()) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route

    LaunchedEffect(openTarget) {
        val target = openTarget
        if (target != null && (target == MainActivity.OPEN_REVIEW || target == MainActivity.OPEN_SUBSCRIPTIONS)) {
            nav.navigate(target) { launchSingleTop = true }
            onOpened()
        }
    }

    val onDeleted: (Tx) -> Unit = { tx ->
        scope.launch {
            val r = snackbar.showSnackbar("Entry deleted", actionLabel = "Undo", duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) vm.restoreTx(tx)
        }
    }
    val openTx: (Long) -> Unit = { id -> nav.navigate("edit?id=$id") }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (tabs.any { it.route == route }) {
                NavigationBar {
                    tabs.forEach { t ->
                        NavigationBarItem(
                            selected = route == t.route,
                            onClick = { nav.openTab(t.route) },
                            icon = { Icon(t.icon, null) },
                            label = { Text(t.label) },
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (route == "overview" || route == "activity") {
                FloatingActionButton(
                    onClick = { nav.navigate("edit") },
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                ) { Icon(Icons.Filled.Add, "Add entry") }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = "overview", modifier = Modifier.padding(padding)) {
            composable("overview") {
                OverviewScreen(
                    vm,
                    onReview = { nav.navigate("review") },
                    onOpenTx = openTx,
                    onSeeAll = { nav.openTab("activity") },
                    onSubscriptions = { nav.navigate("subscriptions") },
                )
            }
            composable("activity") { ActivityScreen(vm, onOpenTx = openTx) }
            composable("reports") { ReportsScreen(vm) }
            composable("budgets") { BudgetsScreen(vm) }
            composable("settings") { SettingsScreen(vm, onSubscriptions = { nav.navigate("subscriptions") }) }
            composable("subscriptions") { SubscriptionsScreen(vm, onBack = { nav.popBackStack() }) }
            composable("review") { ReviewScreen(vm, onBack = { nav.popBackStack() }) }
            composable(
                "edit?id={id}",
                arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = 0L }),
            ) { entry ->
                EditEntryScreen(
                    vm,
                    id = entry.arguments?.getLong("id") ?: 0L,
                    onDone = { nav.popBackStack() },
                    onDeleted = onDeleted,
                )
            }
        }
    }
}
