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
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.leen.data.Profile
import app.leen.ui.LocalIsDark
import app.leen.ui.common.AvatarImage
import app.leen.ui.common.SkyScene

/** The front door: every child's picture, and a gear for parents. */
@Composable
fun Profiles(profiles: List<Profile>, onChoose: (Profile) -> Unit, onSettings: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val people = profiles + null // null is the gear
        val plan = remember(people.size, maxWidth, maxHeight) { layOutProfiles(people.size, maxWidth.value, maxHeight.value) }
        SkyScene(Modifier.fillMaxSize(), plan.sky)
        Column(
            Modifier.align(if (plan.scrolls) AbsoluteAlignment.TopLeft else Alignment.TopCenter)
                .then(if (plan.scrolls) Modifier.verticalScroll(rememberScrollState()).padding(PROFILES_MARGIN.dp) else Modifier.padding(top = plan.top.dp)),
            horizontalAlignment = if (plan.scrolls) Alignment.Start else Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(plan.gap.dp),
        ) {
            people.chunked(plan.columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(plan.gap.dp)) {
                    row.forEach { profile ->
                        Person(profile?.name ?: "Parents", plan, onClick = { if (profile == null) onSettings() else onChoose(profile) }) {
                            if (profile == null) Gear(plan.picture)
                            else AvatarImage(
                                profile.avatar,
                                plan.picture.dp,
                                Modifier.border(5.dp, Color.White, CircleShape).padding(5.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Gear(size: Float) {
    val ink = if (LocalIsDark.current) Color.White else MaterialTheme.colorScheme.primary
    Box(
        Modifier.padding(5.dp).size(size.dp).clip(CircleShape).background(ink.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Default.Settings, null, Modifier.size((size * 0.39f).dp), tint = ink)
    }
}

@Composable
private fun Person(name: String, plan: ProfilesLayout, onClick: () -> Unit, picture: @Composable () -> Unit) {
    Column(
        Modifier.size(plan.itemWidth.dp, plan.itemHeight.dp).clip(MaterialTheme.shapes.extraLarge).clickable(onClick = onClick)
            .padding(top = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        picture()
        Text(
            name,
            style = if (plan.picture > 130) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
