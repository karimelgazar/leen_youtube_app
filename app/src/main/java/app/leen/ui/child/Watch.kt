package app.leen.ui.child

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.leen.AppModel
import app.leen.Screen
import app.leen.data.Profile
import app.leen.data.Video
import app.leen.engine.EngineStatus
import app.leen.engine.Playback
import app.leen.library.onlyFrom
import app.leen.ui.LeenColors
import app.leen.ui.common.BrowserView
import app.leen.ui.common.Thumbnail
import app.leen.youtube.formatTime
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val START_TIMEOUT_MS = 30_000L
private const val SWAP_TIMEOUT_MS = 6_000L
private const val CONTROLS_MS = 3_500L

/**
 * Plays one approved video. YouTube's page lies underneath a layer of our own
 * that takes every touch, so a child can never reach YouTube's buttons.
 */
@Composable
fun Watch(model: AppModel, profile: Profile, video: Video, playlistId: String?) {
    val page = model.engine.childPage
    val settings = model.family.settings
    val playback = page.playback
    var started by remember(video.id) { mutableStateOf(false) }
    var problem by remember(video.id) { mutableStateOf(false) }
    var controls by remember { mutableStateOf(false) }
    var canDownload by remember(settings.downloader) { mutableStateOf(model.downloadApp.isInstalled(settings.downloader)) }
    val leave = { model.go(Screen.Child(profile.id)) }

    // Where the last jump went. The page needs a moment to report it, and quick taps add up.
    var jumpedTo by remember(video.id) { mutableStateOf<Float?>(null) }
    var jumps by remember { mutableIntStateOf(0) }
    // Seconds jumped by the latest run of taps, shown for a moment.
    var jumped by remember { mutableIntStateOf(0) }
    LaunchedEffect(jumps) {
        delay(JUMP_NOTICE_MS)
        jumped = 0
        delay(300)
        jumpedTo = null
    }
    fun jump(seconds: Int) {
        val now = page.playback ?: return
        if (!started || now.duration <= 0) return
        val to = ((jumpedTo ?: now.time) + seconds).coerceIn(0f, (now.duration - 1).coerceAtLeast(0f))
        jumpedTo = to
        jumps++
        jumped = (if (jumped * seconds > 0) jumped else 0) + seconds
        page.seekTo(to)
    }

    // How far a swipe has pulled the picture down, from 0 to 1. Let go early, it slides back.
    var pulled by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    var slide by remember { mutableStateOf<Job?>(null) }
    fun endPull(close: Boolean) {
        slide = scope.launch {
            animate(pulled, if (close) 1f else 0f, animationSpec = tween(200)) { value, _ -> pulled = value }
            if (close) leave()
        }
    }
    val withPull = Modifier.fillMaxSize().layout { content, limits ->
        val placed = content.measure(limits)
        layout(placed.width, placed.height) { placed.place(0, (placed.height * pulled).roundToInt()) }
    }

    BackHandler(onBack = leave)
    LaunchedEffect(page.loadFailed) { if (page.loadFailed && !started) problem = true }
    DisposableEffect(Unit) { onDispose { page.stop() } }

    val status = model.engine.status
    LaunchedEffect(video.id, status) {
        when (status) {
            EngineStatus.READY -> {
                page.playOnly(video.id)
                delay(SWAP_TIMEOUT_MS)
                // Nothing at all from the new video: start over with a fresh page.
                if (!started && page.playback?.videoId != video.id) page.openPage(video.id)
                delay(START_TIMEOUT_MS - SWAP_TIMEOUT_MS)
                if (!started) problem = true
            }
            EngineStatus.FAILED -> problem = true
            EngineStatus.STARTING -> Unit
        }
    }
    LaunchedEffect(video.id, started) {
        if (!started) return@LaunchedEffect
        // Lets the cover go before the sound comes.
        withFrameNanos { }
        page.reveal()
    }
    LaunchedEffect(playback) {
        val now = playback ?: return@LaunchedEffect
        val unwantedAd = now.ad && settings.blockAds
        if (now.videoId == video.id && !now.paused && now.picture && !unwantedAd && !started) {
            started = true
        }
        when {
            // YouTube moved on to something nobody approved.
            started && !now.ad && now.videoId.isNotEmpty() && now.videoId != video.id -> leave()
            started && now.ended -> {
                val playlist = profile.playlists.firstOrNull { it.id == playlistId }
                val queue = when {
                    playlist != null -> profile.playable(playlist)
                    profile.playNext -> model.library.feed(profile).onlyFrom(model.pickedChannels)
                    else -> emptyList()
                }
                val next = queue.getOrNull(queue.indexOfFirst { it.id == video.id } + 1)
                if (next != null && next.id != video.id) model.go(Screen.Watch(profile.id, next, playlistId)) else leave()
            }
            !started && now.problem.isNotEmpty() -> problem = true
        }
    }
    CountWatchingTime(model, profile, isPlaying = started && playback?.paused == false)
    // The child's home then says that it is done for today.
    val timeIsUp = profile.secondsLeft(LocalDate.now().toString()) == 0
    LaunchedEffect(timeIsUp) { if (timeIsUp) leave() }
    LaunchedEffect(controls, playback?.paused, jumps) {
        if (controls && playback?.paused == false) {
            delay(CONTROLS_MS)
            controls = false
        }
    }

    // Time runs left to right, also when the tablet is in Arabic.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { Box(Modifier.fillMaxSize().background(Color.Black)) {
        BrowserView(page, withPull)
        val hidden = !started || problem || (playback?.ad == true && settings.blockAds)
        if (hidden) Cover(video, problem, withPull)
        // Takes every touch before it can reach the web page.
        PlayerGestures(
            settings.swipeControls,
            jumped,
            onTap = { controls = !controls },
            onJump = ::jump,
            onPull = {
                slide?.cancel()
                controls = false
                pulled = it
            },
            onPullEnd = ::endPull,
        )
        AnimatedVisibility(controls && !hidden && playback != null, enter = fadeIn(), exit = fadeOut()) {
            if (playback != null) {
                Controls(
                    playback = playback.copy(time = jumpedTo ?: playback.time),
                    onToggle = { if (playback.paused) page.play() else page.pause() },
                    onJump = ::jump,
                    onSeek = page::seekTo,
                )
            }
        }
        JumpNotice(jumped)
        if (controls || hidden) {
            RoundButton("Back to videos", leave, 72.dp, Modifier.align(Alignment.TopStart).padding(24.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, Modifier.size(38.dp), tint = Color.White)
            }
            if (canDownload) {
                val download = { if (!model.downloadApp.open(settings.downloader, video)) canDownload = false }
                RoundButton("Download", download, 72.dp, Modifier.align(Alignment.TopEnd).padding(24.dp)) { DownloadArrow() }
            }
        }
    } }
}

