<h1 align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/gifs/logo_dark.gif">
    <img src="docs/gifs/logo_light.gif" width="380" alt="LastStats">
  </picture>
</h1>

<p align="center">
  <a href="https://github.com/SanoBld/LastStats/releases"><img src="https://img.shields.io/endpoint?url=https%3A%2F%2Fsanobld.github.io%2FLastStats%2Fdata%2Fbadge-version.json&style=flat-square" alt="Latest release"></a>
  <a href="https://github.com/SanoBld/LastStats/releases"><img src="https://img.shields.io/endpoint?url=https%3A%2F%2Fsanobld.github.io%2FLastStats%2Fdata%2Fbadge-downloads.json&style=flat-square" alt="Total downloads"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL%20v3-7C3AED?style=flat-square" alt="License"></a>
  <a href="https://discord.gg/JjqmkQgZBs"><img src="https://img.shields.io/badge/Discord-Join-5865F2?style=flat-square&logo=discord&logoColor=white" alt="Discord"></a>
</p>

LastStats is a free app that shows what you really listen to. It reads your Last.fm history and turns it into stats, rankings, recaps and animated artist pages. It is written in Kotlin with Compose Multiplatform and Material 3 Expressive: one code base for Android, Windows, macOS, Linux and iPhone.

🌐 [Website](https://sanobld.github.io/LastStats/) · 💬 [Discord](https://discord.gg/JjqmkQgZBs)

<p align="center">
  <img src="docs/gifs/presentation.gif" width="760" alt="LastStats in action: dashboard, rankings, artist pages, charts, music calendar, live colors, yearly Wrapped, on computer and phone">
</p>

---

## What you can do with it

- **Dashboard:** now playing, recent tracks, friends activity and a calendar of your recent weeks.
- **Artist, album and track pages:** your stats, global stats, tags, popular tracks, translated biographies, lyrics, animated posters and a 3D flip cover.
- **Look back:** charts, multi-year heatmap, rankings, day-by-day history, and daily, weekly, monthly and yearly recaps you can share as images.
- **Friends:** follow Last.fm friends and get a music compatibility score by artists, genres, tracks and albums. Profile cards can carry a QR code.
- **Favorites:** love tracks, artists and albums, with folders and filters.
- **Achievements:** a level system based on your real listening.
- **Make it yours:** light, dark or AMOLED theme, your own accent color or dynamic color, 10 languages, notifications, home screen widgets, backups, a power saving mode and a lite mode for less powerful devices.

Everything comes from the Last.fm API (and ListenBrainz when you pick it as a source). Nothing is simulated.

---

## Screenshots

| Dashboard | Charts | Rankings |
|---|---|---|
| <img src="docs/screenshots/dashboard.png" width="230" alt="Dashboard"> | <img src="docs/screenshots/charts.png" width="230" alt="Charts"> | <img src="docs/screenshots/rankings.png" width="230" alt="Rankings"> |

| History | For you | Weekly recap |
|---|---|---|
| <img src="docs/screenshots/history.png" width="230" alt="Day-by-day history"> | <img src="docs/screenshots/discover.png" width="230" alt="For you and world charts"> | <img src="docs/screenshots/weekly_recap.png" width="230" alt="Weekly recap"> |

| Track page | Cover, full screen | Profile |
|---|---|---|
| <img src="docs/screenshots/artist_detail.png" width="230" alt="Track page"> | <img src="docs/screenshots/album_view.png" width="230" alt="Cover in full screen"> | <img src="docs/screenshots/profile.png" width="230" alt="Profile page"> |

More, including the 3D flip cover and the achievements, in the [gallery on the website](https://sanobld.github.io/LastStats/#gallery).

---

## Install

Download from the [releases page](https://github.com/SanoBld/LastStats/releases):

| Platform | File |
|---|---|
| Android (most phones) | `app-arm64-v8a-release.apk` (or `app-universal-release.apk` if unsure) |
| Windows | `LastStats-Setup.exe` or `laststats-windows.zip` (x64), `LastStats-Setup-arm64.exe` or `laststats-windows-arm64.zip` (ARM64) |
| macOS | `LastStats-macos-arm64.dmg` (Apple silicon) or `LastStats-macos-x64.dmg` (Intel) |
| Linux | `LastStats.AppImage`, `laststats-linux.deb`, `laststats-linux.rpm` or `laststats-linux.zip` (x64); the same names ending in `-arm64` for ARM64 |
| iPhone / iPad | `LastStats.ipa` (unsigned: install it with AltStore or Sideloadly) |

If Android blocks the install, allow "Install unknown apps" for the app you opened the file with, then try again.

---

## Build from source

You need JDK 17 or newer. Android also needs the Android SDK (API 37). iOS needs a Mac with Xcode and XcodeGen.

```powershell
git clone https://github.com/SanoBld/LastStats.git
cd LastStats
.\gradlew.bat :app:assembleDebug          # Android APK
.\gradlew.bat :desktop:run                # desktop app on this computer
.\gradlew.bat :desktop:createDistributable # portable desktop app for this OS
```

iPhone (on a Mac): `cd iosApp && xcodegen generate`, then open `iosApp.xcodeproj` in Xcode.

Translations live in `shared/src/commonMain/composeResources/files/strings/<language>.json`.

---

## Project layout

```
shared/src/commonMain/kotlin/com/sanobld/laststats/
  core/        app state, strings, formatters, helpers
  data/        models, remote APIs, local storage (Room, DataStore), repositories
  domain/      taste, achievements, recap, power saving and library logic
  system/      notifications, workers, widgets, updates, backup, share
  ui/          theme, components, navigation, screens
shared/src/commonMain/composeResources/   strings in 10 languages, fonts, icons
shared/src/commonTest/                    unit tests for the pure logic
app/  desktop/  iosApp/                   platform entry points
```

Run the tests with `./gradlew :shared:desktopTest` (or `:shared:testDebugUnitTest` for Android).

---

## Legal

**Independent project.** LastStats is not affiliated with or endorsed by Last.fm, Spotify, YouTube, Apple, Deezer, TheAudioDB, MusicBrainz, Wikipedia or GitHub. Their names and logos belong to their owners.

**Your data.** Everything stays on your device, and we keep no copy. The camera is only used to scan QR codes.

**License.** GNU GPL v3, © 2026 Sano Bld. See [LICENSE](LICENSE) and [NOTICE.md](NOTICE.md).

**AI.** AI helped with part of the development and with the in-app translations.
