import CarPlay
import Network
import Shared

/// The recitation in CarPlay: three tabs that mirror Android Auto's (السور، القرّاء، المنزّلة), lists CarPlay
/// draws itself, and its own Now Playing screen. The rows come from the shared `CarListening`, and a chosen row plays
/// through the same controller as the app, so the voice, the lock screen and the widgets never disagree. The Now
/// Playing screen reads what `PlatformPlayer.ios.kt` already publishes to `MPNowPlayingInfoCenter` and answers the
/// commands it registers with `MPRemoteCommandCenter`: nothing here plays audio.
///
/// CarPlay connects this scene only to an app signed with the CarPlay audio entitlement, which Apple granted to the
/// app's team (docs/feature-map.md, «Android Auto وCarPlay»). Without it the scene never connects.
@MainActor
final class CarPlaySceneDelegate: UIResponder, CPTemplateApplicationSceneDelegate {
    private var interface: CPInterfaceController?
    private var watch: CarWatch?
    private var failures: CarWatch?
    /// Knows whether the phone has any connection when a recitation fails to load. A cancelled one cannot start again.
    private var network: NWPathMonitor?
    private var tabs: [(folder: String, template: CPListTemplate)] = []
    /// Bumped at each connection, so a listing that finishes after a disconnection changes nothing.
    private var connection = 0
    /// Bumped whenever a failure comes or goes, so the words of one that is over are not shown.
    private var failure = 0

    func templateApplicationScene(
        _ templateApplicationScene: CPTemplateApplicationScene,
        didConnect interfaceController: CPInterfaceController
    ) {
        connection += 1
        interface = interfaceController
        let current = connection
        // CarPlay requires a root before this method returns; the tabs replace this empty list once they have titles.
        interfaceController.setRootTemplate(CPListTemplate(title: nil, sections: []), animated: false) { _, _ in }
        Task { @MainActor in
            // The titles come first: the bar draws one that arrives after it was shown only once its tab is opened.
            let titles = (try? await CarListening.shared.items(folder: CarFolder.shared.ROOT)) ?? []
            guard current == connection else { return }
            showTabs(titles.map(\.title))
        }
    }

    private func showTabs(_ titles: [String]) {
        tabs = Self.folders.enumerated().map { index, tab in
            let template = CPListTemplate(title: nil, sections: [])
            template.tabTitle = titles[safe: index]
            template.tabImage = UIImage(systemName: tab.1)
            return (tab.0, template)
        }
        interface?.setRootTemplate(CPTabBarTemplate(templates: tabs.map(\.template)), animated: false) { _, _ in }
        // A car may open the app before any screen of it was shown: the lists wait for where the reader left off.
        watch = CarListening.shared.watch { [weak self] in self?.reload() }
        reload()
        network = NWPathMonitor()
        network?.start(queue: .main)
        failures = CarFailures.shared.watch { [weak self] failed in
            if failed.boolValue { self?.showFailure() } else { self?.hideFailure() }
        }
    }

    func templateApplicationScene(
        _ templateApplicationScene: CPTemplateApplicationScene,
        didDisconnectInterfaceController interfaceController: CPInterfaceController
    ) {
        connection += 1
        failure += 1
        watch?.cancel()
        watch = nil
        failures?.cancel()
        failures = nil
        network?.cancel()
        network = nil
        interface = nil
        tabs = []
    }

    /// The tabs in order, with their SF Symbols: what each folder of `CarFolder` holds.
    private static let folders = [
        (CarFolder.shared.SURAHS, "book"),
        (CarFolder.shared.RECITERS, "person.wave.2"),
        (CarFolder.shared.DOWNLOADS, "arrow.down.circle")
    ]

