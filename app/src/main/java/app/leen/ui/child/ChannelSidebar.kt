package app.leen.ui.child

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.leen.data.Channel
import app.leen.ui.common.ChannelImage

/** Slides in from the side, like the one on YouTube's website, with the approved channels. */
@Composable
fun ChannelSidebar(
    open: Boolean,
    channels: List<Channel>,
    chosen: Channel?,
    onChoose: (Channel?) -> Unit,
    onClose: () -> Unit,
) {
    if (open) BackHandler(onBack = onClose)
    Shade(open, onClose)
    AnimatedVisibility(open, enter = slideInHorizontally { -it }, exit = slideOutHorizontally { -it }) {
        Surface(
            Modifier.fillMaxHeight().width(360.dp),
            shape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                item {
                    Entry("Channels", selected = false, onClick = onClose) { Icon(Icons.Default.Menu, null, Modifier.size(30.dp)) }
                }
                item {
                    Entry("All videos", chosen == null, { onChoose(null) }) {
                        Box(
                            Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Default.Home, null, tint = MaterialTheme.colorScheme.onPrimary) }
                    }
                }
                items(channels, key = { it.id }) { channel ->
                    Entry(channel.title, channel.id == chosen?.id, { onChoose(channel) }) { ChannelImage(channel, 56.dp) }
                }
            }
        }
    }
}

@Composable
private fun Entry(title: String, selected: Boolean, onClick: () -> Unit, picture: @Composable () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
        .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
        .clickable(onClick = onClick).padding(10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(16.dp),
) {
    Box(Modifier.width(56.dp).heightIn(min = 40.dp), contentAlignment = Alignment.Center) { picture() }
    Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
}

/** Covers what is behind a panel; tapping it closes the panel. */
@Composable
internal fun Shade(visible: Boolean, onClick: () -> Unit, darkness: Float = 0.45f) = AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = darkness))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick)
    )
}
