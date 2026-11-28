import SwiftUI
import UIKit
import Shared

struct ContentView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {
    }
}

enum UIWindowHelper {
    static func dismissKeyboard() {
        let resign = {
            if let windowScene = activeWindowScene() {
                windowScene.windows.forEach { $0.endEditing(true) }
            }
            UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
        }
        if Thread.isMainThread {
            resign()
        }
        DispatchQueue.main.async(execute: resign)
    }

    private static func activeWindowScene() -> UIWindowScene? {
        return UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .first(where: { $0.activationState == .foregroundActive })
            ?? UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first
    }

    static func topViewController(preferBaseWindow: Bool = false) -> UIViewController? {
        guard let windowScene = activeWindowScene() else { return nil }
        let visibleWindows = windowScene.windows
            .filter { !$0.isHidden && $0.alpha > 0 && $0.rootViewController != nil }

        let orderedWindows = visibleWindows.sorted { lhs, rhs in
            if preferBaseWindow {
                if lhs.windowLevel != rhs.windowLevel {
                    return lhs.windowLevel.rawValue < rhs.windowLevel.rawValue
                }
                return lhs.isKeyWindow && !rhs.isKeyWindow
            }
            if lhs.isKeyWindow != rhs.isKeyWindow {
                return lhs.isKeyWindow && !rhs.isKeyWindow
            }
            return lhs.windowLevel.rawValue > rhs.windowLevel.rawValue
        }

        for window in orderedWindows {
            guard let root = window.rootViewController, !root.isBeingDismissed else { continue }
            var current = root
            while let presented = current.presentedViewController, !presented.isBeingDismissed {
                current = presented
            }
            if current.viewIfLoaded?.window != nil {
                return current
            }
        }
        return windowScene.windows.first(where: { $0.rootViewController != nil })?.rootViewController
    }

    static func presentOnTop(
        _ controller: UIViewController,
        animated: Bool = true,
        delay: TimeInterval = 0.0,
        preferBaseWindow: Bool = false,
        retries: Int = 12,
        configurePopover: ((UIViewController, UIViewController) -> Void)? = nil,
        onFailure: (() -> Void)? = nil
    ) {
        dismissKeyboard()
        let attempt = {
            guard let presenter = topViewController(preferBaseWindow: preferBaseWindow) else {
                if retries > 0 {
                    presentOnTop(
                        controller,
                        animated: animated,
                        delay: 0.12,
                        preferBaseWindow: preferBaseWindow,
                        retries: retries - 1,
                        configurePopover: configurePopover,
                        onFailure: onFailure
                    )
                } else {
                    onFailure?()
                }
                return
            }

            let isTransitioning = presenter.isBeingDismissed
                || presenter.isBeingPresented
                || presenter.presentedViewController != nil
                || presenter.viewIfLoaded?.window == nil

            if isTransitioning {
                if retries > 0 {
                    presentOnTop(
                        controller,
                        animated: animated,
                        delay: 0.12,
                        preferBaseWindow: preferBaseWindow,
                        retries: retries - 1,
                        configurePopover: configurePopover,
                        onFailure: onFailure
                    )
                } else {
                    onFailure?()
                }
                return
            }

            configurePopover?(controller, presenter)
            presenter.present(controller, animated: animated)
        }

        if delay > 0 {
            DispatchQueue.main.asyncAfter(deadline: .now() + delay, execute: attempt)
        } else {
            DispatchQueue.main.async(execute: attempt)
        }
    }
}
