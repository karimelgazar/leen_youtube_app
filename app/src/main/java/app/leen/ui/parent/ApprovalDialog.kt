package app.leen.ui.parent

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.leen.AppModel
import app.leen.ApprovalKind
import app.leen.ApprovalKind.CHANNEL
import app.leen.ApprovalKind.NEVER
import app.leen.ApprovalKind.VIDEO
import app.leen.Approvable
import app.leen.ApprovalRequest
import app.leen.data.Channel
import app.leen.data.lacking
import app.leen.ui.common.AvatarImage

/** Asks for which children to approve something, and first what, if that is not known yet. */
@Composable
fun ApprovalDialog(model: AppModel, request: ApprovalRequest) {
    val close = model.approval::close
    when (request) {
        ApprovalRequest.Loading -> AlertDialog(
            onDismissRequest = close,
            confirmButton = { TextButton(close) { Text("Cancel") } },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    CircularProgressIndicator()
                    Text("Looking it up")
                }
            },
        )
        is ApprovalRequest.Failed -> AlertDialog(
            onDismissRequest = close,
            confirmButton = { TextButton(close) { Text("Close") } },
            title = { Text("Nothing to approve") },
            text = { Text(request.message) },
        )
        is ApprovalRequest.Ready -> Choose(model, request, close)
    }
}

@Composable
private fun Choose(model: AppModel, request: ApprovalRequest.Ready, close: () -> Unit) {
    val item = request.item
    val video = (item as? Approvable.OfVideo)?.video
    val channel = (item as? Approvable.OfChannel)?.channel
        ?: video?.let { Channel(it.channelId, it.channelTitle) }
        ?: return
    var kind by remember(request) { mutableStateOf(request.kind ?: if (video != null) VIDEO else CHANNEL) }
    // Approving lists only the children still without it. Hiding can also be undone here, so it lists all.
    val everyone = model.family.profiles
    val listed = when (kind) {
        VIDEO -> everyone.lacking(checkNotNull(video))
        CHANNEL -> everyone.lacking(channel)
        NEVER -> everyone
    }
    val hiddenFor = if (video == null) emptySet() else model.childrenNotSeeing(video)
    var children by remember(request, kind) {
        mutableStateOf(if (kind == NEVER && hiddenFor.isNotEmpty()) hiddenFor else listed.mapTo(mutableSetOf()) { it.id }.toSet())
    }

    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (video == null || kind == CHANNEL) channel.title else video.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (video != null && request.kind == null) KindPicker(kind) { kind = it }
                Text(
                    when {
                        listed.isEmpty() -> "Already approved for all children."
                        kind == VIDEO -> "Adds only this video."
                        kind == CHANNEL -> "Adds every video from ${channel.title}, including ones it uploads later."
                        else -> "Keeps this video away even if its channel is approved."
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column {
                    listed.forEach { profile ->
                        val ticked = profile.id in children
                        Row(
                            Modifier.fillMaxWidth()
                                .toggleable(ticked, role = Role.Checkbox) { on ->
                                    children = if (on) children + profile.id else children - profile.id
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Checkbox(ticked, null)
                            AvatarImage(profile.avatar, 44.dp)
                            Text(profile.name, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when (kind) {
                        VIDEO -> checkNotNull(video).let { model.approveVideo(it, model.childrenWith(it) + children) }
                        CHANNEL -> model.approveChannelOf(channel, model.childrenWith(channel) + children)
                        NEVER -> model.hideVideo(checkNotNull(video), children)
                    }
                    close()
                },
                enabled = children.isNotEmpty() || (kind == NEVER && hiddenFor.isNotEmpty()),
            ) { Text(if (kind == NEVER) "Save" else "Approve") }
        },
        dismissButton = { TextButton(close) { Text("Cancel") } },
    )
}

@Composable
private fun KindPicker(chosen: ApprovalKind, onChoose: (ApprovalKind) -> Unit) = SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
    val labels = mapOf(VIDEO to "This video", CHANNEL to "Whole channel", NEVER to "Never show")
    labels.entries.forEachIndexed { index, (kind, label) ->
        SegmentedButton(
            selected = kind == chosen,
            onClick = { onChoose(kind) },
            shape = SegmentedButtonDefaults.itemShape(index, labels.size),
            icon = {},
        ) { Text(label, maxLines = 1) }
    }
}
