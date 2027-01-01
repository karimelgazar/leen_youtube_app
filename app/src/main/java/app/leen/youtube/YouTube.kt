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

    suspend fun channel(url: String): Channel? {
        val id = Regex("/channel/(UC[\\w-]{22})").find(url)?.groupValues?.get(1)
            ?: YouTubeParser.browseId(call("navigation/resolve_url") { put("url", url) })
            ?: return null
        return channelById(id)
    }

    suspend fun channelById(id: String): Channel? =
        YouTubeParser.channelPage(call("browse") { put("browseId", id) })

    private suspend fun call(endpoint: String, body: JsonObjectBuilder.() -> Unit): JsonElement =
        withContext(Dispatchers.IO) {
            val payload = buildJsonObject {
                putJsonObject("context") {
                    putJsonObject("client") {
                        put("clientName", "WEB")
                        put("clientVersion", "2.20261215.01.00")
                        put("hl", "en")
                    }
                }
                body()
            }
            val request = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/$endpoint?prettyPrint=false")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("YouTube answered ${response.code}")
                Json.parseToJsonElement(response.body.string())
            }
        }

    private companion object {
        const val ONLY_CHANNELS = "EgIQAg=="
        const val ONLY_VIDEOS = "EgIQAQ=="
    }
}
