package com.jk.expensetracker.ui.glass

import android.graphics.BlurMaskFilter
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toIntSize

/*
 * The app's glass. Two kinds:
 *   frosted()      cards and buttons that sit in the page: see-through fill, bright rim, soft shadow. Cheap.
 *   liquidGlass()  controls that float over the page (tab bar, add button): shows the real page behind it,
 *                  blurred, with the edges bending the light like a lens.
 *
 * Bending needs Android 13, blur needs Android 12. Older phones get a plain tinted surface.
 */

/** A live picture of the page. Fill it with [glassSource], look through it with [liquidGlass]. */
@Stable
class GlassBackdrop internal constructor(internal val layer: GraphicsLayer) {
    internal var origin by mutableStateOf(Offset.Zero)
    internal var frame by mutableIntStateOf(0)

    /** Reads whatever else moves the page, such as the pager when a tap moves it. Glass redraws when that changes. */
    internal var moves: () -> Unit = {}

    /** Redraws the glass while the page behind it scrolls. */
    internal val watcher = object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (consumed != Offset.Zero) frame++
            return Offset.Zero
        }
    }
}

@Composable
fun rememberGlassBackdrop(): GlassBackdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassBackdrop(layer) }
}

/** Marks the content that glass will show. Glass must be drawn outside this content, not inside it. */
fun Modifier.glassSource(backdrop: GlassBackdrop): Modifier = this
    .nestedScroll(backdrop.watcher)
    .onGloballyPositioned { backdrop.origin = it.positionInRoot() }
    .drawWithContent {
        backdrop.layer.record { this@drawWithContent.drawContent() }
        drawLayer(backdrop.layer)
    }

/** See-through surface for cards, fields and buttons in the page. */
@Composable
fun Modifier.frosted(corner: Dp, fill: Color? = null, shadow: Boolean = true): Modifier {
    val g = LocalGlass.current
    return drawWithCache {
        val r = corner.toPx().coerceAtMost(size.minDimension / 2)
        val body = if (fill != null) Brush.verticalGradient(listOf(fill, fill)) else Brush.verticalGradient(listOf(g.fillTop, g.fillBottom))
        val rim = rimBrush(g, size)
        val drop = if (shadow) DropShadow(size, r, g.shadow, 14.dp.toPx(), 6.dp.toPx()) else null
        onDrawBehind {
            drop?.draw(this)
            drawRoundRect(body, cornerRadius = CornerRadius(r))
            drawRim(rim, r)
        }
    }
}

/** Real glass over [backdrop]: blurred page, bent edges, bright rim. */
@Composable
fun Modifier.liquidGlass(
    backdrop: GlassBackdrop,
    corner: Dp,
    tint: Color = LocalGlass.current.chrome,
    blur: Dp = 7.dp,
    lens: Dp = 20.dp,
    bend: Dp = 30.dp,
): Modifier {
    val g = LocalGlass.current
    val layer = rememberGraphicsLayer()
    val effects = remember(blur, lens, bend, corner) { EffectCache() }
    var origin by remember { mutableStateOf(Offset.Zero) }
    return this
        .onGloballyPositioned { origin = it.positionInRoot() }
        .drawWithCache {
            val r = corner.toPx().coerceAtMost(size.minDimension / 2)
            val drop = DropShadow(size, r, g.shadow, 20.dp.toPx(), 8.dp.toPx())
            onDrawBehind { drop.draw(this) }
        }
        .drawBehind {
            val r = corner.toPx().coerceAtMost(size.minDimension / 2)
            val glass = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r))) }
            if (Build.VERSION.SDK_INT >= 31) {
                backdrop.frame // read, so scrolling behind the glass redraws it
                backdrop.moves()
                val shift = backdrop.origin - origin
                layer.record(size.toIntSize()) {
                    translate(shift.x, shift.y) { drawLayer(backdrop.layer) }
                }
                layer.renderEffect = effects.get(size, r, blur.toPx(), lens.toPx(), bend.toPx())
                clipPath(glass) { drawLayer(layer) }
                drawPath(glass, tint)
            } else {
                drawPath(glass, tint.copy(alpha = 0.94f))
            }
            drawPath(glass, Brush.verticalGradient(0f to g.rimBright.copy(alpha = g.rimBright.alpha * 0.28f), 0.45f to Color.Transparent))
            drawRim(rimBrush(g, size), r)
        }
}

