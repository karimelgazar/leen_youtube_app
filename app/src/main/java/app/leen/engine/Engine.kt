package app.leen.engine

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.leen.data.Settings
import app.leen.data.ThemeMode
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController

enum class EngineStatus { STARTING, READY, FAILED }

/**
 * The browser engine with its extensions. It starts with the app, in the
 * background, so it is usually ready by the time a child picks a video.
 */
class Engine(context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val runtime = GeckoRuntime.create(context, GeckoRuntimeSettings.Builder().build())
    private val controller get() = runtime.webExtensionController
    private var settings = Settings()
    private var setup: Job? = null
    private var page: WebExtension? = null

    var status by mutableStateOf(EngineStatus.STARTING)
        private set

    /** One page for children and one for parents, so neither can affect the other. */
    val childPage = WebPage(runtime, isChild = true)
    val parentPage = WebPage(runtime, isChild = false)

    fun start(initial: Settings) {
        settings = initial
        applyTheme()
        childPage.settings = initial
        parentPage.settings = initial
        if (setup?.isActive == true || status == EngineStatus.READY) return
        status = EngineStatus.STARTING
        setup = scope.launch {
            val began = SystemClock.elapsedRealtime()
            try {
                controller.setPromptDelegate(approveOurExtensions)
                val ours = checkNotNull(controller.ensureBuiltIn("resource://android/assets/leen/", "page@app.leen").await())
                page = ours
                childPage.connect(ours)
                parentPage.connect(ours)
                // Older test versions of the app bundled a different extension.
                installed().firstOrNull { it.id == "probe@app.leen" }?.let { controller.uninstall(it).await() }
                val present = installed().map { it.id }
                StoreExtension.entries.filter { it.id !in present }.forEach { controller.install(it.url).await() }
                applyExtensionSettings()
                status = EngineStatus.READY
                Log.i(TAG, "engine ready in ${SystemClock.elapsedRealtime() - began} ms")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Log.e(TAG, "engine setup failed", e)
                status = EngineStatus.FAILED
            }
        }
    }

    fun update(new: Settings) {
        val extensionsChanged = new.blockAds != settings.blockAds || new.skipSponsors != settings.skipSponsors
        settings = new
        applyTheme()
        childPage.settings = new
        parentPage.settings = new
        if (extensionsChanged && status == EngineStatus.READY) {
            scope.launch {
                runCatching { applyExtensionSettings() }.onFailure { Log.e(TAG, "extension switch failed", it) }
                parentPage.reload()
            }
        }
    }

    /** YouTube follows the app's default theme in parent mode. */
    private fun applyTheme() {
        runtime.settings.preferredColorScheme =
            if (settings.theme == ThemeMode.DARK) GeckoRuntimeSettings.COLOR_SCHEME_DARK
            else GeckoRuntimeSettings.COLOR_SCHEME_LIGHT
    }

    /** The extension's own settings page, opened in the parent's browser. */
    fun openOptions(extension: StoreExtension, onMissing: () -> Unit) {
        scope.launch {
            val url = installed().firstOrNull { it.id == extension.id }?.metaData?.optionsPageUrl
            if (url == null) onMissing() else parentPage.load(url)
        }
    }

    /** Forgets the Google account but keeps the extensions' settings. */
    suspend fun signOut() {
        listOf("youtube.com", "google.com").forEach {
            runtime.storageController.clearDataFromBaseDomain(it, StorageController.ClearFlags.ALL).await()
        }
        parentPage.load(YOUTUBE)
    }

    private suspend fun installed(): List<WebExtension> = controller.list().await().orEmpty()

    private suspend fun applyExtensionSettings() {
        val extensions = installed().associateBy { it.id }
        val wanted = mapOf(
            StoreExtension.AD_BLOCK to settings.blockAds,
            StoreExtension.SPONSOR_BLOCK to settings.skipSponsors,
        )
        for ((store, enabled) in wanted) {
            val extension = checkNotNull(extensions[store.id]) { "${store.id} is not installed" }
            if (extension.metaData.enabled == enabled) continue
            val source = WebExtensionController.EnableSource.USER
            (if (enabled) controller.enable(extension, source) else controller.disable(extension, source)).await()
        }
        Log.i(TAG, "ad blocking=${settings.blockAds}, sponsor skipping=${settings.skipSponsors}")
    }

    private val approveOurExtensions = object : WebExtensionController.PromptDelegate {
        override fun onInstallPromptRequest(
            extension: WebExtension,
            permissions: Array<String>,
            origins: Array<String>,
            dataCollectionPermissions: Array<String>,
        ): GeckoResult<WebExtension.PermissionPromptResponse> =
            GeckoResult.fromValue(
                WebExtension.PermissionPromptResponse(
                    StoreExtension.entries.any { it.id == extension.id }, // isPermissionsGranted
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
    }
}

/** Official, signed releases from addons.mozilla.org. */
enum class StoreExtension(val id: String, val url: String) {
    AD_BLOCK(
        "uBlock0@raymondhill.net",
        "https://addons.mozilla.org/firefox/downloads/latest/ublock-origin/latest.xpi",
    ),
    SPONSOR_BLOCK(
        "sponsorBlocker@ajay.app",
        "https://addons.mozilla.org/firefox/downloads/latest/sponsorblock/latest.xpi",
    ),
}

const val YOUTUBE = "https://m.youtube.com/"
const val SIGN_IN =
    "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fm.youtube.com%2Fsignin%3Faction_handle_signin%3Dtrue%26next%3D%252F"

internal const val TAG = "Leen"

internal suspend fun <T> GeckoResult<T>.await(): T? = suspendCancellableCoroutine { waiting ->
    accept(
        { value -> waiting.resume(value) },
        { error -> waiting.resumeWithException(error ?: IllegalStateException("GeckoView failed")) },
    )
}
