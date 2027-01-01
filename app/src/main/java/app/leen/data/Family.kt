package app.leen.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** The saved family data: profiles, whitelists and settings. Every change is stored right away. */
class Family(private val store: Store<AppState>) {
    var state by mutableStateOf(store.load())
        private set

    val profiles get() = state.profiles
    val settings get() = state.settings

    fun edit(change: (AppState) -> AppState) {
        state = change(state)
        store.save(state)
    }

    fun profile(id: String): Profile? = profiles.firstOrNull { it.id == id }

    fun childrenWhere(matches: (Profile) -> Boolean): Set<String> = profiles.filter(matches).mapTo(mutableSetOf()) { it.id }

    fun editProfile(id: String, change: (Profile) -> Profile) {
        profile(id)?.let { profile -> edit { it.withProfile(change(profile)) } }
    }

    fun deleteProfile(id: String) = edit { s -> s.copy(profiles = s.profiles.filter { it.id != id }) }
}
