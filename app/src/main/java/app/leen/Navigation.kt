package app.leen

import app.leen.data.Video

/** Every place in the app. Screens with [needsPin] lock again after a parent has been away. */
sealed interface Screen {
    val needsPin: Boolean get() = false
    val isDark: Boolean get() = false

    data object Welcome : Screen { override val isDark get() = true }
    data class CreatePin(val firstRun: Boolean) : Screen {
        override val needsPin get() = !firstRun
        override val isDark get() = true
    }
    data object OfferSignIn : Screen { override val isDark get() = true }
    data class SignIn(val firstRun: Boolean) : Screen { override val needsPin get() = !firstRun }
    data class EditChild(val id: String?, val firstRun: Boolean = false) : Screen { override val needsPin get() = !firstRun }

    data object Profiles : Screen
    data class Child(val id: String) : Screen
    data class Watch(val childId: String, val video: Video) : Screen

    data object EnterPin : Screen { override val isDark get() = true }
    data class Parent(val tab: ParentTab = ParentTab.CHILDREN) : Screen { override val needsPin get() = true }
    data class ManageChild(val id: String) : Screen { override val needsPin get() = true }
}

enum class ParentTab { CHILDREN, YOUTUBE, SETTINGS }
