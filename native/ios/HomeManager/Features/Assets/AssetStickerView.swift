import CoreImage
import CoreImage.CIFilterBuiltins
import SwiftUI
import UIKit

/// QR sticker for an asset (assets/[id]/sticker.tsx). Scanning it opens `homemanager://assets/<id>`,
/// so staff can report a problem with the right item. Prints four stickers on a page.
struct AssetStickerView: View {
    let asset: Asset
    @Environment(HouseholdStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @Environment(\.accent) private var accent
    @State private var pdfURL: URL?

    static func link(for asset: Asset) -> String { "homemanager://assets/\(asset.id)" }

    var body: some View {
        let property = PropertyName.of(id: asset.propertyId, in: store)
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    Text(L.t("qrStickerBody")).font(.subheadline).foregroundStyle(Palette.muted).multilineTextAlignment(.center)
                    Sticker(asset: asset, property: property, size: 200)
                        .padding(12)
                        .background(Color.white, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                        .shadow(color: Palette.shadow, radius: 8, y: 2)
                    Button(action: print) {
                        Label(L.t("printLabel"), systemImage: "printer").frame(maxWidth: .infinity).padding(.vertical, 6)
                    }
                    .primaryActionStyle(accent)
                    if let pdfURL {
                        ShareLink(item: pdfURL) {
                            Label(L.t("printPdf"), systemImage: "square.and.arrow.up").frame(maxWidth: .infinity).padding(.vertical, 6)
                        }
                        .secondaryActionStyle()
                    }
                }
                .padding(Space.screen)
                .readableWidth(480)
            }
            .navigationTitle(L.t("qrSticker"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button { dismiss() } label: { Label(L.t("close"), systemImage: "xmark") }
                }
            }
            .task { pdfURL = makePDF(property: property) }
        }
    }

    private func makePDF(property: String) -> URL? {
        let page = CGSize(width: 595, height: 842)
        let sheet = VStack(spacing: 16) {
            ForEach(0..<2, id: \.self) { _ in
                HStack(spacing: 16) {
                    ForEach(0..<2, id: \.self) { _ in
                        Sticker(asset: asset, property: property, size: 160)
                            .padding(14)
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color(hex: 0x999999), style: StrokeStyle(lineWidth: 1, dash: [4])))
                    }
                }
            }
        }
        .padding(24)
        .frame(width: page.width, height: page.height, alignment: .top)
        .background(Color.white)
        .environment(\.colorScheme, .light)
        let renderer = ImageRenderer(content: sheet)
        let url = FileManager.default.temporaryDirectory.appending(path: "Sticker-\(asset.id).pdf")
        var ok = false
        renderer.render { _, draw in
            var box = CGRect(origin: .zero, size: page)
            guard let context = CGContext(url as CFURL, mediaBox: &box, nil) else { return }
            context.beginPDFPage(nil)
            draw(context)
            context.endPDFPage()
            context.closePDF()
            ok = true
        }
        return ok ? url : nil
    }

    private func print() {
        guard let url = pdfURL ?? makePDF(property: PropertyName.of(id: asset.propertyId, in: store)) else { return }
        pdfURL = url
        ClearanceLetter.print(url)
    }
}

private struct Sticker: View {
    let asset: Asset
    let property: String
    let size: CGFloat

    var body: some View {
        VStack(spacing: 6) {
            if let image = QRCode.image(for: AssetStickerView.link(for: asset), size: size) {
                Image(uiImage: image)
                    .interpolation(.none)
                    .resizable()
                    .frame(width: size, height: size)
                    .accessibilityLabel(L.t("qrSticker"))
            }
            Text(verbatim: asset.name).font(.system(size: 15, weight: .bold)).foregroundStyle(Color(hex: 0x111111))
            Text(verbatim: property).font(.system(size: 12)).foregroundStyle(Color(hex: 0x555555))
        }
    }
}

/// QR images with CoreImage's built-in generator.
enum QRCode {
    static func image(for text: String, size: CGFloat) -> UIImage? {
        let filter = CIFilter.qrCodeGenerator()
        filter.message = Data(text.utf8)
        filter.correctionLevel = "M"
        guard let output = filter.outputImage else { return nil }
        let scale = max(size / output.extent.width, 1) * 3
        let scaled = output.transformed(by: CGAffineTransform(scaleX: scale, y: scale))
        let context = CIContext()
        guard let cgImage = context.createCGImage(scaled, from: scaled.extent) else { return nil }
        return UIImage(cgImage: cgImage)
    }
}

/// Deep links: `homemanager://assets/<id>` (from the QR sticker).
enum DeepLink {
    static func assetID(from url: URL) -> String? {
        guard url.scheme == "homemanager", url.host() == "assets" else { return nil }
        let id = url.pathComponents.filter { $0 != "/" }.first
        return id?.isEmpty == false ? id : nil
    }
}
