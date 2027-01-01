package app.leen.ui.child

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.leen.AppModel
import app.leen.Screen
import app.leen.data.Channel
import app.leen.data.Playlist
import app.leen.data.Profile
import app.leen.data.ThemeMode
import app.leen.data.Video
import app.leen.ui.LeenColors
import app.leen.ui.common.AvatarImage
import app.leen.ui.common.ChannelImage
import app.leen.ui.common.PictureLabel
import app.leen.ui.common.ThemeRevealBox
import app.leen.ui.common.Thumbnail
import app.leen.ui.common.VideoPicture
import app.leen.ui.common.rememberThemeReveal
import java.time.LocalDate
import kotlinx.coroutines.launch

private val tileShape = RoundedCornerShape(24.dp)

/** Big pictures of approved videos. Nothing here leads anywhere else. */
@Composable
fun ChildHome(model: AppModel, profile: Profile) {
    BackHandler { model.go(Screen.Profiles) }
    LaunchedEffect(profile.channels) { model.refresh(profile.channels) }
    if (profile.secondsLeft(LocalDate.now().toString()) == 0) {
        AllDoneForToday(profile) { model.go(Screen.Profiles) }
        return
    }

    var chosen by remember { mutableStateOf<Channel?>(null) }
    if (chosen != null) BackHandler { chosen = null }
    var sidebarOpen by remember { mutableStateOf(false) }
    var bubbleOpen by remember { mutableStateOf(false) }
    var avatarAt by remember { mutableStateOf(Rect.Zero) }
    val reveal = rememberThemeReveal()
    val scope = rememberCoroutineScope()

    ThemeRevealBox(reveal, Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ChannelsButton { sidebarOpen = true }
                chosen?.let { ChosenChannel(it) { chosen = null } }
                Spacer(Modifier.weight(1f))
                AvatarImage(
                    profile.avatar,
                    68.dp,
                    Modifier.onGloballyPositioned { avatarAt = it.boundsInRoot() }
                        .border(3.dp, MaterialTheme.colorScheme.primary, CircleShape).padding(3.dp).clip(CircleShape)
                        .clickable { bubbleOpen = true }
                        .semantics { contentDescription = "${profile.name}'s menu" },
                )
            }
            VideoGrid(model, profile, chosen)
        }
        ChannelSidebar(
            open = sidebarOpen,
            channels = profile.channels,
            chosen = chosen,
            onChoose = {
                chosen = it
                sidebarOpen = false
            },
            onClose = { sidebarOpen = false },
        )
        ProfileBubble(
            open = bubbleOpen,
            profile = profile,
            dark = model.theme == ThemeMode.DARK,
            onDark = { dark ->
                scope.launch {
                    reveal.run(from = avatarAt.center.takeIf { avatarAt != Rect.Zero } ?: Offset.Zero) {
                        model.family.editProfile(profile.id) { it.copy(theme = if (dark) ThemeMode.DARK else ThemeMode.LIGHT) }
                    }
                }
            },
            onChangeProfile = { model.go(Screen.Profiles) },
            onClose = { bubbleOpen = false },
        )
    }
}

@Composable
private fun ChannelsButton(onClick: () -> Unit) = Surface(onClick, shape = CircleShape) {
    Row(
        Modifier.padding(start = 18.dp, end = 24.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Default.Menu, null, Modifier.size(30.dp))
        Text("Channels", style = MaterialTheme.typography.titleLarge)
    }
}

