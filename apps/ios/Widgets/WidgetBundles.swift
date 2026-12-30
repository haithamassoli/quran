import SwiftUI
import WidgetKit

/// A bundle cannot hold a widget twice, once for each kind of configuration, so the system decides which bundle runs:
/// from iOS 17 the widgets can be edited, and those with a button exist at all.
@main
enum WidgetsEntryPoint {
    @MainActor
    static func main() {
        if #available(iOSApplicationExtension 17.0, *) {
            EditableWidgets.main()
        } else {
            FixedWidgets.main()
        }
    }
}

private struct FixedWidgets: WidgetBundle {
    var body: some Widget {
        FixedWidget<PrayerFace>()
        FixedWidget<NextPrayerFace>()
        FixedWidget<BookmarksFace>()
        FixedWidget<WirdFace>()
        FixedWidget<AyahFace>()
        FixedWidget<DhikrFace>()
        FixedWidget<DuaFace>()
    }
}

/// The order is that of the system's gallery.
@available(iOSApplicationExtension 17.0, *)
private struct EditableWidgets: WidgetBundle {
    var body: some Widget {
        EditableWidget<PrayerFace, EditColorsAndDigits>()
        EditableWidget<NextPrayerFace, EditDigits>()
        EditableWidget<BookmarksFace, EditColors>()
        EditableWidget<WirdFace, EditColorsAndDigits>()
        EditableWidget<AyahFace, EditColors>()
        EditableWidget<DhikrFace, EditColors>()
        EditableWidget<DuaFace, EditColors>()
        EditableWidget<TasbihFace, EditColorsAndDigits>()
        EditableWidget<DailyWirdFace, EditColorsAndDigits>()
        EditableWidget<OneWirdFace, EditWird>()
        WorshipActivityWidget()
        EditableWidget<RecitationFace, EditDigits>()
    }
}