/** Light comes from the top left: bright there, fading, then a weaker glint at the bottom right. */
private fun rimBrush(g: GlassColors, size: Size) = Brush.linearGradient(
    0f to g.rimBright, 0.35f to g.rimDim, 0.7f to g.rimDim, 1f to g.rimBright.copy(alpha = g.rimBright.alpha * 0.55f),
    start = Offset.Zero, end = Offset(size.width, size.height),
)

private fun DrawScope.drawRim(brush: Brush, r: Float) {
    val w = 1.dp.toPx()
    drawRoundRect(
        brush, topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w),
        cornerRadius = CornerRadius((r - w / 2).coerceAtLeast(0f)), style = Stroke(w),
    )
}

/** Shadow drawn only outside the shape, so it doesn't dirty the see-through fill. */
private class DropShadow(private val size: Size, private val r: Float, color: Color, blur: Float, private val dy: Float) {
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color.toArgb()
        maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
    }
    private val shape = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r))) }

    fun draw(scope: DrawScope) = with(scope) {
        clipPath(shape, ClipOp.Difference) {
            drawIntoCanvas { it.nativeCanvas.drawRoundRect(0f, dy, size.width, size.height + dy, r, r, paint) }
        }
    }
}

/** Keeps the blur and lens for one size, so they aren't rebuilt on every frame. */
private class EffectCache {
    private var size = Size.Unspecified
    private var effect: androidx.compose.ui.graphics.RenderEffect? = null

    @RequiresApi(31)
    fun get(size: Size, r: Float, blur: Float, lens: Float, bend: Float): androidx.compose.ui.graphics.RenderEffect {
        effect?.let { if (this.size == size) return it }
        val soft = RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP)
        val built = if (Build.VERSION.SDK_INT >= 33) withLens(soft, size, r, lens, bend) else soft
        this.size = size
        return built.asComposeRenderEffect().also { effect = it }
    }

    @RequiresApi(33)
    private fun withLens(soft: RenderEffect, size: Size, r: Float, lens: Float, bend: Float): RenderEffect {
        val shader = RuntimeShader(LENS).apply {
            setFloatUniform("size", size.width, size.height)
            setFloatUniform("radius", r)
            setFloatUniform("lens", lens)
            setFloatUniform("bend", bend)
        }
        return RenderEffect.createChainEffect(RenderEffect.createRuntimeShaderEffect(shader, "content"), soft)
    }
}

/**
 * Bends the page near the edge of a rounded shape, as a thick piece of glass would.
 * lens = how far in from the edge the curve starts, bend = how far the light is moved at the very edge.
 * Red and blue bend by slightly different amounts, which gives the faint colour fringe.
 */
private const val LENS = """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float lens;
uniform float bend;

float edge(float2 p, float2 h) {
    float2 q = abs(p) - h + radius;
    return min(max(q.x, q.y), 0.0) + length(max(q, float2(0.0))) - radius;
}

half4 main(float2 xy) {
    float2 h = size * 0.5;
    float2 p = xy - h;
    float d = min(edge(p, h), 0.0);
    float t = clamp(1.0 + d / lens, 0.0, 1.0);
    float k = 1.0 - sqrt(max(1.0 - t * t, 0.0));
    float2 n = float2(edge(p + float2(1.0, 0.0), h) - edge(p - float2(1.0, 0.0), h),
                      edge(p + float2(0.0, 1.0), h) - edge(p - float2(0.0, 1.0), h));
    n = n / max(length(n), 0.001);
    float2 off = n * k * bend;
    half4 c = content.eval(xy - off);
    c.r = content.eval(xy - off * 1.14).r;
    c.b = content.eval(xy - off * 0.86).b;
    half grey = dot(c.rgb, half3(0.299, 0.587, 0.114));
    c.rgb = clamp(mix(half3(grey), c.rgb, 1.35), half3(0.0), half3(c.a));
    float glint = pow(abs(dot(n, float2(-0.6, -0.8))), 3.0) * k;
    c.rgb = min(c.rgb + half3(glint * 0.22) * c.a, half3(c.a));
    return c;
}
"""
