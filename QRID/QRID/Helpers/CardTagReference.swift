import Foundation

// A local combination keeps catalog identities and offline snapshots; it is not a catalog entry.
struct CardTagPair: Codable, Equatable {
    enum Kind: String, Codable, CaseIterable { case cp = "CP", cb = "CB" }
    struct Member: Codable, Equatable {
        let catalogID: String
        let names: RemoteTagEntry.Names
        var color: String
        let categoryID: String?
        var isCN: Bool { catalogID == CardTagPair.localCN }

        var displayName: String {
            let language = AppSettings.shared.resolvedLanguage
            let current = RemoteTagCatalogSnapshot.entry(id: catalogID)?.names ?? names
            let full = current.value(for: language)
            guard let surnameLength = CardTagPair.surnameLengths[catalogID] else { return full }
            if language == .en { return full.components(separatedBy: " ").first ?? full }
            return String(full.dropFirst(surnameLength))
        }

        var fullName: String {
            let current = RemoteTagCatalogSnapshot.entry(id: catalogID)?.names ?? names
            return current.value(for: AppSettings.shared.resolvedLanguage)
        }

        nonisolated var currentColor: String {
            RemoteTagCatalogSnapshot.entry(id: catalogID)?.solidColor ?? color
        }
    }
    var kind: Kind
    private(set) var members: [Member]
    nonisolated var isDream: Bool { members.contains { $0.catalogID == Self.localCN } }
    var cnHex: String? { members.first(where: \.isCN)?.color }
    var dreamCharacterMember: Member? { isDream ? members.first { !$0.isCN } : nil }
    var displayName: String { members.map { isDream ? $0.fullName : $0.displayName }.joined(separator: "&") }
    var snapshot: Self {
        Self(kind: kind, members: members.map { member in
            guard let entry = RemoteTagCatalogSnapshot.entry(id: member.catalogID) else { return member }
            return Member(catalogID: entry.id, names: entry.names, color: entry.solidColor ?? member.color, categoryID: member.categoryID)
        })
    }
    nonisolated var identity: String {
        "pair:" + members.map {
            $0.catalogID == Self.localCN ? Self.localCN + ":" + CardTagIndex.normalizedKey($0.names.zhHans) : $0.catalogID
        }.joined(separator: ":")
    }
    nonisolated var colors: [String] { members.map(\.currentColor) }
    nonisolated var whiteTextHexes: [String] {
        members.map { member in
            CardTagInk.darkenedForWhite(member.currentColor, minimumContrast: 4.5,
                                        preserveTint: member.catalogID == Self.localCN)
        }
    }
    nonisolated var textHexes: [String] {
        if kind == .cb { return whiteTextHexes }
        return members.map { member in
            guard member.catalogID == Self.localCN else { return "#FFFFFF" }
            return CardTagInk(hexes: [member.currentColor]).white ? "#FFFFFF" : "#000000"
        }
    }
    nonisolated var backgroundHexes: [String] {
        kind == .cb ? CardTagColorStyle(segmentHexes: colors).whiteOutlineHexes : colors
    }

    mutating func setCNHex(_ value: String) {
        guard let index = members.firstIndex(where: \.isCN),
              let hex = CardTagColorPalette.normalizedHex(value) else { return }
        members[index].color = hex
    }

    private nonisolated static let surnameLengths: [String: Int] = [
        "tag-0008": 2, "tag-0009": 2, "tag-0010": 2, "tag-0011": 3,
        "tag-0012": 2, "tag-0013": 2, "tag-0014": 2, "tag-0015": 3,
        "tag-0016": 3, "tag-0017": 2, "tag-0018": 2, "tag-0019": 2,
        "tag-0020": 2, "tag-0021": 1, "tag-0022": 2, "tag-0023": 2,
        "tag-0024": 2, "tag-0025": 3, "tag-0026": 2, "tag-0027": 2,
        // 偶像梦幻祭（tag-0576 HiMERU 为单名，不截断）
        "tag-0406": 2, "tag-0407": 2, "tag-0408": 2, "tag-0409": 2,
        "tag-0410": 2, "tag-0411": 2, "tag-0412": 2, "tag-0413": 2,
        "tag-0414": 2, "tag-0415": 2, "tag-0416": 2, "tag-0417": 2,
        "tag-0486": 2, "tag-0490": 2,
        "tag-0558": 3, "tag-0559": 3, "tag-0560": 2, "tag-0561": 2,
        "tag-0562": 2, "tag-0563": 2, "tag-0564": 2, "tag-0565": 2,
        "tag-0566": 2, "tag-0567": 2, "tag-0568": 2, "tag-0569": 1,
        "tag-0570": 1, "tag-0571": 1, "tag-0572": 2, "tag-0573": 2,
        "tag-0574": 1, "tag-0575": 1, "tag-0577": 2, "tag-0578": 2,
        "tag-0579": 2, "tag-0580": 2, "tag-0581": 2, "tag-0582": 2,
        "tag-0583": 2, "tag-0584": 2, "tag-0585": 2, "tag-0586": 2,
        "tag-0587": 2, "tag-0588": 2, "tag-0589": 2, "tag-0590": 2,
        "tag-0591": 2, "tag-0592": 3, "tag-0593": 2, "tag-0594": 2,
        "tag-0595": 2, "tag-0596": 2, "tag-0597": 2, "tag-0598": 2,
        "tag-0599": 2, "tag-0600": 2,
    ]

