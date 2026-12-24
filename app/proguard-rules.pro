# TurboMaid keeps minify disabled for source-built releases.
# If you enable R8, the rules below keep WorkManager workers intact.
-keep class dev.turbomaid.work.** { *; }
-keep class androidx.work.** { *; }
