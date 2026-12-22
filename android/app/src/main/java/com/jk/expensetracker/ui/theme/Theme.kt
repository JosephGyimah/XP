package com.jk.expensetracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.jk.expensetracker.ui.glass.DarkGlass
import com.jk.expensetracker.ui.glass.LightGlass
import com.jk.expensetracker.ui.glass.LocalGlass

/** Same look as the web version: glass over warm and cool light, orange accent. Glass colours are in GlassColors.kt. */
val Orange = Color(0xFFFF4F00)

/** Top and bottom of orange buttons and liquid fills. */
val OrangeLight = Color(0xFFFF7A33)
val OrangeDeep = Color(0xFFE24500)

private val Light = lightColorScheme(
    primary = Color(0xFFC23A00),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCCD),
    onPrimaryContainer = Color(0xFF3A0F00),
    secondary = Color(0xFFC23A00),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDCCD),
    onSecondaryContainer = Color(0xFF3A0F00),
    tertiary = Color(0xFF076B42),
    background = Color(0xFFEDEFF2),
    onBackground = Color(0xFF0C0D0F),
    surface = Color(0xFFF6F6F8),
    onSurface = Color(0xFF0C0D0F),
    surfaceVariant = Color(0xFFDDDFE2),
    onSurfaceVariant = Color(0xFF484C54),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF9F9FA),
    surfaceContainer = Color(0xFFF6F6F8),
    surfaceContainerHigh = Color(0xFFF3F4F6),
    surfaceContainerHighest = Color(0xFFE6E8EB),
    outline = Color(0xFF9A9EA6),
    outlineVariant = Color(0x1F0C0D0F),
    error = Color(0xFFB3261E),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFFF8A55),
    onPrimary = Color(0xFF141517),
    primaryContainer = Color(0xFF5A2410),
    onPrimaryContainer = Color(0xFFFFDCCD),
    secondary = Color(0xFFFF8A55),
    onSecondary = Color(0xFF141517),
    secondaryContainer = Color(0xFF5A2410),
    onSecondaryContainer = Color(0xFFFFDCCD),
    tertiary = Color(0xFF5FE0AA),
    background = Color(0xFF0C0D10),
    onBackground = Color(0xFFF3F3F5),
    surface = Color(0xFF1E2024),
    onSurface = Color(0xFFF3F3F5),
    surfaceVariant = Color(0xFF2A2C30),
    onSurfaceVariant = Color(0xFFB9BDC5),
    surfaceContainerLowest = Color(0xFF0F1012),
    surfaceContainerLow = Color(0xFF1D1F22),
    surfaceContainer = Color(0xFF202226),
    surfaceContainerHigh = Color(0xFF25282C),
    surfaceContainerHighest = Color(0xFF2E3136),
    outline = Color(0xFF6B7078),
    outlineVariant = Color(0x24FFFFFF),
    error = Color(0xFFFFB4AB),
)

/** Figures line up in columns ("tnum") and big text sits a little tighter. */
private fun style(size: Int, line: Int, weight: FontWeight, spacing: Double = 0.0) =
    TextStyle(fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = spacing.sp, fontFeatureSettings = "tnum")

private val Type = Typography(
    displayMedium = style(46, 52, FontWeight.Bold, -1.4),
    displaySmall = style(36, 42, FontWeight.Bold, -1.0),
    headlineLarge = style(34, 40, FontWeight.Bold, -0.8),
    headlineSmall = style(26, 32, FontWeight.Bold, -0.5),
    titleLarge = style(21, 27, FontWeight.SemiBold, -0.3),
    titleMedium = style(17, 23, FontWeight.SemiBold, -0.1),
    titleSmall = style(15, 20, FontWeight.SemiBold),
    bodyLarge = style(16, 23, FontWeight.Normal),
    bodyMedium = style(15, 21, FontWeight.Normal),
    bodySmall = style(13, 18, FontWeight.Normal),
    labelLarge = style(15, 20, FontWeight.SemiBold),
    labelMedium = style(13, 17, FontWeight.Medium),
    labelSmall = style(11, 14, FontWeight.Medium),
)

@Composable
fun ExpenseTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val colors = if (dark) Dark else Light
    MaterialTheme(colorScheme = colors, typography = Type) {
        CompositionLocalProvider(
            LocalGlass provides if (dark) DarkGlass else LightGlass,
            LocalContentColor provides colors.onBackground,
            content = content,
        )
    }
}

/** Green for money in. */
@Composable
fun incomeColor(): Color = MaterialTheme.colorScheme.tertiary

/** Orange for over budget / warnings. */
@Composable
fun warnColor(): Color = MaterialTheme.colorScheme.secondary
