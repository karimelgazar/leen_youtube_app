package app.leen

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.net.Uri
import android.provider.Settings
import android.util.Log
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * Apps cannot stop the Home button or gesture. So when a child leaves, this
 * covers whatever comes next with our own window until a parent enters the PIN
 * or the child goes back to the videos.
 */
class ExitGuard(private val context: Context) {
    private val windows = context.getSystemService(WindowManager::class.java)
    private var cover: Cover? = null

    /** Android calls this "Display over other apps"; only the owner can turn it on. */
    val isPermitted get() = Settings.canDrawOverlays(context)

    fun permissionScreen() =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))

    fun show(content: @Composable () -> Unit) {
        if (cover != null || !isPermitted) return
        val new = Cover(context, content)
        val layout = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.OPAQUE,
        ).apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        try {
            windows.addView(new.view, layout)
            new.start()
            cover = new
        } catch (e: WindowManager.BadTokenException) {
            Log.w("Leen", "Could not cover the screen", e)
        }
    }

    fun hide() {
        cover?.let {
            it.stop()
            windows.removeViewImmediate(it.view)
        }
        cover = null
    }

    /** Compose needs these owners, which an activity would normally provide. */
    private class Cover(context: Context, content: @Composable () -> Unit) : SavedStateRegistryOwner {
        override val lifecycle = LifecycleRegistry(this)
        private val saved = SavedStateRegistryController.create(this).apply { performRestore(null) }
        override val savedStateRegistry get() = saved.savedStateRegistry

        val view: View = ComposeView(context).apply {
            setViewTreeLifecycleOwner(this@Cover)
            setViewTreeSavedStateRegistryOwner(this@Cover)
            @Suppress("DEPRECATION")
            systemUiVisibility = View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            setContent(content)
        }

        fun start() {
            lifecycle.currentState = Lifecycle.State.RESUMED
        }

        fun stop() {
            lifecycle.currentState = Lifecycle.State.DESTROYED
        }
    }
}
