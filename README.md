# Video Downloader (Android)

![Video Downloader Showcase](docs/video-downloader-showcase.jpg)

[![Download APK](https://img.shields.io/badge/Download_APK-Latest_Release-23759B?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Konstantin1k2/Video-downloader-websites-social-media-/releases/latest/download/video.downloader.apk)
[![GitHub Release](https://img.shields.io/github/v/release/Konstantin1k2/Video-downloader-websites-social-media-?style=for-the-badge&color=0B1936)](https://github.com/Konstantin1k2/Video-downloader-websites-social-media-/releases/latest)

Download videos, playlists, and audio from social networks and almost any website directly on your Android device.

## Download & Install

- **APK Download**: [Download latest `video.downloader.apk`](https://github.com/Konstantin1k2/Video-downloader-websites-social-media-/releases/latest/download/video.downloader.apk) ([all releases](https://github.com/Konstantin1k2/Video-downloader-websites-social-media-/releases))
- **Requirements**: Android 7.0+ (`arm64-v8a`)
- Tap the downloaded `.apk` file and allow installation when prompted. *(Upgrading from `v1.0`? Uninstall `v1.0` once before installing `v1.1` — future updates from `v1.1+` update directly inside the app.)*

## Features

- **Preview & File Size Before Download**: Paste a link to see the thumbnail, title, duration, and estimated size for each quality (**Best MP4**, **1080p**, **720p**, **480p**, **360p**, or **Audio only**) before you start.
- **Cut by Timecode**: Grab only the fragment you need (e.g. `01:20 – 03:45`) instead of downloading an entire multi-hour podcast or livestream.
- **Built-in Browser for Any Website**: Search with DuckDuckGo or Yandex, save custom **Quick sites**, press Play on a video, and download captured streams. Includes an ad & redirect blocker, ad-clip filtering, browsing history, and one-tap cookie/cache cleanup.
- **Playlists & Background Queue**: Load a playlist link, pick individual items, and download them in the background with live progress controls in the app and notifications.
- **Pause, Resume & Restart Recovery**: Pause anytime and continue later — your queue and unfinished downloads are preserved even if you close the app or restart your phone.
- **Audio, Subtitles & Easy Sharing**: Extract audio as **M4A** or **MP3**, include **EN/RU** subtitles when available, or share links directly from other apps.
- **In-App Updates & Media Library**: Built-in update checks (every 7 days or manually in Settings) and quick **Open / Share / Delete** management for saved files in `Movies/VideoDownloader` and `Music/VideoDownloader`.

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
