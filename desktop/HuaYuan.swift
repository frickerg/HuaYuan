// HuaYuan for macOS: a window around the web app.
//
// On launch it starts the bundled server (Contents/Resources: runtime/ and huayuan.jar) on 127.0.0.1:8090, shows a
// "Starting" screen until the API answers, then loads the app. Quitting stops the server. If a HuaYuan server is
// already running on 8090 (java -jar), the window uses it and leaves it running.
//
// Built by desktop/build.sh. Swift and AppKit only: no Xcode project needed.

import Cocoa
import WebKit

let host = "127.0.0.1"
let port = 8090
let appURL = URL(string: "http://\(host):\(port)/")!
let probeURL = URL(string: "http://\(host):\(port)/api/path")!
let dataDir = FileManager.default.homeDirectoryForCurrentUser.appendingPathComponent(".huayuan")
let logURL = dataDir.appendingPathComponent("app.log")
let navy = NSColor(red: 0x0e / 255, green: 0x16 / 255, blue: 0x26 / 255, alpha: 1)

/// ready: HuaYuan answers. starting: HuaYuan answers with an error (still importing). free: nothing listens.
enum PortState { case ready, starting, free, other }

final class AppDelegate: NSObject, NSApplicationDelegate, WKNavigationDelegate, WKUIDelegate {
    var window: NSWindow!
    var web: WKWebView!
    var server: Process?
    var serverInput: Pipe?
    var quitting = false
    var loaded = false

    // MARK: launch

    func applicationDidFinishLaunching(_ notification: Notification) {
        NSApp.appearance = NSAppearance(named: .darkAqua)
        buildMenu()
        buildWindow()
        showMessage("Starting…", detail: nil)
        NSApp.activate(ignoringOtherApps: true)
        Task { @MainActor in await self.start() }
    }

    @MainActor
    func start() async {
        switch await probe() {
        case .ready:
            load()
            return
        case .starting:
            await waitUntilReady()
            return
        case .other:
            showMessage("Port \(port) is in use",
                        detail: "Another program is listening on port \(port). Quit it, then open HuaYuan again.")
            return
        case .free:
            break
        }
        do {
            try launchServer()
        } catch {
            showMessage("HuaYuan couldn't start", detail: error.localizedDescription)
            return
        }
        await waitUntilReady()
    }

    @MainActor
    func waitUntilReady() async {
        let deadline = Date().addingTimeInterval(90)
        while Date() < deadline {
            if let server, !server.isRunning { return }  // serverEnded shows the error
            if await probe() == .ready {
                load()
                return
            }
            try? await Task.sleep(nanoseconds: 300_000_000)
        }
        showMessage("HuaYuan didn't start", detail: "The server took longer than 90 seconds. Details: \(logURL.path)")
    }

    /// Is a HuaYuan server answering on the port (ready or still starting), is the port free, or is something else there?
    func probe() async -> PortState {
        var request = URLRequest(url: probeURL)
        request.timeoutInterval = 2
        do {
            let (_, response) = try await URLSession.shared.data(for: request)
            let http = response as? HTTPURLResponse
            let json = http?.value(forHTTPHeaderField: "Content-Type")?.contains("json") == true
            if !json { return .other }
            return http?.statusCode == 200 ? .ready : .starting
        } catch let error as URLError where error.code == .cannotConnectToHost {
            return .free
        } catch {
            return .other
        }
    }

    func launchServer() throws {
        guard let resources = Bundle.main.resourceURL else { throw NSError(domain: "HuaYuan", code: 1) }
        try FileManager.default.createDirectory(at: dataDir, withIntermediateDirectories: true)
        FileManager.default.createFile(atPath: logURL.path, contents: nil)
        let log = try FileHandle(forWritingTo: logURL)

        let process = Process()
        process.executableURL = resources.appendingPathComponent("runtime/bin/java")
        process.arguments = ["-jar", resources.appendingPathComponent("huayuan.jar").path,
                             "--huayuan.exit-with-parent=true"]
        process.currentDirectoryURL = dataDir
        process.standardOutput = log
        process.standardError = log
        // The server stops when this pipe closes, so it never outlives the app, even after a crash.
        let input = Pipe()
        process.standardInput = input
        process.terminationHandler = { [weak self] ended in
            DispatchQueue.main.async { self?.serverEnded(ended.terminationStatus) }
        }
        try process.run()
        server = process
        serverInput = input
    }

