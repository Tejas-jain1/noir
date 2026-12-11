# NOIR Android Automated Release Workflow

This document explains how NOIR Android (`com.tejasjain.noir`) tests, builds, signs, and publishes GitHub Releases automatically via GitHub Actions, and how to monitor or recover from failed runs without reusing a `versionCode`.

---

## 1. Pipeline Overview

The workflow is defined in [`../.github/workflows/android-release.yml`](../.github/workflows/android-release.yml) and runs on `ubuntu-latest` with JDK 21 and Android SDK 37 (`build-tools;36.0.0`).

### Triggers
- **Automatic (`push` to `main`)**: Runs whenever a push to `main` modifies files under `android-native/**` or `.github/workflows/android-release.yml`.
  - Changes exclusively to the NOIR web app (`src/`, `api/`, `public/`, `package.json`, etc.) do **not** trigger Android releases.
- **Manual (`workflow_dispatch`)**: Can be started from GitHub **Actions → NOIR Android Release → Run workflow**, with optional inputs:
  - `release_type`: `alpha` (default), `patch`, `minor`, or `major`
  - `custom_version_name`: Optional explicit SemVer string (for example `1.0.0` when graduating from alpha)
  - `prerelease`: Keep `false` (default) so GitHub's `/releases/latest` endpoint always returns the newest automated build to NOIR's in-app updater.

### Pipeline Stages
1. **Commit Deduplication & Version Resolution**:
   - Checks all existing GitHub Releases and Git tags on `Tejas-jain1/noir`.
   - If the current `GITHUB_SHA` already has a published GitHub Release, the workflow exits cleanly without creating a duplicate release.
   - Computes `versionCode` as strictly greater than every published release's `versionCode`, any orphaned higher Git tags, and the baseline `versionCode` in [`app/build.gradle.kts`](app/build.gradle.kts).
   - Computes an increasing `versionName` (e.g., `1.0.0-alpha03` → `1.0.0-alpha04`) and verifies the tag `v<versionName>` does not exist.
2. **Secret Validation**:
   - Verifies that all four required signing secrets exist before building (never prints secret values).
3. **Unit Tests**:
   - Runs `./gradlew :app:testDebugUnitTest --no-daemon --stacktrace`.
   - If any test fails, the workflow stops immediately and **no release or tag is created**.
4. **Signed Release Build**:
   - Decodes `NOIR_RELEASE_KEYSTORE_BASE64` into `$RUNNER_TEMP/noir-release.jks` (`chmod 600`).
   - Runs `./gradlew :app:assembleRelease -PNOIR_VERSION_CODE=<N> -PNOIR_VERSION_NAME=<X.Y.Z>` using the permanent NOIR release signing configuration.
5. **APK Verification**:
   - Verifies APK signature via `apksigner verify --verbose --print-certs`.
   - Confirms the signing certificate SHA-256 matches the permanent `noir-release.jks` fingerprint (`9E:88:79:F8:34:E7:0C:D7:B9:60:D4:07:67:B2:A2:D8:26:C5:C1:31:D9:C8:55:30:54:BE:55:54:A6:C1:1F:0F`).
   - Confirms `applicationId` (`com.tejasjain.noir`), `versionCode`, and `versionName` via `aapt2 dump badging`.
6. **Atomic GitHub Release Publish**:
   - Stages:
     - `noir-v<versionName>-universal-release.apk`
     - `noir-v<versionName>-universal-release.apk.sha256`
     - `output-metadata.json`
   - Creates a **draft** release first, uploads all three assets, and only publishes (`draft=false`, `make_latest=true`) once every upload succeeds.
   - If publishing fails mid-upload, the failure step deletes the incomplete draft release automatically.
   - An `if: always()` step scrubs the temporary keystore and staging files from `$RUNNER_TEMP`.

---

## 2. Required GitHub Actions Secrets

Configure these in **GitHub → Repository → Settings → Secrets and variables → Actions → New repository secret**:

| Secret Name | Required | Description |
| --- | --- | --- |
| `NOIR_RELEASE_KEYSTORE_BASE64` | Yes | Base64-encoded contents of `C:\Users\ADMIN\.android\keystores\noir-release.jks` |
| `NOIR_RELEASE_STORE_PASSWORD` | Yes | Release keystore password (same value as `NOIR_RELEASE_STORE_PASSWORD` in `local.properties`) |
| `NOIR_RELEASE_KEY_ALIAS` | Yes | Release key alias (`NOIR_RELEASE_KEY_ALIAS` in `local.properties`) |
| `NOIR_RELEASE_KEY_PASSWORD` | Yes | Release key password (`NOIR_RELEASE_KEY_PASSWORD` in `local.properties`) |
| `SUPABASE_URL` | Optional | Supabase project URL for cloud account sync |
| `SUPABASE_ANON_KEY` | Optional | Supabase anonymous public key for cloud account sync |

