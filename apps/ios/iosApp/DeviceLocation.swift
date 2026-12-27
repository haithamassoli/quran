import CoreLocation
import Shared
import UIKit

/// One coarse fix for «موقع الجهاز». Reduced accuracy is all prayer times need, so the app never asks for the
/// precise position, and it only asks while in use: a refresh happens when the reader opens the app.
@MainActor
final class DeviceLocation: NSObject, @preconcurrency LocationFinder, CLLocationManagerDelegate {
    static let shared = DeviceLocation()

    /// Made at the first search: it connects to the location service, and only a reader of «موقع الجهاز» needs it.
    private lazy var manager = {
        let manager = CLLocationManager()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyReduced
        return manager
    }()
    private var waitingForAccess = false

    /// Without `prompt` a phone that has not granted access is reported as denied rather than asked.
    func find(prompt: Bool) {
        switch manager.authorizationStatus {
        case .authorizedWhenInUse, .authorizedAlways:
            manager.requestLocation()
        case .notDetermined where prompt:
            waitingForAccess = true
            manager.requestWhenInUseAuthorization()
        case .denied:
            Task { await refused(prompt: prompt) }
        default:
            Reminders.shared.location.failed(problem: .denied)
        }
    }

    /// iOS reports `.denied` both for a refusal and while Location Services are off for the whole phone. Only the
    /// refusal is fixed in the app's own settings page. Apple asks not to read the switch on the main thread.
    private func refused(prompt: Bool) async {
        let enabled = await Task.detached { CLLocationManager.locationServicesEnabled() }.value
        guard enabled else {
            Reminders.shared.location.failed(problem: .off)
            return
        }
        Reminders.shared.location.failed(problem: .denied)
        // iOS asks once. After a refusal only Settings can grant access.
        if prompt, let url = URL(string: UIApplication.openSettingsURLString) {
            await UIApplication.shared.open(url)
        }
    }

    nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        let status = manager.authorizationStatus
        Task { @MainActor in
            guard waitingForAccess, status != .notDetermined else { return }
            waitingForAccess = false
            if status == .authorizedWhenInUse || status == .authorizedAlways {
                self.manager.requestLocation()
            } else {
                Reminders.shared.location.failed(problem: .denied)
            }
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let coordinate = locations.last?.coordinate else { return }
        Task { @MainActor in
            Reminders.shared.location.located(latitude: coordinate.latitude, longitude: coordinate.longitude)
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: any Error) {
        let code = (error as? CLError)?.code
        let problem: LocationProblem = code == .denied ? .denied : .unavailable
        Task { @MainActor in
            Reminders.shared.location.failed(problem: problem)
        }
    }
}
