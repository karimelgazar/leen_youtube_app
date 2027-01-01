package app.leen.data

import kotlinx.serialization.Serializable

/** Everything the app remembers. Stored only on this device. */
@Serializable
data class AppState(
    val pin: PinHash? = null,
    val settings: Settings = Settings(),
    val profiles: List<Profile> = emptyList(),
)

@Serializable
data class Settings(
    val hideShorts: Boolean = true,
    val blockAds: Boolean = true,
    val skipSponsors: Boolean = true,
    val quality: Quality = Quality.P1080,
    /** Crop videos so they reach every edge of the screen. */
    val fillScreen: Boolean = false,
    /** Swiping up or down over a video changes its volume or brightness. */
    val swipeControls: Boolean = true,
    /** The app that the download button over a video opens. */
    val downloader: Downloader = Downloader.YTDLNIS,
    val theme: ThemeMode = ThemeMode.LIGHT,
    /** Ask for the PIN when a child tries to leave the app. */
    val pinToLeave: Boolean = true,
    val signedIn: Boolean = false,
)

@Serializable
enum class ThemeMode(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
}

/**
 * Apps that download a shared YouTube link. [id] is the app's package and [screen]
 * the part that takes the link. New ones also go under "queries" in the manifest.
 */
@Serializable
enum class Downloader(val label: String, val id: String, val screen: String) {
    NONE("No button", "", ""),
    YTDLNIS("YTDLnis", "com.deniscerri.ytdl", "ShareActivity"),
    SEAL("Seal", "com.junkfood.seal", "QuickDownloadActivity"),
    SEAL_PLUS("Seal Plus", "com.maheshtechnicals.sealplus", "QuickDownloadActivity"),
    NEWPIPE("NewPipe", "org.schabi.newpipe", "RouterActivity"),
    PIPEPIPE("PipePipe", "InfinityLoop1309.NewPipeEnhanced", "RouterActivity"),
    LIBRETUBE("LibreTube", "com.github.libretube", "DownloadActivity"),
}

/** [id] is YouTube's own name for the quality. */
@Serializable
enum class Quality(val id: String, val label: String) {
    AUTO("auto", "Automatic"),
    P360("medium", "360p"),
    P480("large", "480p"),
    P720("hd720", "720p"),
    P1080("hd1080", "1080p"),
}

@Serializable
data class Profile(
    val id: String,
    val name: String,
    val avatar: Avatar,
    val channels: List<Channel> = emptyList(),
    val videos: List<Video> = emptyList(),
    /** Videos never shown, even when their channel is approved. */
    val hiddenVideos: List<Video> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    /** Null follows the app's default. */
    val theme: ThemeMode? = null,
    val playNext: Boolean = false,
    val shuffle: Boolean = true,
    /** Videos whose title says they have no music come first. */
    val preferNoMusic: Boolean = false,
    /** Also listens to videos to find out. Only counts together with [preferNoMusic]. */
    val listenForMusic: Boolean = false,
    /** Minutes per day; 0 means no limit. */
    val dailyMinutes: Int = 0,
    val watchedOn: String = "",
    val watchedSeconds: Int = 0,
    /** Minutes a parent added for [watchedOn] only. */
    val extraMinutes: Int = 0,
) {
    /** Whether a parent's approval covers this video, by itself or through its channel. */
    fun allows(video: Video): Boolean =
        hiddenVideos.none { it.id == video.id } &&
            (videos.any { it.id == video.id } || channels.any { it.id == video.channelId })

    /** A playlist never brings back a video whose approval was taken away. */
    fun playable(playlist: Playlist): List<Video> = playlist.videos.filter(::allows)

    fun secondsLeft(today: String): Int? {
        if (dailyMinutes == 0) return null
        if (watchedOn != today) return dailyMinutes * 60
        return ((dailyMinutes + extraMinutes) * 60 - watchedSeconds).coerceAtLeast(0)
    }

    fun watched(today: String, seconds: Int): Profile =
        if (watchedOn == today) copy(watchedSeconds = watchedSeconds + seconds)
        else copy(watchedOn = today, watchedSeconds = seconds, extraMinutes = 0)

    fun withExtraMinutes(today: String, minutes: Int): Profile =
        watched(today, 0).let { it.copy(extraMinutes = it.extraMinutes + minutes) }
}

/** Videos a parent lined up to play one after the other. */
@Serializable
data class Playlist(val id: String, val name: String, val videos: List<Video>)

/** A photo if [photo] is set, otherwise [emoji] on a circle coloured to match. */
@Serializable
data class Avatar(val emoji: String, val photo: String? = null)

@Serializable
data class Channel(val id: String, val title: String, val image: String = "", val detail: String = "")

@Serializable
data class Video(
    val id: String,
    val title: String,
    val channelId: String = "",
    val channelTitle: String = "",
    val duration: String = "",
)
