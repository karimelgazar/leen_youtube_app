package app.leen

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONObject
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController

/**
 * Playback test: does YouTube play smoothly in GeckoView on the tablet, with
 * uBlock Origin and SponsorBlock active? This is not the child-facing app.
 */
class MainActivity : Activity() {

    private class TestVideo(val label: String, val id: String, val startAt: Int = 0)

    private val videos = listOf(
        TestVideo("Kids song", "XqZsoesa55w"),
        TestVideo("60 fps", "aqz-KE-bpKQ"),
        TestVideo("Sponsor skip", "HeQX2HjkcNo", startAt = 1950),
    )

    private lateinit var session: GeckoSession
    private lateinit var controls: LinearLayout
    private lateinit var status: TextView
    private lateinit var codecButton: Button
    private lateinit var qualityButton: Button

    private var current = videos.first()
    private var forceH264 = false
    private var quality = QUALITIES.first()
    private var fullScreen = false
    private var canGoBack = false
    private var extensionsReady = false
    private var lastSkip = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        session = createSession()
        val geckoView = GeckoView(this).apply { setSession(this@MainActivity.session) }
        status = TextView(this).apply {
            setPadding(24, 8, 24, 8)
            text = "Starting…"
        }
        controls = LinearLayout(this).apply {
            videos.forEach { video -> addView(button(video.label) { play(video) }) }
            codecButton = button(codecLabel()) {
                forceH264 = !forceH264
                codecButton.text = codecLabel()
                play(current)
            }
            addView(codecButton)
            qualityButton = button(qualityLabel()) {
                quality = QUALITIES[(QUALITIES.indexOf(quality) + 1) % QUALITIES.size]
                qualityButton.text = qualityLabel()
                play(current)
            }
            addView(qualityButton)
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            addView(controls)
            addView(status)
            addView(geckoView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        })

