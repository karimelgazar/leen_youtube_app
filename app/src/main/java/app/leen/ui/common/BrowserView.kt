package app.leen.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import app.leen.engine.WebPage
import org.mozilla.geckoview.GeckoView

/** Shows a [WebPage] while on screen and puts it to sleep afterwards. */
@Composable
fun BrowserView(page: WebPage, modifier: Modifier = Modifier) {
    DisposableEffect(page) {
        page.setActive(true)
        onDispose { page.setActive(false) }
    }
    AndroidView(
        factory = { context -> GeckoView(context).apply { setSession(page.session) } },
        modifier = modifier,
        onRelease = { it.releaseSession() },
    )
}
