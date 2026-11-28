import Foundation
import FirebaseAuth
import GoogleSignIn
import Shared

final class SwiftAuthBridge: NSObject, IosAuthDelegate {
    private func toAuthUser(_ user: User?) -> AuthUser? {
        guard let user = user else { return nil }
        let fallbackName = user.email?.components(separatedBy: "@").first ?? "Tài khoản Google"
        let displayName = (user.displayName?.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty == false)
            ? user.displayName!
            : fallbackName
        return IosEntityFactory.shared.createAuthUser(
            uid: user.uid,
            displayName: displayName,
            email: user.email ?? "",
            photoUrl: user.photoURL?.absoluteString
        )
    }

    func getCurrentUser() -> AuthUser? {
        return toAuthUser(Auth.auth().currentUser)
    }

    func observeAuthState(onChange: @escaping (AuthUser?) -> Void) -> () -> Void {
        let handle = Auth.auth().addStateDidChangeListener { [weak self] _, user in
            let mapped = self?.toAuthUser(user)
            if Thread.isMainThread {
                onChange(mapped)
            } else {
                DispatchQueue.main.async {
                    onChange(mapped)
                }
            }
        }
        return {
            Auth.auth().removeStateDidChangeListener(handle)
        }
    }

    func attemptAutoSignIn(onComplete: @escaping (AuthUser?) -> Void) {
        if let existing = toAuthUser(Auth.auth().currentUser) {
            onComplete(existing)
            return
        }
        GIDSignIn.sharedInstance.restorePreviousSignIn { [weak self] gidUser, error in
            guard error == nil,
                  let gidUser = gidUser,
                  let idToken = gidUser.idToken?.tokenString else {
                DispatchQueue.main.async { onComplete(nil) }
                return
            }
            let credential = GoogleAuthProvider.credential(
                withIDToken: idToken,
                accessToken: gidUser.accessToken.tokenString
            )
            Auth.auth().signIn(with: credential) { result, _ in
                DispatchQueue.main.async {
                    onComplete(self?.toAuthUser(result?.user ?? Auth.auth().currentUser))
                }
            }
        }
    }

    func signInWithGoogle(
        onSuccess: @escaping (AuthUser) -> Void,
        onCancelled: @escaping () -> Void,
        onError: @escaping (String) -> Void
    ) {
        DispatchQueue.main.async { [weak self] in
            guard let presenter = UIWindowHelper.topViewController() else {
                onError("Không thể mở cửa sổ đăng nhập Google trên iOS.")
                return
            }

            GIDSignIn.sharedInstance.signIn(withPresenting: presenter) { result, error in
                if let nsError = error as NSError? {
                    if nsError.code == GIDSignInError.canceled.rawValue {
                        DispatchQueue.main.async { onCancelled() }
                    } else {
                        DispatchQueue.main.async {
                            onError(nsError.localizedDescription)
                        }
                    }
                    return
                }

                guard let gidUser = result?.user,
                      let idToken = gidUser.idToken?.tokenString else {
                    DispatchQueue.main.async {
                        onError("Không lấy được mã xác thực Google ID Token.")
                    }
                    return
                }

                let credential = GoogleAuthProvider.credential(
                    withIDToken: idToken,
                    accessToken: gidUser.accessToken.tokenString
                )
                Auth.auth().signIn(with: credential) { authResult, authError in
                    DispatchQueue.main.async {
                        if let authError = authError {
                            onError(authError.localizedDescription)
                            return
                        }
                        if let authUser = self?.toAuthUser(authResult?.user ?? Auth.auth().currentUser) {
                            onSuccess(authUser)
                        } else {
                            onError("Đăng nhập Google thất bại. Vui lòng thử lại.")
                        }
                    }
                }
            }
        }
    }

    func signOut(onComplete: @escaping () -> Void) {
        GIDSignIn.sharedInstance.signOut()
        try? Auth.auth().signOut()
        DispatchQueue.main.async {
            onComplete()
        }
    }
}

final class UnconfiguredAuthBridge: NSObject, IosAuthDelegate {
    func getCurrentUser() -> AuthUser? { nil }

    func observeAuthState(onChange: @escaping (AuthUser?) -> Void) -> () -> Void {
        onChange(nil)
        return {}
    }

    func attemptAutoSignIn(onComplete: @escaping (AuthUser?) -> Void) {
        onComplete(nil)
    }

    func signInWithGoogle(
        onSuccess: @escaping (AuthUser) -> Void,
        onCancelled: @escaping () -> Void,
        onError: @escaping (String) -> Void
    ) {
        onError("Chưa thêm GoogleService-Info.plist từ Firebase Console cho iOS (Bundle ID: com.aistudio.sochitieu.wqvz).")
    }

    func signOut(onComplete: @escaping () -> Void) {
        onComplete()
    }
}