    private nonisolated static let localCN = "local-cn"
    private nonisolated static let sekai = "ip-project-sekai"
    private nonisolated static let bandori = "ip-bandori"
    private nonisolated static let vocaloid = "ip-vocaloid"
    private nonisolated static let ensembleStars = "ip-ensemble-stars"
    private nonisolated static let vocaloidCrossoverIDs: Set<String> = [
        "tag-0029", "tag-0352", "tag-0353", "tag-0354", "tag-0355", "tag-0356",
    ]

    private nonisolated static func candidate(_ tag: String) -> (entry: RemoteTagEntry, categoryID: String)? {
        guard let entry = RemoteTagCatalogSnapshot.entry(matchingNormalizedKey: CardTagIndex.normalizedKey(tag)),
              entry.kind == "character",
              let category = RemoteTagCatalogSnapshot.categoryValue().first(where: {
                  ($0.id == sekai && surnameLengths[entry.id] != nil
                      || $0.id == bandori || $0.id == vocaloid || $0.id == ensembleStars)
                      && $0.ranges.contains { $0.contains(entry.id) }
              }) else { return nil }
        return (entry, category.id)
    }

    private nonisolated static func allows(_ firstID: String, in firstCategory: String,
                                          _ secondID: String, in secondCategory: String) -> Bool {
        guard firstID != secondID else { return false }
        if firstCategory == secondCategory {
            if firstCategory == sekai { return surnameLengths[firstID] != nil && surnameLengths[secondID] != nil }
            return firstCategory == bandori || firstCategory == vocaloid || firstCategory == ensembleStars
        }
        return firstCategory == sekai && surnameLengths[firstID] != nil
            && secondCategory == vocaloid && vocaloidCrossoverIDs.contains(secondID)
            || secondCategory == sekai && surnameLengths[secondID] != nil
            && firstCategory == vocaloid && vocaloidCrossoverIDs.contains(firstID)
    }

    static func hasEligiblePair(_ tags: [String]) -> Bool {
        let candidates = tags.compactMap(candidate)
        for (index, first) in candidates.enumerated() {
            if candidates.dropFirst(index + 1).contains(where: {
                allows(first.entry.id, in: first.categoryID, $0.entry.id, in: $0.categoryID)
            }) { return true }
        }
        return false
    }

    static func make(_ first: String, _ second: String, kind: Kind) -> Self? {
        guard let left = candidate(first), let right = candidate(second),
              allows(left.entry.id, in: left.categoryID, right.entry.id, in: right.categoryID) else { return nil }
        return Self(kind: kind, members: [left, right].map { candidate in
            let entry = candidate.entry
            return Member(catalogID: entry.id, names: entry.names,
                          color: entry.solidColor ?? entry.colors.first ?? CardTagColorPalette.fallbackHex,
                          categoryID: candidate.categoryID == sekai ? nil : candidate.categoryID)
        })
    }

    static func canCombine(_ source: String, _ target: String, overrides: [String: CardTagColorOverride]) -> Bool {
        guard overrides[CardTagColorPalette.normalized(source)]?.pairing?.isValid != true,
              overrides[CardTagColorPalette.normalized(target)]?.pairing?.isValid != true else { return false }
        return dreamCharacter(source, target) != nil || make(source, target, kind: .cp) != nil
    }

