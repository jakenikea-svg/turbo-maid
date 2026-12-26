# TurboMaid — design document

Date: 2026-12-23
Status: implemented (v1.0.0)
Author: TurboMaid contributors (clean-room project)

## Goal

Build an original, free, privacy-first Android storage cleaner. TurboMaid is a
clean-room alternative to paid "system cleaner" apps: no code, assets or names
taken from any existing product. Every feature runs **on-device** — the app
deliberately ships **without the INTERNET permission**, so it is physically
unable to send data anywhere.

## Target features (all shipped in v1.0.0)

| # | Feature | Module |
|---|---------|--------|
| G1 | Storage analyzer: squarified treemap, drill-down navigation, category coloring | `core/fs/ScanEngine`, `core/analyze/Squarifier`, `ui/analyzer` |
| G2 | Junk cleaner: declarative rules, safe delete with re-validation | `core/junk/JunkRules`, `core/junk/JunkScanner`, `ui/clean` |
| G3 | Duplicate finder: size pre-filter + streamed MD5, keep-newest policy | `core/dup/DuplicateGrouper`, `ui/dupes` |
| G4 | Privacy leftovers: detects folders of uninstalled apps, dot-boundary safe | `core/privacy/LeftoverMatcher`, `ui/privacy` |
| G5 | Auto clean: WorkManager job, free-space threshold, 15-minute floor | `core/automation/ThresholdEvaluator`, `work/*`, `ui/auto` |
| G6 | Lifetime stats + Material You theming | `data/StatsStore`, `ui/AppRoot` |
| G7 | CI: unit tests + debug APK artifact on every push | `.github/workflows/build.yml` |

## Non-goals

- No root-only cleaning of other apps' `Android/data` (impossible without root).
- No cloud backup, account system, ads or telemetry.
- No file shredding promises (flash wear-leveling makes that meaningless).

## Key decisions

| Decision | Choice | Why |
|----------|--------|-----|
| Build stack | Kotlin 2.0.21, Compose BOM 2024.09.03, AGP 8.5.2, minSdk 26 | Compose-only UI, no XML layouts to maintain |
| Architecture | Single module + hand-rolled DI (`AppContainer` lazy singletons) | No annotation processors, fast builds, easy to audit |
| Parallel walk | Work queue + atomic pending counter, 2–8 worker threads | Workers never exit while siblings may enqueue more work |
| Treemap | Bruls squarified algorithm, worst-ratio greedy commit | Balanced tiles for skewed size distributions |
| Duplicates | Size pre-filter → MD5 over 8 KiB chunks, `Semaphore(4)` | Huge files never load fully into memory |
| Junk safety | `PROTECTED_SEGMENT = "Android"` + re-validate before delete | Never touches app data dirs; no TOCTOU races |
| Leftovers | Package-name regex + dot-boundary prefix protection | `com.keeper` installed protects `com.keeper.x`, not `com.keeperx.x` |
| Auto clean | Trigger = storage low **and** ≥ 15 min since last run | WorkManager periodic floor; respects user threshold (5–50%) |
| Persistence | Two DataStore preference files (stats, auto) | Small, typed, no Room overhead for two counters |
| Permissions | MANAGE_EXTERNAL_STORAGE (+ WRITE below Android 11), no INTERNET | Full-storage access is the core feature; privacy is the selling point |

## Testing

60 JVM unit tests cover every core engine (formatter, walker, squarifier,
classifier, duplicate grouper incl. MD5 reference vector, junk scanner,
leftover matcher, threshold evaluator). UI screens use plain state holders so
all logic paths are testable without instrumentation.

## Known limitations

- Other apps' private data (`Android/data`) can only be cleaned by the OS itself.
- Auto-clean notifications need the POST_NOTIFICATIONS grant on Android 13+.
- On Android 11+ the app list needs QUERY_ALL_PACKAGES to match leftovers; it
  is declared explicitly and used only locally.
