package app.leen.ui.child

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.leen.data.Channel
import app.leen.ui.common.ChannelImage

private const val MOST_SHOWN = 3
private val HEIGHT = 58.dp

/**
 * The picked channels, as many as there is room for, then "+2" for the others.
 * Shows pictures without names where fewer than two names would fit.
 */
@Composable
fun PickedChannels(channels: List<Channel>, onRemove: (Channel) -> Unit, onMore: () -> Unit, modifier: Modifier = Modifier) {
    if (channels.isEmpty()) return
    SubcomposeLayout(modifier) { limits ->
        val room = limits.maxWidth
        val height = HEIGHT.roundToPx()
        val gap = 8.dp.roundToPx()
        val candidates = channels.take(MOST_SHOWN)

        val more = if (channels.size == 1) 0
        else subcompose("widest more") { More(channels.size) {} }.first().maxIntrinsicWidth(height)
        val named = candidates.map { channel ->
            subcompose("name ${channel.id}") { NamedChannel(channel, alone = channels.size == 1) { onRemove(channel) } }.first()
        }
        val namedWidths = named.map { it.maxIntrinsicWidth(height) }
            // A single long name is cut short rather than left out.
            .map { if (channels.size == 1 && room >= 200.dp.roundToPx()) it.coerceAtMost(room) else it }
        val namesFit = howManyFit(namedWidths, channels.size, more, gap, room)

        val (chips, widths, count) = if (namesFit >= minOf(2, channels.size)) Triple(named, namedWidths, namesFit) else {
            val pictures = candidates.map { channel ->
                subcompose("picture ${channel.id}") { PictureOnly(channel) { onRemove(channel) } }.first()
            }
            val pictureWidths = pictures.map { it.maxIntrinsicWidth(height) }
            Triple(pictures, pictureWidths, howManyFit(pictureWidths, channels.size, more, gap, room))
        }

        val placed = chips.take(count).mapIndexed { i, chip -> chip.measure(Constraints.fixed(widths[i], height)) }.toMutableList()
        if (count < channels.size) {
            placed += subcompose("more") { More(channels.size - count, onMore) }.first()
                .measure(Constraints(maxWidth = room, minHeight = height, maxHeight = height))
        }
        layout(room, height) {
            var x = 0
            placed.forEach {
                it.placeRelative(x, 0)
                x += it.width + gap
            }
        }
    }
}

/** How many of the first [widths] fit in [room], keeping space for [more] when some of [total] stay out. */
internal fun howManyFit(widths: List<Int>, total: Int, more: Int, gap: Int, room: Int): Int =
    (widths.size downTo 1).firstOrNull { count ->
        val chips = widths.take(count).sum() + gap * (count - 1)
        chips + (if (count < total) gap + more else 0) <= room
    } ?: 0

@Composable
private fun NamedChannel(channel: Channel, alone: Boolean, onRemove: () -> Unit) =
    Surface(onRemove, shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
        Row(
            Modifier.padding(start = 7.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ChannelImage(channel, 44.dp)
            Text(
                channel.title,
                Modifier.weight(1f, fill = false).widthIn(max = if (alone) 320.dp else 150.dp),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(Icons.Default.Close, "Remove ${channel.title}", Modifier.size(24.dp))
        }
    }

@Composable
private fun PictureOnly(channel: Channel, onRemove: () -> Unit) =
    Surface(onRemove, Modifier.semantics { contentDescription = "Remove ${channel.title}" }, color = MaterialTheme.colorScheme.background) {
        Box(Modifier.width(54.dp).clearAndSetSemantics {}) {
            ChannelImage(channel, 50.dp, Modifier.align(Alignment.CenterStart))
            Icon(
                Icons.Default.Close, null,
                Modifier.align(Alignment.TopEnd).size(22.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer).padding(3.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }

@Composable
private fun More(count: Int, onClick: () -> Unit) = Box(contentAlignment = Alignment.Center) {
    Surface(
        onClick,
        Modifier.semantics { contentDescription = "$count more channels" },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Box(Modifier.height(48.dp).widthIn(min = 48.dp).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
            Text("+$count", Modifier.clearAndSetSemantics {}, maxLines = 1, softWrap = false, style = MaterialTheme.typography.titleMedium)
        }
    }
}
