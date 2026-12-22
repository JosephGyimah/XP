package com.jk.expensetracker.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jk.expensetracker.ui.glass.LocalGlass
import com.jk.expensetracker.ui.theme.OrangeDeep
import com.jk.expensetracker.ui.theme.OrangeLight

private fun share(value: Long, max: Long): Float = if (max <= 0) 0f else (value.toFloat() / max).coerceIn(0f, 1f)

/** Fills from empty the first time it's shown, then follows the value. */
@Composable
private fun rising(target: Float): Float {
    var shown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val v by animateFloatAsState(if (shown) target else 0f, spring(dampingRatio = 0.72f, stiffness = 90f), label = "level")
    return v.coerceIn(0f, 1f)
}

/** Horizontal bar showing [value] against [max]. */
@Composable
fun MeterBar(value: Long, max: Long, color: Color, modifier: Modifier = Modifier, over: Boolean = false, overColor: Color = color) {
    val track = LocalGlass.current.well
    val f = rising(share(value, max))
    val c = if (over) overColor else color
    Canvas(modifier.fillMaxWidth().height(8.dp)) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = r)
        if (f > 0f) {
            drawRoundRect(
                Brush.horizontalGradient(listOf(lerp(c, Color.White, 0.28f), c)),
                size = Size((size.width * f).coerceAtLeast(size.height), size.height), cornerRadius = r,
            )
        }
    }
}

/** A glass tube of orange liquid: how much of the budget is used. The front of the liquid bulges as it would in a tube. */
@Composable
fun LiquidTube(value: Long, max: Long, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val f = rising(share(value, max))
    Canvas(modifier.fillMaxWidth().height(34.dp)) {
        val r = size.height / 2
        val tube = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r))) }
        drawPath(tube, g.well)
        clipPath(tube) {
            if (f > 0f) {
                val x = (size.width * f).coerceAtLeast(r * 0.7f)
                val bulge = if (f >= 1f) 0f else r * 0.6f
                val liquid = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(x - bulge, 0f)
                    cubicTo(x + bulge * 0.35f, size.height * 0.12f, x + bulge * 0.35f, size.height * 0.88f, x - bulge, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(liquid, Brush.verticalGradient(listOf(OrangeLight, OrangeDeep)))
                clipPath(liquid) {
                    drawRoundRect(
                        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.62f), Color.White.copy(alpha = 0.06f)), 0f, size.height * 0.5f),
                        topLeft = Offset(r * 0.5f, size.height * 0.12f), size = Size(size.width - r, size.height * 0.34f),
                        cornerRadius = CornerRadius(size.height * 0.17f),
                    )
                }
            }
        }
        val w = 1.dp.toPx()
        drawRoundRect(
            Brush.verticalGradient(listOf(g.rimDim, g.rimBright)), Offset(w / 2, w / 2), Size(size.width - w, size.height - w),
            CornerRadius(r), style = Stroke(w),
        )
    }
}

data class Bar(val label: String, val value: Long)

/** Simple bar chart. Tap a bar to select it; the others fade. */
@Composable
fun BarChart(
    bars: List<Bar>,
    color: Color,
    selected: Int = -1,
    onSelect: (Int) -> Unit = {},
    height: Int = 160,
) {
    val max = bars.maxOfOrNull { it.value }?.coerceAtLeast(1L) ?: 1L
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val grow = rising(1f)
    val pick by rememberUpdatedState(onSelect)
    Column {
        Canvas(
            Modifier.fillMaxWidth().height(height.dp).pointerInput(bars.size) {
                detectTapGestures { pos ->
                    if (bars.isNotEmpty()) {
                        val i = (pos.x / (size.width.toFloat() / bars.size)).toInt().coerceIn(0, bars.size - 1)
                        pick(i)
                    }
                }
            },
        ) {
            if (bars.isEmpty()) return@Canvas
            val slot = size.width / bars.size
            val w = (slot * 0.6f).coerceAtMost(30.dp.toPx())
            bars.forEachIndexed { i, bar ->
                if (bar.value <= 0L) return@forEachIndexed
                val x = i * slot + (slot - w) / 2
                val top = size.height - (size.height * bar.value / max * grow).coerceAtLeast(4.dp.toPx())
                val round = CornerRadius((w / 2).coerceAtMost(8.dp.toPx()))
                val shape = Path().apply { addRoundRect(RoundRect(x, top, x + w, size.height, round, round, CornerRadius.Zero, CornerRadius.Zero)) }
                drawPath(
                    shape, Brush.verticalGradient(listOf(lerp(color, Color.White, 0.3f), color), top, size.height),
                    alpha = if (selected >= 0 && selected != i) 0.35f else 1f,
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            bars.forEachIndexed { i, bar ->
                Text(
                    bar.label,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Visible,
                    color = if (i == selected) MaterialTheme.colorScheme.onSurface else dim,
                    fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