    private func reload() {
        let current = connection
        Task { @MainActor in
            do {
                for tab in tabs {
                    let rows = try await CarListening.shared.items(folder: tab.folder)
                    let empty = try await CarListening.shared.emptyText(folder: tab.folder)
                    guard current == connection else { return }
                    tab.template.emptyViewTitleVariants = empty.map { [$0] } ?? []
                    tab.template.updateSections(sections(rows, title: tab.template.tabTitle))
                }
            } catch {
                // Only a cancelled listing lands here; the lists stay as they were until the next change.
            }
        }
    }

    /// The rows in one section, or in groups that each open their own list when the car allows fewer rows than
    /// there are surahs: «الفاتحة – الأنفال» and so on. A group still longer than the car allows opens groups of
    /// its own, so no list ever passes the limit.
    private func sections(_ rows: [CarItem], title: String?) -> [CPListSection] {
        let limit = max(Int(CPListTemplate.maximumItemCount), 2)
        guard rows.count > limit else { return [CPListSection(items: rows.map(item))] }
        let size = Int((Double(rows.count) / Double(limit)).rounded(.up))
        let groups = stride(from: 0, to: rows.count, by: size).map { Array(rows[$0..<min($0 + size, rows.count)]) }
        let items = groups.compactMap { group -> CPListItem? in
            guard let first = group.first, let last = group.last else { return nil }
            let name = "\(first.title) – \(last.title)"
            let row = CPListItem(text: name, detailText: nil)
            row.accessoryType = .disclosureIndicator
            row.isPlaying = group.contains(where: \.current)
            row.handler = { [weak self] _, completion in
                guard let self else { return completion() }
                let list = CPListTemplate(title: title, sections: sections(group, title: title))
                interface?.pushTemplate(list, animated: true) { _, _ in completion() }
            }
            return row
        }
        return [CPListSection(items: items)]
    }

    private func item(_ row: CarItem) -> CPListItem {
        let item = CPListItem(text: row.title, detailText: row.subtitle.isEmpty ? nil : row.subtitle)
        item.isPlaying = row.current
        item.playingIndicatorLocation = .leading
        item.handler = { [weak self] _, completion in
            Task { @MainActor in
                let played = (try? await CarListening.shared.choose(id: row.id))?.boolValue ?? false
                if played { self?.showNowPlaying() }
                completion()
            }
        }
        return item
    }

    /// Says why the voice stopped. Without it the driver sees only a Now Playing screen that went empty.
    private func showFailure() {
        failure += 1
        let current = failure
        let offline = network?.currentPath.status == .unsatisfied
        Task { @MainActor [weak self] in
            guard let words = try? await CarFailures.shared.current(offline: offline),
                  let self, current == failure, let interface else { return }
            let retry = CPAlertAction(title: words.retry, style: .default) { [weak self] _ in
                Task { @MainActor in
                    try? await CarFailures.shared.retry()
                    self?.showNowPlaying()
                }
            }
            let close = CPAlertAction(title: words.close, style: .cancel) { [weak self] _ in
                self?.hideFailure()
                self?.leaveNowPlaying()
            }
            // Not an alert: a car may allow it one button, and the driver needs a way out as well as another try.
            let sheet = CPActionSheetTemplate(title: words.message, message: nil, actions: [retry, close])
            interface.presentTemplate(sheet, animated: true) { _, _ in }
        }
    }

    /// Another attempt started or the recitation closed, here or on the phone, or the driver closed the message.
    private func hideFailure() {
        failure += 1
        guard let interface, interface.presentedTemplate != nil else { return }
        interface.dismissTemplate(animated: false) { _, _ in }
    }

    /// Nothing plays: back to the lists, to choose something else.
    private func leaveNowPlaying() {
        guard let interface, interface.topTemplate === CPNowPlayingTemplate.shared else { return }
        interface.popTemplate(animated: true) { _, _ in }
    }

    private func showNowPlaying() {
        guard let interface, interface.topTemplate !== CPNowPlayingTemplate.shared else { return }
        interface.pushTemplate(CPNowPlayingTemplate.shared, animated: true) { _, _ in }
    }
}

private extension Array {
    subscript(safe index: Int) -> Element? { indices.contains(index) ? self[index] : nil }
}
