# Leen

A private Android app that shows children only the YouTube channels and videos
their parents approved. No ads, sponsors, Shorts, search or suggestions.

It is for family use on our own tablet, not for app stores.

## Build and install

The tools are managed by [mise](https://mise.jdx.dev); the Android SDK lives in
`~/Android/Sdk`.

```sh
mise install
mise exec -- ./gradlew testDebugUnitTest          # fast checks, no device needed
tools/build-release.sh                            # builds, tests and signs
adb install -r app/build/outputs/signed/leen-arm64-v8a.apk
```

Releases are signed as KarimCodes with the files in `~/.android/karimcodes/`,
together with the older `~/.android/debug.keystore`. Back up all of them: without
them no update can be installed over the app, and removing it deletes the profiles.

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

See [CLAUDE.md](CLAUDE.md) for the code structure and the rules to keep.
