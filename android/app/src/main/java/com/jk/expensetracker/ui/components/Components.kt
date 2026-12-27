package com.jk.expensetracker.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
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

/** A scrolling page that runs under the status bar and the tab bar. Without the tab bar a sideways swipe does nothing, not even tap a row. */
@Composable
fun Page(tabBar: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val still = if (tabBar) Modifier else Modifier.draggable(rememberDraggableState {}, Orientation.Horizontal)
    Column(
        Modifier.fillMaxSize().then(still).verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding()
            .padding(bottom = if (tabBar) TabBarSpace else 24.dp),
        content = content,
    )
}

/** Big title that is also the one choice on the page: which month, or how many. [trailing] holds at most one button. */
@Composable
fun <T> TitleMenu(title: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, trailing: @Composable () -> Unit = {}) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            Row(
                Modifier.clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button) { open = true }.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    title, Modifier.weight(1f, fill = false).semantics { heading() }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = if (title.length > 14) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineLarge,
                )
                Spacer(Modifier.width(6.dp))
                Icon(XpIcons.Down, "Change", Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(
                open, { open = false }, Modifier.heightIn(max = 400.dp),
                shape = RoundedCornerShape(22.dp), containerColor = LocalGlass.current.dialog,
            ) {
                options.forEach { (value, label) ->
                    DropdownMenuItem(
                        text = { Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = if (value == selected) FontWeight.Bold else FontWeight.Normal) },
                        onClick = { onSelect(value); open = false },
                    )
                }
            }
        }
        trailing()
    }
}

/** The month as the page title. Tap it to pick one of the last two years. */
@Composable
fun MonthTitle(month: String, onPick: (String) -> Unit, trailing: @Composable () -> Unit = {}) {
    val months = (Dates.monthsEnding(Dates.thisMonth(), 24) + month).distinct().sortedDescending()
    TitleMenu(Dates.monthTitle(month), months.map { it to Dates.monthTitle(it) }, month, onPick, trailing)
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

// ---- cards ----

/** The standard glass card. [pad] is the room above and below. [corner] holds at most one small button, top right. */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    pad: Dp = 18.dp,
    corner: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().frosted(26.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = pad)) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Spacer(Modifier.height(10.dp))
            }
            content()
        }
        if (corner != null) Box(Modifier.align(Alignment.TopEnd).padding(5.dp)) { corner() }
    }
}

/** Switches the budget between the amount and the dial. Shows the one you'd switch to. */
@Composable
fun DialButton(dial: Boolean, onChange: (Boolean) -> Unit) =
    ViewButton(if (dial) XpIcons.Bar else XpIcons.Dial, if (dial) "Show the amount" else "Show the dial") { onChange(!dial) }

/** Switches the categories between a list and square cards. */
@Composable
fun CardsButton(cards: Boolean, onChange: (Boolean) -> Unit) =
    ViewButton(if (cards) XpIcons.Rows else XpIcons.Cards, if (cards) "Show as a list" else "Show as cards") { onChange(!cards) }

@Composable
private fun ViewButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
}

/** The categories: a heading with the view button, then rows inside one card, or square cards of their own. */
@Composable
fun CategorySection(cards: Boolean, heading: @Composable RowScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val head: @Composable () -> Unit = { Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, content = heading) }
    if (cards) Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Box(Modifier.padding(start = 18.dp, end = 5.dp)) { head() }
        content()
    } else Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().frosted(26.dp).padding(vertical = 6.dp)) {
        Box(Modifier.padding(start = 18.dp, end = 5.dp)) { head() }
        Column(Modifier.padding(horizontal = 18.dp), content = content)
    }
}

