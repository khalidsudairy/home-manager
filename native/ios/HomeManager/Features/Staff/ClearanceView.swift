import SwiftUI
import UIKit

/// Final clearance letter (مخالصة نهائية), port of src/app/staff/[id]/clearance.tsx: lines owed and
/// deducted with totals, the legal note, bilingual letter text, both signatures, save, and a PDF
/// to print or share.
struct ClearanceView: View {
    let person: Staff

    @Environment(HouseholdStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @Environment(\.accent) private var accent
    @State private var lastDay = Dates.todayISO()
    @State private var lines: [ClearanceLine] = []
    /// What's typed in each line's amount field, by line id (may be mid-edit, e.g. "12.").
    @State private var amountTexts: [String: String] = [:]
    @State private var notes = ""
    @State private var employerSignature: String?
    @State private var workerSignature: String?
    @State private var loaded = false
    @State private var saved = false
    @State private var pdfURL: URL?

    private var existing: Clearance? { store.data.clearances.first { $0.staffId == person.id } }

    var body: some View {
        let owed = lines.filter { $0.kind == .owed }.reduce(0) { $0 + $1.amount }
        let deducted = lines.filter { $0.kind == .deducted }.reduce(0) { $0 + $1.amount }
        let net = StaffExtras.clearanceTotal(lines)
        let text = ClearanceLetter.text(person, household: household, lastDay: Dates.isValidISODate(lastDay) ? lastDay : Dates.todayISO())
        NavigationStack {
            Form {
                Section {
                    Text(L.t("clearanceSub", "name", person.name)).foregroundStyle(Palette.muted)
                    Label {
                        Text(L.t("legalNote"))
                    } icon: {
                        Image(systemName: "exclamationmark.triangle.fill").foregroundStyle(Palette.warning)
                    }
                    .font(.footnote)
                    ISODatePicker(title: L.t("lastWorkingDay"), value: $lastDay)
                }

                ForEach(lines) { item in
                    let line = binding(item.id)
                    Section {
                        Picker(L.t("owed"), selection: line.kind) {
                            Text(L.t("owed")).tag(ClearanceLineKind.owed)
                            Text(L.t("deducted")).tag(ClearanceLineKind.deducted)
                        }
                        .pickerStyle(.segmented)
                        TextField(L.t("lineLabelEn"), text: line.labelEn)
                            .environment(\.layoutDirection, .leftToRight)
                        TextField(L.t("lineLabelAr"), text: line.labelAr)
                            .environment(\.layoutDirection, .rightToLeft)
                        // The typed text is kept per line: rebuilding it from the number on every
                        // keystroke turned "12." back into "0", so decimals couldn't be typed.
                        AmountField(title: L.t("amount"), text: Binding(
                            get: { amountTexts[item.id] ?? Amounts.editable(line.wrappedValue.amount) },
                            set: { text in
                                amountTexts[item.id] = text
                                if let amount = Amounts.parse(text) {
                                    line.wrappedValue.amount = amount
                                } else if text.trimmingCharacters(in: .whitespaces).isEmpty {
                                    line.wrappedValue.amount = 0
                                }
                            }
                        ))
                        Button(L.t("delete"), role: .destructive) {
                            lines.removeAll { $0.id == item.id }
                        }
                    }
                }

                Section {
                    Button {
                        lines.append(ClearanceLine(id: IDs.new("cl"), labelEn: "", labelAr: "", amount: 0, kind: .owed))
                    } label: {
                        Label(L.t("addLine"), systemImage: "plus")
                    }
                }

                Section {
                    LabeledContent(L.t("owed"), value: Fmt.money(owed))
                    LabeledContent(L.t("deducted"), value: Fmt.minusMoney(deducted))
                    LabeledContent {
                        Text(Fmt.money(net)).font(.headline.monospacedDigit())
                    } label: {
                        Text(L.t("netSettlement")).font(.headline)
                    }
                }
                .monospacedDigit()

                Section(L.t("notes")) {
                    TextField(L.t("optional"), text: $notes, axis: .vertical)
                }

                Section(L.t("letterPreview")) {
                    Text(text.en)
                        .multilineTextAlignment(.leading)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .environment(\.layoutDirection, .leftToRight)
                    Text(text.ar)
                        .multilineTextAlignment(.leading)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .environment(\.layoutDirection, .rightToLeft)
                }

                Section {
                    SignaturePad(label: L.t("employerSignature"), value: $employerSignature)
                    SignaturePad(label: "\(L.t("workerSignature")) · \(person.name)", value: $workerSignature)
                } footer: {
                    if let signedOn = existing?.signedOn {
                        Text(L.t("signedOnLabel", "date", Fmt.date(signedOn)))
                    }
                }

                Section {
                    Button(action: makePDF) {
                        Label(L.t("printPdf"), systemImage: "printer")
                    }
                    if let pdfURL {
                        ShareLink(item: pdfURL) { Label(L.t("printPdf"), systemImage: "square.and.arrow.up") }
                        Button { ClearanceLetter.print(pdfURL) } label: { Label(L.t("printLabel"), systemImage: "printer.fill") }
                    }
                    if saved {
                        Label(L.t("done"), systemImage: "checkmark.circle").foregroundStyle(Palette.success)
                    }
                }
            }
            .navigationTitle(L.t("clearanceTitle"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button { dismiss() } label: { Label(L.t("close"), systemImage: "xmark") }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(action: save) { Label(L.t("saveClearance"), systemImage: "checkmark") }
                }
            }
            .onAppear(perform: load)
        }
    }

    /// A binding to one line by id (safe while lines are being removed).
    private func binding(_ id: String) -> Binding<ClearanceLine> {
        Binding(
            get: { lines.first { $0.id == id } ?? ClearanceLine(id: id, labelEn: "", labelAr: "", amount: 0, kind: .owed) },
            set: { newValue in
                if let index = lines.firstIndex(where: { $0.id == id }) { lines[index] = newValue }
            }
        )
    }

    /// English text uses the household name; Arabic text the Arabic name (then the name, then "منزلنا").
    private var household: HouseholdName.Letter {
        HouseholdName.letter(name: store.preferences.householdName, nameAr: store.preferences.householdNameAr)
    }

    private func load() {
        guard !loaded else { return }
        loaded = true
        if let existing {
            lastDay = existing.lastDay
            lines = existing.lines
            notes = existing.notes ?? ""
            employerSignature = existing.employerSignature
            workerSignature = existing.workerSignature
        } else {
            lastDay = person.endDate ?? Dates.todayISO()
            lines = StaffExtras.defaultClearanceLines(person, data: store.data.staffData, lastDay: lastDay) { IDs.new("cl") }
        }
    }

    private func record() -> Clearance {
        let signed = employerSignature != nil && workerSignature != nil
        return Clearance(
            id: existing?.id ?? IDs.new("clr"),
            staffId: person.id,
            createdOn: existing?.createdOn ?? Dates.todayISO(),
            lastDay: lastDay,
            lines: lines,
            notes: HouseholdStore.clean(notes),
            employerSignature: employerSignature,
            workerSignature: workerSignature,
            signedOn: signed ? existing?.signedOn ?? Dates.todayISO() : nil
        )
    }

    private func save() {
        store.save(record())
        saved = true
    }

    private func makePDF() {
        pdfURL = ClearanceLetter.pdf(record(), person: person, household: household)
    }
}

/// The letter text and the printable PDF.
@MainActor
enum ClearanceLetter {
    /// The exact English and Arabic templates of the web letter (clearance.tsx `letterText`). The
    /// nationality reads as an adjective in each language ("Filipino" / "الفلبينية"); values not in
    /// the list stay as typed.
    static func text(_ staff: Staff, household: HouseholdName.Letter, lastDay: ISODate) -> (en: String, ar: String) {
        let iq = staff.iqama?.number ?? "—"
        let pp = staff.passport?.number ?? "—"
        let roleEn = L.t("role_\(staff.role.rawValue)", lang: .en).lowercased()
        let roleAr = L.t("role_\(staff.role.rawValue)", lang: .ar)
        let en = "I, \(staff.name), of \(Nationalities.adjective(staff.nationality, lang: .en)) nationality, holder of iqama no. \(iq) and passport no. \(pp), confirm that I worked for \(household.en) as a \(roleEn) from \(Fmt.date(staff.startDate, lang: .en)) to \(Fmt.date(lastDay, lang: .en)). I have received in full all my dues listed below, and I have no further claims against my employer."
        let ar = "أقر أنا \(staff.name)، الجنسية \(Nationalities.adjective(staff.nationality, lang: .ar))، حامل الإقامة رقم \(iq) وجواز السفر رقم \(pp)، بأنني عملت لدى \(household.ar) بمهنة \(roleAr) من \(Fmt.date(staff.startDate, lang: .ar)) حتى \(Fmt.date(lastDay, lang: .ar))، وأنني استلمت كامل مستحقاتي المبينة أدناه، ولا يحق لي المطالبة بأي مستحقات أخرى تجاه صاحب العمل."
        return (en, ar)
    }

