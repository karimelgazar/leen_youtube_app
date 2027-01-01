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
import app.leen.Approvable
import app.leen.ApprovalRequest
import app.leen.data.Channel
import app.leen.ui.common.AvatarImage

private enum class Scope(val label: String) { VIDEO("This video"), CHANNEL("Whole channel"), NEVER("Never show") }

/** Opened by the heart: what to approve, and for which children. */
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
        is ApprovalRequest.Ready -> Choose(model, request.item, close)
    }
}

@Composable
private fun Choose(model: AppModel, item: Approvable, close: () -> Unit) {
    val video = (item as? Approvable.OfVideo)?.video
    val channel = (item as? Approvable.OfChannel)?.channel
        ?: video?.let { Channel(it.channelId, it.channelTitle) }
        ?: return
    var scope by remember(item) { mutableStateOf(if (video != null) Scope.VIDEO else Scope.CHANNEL) }
    val current = when (scope) {
        Scope.VIDEO -> model.childrenWith(checkNotNull(video))
        Scope.CHANNEL -> model.childrenWith(channel)
        Scope.NEVER -> model.childrenNotSeeing(checkNotNull(video))
    }
    val everyone = model.family.profiles.map { it.id }.toSet()
    // Nobody has it yet: suggest all children. Otherwise show who already does.
    var children by remember(item, scope) { mutableStateOf(current.ifEmpty { everyone }) }

    AlertDialog(
        onDismissRequest = close,
        title = { Text(video?.title ?: channel.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (video != null) ScopePicker(scope) { scope = it }
                Text(
                    when (scope) {
                        Scope.VIDEO -> "Adds only this video."
                        Scope.CHANNEL -> "Adds every video from ${channel.title}, including ones it uploads later."
                        Scope.NEVER -> "Keeps this video away even if its channel is approved."
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column {
                    model.family.profiles.forEach { profile ->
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
                    when (scope) {
                        Scope.VIDEO -> model.approveVideo(checkNotNull(video), children)
                        Scope.CHANNEL -> model.approveChannelOf(channel, children)
                        Scope.NEVER -> model.hideVideo(checkNotNull(video), children)
                    }
                    close()
                },
                enabled = children.isNotEmpty() || current.isNotEmpty(),
            ) { Text("Save") }
        },
        dismissButton = { TextButton(close) { Text("Cancel") } },
    )
}

@Composable
private fun ScopePicker(chosen: Scope, onChoose: (Scope) -> Unit) = SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
    Scope.entries.forEachIndexed { index, scope ->
        SegmentedButton(
            selected = scope == chosen,
            onClick = { onChoose(scope) },
            shape = SegmentedButtonDefaults.itemShape(index, Scope.entries.size),
            icon = {},
        ) { Text(scope.label, maxLines = 1) }
    }
}
