# Trade Inc — Export & APK Download Guide

Chat messages cannot attach or send binary ZIP or APK files directly. Use either option below to download **Trade Inc** as a project ZIP or installable Android APK.

## Option 1: Fastest — Download Directly From AI Studio

1. Open the **Settings** menu (gear icon) in AI Studio.
2. Select one of the export options:
   - **Generate APK / AAB** to build and download an installable Android app file.
   - **Export as ZIP** to download the complete source code project.
3. Wait for the package to finish building, then save it to your device.

> **Recommended for Google Sign-In:** Generating the APK from AI Studio keeps the debug signing certificate that is already registered with your Firebase project.

## Option 2: Automated Cloud APK via GitHub Actions

1. Click the **GitHub** button in AI Studio's top toolbar (or chat button).
2. Connect your GitHub account, pick or create a repository, and push **Trade Inc**.
3. Open your repository on GitHub and go to the **Actions** tab.
4. Select the **Build Trade Inc APK** workflow (it runs automatically on push to `main`/`master`, or click **Run workflow** manually).
5. When it finishes, scroll to **Artifacts** and download **`Trade-Inc-debug-apk`**. Unzip the downloaded file to get `app-debug.apk`.

> **Note on Google Sign-In with GitHub-built APKs:** Because private keystores are never stored in source control, the GitHub workflow generates a temporary debug keystore. If you plan to sign in with Google on a GitHub-built APK, register that keystore's SHA-1 fingerprint in Firebase Console for `com.aistudio.pipguard.ktrvxm`.

## Installing `app-debug.apk` on an Android Phone

1. Copy or download `app-debug.apk` onto your Android device.
2. Tap the file in your Files app or browser Downloads list.
3. If prompted, allow your browser/Files app to install apps from unknown sources.
4. Tap **Install** and open **Trade Inc**.

## Security Reminders

- Never commit `.env`, API keys, broker credentials, or release signing keystores to a public GitHub repository.
- Broker API tokens entered inside **Trade Inc** are encrypted locally on-device with Android Keystore and never written to Firestore.
- For Google Play Store uploads, generate a signed **AAB** via AI Studio's **Settings** menu or configure encrypted GitHub Secrets.