/** Square cards in rows. [columns] is how many fit side by side, or 0 to work it out from the width. */
@Composable
fun <T> CardGrid(items: List<T>, columns: Int = 0, card: @Composable (T, Modifier) -> Unit) {
    val gap = 10.dp
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 2.dp)) {
        val n = if (columns > 0) columns else ((maxWidth + gap) / (100.dp + gap)).toInt().coerceAtLeast(2)
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            items.chunked(n).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { card(it, Modifier.weight(1f).aspectRatio(1f)) }
                    repeat(n - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** What the dial is about, on one line: "Spent GH\u20B5420.00". */
@Composable
fun DialLabel(name: String, amount: String) {
    Row(Modifier.padding(end = 36.dp)) {
        Text("$name ", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(amount, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** One line to tap: what it opens and, if it helps, how it's set now. */
@Composable
fun LinkRow(title: String, value: String? = null, icon: ImageVector? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = onClick).heightIn(min = 56.dp).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(14.dp))
        }
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        if (value != null) Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(6.dp))
        Icon(XpIcons.Right, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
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

fun catColor(c: Category?): Color = if (c == null) Color(0xFF8A8D93) else Color(c.color)

/** Category colour made readable as an icon on glass. */
@Composable
private fun onGlass(color: Color): Color = if (LocalGlass.current.dark) lerp(color, Color.White, 0.42f) else lerp(color, Color.Black, 0.22f)

/** A category's icon, or its first letter if it's one the user made. */
@Composable
fun CategoryMark(c: Category?, size: Int = 22, color: Color = onGlass(catColor(c))) {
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

/** How many categories a picker shows before "More". */
private const val FEW = 5

/** Category picker as chips. Shows only categories of [kind]: the [usual] ones first, the rest after "More". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryChips(categories: List<Category>, kind: String, selected: String?, usual: List<String>, onSelect: (String?) -> Unit) {
    var all by remember(kind) { mutableStateOf(false) }
    val mine = categories.filter { it.kind == kind }
    val few = (usual.filter { id -> mine.any { it.id == id } } + mine.map { it.id }).distinct().take(FEW)
    val shown = if (all || mine.size <= FEW + 1) mine else mine.filter { it.id in few || it.id == selected }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        shown.forEach { c ->
            GlassChip(
                selected = c.id == selected,
                onClick = { onSelect(if (c.id == selected) null else c.id) },
                label = c.name,
                tint = catColor(c),
                leading = { CategoryMark(c, 20) },
            )
        }
        if (shown.size < mine.size) GlassChip(false, { all = true }, "More") { Icon(XpIcons.Down, null, Modifier.size(18.dp)) }
    }
}

// ---- figures and entries ----

@Composable
fun Figure(label: String, value: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified, key: @Composable () -> Unit = {}) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            key()
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

class HoldOption(val label: String, val icon: ImageVector, val warn: Boolean = false, val onClick: () -> Unit)

/** A row to tap, with more [options] when you press and hold it. */
@Composable
fun HoldRow(onClickLabel: String, onClick: () -> Unit, options: List<HoldOption>, content: @Composable RowScope.() -> Unit) {
    HoldBox(onClickLabel, onClick, options, RoundedCornerShape(16.dp), menuAt = 54.dp) { press ->
        Row(Modifier.fillMaxWidth().then(press).heightIn(min = 56.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, content = content)
    }
}

/** Anything to tap, with more [options] when you press and hold it. [content] puts the given modifier on what is pressed. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HoldBox(
    onClickLabel: String, onClick: () -> Unit, options: List<HoldOption>, shape: Shape,
    modifier: Modifier = Modifier, menuAt: Dp = 0.dp, content: @Composable (Modifier) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    Box(modifier) {
        content(
            Modifier.clip(shape).combinedClickable(
                onClickLabel = onClickLabel,
                onLongClickLabel = "More options",
                onLongClick = if (options.isEmpty()) null else { { haptic.performHapticFeedback(HapticFeedbackType.LongPress); open = true } },
                onClick = onClick,
            ),
        )
        DropdownMenu(
            open, { open = false }, offset = DpOffset(menuAt, 0.dp),
            shape = RoundedCornerShape(22.dp), containerColor = LocalGlass.current.dialog,
        ) {
            options.forEach { o ->
                val color = if (o.warn) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                DropdownMenuItem(
                    text = { Text(o.label, style = MaterialTheme.typography.bodyLarge, color = color) },
                    leadingIcon = { Icon(o.icon, null, Modifier.size(20.dp), tint = color) },
                    onClick = { open = false; o.onClick() },
                )
            }
        }
    }
}

/** One entry on one line. Sits inside a [SectionCard]. The icon says which category it's in. Hold it to edit or delete. */
@Composable
fun TxRow(tx: Tx, category: Category?, currency: String, onEdit: () -> Unit, onDelete: () -> Unit) {
    val name = category?.name ?: "Uncategorised"
    HoldRow("Open", onEdit, listOf(HoldOption("Edit", XpIcons.Edit, onClick = onEdit), HoldOption("Delete", XpIcons.Delete, warn = true, onClick = onDelete))) {
        CategoryTile(category, Modifier.semantics { contentDescription = name })
        Spacer(Modifier.width(12.dp))
        Text(
            tx.note.ifBlank { tx.counterparty ?: name }, Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(8.dp))
        val income = tx.type == TxType.INCOME
        Text(
            (if (income) "+" else "") + Money.format(tx.amountMinor, currency),
            color = if (income) incomeColor() else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleSmall,
        )
    }
}
