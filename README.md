# Auris

A luxury, sound-first Android music player (`com.rahul.auris`, v1.0.0) created by **Rahul Debnath**, built with Kotlin, Jetpack Compose, Media3, and Room.

## Build APK with GitHub Actions

This repository is pre-configured with `.github/workflows/build-apk.yml` to build installable **Debug** and **Release** APKs automatically on GitHub.

### Quick Start (Zero Configuration)
1. Push this project to your GitHub repository.
2. Open the **Actions** tab on GitHub — the **Build Auris APK** workflow starts automatically (or click **Run workflow** manually).
3. Once finished, open the workflow run and download **Auris-1.0.0-APKs** under **Artifacts** (`Auris-1.0.0-release.apk` and `Auris-1.0.0-debug.apk`).

### Publishing a GitHub Release
- Push a version tag such as `v1.0.0`, **or**
- Click **Actions → Build Auris APK → Run workflow** and enable **Publish APK as a GitHub Release**.

### Optional: Permanent Release Signing Key
By default, GitHub Actions signs the release APK with a generated key so builds succeed immediately. To sign with your own permanent keystore (recommended for future in-place updates):
1. Encode your `.jks` file (`alias = upload`) to base64:
   `base64 -w 0 my-upload-key.jks`
2. In your GitHub repo, open **Settings → Secrets and variables → Actions** and add:
   - `KEYSTORE_BASE64`
   - `STORE_PASSWORD`
   - `KEY_PASSWORD`
