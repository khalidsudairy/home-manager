import PhotosUI
import SwiftUI
import Vision
import VisionKit

/// Read a Saudi e-invoice (ZATCA) QR from the camera, a receipt photo or pasted text, then open the
/// expense form filled in (expenses/scan.tsx). The store is matched by VAT number, then by name.
struct ReceiptScanView: View {
    enum Step: Equatable {
        case scan
        case form(ReceiptQR?)
    }

    @Environment(\.dismiss) private var dismiss
    @State private var step: Step = .scan
    @State private var text = ""
    @State private var result: ReceiptQR?
    @State private var error: String?
    @State private var showCamera = false
    @State private var photo: PhotosPickerItem?

    var body: some View {
        switch step {
        case .form(let qr):
            ExpenseFormView(existing: nil, qr: qr)
        case .scan:
            NavigationStack {
                Form {
                    Section {
                        Text(L.t("receiptBody")).foregroundStyle(Palette.muted)
                        if QRScannerView.isAvailable {
                            Button { showCamera = true } label: { Label(L.t("scanReceipt"), systemImage: "qrcode.viewfinder") }
                        }
                        PhotosPicker(selection: $photo, matching: .images) {
                            Label(L.t("chooseReceipt"), systemImage: "photo")
                        }
                    }
                    Section {
                        TextField(L.t("pasteQR"), text: $text, axis: .vertical)
                            .textInputAutocapitalization(.never)
                            .autocorrectionDisabled()
                            .font(.footnote.monospaced())
                        Button(L.t("readQR")) { accept(text.trimmingCharacters(in: .whitespacesAndNewlines)) }
                            .disabled(text.trimmingCharacters(in: .whitespaces).isEmpty)
                        Button(L.t("tryExample"), action: sample)
                    }
                    if let error {
                        Section {
                            Label {
                                Text(error)
                            } icon: {
                                Image(systemName: "exclamationmark.triangle.fill").foregroundStyle(Palette.warning)
                            }
                        }
                    }
                    if let result {
                        Section {
                            LabeledContent(L.t("seller"), value: result.seller)
                            LabeledContent(L.t("vatNumber"), value: result.vatNumber)
                            LabeledContent(L.t("date"), value: result.timestamp.replacingOccurrences(of: "T", with: " ").replacingOccurrences(of: "Z", with: ""))
                            LabeledContent(L.t("vat"), value: Fmt.money(result.vat))
                            LabeledContent {
                                Text(Fmt.money(result.total)).font(.headline.monospacedDigit())
                            } label: {
                                Text(L.t("total")).font(.headline)
                            }
                            Button {
                                step = .form(result)
                            } label: {
                                Label(L.t("useThis"), systemImage: "checkmark")
                            }
                        }
                    }
                    Section {
                        Button(L.t("enterByHand")) { step = .form(nil) }
                    } footer: {
                        Text(L.t("photoReadNote"))
                    }
                }
                .navigationTitle(L.t("receiptTitle"))
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button { dismiss() } label: { Label(L.t("cancel"), systemImage: "xmark") }
                    }
                }
                .onChange(of: photo) { _, item in
                    guard let item else { return }
                    Task { await readPhoto(item) }
                }
                .fullScreenCover(isPresented: $showCamera) {
                    NavigationStack {
                        QRScannerView { payload in
                            showCamera = false
                            accept(payload)
                        }
                        .ignoresSafeArea()
                        .toolbar {
                            ToolbarItem(placement: .cancellationAction) {
                                Button { showCamera = false } label: { Label(L.t("close"), systemImage: "xmark") }
                            }
                        }
                    }
                }
            }
        }
    }

    private func accept(_ raw: String?) {
        guard let raw, !raw.isEmpty else {
            result = nil
            error = L.t("qrNotFound")
            return
        }
        guard let qr = Zatca.decode(raw) else {
            result = nil
            error = L.t("qrInvalid")
            return
        }
        error = nil
        result = qr
    }

    private func sample() {
        let formatter = ISO8601DateFormatter()
        formatter.formatOptions = [.withInternetDateTime]
        let qr = ReceiptQR(seller: "Panda Retail Co.", vatNumber: "300000000000003", timestamp: formatter.string(from: .now),
                           total: 128.75, vat: 16.79)
        accept(Zatca.encode(qr))
    }

    private func readPhoto(_ item: PhotosPickerItem) async {
        do {
            guard let data = try await item.loadTransferable(type: Data.self),
                  let image = UIImage(data: data)?.cgImage else {
                accept(nil)
                return
            }
            accept(try QRScannerView.detectQR(in: image))
        } catch {
            accept(nil)
        }
    }
}

/// VisionKit live scanner limited to QR codes; reports the first one it reads.
struct QRScannerView: UIViewControllerRepresentable {
    var onFound: (String) -> Void

    static var isAvailable: Bool {
        DataScannerViewController.isSupported && DataScannerViewController.isAvailable
    }

    /// Reads a QR code from a still photo with Vision.
    static func detectQR(in image: CGImage) throws -> String? {
        let request = VNDetectBarcodesRequest()
        request.symbologies = [.qr]
        let handler = VNImageRequestHandler(cgImage: image, options: [:])
        try handler.perform([request])
        return request.results?.compactMap(\.payloadStringValue).first
    }

    func makeUIViewController(context: Context) -> DataScannerViewController {
        let scanner = DataScannerViewController(
            recognizedDataTypes: [.barcode(symbologies: [.qr])],
            qualityLevel: .balanced,
            recognizesMultipleItems: false,
            isHighFrameRateTrackingEnabled: false,
            isHighlightingEnabled: true
        )
        scanner.delegate = context.coordinator
        return scanner
    }

    func updateUIViewController(_ scanner: DataScannerViewController, context: Context) {
        if !scanner.isScanning {
            try? scanner.startScanning()
        }
    }

    static func dismantleUIViewController(_ scanner: DataScannerViewController, coordinator: Coordinator) {
        scanner.stopScanning()
    }

    func makeCoordinator() -> Coordinator { Coordinator(onFound: onFound) }

    /// Not marked @MainActor: it takes the delegate protocol's isolation (VisionKit calls it on main).
    final class Coordinator: NSObject, DataScannerViewControllerDelegate {
        let onFound: (String) -> Void
        private var done = false

        init(onFound: @escaping (String) -> Void) { self.onFound = onFound }

        func dataScanner(_ dataScanner: DataScannerViewController, didAdd addedItems: [RecognizedItem], allItems: [RecognizedItem]) {
            guard !done else { return }
            for item in addedItems {
                if case .barcode(let barcode) = item, let payload = barcode.payloadStringValue {
                    done = true
                    onFound(payload)
                    return
                }
            }
        }
    }
}
