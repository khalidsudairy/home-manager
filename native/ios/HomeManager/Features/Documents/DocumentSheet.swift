import PDFKit
import PhotosUI
import QuickLook
import SwiftUI
import UniformTypeIdentifiers

/// Add a document (staff/[id]/document.tsx and documents/new.tsx): type, name, optional expiry,
/// and one photo or PDF from the camera scanner, Photos, the camera or Files. With an account the
/// file is uploaded; in sample-data mode files up to 2 MB stay on the device.
struct DocumentSheet: View {
    let ownerType: DocumentOwner
    let ownerId: String
    let types: [DocumentType]

    @Environment(HouseholdStore.self) private var store
    @Environment(AppServices.self) private var services
    @Environment(\.dismiss) private var dismiss

    @State private var type: DocumentType = .passport
    @State private var name = ""
    @State private var expiry: ISODate?
    @State private var file: PickedFile?
    @State private var pages: Int?
    @State private var photoItem: PhotosPickerItem?
    @State private var showScanner = false
    @State private var showCamera = false
    @State private var showImporter = false
    @State private var error: String?
    @State private var saving = false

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
                    if let file {
                        HStack(spacing: 12) {
                            Image(systemName: file.isImage ? "photo" : "doc.richtext").font(.title3)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(file.name).font(.subheadline.weight(.semibold)).lineLimit(1)
                                Text([L.t("fileSize", "n", String(max(1, file.size / 1024))),
                                      pages.map { L.t("pagesCount", "n", String($0)) }].compactMap { $0 }.joined(separator: " · "))
                                    .font(.caption).foregroundStyle(Palette.muted)
                            }
                            Spacer()
                            Button(L.t("delete"), role: .destructive) {
                                self.file = nil
                                pages = nil
                            }
                            .buttonStyle(.borderless)
                        }
                    } else {
                        if DocumentScannerView.isSupported {
                            Button { showScanner = true } label: { Label(L.t("scanDocument"), systemImage: "doc.viewfinder") }
                        }
                        PhotosPicker(selection: $photoItem, matching: .images) {
                            Label(L.t("attachFile"), systemImage: "photo.on.rectangle")
                        }
                        if CameraPicker.isAvailable {
                            Button { showCamera = true } label: { Label(L.t("takePhoto"), systemImage: "camera") }
                        }
                        Button { showImporter = true } label: { Label(L.t("chooseFileFromFiles"), systemImage: "folder") }
                    }
                } header: {
                    Text(L.t("file"))
                } footer: {
                    Text(L.t("fileNote"))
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
                Task {
                    if let picked = await PhotoLoading.load([item]).first { attach(picked, pages: 1) }
                    // Cleared so picking the same photo again (after removing it) still attaches it.
                    photoItem = nil
                }
            }
            .cameraSheet(isPresented: $showCamera) { image in
                if let picked = FileService.photo(image, name: "photo") { attach(picked, pages: 1) }
            }
            .fileImporter(isPresented: $showImporter, allowedContentTypes: [.pdf, .image]) { result in
                importFile(result)
            }
            .fullScreenCover(isPresented: $showScanner) {
                DocumentScannerView { images in
                    showScanner = false
                    if let pdf = FileService.pdf(from: images) {
                        attach(PickedFile(name: "scan.pdf", mime: "application/pdf", data: pdf), pages: images.count)
                    }
                } onCancel: {
                    showScanner = false
                }
                .ignoresSafeArea()
            }
        }
    }

    private func attach(_ picked: PickedFile, pages: Int?) {
        file = picked
        self.pages = pages
        error = nil
        if services.files.connectedHousehold() == nil && picked.size > FileService.localLimitBytes { error = L.t("fileTooLarge") }
    }

    private func importFile(_ result: Result<URL, any Error>) {
        switch result {
        case .success(let url):
            let scoped = url.startAccessingSecurityScopedResource()
            defer { if scoped { url.stopAccessingSecurityScopedResource() } }
            do {
                let data = try Data(contentsOf: url)
                let mime = FileService.mime(forExtension: url.pathExtension)
                if mime.hasPrefix("image/"), let image = UIImage(data: data), let photo = FileService.photo(image, name: url.lastPathComponent) {
                    attach(photo, pages: 1)
                } else {
                    attach(PickedFile(name: url.lastPathComponent, mime: mime, data: data), pages: mime == "application/pdf" ? FileService.pageCount(ofPDF: data) : nil)
                }
            } catch {
                self.error = error.localizedDescription
            }
        case .failure(let failure):
            error = failure.localizedDescription
        }
    }

    private func save() {
        let docId = IDs.new("doc")
        let finalName = name.trimmingCharacters(in: .whitespaces).isEmpty ? L.t("doc_\(type.rawValue)") : name.trimmingCharacters(in: .whitespaces)
        saving = true
        Task {
            defer { saving = false }
            var document = StaffDocument(id: docId, ownerType: ownerType, ownerId: ownerId, name: finalName, type: type,
                                         addedOn: Dates.todayISO(), expiry: expiry, pages: pages)
            if let file {
                let folder = FileService.documentFolder(ownerType: ownerType, ownerId: ownerId)
                switch await services.files.save(file, folder: folder, name: "\(docId)-\(file.name)") {
                case .success(let stored):
                    document.file = stored
                    document.fileName = file.name
                case .failure(let failure):
                    error = failure.localizedDescription
                    return
                }
            }
            store.save(document)
            dismiss()
        }
    }
}

