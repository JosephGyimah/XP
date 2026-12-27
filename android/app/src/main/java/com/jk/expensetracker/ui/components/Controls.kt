package com.jk.expensetracker.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jk.expensetracker.ui.glass.GlassBackdrop
import com.jk.expensetracker.ui.glass.GlassColors
import com.jk.expensetracker.ui.glass.LocalGlass
import com.jk.expensetracker.ui.glass.frosted
import com.jk.expensetracker.ui.glass.liquidGlass
import com.jk.expensetracker.ui.theme.Orange
import com.jk.expensetracker.ui.theme.OrangeDeep
import kotlin.math.floor
import kotlin.math.pow

/** A tap target that sinks a little when pressed. */
@Composable
private fun Modifier.press(corner: Dp, enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "press")
    return graphicsLayer { scaleX = scale; scaleY = scale }
        .clip(RoundedCornerShape(corner))
        .clickable(source, androidx.compose.material3.ripple(), enabled = enabled, role = Role.Button, onClick = onClick)
}

private val orangeFill = Brush.verticalGradient(listOf(Color(0xFFF25A14), OrangeDeep))

// ---- buttons ----

/** The one main action on a screen or card. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Box(
        modifier.alpha(if (enabled) 1f else 0.5f).press(26.dp, enabled, onClick).background(orangeFill)
            .frosted(26.dp, Color.Transparent, shadow = false).heightIn(min = 48.dp).padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
}

/** Every other action. */
@Composable
fun GlassButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, trailing: ImageVector? = null) {
    GlassButton(onClick, modifier, side = 14.dp) {
        if (icon != null) { Icon(icon, null, Modifier.size(19.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
        if (trailing != null) { Spacer(Modifier.width(6.dp)); Icon(trailing, null, Modifier.size(17.dp)) }
    }
}

@Composable
fun GlassButton(onClick: () -> Unit, modifier: Modifier = Modifier, side: Dp = 18.dp, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.press(24.dp, onClick = onClick).frosted(24.dp, LocalGlass.current.well, shadow = false)
            .heightIn(min = 48.dp).padding(horizontal = side, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        content = content,
    )
}

/** Text-only action. */
@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary, enabled: Boolean = true) {
    Box(
        modifier.alpha(if (enabled) 1f else 0.45f).press(20.dp, enabled, onClick).heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = color, style = MaterialTheme.typography.titleSmall) }
}

@Composable
fun GlassIconButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(48.dp).frosted(24.dp).press(24.dp, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, Modifier.size(22.dp)) }
}

/** The round orange "+" that floats beside the tab bar. */
@Composable
fun AddButton(backdrop: GlassBackdrop, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(64.dp).liquidGlass(backdrop, 32.dp, tint = Orange.copy(alpha = 0.86f)).press(32.dp, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(XpIcons.Add, "Add entry", Modifier.size(28.dp), tint = Color.White) }
}

// ---- the pill ----

/** Where the pill starts and ends, in slots. The front edge moves first and the back edge catches up, so it stretches like a drop. */
@Composable
private fun liquidSpan(index: Int): Pair<Float, Float> {
    val move = remember { intArrayOf(index, 1) } // last slot, direction
    if (index != move[0]) { move[1] = if (index > move[0]) 1 else -1; move[0] = index }
    val forward = move[1]
    val lead = spring<Float>(dampingRatio = 0.78f, stiffness = 520f)
    val trail = spring<Float>(dampingRatio = 0.86f, stiffness = 210f)
    val start by animateFloatAsState(index.toFloat(), if (forward > 0) trail else lead, label = "start")
    val end by animateFloatAsState(index + 1f, if (forward > 0) lead else trail, label = "end")
    return start to end
}

private fun DrawScope.pill(span: Pair<Float, Float>, slots: Int, g: GlassColors) {
    val w = size.width / slots
    val from = Offset(span.first * w, 0f)
    val box = Size((span.second - span.first) * w, size.height)
    val r = CornerRadius(size.height / 2)
    val line = 1.dp.toPx()
    drawRoundRect(g.thumb, from, box, r)
    drawRoundRect(
        Brush.verticalGradient(listOf(g.rimBright, g.rimDim)),
        from + Offset(line / 2, line / 2), Size(box.width - line, box.height - line), r, style = Stroke(line),
    )
}

/** The tab bar's pill at [at], 1.5 being halfway between the second and third tab. Its front edge runs ahead and its back edge catches up. */
private fun tabSpan(at: Float): Pair<Float, Float> {
    val i = floor(at)
    val t = at - i
    return i + t.pow(1.7f) to i + 2f - (1f - t).pow(1.7f)
}

data class TabItem(val label: String, val icon: ImageVector)

