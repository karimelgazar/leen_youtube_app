package app.leen.ui.child

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.leen.data.Profile
import app.leen.ui.common.AvatarImage
import app.leen.ui.common.ThemeSwitch

/** Opens under the child's picture: who is watching, and the light or dark switch. */
@Composable
fun BoxScope.ProfileBubble(
    open: Boolean,
    profile: Profile,
    dark: Boolean,
    onDark: (Boolean) -> Unit,
    onChangeProfile: () -> Unit,
    onClose: () -> Unit,
) {
    if (open) BackHandler(onBack = onClose)
    // No dimming, so the theme change is seen on the whole page.
    Shade(open, onClose, darkness = 0f)
    val corner = TransformOrigin(0.9f, 0f)
    AnimatedVisibility(
        open,
        Modifier.align(Alignment.TopEnd).padding(top = 92.dp, end = 24.dp),
        enter = fadeIn() + scaleIn(initialScale = 0.6f, transformOrigin = corner),
        exit = fadeOut() + scaleOut(targetScale = 0.6f, transformOrigin = corner),
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 10.dp, bottomStart = 32.dp, bottomEnd = 32.dp),
            shadowElevation = 16.dp,
        ) {
            Column(
                Modifier.width(264.dp).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                AvatarImage(profile.avatar, 104.dp)
                Text(profile.name, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                ThemeSwitch(dark, onDark)
                TextButton(onChangeProfile) { Text("Change profile") }
            }
        }
    }
}
