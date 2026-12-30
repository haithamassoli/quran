import Foundation

/// What the widget «وردي» shows, as the shared `WirdCenter` reports it (`WirdCardDay`), and the presses of its buttons.
///
/// The extension has no Kotlin and cannot reach the record. It counts its own presses in the App Group, and the app
/// takes them in (`WirdWidgetHost.tapped`) the next time it plans the reminders or comes to the front. Until then a day
/// shows what was saved with the presses the record does not have yet.
struct SavedWirdDay: Codable, Equatable, Sendable {
    /// Days since 1970-01-01, the device's own (`LocalDay`).
    let day: Int
    /// «none», «open», «rest», «paused», «done», «due», «part» or «missed».
    let state: String
    /// How many wirds are done of the `asked`.
    let done: Int
    let asked: Int
    /// How much of them all was read, from 0 to 1.
    let share: Double
    /// «أتممت وردك».
    let finished: String
    /// «يوم راحة», «وردك متوقف».
    let note: String
    /// Those of the day in the app's order, then those that wait for another; none for a day before the app wrote.
    let rows: [SavedWirdRow]
}

/// One wird of a day (`WirdCardRow`, which explains the fields).
struct SavedWirdRow: Codable, Equatable, Sendable {
    let id: String
    let name: String
    let state: String
    let value: Int
    let target: Int
    let first: Int
    let last: Int
    let whole: String
    let detail: String
    let finished: String
    let tap: String
    let step: Int
    let tapped: Int
    let tappedBack: Int
    let byHand: Int
    let seconds: Int
    let pageSeconds: Int
    let seen: Int
    let part: String
    let since: Int
    let left: Int
    let end: Int
}

extension SavedWirdDay {
    private enum Old: String, CodingKey { case value, target, detail, done, tap, step, tapped, alone }

    /// The file of the version before the rows knew one wird of the day, and stands until the app runs after an update.
    /// Its only row counts on under the same name, so a press before that is not lost.
    init(from decoder: Decoder) throws {
        let fields = try decoder.container(keyedBy: CodingKeys.self)
        day = try fields.decode(Int.self, forKey: .day)
        state = try fields.decode(String.self, forKey: .state)
        guard fields.contains(.rows) else {
            let old = try decoder.container(keyedBy: Old.self)
            let value = try old.decode(Int.self, forKey: .value)
            let target = try old.decode(Int.self, forKey: .target)
            let detail = try old.decode(String.self, forKey: .detail)
            let tap = try old.decode(String.self, forKey: .tap)
            let counted = target > 0 && !["none", "rest", "paused"].contains(state)
            finished = try old.decode(String.self, forKey: .done)
            done = counted && state == "done" ? 1 : 0
            asked = counted ? 1 : 0
            share = counted ? min(1, Double(value) / Double(target)) : (value > 0 ? 1 : 0)
            // On a day that asked for nothing, it said so there.
            note = detail
            rows = [SavedWirdRow(
                id: "", name: "وردي", state: state, value: value, target: target, first: 0, last: 0,
                whole: "\(value.digits(western: false)) \(detail)", detail: detail, finished: finished, tap: tap,
                step: try old.decode(Int.self, forKey: .step), tapped: try old.decode(Int.self, forKey: .tapped),
                tappedBack: 0, byHand: 0, seconds: 0, pageSeconds: 0, seen: 0,
                part: try old.decode(Bool.self, forKey: .alone) ? WirdActions.plans : "", since: 0, left: 0, end: 0
            )]
            return
        }
        done = try fields.decode(Int.self, forKey: .done)
        asked = try fields.decode(Int.self, forKey: .asked)
        share = try fields.decode(Double.self, forKey: .share)
        finished = try fields.decode(String.self, forKey: .finished)
        note = try fields.decode(String.self, forKey: .note)
        rows = try fields.decode([SavedWirdRow].self, forKey: .rows)
    }
}

// MARK: - What is shown

/// A wird as the widget draws it, with every press it has counted.
struct WirdRow: Equatable, Sendable, Identifiable {
    enum State: Equatable, Sendable {
        case done
        /// Asked for and not there yet.
        case due
        /// Without an amount: counted and never done.
        case open
        /// Of the day, but the reader paused it.
        case paused
        /// For another day, which `line` names.
        case waiting
    }

    let id: String
    let name: String
    let state: State
    let value: Int
    let target: Int
    /// Under the name: «١٥ دقيقة», «٥ من ١٥ دقيقة», «تم».
    let line: String
    /// The same beside a ring that says how much was read: «من ١٥ دقيقة».
    let rest: String
    /// The pages still to read.
    var pages: ClosedRange<Int>?
    let tap: String
    let step: Int
    /// How much a − can take back.
    let byHand: Int
    let part: String
    /// The one it is drawn on, which its buttons are for.
    var day = 0

