import PhotosUI
import SwiftUI
import UniformTypeIdentifiers

/// Add a document: type, name, optional expiry, and a file from the camera scanner, Photos or Files.
/// The file is saved on the device and uploaded to Supabase storage when it's configured.
struct DocumentSheet: View {
    let ownerType: DocumentOwner
    let ownerId: String
    let types: [DocumentType]

    @Environment(HouseholdStore.self) private var store
    @Environment(AuthService.self) private var auth
    @Environment(AppServices.self) private var services
    @Environment(\.dismiss) private var dismiss

    @State private var type: DocumentType = .passport
    @State private var name = ""
    @State private var expiry: ISODate?
    @State private var file: PickedFile?
    @State private var photoItem: PhotosPickerItem?
    @State private var showScanner = false
    @State private var showImporter = false
    @State private var error: String?
    @State private var saving = false

    struct PickedFile {
        var data: Data
        var fileName: String
        var pages: Int?
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Picker(L.t("documentType"), selection: $type) {
                        ForEach(types, id: \.self) { type in
                            Label(L.t("doc_\(type.rawValue)"), systemImage: Symbols.document(type)).tag(type)
                        }
                    }
                    TextField(L.t("documentName"), text: $name, prompt: Text(L.t("doc_\(type.rawValue)")))
                    OptionalDatePicker(title: L.t("expiry"), value: $expiry, showsHijri: type == .iqama)
                }

                Section {
                    if DocumentScannerView.isSupported {
                        Button { showScanner = true } label: {
                            Label(L.t("scanDocument"), systemImage: "doc.viewfinder")
                        }
                    }
                    PhotosPicker(selection: $photoItem, matching: .images) {
                        Label(L.t("choosePhoto"), systemImage: "photo.on.rectangle")
                    }
                    Button { showImporter = true } label: {
                        Label(L.t("chooseFileFromFiles"), systemImage: "folder")
                    }
                } header: {
                    Text(L.t("file"))
                } footer: {
                    if let file {
                        Text(L.t("fileChosen", "name", file.fileName + (file.pages.map { " · " + L.t("pagesCount", "n", String($0)) } ?? "")))
                    } else if services.isPreview {
                        Text(L.t("fileNoteNative"))
                    }
                }

                if let error {
                    Section { Text(error).foregroundStyle(Palette.danger) }
                }
            }
            .navigationTitle(L.t("addDocument"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                SheetToolbar(confirmTitle: L.t("saveDocument"), canConfirm: !saving, onCancel: { dismiss() }, onConfirm: save)
            }
            .onAppear {
                if !types.contains(type), let first = types.first { type = first }
            }
            .onChange(of: photoItem) { _, item in
                guard let item else { return }
                Task { await loadPhoto(item) }
            }
            .fileImporter(isPresented: $showImporter, allowedContentTypes: [.pdf, .image]) { result in
                importFile(result)
            }
            .fullScreenCover(isPresented: $showScanner) {
                DocumentScannerView { images in
                    showScanner = false
                    if let pdf = FileService.pdf(from: images) {
                        file = PickedFile(data: pdf, fileName: "scan.pdf", pages: images.count)
                    }
                } onCancel: {
                    showScanner = false
                }
                .ignoresSafeArea()
            }
        }
    }

    private func loadPhoto(_ item: PhotosPickerItem) async {
        do {
            guard let data = try await item.loadTransferable(type: Data.self) else { return }
            let isPNG = item.supportedContentTypes.contains(.png)
            file = PickedFile(data: data, fileName: isPNG ? "photo.png" : "photo.jpg", pages: 1)
        } catch {
            self.error = error.localizedDescription
        }
    }

    private func importFile(_ result: Result<URL, any Error>) {
        switch result {
        case .success(let url):
            let scoped = url.startAccessingSecurityScopedResource()
            defer { if scoped { url.stopAccessingSecurityScopedResource() } }
            do {
                let data = try Data(contentsOf: url)
                let pages = url.pathExtension.lowercased() == "pdf" ? FileService.pageCount(ofPDF: data) : 1
                file = PickedFile(data: data, fileName: url.lastPathComponent, pages: pages)
            } catch {
                self.error = error.localizedDescription
            }
        case .failure(let failure):
            error = failure.localizedDescription
        }
    }

    private func save() {
        let finalName = name.trimmingCharacters(in: .whitespaces).isEmpty ? L.t("doc_\(type.rawValue)") : name
        let document = store.makeDocument(ownerType: ownerType, ownerId: ownerId, name: finalName, type: type,
                                          expiry: expiry, fileName: file?.fileName, pages: file?.pages)
        saving = true
        Task {
            defer { saving = false }
            if let file {
                do {
                    try services.files.saveLocal(file.data, for: document)
                } catch {
                    self.error = error.localizedDescription
                    return
                }
            }
            store.save(document)
            dismiss()
            // Upload in the background; the record gets its storage path when done.
            if file != nil, let path = try? await services.files.upload(document, householdId: auth.session?.householdId) {
                var uploaded = store.data.documents.first { $0.id == document.id } ?? document
                uploaded.path = path
                store.save(uploaded)
            }
        }
    }
}
