import SwiftUI
import UIKit
import Photos
import PhotosUI
import CoreImage

// MARK: - 画幅

enum ShareCardAspect: String, CaseIterable, Identifiable {
    case portrait34, landscape43, square, portrait916, landscape169

    var id: String { rawValue }

    /// Export pixel size; the canvas is designed in points equal to pixels (scale 1).
    var pixelSize: CGSize {
        switch self {
        case .portrait34: return CGSize(width: 1080, height: 1440)
        case .landscape43: return CGSize(width: 1440, height: 1080)
        case .square: return CGSize(width: 1080, height: 1080)
        case .portrait916: return CGSize(width: 1080, height: 1920)
        case .landscape169: return CGSize(width: 1920, height: 1080)
        }
    }

    var isLandscape: Bool { pixelSize.width > pixelSize.height }

    var label: String {
        switch self {
        case .portrait34: return "3:4 · " + L.shareCardPortrait
        case .landscape43: return "4:3 · " + L.shareCardLandscape
        case .square: return "1:1"
        case .portrait916: return "9:16 · " + L.shareCardPortrait
        case .landscape169: return "16:9 · " + L.shareCardLandscape
        }
    }
}

// MARK: - 装饰摆放的独立存储（与主卡片 cardDecorations 无关）

struct ShareCardDecorationLayout: Codable, Equatable {
    var slot: Int
    var x: Double
    var y: Double
    var scale: Double
    var rotation: Double
    var hidden: Bool = false

    static func `default`(for slot: Int) -> ShareCardDecorationLayout {
        let point = CardDecorationLayout.defaultPoint(for: slot)
        return ShareCardDecorationLayout(slot: slot, x: point.x, y: point.y, scale: 1, rotation: 0)
    }

    init(slot: Int, x: Double, y: Double, scale: Double, rotation: Double, hidden: Bool = false) {
        self.slot = slot
        self.x = x
        self.y = y
        self.scale = scale
        self.rotation = rotation
        self.hidden = hidden
    }

    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        slot = try container.decode(Int.self, forKey: .slot)
        x = try container.decode(Double.self, forKey: .x)
        y = try container.decode(Double.self, forKey: .y)
        scale = try container.decode(Double.self, forKey: .scale)
        rotation = try container.decode(Double.self, forKey: .rotation)
        hidden = try container.decodeIfPresent(Bool.self, forKey: .hidden) ?? false
    }
}

enum ShareCardDecorationStore {
    private static func key(for clusterID: UUID) -> String {
        "meqr.sharecard.decorationLayout.\(clusterID.uuidString)"
    }

    static func layouts(for clusterID: UUID, aspect: ShareCardAspect = .portrait916) -> [Int: ShareCardDecorationLayout] {
        guard let data = UserDefaults.standard.data(forKey: key(for: clusterID) + "." + aspect.rawValue),
              let list = try? JSONDecoder().decode([ShareCardDecorationLayout].self, from: data) else { return [:] }
        return Dictionary(uniqueKeysWithValues: list.map { ($0.slot, $0) })
    }

    static func save(_ layouts: [Int: ShareCardDecorationLayout], for clusterID: UUID, aspect: ShareCardAspect = .portrait916) {
        let list = layouts.values.sorted { $0.slot < $1.slot }
        if let data = try? JSONEncoder().encode(list) {
            UserDefaults.standard.set(data, forKey: key(for: clusterID) + "." + aspect.rawValue)
        }
    }
}

// MARK: - 卡面样式（纯白 / 毛玻璃）

enum ShareCardPanelStyle: String, CaseIterable, Identifiable {
    case solid, glass

    var id: String { rawValue }

    var label: String {
        switch self {
        case .solid: return L.shareCardPanelSolid
        case .glass: return L.shareCardPanelGlass
        }
    }

    private static let storageKey = "meqr.sharecard.panelStyle"
    private static let opacityKey = "meqr.sharecard.panelOpacity"

    static func load() -> ShareCardPanelStyle {
        UserDefaults.standard.string(forKey: storageKey).flatMap(ShareCardPanelStyle.init(rawValue:)) ?? .solid
    }

    func save() {
        UserDefaults.standard.set(rawValue, forKey: Self.storageKey)
    }

    /// 毛玻璃浓度（0.25–0.95，越高越接近实色卡面），默认 0.6。
    static func loadOpacity() -> Double {
        let stored = UserDefaults.standard.object(forKey: opacityKey) as? Double
        return stored ?? 0.6
    }

    static func saveOpacity(_ value: Double) {
        UserDefaults.standard.set(value, forKey: opacityKey)
    }
}

// MARK: - 背景（三选：主题渐变 / 卡片背景图 / 自定义图片）

enum ShareCardBackground: String, CaseIterable, Identifiable {
    case gradient, cardImage, custom

    var id: String { rawValue }

    var label: String {
        switch self {
        case .gradient: return L.shareCardBgGradient
        case .cardImage: return L.shareCardBgCardImage
        case .custom: return L.shareCardBgCustom
        }
    }
}

/// 图片背景的取景（缩放 + 偏移），按卡片独立存储；渐变背景不使用。
struct ShareCardBackgroundTransform: Codable, Equatable {
    var scale: Double = 1
    var offsetX: Double = 0
    var offsetY: Double = 0

    static let minScale = 1.0
    static let maxScale = 3.0
}

enum ShareCardBackgroundStore {
    private static func fileURL(for clusterID: UUID) -> URL {
        URL.applicationSupportDirectory.appendingPathComponent("meqr-sharecard-background-\(clusterID.uuidString).jpg")
    }

    private static func transformKey(for clusterID: UUID) -> String {
        "meqr.sharecard.backgroundTransform.\(clusterID.uuidString)"
    }

    static func transform(for clusterID: UUID) -> ShareCardBackgroundTransform {
        guard let data = UserDefaults.standard.data(forKey: transformKey(for: clusterID)),
              let value = try? JSONDecoder().decode(ShareCardBackgroundTransform.self, from: data) else {
            return ShareCardBackgroundTransform()
        }
        return value
    }

    static func saveTransform(_ transform: ShareCardBackgroundTransform, for clusterID: UUID) {
        if let data = try? JSONEncoder().encode(transform) {
            UserDefaults.standard.set(data, forKey: transformKey(for: clusterID))
        }
    }

    /// 按目标画幅对原图做中心裁剪（切画幅后重新取景用）。
    static func centerCropped(_ image: UIImage, ratio: CGFloat) -> UIImage {
        guard let cg = image.cgImage else { return image }
        let width = CGFloat(cg.width)
        let height = CGFloat(cg.height)
        let current = width / height
        let rect: CGRect
        if current > ratio {
            let newWidth = height * ratio
            rect = CGRect(x: (width - newWidth) / 2, y: 0, width: newWidth, height: height)
        } else {
            let newHeight = width / ratio
            rect = CGRect(x: 0, y: (height - newHeight) / 2, width: width, height: newHeight)
        }
        guard let cropped = cg.cropping(to: rect.integral) else { return image }
        return UIImage(cgImage: cropped, scale: image.scale, orientation: image.imageOrientation)
    }

    static func crop(for id: UUID, aspect: ShareCardAspect) -> CGRect? {
        guard let data = UserDefaults.standard.data(forKey: "meqr.crop.\(id).\(aspect.rawValue)") else { return nil }
        return try? JSONDecoder().decode(CGRect.self, from: data)
    }

    static func saveCrop(_ rect: CGRect, for id: UUID, aspect: ShareCardAspect) {
        UserDefaults.standard.set(try? JSONEncoder().encode(rect), forKey: "meqr.crop.\(id).\(aspect.rawValue)")
    }

    static func cropped(_ image: UIImage, for id: UUID, aspect: ShareCardAspect) -> UIImage {
        guard let rect = crop(for: id, aspect: aspect) else {
            return centerCropped(image, ratio: aspect.pixelSize.width / aspect.pixelSize.height)
        }
        let output = CGSize(width: 1080, height: 1080 * aspect.pixelSize.height / aspect.pixelSize.width)
        return UIGraphicsImageRenderer(size: output).image { _ in
            image.draw(in: CGRect(x: -rect.minX * output.width / rect.width, y: -rect.minY * output.height / rect.height,
                                  width: output.width / rect.width, height: output.height / rect.height))
        }
    }

    static func loadImage(for clusterID: UUID) -> UIImage? {
        guard let data = try? Data(contentsOf: fileURL(for: clusterID)) else { return nil }
        return UIImage(data: data)
    }

    static func saveImage(_ image: UIImage?, for clusterID: UUID) {
        let fileManager = FileManager.default
        let fileURL = fileURL(for: clusterID)
        if let image, let data = image.jpegData(compressionQuality: 0.9) {
            try? fileManager.createDirectory(at: fileURL.deletingLastPathComponent(), withIntermediateDirectories: true)
            try? data.write(to: fileURL, options: .atomic)
        } else {
            try? fileManager.removeItem(at: fileURL)
        }
    }
}

// MARK: - 头像覆盖图（按卡片独立存储）

enum ShareCardAvatarStore {
    private static func fileURL(for clusterID: UUID) -> URL {
        URL.applicationSupportDirectory.appendingPathComponent("meqr-sharecard-avatar-\(clusterID.uuidString).jpg")
    }

    static func load(for clusterID: UUID) -> UIImage? {
        guard let data = try? Data(contentsOf: fileURL(for: clusterID)) else { return nil }
        return UIImage(data: data)
    }

    static func save(_ image: UIImage, for clusterID: UUID) {
        let url = fileURL(for: clusterID)
        guard let data = image.jpegData(compressionQuality: 0.9) else { return }
        try? FileManager.default.createDirectory(at: url.deletingLastPathComponent(), withIntermediateDirectories: true)
        try? data.write(to: url, options: .atomic)
    }

    static func delete(for clusterID: UUID) {
        try? FileManager.default.removeItem(at: fileURL(for: clusterID))
    }
}

// MARK: - 可渲染的扩列图

struct ShareCardView: View {
    let cluster: QRCluster
    let profile: QRProfile
    let aspect: ShareCardAspect
    let showTags: Bool
    let qrImage: UIImage?
    /// nil 表示导出/纯展示；编辑器传入 binding 以拖拽摆放。
    var decorationLayouts: Binding<[Int: ShareCardDecorationLayout]>?
    /// 预览用拟合尺寸；导出时传 nil 用全分辨率。
    var canvasOverride: CGSize? = nil
    var background: ShareCardBackground = .gradient
    var customBackground: UIImage? = nil
    var showPlatformName = true
    /// 图片背景取景；nil 表示导出/纯展示（从存储读取）。
    var backgroundTransform: Binding<ShareCardBackgroundTransform>?
    var panelStyle: ShareCardPanelStyle = .solid
    var panelOpacity: Double = 0.6
    /// 手动毛玻璃：全画布模糊背景图（与背景层同位置同缩放）。nil 时玻璃模式退化为纯罩。
    var blurredBackground: UIImage? = nil
    /// 预解码的图片（编辑器缓存后传入，避免每次 body 求值重复 decode）；nil 时现场解。
    var decodedAvatar: UIImage? = nil
    var decodedCardBackground: UIImage? = nil
    /// 富文本 runs（选区样式）；nil 时按纯文本渲染（与改动前一致）。
    var nameRuns: [ShareCardTextRun]? = nil
    var bioRuns: [ShareCardTextRun]? = nil

    var layoutSnapshot: [Int: ShareCardDecorationLayout]? = nil
    var transformSnapshot: ShareCardBackgroundTransform? = nil
    var onBackgroundInteraction: ((Bool) -> Void)? = nil
    var onDecorationInteraction: (() -> Void)? = nil
    var onQRFrame: ((CGRect) -> Void)? = nil
    /// 头像/名称/简介安全区的画布坐标回传（二维码走 onQRFrame）。
    var onZoneFrames: (([ShareCardZone: CGRect]) -> Void)? = nil

    var onTapAvatar: (() -> Void)? = nil
    var onTapName: (() -> Void)? = nil
    var onTapBio: (() -> Void)? = nil
    var onTapQR: (() -> Void)? = nil
    var onTapBackground: (() -> Void)? = nil
    var onDecorationBegin: ((ShareCardDecorationLayout) -> Void)? = nil
    var onDecorationUpdate: ((ShareCardDecorationLayout, Bool) -> Void)? = nil
    /// 点选贴纸（进入 2 秒缩放窗口）。
    var selectedDecorationSlot: Int? = nil
    var onDecorationSelect: ((Int) -> Void)? = nil
    var decorationRevision = 0

