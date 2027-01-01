package app.leen.ui.child

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.leen.data.Playlist
import app.leen.data.Video
import app.leen.ui.common.Thumbnail
import app.leen.ui.common.isNarrow

/** Drops down under the Playlists button. Tapping a playlist starts its first video. */
@Composable
fun BoxScope.PlaylistMenu(
    open: Boolean,
    playlists: List<Pair<Playlist, List<Video>>>,
    onPlay: (Playlist, Video) -> Unit,
    onClose: () -> Unit,
) {
    if (open) BackHandler(onBack = onClose)
    Shade(open, onClose, darkness = 0.25f)
    val corner = TransformOrigin(0.8f, 0f)
    AnimatedVisibility(
        open,
        Modifier.align(Alignment.TopEnd).padding(start = 16.dp, top = 88.dp, end = if (isNarrow()) 16.dp else 110.dp, bottom = 24.dp),
        enter = fadeIn() + scaleIn(initialScale = 0.7f, transformOrigin = corner),
        exit = fadeOut() + scaleOut(targetScale = 0.7f, transformOrigin = corner),
    ) {
        Surface(shape = RoundedCornerShape(28.dp), shadowElevation = 16.dp) {
            LazyColumn(Modifier.widthIn(max = 400.dp), contentPadding = PaddingValues(12.dp)) {
                items(playlists, key = { it.first.id }) { (playlist, videos) ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                            .clickable { onPlay(playlist, videos.first()) }.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Thumbnail(videos.first(), Modifier.width(if (isNarrow()) 112.dp else 144.dp).aspectRatio(16 / 9f).clip(RoundedCornerShape(16.dp)))
                        Column {
                            Text(playlist.name, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (videos.size == 1) "1 video" else "${videos.size} videos",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
