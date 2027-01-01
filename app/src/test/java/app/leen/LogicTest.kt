package app.leen

import app.leen.data.AppState
import app.leen.data.Avatar
import app.leen.data.Channel
import app.leen.data.PinHash
import app.leen.data.Profile
import app.leen.data.Video
import app.leen.data.withChannelFor
import app.leen.data.withVideoFor
import app.leen.data.withVideoHiddenFor
import app.leen.library.buildFeed
import app.leen.youtube.YouTubeLink
import app.leen.youtube.YouTubeParser
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    private val child = Profile("1", "Leen", Avatar("🐰", 0))
    private fun videos(vararg ids: String) = ids.map { Video(it, it) }

    @Test fun `links are recognised`() {
        val video = YouTubeLink.Video("XqZsoesa55w")
        listOf(
            "https://www.youtube.com/watch?v=XqZsoesa55w&t=3s",
            "https://m.youtube.com/watch?list=x&v=XqZsoesa55w",
            "Look! https://youtu.be/XqZsoesa55w?si=abc",
            "youtube.com/shorts/XqZsoesa55w",
        ).forEach { assertEquals(it, video, YouTubeLink.parse(it)) }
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
