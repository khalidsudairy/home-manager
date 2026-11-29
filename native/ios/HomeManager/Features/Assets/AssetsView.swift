import SwiftUI

struct AssetsSplitView: View {
    @State private var selectedID: String?

    var body: some View {
        NavigationSplitView {
            AssetsListView(selection: $selectedID)
        } detail: {
            NavigationStack {
                Group {
                    if let selectedID {
                        AssetDetailView(assetID: selectedID).id(selectedID)
                    } else {
                        ContentUnavailableView(L.t("tabAssets"), systemImage: "shippingbox", description: Text(L.t("pickAsset")))
                    }
                }
                .appRouteDestinations()
            }
        }
    }
}

/// Assets grouped by type, with status and date badges.
struct AssetsListView: View {
    @Binding var selection: String?

    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth
    @Environment(SyncService.self) private var sync
    @State private var search = ""
    @State private var showAdd = false

    var body: some View {
        let visible = store.data.assets.filter { store.isVisible(propertyId: $0.propertyId) && matches($0) && visibleToStaff($0) }
        let today = Dates.todayISO()
        let alerts = Reminders.assetAlerts(assets: visible, jobs: [], today: today)

        List(selection: $selection) {
            ForEach(AssetType.allCases, id: \.self) { type in
                let items = visible.filter { $0.type == type && $0.status != .wishlist }.sorted { $0.name.localizedCompare($1.name) == .orderedAscending }
                if !items.isEmpty {
                    Section(L.t("assetType_\(type.rawValue)")) {
                        ForEach(items) { asset in
                            NavigationLink(value: asset.id) {
                                AssetRow(asset: asset, alert: alerts.first { $0.assetId == asset.id })
                            }
                            .listRowBackground(Color.clear)
                        }
                    }
                }
            }
            let wishlist = visible.filter { $0.status == .wishlist }
            if !wishlist.isEmpty {
                Section(L.t("wishlist")) {
                    ForEach(wishlist) { asset in
                        NavigationLink(value: asset.id) { AssetRow(asset: asset, alert: nil) }
                            .listRowBackground(Color.clear)
                    }
                }
            }
        }
        .listStyle(.plain)
        .scrollContentBackground(.hidden)
        .background(Palette.bg)
        .overlay {
            if visible.isEmpty {
                if search.isEmpty {
                    ContentUnavailableView {
                        Label(L.t("noAssetsTitle"), systemImage: "shippingbox")
                    } description: {
                        Text(L.t("assetsBody"))
                    } actions: {
                        if auth.isAdmin { Button(L.t("addAsset")) { showAdd = true } }
                    }
                } else {
                    ContentUnavailableView.search(text: search)
                }
            }
        }
        .navigationTitle(L.t("tabAssets"))
        .searchable(text: $search, prompt: L.t("searchAssets"))
        .refreshable { await sync.syncNow() }
        .toolbar {
            ToolbarItem(placement: .topBarLeading) { PropertyMenu() }
            if auth.isAdmin {
                ToolbarItem(placement: .primaryAction) {
                    Button { showAdd = true } label: { Label(L.t("addAsset"), systemImage: "plus") }
                }
            }
        }
        .sheet(isPresented: $showAdd) { AssetFormView(existing: nil) }
    }

    /// Staff only see assets at the properties they work at.
    private func visibleToStaff(_ asset: Asset) -> Bool {
        guard !auth.isAdmin, let ids = auth.session?.propertyIds, !ids.isEmpty else { return true }
        return ids.contains(asset.propertyId)
    }

    private func matches(_ asset: Asset) -> Bool {
        let query = search.trimmingCharacters(in: .whitespaces)
        guard !query.isEmpty else { return true }
        return [asset.name, asset.brand, asset.model, asset.location, asset.vehicle?.plate].compactMap { $0 }
            .joined(separator: " ").localizedStandardContains(query)
    }
}

struct AssetRow: View {
    var asset: Asset
    var alert: AssetAlert?
    @Environment(HouseholdStore.self) private var store

    var body: some View {
        HStack(spacing: 14) {
            RoundedRectangle(cornerRadius: Radius.tile, style: .continuous)
                .fill(Palette.photoGradient(asset.hue))
                .frame(width: 52, height: 52)
                .overlay {
                    Image(systemName: Symbols.asset(asset.type))
                        .font(.system(size: 22, weight: .medium))
                        .foregroundStyle(.white)
                }
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 3) {
                Text(asset.name).font(.body.weight(.semibold))
                Text([asset.location, PropertyName.of(id: asset.propertyId, in: store)].compactMap { $0 }.joined(separator: " · "))
                    .font(.subheadline)
                    .foregroundStyle(Palette.muted)
                HStack(spacing: 6) {
                    if asset.status != .working && asset.status != .wishlist {
                        StatusBadge(text: L.t("assetStatus_\(asset.status.rawValue)"), tone: asset.status == .needsRepair || asset.status == .broken ? .danger : .neutral)
                    }
                    if let alert {
                        StatusBadge(text: "\(L.t("alert_\(alert.kind.rawValue)")) · \(ExpiryText.text(days: alert.days, date: alert.date))", tone: Tone(days: alert.days))
                    }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.vertical, 4)
        .accessibilityElement(children: .combine)
    }
}
