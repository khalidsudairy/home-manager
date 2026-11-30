import Foundation
import PDFKit
import UIKit

/// A file picked, imported, scanned or photographed, before it's stored.
struct PickedFile: Sendable, Equatable {
    var name: String
    var mime: String
    var data: Data

    var size: Int { data.count }
    var isImage: Bool { mime.hasPrefix("image/") }
}

/// Saving and showing photos and documents, port of src/sync/files.ts.
/// - Connected account: upload to the private bucket `household-files` at
///   `<householdId>/<folder>/<name>` and keep only the path; show through 1-hour signed URLs.
/// - Sample-data mode: keep a copy of files up to 2 MB on the device as a `data:` URL
///   (never pushed to the server; SyncService also strips it).
@MainActor
final class FileService {
    static let bucket = "household-files"
    /// Sample-data mode keeps files under this size (same limit as the web).
    static let localLimitBytes = 2_000_000
    static let signedURLSeconds = 3600

    enum SaveError: Error, LocalizedError {
        case tooLarge
        case upload(String)

        var errorDescription: String? {
            switch self {
            case .tooLarge: L.t("fileTooLarge")
            case .upload(let message): L.t("uploadFailed", "message", message)
            }
        }
    }

    private let client: SupabaseClient?
    /// The connected household's id, or nil in sample-data mode. Set by AppServices.
    var connectedHousehold: () -> String? = { nil }

    private var signed: [String: (url: URL, expires: Date)] = [:]
    private let images = NSCache<NSString, UIImage>()

    init(client: SupabaseClient?) {
        self.client = client
    }

    // MARK: - Names and data URLs

    /// `safeName` in files.ts: anything but letters, digits, `_`, `.` and `-` becomes `_`; last 80 characters.
    static func safeName(_ name: String) -> String {
        var out = ""
        var lastWasReplaced = false
        for scalar in name.unicodeScalars {
            let ok = (scalar.isASCII && (CharacterSet.alphanumerics.contains(scalar))) || scalar == "_" || scalar == "." || scalar == "-"
            if ok {
                out.unicodeScalars.append(scalar)
                lastWasReplaced = false
            } else if !lastWasReplaced {
                out.append("_")
                lastWasReplaced = true
            }
        }
        return String(out.suffix(80))
    }

    static func dataURL(_ data: Data, mime: String) -> String {
        "data:\(mime);base64,\(data.base64EncodedString())"
    }

    static func data(fromDataURL url: String) -> Data? {
        guard url.hasPrefix("data:"), let comma = url.firstIndex(of: ",") else { return nil }
        return Data(base64Encoded: String(url[url.index(after: comma)...]))
    }

    /// Photos are stored as JPEGs at most 1600 px on the long side (DATA_MODEL.md › Files).
    static func jpeg(_ image: UIImage, maxSide: CGFloat = 1600, quality: CGFloat = 0.7) -> Data? {
        let size = image.size
        let longest = max(size.width, size.height)
        let scale = longest > maxSide ? maxSide / longest : 1
        let target = CGSize(width: (size.width * scale).rounded(), height: (size.height * scale).rounded())
        let format = UIGraphicsImageRendererFormat.default()
        format.scale = 1
        let resized = UIGraphicsImageRenderer(size: target, format: format).image { _ in
            image.draw(in: CGRect(origin: .zero, size: target))
        }
        return resized.jpegData(compressionQuality: quality)
    }

    /// A picked photo as a resized JPEG.
    static func photo(_ image: UIImage, name: String) -> PickedFile? {
        guard let data = jpeg(image) else { return nil }
        let base = (name as NSString).deletingPathExtension
        return PickedFile(name: "\(base.isEmpty ? "photo" : base).jpg", mime: "image/jpeg", data: data)
    }

    static func mime(forExtension ext: String) -> String {
        switch ext.lowercased() {
        case "pdf": "application/pdf"
        case "jpg", "jpeg": "image/jpeg"
        case "png": "image/png"
        case "heic": "image/heic"
        case "gif": "image/gif"
        default: "application/octet-stream"
        }
    }

    static func fileExtension(forMime mime: String?) -> String {
        switch mime ?? "" {
        case "application/pdf": "pdf"
        case "image/png": "png"
        case "image/heic": "heic"
        case "image/gif": "gif"
        case let m where m.hasPrefix("image/"): "jpg"
        default: "bin"
        }
    }

    // MARK: - Save, delete

    /// Stores a picked file. `folder` is the part after the household id (e.g. `assets/<assetId>`);
    /// `name` is the file name (an id-based name keeps paths unique).
    func save(_ picked: PickedFile, folder: String, name: String) async -> Result<StoredFile, SaveError> {
        if let client, let householdId = connectedHousehold() {
            let path = "\(householdId)/\(folder)/\(Self.safeName(name))"
            do {
                try await client.upload(bucket: Self.bucket, path: path, data: picked.data, contentType: picked.mime)
            } catch {
                return .failure(.upload(error.localizedDescription))
            }
            if picked.isImage, let image = UIImage(data: picked.data) { images.setObject(image, forKey: path as NSString) }
            return .success(StoredFile(path: path, mime: picked.mime, size: Double(picked.size)))
        }
        guard picked.size <= Self.localLimitBytes else { return .failure(.tooLarge) }
        return .success(StoredFile(dataUrl: Self.dataURL(picked.data, mime: picked.mime), mime: picked.mime, size: Double(picked.size)))
    }

