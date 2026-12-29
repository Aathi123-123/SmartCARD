# SmartCard AI

An Android business card scanner built with Kotlin, Jetpack Compose, CameraX and Room. Capture a card, review the recognized details, and organize the result on your phone.

## Features

- Automatic or manual capture with a fixed guide, perspective correction and support for two-sided cards.
- On-device OCR with Google ML Kit and Tesseract. The bundled models support Arabic, English, French, Hindi, Russian and Spanish. Review results before saving, especially on multilingual cards.
- Search, categories, follow-up reminders and optional location tags.
- Local PIN lock, optional strong biometrics, CSV and vCard sharing.

## Build locally

Use JDK 17, Android SDK Platform 35 and Android SDK Build Tools 35.0.0. Open the repository root in Android Studio or set `ANDROID_HOME` to the SDK directory. The Gradle wrapper downloads Gradle 8.9 and the build resolves dependencies from Google and Maven Central.

On Windows, run the following from PowerShell.

```powershell
.\gradlew.bat testReleaseUnitTest lintRelease assembleDebug
```

On macOS or Linux, run the following from the project root.

```sh
./gradlew testReleaseUnitTest lintRelease assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Android 7.0 (API 24) or newer is required. A locally built debug APK cannot replace a build signed by a different key. Uninstalling removes app data.

## Verify and distribute

Run `./gradlew assembleRelease bundleRelease` for optimized unsigned artifacts. The GitHub Actions workflow checks the build on pushes to main and pull requests. It does not publish builds or require signing secrets. Use a private signing key outside the repository for distribution. Keep the key and R8 mapping for each release in secure storage.

Use [the bilingual sample](SmartCard-bilingual.html) or [the English sample](SmartCard-camera-test.html) on a second screen. Open the HTML locally, keep all four edges visible and check the recognized name, company, role, email and phone. Test new builds on a disposable emulator or test phone. Android instrumentation tests are under `app/src/androidTest`. The saved-photo and live-location checks require explicit instrumentation arguments.

## Privacy and security

See the [in-app privacy policy](app/src/main/assets/privacy.txt) and [security reporting guide](SECURITY.md). The app has no direct Internet permission. Android location services and external apps opened by the user can use a network. The PIN protects app access. Photos and the Room database use app-private storage without separate application-level encryption. Shared exports are readable by recipients.

## Third-party components

The [OCR notices](app/src/main/assets/tessdata/NOTICE.txt) identify the bundled Tesseract library and language data. Their license files are kept alongside the models. Checksums for the supplied binaries are in `tools/ocr-inputs.sha256`. These third-party licenses do not grant a license to the rest of the project.
