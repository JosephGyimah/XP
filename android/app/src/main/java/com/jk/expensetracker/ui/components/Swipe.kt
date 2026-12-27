package com.jk.expensetracker.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

/*
 * Moving between the sections. The pager moves the screens with the finger; these two do the rest:
 *   glideTo()   a tap on a tab, or letting go of the tab bar
 *   dragTabs()  a swipe along the tab bar: the pill follows the finger and the screens follow the pill
 */

/** Where the screens are: 1.5 is halfway between the second and the third. */
val PagerState.at: Float get() = currentPage + currentPageOffsetFraction

private val PagerState.step: Int get() = layoutInfo.pageSize + layoutInfo.pageSpacing

/** Glides to a screen past the ones between, starting at [speed] screens a second. */
suspend fun PagerState.glideTo(page: Int, speed: Float = 0f) {
    val from = at
    if (step > 0) scroll {
        animate(from, page.toFloat(), speed, spring(dampingRatio = 1f, stiffness = 320f, visibilityThreshold = 0.001f)) { v, _ ->
            scrollBy(((v - at) * step).roundToInt().toFloat())
        }
    }
    if (at != page.toFloat()) scrollToPage(page)
}

/** Lets a finger drag the pill. It must sit on something as wide as the [PagerState.pageCount] tabs together. */
fun Modifier.dragTabs(pager: PagerState, onLetGo: (page: Int, speed: Float) -> Unit): Modifier = pointerInput(pager) {
    coroutineScope {
        var follow: Job? = null
        var finger = 0f
        val speed = VelocityTracker()
        fun slot(x: Float) = x / (size.width.toFloat() / pager.pageCount) - 0.5f
        fun letGo(v: Float) {
            launch {
                follow?.cancelAndJoin() // lets go of the pager first, or it would refuse to glide
                onLetGo((pager.at + (v * 0.16f).coerceIn(-0.6f, 0.6f)).roundToInt().coerceIn(0, pager.pageCount - 1), v.coerceIn(-12f, 12f))
            }
        }
        detectHorizontalDragGestures(
            onDragStart = { start ->
                speed.resetTracking()
                finger = slot(start.x)
                // Start on the pill and it stays under the finger. Start elsewhere and it glides over to the finger first.
                val apart = pager.at - finger
                val grab = if (abs(apart) <= 0.6f) apart else 0f
                follow = launch {
                    pager.scroll(MutatePriority.UserInput) {
                        var gap = apart - grab
                        var last = withFrameNanos { it }
                        while (true) withFrameNanos { now ->
                            gap *= exp(-(now - last) / 60_000_000f)
                            last = now
                            val goal = (finger + grab + gap).coerceIn(0f, pager.pageCount - 1f)
                            val by = ((goal - pager.at) * pager.step).roundToInt()
                            if (by != 0) scrollBy(by.toFloat())
                        }
                    }
                }
            },
            onDragEnd = { letGo(speed.calculateVelocity().x / (size.width.toFloat() / pager.pageCount)) },
            onDragCancel = { letGo(0f) },
        ) { change, _ ->
            change.consume()
            speed.addPointerInputChange(change)
            finger = slot(change.position.x)
        }
    }
}
