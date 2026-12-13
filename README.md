<p align="center">
  <img src="https://files.catbox.moe/jqk9rl.jpg" alt="DUNE" width="100%">
</p>

# DUNE - an Android TV client for Jellyfin

[![License: GPL v2](https://img.shields.io/badge/License-GPL_v2-blue?labelColor=555555&style=for-the-badge)](https://www.gnu.org/licenses/old-licenses/gpl-2.0.en.html)
[![Latest Release](https://img.shields.io/github/v/release/NDRWhun/DUNE?label=Latest%20Release&labelColor=555555&style=for-the-badge)](https://github.com/NDRWhun/DUNE/releases/latest)
[![GitHub Stars](https://img.shields.io/github/stars/NDRWhun/DUNE?label=Stars&labelColor=555555&style=for-the-badge)](https://github.com/NDRWhun/DUNE/stargazers)
[![Support Me](https://img.shields.io/badge/Support_Me-Ko--fi-FF5E5B?labelColor=555555&style=for-the-badge&logo=kofi&logoColor=white)](https://ko-fi.com/ndrw871375)

> [!NOTE]
> **This is a maintained fork.** The original [Sam42a/DUNE](https://github.com/Sam42a/DUNE) has been archived. Here, GitHub Actions builds every change, and each version tag is published as a signed APK under [Releases](https://github.com/NDRWhun/DUNE/releases), which the app's "Check for updates" button installs.
>
> Builds from this fork are signed with a different key than the original DUNE releases, so uninstall the original app before installing one (you will need to sign in again).

<p align="center">
  <br>
  <img src="https://i.imgur.com/4Oe1APd.jpeg" alt="DUNE Screenshot" width="100%">
</p>

## About

**DUNE** is a modified version of the official [Jellyfin](https://jellyfin.org/) Android TV client with enhanced UI/UX and additional customization options.

> **Note**: This is an unofficial fork not affiliated with the Jellyfin project. The official Jellyfin Android TV client can be found at [jellyfin/jellyfin-androidtv](https://github.com/jellyfin/jellyfin-androidtv).

## Translating

Most of the app's text comes from the official Jellyfin Android TV client, together with its translations, which are made on [Jellyfin's Weblate](https://translate.jellyfin.org/projects/jellyfin-android/jellyfin-androidtv). Translations made there go to the Jellyfin client, not to DUNE. The text that DUNE adds is only in English for now.

## Key Features

### Visual & Interface
**Modernized UI Framework**
- Redesigned home screen with improved content hierarchy
- Enhanced login experience with visual feedback
- Default avatars for users without profile images
- Intuitive search interface with voice input
- Multiple theme options including OLED-optimized dark mode, based on [Jellyfin Android TV OLED](https://github.com/LitCastVlog/jellyfin-androidtv-OLED)

### Customization
**Library Presentation**
- Toggle between classic and modern layouts
- Dynamic backdrops from media artwork
- Customizable homescreen rows (genres, favorites, collections)

### Media Experience
**Enhanced Playback**
- Advanced subtitle controls
- Customizable background effects
- Optimized performance

### Technical Improvements
- Reduced memory usage
- Faster app startup
- Side by side installation alongside official client
- Built in automatic updates

## Building from Source

### Requirements
- Android Studio Rabbit 2 (2026.2.2) or newer, for Android Gradle Plugin 9.5
- Android SDK Platform 37.2
- OpenJDK 21+

### Build Instructions
```bash
# Clone repository
git clone https://github.com/NDRWhun/DUNE.git
cd DUNE

# Build standard version
./gradlew assembleStandardRelease

# Or build enhanced version (coexists with official app)
./gradlew assembleEnhancedRelease
```

### Install on Device
```bash
# Install debug version
./gradlew installStandardDebug

# Install enhanced release
./gradlew installEnhancedRelease
```

**Note:** The enhanced version uses package ID `Dune.enhanced.tv` which allows it to be installed alongside the original Jellyfin app.

## Third-Party Libraries

This project uses the following third-party libraries:

- **Jellyfin SDK** - [LGPL-3.0](https://github.com/jellyfin/jellyfin-sdk-kotlin)
- **AndroidX Libraries** - [Apache-2.0](https://developer.android.com/jetpack/androidx)
- **Kotlin Coroutines** - [Apache-2.0](https://github.com/Kotlin/kotlinx.coroutines)
- **Koin** - [Apache-2.0](https://insert-koin.io/)
- **Coil** - [Apache-2.0](https://coil-kt.github.io/coil/)
- **Markwon** - [Apache-2.0](https://noties.io/Markwon/)
- **Timber** - [Apache-2.0](https://github.com/JakeWharton/timber)
- **ACRA** - [Apache-2.0](https://github.com/ACRA/acra)
- **Kotest** - [Apache-2.0](https://kotest.io/)
- **MockK** - [Apache-2.0](https://mockk.io/)

## Acknowledgments

DUNE was created by [Sam42a](https://github.com/Sam42a), and this fork carries on from their work. It is based on the work of the Jellyfin Contributors. Special thanks to all the developers and community members who have contributed to the Jellyfin Android TV project.

## License

This project is licensed under the **GNU General Public License v2.0 (GPL-2.0)**. See the [LICENSE](LICENSE) file for details.
