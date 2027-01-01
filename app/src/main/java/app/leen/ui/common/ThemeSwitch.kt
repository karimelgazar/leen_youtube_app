package app.leen.ui.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.leen.ui.LeenColors

/** A big switch a small child can read: moon on the left for dark, sun on the right for light. */
@Composable
fun ThemeSwitch(dark: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val place by animateFloatAsState(if (dark) 0f else 1f, spring(0.7f, Spring.StiffnessMediumLow))
    val track by animateColorAsState(if (dark) Color(0xFF3A2A78) else Color(0xFF8ED2FB))
    Canvas(
        modifier.size(184.dp, 80.dp).clip(CircleShape)
            .toggleable(dark, role = Role.Switch, onValueChange = onChange)
            .semantics { contentDescription = "Dark mode" }
    ) {
        drawRoundRect(track, cornerRadius = CornerRadius(size.height / 2))
        val r = size.height / 2
        val left = Offset(r, r)
        val right = Offset(size.width - r, r)
        // The one that is off waits, faded, at its own end.
        moon(left, r * 0.42f, Color.White.copy(alpha = 0.55f * place.coerceIn(0f, 1f)))
        drawSun(right, r * 0.34f, Color.White.copy(alpha = 0.55f * (1 - place).coerceIn(0f, 1f)))
        val knob = Offset(left.x + (right.x - left.x) * place, r)
        drawCircle(Color.White, r * 0.86f, knob)
        rotate(place * 180f, knob) {
            if (place > 0.5f) drawSun(knob, r * 0.38f, Color(0xFFFFB800))
            else moon(knob, r * 0.5f, LeenColors.Grape)
        }
    }
}

internal fun DrawScope.drawSun(center: Offset, radius: Float, color: Color) {
    drawCircle(color, radius * 0.8f, center)
    repeat(8) { i ->
        rotate(i * 45f, center) {
            drawLine(color, center - Offset(0f, radius * 1.15f), center - Offset(0f, radius * 1.5f), radius * 0.3f, StrokeCap.Round)
        }
    }
}

private fun DrawScope.moon(center: Offset, radius: Float, color: Color) {
    val full = Path().apply { addOval(Rect(center, radius)) }
    val bite = Path().apply { addOval(Rect(center + Offset(radius * 0.5f, -radius * 0.3f), radius * 0.85f)) }
    drawPath(Path().apply { op(full, bite, PathOperation.Difference) }, color)
}
