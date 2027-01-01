package app.leen

import app.leen.data.Video

/** Every place in the app. Screens with [needsPin] lock again after a parent has been away. */
sealed interface Screen {
    val needsPin: Boolean get() = false

    /** Screens a child may be looking at, where leaving the app can ask for the PIN. */
    val isForChild: Boolean get() = this is Profiles || this is Child || this is Watch || this is EnterPin

    data object Welcome : Screen
    data class CreatePin(val firstRun: Boolean) : Screen { override val needsPin get() = !firstRun }
    data object OfferSignIn : Screen
    data class SignIn(val firstRun: Boolean) : Screen { override val needsPin get() = !firstRun }
    data class EditChild(val id: String?, val firstRun: Boolean = false) : Screen { override val needsPin get() = !firstRun }

    data object Profiles : Screen
    data class Child(val id: String) : Screen

    /** [playlistId] is set when the video plays as part of a playlist. */
    data class Watch(val childId: String, val video: Video, val playlistId: String? = null) : Screen

    /** [toLeave] is for closing the app instead of opening parent mode. */
    data class EnterPin(val toLeave: Boolean = false) : Screen
    data class Parent(val tab: ParentTab = ParentTab.CHILDREN) : Screen { override val needsPin get() = true }
    data class ManageChild(val id: String) : Screen { override val needsPin get() = true }
    data class EditPlaylist(val childId: String, val playlistId: String?) : Screen { override val needsPin get() = true }
}

enum class ParentTab { CHILDREN, YOUTUBE, SETTINGS }
