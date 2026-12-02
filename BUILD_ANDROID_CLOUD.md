# Cloud Android APK & AAB Build Guide (Zero Android Studio Required)

**Universal Scanner** (`com.aistudio.universalscanner.qvkmtx`) is a native Kotlin + Jetpack Compose Android project configured for 100% cloud-based APK and AAB builds using **GitHub Actions** (with official **Gradle 9.3.1 Wrapper** + **JDK 21**). You do **not** need Android Studio, Android SDK, or local Gradle installed on your computer.

---

## Step 1: Upload the Project ZIP to GitHub (Browser Only)

### Method A: Direct Push from Google AI Studio (Easiest)
1. In Google AI Studio, click **Push to GitHub** (or the GitHub icon in the top bar) and create or select a **Private** repository.
2. GitHub Actions will automatically start building the Debug APK right after the push finishes.

### Method B: Upload Project ZIP Manually via GitHub Website
1. Export the project as a **ZIP** file from Google AI Studio and unzip it into a folder on your computer or phone.
2. Go to [https://github.com/new](https://github.com/new), enter a repository name (e.g. `universal-scanner-android`), select **Private**, and click **Create repository**.
3. On the empty repository page, click **"uploading an existing file"**.
4. Drag and drop **all files and folders** from inside the unzipped project folder (making sure `gradlew`, `gradlew.bat`, `settings.gradle.kts`, `build.gradle.kts`, `app/`, `gradle/`, and `.github/` are at the root of the repository — **not** nested inside an extra parent folder).
   > **Tip:** On macOS/Windows/Linux, enable hidden files so the `.github/workflows/android-build.yml` folder is included! If GitHub's web uploader skips hidden folders, click **Add file -> Create new file**, type `.github/workflows/android-build.yml`, and paste the workflow contents directly.
5. Click **Commit changes**.

---

## Step 2: Run the Cloud Build & Download the Debug APK

1. Open your GitHub repository and click the **Actions** tab at the top.
2. In the left sidebar, click **Android Cloud APK & AAB Build**.
3. If a build did not already start automatically, click **Run workflow**, keep `build_type` set to **`debug`**, and click the green **Run workflow** button.
4. Wait ~3–6 minutes for the green checkmark on **Build Android APK (Cloud Runner)**.
5. Click the completed workflow run and scroll down to the **Artifacts** section.
6. Click **`UniversalScanner-debug-apk`** to download the ZIP, unzip it, and you will have `app-debug.apk` ready to install on any Android 7.0+ phone.

> **Why Google Sign-In works on this Debug APK:** The workflow automatically decodes `debug.keystore.base64` so the APK is signed with the exact SHA-1 certificate already registered in `app/google-services.json`.

---

## Step 3: Build a Signed Release APK & Play Store AAB (Secure GitHub Secrets)

Never commit `.jks` or `.keystore` files or passwords to Git (`.gitignore` already blocks them).

### Required GitHub Repository Secrets
Open your repository on GitHub -> **Settings** -> **Secrets and variables** -> **Actions** -> **New repository secret**, and add these 3 secrets:

| Secret Name | Value |
|---|---|
| `UPLOAD_KEYSTORE_BASE64` | Base64-encoded contents of your release keystore (`my-upload-key.jks`) containing key alias **`upload`** |
| `STORE_PASSWORD` | Password for your keystore |
| `KEY_PASSWORD` | Password for the **`upload`** key alias |

*(Optional)* If you remove `app/google-services.json` from your repository later, you can also add `GOOGLE_SERVICES_JSON_BASE64` and the workflow will decode it automatically at build time.

> **How to create a release keystore without Android Studio:** You can generate one in any cloud shell (e.g. Google Cloud Shell or GitHub Codespaces) with:
> ```bash
> keytool -genkeypair -v -keystore my-upload-key.jks -storetype JKS \
>   -keyalg RSA -keysize 2048 -validity 10000 -alias upload
> base64 -w 0 my-upload-key.jks
> ```
> Copy the single-line base64 output into `UPLOAD_KEYSTORE_BASE64`, and register your release keystore's SHA-1 (`keytool -list -v -keystore my-upload-key.jks -alias upload`) in Firebase Console for Google Sign-In on release builds.

### Triggering a Signed Release Build
1. Go to **Actions** -> **Android Cloud APK & AAB Build** -> **Run workflow**.
2. Set `build_type` to **`release`** (or **`both`** to build Debug + Release together).
3. Download **`UniversalScanner-release-apk`** (`app-release.apk`) and/or **`UniversalScanner-release-aab`** (`app-release.aab` for Google Play Console) from the **Artifacts** section.

---

## Step 4: Install the APK on Your Android Phone

1. Transfer `app-debug.apk` (or `app-release.apk`) to your Android phone (or download the artifact directly on your phone's browser and unzip it).
2. Tap the `.apk` file in your phone's **Files** app.
3. If prompted, enable **Install unknown apps** for your Files app / browser, then tap **Install**.
4. Open **Universal Scanner**, sign in with Google, and allow **Camera** permission to test live CameraX scanning on real hardware.
