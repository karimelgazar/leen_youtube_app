package app.leen.library

import app.leen.data.Profile
import app.leen.data.Video
import app.leen.music.Heard
import kotlin.random.Random

/**
 * Builds a child's home screen from approved content only. Channels take turns,
 * so one busy channel cannot crowd out the others.
 *
 * @param seed keeps a shuffled order stable, for example for one day.
 * @param musicRank sorts the whole feed first, lowest in front.
 * @param new ids of videos that were just found; they come first.
 */
fun buildFeed(
    profile: Profile,
    byChannel: Map<String, List<Video>>,
    seed: Long,
    new: Set<String> = emptySet(),
    musicRank: (Video) -> Int = { 0 },
): List<Video> {
    val hidden = profile.hiddenVideos.mapTo(HashSet()) { it.id }
    val sources = buildList {
        if (profile.videos.isNotEmpty()) add(profile.videos)
        profile.channels.forEach { add(byChannel[it.id].orEmpty()) }
    }.let { all ->
        if (!profile.shuffle) return@let all
        val random = Random(seed)
        all.shuffled(random).map { it.shuffled(random) }
    }

    val longest = sources.maxOfOrNull { it.size } ?: 0
    return (0 until longest)
        .flatMap { row -> sources.mapNotNull { it.getOrNull(row) } }
        .filter { it.id !in hidden }
        .distinctBy { it.id }
        .map { Triple(it, musicRank(it), it.id !in new) }
        .sortedWith(compareBy({ it.second }, { it.third }))
        .map { it.first }
}

/** 0 for videos without music, 2 for music, 1 when nobody knows. */
fun musicRank(titleSaysNoMusic: Boolean, heard: Heard?): Int = when {
    titleSaysNoMusic || heard == Heard.NO_MUSIC -> 0
    heard == Heard.MUSIC -> 2
    else -> 1
}
