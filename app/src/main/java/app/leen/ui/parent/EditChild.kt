package app.leen.ui.parent

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.GetContent
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.leen.AppModel
import app.leen.Screen
import app.leen.data.Avatar
import app.leen.data.Profile
import app.leen.ui.common.AvatarImage
import app.leen.ui.common.BackButton
import java.util.UUID
import kotlinx.coroutines.launch

private val SUGGESTED = listOf("🐰", "🦁", "🐼", "🦄", "🍓").map { Avatar(it) }

/** Creates a profile, optionally as a copy of another one, or edits its name and picture. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditChild(model: AppModel, screen: Screen.EditChild, onDone: (String) -> Unit, onCancel: () -> Unit) {
    val existing = screen.id?.let(model.family::profile)
    // The very first child cannot be skipped: there would be nobody to watch as.
    val canCancel = !screen.firstRun
    BackHandler { if (canCancel) onCancel() }

    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var avatar by remember { mutableStateOf(existing?.avatar ?: SUGGESTED[model.family.profiles.size % SUGGESTED.size]) }
    var copyFrom by remember { mutableStateOf<Profile?>(null) }
    var pickingEmoji by remember { mutableStateOf(false) }
    var choosingChild by remember { mutableStateOf(false) }
    var photoFailed by remember { mutableStateOf(false) }
    var framing by remember { mutableStateOf<Bitmap?>(null) }
    val changed = existing == null || name.trim() != existing.name || avatar != existing.avatar
    // Photos tried here but not saved.
    DisposableEffect(Unit) { onDispose(model::cleanPhotos) }
    val scope = rememberCoroutineScope()
    val pickPhoto = rememberLauncherForActivityResult(GetContent()) { uri ->
        if (uri != null) scope.launch {
            framing = model.photos.open(uri)
            photoFailed = framing == null
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(28.dp).widthIn(max = 760.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (canCancel) BackButton(onCancel)
            Text(
                when {
                    existing != null -> "Edit ${existing.name}"
                    screen.firstRun -> "Add your first child"
                    else -> "Add a child"
                },
                style = MaterialTheme.typography.headlineLarge,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Box {
                AvatarImage(
                    avatar, 116.dp,
                    Modifier.clip(CircleShape).clickable { pickPhoto.launch("image/*") }
                        .semantics { contentDescription = "Choose a photo" },
                )
                Icon(
                    Icons.Default.Edit, null,
                    Modifier.align(Alignment.BottomEnd).size(36.dp)
                        .background(MaterialTheme.colorScheme.secondary, CircleShape).padding(8.dp),
                    tint = MaterialTheme.colorScheme.onSecondary,
                )
            }
            OutlinedTextField(
                name, { name = it.take(24) },
                Modifier.weight(1f), label = { Text("Name") }, singleLine = true, shape = RoundedCornerShape(18.dp),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Picture", style = MaterialTheme.typography.titleLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                SUGGESTED.forEach { choice ->
                    val chosen = avatar == choice
                    AvatarImage(
                        choice, 72.dp,
                        Modifier.border(4.dp, if (chosen) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape)
                            .padding(6.dp).clip(CircleShape).clickable { avatar = choice },
                    )
                }
                Button({ pickingEmoji = true }, Modifier.height(52.dp)) { Text("More emoji") }
                Button(
                    { pickPhoto.launch("image/*") },
                    Modifier.height(52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                ) { Text("Use a photo") }
            }
            if (photoFailed) Text("That picture could not be opened. Try another one.", color = MaterialTheme.colorScheme.error)
        }
        if (existing == null && model.family.profiles.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Approved videos", style = MaterialTheme.typography.titleLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(copyFrom == null, { copyFrom = null }, { Text("Start empty") })
                    FilterChip(
                        copyFrom != null,
                        { choosingChild = true },
                        { Text(copyFrom?.let { "Copying from ${it.name}" } ?: "Copy from another child") },
                    )
                }
            }
        }
        Button(
            onClick = {
                val id = existing?.id ?: UUID.randomUUID().toString()
                val base = existing ?: copyFrom?.copy(id = id, watchedOn = "", watchedSeconds = 0, extraMinutes = 0)
                val profile = base?.copy(name = name.trim(), avatar = avatar) ?: Profile(id, name.trim(), avatar)
                model.saveProfile(profile)
                onDone(id)
            },
            enabled = name.isNotBlank() && changed,
            modifier = Modifier.height(54.dp),
            shape = RoundedCornerShape(18.dp),
        ) { Text(if (existing == null) "Add child" else "Save") }
    }

    framing?.let { photo ->
        FramePhoto(
            photo,
            onDone = { frame ->
                framing = null
                scope.launch {
                    val path = model.photos.save(photo, frame.crop(photo.width, photo.height))
                    photoFailed = path == null
                    if (path != null) avatar = avatar.copy(photo = path)
                }
            },
            onClose = { framing = null },
        )
    }
    if (pickingEmoji) EmojiPicker(
        onPick = {
            avatar = Avatar(it)
            pickingEmoji = false
        },
        onClose = { pickingEmoji = false },
    )
    if (choosingChild) ChooseChild(
        model.family.profiles,
        onChoose = {
            copyFrom = it
            choosingChild = false
        },
        onClose = { choosingChild = false },
    )
}

@Composable
private fun ChooseChild(children: List<Profile>, onChoose: (Profile) -> Unit, onClose: () -> Unit) = AlertDialog(
    onDismissRequest = onClose,
    title = { Text("Copy from which child?") },
    text = {
        LazyColumn {
            items(children, key = { it.id }) { child ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { onChoose(child) }.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    AvatarImage(child.avatar, 56.dp)
                    Column {
                        Text(child.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${count(child.channels.size, "channel")}, ${count(child.videos.size, "single video")}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    },
    confirmButton = { TextButton(onClose) { Text("Cancel") } },
)