    var isDone: Bool { state == .done }
    var isSurah: Bool { WirdTaps.isSurah(tap) }

    /// Whether it has a button. A version later than this one may count something this one cannot.
    var counts: Bool { step > 0 && WirdTaps.knows(tap) && state != .paused && state != .waiting }

    /// How far its ring is filled. A wird without an amount fills it once anything is read.
    var progress: Double {
        if isDone { return 1 }
        return target > 0 ? min(1, Double(value) / Double(target)) : (value > 0 ? 1 : 0)
    }

    var pageRange: String? {
        pages.map { $0.count == 1 ? "ص \($0.lowerBound)" : "ص \($0.lowerBound)–\($0.upperBound)" }
    }
}

/// A day as the widget draws it.
struct WirdShown: Equatable, Sendable {
    enum Mark: Equatable, Sendable {
        /// A check in a full ring.
        case done
        /// A ring filled this far.
        case part(Double)
        /// An empty ring: something is asked and nothing read yet.
        case due
        /// A dash: a day off, paused, or without a wird.
        case off
    }

    /// Those of the day: what is still to read, then what is done.
    let rows: [WirdRow]
    /// Those of another day, the soonest first.
    let waiting: [WirdRow]
    let done: Int
    let asked: Int
    let share: Double
    let mark: Mark
    /// «أتممت وردك».
    let finished: String
    /// In the place of the rows on a day off or during a pause.
    let note: String?

    var isDone: Bool { asked > 0 && done == asked }

    /// The wird to go on with: the first still to read, else an open one, which asks for nothing.
    var next: WirdRow? { rows.first { $0.state == .due } ?? (isDone ? nil : rows.first { $0.state == .open }) }

    /// The wird a copy of «ورد واحد» is for; nil once the reader gave it up.
    func row(_ id: String?) -> WirdRow? {
        id.flatMap { id in (rows + waiting).first { $0.id == id } }
    }
}

extension SavedWirdDay {
    /// The day with the presses `counts` of it, by name. `order` holds the rows where they were (`WirdOrder`), and
    /// `earlier` are the pages pressed on the days before it since the app wrote it, from which its khatma goes on.
    func shown(counts: [String: Int], order: [String]? = nil, earlier: Int = 0) -> WirdShown {
        let pages = rows.first { $0.tap == WirdTaps.pages }?.pending(counts) ?? 0
        let kept = rows.filter { !$0.isOver(earlier: earlier) }
        let all = kept.map { saved in
            var row = saved.shown(counts: counts, pages: pages, earlier: earlier)
            row.day = day
            return row
        }
        let today = all.filter { $0.state != .waiting }
        let sorted = today.filter { !$0.isDone } + today.filter(\.isDone)
        let judged = today.filter { $0.target > 0 && $0.state != .paused }
        let done = judged.count(where: \.isDone)
        let asked = rows.isEmpty ? asked : judged.count
        let share = rows.isEmpty ? share : judged.map(\.progress).reduce(0, +) / Double(max(judged.count, 1))
        let finished = asked > 0 && (rows.isEmpty ? state == "done" : done == asked)
        // A khatma that ended before the day leaves it to the others, which may ask for nothing.
        let isLess = kept.count < rows.count && judged.isEmpty && state != "paused"
        let mark: WirdShown.Mark = switch isLess ? (today.isEmpty ? "rest" : "open") : state {
        case _ where finished: .done
        case "none", "rest", "paused": .off
        // An open wird is never judged: having read is all it asks. Of a day over, only its share is known.
        case "open" where rows.isEmpty: share > 0 ? .done : .off
        case "open": today.contains { $0.value > 0 } ? .done : .due
        default: share > 0 ? .part(share) : .due
        }
        return WirdShown(
            rows: order.map { WirdOrder.sorted(sorted, as: $0) } ?? sorted,
            // The row of the file before the rows names no wird and no day.
            waiting: all.filter { $0.state == .waiting && !$0.id.isEmpty },
            done: rows.isEmpty ? self.done : done, asked: asked, share: finished ? 1 : share, mark: mark,
            finished: self.finished, note: today.contains { $0.state != .paused } ? nil : note
        )
    }
}

extension SavedWirdDay {
    /// The day with every press there is, those on the days before it too.
    func shown(in days: [SavedWirdDay], counts: [Int: [String: Int]], order: [String]? = nil) -> WirdShown {
        shown(
            counts: counts[day] ?? [:], order: order, earlier: WirdStore.pagesBefore(day, in: days, counts: counts)
        )
    }
}