        applyIntent(intent)
        installExtensions()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        applyIntent(intent)
        if (extensionsReady) play(current)
    }

    /** Lets a test be started over adb: `am start ... --ei video 1 --ez h264 true --es quality hd1080`. */
    private fun applyIntent(intent: Intent) {
        current = videos.getOrElse(intent.getIntExtra("video", 0)) { videos.first() }
        forceH264 = intent.getBooleanExtra("h264", forceH264)
        codecButton.text = codecLabel()
        quality = intent.getStringExtra("quality")?.takeIf { it in QUALITIES } ?: quality
        qualityButton.text = qualityLabel()
    }

    private fun button(label: String, onClick: () -> Unit) =
        Button(this).apply {
            text = label
            setOnClickListener { onClick() }
        }

    private fun codecLabel() = if (forceH264) "Format: H.264" else "Format: auto"

    private fun qualityLabel() = "Quality: " + quality.removePrefix("hd")

    private fun play(video: TestVideo) {
        if (!extensionsReady) return
        current = video
        lastSkip = ""
        val h264 = if (forceH264) "&leen_h264=1" else ""
        session.loadUri("https://m.youtube.com/watch?v=${video.id}&t=${video.startAt}s&leen_quality=$quality$h264")
    }

    private fun createSession() = GeckoSession().apply {
        permissionDelegate = object : GeckoSession.PermissionDelegate {
            override fun onContentPermissionRequest(
                session: GeckoSession,
                perm: GeckoSession.PermissionDelegate.ContentPermission,
            ): GeckoResult<Int> {
                val autoplay =
                    perm.permission == GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE ||
                        perm.permission == GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE
                return GeckoResult.fromValue(
                    if (autoplay) GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                    else GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                )
            }
        }
        navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                this@MainActivity.canGoBack = canGoBack
            }
        }
        contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) = showFullScreen(fullScreen)

            override fun onCrash(session: GeckoSession) = recover("crashed")

            override fun onKill(session: GeckoSession) = recover("was stopped by the system")
        }
        open(runtime())
    }

    private fun recover(reason: String) {
        show("The page $reason; reloading")
        session.open(runtime())
        play(current)
    }

    private fun installExtensions() {
        val controller = runtime().webExtensionController
        controller.setPromptDelegate(object : WebExtensionController.PromptDelegate {
            // Only the two extensions below are ever installed, so approve what they ask for.
            override fun onInstallPromptRequest(
                extension: WebExtension,
                permissions: Array<String>,
                origins: Array<String>,
                dataCollectionPermissions: Array<String>,
            ): GeckoResult<WebExtension.PermissionPromptResponse> =
                GeckoResult.fromValue(
                    WebExtension.PermissionPromptResponse(
                        extension.id in STORE_EXTENSIONS, // isPermissionsGranted
                        false, // isPrivateModeGranted
                        false, // isTechnicalAndInteractionDataGranted
                    )
                )

            override fun onOptionalPrompt(
                extension: WebExtension,
                permissions: Array<String>,
                origins: Array<String>,
                dataCollectionPermissions: Array<String>,
            ): GeckoResult<AllowOrDeny> = GeckoResult.deny()
        })

        show("Setting up extensions…")
        controller.ensureBuiltIn("resource://android/assets/probe/", "probe@app.leen")
            .then { probe ->
                session.webExtensionController.setMessageDelegate(probe!!, probeMessages, "leen")
                controller.list()
            }
            .then { installed ->
                val present = installed.orEmpty().map { it.id }.toSet()
                val missing = STORE_EXTENSIONS.filterKeys { it !in present }.values
                // One at a time: GeckoView shows one install prompt at once.
                missing.fold(GeckoResult.fromValue<WebExtension?>(null)) { previous, url ->
                    previous.then { controller.install(url) }
                }
            }
            .then { controller.list() }
            .accept({ installed ->
                installed.orEmpty().forEach {
                    Log.i(TAG, "extension ${it.id} ${it.metaData.version} enabled=${it.metaData.enabled}")
                }
                extensionsReady = true
                play(current)
            }, { error ->
                Log.e(TAG, "extension setup failed", error)
                show("Extension setup failed: $error")
            })
    }

    private val probeMessages = object : WebExtension.MessageDelegate {
        override fun onMessage(
            nativeApp: String,
            message: Any,
            sender: WebExtension.MessageSender,
        ): GeckoResult<Any>? {
            (message as? JSONObject)?.let(::showPlayback)
            return null
        }
    }

    private fun showPlayback(m: JSONObject) {
        Log.i(TAG, "probe $m")
        m.optJSONObject("skipped")?.let {
            lastSkip = " · skipped %.0fs → %.0fs".format(it.getDouble("from"), it.getDouble("to"))
        }
        val problem = m.optString("problem")
        show(
            when {
                problem.isNotEmpty() -> "YouTube says: $problem"
                !m.optBoolean("hasVideo") -> "Page loaded, no video yet"
                else -> "%dx%d · %s · dropped %d of %d frames · %.0fs%s%s".format(
                    m.optInt("width"), m.optInt("height"), m.optString("codecs"),
                    m.optInt("dropped"), m.optInt("frames"), m.optDouble("time"),
                    if (m.optBoolean("adShowing")) " · AD SHOWING" else "", lastSkip,
                )
            }
        )
    }

    private fun show(text: String) {
        status.text = text
    }

    private fun showFullScreen(enabled: Boolean) {
        fullScreen = enabled
        val visibility = if (enabled) View.GONE else View.VISIBLE
        controls.visibility = visibility
        status.visibility = visibility
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            window.insetsController?.run {
                systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (enabled) hide(WindowInsets.Type.systemBars()) else show(WindowInsets.Type.systemBars())
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility =
                if (enabled) {
                    View.SYSTEM_UI_FLAG_FULLSCREEN or
                        View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                        View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                } else {
                    View.SYSTEM_UI_FLAG_VISIBLE
                }
        }
    }

    @Deprecated("Still the simplest way to handle Back on Android 10")
    override fun onBackPressed() {
        when {
            fullScreen -> session.exitFullScreen()
            canGoBack -> session.goBack()
            else -> @Suppress("DEPRECATION") super.onBackPressed()
        }
    }

    override fun onStart() {
        super.onStart()
        session.setActive(true)
    }

    override fun onStop() {
        session.setActive(false)
        super.onStop()
    }

    override fun onDestroy() {
        session.close()
        super.onDestroy()
    }

    private fun runtime(): GeckoRuntime =
        sharedRuntime ?: GeckoRuntime.create(
            applicationContext,
            GeckoRuntimeSettings.Builder().consoleOutput(true).build(),
        ).also { sharedRuntime = it }

    private companion object {
        const val TAG = "LeenTest"

        /** YouTube's own names for 720p and 1080p. */
        val QUALITIES = listOf("hd720", "hd1080")

        /** Official, signed releases from addons.mozilla.org. */
        val STORE_EXTENSIONS = mapOf(
            "uBlock0@raymondhill.net" to
                "https://addons.mozilla.org/firefox/downloads/latest/ublock-origin/latest.xpi",
            "sponsorBlocker@ajay.app" to
                "https://addons.mozilla.org/firefox/downloads/latest/sponsorblock/latest.xpi",
        )

        /** GeckoView allows only one runtime per process. */
        var sharedRuntime: GeckoRuntime? = null
    }
}
