import SwiftUI

/// Papers: iqama (with the Hijri date), passport, contract with extensions, and documents.
struct PapersTabView: View {
    var person: Staff
    var open: (ProfileSheet) -> Void

    @Environment(HouseholdStore.self) private var store
    @Environment(\.accent) private var accent
    @Environment(AppServices.self) private var services

    var body: some View {
        let today = Dates.todayISO()
        VStack(alignment: .leading, spacing: 0) {
            SectionHeader(title: L.t("keyDates"))
            datedRow(title: L.t("iqama"), symbol: "person.text.rectangle", paper: person.iqama, showHijri: true, today: today)
            LineDivider()
            datedRow(title: L.t("passport"), symbol: "book.closed", paper: person.passport, showHijri: false, today: today)
            LineDivider()
            contractRow(today: today)
            if person.contract != nil && person.status == .active {
                Button { open(.extend) } label: {
                    Label(L.t("extendContract"), systemImage: "calendar.badge.plus").frame(maxWidth: .infinity).padding(.vertical, 6)
                }
                .secondaryActionStyle()
                .padding(.top, 12)
            }

            SectionHeader(title: L.t("documents"))
            DocumentList(ownerType: .staff, ownerId: person.id)

            Button { open(.document) } label: {
                Label(L.t("addDocument"), systemImage: "doc.badge.plus").frame(maxWidth: .infinity).padding(.vertical, 6)
            }
            .primaryActionStyle(accent)
            .padding(.top, 16)

            SectionHeader(title: L.t("clearanceTitle"))
            Button { open(.clearance) } label: {
                InfoRow(title: L.t("clearanceTitle"), subtitle: L.t("clearanceSub", "name", person.name)) {
                    IconTile(systemImage: "signature")
                } trailing: {
                    Image(systemName: Symbols.chevronForward).foregroundStyle(Palette.muted)
                }
            }
            .buttonStyle(.plain)
            if !services.isPreview {
                LineDivider()
                Button { open(.login) } label: {
                    InfoRow(title: L.t("staffLogin"),
                            subtitle: person.username.map { L.t("hasLogin", "username", $0) } ?? L.t("createLogin")) {
                        IconTile(systemImage: "key")
                    } trailing: {
                        Image(systemName: Symbols.chevronForward).foregroundStyle(Palette.muted)
                    }
                }
                .buttonStyle(.plain)
            }
        }
    }

    @ViewBuilder
    private func datedRow(title: String, symbol: String, paper: NumberedPaper?, showHijri: Bool, today: ISODate) -> some View {
        if let paper {
            let days = Dates.daysBetween(today, paper.expiry)
            let tone = Tone(days: days)
            InfoRow(title: title, subtitle: "\(L.t("numberLabel", "value", paper.number)) · \(Fmt.date(paper.expiry))") {
                IconTile(systemImage: symbol, tone: tone == .success ? .neutral : tone)
            } below: {
                VStack(alignment: .leading, spacing: 4) {
                    StatusBadge(text: ExpiryText.text(days: days, date: paper.expiry), tone: tone)
                    if showHijri, let hijri = Fmt.hijri(paper.expiry) {
                        Text(L.t("hijri", "date", hijri))
                            .font(.caption)
                            .foregroundStyle(Palette.muted)
                    }
                }
                .padding(.top, 6)
            }
        } else {
            InfoRow(title: title, subtitle: L.t("notSet")) {
                IconTile(systemImage: symbol)
            }
        }
    }

    @ViewBuilder
    private func contractRow(today: ISODate) -> some View {
        if let contract = person.contract, let end = Payroll.contractEnd(person) {
            let days = Dates.daysBetween(today, end)
            let tone = Tone(days: days)
            let period = L.t("contractPeriod", ["start": Fmt.date(contract.start), "end": Fmt.date(end)])
            let extensions = contract.extensions.isEmpty ? nil : L.t("extensionsCount", "n", String(contract.extensions.count))
            InfoRow(title: L.t("contract"), subtitle: [period, extensions].compactMap { $0 }.joined(separator: " · ")) {
                IconTile(systemImage: "doc.text", tone: tone == .success ? .neutral : tone)
            } below: {
                StatusBadge(text: ExpiryText.text(days: days, date: end, kind: .contract), tone: tone)
                    .padding(.top, 6)
            }
        } else {
            InfoRow(title: L.t("contract"), subtitle: L.t("notSet")) {
                IconTile(systemImage: "doc.text")
            }
        }
    }
}

/// Documents of a staff member, asset, property or project, with expiry badges. Tapping one
/// opens the document page (details, preview, Open file, Delete). `asListRows` gives one List row
/// per document (inside a Form); otherwise they stack with dividers (inside a scroll view).
struct DocumentList: View {
    var ownerType: DocumentOwner
    var ownerId: String
    var asListRows = false

    @Environment(HouseholdStore.self) private var store
    @Environment(AppServices.self) private var services

    var body: some View {
        let docs = store.documents(ownerType: ownerType, ownerId: ownerId)
        let today = Dates.todayISO()
        if asListRows {
            if docs.isEmpty {
                Text(L.t("noDocuments")).foregroundStyle(Palette.muted)
            }
            ForEach(docs, id: \.id) { doc in
                NavigationLink(value: AppRoute.document(doc.id)) { row(doc, today: today) }
                    .contextMenu { deleteButton(doc) }
            }
        } else {
            VStack(alignment: .leading, spacing: 0) {
                if docs.isEmpty {
                    Text(L.t("noDocuments")).font(.subheadline).foregroundStyle(Palette.muted)
                }
                ForEach(Array(docs.enumerated()), id: \.element.id) { index, doc in
                    if index > 0 { LineDivider() }
                    NavigationLink(value: AppRoute.document(doc.id)) { row(doc, today: today, chevron: true) }
                    .buttonStyle(.plain)
                    .contextMenu { deleteButton(doc) }
                }
            }
        }
    }

    private func row(_ doc: StaffDocument, today: ISODate, chevron: Bool = false) -> some View {
        let days = doc.expiry.map { Dates.daysBetween(today, $0) }
        let detail = doc.pages.map { L.t("pagesCount", "n", String($0)) } ?? doc.fileName
        return InfoRow(title: doc.name,
                       subtitle: [L.t("doc_\(doc.type.rawValue)"), detail, Fmt.date(doc.addedOn)].compactMap { $0 }.joined(separator: " · ")) {
            if doc.file.isImage {
                StoredImageView(file: doc.file)
                    .frame(width: 46, height: 46)
                    .clipShape(RoundedRectangle(cornerRadius: Radius.tile, style: .continuous))
            } else {
                IconTile(systemImage: Symbols.document(doc.type))
            }
        } trailing: {
            if let days, let expiry = doc.expiry, days <= 90 {
                StatusBadge(text: ExpiryText.text(days: days, date: expiry), tone: Tone(days: days))
            }
            if chevron {
                Image(systemName: Symbols.chevronForward).foregroundStyle(Palette.muted).accessibilityHidden(true)
            }
        }
    }

    private func deleteButton(_ doc: StaffDocument) -> some View {
        Button(role: .destructive) {
            Task {
                await services.files.delete(doc.file)
                store.delete(doc)
            }
        } label: {
            Label(L.t("delete"), systemImage: "trash")
        }
    }
}