    private var canvas: CGSize { canvasOverride ?? aspect.pixelSize }

    private var decorations: [CardDecoration] { cluster.cardDecorations }

    var body: some View {
        ZStack {
            backgroundGradient
                .contentShape(Rectangle())
                .onTapGesture { onTapBackground?() }
            Group {
                if aspect.isLandscape { landscapeContent } else { portraitContent }
            }
            // Only the noninteractive content uses export typography/layout. The canvas,
            // background and decoration gestures stay in fitted preview coordinates.
            .scaleEffect(contentScale)
            .frame(width: canvas.width, height: canvas.height)
            watermark
                .allowsHitTesting(false)
            // 装饰位于最上层，手势不会传递给下方编辑区域。
            decorationLayer
        }
        .frame(width: canvas.width, height: canvas.height)
        .clipped()
        .coordinateSpace(name: ShareCardView.canvasCoordinateSpace)
        .overlayPreferenceValue(ShareCardQRAnchorKey.self) { anchor in
            GeometryReader { proxy in
                Color.clear
                    .onAppear { if let anchor { onQRFrame?(proxy[anchor]) } }
                    .onChange(of: anchor.map { proxy[$0] }) { _, rect in
                        if let rect { onQRFrame?(rect) }
                    }
            }
            .allowsHitTesting(false)
        }
        // 头像/名称/简介安全区锚点回传，用于画橙色 indicator。
        .overlayPreferenceValue(ShareCardZoneAnchorKey.self) { anchors in
            GeometryReader { proxy in
                Color.clear
                    .onAppear { onZoneFrames?(anchors.mapValues { proxy[$0] }) }
                    .onChange(of: anchors.mapValues { proxy[$0] }) { _, rects in
                        onZoneFrames?(rects)
                    }
            }
            .allowsHitTesting(false)
        }
    }

    static let canvasCoordinateSpace = "shareCardCanvas"

    private var backgroundGradient: some View {
        ShareCardBackgroundView(
            cluster: cluster,
            background: background,
            cardImage: decodedCardBackground ?? cluster.backgroundImageData.flatMap(UIImage.init(data:)),
            customBackground: customBackground,
            transform: backgroundTransform,
            storedTransform: storedTransform,
            canvas: canvas,
            scrim: imageScrim,
            onInteraction: onBackgroundInteraction
        )
    }

    /// 图片背景上的柔光罩，保证文字和卡片的可读性。
    private var imageScrim: Color {
        (ShareCardView.ink(on: cluster.backgroundColorHex) == .white ? Color.black : Color.white)
            .opacity(0.42)
    }

    private var watermark: some View {
        VStack {
            Spacer()
            Text("喜劳转扩 MeQR · meqrcode.cn")
                .font(.system(size: min(canvas.width, canvas.height) * 0.018, weight: .medium))
                .foregroundStyle(ShareCardView.ink(on: cluster.backgroundColorHex).opacity(0.55))
                .padding(.bottom, canvas.height * 0.018)
        }
    }

    // MARK: 布局

    private var contentCanvas: CGSize { aspect.pixelSize }
    private var contentScale: CGFloat { canvas.width / contentCanvas.width }
    private var unit: CGFloat { min(contentCanvas.width, contentCanvas.height) * (aspect == .portrait916 ? 1.12 : 1) }
    private var ink: Color { Self.ink(on: cluster.backgroundColorHex) }

    // All candidates contain the complete profile and every tag. Only typography changes
    // when a particularly long profile needs more space.
    private var portraitContent: some View {
        ViewThatFits(in: .vertical) {
            ForEach([1.0, 0.9, 0.8, 0.7], id: \.self) { density in
                VStack(alignment: .leading, spacing: unit * 0.035 * density) {
                    identityBlock(density: density)
                    if showTags && !cluster.tags.isEmpty { tagsBlock(density: density) }
                    if hasSubtitle { subtitleBlock(density: density) }
                    qrBlock
                        .frame(maxWidth: .infinity)
                        .padding(.top, unit * 0.015)
                }
                .padding(unit * 0.055)
                .background(panel)
                .fixedSize(horizontal: false, vertical: true)
            }
        }
        .padding(.horizontal, unit * 0.065)
        .padding(.top, contentCanvas.height * 0.045)
        .padding(.bottom, contentCanvas.height * 0.065)
        .frame(width: contentCanvas.width, height: contentCanvas.height)
    }

    private var panel: some View {
        let veil = ink == .white ? Color.black : Color.white
        let shape = RoundedRectangle(cornerRadius: unit * 0.045, style: .continuous)
        return ZStack {
            if panelStyle == .glass {
                if let blurredBackground {
                    // 全画布模糊图按画布坐标摆放，面板区域裁出与背景对齐的一片。
                    GeometryReader { geo in
                        let frame = geo.frame(in: .named(ShareCardView.canvasCoordinateSpace))
                        Image(uiImage: blurredBackground)
                            .resizable()
                            .frame(width: contentCanvas.width, height: contentCanvas.height)
                            .offset(x: -frame.minX / contentScale, y: -frame.minY / contentScale)
                            .frame(width: geo.size.width, height: geo.size.height, alignment: .topLeading)
                            .clipped()
                    }
                } else {
                    shape.fill(veil.opacity(0.25 + panelOpacity * 0.5))
                }
                shape.fill(veil.opacity(panelOpacity * 0.5))
            } else {
                shape.fill(ink == .white ? Color.black.opacity(0.18) : Color.white.opacity(0.55))
            }
        }
        .clipShape(shape)
        .overlay {
            shape.stroke(.white.opacity(0.45), lineWidth: unit * 0.0015)
        }
        .shadow(color: .black.opacity(0.06), radius: unit * 0.035, y: unit * 0.018)
        .contentShape(Rectangle())
        .onTapGesture {} // 卡面内部空白不触发背景编辑
    }

