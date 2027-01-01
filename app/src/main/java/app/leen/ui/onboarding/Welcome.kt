package app.leen.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.leen.ui.LeenColors
import app.leen.ui.common.SunriseScene

@Composable
fun Welcome(onStart: () -> Unit) = OnSunrise {
    Text("YouTube, but only what you chose", style = MaterialTheme.typography.displaySmall)
    Fact("You pick the channels and videos", "Your child sees those and nothing else. There is no search and no suggestions.")
    Fact("No ads, sponsors or Shorts", "They are blocked from the start. You can change this in settings.")
    Fact("A profile for each child", "Everyone gets their own picture and their own list, which you can copy between them.")
    Fact("Parent mode stays behind a PIN", "Open all of YouTube there and tap the heart on anything you want to allow.")
    Button(onStart, Modifier.height(56.dp), shape = RoundedCornerShape(20.dp)) { Text("Set up a parent PIN") }
}

@Composable
fun OfferSignIn(onSignIn: () -> Unit, onSkip: () -> Unit) {
    BackHandler {}
    OnSunrise {
        Text("Sign in to YouTube?", style = MaterialTheme.typography.displaySmall)
        Text(
            "This is optional, but we recommend it. YouTube sometimes stops playing videos for people who are not " +
                "signed in and asks them to prove they are not a robot.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            "Videos your children watch will then appear in that account's history and affect its suggestions. A " +
                "separate Google account for the family avoids that. Blocking ads is against YouTube's terms, which is " +
                "another reason not to use your main account.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            "You sign in on Google's own page. The login stays on this tablet.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onSignIn, Modifier.height(56.dp), shape = RoundedCornerShape(20.dp)) { Text("Sign in") }
            TextButton(onSkip, Modifier.height(56.dp)) { Text("Skip for now") }
        }
    }
}

@Composable
private fun Fact(title: String, detail: String) = Column {
    Text(title, style = MaterialTheme.typography.titleLarge)
    Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A sheet over the sunrise, leaving the scenery visible beside it on a wide screen. */
@Composable
private fun OnSunrise(content: @Composable ColumnScope.() -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    SunriseScene(Modifier.fillMaxSize())
    val wide = maxWidth > 840.dp
    Surface(
        modifier = Modifier
            .align(if (wide) Alignment.CenterStart else Alignment.BottomCenter)
            .safeDrawingPadding()
            .padding(if (wide) 40.dp else 16.dp)
            .widthIn(max = 540.dp),
        shape = RoundedCornerShape(32.dp),
        color = LeenColors.Mist,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            content = content,
        )
    }
}
