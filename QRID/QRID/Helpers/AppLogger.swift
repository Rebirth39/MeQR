import Foundation

/// Small, privacy-preserving activity log used for support tickets.
///
/// The log deliberately records only short, developer-defined event names and
/// non-personal details (version numbers, HTTP status codes, byte counts).
/// Never pass card names, QR contents, tags, URLs typed by the user, ticket
/// text, or anything else that can identify what the user was doing.
final class AppLogger {
    static let shared = AppLogger()

    static let maxLines = 300
    static let maxBytes = 64 * 1024

    private let queue = DispatchQueue(label: "cn.meqrcode.app-logger", qos: .utility)
    private let fileURL: URL
    private var lines: [String] = []
    private var byteCount = 0
    private var hasLoaded = false
    private var hasPreparedDirectory = false

    init(fileURL: URL? = nil) {
        self.fileURL = fileURL ?? URL.applicationSupportDirectory
            .appendingPathComponent("Logs", isDirectory: true)
            .appendingPathComponent("meqr-log.txt")
    }

    var url: URL { fileURL }

    static func log(_ event: String, _ detail: String? = nil) {
        shared.appendEvent(event, detail)
    }

    /// Returns the current log, ready to be uploaded as `meqr-log.txt`.
    /// The serial queue makes this a consistent snapshot of all queued writes.
    static func snapshotData() -> Data {
        shared.snapshot()
    }

    func appendEvent(_ event: String, _ detail: String? = nil) {
        var line = "\(Self.timestamp())\t\(Self.clean(event, limit: 80))"
        if let detail, !detail.isEmpty {
            line += "\t\(Self.clean(detail, limit: 400))"
        }
        queue.async { [weak self] in
            self?.append(line)
        }
    }

    func snapshot() -> Data {
        queue.sync {
            loadIfNeeded()
            guard !lines.isEmpty else { return Data() }
            return Data((lines.joined(separator: "\n") + "\n").utf8)
        }
    }

    // MARK: - Serial-queue only

    private func append(_ line: String) {
        loadIfNeeded()
        lines.append(line)
        byteCount += line.utf8.count + 1
        trim()
        persist()
    }

    private func loadIfNeeded() {
        guard !hasLoaded else { return }
        hasLoaded = true
        prepareDirectory()
        excludeFromBackup()
        guard let data = try? Data(contentsOf: fileURL),
              let text = String(data: data, encoding: .utf8) else { return }
        lines = text.split(separator: "\n", omittingEmptySubsequences: true).map(String.init)
        byteCount = lines.reduce(0) { $0 + $1.utf8.count + 1 }
        trim()
    }

    private func trim() {
        while (lines.count > Self.maxLines || byteCount > Self.maxBytes), !lines.isEmpty {
            byteCount -= lines.removeFirst().utf8.count + 1
        }
        if byteCount < 0 { byteCount = 0 }
    }

    private func persist() {
        prepareDirectory()
        guard let data = (lines.joined(separator: "\n") + (lines.isEmpty ? "" : "\n")).data(using: .utf8) else { return }
        try? data.write(to: fileURL, options: .atomic)
        excludeFromBackup()
    }

    private func prepareDirectory() {
        guard !hasPreparedDirectory else { return }
        hasPreparedDirectory = true
        let directory = fileURL.deletingLastPathComponent()
        try? FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        excludeFromBackup(directory)
    }

    private func excludeFromBackup(_ url: URL? = nil) {
        var target = url ?? fileURL
        var values = URLResourceValues()
        values.isExcludedFromBackup = true
        try? target.setResourceValues(values)
    }

    private static func clean(_ value: String, limit: Int) -> String {
        let collapsed = value
            .components(separatedBy: .controlCharacters)
            .joined(separator: " ")
            .split(whereSeparator: \.isWhitespace)
            .joined(separator: " ")
        return collapsed.count > limit ? String(collapsed.prefix(limit)) : collapsed
    }

    private static func timestamp() -> String {
        let formatter = ISO8601DateFormatter()
        formatter.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
        return formatter.string(from: Date())
    }
}
