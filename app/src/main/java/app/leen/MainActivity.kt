package app.leen

import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import android.os.PowerManager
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import app.leen.data.ThemeMode
import app.leen.ui.LeenScreens
import app.leen.ui.LeenTheme
import app.leen.ui.common.PinToLeave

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
            LeenTheme(model.theme) {
                LaunchedEffect(model.screen, model.theme, model.engine.parentPage.isFullScreen) {
                    setUpWindow(model.screen)
                }
                val listens = model.family.profiles.any { it.preferNoMusic && it.listenForMusic }
                LaunchedEffect(listens) {
                    if (listens) repeatOnLifecycle(Lifecycle.State.STARTED) { model.listenForMusic() }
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

        bars.isAppearanceLightStatusBars = model.theme == ThemeMode.LIGHT
        bars.isAppearanceLightNavigationBars = model.theme == ThemeMode.LIGHT

        if (watching) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        requestedOrientation =
            if (watching) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    /** Called when someone goes Home or switches apps, before the other app appears. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        guardExit()
    }

    private fun guardExit() {
        if (!model.guardsExit) return
        model.exitGuard.show {
            LeenTheme(model.family.settings.theme) {
                PinToLeave(
                    model.lock,
                    onUnlocked = {
                        model.allowLeaving()
                        model.exitGuard.hide()
                    },
                    onStay = { startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        model.onReturn()
    }

    override fun onResume() {
        super.onResume()
        model.onBackInFront()
    }

    /** Windows of other apps, such as a downloader's, bring the system bars back. */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) setUpWindow(model.screen)
    }

    override fun onStop() {
        // Some ways out, such as the notification shade, skip onUserLeaveHint.
        // Turning the screen off also ends up here, but is not leaving.
        if (getSystemService(PowerManager::class.java).isInteractive) guardExit()
        model.onLeave()
        super.onStop()
    }
}
