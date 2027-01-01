package app.leen.ui.parent

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.leen.AppModel
import app.leen.Approvable
import app.leen.ApprovalKind
import app.leen.data.Channel
import app.leen.data.Video
import app.leen.data.lacking
import app.leen.ui.LeenColors
import app.leen.ui.common.SmallButton
import app.leen.youtube.YouTubeLink
import kotlinx.coroutines.CancellationException

/** What the open page shows, once YouTube has told us which channel it belongs to. */
private sealed interface Found {
    data object Looking : Found
    data object Failed : Found
    data class Item(val item: Approvable) : Found
}

/** A video page offers the video and its channel; a channel page only the channel. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ApproveButtons(model: AppModel, url: String, modifier: Modifier = Modifier) {
    val link = remember(url) { YouTubeLink.parse(url) }
    var attempt by remember { mutableIntStateOf(0) }
    val found by key(link, attempt) {
        produceState<Found>(Found.Looking) {
            value = try {
                link?.let { model.approval.lookUp(it) }?.let(Found::Item) ?: Found.Failed
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Found.Failed
            }
        }
    }
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        val item = (found as? Found.Item)?.item
        when {
            link == null -> Text(
                "Open a video or channel to approve it",
                Modifier.padding(12.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            found == Found.Failed -> SmallButton("Could not look this up. Try again", { attempt++ }, icon = Icons.Default.Refresh)
            item is Approvable.OfChannel -> ForChannel(model, item, item.channel)
            item is Approvable.OfVideo -> ForVideo(model, item, item.video)
            else -> CircularProgressIndicator(Modifier.padding(8.dp).size(28.dp), strokeWidth = 3.dp)
        }
    }
}

@Composable
private fun ForVideo(model: AppModel, item: Approvable, video: Video) {
    val profiles = model.family.profiles
    val channel = Channel(video.channelId, video.channelTitle)
    val channelDone = profiles.lacking(channel).isEmpty()
    val hiddenFor = profiles.filter { it.id in model.childrenNotSeeing(video) }
    // Keeping one video out matters most when its channel is approved.
    if (hiddenFor.isNotEmpty() || model.childrenWith(channel).isNotEmpty()) {
        TextButton({ model.approval.ask(item, ApprovalKind.NEVER) }) {
            Text(
                when (hiddenFor.size) {
                    0 -> "Hide this video"
                    1 -> "Hidden for ${hiddenFor.single().name}"
                    else -> "Hidden for ${hiddenFor.size} children"
                }
            )
        }
    }
    if (channelDone) {
        Done("Channel approved for all children")
        return
    }
    if (profiles.lacking(video).isEmpty()) Done("Video approved for all children")
    else Approve("Approve this video", Icons.Default.PlayArrow, LeenColors.Heart) { model.approval.ask(item, ApprovalKind.VIDEO) }
    ForChannel(model, item, channel)
}

@Composable
private fun ForChannel(model: AppModel, item: Approvable, channel: Channel) =
    if (model.family.profiles.lacking(channel).isEmpty()) Done("Channel approved for all children")
    else Approve("Approve this channel", Icons.Default.AccountCircle, LeenColors.Grape) { model.approval.ask(item, ApprovalKind.CHANNEL) }

@Composable
private fun Approve(text: String, icon: ImageVector, color: Color, onClick: () -> Unit) =
    Button(onClick, colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White)) { Label(text, icon) }

/** Nothing left to do, so it cannot be tapped. */
@Composable
private fun Done(text: String) = Button(
    {}, enabled = false,
    colors = ButtonDefaults.buttonColors(
        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ),
) { Label(text, Icons.Default.Check) }

@Composable
private fun Label(text: String, icon: ImageVector) {
    Icon(icon, null, Modifier.size(22.dp))
    Spacer(Modifier.width(8.dp))
    Text(text, maxLines = 1)
}
