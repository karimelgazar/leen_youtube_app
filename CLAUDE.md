# Working on Leen

Kotlin, Jetpack Compose and GeckoView, in one Gradle module. Target device:
Huawei MatePad SE 11 (HarmonyOS 2, Android 10, no Google services).

## Structure

Code is in `app/src/main/java/app/leen/`. Each package has one job, and
dependencies point downwards:

| Where | Job |
|---|---|
| `ui/child`, `ui/parent`, `ui/onboarding` | Screens, one file each. `ui/common` holds shared pieces. |
| `ui/Screens.kt`, `Navigation.kt` | Every screen in the app and how they connect |
| `AppModel.kt` | Connects the parts. Only actions that touch several parts belong here. |
| `Approval.kt` | The heart button: looks up a link, then asks who it is for |
| `library/` | Videos of approved channels: fetching, caching, building a child's feed |
| `engine/` | GeckoView, its extensions, and the two web pages (child, parent) |
| `youtube/` | Link parsing, search and lists from YouTube's undocumented JSON |
| `data/` | The saved model, the rules for changing it, PIN and photos |

`app/src/main/assets/leen/` is our browser extension. `page.js` talks to
`engine/WebPage.kt`; `page.css` hides Shorts and, for children, everything but
the picture. Raise `version` in its `manifest.json` after any change, or
installed apps keep the old one.

## Rules that keep children safe

- A child only sees videos from `buildFeed`. Never show YouTube's own lists.
- The child `WebPage` may open only the one video passed to `playOnly`.
- In `Watch.kt` our layer must stay on top of the web page and take every touch.
- A new parent screen must set `needsPin` in `Navigation.kt`.

## Common changes

- **New setting:** add a field with a default to `Settings` or `Profile` in
  `data/Model.kt` (the default keeps old saved data readable), then a row in
  `SettingsPage.kt` or `ManageChild.kt`.
- **New rule about who sees what:** a plain function in `data/FamilyEdits.kt` or
  `library/Feed.kt`, with a test in `LogicTest.kt`.
- **YouTube changed its page:** Shorts or layout is `page.css`; lists and search
  are `youtube/YouTubeParser.kt`.

## Checks

Run `mise exec -- ./gradlew testDebugUnitTest` for logic. Playback, Shorts and
extensions can only be checked on a device or the `leen_test` emulator; the
engine logs under the tag `Leen`. Building while the emulator runs can use up
this computer's memory, so run `./gradlew --stop` before starting it.
