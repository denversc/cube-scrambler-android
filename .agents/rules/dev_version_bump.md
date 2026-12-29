---
trigger: model_decision
description: "Mandatory -devN versionName bump before building a local or debug-signed release APK"
---

# Bump `-devN` Before Building a Release APK

Before building a release APK (`assembleRelease`) from a `-dev` branch/version (including local
debug-key-signed release APKs using `scripts/sign_release_with_debug.gradle`):

1. Inspect `android.defaultConfig.versionName` in `app/build.gradle.kts`.
2. Bump the `-devN` suffix:
   - `X.Y.Z-dev` → `X.Y.Z-dev1`
   - `X.Y.Z-devN` → `X.Y.Z-dev(N+1)`
3. Keep `android.defaultConfig.versionCode` unchanged (it follows
   `major * 1_000_000 + minor * 1_000 + patch` for both `X.Y.Z-dev*` and `X.Y.Z`).
4. Commit the bump before building: `build.gradle.kts: bump versionName to <new> (was <old>)`.
5. If a build fails before producing an APK, do **not** bump again on the retry—only bump before
   building the next new release APK.
