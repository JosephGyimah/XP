package com.jk.expensetracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Same look as the web version: aluminium and black, orange accent. */
val Orange = Color(0xFFFF4F00)

private val Light = lightColorScheme(
    primary = Color(0xFF0C0D0F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCCD),
    onPrimaryContainer = Color(0xFF3A0F00),
    secondary = Orange,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDCCD),
    onSecondaryContainer = Color(0xFF3A0F00),
    tertiary = Color(0xFF087347),
    background = Color(0xFFE9EAEC),
    onBackground = Color(0xFF0C0D0F),
    surface = Color(0xFFE9EAEC),
    onSurface = Color(0xFF0C0D0F),
    surfaceVariant = Color(0xFFDDDFE2),
    onSurfaceVariant = Color(0xFF575B62),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F7F8),
    surfaceContainer = Color(0xFFF2F2F4),
    surfaceContainerHigh = Color(0xFFEDEEF0),
    surfaceContainerHighest = Color(0xFFE2E3E6),
    outline = Color(0xFFC7C9CD),
    outlineVariant = Color(0xFFD6D8DB),
    error = Color(0xFFC23A00),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFEDEDEF),
    onPrimary = Color(0xFF141517),
    primaryContainer = Color(0xFF5A2410),
    onPrimaryContainer = Color(0xFFFFDCCD),
    secondary = Color(0xFFFF7F45),
    onSecondary = Color(0xFF141517),
    secondaryContainer = Color(0xFF5A2410),
    onSecondaryContainer = Color(0xFFFFDCCD),
    tertiary = Color(0xFF4FD39B),
    background = Color(0xFF141517),
    onBackground = Color(0xFFEDEDEF),
    surface = Color(0xFF141517),
    onSurface = Color(0xFFEDEDEF),
    surfaceVariant = Color(0xFF2A2C30),
    onSurfaceVariant = Color(0xFFA0A4AB),
    surfaceContainerLowest = Color(0xFF0F1012),
    surfaceContainerLow = Color(0xFF1D1F22),
    surfaceContainer = Color(0xFF202226),
    surfaceContainerHigh = Color(0xFF25282C),
    surfaceContainerHighest = Color(0xFF2E3136),
    outline = Color(0xFF34373C),
    outlineVariant = Color(0xFF2A2C30),
    error = Color(0xFFFF7F45),
)

@Composable
fun ExpenseTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}

/** Green for money in. */
@Composable
fun incomeColor(): Color = MaterialTheme.colorScheme.tertiary

/** Orange for over budget / warnings. */
@Composable
fun warnColor(): Color = if (isSystemInDarkTheme()) Color(0xFFFF7F45) else Color(0xFFC23A00)
