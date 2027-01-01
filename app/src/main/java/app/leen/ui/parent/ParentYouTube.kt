package app.leen.ui.parent

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.leen.AppModel
import app.leen.engine.EngineStatus
import app.leen.engine.SIGN_IN
import app.leen.engine.YOUTUBE
import app.leen.ui.common.BackButton
import app.leen.ui.common.BrowserView

/** All of YouTube, with buttons to approve what is open. */
@Composable
fun ParentYouTube(model: AppModel) {
    val page = model.engine.parentPage
    val ready = model.engine.status == EngineStatus.READY
    LaunchedEffect(ready) { if (ready && (page.url.isEmpty() || page.url == "about:blank")) page.load(YOUTUBE) }
    BackHandler(page.isFullScreen || page.canGoBack) { if (page.isFullScreen) page.exitFullScreen() else page.back() }

    Column(Modifier.fillMaxSize()) {
        if (!page.isFullScreen) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BackButton({ if (page.canGoBack) page.back() })
                IconButton({ page.load(YOUTUBE) }) { Icon(Icons.Default.Home, "YouTube home") }
                IconButton({ page.reload() }) { Icon(Icons.Default.Refresh, "Reload") }
                ApproveButtons(model, page.url, Modifier.weight(1f))
            }
        }
        EngineGate(model) { BrowserView(page, Modifier.fillMaxSize()) }
    }
}

/** Google's own sign-in page. Closes by itself once YouTube reports a signed-in account. */
@Composable
fun SignIn(model: AppModel, onDone: () -> Unit) {
    BackHandler(onBack = onDone)
    val page = model.engine.parentPage
    val ready = model.engine.status == EngineStatus.READY
    val signedIn = model.family.settings.signedIn
    LaunchedEffect(ready) { if (ready && !signedIn) page.load(SIGN_IN) }
    LaunchedEffect(signedIn) { if (signedIn) onDone() }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onDone) { Icon(Icons.Default.Close, "Close without signing in") }
            Text("Sign in to YouTube", style = MaterialTheme.typography.titleLarge)
        }
        EngineGate(model) { BrowserView(page, Modifier.fillMaxSize()) }
    }
}

/** Waits for the browser engine and offers a retry if it could not start. */
@Composable
private fun EngineGate(model: AppModel, content: @Composable () -> Unit) {
    when (model.engine.status) {
        EngineStatus.READY -> content()
        EngineStatus.STARTING -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        EngineStatus.FAILED -> Column(
            Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        ) {
            Text("The ad blocker and sponsor skipper could not be set up", style = MaterialTheme.typography.titleLarge)
            Text("They are downloaded once, the first time the app runs. Check the internet connection.")
            Button({ model.engine.start(model.family.settings) }) { Text("Try again") }
        }
    }
}
