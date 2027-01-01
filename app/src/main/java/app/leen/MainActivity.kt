package app.leen

import android.app.ActivityManager
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.leen.ui.LeenScreens
import app.leen.ui.LeenTheme

class MainActivity : ComponentActivity() {
    private val model: AppModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) readShare(intent)
        setContent {
            LeenTheme {
                LaunchedEffect(model.screen, model.family.settings.lockTablet, model.engine.parentPage.isFullScreen) {
                    setUpWindow(model.screen)
                }
                LeenScreens(model)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readShare(intent)
    }

    private fun readShare(intent: Intent) {
        if (intent.action == Intent.ACTION_SEND) intent.getStringExtra(Intent.EXTRA_TEXT)?.let(model::receiveShare)
    }

    private fun setUpWindow(screen: Screen) {
        val watching = screen is Screen.Watch
        val forChild = watching || screen is Screen.Child || screen is Screen.Profiles

        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (forChild || model.engine.parentPage.isFullScreen) bars.hide(WindowInsetsCompat.Type.systemBars())
        else bars.show(WindowInsetsCompat.Type.systemBars())

        // Light icons on the dark screens, dark icons in parent mode.
        bars.isAppearanceLightStatusBars = !(forChild || screen.isDark)

        if (watching) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        requestedOrientation =
            if (watching) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED

        // Android's own screen pinning keeps a child inside the app.
        val pinned = getSystemService(ActivityManager::class.java).lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
        val wantPinned = model.family.settings.lockTablet && (watching || screen is Screen.Child)
        when {
            wantPinned && !pinned -> startLockTask()
            pinned && (screen is Screen.Parent || !model.family.settings.lockTablet) -> stopLockTask()
        }
    }

    override fun onStart() {
        super.onStart()
        model.onReturn()
    }

    override fun onStop() {
        model.onLeave()
        super.onStop()
    }
}
