package app.leen.ui.child

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.leen.AppModel
import app.leen.Screen
import app.leen.data.Profile
import app.leen.data.Video
import app.leen.engine.EngineStatus
import app.leen.engine.Playback
import app.leen.ui.LeenColors
import app.leen.ui.common.BrowserView
import app.leen.ui.common.Thumbnail
import java.time.LocalDate
import kotlinx.coroutines.delay

private const val START_TIMEOUT_MS = 30_000L
private const val CONTROLS_MS = 3_500L

/**
 * Plays one approved video. YouTube's page lies underneath a layer of our own
 * that takes every touch, so a child can never reach YouTube's buttons.
 */
@Composable
fun Watch(model: AppModel, profile: Profile, video: Video) {
    val page = model.engine.childPage
    val settings = model.family.settings
    val playback = page.playback
    var started by remember(video.id) { mutableStateOf(false) }
    var problem by remember(video.id) { mutableStateOf(false) }
    var controls by remember { mutableStateOf(false) }
    val leave = { model.go(Screen.Child(profile.id)) }

    BackHandler(onBack = leave)
    LaunchedEffect(page.loadFailed) { if (page.loadFailed && !started) problem = true }
    DisposableEffect(Unit) { onDispose { page.stop() } }

    val status = model.engine.status
    LaunchedEffect(video.id, status) {
        when (status) {
            EngineStatus.READY -> {
                page.playOnly(video.id)
                delay(START_TIMEOUT_MS)
                if (!started) problem = true
            }
            EngineStatus.FAILED -> problem = true
            EngineStatus.STARTING -> Unit
        }
    }
    LaunchedEffect(playback) {
        val now = playback ?: return@LaunchedEffect
        val unwantedAd = now.ad && settings.blockAds
        if (now.videoId == video.id && !now.paused && now.time > 0 && !unwantedAd) started = true
        when {
            // YouTube moved on to something nobody approved.
            started && !now.ad && now.videoId.isNotEmpty() && now.videoId != video.id -> leave()
            started && now.ended -> {
                val feed = model.library.feed(profile)
                val next = feed.getOrNull(feed.indexOfFirst { it.id == video.id } + 1)
                if (profile.playNext && next != null) model.go(Screen.Watch(profile.id, next)) else leave()
            }
            !started && now.problem.isNotEmpty() -> problem = true
        }
    }
    CountWatchingTime(model, profile, isPlaying = started && playback?.paused == false)
    // The child's home then says that it is done for today.
    val timeIsUp = profile.secondsLeft(LocalDate.now().toString()) == 0
    LaunchedEffect(timeIsUp) { if (timeIsUp) leave() }
    LaunchedEffect(controls, playback?.paused) {
        if (controls && playback?.paused == false) {
            delay(CONTROLS_MS)
            controls = false
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        BrowserView(page, Modifier.fillMaxSize())
        val hidden = !started || problem || (playback?.ad == true && settings.blockAds)
        if (hidden) Cover(video, problem)
        // Takes every touch before it can reach the web page.
        Box(
            Modifier.fillMaxSize().clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { controls = !controls }
        )
        AnimatedVisibility(controls && !hidden && playback != null, enter = fadeIn(), exit = fadeOut()) {
            if (playback != null) {
                Controls(
                    playback = playback,
                    onToggle = { if (playback.paused) page.play() else page.pause() },
                    onSeek = page::seekTo,
                )
            }
        }
        if (controls || hidden) {
            RoundButton("Back to videos", leave, 72.dp, Modifier.align(Alignment.TopStart).padding(24.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, Modifier.size(38.dp), tint = Color.White)
            }
        }
    }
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
private fun Cover(video: Video, problem: Boolean) {
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        Thumbnail(video, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (problem) 0.75f else 0.35f)))
        if (problem) {
            Column(Modifier.padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("This one won't play right now", style = MaterialTheme.typography.displaySmall, color = Color.White, textAlign = TextAlign.Center)
                Text("Go back and pick another video.", style = MaterialTheme.typography.headlineSmall, color = Color.White)
            }
        } else {
            CircularProgressIndicator(Modifier.size(88.dp), color = LeenColors.Sun, strokeWidth = 9.dp)
        }
    }
}

@Composable
private fun Controls(playback: Playback, onToggle: () -> Unit, onSeek: (Float) -> Unit) {
    var dragged by remember { mutableStateOf<Float?>(null) }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))) {
        RoundButton(if (playback.paused) "Play" else "Pause", onToggle, 136.dp, Modifier.align(Alignment.Center)) {
            if (playback.paused) Icon(Icons.Default.PlayArrow, null, Modifier.size(92.dp), tint = Color.White)
            else PauseBars()
        }
        if (playback.duration > 0) {
            Slider(
                value = (dragged ?: playback.time).coerceIn(0f, playback.duration),
                onValueChange = { dragged = it },
                onValueChangeFinished = {
                    dragged?.let(onSeek)
                    dragged = null
                },
                valueRange = 0f..playback.duration,
                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 48.dp, vertical = 28.dp),
                colors = SliderDefaults.colors(
                    thumbColor = LeenColors.Sun,
                    activeTrackColor = LeenColors.Sun,
                    inactiveTrackColor = Color.White.copy(alpha = 0.4f),
                ),
            )
        }
    }
}

@Composable
private fun RoundButton(
    label: String,
    onClick: () -> Unit,
    size: Dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) = Box(
    modifier.size(size).clip(CircleShape).background(LeenColors.Dusk.copy(alpha = 0.8f))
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
