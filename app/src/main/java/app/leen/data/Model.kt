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
    val lockTablet: Boolean = false,
    val signedIn: Boolean = false,
)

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
    val playNext: Boolean = false,
    val shuffle: Boolean = true,
    /** Minutes per day; 0 means no limit. */
    val dailyMinutes: Int = 0,
    val watchedOn: String = "",
    val watchedSeconds: Int = 0,
    /** Minutes a parent added for [watchedOn] only. */
    val extraMinutes: Int = 0,
) {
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

/** A photo if [photo] is set, otherwise [emoji] on a coloured circle. */
@Serializable
data class Avatar(val emoji: String, val color: Int, val photo: String? = null)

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
