# MAYA AI — Build, Firebase Setup & Signed APK Guide

## 1. Active Firebase Setup
MAYA AI is connected to Firebase project `gen-lang-client-0358879403` with:
- **Firebase AI Logic** (free-tier Gemini chat):
  - Primary model: `gemini-4-hydrogen` (`ThinkingLevel.LOW`)
  - Automatic failover: `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`)
  - No `GEMINI_API_KEY` is embedded in the APK or `.env`.
- **Firebase App Check**:
  - Debug builds read `FIREBASE_APPCHECK_DEBUG_TOKEN` from launch Intent extras and persist it synchronously with `.commit()`.
  - Release builds read `@string/recaptcha_site_key` from `app/src/main/res/values/firebase_applet_config.xml`.
- **Cloud Firestore & Google Sign-In**:
  - Named database: `ai-studio-android-mayaai-f2c41566-acb0-40dc-b3da-869b2761e76a`
  - Auth provider: Google Sign-In via Jetpack `CredentialManager` (`GetSignInWithGoogleOption`).
  - Zero-trust rules in `firestore.rules` restrict every user to their own `/users/{userId}` document and subcollections (`sessions`, `messages`, `studioPrompts`).
- **Image Generation (Paused — No Paid Billing Enabled)**:
  - Live AI image generation (`gemini-nano-banana-2.1`) requires upgrading the Firebase project to the **Blaze (pay-as-you-go)** billing plan.
  - Paid billing has **not** been enabled without explicit confirmation.

## 2. Permissions Used
- `android.permission.INTERNET` (install-time): Required for Firebase AI Logic, Cloud Firestore, and Google Sign-In.
- `android.permission.RECORD_AUDIO` (runtime): Requested only when tapping the microphone button for Hindi/English voice input.

## 3. Release Build Requirements
Before distributing a signed release APK/AAB:
1. Register your **release keystore SHA-1 and SHA-256 fingerprints** in the Firebase Console under **Project Settings > Your apps (`com.aistudio.mayaai.vrkxzp`)** so Google Sign-In works in release builds.
2. Verify your **reCAPTCHA Enterprise Android site key** in Google Cloud Console (`Security > reCAPTCHA Enterprise`) matches `recaptcha_site_key` in `app/src/main/res/values/firebase_applet_config.xml` for `com.aistudio.mayaai.vrkxzp`.
3. Keep `app/google-services.json` present and do **not** modify `signingConfigs` in `app/build.gradle.kts`.

## 4. Build Commands
Generate a debug APK (signed with `debug.keystore`):
```bash
./gradlew :app:assembleDebug
```

Generate a signed release APK or App Bundle (AAB) with your upload keystore environment variables:
```bash
KEYSTORE_PATH=/path/to/my-upload-key.jks \
STORE_PASSWORD=your_store_password \
KEY_PASSWORD=your_key_password \
./gradlew :app:assembleRelease
```

For Google Play Console upload (AAB):
```bash
KEYSTORE_PATH=/path/to/my-upload-key.jks \
STORE_PASSWORD=your_store_password \
KEY_PASSWORD=your_key_password \
./gradlew :app:bundleRelease
```

## 5. Firestore Rules Testing
Run the local JavaScript security rules suite against the single-database emulator (port `8085`):
```bash
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```
