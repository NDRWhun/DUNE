# DUNE (NDRWhun fork)

Kotlin Android TV client for Jellyfin. It's a fork of the official jellyfin-androidtv, by way of the archived
[Sam42a/DUNE](https://github.com/Sam42a/DUNE).

## Building

- Requires JDK 21 and Android SDK 35.
- Full check: `./gradlew assembleEnhancedDebug`. Release APK: `./gradlew assembleEnhancedRelease`.
- The shipped flavor is `enhanced`, with app ID `Dune.enhanced.tv`.
- The version comes from the `JELLYFIN_VERSION` environment variable. CI sets it from the git tag.
- Never hard-code version numbers.
- `.github/workflows/build.yml` builds every pull request.
- A `vX.Y.Z` tag publishes a GitHub release, and the in-app "Check for updates" installs it.

## Working on the code

- App code lives under `app/src/main/java/org/jellyfin/androidtv`.
- DUNE's own changes compared to upstream Jellyfin: `git diff 5391bcf1b HEAD`.
- The settings UI is the older Leanback one (`ui/preference`, `PreferencesActivity`). Upstream's unfinished
  Compose migration (#185) was reverted because it did not compile.
- This is a TV app. Every screen must work with a D-pad remote: sensible focus order, no focus traps.
  Keep memory use modest, because many TVs have 2 to 3 GB of RAM.
- `.gitignore` ignores image files (`*.png`, `*.jpg`, `*.webp`), so add new image resources with `git add -f`.
- Keep the app ID `Dune.enhanced.tv`. Don't change signing settings or secrets.

## Commits and pull requests

- Commits are authored by the repository owner (NDRWhun). Don't add `Co-Authored-By: Claude` trailers, and don't
  add "Generated with Claude Code" lines to commits, pull request descriptions or comments.
- When you reuse code from upstream Jellyfin or another author, credit them with a `Co-authored-by:` trailer.
  The GPL needs that attribution, and the original DUNE was criticised for dropping it.
