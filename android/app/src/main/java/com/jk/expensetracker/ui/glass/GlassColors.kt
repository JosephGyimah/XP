package com.jk.expensetracker.ui.glass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** One soft patch of colour in the wallpaper. Position and radius are fractions of the screen. */
@Immutable
data class Glow(val color: Color, val x: Float, val y: Float, val radius: Float)

/** Everything the glass needs besides the Material colours. Change the look of the app here. */
@Immutable
data class GlassColors(
    val dark: Boolean,
    val base: Color,
    val glows: List<Glow>,
    /** Card fill, top and bottom. */
    val fillTop: Color,
    val fillBottom: Color,
    val rimBright: Color,
    val rimDim: Color,
    val shadow: Color,
    /** Tint over the blurred page in floating controls. */
    val chrome: Color,
    /** Fields, tracks and unselected chips inside a card. */
    val well: Color,
    /** The moving pill in tab bars and switches. */
    val thumb: Color,
    val dialog: Color,
)

val LightGlass = GlassColors(
    dark = false,
    base = Color(0xFFEDEFF2),
    glows = listOf(
        Glow(Color(0xFFFFA477), 1.02f, 0.04f, 0.62f),
        Glow(Color(0xFF9DBDE8), -0.08f, 0.30f, 0.66f),
        Glow(Color(0xFFFFD3B0), 0.95f, 0.62f, 0.60f),
        Glow(Color(0xFFB4CBE9), 0.15f, 1.00f, 0.62f),
    ),
    fillTop = Color.White.copy(alpha = 0.70f),
    fillBottom = Color.White.copy(alpha = 0.48f),
    rimBright = Color.White,
    rimDim = Color.White.copy(alpha = 0.45f),
    shadow = Color(0xFF26344A).copy(alpha = 0.13f),
    chrome = Color.White.copy(alpha = 0.46f),
    well = Color(0xFF0C0D0F).copy(alpha = 0.06f),
    thumb = Color.White.copy(alpha = 0.82f),
    dialog = Color(0xFFF6F6F8),
)

val DarkGlass = GlassColors(
    dark = true,
    base = Color(0xFF0C0D10),
    glows = listOf(
        Glow(Color(0xFF8C3208), 1.05f, 0.02f, 0.66f),
        Glow(Color(0xFF1C4377), -0.10f, 0.32f, 0.70f),
        Glow(Color(0xFF5E260C), 1.00f, 0.66f, 0.58f),
        Glow(Color(0xFF17355E), 0.10f, 1.02f, 0.66f),
    ),
    fillTop = Color.White.copy(alpha = 0.13f),
    fillBottom = Color.White.copy(alpha = 0.06f),
    rimBright = Color.White.copy(alpha = 0.42f),
    rimDim = Color.White.copy(alpha = 0.08f),
    shadow = Color.Black.copy(alpha = 0.34f),
    chrome = Color(0xFF15171B).copy(alpha = 0.52f),
    well = Color.White.copy(alpha = 0.09f),
    thumb = Color.White.copy(alpha = 0.17f),
    dialog = Color(0xFF1E2024),
)

val LocalGlass = staticCompositionLocalOf { LightGlass }

/** The coloured light behind every screen. It is what the glass has to show. */
@Composable
fun Wallpaper(modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    Canvas(modifier.fillMaxSize()) {
        drawRect(g.base)
        g.glows.forEach { glow ->
            val centre = Offset(size.width * glow.x, size.height * glow.y)
            val radius = size.maxDimension * glow.radius
            drawRect(
                Brush.radialGradient(
                    0f to glow.color, 0.45f to glow.color.copy(alpha = 0.45f), 1f to glow.color.copy(alpha = 0f),
                    center = centre, radius = radius,
                ),
            )
        }
    }
}
