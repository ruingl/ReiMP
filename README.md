# ReiMP

**ReiMP** is a native Android music player built with **Kotlin**, **Jetpack Compose**, and **Material 3 Expressive** design.

## Features
- **Always-On YouTube Music Streaming:** Powered by InnerTube (`WEB_REMIX` for home/search/up-next, `IOS` / `ANDROID_VR` / `ANDROID_MUSIC` for direct audio streams with client-matched `PlayerClient` headers, inspired by `kushagrasinghx/BitChord`).
- **Material 3 Expressive UI:** Dynamic color scheme extracted from the current track's upscaled album art (`1200x1200`), morphing Play/Pause FAB, and an animated wavy progress seekbar.
- **Synced Lyrics:** Fetches line- and word-synced LRC lyrics from **LRCLIB** (with title noise cleaning & duration matching) and falls back to YouTube Music's lyrics tab. Tap any lyric line to seek.
- **Download Source Dropdown:**
  - **YouTube Music** (`M4A / Opus`) — fast direct audio download.
  - **Mornye** (`Lossless FLAC`) — Hi-Res FLAC via Mornye-compatible lossless providers (plus optional custom `Mornye-Python` server URL).

## Cloud APK Build (GitHub Actions)
Push this repository to GitHub on `main` or `master` and open the **Actions** tab to download the compiled `ReiMP-debug-apk` artifact.

## Initialize Git Locally
If `git` is installed on your machine, run:
```bash
git init
git add .
git commit -m "Initial commit: ReiMP Material 3 Expressive Android app"
```
