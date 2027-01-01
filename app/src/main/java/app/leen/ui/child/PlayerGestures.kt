package app.leen.ui.child

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.leen.ui.LeenColors
import app.leen.ui.common.drawSun
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val JUMP_SECONDS = 10
const val JUMP_NOTICE_MS = 900L

/** The part of the screen's height a finger must go down to close the video. */
private const val CLOSING_PULL = 0.22f

private enum class Level { VOLUME, BRIGHTNESS }

/**
 * Takes every touch over the video, with YouTube's gestures: tap for the buttons,
 * double-tap a side to jump, and swipe up or down for brightness (left third) and
 * volume (right third). Swiping down the middle third pulls the video away:
 * [onPull] gets how far, from 0 to 1, and [onPullEnd] whether that was far enough.
 */
@Composable
fun PlayerGestures(
    canSwipe: Boolean,
    jumped: Int,
    onTap: () -> Unit,
    onJump: (Int) -> Unit,
    onPull: (Float) -> Unit,
    onPullEnd: (close: Boolean) -> Unit,
) {
    val volume = rememberVolume()
    val brightness = rememberBrightness()
    val scope = rememberCoroutineScope()
    val tap by rememberUpdatedState(onTap)
    val jump by rememberUpdatedState(onJump)
    val pull by rememberUpdatedState(onPull)
    val pullEnd by rememberUpdatedState(onPullEnd)
    val jumping by rememberUpdatedState(jumped != 0)
    var level by remember { mutableStateOf<Level?>(null) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(level, dragging) { if (!dragging) { delay(JUMP_NOTICE_MS); level = null } }

    Box(
        Modifier.fillMaxSize().pointerInput(canSwipe) {
            var lastSide = 0
            var lastTap = 0L
            var single: Job? = null
            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()
                // Swipes from the very edge belong to Android, such as the one for Home.
                val edge = 40.dp.toPx()
                val mayDrag = down.position.y in edge..size.height - edge
                // -1 is the left third, 0 the middle and 1 the right.
                val side = (down.position.x * 3 / size.width).toInt().coerceIn(0, 2) - 1
                val control = if (side > 0) volume else brightness
                var moved = false
                var pulling = false
                var pulled = 0f
                var from = 0f
                var fromY = 0f
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    change.consume()
                    val dx = change.position.x - down.position.x
                    val dy = change.position.y - down.position.y
                    if (!moved && maxOf(abs(dx), abs(dy)) > viewConfiguration.touchSlop) {
                        moved = true
                        fromY = change.position.y
                        if (!mayDrag || abs(dy) <= abs(dx)) Unit
                        else if (side == 0) pulling = dy > 0
                        else if (canSwipe) {
                            from = control.read()
                            level = if (side > 0) Level.VOLUME else Level.BRIGHTNESS
                            dragging = true
                        }
                    }
                    if (pulling) {
                        pulled = ((change.position.y - fromY) / size.height).coerceIn(0f, 1f)
                        pull(pulled)
                    }
                    if (dragging) control.set((from + (fromY - change.position.y) / (size.height * 0.7f)).coerceIn(0f, 1f))
                    if (!change.pressed) break
                }
                dragging = false
                if (pulling) pullEnd(pulled > CLOSING_PULL)
                if (moved) return@awaitEachGesture

                val now = System.currentTimeMillis()
                // After a double tap, every further tap jumps again.
                val wait = if (jumping) JUMP_NOTICE_MS else viewConfiguration.doubleTapTimeoutMillis
                if (side != 0 && side == lastSide && now - lastTap < wait) {
                    single?.cancel()
                    jump(side * JUMP_SECONDS)
                } else {
                    single?.cancel()
                    single = scope.launch {
                        if (side != 0) delay(viewConfiguration.doubleTapTimeoutMillis)
                        tap()
                    }
                }
                lastSide = side
                lastTap = now
            }
        }
    ) {
        Notice(level != null, Alignment.TopCenter) {
            val shown = remember { mutableStateOf(level) }
            if (level != null) shown.value = level
            val isVolume = shown.value == Level.VOLUME
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Canvas(Modifier.size(40.dp)) {
                    if (isVolume) speaker(volume.value > 0f) else drawSun(center, size.width * 0.33f, LeenColors.Star)
                }
                Box(Modifier.size(240.dp, 14.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f))) {
                    val amount = if (isVolume) volume.value else brightness.value
                    Box(Modifier.fillMaxHeight().fillMaxWidth(amount).background(LeenColors.Star))
                }
            }
        }
    }
}

