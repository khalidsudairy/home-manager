import Foundation
import PDFKit
import UIKit

/// Document files: kept on the device in Application Support/Files, and uploaded to the private
/// Supabase bucket `household-files` when Supabase is configured (docs/DATA_MODEL.md › Files).
@MainActor
final class FileService {
    static let bucket = "household-files"

    private let client: SupabaseClient?

    init(client: SupabaseClient?) {
        self.client = client
    }

    static var directory: URL {
        let base = (try? FileManager.default.url(for: .applicationSupportDirectory, in: .userDomainMask, appropriateFor: nil, create: true))
            ?? FileManager.default.temporaryDirectory
        let folder = base.appending(path: "Files", directoryHint: .isDirectory)
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        return folder
    }

    /// Where a document's file is (or would be) on this device.
    static func localURL(for document: StaffDocument) -> URL? {
        guard let fileName = document.fileName else { return nil }
        return directory.appending(path: "\(document.id)-\(safe(fileName))")
    }

    static func hasLocalFile(_ document: StaffDocument) -> Bool {
        guard let url = localURL(for: document) else { return false }
        return FileManager.default.fileExists(atPath: url.path(percentEncoded: false))
    }

    /// Storage path: `<household_id>/staff/<staffId>/<file>` or `<household_id>/assets/<assetId>/<file>`.
    static func storagePath(householdId: String, document: StaffDocument) -> String? {
        guard let fileName = document.fileName else { return nil }
        let folder: String
        switch document.ownerType {
        case .staff: folder = "staff"
        case .asset: folder = "assets"
        case .property: folder = "properties"
        case .project: folder = "projects"
        }
        return "\(householdId)/\(folder)/\(document.ownerId)/\(document.id)-\(safe(fileName))"
    }

    private static func safe(_ name: String) -> String {
        let allowed = CharacterSet.alphanumerics.union(CharacterSet(charactersIn: "._-"))
        let cleaned = name.unicodeScalars.map { allowed.contains($0) ? String($0) : "-" }.joined()
        return cleaned.isEmpty ? "file" : cleaned
    }

    /// Saves the picked or scanned file next to the document record.
    func saveLocal(_ data: Data, for document: StaffDocument) throws {
        guard let url = Self.localURL(for: document) else { return }
        try data.write(to: url, options: [.atomic, .completeFileProtection])
    }

    /// Uploads the local file and returns the storage path, or nil in preview mode.
    func upload(_ document: StaffDocument, householdId: String?) async throws -> String? {
        guard let client, let householdId, let url = Self.localURL(for: document),
              let path = Self.storagePath(householdId: householdId, document: document) else { return nil }
        let data = try Data(contentsOf: url)
        try await client.upload(bucket: Self.bucket, path: path, data: data, contentType: Self.contentType(for: url))
        return path
    }

    /// The local file, downloading it from storage first if this device doesn't have it.
    func fileURL(for document: StaffDocument) async throws -> URL? {
        guard let url = Self.localURL(for: document) else { return nil }
        if FileManager.default.fileExists(atPath: url.path(percentEncoded: false)) { return url }
        guard let client, let path = document.path else { return nil }
        let data = try await client.download(bucket: Self.bucket, path: path)
        try data.write(to: url, options: [.atomic, .completeFileProtection])
        return url
    }

    static func contentType(for url: URL) -> String {
        switch url.pathExtension.lowercased() {
        case "pdf": "application/pdf"
        case "jpg", "jpeg": "image/jpeg"
        case "png": "image/png"
        case "heic": "image/heic"
        default: "application/octet-stream"
        }
    }

    /// Joins scanned pages into one PDF.
    static func pdf(from images: [UIImage]) -> Data? {
        let document = PDFDocument()
        for (index, image) in images.enumerated() {
            if let page = PDFPage(image: image) {
                document.insert(page, at: index)
            }
        }
        return document.pageCount > 0 ? document.dataRepresentation() : nil
    }

    static func pageCount(ofPDF data: Data) -> Int? {
        PDFDocument(data: data)?.pageCount
    }
}
