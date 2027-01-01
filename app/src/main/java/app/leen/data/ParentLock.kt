package app.leen.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue

/** Guards parent mode. After five wrong tries the keypad rests for 30 seconds. */
class ParentLock(private val family: Family, private val now: () -> Long = System::currentTimeMillis) {
    private var wrongTries = 0

    var lockedUntil by mutableLongStateOf(0L)
        private set

    val isSet get() = family.state.pin != null

    fun setPin(pin: String) = family.edit { it.copy(pin = PinHash.of(pin)) }

    fun unlock(pin: String): Boolean {
        if (now() < lockedUntil) return false
        if (family.state.pin?.matches(pin) == true) {
            wrongTries = 0
            return true
        }
        if (++wrongTries >= MAX_TRIES) {
            wrongTries = 0
            lockedUntil = now() + REST_MS
        }
        return false
    }

    private companion object {
        const val MAX_TRIES = 5
        const val REST_MS = 30_000L
    }
}
