import SwiftUI

/// Admin sign-in (email + password) and Staff sign-in (username + 6-digit PIN).
struct SignInView: View {
    enum Mode: String, CaseIterable, Identifiable {
        case admin, staff
        var id: String { rawValue }
    }

    @Environment(AuthService.self) private var auth
    @Environment(\.accent) private var accent
    @Environment(\.openURL) private var openURL

    @State private var mode: Mode = .admin
    @State private var email = ""
    @State private var password = ""
    @State private var username = ""
    @State private var pin = ""
    @State private var error: String?
    @State private var busy = false
    @State private var resetSent = false
    @FocusState private var focused: Field?

    enum Field { case email, password, username, pin }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 22) {
                    header
                    if auth.isPreview {
                        NoteText(text: L.t("previewNote"))
                            .frame(maxWidth: .infinity, alignment: .leading)
                    }
                    Picker(L.t("signIn"), selection: $mode) {
                        Text(L.t("admin")).tag(Mode.admin)
                        Text(L.t("staffMember")).tag(Mode.staff)
                    }
                    .pickerStyle(.segmented)

                    fields

                    if let error {
                        Text(error)
                            .font(.footnote)
                            .foregroundStyle(Palette.danger)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .accessibilityAddTraits(.updatesFrequently)
                    }

                    Button(action: submit) {
                        HStack {
                            if busy { ProgressView().tint(accent.onAccent) }
                            Text(L.t("signIn")).frame(maxWidth: .infinity)
                        }
                        .font(.headline)
                        .padding(.vertical, 6)
                    }
                    .primaryActionStyle(accent)
                    .disabled(busy)

                    if mode == .admin {
                        Button(L.t("forgotPassword"), action: sendReset)
                            .font(.subheadline.weight(.semibold))
                        if resetSent {
                            Text(L.t("forgotPasswordNote"))
                                .font(.footnote)
                                .foregroundStyle(Palette.muted)
                                .multilineTextAlignment(.center)
                        }
                    } else {
                        Text(L.t("staffSignInHint"))
                            .font(.footnote)
                            .foregroundStyle(Palette.muted)
                            .multilineTextAlignment(.center)
                    }
                }
                .padding(.horizontal, 24)
                .padding(.vertical, 32)
                .frame(maxWidth: 440)
                .frame(maxWidth: .infinity)
            }
            .scrollDismissesKeyboard(.interactively)
            .background(Palette.bg)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        if let url = URL(string: UIApplication.openSettingsURLString) { openURL(url) }
                    } label: {
                        Label(L.t("language"), systemImage: "globe")
                    }
                }
            }
        }
    }

    private var header: some View {
        VStack(spacing: 14) {
            RoundedRectangle(cornerRadius: 18, style: .continuous)
                .fill(accent.gradient)
                .frame(width: 68, height: 68)
                .overlay {
                    Image(systemName: "house.fill")
                        .font(.system(size: 32, weight: .semibold))
                        .foregroundStyle(accent.onAccent)
                }
                .accessibilityHidden(true)
            Text(L.t("appName").uppercased())
                .font(.caption.weight(.semibold))
                .tracking(1)
                .foregroundStyle(Palette.muted)
            Text(L.t("signInTitle"))
                .font(.largeTitle.weight(.heavy))
                .multilineTextAlignment(.center)
            Text(L.t("signInSubtitle"))
                .font(.body)
                .foregroundStyle(Palette.muted)
                .multilineTextAlignment(.center)
        }
        .padding(.top, 12)
    }

    @ViewBuilder
    private var fields: some View {
        VStack(spacing: 12) {
            if mode == .admin {
                TextField(L.t("email"), text: $email)
                    .textContentType(.username)
                    .keyboardType(.emailAddress)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    .focused($focused, equals: .email)
                    .submitLabel(.next)
                    .onSubmit { focused = .password }
                    .fieldStyle()
                SecureField(L.t("password"), text: $password)
                    .textContentType(.password)
                    .focused($focused, equals: .password)
                    .submitLabel(.go)
                    .onSubmit(submit)
                    .fieldStyle()
            } else {
                TextField(L.t("username"), text: $username)
                    .textContentType(.username)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    .focused($focused, equals: .username)
                    .submitLabel(.next)
                    .onSubmit { focused = .pin }
                    .fieldStyle()
                SecureField(L.t("pinLabel"), text: $pin)
                    .textContentType(.oneTimeCode)
                    .keyboardType(.numberPad)
                    .focused($focused, equals: .pin)
                    .onChange(of: pin) { _, new in
                        let digits = String(new.filter { $0.isASCII && $0.isNumber }.prefix(6))
                        if digits != new { pin = digits }
                    }
                    .fieldStyle()
            }
        }
    }

    private func submit() {
        error = nil
        busy = true
        Task {
            defer { busy = false }
            do {
                if mode == .admin {
                    try await auth.signInAdmin(email: email, password: password)
                } else {
                    try await auth.signInStaff(username: username, pin: pin)
                }
            } catch {
                self.error = error.localizedDescription
            }
        }
    }

    private func sendReset() {
        error = nil
        Task {
            do {
                try await auth.sendPasswordReset(email: email)
                resetSent = true
            } catch {
                self.error = error.localizedDescription
            }
        }
    }
}

private extension View {
    func fieldStyle() -> some View {
        self
            .padding(.horizontal, 14)
            .padding(.vertical, 13)
            .background {
                RoundedRectangle(cornerRadius: Radius.button, style: .continuous)
                    .strokeBorder(Palette.lineStrong, lineWidth: 1)
            }
    }
}
