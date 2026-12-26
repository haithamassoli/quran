import AppIntents
import SwiftUI
import UIKit
import WidgetKit

/// The Quran player on the home screen, in three sizes: «غلاف» (the surah's cover), «شريط» (the cover beside the
/// controls) and «مسرح» (the cover large over its own colours). Its buttons run in the app, which plays the voice;
/// tapping elsewhere opens the listening screen.
@available(iOSApplicationExtension 17.0, *)
struct RecitationWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: RecitationStore.kind, provider: RecitationProvider()) { entry in
            RecitationView(entry: entry).look { family in
                switch family {
                case .systemSmall: .listeningCover
                case .systemLarge: .listeningStage
                default: .listeningBar
                }
            }
        }
        .configurationDisplayName("مشغّل التلاوة")
        .description("استمع إلى القرآن الكريم وتنقّل بين السور من الشاشة الرئيسية")
        .supportedFamilies([.systemSmall, .systemMedium, .systemLarge])
        .contentMarginsDisabled()
    }
}

@available(iOSApplicationExtension 17.0, *)
private struct RecitationEntry: TimelineEntry {
    let date: Date
    let card: RecitationCard?
    let cover: UIImage?
}

@available(iOSApplicationExtension 17.0, *)
private struct RecitationProvider: TimelineProvider {
    /// The app redraws the widget at every ayah while it plays. A card that still says «playing» long after that
    /// was left by an app that ended, and its pause button would do nothing.
    private static let playingFor: TimeInterval = 10 * 60

    func placeholder(in context: Context) -> RecitationEntry {
        RecitationEntry(date: .now, card: nil, cover: nil)
    }

    func getSnapshot(in context: Context, completion: @escaping (RecitationEntry) -> Void) {
        completion(entry(at: .now, RecitationStore.load()))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<RecitationEntry>) -> Void) {
        let card = RecitationStore.load()
        var entries = [entry(at: .now, card)]
        if let card, card.playing {
            let end = max(.now, card.written.addingTimeInterval(Self.playingFor))
            entries.append(entry(at: end, card.paused()))
        }
        completion(Timeline(entries: entries, policy: .never))
    }

    private func entry(at date: Date, _ card: RecitationCard?) -> RecitationEntry {
        let cover = card.flatMap { RecitationStore.cover(of: $0.surah) }.flatMap { UIImage(contentsOfFile: $0.path) }
        return RecitationEntry(date: date, card: card, cover: cover)
    }
}

@available(iOSApplicationExtension 17.0, *)
private struct RecitationView: View {
    @Environment(\.widgetFamily) private var family
    let entry: RecitationEntry

    var body: some View {
        Group {
            switch family {
            case .systemSmall: CoverCard(entry: entry)
            case .systemLarge: StageCard(entry: entry)
            default: BarCard(entry: entry)
            }
        }
        .foregroundStyle(.white)
        .fittedText()
        .environment(\.colorScheme, .dark)
        .widgetURL(RecitationStore.url)
    }
}

// MARK: - Sizes

/// «غلاف»: the cover fills the widget, with the title and the play button over its lower edge. StandBy and a tinted or
/// clear Home Screen take the background away, and the latter would paint the shade white: there the cover is a tile
/// over the title.
@available(iOSApplicationExtension 17.0, *)
private struct CoverCard: View {
    @Environment(\.westernDigits) private var western
    @Environment(\.widgetRenderingMode) private var rendering
    @Environment(\.showsWidgetContainerBackground) private var showsBackground
    let entry: RecitationEntry

