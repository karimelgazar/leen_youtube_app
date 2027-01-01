package app.leen.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration

/** A phone held upright: too little width for labels next to every button. */
@Composable
fun isNarrow() = LocalConfiguration.current.screenWidthDp < 600
