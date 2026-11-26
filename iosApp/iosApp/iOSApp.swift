import SwiftUI
import FirebaseCore
import GoogleSignIn
import Shared

@main
struct iOSApp: App {
    init() {
        let isFirebaseConfigured = Self.configureFirebaseIfAvailable()
        let authDelegate: IosAuthDelegate = isFirebaseConfigured
            ? SwiftAuthBridge()
            : UnconfiguredAuthBridge()
        let firestoreDelegate: IosFirestoreDelegate = isFirebaseConfigured
            ? SwiftFirestoreBridge()
            : UnconfiguredFirestoreBridge()

        IosPlatformRegistry.shared.register(
            authDelegate: authDelegate,
            firestoreDelegate: firestoreDelegate,
            biometricDelegate: SwiftBiometricBridge(),
            reminderDelegate: SwiftReminderBridge(),
            mediaPickerDelegate: SwiftMediaPickerBridge(),
            reportExportDelegate: SwiftReportExportBridge()
        )
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                .ignoresSafeArea(.keyboard)
                .onOpenURL { url in
                    GIDSignIn.sharedInstance.handle(url)
                }
        }
    }

    private static func configureFirebaseIfAvailable() -> Bool {
        guard let path = Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist"),
              let dict = NSDictionary(contentsOfFile: path),
              let appId = dict["GOOGLE_APP_ID"] as? String,
              !appId.isEmpty,
              !appId.contains("REPLACE_WITH") else {
            return false
        }

        if FirebaseApp.app() == nil {
            FirebaseApp.configure()
        }

        if let clientId = FirebaseApp.app()?.options.clientID, !clientId.isEmpty {
            GIDSignIn.sharedInstance.configuration = GIDConfiguration(clientID: clientId)
        }
        return true
    }
}
