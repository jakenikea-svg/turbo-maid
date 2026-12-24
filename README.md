# TurboMaid

A fast, **free**, privacy-first storage cleaner for Android. Clean-room project:
no code, assets or names from any existing cleaner app. The whole thing runs
on-device — TurboMaid ships **without the INTERNET permission**, so it cannot
send a single byte anywhere.

[![build](https://github.com/jakenikea-svg/turbo-maid/actions/workflows/build.yml/badge.svg)](https://github.com/jakenikea-svg/turbo-maid/actions/workflows/build.yml)

## Features

- **Storage analyzer** — squarified treemap of your storage with drill-down
  navigation and per-category coloring (images, video, audio, documents,
  archives, apps).
- **Junk clean** — rebuildable junk only: app/gallery caches, thumbnails, temp
  files, logs, trash. Every deletion is re-validated against the live
  filesystem first, and anything under an `Android/` path segment is never
  touched.
- **Duplicates** — byte-identical files found via size pre-filter + streamed
  MD5 hashing. Keep the newest copy (or the oldest), delete the rest.
- **Privacy leftovers** — detects folders left in shared storage by apps you
  already uninstalled, with safe dot-boundary matching so installed packages
  and their siblings are protected.
- **Auto clean** — background job (WorkManager) that wipes junk whenever free
  space drops below your threshold (5–50%, default 20%), at most every 15
  minutes, with a notification of what it freed.
- **Lifetime stats + Material You** — dynamic color on Android 12+, hand-tuned
  palette below, dark mode everywhere.

## Privacy

- **No INTERNET permission** — verified in every release; the app is
  structurally offline.
- App list access (`QUERY_ALL_PACKAGES`) is used **locally only**, to tell
  leftovers apart from live apps.
- No analytics, no ads, no accounts, no background services phoning home.

## Build

Requirements: JDK 17+, Android SDK 34.

```bash
gradle test          # 60 unit tests, pure JVM
gradle assembleDebug # produces app/build/outputs/apk/debug/app-debug.apk
```

CI builds the debug APK on every push to `main` — grab it from the
**TurboMaid-debug-apk** artifact of the latest [Actions run](https://github.com/jakenikea-svg/turbo-maid/actions).

## Install

Enable *Install unknown apps* for your file manager, then install the APK.
On first launch TurboMaid walks you through granting **All files access**
(system settings screen — required for any storage cleaner to read storage).

## Known limitations

- Without root, other apps' private data (`Android/data/…`) can only be
  cleared by Android itself — TurboMaid cleans shared storage and rebuildable
  caches instead.
- Auto-clean notifications require the notification permission on Android 13+.
- The auto-clean background check runs at most every 15 minutes (WorkManager's
  minimum period).

## License

[MIT](LICENSE)
