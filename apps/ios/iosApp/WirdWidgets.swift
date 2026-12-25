import OSLog
import Shared
import WidgetKit

/// The app's side of the widget «وردي»: writes the days the shared `WirdCenter` reports to the App Group, and reads
/// back what the widget's + counted there (`WirdTaps`), which only the extension writes.
@MainActor
final class WirdWidgets: @preconcurrency WirdWidgetHost {
    static let shared = WirdWidgets()

    /// Every change of the record reports the forty days again: only a change is worth a reload.
    func showDays(days: [WirdCardDay]) {
        let saved = days.map {
            SavedWirdDay(
                day: Int($0.day), state: $0.state, value: Int($0.value), target: Int($0.target), detail: $0.detail,
                done: $0.done, tap: $0.tap, step: Int($0.step), tapped: Int($0.tapped), alone: $0.alone
            )
        }
        guard WirdStore.load() != saved else { return }
        do {
            try WirdStore.save(saved)
            WidgetCenter.shared.reloadTimelines(ofKind: WirdStore.kind)
        } catch {
            log.error("Could not store the days of the wird's widget: \(error)")
        }
    }

    func tapped() -> [WirdTapped] {
        WirdTaps.recent(today: LocalDay.number(of: .now)).map {
            WirdTapped(
                day: Int32($0.day),
                pages: Int32(clamping: $0.counts["pages"] ?? 0),
                minutes: Int32(clamping: $0.counts["minutes"] ?? 0),
                tafsir: Int32(clamping: $0.counts["tafsir"] ?? 0)
            )
        }
    }
}

private let log = Logger(subsystem: "aywabayan", category: "WirdWidgets")
