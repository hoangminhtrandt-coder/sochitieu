<div align="center">
<img width="1200" height="475" alt="GHBanner" src="https://ai.google.dev/static/site-assets/images/share-ais-513315318.png" />
</div>

# Run and deploy your AI Studio app

This contains everything you need to run your app locally.

View your app in AI Studio: https://ai.studio/apps/08628b11-e5f0-4bf9-9369-03f24f927f62

## Cross-Platform Architecture (Android & iOS)

Ứng dụng **Sổ Chi Tiêu** sử dụng **Kotlin Multiplatform + Compose Multiplatform (KMP + CMP)** để chạy trên cả **Android** và **iOS** từ cùng một codebase Kotlin:

- `:shared`: UI Compose dùng chung (`SoChiTieuApp`), `FinanceViewModel`, Room KMP (`BundledSQLiteDriver`), Security/PIN, Reminder preferences, Report formatter, Cloud Sync manager & repository.
- `:app`: Android host app (`com.aistudio.sochitieu.wqvz`) + Firebase Android SDK + Google Credential Manager + BiometricPrompt + PDF/CSV export + AlarmManager nhắc nhở.
- `iosApp/`: Native Xcode project (SwiftUI host + Swift bridges cho Firebase Auth, Google Sign-In, Firestore named database, Face ID / Touch ID, UNUserNotificationCenter, Camera/Photo Library, PDF/CSV `UIActivityViewController`).

Xem hướng dẫn build iOS chi tiết tại [`iosApp/IOS_SETUP.md`](iosApp/IOS_SETUP.md).

## Run Locally (Android)

**Prerequisites:**  [Android Studio](https://developer.android.com/studio)

1. Open Android Studio
2. Select **Open** and choose the directory containing this project
3. Allow Android Studio to fix any incompatibilities as it imports the project.
4. Create a file named `.env` in the project directory and set `GEMINI_API_KEY` in that file to your Gemini API key (see `.env.example` for an example)
5. Run `:app:assembleDebug` or launch the `app` configuration on an emulator or physical device
6. Build & test command line:
   - `./gradlew :shared:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug`

## Run / Build on iOS (macOS / GitHub Actions)

1. Thêm file `GoogleService-Info.plist` từ Firebase Console (`gen-lang-client-0487514197`, Bundle ID `com.aistudio.sochitieu.wqvz`) vào `iosApp/iosApp/GoogleService-Info.plist` (tùy chọn cho chế độ online sync; không có vẫn build & chạy offline).
2. Mở `iosApp/iosApp.xcodeproj` trên macOS Xcode hoặc push để chạy workflow [`.github/workflows/ci.yml`](.github/workflows/ci.yml).