/** Adds watched seconds to the profile: now and then, and exactly when the daily limit is reached. */
@Composable
private fun CountWatchingTime(model: AppModel, profile: Profile, isPlaying: Boolean) {
    var unsaved by remember { mutableIntStateOf(0) }
    val save = {
        model.countWatching(profile.id, unsaved)
        unsaved = 0
    }
    val left by rememberUpdatedState(profile.secondsLeft(LocalDate.now().toString()))
    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            delay(1000)
            unsaved++
            if (unsaved >= 15 || unsaved >= (left ?: Int.MAX_VALUE)) save()
        }
    }
    DisposableEffect(Unit) { onDispose { save() } }
}

@Composable
private fun Cover(video: Video, problem: Boolean, modifier: Modifier) {
    Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        Thumbnail(video, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (problem) 0.75f else 0.35f)))
        if (problem) {
            Column(Modifier.padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("This one won't play right now", style = MaterialTheme.typography.displaySmall, color = Color.White, textAlign = TextAlign.Center)
                Text("Go back and pick another video.", style = MaterialTheme.typography.headlineSmall, color = Color.White)
            }
        } else {
            CircularProgressIndicator(Modifier.size(88.dp), color = LeenColors.Star, strokeWidth = 9.dp)
        }
    }
}

@Composable
private fun Controls(playback: Playback, onToggle: () -> Unit, onJump: (Int) -> Unit, onSeek: (Float) -> Unit) {
    var dragged by remember { mutableStateOf<Float?>(null) }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))) {
        Row(
            Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(64.dp),
        ) {
            JumpButton(forward = false, onJump)
            RoundButton(if (playback.paused) "Play" else "Pause", onToggle, 136.dp) {
                if (playback.paused) Icon(Icons.Default.PlayArrow, null, Modifier.size(92.dp), tint = Color.White)
                else PauseBars()
            }
            JumpButton(forward = true, onJump)
        }
        if (playback.duration > 0) {
            val time = (dragged ?: playback.time).coerceIn(0f, playback.duration)
            Row(
                Modifier.align(Alignment.BottomCenter).padding(horizontal = 40.dp, vertical = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                TimeText(time)
                Slider(
                    value = time,
                    onValueChange = { dragged = it },
                    onValueChangeFinished = {
                        dragged?.let(onSeek)
                        dragged = null
                    },
                    valueRange = 0f..playback.duration,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = LeenColors.Star,
                        activeTrackColor = LeenColors.Star,
                        inactiveTrackColor = Color.White.copy(alpha = 0.4f),
                    ),
                )
                TimeText(playback.duration)
            }
        }
    }
}

@Composable
private fun JumpButton(forward: Boolean, onJump: (Int) -> Unit) = RoundButton(
    if (forward) "Forward $JUMP_SECONDS seconds" else "Back $JUMP_SECONDS seconds",
    { onJump(if (forward) JUMP_SECONDS else -JUMP_SECONDS) },
    112.dp,
) {
    JumpIcon(if (forward) JUMP_SECONDS else -JUMP_SECONDS, 78.dp)
}

@Composable
private fun TimeText(seconds: Float) =
    Text(formatTime(seconds.toInt()), style = MaterialTheme.typography.headlineSmall, color = Color.White)

@Composable
private fun RoundButton(
    label: String,
    onClick: () -> Unit,
    size: Dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) = Box(
    modifier.size(size).clip(CircleShape).background(LeenColors.Night.copy(alpha = 0.8f))
        .clickable(onClick = onClick).semantics { contentDescription = label },
    contentAlignment = Alignment.Center,
    content = content,
)

@Composable
private fun PauseBars() = Canvas(Modifier.size(56.dp)) {
    val bar = Size(size.width * 0.3f, size.height)
    listOf(size.width * 0.08f, size.width * 0.62f).forEach { x ->
        drawRoundRect(Color.White, Offset(x, 0f), bar, CornerRadius(bar.width / 3))
    }
}

/** An arrow down into a tray. */
@Composable
private fun DownloadArrow() = Canvas(Modifier.size(36.dp)) {
    val w = size.width
    val line = Stroke(w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawPath(Path().apply {
        moveTo(w * 0.5f, w * 0.08f); lineTo(w * 0.5f, w * 0.64f)
        moveTo(w * 0.26f, w * 0.42f); lineTo(w * 0.5f, w * 0.66f); lineTo(w * 0.74f, w * 0.42f)
        moveTo(w * 0.1f, w * 0.7f); lineTo(w * 0.1f, w * 0.92f); lineTo(w * 0.9f, w * 0.92f); lineTo(w * 0.9f, w * 0.7f)
    }, Color.White, style = line)
}
