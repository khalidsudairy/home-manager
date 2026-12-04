import SwiftUI

/// First Admin sign-in: create a household (`create_household`) or join one with an invite
/// code (`accept_invite`).
struct HouseholdSetupView: View {
    let email: String

    @Environment(AuthService.self) private var auth
    @Environment(\.accent) private var accent

    @State private var joining = false
    @State private var householdName = ""
    @State private var yourName = ""
    @State private var inviteCode = ""
    @State private var error: String?
    @State private var busy = false

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Text(verbatim: "\(L.t("setupHouseholdBody"))\n\(email)")
                        .foregroundStyle(Palette.muted)
                }
                Section {
                    Picker(L.t("setupHousehold"), selection: $joining) {
                        Text(L.t("continueLabel")).tag(false)
                        Text(L.t("joinWithCode")).tag(true)
                    }
                    .pickerStyle(.segmented)
                    .listRowBackground(Color.clear)
                }
                Section {
                    TextField(L.t("yourName"), text: $yourName)
                        .textContentType(.name)
                    if joining {
                        TextField(L.t("inviteCodeLabel"), text: $inviteCode)
                            .textInputAutocapitalization(.never)
                            .autocorrectionDisabled()
                    } else {
                        TextField(L.t("householdNameLabel"), text: $householdName, prompt: Text(L.t("ourHome")))
                    }
                } footer: {
                    if let error {
                        Text(error).foregroundStyle(Palette.danger)
                    }
                }
                Section {
                    Button(action: submit) {
                        HStack {
                            if busy { ProgressView() }
                            Text(joining ? L.t("joinWithCode") : L.t("continueLabel"))
                                .frame(maxWidth: .infinity)
                        }
                    }
                    .primaryActionStyle(accent)
                    .disabled(busy || yourName.trimmingCharacters(in: .whitespaces).isEmpty || (joining && inviteCode.isEmpty))
                    .listRowBackground(Color.clear)
                }
            }
            .navigationTitle(L.t("setupHousehold"))
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(L.t("signOut")) {
                        Task { await auth.cancelHouseholdSetup() }
                    }
                }
            }
        }
    }

    private func submit() {
        error = nil
        busy = true
        Task {
            defer { busy = false }
            do {
                let name = yourName.trimmingCharacters(in: .whitespaces)
                if joining {
                    try await auth.acceptInvite(code: inviteCode, memberName: name)
                } else {
                    let household = householdName.trimmingCharacters(in: .whitespaces)
                    try await auth.createHousehold(name: household.isEmpty ? L.t("ourHome") : household, adminName: name)
                }
            } catch {
                self.error = error.localizedDescription
            }
        }
    }
}
