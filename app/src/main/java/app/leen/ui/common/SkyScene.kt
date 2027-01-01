package app.leen.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import app.leen.ui.LeenColors
import app.leen.ui.LocalIsDark
import app.leen.ui.child.skyHeight
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

/**
 * A quiet sky with the bunny from the app icon on its cloud in the corner:
 * sun by day, moon and stars in dark mode. The bunny hops when tapped.
 */
@Composable
fun SkyScene(modifier: Modifier = Modifier, scale: Float = 1f) {
    val dark = LocalIsDark.current
    val hop = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Canvas(
        modifier.pointerInput(scale) {
            detectTapGestures { tap ->
                val unit = skyHeight(size.width.toFloat(), size.height.toFloat(), scale)
                if (tap.x > size.width - unit * 1.1f && tap.y > size.height - unit) scope.launch {
                    hop.animateTo(1f, tween(170))
                    hop.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
                }
            }
        }
    ) {
        drawRect(
            Brush.linearGradient(
                if (dark) listOf(Color(0xFF0E0A1C), Color(0xFF1B1036), Color(0xFF4B2382))
                else listOf(Color(0xFFCDE9FF), Color(0xFFEAF2FF), Color(0xFFFFE3CC)),
                start = Offset(size.width * 0.25f, 0f),
                end = Offset(size.width, size.height),
            )
        )
        val u = skyHeight(size.width, size.height, scale)
        translate(size.width - u * 1.32f, size.height - u) {
            if (dark) {
                moon(Offset(u * 1.0f, u * 0.27f), u * 0.17f)
                star(Offset(u * 0.62f, u * 0.2f), u * 0.045f, -12f)
                star(Offset(u * 0.36f, u * 0.44f), u * 0.032f, 10f)
                star(Offset(u * 1.22f, u * 0.5f), u * 0.032f, 14f)
                star(Offset(u * 0.1f, u * 0.66f), u * 0.022f, -8f)
            } else {
                sun(Offset(u * 1.0f, u * 0.3f), u * 0.17f)
            }
            cloud(BACK_CLOUD, u, if (dark) Color(0xFF9A7BD6) else Color(0xFFFFFFFF), if (dark) Color(0xFF5B3A9E) else Color(0xFFD9CBF6))
            translate(top = -hop.value * u * 0.13f) { bunny(Offset(u * 0.72f, u * 0.62f), u * 0.5f, dark) }
            cloud(FRONT_CLOUD, u, if (dark) Color(0xFFC9B2F5) else Color(0xFFFFFFFF), if (dark) Color(0xFF6F4CB8) else Color(0xFFCDBDF2))
        }
    }
}

/** Circles as x, y and radius, in units. */
private val BACK_CLOUD = listOf(
    Triple(0.34f, 0.92f, 0.15f), Triple(0.52f, 0.84f, 0.16f), Triple(1.0f, 0.8f, 0.19f), Triple(1.24f, 0.86f, 0.17f), Triple(0.76f, 0.95f, 0.2f),
)
private val FRONT_CLOUD = listOf(
    Triple(0.12f, 1.02f, 0.13f), Triple(0.33f, 1.0f, 0.15f), Triple(0.58f, 0.99f, 0.16f), Triple(0.86f, 0.98f, 0.17f),
    Triple(1.12f, 1.0f, 0.18f), Triple(1.34f, 0.98f, 0.17f),
)

private fun DrawScope.cloud(puffs: List<Triple<Float, Float, Float>>, u: Float, light: Color, shade: Color) {
    val shape = Path()
    puffs.forEach { (x, y, r) ->
        val puff = Path().apply { addOval(Rect(Offset(x * u, y * u), r * u)) }
        shape.op(shape, puff, PathOperation.Union)
    }
    drawPath(shape, Brush.verticalGradient(listOf(light, shade), startY = shape.getBounds().top, endY = u * 1.06f))
    // A soft light on each puff gives the rounded look of the icon.
    clipPath(shape) {
        puffs.forEach { (x, y, r) ->
            val spot = Offset((x - r * 0.2f) * u, (y - r * 0.45f) * u)
            drawCircle(Brush.radialGradient(listOf(light.copy(alpha = 0.9f), light.copy(alpha = 0f)), spot, r * u * 0.9f), r * u * 0.9f, spot)
        }
    }
}

