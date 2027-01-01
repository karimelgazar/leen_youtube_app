package app.leen.music

import android.content.Context
import android.net.ConnectivityManager
import android.os.Process
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.mutableStateMapOf
import app.leen.data.Store
import app.leen.data.Video
import app.leen.youtube.YouTube
import java.io.IOException
import java.util.concurrent.Executors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** What listening to a video's first minute told. */
enum class Heard { NO_MUSIC, MUSIC, UNSURE }

/**
 * Listens to videos one at a time, quietly in the background, and remembers the
 * result so each video is fetched only once.
 */
class MusicFinder(
    private val context: Context,
    private val youTube: YouTube,
    private val store: Store<Map<String, Float>>,
) {
    /** How much music each video has, or [NOTHING_TO_HEAR]. */
    private val scores = mutableStateMapOf<String, Float>().apply { putAll(store.load()) }

    fun isChecked(video: Video) = video.id in scores

    fun results(): Map<String, Heard> = scores.mapValues { (_, score) ->
        when {
            score == NOTHING_TO_HEAR -> Heard.UNSURE
            score >= MUSIC_FROM -> Heard.MUSIC
            score <= NO_MUSIC_TO -> Heard.NO_MUSIC
            else -> Heard.UNSURE
        }
    }

    /**
     * Runs until cancelled. [next] gives the video to listen to, or null when all are
     * done; [pause] is the rest between two videos.
     */
    suspend fun listen(next: () -> Video?, pause: () -> Long) {
        val worker = Executors.newSingleThreadExecutor { work ->
            Thread({ Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND); work.run() }, "music")
        }.asCoroutineDispatcher()
        var ear: MusicEar? = null
        try {
            withContext(worker) {
                while (true) {
                    val video = next()
                    if (video == null || !onFreeNetwork()) {
                        // Nothing to do for now: give the memory back.
                        ear?.close()
                        ear = null
                        delay(IDLE_MS)
                        continue
                    }
                    val began = SystemClock.elapsedRealtime()
                    try {
                        val sound = youTube.firstMinute(video.id)
                        val fetched = SystemClock.elapsedRealtime()
                        val score = sound?.let { (ear ?: MusicEar(context).also { ear = it }).listen(it) }
                        remember(video, score ?: NOTHING_TO_HEAR)
                        Log.i("Leen", "heard ${video.id}: music=$score, ${(sound?.size ?: 0) / 1000} kB in ${fetched - began} ms, listened ${SystemClock.elapsedRealtime() - fetched} ms")
                        delay(pause())
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: IOException) {
                        // No internet, or YouTube wants fewer requests.
                        Log.w("Leen", "Could not fetch the sound of a video", e)
                        delay(BACK_OFF_MS)
                    } catch (e: Exception) {
                        Log.w("Leen", "Could not listen to a video", e)
                        remember(video, NOTHING_TO_HEAR)
                        delay(pause())
                    }
                }
            }
        } finally {
            // Runs after the last piece of work, never in the middle of it.
            ear?.close()
            worker.close()
        }
    }

    private fun remember(video: Video, score: Float) {
        scores[video.id] = score
        store.save(scores.toMap())
    }

    private fun onFreeNetwork() = !context.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered

    private companion object {
        const val NOTHING_TO_HEAR = -1f

        // Measured on 36 children's videos: songs score 0.65 and more, recitation 0.15 and less.
        const val MUSIC_FROM = 0.5f
        const val NO_MUSIC_TO = 0.2f
        const val IDLE_MS = 10_000L
        const val BACK_OFF_MS = 5 * 60_000L
    }
}
