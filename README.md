<p align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="112" alt="lucy app icon">
</p>

<h1 align="center">lucy</h1>

<p align="center">A minimalist Android reader for manga and manhwa.</p>

lucy is a native Android app built with Kotlin and Jetpack Compose. It pairs a monochrome black-and-white interface with a Tachiyomi/Keiyoushi-compatible extension runtime, built-in Webtoon and Paged readers, and daily background chapter updates.

## Download

Get the latest signed APK from [Releases](https://github.com/yowayui/lucyapp/releases/latest).

Requirements: Android 7.0 (API 24) or newer.

Download the APK, open it, and allow installation from unknown sources when Android asks. Newer releases install over the old app as long as the signing key stays the same.

## Features

- **Home**: Continue Reading shelf for jumping straight back into recent extension chapters
- **Extensions**: Browse, install, update, and manage Tachiyomi/Keiyoushi extensions from the default repo or custom repository URLs
- **Browse & Search**: Popular, Latest, and source search per extension, plus global search across all installed sources
- **Reader**: Webtoon mode with vertical scrolling or Paged mode with horizontal swiping, plus automatic next chapter
- **Library**: Bookmarks, reading history, and per-chapter read markers stored locally
- **Updates**: Background chapter checks for bookmarked and recent series, plus dedicated in-app update settings with Stable and Beta channels
- **Networking**: Cloudflare DNS-over-HTTPS fallback, per-source rate limiting, and source-aware image loading
- **Appearance**: Light and dark themes following the system setting by default
- **No account**: Bookmarks, history, extensions, and settings stay on the device

## About extensions

lucy does not ship with a bundled manga catalog or host any content. Sources and chapters are loaded through user-installed Tachiyomi/Keiyoushi extensions. Titles, images, and chapters belong to their respective owners and sites.

## Tech stack

- Kotlin and Jetpack Compose with Material 3
- Tachiyomi/Keiyoushi extension compatibility layer (QuickJS, ProtoBuf, Injekt, RxJava)
- OkHttp 5 (with Brotli, Zstd, and DoH fallback) and Jsoup
- Coil for image loading
- WorkManager for daily background updates
- SQLite for local bookmarks, reading history, and read state

## License

All rights reserved. See [LICENSE](LICENSE) for details.
