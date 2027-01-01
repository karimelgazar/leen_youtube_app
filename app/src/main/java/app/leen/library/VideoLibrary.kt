package app.leen.library

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.leen.data.Channel
import app.leen.data.Profile
import app.leen.data.Store
import app.leen.data.Video
import app.leen.youtube.YouTube
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data class CachedVideos(val fetchedAt: Long, val withShorts: Boolean, val videos: List<Video>)

/** The videos of approved channels, kept on the device so the home screen opens instantly. */
class VideoLibrary(
    private val youTube: YouTube,
    private val store: Store<Map<String, CachedVideos>>,
    private val scope: CoroutineScope,
) {
    private val cache = mutableStateMapOf<String, CachedVideos>().apply { putAll(store.load()) }
    private val inProgress = mutableStateMapOf<String, Unit>()

    val refreshing get() = inProgress.isNotEmpty()
    var refreshFailed by mutableStateOf(false)
        private set

    fun videosOf(channel: Channel): List<Video> = cache[channel.id]?.videos.orEmpty()

    fun feed(profile: Profile): List<Video> =
        buildFeed(profile, profile.channels.associate { it.id to videosOf(it) }, LocalDate.now().toEpochDay())

    /** Gets new uploads for channels not checked recently. Old lists stay usable offline. */
    fun refresh(channels: List<Channel>, withShorts: Boolean, force: Boolean = false) {
        val now = System.currentTimeMillis()
        val due = channels.filter { channel ->
            val cached = cache[channel.id]
            channel.id !in inProgress &&
                (force || cached == null || cached.withShorts != withShorts || now - cached.fetchedAt > MAX_AGE_MS)
        }
        if (due.isEmpty()) return
        // Never keep showing Shorts from before they were turned off.
        if (!withShorts) due.forEach { if (cache[it.id]?.withShorts == true) cache.remove(it.id) }
        due.forEach { inProgress[it.id] = Unit }
        scope.launch {
            val results = due.map { channel ->
                async {
                    runCatching { youTube.channelVideos(channel, withShorts) }
                        .onSuccess { cache[channel.id] = CachedVideos(now, withShorts, it) }
                        .onFailure { Log.w("Leen", "Could not refresh a channel", it) }
                        .also { inProgress.remove(channel.id) }
                }
            }.awaitAll()
            refreshFailed = results.any { it.isFailure }
            store.save(cache.toMap())
        }
    }

    private companion object {
        const val MAX_AGE_MS = 6 * 60 * 60 * 1000L
    }
}
