package app.leen

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.leen.data.AppState
import app.leen.data.Channel
import app.leen.data.Family
import app.leen.data.ParentLock
import app.leen.data.Photos
import app.leen.data.Profile
import app.leen.data.Settings
import app.leen.data.Store
import app.leen.data.ThemeMode
import app.leen.data.Video
import app.leen.data.withChannelDetails
import app.leen.data.withChannelFor
import app.leen.data.withProfile
import app.leen.data.withVideoFor
import app.leen.data.withVideoHiddenFor
import app.leen.engine.EngineStatus
import app.leen.library.CachedVideos
import app.leen.library.VideoLibrary
import app.leen.music.MusicFinder
import app.leen.youtube.YouTube
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

/**
 * Connects the parts of the app and remembers which screen is open. Each part
 * does its own work; only actions that touch several of them belong here.
 */
class AppModel(app: Application) : AndroidViewModel(app) {
    // Saving must finish even if the screen is closed.
    private val saving = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val engine = (app as LeenApp).engine
    val youTube = YouTube()
    val family = Family(Store(File(app.filesDir, "family.json"), AppState.serializer(), AppState(), saving))
    val lock = ParentLock(family)
    val photos = Photos(app)
    val library = VideoLibrary(
        youTube,
        Store(
            File(app.cacheDir, "videos.json"),
            MapSerializer(String.serializer(), CachedVideos.serializer()),
            emptyMap(),
            saving,
        ),
        viewModelScope,
    )
    val music = MusicFinder(
        app,
        youTube,
        Store(File(app.filesDir, "music.json"), MapSerializer(String.serializer(), Float.serializer()), emptyMap(), saving),
    )
    val approval = Approval(youTube, viewModelScope)
    val exitGuard = ExitGuard(app)
    val downloadApp = DownloadApp(app)

    var screen by mutableStateOf(
        when {
            !lock.isSet -> Screen.Welcome
            family.profiles.isEmpty() -> Screen.EditChild(null, firstRun = true)
            else -> Screen.Profiles
        }
    )
        private set

    /** Ids of the channels picked in the side menu. Kept while videos play, until a profile is opened again. */
    var pickedChannels by mutableStateOf(emptyList<String>())

    private var sharedText: String? = null
    private var leftAt = 0L
    private var mayLeave = false

    init {
        listOf(engine.childPage, engine.parentPage).forEach { page ->
            page.onSignedIn = { signedIn ->
                if (signedIn != family.settings.signedIn) changeSettings { it.copy(signedIn = signedIn) }
            }
        }
        engine.start(family.settings)
    }

    fun go(to: Screen) {
        screen = to
    }

    fun openParentMode() {
        go(Screen.Parent())
        sharedText?.let(approval::ask)
        sharedText = null
    }

    /** A link shared from another app waits until the PIN is entered. */
    fun receiveShare(text: String) {
        if (!lock.isSet) return
        sharedText = text
        go(Screen.EnterPin())
    }

    /** The theme for what is on screen now: a child's own choice, or the default. */
    val theme: ThemeMode
        get() {
            val childId = when (val now = screen) {
                is Screen.Child -> now.id
                is Screen.Watch -> now.childId
                else -> null
            }
            return childId?.let(family::profile)?.theme ?: family.settings.theme
        }

    fun changeSettings(change: (Settings) -> Settings) {
        family.edit { it.copy(settings = change(it.settings)) }
        engine.update(family.settings)
    }

    fun refresh(channels: List<Channel>, force: Boolean = false) =
        library.refresh(channels, withShorts = !family.settings.hideShorts, force)

    /** A child pulled the page down: new uploads and a new mix. */
    suspend fun reload(profile: Profile) {
        library.heard = music.results()
        library.reload(profile, withShorts = !family.settings.hideShorts)
    }

    fun openChild(profile: Profile) {
        library.heard = music.results()
        pickedChannels = emptyList()
        go(Screen.Child(profile.id))
    }

    /** Videos that only listening can tell about, the ones a child sees first in front. */
    fun videosToHear(profile: Profile): List<Video> =
        if (!profile.preferNoMusic || !profile.listenForMusic) emptyList()
        else library.feed(profile).filterNot(library::titleSaysNoMusic)

    /** Runs while the app is open. Takes its time while a video plays. */
    suspend fun listenForMusic() = music.listen(
        next = { family.profiles.firstNotNullOfOrNull { child -> videosToHear(child).firstOrNull { !music.isChecked(it) } } },
        pause = { if (screen is Screen.Watch) 15_000 else 1_500 },
    )

    fun approveChannel(channel: Channel, children: Set<String>) {
        family.edit { it.withChannelFor(channel, children) }
        if (children.isNotEmpty()) refresh(listOf(channel))
    }

    /** Approves the channel behind a video, for which only the id and name are known. */
    fun approveChannelOf(channel: Channel, children: Set<String>) {
        approveChannel(channel, children)
        if (channel.image.isNotEmpty() || children.isEmpty()) return
        viewModelScope.launch {
            runCatching { youTube.channelById(channel.id) }.getOrNull()?.let { full ->
                family.edit { it.withChannelDetails(full) }
            }
        }
    }

    fun childrenWith(channel: Channel) = family.childrenWhere { p -> p.channels.any { it.id == channel.id } }

    fun childrenWith(video: Video) = family.childrenWhere { p -> p.videos.any { it.id == video.id } }

    fun childrenNotSeeing(video: Video) = family.childrenWhere { p -> p.hiddenVideos.any { it.id == video.id } }

    fun saveProfile(profile: Profile) {
        family.edit { it.withProfile(profile) }
        cleanPhotos()
        refresh(profile.channels)
    }

    /** Deletes photos no child uses any more. */
    fun cleanPhotos() = photos.keepOnly(family.profiles.mapNotNullTo(mutableSetOf()) { it.avatar.photo })

    fun approveVideo(video: Video, children: Set<String>) = family.edit { it.withVideoFor(video, children) }

    fun hideVideo(video: Video, children: Set<String>) = family.edit { it.withVideoHiddenFor(video, children) }

    fun countWatching(childId: String, seconds: Int) {
        if (seconds > 0) family.editProfile(childId) { it.watched(LocalDate.now().toString(), seconds) }
    }

    fun deleteProfile(id: String) {
        family.deleteProfile(id)
        cleanPhotos()
    }

    /** True while someone who has not entered the PIN is using the app and the parent wants it guarded. */
    val guardsExit get() = family.settings.pinToLeave && screen.isForChild && !mayLeave

    /** The PIN was entered to leave, so the next exit is fine. */
    fun allowLeaving() {
        mayLeave = true
        go(Screen.Profiles)
    }

    fun onLeave() {
        leftAt = System.currentTimeMillis()
        engine.childPage.pause()
    }

    fun onBackInFront() {
        mayLeave = false
        exitGuard.hide()
    }

    /** Parent mode locks itself after a short absence, long enough to fetch a sign-in code. */
    fun onReturn() {
        val away = System.currentTimeMillis() - leftAt
        if (leftAt > 0 && screen.needsPin && away > PARENT_AWAY_MS) {
            approval.close()
            go(Screen.Profiles)
        }
        if (engine.status == EngineStatus.FAILED) engine.start(family.settings)
    }

    private companion object {
        const val PARENT_AWAY_MS = 2 * 60_000L
    }
}
