# Video Downloader (Android)

![Video Downloader Showcase](docs/video-downloader-showcase.jpg)

[![Download APK](https://img.shields.io/badge/Download_APK-Latest_Release-23759B?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Konstantin1k2/Video-downloader-websites-social-media-/releases/latest/download/video.downloader.apk)
[![GitHub Release](https://img.shields.io/github/v/release/Konstantin1k2/Video-downloader-websites-social-media-?style=for-the-badge&color=0B1936)](https://github.com/Konstantin1k2/Video-downloader-websites-social-media-/releases/latest)

Standalone Android video & audio downloader built with **Kotlin** and **Jetpack Compose**, powered by embedded `yt-dlp` and `FFmpeg` (`io.github.junkfood02.youtubedl-android`) plus a built-in WebView browser with live stream sniffing.

## Download & Install

- **Direct APK download**: [Download latest `video.downloader.apk`](https://github.com/Konstantin1k2/Video-downloader-websites-social-media-/releases/latest/download/video.downloader.apk) (or browse all versions on the [Releases page](https://github.com/Konstantin1k2/Video-downloader-websites-social-media-/releases/latest))
- **Requirements**: Android 7.0+ (`arm64-v8a`)
- Open the downloaded `.apk` file on your Android device and allow installation from your browser/file manager if prompted.
- **Note for `v1.0` users**: `v1.0` was distributed as a debug build; starting from `v1.1`, releases are signed with a dedicated release key, so uninstall `v1.0` once before installing `v1.1` (future updates from `v1.1+` install directly in place via the built-in updater).

## Features

- **Pre-download Preview & Fixed Quality Sizes**:
  - Automatically fetches thumbnail, title, channel, duration, and estimated file sizes for the fixed quality options (**Best MP4**, **1080p**, **720p**, **480p**, **360p**, **Audio only**) before starting the download.
- **Timecode Trimming (`--download-sections`)**:
  - Enable **Cut fragment** on the main downloader or in the browser sheet to download only a specific interval (e.g. `01:20` – `03:45`) instead of an entire long podcast or livestream.
- **Download from any website (Built-in Browser + Stream Detector)**:
  - Open any site on the **Browser** tab (or search via DuckDuckGo / Yandex / Quick sites, plus custom **+ Add site** bookmarks).
  - Built-in **Ad & redirect blocker** intercepts common ad/tracking/popunder domains and ad scripts in `WebView`, alongside a **History** panel (search, recent sites on Start page) and a one-tap **Clear cookies & cache** control.
  - Automatically intercepts `.mp4`, `.webm`, `.mov`, `.mkv`, HLS (`.m3u8`), and DASH (`.mpd`) streams from network requests and HTML5 `<video>` / `<source>` elements together with page `Referer`, `Origin`, `User-Agent`, and `CookieManager` cookies.
  - Pre-verifies streams via `HttpMediaProbeClient` and `AndroidVideoMetadataExtractor` to filter out empty stubs, tiny placeholders, subtitle/audio-only playlists, and redundant HLS child variants, while separating probable pre-roll ads (`AdClassifier`) and showing **Adaptive** vs **Fixed** quality hints (`QualityAdvisor`).
- **Playlists, Crash-safe Queue & Pause/Resume (`ForegroundService`)**:
  - Paste a playlist link (YouTube, Rutube, VK, SoundCloud, etc.) or tap **Load playlist** on links containing `?list=...` to inspect entries, select which videos/tracks to download, and enqueue them in batch.
  - Downloads run in the background with **Pause / Resume** (`--continue` for `yt-dlp` and `Range` resume for `DirectMediaDownloader`), **Clear** queue, and **Cancel** controls.
  - Queue items, paused progress, and partial `.part` folders are persisted on disk (`download_queue_state.json` + `filesDir/ytdl_jobs`) so unfinished downloads can resume even after closing the app or rebooting the phone.
- **Audio, Subtitles, Updates & `MediaStore` History**:
  - Supports **M4A / MP3** audio extraction, optional **EN/RU subtitles**, `cookies.txt` import, and `yt-dlp` **Stable / Nightly** updates.
  - Built-in **App updates** via GitHub Releases (checks every 7 days when enabled, toggleable in Settings, with manual check, release notes dialog, and in-app APK download/install).
  - Saved files in `Movies/VideoDownloader` and `Music/VideoDownloader` remain listed with **Open / Share / Delete** actions.

## Build & Test Locally

```powershell
$env:JAVA_HOME = "C:\Users\HelloWorld\AppData\Local\Android\jdk-17\jdk-17.0.21.1+2"
$env:ANDROID_HOME = "C:\Users\HelloWorld\AppData\Local\Android\Sdk"
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
.\gradlew.bat :app:testDebugUnitTest :app:assembleRelease
```

> Release signing reads `keystore.properties` (excluded from Git via `.gitignore`). Without `keystore.properties`, you can build the debug APK with `.\gradlew.bat :app:assembleDebug`.
