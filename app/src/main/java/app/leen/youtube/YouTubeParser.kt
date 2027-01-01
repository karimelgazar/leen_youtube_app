package app.leen.youtube

import app.leen.data.Channel
import app.leen.data.Video
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Reads the parts we need from YouTube's own (undocumented) JSON. */
internal object YouTubeParser {

    fun videos(root: JsonElement): List<Video> = buildList {
        root.forEachObject { key, value ->
            when (key) {
                "lockupViewModel" -> lockup(value)?.let(::add)
                "videoRenderer" -> videoRenderer(value)?.let(::add)
            }
        }
    }.distinctBy { it.id }

    fun channels(root: JsonElement): List<Channel> = buildList {
        root.forEachObject { key, value ->
            if (key == "channelRenderer") {
                val id = value.text("channelId") ?: return@forEachObject
                add(
                    Channel(
                        id = id,
                        title = value["title"].label(),
                        image = value.at("thumbnail", "thumbnails").lastUrl(),
                        detail = value["videoCountText"].label(),
                    )
                )
            }
        }
    }

    fun channelPage(root: JsonElement): Channel? {
        val meta = root.at("metadata", "channelMetadataRenderer") as? JsonObject ?: return null
        return Channel(
            id = meta.text("externalId") ?: return null,
            title = meta.text("title").orEmpty(),
            image = meta.at("avatar", "thumbnails").lastUrl(),
        )
    }

    fun playerVideo(root: JsonElement): Video? {
        val details = root.at("videoDetails") as? JsonObject ?: return null
        val seconds = details.text("lengthSeconds")?.toIntOrNull() ?: 0
        return Video(
            id = details.text("videoId") ?: return null,
            title = details.text("title").orEmpty(),
            channelId = details.text("channelId").orEmpty(),
            channelTitle = details.text("author").orEmpty(),
            duration = if (seconds > 0) formatTime(seconds) else "",
        )
    }

    fun smallestSound(root: JsonElement): String? =
        (root.at("streamingData", "adaptiveFormats") as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
            .filter { it.text("mimeType").orEmpty().startsWith("audio/mp4") && it.text("url") != null }
            .minByOrNull { it.text("bitrate")?.toIntOrNull() ?: Int.MAX_VALUE }?.text("url")

    fun browseId(root: JsonElement): String? =
        (root.at("endpoint", "browseEndpoint") as? JsonObject)?.text("browseId")

    private fun lockup(item: JsonObject): Video? {
        if (item.text("contentType") != "LOCKUP_CONTENT_TYPE_VIDEO") return null
        val meta = item.at("metadata", "lockupMetadataViewModel")
        var duration = ""
        item["contentImage"]?.forEachObject { key, value ->
            if (key == "thumbnailBadgeViewModel") {
                value.text("text")?.takeIf { TIME.matches(it) }?.let { duration = it }
            }
        }
        return Video(
            id = item.text("contentId") ?: return null,
            title = (meta.at("title") as? JsonObject)?.text("content").orEmpty(),
            duration = duration,
        )
    }

    private fun videoRenderer(item: JsonObject): Video? {
        val url = (item.at("navigationEndpoint", "commandMetadata", "webCommandMetadata") as? JsonObject)?.text("url")
        if (url?.startsWith("/shorts/") == true) return null
        val run = (item.at("longBylineText", "runs") as? JsonArray)?.firstOrNull()
        return Video(
            id = item.text("videoId") ?: return null,
            title = item["title"].label(),
            channelId = (run.at("navigationEndpoint", "browseEndpoint") as? JsonObject)?.text("browseId").orEmpty(),
            channelTitle = (run as? JsonObject)?.text("text").orEmpty(),
            duration = item["lengthText"].label(),
        )
    }

    private val TIME = Regex("""\d+(:\d\d)+""")
}

fun formatTime(seconds: Int): String {
    val h = seconds / 3600
    val m = seconds / 60 % 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

private fun JsonElement?.at(vararg path: String): JsonElement? =
    path.fold(this) { element, key -> (element as? JsonObject)?.get(key) }

/** Some titles contain line breaks, which would upset our one- and two-line texts. */
private fun JsonObject.text(key: String): String? =
    (this[key] as? JsonPrimitive)?.contentOrNull?.replace(LINE_BREAKS, " ")

private val LINE_BREAKS = Regex("[\\n\\r\\u2028\\u2029]+")

/** YouTube labels are either `simpleText` or a list of `runs`. */
private fun JsonElement?.label(): String {
    val label = this as? JsonObject ?: return ""
    return label.text("simpleText")
        ?: (label["runs"] as? JsonArray)?.joinToString("") { (it as? JsonObject)?.text("text").orEmpty() }.orEmpty()
}

private fun JsonElement?.lastUrl(): String {
    val url = ((this as? JsonArray)?.lastOrNull() as? JsonObject)?.text("url") ?: return ""
    return if (url.startsWith("//")) "https:$url" else url
}

private fun JsonElement.forEachObject(visit: (key: String, value: JsonObject) -> Unit) {
    when (this) {
        is JsonObject -> forEach { (key, value) ->
            if (value is JsonObject) visit(key, value)
            value.forEachObject(visit)
        }
        is JsonArray -> forEach { it.forEachObject(visit) }
        else -> Unit
    }
}