### Copying the Base64 Keystore Safely (Windows PowerShell)
Run this locally to copy the Base64 keystore directly to your clipboard **without** writing it to disk or printing it to the terminal:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("$env:USERPROFILE\.android\keystores\noir-release.jks")) | Set-Clipboard
```

Then paste directly into the `NOIR_RELEASE_KEYSTORE_BASE64` secret field on GitHub.

> **Security rules**: Never commit `noir-release.jks`, `local.properties`, passwords, or `.b64` files into Git. Keep a secure offline backup of `noir-release.jks` and its passwords; losing it prevents in-place updates for existing installs.

---

## 3. How Future Changes Become Releases

1. Make Android changes inside `android-native/`.
2. Run local unit tests before pushing:
   ```powershell
   cd android-native
   .\gradlew.bat :app:testDebugUnitTest
   ```
3. Commit and push to `main`:
   ```powershell
   git add android-native/
   git commit -m "fix(player): ..."
   git push origin main
   ```
4. GitHub Actions automatically tests, increments `versionCode` and `versionName`, builds and signs the universal release APK, and publishes the GitHub Release.
5. Existing NOIR installs detect the new release automatically from **Settings → App Updates**, verify its SHA-256 and signing certificate, and install in place via Android `PackageInstaller` while preserving Room and DataStore user data.

### Local Baseline Synchronization
Passing `-PNOIR_VERSION_CODE` and `-PNOIR_VERSION_NAME` in CI avoids needing automated `[skip ci]` commits back to `main` (which conflict with branch protection and cause local pushes to diverge). When no override flags are passed locally, `app/build.gradle.kts` falls back to its committed defaults (`versionCode = 3`, `versionName = "1.0.0-alpha03"`). Periodically you may update those fallback defaults to match your latest milestone, and CI will always stay strictly higher than both GitHub Releases and the committed fallback.

---

## 4. Monitoring Runs & Diagnosing Failures

Check workflow status under **GitHub → Actions → NOIR Android Release**:
- **Skipped (`Commit <sha> already released as <tag>`)**: Expected when re-running a workflow for a commit that already produced a published release.
- **Missing signing secret error**: One of the four `NOIR_RELEASE_*` secrets is missing or empty in Repository Secrets.
- **Unit test failure**: Inspect the `Run unit tests` step log or download Gradle test output; fix the failing code/test on a new commit and push to `main`.
- **Signature mismatch error**: `NOIR_RELEASE_KEYSTORE_BASE64` does not match the permanent `noir-release.jks` certificate. Replace the secret with the exact permanent keystore before re-running.

---

## 5. Recovering From a Failed Release Without Reusing `versionCode`

### Case A: Failure happened before publishing (tests failed, missing secret, build error)
- Because GitHub Releases are created as drafts **only after** tests, build, and `apksigner` verification pass, **no Git tag or published release was created**.
- Fix the underlying issue (e.g., fix the failing test or update the missing secret), push a new commit to `main` (or re-run via **Run workflow** if only a secret was fixed).
- The next successful run will compute the next `versionCode` cleanly and publish.

### Case B: Failure happened after creating a tag or manual release was partially created
- **Never delete or force-overwrite an already published `versionCode` or tag** if any APK with that build number could have been distributed.
- The workflow's version resolver inspects **all** published releases and **all** Git tags (including orphaned higher tags without a release). If an orphaned tag (such as `v1.0.0-alpha05`) exists from a partial failure, the next run automatically advances both `versionName` (`1.0.0-alpha06`) and `versionCode` (`highest_published + 1 + orphaned_higher_tags`) so neither the tag nor the `versionCode` is reused.
- If you ever need to jump forward manually (for example, to skip a locally distributed test build number), edit the fallback `resolvedVersionCode` / `resolvedVersionName` in [`app/build.gradle.kts`](app/build.gradle.kts) to the last used values and push, or run **Actions → NOIR Android Release → Run workflow** with `custom_version_name`.
