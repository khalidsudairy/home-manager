import SwiftUI

/// Signature path data, the web's format (SignaturePad.tsx): SVG "M x y L x y …" on a 300×120 box,
/// coordinates rounded to 0.1.
enum SignaturePath {
    static let width: CGFloat = 300
    static let height: CGFloat = 120

    /// Strokes (lists of points in box coordinates) from path data. Only M and L are used.
    static func strokes(from data: String) -> [[CGPoint]] {
        var strokes: [[CGPoint]] = []
        var numbers: [Double] = []
        var command: Character = "M"
        func flush() {
            var index = 0
            while index + 1 < numbers.count {
                let point = CGPoint(x: numbers[index], y: numbers[index + 1])
                if command == "M" || strokes.isEmpty {
                    strokes.append([point])
                    command = "L" // further pairs after M are line-tos (SVG rule)
                } else {
                    strokes[strokes.count - 1].append(point)
                }
                index += 2
            }
            numbers.removeAll()
        }
        var token = ""
        func endToken() {
            if let value = Double(token) { numbers.append(value) }
            token = ""
        }
        for ch in data {
            if ch == "M" || ch == "L" || ch == "m" || ch == "l" {
                endToken()
                flush()
                command = ch == "M" || ch == "m" ? "M" : "L"
            } else if ch == " " || ch == "," || ch == "\n" {
                endToken()
            } else {
                token.append(ch)
            }
        }
        endToken()
        flush()
        return strokes
    }

    /// "12.3" or "12" — like JS `Math.round(n * 10) / 10` printed as a number.
    static func format(_ value: CGFloat) -> String {
        let rounded = (Double(value) * 10).rounded() / 10
        return rounded == rounded.rounded() ? String(Int(rounded)) : String(rounded)
    }

    static func point(_ p: CGPoint, in size: CGSize) -> String {
        let x = size.width > 0 ? p.x / size.width * width : 0
        let y = size.height > 0 ? p.y / size.height * height : 0
        return "\(format(min(max(x, 0), width))) \(format(min(max(y, 0), height)))"
    }

    /// A SwiftUI path scaled from the box to `size`.
    static func path(_ data: String, in size: CGSize) -> Path {
        var path = Path()
        let sx = size.width / width
        let sy = size.height / height
        for stroke in strokes(from: data) {
            guard let first = stroke.first else { continue }
            path.move(to: CGPoint(x: first.x * sx, y: first.y * sy))
            if stroke.count == 1 {
                path.addLine(to: CGPoint(x: first.x * sx + 0.5, y: first.y * sy))
            }
            for point in stroke.dropFirst() {
                path.addLine(to: CGPoint(x: point.x * sx, y: point.y * sy))
            }
        }
        return path
    }
}

/// Draw a signature with a finger (or Apple Pencil). Always dark ink on white, like paper.
struct SignaturePad: View {
    var label: String
    @Binding var value: String?

    @State private var drawing = ""
    /// True while a finger is down (the next point continues the stroke).
    @State private var strokeOpen = false

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text(label).font(.subheadline.weight(.semibold))
                Spacer()
                Button(L.t("clearSignature")) {
                    drawing = ""
                    value = nil
                }
                .font(.subheadline.weight(.semibold))
                .disabled((value ?? "").isEmpty)
            }
            GeometryReader { proxy in
                let size = proxy.size
                ZStack {
                    Color.white
                    SignaturePath.path(drawing, in: size)
                        .stroke(Color(hex: 0x111111), style: StrokeStyle(lineWidth: 2.2, lineCap: .round, lineJoin: .round))
                    if drawing.isEmpty {
                        Text(L.t("signHere"))
                            .font(.caption.weight(.medium))
                            .foregroundStyle(Color(hex: 0x8A8A8A))
                            .frame(maxHeight: .infinity, alignment: .bottom)
                            .padding(.bottom, 10)
                    }
                }
                .contentShape(Rectangle())
                // High priority so drawing inside a scrolling form doesn't scroll the form.
                .highPriorityGesture(
                    DragGesture(minimumDistance: 0, coordinateSpace: .local)
                        .onChanged { gesture in
                            let point = SignaturePath.point(gesture.location, in: size)
                            if strokeOpen {
                                drawing += " L\(point)"
                            } else {
                                drawing += "\(drawing.isEmpty ? "" : " ")M\(point)"
                                strokeOpen = true
                            }
                        }
                        .onEnded { _ in
                            let trimmed = drawing.trimmingCharacters(in: .whitespaces)
                            value = trimmed.isEmpty ? nil : trimmed
                            strokeOpen = false
                        }
                )
            }
            .aspectRatio(SignaturePath.width / SignaturePath.height, contentMode: .fit)
            .clipShape(RoundedRectangle(cornerRadius: Radius.card, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: Radius.card, style: .continuous).strokeBorder(Palette.lineStrong))
            .environment(\.layoutDirection, .leftToRight)
            .accessibilityElement()
            .accessibilityLabel(label)
            .accessibilityValue((value ?? "").isEmpty ? L.t("signHere") : L.t("saved"))
        }
        .onAppear { drawing = value ?? "" }
    }
}
