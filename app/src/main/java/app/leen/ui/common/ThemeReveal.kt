package app.leen.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import kotlin.math.hypot

/** Uncovers the new theme as a growing circle, over a picture of the old one. */
class ThemeReveal(internal val layer: GraphicsLayer) {
    internal var before by mutableStateOf<ImageBitmap?>(null)
    internal var origin = Offset.Zero
    internal val progress = Animatable(0f)

    suspend fun run(from: Offset, change: () -> Unit) {
        if (before != null) return // still animating
        origin = from
        progress.snapTo(0f)
        before = layer.toImageBitmap()
        try {
            change()
            repeat(2) { withFrameNanos {} } // let the new theme draw first
            progress.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        } finally {
            before = null
        }
    }
}

@Composable
fun rememberThemeReveal(): ThemeReveal {
    val layer = rememberGraphicsLayer()
    return remember(layer) { ThemeReveal(layer) }
}

@Composable
fun ThemeRevealBox(reveal: ThemeReveal, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) = Box(
    modifier.drawWithContent {
        reveal.layer.record { this@drawWithContent.drawContent() }
        drawLayer(reveal.layer)
        reveal.before?.let { old ->
            val from = reveal.origin
            val farthest = hypot(maxOf(from.x, size.width - from.x), maxOf(from.y, size.height - from.y))
            val circle = Path().apply { addOval(Rect(from, farthest * reveal.progress.value)) }
            clipPath(circle, ClipOp.Difference) { drawImage(old) }
        }
    }.background(MaterialTheme.colorScheme.background), // after drawing, so it is part of the picture
    content = content,
)
