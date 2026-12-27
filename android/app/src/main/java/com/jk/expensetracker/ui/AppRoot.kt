package com.jk.expensetracker.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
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
import com.jk.expensetracker.ui.components.at
import com.jk.expensetracker.ui.components.glideTo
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val tabs = listOf(
    TabItem("Home", XpIcons.Home),
    TabItem("Activity", XpIcons.Activity),
    TabItem("Budgets", XpIcons.Budgets),
    TabItem("Reports", XpIcons.Reports),
)

/** The one place in the navigation where the four sections live, side by side. Everything else opens on top of it. */
private const val SECTIONS = "sections"
private const val BUDGETS = 2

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
    val inSections = route == SECTIONS
    val pager = rememberPagerState { tabs.size }
    val scope = rememberCoroutineScope()
    val open: (Int, Float) -> Unit = { to, speed -> scope.launch { pager.glideTo(to, speed) } }
    val page = rememberGlassBackdrop()
    page.moves = { pager.at }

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
            Pages(nav, vm, pager) { open(it, 0f) }
        }

        // Keeps the clock and battery readable while the page scrolls under them.
        val base = LocalGlass.current.base
        Box(
            Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars)
                .background(Brush.verticalGradient(0f to base.copy(alpha = 0.95f), 0.6f to base.copy(alpha = 0.8f), 1f to base.copy(alpha = 0f))),
        )

        AnimatedVisibility(
            visible = inSections,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(spring(0.8f, 380f)) { it } + fadeIn(),
            exit = slideOutVertically(tween(180)) { it } + fadeOut(tween(140)),
        ) {
            Row(
                Modifier.navigationBarsPadding().widthIn(max = 520.dp).padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassTabBar(tabs, pager, onSelect = open, backdrop = page, modifier = Modifier.weight(1f))
                AddButton(page, onClick = { nav.navigate("edit") })
            }
        }

        SnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(bottom = if (inSections) TabBarSpace - 16.dp else 8.dp),
        ) { Snackbar(it, shape = RoundedCornerShape(24.dp), containerColor = Color(0xF0202226), contentColor = Color.White, actionColor = Color(0xFFFF8A55)) }
    }
}

@Composable
private fun Pages(nav: NavHostController, vm: AppViewModel, pager: PagerState, open: (Int) -> Unit) {
    val openSubscriptions = { nav.navigate("subscriptions") { launchSingleTop = true } }
    val back: () -> Unit = { nav.popBackStack() }

    NavHost(
        nav,
        startDestination = SECTIONS,
        // Where there is nothing to swipe to, a sideways swipe does nothing. Without this it would tap the row or button under it.
        modifier = Modifier.fillMaxSize().draggable(rememberDraggableState {}, Orientation.Horizontal),
        enterTransition = { fadeIn(tween(200)) + slideInVertically(spring(0.9f, 420f)) { it / 24 } },
        exitTransition = { fadeOut(tween(110)) },
        popEnterTransition = { fadeIn(tween(200)) },
        popExitTransition = { fadeOut(tween(130)) + slideOutVertically(tween(160)) { it / 20 } },
    ) {
        composable(SECTIONS) {
            Sections(pager, open) { i ->
                when (i) {
                    0 -> HomeScreen(
                        vm,
                        onReview = { nav.navigate("review") { launchSingleTop = true } },
                        onSubscriptions = openSubscriptions,
                        onBudgets = { open(BUDGETS) },
                        onSettings = { nav.navigate("settings") { launchSingleTop = true } },
                    )
                    1 -> ActivityScreen(vm, onOpenTx = { id -> nav.navigate("edit?id=$id") })
                    BUDGETS -> BudgetsScreen(vm, onOpen = { c -> nav.navigate("budget/" + Uri.encode(c.id)) { launchSingleTop = true } })
                    else -> ReportsScreen(vm, onBalance = { nav.navigate("balance") { launchSingleTop = true } })
                }
            }
        }
        composable("balance") { BalanceScreen(vm, onBack = back) }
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

/** The four sections side by side. Swipe left or right to move between them. Back goes to Home first. */
@Composable
private fun Sections(pager: PagerState, open: (Int) -> Unit, section: @Composable (Int) -> Unit) {
    // Home comes up first, then the others behind it, so the first swipe has nothing left to build.
    var ready by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        if (pager.currentPageOffsetFraction != 0f) pager.scrollToPage(pager.currentPage) // turned or left halfway through a swipe
        for (n in listOf(1, tabs.size - 1)) {
            delay(300)
            snapshotFlow { pager.isScrollInProgress }.first { !it }
            ready = n
        }
    }

    val focus = LocalFocusManager.current
    LaunchedEffect(pager) { snapshotFlow { pager.currentPage }.drop(1).collect { focus.clearFocus() } } // puts the search keyboard away

    BackHandler(pager.currentPage != 0) { open(0) }
    HorizontalPager(
        pager, Modifier.fillMaxSize(),
        beyondViewportPageCount = ready,
        flingBehavior = PagerDefaults.flingBehavior(pager, snapPositionalThreshold = 0.35f),
        key = { it },
    ) { i -> Box(Modifier.fillMaxSize().graphicsLayer()) { section(i) } }
}
