package com.jk.expensetracker.ui.components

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jk.expensetracker.data.Category
import com.jk.expensetracker.data.Tx
import com.jk.expensetracker.data.TxType
import com.jk.expensetracker.ui.glass.LocalGlass
import com.jk.expensetracker.ui.glass.frosted
import com.jk.expensetracker.ui.theme.incomeColor
import com.jk.expensetracker.util.Dates
import com.jk.expensetracker.util.Money

// ---- page layout ----

/** Room at the end of a page for the floating tab bar. */
val TabBarSpace = 100.dp

/** A scrolling page that runs under the status bar and the tab bar. */
@Composable
fun Page(tabBar: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding()
            .padding(bottom = if (tabBar) TabBarSpace else 24.dp),
        content = content,
    )
}

/** Big title of a tab, with the way into Settings. */
@Composable
fun ScreenTitle(title: String, onSettings: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f).semantics { heading() })
        GlassIconButton(XpIcons.Settings, "Settings", onSettings)
    }
}

/** Title of a page you came to from somewhere else. */
@Composable
fun BackTitle(title: String, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassIconButton(XpIcons.Back, "Back", onBack)
        Spacer(Modifier.width(14.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).semantics { heading() })
        trailing()
    }
}

@Composable
fun MonthSwitcher(month: String, onShift: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().frosted(24.dp).height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { onShift(-1) }) { Icon(XpIcons.Left, "Previous month", Modifier.size(22.dp)) }
        Text(Dates.monthLabel(month), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
        IconButton(onClick = { onShift(1) }, enabled = month < Dates.thisMonth()) { Icon(XpIcons.Right, "Next month", Modifier.size(22.dp)) }
    }
}

// ---- cards ----

/** The standard glass card. */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().frosted(26.dp).padding(18.dp)) {
        if (title != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(9.dp))
                }
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            }
            Spacer(Modifier.height(10.dp))
        }
        content()
    }
}

/** A card that asks for one thing, such as texts to check. The whole card is the button. */
@Composable
fun NoticeCard(icon: ImageVector, title: String, detail: String?, onClick: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().frosted(26.dp).clip(RoundedCornerShape(26.dp))
            .clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(XpIcons.Right, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Small print under a control. */
@Composable
fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The answer to something the user just did. */
@Composable
fun Reply(text: String) {
    Text(text, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
}

// ---- categories ----

@Composable
fun Dot(color: Color, dotSize: Int = 10) {
    Box(Modifier.size(dotSize.dp).clip(CircleShape).background(color))
}

fun catColor(c: Category?): Color = if (c == null) Color(0xFF8A8D93) else Color(c.color)

/** Category colour made readable as an icon on glass. */
@Composable
private fun onGlass(color: Color): Color = if (LocalGlass.current.dark) lerp(color, Color.White, 0.42f) else lerp(color, Color.Black, 0.22f)

@Composable
fun IconTile(icon: ImageVector, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier.size(42.dp).frosted(14.dp, color.copy(alpha = if (LocalGlass.current.dark) 0.30f else 0.18f), shadow = false),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(22.dp), tint = onGlass(color)) }
}

/** A category's icon, or its first letter if it's one the user made. */
@Composable
fun CategoryMark(c: Category?, size: Int = 22) {
    val color = onGlass(catColor(c))
    val icon = if (c == null) XpIcons.byCategory["other"] else XpIcons.byCategory[c.id]
    if (icon != null) Icon(icon, null, Modifier.size(size.dp), tint = color)
    else Text(c?.name?.take(1)?.uppercase().orEmpty(), color = color, fontWeight = FontWeight.Bold, fontSize = (size * 0.78f).sp)
}

@Composable
fun CategoryTile(c: Category?, modifier: Modifier = Modifier) {
    Box(
        modifier.size(42.dp).frosted(14.dp, catColor(c).copy(alpha = if (LocalGlass.current.dark) 0.30f else 0.18f), shadow = false),
        contentAlignment = Alignment.Center,
    ) { CategoryMark(c) }
}

/** Category picker as chips. Shows only categories of [kind]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryChips(categories: List<Category>, kind: String, selected: String?, onSelect: (String?) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        categories.filter { it.kind == kind }.forEach { c ->
            GlassChip(
                selected = c.id == selected,
                onClick = { onSelect(if (c.id == selected) null else c.id) },
                label = c.name,
                tint = catColor(c),
                leading = { CategoryMark(c, 20) },
            )
        }
    }
}

// ---- figures and entries ----

@Composable
fun Figure(label: String, value: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A figure on its own small glass card. */
@Composable
fun FigureCard(label: String, value: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    Figure(label, value, modifier.frosted(24.dp).padding(horizontal = 18.dp, vertical = 15.dp), color)
}

/** One entry. Sits inside a [SectionCard]. */
@Composable
fun TxRow(tx: Tx, category: Category?, currency: String, showDate: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).heightIn(min = 58.dp).padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryTile(category)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(category?.name ?: "Uncategorised", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = listOf(if (showDate) Dates.dayLabel(tx.date) else "", tx.note).filter { it.isNotBlank() }.joinToString(" · ")
            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        val income = tx.type == TxType.INCOME
        Text(
            (if (income) "+" else "-") + Money.format(tx.amountMinor, currency),
            color = if (income) incomeColor() else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleSmall,
        )
    }
}
