import SwiftUI

/// Picks sign-in, household setup or the main tabs, and applies the theme: the accent as tint,
/// the chosen mode, Gregorian calendar and Latin digits.
struct RootView: View {
    @Environment(AuthService.self) private var auth
    @Environment(HouseholdStore.self) private var store
    @Environment(SyncService.self) private var sync
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        Group {
            switch auth.phase {
            case .signedOut:
                SignInView()
            case .needsHousehold(let email):
                HouseholdSetupView(email: email)
            case .signedIn:
                MainTabView()
            }
        }
        .animation(.default, value: auth.phase)
        .environment(\.accent, store.preferences.accent)
        .tint(store.preferences.accent.accentText)
        .preferredColorScheme(colorScheme)
        .environment(\.calendar, Dates.gregorian)
        .environment(\.locale, AppLanguage.current.formattingLocale)
        .onChange(of: scenePhase) { _, phase in
            if phase == .active { Task { await sync.syncNow() } }
        }
    }

    private var colorScheme: ColorScheme? {
        switch store.preferences.mode {
        case .system: nil
        case .light: .light
        case .dark: .dark
        }
    }
}
