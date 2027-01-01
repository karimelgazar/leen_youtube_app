package app.leen

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.leen.data.Channel
import app.leen.data.Video
import app.leen.youtube.YouTube
import app.leen.youtube.YouTubeLink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Something a parent can approve. */
sealed interface Approvable {
    data class OfVideo(val video: Video) : Approvable
    data class OfChannel(val channel: Channel) : Approvable
}

/** What to do with it. */
enum class ApprovalKind { VIDEO, CHANNEL, NEVER }

sealed interface ApprovalRequest {
    data object Loading : ApprovalRequest
    /** Without a [kind], as for a shared link, the parent still has to choose one. */
    data class Ready(val item: Approvable, val kind: ApprovalKind? = null) : ApprovalRequest
    data class Failed(val message: String) : ApprovalRequest
}

/** Approving: finds out what a link points at, then asks who it is for. */
class Approval(private val youTube: YouTube, private val scope: CoroutineScope) {
    var request by mutableStateOf<ApprovalRequest?>(null)
        private set

    fun ask(item: Approvable, kind: ApprovalKind) {
        request = ApprovalRequest.Ready(item, kind)
    }

    fun ask(address: String) {
        val link = YouTubeLink.parse(address)
        if (link == null) {
            request = ApprovalRequest.Failed("This link is not a YouTube video or channel.")
            return
        }
        request = ApprovalRequest.Loading
        scope.launch {
            val found = runCatching { lookUp(link) }
            if (request != ApprovalRequest.Loading) return@launch // closed meanwhile
            request = found.getOrNull()?.let { ApprovalRequest.Ready(it) }
                ?: ApprovalRequest.Failed(
                    if (found.isFailure) "Could not reach YouTube. Check the internet connection and try again."
                    else "YouTube could not find this video or channel."
                )
        }
    }

    fun close() {
        request = null
    }

    suspend fun lookUp(link: YouTubeLink): Approvable? = when (link) {
        is YouTubeLink.Video -> youTube.video(link.id)?.let(Approvable::OfVideo)
        is YouTubeLink.Channel -> youTube.channel(link.url)?.let(Approvable::OfChannel)
    }
}