    static func dreamCharacter(_ source: String, _ target: String) -> RemoteTagEntry? {
        guard let entry = RemoteTagCatalogSnapshot.entry(matchingNormalizedKey: CardTagIndex.normalizedKey(target)),
              entry.kind == "character",
              RemoteTagCatalogSnapshot.entry(matchingNormalizedKey: CardTagIndex.normalizedKey(source)) == nil,
              !RemoteTagCatalogSnapshot.matchesCharacterName(source),
              !isSensitiveCN(source),
              !cnKey(source).isEmpty else { return nil }
        return entry
    }

    nonisolated static func cnKey(_ name: String) -> String {
        let normalized = name.decomposedStringWithCompatibilityMapping.lowercased()
        return String(String.UnicodeScalarView(normalized.unicodeScalars.filter {
            switch $0.properties.generalCategory {
            case .uppercaseLetter, .lowercaseLetter, .titlecaseLetter, .modifierLetter, .otherLetter, .decimalNumber:
                true
            default:
                false
            }
        }))
    }

    nonisolated static func isSensitiveCN(_ name: String) -> Bool {
        let key = cnKey(name)
        return sensitiveCNKeys.contains { key.contains($0) }
    }

    private nonisolated static let sensitiveCNKeys = [
        "儿童色情", "幼女色情", "幼童色情", "强奸", "強姦", "轮奸", "輪姦",
        "纳粹万岁", "納粹萬歲", "希特勒万岁", "希特勒萬歲", "childporn", "heilhitler", "児童ポルノ", "レイプ",
    ].map { cnKey($0) }

    static func combine(tags: [String], overrides: [String: CardTagColorOverride],
                        first: String, second: String, kind: Kind) -> (tags: [String], overrides: [String: CardTagColorOverride])? {
        guard let a = tags.firstIndex(of: first), let b = tags.firstIndex(of: second), a != b,
              canCombine(first, second, overrides: overrides) else { return nil }
        let left = min(a, b), right = max(a, b)
        let pair: Self
        if let character = dreamCharacter(first, second) {
            let cn = RemoteTagEntry.Names(zhHans: first, zhHantHK: first, zhHantTW: first, en: first, ja: first)
            let custom = Member(catalogID: localCN, names: cn,
                                color: CardTagColorPalette.colorStyle(for: first, overrides: overrides).leadingHex, categoryID: nil)
            let catalog = Member(catalogID: character.id, names: character.names,
                                 color: character.solidColor ?? character.colors.first ?? CardTagColorPalette.fallbackHex,
                                 categoryID: nil)
            pair = Self(kind: kind, members: [custom, catalog])
        } else {
            guard let existing = make(first, second, kind: kind) else { return nil }
            pair = existing
        }
        let name = pair.displayName
        let key = CardTagColorPalette.normalized(name)
        guard !tags.contains(where: {
            let existing = CardTagColorPalette.normalized($0)
            return existing == key || overrides[existing]?.pairing?.identity == pair.identity
        }) else { return nil }
        var next = tags
        next.remove(at: right)
        next[left] = name
        var nextOverrides = overrides
        nextOverrides[key] = CardTagColorOverride(mode: .preset, hexes: [], pairing: pair)
        return (next, nextOverrides)
    }

    static func swapSides(tags: [String], overrides: [String: CardTagColorOverride],
                          tag: String) -> (tags: [String], overrides: [String: CardTagColorOverride])? {
        let oldKey = CardTagColorPalette.normalized(tag)
        guard let index = tags.firstIndex(of: tag), var value = overrides[oldKey],
              let pair = value.pairing, pair.isValid else { return nil }
        let reversed = Self(kind: pair.kind, members: Array(pair.members.reversed())).snapshot
        let name = reversed.displayName
        let key = CardTagColorPalette.normalized(name)
        guard !tags.enumerated().contains(where: { $0.offset != index && CardTagColorPalette.normalized($0.element) == key }) else { return nil }
        var next = tags
        next[index] = name
        value.pairing = reversed
        value.referenceColors = reversed.colors
        value.referenceSolid = reversed.colors.first
        var nextOverrides = overrides
        nextOverrides.removeValue(forKey: oldKey)
        nextOverrides[key] = value
        return (next, nextOverrides)
    }

