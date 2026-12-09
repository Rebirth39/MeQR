import SwiftUI
import SwiftData

struct RecoveryCodeView: View {
    enum Mode {
        case manage(QRCluster)
        case restore
    }

    let mode: Mode
    var onRestored: (UUID) -> Void = { _ in }

    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var context
    @FocusState private var codeFocused: Bool
    @State private var input = ""
    @State private var output = ""
    @State private var status: RecoveryCodeStatus?
    @State private var needsBackup = false
    @State private var pending: PendingRecovery?
    @State private var restoredID: UUID?
    @State private var busy = false
    @State private var preparing = true
    @State private var copied = false
    @State private var message = ""
    @State private var confirmRegenerate = false

    private let teal = Color(hex: "#39C5BB")
    private let rainbow = LinearGradient(colors: ["#39C5BB", "#00A0E9", "#88DD44", "#EE1166", "#FF9900", "#884499"].map { Color(hex: $0) }, startPoint: .leading, endPoint: .trailing)

    private var restoring: Bool {
        if case .restore = mode { return true }
        return false
    }

    var body: some View {
        VStack(spacing: 0) {
            rainbow.frame(height: 3)
            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    header
                    if output.isEmpty {
                        if restoring { restorePage } else { managePage }
                    } else {
                        codePage
                    }
                    if !message.isEmpty {
                        Text(message).font(.footnote).foregroundStyle(.red)
                    }
                }
                .frame(maxWidth: 540, alignment: .leading)
                .padding(.horizontal, 26)
                .padding(.vertical, 22)
                .frame(maxWidth: .infinity)
            }
            VStack(spacing: 14) {
                HStack(spacing: 6) {
                    Capsule().fill(output.isEmpty ? teal : Color.secondary.opacity(0.25))
                        .frame(width: output.isEmpty ? 20 : 6, height: 6)
                    Capsule().fill(output.isEmpty ? Color.secondary.opacity(0.25) : teal)
                        .frame(width: output.isEmpty ? 6 : 20, height: 6)
                }
                .accessibilityHidden(true)
                primaryAction
            }
            .frame(maxWidth: 540)
            .padding(.horizontal, 26)
            .padding(.bottom, 12)
        }
        .background(Color(uiColor: .systemBackground))
        .presentationDetents([.large])
        .presentationDragIndicator(.visible)
        .interactiveDismissDisabled(busy || restoredID != nil)
        .task { await prepare() }
        .confirmationDialog(L.recoveryRegenerate, isPresented: $confirmRegenerate, titleVisibility: .visible) {
            Button(L.recoveryRegenerate, role: .destructive) { issue() }
        } message: {
            Text(L.recoveryRotateWarning)
        }
    }

    private var header: some View {
        HStack(spacing: 12) {
            Image("AboutAppIcon")
                .resizable().scaledToFit()
                .frame(width: 46, height: 46)
                .clipShape(RoundedRectangle(cornerRadius: 11, style: .continuous))
                .accessibilityHidden(true)
            Text("MeQR")
                .font(.system(size: 15, weight: .bold))
            Spacer()
            if restoredID == nil {
                Button(L.close) { dismiss() }
                    .font(.subheadline)
                    .disabled(busy)
            }
        }
    }

    private var managePage: some View {
        VStack(alignment: .leading, spacing: 16) {
            title(L.recoveryTitle)
            if needsBackup {
                Text(L.recoveryBackupNote).foregroundStyle(.secondary)
            }
            if let status, status.exists {
                if let created = status.created {
                    Text(L.recoveryGeneratedAt(Date(timeIntervalSince1970: created).formatted(date: .abbreviated, time: .shortened)))
                        .font(.subheadline.weight(.semibold))
                }
                Text(L.recoveryExistingNote).foregroundStyle(.secondary)
            }
            warning
        }
    }

    private var restorePage: some View {
        VStack(alignment: .leading, spacing: 16) {
            title(L.recoveryRestore)
            if pending != nil {
                Text(L.recoveryResumeNote).foregroundStyle(.secondary)
            } else {
                Text(L.recoveryRestoreNote).foregroundStyle(.secondary)
                TextField("XXXX-XXXX-XXXX-XXXX-XXXX", text: Binding(get: { input }, set: { input = ProfileSync.formatRecoveryCode($0) }))
                    .font(.system(.body, design: .monospaced))
                    .textInputAutocapitalization(.characters)
                    .autocorrectionDisabled()
                    .submitLabel(.go)
                    .accessibilityLabel(L.recoveryTitle)
                    .focused($codeFocused)
                    .padding(14)
                    .background(.quaternary, in: RoundedRectangle(cornerRadius: 12))
                    .disabled(busy || preparing)
                    .onSubmit { if input.count == 24 { restore() } }
            }
        }
    }

    private var codePage: some View {
        VStack(alignment: .leading, spacing: 16) {
            title(restoring ? L.recoveryRestored : L.recoveryTitle)
            if restoring {
                Text(L.recoverySaveNewCode).font(.headline)
            }
            Text(output)
                .font(.system(.title3, design: .monospaced).weight(.bold))
                .lineLimit(1)
                .minimumScaleFactor(0.55)
                .textSelection(.enabled)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 20)
                .padding(.horizontal, 10)
                .background(.quaternary, in: RoundedRectangle(cornerRadius: 14))
                .privacySensitive()
            Button {
                UIPasteboard.general.setItems([["public.utf8-plain-text": output]], options: [.localOnly: true])
                copied = true
            } label: {
                Label(copied ? L.syncCopied : L.syncCopyCode, systemImage: copied ? "checkmark" : "doc.on.doc")
            }
            .buttonStyle(.bordered)
            if let created = status?.created {
                Text(L.recoveryGeneratedAt(Date(timeIntervalSince1970: created).formatted(date: .abbreviated, time: .shortened)))
                    .font(.subheadline.weight(.semibold))
            }
            warning
        }
    }

    private var warning: some View {
        Label(L.recoveryWarning, systemImage: "exclamationmark.shield")
            .font(.subheadline)
            .foregroundStyle(.secondary)
    }

    private func title(_ text: String) -> some View {
        Text(text)
            .font(.system(.largeTitle).weight(.bold))
            .fixedSize(horizontal: false, vertical: true)
            .accessibilityAddTraits(.isHeader)
    }

    private var actionTitle: String {
        if restoredID != nil { return L.done }
        if restoring { return pending == nil ? L.recoveryRestore : L.recoveryResume }
        if !output.isEmpty || status?.exists == true { return L.recoveryRegenerate }
        return needsBackup ? L.recoveryGenerateWithBackup : L.recoveryGenerate
    }

    private var primaryAction: some View {
        Button {
            if let restoredID {
                do {
                    try ProfileSync.finishRecovery()
                    dismiss()
                    onRestored(restoredID)
                } catch { message = error.localizedDescription }
            } else if restoring {
                restore()
            } else if status?.exists == true {
                confirmRegenerate = true
            } else {
                issue()
            }
        } label: {
            Group {
                if busy || preparing { ProgressView().tint(.black) }
                else { Text(actionTitle).font(.headline) }
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 14)
        }
        .buttonStyle(.borderedProminent)
        .tint(teal)
        .foregroundStyle(.black)
        .clipShape(Capsule())
        .disabled(busy || preparing || (restoring && restoredID == nil && pending == nil && input.count != 24))
    }

    private func prepare() async {
        defer { preparing = false }
        do {
            switch mode {
            case .manage(let cluster):
                if let binding = try ProfileSync.binding(cluster.id) {
                    status = try await ProfileSync.recoveryStatus(for: binding)
                } else {
                    needsBackup = true
                }
            case .restore:
                pending = try ProfileSync.pendingRecovery()
            }
        } catch { message = error.localizedDescription }
    }

    private func issue() {
        guard case .manage(let cluster) = mode else { return }
        run {
            defer { needsBackup = (try? ProfileSync.binding(cluster.id)) == nil }
            let issued = try await ProfileSync.issueRecoveryCode(for: cluster, context: context)
            status = RecoveryCodeStatus(exists: true, created: issued.created)
            copied = false
            withAnimation(.easeInOut(duration: 0.2)) { output = ProfileSync.formatRecoveryCode(issued.code) }
        }
    }

    private func restore() {
        guard !preparing, pending != nil || input.count == 24 else { return }
        codeFocused = false
        run {
            defer { pending = try? ProfileSync.pendingRecovery() }
            let result = try await ProfileSync.recover(input, context: context)
            restoredID = result.localID
            input = ""
            withAnimation(.easeInOut(duration: 0.2)) { output = ProfileSync.formatRecoveryCode(result.recoveryCode) }
        }
    }

    private func run(_ operation: @escaping @MainActor () async throws -> Void) {
        guard !busy else { return }
        busy = true
        message = ""
        Task { @MainActor in
            defer { busy = false }
            do { try await operation() }
            catch { message = error.localizedDescription }
        }
    }
}

struct SyncRevokedBanner: View {
    let onRebind: () -> Void

    var body: some View {
        if ProfileSync.revocations.showsBanner {
            HStack(alignment: .top, spacing: 10) {
                Image(systemName: "exclamationmark.triangle.fill")
                    .foregroundStyle(.orange)
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 6) {
                    Text(L.syncRecoveryRevoked).font(.subheadline.weight(.semibold))
                    Button(L.syncRebind, action: onRebind)
                        .font(.subheadline.weight(.semibold))
                        .buttonStyle(.borderless)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                Button {
                    ProfileSync.revocations.dismissBanner()
                } label: {
                    Image(systemName: "xmark").font(.footnote.weight(.semibold))
                        .padding(6)
                }
                .buttonStyle(.borderless)
                .foregroundStyle(.secondary)
                .accessibilityLabel(L.close)
            }
            .padding(12)
            .background(Color(uiColor: .secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 14))
        }
    }
}
