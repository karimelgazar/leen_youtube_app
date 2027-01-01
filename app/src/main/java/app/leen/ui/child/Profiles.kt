package app.leen.ui.child

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.leen.data.Profile
import app.leen.ui.LeenColors
import app.leen.ui.common.AvatarImage
import app.leen.ui.common.SunriseScene

/** The front door: every child's picture, and a gear for parents. */
@Composable
fun Profiles(profiles: List<Profile>, onChoose: (Profile) -> Unit, onSettings: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        SunriseScene(Modifier.fillMaxSize())
        Column(
            Modifier.align(Alignment.Center).verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(44.dp),
        ) {
            Text(
                "Who's watching?",
                style = MaterialTheme.typography.displayLarge,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(44.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(28.dp),
            ) {
                profiles.forEach { profile ->
                    Person(profile.name, onClick = { onChoose(profile) }) {
                        AvatarImage(profile.avatar, 152.dp, Modifier.border(6.dp, Color.White, CircleShape))
                    }
                }
                Person("Parents", onClick = onSettings) {
                    Box(
                        Modifier.size(152.dp).clip(CircleShape).background(LeenColors.Dusk.copy(alpha = 0.72f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.Settings, null, Modifier.size(64.dp), tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun Person(name: String, onClick: () -> Unit, picture: @Composable () -> Unit) {
    Column(
        Modifier.width(168.dp).clip(MaterialTheme.shapes.extraLarge).clickable(onClick = onClick).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        picture()
        Box(Modifier.clip(CircleShape).background(LeenColors.Dusk.copy(alpha = 0.72f)).padding(horizontal = 18.dp, vertical = 4.dp)) {
            Text(
                name,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
