package app.leen.engine

import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.leen.data.Settings
import org.json.JSONObject
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebRequestError

data class Playback(
    val videoId: String,
    val time: Float,
    val duration: Float,
    val paused: Boolean,
    val ended: Boolean,
    val buffering: Boolean,
    val ad: Boolean,
    val height: Int,
    /** The first picture of this video is on the page. */
    val picture: Boolean,
    val problem: String,
)

/** One browser page. The child page can only ever open the video it was told to play. */
class WebPage(private val runtime: GeckoRuntime, private val isChild: Boolean) {
    val session = GeckoSession()

    var url by mutableStateOf("")
        private set
    var canGoBack by mutableStateOf(false)
        private set
    var isFullScreen by mutableStateOf(false)
        private set
    var playback by mutableStateOf<Playback?>(null)
        private set

    /** The last page could not be opened, for example without internet. */
    var loadFailed by mutableStateOf(false)
        private set

    var settings = Settings()
        set(value) {
            field = value
            sendConfig()
        }

    /** Called when YouTube reports whether someone is signed in. */
    var onSignedIn: (Boolean) -> Unit = {}

    private var allowedVideo: String? = null

    /** YouTube's player is loaded and healthy, so the next video can go straight into it. */
    private var reusable = false

    /** What the last tap on play or pause asked for. Trusted until the page agrees. */
    private var wantsPaused: Boolean? = null
    private var wantedAt = 0L
    private var extension: WebExtension? = null
    private var port: WebExtension.Port? = null

    init {
        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest,
            ): GeckoResult<AllowOrDeny> {
                val allowed = if (isChild) childMayOpen(request.uri, request.isRedirect) else parentMayOpen(request.uri)
                if (!allowed) Log.i(TAG, "blocked a page (child=$isChild, host=${Uri.parse(request.uri).host})")
                return if (allowed) GeckoResult.allow() else GeckoResult.deny()
            }

            override fun onLoadError(session: GeckoSession, uri: String?, error: WebRequestError): GeckoResult<String>? {
                Log.w(TAG, "page failed to load: ${error.code}")
                loadFailed = true
                return null
            }

