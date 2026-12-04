import SwiftUI

/// Account, properties, Appearance, Language, sync, sample data and sign-out.
struct SettingsView: View {
    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth
    @Environment(SyncService.self) private var sync
    @Environment(\.openURL) private var openURL
    @State private var showAddProperty = false
    @State private var confirmReset = false
    @State private var confirmSignOut = false

    var body: some View {
        Form {
            Section {
                HStack(spacing: 14) {
                    Avatar(name: auth.displayName.isEmpty ? "Me" : auth.displayName, hue: 5, size: 52)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(auth.session?.email ?? "").font(.body.weight(.semibold))
                        Text(verbatim: "\(L.t("household")): \(householdName)")
                            .font(.subheadline)
                            .foregroundStyle(Palette.muted)
                    }
                    Spacer(minLength: 8)
                    StatusBadge(text: auth.isAdmin ? L.t("admin") : L.t("staffMember"), tone: .accent)
                }
                .accessibilityElement(children: .combine)
            }

            Section(L.t("propertiesTitle")) {
                ForEach(store.data.properties) { property in
                    let count = store.data.staff.filter { $0.status == .active && $0.propertyIds.contains(property.id) }.count
                    Label {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(PropertyName.of(property))
                            Text(verbatim: "\(L.t("kind_\(property.kind.rawValue)")) · \(L.plural("staffAtProperty", count))")
                                .font(.footnote)
                                .foregroundStyle(Palette.muted)
                        }
                    } icon: {
                        Image(systemName: Symbols.property(property.kind))
                    }
                }
                if auth.isAdmin {
                    Button { showAddProperty = true } label: {
                        Label(L.t("addProperty"), systemImage: "plus")
                    }
                }
            }

            Section {
                NavigationLink {
                    AppearanceView()
                } label: {
                    LabeledContent {
                        Text(verbatim: "\(L.t(store.preferences.accent.labelKey)) · \(L.t("mode_\(store.preferences.mode.rawValue)"))")
                    } label: {
                        Label(L.t("appearance"), systemImage: "paintpalette")
                    }
                }
                NavigationLink {
                    LanguageView()
                } label: {
                    LabeledContent {
                        Text(AppLanguage.current == .ar ? "العربية" : "English")
                    } label: {
                        Label(L.t("language"), systemImage: "globe")
                    }
                }
            }

            if !auth.isPreview && auth.isAdmin {
                InviteSection()
            }

            if auth.isAdmin {
                RemindersSection()
            }

            if auth.isAdmin {
                Section {
                    NavigationLink {
                        ActivityView()
                    } label: {
                        Label(L.t("activityLog"), systemImage: "clock.arrow.circlepath")
                    }
                }
            }

            if !auth.isPreview {
                Section(L.t("account")) {
                    LabeledContent(L.t("syncStatus"), value: syncStatusText)
                    if store.pendingCount > 0 {
                        Text(L.plural("pendingChanges", store.pendingCount))
                    }
                    Button {
                        Task { await sync.syncNow() }
                    } label: {
                        Label(L.t("syncNow"), systemImage: "arrow.triangle.2.circlepath")
                    }
                    .disabled(sync.status == .syncing)
                }
            } else {
                Section {
                    Button { confirmReset = true } label: {
                        Label(L.t("resetSample"), systemImage: "arrow.counterclockwise")
                    }
                } header: {
                    Text(L.t("sampleData"))
                } footer: {
                    Text(L.t("resetSampleBody"))
                }
            }

            if auth.isAdmin || auth.session?.isPreview == true {
                HouseholdNamesSection()
            }

            Section {
                Button(role: .destructive) { confirmSignOut = true } label: {
                    Label(L.t("signOut"), systemImage: "rectangle.portrait.and.arrow.forward")
                }
            } footer: {
                Text(verbatim: "\(L.t("appName")) \(appVersion)\(auth.isPreview ? " · \(L.t("sampleData"))" : "")")
                    .frame(maxWidth: .infinity)
                    .padding(.top, 12)
            }
        }
        .navigationTitle(L.t("profileTitle"))
        .sheet(isPresented: $showAddProperty) { AddPropertySheet() }
        .confirmationDialog(L.t("resetSample"), isPresented: $confirmReset, titleVisibility: .visible) {
            Button(L.t("resetConfirm"), role: .destructive) { store.resetSampleData() }
        } message: {
            Text(L.t("resetSampleBody"))
        }
        .confirmationDialog(L.t("signOut"), isPresented: $confirmSignOut, titleVisibility: .visible) {
            Button(L.t("signOut"), role: .destructive) { Task { await auth.signOut() } }
        } message: {
            if !auth.isPreview { Text(L.t("signOutNote")) }
        }
    }

    private var householdName: String {
        HouseholdName.display(store.preferences)
    }

    private var syncStatusText: String {
        switch sync.status {
        case .syncing: return L.t("syncing")
        case .failed(let message): return message
        case .idle:
            if let last = sync.lastSyncedAt { return L.t("lastSynced", "time", Fmt.relative(last)) }
            return L.t("notSyncedYet")
        }
    }

    private var appVersion: String {
        Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "0.1"
    }
}

