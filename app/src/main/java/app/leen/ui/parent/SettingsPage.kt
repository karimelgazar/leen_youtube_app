package app.leen.ui.parent

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.leen.AppModel
import app.leen.ParentTab
import app.leen.Screen
import app.leen.data.Downloader
import app.leen.data.Quality
import app.leen.data.ThemeMode
import app.leen.ui.common.SmallButton
import app.leen.ui.common.isExitGuardPermitted
import app.leen.engine.StoreExtension
import kotlinx.coroutines.launch

/** Settings for the whole app. Each child's own options are on that child's page. */
@Composable
fun SettingsPage(model: AppModel) {
    val settings = model.family.settings
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val permitted = isExitGuardPermitted(model.exitGuard)
    // Looked up again after a parent installed one and came back.
    var installed by remember { mutableStateOf(emptySet<Downloader>()) }
    LifecycleResumeEffect(Unit) {
        installed = Downloader.entries.filterTo(mutableSetOf(), model.downloadApp::isInstalled)
        onPauseOrDispose {}
    }
    val openOptions = { extension: StoreExtension ->
        model.engine.openOptions(extension) {}
        model.go(Screen.Parent(ParentTab.YOUTUBE))
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item { Text("Settings", style = MaterialTheme.typography.headlineLarge) }
        item {
            Group("Videos") {
                SwitchRow("Always hide Shorts", "Everywhere, in parent mode too.", settings.hideShorts) { on ->
                    model.changeSettings { it.copy(hideShorts = on) }
                }
                SwitchRow("Block ads", "Uses uBlock Origin.", settings.blockAds) { on ->
                    model.changeSettings { it.copy(blockAds = on) }
                }
                SwitchRow("Skip sponsors", "Jumps over paid promotions inside videos, using SponsorBlock.", settings.skipSponsors) { on ->
                    model.changeSettings { it.copy(skipSponsors = on) }
                }
                SwitchRow(
                    "Fill the whole screen",
                    "Enlarges videos until there are no black bars. This cuts a little off the edges of the picture.",
                    settings.fillScreen,
                ) { on -> model.changeSettings { it.copy(fillScreen = on) } }
                SwitchRow(
                    "Swipe for volume and brightness",
                    "While watching: up or down on the right third for volume, on the left third for brightness. Down in the middle always closes the video.",
                    settings.swipeControls,
                ) { on -> model.changeSettings { it.copy(swipeControls = on) } }
                ChoiceRow("Picture quality", "Choose a lower one if videos stutter or use too much data.", Quality.entries, settings.quality, { it.label }) { quality ->
                    model.changeSettings { it.copy(quality = quality) }
                }
                ChoiceRow(
                    "Download button",
                    when {
                        settings.downloader == Downloader.NONE -> "Choose an app to show a button over videos that downloads them."
                        settings.downloader in installed -> "Over a video, at the top right. Opens this app's download window."
                        else -> "${settings.downloader.label} is not installed, so the button is hidden."
                    },
                    Downloader.entries,
                    settings.downloader,
                    { if (it == Downloader.NONE || it in installed) it.label else "${it.label} (not installed)" },
                ) { app -> model.changeSettings { it.copy(downloader = app) } }
            }
        }
        item {
            Group("Look") {
                ChoiceRow("Theme", "Each child can have their own instead.", ThemeMode.entries, settings.theme, { it.label }) { theme ->
                    model.changeSettings { it.copy(theme = theme) }
                }
            }
        }
        item {
            Group("Fine-tuning") {
                ActionRow("SponsorBlock options", "Choose what to skip, such as intros or reminders to subscribe.", "Open", settings.skipSponsors) {
                    openOptions(StoreExtension.SPONSOR_BLOCK)
                }
                ActionRow("uBlock Origin options", "Filter lists and custom rules.", "Open", settings.blockAds) {
                    openOptions(StoreExtension.AD_BLOCK)
                }
            }
        }
        item {
            Group("YouTube account") {
                if (settings.signedIn) {
                    ActionRow("Signed in", "Children's videos play with this account.", "Sign out") {
                        scope.launch {
                            model.engine.signOut()
                            model.changeSettings { it.copy(signedIn = false) }
                        }
                    }
                } else {
                    ActionRow("Not signed in", "Signing in makes it less likely that YouTube refuses to play videos.", "Sign in") {
                        model.go(Screen.SignIn(firstRun = false))
                    }
                }
            }
        }
        item {
            Group("Keeping children inside") {
                SwitchRow(
                    "Ask for the PIN to leave the app",
                    "If a child goes Home, switches apps or keeps pressing Back, the PIN screen appears.",
                    settings.pinToLeave,
                ) { on ->
                    model.changeSettings { it.copy(pinToLeave = on) }
                    if (on && !model.exitGuard.isPermitted) context.startActivity(model.exitGuard.permissionScreen())
                }
                if (settings.pinToLeave && !permitted) {
                    ActionRow("One more step", "Allow Leen to display over other apps, or Home will still work.", "Allow") {
                        context.startActivity(model.exitGuard.permissionScreen())
                    }
                }
                ActionRow("Parent PIN", "4 digits.", "Change") { model.go(Screen.CreatePin(firstRun = false)) }
            }
        }
        item {
            val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            Text("Leen $version by KarimCodes", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun Group(title: String, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.widthIn(max = 760.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    Text(title, style = MaterialTheme.typography.titleLarge)
    Surface(shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.padding(vertical = 8.dp), content = content)
    }
}

@Composable
internal fun SwitchRow(title: String, detail: String, on: Boolean, onChange: (Boolean) -> Unit) =
    OptionRow(title, detail, Modifier.toggleable(on, role = Role.Switch, onValueChange = onChange)) { Switch(on, null) }

@Composable
internal fun ActionRow(title: String, detail: String, action: String, enabled: Boolean = true, onClick: () -> Unit) =
    OptionRow(title, detail) { SmallButton(action, onClick, enabled = enabled) }

@Composable
internal fun <T> ChoiceRow(
    title: String,
    detail: String,
    choices: List<T>,
    chosen: T,
    label: (T) -> String,
    onChoose: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    OptionRow(title, detail) {
        Box {
            SmallButton(label(chosen), { open = true }, trailingIcon = Icons.Default.ArrowDropDown)
            DropdownMenu(open, { open = false }) {
                choices.forEach { choice ->
                    DropdownMenuItem({ Text(label(choice)) }, {
                        open = false
                        onChoose(choice)
                    })
                }
            }
        }
    }
}

@Composable
private fun OptionRow(title: String, detail: String, modifier: Modifier = Modifier, control: @Composable () -> Unit) = Row(
    modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(20.dp),
) {
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    control()
}
