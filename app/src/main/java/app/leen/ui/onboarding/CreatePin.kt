package app.leen.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.leen.ui.common.PinPad

/** Asks for a new PIN twice. [onCancel] is null on first run, when a PIN is required. */
@Composable
fun CreatePin(onCancel: (() -> Unit)?, onCreated: (String) -> Unit) {
    var first by remember { mutableStateOf<String?>(null) }
    var mismatch by remember { mutableStateOf(false) }
    if (onCancel != null) BackHandler(onBack = onCancel)
    if (first == null) {
        PinPad(
            title = "Choose a parent PIN",
            help = if (mismatch) "The two PINs were different. Choose one again."
            else "You will need these 4 digits to open parent mode. Pick something your child won't guess.",
            onBack = onCancel,
        ) {
            first = it
            null
        }
    } else {
        PinPad(
            title = "Enter it once more",
            help = "This makes sure you can get back in. There is no way to recover a forgotten PIN.",
            onBack = { first = null },
        ) {
            if (it == first) onCreated(it)
            else {
                mismatch = true
                first = null
            }
            null
        }
    }
}
