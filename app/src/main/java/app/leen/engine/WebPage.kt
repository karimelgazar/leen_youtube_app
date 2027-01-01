package app.leen.engine

import android.net.Uri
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
        session.setActive(true)
        load("${YOUTUBE}watch?v=$videoId")
    }

    fun stop() {
        allowedVideo = null
        playback = null
        load("about:blank")
    }

    fun play() = send("play")

    fun pause() = send("pause")

    fun seekTo(seconds: Float) = send("seek") { put("to", seconds.toDouble()) }

    private fun reopen() {
        port = null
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
                    if (port === this@WebPage.port) this@WebPage.port = null
                }
            })
            sendConfig()
        }
    }

    private fun read(m: JSONObject) {
        if (!m.isNull("signedIn")) onSignedIn(m.getBoolean("signedIn"))
        playback = Playback(
            videoId = m.optString("videoId"),
            time = m.optDouble("time", 0.0).toFloat(),
            duration = m.optDouble("duration", 0.0).toFloat(),
            paused = m.optBoolean("paused", true),
            ended = m.optBoolean("ended"),
            buffering = m.optBoolean("buffering"),
            ad = m.optBoolean("ad"),
            height = m.optInt("height"),
            problem = m.optString("problem"),
        )
    }

    private fun sendConfig() = send("config") {
        put("mode", if (isChild) "child" else "parent")
        put("hideShorts", settings.hideShorts)
        put("quality", settings.quality.id)
        put("fill", settings.fillScreen)
    }

    private fun send(type: String, fill: JSONObject.() -> Unit = {}) {
        port?.postMessage(JSONObject().put("type", type).apply(fill))
    }

    private companion object {
        /** google.com and its country sites, such as accounts.google.com.eg. */
        val GOOGLE = Regex("""([a-z0-9-]+\.)*google\.(com|[a-z]{2}|com?\.[a-z]{2})""")
    }
}
