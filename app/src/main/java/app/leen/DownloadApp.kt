package app.leen

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import app.leen.data.Downloader
import app.leen.data.Video
import app.leen.youtube.YouTubeLink

/**
 * Hands a video to another app that downloads it. Those apps answer a shared
 * link with a small window of their own, so the video stays on screen behind it.
 */
class DownloadApp(private val context: Context) {
    fun isInstalled(app: Downloader) = screenOf(app) != null

    /** False if the other app is gone or refuses. */
    fun open(app: Downloader, video: Video): Boolean {
        val screen = screenOf(app) ?: return false
        val share = share(app).setComponent(screen).putExtra(Intent.EXTRA_TEXT, YouTubeLink.Video(video.id).url)
            // Without the second flag this counts as leaving, and the PIN screen would cover
            // the window. Going on from there to Home or another app still asks for the PIN.
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
        return try {
            context.startActivity(share)
            true
        } catch (e: ActivityNotFoundException) {
            Log.w("Leen", "Could not open ${app.label}", e)
            false
        } catch (e: SecurityException) {
            Log.w("Leen", "Could not open ${app.label}", e)
            false
        }
    }

    /** An app can take shared links in several places; [Downloader.screen] is the one that downloads. */
    private fun screenOf(app: Downloader): ComponentName? =
        if (app == Downloader.NONE) null
        else context.packageManager.queryIntentActivities(share(app), 0).map { it.activityInfo }
            .firstOrNull { it.name.endsWith(".${app.screen}") }
            ?.let { ComponentName(it.packageName, it.name) }

    private fun share(app: Downloader) = Intent(Intent.ACTION_SEND).setType("text/plain").setPackage(app.id)
}
