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
mise exec -- ./gradlew assembleRelease
mise exec -- adb install -r app/build/outputs/apk/release/app-arm64-v8a-release.apk
```

Release builds are signed with this computer's debug key
(`~/.android/debug.keystore`). Keep a copy of that file: a build signed with a
different key cannot update the installed app, and removing the app deletes the
profiles.

## How it works

- The child's home screen is ours. It lists approved videos only, so there is
  nothing to filter and nothing to leak.
- Videos play on YouTube's own page inside GeckoView (the Firefox engine), with
  uBlock Origin and SponsorBlock. Our small extension strips the page down to
  the picture, and the app draws its own controls over it.
- Parent mode shows all of YouTube in the same engine, behind a PIN.
- Everything is stored on the tablet. There is no server.

See [CLAUDE.md](CLAUDE.md) for the code structure and the rules to keep.
