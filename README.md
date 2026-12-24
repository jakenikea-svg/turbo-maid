# TurboMaid

**A free, offline storage cleaner for Android. No ads. No Pro paywall. No internet permission.**

TurboMaid is an original, clean-room storage cleaner built as a genuinely free
alternative to commercial Android cleaners that lock their best features
behind a subscription. It is 100% free (MIT licensed), 100% offline (it does
not even declare the `INTERNET` permission), and its entire engine is covered
by unit tests.

## Features

| Tab | What it does |
| --- | --- |
| **Home** | Live storage ring (used / free / total), all-time cleaned stats, quick actions |
| **Analyze** | Parallel full-storage scan → squarified **treemap** → tap to drill down → delete large files in one tap |
| **Clean** | Rule-based junk cleaner: caches, thumbnails, temp files, logs, trash folders. Re-validates every item before deleting |
| **Dupes** | True duplicate finder: size pre-filter + MD5 content hashing. Keep-newest by default |
| **Auto** | Scheduled cleaner (WorkManager): frees junk when free space drops below your threshold |
| **Privacy** | Finds leftover folders of **uninstalled** apps (`com.example.app.cache` style) and removes them |

## Privacy by design

- **No `INTERNET` permission** — data physically cannot leave your device.
- No ads, no trackers, no analytics, no accounts.
- All cleaning happens locally with explicit safety rules:
  - never touches `Android/` app-private storage,
  - re-validates each item against the filesystem right before deleting,
  - duplicate deletion always keeps one file per group.

## Requirements

- Android 8.0+ (API 26)
- "All files access" permission (prompted in-app) — required to scan and clean shared storage.

## Building

```bash
# unit tests
gradle test

# debug APK
gradle assembleDebug
# → app/build/outputs/apk/debug/app-debug.apk
```

Or open the project in Android Studio (Koala or newer) and press Run.

CI builds and tests every push on `main` — see [.github/workflows/build.yml](.github/workflows/build.yml);
each run publishes the debug APK as an artifact.

## Tech stack

Kotlin 2.0 · Jetpack Compose + Material 3 (dynamic color) · WorkManager ·
DataStore · coroutines. Single module, hand-rolled DI, zero third-party
runtime dependencies beyond AndroidX.

## License

MIT — see [LICENSE](LICENSE).
