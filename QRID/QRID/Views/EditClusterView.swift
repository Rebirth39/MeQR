import SwiftUI
import PhotosUI
import SwiftData
import WidgetKit

struct EditClusterView: View {
    @Environment(\.modelContext) private var modelContext
    @Environment(\.dismiss) private var dismiss
    @Query(sort: \QRCluster.sortOrder, order: .forward) private var clusters: [QRCluster]

    let cluster: QRCluster

    @State private var name: String = ""
    @State private var subtitle: String = ""
    @State private var textColor: Color = .black
    @State private var backgroundColor: Color = .white
    @State private var qrColor: Color = .black
    @State private var templateStyle: ClusterTemplateStyle = .standard
    @State private var passSubtitle: String = ""
    @State private var tagInput: String = ""
    @State private var tagColorOverrides: [String: CardTagColorOverride] = [:]
    @State private var cornerRadius: Double = 16
    @State private var cardOpacity: Double = 0.7
    @State private var cardGlassEnabled = false
    @State private var cardGlassStrength: Double = 0.5
    @State private var avatarImage: UIImage?
    @State private var avatarPhotosItem: PhotosPickerItem?
    @State private var rawAvatarImage: CroppableImage?
    @State private var backgroundImage: UIImage?
    @State private var rawBackgroundImage: CroppableImage?
    @State private var backgroundPhotosItem: PhotosPickerItem?
    @State private var rhodesBannerImage: UIImage?
    @State private var rawRhodesBannerImage: CroppableImage?
    @State private var rhodesBannerPhotosItem: PhotosPickerItem?
    @State private var cardDecorations: [CardDecoration] = []
    @State private var importingDecoration = false
    @State private var showingAddQR = false
    @State private var editingProfile: QRProfile?
    @State private var widgetProfileIndex: Int = 0
    @State private var widgetUseClusterBackground: Bool = true
    @State private var widgetOpacity: Double = 0.8
    @State private var widgetBackgroundImage: UIImage?
    @State private var widgetUseCustomBackground: Bool = false
    @State private var showingWidgetSettings = false
    @State private var isAppearanceExpanded = false
    @State private var isWidgetExpanded = false
    @State private var isBackgroundExpanded = false
    @State private var saveError: String?
    @State private var showSaveError = false
    @State private var pendingDeletedProfileIDs: Set<UUID> = []
    @State private var isDirty = false
    @State private var isLoading = false
    @State private var showDiscardConfirmation = false

    private var sortedProfiles: [QRProfile] {
        cluster.profiles
            .filter { !pendingDeletedProfileIDs.contains($0.id) }
            .sorted { $0.createdAt < $1.createdAt }
    }

    private struct DirtyFingerprint: Equatable {
        var name: String
        var subtitle: String
        var textColor: Color
        var backgroundColor: Color
        var qrColor: Color
        var templateStyle: ClusterTemplateStyle
        var passSubtitle: String
        var tagInput: String
        var tagColorOverrides: [String: CardTagColorOverride]
        var cornerRadius: Double
        var cardOpacity: Double
        var cardGlassEnabled: Bool
        var cardGlassStrength: Double
        var cardDecorations: [CardDecoration]
        var widgetProfileIndex: Int
        var widgetUseClusterBackground: Bool
        var widgetOpacity: Double
        var widgetUseCustomBackground: Bool
        var pendingDeletedProfileIDs: Set<UUID>
        var profileCount: Int
    }

    private var dirtyFingerprint: DirtyFingerprint {
        DirtyFingerprint(name: name, subtitle: subtitle, textColor: textColor, backgroundColor: backgroundColor,
                         qrColor: qrColor, templateStyle: templateStyle, passSubtitle: passSubtitle, tagInput: tagInput,
                         tagColorOverrides: tagColorOverrides, cornerRadius: cornerRadius, cardOpacity: cardOpacity,
                         cardGlassEnabled: cardGlassEnabled, cardGlassStrength: cardGlassStrength,
                         cardDecorations: cardDecorations, widgetProfileIndex: widgetProfileIndex,
                         widgetUseClusterBackground: widgetUseClusterBackground, widgetOpacity: widgetOpacity,
                         widgetUseCustomBackground: widgetUseCustomBackground,
                         pendingDeletedProfileIDs: pendingDeletedProfileIDs, profileCount: sortedProfiles.count)
    }

