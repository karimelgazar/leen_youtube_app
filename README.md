# Leen

An Android app that shows children only the YouTube channels and videos
their parents approved. No ads, sponsors, Shorts, search or suggestions.

Made by KarimCodes for family use. It is not in any app store, and it is not
connected to YouTube or Google.

## Install

You need Android 10 or newer on a 64-bit phone or tablet.

1. On the device, open the [latest release](../../releases/latest) and download the
   file that ends in `.apk`.
2. Open the file. Android asks whether your browser may install apps: allow it.
3. Open Leen, choose a PIN that only parents know, and add your child.
4. Tap Parents, then your child, and approve the channels you trust.
5. In Settings, allow "Display over other apps", so that leaving Leen needs the PIN.

To update, install a newer release over the old one. **Don't uninstall Leen first:**
that deletes the profiles. [Obtainium](https://obtainium.imranr.dev) can watch this
page and offer updates; give it the address of this repository.

## Build

The tools are managed by [mise](https://mise.jdx.dev); the Android SDK lives in
`~/Android/Sdk`.

```sh
mise install
mise exec -- ./gradlew testDebugUnitTest          # fast checks, no device needed
tools/build-release.sh                            # builds, tests and signs
adb install -r app/build/outputs/signed/leen-arm64-v8a.apk
```

`tools/sign.sh` signs as KarimCodes with the files in `app-signing-key/`, which git
ignores: `leen.keystore`, `password`, `lineage` and the older `debug.keystore`. Back
up all of them: without them no update can be installed over the app, and removing it
deletes the profiles. To build your own copy, use your own key and application id.

## Release

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Add a section for the version to `CHANGELOG.md`. It becomes the release's text.
3. Push to `main`, then push a tag such as `v0.8.1`.

GitHub then tests, builds, signs and publishes the app (`.github/workflows/release.yml`).
The keys are secrets of the `release` environment, which only `v*` tags can use.

## How it works

- The child's home screen is ours. It lists approved videos only, so there is
  nothing to filter and nothing to leak.
- Videos play on YouTube's own page inside GeckoView (the Firefox engine), with
  uBlock Origin and SponsorBlock. Our small extension strips the page down to
  the picture, and the app draws its own controls over it.
- Parent mode shows all of YouTube in the same engine, behind a PIN.
- When a child leaves the app, it covers the screen and asks for the PIN. Android
  needs the "Display over other apps" permission for that; parent mode asks for it.
- Parents line up approved videos into playlists. Children only see the result.
- If a parent wants it, videos without music come first. Titles are read for words
  such as "بدون موسيقى"; optionally a small model (YAMNet by Google, Apache License
  2.0) listens to the first minute of the others. It runs on the tablet.
- Everything is stored on the tablet. There is no server.

## Made with

[GeckoView](https://mozilla.github.io/geckoview/) (Mozilla Public License 2.0),
[YAMNet](https://github.com/tensorflow/models/tree/master/research/audioset/yamnet) and
LiteRT by Google, Jetpack Compose, OkHttp and Coil ([Apache License 2.0](licenses/Apache-2.0.txt)),
and the font Baloo Bhaijaan 2 ([Open Font License](licenses/BalooBhaijaan2-OFL.txt)).
The app downloads uBlock Origin and SponsorBlock from addons.mozilla.org.

See [CLAUDE.md](CLAUDE.md) for the code structure and the rules to keep.
