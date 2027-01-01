package app.leen.ui.parent

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.leen.data.Framing
import kotlin.math.roundToInt

/** Drag and pinch a photo until the face sits in the circle. */
@Composable
fun FramePhoto(photo: Bitmap, onDone: (Framing) -> Unit, onClose: () -> Unit) {
    var framing by remember(photo) { mutableStateOf(Framing()) }
    val image = remember(photo) { photo.asImageBitmap() }

    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        Column(
            Modifier.fillMaxSize().background(Color(0xFF0B0912)).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Put the face in the circle", style = MaterialTheme.typography.headlineSmall, color = Color.White)
            Canvas(
                Modifier.weight(1f).fillMaxWidth().clipToBounds()
                    .semantics { contentDescription = "Photo to frame" }
                    .pointerInput(photo) {
                        detectTransformGestures { fingers, pan, zoom, _ ->
                            val window = windowSize(size.width.toFloat(), size.height.toFloat())
                            val old = framing
                            val newZoom = (old.zoom * zoom).coerceIn(1f, Framing.MAX_ZOOM)
                            val grow = newZoom / old.zoom
                            // The spot between the fingers stays between the fingers.
                            val fx = (fingers.x - size.width / 2f) / window
                            val fy = (fingers.y - size.height / 2f) / window
                            framing = Framing(
                                newZoom,
                                fx - (fx - old.x) * grow + pan.x / window,
                                fy - (fy - old.y) * grow + pan.y / window,
                            ).within(photo.width, photo.height)
                        }
                    }
            ) {
                val window = windowSize(size.width, size.height)
                val scale = window / minOf(photo.width, photo.height) * framing.zoom
                val shown = IntSize((photo.width * scale).roundToInt(), (photo.height * scale).roundToInt())
                val middle = center + Offset(framing.x, framing.y) * window
                drawImage(
                    image,
                    dstOffset = IntOffset((middle.x - shown.width / 2f).roundToInt(), (middle.y - shown.height / 2f).roundToInt()),
                    dstSize = shown,
                    filterQuality = FilterQuality.Medium,
                )
                val circle = Path().apply { addOval(Rect(center, window / 2)) }
                clipPath(circle, ClipOp.Difference) { drawRect(Color.Black.copy(alpha = 0.62f)) }
                drawCircle(Color.White, window / 2, style = Stroke(4.dp.toPx()))
            }
            Row(
                Modifier.widthIn(max = 560.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text("Zoom", color = Color.White, style = MaterialTheme.typography.titleMedium)
                Slider(
                    framing.zoom,
                    { zoom ->
                        val grow = zoom / framing.zoom
                        framing = Framing(zoom, framing.x * grow, framing.y * grow).within(photo.width, photo.height)
                    },
                    Modifier.weight(1f).semantics { contentDescription = "Zoom" },
                    valueRange = 1f..Framing.MAX_ZOOM,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                TextButton(onClose, Modifier.height(52.dp)) { Text("Cancel", color = Color.White) }
                Button({ onDone(framing) }, Modifier.height(52.dp)) { Text("Use this picture") }
            }
        }
    }
}

private fun windowSize(width: Float, height: Float) = minOf(width, height) * 0.9f
