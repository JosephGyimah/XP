package com.jk.expensetracker.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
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

/** Ring gauge with a figure in the middle. */
@Composable
fun Ring(value: Long, max: Long, color: Color, centre: String, caption: String, modifier: Modifier = Modifier) {
    val track = LocalGlass.current.well
    val f = rising(share(value, max))
    Box(modifier.size(124.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 14.dp.toPx()
            val at = Offset(w / 2, w / 2)
            val box = Size(size.width - w, size.height - w)
            drawArc(track, 0f, 360f, false, at, box, style = Stroke(w))
            if (f > 0f) {
                drawArc(
                    Brush.verticalGradient(listOf(lerp(color, Color.White, 0.3f), color)), -90f, 360f * f, false, at, box,
                    style = Stroke(w, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centre, style = MaterialTheme.typography.headlineSmall)
            Text(caption, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

data class BarGroup(val label: String, val a: Long, val b: Long = 0)

/**
 * Simple bar chart. Each group has bar [BarGroup.a] (main colour) and optionally [BarGroup.b] (second colour).
 * Tap a group to select it. [average] draws a dashed line.
 */
@Composable
fun BarChart(
    groups: List<BarGroup>,
    colorA: Color,
    colorB: Color? = null,
    selected: Int = -1,
    average: Long? = null,
    onSelect: (Int) -> Unit = {},
    height: Int = 160,
) {
    val max = groups.maxOfOrNull { maxOf(it.a, it.b) }?.coerceAtLeast(1L) ?: 1L
    val grid = LocalGlass.current.well
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val grow = rising(1f)
    Column {
        Canvas(
            Modifier.fillMaxWidth().height(height.dp).pointerInput(groups.size) {
                detectTapGestures { pos ->
                    if (groups.isNotEmpty()) {
                        val i = (pos.x / (size.width.toFloat() / groups.size)).toInt().coerceIn(0, groups.size - 1)
                        onSelect(i)
                    }
                }
            },
        ) {
            if (groups.isEmpty()) return@Canvas
            val slot = size.width / groups.size
            val bars = if (colorB != null) 2 else 1
            val gap = slot * if (groups.size > 12) 0.14f else 0.2f
            val barW = ((slot - gap * 2) / bars).coerceAtMost(28.dp.toPx())
            for (line in 0..3) {
                val y = size.height * line / 3
                drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            }
            groups.forEachIndexed { i, g ->
                val faded = selected >= 0 && selected != i
                val x0 = i * slot + (slot - barW * bars) / 2
                fun bar(v: Long, idx: Int, c: Color) {
                    if (v <= 0L) return
                    val w = barW * 0.9f
                    val h = (size.height * v / max * grow).coerceAtLeast(w.coerceAtMost(4.dp.toPx()))
                    val round = CornerRadius((w / 2).coerceAtMost(8.dp.toPx()))
                    val top = size.height - h
                    val shape = Path().apply { addRoundRect(RoundRect(x0 + idx * barW, top, x0 + idx * barW + w, size.height, round, round, CornerRadius.Zero, CornerRadius.Zero)) }
                    drawPath(shape, Brush.verticalGradient(listOf(lerp(c, Color.White, 0.3f), c), top, size.height), alpha = if (faded) 0.35f else 1f)
                }
                bar(g.a, 0, colorA)
                if (colorB != null) bar(g.b, 1, colorB)
            }
            if (average != null && average > 0) {
                val y = size.height - size.height * average / max
                drawLine(
                    dim, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            groups.forEachIndexed { i, g ->
                Text(
                    g.label,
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

@Composable
fun Legend(items: List<Pair<String, Color>>) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(top = 10.dp)) {
        items.forEach { (label, c) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Dot(c, 8); Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
