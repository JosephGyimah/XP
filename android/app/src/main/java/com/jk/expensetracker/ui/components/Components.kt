package com.jk.expensetracker.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jk.expensetracker.data.Category
import com.jk.expensetracker.data.Tx
import com.jk.expensetracker.data.TxType
import com.jk.expensetracker.ui.theme.incomeColor
import com.jk.expensetracker.util.Dates
import com.jk.expensetracker.util.Money

@Composable
fun ScreenTitle(title: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
fun MonthSwitcher(month: String, onShift: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onShift(-1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous month") }
        Text(Dates.monthLabel(month), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        IconButton(onClick = { onShift(1) }, enabled = month < Dates.thisMonth()) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next month")
        }
    }
}

@Composable
fun SectionCard(modifier: Modifier = Modifier, title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
            }
            content()
        }
    }
}

@Composable
fun Dot(color: Color, dotSize: Int = 10) {
    Box(Modifier.size(dotSize.dp).clip(CircleShape).background(color))
}

fun catColor(c: Category?): Color = if (c == null) Color(0xFF8A8D93) else Color(c.color)

@Composable
fun Figure(label: String, value: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun TxRow(tx: Tx, category: Category?, currency: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Dot(catColor(category), 12)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(category?.name ?: "Uncategorised", style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = listOf(Dates.dayLabel(tx.date), tx.note).filter { it.isNotBlank() }.joinToString(" · ")
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        val income = tx.type == TxType.INCOME
        Text(
            (if (income) "+" else "-") + Money.format(tx.amountMinor, currency),
            color = if (income) incomeColor() else MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium,
        )
    }
}

/** Category picker as chips. Shows only categories of [kind]. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CategoryChips(categories: List<Category>, kind: String, selected: String?, onSelect: (String?) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        categories.filter { it.kind == kind }.forEach { c ->
            FilterChip(
                selected = c.id == selected,
                onClick = { onSelect(if (c.id == selected) null else c.id) },
                label = { Text(c.name) },
                leadingIcon = { Dot(catColor(c)) },
            )
        }
    }
}

/** Horizontal bar showing [value] against [max], with an optional budget marker. */
@Composable
fun MeterBar(value: Long, max: Long, color: Color, modifier: Modifier = Modifier, over: Boolean = false, overColor: Color = color) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier.fillMaxWidth().height(8.dp)) {
        val r = CornerRadius(size.height / 2, size.height / 2)
        drawRoundRect(track, cornerRadius = r)
        val f = if (max <= 0) 0f else (value.toFloat() / max).coerceIn(0f, 1f)
        if (f > 0f) drawRoundRect(if (over) overColor else color, size = Size(size.width * f, size.height), cornerRadius = r)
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
    val grid = MaterialTheme.colorScheme.outline
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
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
            val gap = slot * 0.18f
            val barW = (slot - gap * 2) / bars
            drawLine(grid, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
            groups.forEachIndexed { i, g ->
                val faded = selected >= 0 && selected != i
                val x0 = i * slot + gap
                fun bar(v: Long, idx: Int, c: Color) {
                    val h = size.height * v / max
                    if (h <= 0f) return
                    drawRoundRect(
                        if (faded) c.copy(alpha = 0.35f) else c,
                        topLeft = Offset(x0 + idx * barW, size.height - h),
                        size = Size(barW * 0.92f, h),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                    )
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
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            groups.forEachIndexed { i, g ->
                Text(
                    g.label,
                    modifier = Modifier.weight(1f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    color = if (i == selected) MaterialTheme.colorScheme.onSurface else dim,
                    fontWeight = if (i == selected) FontWeight.SemiBold else FontWeight.Normal,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}

@Composable
fun Legend(items: List<Pair<String, Color>>) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(top = 8.dp)) {
        items.forEach { (label, c) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Dot(c, 8); Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