struct AddPropertySheet: View {
    @Environment(HouseholdStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var kind: PropertyKind = .restHouse
    @State private var name = ""

    var body: some View {
        NavigationStack {
            Form {
                Picker(L.t("propertyKind"), selection: $kind) {
                    ForEach(PropertyKind.allCases, id: \.self) { kind in
                        Label(L.t("kind_\(kind.rawValue)"), systemImage: Symbols.property(kind)).tag(kind)
                    }
                }
                // An empty name shows the type in the current language ("Farm" / "المزرعة").
                TextField(L.t("propertyName"), text: $name, prompt: Text(L.t("kind_\(kind.rawValue)")))
            }
            .navigationTitle(L.t("addProperty"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("saveProperty"), onCancel: { dismiss() }) {
                    store.addProperty(name: name, kind: kind)
                    dismiss()
                }
            }
        }
        .presentationDetents([.medium])
    }
}

/// Reminders on this device (local notifications at 9:00 for what Home flags).
private struct RemindersSection: View {
    @Environment(HouseholdStore.self) private var store
    @Environment(AppServices.self) private var services
    @Environment(\.openURL) private var openURL

    var body: some View {
        let notifications = services.notifications
        Section {
            Toggle(isOn: Binding(
                get: { store.preferences.remindersEnabled && notifications.permission != .denied },
                set: { on in setEnabled(on) }
            )) {
                Label(L.t("remindersToggle"), systemImage: "bell.badge")
            }
            if notifications.permission == .denied {
                Text(L.t("remindersDenied")).font(.footnote).foregroundStyle(Palette.warning)
                Button(L.t("openLanguageSettings")) {
                    if let url = URL(string: UIApplication.openSettingsURLString) { openURL(url) }
                }
            }
        } header: {
            Text(L.t("remindersTitle"))
        } footer: {
            Text(L.t("remindersNote"))
        }
        .task { await notifications.refreshPermission() }
    }

    private func setEnabled(_ on: Bool) {
        guard on else {
            store.preferences.remindersEnabled = false
            return
        }
        Task {
            let allowed = await services.notifications.requestPermission()
            store.preferences.remindersEnabled = allowed
        }
    }
}

/// The household's name in English and Arabic (`HouseholdNamesForm` in settings/account.tsx). The
/// Arabic one is used in Arabic text such as the clearance letter, and shown when the app is in Arabic.
private struct HouseholdNamesSection: View {
    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth
    @State private var name = ""
    @State private var nameAr = ""
    @State private var loaded = false
    @State private var saving = false
    @State private var message: String?
    @State private var failed = false

    var body: some View {
        Section {
            TextField(L.t("householdNameLabel"), text: $name, prompt: Text(L.t("ourHome")))
                .textInputAutocapitalization(.words)
            TextField(L.t("householdNameArLabel"), text: $nameAr, prompt: Text(verbatim: "منزلنا"))
                .environment(\.layoutDirection, .rightToLeft)
                .multilineTextAlignment(.leading)
            Button(L.t("save"), action: save)
                .disabled(saving || (name == store.preferences.householdName && nameAr == store.preferences.householdNameAr))
            if let message {
                Text(message).font(.footnote).foregroundStyle(failed ? Palette.warning : Palette.muted)
            }
        } header: {
            Text(L.t("householdNameLabel"))
        } footer: {
            Text(L.t("householdNameArHint"))
        }
        .onAppear {
            guard !loaded else { return }
            loaded = true
            name = store.preferences.householdName
            nameAr = store.preferences.householdNameAr
        }
    }

    private func save() {
        saving = true
        message = nil
        Task {
            defer { saving = false }
            do {
                try await auth.saveHouseholdNames(name: name, nameAr: nameAr)
                name = store.preferences.householdName
                nameAr = store.preferences.householdNameAr
                failed = false
                message = L.t("savedLabel")
            } catch {
                failed = true
                message = error.localizedDescription
            }
        }
    }
}
