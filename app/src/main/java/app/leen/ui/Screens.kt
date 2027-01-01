package app.leen.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.leen.AppModel
import app.leen.ParentTab
import app.leen.Screen
import app.leen.ui.child.ChildHome
import app.leen.ui.child.Profiles
import app.leen.ui.child.Watch
import app.leen.ui.common.PinPad
import app.leen.ui.common.PinToLeave
import app.leen.ui.onboarding.CreatePin
import app.leen.ui.onboarding.OfferSignIn
import app.leen.ui.onboarding.Welcome
import app.leen.ui.parent.ApprovalDialog
import app.leen.ui.parent.EditChild
import app.leen.ui.parent.EditPlaylist
import app.leen.ui.parent.ManageChild
import app.leen.ui.parent.Parent
import app.leen.ui.parent.SignIn

/** Chooses what to show. Every route to a parent screen goes through the PIN. */
@Composable
fun LeenScreens(model: AppModel) {
    when (val screen = model.screen) {
        Screen.Welcome -> Welcome(onStart = { model.go(Screen.CreatePin(firstRun = true)) })

        is Screen.CreatePin -> CreatePin(
            onCancel = if (screen.firstRun) null else ({ model.go(Screen.Parent(ParentTab.SETTINGS)) }),
            onCreated = {
                model.lock.setPin(it)
                model.go(if (screen.firstRun) Screen.OfferSignIn else Screen.Parent(ParentTab.SETTINGS))
            },
        )

        Screen.OfferSignIn -> OfferSignIn(
            onSignIn = { model.go(Screen.SignIn(firstRun = true)) },
            onSkip = { model.go(Screen.EditChild(null, firstRun = true)) },
        )

        is Screen.SignIn -> ParentPage {
            SignIn(model) {
                model.go(
                    if (screen.firstRun) Screen.EditChild(null, firstRun = true)
                    else Screen.Parent(ParentTab.SETTINGS)
                )
            }
        }

        is Screen.EditChild -> ParentPage {
            val back = { model.go(if (screen.firstRun) Screen.Profiles else Screen.Parent()) }
            EditChild(model, screen, onDone = { id -> model.go(Screen.ManageChild(id)) }, onCancel = back)
        }

        Screen.Profiles -> {
            BackHandler(model.guardsExit) { model.go(Screen.EnterPin(toLeave = true)) }
            Profiles(
                profiles = model.family.profiles,
                onChoose = { model.go(Screen.Child(it.id)) },
                onSettings = { model.go(Screen.EnterPin()) },
            )
        }

        is Screen.EnterPin -> {
            val activity = LocalActivity.current
            BackHandler { model.go(Screen.Profiles) }
            if (screen.toLeave) PinToLeave(
                model.lock,
                onUnlocked = {
                    model.allowLeaving()
                    activity?.moveTaskToBack(true)
                },
                onStay = { model.go(Screen.Profiles) },
            ) else PinPad(
                title = "Parents only",
                help = "Enter your PIN to open parent mode.",
                lockedUntil = model.lock.lockedUntil,
                onBack = { model.go(Screen.Profiles) },
            ) { pin ->
                if (model.lock.unlock(pin)) {
                    model.openParentMode()
                    null
                } else "That PIN is not right."
            }
        }

        is Screen.Child -> model.family.profile(screen.id)?.let { ChildHome(model, it) }

        is Screen.Watch -> model.family.profile(screen.childId)?.let { Watch(model, it, screen.video, screen.playlistId) }

        is Screen.Parent -> ParentPage { Parent(model, screen.tab) }

        is Screen.ManageChild -> ParentPage { model.family.profile(screen.id)?.let { ManageChild(model, it) } }

        is Screen.EditPlaylist -> ParentPage {
            model.family.profile(screen.childId)?.let { EditPlaylist(model, it, screen.playlistId) }
        }
    }
    model.approval.request?.let { ApprovalDialog(model, it) }
}

@Composable
private fun ParentPage(content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.safeDrawingPadding().imePadding()) { content() }
    }
}
