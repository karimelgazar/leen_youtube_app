package app.leen.library

import app.leen.data.Channel
import app.leen.data.Video
import app.leen.music.simplify

/** The side menu's order: picked channels in front, in the order they were picked, then the rest. */
fun pickedFirst(channels: List<Channel>, picked: List<String>): List<Channel> {
    val byId = channels.associateBy { it.id }
    val front = picked.mapNotNull(byId::get)
    return front + (channels - front.toSet())
}

/** Channels whose name contains every typed word, however it is spelled, spaced or capitalised. */
fun findChannels(channels: List<Channel>, query: String): List<Channel> {
    val words = simplify(query).split(' ').filter { it.isNotEmpty() }
    if (words.isEmpty()) return channels
    return channels.filter { channel ->
        val name = simplify(channel.title).replace(" ", "")
        words.all { it in name }
    }
}

/** Only videos of the [picked] channels, or all of them when none is picked. */
fun List<Video>.onlyFrom(picked: List<String>): List<Video> =
    if (picked.isEmpty()) this else picked.toSet().let { ids -> filter { it.channelId in ids } }