    var body: some View {
        let filled = showsBackground && rendering == .fullColor
        VStack(spacing: 0) {
            if filled {
                Spacer(minLength: 0)
            } else {
                Artwork(cover: entry.cover)
                    .aspectRatio(1, contentMode: .fit)
                    .clipShape(tileShape)
                    .frame(maxHeight: .infinity)
                    .padding(.top, 12)
            }
            HStack(alignment: .center, spacing: 8) {
                // The cover names the surah in its calligraphy.
                Titles(
                    card: entry.card,
                    text: entry.card.map { "الآية \($0.ayah.digits(western: western))" },
                    title: .subheadline,
                    subtitle: .caption2
                )
                ToggleButton(card: entry.card, cookie: true).frame(width: 44, height: 44)
            }
            .padding(12)
            .background(alignment: .bottom) {
                if filled {
                    LinearGradient(colors: [.clear, .black.opacity(0.7)], startPoint: .top, endPoint: .bottom)
                        .padding(.top, -36)
                }
            }
        }
        .containerBackground(for: .widget) {
            Artwork(cover: entry.cover)
        }
    }
}

/// «شريط»: the cover beside the title, the progress through the surah and the three buttons.
@available(iOSApplicationExtension 17.0, *)
private struct BarCard: View {
    @Environment(\.westernDigits) private var western
    let entry: RecitationEntry

    var body: some View {
        HStack(spacing: 14) {
            Artwork(cover: entry.cover)
                .aspectRatio(1, contentMode: .fit)
                .clipShape(tileShape)
            VStack(alignment: .leading, spacing: 8) {
                Titles(
                    card: entry.card,
                    // Not «البقرة · ٢٥٥» as on the lock screen: beside a number, the dot reads as a zero.
                    text: entry.card.map { "\($0.surahName) · الآية \($0.ayah.digits(western: western))" },
                    title: .headline,
                    subtitle: .caption
                )
                WavyLine(progress: entry.card?.progress ?? 0, moving: entry.card?.playing ?? false)
                Controls(card: entry.card).frame(height: 44)
            }
        }
        .padding(12)
        .containerBackground(for: .widget) {
            Glass(cover: entry.cover)
        }
    }
}

/// «مسرح»: the cover large over its own colours, the surah and reciter, the ayah count and the three buttons.
@available(iOSApplicationExtension 17.0, *)
private struct StageCard: View {
    @Environment(\.westernDigits) private var western
    let entry: RecitationEntry

    var body: some View {
        VStack(spacing: 10) {
            Artwork(cover: entry.cover)
                .aspectRatio(1, contentMode: .fit)
                .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
                .frame(maxHeight: .infinity)
            // The ayah is counted under the progress.
            Titles(
                card: entry.card,
                text: entry.card?.surahName,
                title: .title3,
                subtitle: .subheadline,
                alignment: .center
            )
            VStack(spacing: 4) {
                WavyLine(progress: entry.card?.progress ?? 0, moving: entry.card?.playing ?? false)
                if let card = entry.card {
                    HStack {
                        Text("الآية \(card.ayah.digits(western: western))")
                        Spacer()
                        Text("من \(card.ayahCount.digits(western: western))")
                    }
                    .font(.caption2.weight(.medium))
                    .foregroundStyle(.white.opacity(0.7))
                }
            }
            Controls(card: entry.card).frame(height: 56)
        }
        .padding(14)
        .containerBackground(for: .widget) {
            Glass(cover: entry.cover)
        }
    }
}

// MARK: - Parts

/// The surah's cover, or the app's green with headphones on a cookie before the first recitation.
private struct Artwork: View {
    let cover: UIImage?

    var body: some View {
        if let cover {
            picture(cover)
                .scaledToFill()
                .accessibilityHidden(true)
        } else {
            GeometryReader { space in
                let side = min(space.size.width, space.size.height)
                Image(systemName: "headphones")
                    .font(.system(size: side * 0.28, weight: .semibold))
                    .foregroundStyle(.white)
                    .frame(width: side * 0.68, height: side * 0.68)
                    .ground(PlayerTone.soft, in: Cookie(), standsOut: true)
                    .position(x: space.size.width / 2, y: space.size.height * 0.45)
            }
            .ground(PlayerTone.ground, in: Rectangle())
            .accessibilityHidden(true)
        }
    }

