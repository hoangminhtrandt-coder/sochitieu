import Foundation
import LocalAuthentication
import Shared

final class SwiftBiometricBridge: NSObject, IosBiometricDelegate {
    func canAuthenticateWithBiometrics() -> Bool {
        let context = LAContext()
        var error: NSError?
        return context.canEvaluatePolicy(.deviceOwnerAuthenticationWithBiometrics, error: &error)
    }

    func promptBiometric(
        title: String,
        subtitle: String,
        negativeButtonText: String,
        onSuccess: @escaping () -> Void,
        onError: @escaping (String) -> Void
    ) {
        let context = LAContext()
        context.localizedFallbackTitle = negativeButtonText
        var authError: NSError?

        if context.canEvaluatePolicy(.deviceOwnerAuthenticationWithBiometrics, error: &authError) {
            DispatchQueue.main.async {
                UIWindowHelper.dismissKeyboard()
            }
            context.evaluatePolicy(.deviceOwnerAuthenticationWithBiometrics, localizedReason: subtitle) { success, error in
                DispatchQueue.main.async {
                    if success {
                        onSuccess()
                    } else {
                        onError(error?.localizedDescription ?? "Xác thực không khớp, vui lòng thử lại.")
                    }
                }
            }
        } else {
            DispatchQueue.main.async {
                onError(authError?.localizedDescription ?? "Sinh trắc học chưa khả dụng.")
            }
        }
    }
}
