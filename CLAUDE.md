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
| `Approval.kt` | Looks up what a link points at, then asks who it is for |
| `library/` | Videos of approved channels: fetching, caching, building a child's feed |
| `music/` | Finds videos without music: `MusicTitles.kt` reads titles, `MusicEar.kt` runs a small model on the sound, `MusicFinder.kt` works through the videos |
| `engine/` | GeckoView, its extensions, and the two web pages (child, parent) |
| `youtube/` | Link parsing, search and lists from YouTube's undocumented JSON |
| `ExitGuard.kt` | Asks for the PIN over other apps when a child leaves |
| `DownloadApp.kt` | Opens a downloader's window over the video |
| `data/` | The saved model, the rules for changing it, PIN and photos |

`app/src/main/assets/leen/` is our browser extension. `page.js` talks to
`engine/WebPage.kt`; `page.css` hides Shorts and, for children, everything but
the picture. Raise `version` in its `manifest.json` after any change, or
installed apps keep the old one.

## Rules that keep children safe

- A child only sees videos from `buildFeed`. Never show YouTube's own lists.
- The child `WebPage` may open only the one video passed to `playOnly`.
- In `Watch.kt` our layer (`PlayerGestures`) must stay on top of the web page and take every touch.
- `ExitGuard.kt` covers the screen when a child leaves. A new screen that children
  can reach must be in `isForChild` in `Navigation.kt`, or leaving it is free.
- Playlists are shown through `Profile.playable`, so withdrawn videos disappear.
- A new parent screen must set `needsPin` in `Navigation.kt`.

## Common changes

- **New setting:** add a field with a default to `Settings` or `Profile` in
  `data/Model.kt` (the default keeps old saved data readable), then a row in
  `SettingsPage.kt` or `ManageChild.kt`.
- **New rule about who sees what:** a plain function in `data/FamilyEdits.kt` or
  `library/Feed.kt`, with a test in `LogicTest.kt`.
- **Colours and themes:** `ui/Theme.kt`. The sky, logo and switch are drawn in
  `ui/common/`; there are no image files except the app icon.
- **Front door:** `ui/child/ProfilesLayout.kt` decides sizes so that any number of
  children stays clear of the corner drawing; a test covers it.
- **Side menu:** order, search and the picked feed are plain functions in
  `library/ChannelList.kt`. Picks live in `AppModel.pickedChannels`, so they outlast a
  video. `PickedChannels.kt` decides how many fit in the top bar.
- **Photos:** only the framed square is stored. `AppModel.cleanPhotos` deletes files
  no profile uses, so keep a photo's path in a profile or lose it.
- **Emoji list:** `assets/emoji.txt`, one `emoji|group|search words` per line, made
  from Unicode's emoji-test.txt and CLDR names in English and Arabic.
- **Music:** new spellings go into `MusicTitles.kt`, written the way `simplify` leaves
  them, with a real title in `MusicTitlesTest.kt`. The sound comes from
  `YouTube.firstMinute`; if YouTube changes, only that part stops and titles still work.
  Results are kept in `music.json`. `adb logcat -s Leen` shows every score.
- **Another download app:** a line in `Downloader` in `data/Model.kt` and its package
  under `queries` in the manifest.
- **YouTube changed its page:** Shorts or layout is `page.css`; lists and search
  are `youtube/YouTubeParser.kt`.

## Checks

Phones matter too: check new screens at 1080x2340, density 420 (`adb shell wm size`).
Releases are made by pushing a `v*` tag; see README.

Build installable files with `tools/build-release.sh`; plain Gradle output has the
old signature and will not install over the app. Run `mise exec -- ./gradlew testDebugUnitTest` for logic. Playback, Shorts and
extensions can only be checked on a device or the `leen_test` emulator; the
engine logs under the tag `Leen`. Building while the emulator runs can use up
this computer's memory, so run `./gradlew --stop` before starting it.
