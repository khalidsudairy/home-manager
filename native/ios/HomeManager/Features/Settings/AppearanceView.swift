import SwiftUI

/// Mode (System / Light / Dark) with mini previews, the 8 accent swatches, and a live preview.
struct AppearanceView: View {
    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth
    @State private var previewSwitch = true

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 24) {
                Text(L.t("appearanceSub"))
                    .font(.subheadline)
                    .foregroundStyle(Palette.muted)

                VStack(alignment: .leading, spacing: 10) {
                    Text(L.t("mode")).font(.headline)
                    HStack(spacing: 10) {
                        ForEach(AppearanceMode.allCases) { mode in
                            ModeCard(mode: mode, selected: store.preferences.mode == mode) { set(mode: mode) }
                        }
                    }
                }

                VStack(alignment: .leading, spacing: 12) {
                    Text(L.t("accentColor")).font(.headline)
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: 4), spacing: 16) {
                        ForEach(AccentKey.allCases) { key in
                            AccentSwatch(key: key, selected: store.preferences.accent == key) { set(accent: key) }
                        }
                    }
                }

                PreviewCard(isOn: $previewSwitch)

                Text(auth.isPreview ? L.t("savedOnDevice") : L.t("savedToAccount"))
                    .font(.footnote)
                    .foregroundStyle(Palette.muted)
            }
            .padding(Space.screen)
            .readableWidth(560)
        }
        .background(Palette.bg)
        .navigationTitle(L.t("appearance"))
        .navigationBarTitleDisplayMode(.inline)
        .sensoryFeedback(.selection, trigger: store.preferences.accent)
    }

    private func set(mode: AppearanceMode) {
        store.preferences.mode = mode
        auth.saveUserSettings()
    }

    private func set(accent: AccentKey) {
        store.preferences.accent = accent
        auth.saveUserSettings()
    }
}

private struct ModeCard: View {
    var mode: AppearanceMode
    var selected: Bool
    var action: () -> Void
    @Environment(\.accent) private var accent

    var body: some View {
        Button(action: action) {
            VStack(spacing: 8) {
                preview
                    .frame(height: 58)
                    .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
                    .overlay(RoundedRectangle(cornerRadius: 8, style: .continuous).strokeBorder(Palette.line))
                Text(L.t("mode_\(mode.rawValue)"))
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(Palette.ink)
            }
            .padding(8)
            .background {
                RoundedRectangle(cornerRadius: Radius.card, style: .continuous)
                    .strokeBorder(selected ? Palette.ink : Palette.lineStrong, lineWidth: selected ? 2 : 1)
            }
        }
        .buttonStyle(.plain)
        .accessibilityLabel(L.t("mode_\(mode.rawValue)"))
        .accessibilityAddTraits(selected ? .isSelected : [])
    }

    @ViewBuilder
    private var preview: some View {
        let light = (bg: Color(hex: 0xFFFFFF), a: Color(hex: 0xCFCFCF), b: Color(hex: 0xE4E4E4))
        let dark = (bg: Color(hex: 0x161616), a: Color(hex: 0x4A4A4A), b: Color(hex: 0x333333))
        HStack(spacing: 0) {
            if mode == .system || mode == .light { bars(light) }
            if mode == .system || mode == .dark { bars(dark) }
        }
        .overlay(alignment: .bottomLeading) {
            Capsule().fill(accent.gradient).frame(width: 20, height: 8).padding(8)
        }
    }

    private func bars(_ p: (bg: Color, a: Color, b: Color)) -> some View {
        VStack(alignment: .leading, spacing: 5) {
            Capsule().fill(p.a).frame(width: 34, height: 5)
            Capsule().fill(p.b).frame(width: 22, height: 5)
            Spacer()
        }
        .padding(8)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .background(p.bg)
    }
}

private struct AccentSwatch: View {
    var key: AccentKey
    var selected: Bool
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(spacing: 6) {
                Circle()
                    .fill(key.gradient)
                    .frame(width: 44, height: 44)
                    .overlay {
                        if selected {
                            Image(systemName: "checkmark")
                                .font(.system(size: 17, weight: .bold))
                                .foregroundStyle(key.onAccent)
                        }
                    }
                    .padding(3)
                    .overlay(Circle().strokeBorder(selected ? Palette.ink : .clear, lineWidth: 2))
                Text(L.t(key.labelKey))
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(selected ? Palette.ink : Palette.muted)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
            }
        }
        .buttonStyle(.plain)
        .accessibilityLabel(L.t(key.labelKey))
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

/// Live preview in the chosen accent: a switch and a primary button.
private struct PreviewCard: View {
    @Binding var isOn: Bool
    @Environment(\.accent) private var accent

    var body: some View {
        Card(padding: 14) {
            VStack(alignment: .leading, spacing: 12) {
                Text(L.t("previewTitle")).font(.caption.weight(.semibold)).foregroundStyle(Palette.muted)
                Toggle(isOn: $isOn) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(L.t("previewReminders")).font(.body.weight(.semibold))
                        Text(L.t("previewRemindersSub")).font(.subheadline).foregroundStyle(Palette.muted)
                    }
                }
                .tint(accent.accent)
                Button {} label: {
                    Text(L.t("markPaid")).frame(maxWidth: .infinity).padding(.vertical, 6)
                }
                .primaryActionStyle(accent)
                .accessibilityHint(L.t("previewTitle"))
            }
        }
    }
}

/// The app follows the language chosen for it in iOS Settings (per-app language).
struct LanguageView: View {
    @Environment(\.openURL) private var openURL

    var body: some View {
        Form {
            Section {
                LabeledContent(L.t("language"), value: AppLanguage.current == .ar ? "العربية" : "English")
            } footer: {
                Text(L.t("languageSub"))
            }
            Section {
                Button {
                    if let url = URL(string: UIApplication.openSettingsURLString) { openURL(url) }
                } label: {
                    Label(L.t("openLanguageSettings"), systemImage: "gear")
                }
            } footer: {
                Text(L.t("languageSystemNote"))
            }
        }
        .navigationTitle(L.t("language"))
        .navigationBarTitleDisplayMode(.inline)
    }
}
