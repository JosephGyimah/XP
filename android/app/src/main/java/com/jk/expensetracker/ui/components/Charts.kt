package com.jk.expensetracker.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import com.jk.expensetracker.data.Category
import com.jk.expensetracker.ui.glass.LocalGlass
import com.jk.expensetracker.ui.theme.Orange
import com.jk.expensetracker.ui.theme.OrangeDeep
import com.jk.expensetracker.ui.theme.OrangeLight
import com.jk.expensetracker.ui.theme.warnColor
import com.jk.expensetracker.util.Insights
import com.jk.expensetracker.util.Money
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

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

/** What is left, or how much over: short enough for the space inside the arc. */
private fun leftText(left: Long, currency: String): String {
    val v = abs(left)
    return when { v < 1_000_000 -> Money.format(v, currency); v < 100_000_000 -> Money.whole(v, currency); else -> Money.short(v, currency) } + if (left < 0) " over" else " left"
}

/**
 * Bars in a half circle that fill as the money goes, and a pointer. Sizes are in 200ths of the width, the same drawing as the web version.
 * [mini] is the one on a category's card: fewer, wider bars and no arc.
 */
@Composable
private fun DialFace(u: Insights.Used, count: Int, color: Color, mini: Boolean, hand: Boolean) {
    val turn = rising(u.turn)
    val bars = if (abs(turn - u.turn) < 0.002f) u.bars else if (turn <= 0f) 0 else (turn * (count - 1)).toInt() + 1
    val ink = MaterialTheme.colorScheme.onSurface
    val dim = ink.copy(alpha = if (LocalGlass.current.dark) 0.14f else 0.10f)
    Canvas(Modifier.fillMaxSize()) {
        val s = size.width / 200f
        val centre = Offset(100f * s, 100f * s)
        if (!mini) {
            val r = 61f * s
            val arc = Path().apply {
                moveTo(centre.x - r, centre.y + 4f * s)
                arcTo(Rect(centre, r), 180f, 180f, false)
                lineTo(centre.x + r, centre.y + 4f * s)
            }
            drawPath(arc, dim, style = Stroke(1.6f * s, cap = StrokeCap.Round))
        }
        // One bar lying on the left, a little wider at the outside. The others are the same one, turned.
        val (inner, innerR, outer, outerR) = if (mini) listOf(34f, 5f, 8f, 7f) else listOf(28f, 2.9f, 7f, 4.2f)
        val bar = Path().apply {
            moveTo(inner * s, (100f - innerR) * s)
            arcTo(Rect(Offset(inner * s, centre.y), innerR * s), -90f, 180f, false)
            lineTo(outer * s, (100f + outerR) * s)
            arcTo(Rect(Offset(outer * s, centre.y), outerR * s), 90f, 180f, false)
            close()
        }
        repeat(count) { i ->
            val c = if (i >= bars) dim else if (u.over) color else color.copy(alpha = 1f - 0.62f * i / max(u.bars - 1, 8))
            rotate(i * 180f / (count - 1), centre) { drawPath(bar, c) }
        }
        if (hand) rotate(turn * 180f, centre) {
            val (tip, base, half) = if (mini) listOf(42f, 51f, 6.5f) else listOf(33.4f, 37.8f, 3.1f)
            drawPath(Path().apply { moveTo(tip * s, centre.y); lineTo(base * s, (100f - half) * s); lineTo(base * s, (100f + half) * s); close() }, ink)
        }
    }
}

/** The other way to see the budget: a dial with the percentage used in the middle. */
@Composable
fun BudgetDial(spent: Long, budget: Long, currency: String, modifier: Modifier = Modifier) {
    val u = Insights.used(spent, budget)
    val left = leftText(u.left, currency)
    BoxWithConstraints(
        modifier.widthIn(max = 330.dp).fillMaxWidth().aspectRatio(200f / 106f)
            .clearAndSetSemantics { contentDescription = "${u.text} of the budget used, $left" },
    ) {
        DialFace(u, Insights.DIAL, Orange, mini = false, hand = true)
        // Sized by the dial and not by the phone's text size, so it always fits inside it.
        val big = with(LocalDensity.current) { (maxWidth * if (u.text.length > 4) 0.135f else 0.16f).toSp() }
        val small = with(LocalDensity.current) { (maxWidth * 0.047f).coerceIn(12.5.dp, 15.dp).toSp() }
        Column(Modifier.align(Alignment.BottomCenter), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(u.text, style = MaterialTheme.typography.displayMedium.copy(fontSize = big, lineHeight = big), color = if (u.over) warnColor() else MaterialTheme.colorScheme.onSurface, maxLines = 1)
            Text(
                left, style = MaterialTheme.typography.bodyMedium.copy(fontSize = small, lineHeight = small * 1.25f), fontWeight = FontWeight.Medium,
                color = if (u.over) warnColor() else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
            )
        }
    }
}