    /// Removes a stored file. The record is removed either way; a leftover file is harmless.
    func delete(_ file: StoredFile?) async {
        guard let path = file?.path, let client else { return }
        try? await client.removeObjects(bucket: Self.bucket, paths: [path])
        signed[path] = nil
        images.removeObject(forKey: path as NSString)
    }

    // MARK: - Show

    /// A URL to show the file: a cached signed URL (refreshed a minute before it expires).
    func signedURL(for path: String) async -> URL? {
        if let cached = signed[path], cached.expires.timeIntervalSinceNow > 60 { return cached.url }
        guard let client else { return nil }
        guard let url = try? await client.signedURL(bucket: Self.bucket, path: path, expiresIn: Self.signedURLSeconds) else { return nil }
        signed[path] = (url, Date.now.addingTimeInterval(TimeInterval(Self.signedURLSeconds)))
        return url
    }

    /// The image of a stored photo (device copy or signed URL), cached in memory.
    func image(for file: StoredFile) async -> UIImage? {
        if let dataUrl = file.dataUrl {
            let key = "d:\(dataUrl.count):\(dataUrl.suffix(24))" as NSString
            if let cached = images.object(forKey: key) { return cached }
            guard let data = Self.data(fromDataURL: dataUrl), let image = UIImage(data: data) else { return nil }
            images.setObject(image, forKey: key)
            return image
        }
        guard let path = file.path else { return nil }
        if let cached = images.object(forKey: path as NSString) { return cached }
        guard let url = await signedURL(for: path),
              let result = try? await URLSession.shared.data(from: url),
              let image = UIImage(data: result.0) else { return nil }
        images.setObject(image, forKey: path as NSString)
        return image
    }

    /// A local file for Quick Look / Open file: decodes a data URL or downloads through a signed URL.
    func localFile(for file: StoredFile, id: String, fileName: String?) async throws -> URL? {
        let name = Self.safeName(fileName ?? "\(id).\(Self.fileExtension(forMime: file.mime))")
        let url = FileManager.default.temporaryDirectory.appending(path: "\(id)-\(name)")
        if FileManager.default.fileExists(atPath: url.path(percentEncoded: false)) { return url }
        if let dataUrl = file.dataUrl, let data = Self.data(fromDataURL: dataUrl) {
            try data.write(to: url, options: .atomic)
            return url
        }
        guard let path = file.path, let signedURL = await signedURL(for: path) else { return nil }
        let (data, response) = try await URLSession.shared.data(from: signedURL)
        if let http = response as? HTTPURLResponse, !(200..<300).contains(http.statusCode) { return nil }
        try data.write(to: url, options: .atomic)
        return url
    }

    /// Documents saved by the first iOS build kept their file in Application Support/Files.
    static func legacyLocalURL(for document: StaffDocument) -> URL? {
        guard let fileName = document.fileName else { return nil }
        let base = (try? FileManager.default.url(for: .applicationSupportDirectory, in: .userDomainMask, appropriateFor: nil, create: false))
        guard let url = base?.appending(path: "Files").appending(path: "\(document.id)-\(fileName)"),
              FileManager.default.fileExists(atPath: url.path(percentEncoded: false)) else { return nil }
        return url
    }

    /// The file of a document, ready for Quick Look.
    func fileURL(for document: StaffDocument) async throws -> URL? {
        if document.file.hasContent {
            return try await localFile(for: document.file, id: document.id, fileName: document.fileName)
        }
        return Self.legacyLocalURL(for: document)
    }

    // MARK: - Folders (mirror the web)

    /// Folder for a document's file: `staff/<id>` for staff papers, `assets/<id>` for asset
    /// documents, `<ownerType>s/<id>` otherwise (documents/new.tsx).
    static func documentFolder(ownerType: DocumentOwner, ownerId: String) -> String {
        switch ownerType {
        case .staff: "staff/\(ownerId)"
        case .asset: "assets/\(ownerId)"
        default: "\(ownerType.rawValue)s/\(ownerId)"
        }
    }

    // MARK: - PDFs

    /// Joins scanned pages into one PDF.
    static func pdf(from images: [UIImage]) -> Data? {
        let document = PDFDocument()
        for image in images {
            // Insert at the end: after a page that couldn't be made, `index` would point past the
            // last page and PDFKit throws an out-of-range exception.
            if let page = PDFPage(image: image) {
                document.insert(page, at: document.pageCount)
            }
        }
        return document.pageCount > 0 ? document.dataRepresentation() : nil
    }

    static func pageCount(ofPDF data: Data) -> Int? {
        PDFDocument(data: data)?.pageCount
    }
}