    /// In its own colours on a tinted Home Screen too, which would paint an opaque picture as one white square.
    @ViewBuilder
    private func picture(_ cover: UIImage) -> some View {
        if #available(iOSApplicationExtension 18.0, *) {
            Image(uiImage: cover).resizable().widgetAccentedRenderingMode(.fullColor)
        } else {
            Image(uiImage: cover).resizable()
        }
    }
}

/// The cover blurred into its own colours, under a dark glass that keeps white text readable on any surah.
private struct Glass: View {
    let cover: UIImage?

    var body: some View {
        if let cover {
            ZStack {
                Artwork(cover: cover)
                    .scaleEffect(1.4)
                    .blur(radius: 28)
                Color.black.opacity(0.38)
            }
        } else {
            PlayerTone.ground
        }
    }
}

private struct Titles: View {
    let card: RecitationCard?
    let text: String?
    let title: Font
    let subtitle: Font
    var alignment: HorizontalAlignment = .leading

    var body: some View {
        VStack(alignment: alignment, spacing: 2) {
            Text(text ?? "استمع إلى القرآن الكريم")
                .font(title.weight(.bold))
                .lineLimit(card == nil ? 3 : 1)
            if let card {
                Text(card.failed ? "تعذّر التشغيل. اضغط للمحاولة مجددًا" : card.reciter)
                    .font(subtitle)
                    .foregroundStyle(.white.opacity(0.8))
                    .lineLimit(1)
            }
        }
        .minimumScaleFactor(0.65)
        .frame(maxWidth: .infinity, alignment: Alignment(horizontal: alignment, vertical: .center))
    }
}

/// Previous, play or pause and next across the whole width, the middle one half as wide again. They take the height
/// they are given.
@available(iOSApplicationExtension 17.0, *)
private struct Controls: View {
    let card: RecitationCard?

    private static let gap: CGFloat = 6

    var body: some View {
        GeometryReader { space in
            let part = (space.size.width - 2 * Self.gap) / 3.5
            HStack(spacing: Self.gap) {
                StepButton(
                    action: .previous, symbol: "backward.end.fill", label: "السورة السابقة",
                    enabled: card?.hasPrevious ?? false
                )
                .frame(width: part)
                ToggleButton(card: card)
                StepButton(
                    action: .next, symbol: "forward.end.fill", label: "السورة التالية",
                    enabled: card?.hasNext ?? false
                )
                .frame(width: part)
            }
        }
    }
}

/// Play is round, or a `cookie` where it stands alone, and pause is squarer: the shape tells them apart too.
@available(iOSApplicationExtension 17.0, *)
private struct ToggleButton: View {
    @Environment(\.widgetRenderingMode) private var rendering
    let card: RecitationCard?
    var cookie = false

    var body: some View {
        let playing = card?.playing ?? false
        Button(intent: ControlRecitation(playing ? .pause : .play)) {
            Image(systemName: playing ? "pause.fill" : "play.fill")
                .font(.system(size: 20, weight: .bold))
                .foregroundStyle(rendering == .fullColor ? .black : .white)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .ground(.white, in: shape(playing), standsOut: true)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(playing ? "إيقاف مؤقت" : "تشغيل التلاوة")
    }

    private func shape(_ playing: Bool) -> AnyShape {
        if playing { return AnyShape(RoundedRectangle(cornerRadius: 14, style: .continuous)) }
        return cookie ? AnyShape(Cookie()) : AnyShape(Capsule())
    }
}

@available(iOSApplicationExtension 17.0, *)
private struct StepButton: View {
    let action: RecitationAction
    let symbol: String
    let label: String
    let enabled: Bool

    var body: some View {
        Button(intent: ControlRecitation(action)) {
            // Previous points right and sits on the right in the right-to-left layout, as in the app.
            Image(systemName: symbol)
                .flipsForRightToLeftLayoutDirection(true)
                .font(.system(size: 17, weight: .semibold))
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(.white.opacity(0.18), in: Capsule())
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
        .opacity(enabled ? 1 : 0.35)
        .accessibilityLabel(label)
    }
}