    func serverEnded(_ status: Int32) {
        if quitting {
            NSApp.reply(toApplicationShouldTerminate: true)
            return
        }
        showMessage("HuaYuan's server stopped",
                    detail: "It ended with code \(status). Details: \(logURL.path). Open HuaYuan again to restart it.")
    }

    // MARK: window

    func buildWindow() {
        let config = WKWebViewConfiguration()
        config.mediaTypesRequiringUserActionForPlayback = []
        web = WKWebView(frame: .zero, configuration: config)
        web.navigationDelegate = self
        web.uiDelegate = self
        web.setValue(false, forKey: "drawsBackground")  // no white flash before the page paints
        web.underPageBackgroundColor = navy
        if #available(macOS 13.3, *) { web.isInspectable = true }

        window = NSWindow(contentRect: NSRect(x: 0, y: 0, width: 1180, height: 820),
                          styleMask: [.titled, .closable, .miniaturizable, .resizable],
                          backing: .buffered, defer: false)
        window.title = "HuaYuan 话园"
        window.backgroundColor = navy
        window.minSize = NSSize(width: 520, height: 480)
        window.contentView = web
        window.center()
        window.setFrameAutosaveName("HuaYuanMain")
        window.makeKeyAndOrderFront(nil)
    }

    func load() {
        loaded = true
        web.load(URLRequest(url: appURL))
    }

    func showMessage(_ title: String, detail: String?) {
        func esc(_ s: String) -> String {
            s.replacingOccurrences(of: "&", with: "&amp;").replacingOccurrences(of: "<", with: "&lt;")
        }
        let spinner = detail == nil ? "<div class=\"dots\"><i></i><i></i><i></i></div>" : ""
        let html = """
        <!doctype html><html><head><meta charset="utf-8"><style>
        html,body{margin:0;height:100%;background:#0e1626;color:#e4ebf7;font:15px -apple-system,system-ui,sans-serif}
        body{display:grid;place-items:center;text-align:center}
        .seal{display:inline-grid;place-items:center;width:96px;height:96px;border-radius:22px;background:#ff8a73;
              color:#0b1220;font:56px 'Songti SC',serif;transform:rotate(-5deg);margin-bottom:22px}
        h1{font-weight:600;font-size:20px;margin:0 0 8px} p{color:#b3c0d9;max-width:440px;margin:0 auto;line-height:1.5}
        .dots i{display:inline-block;width:8px;height:8px;margin:14px 4px 0;border-radius:50%;background:#8494b3;
                animation:b 1s infinite ease-in-out} .dots i:nth-child(2){animation-delay:.15s}
        .dots i:nth-child(3){animation-delay:.3s} @keyframes b{0%,80%,100%{opacity:.3}40%{opacity:1}}
        </style></head><body><div><div class="seal">话</div><h1>\(esc(title))</h1>
        \(detail.map { "<p>\(esc($0))</p>" } ?? "")\(spinner)</div></body></html>
        """
        loaded = false
        web.loadHTMLString(html, baseURL: nil)
    }

