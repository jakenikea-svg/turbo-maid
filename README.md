# TurboMaid

[![Build](https://github.com/jakenikea-svg/turbo-maid/actions/workflows/build.yml/badge.svg)](https://github.com/jakenikea-svg/turbo-maid/actions/workflows/build.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

A clean, free Android storage cleaner. Finds what is eating your space and
removes it — entirely on your phone. TurboMaid **does not declare the
INTERNET permission at all**, so there is no way for anything you scan or
delete to leave your device.

## Features

- **Storage** — squarified treemap of your storage with drill-down navigation,
  plus a list view that is easier to scan on small tiles. Category colors show
  what kind of data dominates (images, video, audio, documents, archives, apps).
- **Clean** — one-tap scan for junk (caches, thumbnails, temp files, logs,
  trashed files), grouped results with per-item selection and a single delete
  action. Everything under `Android` system folders is never touched, and every
  deletion is revalidated against the live filesystem to avoid races.
- **Duplicates** — two-phase duplicate detection (size pre-filter, then MD5
  content hashing with bounded concurrency). Groups show identical files; keep
  one copy per group (newest by default) and delete the rest.
- **Leftovers** — folders left behind by uninstalled apps, detected conservatively:
  a name must look like an Android package, and installed packages protect
  themselves and their namespace.
- **Auto clean** — WorkManager job that cleans junk when free space drops below
  your threshold (5–50%, default 20%), at most once every 15 minutes.

## Privacy by construction

- No INTERNET permission — the app physically cannot use a network.
- No analytics, ads or trackers anywhere in the code.
- All scanning, hashing and deleting happens locally.

## Build

Requires JDK 17.

```bash
gradle test          # 60 JVM unit tests covering the core engine
gradle assembleDebug # debug APK at app/build/outputs/apk/debug/
```

GitHub Actions runs the tests and publishes a debug APK artifact. The GitLab CI
configuration mirrors the same jobs.

## Tech

- Kotlin 2.0, Jetpack Compose (Material 3, dynamic color on Android 12+, dark mode)
- Multi-threaded filesystem walker with a work-queue design that cannot
  under-count pending directories
- Squarified treemap layout (Bruls et al.)
- DataStore for preferences and cleanup history, WorkManager for scheduling
- Hand-rolled dependency container — no annotation processors, no reflection

## License

MIT — see [LICENSE](LICENSE).
