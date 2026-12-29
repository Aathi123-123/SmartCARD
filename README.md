<p align="center">
  <img src="docs/hero.svg" width="100%" alt="SmartCard AI — Business cards, made searchable. Android 7.0 and up. Six languages. On-device text recognition.">
</p>

<p align="center">
  <strong>Scan a business card, check the details, and find the right person when it’s time to follow up.</strong><br>
  SmartCard AI reads both sides of a card on your Android phone. No account required.
</p>

<p align="center">
  <a href="https://github.com/Aathi123-123/SmartCARD/releases/download/v1.1.1/SmartCard-1.1.1.apk"><img src="docs/download.svg" width="304" alt="Download SmartCard AI 1.1.1 APK for Android"></a>
</p>
<p align="center">
  <a href="https://github.com/Aathi123-123/SmartCARD/releases/tag/v1.1.1">Version 1.1.1</a> &nbsp;·&nbsp; Android APK &nbsp;·&nbsp;
  <a href="#your-first-scan">First scan</a> &nbsp;·&nbsp;
  <a href="#privacy-and-control">Privacy</a> &nbsp;·&nbsp;
  <a href="#for-developers">Developers</a>
</p>

## What you can do

| When you need to… | How SmartCard helps |
| :--- | :--- |
| **Save a new contact** | Capture a card automatically, use the shutter, or choose a photo. Check the name, company, job title, phone and email before saving. |
| **Read a bilingual card** | Scan Arabic and English side by side or on opposite sides. The reader also supports French, Hindi, Russian and Spanish. |
| **Find someone later** | Search your collection, browse categories, or use optional location tags to remember where you met. |
| **Follow up after an event** | Add a note, set a reminder, or open your preferred calling, email or messaging app from the saved card. |
| **Share a contact or list** | Send a vCard to a colleague or export a CSV file for a spreadsheet. |

## Install on Android

1. On a phone running **Android 7.0 or later**, [download SmartCard-1.1.1.apk](https://github.com/Aathi123-123/SmartCARD/releases/download/v1.1.1/SmartCard-1.1.1.apk).
2. Open the APK from **Downloads**. If Android asks for permission to install from this source, check that the file came from the [official release](https://github.com/Aathi123-123/SmartCARD/releases/tag/v1.1.1) before allowing it.
3. Tap **Install**, then **Open**. You can turn off installation permission for that source afterward.

<details>
<summary><strong>Already using a test build?</strong> Read this before installing.</summary>

The production APK uses a different signing key from earlier debug builds. Android cannot install it over a differently signed copy. **Uninstalling erases your local cards.** Keep the test build installed if you need those records. CSV and vCard exports omit photos and some fields.

</details>

## Your first scan

1. **Frame the card.** Tap **Scan a card** and allow camera access. Keep all four edges inside the guide. With **Auto** on, hold still until the shutter ring fills.
2. **Check the photo.** Adjust the crop or tap **Retake**. For a two-sided card, tap **Add back** and photograph the reverse.
3. **Review and save.** Tap **Review one side** or **Review both sides**. Compare the text with the photo, especially names, numbers and email addresses. Correct any mistakes and tap **Save card**.

### Try it with a sample

Open this page on another screen and point your phone at the fictional card below. If you’re reading on your phone, [open the sample image](https://raw.githubusercontent.com/Aathi123-123/SmartCARD/main/docs/sample-card.png), save it, and choose it from the gallery in SmartCard.

<p align="center">
  <a href="docs/sample-card.png"><img src="docs/sample-card.png" width="560" alt="Sample card showing Mohammed Ali, محمد علي, Sales Manager at Al Noor Trading LLC, ali@example.com and +1 202 555 0142"></a>
</p>

Look for **Mohammed Ali** and **محمد علي** in the recognized text. The contact should show `ali@example.com` and the digits `12025550142`. If a line is missing, try again with less glare and a wider border around the card.

## Privacy and control

- **On-device recognition.** SmartCard reads card images on your phone. The app has no direct Internet permission. Optional place lookup and external apps can use network services.
- **Optional app lock.** In **Settings → App lock**, set a PIN and enable biometrics on supported devices. The lock controls access. Photos and the database use Android’s private app storage without an extra layer of app-level encryption.
- **You choose what to share.** Review exports before sending them. Deleting a card in SmartCard leaves the original gallery photo and any copies you shared with others.

[Privacy policy](app/src/main/assets/privacy.txt) · [Report a security concern](SECURITY.md) · [Report a bug](https://github.com/Aathi123-123/SmartCARD/issues)

## For developers

[![Android checks](https://github.com/Aathi123-123/SmartCARD/actions/workflows/android.yml/badge.svg)](https://github.com/Aathi123-123/SmartCARD/actions/workflows/android.yml)

SmartCard AI uses **Kotlin**, **Jetpack Compose**, **CameraX** and **Room**. Google ML Kit and Tesseract provide on-device optical character recognition (OCR).

**How SmartCard finds the company**

The [on-device model](app/src/main/java/com/smartcard/ai/ocr/CompanyModel.kt) weighs text size, alignment with job titles, business terms and matches with the email or website domain. The company can appear in the header, beside the contact or in the footer. On bilingual Arabic and English cards, the reader separates parallel translations and uses the second language to fill gaps. When two readings disagree, you may see a second company suggestion during review.

The [training script](tools/TrainCompanyModel.kt) uses fictional cards. Its validation score measures how often the model ranks the correct company first when given candidate lines and layout features. Camera focus, lighting and OCR errors can still affect a scan. Check the suggested fields before saving.
<details>
<summary><strong>Build, test and package the app</strong></summary>

Use JDK 17, Android SDK Platform 35 and Android SDK Build Tools 35.0.0. Open the repository root in Android Studio or set `ANDROID_HOME` to your SDK directory. The wrapper downloads Gradle 8.9.

**Windows · PowerShell**

```powershell
.\gradlew.bat testReleaseUnitTest lintRelease assembleDebug
```

**macOS or Linux**

```sh
./gradlew testReleaseUnitTest lintRelease assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Run instrumentation tests in [app/src/androidTest](app/src/androidTest) on a test device or emulator. The saved-photo and live-location checks require explicit instrumentation arguments. For manual tests, download and open the [English](SmartCard-camera-test.html) or [bilingual](SmartCard-bilingual.html) HTML sample locally.

Run `./gradlew assembleRelease bundleRelease` for optimized unsigned artifacts. The [GitHub Actions workflow](.github/workflows/android.yml) checks builds on pushes to main and pull requests. Signing and publication are separate steps. Keep the production key and each release’s R8 mapping in secure storage outside the repository.

</details>

<details>
<summary><strong>Third-party components and licensing</strong></summary>

The [OCR notices](app/src/main/assets/tessdata/NOTICE.txt) identify the bundled Tesseract library and language models. Their license files are kept alongside the models. See [binary checksums](tools/ocr-inputs.sha256) for the supplied files. The third-party licenses do not grant a license to the rest of the project.

</details>
