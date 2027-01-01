package app.leen.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import app.leen.data.Avatar
import app.leen.data.Channel
import app.leen.data.Video
import coil3.compose.AsyncImage
import java.io.File

@Composable
fun AvatarImage(avatar: Avatar, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(CircleShape).background(Color(avatar.color)),
        contentAlignment = Alignment.Center,
    ) {
        if (avatar.photo != null) {
            AsyncImage(File(avatar.photo), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            val glyph = with(LocalDensity.current) { (size * 0.56f).toSp() }
            Text(avatar.emoji, fontSize = glyph, lineHeight = glyph * 1.2f, textAlign = TextAlign.Center)
        }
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

@Composable
fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick, modifier) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
}
