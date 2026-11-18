import SwiftUI
import PhotosUI
import UniformTypeIdentifiers

struct SubmitTicketView: View {
    @Environment(\.dismiss) private var dismiss
    @StateObject private var store = SupportTicketStore.shared

    @State private var title = ""
    @State private var details = ""
    @State private var contact = ""
    @State private var pickedItems: [PhotosPickerItem] = []
    @State private var loadedEvidence: [LoadedEvidence] = []
    @State private var loadingEvidence = false
    @State private var evidenceError: String?
    @State private var evidenceLoadID = UUID()
    @State private var isSubmitting = false
    @State private var errorMessage: String?
    @State private var receipt: TicketSubmissionReceipt?
    // 稳定版（非 beta 构建）：日志与支持码由用户手动选择附带；beta 构建自动附带
    @State private var attachLog = false
    @State private var attachSupportCode = false

    private let maxEvidence = 5
    private let maxTitleLength = 80
    private let maxDescriptionLength = 5000
    private let maxContactLength = 120

    private var draftValid: Bool {
        !title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
            && !details.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
            && title.count <= maxTitleLength
            && details.count <= maxDescriptionLength
            && contact.count <= maxContactLength
    }

    var body: some View {
        NavigationStack {
            Form {
                if let receipt {
                    receiptSection(receipt)
                } else {
                    formSections
                }
            }
            .navigationTitle(L.submitTicket)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(receipt == nil ? L.cancel : L.done) { dismiss() }
                        .disabled(isSubmitting)
                }
                if receipt == nil {
                    ToolbarItem(placement: .confirmationAction) {
                        Button(L.tagReportSubmit) { Task { await submit() } }
                            .disabled(!draftValid || isSubmitting || loadingEvidence)
                            .accessibilityIdentifier("ticket-submit-toolbar-button")
                    }
                }
            }
            .interactiveDismissDisabled(isSubmitting)
            .onChange(of: pickedItems) { _, items in
                Task { await loadEvidence(items) }
            }
            .onChange(of: title) { _, newValue in
                if newValue.count > maxTitleLength { title = String(newValue.prefix(maxTitleLength)) }
            }
            .onChange(of: details) { _, newValue in
                if newValue.count > maxDescriptionLength { details = String(newValue.prefix(maxDescriptionLength)) }
            }
            .onChange(of: contact) { _, newValue in
                if newValue.count > maxContactLength { contact = String(newValue.prefix(maxContactLength)) }
            }
        }
    }

    @ViewBuilder
    private var formSections: some View {
        Section(L.ticketFormTitle) {
            TextField(L.ticketFormTitlePlaceholder, text: $title)
                .accessibilityIdentifier("ticket-submit-title")
            HStack(spacing: 4) {
                Spacer()
                Text("\(title.count)/\(maxTitleLength)")
                    .font(.caption.monospacedDigit())
                    .foregroundStyle(title.count >= maxTitleLength ? .orange : .secondary)
            }
        }

        Section {
            TextField(L.ticketFormDescriptionPlaceholder, text: $details, axis: .vertical)
                .lineLimit(5...12)
                .accessibilityIdentifier("ticket-submit-description")
            HStack(spacing: 4) {
                Spacer()
                Text("\(details.count)/\(maxDescriptionLength)")
                    .font(.caption.monospacedDigit())
                    .foregroundStyle(details.count >= maxDescriptionLength ? .orange : .secondary)
            }
        } header: {
            Text(L.ticketFormDescription)
        } footer: {
            Text(L.ticketFormLimits)
                .font(.footnote)
        }

        Section {
            PhotosPicker(
                selection: $pickedItems,
                maxSelectionCount: maxEvidence,
                matching: .any(of: [.images, .videos])
            ) {
                Label(L.ticketFormAddEvidence, systemImage: "photo.on.rectangle.angled")
            }
            .disabled(isSubmitting || loadingEvidence)
            .accessibilityIdentifier("ticket-submit-evidence-picker")

            if loadingEvidence {
                ProgressView(L.ticketAttachmentLoading)
            } else if !loadedEvidence.isEmpty {
                ForEach(loadedEvidence.indices, id: \.self) { index in
                    let value = loadedEvidence[index]
                    HStack(spacing: 10) {
                        Image(systemName: value.payload.mimeType.hasPrefix("video/") ? "video" : "photo")
                            .foregroundStyle(.secondary)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(value.payload.fileName)
                                .font(.subheadline)
                                .lineLimit(1)
                            Text(ByteCountFormatter.string(fromByteCount: Int64(value.payload.data.count), countStyle: .file))
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                        Spacer()
                        Button(role: .destructive) {
                            removeEvidence(at: index)
                        } label: {
                            Image(systemName: "xmark.circle.fill")
                                .foregroundStyle(.secondary)
                        }
                        .buttonStyle(.borderless)
                        .disabled(isSubmitting)
                        .accessibilityLabel(L.ticketRemoveAttachment)
                    }
                }
            }

            if let evidenceError {
                Text(evidenceError)
                    .font(.footnote)
                    .foregroundStyle(.red)
            }
        } header: {
            Text(L.ticketFormEvidence)
        } footer: {
            Text("\(L.ticketFormEvidenceLimit) · \(loadedEvidence.count)/\(maxEvidence)")
                .font(.footnote)
        }

        Section(L.ticketFormContact) {
            TextField(L.ticketFormContactPlaceholder, text: $contact)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .accessibilityIdentifier("ticket-submit-contact")
        }

        if !BetaBuild.isBeta {
            Section {
                Toggle(L.ticketAttachLog, isOn: $attachLog)
                Toggle(L.ticketAttachCode, isOn: $attachSupportCode)
            } footer: {
                Text(L.ticketAttachFooter)
                    .font(.footnote)
            }
        }

        Section {
            if BetaBuild.isBeta {
                Text(L.submitTicketHint)
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
            if let errorMessage {
                Text(errorMessage)
                    .font(.footnote)
                    .foregroundStyle(.red)
                    .accessibilityIdentifier("ticket-submit-error")
            }
            Button {
                Task { await submit() }
            } label: {
                HStack {
                    Spacer()
                    if isSubmitting {
                        ProgressView()
                        Text(L.ticketFormSubmitting)
                    } else {
                        Text(L.tagReportSubmit)
                            .font(.headline)
                    }
                    Spacer()
                }
            }
            .buttonStyle(.borderedProminent)
            .disabled(!draftValid || isSubmitting || loadingEvidence)
            .accessibilityIdentifier("ticket-submit-button")
        }
    }

    @ViewBuilder
    private func receiptSection(_ receipt: TicketSubmissionReceipt) -> some View {
        Section {
            Label(L.ticketFormSuccess, systemImage: "checkmark.circle.fill")
                .font(.headline)
                .foregroundStyle(.green)
            LabeledContent(L.tagReportTicket, value: receipt.ticketID)
                .textSelection(.enabled)
            if let code = receipt.supportCode, !code.isEmpty {
                LabeledContent(L.supportCode, value: code)
                    .textSelection(.enabled)
            }
        } footer: {
            Text(L.ticketFormSuccessHint)
        }
        .accessibilityIdentifier("ticket-submit-receipt")

        Section {
            Button(L.done) { dismiss() }
                .frame(maxWidth: .infinity)
        }
    }

    @MainActor
    private func loadEvidence(_ items: [PhotosPickerItem]) async {
        let loadID = UUID()
        evidenceLoadID = loadID
        evidenceError = nil
        guard !items.isEmpty else {
            loadingEvidence = false
            loadedEvidence = []
            return
        }
        loadingEvidence = true
        var loaded: [LoadedEvidence] = []
        for item in items.prefix(maxEvidence) {
            let type = item.supportedContentTypes.first
            let mimeType = type?.preferredMIMEType ?? "application/octet-stream"
            guard mimeType.hasPrefix("image/") || mimeType.hasPrefix("video/") else {
                evidenceError = L.ticketAttachmentFailed
                continue
            }
            do {
                let data = try await TicketAttachmentLoader.loadBounded(item: item)
                let extensionName = type?.preferredFilenameExtension ?? (mimeType.hasPrefix("video/") ? "mov" : "jpg")
                loaded.append(LoadedEvidence(
                    item: item,
                    payload: TicketAttachmentPayload(
                        data: data,
                        fileName: "meqr-evidence-\(loaded.count + 1).\(extensionName)",
                        mimeType: mimeType
                    )
                ))
            } catch TicketAttachmentLoader.Error.tooLarge {
                evidenceError = L.ticketAttachmentTooLarge
            } catch {
                evidenceError = L.ticketAttachmentFailed
            }
        }
        guard evidenceLoadID == loadID else { return }
        loadedEvidence = loaded
        loadingEvidence = false
    }

    private func removeEvidence(at index: Int) {
        guard loadedEvidence.indices.contains(index) else { return }
        let item = loadedEvidence[index].item
        loadedEvidence.remove(at: index)
        if let pickerIndex = pickedItems.firstIndex(of: item) {
            pickedItems.remove(at: pickerIndex)
        }
    }

    @MainActor
    private func submit() async {
        guard draftValid, !isSubmitting else { return }
        isSubmitting = true
        errorMessage = nil
        defer { isSubmitting = false }

        let draft = TicketSubmissionDraft(
            title: title.trimmingCharacters(in: .whitespacesAndNewlines),
            description: details.trimmingCharacters(in: .whitespacesAndNewlines),
            contact: contact.trimmingCharacters(in: .whitespacesAndNewlines),
            evidence: loadedEvidence.map(\.payload)
        )
        // beta 构建：按公测约定自动附带日志与支持码；稳定版：由用户手动选择
        let includeLog = BetaBuild.isBeta || attachLog
        let includeCode = BetaBuild.isBeta || attachSupportCode
        let logData = includeLog ? AppLogger.snapshotData() : Data()
        do {
            // Reuse MyTickets' blank support code so the new ticket can be found
            // by code on the website too. If fetching a code fails, the API still
            // accepts the ticket with device_id only.
            let supportCode = includeCode ? (try? await store.obtainBlankCode()) : nil
            let result = try await SupportTicketSubmissionClient.submit(
                draft: draft,
                deviceID: DeviceIdentity.id,
                supportCode: supportCode,
                logData: logData
            )
            store.noteSubmitted(
                requestID: nil,
                ticketID: result.ticketID,
                supportCode: result.supportCode,
                title: draft.title,
                nextCode: result.nextSupportCode
            )
            receipt = result
            await store.refresh(force: true)
        } catch {
            if (error as? SupportTicketSubmissionClient.Failure) == .limited {
                errorMessage = L.tagReportLimited
            } else {
                errorMessage = L.ticketFormFailed
            }
        }
    }

    private struct LoadedEvidence: Identifiable {
        let id = UUID()
        let item: PhotosPickerItem
        let payload: TicketAttachmentPayload
    }
}
