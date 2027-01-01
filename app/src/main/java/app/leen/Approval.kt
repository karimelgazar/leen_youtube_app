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

sealed interface ApprovalRequest {
    data object Loading : ApprovalRequest
    data class Ready(val item: Approvable) : ApprovalRequest
    data class Failed(val message: String) : ApprovalRequest
}

/** The heart button: finds out what a link points at, then asks who it is for. */
class Approval(private val youTube: YouTube, private val scope: CoroutineScope) {
    var request by mutableStateOf<ApprovalRequest?>(null)
        private set

    fun ask(item: Approvable) {
        request = ApprovalRequest.Ready(item)
    }

    fun ask(address: String) {
        val link = YouTubeLink.parse(address)
        if (link == null) {
            request = ApprovalRequest.Failed("Open a video or a channel first, then tap the heart.")
            return
        }
        request = ApprovalRequest.Loading
        scope.launch {
            val found = runCatching { lookUp(link) }
            if (request != ApprovalRequest.Loading) return@launch // closed meanwhile
            request = found.getOrNull()?.let(ApprovalRequest::Ready)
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
