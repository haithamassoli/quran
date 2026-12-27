import OSLog
import Shared
import WidgetKit

/// The app's side of the looks of the widgets: keeps the reader's choices, and writes what the widgets need of them,
/// with the colours of every theme, to the App Group.
@MainActor
final class WidgetLookStore: @preconcurrency WidgetLookHost {
    static let shared = WidgetLookStore()
    private let key = "widgets.looks"

    let colors = true
    /// iOS has no colours of the wallpaper to offer.
    let wallpaper = false
    /// The system draws the ground of a tinted or clear Home Screen itself.
    let transparency = false

    /// Call before Koin starts, which makes the looks follow «السمة». The digits come first: a widget without digits of
    /// its own has those, in the snapshot too.
    func start() {
        ReminderDigits.shared.attach(useWestern: TasbihStore.westernDigits) { western in
            TasbihStore.westernDigits = western.boolValue
            Self.shared.publish()
            LocalReminders.shared.refresh()
        }
        WidgetLooks.shared.attach(host: self, stored: UserDefaults.standard.string(forKey: key) ?? "")
        // An update may bring other colours, or widgets that have no file yet. Hardly any other start does, and the
        // colours of every theme take a while to write out: they are compared after the first page, in the background.
        // Only the main thread writes the file, so this never puts older looks over those the reader chooses meanwhile.
        Task {
            try? await MainViewControllerKt.firstScreenDrawn()
            let old = await Task.detached(priority: .utility) { !SavedLooks.has(WidgetLooks.shared.snapshot()) }.value
            if old { publish() }
        }
    }

    /// `publish` finds out by itself whether anything the widgets show changed.
    func save(json: String, changed _: Set<HomeWidget>) {
        UserDefaults.standard.set(json, forKey: key)
        publish()
    }

    /// Writes the looks again and redraws the widgets, if anything they show changed.
    func publish() {
        do {
            if try SavedLooks.save(WidgetLooks.shared.snapshot()) {
                WidgetCenter.shared.reloadAllTimelines()
            }
        } catch {
            log.error("Could not store the looks of the widgets: \(error)")
        }
    }
}

private let log = Logger(subsystem: "aywabayan", category: "WidgetLooks")
