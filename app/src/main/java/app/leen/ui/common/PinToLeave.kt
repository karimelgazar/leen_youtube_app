package app.leen.ui.common

import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.leen.ExitGuard
import app.leen.data.ParentLock

/** Whether Android lets us cover other apps. Checked again each time the parent comes back from its settings. */
@Composable
fun isExitGuardPermitted(guard: ExitGuard): Boolean {
    var permitted by remember { mutableStateOf(guard.isPermitted) }
    LifecycleResumeEffect(guard) {
        permitted = guard.isPermitted
        onPauseOrDispose {}
    }
    return permitted
}

/** Shown when a child tries to leave: a parent can, a child goes back to the videos. */
@Composable
fun PinToLeave(lock: ParentLock, onUnlocked: () -> Unit, onStay: () -> Unit) = PinPad(
    title = "Ask a parent",
    help = "The PIN is needed to leave Leen.",
    lockedUntil = lock.lockedUntil,
    onBack = null,
    below = { Button(onStay, Modifier.height(60.dp)) { Text("Back to the videos") } },
) { pin ->
    if (lock.unlock(pin)) {
        onUnlocked()
        null
    } else "That PIN is not right."
}
