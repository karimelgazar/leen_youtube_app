package app.leen.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import app.leen.ui.LeenColors
import kotlin.math.cos
import kotlin.math.sin

/** Sunrise over hills and palms: the backdrop of the welcome and profile screens. */
@Composable
fun SunriseScene(modifier: Modifier = Modifier) {
    val rise = remember { Animatable(0f) }
    LaunchedEffect(Unit) { rise.animateTo(1f, tween(1400, easing = FastOutSlowInEasing)) }
    Canvas(modifier) {
        drawRect(
            Brush.verticalGradient(
                0f to Color(0xFF0F4450),
                0.45f to Color(0xFF2C8C99),
                0.72f to Color(0xFFF6B27A),
                1f to Color(0xFFFFD98A),
            )
        )
        val sun = Offset(size.width * 0.5f, size.height * (0.98f - 0.24f * rise.value))
        val radius = size.minDimension * 0.17f
        drawCircle(Color(0x33FFE7A8), radius * 1.75f, sun)
        drawCircle(Color(0x55FFE7A8), radius * 1.35f, sun)
        drawCircle(LeenColors.Sun, radius, sun)

        hill(0.76f, 0.05f, 0.6f, Color(0xFF6DB58B))
        palm(0.13f, 0.79f, 0.25f, 0.03f, Color(0xFF2F7D5B))
        palm(0.88f, 0.77f, 0.29f, -0.035f, Color(0xFF2F7D5B))
        hill(0.84f, 0.045f, 2.4f, Color(0xFF3F9468))
        palm(0.05f, 0.92f, 0.4f, 0.05f, LeenColors.Palm)
        palm(0.95f, 0.94f, 0.34f, -0.05f, LeenColors.Palm)
        hill(0.93f, 0.03f, 4.1f, LeenColors.Palm)
    }
}

private fun DrawScope.hill(top: Float, swell: Float, phase: Float, color: Color) {
    val path = Path().apply {
        moveTo(0f, size.height)
        for (step in 0..48) {
            val x = step / 48f
            lineTo(x * size.width, size.height * (top + swell * sin(x * 6.2f + phase)))
        }
        lineTo(size.width, size.height)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.palm(x: Float, base: Float, height: Float, lean: Float, color: Color) {
    val foot = Offset(size.width * x, size.height * base)
    val crown = Offset(size.width * (x + lean), size.height * (base - height))
    val thick = size.height * height * 0.055f
    val trunk = Path().apply {
        moveTo(foot.x, foot.y)
        quadraticTo(foot.x, (foot.y + crown.y) / 2, crown.x, crown.y)
    }
    drawPath(trunk, color, style = Stroke(thick, cap = StrokeCap.Round))
    val reach = size.height * height * 0.46f
    for (angle in listOf(-172f, -142f, -112f, -70f, -40f, -10f, 14f, 166f)) {
        val radians = Math.toRadians(angle.toDouble())
        val dx = cos(radians).toFloat()
        val dy = sin(radians).toFloat()
        val tip = Offset(crown.x + dx * reach, crown.y + dy * reach * 0.55f + reach * 0.3f)
        val bend = Offset(crown.x + dx * reach * 0.6f, crown.y + dy * reach * 0.75f - reach * 0.12f)
        val leaf = Path().apply {
            moveTo(crown.x, crown.y)
            quadraticTo(bend.x, bend.y, tip.x, tip.y)
            quadraticTo(bend.x, bend.y + reach * 0.22f, crown.x, crown.y)
            close()
        }
        drawPath(leaf, color)
    }
}
