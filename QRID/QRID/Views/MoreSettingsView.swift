import SwiftUI
import SwiftData

struct MoreSettingsView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.appSettings) private var settings
    @AppStorage(OnboardingStorage.completionKey) private var hasCompletedOnboarding = true
    @StateObject private var ticketStore = SupportTicketStore.shared
    @State private var isLoadingPassCode = true

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    if let code = ticketStore.blankCode {
                        LabeledContent(L.supportCode, value: code)
                            .textSelection(.enabled)
                    } else {
                        LabeledContent(L.supportCode) {
                            if isLoadingPassCode {
                                ProgressView()
                            } else {
                                Button(L.retry) { Task { await loadPassCode() } }
                                    .buttonStyle(.borderless)
                            }
                        }
                    }
                } footer: {
                    Text(L.blankCodeFooter)
                }

                Section {
                    NavigationLink {
                        LanguageSettingsView()
                    } label: {
                        HStack {
                            Label(L.languageSelection, systemImage: "globe")
                            Spacer()
                            Text(settings.selectedLanguage.displayName)
                                .foregroundStyle(.secondary)
                        }
                    }
                    NavigationLink {
                        AppearanceSettingsView()
                    } label: {
                        HStack {
                            Label(L.appearance, systemImage: "circle.lefthalf.filled")
                            Spacer()
                            Text(settings.selectedTheme.displayName)
                                .foregroundStyle(.secondary)
                        }
                    }
                } footer: {
                    Text(L.languageRestartNotice)
                        .font(.footnote)
                }

                Section {
                    NavigationLink { MyTicketsView() } label: {
                        Label(L.myTickets, systemImage: "ticket")
                    }
                    NavigationLink { ProfileSyncView() } label: {
                        Label(L.syncTitle, systemImage: "arrow.triangle.2.circlepath")
                    }
                    NavigationLink { RecoveryCodeSettingsView() } label: {
                        Label(L.recoveryTitle, systemImage: "key.fill")
                    }
                    NavigationLink { AnnouncementHistoryView() } label: {
                        Label(L.announcementHistory, systemImage: "bell.and.waves.left.and.right")
                    }
                    Button {
                        hasCompletedOnboarding = false
                        dismiss()
                    } label: {
                        Label(OnboardingCopy.replayGuide, systemImage: "sparkles.rectangle.stack")
                    }

                    NavigationLink {
                        AboutView()
                    } label: {
                        Label(L.aboutSoftware, systemImage: "info.circle")
                    }
                }
            }
            .navigationTitle(L.moreSettings)
            .navigationBarTitleDisplayMode(.inline)
            .task { await loadPassCode() }
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(L.done) { dismiss() }
                }
            }
        }
    }

    private func loadPassCode() async {
        isLoadingPassCode = true
        await ticketStore.ensureBlankCode()
        isLoadingPassCode = false
    }
}

struct AnnouncementHistoryView: View {
    @EnvironmentObject private var manager: AnnouncementManager
    var body: some View {
        List(manager.history) { item in
            Link(destination: item.url) {
                VStack(alignment: .leading, spacing: 5) { Text(item.localizedTitle).font(.headline); Text(item.localizedSummary).font(.subheadline).foregroundStyle(.secondary) }
            }
        }.navigationTitle(L.announcementHistory).navigationBarTitleDisplayMode(.inline)
    }
}

struct LanguageSettingsView: View {
    @Environment(\.appSettings) private var settings
    @State private var selectedLanguage: AppLanguage

    init() {
        _selectedLanguage = State(initialValue: AppSettings.shared.selectedLanguage)
    }

    var body: some View {
        List {
            Section {
                ForEach(AppLanguage.allCases) { language in
                    Button {
                        selectedLanguage = language
                        settings.selectedLanguage = language
                    } label: {
                        HStack {
                            Text(language.displayName)
                                .foregroundStyle(.primary)
                            Spacer()
                            if selectedLanguage == language {
                                Image(systemName: "checkmark")
                                    .foregroundStyle(.tint)
                            }
                        }
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                }
            } footer: {
                Text(L.languageRestartNotice)
                    .font(.footnote)
            }
        }
        .navigationTitle(L.languageSelection)
        .navigationBarTitleDisplayMode(.inline)
        .onAppear {
            selectedLanguage = settings.selectedLanguage
        }
    }
}

struct AppearanceSettingsView: View {
    @Environment(\.appSettings) private var settings
    @State private var selectedTheme: AppTheme

    init() {
        _selectedTheme = State(initialValue: AppSettings.shared.selectedTheme)
    }

    var body: some View {
        List {
            Section {
                ForEach(AppTheme.allCases) { theme in
                    Button {
                        selectedTheme = theme
                        settings.selectedTheme = theme
                    } label: {
                        HStack {
                            Text(theme.displayName)
                                .foregroundStyle(.primary)
                            Spacer()
                            if selectedTheme == theme {
                                Image(systemName: "checkmark")
                                    .foregroundStyle(.tint)
                            }
                        }
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                }
            }
        }
        .navigationTitle(L.appearance)
        .navigationBarTitleDisplayMode(.inline)
        .onAppear {
            selectedTheme = settings.selectedTheme
        }
    }
}


/// 引继码独立入口（自多设备同步页迁出）：恢复入口 + 各卡片的管理入口。
struct RecoveryCodeSettingsView: View {
    @Query(sort: \QRCluster.sortOrder) private var clusters: [QRCluster]
    @State private var managingCard: QRCluster?
    @State private var showRestore = false

    var body: some View {
        Form {
            Section {
                Button { showRestore = true } label: {
                    Label(L.recoveryRestore, systemImage: "arrow.counterclockwise")
                }
            } footer: {
                Text(L.recoveryRestoreNote).font(.footnote)
            }
            if !clusters.isEmpty {
                Section {
                    ForEach(clusters) { c in
                        Button { managingCard = c } label: {
                            HStack {
                                Text(c.name).foregroundStyle(.primary)
                                Spacer()
                                Image(systemName: "chevron.right").font(.footnote).foregroundStyle(.secondary)
                            }
                        }
                    }
                } header: {
                    Text(L.recoveryManageSection)
                } footer: {
                    Text(L.recoveryExistingNote).font(.footnote)
                }
            }
        }
        .navigationTitle(L.recoveryTitle)
        .navigationBarTitleDisplayMode(.inline)
        .sheet(item: $managingCard) { card in RecoveryCodeView(mode: .manage(card)) }
        .sheet(isPresented: $showRestore) { RecoveryCodeView(mode: .restore) { _ in } }
    }
}
