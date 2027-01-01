package app.leen.ui.parent

import android.graphics.Paint
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.leen.data.Emoji
import app.leen.data.findEmoji
import app.leen.data.parseEmoji
import app.leen.data.typedEmoji
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Any emoji: browse, search in English or Arabic, or type one with the keyboard. */
@Composable
fun EmojiPicker(onPick: (String) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val all by produceState(emptyList<Emoji>()) {
        value = withContext(Dispatchers.IO) {
            val paint = Paint()
            val text = context.assets.open("emoji.txt").use { it.readBytes().decodeToString() }
            // Older tablets cannot draw the newest emoji.
            parseEmoji(text).filter { paint.hasGlyph(it.symbol) }.sortedBy { it.group != "Animals & Nature" }
        }
    }
    var query by remember { mutableStateOf("") }
    val groups = remember(all, query) { findEmoji(all, query).groupBy { it.group } }

    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.padding(24.dp).widthIn(max = 640.dp).heightIn(max = 620.dp), shape = RoundedCornerShape(28.dp)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { text -> typedEmoji(text)?.let(onPick) ?: run { query = text } },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search, or type an emoji") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                )
                LazyVerticalGrid(GridCells.Adaptive(60.dp), Modifier.weight(1f)) {
                    groups.forEach { (group, emojis) ->
                        item(span = { GridItemSpan(maxLineSpan) }, contentType = "group") {
                            Text(group, Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.titleSmall)
                        }
                        items(emojis, key = { it.symbol }, contentType = { "emoji" }) { emoji ->
                            Box(
                                Modifier.size(60.dp).clip(RoundedCornerShape(16.dp)).clickable { onPick(emoji.symbol) },
                                contentAlignment = Alignment.Center,
                            ) { Text(emoji.symbol, fontSize = 32.sp, lineHeight = 40.sp) }
                        }
                    }
                    if (all.isNotEmpty() && groups.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                        Text("No emoji found. Try another word.", Modifier.padding(24.dp), textAlign = TextAlign.Center)
                    }
                }
                TextButton(onClose, Modifier.align(Alignment.End)) { Text("Cancel") }
            }
        }
    }
}
