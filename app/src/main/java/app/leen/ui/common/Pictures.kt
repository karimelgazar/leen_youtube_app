package app.leen.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.leen.data.Avatar
import app.leen.data.Channel
import app.leen.data.Video
import coil3.compose.AsyncImage
import java.io.File

@Composable
fun AvatarImage(avatar: Avatar, size: Dp, modifier: Modifier = Modifier) {
    // Falls back to the emoji if the file is gone.
    val photo = remember(avatar.photo) { avatar.photo?.let(::File)?.takeIf { it.exists() } }
    if (photo != null) {
        AsyncImage(photo, null, modifier.size(size).clip(CircleShape), contentScale = ContentScale.Crop)
        return
    }
    val art = remember(avatar.emoji) { EmojiArt.of(avatar.emoji) }
    Box(modifier.size(size).clip(CircleShape).background(art.background), contentAlignment = Alignment.Center) {
        Image(art.image, null, Modifier.size(size * 0.6f), contentScale = ContentScale.Fit)
    }
}

/** A channel's round picture, or its first letter when YouTube has none to give. */
@Composable
fun ChannelImage(channel: Channel, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.secondary),
        contentAlignment = Alignment.Center,
    ) {
        val glyph = with(LocalDensity.current) { (size * 0.5f).toSp() }
        Text(
            channel.title.take(1).uppercase(),
            color = Color.White,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = glyph, lineHeight = glyph * 1.2f),
        )
        AsyncImage(channel.image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

/** The sharp thumbnail where YouTube has one, otherwise the standard one. */
@Composable
fun Thumbnail(video: Video, modifier: Modifier = Modifier) {
    var sharp by remember(video.id) { mutableStateOf(true) }
    AsyncImage(
        model = "https://i.ytimg.com/vi/${video.id}/${if (sharp) "hq720" else "hqdefault"}.jpg",
        contentDescription = null,
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        contentScale = ContentScale.Crop,
        onError = { sharp = false },
    )
}

/** A thumbnail with the video's length in the corner. */
@Composable
fun VideoPicture(video: Video, modifier: Modifier = Modifier) = Box(modifier) {
    Thumbnail(video, Modifier.fillMaxSize())
    if (video.duration.isNotEmpty()) PictureLabel(video.duration, Modifier.align(Alignment.BottomEnd))
}

@Composable
fun PictureLabel(text: String, modifier: Modifier = Modifier) = Text(
    text,
    modifier.padding(10.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.78f))
        .padding(horizontal = 8.dp, vertical = 2.dp),
    color = Color.White,
    style = MaterialTheme.typography.labelMedium,
)

@Composable
fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick, modifier) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
}
