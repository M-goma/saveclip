# SaveClip

Android app (Kotlin + Jetpack Compose) to download videos and audio from YouTube, Facebook, LinkedIn, Instagram, TikTok, X and many other sites, plus a screen to save WhatsApp statuses.

تطبيق أندرويد لتنزيل الفيديو والصوت من يوتيوب وفيسبوك ولينكد إن وغيرها، مع شاشة لحفظ حالات واتساب.

## Features
- Paste a link, or share it to SaveClip from any app (Share → SaveClip); clipboard links are suggested.
- Quality picker built from the formats the site really offers, plus MP3 audio-only.
- Background downloads with progress notification; history with open / share / retry.
- Files are saved to `Movies/SaveClip`, `Music/SaveClip` (no storage permission needed).
- WhatsApp / WhatsApp Business statuses: grant access to the status folder once, then save photos and videos.
- Download engine is [yt-dlp](https://github.com/yt-dlp/yt-dlp) via [youtubedl-android](https://github.com/JunkFood02/youtubedl-android); it auto-updates daily and can be updated from the menu.
- Arabic (RTL) and English UI.

## Install
Download the APK from **Releases**: `arm64-v8a` for almost all phones from 2017 on, `armeabi-v7a` for older 32-bit phones. Android 10+ (API 29).
You may need to allow "Install unknown apps" for your browser.

## Limits
- Private videos and anything behind a login are not supported.
- LinkedIn and Facebook support depends on yt-dlp; public posts usually work, and a site change can break it until yt-dlp is updated (menu → Update engine).
- WhatsApp statuses only appear after you have viewed them in WhatsApp.
- Only download content you own or are allowed to download, and follow each site's terms. Not suitable for publishing on Google Play (its policy forbids YouTube downloaders).

## Build
```
./gradlew testDebugUnitTest      # unit tests
./gradlew assembleRelease        # needs keystore.properties (see app/build.gradle.kts), otherwise the APK is unsigned
```
Requires JDK 17+ and Android SDK 34. `keystore.properties` and `*.keystore` are git-ignored; keep your own key to be able to update installs.
