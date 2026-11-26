import Foundation
import UserNotifications
import Shared

final class SwiftReminderBridge: NSObject, IosReminderDelegate {
    private let notificationId = "daily_spending_reminder"

    func scheduleDailyReminder(hour: Int32, minute: Int32) {
        let center = UNUserNotificationCenter.current()
        center.requestAuthorization(options: [.alert, .sound, .badge]) { [weak self] granted, _ in
            guard let self = self, granted else { return }

            center.removePendingNotificationRequests(withIdentifiers: [self.notificationId])

            let content = UNMutableNotificationContent()
            content.title = "Nhắc nhở chi tiêu hôm nay 💰"
            content.body = "Bạn đã ghi lại các khoản thu chi hôm nay chưa? Dành 1 phút để cập nhật sổ chi tiêu nhé!"
            content.sound = .default

            var dateComponents = DateComponents()
            dateComponents.hour = Int(hour)
            dateComponents.minute = Int(minute)

            let trigger = UNCalendarNotificationTrigger(dateMatching: dateComponents, repeats: true)
            let request = UNNotificationRequest(
                identifier: self.notificationId,
                content: content,
                trigger: trigger
            )
            center.add(request, withCompletionHandler: nil)
        }
    }

    func cancelDailyReminder() {
        UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: [notificationId])
    }
}
