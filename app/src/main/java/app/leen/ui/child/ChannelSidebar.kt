package app.leen.ui.child

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.leen.data.Channel
import app.leen.library.findChannels
import app.leen.library.pickedFirst
import app.leen.ui.common.ChannelImage
import kotlinx.coroutines.delay

/** Long enough that the list does not jump with every letter. */
private const val TYPING_PAUSE_MS = 300L

/**
 * Slides in from the side, like the one on YouTube's website, with the approved
 * channels. Any number can be picked; they move to the top. Only the rows on
 * screen exist, so hundreds of channels cost no more than a few.
 */
@Composable
fun ChannelSidebar(
    open: Boolean,
    channels: List<Channel>,
    picked: List<String>,
    onPick: (List<String>) -> Unit,
    onClose: () -> Unit,
) {
    if (open) BackHandler(onBack = onClose)
    Shade(open, onClose)
    AnimatedVisibility(open, enter = slideInHorizontally { -it }, exit = slideOutHorizontally { -it }) {
        Surface(
            Modifier.fillMaxHeight().width(360.dp),
            shape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
        ) {
            var searching by remember { mutableStateOf(false) }
            var typed by remember { mutableStateOf("") }
            var query by remember { mutableStateOf("") }
            LaunchedEffect(typed) {
                if (typed.isNotBlank()) delay(TYPING_PAUSE_MS)
                query = typed
            }
            val endSearch = {
                searching = false
                typed = ""
            }
            if (open && searching) BackHandler(onBack = endSearch)

            val shown = remember(channels, picked, query) { pickedFirst(findChannels(channels, query), picked) }
            val list = rememberLazyListState()
            LaunchedEffect(query) { list.scrollToItem(0) }

            Column(Modifier.windowInsetsPadding(WindowInsets.ime)) {
                Box(Modifier.padding(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 4.dp).height(64.dp), contentAlignment = Alignment.Center) {
                    Crossfade(searching, label = "search") { search ->
                        if (search) SearchField(typed, { typed = it }, endSearch)
                        else Header(onClose, onSearch = { searching = true })
                    }
                }
                LazyColumn(
                    Modifier.weight(1f),
                    state = list,
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (!searching) item(key = "all", contentType = "all") {
                        Entry("All videos", picked.isEmpty(), {
                            onPick(emptyList())
                            onClose()
                        }) {
                            Box(
                                Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Default.Home, null, tint = MaterialTheme.colorScheme.onPrimary) }
                        }
                    }
                    if (shown.isEmpty() && query.isNotBlank()) item(key = "none", contentType = "none") {
                        Text("No channel with that name", Modifier.padding(20.dp), style = MaterialTheme.typography.titleMedium)
                    }
                    items(shown, key = { it.id }, contentType = { "channel" }) { channel ->
                        val isPicked = channel.id in picked
                        Entry(channel.title, isPicked, {
                            // The list holds on to its first row, and would follow it to the top.
                            list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
                            onPick(if (isPicked) picked - channel.id else picked + channel.id)
                        }, Modifier.animateItem(), check = true) { ChannelImage(channel, 56.dp) }
                    }
                }
                AnimatedVisibility(picked.isNotEmpty()) {
                    Button(onClose, Modifier.fillMaxWidth().padding(14.dp).height(56.dp)) {
                        Text("Show videos", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(onClose: () -> Unit, onSearch: () -> Unit) = Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
    Entry("Channels", selected = false, onClose, Modifier.weight(1f)) { Icon(Icons.Default.Menu, null, Modifier.size(30.dp)) }
    IconButton(onSearch, Modifier.size(56.dp)) { Icon(Icons.Default.Search, "Search channels", Modifier.size(30.dp)) }
}

@Composable
private fun SearchField(text: String, onText: (String) -> Unit, onEnd: () -> Unit) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { focus.requestFocus() }
    TextField(
        text,
        onText,
        Modifier.fillMaxWidth().focusRequester(focus),
        placeholder = { Text("Search channels") },
        leadingIcon = { IconButton(onEnd) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Close search") } },
        trailingIcon = { if (text.isNotEmpty()) IconButton({ onText("") }) { Icon(Icons.Default.Close, "Clear") } },
        singleLine = true,
        shape = CircleShape,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}

/** [check] is for rows that can be picked together with others. */
@Composable
private fun Entry(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    check: Boolean = false,
    picture: @Composable () -> Unit,
) = Row(
    modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
        .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
        .then(if (check) Modifier.toggleable(selected, role = Role.Checkbox) { onClick() } else Modifier.clickable(onClick = onClick))
        .padding(10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(16.dp),
) {
    Box(Modifier.width(56.dp).heightIn(min = 40.dp), contentAlignment = Alignment.Center) { picture() }
    Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    if (check && selected) Icon(Icons.Default.Check, null, Modifier.size(28.dp))
}

/** Covers what is behind a panel; tapping it closes the panel. */
@Composable
internal fun Shade(visible: Boolean, onClick: () -> Unit, darkness: Float = 0.45f) = AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = darkness))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick)
    )
}
