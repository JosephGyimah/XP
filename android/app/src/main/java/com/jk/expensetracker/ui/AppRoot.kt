package com.jk.expensetracker.ui

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.jk.expensetracker.ui.components.AddButton
import com.jk.expensetracker.ui.components.GlassTabBar
import com.jk.expensetracker.ui.components.TabBarSpace
import com.jk.expensetracker.ui.components.TabItem
import com.jk.expensetracker.ui.components.XpIcons
import com.jk.expensetracker.ui.glass.LocalGlass
import com.jk.expensetracker.ui.glass.Wallpaper
import com.jk.expensetracker.ui.glass.glassSource
import com.jk.expensetracker.ui.glass.rememberGlassBackdrop
import com.jk.expensetracker.ui.screens.ActivityScreen
import com.jk.expensetracker.ui.screens.BalanceScreen
import com.jk.expensetracker.ui.screens.BudgetsScreen
import com.jk.expensetracker.ui.screens.CategoryBudgetScreen
import com.jk.expensetracker.ui.screens.EditEntryScreen
import com.jk.expensetracker.ui.screens.HomeScreen
import com.jk.expensetracker.ui.screens.ReportsScreen
import com.jk.expensetracker.ui.screens.ReviewScreen
import com.jk.expensetracker.ui.screens.SettingsScreen
import com.jk.expensetracker.ui.screens.SubscriptionsScreen
import kotlinx.coroutines.launch

private val tabs = listOf(
    TabItem("home", "Home", XpIcons.Home),
    TabItem("activity", "Activity", XpIcons.Activity),
    TabItem("budgets", "Budgets", XpIcons.Budgets),
    TabItem("reports", "Reports", XpIcons.Reports),
)

private fun NavHostController.openTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

/**
 * Layers, back to front: wallpaper, the page, then the floating glass controls.
 * The first two are the glass source, so the controls can show them bent and blurred.
 */
@Composable
fun AppRoot(openTarget: String?, onOpened: () -> Unit, vm: AppViewModel = viewModel()) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val tab = tabs.indexOfFirst { it.route == route }
    val page = rememberGlassBackdrop()

    LaunchedEffect(openTarget) {
        val target = openTarget
        if (target != null && (target == MainActivity.OPEN_REVIEW || target == MainActivity.OPEN_SUBSCRIPTIONS)) {
            nav.navigate(target) { launchSingleTop = true }
            onOpened()
        }
    }

    // The newest message replaces the one showing.
    LaunchedEffect(Unit) {
        vm.notes.collect { n ->
            snackbar.currentSnackbarData?.dismiss()
            launch {
                val r = if (n.undo == null) snackbar.showSnackbar(n.text, duration = SnackbarDuration.Short)
                else snackbar.showSnackbar(n.text, actionLabel = "Undo", duration = SnackbarDuration.Long)
                if (r == SnackbarResult.ActionPerformed) n.undo?.invoke()
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().glassSource(page)) {
            Wallpaper()
            Pages(nav, vm)
        }

        // Keeps the clock and battery readable while the page scrolls under them.
        val base = LocalGlass.current.base
        Box(
            Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars)
                .background(Brush.verticalGradient(0f to base.copy(alpha = 0.95f), 0.6f to base.copy(alpha = 0.8f), 1f to base.copy(alpha = 0f))),
        )

        AnimatedVisibility(
            visible = tab >= 0,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(spring(0.8f, 380f)) { it } + fadeIn(),
            exit = slideOutVertically(tween(180)) { it } + fadeOut(tween(140)),
        ) {
            Row(
                Modifier.navigationBarsPadding().widthIn(max = 520.dp).padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassTabBar(tabs, tab, onSelect = { nav.openTab(it.route) }, backdrop = page, modifier = Modifier.weight(1f))
                AddButton(page, onClick = { nav.navigate("edit") })
            }
        }

        SnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(bottom = if (tab >= 0) TabBarSpace - 16.dp else 8.dp),
        ) { Snackbar(it, shape = RoundedCornerShape(24.dp), containerColor = Color(0xF0202226), contentColor = Color.White, actionColor = Color(0xFFFF8A55)) }
    }
}

@Composable
private fun Pages(nav: NavHostController, vm: AppViewModel) {
    val openSubscriptions = { nav.navigate("subscriptions") { launchSingleTop = true } }
    val back: () -> Unit = { nav.popBackStack() }

    NavHost(
        nav,
        startDestination = "home",
        modifier = Modifier.fillMaxSize(),
        enterTransition = { fadeIn(tween(200)) + slideInVertically(spring(0.9f, 420f)) { it / 24 } },
        exitTransition = { fadeOut(tween(110)) },
        popEnterTransition = { fadeIn(tween(200)) },
        popExitTransition = { fadeOut(tween(130)) + slideOutVertically(tween(160)) { it / 20 } },
    ) {
        composable("home") {
            HomeScreen(
                vm,
                onReview = { nav.navigate("review") { launchSingleTop = true } },
                onSubscriptions = openSubscriptions,
                onBudgets = { nav.openTab("budgets") },
                onSettings = { nav.navigate("settings") { launchSingleTop = true } },
            )
        }
        composable("activity") { ActivityScreen(vm, onOpenTx = { id -> nav.navigate("edit?id=$id") }) }
        composable("reports") { ReportsScreen(vm, onBalance = { nav.navigate("balance") { launchSingleTop = true } }) }
        composable("balance") { BalanceScreen(vm, onBack = back) }
        composable("budgets") { BudgetsScreen(vm, onOpen = { c -> nav.navigate("budget/" + Uri.encode(c.id)) { launchSingleTop = true } }) }
        composable("budget/{category}") { entry ->
            CategoryBudgetScreen(vm, entry.arguments?.getString("category").orEmpty(), onBack = back)
        }
        composable("settings") { SettingsScreen(vm, onBack = back, onSubscriptions = openSubscriptions) }
        composable("subscriptions") { SubscriptionsScreen(vm, onBack = back) }
        composable("review") { ReviewScreen(vm, onBack = back) }
        composable(
            "edit?id={id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = 0L }),
        ) { entry ->
            EditEntryScreen(vm, id = entry.arguments?.getLong("id") ?: 0L, onDone = back)
        }
    }
}
