import Foundation
import Combine

@MainActor
final class AppUpdateManager: ObservableObject {
    struct AvailableUpdate: Identifiable {
        let id = UUID()
        let versionName: String
        let notes: String
        let url: URL

        var title: String { L.updateAvailableTitle(versionName) }
    }

    @Published var availableUpdate: AvailableUpdate?
    private var hasChecked = false

    func checkIfNeeded() async {
        guard !hasChecked else { return }
        hasChecked = true

        guard let currentBuild = currentBuild else {
            AppLogger.log("update_check", "failed current_build")
            return
        }

        let endpoint = BetaBuild.isBeta ? Self.betaEndpoint : Self.productionEndpoint
        do {
            var request = URLRequest(url: endpoint, cachePolicy: .reloadIgnoringLocalCacheData)
            request.timeoutInterval = 12
            let (data, response) = try await URLSession.shared.data(for: request)
            guard let httpResponse = response as? HTTPURLResponse,
                  (200..<300).contains(httpResponse.statusCode) else {
                let statusCode = (response as? HTTPURLResponse)?.statusCode ?? 0
                AppLogger.log("update_check", "failed http_\(statusCode)")
                return
            }

            let manifest = try JSONDecoder().decode(UpdateManifest.self, from: data)
            let release = BetaBuild.isBeta ? manifest.ios : manifest.latest
            guard let release else {
                AppLogger.log("update_check", "failed missing_release")
                return
            }

            guard release.versionCode > currentBuild else {
                AppLogger.log("update_check", "latest \(release.versionCode)")
                return
            }

            let updateURLString = BetaBuild.isBeta ? release.testFlightUrl : release.appStoreUrl
            guard let updateURL = URL(string: updateURLString ?? ""),
                  let scheme = updateURL.scheme?.lowercased(),
                  scheme == "http" || scheme == "https" else {
                AppLogger.log("update_check", "failed invalid_url")
                return
            }

            let notes = release.notes[Self.languageKey] ?? release.notes["en"] ?? ""
            availableUpdate = AvailableUpdate(
                versionName: release.versionName,
                notes: notes,
                url: updateURL
            )
            AppLogger.log("update_check", "available \(release.versionName) \(release.versionCode)")
        } catch is CancellationError {
            AppLogger.log("update_check", "failed cancelled")
        } catch {
            AppLogger.log("update_check", "failed \(error.localizedDescription)")
        }
    }

    func dismiss() {
        availableUpdate = nil
    }

    private var currentBuild: Int? {
        guard let value = Bundle.main.object(forInfoDictionaryKey: "CFBundleVersion") else { return nil }
        return Int(String(describing: value))
    }

    private static var languageKey: String {
        switch AppSettings.shared.resolvedLanguage {
        case .zhHans: return "zh-Hans"
        case .zhHantHK: return "zh-Hant-HK"
        case .zhHantTW: return "zh-Hant-TW"
        case .en: return "en"
        case .ja: return "ja"
        case .system: return "en"
        }
    }

    private static let productionEndpoint = URL(string: "https://meqrcode.cn/config/ios-update.json")!
    private static let betaEndpoint = URL(string: "https://b.meqrcode.cn/v1.9.0/beta.json")!

    private struct UpdateManifest: Decodable {
        let latest: Release?
        let ios: Release?
    }

    private struct Release: Decodable {
        let versionCode: Int
        let versionName: String
        let appStoreUrl: String?
        let testFlightUrl: String?
        let notes: [String: String]

        enum CodingKeys: String, CodingKey {
            case versionCode
            case versionName
            case appStoreUrl
            case testFlightUrl
            case notes
        }
    }
}
