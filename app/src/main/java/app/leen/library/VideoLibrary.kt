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
import app.leen.music.Heard
import app.leen.music.saysNoMusic
import app.leen.youtube.YouTube
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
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
    /** A child with hundreds of channels must not ask YouTube for all of them at once. */
    private val connections = Semaphore(8)
    private val inProgress = mutableStateMapOf<String, Unit>()

    /** How often each child asked for a new mix since the app started. */
    private val mixes = mutableStateMapOf<String, Int>()

    /** Videos found by the last [reload], shown first. */
    private var new by mutableStateOf(emptySet<String>())

    /** What listening found so far. Set between visits, so that videos never move under a child's finger. */
    var heard by mutableStateOf(emptyMap<String, Heard>())
    private val titleResults = ConcurrentHashMap<String, Boolean>()

    val refreshing get() = inProgress.isNotEmpty()
    var refreshFailed by mutableStateOf(false)
        private set

    fun videosOf(channel: Channel): List<Video> = cache[channel.id]?.videos.orEmpty()

    fun feed(profile: Profile): List<Video> = buildFeed(
        profile,
        profile.channels.associate { it.id to videosOf(it) },
        seed = LocalDate.now().toEpochDay() + 1_000_003L * (mixes[profile.id] ?: 0),
        new = new,
        musicRank = { video ->
            if (!profile.preferNoMusic) 0
            else musicRank(titleSaysNoMusic(video), if (profile.listenForMusic) heard[video.id] else null)
        },
    )

    fun titleSaysNoMusic(video: Video) = titleResults.getOrPut(video.title) { saysNoMusic(video.title) }

    /** Looks for new uploads, then mixes this child's videos again, all in one step. Also mixes offline. */
    suspend fun reload(profile: Profile, withShorts: Boolean) = coroutineScope {
        val now = System.currentTimeMillis()
        // Children pull again and again; YouTube need not hear about every time.
        val due = profile.channels.filter { now - (cache[it.id]?.fetchedAt ?: 0) > MIN_AGE_MS }
        val found = due.map { channel ->
            async {
                channel.id to runCatching { fetch(channel, withShorts) }
                    .onFailure { Log.w("Leen", "Could not refresh a channel", it) }.getOrNull()
            }
        }.awaitAll()
        ensureActive()
        if (due.isNotEmpty()) {
            new = found.flatMapTo(HashSet()) { (id, videos) ->
                val known = cache[id]?.videos?.mapTo(HashSet()) { it.id } ?: return@flatMapTo emptyList()
                videos.orEmpty().map { it.id }.filter { it !in known }
            }
            found.forEach { (id, videos) -> if (videos != null) cache[id] = CachedVideos(now, withShorts, videos) }
            refreshFailed = found.any { it.second == null }
            store.save(cache.toMap())
        }
        mixes[profile.id] = (mixes[profile.id] ?: 0) + 1
    }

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
                    runCatching { fetch(channel, withShorts) }
                        .onSuccess { cache[channel.id] = CachedVideos(now, withShorts, it) }
                        .onFailure { Log.w("Leen", "Could not refresh a channel", it) }
                        .also { inProgress.remove(channel.id) }
                }
            }.awaitAll()
            refreshFailed = results.any { it.isFailure }
            store.save(cache.toMap())
        }
    }

    private suspend fun fetch(channel: Channel, withShorts: Boolean) =
        connections.withPermit { youTube.channelVideos(channel, withShorts) }

    private companion object {
        const val MIN_AGE_MS = 60 * 1000L
        const val MAX_AGE_MS = 6 * 60 * 60 * 1000L
    }
}
