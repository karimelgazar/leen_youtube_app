package app.leen.ui.parent

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.leen.AppModel
import app.leen.ExitGuard
import app.leen.ui.common.isExitGuardPermitted
import app.leen.ParentTab
import app.leen.Screen
import app.leen.data.Profile
import app.leen.ui.common.AvatarImage

/** Parent mode: the children, all of YouTube, and the settings. */
@Composable
fun Parent(model: AppModel, tab: ParentTab) {
    val exit = { model.go(Screen.Profiles) }
    BackHandler(onBack = exit)
    if (model.engine.parentPage.isFullScreen && tab == ParentTab.YOUTUBE) {
        ParentYouTube(model)
        return
    }
    Row(Modifier.fillMaxSize()) {
        NavigationRail(containerColor = MaterialTheme.colorScheme.surface, windowInsets = WindowInsets(0)) {
            Spacer(Modifier.height(12.dp))
            Tab("Children", Icons.Default.Face, tab == ParentTab.CHILDREN) { model.go(Screen.Parent(ParentTab.CHILDREN)) }
            Tab("Settings", Icons.Default.Settings, tab == ParentTab.SETTINGS) { model.go(Screen.Parent(ParentTab.SETTINGS)) }
            Tab("YouTube", Icons.Default.PlayArrow, tab == ParentTab.YOUTUBE) { model.go(Screen.Parent(ParentTab.YOUTUBE)) }
            Spacer(Modifier.weight(1f))
            Tab("Exit", Icons.AutoMirrored.Filled.ExitToApp, false, exit)
            Spacer(Modifier.height(12.dp))
        }
        when (tab) {
            ParentTab.CHILDREN -> Children(model)
            ParentTab.YOUTUBE -> ParentYouTube(model)
            ParentTab.SETTINGS -> SettingsPage(model)
        }
    }
}

@Composable
private fun Tab(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) =
    NavigationRailItem(selected, onClick, icon = { Icon(icon, null) }, label = { Text(label) })

@Composable
private fun Children(model: AppModel) = LazyColumn(
    Modifier.fillMaxSize(),
    contentPadding = PaddingValues(28.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
) {
    item { Text("Children", style = MaterialTheme.typography.headlineLarge) }
    if (model.family.settings.pinToLeave) item { ExitGuardReminder(model.exitGuard) }
    items(model.family.profiles, key = { it.id }) { profile ->
        ChildRow(profile) { model.go(Screen.ManageChild(profile.id)) }
    }
    item {
        Button({ model.go(Screen.EditChild(null)) }, Modifier.height(52.dp), shape = RoundedCornerShape(18.dp)) {
            Icon(Icons.Default.Add, null)
            Spacer(Modifier.width(8.dp))
            Text("Add a child")
        }
    }
}

/** Without this permission the Home gesture still gets a child out. */
@Composable
private fun ExitGuardReminder(guard: ExitGuard) {
    if (isExitGuardPermitted(guard)) return
    val context = LocalContext.current
    Surface(
        Modifier.widthIn(max = 760.dp).fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Row(
            Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text("Children can still leave the app", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Allow Leen to display over other apps, so it can ask for the PIN when they go Home.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Button({ context.startActivity(guard.permissionScreen()) }) { Text("Allow") }
        }
    }
}

@Composable
private fun ChildRow(profile: Profile, onClick: () -> Unit) = Surface(
    Modifier.widthIn(max = 760.dp).fillMaxWidth(),
    shape = RoundedCornerShape(24.dp),
) {
    Row(
        Modifier.clickable(onClick = onClick).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        AvatarImage(profile.avatar, 68.dp)
        Column {
            Text(profile.name, style = MaterialTheme.typography.titleLarge)
            Text(
                "${count(profile.channels.size, "channel")} and ${count(profile.videos.size, "single video")} approved",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

internal fun count(number: Int, thing: String) = "$number $thing${if (number == 1) "" else "s"}"
