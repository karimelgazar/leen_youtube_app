package app.leen.ui.child

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/** The finger travels about twice this far, so it takes a pull that is meant. */
private val PULL = 130.dp

/**
 * Pull down to refresh, hard to do by accident: the finger must go down while the
 * page is already at its top, so scrolling up fast never counts. A small icon
 * follows the finger and opens into "Refresh" once letting go will do it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PullToRefresh(
    refreshing: Boolean,
    isAtTop: () -> Boolean,
    onRefresh: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val state = rememberPullToRefreshState()
    val atTop by rememberUpdatedState(isAtTop)
    var mayPull by remember { mutableStateOf(false) }
    Box(
        Modifier.fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    mayPull = atTop()
                }
            }
            .pullToRefresh(refreshing, state, enabled = mayPull || refreshing, threshold = PULL, onRefresh = onRefresh),
    ) {
        content()
        val visible by remember { derivedStateOf { state.distanceFraction > 0.02f } }
        if (visible || refreshing) {
            val ready by remember { derivedStateOf { state.distanceFraction >= 1f } }
            Surface(
                Modifier.align(Alignment.TopCenter).graphicsLayer {
                    val pulled = state.distanceFraction.coerceIn(0f, 1.3f)
                    translationY = pulled * 72.dp.toPx() - 48.dp.toPx()
                    alpha = (pulled * 2.5f).coerceAtMost(1f)
                },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                shadowElevation = 8.dp,
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (refreshing) CircularProgressIndicator(Modifier.size(32.dp), strokeWidth = 4.dp)
                    else Icon(
                        Icons.Default.Refresh, null,
                        Modifier.size(32.dp).graphicsLayer { rotationZ = state.distanceFraction.coerceAtMost(1f) * 360f },
                    )
                    AnimatedVisibility(ready || refreshing, enter = expandHorizontally() + fadeIn(), exit = shrinkHorizontally() + fadeOut()) {
                        Text("Refresh", Modifier.padding(start = 12.dp, end = 10.dp), maxLines = 1, softWrap = false, style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        }
    }
}