/** What goes on a category's square card: a small dial in its colour, its name and what is left. Grey until it has a budget. */
@Composable
fun CategoryDial(c: Category?, spent: Long, currency: String, modifier: Modifier = Modifier) {
    val budget = c?.budgetMinor ?: 0L
    val u = Insights.used(spent, budget, MINI)
    val name = c?.name ?: "Uncategorised"
    val text = if (budget > 0) u.text else if (c != null) "Set" else "\u2013"
    val line = when {
        budget > 0 && abs(u.left) < 100_000_000 -> Money.whole(abs(u.left), currency) + if (u.over) " over" else " left"
        budget > 0 -> leftText(u.left, currency)
        spent > 0 -> Money.whole(spent, currency) + " spent"
        else -> "No budget"
    }
    // All of it follows the size of the card, so nothing falls off it when the phone's text is set large.
    BoxWithConstraints(
        modifier.fillMaxSize().padding(6.dp).clearAndSetSemantics { contentDescription = if (budget > 0) "$name: ${u.text} used, $line" else "$name: $line" },
        contentAlignment = Alignment.Center,
    ) {
        val w = maxWidth
        val dial = (w * 0.84f).coerceAtMost(120.dp)
        fun size(part: Float, least: Float, most: Float) = (w * part).coerceIn(least.dp, most.dp)
        val density = LocalDensity.current
        val title = with(density) { size(0.135f, 11.5f, 14.5f).toSp() }
        val small = with(density) { size(0.12f, 10.5f, 13f).toSp() }
        val inside = with(density) { (dial * if (text.length > 4) 0.19f else 0.23f).toSp() }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.width(dial).aspectRatio(200f / 108f)) {
                DialFace(u, MINI, if (u.over) Orange else catColor(c), mini = true, hand = budget > 0)
                Text(
                    text, Modifier.align(Alignment.BottomCenter), style = MaterialTheme.typography.titleSmall.copy(fontSize = inside, lineHeight = inside), maxLines = 1,
                    fontWeight = FontWeight.Bold, color = if (u.over) warnColor() else if (budget > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(w * 0.06f))
            Text(name, style = MaterialTheme.typography.titleSmall.copy(fontSize = title, lineHeight = title * 1.3f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                line, style = MaterialTheme.typography.bodySmall.copy(fontSize = small, lineHeight = small * 1.3f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (u.over) warnColor() else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
private const val MINI = 11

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

// ---- categories: one tube, split by share ----

/** One part of the tube. [category] is null with [rest] set for everything that didn't get its own part. */
class TubePart(val category: Category?, val share: Float, val description: String, val rest: Boolean = false, val onClick: () -> Unit)

/** White or near black, whichever can be read on [fill]. */
private fun inkOn(fill: Color): Color = if (1.05f / (fill.luminance() + 0.05f) >= 3f) Color.White else Color(0xFF101114)

/** The whole month as one tube. Wide parts carry their category's icon. [selected] fades the others. */
@Composable
fun SplitTube(parts: List<TubePart>, selected: Int) {
    val gloss = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.26f), Color.Transparent))
    Row(Modifier.fillMaxWidth().height(44.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        parts.forEachIndexed { i, p ->
            val left = if (i == 0) 22.dp else 6.dp
            val right = if (i == parts.size - 1) 22.dp else 6.dp
            val color = if (p.rest) Color(0xFF8A8F97) else catColor(p.category)
            Box(
                Modifier.weight(p.share.coerceAtLeast(0.012f)).fillMaxHeight().alpha(if (selected >= 0 && selected != i) 0.35f else 1f)
                    .clip(RoundedCornerShape(left, right, right, left)).background(color).background(gloss)
                    .clickable(role = Role.Button, onClick = p.onClick)
                    .semantics { contentDescription = p.description; this.selected = selected == i },
                contentAlignment = Alignment.Center,
            ) { if (!p.rest && p.share >= 0.11f) CategoryMark(p.category, 20, inkOn(color)) }
        }
    }
}

// ---- days: a calendar ----

/** How strong the orange is for each level: nothing, then 1 to 4. */
private val heat = listOf(0f, 0.22f, 0.42f, 0.66f, 1f)

@Composable
private fun heatColor(level: Int): Color = if (level == 0) LocalGlass.current.well else Orange.copy(alpha = heat[level])

/** One month, Monday first. A stronger orange means more money out that day. */
@Composable
fun DayCalendar(days: Insights.Days, lead: Int, weekdays: List<String>, today: Int, selected: Int, describe: (Int) -> String, onSelect: (Int) -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val small = MaterialTheme.typography.labelMedium
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row {
            weekdays.forEach { Text(it, Modifier.weight(1f), style = small, color = dim, textAlign = TextAlign.Center) }
        }
        (1 - lead..days.values.size).chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(7) { i ->
                    val d = week.getOrNull(i) ?: 0
                    if (d < 1) { Spacer(Modifier.weight(1f)); return@repeat }
                    val level = Insights.level(days.values[d - 1], days.top)
                    val later = d > days.end || d < days.from // not counted
                    val shape = RoundedCornerShape(12.dp)
                    Box(
                        Modifier.weight(1f).height(38.dp).clip(shape)
                            .background(if (later) Color.Transparent else heatColor(level))
                            .then(if (d == selected) Modifier.border(2.dp, ink, shape) else Modifier)
                            .clickable(role = Role.Button) { onSelect(d) }
                            .semantics(mergeDescendants = true) { contentDescription = describe(d); this.selected = d == selected },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "$d", style = small, fontWeight = if (d == today) FontWeight.Bold else FontWeight.Medium,
                            textDecoration = if (d == today) TextDecoration.Underline else null,
                            color = if (level == 4) Color(0xFF101114) else if (later) dim.copy(alpha = 0.6f) else ink,
                        )
                    }
                }
            }
        }
        Row(Modifier.align(Alignment.End).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Less", style = small, color = dim)
            heat.indices.forEach { Box(Modifier.size(14.dp).clip(RoundedCornerShape(5.dp)).background(heatColor(it))) }
            Text("More", style = small, color = dim)
        }
    }
}