    // Links that leave the app open in the default browser.
    func webView(_ webView: WKWebView, decidePolicyFor action: WKNavigationAction,
                 decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {
        guard let url = action.request.url else { return decisionHandler(.allow) }
        let local = url.host == host || url.host == "localhost" || url.scheme == "about" || url.scheme == "data"
        if local { return decisionHandler(.allow) }
        NSWorkspace.shared.open(url)
        decisionHandler(.cancel)
    }

    func webView(_ webView: WKWebView, createWebViewWith configuration: WKWebViewConfiguration,
                 for action: WKNavigationAction, windowFeatures: WKWindowFeatures) -> WKWebView? {
        if let url = action.request.url { NSWorkspace.shared.open(url) }
        return nil
    }

    func webView(_ webView: WKWebView, didFail navigation: WKNavigation!, withError error: Error) {
        if loaded { showMessage("Can't reach HuaYuan's server", detail: error.localizedDescription) }
    }

    func webView(_ webView: WKWebView, didFailProvisionalNavigation navigation: WKNavigation!, withError error: Error) {
        if loaded { showMessage("Can't reach HuaYuan's server", detail: error.localizedDescription) }
    }

    // JavaScript confirm() (for example before resetting progress).
    func webView(_ webView: WKWebView, runJavaScriptConfirmPanelWithMessage message: String,
                 initiatedByFrame frame: WKFrameInfo, completionHandler: @escaping (Bool) -> Void) {
        let alert = NSAlert()
        alert.messageText = message
        alert.addButton(withTitle: "OK")
        alert.addButton(withTitle: "Cancel")
        completionHandler(alert.runModal() == .alertFirstButtonReturn)
    }

    func webView(_ webView: WKWebView, runJavaScriptAlertPanelWithMessage message: String,
                 initiatedByFrame frame: WKFrameInfo, completionHandler: @escaping () -> Void) {
        let alert = NSAlert()
        alert.messageText = message
        alert.runModal()
        completionHandler()
    }

    @objc func reload(_ sender: Any?) {
        if loaded { web.reload() } else { Task { @MainActor in await self.start() } }
    }

    @objc func goHome(_ sender: Any?) {
        if loaded { load() }
    }

    // MARK: quit

    func applicationShouldTerminateAfterLastWindowClosed(_ sender: NSApplication) -> Bool { true }

    func applicationShouldTerminate(_ sender: NSApplication) -> NSApplication.TerminateReply {
        guard let server, server.isRunning else { return .terminateNow }
        quitting = true
        server.terminate()  // SIGTERM: Spring Boot shuts down gracefully
        DispatchQueue.main.asyncAfter(deadline: .now() + 10) {
            if server.isRunning { kill(server.processIdentifier, SIGKILL) }
        }
        return .terminateLater
    }

    // MARK: menu

    func buildMenu() {
        let main = NSMenu()

        let appMenu = NSMenu()
        appMenu.addItem(withTitle: "About HuaYuan", action: #selector(NSApplication.orderFrontStandardAboutPanel(_:)),
                        keyEquivalent: "")
        appMenu.addItem(.separator())
        appMenu.addItem(withTitle: "Hide HuaYuan", action: #selector(NSApplication.hide(_:)), keyEquivalent: "h")
        let others = appMenu.addItem(withTitle: "Hide Others",
                                     action: #selector(NSApplication.hideOtherApplications(_:)), keyEquivalent: "h")
        others.keyEquivalentModifierMask = [.command, .option]
        appMenu.addItem(.separator())
        appMenu.addItem(withTitle: "Quit HuaYuan", action: #selector(NSApplication.terminate(_:)), keyEquivalent: "q")
        main.addItem(submenu: appMenu, title: "HuaYuan")

        let edit = NSMenu(title: "Edit")
        edit.addItem(withTitle: "Undo", action: Selector(("undo:")), keyEquivalent: "z")
        edit.addItem(withTitle: "Redo", action: Selector(("redo:")), keyEquivalent: "Z")
        edit.addItem(.separator())
        edit.addItem(withTitle: "Cut", action: #selector(NSText.cut(_:)), keyEquivalent: "x")
        edit.addItem(withTitle: "Copy", action: #selector(NSText.copy(_:)), keyEquivalent: "c")
        edit.addItem(withTitle: "Paste", action: #selector(NSText.paste(_:)), keyEquivalent: "v")
        edit.addItem(withTitle: "Select All", action: #selector(NSText.selectAll(_:)), keyEquivalent: "a")
        main.addItem(submenu: edit, title: "Edit")

        let view = NSMenu(title: "View")
        view.addItem(withTitle: "Today", action: #selector(goHome(_:)), keyEquivalent: "1").target = self
        view.addItem(withTitle: "Reload", action: #selector(reload(_:)), keyEquivalent: "r").target = self
        view.addItem(.separator())
        view.addItem(withTitle: "Enter Full Screen", action: #selector(NSWindow.toggleFullScreen(_:)), keyEquivalent: "f")
            .keyEquivalentModifierMask = [.command, .control]
        main.addItem(submenu: view, title: "View")

        let windowMenu = NSMenu(title: "Window")
        windowMenu.addItem(withTitle: "Minimize", action: #selector(NSWindow.miniaturize(_:)), keyEquivalent: "m")
        windowMenu.addItem(withTitle: "Close", action: #selector(NSWindow.performClose(_:)), keyEquivalent: "w")
        main.addItem(submenu: windowMenu, title: "Window")
        NSApp.windowsMenu = windowMenu

        NSApp.mainMenu = main
    }
}

extension NSMenu {
    func addItem(submenu: NSMenu, title: String) {
        let item = NSMenuItem(title: title, action: nil, keyEquivalent: "")
        item.submenu = submenu
        addItem(item)
    }
}

let app = NSApplication.shared
let delegate = AppDelegate()
app.delegate = delegate
app.setActivationPolicy(.regular)
app.run()
