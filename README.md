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
- **Built-in Browser for Any Website**: Search with DuckDuckGo or Yandex, save custom **Quick sites**, press Play on a video, and download captured streams (including nested `<iframe>` players). Automatically captures **`.epub`, `.pdf`, `.fb2`, `.cbz` books & documents** with site headers/cookies, passes **Browser sign-in cookies** (YouTube, VK, Rutube) directly to `yt-dlp`, blocks ads & redirects, and supports browsing history and cookie/cache cleanup.
- **Movies & Anime Search + Batch Episodes**: Dedicated **Movies** tab searching **Rutube**, **Archive.org**, and **YouTube** by category (**All / Movies / Anime**, optional **10+ min** filter), with 1-tap loading of same-author / related series episodes, batch selection, and **Watch later** bookmarks that check for new episodes.
- **Books & Manga Search + Combined Volumes**: Dedicated **Books** tab for **Archive.org**, **Open Library**, **Gutendex**, and **MangaDex** with **PDF / EPUB / CBZ** output, **RU / EN** chapter filtering, an option to **merge selected manga chapters into a single volume**, and **Read later** bookmarks that check for newly released chapters.
- **Music Search & Spotify Links (Spowlo-style)**: Dedicated **Music** tab to search songs or artists without a link via **SoundCloud** (with automatic **YouTube** fallback and explicit **Auto / SoundCloud / YouTube** source selector), download Spotify tracks, albums, and public playlists, pick **M4A / MP3 / OPUS / FLAC** + bitrate (**Best**, **320**, **192**, **128 kbps**), and embed cover artwork, tags, and **LRCLIB** lyrics (`.lrc` & audio tags).
- **Playlists, Background Queue & History**: Load playlists, pause/resume across restarts, auto-retry drops, filter **Wi-Fi only**, manage download history (**Remove from history** without deleting files, or delete files cleanly), and open/share saved media from `Movies/VideoDownloader`, `Music/VideoDownloader`, `Download/VideoDownloader`, or your chosen SAF folder.
- **Audio, Subtitles, SponsorBlock & Updates**: Skip YouTube sponsor segments, include **EN/RU** subtitles, share links from other apps, and check for in-app GitHub updates (every 7 days or manually in Settings).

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
