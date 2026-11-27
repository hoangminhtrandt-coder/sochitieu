import Foundation
import PhotosUI
import UIKit
import Shared

final class SwiftMediaPickerBridge: NSObject, IosMediaPickerDelegate, UIImagePickerControllerDelegate, UINavigationControllerDelegate, PHPickerViewControllerDelegate {
    private var onImageSaved: ((String) -> Void)?
    private var onError: ((String) -> Void)?

    func launchCamera(onImageSaved: @escaping (String) -> Void, onError: @escaping (String) -> Void) {
        DispatchQueue.main.async {
            guard UIImagePickerController.isSourceTypeAvailable(.camera) else {
                onError("Thiết bị không hỗ trợ máy ảnh hoặc đang chạy trên Simulator.")
                return
            }
            guard let _ = UIWindowHelper.topViewController() else {
                onError("Không thể mở máy ảnh lúc này.")
                return
            }
            self.onImageSaved = onImageSaved
            self.onError = onError

            let picker = UIImagePickerController()
            picker.sourceType = .camera
            picker.delegate = self
            UIWindowHelper.presentOnTop(picker) {
                self.onError?("Không thể mở máy ảnh lúc này.")
                self.clearCallbacks()
            }
        }
    }

    func launchGallery(onImageSaved: @escaping (String) -> Void, onError: @escaping (String) -> Void) {
        DispatchQueue.main.async {
            guard let _ = UIWindowHelper.topViewController() else {
                onError("Không thể mở thư viện ảnh lúc này.")
                return
            }
            self.onImageSaved = onImageSaved
            self.onError = onError

            var config = PHPickerConfiguration()
            config.filter = .images
            config.selectionLimit = 1
            let picker = PHPickerViewController(configuration: config)
            picker.delegate = self
            UIWindowHelper.presentOnTop(picker) {
                self.onError?("Không thể mở thư viện ảnh lúc này.")
                self.clearCallbacks()
            }
        }
    }

    func imagePickerController(_ picker: UIImagePickerController, didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]) {
        picker.dismiss(animated: true)
        guard let image = info[.originalImage] as? UIImage else {
            onError?("Không đọc được ảnh đã chụp.")
            clearCallbacks()
            return
        }
        saveImage(image, prefix: "INV_CAM")
    }

    func imagePickerControllerDidCancel(_ picker: UIImagePickerController) {
        picker.dismiss(animated: true)
        clearCallbacks()
    }

    func picker(_ picker: PHPickerViewController, didFinishPicking results: [PHPickerResult]) {
        picker.dismiss(animated: true)
        guard let provider = results.first?.itemProvider,
              provider.canLoadObject(ofClass: UIImage.self) else {
            clearCallbacks()
            return
        }

        provider.loadObject(ofClass: UIImage.self) { [weak self] object, error in
            DispatchQueue.main.async {
                guard let self = self else { return }
                if let error = error {
                    self.onError?(error.localizedDescription)
                    self.clearCallbacks()
                    return
                }
                guard let image = object as? UIImage else {
                    self.onError?("Không đọc được ảnh đã chọn.")
                    self.clearCallbacks()
                    return
                }
                self.saveImage(image, prefix: "INV_PICK")
            }
        }
    }

    private func saveImage(_ image: UIImage, prefix: String) {
        let fm = FileManager.default
        guard let docsUrl = fm.urls(for: .documentDirectory, in: .userDomainMask).first else {
            onError?("Không truy cập được thư mục lưu trữ.")
            clearCallbacks()
            return
        }
        let invoicesDir = docsUrl.appendingPathComponent("invoices", isDirectory: true)
        try? fm.createDirectory(at: invoicesDir, withIntermediateDirectories: true)

        let formatter = DateFormatter()
        formatter.dateFormat = "yyyyMMdd_HHmmss"
        let fileName = "\(prefix)_\(formatter.string(from: Date())).jpg"
        let fileUrl = invoicesDir.appendingPathComponent(fileName)

        guard let jpegData = image.jpegData(compressionQuality: 0.88) else {
            onError?("Không thể nén ảnh hoá đơn.")
            clearCallbacks()
            return
        }

        do {
            try jpegData.write(to: fileUrl)
            onImageSaved?(fileUrl.path)
        } catch {
            onError?(error.localizedDescription)
        }
        clearCallbacks()
    }

    private func clearCallbacks() {
        onImageSaved = nil
        onError = nil
    }
}