    private var landscapeContent: some View {
        HStack(spacing: unit * 0.065) {
            ViewThatFits(in: .vertical) {
                ForEach([1.0, 0.85, 0.7], id: \.self) { density in
                    VStack(alignment: .leading, spacing: unit * 0.035 * density) {
                        identityBlock(density: density)
                        if showTags && !cluster.tags.isEmpty { tagsBlock(density: density) }
                        if hasSubtitle { subtitleBlock(density: density) }
                    }
                    .fixedSize(horizontal: false, vertical: true)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            qrBlock
        }
        .padding(unit * 0.065)
        .background(panel)
        .padding(.horizontal, contentCanvas.width * 0.055)
        .padding(.vertical, contentCanvas.height * 0.09)
        .frame(width: contentCanvas.width, height: contentCanvas.height)
    }

    private func identityBlock(density: CGFloat) -> some View {
        HStack(spacing: unit * 0.028) {
            avatarImage
                .frame(width: unit * 0.14 * density, height: unit * 0.14 * density)
                .clipShape(Circle())
                .overlay(Circle().stroke(.white.opacity(0.85), lineWidth: unit * 0.004))
                .contentShape(Rectangle())
                .onTapGesture { onTapAvatar?() }
                .accessibilityLabel(L.shareEditAvatar).accessibilityAddTraits(onTapAvatar == nil ? [] : .isButton)
                .anchorPreference(key: ShareCardZoneAnchorKey.self, value: .bounds) { [ShareCardZone.avatar: $0] }
            Group {
                if onTapName != nil && (nameRuns?.map(\.t).joined() ?? cluster.name).isEmpty {
                    Text(L.shareCardAddName).font(.system(size: unit * 0.052 * density)).foregroundStyle(ink.opacity(0.6))
                } else if let nameRuns {
                    Text(ShareCardRichText.attributedString(from: nameRuns, baseSize: unit * 0.052 * density, baseColor: ink))
                } else {
                    Text(cluster.name.isEmpty ? L.qrID : cluster.name)
                        .font(.system(size: unit * 0.052 * density, weight: .heavy, design: .rounded))
                        .foregroundStyle(ink)
                }
            }
            .fixedSize(horizontal: false, vertical: true)
            .frame(maxWidth: .infinity, alignment: .leading)
            .contentShape(Rectangle())
            .onTapGesture { onTapName?() }
            .accessibilityLabel(L.shareEditName).accessibilityAddTraits(onTapName == nil ? [] : .isButton)
            .anchorPreference(key: ShareCardZoneAnchorKey.self, value: .bounds) { [ShareCardZone.name: $0] }
        }
    }

    /// userinfo（签名等详细内容），排在 tag 区下方。
    private func subtitleBlock(density: CGFloat) -> some View {
        Group {
            if onTapBio != nil && (bioRuns?.map(\.t).joined() ?? cluster.subtitle).isEmpty {
                Text(L.shareCardAddBio).font(.system(size: max(24, unit * 0.029 * density))).foregroundStyle(ink.opacity(0.6))
            } else if let bioRuns {
                Text(ShareCardRichText.attributedString(from: bioRuns, baseSize: max(24, unit * 0.029 * density), baseColor: ink.opacity(0.78)))
            } else {
                Text(cluster.subtitle)
                    .font(.system(size: max(24, unit * 0.029 * density), weight: .medium))
                    .foregroundStyle(ink.opacity(0.78))
            }
        }
        .lineLimit(aspect.isLandscape ? 6 : 10)
        .lineSpacing(unit * 0.008 * density)
        .fixedSize(horizontal: false, vertical: true)
        .frame(maxWidth: .infinity, alignment: .leading)
        .contentShape(Rectangle())
        .onTapGesture { onTapBio?() }
        .accessibilityLabel(L.shareEditBio).accessibilityAddTraits(onTapBio == nil ? [] : .isButton)
        .anchorPreference(key: ShareCardZoneAnchorKey.self, value: .bounds) { [ShareCardZone.bio: $0] }
    }

    private var hasSubtitle: Bool {
        if onTapBio != nil { return true }
        if let bioRuns { return !bioRuns.map(\.t).joined().isEmpty }
        return !cluster.subtitle.isEmpty
    }

    @ViewBuilder
    private var avatarImage: some View {
        if let image = decodedAvatar ?? cluster.avatarImageData.flatMap(UIImage.init(data:)) {
            Image(uiImage: image).resizable().scaledToFill()
        } else {
            ZStack {
                Circle().fill(Color.white.opacity(0.5))
                Image(systemName: "camera.circle.fill").font(.system(size: unit * 0.04)).offset(x: unit * 0.045, y: unit * 0.045).zIndex(1)
                Image(systemName: "person.fill")
                    .resizable().scaledToFit().padding(contentCanvas.width * 0.03)
                    .foregroundStyle(ShareCardView.ink(on: cluster.backgroundColorHex).opacity(0.5))
            }
        }
    }

    private func tagsBlock(density: CGFloat) -> some View {
        ShareCardTagFlowLayout(spacing: unit * 0.012 * density, rowSpacing: unit * 0.014 * density) {
            ForEach(Array(cluster.tags.enumerated()), id: \.offset) { _, tag in
                tagPill(tag, density: density)
            }
        }
        .fixedSize(horizontal: false, vertical: true)
        .anchorPreference(key: ShareCardZoneAnchorKey.self, value: .bounds) { [ShareCardZone.tags: $0] }
    }

    private func tagPill(_ tag: String, density: CGFloat) -> some View {
        let tagStyle = cluster.tagColorStyle(for: tag)
        return Group {
            if let pair = tagStyle.pairing { CardTagPairLabel(pair: pair) }
            else { Text(tag).modifier(CardTagInkModifier(style: tagStyle)) }
        }
        .font(.system(size: max(24, unit * 0.027 * density),
                      weight: CardTagColorPalette.textWeight(for: tag, overrides: cluster.tagColorOverrides).fontWeight))
        .lineLimit(1)
        .minimumScaleFactor(1)
        .padding(.horizontal, unit * 0.019 * density)
        .padding(.vertical, unit * 0.011 * density)
        .background { tagPillBackground(for: tagStyle) }
        .overlay(Capsule().stroke(.white.opacity(0.8), lineWidth: unit * 0.002 * density))
        .shadow(color: .black.opacity(0.1), radius: unit * 0.003, y: unit * 0.003)
    }

    @ViewBuilder
    private func tagPillBackground(for style: CardTagColorStyle) -> some View {
        if let pair = style.pairing { CardTagPairBackground(pair: pair) }
        else if style.isWhiteBackground { CardTagWhiteBackground(style: style) }
        else if style.isMulticolor {
            LinearGradient(colors: style.segmentHexes.map { Color(hex: $0).opacity(0.86) },
                           startPoint: .leading, endPoint: .trailing)
                .clipShape(Capsule())
        } else {
            Capsule().fill(Color(hex: style.leadingHex).opacity(0.86))
        }
    }

    private var qrBlock: some View {
        let side = unit * (aspect.isLandscape ? 0.34 : (aspect == .square ? 0.26 : (aspect == .portrait916 ? 0.39 : 0.34)))
        return VStack(spacing: contentCanvas.height * 0.012) {
            ZStack {
                RoundedRectangle(cornerRadius: side * 0.09, style: .continuous)
                    .fill(.white)
                    .shadow(color: .black.opacity(0.12), radius: side * 0.05, y: side * 0.02)
                if let qrImage {
                    Image(uiImage: qrImage)
                        .resizable()
                        .interpolation(.none)
                        .scaledToFit()
                        .padding(side * 0.075)
                } else {
                    Text(profile.qrContent.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? L.shareCardQRMissing : L.shareCardQRFailed)
                        .font(.system(size: side * 0.085))
                        .multilineTextAlignment(.center)
                        .foregroundStyle(.secondary)
                        .padding(side * 0.08)
                }
            }
            .frame(width: side, height: side)
            .contentShape(Rectangle())
            .onTapGesture { onTapQR?() }
            .accessibilityAddTraits(onTapQR == nil ? [] : .isButton)
            .anchorPreference(key: ShareCardQRAnchorKey.self, value: .bounds) { $0 }
            if showPlatformName {
                Text(profile.platformDisplayName)
                    .font(.system(size: unit * 0.024, weight: .semibold))
                    .foregroundStyle(ShareCardView.ink(on: cluster.backgroundColorHex).opacity(0.85))
            }
        }
    }

    // MARK: 装饰层（复用主卡片素材，位置独立存储）

    private var decorationLayer: some View {
        ForEach(decorations) { decoration in
            let layout = decorationLayouts != nil
                ? Binding(
                    get: { decorationLayouts!.wrappedValue[decoration.slot] ?? .default(for: decoration.slot) },
                    set: { decorationLayouts!.wrappedValue[decoration.slot] = $0 }
                )
                : .constant(storedLayout(for: decoration.slot))
            if !layout.wrappedValue.hidden {
                ShareCardDecorationView(
                    decoration: decoration,
                    layout: layout,
                    canvas: canvas,
                    interactive: decorationLayouts != nil,
                    isSelected: selectedDecorationSlot == decoration.slot,
                    onSelect: { onDecorationSelect?(decoration.slot) },
                    onInteraction: onDecorationInteraction,
                    onBegin: onDecorationBegin,
                    onUpdate: onDecorationUpdate
                )
                .id("\(decoration.slot)-\(decorationRevision)")
            }
        }
    }

    private func storedLayout(for slot: Int) -> ShareCardDecorationLayout {
        (layoutSnapshot ?? ShareCardDecorationStore.layouts(for: cluster.id, aspect: aspect))[slot] ?? .default(for: slot)
    }

    private var storedTransform: ShareCardBackgroundTransform {
        transformSnapshot ?? ShareCardBackgroundStore.transform(for: cluster.id)
    }

    // MARK: 颜色工具

    static func ink(on hex: String) -> Color {
        Color(hex: hex).isDarkForUI ? .white : .black
    }

    static func lightened(_ hex: String, _ amount: Double) -> Color {
        shift(hex, amount: amount)
    }

    static func darkened(_ hex: String, _ amount: Double) -> Color {
        shift(hex, amount: -amount)
    }

    private static func shift(_ hex: String, amount: Double) -> Color {
        var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
        guard UIColor(Color(hex: hex)).getRed(&r, green: &g, blue: &b, alpha: &a) else { return Color(hex: hex) }
        func clamp(_ v: CGFloat) -> CGFloat { min(1, max(0, v + amount)) }
        return Color(red: clamp(r), green: clamp(g), blue: clamp(b))
    }
}

// Measures each sticker against the available row width, including long catalog labels.
private struct ShareCardTagFlowLayout: Layout {
    let spacing: CGFloat
    let rowSpacing: CGFloat

    private func positions(width: CGFloat, subviews: Subviews) -> (items: [CGRect], height: CGFloat) {
        let width = max(1, width)
        var items: [CGRect] = []
        var x: CGFloat = 0
        var y: CGFloat = 0
        var rowHeight: CGFloat = 0
        for view in subviews {
            let ideal = view.sizeThatFits(.unspecified)
            let size = view.sizeThatFits(ProposedViewSize(width: min(width, ideal.width), height: nil))
            if x > 0 && x + size.width > width {
                x = 0
                y += rowHeight + rowSpacing
                rowHeight = 0
            }
            items.append(CGRect(origin: CGPoint(x: x, y: y), size: size))
            x += size.width + spacing
            rowHeight = max(rowHeight, size.height)
        }
        return (items, y + rowHeight)
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let width = proposal.width ?? 1080
        return CGSize(width: width, height: positions(width: width, subviews: subviews).height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        for (index, rect) in positions(width: bounds.width, subviews: subviews).items.enumerated() {
            subviews[index].place(at: CGPoint(x: bounds.minX + rect.minX, y: bounds.minY + rect.minY),
                                  proposal: ProposedViewSize(rect.size))
        }
    }
}

// MARK: - 单个装饰（编辑器内可拖拽）

private struct DecorationGestureTransform {
    var translation: CGSize = .zero
    var scale: CGFloat = 1
    var rotation: Double = 0
}

private struct DecorationGestureView: UIViewRepresentable {
    /// 选中状态下竖直拖动改为地图式缩放（方向锁）。
    var scaleOnVertical = false
    var onBegin: () -> Void
    var onChange: (DecorationGestureTransform) -> Void
    var onCommit: (DecorationGestureTransform) -> Void

    func makeCoordinator() -> Coordinator { Coordinator(parent: self) }

    func makeUIView(context: Context) -> UIView {
        let view = UIView()
        let coordinator = context.coordinator
        coordinator.pan.minimumNumberOfTouches = 1
        coordinator.pan.maximumNumberOfTouches = 2
        for recognizer in coordinator.recognizers {
            recognizer.delegate = coordinator
            recognizer.addTarget(coordinator, action: #selector(Coordinator.update(_:)))
            view.addGestureRecognizer(recognizer)
        }
        return view
    }

    func updateUIView(_ uiView: UIView, context: Context) {
        context.coordinator.parent = self
    }

    final class Coordinator: NSObject, UIGestureRecognizerDelegate {
        var parent: DecorationGestureView
        let pan = UIPanGestureRecognizer()
        let pinch = UIPinchGestureRecognizer()
        let rotation = UIRotationGestureRecognizer()
        var recognizers: [UIGestureRecognizer] { [pan, pinch, rotation] }
        private var accumulated = DecorationGestureTransform()
        private var touchCount = 0
        private var isTransforming = false
        private var pendingCommit: DispatchWorkItem?

        init(parent: DecorationGestureView) { self.parent = parent }

        func gestureRecognizer(_ gestureRecognizer: UIGestureRecognizer,
                               shouldRecognizeSimultaneouslyWith otherGestureRecognizer: UIGestureRecognizer) -> Bool {
            true
        }

        @objc func update(_ sender: UIGestureRecognizer) {
            pendingCommit?.cancel()
            guard let view = pan.view else { return }
            if !isTransforming {
                accumulated = DecorationGestureTransform()
                touchCount = pan.numberOfTouches
                isTransforming = true
                parent.onBegin()
            }

            let count = pan.numberOfTouches
            if count == touchCount {
                // 使用窗口坐标，避免贴纸自身旋转、缩放反过来改变拖动方向和距离。
                let reference = view.window ?? view
                let origin = view.convert(CGPoint.zero, to: reference)
                let unit = view.convert(CGPoint(x: 1, y: 0), to: reference)
                let coordinateScale = max(0.0001, hypot(unit.x - origin.x, unit.y - origin.y))
                let translation = pan.translation(in: reference)
                if parent.scaleOnVertical, abs(translation.y) > abs(translation.x) {
                    // 选中状态下竖直方向拖动 = 地图式缩放（指数映射，300pt 一倍）
                    accumulated.scale *= pow(2, Double(-translation.y) / 300)
                } else {
                    accumulated.translation.width += translation.x / coordinateScale
                    accumulated.translation.height += translation.y / coordinateScale
                }
                accumulated.scale *= pinch.scale
                accumulated.rotation += Double(rotation.rotation) * 180 / .pi
            }
            // 换指时沿用上一帧累计基准，丢弃质心切换造成的瞬时位移。
            // 每次汇总后重置三个识别器，使各自的结束回调不会重复计入增量。
            touchCount = count
            pan.setTranslation(.zero, in: view.window ?? view)
            pinch.scale = 1
            rotation.rotation = 0
            parent.onChange(accumulated)

            guard !recognizers.contains(where: { $0.state == .began || $0.state == .changed }) else { return }
            // 同一触摸事件的结束通知依次到达，下一轮主队列再统一提交。
            let commit = DispatchWorkItem { [weak self] in
                guard let self, self.isTransforming,
                      !self.recognizers.contains(where: { $0.state == .began || $0.state == .changed }) else { return }
                self.isTransforming = false
                self.touchCount = 0
                self.parent.onCommit(self.accumulated)
                self.accumulated = DecorationGestureTransform()
            }
            pendingCommit = commit
            DispatchQueue.main.async(execute: commit)
        }
    }
}

private struct ShareCardDecorationView: View {
    let decoration: CardDecoration
    @Binding var layout: ShareCardDecorationLayout
    let canvas: CGSize
    let interactive: Bool
    /// 点选状态：选中后 2 秒内可在附近上/下滑缩放（地图式手感）。
    var isSelected = false
    var onSelect: (() -> Void)? = nil
    var onInteraction: (() -> Void)? = nil

    var onBegin: ((ShareCardDecorationLayout) -> Void)? = nil
    var onUpdate: ((ShareCardDecorationLayout, Bool) -> Void)? = nil

    /// 手势进行中保留本地变换，同时向编辑器报告安全区状态。
    @State private var liveTransform = DecorationGestureTransform()
    /// 正在操作的贴纸显示橙色框（对齐主界面装饰编辑）。
    @State private var gestureActive = false

    static let minScale = 0.3
    static let maxScale = 2.5

    var body: some View {
        if let image = CardDecorationImages.image(decoration.imageData) {
            let current = constrained(liveTransform, image: image)
            let side = canvas.width * 0.22 * current.scale
            Image(uiImage: image)
                .resizable()
                .scaledToFit()
                .frame(width: side)
                .overlay {
                    if interactive && (gestureActive || isSelected) {
                        RoundedRectangle(cornerRadius: 6, style: .continuous)
                            .stroke(Color.orange.opacity(0.75), lineWidth: 1.5)
                            .padding(-6)
                    }
                }
                .overlay {
                    if interactive {
                        DecorationGestureView(
                            scaleOnVertical: isSelected,
                            onBegin: { gestureActive = true; onBegin?(layout) },
                            onChange: {
                                liveTransform = $0
                                onUpdate?(constrained($0, image: image), false)
                                onInteraction?()
                            },
                            onCommit: { gestureActive = false; commit($0) }
                        )
                        // 选中时手势热区外扩 60pt，即「附近区域」
                        .padding(isSelected ? -60 : 0)
                    }
                }
                .contentShape(Rectangle())
                // 双击复位。不要用 contextMenu：它的长按识别器会在双指捏合时
                // 触发菜单并取消 pinch/rotate，捏合旋转直接失效。
                .onTapGesture(count: 2) { if interactive { layout = safeDefault(image: image) } }
                .onTapGesture {
                    if interactive {
                        onInteraction?()
                        onSelect?() // 点选进入 2 秒缩放窗口
                    }
                }
                .rotationEffect(.degrees(current.rotation))
                .position(
                    x: current.x * canvas.width,
                    y: current.y * canvas.height
                )
        }
    }

    private func safeDefault(image: UIImage) -> ShareCardDecorationLayout {
        var value = ShareCardDecorationLayout.default(for: decoration.slot)
        value.x = 0.18 + Double(decoration.slot % 3) * 0.12
        value.y = 0.82
        return bounded(value, image: image)
    }

    private func constrained(_ transform: DecorationGestureTransform, image: UIImage) -> ShareCardDecorationLayout {
        var value = layout
        value.x += transform.translation.width / canvas.width
        value.y += transform.translation.height / canvas.height
        // 接近缩放边界时逐渐降低增量，避免松手后突跳。
        let requested = layout.scale * transform.scale
        value.scale = min(Self.maxScale, max(Self.minScale, requested))
        value.rotation += transform.rotation
        return bounded(value, image: image)
    }

    private func bounded(_ input: ShareCardDecorationLayout, image: UIImage) -> ShareCardDecorationLayout {
        var value = input
        let angle = value.rotation * .pi / 180
        let width = canvas.width * 0.22 * value.scale
        let height = width * image.size.height / max(1, image.size.width)
        let boxW = abs(cos(angle)) * width + abs(sin(angle)) * height
        let boxH = abs(sin(angle)) * width + abs(cos(angle)) * height
        // 只限制中心最多越界一个贴纸尺寸，允许贴边和部分移出画布。
        let marginX = boxW / canvas.width
        let marginY = boxH / canvas.height
        value.x = min(1 + marginX, max(-marginX, value.x))
        value.y = min(1 + marginY, max(-marginY, value.y))
        return value
    }

    private func commit(_ transform: DecorationGestureTransform) {
        if let image = CardDecorationImages.image(decoration.imageData) {
            layout = constrained(transform, image: image)
            onUpdate?(layout, true)
        }
        liveTransform = DecorationGestureTransform()
    }
}

// MARK: - 背景图（可缩放/拖动取景）

private struct ShareCardBackgroundImage: View {
    let image: UIImage
    let canvas: CGSize
    @Binding var transform: ShareCardBackgroundTransform
    let interactive: Bool

    var onInteraction: ((Bool) -> Void)? = nil
    @State private var dragging = false
    @State private var magnifying = false
    @State private var liveOffset: CGSize = .zero
    @State private var liveMagnification: CGFloat = 1

    private var scale: CGFloat {
        min(ShareCardBackgroundTransform.maxScale, max(ShareCardBackgroundTransform.minScale, transform.scale * liveMagnification))
    }

    var body: some View {
        Image(uiImage: image)
            .resizable()
            .scaledToFill()
            .scaleEffect(scale)
            .offset(
                x: clampedOffset(transform.offsetX + liveOffset.width / canvas.width) * canvas.width,
                y: clampedOffset(transform.offsetY + liveOffset.height / canvas.height) * canvas.height
            )
            .contentShape(Rectangle())
            .gesture(interactive ? drag : nil)
            .simultaneousGesture(interactive ? magnify : nil)
    }

    private var drag: some Gesture {
        DragGesture()
            .onChanged { value in dragging = true; onInteraction?(true); liveOffset = value.translation }
            .onEnded { value in
                transform.offsetX = clampedOffset(transform.offsetX + value.translation.width / canvas.width)
                transform.offsetY = clampedOffset(transform.offsetY + value.translation.height / canvas.height)
                liveOffset = .zero
                dragging = false
                onInteraction?(magnifying)
            }
    }

    private var magnify: some Gesture {
        MagnifyGesture()
            .onChanged { value in magnifying = true; onInteraction?(true); liveMagnification = value.magnification }
            .onEnded { value in
                transform.scale = min(ShareCardBackgroundTransform.maxScale,
                                      max(ShareCardBackgroundTransform.minScale,
                                          transform.scale * value.magnification))
                liveMagnification = 1
                transform.offsetX = clampedOffset(transform.offsetX)
                transform.offsetY = clampedOffset(transform.offsetY)
                magnifying = false
                onInteraction?(dragging)
            }
    }

    /// 缩放后偏移限制在图片仍能铺满画布的范围内。
    private func clampedOffset(_ value: Double) -> Double {
        let limit = max(0, (scale - 1) / 2)
        return min(limit, max(-limit, value))
    }
}

// MARK: - 背景层（独立成 view，供画面显示与离屏模糊共用）

private struct ShareCardBackgroundView: View {
    let cluster: QRCluster
    let background: ShareCardBackground
    let cardImage: UIImage?
    let customBackground: UIImage?
    let transform: Binding<ShareCardBackgroundTransform>?
    let storedTransform: ShareCardBackgroundTransform
    let canvas: CGSize
    let scrim: Color
    var onInteraction: ((Bool) -> Void)? = nil

    private var gradient: some View {
        LinearGradient(
            colors: [ShareCardView.lightened(cluster.backgroundColorHex, 0.06),
                     ShareCardView.darkened(cluster.backgroundColorHex, 0.14)],
            startPoint: .topLeading,
            endPoint: .bottomTrailing
        )
    }

    var body: some View {
        switch background {
        case .gradient:
            gradient
        case .cardImage, .custom:
            if let image = background == .cardImage ? cardImage : customBackground {
                ShareCardBackgroundImage(
                    image: image,
                    canvas: canvas,
                    transform: transform ?? .constant(storedTransform),
                    interactive: transform != nil,
                    onInteraction: onInteraction
                )
                .frame(width: canvas.width, height: canvas.height)
                .clipped()
                .overlay(scrim.allowsHitTesting(false))
            } else {
                gradient
            }
        }
    }
}

// MARK: - 手动毛玻璃（ImageRenderer + CIGaussianBlur，所见即所得）

enum ShareCardBlur {
    static func make(cluster: QRCluster, background: ShareCardBackground,
                     cardImage: UIImage?, customBackground: UIImage?,
                     transform: ShareCardBackgroundTransform,
                     canvas: CGSize) -> UIImage? {
        let view = ShareCardBackgroundView(
            cluster: cluster, background: background,
            cardImage: cardImage, customBackground: customBackground,
            transform: nil, storedTransform: transform, canvas: canvas, scrim: .clear
        )
        let renderer = ImageRenderer(content: view)
        renderer.proposedSize = ProposedViewSize(canvas)
        renderer.scale = 1
        guard let image = renderer.uiImage, let cgImage = image.cgImage else { return nil }
        let filter = CIFilter.gaussianBlur()
        filter.inputImage = CIImage(cgImage: cgImage)
        filter.radius = Float(canvas.width * 0.018)
        guard let output = filter.outputImage else { return nil }
        guard let blurred = CIContext().createCGImage(output, from: CGRect(origin: .zero, size: canvas)) else { return nil }
        return UIImage(cgImage: blurred)
    }
}

// MARK: - 确认页（实时预览编辑）

struct ShareCardGeneratorView: View {
    let cluster: QRCluster
    @Environment(\.dismiss) private var dismiss

    @State private var aspect: ShareCardAspect = .portrait916
    @State private var showTags = true
    @State private var selectedProfileID: UUID?
    @State private var layouts: [Int: ShareCardDecorationLayout]
    @State private var liveDecorationLayouts: [Int: ShareCardDecorationLayout] = [:]
    /// 贴纸安全区状态的轻量记录（非 @State）：只在跨界时刷新界面，避免手势期间整卡重渲染。
    private let unsafeTracker = DecorationUnsafeTracker()
    /// 头像/名称/简介安全区的画布坐标（由 ShareCardView 锚点回传）。
    @State private var auxZoneFrames: [ShareCardZone: CGRect] = [:]
    @State private var previousDecorationLayouts: [Int: ShareCardDecorationLayout] = [:]
    @State private var legalDecorationSlots: Set<Int> = []
    @State private var dismissedUnsafeSlot: Int?
    @State private var decorationRevision = 0
    @State private var background: ShareCardBackground = .gradient
    @State private var customBackgroundImage: UIImage?
    @State private var customPhotoItem: PhotosPickerItem?
    @State private var avatarPhotoItem: PhotosPickerItem?
    @State private var showAvatarPicker = false
    @State private var showBackgroundPicker = false
    @State private var showBackgroundActions = false
    @State private var hasAvatarOverride = false
    private enum FocusSection: Hashable { case name, bio, background, platform }
    @State private var focusSection: FocusSection?
    @State private var customOriginalImage: UIImage?
    @State private var cropRequest: CropRequest?
    @State private var showZoomPreview = false
    @State private var showAdjustPanel = false
    @State private var showPlatformName = true
    @State private var backgroundTransform = ShareCardBackgroundTransform()
    @State private var panelStyle = ShareCardPanelStyle.load()
    @State private var panelOpacity = ShareCardPanelStyle.loadOpacity()
    @State private var blurredBackground: UIImage?
    @State private var decodedAvatar: UIImage?
    @State private var decodedCardBackground: UIImage?
    @State private var nameRuns: [ShareCardTextRun]?
    @State private var bioRuns: [ShareCardTextRun]?
    @State private var nameAttr = NSAttributedString()
    @State private var bioAttr = NSAttributedString()
    @State private var nameSelection = NSRange()
    @State private var bioSelection = NSRange()
    private let nameBox = ShareCardTextViewBox()
    private let bioBox = ShareCardTextViewBox()
    @State private var isSaving = false
    @State private var showGuide = false
    @State private var showDecorationHint = false
    @State private var backgroundInteracting = false
    @State private var backgroundHintTask: Task<Void, Never>?
    @State private var undoAvatar: UIImage?
    @State private var undoTask: Task<Void, Never>?
    @State private var photoToken = UUID()
    @State private var isReadingPhoto = false
    @State private var failedPhoto: PhotosPickerItem?
    @State private var failedPhotoMode: CropRequest.Mode = .background
    @State private var showReadError = false
    @State private var permissionDenied = false
    @State private var blockingSlot: Int?
    @State private var confirmedBlockSlots: Set<Int> = []
    @State private var showZoneBlockAlert = false
    /// 点选贴纸缩放（地图式）：选中槽位、2 秒窗口。
    @State private var selectedSlot: Int?
    @State private var selectionDeadline = Date.distantPast
    @State private var selectionTask: Task<Void, Never>?
    @State private var normalizedQRFrame: CGRect = .zero

    /// 选图与裁切弹窗的单一数据源：item 驱动导航推入，捕获的一定是本次选中的图。
    private struct CropRequest: Identifiable, Hashable {
        let id = UUID()
        let image: UIImage
        enum Mode { case background, avatar }
        var mode: Mode = .background
        static func == (lhs: CropRequest, rhs: CropRequest) -> Bool { lhs.id == rhs.id }
        func hash(into hasher: inout Hasher) { hasher.combine(id) }
    }
    @State private var showSaved = false
    @State private var saveError: String?
    @State private var showSaveError = false

    private static func draftKey(_ field: String, for clusterID: UUID) -> String {
        "meqr.sharecard.draft.\(field).\(clusterID.uuidString)"
    }

    private static func richTextKey(_ field: String, for clusterID: UUID) -> String {
        "meqr.sharecard.richText.\(field).\(clusterID.uuidString)"
    }

    init(cluster: QRCluster) {
        self.cluster = cluster
        let defaults = UserDefaults.standard
        let storedAspect = defaults.string(forKey: Self.draftKey("aspect", for: cluster.id)).flatMap(ShareCardAspect.init(rawValue:)) ?? .portrait916
        _aspect = State(initialValue: storedAspect)
        _panelStyle = State(initialValue: defaults.string(forKey: Self.draftKey("panelStyle", for: cluster.id)).flatMap(ShareCardPanelStyle.init(rawValue:)) ?? .solid)
        _panelOpacity = State(initialValue: defaults.object(forKey: Self.draftKey("panelOpacity", for: cluster.id)) as? Double ?? 0.6)
        _background = State(initialValue: defaults.string(forKey: Self.draftKey("background", for: cluster.id)).flatMap(ShareCardBackground.init(rawValue:)) ?? .gradient)
        _selectedProfileID = State(initialValue: defaults.string(forKey: Self.draftKey("profile", for: cluster.id)).flatMap(UUID.init(uuidString:)))
        _showTags = State(initialValue: defaults.object(forKey: Self.draftKey("tags", for: cluster.id)) as? Bool ?? true)
        _showPlatformName = State(initialValue: defaults.object(forKey: Self.draftKey("platformName", for: cluster.id)) as? Bool ?? true)
        var restoredLayouts = ShareCardDecorationStore.layouts(for: cluster.id, aspect: storedAspect)
        // 仅把旧版共用布局迁移到上次画幅，其他画幅仍独立初始化。
        let legacyKey = "meqr.sharecard.decorationLayout.\(cluster.id.uuidString)"
        if restoredLayouts.isEmpty, let data = defaults.data(forKey: legacyKey),
           let legacy = try? JSONDecoder().decode([ShareCardDecorationLayout].self, from: data) {
            restoredLayouts = Dictionary(uniqueKeysWithValues: legacy.map { ($0.slot, $0) })
            ShareCardDecorationStore.save(restoredLayouts, for: cluster.id, aspect: storedAspect)
            defaults.removeObject(forKey: legacyKey)
        }
        if restoredLayouts.isEmpty {
            for decoration in cluster.cardDecorations {
                var item = ShareCardDecorationLayout.default(for: decoration.slot)
                item.x = 0.18 + Double(decoration.slot % 3) * 0.12
                item.y = 0.82
                item.scale = storedAspect.isLandscape ? 0.5 : 0.8
                restoredLayouts[decoration.slot] = item
            }
        }
        _layouts = State(initialValue: restoredLayouts)
        let stored = ShareCardBackgroundStore.loadImage(for: cluster.id)
        _customOriginalImage = State(initialValue: stored)
        _customBackgroundImage = State(initialValue: stored.map {
            ShareCardBackgroundStore.cropped($0, for: cluster.id, aspect: storedAspect)
        })
        let avatarOverride = ShareCardAvatarStore.load(for: cluster.id)
        _hasAvatarOverride = State(initialValue: avatarOverride != nil)
        _decodedAvatar = State(initialValue: avatarOverride ?? cluster.avatarImageData.flatMap(UIImage.init(data:)))
        _decodedCardBackground = State(initialValue: cluster.backgroundImageData.flatMap(UIImage.init(data:)))
        let mode = defaults.string(forKey: Self.draftKey("background", for: cluster.id)) ?? "gradient"
        let transformData = defaults.data(forKey: Self.draftKey("transform.\(storedAspect.rawValue).\(mode)", for: cluster.id))
        _backgroundTransform = State(initialValue: transformData.flatMap { try? JSONDecoder().decode(ShareCardBackgroundTransform.self, from: $0) } ?? ShareCardBackgroundTransform())
        let nameKey = Self.richTextKey("name", for: cluster.id)
        let bioKey = Self.richTextKey("bio", for: cluster.id)
        let storedNameRuns = UserDefaults.standard.object(forKey: nameKey) == nil ? nil : (UserDefaults.standard.string(forKey: nameKey).flatMap { ShareCardRichText.runs(from: $0) } ?? [])
        let storedBioRuns = UserDefaults.standard.object(forKey: bioKey) == nil ? nil : (UserDefaults.standard.string(forKey: bioKey).flatMap { ShareCardRichText.runs(from: $0) } ?? [])
        _nameRuns = State(initialValue: storedNameRuns)
        _bioRuns = State(initialValue: storedBioRuns)
        _nameAttr = State(initialValue: ShareCardRichText.nsAttributedString(from: storedNameRuns ?? [ShareCardTextRun(t: cluster.name)]))
        _bioAttr = State(initialValue: ShareCardRichText.nsAttributedString(from: storedBioRuns ?? [ShareCardTextRun(t: cluster.subtitle)]))
    }

    private var transformDraftKey: String { Self.draftKey("transform.\(aspect.rawValue).\(background.rawValue)", for: cluster.id) }

    private func restoreTransform() {
        backgroundTransform = UserDefaults.standard.data(forKey: transformDraftKey).flatMap {
            try? JSONDecoder().decode(ShareCardBackgroundTransform.self, from: $0)
        } ?? ShareCardBackgroundTransform()
    }

    private var profiles: [QRProfile] {
        cluster.profiles.sorted { $0.createdAt < $1.createdAt }
    }

    private var selectedProfile: QRProfile? {
        profiles.first { $0.id == selectedProfileID } ?? profiles.first
    }

    /// 缓存的二维码图；仅在平台选择或卡片换色时重新生成。
    @State private var qrImage: UIImage?

    private func regenerateQR() {
        guard let content = selectedProfile?.qrContent, !content.isEmpty else {
            qrImage = nil
            return
        }
        qrImage = QRCodeGenerator.generate(from: content, foreground: cluster.qrColor, background: .white)
    }

    var body: some View {
        NavigationStack {
            previewArea
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(Color(uiColor: .systemGroupedBackground))
            // 生成器里全是贴纸/背景拖拽手势，禁用 sheet 的下滑关闭，
            // 否则往下拖 QQ 人会把整个页面一起拉下来。
            .interactiveDismissDisabled(true)
            .navigationTitle(L.shareCardTitle)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(L.done) { dismiss() }
                }
            }
            .safeAreaInset(edge: .bottom) {
                // 裁切页全屏展示时不预留保存栏的高度
                if cropRequest == nil { saveBar }
            }
            .overlay(alignment: .top) { if showSaved { Text(L.savedToPhotos).padding().background(.regularMaterial, in: Capsule()).accessibilityAddTraits(.updatesFrequently) } }
            .alert(L.couldNotSave, isPresented: $showSaveError) {
                if permissionDenied {
                    Button(L.shareCardOpenSettings) {
                        if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
                    }
                    Button(L.shareCardLater, role: .cancel) {}
                } else {
                    Button(L.ok, role: .cancel) {}
                }
            } message: {
                Text(permissionDenied ? L.shareCardPermissionRecovery : (saveError ?? L.tryAgain))
            }
            .alert(L.shareCardReadFailed, isPresented: $showReadError) {
                Button(L.shareCardRetry) { if let failedPhoto { readPhoto(failedPhoto, mode: failedPhotoMode) } }
                Button(L.shareCardLater, role: .cancel) {}
            }
            .alert(L.shareCardBlockTitle, isPresented: $showZoneBlockAlert) {
                Button(L.shareCardBlockRestore) {
                    if let slot = blockingSlot { restoreDecoration(slot) }
                }
                Button(L.shareCardBlockKeep) {
                    if let slot = blockingSlot { confirmedBlockSlots.insert(slot) }
                    Task { await exportAndSave() }
                }
            }
            .onAppear {
                regenerateQR(); regenerateBlur()
                if !UserDefaults.standard.bool(forKey: "meqr.sharecard.didShowGuide") {
                    showGuide = true
                    UserDefaults.standard.set(true, forKey: "meqr.sharecard.didShowGuide")
                }
#if DEBUG
                // 无头验收入口：simctl launch 带 -openShareCardAdjust 直接打开调整面板
                if CommandLine.arguments.contains("-openShareCardAdjust") {
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.6) {
                        openAdjustPanel()
                    }
                }
#endif
            }
            .onChange(of: layouts) { _, value in ShareCardDecorationStore.save(value, for: cluster.id, aspect: aspect) }
            .onChange(of: backgroundTransform) { _, value in
                UserDefaults.standard.set(try? JSONEncoder().encode(value), forKey: transformDraftKey)
            }
            .onChange(of: selectedProfileID) { _, value in
                UserDefaults.standard.set(value?.uuidString, forKey: Self.draftKey("profile", for: cluster.id))
                regenerateQR()
            }
            .onChange(of: background) { _, value in
                restoreTransform()
                if (value == .custom && customOriginalImage == nil) || (value == .cardImage && decodedCardBackground == nil) { showBackgroundPicker = true }
                UserDefaults.standard.set(value.rawValue, forKey: Self.draftKey("background", for: cluster.id))
                regenerateBlur()
            }
            .onChange(of: aspect) { old, value in
                // 不同比例的贴纸布局独立保存，手势快照也随画布切换清空。
                liveDecorationLayouts = [:]
                previousDecorationLayouts = [:]
                legalDecorationSlots = []
                dismissedUnsafeSlot = nil
                decorationRevision += 1
                ShareCardDecorationStore.save(layouts, for: cluster.id, aspect: old)
                layouts = ShareCardDecorationStore.layouts(for: cluster.id, aspect: value)
                if layouts.isEmpty {
                    for decoration in cluster.cardDecorations {
                        var item = ShareCardDecorationLayout.default(for: decoration.slot)
                        item.x = 0.18 + Double(decoration.slot % 3) * 0.12
                        item.y = 0.82
                        item.scale = value.isLandscape ? 0.5 : 0.8
                        layouts[decoration.slot] = item
                    }
                }
                restoreTransform()
                UserDefaults.standard.set(value.rawValue, forKey: Self.draftKey("aspect", for: cluster.id))
                if let original = customOriginalImage {
                    customBackgroundImage = ShareCardBackgroundStore.cropped(original, for: cluster.id, aspect: value)
                }
                regenerateBlur()
            }
            .onChange(of: showTags) { _, value in UserDefaults.standard.set(value, forKey: Self.draftKey("tags", for: cluster.id)) }
            .onChange(of: showPlatformName) { _, value in UserDefaults.standard.set(value, forKey: Self.draftKey("platformName", for: cluster.id)) }
            .onChange(of: panelOpacity) { _, value in UserDefaults.standard.set(value, forKey: Self.draftKey("panelOpacity", for: cluster.id)) }
            .onChange(of: panelStyle) { _, value in UserDefaults.standard.set(value.rawValue, forKey: Self.draftKey("panelStyle", for: cluster.id)); regenerateBlur() }
            .onChange(of: backgroundTransform) { _, _ in regenerateBlur() }
            .onChange(of: customBackgroundImage) { _, _ in regenerateBlur() }
            .photosPicker(isPresented: $showBackgroundPicker, selection: $customPhotoItem, matching: .images)
            .photosPicker(isPresented: $showAvatarPicker, selection: $avatarPhotoItem, matching: .images)
            .onChange(of: avatarPhotoItem) { _, item in
                if let item { readPhoto(item, mode: .avatar) }
            }
            .onChange(of: customPhotoItem) { _, item in
                if let item { readPhoto(item, mode: .background) }
            }
            .navigationDestination(item: $cropRequest) { request in cropView(for: request) }
            .sheet(isPresented: $showAdjustPanel) { adjustPanel }
        }
    }

    private var adjustPanel: some View {
        NavigationStack {
            controls
                .overlay(alignment: .top) { statusOverlay }
                .navigationTitle(L.shareCardAdjust)
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .confirmationAction) {
                        Button(L.done) { showAdjustPanel = false }
                    }
                }
        }
        .presentationDetents([.medium, .large])
        // iOS 27 半屏抽屉默认半透明玻璃，底部蓝色保存按钮会透上来，
        // 给面板一个不透明的背景，避免“行在发光”的错觉。
        .presentationBackground(Color(uiColor: .systemGroupedBackground))
    }

    private func cropView(for request: CropRequest) -> some View {
        BackgroundCropView(
            sourceImage: request.image,
            cropAspectRatio: request.mode == .avatar ? 1 : aspect.pixelSize.width / aspect.pixelSize.height,
            avatarMode: request.mode == .avatar,
            initialCrop: request.mode == .background && request.image === customOriginalImage ? ShareCardBackgroundStore.crop(for: cluster.id, aspect: aspect) : nil,
            onCrop: { rect in
                if request.mode == .background {
                    if request.image !== customOriginalImage {
                        for option in ShareCardAspect.allCases { UserDefaults.standard.removeObject(forKey: "meqr.crop.\(cluster.id).\(option.rawValue)") }
                    }
                    ShareCardBackgroundStore.saveCrop(rect, for: cluster.id, aspect: aspect)
                }
            },
            onDone: { cropped in
                if request.mode == .avatar {
                    undoTask?.cancel()
                    undoAvatar = nil
                    ShareCardAvatarStore.save(cropped, for: cluster.id)
                    decodedAvatar = cropped
                    hasAvatarOverride = true
                } else {
                    backgroundTransform = ShareCardBackgroundTransform()
                    background = .custom
                    customOriginalImage = request.image
                    customBackgroundImage = cropped
                    ShareCardBackgroundStore.saveImage(request.image, for: cluster.id)
                }
                cropRequest = nil
            },
            onCancel: { cropRequest = nil }
        )
        .navigationBarBackButtonHidden(true)
        .toolbar(.hidden, for: .navigationBar)
    }

    private func openAdjustPanel(at section: FocusSection? = nil) {
        focusSection = section
        showAdjustPanel = true
    }

    /// 恢复默认头像：暂存旧图，5 秒内可撤销（UX-15）。
    private func resetAvatarWithUndo() {
        undoTask?.cancel()
        undoAvatar = decodedAvatar
        undoTask = Task { @MainActor in
            try? await Task.sleep(for: .seconds(5))
            guard !Task.isCancelled else { return }
            undoAvatar = nil
        }
        ShareCardAvatarStore.delete(for: cluster.id)
        decodedAvatar = cluster.avatarImageData.flatMap(UIImage.init(data:))
        hasAvatarOverride = false
    }

    private var previewArea: some View {
        GeometryReader { geo in
            let design = aspect.pixelSize
            let scale = min(geo.size.width / design.width, geo.size.height / design.height) * 0.96
            let fitted = CGSize(width: design.width * scale, height: design.height * scale)
            ShareCardView(
                cluster: cluster,
                profile: selectedProfile ?? QRProfile(platformType: "custom", qrContent: ""),
                aspect: aspect,
                showTags: showTags,
                qrImage: qrImage,
                decorationLayouts: $layouts,
                canvasOverride: fitted,
                background: background,
                customBackground: customBackgroundImage,
                showPlatformName: showPlatformName,
                backgroundTransform: background == .gradient ? nil : $backgroundTransform,
                panelStyle: panelStyle,
                panelOpacity: panelOpacity,
                blurredBackground: blurredBackground,
                decodedAvatar: decodedAvatar,
                decodedCardBackground: decodedCardBackground,
                nameRuns: nameRuns,
                bioRuns: bioRuns,
                onBackgroundInteraction: backgroundInteraction,
                onDecorationInteraction: decorationInteraction,
                onQRFrame: { rect in
                    guard !hasEmptyEditableText else { return }
                    normalizedQRFrame = CGRect(x: rect.minX / fitted.width, y: rect.minY / fitted.height,
                                               width: rect.width / fitted.width, height: rect.height / fitted.height)
                },
                onZoneFrames: { rects in
                    // 统一存归一化坐标：预览指示器和保存时检测共用一套区域。
                    auxZoneFrames = rects.mapValues {
                        CGRect(x: $0.minX / fitted.width, y: $0.minY / fitted.height,
                               width: $0.width / fitted.width, height: $0.height / fitted.height)
                    }
                },
                onTapAvatar: { showAvatarPicker = true },
                onTapName: { openAdjustPanel(at: .name) },
                onTapBio: { openAdjustPanel(at: .bio) },
                onTapQR: { openAdjustPanel(at: .platform) },
                onTapBackground: { openAdjustPanel(at: .background) },
                onDecorationBegin: { value in
                    if decorationVisibleRatio(value) >= 0.3 { legalDecorationSlots.insert(value.slot) }
                    previousDecorationLayouts[value.slot] = value
                    dismissedUnsafeSlot = nil
                    refreshSelectionDeadline()
                },
                onDecorationUpdate: { value, committed in
                    let isUnsafe = decorationVisibleRatio(value) < 0.3
                    if committed {
                        liveDecorationLayouts[value.slot] = nil
                        if !isUnsafe {
                            legalDecorationSlots.insert(value.slot)
                            dismissedUnsafeSlot = nil
                        }
                        // 不再遮挡时清除「我觉得没问题」，下次保存会重新检测。
                        if let decoration = cluster.cardDecorations.first(where: { $0.slot == value.slot }),
                           let image = CardDecorationImages.image(decoration.imageData),
                           !decorationBlocksZones(value, image: image, in: fitted) {
                            confirmedBlockSlots.remove(value.slot)
                        }
                        return
                    }
                    // 只在跨入/跨出 30% 边界时刷新状态，手势期间不做整卡重渲染。
                    let last = unsafeTracker.last[value.slot]
                    unsafeTracker.last[value.slot] = isUnsafe
                    if last != isUnsafe {
                        if isUnsafe {
                            liveDecorationLayouts[value.slot] = value
                        } else {
                            liveDecorationLayouts[value.slot] = nil
                            legalDecorationSlots.insert(value.slot)
                            dismissedUnsafeSlot = nil
                        }
                    }
                },
                selectedDecorationSlot: selectedSlot,
                onDecorationSelect: { slot in selectDecoration(slot) },
                decorationRevision: decorationRevision
            )
            .overlay {
                // 空文字的编辑占位不参与导出；用静态排版测量真正的二维码保护区。
                if hasEmptyEditableText {
                    staticPreview(size: fitted, onQRFrame: { rect in
                        normalizedQRFrame = CGRect(x: rect.minX / fitted.width, y: rect.minY / fitted.height,
                                                   width: rect.width / fitted.width, height: rect.height / fitted.height)
                    })
                    .hidden()
                }
            }
            .frame(width: geo.size.width, height: geo.size.height)
            .overlay {
                // 内容安全区 indicator：和主界面装饰编辑同款的橙色分区框。
                // 画布在预览区内居中，指示器需要加上画布位移。
                let canvasOffset = CGPoint(x: (geo.size.width - fitted.width) / 2,
                                           y: (geo.size.height - fitted.height) / 2)
                ZStack(alignment: .topLeading) {
                    zoneIndicator(rect: auxZoneFrames[.avatar].map {
                        CGRect(x: $0.minX * fitted.width + canvasOffset.x, y: $0.minY * fitted.height + canvasOffset.y,
                               width: $0.width * fitted.width, height: $0.height * fitted.height)
                    }, label: L.shareZoneAvatar)
                    zoneIndicator(rect: auxZoneFrames[.name].map {
                        CGRect(x: $0.minX * fitted.width + canvasOffset.x, y: $0.minY * fitted.height + canvasOffset.y,
                               width: $0.width * fitted.width, height: $0.height * fitted.height)
                    }, label: L.shareZoneName)
                    zoneIndicator(rect: auxZoneFrames[.bio].map {
                        CGRect(x: $0.minX * fitted.width + canvasOffset.x, y: $0.minY * fitted.height + canvasOffset.y,
                               width: $0.width * fitted.width, height: $0.height * fitted.height)
                    }, label: L.shareZoneBio)
                    zoneIndicator(rect: auxZoneFrames[.tags].map {
                        CGRect(x: $0.minX * fitted.width + canvasOffset.x, y: $0.minY * fitted.height + canvasOffset.y,
                               width: $0.width * fitted.width, height: $0.height * fitted.height)
                    }, label: "Tag")
                    if !normalizedQRFrame.isEmpty {
                        zoneIndicator(rect: CGRect(x: normalizedQRFrame.minX * fitted.width + canvasOffset.x,
                                                   y: normalizedQRFrame.minY * fitted.height + canvasOffset.y,
                                                   width: normalizedQRFrame.width * fitted.width,
                                                   height: normalizedQRFrame.height * fitted.height),
                                      label: "QR")
                    }
                }
                .allowsHitTesting(false)
            }
            .overlay(alignment: .top) { statusOverlay }
            .overlay(alignment: .bottomTrailing) {
                HStack(spacing: 8) {
                    Button { openAdjustPanel() } label: {
                        Label(L.shareCardAdjust, systemImage: "slider.horizontal.3")
                            .font(.system(size: 11, weight: .semibold))
                            .foregroundStyle(.white)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                            .background(.black.opacity(0.45), in: Capsule())
                    }
                    .accessibilityLabel(L.shareCardAdjust)
                    Button { showZoomPreview = true } label: {
                        Image(systemName: "arrow.up.left.and.arrow.down.right")
                            .font(.system(size: 11, weight: .semibold))
                            .foregroundStyle(.white)
                            .padding(7)
                            .background(.black.opacity(0.45), in: Circle())
                    }
                    .accessibilityLabel(L.shareZoom)
                }
                .padding(10)
            }
        }
        .padding(.horizontal, 14)
        .padding(.top, 8)
        .fullScreenCover(isPresented: $showZoomPreview) { zoomPreview }
    }

    /// 全屏放大的预览：双指缩放、单指拖动，右上角关闭。
    private var zoomPreview: some View {
        GeometryReader { geo in
            let design = aspect.pixelSize
            let scale = min(geo.size.width / design.width, geo.size.height / design.height)
            ZoomableView(viewport: geo.size, contentSize: CGSize(width: design.width * scale, height: design.height * scale)) {
                ShareCardView(
                    cluster: cluster,
                    profile: selectedProfile ?? QRProfile(platformType: "custom", qrContent: ""),
                    aspect: aspect,
                    showTags: showTags,
                    qrImage: qrImage,
                    decorationLayouts: nil,
                    canvasOverride: CGSize(width: design.width * scale, height: design.height * scale),
                    background: background,
                    customBackground: customBackgroundImage,
                    showPlatformName: showPlatformName,
                    backgroundTransform: nil,
                    panelStyle: panelStyle,
                    panelOpacity: panelOpacity,
                    blurredBackground: blurredBackground,
                    decodedAvatar: decodedAvatar,
                    decodedCardBackground: decodedCardBackground,
                    nameRuns: nameRuns,
                    bioRuns: bioRuns,
                    layoutSnapshot: layouts,
                    transformSnapshot: backgroundTransform
                )
                .allowsHitTesting(false)
            }
            .frame(width: geo.size.width, height: geo.size.height)
            .overlay(alignment: .topTrailing) {
                Button { showZoomPreview = false } label: {
                    Image(systemName: "xmark")
                        .font(.system(size: 14, weight: .bold))
                        .foregroundStyle(.white)
                        .padding(10)
                        .background(.black.opacity(0.55), in: Circle())
                }
                .accessibilityLabel(L.shareCloseZoom)
                .padding(16)
            }
        }
        .background(Color.black.ignoresSafeArea())
    }

    private var controls: some View {
        ScrollViewReader { proxy in
            Form {
                Section(L.shareCardAspect) {
                    Picker(L.shareCardAspect, selection: $aspect) {
                        ForEach(ShareCardAspect.allCases) { option in
                            Text(option.label).tag(option)
                        }
                    }
                    .pickerStyle(.menu)
                }
                Section(L.shareCardPlatform) {
                    Picker(L.shareCardPlatform, selection: Binding(
                        get: { selectedProfile?.id ?? UUID() },
                        set: { selectedProfileID = $0 }
                    )) {
                        ForEach(profiles) { profile in
                            Text(profile.platformDisplayName).tag(profile.id)
                        }
                    }
                    .pickerStyle(.menu)
                }
                .id(FocusSection.platform)
                Section(L.shareCardAvatar) {
                    // iOS 27 会把表单里的 Button/Menu 都渲染成发光玻璃按钮，
                    // 用普通 HStack 行 + 手势，视觉上和 Picker 行一致。
                    HStack {
                        Text(L.shareCardAvatarChange)
                        Spacer()
                        Image(systemName: "photo.on.rectangle")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                    .contentShape(Rectangle())
                    .onTapGesture { showAvatarPicker = true }
                    if hasAvatarOverride {
                        HStack {
                            Text(L.shareCardAvatarReset).foregroundStyle(.red)
                            Spacer()
                        }
                        .contentShape(Rectangle())
                        .onTapGesture { resetAvatarWithUndo() }
                    }
                }
                Section(L.clusterName) {
                    ShareCardRichToolbar(attributed: nameAttr, selection: nameSelection, textView: { nameBox.view }, lightBackground: ShareCardView.ink(on: cluster.backgroundColorHex) != .white) {
                        syncAndPersist(field: "name", box: nameBox)
                    }
                    ShareCardRichTextEditor(attributed: $nameAttr, selection: $nameSelection, box: nameBox, minHeight: 34) {
                        syncAndPersist(field: "name", box: nameBox)
                    }
                    .frame(minHeight: 100)
                }
                .id(FocusSection.name)
                Section(L.subtitleInfo) {
                    ShareCardRichToolbar(attributed: bioAttr, selection: bioSelection, textView: { bioBox.view }, lightBackground: ShareCardView.ink(on: cluster.backgroundColorHex) != .white) {
                        syncAndPersist(field: "bio", box: bioBox)
                    }
                    ShareCardRichTextEditor(attributed: $bioAttr, selection: $bioSelection, box: bioBox, minHeight: 60) {
                        syncAndPersist(field: "bio", box: bioBox)
                    }
                    .frame(minHeight: 180)
                }
                .id(FocusSection.bio)
                Section(L.shareCardBackground) {
                    Picker(L.shareCardBackground, selection: $background) {
                        ForEach(ShareCardBackground.allCases) { option in
                            Text(option.label + (((option == .custom && customOriginalImage == nil) || (option == .cardImage && decodedCardBackground == nil)) ? " · " + L.shareUnset : "")).tag(option)
                        }
                    }
                    .pickerStyle(.menu)
                    Text(L.shareCardFramingHelp).font(.caption).foregroundStyle(.secondary)
                    if background == .custom || (background == .cardImage && decodedCardBackground == nil) || customOriginalImage != nil {
                        HStack(spacing: 12) {
                            if let customBackgroundImage {
                                Image(uiImage: customBackgroundImage)
                                    .resizable()
                                    .scaledToFill()
                                    .frame(width: 44, height: 44)
                                    .clipShape(RoundedRectangle(cornerRadius: 8))
                            }
                            HStack {
                                Text(customBackgroundImage == nil ? L.shareSelectBackground : L.shareChangeBackground)
                                Spacer()
                                Image(systemName: "chevron.up.chevron.down")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                            .contentShape(Rectangle())
                            .onTapGesture { showBackgroundActions = true }
                            .confirmationDialog(L.shareChangeBackground, isPresented: $showBackgroundActions, titleVisibility: .hidden) {
                                Button(L.sharePickFromLibrary) { showBackgroundPicker = true }
                                if let original = customOriginalImage {
                                    Button(L.shareCropBackground) {
                                        showAdjustPanel = false; cropRequest = CropRequest(image: original)
                                    }
                                    Button(L.shareRemoveBackground, role: .destructive) {
                                        customOriginalImage = nil; customBackgroundImage = nil
                                        ShareCardBackgroundStore.saveImage(nil, for: cluster.id)
                                        background = .gradient
                                    }
                                }
                            }
                        }
                    }
                }
                .id(FocusSection.background)
                Section {
                    Toggle(L.shareCardShowTags, isOn: $showTags).disabled(cluster.tags.isEmpty)
                    if cluster.tags.isEmpty { Text(L.shareNoTags).font(.caption).foregroundStyle(.secondary) }
                    Toggle(L.shareCardShowPlatformName, isOn: $showPlatformName)
                }
                Section(L.shareCardPanelStyle) {
                    Picker(L.shareCardPanelStyle, selection: $panelStyle) {
                        ForEach(ShareCardPanelStyle.allCases) { option in
                            Text(option.label).tag(option)
                        }
                    }
                    .pickerStyle(.segmented)
                    if panelStyle == .glass {
                        HStack {
                            Text(L.shareCardPanelOpacity)
                                .font(.caption)
                                .foregroundStyle(.secondary)

                            Slider(value: $panelOpacity, in: 0.25...0.95, onEditingChanged: { editing in
                                if !editing { UserDefaults.standard.set(panelOpacity, forKey: Self.draftKey("panelOpacity", for: cluster.id)) }
                            })
                        }
                    }
                }
                if cluster.cardDecorations.isEmpty { Section(L.shareCardDecorations) { Text(L.shareNoDecorations).foregroundStyle(.secondary) } }
                if !cluster.cardDecorations.isEmpty {
                    Section {
                        ForEach(cluster.cardDecorations) { decoration in
                            let layout = Binding(
                                get: { layouts[decoration.slot] ?? .default(for: decoration.slot) },
                                set: { layouts[decoration.slot] = $0 }
                            )
                            VStack(alignment: .leading, spacing: 6) {
                                HStack(spacing: 12) {
                                    if let image = CardDecorationImages.image(decoration.imageData) {
                                        Image(uiImage: image)
                                            .resizable()
                                            .scaledToFit()
                                            .frame(width: 32, height: 32)
                                    }
                                    Toggle(L.shareCardShowDecoration, isOn: Binding(
                                        get: { !layout.wrappedValue.hidden },
                                        set: { var value = layout.wrappedValue; value.hidden = !$0; layout.wrappedValue = value }
                                    ))
                                }
                                if !layout.wrappedValue.hidden {
                                    HStack {
                                        Text(L.shareCardDecorationSize)
                                            .font(.caption)
                                            .foregroundStyle(.secondary)

                                        Slider(value: Binding(
                                            get: { layout.wrappedValue.scale },
                                            set: { var value = layout.wrappedValue; value.scale = $0; layout.wrappedValue = value }
                                        ), in: 0.3...2.5, onEditingChanged: { editing in
                                            if !editing { ShareCardDecorationStore.save(layouts, for: cluster.id, aspect: aspect) }
                                        })
                                    }
                                    HStack {
                                        Text(L.shareCardDecorationRotation)
                                            .font(.caption)
                                            .foregroundStyle(.secondary)

                                        Slider(value: Binding(
                                            get: { layout.wrappedValue.rotation },
                                            set: { var value = layout.wrappedValue; value.rotation = $0; layout.wrappedValue = value }
                                        ), in: -180...180, onEditingChanged: { editing in
                                            if !editing { ShareCardDecorationStore.save(layouts, for: cluster.id, aspect: aspect) }
                                        })
                                    }
                                }
                            }
                        }
                    } header: {
                        Text(L.shareCardDecorations)
                    } footer: {
                        Text(L.shareCardDecorationsHint)
                            .font(.caption)
                    }
                }
            }
            // 滚动表单时联动收起键盘，避免键盘挡住下方编辑区
            .scrollDismissesKeyboard(.interactively)
            .onAppear {
                guard let section = focusSection else { return }
                // 等表单布局完成后定位，再唤起富文本输入框。
                DispatchQueue.main.async {
                    proxy.scrollTo(section, anchor: .top)
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) {
                        guard showAdjustPanel, focusSection == section else { return }
                        switch section {
                        case .name: nameBox.view?.becomeFirstResponder()
                        case .bio: bioBox.view?.becomeFirstResponder()
                        case .background, .platform: break
                        }
                    }
                }
            }
        }
    }

    private var saveBar: some View {
        VStack(spacing: 6) {
            if let qrUnavailableReason {
                Text(qrUnavailableReason).font(.caption).foregroundStyle(.secondary)
            }
            Button {
                if let slot = blockingDecorationSlot() {
                    blockingSlot = slot
                    showZoneBlockAlert = true
                } else {
                    Task { await exportAndSave() }
                }
            } label: {
                HStack {
                    if isSaving { ProgressView().tint(.white) }
                    Label(isSaving ? L.shareCardSaving : L.shareCardSave, systemImage: "square.and.arrow.down")
                }
                .font(.headline)
                .frame(maxWidth: .infinity)
                .frame(height: 50)
            }
            .buttonStyle(.borderedProminent)
            .clipShape(Capsule())
            .disabled(isSaving || qrUnavailableReason != nil)
        }
        .padding(.horizontal, 22)
        .padding(.vertical, 10)
        .background(.bar)
    }

    private var qrUnavailableReason: String? {
        guard let content = selectedProfile?.qrContent,
              !content.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return L.shareCardQRMissing }
        return qrImage == nil ? L.shareCardQRFailed : nil
    }

    /// 二维码区域包含白色静区；人物用旋转后的矩形做分离轴检测。
    /// 内容安全区矩形（归一化坐标换算到指定画布）：头像/名称/简介/Tag + 二维码。
    private func zoneRects(in size: CGSize) -> [CGRect] {
        var rects = auxZoneFrames.values.map {
            CGRect(x: $0.minX * size.width, y: $0.minY * size.height,
                   width: $0.width * size.width, height: $0.height * size.height)
        }
        if !normalizedQRFrame.isEmpty {
            rects.append(CGRect(x: normalizedQRFrame.minX * size.width,
                                y: normalizedQRFrame.minY * size.height,
                                width: normalizedQRFrame.width * size.width,
                                height: normalizedQRFrame.height * size.height))
        }
        return rects
    }

    /// 保存时检测：返回第一个压住内容安全区且未被用户确认过的贴纸槽位。
    private func blockingDecorationSlot() -> Int? {
        for decoration in cluster.cardDecorations {
            let layout = layouts[decoration.slot] ?? .default(for: decoration.slot)
            guard !layout.hidden,
                  !confirmedBlockSlots.contains(decoration.slot),
                  let image = CardDecorationImages.image(decoration.imageData),
                  decorationBlocksZones(layout, image: image, in: aspect.pixelSize) else { continue }
            return decoration.slot
        }
        return nil
    }

    /// 贴纸（含旋转包围盒）是否压住任一内容安全区（相交面积超过贴纸 5%）。
    private func decorationBlocksZones(_ layout: ShareCardDecorationLayout, image: UIImage, in size: CGSize) -> Bool {
        let width = size.width * 0.22 * layout.scale
        let height = width * image.size.height / max(1, image.size.width)
        let angle = layout.rotation * .pi / 180
        let boxW = abs(cos(angle)) * width + abs(sin(angle)) * height
        let boxH = abs(sin(angle)) * width + abs(cos(angle)) * height
        let sticker = CGRect(x: layout.x * size.width - boxW / 2,
                             y: layout.y * size.height - boxH / 2,
                             width: boxW, height: boxH)
        let stickerArea = width * height
        guard stickerArea > 0 else { return false }
        for zone in zoneRects(in: size) {
            let intersection = sticker.intersection(zone)
            if !intersection.isNull, intersection.width * intersection.height > stickerArea * 0.05 { return true }
        }
        return false
    }

    // 将旋转矩形逐边裁切到画布，避免用包围盒估算导致旋转时误报。
    private func decorationVisibleRatio(_ layout: ShareCardDecorationLayout) -> Double {
        guard let decoration = cluster.cardDecorations.first(where: { $0.slot == layout.slot }),
              let image = CardDecorationImages.image(decoration.imageData) else { return 1 }
        let canvas = aspect.pixelSize
        let width = canvas.width * 0.22 * layout.scale
        let height = width * image.size.height / max(1, image.size.width)
        guard width > 0, height > 0 else { return 1 }
        let angle = layout.rotation * .pi / 180
        var polygon = [CGPoint(x: -width / 2, y: -height / 2), CGPoint(x: width / 2, y: -height / 2),
                       CGPoint(x: width / 2, y: height / 2), CGPoint(x: -width / 2, y: height / 2)].map {
            CGPoint(x: layout.x * canvas.width + $0.x * cos(angle) - $0.y * sin(angle),
                    y: layout.y * canvas.height + $0.x * sin(angle) + $0.y * cos(angle))
        }
        for edge in 0..<4 {
            let input = polygon
            polygon = []
            guard !input.isEmpty else { return 0 }
            func distance(_ point: CGPoint) -> CGFloat {
                switch edge {
                case 0: return point.x
                case 1: return canvas.width - point.x
                case 2: return point.y
                default: return canvas.height - point.y
                }
            }
            var previous = input.last!
            for point in input {
                let a = distance(previous), b = distance(point)
                if (a >= 0) != (b >= 0) {
                    let t = a / (a - b)
                    polygon.append(CGPoint(x: previous.x + (point.x - previous.x) * t,
                                           y: previous.y + (point.y - previous.y) * t))
                }
                if b >= 0 { polygon.append(point) }
                previous = point
            }
        }
        guard polygon.count >= 3 else { return 0 }
        var area: CGFloat = 0
        for index in polygon.indices {
            let next = polygon[(index + 1) % polygon.count]
            area += polygon[index].x * next.y - next.x * polygon[index].y
        }
        return min(1, Double(abs(area) / (2 * width * height)))
    }

    private var unsafeDecorationSlot: Int? {
        cluster.cardDecorations.compactMap { decoration -> (Int, Double)? in
            let value = liveDecorationLayouts[decoration.slot] ?? layouts[decoration.slot] ?? .default(for: decoration.slot)
            guard !value.hidden else { return nil }
            return (decoration.slot, decorationVisibleRatio(value))
        }.filter { $0.1 < 0.3 }.min { $0.1 < $1.1 }?.0
    }

    private func restoreDecoration(_ slot: Int) {
        var value = previousDecorationLayouts[slot] ?? .default(for: slot)
        if !legalDecorationSlots.contains(slot) || previousDecorationLayouts[slot] == nil {
            value = .default(for: slot)
            value.x = 0.5
            value.y = 0.5
        }
        liveDecorationLayouts = [:]
        layouts[slot] = value
        // 重建手势层，取消仍在进行的变换，防止恢复结果被结束回调覆盖。
        decorationRevision += 1
        dismissedUnsafeSlot = nil
    }

    @ViewBuilder private var statusOverlay: some View {
        VStack(spacing: 8) {
            if let slot = unsafeDecorationSlot, dismissedUnsafeSlot != slot {
                VStack(alignment: .leading, spacing: 8) {
                    HStack(alignment: .top) {
                        Text(L.shareCardDecorationUnsafe)
                            .foregroundStyle(.orange)
                        Button { dismissedUnsafeSlot = slot } label: {
                            Image(systemName: "xmark").frame(width: 44, height: 44)
                        }
                    }
                    Button(L.shareCardReturnPrevPosition) { restoreDecoration(slot) }
                        .foregroundStyle(.orange)
                }
            }
            if showGuide {
                HStack {
                    Text(L.shareCardGuide)
                    Button { showGuide = false } label: { Image(systemName: "xmark").frame(width: 44, height: 44) }
                }
            }
            if (bioRuns?.map(\.t).joined() ?? cluster.subtitle).count > (aspect.isLandscape ? 120 : 240) || cluster.tags.count > 12 { Text(L.shareTooMuch) }
            if backgroundInteracting { Text(L.shareCardFramingHint) }
            if showDecorationHint { Text(L.shareCardDecorationsHint) }
            if isReadingPhoto { HStack { ProgressView(); Text(L.shareCardReading) } }
            if undoAvatar != nil {
                HStack {
                    Text(L.shareCardAvatarRestored)
                    Button(L.shareCardUndo) {
                        guard let image = undoAvatar else { return }
                        undoTask?.cancel()
                        decodedAvatar = image
                        ShareCardAvatarStore.save(image, for: cluster.id)
                        hasAvatarOverride = true
                        undoAvatar = nil
                    }
                }
            }
        }
        .font(.caption)
        .padding(10)
        .background {
            if (unsafeDecorationSlot != nil && dismissedUnsafeSlot != unsafeDecorationSlot) || showGuide || backgroundInteracting || showDecorationHint || isReadingPhoto || undoAvatar != nil {
                RoundedRectangle(cornerRadius: 12).fill(.regularMaterial)
            }
        }
        .padding(8)
    }

    private func backgroundInteraction(_ active: Bool) {
        backgroundHintTask?.cancel()
        withAnimation { backgroundInteracting = true }
        if !active {
            backgroundHintTask = Task { @MainActor in
                try? await Task.sleep(for: .seconds(1))
                guard !Task.isCancelled else { return }
                withAnimation { backgroundInteracting = false }
            }
        }
    }

    /// 单个安全区的橙色指示框（样式对齐主界面装饰编辑器的分区框）。
    @ViewBuilder
    private func zoneIndicator(rect: CGRect?, label: String) -> some View {
        if let rect {
            RoundedRectangle(cornerRadius: 6, style: .continuous)
                .fill(Color.orange.opacity(0.16))
                .overlay(alignment: .topLeading) {
                    Text(label)
                        .font(.system(size: 8, weight: .bold))
                        .foregroundStyle(.orange)
                        .padding(.leading, 7)
                        .padding(.vertical, 3)
                }
                .overlay {
                    RoundedRectangle(cornerRadius: 6, style: .continuous)
                        .stroke(Color.orange.opacity(0.75), lineWidth: 1)
                }
                .frame(width: rect.width, height: rect.height)
                .position(x: rect.midX, y: rect.midY)
        }
    }

    /// 点选贴纸，进入/刷新 2 秒缩放窗口。
    private func selectDecoration(_ slot: Int) {
        selectedSlot = slot
        refreshSelectionDeadline()
    }

    /// 刷新选中窗口的截止时间，时间到自动取消选中。
    private func refreshSelectionDeadline() {
        selectionDeadline = Date().addingTimeInterval(2)
        selectionTask?.cancel()
        selectionTask = Task { @MainActor in
            try? await Task.sleep(for: .seconds(2))
            guard !Task.isCancelled, Date() >= selectionDeadline else { return }
            selectedSlot = nil
        }
    }

    private func decorationInteraction() {
        guard !UserDefaults.standard.bool(forKey: "meqr.sharecard.didShowDecorationHint") else { return }
        UserDefaults.standard.set(true, forKey: "meqr.sharecard.didShowDecorationHint")
        showDecorationHint = true
        Task { @MainActor in
            try? await Task.sleep(for: .seconds(4))
            withAnimation { showDecorationHint = false }
        }
    }

    private var hasEmptyEditableText: Bool {
        (nameRuns?.map(\.t).joined() ?? cluster.name).isEmpty || (bioRuns?.map(\.t).joined() ?? cluster.subtitle).isEmpty
    }

    private func staticPreview(size: CGSize, onQRFrame: ((CGRect) -> Void)? = nil) -> some View {
        ShareCardView(
            cluster: cluster, profile: selectedProfile ?? QRProfile(platformType: "custom", qrContent: ""),
            aspect: aspect, showTags: showTags, qrImage: qrImage, decorationLayouts: nil,
            canvasOverride: size, background: background, customBackground: customBackgroundImage,
            showPlatformName: showPlatformName, backgroundTransform: nil, panelStyle: panelStyle,
            panelOpacity: panelOpacity, blurredBackground: blurredBackground, decodedAvatar: decodedAvatar,
            decodedCardBackground: decodedCardBackground, nameRuns: nameRuns, bioRuns: bioRuns,
            layoutSnapshot: layouts, transformSnapshot: backgroundTransform, onQRFrame: onQRFrame
        )
        .allowsHitTesting(false)
    }

    private func readPhoto(_ item: PhotosPickerItem, mode: CropRequest.Mode) {
        let token = UUID()
        photoToken = token
        isReadingPhoto = true
        failedPhoto = nil
        showReadError = false
        showAdjustPanel = false
        Task { @MainActor in
            defer {
                if photoToken == token {
                    isReadingPhoto = false
                    avatarPhotoItem = nil
                    customPhotoItem = nil
                }
            }
            do {
                // 等抽屉关闭后再推裁切页或显示读取失败，避免弹层相互遮挡。
                try await Task.sleep(for: .milliseconds(350))
                guard photoToken == token else { return }
                guard let data = try await item.loadTransferable(type: Data.self),
                      let image = UIImage(data: data) else { throw ShareCardSaveError.writeFailed }
                guard photoToken == token else { return }
                cropRequest = CropRequest(image: image, mode: mode)
            } catch {
                guard photoToken == token else { return }
                failedPhoto = item
                failedPhotoMode = mode
                showReadError = true
            }
        }
    }

    private func syncAndPersist(field: String, box: ShareCardTextViewBox) {
        guard let view = box.view else { return }
        let runs = ShareCardRichText.runs(from: view.attributedText)
        let json = ShareCardRichText.json(from: runs)
        UserDefaults.standard.set(json, forKey: Self.richTextKey(field, for: cluster.id))
        if field == "name" {
            nameAttr = view.attributedText.copy() as! NSAttributedString
            nameRuns = runs
        } else {
            bioAttr = view.attributedText.copy() as! NSAttributedString
            bioRuns = runs
        }
    }

    private func regenerateBlur() {
        guard panelStyle == .glass else {
            blurredBackground = nil
            return
        }
        blurredBackground = ShareCardBlur.make(
            cluster: cluster, background: background,
            cardImage: decodedCardBackground, customBackground: customBackgroundImage,
            transform: backgroundTransform, canvas: aspect.pixelSize
        )
    }

    private func exportAndSave() async {
        guard let profile = selectedProfile, qrUnavailableReason == nil, !isSaving else { return }
        isSaving = true
        permissionDenied = false
        defer { isSaving = false }
        ShareCardDecorationStore.save(layouts, for: cluster.id, aspect: aspect)
        ShareCardBackgroundStore.saveTransform(backgroundTransform, for: cluster.id)
        let exportBlur = panelStyle == .glass ? ShareCardBlur.make(
            cluster: cluster, background: background,
            cardImage: decodedCardBackground, customBackground: customBackgroundImage,
            transform: backgroundTransform, canvas: aspect.pixelSize
        ) : nil
        let exportView = ShareCardView(
            cluster: cluster,
            profile: profile,
            aspect: aspect,
            showTags: showTags,
            qrImage: qrImage,
            decorationLayouts: nil,
            background: background,
            customBackground: customBackgroundImage,
            showPlatformName: showPlatformName,
            panelStyle: panelStyle,
            panelOpacity: panelOpacity,
            blurredBackground: exportBlur,
            decodedAvatar: decodedAvatar,
            decodedCardBackground: decodedCardBackground,
            nameRuns: nameRuns,
            bioRuns: bioRuns,
            layoutSnapshot: layouts,
            transformSnapshot: backgroundTransform
        )
        let exportSize = aspect.pixelSize
        await Task.yield()
        let renderer = ImageRenderer(content: exportView)
        renderer.proposedSize = ProposedViewSize(exportSize)
        renderer.scale = 1
        guard let image = renderer.uiImage else {
            AppLogger.log("share.export.fail", "render")
            saveError = L.tryAgain
            showSaveError = true
            return
        }
        do {
            try await saveToPhotos(image)
            AppLogger.log("share.export.ok", aspect.rawValue)
            showSaved = true
            UIAccessibility.post(notification: .announcement, argument: L.savedToPhotos)
            Task { @MainActor in
                try? await Task.sleep(for: .seconds(2))
                showSaved = false
            }
        } catch {
            AppLogger.log("share.export.fail", (error as? ShareCardSaveError) == .photoPermissionDenied ? "permission" : "write")
            permissionDenied = (error as? ShareCardSaveError) == .photoPermissionDenied
            saveError = error.localizedDescription
            showSaveError = true
        }
    }

    private func saveToPhotos(_ image: UIImage) async throws {
        let status = PHPhotoLibrary.authorizationStatus(for: .addOnly)
        let granted: Bool
        switch status {
        case .authorized, .limited: granted = true
        case .notDetermined:
            granted = await withCheckedContinuation { continuation in
                PHPhotoLibrary.requestAuthorization(for: .addOnly) { newStatus in
                    continuation.resume(returning: newStatus == .authorized || newStatus == .limited)
                }
            }
        default: granted = false
        }
        guard granted else { throw ShareCardSaveError.photoPermissionDenied }
        try await withCheckedThrowingContinuation { (continuation: CheckedContinuation<Void, Error>) in
            PHPhotoLibrary.shared().performChanges({
                PHAssetChangeRequest.creationRequestForAsset(from: image)
            }) { success, error in
                if let error { continuation.resume(throwing: error) }
                else if success { continuation.resume() }
                else { continuation.resume(throwing: ShareCardSaveError.writeFailed) }
            }
        }
    }

    private enum ShareCardSaveError: LocalizedError, Equatable {
        case photoPermissionDenied
        case writeFailed
        var errorDescription: String? {
            switch self {
            case .photoPermissionDenied: return L.photoPermissionNeeded
            case .writeFailed: return L.tryAgain
            }
        }
    }
}


