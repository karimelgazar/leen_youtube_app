package app.leen.ui.parent

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.leen.AppModel
import app.leen.Approvable
import app.leen.Screen
import app.leen.data.Channel
import app.leen.data.Profile
import app.leen.data.ThemeMode
import app.leen.data.Video
import app.leen.ui.common.AvatarImage
import app.leen.ui.common.BackButton
import app.leen.ui.common.ChannelImage
import app.leen.ui.common.SmallButton
import app.leen.ui.common.Thumbnail
import app.leen.youtube.SearchResults
import app.leen.youtube.YouTubeLink
import java.time.LocalDate
import kotlinx.coroutines.CancellationException

private val LIMITS = listOf(0, 15, 30, 45, 60, 90, 120, 180)

/** One child's whitelist and options. */
@Composable
fun ManageChild(model: AppModel, profile: Profile) {
    val back = { model.go(Screen.Parent()) }
    BackHandler(onBack = back)
    val search = remember { SearchState() }
    var deleting by remember { mutableStateOf(false) }
    var showChannels by rememberSaveable { mutableStateOf(false) }
    var showVideos by rememberSaveable { mutableStateOf(false) }
    var showHidden by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(search.submitted) { search.run(model) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            // The buttons move to a second line when a phone has no room for them.
            FlowRow(
                itemVerticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    BackButton(back)
                    AvatarImage(profile.avatar, 72.dp)
                    Text(profile.name, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.headlineLarge)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    SmallButton("Edit", { model.go(Screen.EditChild(profile.id)) }, icon = Icons.Default.Edit)
                    SmallButton("Delete", { deleting = true }, icon = Icons.Default.Delete, danger = true)
                }
            }
        }
        item { Heading("Add channels and videos") }
        item { SearchField(search) }
        searchResults(model, profile, search)

        item { Heading("Playlists") }
        if (profile.playlists.isEmpty()) item { Hint("Line up approved videos to play one after the other. ${profile.name} taps the playlist to start it.") }
        items(profile.playlists, key = { "p" + it.id }) { playlist ->
            val videos = profile.playable(playlist)
            ItemRow(
                playlist.name,
                count(videos.size, "video"),
                picture = { videos.firstOrNull()?.let { Thumbnail(it, Modifier.width(112.dp).aspectRatio(16 / 9f).clip(RoundedCornerShape(12.dp))) } },
                action = { SmallButton("Edit", { model.go(Screen.EditPlaylist(profile.id, playlist.id)) }, icon = Icons.Default.Edit) },
            )
        }
        item { Button({ model.go(Screen.EditPlaylist(profile.id, null)) }) { Text("Make a playlist") } }
        item { Box(Modifier.padding(top = 18.dp, bottom = 18.dp)) { Options(model, profile) } }

        section("Approved channels", "${count(profile.channels.size, "channel")} approved", showChannels, { showChannels = !showChannels }) {
            if (profile.channels.isEmpty()) item { Hint("None yet. Search above, or approve one while browsing YouTube.") }
            items(profile.channels, key = { "c" + it.id }) { channel ->
                ChannelRow(channel) { RemoveButton(channel.title) { model.approveChannel(channel, model.childrenWith(channel) - profile.id) } }
            }
        }
        section("Approved single videos", "${count(profile.videos.size, "video")} approved", showVideos, { showVideos = !showVideos }) {
            if (profile.videos.isEmpty()) item { Hint("None yet. Search above, or approve one while browsing YouTube.") }
            items(profile.videos, key = { "v" + it.id }) { video ->
                VideoRow(video) { RemoveButton(video.title) { model.approveVideo(video, model.childrenWith(video) - profile.id) } }
            }
        }
        if (profile.hiddenVideos.isNotEmpty()) {
            section("Never shown", "${count(profile.hiddenVideos.size, "video")} hidden", showHidden, { showHidden = !showHidden }) {
                items(profile.hiddenVideos, key = { "h" + it.id }) { video ->
                    VideoRow(video) { RemoveButton(video.title) { model.hideVideo(video, model.childrenNotSeeing(video) - profile.id) } }
                }
            }
        }
    }

    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("Delete ${profile.name}?") },
            text = { Text("This removes the profile and its approved channels and videos from this device.") },
            confirmButton = {
                TextButton({
                    back()
                    model.deleteProfile(profile.id)
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton({ deleting = false }) { Text("Keep") } },
        )
    }
}

@Composable
private fun Options(model: AppModel, profile: Profile) {
    val today = LocalDate.now().toString()
    fun edit(change: (Profile) -> Profile) = model.family.editProfile(profile.id, change)
    Group("Options for ${profile.name}") {
        SwitchRow("Play the next video automatically", "Only approved videos. When off, the app returns to the pictures.", profile.playNext) { on ->
            edit { it.copy(playNext = on) }
        }
        SwitchRow("Mix up the videos every day", "Pulling the videos down mixes them again. When off, each channel's newest videos come first.", profile.shuffle) { on ->
            edit { it.copy(shuffle = on) }
        }
        SwitchRow(
            "Prioritize videos without music (experimental)",
            "Videos whose title says so, such as \u2068بدون موسيقى\u2069 or \u201cno music\u201d, come first. Nothing is hidden.",
            profile.preferNoMusic,
        ) { on -> edit { it.copy(preferNoMusic = on) } }
        if (profile.preferNoMusic) Box(Modifier.padding(start = 32.dp)) {
            val toHear = remember(profile) { model.videosToHear(profile) }
            val progress = if (toHear.isEmpty()) "" else " Checked ${toHear.count(model.music::isChecked)} of ${toHear.size} so far."
            SwitchRow(
                "Use a local AI model to recognize music",
                "Also listens to the first minute of the other videos, on this device. Needs about 0.4 MB per video, only on Wi-Fi. " +
                    "It can mistake singing without instruments for music.$progress",
                profile.listenForMusic,
            ) { on -> edit { it.copy(listenForMusic = on) } }
        }
        ChoiceRow(
            "Theme", "${profile.name} can also switch this from their picture.", listOf(null) + ThemeMode.entries, profile.theme,
            { it?.label ?: "App default" },
        ) { theme -> edit { it.copy(theme = theme) } }
        ChoiceRow(
            "Daily limit", "Watching time per day.", LIMITS, profile.dailyMinutes,
            { if (it == 0) "No limit" else "$it minutes" },
        ) { minutes -> edit { it.copy(dailyMinutes = minutes) } }
        profile.secondsLeft(today)?.let { left ->
            ActionRow("${(left + 59) / 60} minutes left today", "Extra time counts for today only.", "Add 15 minutes") {
                edit { it.withExtraMinutes(today, 15) }
            }
        }
    }
}

