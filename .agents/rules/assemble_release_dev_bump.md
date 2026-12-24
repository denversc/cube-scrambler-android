---
trigger: always_on
description: "Before every assembleRelease build, bump the -devN suffix in app/build.gradle.kts by 1, upload the versioned APK to the cube-scrambler Google Drive folder, and commit and push changes to GitHub."
---

# `assembleRelease` Dev Version Bump, Drive Upload & Push

For **every** `assembleRelease` build in this repository:

1. Read `versionName` in `app/build.gradle.kts` (`android.defaultConfig`).
2. Increment the numeric `-dev<N>` suffix by 1 (e.g. `2.1.1-dev1` → `2.1.1-dev2`; if it ends with `-dev`, change it to `-dev1`). Do not change `versionCode` (it is validated against `major * 1_000_000 + minor * 1_000 + patch` by `exportReleaseMetadata`).
3. Build the debug-signed release APK matching CI:
   ```bash
   ./gradlew --init-script "${PWD}/scripts/sign_release_with_debug.gradle" :app:exportReleaseMetadata assembleRelease
   ```
4. Verify 16 KB alignment with the latest `zipalign` under `$ANDROID_HOME/build-tools`:
   ```bash
   "$zipalign_bin" -c -P 16 4 app/build/outputs/apk/release/app-release.apk
   ```
5. Stage a copy outside the repository named `cube-scrambler-<full-versionName>.apk` and upload it as a new file to the `cube-scrambler` Google Drive folder (ID `1OlbZ96PJQVzgbLLHZlPPNLoX3LJ77AjK`):
   ```bash
   gdrive mutate upload <staged-path>/cube-scrambler-<full-versionName>.apk --parent 1OlbZ96PJQVzgbLLHZlPPNLoX3LJ77AjK
   ```
6. Report the new version, build result, and Google Drive link (`gdrive readonly url <FILE_ID>`).
7. Commit pending changes (including the `app/build.gradle.kts` `-dev<N>` bump) in focused commits following `.agents/rules/git_commit_format.md` (`<filename>: <brief summary>`), and push the current branch to `origin`.
