import PhotosUI
import SwiftUI
import UIKit

/// A stored photo (device copy or signed URL), port of StoredImage.tsx. A soft placeholder shows
/// while it loads or when it can't be shown.
struct StoredImageView: View {
    var file: StoredFile?
    var contentMode: ContentMode = .fill

    @Environment(AppServices.self) private var services
    @State private var image: UIImage?

    var body: some View {
        ZStack {
            Palette.soft
            if let image {
                Image(uiImage: image)
                    .resizable()
                    .aspectRatio(contentMode: contentMode)
            }
        }
        .clipped()
        .task(id: key) {
            guard let file, file.hasContent else {
                image = nil
                return
            }
            image = await services.files.image(for: file)
        }
        .accessibilityHidden(true)
    }

    private var key: String {
        guard let file else { return "" }
        if let dataUrl = file.dataUrl { return "d:\(dataUrl.count):\(dataUrl.suffix(24))" }
        return file.path ?? ""
    }
}

/// A staff member's photo, or their initials when there isn't one (StaffAvatar in the web).
struct StaffAvatar: View {
    var name: String
    var hue: Int
    var photo: StoredFile?
    var size: CGFloat = 46

    init(staff: Staff, size: CGFloat = 46) {
        name = staff.name
        hue = staff.hue
        photo = staff.photo
        self.size = size
    }

    init(name: String, hue: Int, photo: StoredFile?, size: CGFloat = 46) {
        self.name = name
        self.hue = hue
        self.photo = photo
        self.size = size
    }

    var body: some View {
        if let photo, photo.hasContent {
            StoredImageView(file: photo)
                .frame(width: size, height: size)
                .clipShape(Circle())
        } else {
            Avatar(name: name, hue: hue, size: size)
        }
    }
}

/// An asset's cover photo, or the soft gradient tile with its icon (AssetCover in the web).
struct AssetCoverView: View {
    var asset: Asset
    var cornerRadius: CGFloat = Radius.photo
    var iconSize: CGFloat = 22

    var body: some View {
        ZStack {
            if let cover = asset.cover, cover.file.hasContent {
                StoredImageView(file: cover.file)
            } else {
                Palette.photoGradient(asset.hue)
                Image(systemName: Symbols.asset(asset.type))
                    .font(.system(size: iconSize, weight: .medium))
                    .foregroundStyle(.white.opacity(0.92))
            }
        }
        .clipShape(RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
        .accessibilityHidden(true)
    }
}

/// A stored photo shown large, with Done (problem report photos).
struct StoredPhotoSheet: View {
    var file: StoredFile?
    var title: String
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            StoredImageView(file: file, contentMode: .fit)
                .ignoresSafeArea(edges: .bottom)
                .navigationTitle(title)
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .confirmationAction) {
                        Button(L.t("done")) { dismiss() }
                    }
                }
        }
    }
}

/// The camera, for "Take photo" (UIImagePickerController wrapped for SwiftUI).
struct CameraPicker: UIViewControllerRepresentable {
    var onImage: (UIImage) -> Void
    var onCancel: () -> Void

    static var isAvailable: Bool { UIImagePickerController.isSourceTypeAvailable(.camera) }

    func makeUIViewController(context: Context) -> UIImagePickerController {
        let picker = UIImagePickerController()
        picker.sourceType = .camera
        picker.allowsEditing = false
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIViewController(_ picker: UIImagePickerController, context: Context) {}

    func makeCoordinator() -> Coordinator { Coordinator(onImage: onImage, onCancel: onCancel) }

    /// Not marked @MainActor: it takes the delegate protocols' isolation (UIKit calls it on main).
    final class Coordinator: NSObject, UIImagePickerControllerDelegate, UINavigationControllerDelegate {
        let onImage: (UIImage) -> Void
        let onCancel: () -> Void

        init(onImage: @escaping (UIImage) -> Void, onCancel: @escaping () -> Void) {
            self.onImage = onImage
            self.onCancel = onCancel
        }

        func imagePickerController(_ picker: UIImagePickerController, didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]) {
            if let image = info[.originalImage] as? UIImage {
                onImage(image)
            } else {
                onCancel()
            }
        }

        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) {
            onCancel()
        }
    }
}

@MainActor
enum PhotoLoading {
    /// Photos picked from the library, as resized JPEGs.
    static func load(_ items: [PhotosPickerItem]) async -> [PickedFile] {
        var out: [PickedFile] = []
        for (index, item) in items.enumerated() {
            guard let data = try? await item.loadTransferable(type: Data.self), let image = UIImage(data: data),
                  let picked = FileService.photo(image, name: "photo-\(index + 1)") else { continue }
            out.append(picked)
        }
        return out
    }
}

extension View {
    /// Presents the camera full screen; `onImage` gets the photo.
    func cameraSheet(isPresented: Binding<Bool>, onImage: @escaping (UIImage) -> Void) -> some View {
        fullScreenCover(isPresented: isPresented) {
            CameraPicker { image in
                isPresented.wrappedValue = false
                onImage(image)
            } onCancel: {
                isPresented.wrappedValue = false
            }
            .ignoresSafeArea()
        }
    }
}