/** Shows which channel is picked; tapping it brings every video back. */
@Composable
private fun ChosenChannel(channel: Channel, onClear: () -> Unit) = Surface(
    onClear,
    shape = CircleShape,
    color = MaterialTheme.colorScheme.primaryContainer,
) {
    Row(
        Modifier.padding(start = 8.dp, end = 18.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ChannelImage(channel, 44.dp)
        Text(
            channel.title,
            Modifier.widthIn(max = 320.dp),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(Icons.Default.Close, "Show all videos", Modifier.size(26.dp))
    }
}

@Composable
private fun VideoGrid(model: AppModel, profile: Profile, chosen: Channel?) {
    val feed by remember(profile) { derivedStateOf { model.library.feed(profile) } }
    val videos = remember(feed, chosen) { if (chosen == null) feed else feed.filter { it.channelId == chosen.id } }
    val playlists = remember(profile, chosen) {
        if (chosen != null) emptyList()
        else profile.playlists.map { it to profile.playable(it) }.filter { it.second.isNotEmpty() }
    }
    when {
        videos.isNotEmpty() || playlists.isNotEmpty() -> LazyVerticalGrid(
            columns = GridCells.Adaptive(300.dp),
            contentPadding = PaddingValues(start = 28.dp, end = 28.dp, top = 4.dp, bottom = 40.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            items(playlists, key = { "p" + it.first.id }, contentType = { "playlist" }) { (playlist, playable) ->
                PlaylistTile(playlist, playable) { model.go(Screen.Watch(profile.id, playable.first(), playlist.id)) }
            }
            items(videos, key = { it.id }, contentType = { "video" }) { video ->
                Tile(video.title, { model.go(Screen.Watch(profile.id, video)) }) {
                    VideoPicture(video, Modifier.fillMaxWidth().aspectRatio(16 / 9f).clip(tileShape))
                }
            }
        }
        model.library.refreshing -> Message { CircularProgressIndicator(Modifier.size(64.dp)) }
        model.library.refreshFailed -> Message { Words("No internet", "Check the Wi-Fi, then open this profile again.") }
        else -> Message { Words("No videos yet", "A parent can add some from parent mode.") }
    }
}

/** Looks like a small stack of pictures, so it reads as more than one video. */
@Composable
private fun PlaylistTile(playlist: Playlist, videos: List<Video>, onClick: () -> Unit) = Tile(playlist.name, onClick) {
    Box(Modifier.fillMaxWidth().aspectRatio(16 / 9f)) {
        val stack = MaterialTheme.colorScheme.primary
        Box(Modifier.fillMaxSize().padding(horizontal = 30.dp).clip(tileShape).background(stack.copy(alpha = 0.4f)))
        Box(Modifier.fillMaxSize().padding(start = 15.dp, end = 15.dp, top = 7.dp).clip(tileShape).background(stack.copy(alpha = 0.7f)))
        Box(Modifier.fillMaxSize().padding(top = 14.dp).clip(tileShape)) {
            Thumbnail(videos.first(), Modifier.fillMaxSize())
            Box(
                Modifier.align(Alignment.Center).size(72.dp).clip(CircleShape).background(LeenColors.Grape),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Default.PlayArrow, null, Modifier.size(48.dp), tint = Color.White) }
            PictureLabel(if (videos.size == 1) "1 video" else "${videos.size} videos", Modifier.align(Alignment.BottomEnd))
        }
    }
}

@Composable
private fun Tile(title: String, onClick: () -> Unit, picture: @Composable () -> Unit) = Column(
    Modifier.clip(tileShape).clickable(onClick = onClick),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    picture()
    Text(
        title,
        Modifier.padding(start = 8.dp, end = 8.dp, bottom = 4.dp),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun Message(content: @Composable () -> Unit) =
    Box(Modifier.fillMaxSize().padding(40.dp), contentAlignment = Alignment.Center) { content() }

@Composable
private fun Words(title: String, detail: String) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(title, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onBackground)
    Text(
        detail,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun AllDoneForToday(profile: Profile, onLeave: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(LeenColors.Night).clickable(onClick = onLeave).padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
    ) {
        AvatarImage(profile.avatar, 168.dp, Modifier.border(6.dp, LeenColors.Star, CircleShape).padding(6.dp))
        Text("All done for today, ${profile.name}!", style = MaterialTheme.typography.displayMedium, color = Color.White, textAlign = TextAlign.Center)
        Text("More videos tomorrow.", style = MaterialTheme.typography.headlineSmall, color = Color.White)
    }
}
