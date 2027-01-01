package app.leen.ui.child

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.leen.AppModel
import app.leen.Screen
import app.leen.data.Profile
import app.leen.data.Video
import app.leen.ui.LeenColors
import app.leen.ui.common.AvatarImage
import app.leen.ui.common.ChannelImage
import app.leen.ui.common.Thumbnail
import java.time.LocalDate

private val tint = Brush.verticalGradient(listOf(Color(0xFFBFE6EC), LeenColors.Mist))

/** Big pictures of approved videos. Nothing here leads anywhere else. */
@Composable
fun ChildHome(model: AppModel, profile: Profile) {
    BackHandler { model.go(Screen.Profiles) }
    LaunchedEffect(profile.channels) { model.refresh(profile.channels) }
    if (profile.secondsLeft(LocalDate.now().toString()) == 0) {
        AllDoneForToday(profile) { model.go(Screen.Profiles) }
        return
    }

    var channelId by remember { mutableStateOf<String?>(null) }
    val feed by remember(profile) { derivedStateOf { model.library.feed(profile) } }
    val shown = remember(feed, channelId) { if (channelId == null) feed else feed.filter { it.channelId == channelId } }

    Column(Modifier.fillMaxSize().background(tint).windowInsetsPadding(WindowInsets.displayCutout)) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 28.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            item {
                AvatarImage(
                    profile.avatar,
                    76.dp,
                    Modifier.border(4.dp, Color.White, CircleShape).clip(CircleShape)
                        .clickable { model.go(Screen.Profiles) }
                        .semantics { contentDescription = "Change profile" },
                )
            }
            item { Spacer(Modifier.width(6.dp)) }
            items(profile.channels, key = { it.id }) { channel ->
                val selected = channel.id == channelId
                ChannelImage(
                    channel,
                    68.dp,
                    Modifier.border(5.dp, if (selected) LeenColors.Coral else Color.Transparent, CircleShape)
                        .padding(5.dp).clip(CircleShape)
                        .clickable { channelId = if (selected) null else channel.id }
                        .semantics { contentDescription = channel.title },
                )
            }
        }
        when {
            shown.isNotEmpty() -> LazyVerticalGrid(
                columns = GridCells.Adaptive(300.dp),
                contentPadding = PaddingValues(start = 28.dp, end = 28.dp, top = 4.dp, bottom = 40.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalArrangement = Arrangement.spacedBy(26.dp),
            ) {
                items(shown, key = { it.id }, contentType = { "video" }) { video ->
                    VideoTile(video) { model.go(Screen.Watch(profile.id, video)) }
                }
            }
            model.library.refreshing -> Message { CircularProgressIndicator(Modifier.size(64.dp)) }
            model.library.refreshFailed -> Message { Words("No internet", "Check the Wi-Fi, then open this profile again.") }
            else -> Message { Words("No videos yet", "A parent can add some from parent mode.") }
        }
    }
}

@Composable
private fun VideoTile(video: Video, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(24.dp)).clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Thumbnail(video, Modifier.fillMaxWidth().aspectRatio(16 / 9f).clip(RoundedCornerShape(24.dp)))
        Text(
            video.title,
            Modifier.padding(horizontal = 8.dp),
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Message(content: @Composable () -> Unit) =
    Box(Modifier.fillMaxSize().padding(40.dp), contentAlignment = Alignment.Center) { content() }

@Composable
private fun Words(title: String, detail: String) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(title, style = MaterialTheme.typography.displaySmall)
    Text(detail, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
}

@Composable
private fun AllDoneForToday(profile: Profile, onLeave: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(LeenColors.Dusk).clickable(onClick = onLeave).padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
    ) {
        AvatarImage(profile.avatar, 168.dp, Modifier.border(6.dp, LeenColors.Sun, CircleShape))
        Text("All done for today, ${profile.name}!", style = MaterialTheme.typography.displayMedium, color = Color.White, textAlign = TextAlign.Center)
        Text("More videos tomorrow.", style = MaterialTheme.typography.headlineSmall, color = Color.White)
    }
}