/** Shows how far a double tap or a jump button went, at the side it went to. */
@Composable
fun BoxScope.JumpNotice(jumped: Int) {
    // Keeps its last value, and so its side, while fading out.
    val shown = remember { mutableIntStateOf(JUMP_SECONDS) }
    if (jumped != 0) shown.intValue = jumped
    Notice(jumped != 0, if (shown.intValue < 0) Alignment.CenterStart else Alignment.CenterEnd, darkness = 0.3f) {
        // Fainter than the real buttons, so nobody takes it for one.
        Box(Modifier.alpha(0.6f)) { JumpIcon(shown.intValue, 84.dp) }
    }
}

@Composable
private fun BoxScope.Notice(
    visible: Boolean,
    where: Alignment,
    darkness: Float = 0.8f,
    content: @Composable ColumnScope.() -> Unit,
) =
    AnimatedVisibility(visible, Modifier.align(where).padding(horizontal = 72.dp, vertical = 36.dp), fadeIn(), fadeOut()) {
        Column(
            Modifier.clip(CircleShape).background(LeenColors.Night.copy(alpha = darkness)).padding(horizontal = 32.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }

/** Three quarters of a circle ending in an arrowhead, with the seconds inside, as on YouTube. */
@Composable
fun JumpIcon(seconds: Int, size: Dp) = Box(Modifier.size(size), contentAlignment = Alignment.Center) {
    Canvas(Modifier.fillMaxSize()) {
        // Drawn for forward; back is its mirror image.
        scale(if (seconds < 0) -1f else 1f, 1f) {
            val w = this.size.width
            val line = w * 0.085f
            val r = w * 0.38f
            val middle = Offset(w / 2, w * 0.56f)
            drawArc(
                Color.White, 0f, 270f, false,
                middle - Offset(r, r), Size(r * 2, r * 2), style = Stroke(line, cap = StrokeCap.Round),
            )
            val top = middle.y - r
            val head = Path().apply {
                moveTo(middle.x, top - w * 0.15f)
                lineTo(middle.x + w * 0.2f, top)
                lineTo(middle.x, top + w * 0.15f)
                close()
            }
            drawPath(head, Color.White)
            drawPath(head, Color.White, style = Stroke(w * 0.03f, join = StrokeJoin.Round))
        }
    }
    val textSize = with(LocalDensity.current) { (size * 0.25f).toSp() }
    Text(
        "${abs(seconds)}s",
        Modifier.offset(y = size * 0.06f),
        color = Color.White,
        style = MaterialTheme.typography.titleLarge.copy(fontSize = textSize, lineHeight = textSize),
        maxLines = 1,
        softWrap = false,
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.speaker(on: Boolean) {
    val w = size.width
    val body = Path().apply {
        moveTo(w * 0.05f, w * 0.36f); lineTo(w * 0.24f, w * 0.36f); lineTo(w * 0.5f, w * 0.14f)
        lineTo(w * 0.5f, w * 0.86f); lineTo(w * 0.24f, w * 0.64f); lineTo(w * 0.05f, w * 0.64f)
        close()
    }
    drawPath(body, LeenColors.Star)
    if (on) for (r in listOf(0.2f, 0.38f)) drawArc(
        LeenColors.Star, -50f, 100f, false,
        Offset(w * (0.5f - r), w * (0.5f - r)), Size(w * r * 2, w * r * 2), style = Stroke(w * 0.08f, cap = StrokeCap.Round),
    )
}

/** Something from 0 to 1 that a swipe changes. */
private class Slidable(private val readNow: () -> Float, private val apply: (Float) -> Unit) {
    var value by mutableFloatStateOf(0f)
        private set

    fun read(): Float = readNow().also { value = it }

    fun set(new: Float) {
        value = new
        apply(new)
    }
}

@Composable
private fun rememberVolume(): Slidable {
    val context = LocalContext.current
    return remember {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        Slidable(
            { audio.getStreamVolume(AudioManager.STREAM_MUSIC) / max.toFloat() },
            { audio.setStreamVolume(AudioManager.STREAM_MUSIC, (it * max).roundToInt(), 0) },
        )
    }
}

/** Only for this app's window, and only while watching. Never fully dark. */
@Composable
private fun rememberBrightness(): Slidable {
    val activity = LocalActivity.current
    DisposableEffect(activity) {
        onDispose { activity?.setBrightness(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE) }
    }
    return remember(activity) {
        Slidable(
            {
                val own = activity?.window?.attributes?.screenBrightness ?: -1f
                if (own >= 0) own
                else Settings.System.getInt(activity?.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) / 255f
            },
            { activity?.setBrightness(it.coerceAtLeast(0.04f)) },
        )
    }
}

private fun Activity.setBrightness(level: Float) {
    window.attributes = window.attributes.apply { screenBrightness = level }
}