/// 双指缩放 + 单指拖动的通用容器，用于全屏放大预览。
private struct ZoomableView<Content: View>: View {
    let viewport: CGSize
    let contentSize: CGSize
    @ViewBuilder var content: Content
    @State private var scale: CGFloat = 1
    @State private var lastScale: CGFloat = 1
    @State private var offset: CGSize = .zero
    @State private var lastOffset: CGSize = .zero

    private func clamped(_ value: CGSize) -> CGSize {
        let x = max(0, (contentSize.width * scale - viewport.width) / 2)
        let y = max(0, (contentSize.height * scale - viewport.height) / 2)
        return CGSize(width: min(x, max(-x, value.width)), height: min(y, max(-y, value.height)))
    }

    var body: some View {
        ZStack { content }
            .frame(width: contentSize.width, height: contentSize.height)            .contentShape(Rectangle())
            .scaleEffect(scale)
            .offset(offset)
            .gesture(
                MagnificationGesture()
                    .onChanged { value in
                        scale = min(max(lastScale * value, 1), 6)
                        offset = clamped(offset)
                        if scale <= 1 {
                            offset = .zero
                            lastOffset = .zero
                        }
                    }
                    .onEnded { _ in
                        offset = clamped(offset)
                        lastOffset = offset
                        lastScale = max(scale, 1)
                        if lastScale <= 1 { lastScale = 1 }
                    }
            )
            .onTapGesture(count: 2) {
                withAnimation {
                    scale = scale > 1 ? 1 : 2
                    lastScale = scale
                    offset = .zero
                    lastOffset = .zero
                }
            }
            .simultaneousGesture(
                DragGesture()
                    .onChanged { value in
                        guard scale > 1 else { return }
                        offset = CGSize(width: lastOffset.width + value.translation.width,
                                        height: lastOffset.height + value.translation.height)
                        offset = clamped(offset)
                    }
                    .onEnded { _ in lastOffset = offset }
            )
    }
}


private struct ShareCardQRAnchorKey: PreferenceKey {
    static var defaultValue: Anchor<CGRect>? { nil }
    static func reduce(value: inout Anchor<CGRect>?, nextValue: () -> Anchor<CGRect>?) {
        value = nextValue() ?? value
    }
}

/// 内容安全区（头像/名称/简介/Tag），用于画橙色 indicator。
enum ShareCardZone: Hashable {
    case avatar, name, bio, tags
}

private struct ShareCardZoneAnchorKey: PreferenceKey {
    static var defaultValue: [ShareCardZone: Anchor<CGRect>] { [:] }
    static func reduce(value: inout [ShareCardZone: Anchor<CGRect>], nextValue: () -> [ShareCardZone: Anchor<CGRect>]) {
        value.merge(nextValue()) { _, new in new }
    }
}

/// 贴纸安全区状态的轻量跟踪（引用类型，不触发 SwiftUI 刷新）。
final class DecorationUnsafeTracker {
    var last: [Int: Bool] = [:]
}
