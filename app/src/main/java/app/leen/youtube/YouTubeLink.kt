package app.leen.youtube

import java.net.URI
import java.net.URLDecoder

/** What a YouTube address points at. */
sealed interface YouTubeLink {
    data class Video(val id: String) : YouTubeLink {
        val url get() = "https://www.youtube.com/watch?v=$id"
    }

    /** [url] may use a handle such as `/@name`, so it still has to be looked up. */
    data class Channel(val url: String) : YouTubeLink

    companion object {
        private val VIDEO_ID = Regex("[A-Za-z0-9_-]{11}")
        private val URL = Regex("""https?://\S+""")

        /** Finds a link in pasted or shared text. Returns null for ordinary words. */
        fun parse(text: String): YouTubeLink? {
            val trimmed = text.trim()
            if (Regex("@[\\w.\\-·]+").matches(trimmed)) return Channel("https://www.youtube.com/$trimmed")
            val address = URL.find(trimmed)?.value
                ?: trimmed.takeIf { Regex("""(www\.|m\.)?(youtube\.com|youtu\.be)/\S+""").matches(it) }?.let { "https://$it" }
                ?: return null
            val uri = runCatching { URI(address) }.getOrNull() ?: return null
            val host = uri.host?.lowercase() ?: return null
            val parts = uri.rawPath.orEmpty().split('/').filter { it.isNotEmpty() }

            if (host == "youtu.be") return video(parts.firstOrNull())
            if (host != "youtube.com" && !host.endsWith(".youtube.com")) return null
            val first = parts.firstOrNull() ?: return null
            return when {
                first == "watch" -> video(query(uri, "v"))
                first in setOf("shorts", "live", "embed", "v") -> video(parts.getOrNull(1))
                first.startsWith("@") || first.startsWith("%40") -> Channel("https://www.youtube.com/$first")
                first in setOf("channel", "c", "user") && parts.size > 1 ->
                    Channel("https://www.youtube.com/$first/${parts[1]}")
                else -> null
            }
        }

        private fun video(id: String?): Video? = id?.takeIf { VIDEO_ID.matches(it) }?.let(::Video)

        private fun query(uri: URI, name: String): String? =
            uri.rawQuery?.split('&')
                ?.firstOrNull { it.startsWith("$name=") }
                ?.let { URLDecoder.decode(it.substringAfter('='), "UTF-8") }
    }
}
