// Sends a memory warning to the apps of one iOS simulator, as Simulator's Debug › Simulate Memory Warning does.
//
//   xcrun swift tools/perf/ios-memory-warning.swift <UDID>
//
// simctl has no command for it, and posting com.apple.system.lowmemory with notifyutil reaches no app (checked
// on iOS 27.2: UIKit logs nothing). This calls the private -[SimDevice simulateMemoryWarning] of CoreSimulator,
// the framework behind simctl and Simulator.app, so a new Xcode may change it: ios-scenario.sh checks that the
// app logged "Received memory warning." afterwards. Local measurements only, never shipped.
import Foundation

func fail(_ message: String) -> Never {
    FileHandle.standardError.write(Data("error: \(message)\n".utf8))
    exit(1)
}

guard CommandLine.arguments.count == 2 else { fail("usage: ios-memory-warning.swift <UDID>") }
let udid = CommandLine.arguments[1]

guard dlopen("/Library/Developer/PrivateFrameworks/CoreSimulator.framework/CoreSimulator", RTLD_NOW) != nil,
      let contextClass = NSClassFromString("SimServiceContext") as AnyObject? else {
    fail("CoreSimulator is not installed")
}
let developerDir = ProcessInfo.processInfo.environment["DEVELOPER_DIR"] ?? "/Applications/Xcode.app/Contents/Developer"
let contextSelector = NSSelectorFromString("sharedServiceContextForDeveloperDir:error:")
let setSelector = NSSelectorFromString("defaultDeviceSetWithError:")
let warningSelector = NSSelectorFromString("simulateMemoryWarning")
guard contextClass.responds(to: contextSelector),
      let context = contextClass.perform(contextSelector, with: developerDir, with: nil)?.takeUnretainedValue(),
      context.responds(to: setSelector),
      let deviceSet = context.perform(setSelector, with: nil)?.takeUnretainedValue(),
      let devices = deviceSet.value(forKey: "devices") as? [AnyObject] else {
    fail("CoreSimulator's API has changed; use Simulator › Debug › Simulate Memory Warning")
}
guard let device = devices.first(where: { ($0.value(forKey: "UDID") as? NSUUID)?.uuidString == udid }) else {
    fail("no simulator \(udid)")
}
guard device.responds(to: warningSelector) else {
    fail("CoreSimulator's API has changed; use Simulator › Debug › Simulate Memory Warning")
}
_ = device.perform(warningSelector)
print("memory warning sent to \(udid)")