// region Search

private class SearchState {
    var text by mutableStateOf("")
    var submitted by mutableStateOf("")
    var results by mutableStateOf<SearchResults?>(null)
    var busy by mutableStateOf(false)
    var failed by mutableStateOf(false)

    fun clear() {
        text = ""
        submitted = ""
    }

    /** Accepts a link as well as words. */
    suspend fun run(model: AppModel) {
        results = null
        failed = false
        busy = submitted.isNotBlank()
        if (!busy) return
        try {
            val link = YouTubeLink.parse(submitted)
            results = if (link == null) model.youTube.search(submitted) else when (val found = model.approval.lookUp(link)) {
                is Approvable.OfChannel -> SearchResults(listOf(found.channel), emptyList())
                is Approvable.OfVideo -> SearchResults(emptyList(), listOf(found.video))
                null -> SearchResults(emptyList(), emptyList())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed = true
        }
        busy = false
    }
}

@Composable
private fun SearchField(search: SearchState) {
    val keyboard = LocalSoftwareKeyboardController.current
    OutlinedTextField(
        value = search.text,
        onValueChange = { search.text = it },
        modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
        placeholder = { Text("Channel name, video title or YouTube link") },
        leadingIcon = { Icon(Icons.Default.Search, null) },
        trailingIcon = {
            if (search.text.isNotEmpty()) IconButton(search::clear) { Icon(Icons.Default.Close, "Clear search") }
        },
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {
            search.submitted = search.text.trim()
            keyboard?.hide()
        }),
    )
}

private fun LazyListScope.searchResults(model: AppModel, profile: Profile, search: SearchState) {
    if (search.busy) item { LinearProgressIndicator(Modifier.widthIn(max = 760.dp).fillMaxWidth()) }
    if (search.failed) item { Hint("Could not reach YouTube. Check the internet connection and search again.") }
    val results = search.results ?: return
    if (results.channels.isEmpty() && results.videos.isEmpty()) item { Hint("Nothing found.") }
    items(results.channels.take(6), key = { "sc" + it.id }) { channel ->
        val added = profile.channels.any { it.id == channel.id }
        ChannelRow(channel) {
            AddButton("Add channel", added) {
                val children = model.childrenWith(channel)
                model.approveChannel(channel, if (added) children - profile.id else children + profile.id)
            }
        }
    }
    items(results.videos.take(12), key = { "sv" + it.id }) { video ->
        val added = profile.videos.any { it.id == video.id }
        VideoRow(video) {
            AddButton("Add video", added) {
                val children = model.childrenWith(video)
                model.approveVideo(video, if (added) children - profile.id else children + profile.id)
            }
        }
    }
}

// endregion

// region Rows

@Composable
private fun AddButton(label: String, added: Boolean, onClick: () -> Unit) =
    if (added) SmallButton("Added", onClick, icon = Icons.Default.Check) else Button(onClick) { Text(label) }

@Composable
private fun RemoveButton(what: String, onClick: () -> Unit) =
    IconButton(onClick) { Icon(Icons.Default.Close, "Remove $what") }

@Composable
private fun Heading(text: String) = Text(text, Modifier.padding(top = 18.dp), style = MaterialTheme.typography.titleLarge)

/** A heading that shows how many there are, and opens the list when tapped. */
private fun LazyListScope.section(
    title: String,
    summary: String,
    open: Boolean,
    onToggle: () -> Unit,
    content: LazyListScope.() -> Unit,
) {
    item(key = title) {
        Surface(
            onToggle,
            Modifier.widthIn(max = 760.dp).fillMaxWidth().semantics { stateDescription = if (open) "Open" else "Closed" },
            shape = RoundedCornerShape(24.dp),
        ) {
            Row(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleLarge)
                    Text(summary, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(if (open) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, null, Modifier.size(32.dp))
            }
        }
    }
    if (open) content()
}

@Composable
private fun Hint(text: String) = Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
internal fun ChannelRow(channel: Channel, action: @Composable () -> Unit) = ItemRow(
    channel.title, channel.detail,
    picture = { ChannelImage(channel, 56.dp) },
    action = action,
)

@Composable
internal fun VideoRow(video: Video, action: @Composable () -> Unit) = ItemRow(
    video.title, listOf(video.channelTitle, video.duration).filter { it.isNotEmpty() }.joinToString(", "),
    picture = { Thumbnail(video, Modifier.width(112.dp).aspectRatio(16 / 9f).clip(RoundedCornerShape(12.dp))) },
    action = action,
)

@Composable
private fun ItemRow(title: String, detail: String, picture: @Composable () -> Unit, action: @Composable () -> Unit) = Surface(
    Modifier.widthIn(max = 760.dp).fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
) {
    Row(
        Modifier.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        picture()
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (detail.isNotEmpty()) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        action()
    }
}

// endregion
