package app.leen.library

import app.leen.data.Profile
import app.leen.data.Video
import kotlin.random.Random

/**
 * Builds a child's home screen from approved content only. Channels take turns,
 * so one busy channel cannot crowd out the others.
 *
 * @param seed keeps a shuffled order stable, for example for one day.
 * @param new ids of videos that were just found; they come first.
 */
fun buildFeed(
    profile: Profile,
    byChannel: Map<String, List<Video>>,
    seed: Long,
    new: Set<String> = emptySet(),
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
        .sortedBy { it.id !in new }
}
