package app.leen.ui.parent

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.leen.AppModel
import app.leen.Screen
import app.leen.data.Playlist
import app.leen.data.Profile
import app.leen.data.Video
import app.leen.data.withPlaylist
import app.leen.data.withoutPlaylist
import app.leen.ui.common.BackButton
import app.leen.ui.common.VideoPicture
import java.util.UUID

/** Parents line up videos here by tapping them in order. Children only ever see the finished playlist. */
@Composable
fun EditPlaylist(model: AppModel, profile: Profile, playlistId: String?) {
    val existing = remember { profile.playlists.firstOrNull { it.id == playlistId } }
    val back = { model.go(Screen.ManageChild(profile.id)) }
    BackHandler(onBack = back)
    LaunchedEffect(Unit) { model.refresh(profile.channels) }

    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var picked by remember { mutableStateOf(existing?.let(profile::playable).orEmpty()) }
    var filter by remember { mutableStateOf("") }
    val first = remember { picked }
    val feed by remember(profile) { derivedStateOf { model.library.feed(profile) } }
    val shown = remember(feed, filter) {
        (first + feed).distinctBy { it.id }.filter { video ->
            filter.trim().split(' ').all { video.title.contains(it, ignoreCase = true) || video.channelTitle.contains(it, ignoreCase = true) }
        }
    }

    Column(Modifier.fillMaxSize()) {
        FlowRow(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 28.dp, top = 20.dp, bottom = 8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                BackButton(back)
                Text(if (existing == null) "New playlist" else "Edit playlist", style = MaterialTheme.typography.headlineLarge)
            }
            Row(Modifier.padding(start = 12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (existing != null) TextButton({
                    model.family.editProfile(profile.id) { it.withoutPlaylist(existing.id) }
                    back()
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                Button(
                    onClick = {
                        val playlist = Playlist(existing?.id ?: UUID.randomUUID().toString(), name.trim(), picked)
                        model.family.editProfile(profile.id) { it.withPlaylist(playlist) }
                        back()
                    },
                    enabled = name.isNotBlank() && picked.isNotEmpty(),
                ) { Text("Save playlist") }
            }
        }
        LazyVerticalGrid(
            GridCells.Adaptive(230.dp),
            contentPadding = PaddingValues(28.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        OutlinedTextField(
                            name, { name = it.take(40) }, Modifier.weight(1f),
                            label = { Text("Playlist name") }, singleLine = true, shape = RoundedCornerShape(18.dp),
                        )
                        OutlinedTextField(
                            filter, { filter = it }, Modifier.weight(1f),
                            label = { Text("Find a video") }, leadingIcon = { Icon(Icons.Default.Search, null) },
                            singleLine = true, shape = RoundedCornerShape(18.dp),
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (picked.isEmpty()) "Tap the videos in the order they should play."
                            else "${count(picked.size, "video")} picked. Tap one again to take it out.",
                            Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (picked.isNotEmpty()) TextButton({ picked = emptyList() }) { Text("Start over") }
                    }
                }
            }
            items(shown, key = { it.id }) { video ->
                val place = picked.indexOfFirst { it.id == video.id }
                PickTile(video, place) { picked = if (place >= 0) picked.filter { it.id != video.id } else picked + video }
            }
        }
    }
}

@Composable
private fun PickTile(video: Video, place: Int, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.clip(shape).clickable(onClick = onClick), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box {
            VideoPicture(
                video,
                Modifier.fillMaxWidth().aspectRatio(16 / 9f)
                    .border(5.dp, if (place >= 0) MaterialTheme.colorScheme.primary else Color.Transparent, shape).clip(shape),
            )
            if (place >= 0) Box(
                Modifier.padding(12.dp).size(42.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) { Text("${place + 1}", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.titleLarge) }
        }
        Text(video.title, Modifier.padding(horizontal = 6.dp), style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