/** Seen from behind, as in the icon. All sizes are fractions of [h], its height. */
private fun DrawScope.bunny(center: Offset, h: Float, dark: Boolean) {
    val light = if (dark) Color(0xFFF3EAFB) else Color(0xFFFFF8F3)
    val shade = if (dark) Color(0xFFB9A3D6) else Color(0xFFE3CBC3)
    fun part(x: Float, y: Float, rx: Float, ry: Float, angle: Float = 0f, rim: Color = shade) {
        val middle = center + Offset(x * h, y * h)
        rotate(angle, middle) {
            drawOval(
                Brush.radialGradient(
                    0f to light, 0.55f to light, 1f to rim,
                    center = middle + Offset(-rx * h * 0.25f, -ry * h * 0.35f),
                    radius = maxOf(rx, ry) * h * 1.5f,
                ),
                topLeft = middle - Offset(rx * h, ry * h),
                size = Size(rx * 2 * h, ry * 2 * h),
            )
        }
    }
    // By day a shaded foot would cut the ears off from the head.
    val earRim = if (dark) shade else light
    part(-0.12f, -0.42f, 0.075f, 0.2f, -8f, earRim)
    part(0.14f, -0.4f, 0.075f, 0.2f, 24f, earRim)
    part(0.0f, 0.38f, 0.27f, 0.28f)
    // The red scarf shows between head and body.
    val scarf = center + Offset(0f, 0.14f * h)
    drawOval(LeenColors.Heart, scarf - Offset(0.17f * h, 0.055f * h), Size(0.34f * h, 0.11f * h))
    rotate(38f, scarf + Offset(0.15f * h, 0.02f * h)) {
        drawOval(Color(0xFFE8454F), scarf + Offset(0.13f * h, -0.03f * h), Size(0.17f * h, 0.085f * h))
    }
    part(0f, -0.07f, 0.24f, 0.215f)
    part(0.02f, 0.47f, 0.085f, 0.08f)
}

private fun DrawScope.sun(center: Offset, radius: Float) {
    drawCircle(Brush.radialGradient(listOf(Color(0x99FFE27A), Color(0x00FFE27A)), center, radius * 2.4f), radius * 2.4f, center)
    val spot = center - Offset(radius * 0.3f, radius * 0.35f)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE873), LeenColors.Star, Color(0xFFFFB31F)), spot, radius * 1.6f), radius, center)
}

private fun DrawScope.moon(center: Offset, radius: Float) {
    drawCircle(Brush.radialGradient(listOf(Color(0x66FFE9A6), Color(0x00FFE9A6)), center, radius * 2.3f), radius * 2.3f, center)
    val full = Path().apply { addOval(Rect(center, radius)) }
    val bite = Path().apply { addOval(Rect(center + Offset(radius * 0.5f, -radius * 0.28f), radius * 0.82f)) }
    val crescent = Path().apply { op(full, bite, PathOperation.Difference) }
    drawPath(crescent, Brush.linearGradient(listOf(Color(0xFFFFF0B8), LeenColors.Star), center - Offset(radius, radius), center + Offset(radius, radius)))
}

/** The puffy star of the icon: a plain star whose thick round outline softens the points. */
fun DrawScope.star(center: Offset, radius: Float, angle: Float = 0f) {
    val path = Path()
    repeat(10) { i ->
        val reach = if (i % 2 == 0) radius else radius * 0.58f
        val turn = -PI / 2 + i * PI / 5
        val x = center.x + (cos(turn) * reach).toFloat()
        val y = center.y + (sin(turn) * reach).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    val fill = Brush.verticalGradient(listOf(Color(0xFFFFE65C), LeenColors.Star), center.y - radius, center.y + radius)
    rotate(angle, center) {
        drawPath(path, fill)
        drawPath(path, fill, style = Stroke(radius * 0.5f, join = StrokeJoin.Round))
    }
}