    static func split(tags: [String], overrides: [String: CardTagColorOverride],
                      tag: String) -> (tags: [String], overrides: [String: CardTagColorOverride])? {
        let key = CardTagColorPalette.normalized(tag)
        guard let index = tags.firstIndex(of: tag), let pair = overrides[key]?.pairing, pair.isValid else { return nil }
        var remaining = tags
        remaining.remove(at: index)
        var seen = Set(remaining.map(CardTagIndex.selectionKey))
        var restoredNames: [String] = []
        var restoredOverrides = overrides
        restoredOverrides.removeValue(forKey: key)
        for member in pair.members {
            let name = member.fullName
            guard seen.insert(CardTagIndex.selectionKey(name)).inserted else { continue }
            restoredNames.append(name)
            let memberKey = CardTagColorPalette.normalized(name)
            let saved = restoredOverrides[memberKey].flatMap { $0.pairing == nil ? $0 : nil }
            if member.isCN {
                let existingColors = saved?.hexes ?? []
                let colors = existingColors.first == member.color ? existingColors : [member.color]
                restoredOverrides[memberKey] = .init(mode: .custom, hexes: colors,
                                                     textWeight: saved?.textWeight, appearance: saved?.appearance)
            } else {
                restoredOverrides[memberKey] = standaloneCharacterOverride(for: member, saved: saved)
            }
        }
        guard remaining.count + restoredNames.count <= CardTagLimiter.maxTags else { return nil }
        remaining.insert(contentsOf: restoredNames, at: index)
        return (remaining, restoredOverrides)
    }

    static func addDreamCharacter(tags: [String], overrides: [String: CardTagColorOverride],
                                  tag: String) -> (tags: [String], overrides: [String: CardTagColorOverride])? {
        guard tags.count < CardTagLimiter.maxTags, tags.contains(tag),
              let pair = overrides[CardTagColorPalette.normalized(tag)]?.pairing, pair.isValid,
              let character = pair.dreamCharacterMember else { return nil }
        let name = character.fullName
        let identity = CardTagIndex.selectionKey(name)
        guard !tags.contains(where: { CardTagIndex.selectionKey($0) == identity }) else { return nil }
        let key = CardTagColorPalette.normalized(name)
        var updatedOverrides = overrides
        let saved = overrides[key].flatMap { $0.pairing == nil ? $0 : nil }
        updatedOverrides[key] = standaloneCharacterOverride(for: character, saved: saved)
        return (tags + [name], updatedOverrides)
    }

    private static func standaloneCharacterOverride(for member: Member, saved: CardTagColorOverride?) -> CardTagColorOverride? {
        guard RemoteTagCatalogSnapshot.entry(id: member.catalogID) == nil else { return saved }
        var value = saved ?? .init(mode: .solid, hexes: [])
        value.referenceKind = "character"
        value.referenceColors = [member.color]
        value.referenceSolid = member.color
        return value
    }

    // Treat malformed or unsupported pairs as ordinary custom tags.
    nonisolated var isValid: Bool {
        guard members.count == 2 else { return false }
        if isDream {
            guard let custom = members.first(where: { $0.catalogID == Self.localCN }),
                  let character = members.first(where: { $0.catalogID != Self.localCN }) else { return false }
            return !custom.names.zhHans.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                && character.catalogID.hasPrefix("tag-")
                && (RemoteTagCatalogSnapshot.entry(id: character.catalogID) == nil
                    || RemoteTagCatalogSnapshot.entry(id: character.catalogID)?.kind == "character")
        }
        return Self.allows(members[0].catalogID, in: members[0].categoryID ?? Self.sekai,
                           members[1].catalogID, in: members[1].categoryID ?? Self.sekai)
    }
}

struct CardTagReference: Codable {
    var catalogID: String?
    var localID = UUID().uuidString
    var fallbackName: String
    var colors: [String]
    var solidColor: String
    var override: CardTagColorOverride?
    var catalogKind: String? = nil

    var displayName: String {
        if let pair = override?.pairing, pair.isValid { return pair.displayName }
        return catalogID.flatMap { RemoteTagCatalogSnapshot.entry(id: $0) }?.names.value(for: AppSettings.shared.resolvedLanguage) ?? fallbackName
    }