    /// Renders the letter to an A4 PDF in the temporary folder.
    static func pdf(_ clearance: Clearance, person: Staff, household: HouseholdName.Letter) -> URL? {
        let page = CGSize(width: 595, height: 842)
        let view = ClearancePage(clearance: clearance, person: person, text: text(person, household: household, lastDay: clearance.lastDay))
            .frame(width: page.width, height: page.height)
            .environment(\.colorScheme, .light)
        let renderer = ImageRenderer(content: view)
        let safeName = person.name.filter { $0.isLetter || $0.isNumber || $0 == " " }.replacingOccurrences(of: " ", with: "-")
        let url = FileManager.default.temporaryDirectory.appending(path: "Clearance-\(safeName.isEmpty ? "letter" : safeName).pdf")
        var ok = false
        renderer.render { size, draw in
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

    static func print(_ url: URL) {
        let controller = UIPrintInteractionController.shared
        let info = UIPrintInfo(dictionary: nil)
        info.outputType = .general
        info.jobName = url.deletingPathExtension().lastPathComponent
        controller.printInfo = info
        controller.printingItem = url
        controller.present(animated: true)
    }
}

/// The printed page: titles, both texts side by side, the lines table, notes and signatures.
private struct ClearancePage: View {
    let clearance: Clearance
    let person: Staff
    let text: (en: String, ar: String)

    var body: some View {
        let net = StaffExtras.clearanceTotal(clearance.lines)
        let signed = clearance.signedOn ?? Dates.todayISO()
        VStack(alignment: .leading, spacing: 16) {
            HStack(alignment: .top, spacing: 24) {
                Text(verbatim: "Final clearance").font(.system(size: 20, weight: .bold))
                    .frame(maxWidth: .infinity, alignment: .leading)
                Text(verbatim: "مخالصة نهائية").font(.system(size: 20, weight: .bold))
                    .frame(maxWidth: .infinity, alignment: .trailing)
            }
            HStack(alignment: .top, spacing: 24) {
                Text(verbatim: text.en).font(.system(size: 11)).lineSpacing(3)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .environment(\.layoutDirection, .leftToRight)
                Text(verbatim: text.ar).font(.system(size: 11)).lineSpacing(3)
                    .multilineTextAlignment(.trailing)
                    .frame(maxWidth: .infinity, alignment: .trailing)
                    .environment(\.layoutDirection, .rightToLeft)
            }
            VStack(spacing: 0) {
                ForEach(clearance.lines) { line in
                    row(line.labelEn, "\(line.kind == .deducted ? "−" : "")\(Fmt.number(line.amount)) SAR", line.labelAr, bold: false)
                    Rectangle().fill(Color(hex: 0xDDDDDD)).frame(height: 1)
                }
                row("Net settlement", "\(Fmt.number(net)) SAR", "صافي التسوية", bold: true)
                Rectangle().fill(Color(hex: 0x111111)).frame(height: 2)
            }
            if let notes = clearance.notes {
                Text(verbatim: notes).font(.system(size: 11))
            }
            Spacer(minLength: 12)
            HStack(alignment: .bottom) {
                signature(clearance.employerSignature, caption: "Employer · صاحب العمل")
                Spacer()
                signature(clearance.workerSignature, caption: "\(person.name) · العامل")
            }
            Text(verbatim: "\(Fmt.date(signed, lang: .en)) · \(Fmt.date(signed, lang: .ar))")
                .font(.system(size: 9)).foregroundStyle(Color(hex: 0x666666))
        }
        .padding(32)
        .foregroundStyle(Color(hex: 0x111111))
        .background(Color.white)
        .environment(\.layoutDirection, .leftToRight)
    }

    private func row(_ en: String, _ amount: String, _ ar: String, bold: Bool) -> some View {
        HStack {
            Text(verbatim: en).frame(maxWidth: .infinity, alignment: .leading)
            Text(verbatim: amount).monospacedDigit().frame(width: 130)
            Text(verbatim: ar).frame(maxWidth: .infinity, alignment: .trailing).environment(\.layoutDirection, .rightToLeft)
        }
        .font(.system(size: 11, weight: bold ? .bold : .regular))
        .padding(.vertical, 5)
    }

    private func signature(_ data: String?, caption: String) -> some View {
        VStack(spacing: 4) {
            Group {
                if let data {
                    SignaturePath.path(data, in: CGSize(width: 240, height: 96))
                        .stroke(Color(hex: 0x111111), style: StrokeStyle(lineWidth: 2.2, lineCap: .round, lineJoin: .round))
                } else {
                    Color.clear
                }
            }
            .frame(width: 240, height: 96)
            Text(verbatim: caption).font(.system(size: 10))
        }
    }
}
