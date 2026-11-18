import Foundation

struct TicketAttachmentPayload: Equatable {
    let data: Data
    let fileName: String
    let mimeType: String
}

struct TicketSubmissionDraft: Equatable {
    var title: String
    var description: String
    var contact: String
    var evidence: [TicketAttachmentPayload]
}

struct TicketSubmissionReceipt: Equatable {
    let ticketID: String
    let supportCode: String?
    let nextSupportCode: String?
}

/// Builds the multipart/form-data body used by `POST /api/tickets`.
/// Kept as a plain value type so the exact bytes can be verified without
/// contacting the production service.
struct MultipartFormData {
    let boundary: String
    private(set) var body = Data()
    private var fieldSummaries: [String] = []
    private var fileSummaries: [String] = []

    init(boundary: String = "Boundary-\(UUID().uuidString)") {
        self.boundary = boundary
    }

    mutating func appendField(_ name: String, _ value: String) {
        fieldSummaries.append("\(name)(\(value.utf8.count))")
        append("--\(boundary)\r\n")
        append("Content-Disposition: form-data; name=\"\(Self.headerSafe(name))\"\r\n\r\n")
        append(value)
        append("\r\n")
    }

    mutating func appendFile(name: String, fileName: String, mimeType: String, data: Data) {
        fileSummaries.append("\(name):\(fileName)(\(data.count))")
        append("--\(boundary)\r\n")
        append("Content-Disposition: form-data; name=\"\(Self.headerSafe(name))\"; filename=\"\(Self.headerSafe(fileName))\"\r\n")
        append("Content-Type: \(mimeType)\r\n\r\n")
        body.append(data)
        append("\r\n")
    }

    mutating func finish() {
        append("--\(boundary)--\r\n")
    }

    /// Contains no user-entered values: only field names and byte counts.
    var summary: String {
        "fields=[\(fieldSummaries.joined(separator: ","))] files=[\(fileSummaries.joined(separator: ","))] bytes=\(body.count)"
    }

    private mutating func append(_ string: String) {
        body.append(Data(string.utf8))
    }

    private static func headerSafe(_ value: String) -> String {
        value
            .replacingOccurrences(of: "\"", with: "")
            .components(separatedBy: .controlCharacters)
            .joined(separator: "")
    }
}

enum SupportTicketSubmissionClient {
    enum Failure: Error, Equatable {
        case invalidDraft
        case invalidResponse
        case limited
        case rejected
    }

    static let maxLogBytes = 256 * 1024
    static let logFileName = "meqr-log.txt"
    static let logMIMEType = "text/plain; charset=utf-8"

    private static let base = URL(string: "https://report.meqrcode.cn")!

    static func submit(draft: TicketSubmissionDraft,
                       deviceID: String,
                       supportCode: String?,
                       logData: Data) async throws -> TicketSubmissionReceipt {
        let appVersion = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? ""
        let request = try makeRequest(
            draft: draft,
            deviceID: deviceID,
            supportCode: supportCode,
            logData: logData,
            appVersion: appVersion
        )
        AppLogger.log("ticket.submit.multipart", request.summary)

        let session = makeSession()
        defer { session.invalidateAndCancel() }
        do {
            let (data, response) = try await session.data(for: request.request)
            try validate(response)
            struct Receipt: Decodable {
                let ticket: String
                let support_code: String?
                let next_support_code: String?
            }
            let receipt = try JSONDecoder().decode(Receipt.self, from: data)
            guard !receipt.ticket.isEmpty else { throw Failure.invalidResponse }
            AppLogger.log("ticket.submit.ok")
            return TicketSubmissionReceipt(
                ticketID: receipt.ticket,
                supportCode: receipt.support_code,
                nextSupportCode: receipt.next_support_code
            )
        } catch {
            if let failure = error as? Failure {
                AppLogger.log("ticket.submit.fail", failure == .limited ? "http 429" : "request")
            } else {
                AppLogger.log("ticket.submit.fail", "network")
            }
            throw error
        }
    }

    /// Internal so the multipart bytes can be checked by a local harness.
    static func makeRequest(draft: TicketSubmissionDraft,
                            deviceID: String,
                            supportCode: String?,
                            logData: Data,
                            appVersion: String) throws -> (request: URLRequest, summary: String) {
        let title = draft.title.trimmingCharacters(in: .whitespacesAndNewlines)
        let description = draft.description.trimmingCharacters(in: .whitespacesAndNewlines)
        let contact = draft.contact.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !title.isEmpty, title.count <= 80,
              !description.isEmpty, description.count <= 5000,
              contact.count <= 120,
              !deviceID.isEmpty else {
            throw Failure.invalidDraft
        }

        var form = MultipartFormData()
        form.appendField("device_id", deviceID)
        if let supportCode, !supportCode.isEmpty {
            form.appendField("support_code", supportCode)
        }
        form.appendField("title", title)
        form.appendField("description", description)
        if !contact.isEmpty {
            form.appendField("contact", contact)
        }
        form.appendField("app_version", appVersion)
        form.appendField("platform", "ios")
        for evidence in draft.evidence {
            form.appendFile(name: "evidence", fileName: evidence.fileName, mimeType: evidence.mimeType, data: evidence.data)
        }
        if !logData.isEmpty {
            form.appendFile(name: "log", fileName: logFileName, mimeType: logMIMEType, data: boundedLog(logData))
        }
        form.finish()

        var request = URLRequest(url: base.appendingPathComponent("api/tickets"))
        request.httpMethod = "POST"
        request.timeoutInterval = 30
        request.cachePolicy = .reloadIgnoringLocalCacheData
        request.setValue("multipart/form-data; boundary=\(form.boundary)", forHTTPHeaderField: "Content-Type")
        request.setValue(String(form.body.count), forHTTPHeaderField: "Content-Length")
        request.httpBody = form.body
        return (request, form.summary)
    }

    private static func boundedLog(_ data: Data) -> Data {
        guard data.count > maxLogBytes else { return data }
        let slice = data.prefix(maxLogBytes)
        guard let newline = slice.lastIndex(of: 0x0A) else { return Data(slice) }
        return Data(slice[...newline])
    }

    private static func makeSession() -> URLSession {
        let configuration = URLSessionConfiguration.ephemeral
        configuration.timeoutIntervalForRequest = 30
        configuration.timeoutIntervalForResource = 180
        return URLSession(configuration: configuration)
    }

    private static func validate(_ response: URLResponse) throws {
        guard let http = response as? HTTPURLResponse else { throw Failure.invalidResponse }
        if http.statusCode == 429 { throw Failure.limited }
        if [400, 409, 413, 415].contains(http.statusCode) { throw Failure.rejected }
        guard (200...299).contains(http.statusCode) else { throw Failure.invalidResponse }
    }
}
