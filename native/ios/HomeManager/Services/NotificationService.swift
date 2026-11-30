import Foundation
import Observation
import UserNotifications

/// Reminders as local notifications on this device (no server needed): what `ReminderPlanner`
/// plans is scheduled at 9:00 local time, overdue items as one repeating weekly request each.
/// Rescheduled whenever the data changes or the app comes back to the front, so handled items
/// (paid salaries, renewed papers) stop reminding. Admins only. At most 60 requests, nearest first
/// (iOS keeps 64 per app).
@Observable
@MainActor
final class NotificationService: NSObject {
    enum Permission: Equatable {
        case unknown, allowed, denied
    }

    /// Prefix of every request this app schedules, so rescheduling never touches anything else.
    static let idPrefix = "hm-reminder-"
    static let hour = 9

    private(set) var permission: Permission = .unknown
    /// Set when a reminder is tapped; the tab shell opens it and clears it.
    var openedLink: URL?

    /// What was last scheduled; nil until the first schedule (so stale requests are replaced).
    @ObservationIgnored private var lastPlan: [PlannedReminder]?
    @ObservationIgnored private var pending: Task<Void, Never>?
    /// True once `clear()` has run with nothing scheduled since, so repeated calls cost nothing.
    @ObservationIgnored private var cleared = false

    override init() {
        super.init()
        UNUserNotificationCenter.current().delegate = self
    }

    /// Asks once (when the person turns reminders on). Returns whether notifications are allowed.
    func requestPermission() async -> Bool {
        let center = UNUserNotificationCenter.current()
        let granted = (try? await center.requestAuthorization(options: [.alert, .sound, .badge])) ?? false
        permission = granted ? .allowed : .denied
        return granted
    }

    func refreshPermission() async {
        let settings = await UNUserNotificationCenter.current().notificationSettings()
        switch settings.authorizationStatus {
        case .authorized, .provisional, .ephemeral: permission = .allowed
        case .denied: permission = .denied
        default: permission = .unknown
        }
    }

    /// Replaces this app's pending reminders with `plan` (skipped when nothing changed).
    /// Debounced a little so a burst of edits schedules once.
    func schedule(_ plan: [PlannedReminder], now: Date = .now) {
        guard plan != lastPlan else { return }
        cleared = false
        pending?.cancel()
        pending = Task { [weak self] in
            try? await Task.sleep(for: .milliseconds(600))
            guard !Task.isCancelled, let self else { return }
            await self.apply(plan, now: now)
        }
    }

    /// Removes every reminder this app scheduled (reminders turned off, sign-out, staff login).
    func clear() {
        pending?.cancel()
        guard !cleared else { return }
        cleared = true
        lastPlan = nil
        Task {
            let center = UNUserNotificationCenter.current()
            let ids = await center.pendingNotificationRequests().map(\.identifier).filter { $0.hasPrefix(Self.idPrefix) }
            center.removePendingNotificationRequests(withIdentifiers: ids)
        }
    }

    private func apply(_ plan: [PlannedReminder], now: Date) async {
        let center = UNUserNotificationCenter.current()
        await refreshPermission()
        guard permission == .allowed else { return }
        let existing = await center.pendingNotificationRequests().map(\.identifier).filter { $0.hasPrefix(Self.idPrefix) }
        center.removePendingNotificationRequests(withIdentifiers: existing)
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = .current
        for reminder in plan {
            let day = Dates.parse(reminder.day)
            let dated = DateComponents(calendar: calendar, timeZone: .current, year: day.year, month: day.month, day: day.day,
                                       hour: Self.hour, minute: 0)
            guard let fire = calendar.date(from: dated) else { continue }
            let trigger: UNCalendarNotificationTrigger
            if reminder.weekly {
                // Overdue: every week on this weekday at 9:00. `day` is the next one (today or within
                // 6 days), so the first match is that day, or next week if today's 9:00 has passed.
                let weekly = DateComponents(hour: Self.hour, minute: 0, weekday: calendar.component(.weekday, from: fire))
                trigger = UNCalendarNotificationTrigger(dateMatching: weekly, repeats: true)
            } else {
                guard fire > now else { continue }
                let once = DateComponents(year: day.year, month: day.month, day: day.day, hour: Self.hour, minute: 0)
                trigger = UNCalendarNotificationTrigger(dateMatching: once, repeats: false)
            }
            let content = UNMutableNotificationContent()
            content.title = reminder.title
            content.body = reminder.body
            content.sound = .default
            content.threadIdentifier = "reminders"
            if let link = reminder.link { content.userInfo = ["link": link] }
            let request = UNNotificationRequest(identifier: Self.idPrefix + reminder.id, content: content, trigger: trigger)
            do {
                try await center.add(request)
            } catch {
                AppLog.storage.error("couldn't schedule a reminder: \(error.localizedDescription, privacy: .public)")
            }
        }
        lastPlan = plan
    }
}

extension NotificationService: UNUserNotificationCenterDelegate {
    /// Shows reminders as banners while the app is open too.
    nonisolated func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification,
                                            withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void) {
        completionHandler([.banner, .list, .sound])
    }

    /// A tapped reminder opens what it's about (an asset), or Home.
    nonisolated func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse,
                                            withCompletionHandler completionHandler: @escaping () -> Void) {
        let link = response.notification.request.content.userInfo["link"] as? String
        Task { @MainActor in
            self.openedLink = link.flatMap { URL(string: $0) } ?? URL(string: "homemanager://home")
        }
        completionHandler()
    }
}