/// Look at a document (documents/[id].tsx): details, the photo itself or the PDF, Open file, Delete.
struct DocumentDetailView: View {
    let documentID: String

    @Environment(HouseholdStore.self) private var store
    @Environment(AppServices.self) private var services
    @Environment(\.dismiss) private var dismiss
    @State private var previewURL: URL?
    @State private var pdfURL: URL?
    @State private var failed = false
    @State private var confirmDelete = false

    var body: some View {
        if let doc = store.data.documents.first(where: { $0.id == documentID }) {
            let hasFile = doc.file.hasContent || FileService.legacyLocalURL(for: doc) != nil
            let today = Dates.todayISO()
            Form {
                Section {
                    LabeledContent(L.t("documentType"), value: L.t("doc_\(doc.type.rawValue)"))
                    LabeledContent(L.t("date"), value: Fmt.date(doc.addedOn))
                    if let expiry = doc.expiry {
                        LabeledContent(L.t("expiry")) {
                            VStack(alignment: .trailing, spacing: 4) {
                                Text(Fmt.date(expiry))
                                StatusBadge(text: ExpiryText.text(days: Dates.daysBetween(today, expiry), date: expiry),
                                            tone: Tone(days: Dates.daysBetween(today, expiry)))
                            }
                        }
                    }
                    if let fileName = doc.fileName { LabeledContent(L.t("file"), value: fileName) }
                    let extras = [doc.pages.map { L.t("pagesCount", "n", String($0)) },
                                  doc.size.map { L.t("fileSize", "n", String(max(1, Int($0) / 1024))) }].compactMap { $0 }
                    if !extras.isEmpty { Text(extras.joined(separator: " · ")).foregroundStyle(Palette.muted) }
                }
                if hasFile && doc.file.isImage {
                    Section {
                        StoredImageView(file: doc.file, contentMode: .fit)
                            .frame(maxWidth: .infinity)
                            .frame(height: 420)
                            .listRowInsets(EdgeInsets())
                    }
                } else if hasFile, let pdfURL {
                    Section {
                        PDFPreview(url: pdfURL)
                            .frame(height: 420)
                            .listRowInsets(EdgeInsets())
                    }
                }
                if !hasFile {
                    Section { Text(L.t("noFileAttached")).foregroundStyle(Palette.muted) }
                }
                if hasFile {
                    Section {
                        Button { open(doc) } label: { Label(L.t("openFile"), systemImage: "eye") }
                        if failed {
                            Text(L.t("uploadFailed", "message", "")).foregroundStyle(Palette.warning)
                        }
                    }
                }
                Section {
                    Button(L.t("delete"), role: .destructive) { confirmDelete = true }
                }
            }
            .navigationTitle(doc.name)
            .navigationBarTitleDisplayMode(.inline)
            .quickLookPreview($previewURL)
            .task(id: doc.id) {
                if hasFile && !doc.file.isImage {
                    pdfURL = try? await services.files.fileURL(for: doc)
                }
            }
            .confirmationDialog(L.t("confirmDelete"), isPresented: $confirmDelete, titleVisibility: .visible) {
                Button(L.t("deleteConfirm"), role: .destructive) {
                    Task {
                        await services.files.delete(doc.file)
                        store.delete(doc)
                        dismiss()
                    }
                }
            }
        } else {
            ContentUnavailableView(L.t("documentTitle"), systemImage: "doc")
        }
    }

    private func open(_ doc: StaffDocument) {
        failed = false
        Task {
            if let url = try? await services.files.fileURL(for: doc) {
                previewURL = url
            } else {
                failed = true
            }
        }
    }
}

/// A PDF shown inline (PDFKit).
private struct PDFPreview: UIViewRepresentable {
    let url: URL

    func makeUIView(context: Context) -> PDFView {
        let view = PDFView()
        view.autoScales = true
        view.displayMode = .singlePageContinuous
        view.document = PDFDocument(url: url)
        return view
    }

    func updateUIView(_ view: PDFView, context: Context) {
        if view.document?.documentURL != url { view.document = PDFDocument(url: url) }
    }
}
