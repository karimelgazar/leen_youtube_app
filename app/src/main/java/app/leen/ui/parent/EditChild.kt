package app.leen.ui.parent

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.GetContent
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.leen.AppModel
import app.leen.Screen
import app.leen.data.Avatar
import app.leen.data.Profile
import app.leen.ui.LeenColors
import app.leen.ui.common.AvatarImage
import app.leen.ui.common.BackButton
import java.util.UUID
import kotlinx.coroutines.launch

private val AVATARS = listOf(
    "🐰" to 0xFFF7B8C4, "🦁" to 0xFFFFD37A, "🐼" to 0xFFA9DDB5, "🦊" to 0xFFFFC09A, "🐸" to 0xFFCBE88F, "🐥" to 0xFF9BD8EC,
    "🦋" to 0xFFFFE08A, "🐬" to 0xFFBFD4FA, "🐢" to 0xFFFFCFA8, "🦄" to 0xFFD9C6F5, "🐱" to 0xFF93D9CF, "🍓" to 0xFFFFE3E3,
).map { (emoji, color) -> Avatar(emoji, color.toInt()) }

/** Creates a profile, optionally as a copy of another one, or edits its name and picture. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditChild(model: AppModel, screen: Screen.EditChild, onDone: (String) -> Unit, onCancel: () -> Unit) {
    val existing = screen.id?.let(model.family::profile)
    // The very first child cannot be skipped: there would be nobody to watch as.
    val canCancel = !screen.firstRun
    BackHandler { if (canCancel) onCancel() }

    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var avatar by remember { mutableStateOf(existing?.avatar ?: AVATARS[model.family.profiles.size % AVATARS.size]) }
    var copyFrom by remember { mutableStateOf<Profile?>(null) }
    var photoFailed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val pickPhoto = rememberLauncherForActivityResult(GetContent()) { uri ->
        if (uri != null) scope.launch {
            val path = model.photos.import(uri)
            photoFailed = path == null
            if (path != null) avatar = avatar.copy(photo = path)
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
            AvatarImage(avatar, 116.dp)
            OutlinedTextField(
                name, { name = it.take(24) },
                Modifier.weight(1f), label = { Text("Name") }, singleLine = true, shape = RoundedCornerShape(18.dp),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Picture", style = MaterialTheme.typography.titleLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AVATARS.forEach { choice ->
                    val chosen = avatar == choice
                    AvatarImage(
                        choice, 64.dp,
                        Modifier.border(4.dp, if (chosen) LeenColors.Dusk else Color.Transparent, CircleShape)
                            .clip(CircleShape).clickable { avatar = choice },
                    )
                }
            }
            OutlinedButton({ pickPhoto.launch("image/*") }) { Text("Use a photo") }
            if (photoFailed) Text("That picture could not be opened. Try another one.", color = MaterialTheme.colorScheme.error)
        }
        if (existing == null && model.family.profiles.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Approved videos", style = MaterialTheme.typography.titleLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(copyFrom == null, { copyFrom = null }, { Text("Start empty") })
                    model.family.profiles.forEach { profile ->
                        FilterChip(copyFrom?.id == profile.id, { copyFrom = profile }, { Text("Copy from ${profile.name}") })
                    }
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
            enabled = name.isNotBlank(),
            modifier = Modifier.height(54.dp),
            shape = RoundedCornerShape(18.dp),
        ) { Text(if (existing == null) "Add child" else "Save") }
    }
}