    var body: some View {
        NavigationStack {
            Form {
                clusterInfoSection
                CardTagColorEditor(tagInput: $tagInput, colorOverrides: $tagColorOverrides)
                templateSection
                CardDecorationEditor(cluster: decorationPreview, sourceClusterID: cluster.id, persistedCluster: cluster, decorations: $cardDecorations, importing: $importingDecoration)
                appearanceSection
                widgetSection
                backgroundImageSection
                qrCodesSection
            }
            .navigationTitle(L.editCluster)
            .navigationBarTitleDisplayMode(.inline)
            .alert(L.discardChangesTitle, isPresented: $showDiscardConfirmation) {
                Button(L.discardChanges, role: .destructive) { isDirty = false; dismiss() }
                Button(L.keepEditing, role: .cancel) {}
            } message: {
                Text(L.discardChangesMessage)
            }
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(L.cancel) { attemptCancel() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(L.save) { save() }
                        .disabled(name.trimmingCharacters(in: .whitespaces).isEmpty || importingDecoration)
                }
            }
            .onAppear { loadCluster() }
            .interactiveDismissDisabled(isDirty)
            .onChange(of: dirtyFingerprint) { _, _ in markDirty() }
            .onChange(of: avatarPhotosItem) { _, newItem in
                Task {
                    guard let newItem else { return }
                    if let data = try? await newItem.loadTransferable(type: Data.self),
                       let image = QRCodeGenerator.imageForEditing(from: data) {
                        rawAvatarImage = CroppableImage(image: image)
                    }
                }
            }
            .onChange(of: backgroundPhotosItem) { _, newItem in
                Task {
                    guard let newItem else { return }
                    if let data = try? await newItem.loadTransferable(type: Data.self),
                       let image = QRCodeGenerator.imageForEditing(from: data) {
                        rawBackgroundImage = CroppableImage(image: image)
                    }
                }
            }
            .onChange(of: rhodesBannerPhotosItem) { _, newItem in
                Task {
                    guard let newItem else { return }
                    if let data = try? await newItem.loadTransferable(type: Data.self),
                       let image = QRCodeGenerator.imageForEditing(from: data) {
                        rawRhodesBannerImage = CroppableImage(image: image)
                    }
                }
            }
            .fullScreenCover(item: $rawAvatarImage) { item in
                AvatarCropView(
                    sourceImage: item.image,
                    onDone: { cropped in
                        avatarImage = cropped
                        markDirty()
                        rawAvatarImage = nil
                    },
                    onCancel: {
                        rawAvatarImage = nil
                    }
                )
            }
            .fullScreenCover(item: $rawBackgroundImage) { item in
                BackgroundCropView(
                    sourceImage: item.image,
                    cropAspectRatio: nil,
                    onDone: { cropped in
                        backgroundImage = cropped
                        markDirty()
                        rawBackgroundImage = nil
                    },
                    onCancel: {
                        rawBackgroundImage = nil
                    }
                )
            }
            .fullScreenCover(item: $rawRhodesBannerImage) { item in
                BackgroundCropView(
                    sourceImage: item.image,
                    cropAspectRatio: 16.0 / 9.0,
                    onDone: { cropped in
                        rhodesBannerImage = cropped
                        markDirty()
                        rawRhodesBannerImage = nil
                    },
                    onCancel: {
                        rawRhodesBannerImage = nil
                    }
                )
            }
            .sheet(isPresented: $showingAddQR) {
                AddProfileView(addToCluster: cluster)
            }
            .sheet(item: $editingProfile) { profile in
                EditProfileView(profile: profile)
            }
            .sheet(isPresented: $showingWidgetSettings) {
                WidgetSettingsView(
                    cluster: cluster,
                    profiles: sortedProfiles,
                    onDismiss: { loadWidgetSettings() }
                )
            }
            .alert(L.couldNotSave, isPresented: $showSaveError) {
                Button(L.ok, role: .cancel) {}
            } message: {
                Text(saveError ?? L.tryAgain)
            }
        }
    }

    // MARK: - Cluster Info

    private var clusterInfoSection: some View {
        Section(L.clusterInfo) {
            HStack {
                avatarPreview
                    .frame(width: 60, height: 60)
                Spacer()
                PhotosPicker(selection: $avatarPhotosItem, matching: .images) {
                    HStack {
                        Image(systemName: "person.crop.circle.badge.plus")
                        Text(avatarImage == nil ? L.chooseAvatar : L.changeAvatar)
                    }
                }
            }

            TextField(L.clusterName, text: $name)
                .textInputAutocapitalization(.words)

            TextField(L.subtitleInfo, text: $subtitle, axis: .vertical)
                .lineLimit(1...3)

            CardTagInputView(text: $tagInput, colorOverrides: $tagColorOverrides)
        }
    }

    // MARK: - Appearance

    private var templateSection: some View {
        Section {
            TemplateStyleSelector(selection: $templateStyle)

            templatePreview

            Text(L.templateHint)
                .font(.caption)
                .foregroundStyle(.secondary)

            if templateStyle == .rhodesPass {
                TextField(L.passSubtitleLabel, text: $passSubtitle)
                    .onChange(of: passSubtitle) { _, newValue in
                        let limited = HalfWidthLimiter.limited(newValue, maxUnits: 20, flattenNewlines: true)
                        if limited != newValue {
                            passSubtitle = limited
                        }
                    }

                Text(L.passSubtitleHint)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        } header: {
            Text(L.cardTemplate)
        }
    }

    private var templatePreview: some View {
        ClusterTemplatePreview(
            templateStyle: templateStyle,
            backgroundColor: backgroundColor,
            textColor: textColor,
            qrColor: qrColor
        ) {
            avatarPreview
        }
    }

    private var appearanceSection: some View {
        Section {
            DisclosureGroup(L.appearance, isExpanded: $isAppearanceExpanded) {
                ColorPicker(L.textColor, selection: $textColor)
                ColorPicker(L.backgroundColor, selection: $backgroundColor)
                ColorPicker(L.qrCodeColor, selection: $qrColor)

                VStack(alignment: .leading, spacing: 8) {
                    Text("\(L.cornerRadius): \(Int(cornerRadius))")
                        .font(.subheadline)
                    Slider(value: $cornerRadius, in: 0...40, step: 1)
                }

                VStack(alignment: .leading, spacing: 8) {
                    Text("\(L.cardOpacity): \(Int(cardOpacity * 100))%")
                        .font(.subheadline)
                    Slider(value: $cardOpacity, in: 0.2...1.0, step: 0.05)
                        .accessibilityLabel(L.cardOpacity)
                        .accessibilityIdentifier("card-opacity")
                }

                Toggle(L.cardGlassEffect, isOn: $cardGlassEnabled)
                    .accessibilityIdentifier("card-glass-enabled")

                if cardGlassEnabled {
                    VStack(alignment: .leading, spacing: 8) {
                        Text("\(L.cardGlassStrength): \(Int((cardGlassStrength * 100).rounded()))%")
                            .font(.subheadline)
                        Slider(value: $cardGlassStrength, in: 0...1, step: 0.05)
                            .accessibilityLabel(L.cardGlassStrength)
                            .accessibilityIdentifier("card-glass-strength")
                    }
                }
            }
        }
    }

    private var widgetSection: some View {
        Section {
            DisclosureGroup(L.widgetSettings, isExpanded: $isWidgetExpanded) {
                widgetPreview

                Button {
                    showingWidgetSettings = true
                } label: {
                    HStack {
                        Text(L.widgetSettings)
                        Spacer()
                        Image(systemName: "chevron.right")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }
            }
        }
    }

    private var widgetPreview: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(L.widgetPreview)
                .font(.subheadline)
                .foregroundStyle(.secondary)

            // Small widget preview
            HStack(spacing: 12) {
                widgetPreviewCard(size: .systemSmall, width: 80, height: 80)
                widgetPreviewCard(size: .systemMedium, width: 160, height: 80)
            }

            widgetPreviewCard(size: .systemLarge, width: 160, height: 160)
        }
        .padding(.top, 8)
    }

    private func widgetPreviewCard(size: WidgetFamily, width: CGFloat, height: CGFloat) -> some View {
        let bgColor = widgetUseClusterBackground ? backgroundColor : Color.white
        let opacity = widgetOpacity

        return ZStack {
            if widgetUseCustomBackground, let image = widgetBackgroundImage {
                Image(uiImage: image)
                    .resizable()
                    .scaledToFill()
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .clipped()
                    .opacity(opacity)
            } else {
                RoundedRectangle(cornerRadius: 12)
                    .fill(bgColor.opacity(opacity))
            }

            if size == .systemSmall {
                VStack(alignment: .leading, spacing: 4) {
                    avatarPreview
                        .frame(width: 24, height: 24)
                    Text(name.isEmpty ? L.preview : name)
                        .font(.system(size: 10, weight: .semibold))
                        .foregroundStyle(textColor)
                        .lineLimit(1)
                }
                .padding(6)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            } else if size == .systemMedium {
                HStack(spacing: 8) {
                    VStack(alignment: .leading, spacing: 4) {
                        avatarPreview
                            .frame(width: 28, height: 28)
                        Text(name.isEmpty ? L.preview : name)
                            .font(.system(size: 11, weight: .semibold))
                            .foregroundStyle(textColor)
                            .lineLimit(1)
                    }
                    Spacer()
                    Image(systemName: "qrcode")
                        .font(.system(size: 28))
                        .foregroundStyle(textColor.opacity(0.5))
                }
                .padding(8)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                VStack(alignment: .leading, spacing: 8) {
                    HStack(spacing: 6) {
                        avatarPreview
                            .frame(width: 32, height: 32)
                        Text(name.isEmpty ? L.preview : name)
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(textColor)
                    }
                    Image(systemName: "qrcode")
                        .font(.system(size: 48))
                        .foregroundStyle(textColor.opacity(0.5))
                }
                .padding(10)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            }
        }
        .frame(width: width, height: height)
        .clipShape(RoundedRectangle(cornerRadius: 12))
        .overlay(
            RoundedRectangle(cornerRadius: 12)
                .stroke(Color.gray.opacity(0.2), lineWidth: 1)
        )
    }

    private var backgroundImageSection: some View {
        Section {
            DisclosureGroup(L.backgroundImage, isExpanded: $isBackgroundExpanded) {
                PhotosPicker(selection: $backgroundPhotosItem, matching: .images) {
                    Label(backgroundImage == nil ? L.backgroundImage : L.changeBackgroundImage, systemImage: "photo")
                }

                if backgroundImage != nil {
                    Button(L.removeBackgroundImage) {
                        backgroundImage = nil
                        backgroundPhotosItem = nil
                        markDirty()
                    }
                    .foregroundStyle(.red)
                }

                if templateStyle == .rhodesPass {
                    PhotosPicker(selection: $rhodesBannerPhotosItem, matching: .images) {
                        Label(rhodesBannerImage == nil ? L.passBannerImage : L.changePassBannerImage, systemImage: "rectangle")
                    }

                    Text(L.passBannerHint)
                        .font(.caption)
                        .foregroundStyle(.secondary)

                    if rhodesBannerImage != nil {
                        Button(L.removePassBanner) {
                            rhodesBannerImage = nil
                            rhodesBannerPhotosItem = nil
                            markDirty()
                        }
                        .foregroundStyle(.red)
                    }
                }
            }
        }
    }

    // MARK: - QR Codes List

    private var qrCodesSection: some View {
        Section {
            ForEach(sortedProfiles) { profile in
                Button {
                    editingProfile = profile
                } label: {
                    HStack {
                        Image(systemName: profile.platform.iconName)
                            .foregroundStyle(profile.foregroundColor)
                            .frame(width: 24)
                        Text(profile.platformDisplayName)
                        Spacer()
                        Text(profile.qrContent)
                            .font(.caption)
                            .foregroundStyle(.secondary)
                            .lineLimit(1)
                        Image(systemName: "chevron.right")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }
            }
            .onDelete { indexSet in
                deleteProfiles(at: indexSet)
            }

            Button {
                showingAddQR = true
            } label: {
                Label(L.addQRToCluster, systemImage: "plus.circle.fill")
            }
        } header: {
            Text(L.qrCodesInCluster)
        }
    }

    // MARK: - Avatar Preview

    @ViewBuilder
    private var avatarPreview: some View {
        if let image = avatarImage {
            Image(uiImage: image)
                .resizable()
                .scaledToFill()
                .clipShape(Circle())
        } else {
            ZStack {
                Circle()
                    .fill(Color.primary.opacity(0.1))
                Image(systemName: "person.fill")
                    .font(.system(size: 24))
                    .foregroundStyle(.secondary)
            }
        }
    }

    // MARK: - Actions

    private func markDirty() {
        if !isLoading { isDirty = true }
    }

    private var decorationPreview: QRCluster {
        let draft = QRCluster(
            name: name, subtitle: subtitle,
            avatarImageData: avatarImage?.pngData(),
            backgroundColorHex: backgroundColor.toHex() ?? "#FFFFFF",
            textColorHex: textColor.toHex(), qrColorHex: qrColor.toHex(),
            templateStyleRawValue: templateStyle.rawValue,
            rhodesBannerImageData: rhodesBannerImage?.pngData(),
            passSubtitle: passSubtitle, tagListRawValue: tagInput,
            tagColorOverridesRawValue: CardTagColorPalette.rawValue(from: tagColorOverrides, tags: CardTagLimiter.tags(from: tagInput, overrides: tagColorOverrides)),
            cornerRadius: cornerRadius, cardOpacity: cardOpacity,
            cardGlassEnabled: cardGlassEnabled, cardGlassStrength: cardGlassStrength
        )
        draft.cardDecorations = cardDecorations
        return draft
    }

    private func attemptCancel() {
        if isDirty { showDiscardConfirmation = true } else { dismiss() }
    }

    private func loadCluster() {
        isLoading = true
        name = cluster.name
        subtitle = cluster.subtitle
        textColor = cluster.textColor
        backgroundColor = cluster.backgroundColor
        qrColor = cluster.qrColor
        templateStyle = cluster.templateStyle
        passSubtitle = cluster.passSubtitle ?? ""
        cluster.migrateTagReferences()
        tagInput = cluster.tags.joined(separator: "\n")
        tagColorOverrides = cluster.tagColorOverrides
        cornerRadius = cluster.cornerRadius
        cardOpacity = cluster.cardOpacity ?? 0.7
        cardGlassEnabled = cluster.cardGlassEnabled ?? false
        cardGlassStrength = cluster.resolvedCardGlassStrength
        cardDecorations = cluster.cardDecorations
        if let data = cluster.avatarImageData {
            avatarImage = UIImage(data: data)
        }
        if let data = cluster.backgroundImageData {
            backgroundImage = UIImage(data: data)
        }
        if let data = cluster.rhodesBannerImageData {
            rhodesBannerImage = UIImage(data: data)
        }
        widgetProfileIndex = cluster.widgetProfileIndex ?? 0
        widgetUseClusterBackground = cluster.widgetUseClusterBackground ?? true
        widgetOpacity = cluster.widgetOpacity ?? 0.8
        if let data = cluster.widgetBackgroundImageData {
            widgetBackgroundImage = UIImage(data: data)
            widgetUseCustomBackground = true
        }
        isDirty = false
        DispatchQueue.main.async { isLoading = false; isDirty = false }
    }

    private func save() {
        let remainingProfiles = sortedProfiles
        // Deleting every QR deletes the card, subject to the same sync guard as the home screen.
        if remainingProfiles.isEmpty {
            do {
                if try ProfileSync.binding(cluster.id) != nil {
                    saveError = L.deleteStopSyncFirst
                    showSaveError = true
                    return
                }
            } catch {
                saveError = error.localizedDescription
                showSaveError = true
                return
            }
        }
        cluster.name = name.trimmingCharacters(in: .whitespaces)
        cluster.subtitle = subtitle.trimmingCharacters(in: .whitespaces)
        cluster.avatarImageData = avatarImage?.jpegData(compressionQuality: 0.9)
        cluster.backgroundImageData = backgroundImage?.jpegData(compressionQuality: 0.9)
        cluster.rhodesBannerImageData = rhodesBannerImage?.jpegData(compressionQuality: 0.9)
        cluster.textColorHex = textColor.toHex() ?? "#000000"
        cluster.backgroundColorHex = backgroundColor.toHex() ?? "#FFFFFF"
        cluster.qrColorHex = qrColor.toHex() ?? "#000000"
        cluster.templateStyle = templateStyle
        cluster.passSubtitle = HalfWidthLimiter.limited(passSubtitle, maxUnits: 20, flattenNewlines: true)
        cluster.setTags(CardTagLimiter.tags(from: tagInput, overrides: tagColorOverrides), overrides: tagColorOverrides)
        cluster.cornerRadius = cornerRadius
        cluster.cardOpacity = cardOpacity
        cluster.cardGlassEnabled = cardGlassEnabled
        cluster.cardGlassStrength = cardGlassStrength
        cluster.cardDecorations = cardDecorations

        let newQRColorHex = cluster.qrColorHex ?? "#000000"
        for profile in sortedProfiles {
            profile.foregroundColorHex = newQRColorHex
            profile.captureClusterFallback(from: cluster)
        }
        cluster.widgetProfileIndex = widgetProfileIndex
        cluster.widgetUseClusterBackground = widgetUseClusterBackground
        cluster.widgetOpacity = widgetOpacity
        cluster.widgetBackgroundImageData = widgetUseCustomBackground ? resizedWidgetImageData(from: widgetBackgroundImage) : nil
        let profilesToDelete = cluster.profiles.filter { pendingDeletedProfileIDs.contains($0.id) }
        cluster.profiles = remainingProfiles
        for profile in profilesToDelete {
            modelContext.delete(profile)
        }
        if remainingProfiles.isEmpty {
            modelContext.delete(cluster)
        }
        do {
            try modelContext.save()
            let persistedClusters = try modelContext.fetch(FetchDescriptor<QRCluster>(
                sortBy: [SortDescriptor(\.sortOrder, order: .forward)]
            ))
            WidgetDataHelper.sync(clusters: persistedClusters)
            BackupManager.writeAutoBackup(clusters: persistedClusters)
            dismiss()
        } catch {
            modelContext.rollback()
            saveError = error.localizedDescription
            showSaveError = true
        }
    }

    private func loadWidgetSettings() {
        widgetProfileIndex = cluster.widgetProfileIndex ?? 0
        widgetUseClusterBackground = cluster.widgetUseClusterBackground ?? true
        widgetOpacity = cluster.widgetOpacity ?? 0.8
        if let data = cluster.widgetBackgroundImageData {
            widgetBackgroundImage = UIImage(data: data)
            widgetUseCustomBackground = true
        } else {
            widgetBackgroundImage = nil
            widgetUseCustomBackground = false
        }
        cluster.widgetTextColorHex = cluster.widgetTextColorHex ?? cluster.textColorHex ?? "#000000"
    }

    private func resizedWidgetImageData(from image: UIImage?) -> Data? {
        guard let image = image else { return nil }
        let maxDimension: CGFloat = 400
        let size = image.size
        if size.width <= maxDimension && size.height <= maxDimension {
            return image.jpegData(compressionQuality: 0.7)
        }
        let ratio = min(maxDimension / size.width, maxDimension / size.height)
        let newSize = CGSize(width: size.width * ratio, height: size.height * ratio)
        let renderer = UIGraphicsImageRenderer(size: newSize)
        let resized = renderer.image { _ in
            image.draw(in: CGRect(origin: .zero, size: newSize))
        }
        return resized.jpegData(compressionQuality: 0.7)
    }

    private func deleteProfiles(at offsets: IndexSet) {
        let profiles = sortedProfiles
        let widgetProfileID = profiles[safe: widgetProfileIndex]?.id
        pendingDeletedProfileIDs.formUnion(offsets.compactMap { profiles[safe: $0]?.id })
        widgetProfileIndex = sortedProfiles.firstIndex(where: { $0.id == widgetProfileID }) ?? 0
    }
}