// ---- pace: running totals ----

private fun dashes(unit: Float) = PathEffect.dashPathEffect(floatArrayOf(6 * unit, 4 * unit))

@Composable
fun paceGrey(): Color = if (LocalGlass.current.dark) Color(0xFF9AA0A9) else Color(0xFF8F959E)

/** A short piece of the line a figure belongs to. */
@Composable
fun LineKey(color: Color, dashed: Boolean = false) {
    Canvas(Modifier.padding(end = 7.dp).size(16.dp, 3.dp)) {
        val y = size.height / 2
        drawLine(color, Offset(0f, y), Offset(size.width, y), 2.dp.toPx(), pathEffect = if (dashed) dashes(1.dp.toPx() * 0.8f) else null)
    }
}

/** This month's running total in orange, the month before in grey, the budget as a dashed line. Tap or drag to pick a day. */
@Composable
fun PaceChart(pace: Insights.Pace, budget: Long, day: Int, picked: Boolean, description: String, onPick: (Int) -> Unit) {
    val grey = paceGrey()
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val ring = LocalGlass.current.dialog
    val line = MaterialTheme.colorScheme.outlineVariant
    val text = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelMedium.copy(color = dim)
    val pick by rememberUpdatedState(onPick)
    val end = pace.end
    val top = maxOf(1L, pace.now[end], if (pace.hasBefore) pace.before.last() else 0L, budget) * 1.05f

    Canvas(
        Modifier.fillMaxWidth().height(200.dp)
            .pointerInput(pace.days, end) {
                fun at(x: Float) = (x / size.width * pace.days).roundToInt().coerceIn(1, end)
                detectTapGestures { pick(at(it.x)) }
            }
            .pointerInput(pace.days, end) {
                fun at(x: Float) = (x / size.width * pace.days).roundToInt().coerceIn(1, end)
                detectHorizontalDragGestures { change, _ -> change.consume(); pick(at(change.position.x)) }
            }
            .semantics {
                contentDescription = "Running total"
                stateDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(day.toFloat(), 1f..end.toFloat(), (end - 2).coerceAtLeast(0))
                setProgress { v -> pick(v.roundToInt().coerceIn(1, end)); true }
            },
    ) {
        val h = size.height - 24.dp.toPx()
        fun x(d: Int) = size.width * d / pace.days
        fun y(v: Long) = h - h * v / top
        fun trace(v: LongArray, upTo: Int) = Path().apply { moveTo(0f, y(v[0])); for (d in 1..upTo) lineTo(x(d), y(v[d])) }
        val pen = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

        drawLine(line, Offset(0f, h), Offset(size.width, h), 1.dp.toPx())
        drawPath(trace(pace.now, end).apply { lineTo(x(end), h); lineTo(0f, h); close() }, Orange.copy(alpha = 0.12f))
        if (budget > 0) drawLine(dim, Offset(0f, y(budget)), Offset(size.width, y(budget)), 1.5.dp.toPx(), pathEffect = dashes(1.dp.toPx()))
        if (pace.hasBefore) drawPath(trace(pace.before, minOf(pace.days, pace.before.size - 1)), grey, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(trace(pace.now, end), Orange, style = pen)

        if (picked) drawLine(grey, Offset(x(day), 0f), Offset(x(day), h), 1.dp.toPx())
        fun dot(at: Offset, color: Color, r: Float) { drawCircle(ring, r + 2.dp.toPx(), at); drawCircle(color, r, at) }
        if (pace.hasBefore) dot(Offset(x(day), y(pace.beforeAt(day))), grey, 4.5.dp.toPx())
        dot(Offset(x(day), y(pace.now[day])), Orange, 6.dp.toPx())

        listOf(1, 10, 20, pace.days).forEach { d ->
            val t = text.measure("$d", style)
            drawText(t, topLeft = Offset((x(d) - t.size.width / 2f).coerceIn(0f, size.width - t.size.width), h + 6.dp.toPx()))
        }
    }
}
