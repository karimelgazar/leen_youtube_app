package app.leen.youtube

import app.leen.data.Channel
import app.leen.data.Video
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

data class SearchResults(val channels: List<Channel>, val videos: List<Video>)

/** Looks things up on YouTube without an account or an API key. */
class YouTube {
    private val http = OkHttpClient.Builder().callTimeout(25, TimeUnit.SECONDS).build()

    /** Newest uploads, about 100. YouTube keeps a separate list without Shorts for every channel. */
    suspend fun channelVideos(channel: Channel, includeShorts: Boolean): List<Video> {
        val list = (if (includeShorts) "UU" else "UULF") + channel.id.removePrefix("UC")
        val page = call("browse") { put("browseId", "VL$list") }
        return YouTubeParser.videos(page).map { it.copy(channelId = channel.id, channelTitle = channel.title) }
    }

    suspend fun search(words: String): SearchResults = coroutineScope {
        val channels = async { call("search") { put("query", words); put("params", ONLY_CHANNELS) } }
        val videos = async { call("search") { put("query", words); put("params", ONLY_VIDEOS) } }
        SearchResults(YouTubeParser.channels(channels.await()), YouTubeParser.videos(videos.await()))
    }

    suspend fun video(id: String): Video? =
        YouTubeParser.playerVideo(call("player") { put("videoId", id) })

    /**
     * About the first minute of a video's sound in its smallest form, or null if it has none.
     * YouTube often refuses pieces from further into a video.
     */
    suspend fun firstMinute(videoId: String): ByteArray? {
        val player = call("player", IPHONE) { put("videoId", videoId) }
        val sound = YouTubeParser.smallestSound(player) ?: return null
        return withContext(Dispatchers.IO) {
            val request = Request.Builder().url(sound)
                .header("User-Agent", IPHONE.agent!!)
                .header("Range", "bytes=0-${MINUTE_BYTES - 1}")
                .build()
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("YouTube answered ${response.code}")
                // Never more than asked for, even if the range was ignored.
                response.body.source().run { request(MINUTE_BYTES); readByteArray(minOf(MINUTE_BYTES, buffer.size)) }
            }
        }
    }

    suspend fun channel(url: String): Channel? {
        val id = Regex("/channel/(UC[\\w-]{22})").find(url)?.groupValues?.get(1)
            ?: YouTubeParser.browseId(call("navigation/resolve_url") { put("url", url) })
            ?: return null
        return channelById(id)
    }

    suspend fun channelById(id: String): Channel? =
        YouTubeParser.channelPage(call("browse") { put("browseId", id) })

    private suspend fun call(endpoint: String, client: Client = WEB, body: JsonObjectBuilder.() -> Unit): JsonElement =
        withContext(Dispatchers.IO) {
            val payload = buildJsonObject {
                putJsonObject("context") {
                    putJsonObject("client") {
                        put("clientName", client.name)
                        put("clientVersion", client.version)
                        put("hl", "en")
                    }
                }
                body()
            }
            val request = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/$endpoint?prettyPrint=false")
                .apply { client.agent?.let { header("User-Agent", it) } }
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("YouTube answered ${response.code}")
                Json.parseToJsonElement(response.body.string())
            }
        }

    private class Client(val name: String, val version: String, val agent: String? = null)

    private companion object {
        val WEB = Client("WEB", "2.20261215.01.00")

        /** The only kind of client that is given plain links to the sound. */
        val IPHONE = Client("IOS", "21.02.3", "com.google.ios.youtube/21.02.3 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)")
        const val MINUTE_BYTES = 380_000L
        const val ONLY_CHANNELS = "EgIQAg=="
        const val ONLY_VIDEOS = "EgIQAQ=="
    }
}
