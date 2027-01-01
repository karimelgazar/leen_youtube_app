package app.leen.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.leen.data.PIN_LENGTH
import kotlinx.coroutines.delay

/** Full-screen keypad, with room for something else under the text. [onComplete] returns an error message, or null when the PIN was accepted. */
@Composable
fun PinPad(
    title: String,
    help: String,
    lockedUntil: Long = 0,
    onBack: (() -> Unit)?,
    below: @Composable () -> Unit = {},
    onComplete: (String) -> String?,
) {
    var pin by remember(title) { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lockedUntil) {
        while (System.currentTimeMillis() < lockedUntil) {
            now = System.currentTimeMillis()
            delay(500)
        }
        now = System.currentTimeMillis()
        if (lockedUntil > 0) error = null
    }
    val wait = ((lockedUntil - now + 999) / 1000).coerceAtLeast(0)

    fun press(digit: String) {
        if (wait > 0 || pin.length >= PIN_LENGTH) return
        error = null
        pin += digit
        if (pin.length == PIN_LENGTH) {
            error = onComplete(pin)
            pin = ""
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
        val wide = maxWidth > maxHeight
        val words: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSurface)
                Text(help, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    repeat(PIN_LENGTH) { index ->
                        val filled = index < pin.length
                        Box(
                            Modifier.size(22.dp).clip(CircleShape)
                                .background(if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                        )
                    }
                }
                val problem = if (wait > 0) "Too many tries. Wait $wait seconds." else error
                Text(problem.orEmpty(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                below()
            }
        }
        val keys: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                listOf("123", "456", "789", " 0<").forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        row.forEach { key ->
                            when (key) {
                                ' ' -> Box(Modifier.size(84.dp))
                                '<' -> Key("⌫", "Delete") { pin = pin.dropLast(1) }
                                else -> Key(key.toString(), key.toString()) { press(key.toString()) }
                            }
                        }
                    }
                }
            }
        }
        if (wide) {
            Row(
                Modifier.padding(32.dp),
                horizontalArrangement = Arrangement.spacedBy(72.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                words(Modifier.size(width = 380.dp, height = 360.dp))
                keys()
            }
        } else {
            Column(Modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                words(Modifier.padding(bottom = 24.dp))
                keys()
            }
        }
        if (onBack != null) {
            IconButton(onBack, Modifier.align(Alignment.TopStart).padding(20.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = MaterialTheme.colorScheme.onBackground)
            }
        }
    }
}

@Composable
private fun Key(label: String, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(84.dp).clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}
