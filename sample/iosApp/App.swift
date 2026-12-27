// The sample as an iOS app: a SwiftUI shell around the Compose view controller of `:sample`.
// Built and installed by scripts/ios-sample.sh; no Xcode project.
import SampleKit
import SwiftUI

private struct Sample: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        let environment = ProcessInfo.processInfo.environment
        // An agent can drive the app only when it was launched with the host's token (docs/AGENT-BRIDGE.md).
        return MainViewControllerKt.MainViewController(
            agentToken: environment["UI_SDK_AGENT_TOKEN"],
            agentPort: environment["UI_SDK_AGENT_PORT"]
        )
    }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}

@main
struct SampleApp: App {
    var body: some Scene {
        WindowGroup {
            Sample().ignoresSafeArea()
        }
    }
}
