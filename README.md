<p align="center">
  <img src="https://files.catbox.moe/jqk9rl.jpg" alt="DUNE" width="100%">
</p>

# DUNE - an Android TV client for Jellyfin

[![License: GPL v2](https://img.shields.io/badge/License-GPL_v2-blue?labelColor=555555&style=for-the-badge)](https://www.gnu.org/licenses/old-licenses/gpl-2.0.en.html)
[![Latest Release](https://img.shields.io/github/v/release/NDRWhun/DUNE?include_prereleases&label=Latest%20Release&labelColor=555555&style=for-the-badge)](https://github.com/NDRWhun/DUNE/releases)
[![GitHub Stars](https://img.shields.io/github/stars/NDRWhun/DUNE?label=Stars&labelColor=555555&style=for-the-badge)](https://github.com/NDRWhun/DUNE/stargazers)
[![Support Me](https://img.shields.io/badge/Support_Me-Ko--fi-FF5E5B?labelColor=555555&style=for-the-badge&logo=kofi&logoColor=white)](https://ko-fi.com/ndrw871375)

> [!NOTE]
> **This is a maintained fork** of [Sam42a/DUNE](https://github.com/Sam42a/DUNE), which has been archived. Its builds are signed with a different key than the original DUNE releases, so uninstall the original app before installing this one (you will need to sign in again).

<p align="center">
  <br>
  <img src="https://i.imgur.com/4Oe1APd.jpeg" alt="DUNE Screenshot" width="100%">
</p>

## About

DUNE is a modified version of the official [Jellyfin Android TV client](https://github.com/jellyfin/jellyfin-androidtv) with a different home screen, its own settings screens and extra options. It is an unofficial project, not affiliated with Jellyfin.

## Requirements

- An Android TV or Google TV device with Android 7.0 or newer
- A Jellyfin server. DUNE is tested against Jellyfin 12.4 and uses the server's current authentication (no legacy authorization needed).

## Installing

Download the APK of the latest version from [Releases](https://github.com/NDRWhun/DUNE/releases) and install it on the TV, for example with a file manager or `adb install`. The package ID is `Dune.enhanced.tv`, so DUNE installs alongside the official Jellyfin app.

New versions can be installed from the app: **Settings → About → Check for updates**.

## Features

### Home screen looks
Four looks, chosen in **Settings → Home → Look**:
- **Ember**, **Lumina** and **Nocturne**: full-screen home screens in the style of current streaming apps, with a featured carousel and rows such as Continue watching, genres and recommendations. Ember also has a Top 10 row. New installs start on Lumina.
- **Classic (legacy)**: the original DUNE home screen. It still works but gets no new features; anyone already using it keeps it after updating.

The look also styles the rest of the app: details pages, library grids and rows, search, the user and server screens, sign-in, dialogs and menus, the music player, the TV guide and the screensaver.

### Player
In Ember, Lumina and Nocturne the video player has its own controls in the style of the look, with panels for audio and subtitles, speed and quality, and episodes, its own skip button, and look-styled Next up and Are you still watching? screens. Audio tracks are named by language and format, like "English - 5.1 Dolby Atmos", instead of their file names. Classic and Live TV keep the original controls.

### Settings
Ember, Lumina and Nocturne each have their own settings screen in their style, grouped into Profile, Home, Playback, Subtitles, Audio, Appearance, Libraries, Screensaver, Accounts, Advanced and About. Subtitle changes show in a live preview. Classic keeps the original settings screens.

### Profiles
Users without a profile picture get an illustrated avatar, and any of the 21 avatars can be picked under **Settings → Profile → Change avatar**.

### Video previews
Optional, off by default (**Settings → Home → Video previews**). When the featured carousel at the top of the home screen stays on a title, a 30-second clip of it plays over its backdrop: from a random point, or from just before where you stopped watching. The page of a movie, series, season or episode plays one the same way, where its backdrop shows; with sound on, it takes over from the theme music. Previews are muted unless **Preview sound** is on, with its own volume. A title with a ready-made clip (a theme video named `dune-preview`, the file `backdrops/dune-preview.mp4`) plays it as it is, in a loop. Otherwise the server transcodes the clip to 720p H.264 and it plays once. Either way it is kept in memory only and nothing is stored on the TV.

#### Ready-made preview clips
A ready-made clip starts at once and costs the server no transcoding. To add one to a title:

1. In the title's folder on the server, make a folder named `backdrops` (for a series, in the series folder).
2. Cut a clip of up to 30 seconds into it as `dune-preview.mp4`, for example with ffmpeg:
   ```sh
   ffmpeg -ss 00:40:00 -t 30 -i "Movie (2020).mkv" -map 0:v:0 -map 0:a:0 -sn -map_metadata -1 \
     -vf "scale=-2:720" -c:v libx264 -crf 23 -preset veryfast -pix_fmt yuv420p \
     -c:a aac -ac 2 -b:a 128k -movflags +faststart backdrops/dune-preview.mp4
   ```
   720p H.264 with stereo AAC plays on any TV and stays a few MB. For an HDR or Dolby Vision source, tone-map it
   to SDR, or the colours look washed out: the ffmpeg that comes with Jellyfin has a `tonemapx` filter for this,
   e.g. `-vf "tonemapx=tonemap=bt2390:apply_dovi=1:t=bt709:m=bt709:p=bt709:format=yuv420p,scale=-2:720"`.
3. Make sure Jellyfin can read the file, then refresh the title's metadata (or scan the library). The clip
   shows up as a theme video named `dune-preview`.

To remove a clip, delete the file and refresh again. Clips longer than 30 seconds are cut to their first
30 seconds.

### Playback intro
A short DUNE intro with sound, with two switches under **Settings → Playback**, both off by default: **Intro before playback** plays it before a movie or episode starts, and **Intro when DUNE opens** plays it once when the app starts, before the home screen. Any key skips it.

### From the Jellyfin client
Playback of movies, series, music and Live TV with the program guide, subtitle and audio track selection, media segment skipping (intros, outros, recaps), theme music, and the in-app screensaver.

## Languages

DUNE's own text is in English, Hungarian, German, French, Spanish, Italian, Brazilian Portuguese, Dutch, Polish and Russian. The rest of the app's text comes from the official Jellyfin Android TV client and its translations, which are made on [Jellyfin's Weblate](https://translate.jellyfin.org/projects/jellyfin-android/jellyfin-androidtv); translations made there go to the Jellyfin client, not to DUNE.

## Building from source

### Requirements
- JDK 21
- Android SDK Platform 37.2
- An Android Studio version that supports Android Gradle Plugin 9.5 (optional; the Gradle wrapper is included)

### Build
```bash
git clone https://github.com/NDRWhun/DUNE.git
cd DUNE

# The variant the releases use (package ID Dune.enhanced.tv)
./gradlew assembleEnhancedRelease

# Install a debug build on a connected device
./gradlew installEnhancedDebug
```

Release builds are only signed when the Gradle properties `dune.keystore.file`, `dune.keystore.password` and optionally `dune.key.alias` are set; otherwise sign the APK yourself before installing it. The `standard` variant (`assembleStandardRelease`) uses the package ID `dune.enhanced.tv`.

### Continuous integration
GitHub Actions runs only for releases. Pushing a `v*` tag runs the unit tests, detekt, Android lint, CodeQL, a dependency vulnerability check, a secret scan and tests against a Jellyfin 12 server, renders screenshots of the home screens and settings, and then builds, signs and publishes the release. Changes are built and tried on a TV before that, outside CI.

## Third-party libraries

- **Jellyfin SDK** - [LGPL-3.0](https://github.com/jellyfin/jellyfin-sdk-kotlin)
- **AndroidX and Jetpack Compose**, including **Media3** for playback - [Apache-2.0](https://developer.android.com/jetpack/androidx)
- **Kotlin Coroutines** - [Apache-2.0](https://github.com/Kotlin/kotlinx.coroutines)
- **Koin** - [Apache-2.0](https://insert-koin.io/)
- **Coil** - [Apache-2.0](https://coil-kt.github.io/coil/)
- **Markwon** - [Apache-2.0](https://noties.io/Markwon/)
- **Timber** - [Apache-2.0](https://github.com/JakeWharton/timber)
- **ACRA** - [Apache-2.0](https://github.com/ACRA/acra)
- **Kotest** - [Apache-2.0](https://kotest.io/)
- **MockK** - [Apache-2.0](https://mockk.io/)

## Acknowledgments

DUNE was created by [Sam42a](https://github.com/Sam42a), and this fork carries on from their work. It is based on the work of the Jellyfin contributors and the Jellyfin Android TV project. The OLED theme is based on [Jellyfin Android TV OLED](https://github.com/LitCastVlog/jellyfin-androidtv-OLED).

## License

This project is licensed under the **GNU General Public License v2.0 (GPL-2.0)**. See the [LICENSE](LICENSE) file for details.
