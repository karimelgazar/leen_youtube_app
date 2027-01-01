package app.leen

import app.leen.data.AppState
import app.leen.data.Avatar
import app.leen.data.Channel
import app.leen.data.PinHash
import app.leen.data.Profile
import app.leen.data.Playlist
import app.leen.data.Crop
import app.leen.data.Framing
import app.leen.data.lacking
import app.leen.ui.child.PROFILES_MARGIN
import app.leen.ui.child.howManyFit
import app.leen.ui.child.layOutProfiles
import app.leen.ui.child.skyHeight
import app.leen.data.Video
import app.leen.data.withChannelFor
import app.leen.data.withVideoFor
import app.leen.data.withPlaylist
import app.leen.data.withVideoHiddenFor
import app.leen.data.withoutPlaylist
import app.leen.data.findEmoji
import app.leen.data.parseEmoji
import app.leen.data.typedEmoji
import app.leen.library.buildFeed
import app.leen.library.findChannels
import app.leen.library.musicRank
import app.leen.library.onlyFrom
import app.leen.library.pickedFirst
import app.leen.music.Heard
import app.leen.youtube.YouTubeLink
import app.leen.youtube.YouTubeParser
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    private val child = Profile("1", "Leen", Avatar("🐰"))
    private fun videos(vararg ids: String) = ids.map { Video(it, it) }

    @Test fun `links are recognised`() {
        val video = YouTubeLink.Video("XqZsoesa55w")
        listOf(
            "https://www.youtube.com/watch?v=XqZsoesa55w&t=3s",
            "https://m.youtube.com/watch?list=x&v=XqZsoesa55w",
            "Look! https://youtu.be/XqZsoesa55w?si=abc",
            "youtube.com/shorts/XqZsoesa55w",
        ).forEach { assertEquals(it, video, YouTubeLink.parse(it)) }
        assertEquals("downloaders get a link back to the same video", video, YouTubeLink.parse(video.url))
        val channel = YouTubeLink.Channel("https://www.youtube.com/@Pinkfong")
        listOf("@Pinkfong", "https://m.youtube.com/@Pinkfong/videos").forEach { assertEquals(channel, YouTubeLink.parse(it)) }
    }

    @Test fun `words and foreign links are not YouTube links`() {
        listOf("baby shark", "https://evil.example/watch?v=XqZsoesa55w", "https://notyoutube.com/watch?v=XqZsoesa55w", "https://m.youtube.com/")
            .forEach { assertNull(it, YouTubeLink.parse(it)) }
    }

    @Test fun `channels take turns and hidden videos stay out`() {
        val profile = child.copy(
            channels = listOf(Channel("A", "A"), Channel("B", "B")),
            videos = videos("own"),
            hiddenVideos = videos("a2"),
            shuffle = false,
        )
        val feed = buildFeed(profile, mapOf("A" to videos("a1", "a2", "a3"), "B" to videos("b1"), "C" to videos("c1")), 1)
        assertEquals(listOf("own", "a1", "b1", "a3"), feed.map { it.id })
    }

    @Test fun `shuffle is stable for a day and keeps every video`() {
        val profile = child.copy(channels = listOf(Channel("A", "A")))
        val all = mapOf("A" to (1..30).map { Video("v$it", "") })
        assertEquals(buildFeed(profile, all, 7), buildFeed(profile, all, 7))
        assertEquals(all.getValue("A").toSet(), buildFeed(profile, all, 7).toSet())
    }

    @Test fun `a new mix changes the order and puts new videos first`() {
        val profile = child.copy(channels = listOf(Channel("A", "A"), Channel("B", "B")))
        val all = mapOf("A" to (1..30).map { Video("a$it", "") }, "B" to (1..30).map { Video("b$it", "") })
        val before = buildFeed(profile, all, 1)
        val after = buildFeed(profile, all, 2, new = setOf("a7", "b9"))
        assertEquals(before.toSet(), after.toSet())
        assertEquals(setOf("a7", "b9"), after.take(2).map { it.id }.toSet())
        assertNotEquals(before, buildFeed(profile, all, 2))
    }

    @Test fun `videos without music come first, unknown ones before music`() {
        val profile = child.copy(channels = listOf(Channel("A", "A")), shuffle = false)
        val heard = mapOf("music" to Heard.MUSIC, "quiet" to Heard.NO_MUSIC, "label" to Heard.MUSIC)
        val feed = buildFeed(
            profile, mapOf("A" to videos("music", "unknown", "fresh", "quiet", "label")), 1, new = setOf("fresh"),
        ) { musicRank(titleSaysNoMusic = it.id == "label", heard[it.id]) }
        assertEquals(listOf("quiet", "label", "fresh", "unknown", "music"), feed.map { it.id })
    }

    @Test fun `picked channels come first and decide the feed`() {
        val channels = listOf("a", "b", "c", "d").map { Channel(it, it) }
        assertEquals(listOf("c", "a", "b", "d"), pickedFirst(channels, listOf("c", "a", "gone")).map { it.id })
        val feed = listOf(Video("1", "", "a"), Video("2", "", "b"), Video("3", "", "c"))
        assertEquals(listOf("1", "3"), feed.onlyFrom(listOf("c", "a")).map { it.id })
        assertEquals(feed, feed.onlyFrom(emptyList()))
    }

    @Test fun `channels are found however they are spelled`() {
        val channels = listOf("Coco Melon", "أناشيد الأطفال", "Peppa Pig").map { Channel(it, it) }
        fun found(query: String) = findChannels(channels, query).map { it.title }
        assertEquals(listOf("Coco Melon"), found("cocom"))
        assertEquals(listOf("Peppa Pig"), found("pig pep"))
        assertEquals(listOf("أناشيد الأطفال"), found("اناشيد اط"))
        assertEquals(emptyList<String>(), found("zzz"))
        assertEquals(3, found("  ").size)
    }

    @Test fun `as many picked channels are shown as fit beside the others' number`() {
        assertEquals(3, howManyFit(listOf(100, 100, 100), total = 3, more = 40, gap = 10, room = 320))
        assertEquals(2, howManyFit(listOf(100, 100, 100), total = 4, more = 40, gap = 10, room = 320))
        assertEquals(1, howManyFit(listOf(100, 100), total = 2, more = 40, gap = 10, room = 200))
        assertEquals(0, howManyFit(listOf(100, 100), total = 2, more = 40, gap = 10, room = 120))
    }

    @Test fun `daily limit counts down, can be extended and resets`() {
        assertNull(child.secondsLeft("mon"))
        val limited = child.copy(dailyMinutes = 1).watched("mon", 45)
        assertEquals(15, limited.secondsLeft("mon"))
        assertEquals(0, limited.watched("mon", 60).secondsLeft("mon"))
        assertEquals(15 + 15 * 60, limited.withExtraMinutes("mon", 15).secondsLeft("mon"))
        assertEquals(60, limited.withExtraMinutes("mon", 15).secondsLeft("tue"))
    }

    @Test fun `approving reaches exactly the chosen children`() {
        val family = AppState(profiles = listOf(child, child.copy(id = "2")))
        val video = Video("v", "V")
        val one = family.withVideoFor(video, setOf("1"))
        assertEquals(listOf(listOf(video), emptyList()), one.profiles.map { it.videos })
        assertEquals(listOf(emptyList(), listOf(video)), one.withVideoFor(video, setOf("2")).profiles.map { it.videos })
        val hidden = one.withVideoHiddenFor(video, setOf("1"))
        assertEquals(emptyList<Video>(), hidden.profiles[0].videos)
        assertEquals(emptyList<Video>(), hidden.withVideoFor(video, setOf("1")).profiles[0].hiddenVideos)
        val channel = Channel("A", "A")
        val both = family.withChannelFor(channel, setOf("1", "2"))
        assertEquals(both, both.withChannelFor(channel, setOf("1", "2")))
    }

    @Test fun `playlists drop videos that are no longer approved`() {
        val songs = Video("s", "Song", channelId = "A")
        val single = Video("x", "Single")
        val playlist = Playlist("p", "Bedtime", listOf(songs, single, Video("z", "Other", channelId = "B")))
        val profile = child.copy(channels = listOf(Channel("A", "A")), videos = listOf(single)).withPlaylist(playlist)
        assertEquals(listOf(songs, single), profile.playable(playlist))
        assertEquals(listOf(single), profile.copy(channels = emptyList()).playable(playlist))
        assertEquals(listOf(single), profile.copy(hiddenVideos = listOf(songs)).playable(playlist))
        assertEquals(listOf(playlist.copy(name = "New")), profile.withPlaylist(playlist.copy(name = "New")).playlists)
        assertEquals(emptyList<Playlist>(), profile.withoutPlaylist("p").playlists)
    }

    @Test fun `profiles saved by the first version still open`() {
        val old = """{"settings":{"lockTablet":true},"profiles":[{"id":"1","name":"Leen","avatar":{"emoji":"🐥","color":-6563604}}]}"""
        val state = Json { ignoreUnknownKeys = true }.decodeFromString(AppState.serializer(), old)
        assertEquals(Avatar("🐥"), state.profiles.single().avatar)
        assertNull(state.profiles.single().theme)
    }

    @Test fun `emoji are found by typing them or by words`() {
        val list = parseEmoji("🐰|Animals|rabbit face bunny أرنب\n🦁|Animals|lion face\n")
        assertEquals("🐰", findEmoji(list, "bunny fa").single().symbol)
        assertEquals("🐰", findEmoji(list, "أرنب").single().symbol)
        assertEquals("🦁", typedEmoji("rab🦁"))
        assertEquals("👨‍👩‍👧", typedEmoji("👨‍👩‍👧"))
        assertNull(typedEmoji("lion 1"))
    }

    @Test fun `profiles never touch the corner drawing`() {
        for ((width, height) in listOf(1097f to 686f, 686f to 1097f, 1280f to 800f, 800f to 480f)) for (count in 2..25) {
            val plan = layOutProfiles(count, width, height)
            val u = skyHeight(width, height, plan.sky)
            val what = "$count on $width x $height: $plan"
            if (plan.scrolls) {
                assertTrue(what, PROFILES_MARGIN + plan.width(plan.columns) <= width - u * 1.32f)
                continue
            }
            val right = (width + plan.width(plan.columns)) / 2
            val bottom = plan.top + plan.height((count + plan.columns - 1) / plan.columns)
            assertTrue(what, plan.top >= PROFILES_MARGIN && right <= width && bottom <= height)
            assertTrue(what, bottom <= height - u * 0.9f || right <= width - u)
            assertTrue(what, bottom <= height - u * 0.38f || right <= width - u * 1.32f)
        }
        assertEquals(160f, layOutProfiles(3, 1097f, 686f).picture)
    }

    @Test fun `a framed photo always fills the circle`() {
        assertEquals(Crop(200f, 0f, 400f), Framing().crop(800, 400))
        assertEquals(Crop(0f, 0f, 400f), Framing(1f, x = 9f, y = 9f).within(800, 400).crop(800, 400))
        assertEquals(Crop(600f, 200f, 200f), Framing(2f, x = -9f, y = -9f).within(800, 400).crop(800, 400))
        assertEquals(Framing.MAX_ZOOM, Framing(50f).within(10, 10).zoom)
    }

    @Test fun `only children without something are asked about`() {
        val song = Video("s", "Song", channelId = "A")
        val has = child.copy(id = "has", channels = listOf(Channel("A", "A")))
        val single = child.copy(id = "single", videos = listOf(song))
        val hidden = has.copy(id = "hidden", hiddenVideos = listOf(song))
        val all = listOf(has, single, hidden, child.copy(id = "none"))
        assertEquals(listOf("single", "none"), all.lacking(Channel("A", "A")).map { it.id })
        assertEquals(listOf("hidden", "none"), all.lacking(song).map { it.id })
    }

    @Test fun `pin is checked against its hash`() {
        val hash = PinHash.of("1234")
        assertTrue(hash.matches("1234"))
        assertFalse(hash.matches("4321"))
        assertFalse(hash.toString().contains("1234"))
    }

    @Test fun `search results skip Shorts and playlists`() {
        val json = """{"a":[
          {"videoRenderer":{"videoId":"v1","title":{"runs":[{"text":"One"}]},"lengthText":{"simpleText":"2:17"},
            "longBylineText":{"runs":[{"text":"Chan","navigationEndpoint":{"browseEndpoint":{"browseId":"UC1"}}}]}}},
          {"videoRenderer":{"videoId":"s1","navigationEndpoint":{"commandMetadata":{"webCommandMetadata":{"url":"/shorts/s1"}}}}},
          {"lockupViewModel":{"contentId":"PL1","contentType":"LOCKUP_CONTENT_TYPE_PLAYLIST"}},
          {"lockupViewModel":{"contentId":"v2","contentType":"LOCKUP_CONTENT_TYPE_VIDEO",
            "metadata":{"lockupMetadataViewModel":{"title":{"content":"Two"}}},
            "contentImage":{"x":[{"thumbnailBadgeViewModel":{"text":"1:54"}}]}}}]}"""
        assertEquals(
            listOf(Video("v1", "One", "UC1", "Chan", "2:17"), Video("v2", "Two", duration = "1:54")),
            YouTubeParser.videos(Json.parseToJsonElement(json)),
        )
    }
}
