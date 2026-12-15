# Video Downloader (Android)

![Video Downloader Showcase](docs/video-downloader-showcase.jpg)

[![Download APK](https://img.shields.io/badge/Download_APK-Latest_Release-23759B?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Nomio111/Video-downloader-websites-social-media-/releases/latest/download/video.downloader.apk)
[![GitHub Release](https://img.shields.io/github/v/release/Nomio111/Video-downloader-websites-social-media-?style=for-the-badge&color=0B1936)](https://github.com/Nomio111/Video-downloader-websites-social-media-/releases/latest)

Download videos, playlists, and audio from social networks and almost any website directly on your Android device.

## Download & Install

- **APK Download**: [Download latest `video.downloader.apk`](https://github.com/Nomio111/Video-downloader-websites-social-media-/releases/latest/download/video.downloader.apk) ([all releases](https://github.com/Nomio111/Video-downloader-websites-social-media-/releases))
- **Requirements**: Android 7.0+ (`arm64-v8a`)
- Tap the downloaded `.apk` file and allow installation when prompted. *(Upgrading from `v1.0`? Uninstall `v1.0` once before installing — updates from `v1.1+` install directly inside the app.)*

## Features

- **Preview & File Size Before Download**: Paste a link to see the thumbnail, title, duration, and estimated size for each quality (**Best MP4**, **1080p**, **720p**, **480p**, **360p**, or **Audio only**) before you start.
- **Cut by Timecode**: Grab only the fragment you need (e.g. `01:20 – 03:45`) instead of downloading an entire multi-hour podcast or livestream.
- **Built-in Browser for Any Website**: Search with DuckDuckGo or Yandex, save custom **Quick sites**, press Play on a video, and download captured streams (including nested `<iframe>` players). Includes an ad & redirect blocker, ad-clip filtering, browsing history, and one-tap cookie/cache cleanup.
- **Playlists & Background Queue**: Load a playlist link, pick individual items, and download them in the background with live progress controls in the app and notifications.
- **Pause, Resume & Auto-Retry**: Pause anytime and continue even after closing the app or rebooting your phone. Automatic retry picks up interrupted downloads right where they dropped, plus an optional **Wi-Fi only** toggle in Settings.
- **Music Search & Spotify Links (Spowlo-style)**: Dedicated **Music** tab to search songs or artists without a link via **SoundCloud** (with automatic **YouTube** fallback and explicit **Auto / SoundCloud / YouTube** source selector), download Spotify tracks, albums, and public playlists, pick **M4A / MP3 / OPUS / FLAC** + bitrate (**Best**, **320**, **192**, **128 kbps**), and embed cover artwork, tags, and **LRCLIB** lyrics (`.lrc` & audio tags).
- **Audio, Subtitles & SponsorBlock**: Extract audio cleanly, optionally skip YouTube sponsor segments, include **EN/RU** subtitles when available, or share links directly from other apps.
- **In-App Updates & Media Library**: Built-in update checks (every 7 days or manually in Settings), custom save folder selection (or default `Movies/VideoDownloader` and `Music/VideoDownloader`), and quick **Open / Share / Delete** management for saved files.

<details>
<summary>For developers: build & test locally</summary>

```powershell
$env:JAVA_HOME = "C:\Users\HelloWorld\AppData\Local\Android\jdk-17\jdk-17.0.21.1+2"
$env:ANDROID_HOME = "C:\Users\HelloWorld\AppData\Local\Android\Sdk"
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
.\gradlew.bat :app:testDebugUnitTest :app:assembleRelease
```

Release signing uses `keystore.properties` (excluded from Git). Without it, build a debug APK with `.\gradlew.bat :app:assembleDebug`.

</details>
