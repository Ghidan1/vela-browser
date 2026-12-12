# Vela

متصفح أندرويد خفيف مع حجب إعلانات حقيقي — Kotlin + Jetpack Compose + WebView.

A lightweight Android browser with real ad blocking. Arabic RTL primary UI + English, dark-first.

## Features (v1.0.0)

- **Ad blocking**: request-level domain blocking (`shouldInterceptRequest`) with a bundled curated list, per-page blocked counter, per-site exceptions, pop-up blocking, third-party cookies off by default. Blocklist auto-updates weekly from EasyList/EasyPrivacy (domain rules extracted), or manually from Settings.
- **Tabs**: normal + private tabs, persisted across restarts, thumbnail grid switcher.
- **Bottom address bar** for one-handed use; dock shrinks on scroll.
- **Home dashboard**: favorites grid, recent visits, "blocked today" card. No news/weather/ads.
- Bookmarks + history (local SQLite only), find-in-page, force-dark pages, desktop mode, downloads via DownloadManager, share/copy link, long-press link actions.
- No accounts, no analytics, no tracking. All data stays on device.

## Notes

- Storage uses plain SQLite instead of Room to avoid KSP/Kotlin version coupling and keep the APK small.
- System font with careful weights (bundling IBM Plex Sans Arabic + Inter would add ~1 MB).
- Domain blocking cannot remove in-video ads (e.g. YouTube) or cosmetic page elements; it stops ad/tracker requests from loading, which covers most sites.

Package: `com.ahmed.vela` · minSdk 24 · targetSdk 34