    var displayOverride: CardTagColorOverride {
        if let pair = override?.pairing, pair.isValid {
            var value = override!
            value.referenceColors = pair.colors
            value.referenceSolid = pair.colors.first
            return value
        }
        let entry = catalogID.flatMap { RemoteTagCatalogSnapshot.entry(id: $0) }
        let palette = entry?.colors ?? colors
        var value = override ?? CardTagColorOverride(mode: palette.count > 1 ? .preset : .solid, hexes: [])
        value.referenceKind = entry?.kind ?? catalogKind
        value.referenceColors = palette
        value.referenceSolid = entry.map { $0.solidColor ?? $0.colors.first ?? solidColor } ?? solidColor
        return value
    }

    var snapshot: Self {
        var value = self
        if let pair = override?.pairing, pair.isValid {
            value.override?.pairing = pair.snapshot
            value.fallbackName = pair.displayName
            value.colors = pair.colors
            value.solidColor = pair.colors[0]
            return value
        }
        if let entry = catalogID.flatMap({ RemoteTagCatalogSnapshot.entry(id: $0) }) {
            value.catalogKind = entry.kind
            value.fallbackName = entry.names.value(for: AppSettings.shared.resolvedLanguage)
            value.colors = entry.colors
            value.solidColor = entry.solidColor ?? entry.colors.first ?? CardTagColorPalette.fallbackHex
        }
        return value
    }

    static func decode(_ raw: String?) -> [Self]? {
        guard let data = raw?.data(using: .utf8) else { return nil }
        return try? JSONDecoder().decode([Self].self, from: data)
    }

    static func encode(_ values: [Self]) -> String? {
        guard let data = try? JSONEncoder().encode(values) else { return nil }
        return String(data: data, encoding: .utf8)
    }

    static func reconcile(names: [String], overrides: [String: CardTagColorOverride], previous: [Self]) -> [Self] {
        var result: [Self] = []
        var seen: Set<String> = []
        let previousMembers = previous.compactMap { reference -> CardTagPair? in
            guard let pair = reference.override?.pairing, pair.isValid else { return nil }
            return pair
        }.flatMap(\.members)
        for rawName in names {
            let name = rawName.trimmingCharacters(in: .whitespacesAndNewlines)
            guard !name.isEmpty else { continue }
            let key = CardTagIndex.normalizedKey(name)
            let matchedEntry = RemoteTagCatalogSnapshot.entry(matchingNormalizedKey: key)
            let old = previous.first { CardTagIndex.normalizedKey($0.displayName) == key || CardTagIndex.normalizedKey($0.fallbackName) == key }
                ?? previous.first { $0.catalogID != nil && $0.catalogID == matchedEntry?.id }
            let entry = old == nil ? matchedEntry : old?.catalogID.flatMap { RemoteTagCatalogSnapshot.entry(id: $0) }
            let restoredMember = overrides[key]?.referenceKind == "character" ? previousMembers.first {
                !$0.isCN && CardTagIndex.normalizedKey($0.fullName) == key
            } : nil
            var value = (old ?? Self(catalogID: entry?.id ?? restoredMember?.catalogID,
                                   fallbackName: restoredMember?.fullName ?? CardTagLimiter.normalizedTag(name),
                                   colors: restoredMember.map { [$0.color] } ?? CardTagColorPalette.colorStyle(for: name).segmentHexes,
                                   solidColor: restoredMember?.color ?? CardTagColorPalette.presetSolidHex(for: name),
                                   catalogKind: entry?.kind ?? (restoredMember == nil ? nil : "character"))).snapshot
            let pair = overrides[key]?.pairing ?? old?.override?.pairing
            let identity = pair?.isValid == true ? pair!.identity : value.catalogID.map { "catalog:" + $0 } ?? "custom:" + CardTagIndex.normalizedKey(value.fallbackName)
            guard seen.insert(identity).inserted else { continue }
            // Legacy overrides may use another spelling of the same catalog tag.
            let aliasOverride = value.catalogID.flatMap { id in
                overrides.sorted { $0.key < $1.key }.first {
                    RemoteTagCatalogSnapshot.entry(matchingNormalizedKey: CardTagIndex.normalizedKey($0.key))?.id == id
                }?.value
            }
            value.override = overrides[key] ?? aliasOverride ?? old?.override
            if let pair = value.override?.pairing, pair.isValid {
                value.fallbackName = pair.displayName
                value.colors = pair.colors
                value.solidColor = pair.colors[0]
            }
            value.override?.referenceColors = nil
            value.override?.referenceSolid = nil
            value.override?.referenceKind = nil
            result.append(value)
            if result.count == CardTagLimiter.maxTags { break }
        }
        return result
    }
}
