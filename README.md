# Video Downloader (Android)

![Video Downloader Showcase](docs/video-downloader-showcase.jpg)

[![Download APK](https://img.shields.io/badge/Download_APK-Latest_Release-23759B?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Konstantin1k2/Video-downloader-websites-social-media-/releases/latest/download/video.downloader.apk)
[![GitHub Release](https://img.shields.io/github/v/release/Konstantin1k2/Video-downloader-websites-social-media-?style=for-the-badge&color=0B1936)](https://github.com/Konstantin1k2/Video-downloader-websites-social-media-/releases/latest)

Standalone Android video & audio downloader built with **Kotlin** and **Jetpack Compose**, powered by embedded `yt-dlp` and `FFmpeg` (`io.github.junkfood02.youtubedl-android`) plus a built-in WebView browser with live stream sniffing.

## Download & Install

- **Direct APK download**: [Download latest `video.downloader.apk`](https://github.com/Konstantin1k2/Video-downloader-websites-social-media-/releases/latest/download/video.downloader.apk) (or browse all versions on the [Releases page](https://github.com/Konstantin1k2/Video-downloader-websites-social-media-/releases/latest))
- **Requirements**: Android 7.0+ (`arm64-v8a`)
- Open the downloaded `.apk` file on your Android device and allow installation from your browser/file manager if prompted.

## Features

- **Download from any website (Built-in Browser + Stream Detector)**:
  - Open any site on the **Browser** tab (or search via DuckDuckGo / Yandex / Quick sites, plus custom **+ Add site** bookmarks).
  - Automatically intercepts `.mp4`, `.webm`, `.mov`, `.mkv`, HLS (`.m3u8`), and DASH (`.mpd`) streams from network requests and HTML5 `<video>` / `<source>` elements together with page `Referer`, `Origin`, `User-Agent`, and `CookieManager` cookies.
  - Pre-verifies streams via `HttpMediaProbeClient` and `AndroidVideoMetadataExtractor` to filter out empty stubs, tiny placeholders, subtitle/audio-only playlists, and redundant HLS child variants.
  - Separates probable pre-roll ads and short clips into a collapsible **Possible ads / short clips** section (`AdClassifier`).
  - Indicates whether a stream is **Adaptive** (uses your selected quality) or **Fixed / Single stream** (warns if quality depends on the web player).
- **Direct link extraction & HTTP fallback**:
  - Paste or share (`ACTION_SEND`) URLs from social networks or websites; offers a one-tap **Open in Browser to detect video** button when direct extraction fails.
  - Falls back to `DirectMediaDownloader` for progressive HTTP(S) video endpoints when needed.
- **Pause, Resume & Background Queue (`ForegroundService`)**:
  - Downloads continue in the background with a live progress bar, **Pause / Resume** (`--continue` for `yt-dlp` and `Range` resume for direct HTTP downloads), and **Cancel** controls both in the app and in notifications.
  - Queue multiple links sequentially; completed banners shrink into a compact row once a new download starts.
- **Quality & Audio Formats**:
  - **Best MP4**, **1080p**, **720p**, **480p**, **360p**, **Audio only (`M4A` / `MP3`)**, and optional embedded **subtitles (`EN/RU`)**.
- **Persistent `MediaStore` History & `yt-dlp` Settings**:
  - Saved files in `Movies/VideoDownloader` and `Music/VideoDownloader` stay accessible after restart (Open / Share / Delete).
  - Built-in **Stable / Nightly** `yt-dlp` updates, cache cleanup, and optional `cookies.txt` import.

## Build & Test Locally

```powershell
$env:JAVA_HOME = "C:\Users\HelloWorld\AppData\Local\Android\jdk-17\jdk-17.0.21.1+2"
$env:ANDROID_HOME = "C:\Users\HelloWorld\AppData\Local\Android\Sdk"
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```