extension SavedWirdRow {
    /// Whether the pages pressed on the days before finished the khatma, which then asks for nothing more.
    func isOver(earlier: Int) -> Bool { id == WirdTaps.khatma && earlier > 0 && left <= earlier && value == 0 }

    /// What was pressed and the record has not taken in: less than 0 for more taken back than added. Each count apart,
    /// as the record takes them in: one behind what it has, as after a backup of another phone was restored, has
    /// nothing pending.
    func pending(_ counts: [String: Int]) -> Int {
        max(0, (counts[tap] ?? 0) - tapped) - max(0, (counts[tap + WirdTaps.back] ?? 0) - tappedBack)
    }

    /// `pages` are those pending on the day, which a reading in minutes counts at the reader's own pace.
    func shown(counts: [String: Int], pages: Int, earlier: Int) -> WirdRow {
        if WirdTaps.isSurah(tap) { return surah(counted: counts[tap] ?? 0) }
        // Of pages taken back, a khatma gives up only its own.
        let more = max(pending(counts), -byHand)
        let value = value(with: more, pages: pages)
        // The last day of a khatma asks for what the presses before it left.
        let isLast = id == WirdTaps.khatma && target > self.value + max(0, left - earlier)
        let target = isLast ? self.value + max(0, left - earlier) : target
        let whole = isLast ? Self.pages(target, one: "صفحة واحدة", two: "صفحتان") : whole
        let detail = isLast ? "من \(Self.pages(target, one: "صفحة واحدة", two: "صفحتين"))" : detail
        let shown: WirdRow.State = switch state {
        case "rest", "none": .waiting
        case "open": .open
        case _ where target > 0 && value >= target: .done
        case "paused": .paused
        default: .due
        }
        var line = value > 0 && step > 0 ? "\(value.digits(western: false)) \(detail)" : whole
        // What is read beyond the portion is seen too, or a press on a finished one would seem to do nothing.
        if shown == .done { line = value > target ? "\(finished) · \(line)" : finished }
        return WirdRow(
            id: id, name: name, state: shown, value: value, target: target, line: line,
            rest: shown == .done ? finished : (value > 0 && step > 0 ? detail : whole),
            pages: shown == .due ? range(value: value, target: target, more: more, earlier: earlier) : nil,
            tap: tap, step: step, byHand: max(0, byHand + more), part: part
        )
    }

    /// As the app counts them (`PageForms`), which wrote the texts of a whole portion.
    private static func pages(_ count: Int, one: String, two: String) -> String {
        switch count {
        case 1: one
        case 2: two
        case 3...10: "\(count.digits(western: false)) صفحات"
        default: "\(count.digits(western: false)) صفحة"
        }
    }

    private func value(with more: Int, pages: Int) -> Int {
        guard pageSeconds > 0 else { return max(0, value + more) }
        // The record keeps seconds: a page and a page can make a minute that neither made alone.
        return max(0, seconds + more * 60 + pages * pageSeconds) / 60
    }

    /// Where the khatma goes on. Its days to come were planned as if nothing were read until then, so the pages pressed
    /// on the days before one move it as those of its own do.
    private func range(value: Int, target: Int, more: Int, earlier: Int) -> ClosedRange<Int>? {
        guard first > 0 else { return nil }
        // Of a portion that was done, `first` is where it began, and it was read from there on.
        let from = first + earlier + more + (state == "done" ? self.value : 0)
        let end = min(state == "done" ? from + target - value - 1 : last + earlier, end)
        return from > 0 && from <= end ? from...end : nil
    }

    /// The count of a surah is odd when the last press marked it as read; one the record already has says no more than
    /// the record does.
    private func surah(counted: Int) -> WirdRow {
        let pressed = counted > tapped
        let marked = pressed ? !counted.isMultiple(of: 2) : byHand > 0
        // A mark taken back leaves what was read in the app.
        let unmarked = pressed && !marked && byHand > 0
        let isDone = marked || (target > 0 && seen >= target)
        let value = isDone ? target : seen
        let shown: WirdRow.State = isDone ? .done : (state == "paused" ? .paused : .due)
        let line = value > 0 ? "\(value.digits(western: false)) \(detail)" : whole
        return WirdRow(
            id: id, name: name, state: shown, value: value, target: target, line: isDone ? finished : line,
            rest: isDone ? finished : (value > 0 ? detail : whole),
            pages: shown == .due && !unmarked && first > 0 && first <= last ? first...last : nil,
            tap: tap, step: step, byHand: marked ? 1 : 0, part: part
        )
    }
}
