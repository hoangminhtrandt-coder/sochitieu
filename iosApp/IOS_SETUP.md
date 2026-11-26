# Hướng dẫn build & cấu hình iOS cho Sổ Chi Tiêu

Dự án đã được chuyển sang **Kotlin Multiplatform + Compose Multiplatform (KMP + CMP)**:
- Module `:shared` chứa toàn bộ UI Compose, `FinanceViewModel`, Room Database, và logic đồng bộ Firestore/Auth/Security dùng chung cho cả Android và iOS.
- Thư mục `iosApp/` là native Xcode project (SwiftUI host + các Swift bridge cho Firebase Auth, Google Sign-In, Firestore named database, Face ID / Touch ID, thông báo nhắc nhở, máy ảnh/thư viện ảnh và xuất báo cáo PDF/CSV).

## 1. Cấu hình Firebase & Google Sign-In cho iOS

App vẫn sử dụng chung project Firebase `gen-lang-client-0487514197` và named Firestore database `ai-studio-android-schitiu-08628b11-e5f0-4bf9-9369-03f24f927f62` như Android.

1. Mở [Firebase Console](https://console.firebase.google.com/) -> chọn project **`gen-lang-client-0487514197`**.
2. Chọn **Add app -> iOS**:
   - **Apple bundle ID**: `com.aistudio.sochitieu.wqvz`
   - **App nickname**: `Sổ Chi Tiêu iOS`
3. Tải file **`GoogleService-Info.plist`** về và đặt tại:
   ```
   iosApp/iosApp/GoogleService-Info.plist
   ```
   > Lưu ý: Trong lúc build trên Xcode, script phase `Bundle GoogleService-Info.plist if present` sẽ tự động copy file này vào app bundle và tự động gán `REVERSED_CLIENT_ID` vào `CFBundleURLSchemes` cho Google Sign-In. Nếu chưa có file `GoogleService-Info.plist`, app vẫn build & chạy offline bình thường nhưng tính năng đăng nhập Google trên iOS sẽ báo cần bổ sung file này.

## 2. Build trên máy Mac (Xcode)

Yêu cầu: macOS với Xcode 15/16+ và JDK 17/21.

1. Mở Xcode:
   ```bash
   open iosApp/iosApp.xcodeproj
   ```
2. Đợi Xcode tự động tải Swift Package dependencies (`firebase-ios-sdk` và `GoogleSignIn-iOS`).
3. Chọn scheme **`iosApp`** và một iOS Simulator (hoặc thiết bị iPhone thật sau khi chọn **Team** trong mục **Signing & Capabilities**).
4. Nhấn **Cmd + R** để build và chạy.

Hoặc build qua CLI trên macOS:
```bash
./gradlew :shared:iosSimulatorArm64Test
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -destination "generic/platform=iOS Simulator" -configuration Debug CODE_SIGNING_ALLOWED=NO build
```

## 3. Build `.ipa` và cài lên iPhone thật từ laptop Windows (không cần Mac)

Apple bắt buộc bước **biên dịch** Xcode/iOS phải chạy trên macOS, nhưng bạn có thể để **GitHub Actions (`macos-15` miễn phí)** build sẵn file `.ipa`, sau đó dùng **Sideloadly** trên Windows cài thẳng vào iPhone qua cáp USB:

1. **Đưa code lên GitHub** (tạo repo Private hoặc Public trên GitHub và push thư mục dự án lên).
2. *(Tùy chọn - để bật Google Sign-In & Sync Firestore trên iPhone)*:
   - Tải `GoogleService-Info.plist` từ Firebase Console (`gen-lang-client-0487514197`, Bundle ID `com.aistudio.sochitieu.wqvz`).
   - Trên Windows PowerShell, mã hóa Base64:
     ```powershell
     [Convert]::ToBase64String([IO.File]::ReadAllBytes("GoogleService-Info.plist")) | Set-Clipboard
     ```
   - Vào GitHub Repo -> **Settings -> Secrets and variables -> Actions -> New repository secret**:
     - Name: `GOOGLE_SERVICE_INFO_PLIST_BASE64`
     - Secret: dán chuỗi Base64 vừa copy.
3. Vào tab **Actions** trên GitHub -> chọn workflow **Cross-Platform CI (Android & iOS)** (hoặc bấm **Run workflow**).
4. Khi job `ios-build` xong, tải artifact **`ios-unsigned-ipa`** về máy Windows và giải nén ra file `SoChiTieu-unsigned.ipa`.
5. Trên Windows:
   - Cài **iTunes** (bản trực tiếp từ Apple, không dùng bản Microsoft Store) và **Sideloadly** ([sideloadly.io](https://sideloadly.io/)).
   - Cắm iPhone vào laptop bằng cáp USB, chọn **Tin cậy máy tính này (Trust)** trên iPhone.
   - Mở **Sideloadly**, chọn iPhone, nhập Apple ID miễn phí, kéo thả `SoChiTieu-unsigned.ipa` vào và bấm **Start**.
6. Trên iPhone: vào **Cài đặt -> Cài đặt chung -> Quản lý VPN & Thiết bị** -> chọn Apple ID của bạn -> bấm **Tin cậy (Trust)**; đồng thời bật **Chế độ nhà phát triển (Developer Mode)** nếu iOS 16+ yêu cầu (**Cài đặt -> Quyền riêng tư & Bảo mật -> Chế độ nhà phát triển**).

> Lưu ý với Apple ID miễn phí: chứng chỉ cài qua Sideloadly có hiệu lực **7 ngày** (cắm lại Sideloadly hoặc bật Wi-Fi auto-refresh của Sideloadly để gia hạn mà không mất dữ liệu). Nếu dùng Apple Developer Program (\$99/năm) có thể cài vĩnh viễn / TestFlight.
