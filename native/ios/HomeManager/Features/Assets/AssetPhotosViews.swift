import PhotosUI
import SwiftUI

/// Full-width hero (AssetPhotos.tsx `AssetHero`): swipe through the photos with a "1 / N" counter,
/// or the gradient tile with the asset's icon when there are none.
struct AssetHeroView: View {
    let asset: Asset
    @State private var index = 0

    var body: some View {
        let photos = (asset.photos ?? []).filter { $0.file.hasContent }
        if photos.isEmpty {
            AssetCoverView(asset: asset, cornerRadius: Radius.photo, iconSize: 56)
        } else {
            TabView(selection: $index) {
                ForEach(Array(photos.enumerated()), id: \.element.id) { offset, photo in
                    StoredImageView(file: photo.file).tag(offset)
                }
            }
            .tabViewStyle(.page(indexDisplayMode: .never))
            .clipShape(RoundedRectangle(cornerRadius: Radius.photo, style: .continuous))
            .overlay(alignment: .bottomTrailing) {
                if photos.count > 1 {
                    Text(verbatim: "\(min(index + 1, photos.count)) / \(photos.count)")
                        .font(.caption.weight(.semibold).monospacedDigit())
                        .foregroundStyle(.white)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 4)
                        .background(Color(hex: 0x222222, alpha: 0.7), in: RoundedRectangle(cornerRadius: 8, style: .continuous))
                        .padding(12)
                        .accessibilityLabel(Text(verbatim: "\(min(index + 1, photos.count)) / \(photos.count)"))
                }
            }
            .environment(\.layoutDirection, .leftToRight)
        }
    }
}

/// State for adding photos to an asset from the library or the camera.
@Observable
@MainActor
final class AssetPhotoAdder {
    var showLibrary = false
    var showCamera = false
    var items: [PhotosPickerItem] = []
    var busy = false
    var error: String?
}

/// Photos section (AssetPhotos.tsx `AssetPhotoManager`): thumbnails, cover, make cover, remove, add.
struct AssetPhotosSection: View {
    let asset: Asset
    let canEdit: Bool
    let adder: AssetPhotoAdder

    @Environment(HouseholdStore.self) private var store
    @Environment(AppServices.self) private var services

    var body: some View {
        let photos = asset.photos ?? []
        Section {
            if photos.isEmpty {
                Text(L.t("noPhotos")).foregroundStyle(Palette.muted)
            } else {
                LazyVGrid(columns: [GridItem(.adaptive(minimum: 96), spacing: 10)], alignment: .leading, spacing: 12) {
                    ForEach(Array(photos.enumerated()), id: \.element.id) { offset, photo in
                        VStack(spacing: 6) {
                            StoredImageView(file: photo.file)
                                .frame(width: 96, height: 96)
                                .clipShape(RoundedRectangle(cornerRadius: Radius.tile, style: .continuous))
                                .overlay {
                                    if offset == 0 {
                                        RoundedRectangle(cornerRadius: Radius.tile, style: .continuous).strokeBorder(Palette.ink, lineWidth: 2)
                                    }
                                }
                                .overlay(alignment: .topTrailing) {
                                    if canEdit {
                                        Button { remove(photo) } label: {
                                            Image(systemName: "xmark")
                                                .font(.system(size: 11, weight: .bold))
                                                .foregroundStyle(.white)
                                                .frame(width: 24, height: 24)
                                                .background(Color.black.opacity(0.55), in: Circle())
                                        }
                                        .buttonStyle(.borderless)
                                        .padding(4)
                                        .accessibilityLabel(L.t("removePhoto"))
                                    }
                                }
                            if offset == 0 {
                                Text(L.t("cover")).font(.caption)
                            } else if canEdit {
                                Button(L.t("setCover")) { makeCover(photo) }
                                    .font(.caption)
                                    .buttonStyle(.borderless)
                            }
                        }
                    }
                }
                .padding(.vertical, 4)
            }
            if canEdit {
                Button { adder.showLibrary = true } label: { Label(L.t("addPhotos"), systemImage: "photo.on.rectangle") }
                if CameraPicker.isAvailable {
                    Button { adder.showCamera = true } label: { Label(L.t("takePhoto"), systemImage: "camera") }
                }
            }
        } header: {
            HStack {
                Text(L.t("photos"))
                if adder.busy { ProgressView().controlSize(.mini) }
            }
        } footer: {
            if let error = adder.error { Text(error).foregroundStyle(Palette.danger) }
        }
    }

    private func makeCover(_ photo: AssetPhoto) {
        guard var latest = store.asset(asset.id) else { return }
        latest.photos = [photo] + (latest.photos ?? []).filter { $0.id != photo.id }
        store.save(latest)
    }

    private func remove(_ photo: AssetPhoto) {
        Task {
            await services.files.delete(photo.file)
            guard var latest = store.asset(asset.id) else { return }
            latest.photos = (latest.photos ?? []).filter { $0.id != photo.id }
            store.save(latest)
        }
    }
}

/// Library and camera pickers that add photos to an asset (`addAssetPhotos` in AssetPhotos.tsx).
private struct AssetPhotoPickers: ViewModifier {
    let asset: Asset
    @Bindable var adder: AssetPhotoAdder
    @Environment(HouseholdStore.self) private var store
    @Environment(AppServices.self) private var services

    func body(content: Content) -> some View {
        content
            .photosPicker(isPresented: $adder.showLibrary, selection: $adder.items, maxSelectionCount: 10, matching: .images)
            .onChange(of: adder.items) { _, items in
                guard !items.isEmpty else { return }
                Task {
                    let picked = await PhotoLoading.load(items)
                    adder.items = []
                    await add(picked)
                }
            }
            .cameraSheet(isPresented: $adder.showCamera) { image in
                guard let picked = FileService.photo(image, name: "photo") else { return }
                Task { await add([picked]) }
            }
    }

    private func add(_ picked: [PickedFile]) async {
        guard !picked.isEmpty else { return }
        adder.busy = true
        adder.error = nil
        defer { adder.busy = false }
        var added: [AssetPhoto] = []
        for file in picked {
            let id = IDs.new("ph")
            switch await services.files.save(file, folder: "assets/\(asset.id)", name: "\(id).jpg") {
            case .success(let stored):
                added.append(AssetPhoto(id: id, addedOn: Dates.todayISO(), file: stored))
            case .failure(let error):
                adder.error = error.localizedDescription
            }
            if adder.error != nil { break }
        }
        guard !added.isEmpty, var latest = store.asset(asset.id) else { return }
        latest.photos = (latest.photos ?? []) + added
        store.save(latest)
    }
}

extension View {
    func assetPhotoPickers(asset: Asset, adder: AssetPhotoAdder) -> some View {
        modifier(AssetPhotoPickers(asset: asset, adder: adder))
    }
}