            override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession>? {
                // No extra windows: open allowed links in this page instead.
                if (!isChild && parentMayOpen(uri)) load(uri)
                return null
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                this@WebPage.canGoBack = canGoBack
            }

            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: List<ContentPermission>,
                hasUserGesture: Boolean,
            ) {
                this@WebPage.url = url.orEmpty()
            }
        }
        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
                isFullScreen = fullScreen
            }

            override fun onCrash(session: GeckoSession) = reopen()

            override fun onKill(session: GeckoSession) = reopen()
        }
        session.permissionDelegate = object : GeckoSession.PermissionDelegate {
            override fun onContentPermissionRequest(
                session: GeckoSession,
                perm: ContentPermission,
            ): GeckoResult<Int> = GeckoResult.fromValue(
                when (perm.permission) {
                    GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE,
                    GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE,
                    GeckoSession.PermissionDelegate.PERMISSION_STORAGE_ACCESS -> ContentPermission.VALUE_ALLOW
                    else -> ContentPermission.VALUE_DENY
                }
            )
        }
    }

    internal fun connect(extension: WebExtension) {
        this.extension = extension
        session.webExtensionController.setMessageDelegate(extension, messages, "leen")
        if (!session.isOpen) session.open(runtime)
        // Starts the web process now instead of when the first video is tapped.
        session.loadUri("about:blank")
    }

    fun load(uri: String) = session.loadUri(uri)

    fun reload() = session.reload()

    fun back() = session.goBack()

    fun exitFullScreen() = session.exitFullScreen()

    fun setActive(active: Boolean) = session.setActive(active)

    /** Child page only: opens this one video and nothing else. */
    fun playOnly(videoId: String) {
        allowedVideo = videoId
        playback = null
        loadFailed = false
        wantsPaused = null
        session.setActive(true)
        if (reusable && port != null) send("open") { put("video", videoId) } else openPage(videoId)
    }

    /** Loads YouTube's page afresh, for the first video or when swapping videos did not work. */
    fun openPage(videoId: String) {
        reusable = false
        allowedVideo = videoId
        load("${YOUTUBE}watch?v=$videoId")
    }

    /** Child page only: turns the sound on, once the picture can be seen. */
    fun reveal() = send("reveal")

    fun stop() {
        allowedVideo = null
        playback = null
        // Keeps a working player ready for the next video.
        if (reusable && port != null) send("stop") else load("about:blank")
    }

    fun play() = setPaused(false)

    fun pause() = setPaused(true)

    /** Updates the screen at once; the page follows a moment later. */
    private fun setPaused(paused: Boolean) {
        wantsPaused = paused
        wantedAt = SystemClock.elapsedRealtime()
        playback = playback?.copy(paused = paused)
        send(if (paused) "pause" else "play")
    }

    private fun pausedNow(reported: Boolean): Boolean {
        val wanted = wantsPaused ?: return reported
        if (reported != wanted && SystemClock.elapsedRealtime() - wantedAt < PAUSE_TRUST_MS) return wanted
        wantsPaused = null
        return reported
    }

    fun seekTo(seconds: Float) = send("seek") { put("to", seconds.toDouble()) }

    private fun reopen() {
        port = null
        reusable = false
        playback = null
        session.open(runtime)
        val video = allowedVideo
        when {
            !isChild -> load(url.ifEmpty { YOUTUBE })
            video != null -> playOnly(video)
        }
    }

    private fun childMayOpen(uri: String, isRedirect: Boolean): Boolean {
        if (uri == "about:blank") return true
        val target = Uri.parse(uri)
        if (target.scheme != "https") return false
        // A signed-in YouTube sometimes bounces through Google to renew the login.
        // The app's own screen covers the page until the right video is playing.
        if (isRedirect && target.host in setOf("accounts.google.com", "accounts.youtube.com")) return true
        return target.host in setOf("m.youtube.com", "www.youtube.com") &&
            target.path == "/watch" &&
            allowedVideo != null &&
            target.getQueryParameter("v") == allowedVideo
    }

    private fun parentMayOpen(uri: String): Boolean {
        val target = Uri.parse(uri)
        if (target.scheme == "about" || target.scheme == "moz-extension") return true
        if (target.scheme != "https") return false
        if (settings.hideShorts && target.path.orEmpty().startsWith("/shorts")) return false
        val host = target.host.orEmpty()
        return host == "youtu.be" || host == "youtube.com" || host.endsWith(".youtube.com") ||
            GOOGLE.matches(host)
    }

    private val messages = object : WebExtension.MessageDelegate {
        override fun onConnect(port: WebExtension.Port) {
            this@WebPage.port = port
            port.setDelegate(object : WebExtension.PortDelegate {
                override fun onPortMessage(message: Any, port: WebExtension.Port) {
                    if (port === this@WebPage.port && message is JSONObject) read(message)
                }

                override fun onDisconnect(port: WebExtension.Port) {
                    if (port === this@WebPage.port) {
                        this@WebPage.port = null
                        reusable = false
                    }
                }
            })
            sendConfig()
        }
    }

    private fun read(m: JSONObject) {
        if (!m.isNull("signedIn")) onSignedIn(m.getBoolean("signedIn"))
        reusable = isChild && m.optBoolean("reusable") && m.optString("problem").isEmpty()
        // Nothing was asked for, so this is only the idle player.
        if (isChild && allowedVideo == null) return
        playback = Playback(
            videoId = m.optString("videoId"),
            time = m.optDouble("time", 0.0).toFloat(),
            duration = m.optDouble("duration", 0.0).toFloat(),
            paused = pausedNow(m.optBoolean("paused", true)),
            ended = m.optBoolean("ended"),
            buffering = m.optBoolean("buffering"),
            ad = m.optBoolean("ad"),
            height = m.optInt("height"),
            picture = m.optBoolean("picture"),
            problem = m.optString("problem"),
        )
    }

    private fun sendConfig() = send("config") {
        put("video", allowedVideo ?: JSONObject.NULL)
        put("mode", if (isChild) "child" else "parent")
        put("hideShorts", settings.hideShorts)
        put("quality", settings.quality.id)
        put("fill", settings.fillScreen)
    }

    private fun send(type: String, fill: JSONObject.() -> Unit = {}) {
        port?.postMessage(JSONObject().put("type", type).apply(fill))
    }

    private companion object {
        const val PAUSE_TRUST_MS = 1_500L

        /** google.com and its country sites, such as accounts.google.com.eg. */
        val GOOGLE = Regex("""([a-z0-9-]+\.)*google\.(com|[a-z]{2}|com?\.[a-z]{2})""")
    }
}