/** Floating glass tab bar. The page scrolls behind it, and the pill goes where the pager goes. Tap a tab, or swipe along the bar. */
@Composable
fun GlassTabBar(tabs: List<TabItem>, pager: PagerState, onSelect: (page: Int, speed: Float) -> Unit, backdrop: GlassBackdrop, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    Row(
        modifier.height(64.dp).liquidGlass(backdrop, 32.dp).padding(5.dp).dragTabs(pager, onSelect).selectableGroup()
            .drawBehind { pill(tabSpan(pager.at), tabs.size, g) },
    ) {
        tabs.forEachIndexed { i, tab ->
            val on = i == pager.currentPage
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(CircleShape)
                    .selectable(on, role = Role.Tab, onClick = { onSelect(i, 0f) }),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                val tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                Icon(tab.icon, null, Modifier.size(22.dp), tint = tint)
                Spacer(Modifier.height(3.dp))
                Text(tab.label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}

/** Pick one of a few. Used for money in/out, time ranges and filters. */
@Composable
fun <T> GlassSwitch(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val at = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val span = liquidSpan(at)
    Row(
        modifier.fillMaxWidth().height(48.dp).frosted(24.dp, g.well, shadow = false).padding(4.dp).selectableGroup()
            .drawBehind { pill(span, options.size, g) },
    ) {
        options.forEachIndexed { i, (value, label) ->
            Box(
                Modifier.weight(1f).fillMaxHeight().clip(CircleShape)
                    .selectable(i == at, role = Role.RadioButton, onClick = { onSelect(value) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (i == at) FontWeight.Bold else FontWeight.Medium,
                    color = if (i == at) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Small choice that can sit in a wrapping row. */
@Composable
fun GlassChip(selected: Boolean, onClick: () -> Unit, label: String, tint: Color = Orange, leading: @Composable () -> Unit = {}) {
    val g = LocalGlass.current
    val corner = RoundedCornerShape(22.dp)
    Row(
        Modifier.height(44.dp).clip(corner)
            .selectable(selected, role = Role.Checkbox, onClick = onClick)
            .frosted(22.dp, if (selected) tint.copy(alpha = if (g.dark) 0.42f else 0.26f) else g.well, shadow = false)
            .drawBehind {
                if (selected) {
                    val w = 1.8.dp.toPx()
                    drawRoundRect(tint, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(size.height / 2), style = Stroke(w))
                }
            }
            .padding(start = 10.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        leading()
        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
    }
}

// ---- input ----

@Composable
fun GlassField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    singleLine: Boolean = true,
) {
    val g = LocalGlass.current
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().frosted(20.dp, g.well, shadow = false),
        placeholder = { Text(label) },
        leadingIcon = if (icon != null) { { Icon(icon, null, Modifier.size(20.dp)) } } else null,
        keyboardOptions = keyboard,
        singleLine = singleLine,
        shape = RoundedCornerShape(20.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            cursorColor = Orange,
        ),
    )
}

/** An amount to type, as big as it deserves. [replace] selects what is there at the start, so typing replaces it. */
@Composable
fun AmountCard(amount: String, symbol: String, error: String?, focus: FocusRequester, label: String? = null, replace: Boolean = false, onChange: (String) -> Unit) {
    var typed by remember { mutableStateOf(TextFieldValue(amount, TextRange(if (replace) 0 else amount.length, amount.length))) }
    if (typed.text != amount) typed = TextFieldValue(amount, TextRange(amount.length))
    SectionCard {
        if (label != null) Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Start) {
            Text(symbol, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(10.dp))
            BasicTextField(
                value = typed,
                onValueChange = { new ->
                    val clean = new.text.filter { it.isDigit() || it == '.' || it == ',' }
                    typed = if (clean == new.text) new else TextFieldValue(clean, TextRange(clean.length))
                    if (clean != amount) onChange(clean)
                },
                modifier = Modifier.weight(1f).focusRequester(focus).semantics { contentDescription = label ?: "Amount" },
                textStyle = MaterialTheme.typography.displayMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                cursorBrush = SolidColor(Orange),
                decorationBox = { field ->
                    if (amount.isEmpty()) Text("0.00", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f))
                    field()
                },
            )
        }
        if (error != null) Text(error, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
fun GlassDialog(
    title: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismiss: String = "Cancel",
    confirmEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(30.dp),
        containerColor = LocalGlass.current.dialog,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            CompositionLocalProvider(
                LocalContentColor provides MaterialTheme.colorScheme.onSurface,
                LocalTextStyle provides MaterialTheme.typography.bodyMedium,
                content = content,
            )
        },
        confirmButton = { QuietButton(confirm, onConfirm, enabled = confirmEnabled) },
        dismissButton = { QuietButton(dismiss, onDismiss, color = MaterialTheme.colorScheme.onSurfaceVariant) },
    )
}
