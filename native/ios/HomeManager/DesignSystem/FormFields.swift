import SwiftUI

/// A Gregorian date picker bound to an ISO date string ('YYYY-MM-DD').
struct ISODatePicker: View {
    var title: String
    @Binding var value: ISODate
    var range: ClosedRange<Date>?

    var body: some View {
        let binding = Binding<Date>(
            get: { Dates.date(from: Dates.isValidISODate(value) ? value : Dates.todayISO()) },
            set: { value = Dates.toISODate($0) }
        )
        if let range {
            DatePicker(title, selection: binding, in: range, displayedComponents: .date)
        } else {
            DatePicker(title, selection: binding, displayedComponents: .date)
        }
    }
}

/// An optional date: a switch, then the picker. Shows the Hijri date under it when asked.
struct OptionalDatePicker: View {
    var title: String
    @Binding var value: ISODate?
    var showsHijri = false

    var body: some View {
        Toggle(title, isOn: Binding(
            get: { value != nil },
            set: { value = $0 ? (value ?? Dates.todayISO()) : nil }
        ))
        if let current = value {
            ISODatePicker(title: title, value: Binding(get: { current }, set: { value = $0 }))
                .labelsHidden()
                .frame(maxWidth: .infinity, alignment: .trailing)
            if showsHijri, let hijri = Fmt.hijri(current) {
                Text(L.t("hijri", "date", hijri))
                    .font(.footnote)
                    .foregroundStyle(Palette.muted)
            }
        }
    }
}

/// Picks a month ('YYYY-MM'). There's no month-only DatePicker, so this is a menu of months
/// around today (and around the current value).
struct MonthPicker: View {
    var title: String
    @Binding var value: MonthKey
    var monthsBack = 36
    var monthsAhead = 24

    var body: some View {
        Picker(title, selection: $value) {
            ForEach(options, id: \.self) { key in
                Text(Fmt.month(key)).tag(key)
            }
        }
        .pickerStyle(.menu)
    }

    private var options: [MonthKey] {
        let now = Dates.currentMonthKey()
        var keys = Dates.monthRange(Dates.addMonths(now, -monthsBack), Dates.addMonths(now, monthsAhead))
        if Dates.isValidMonthKey(value), !keys.contains(value) {
            keys.append(value)
            keys.sort()
        }
        return keys.reversed()
    }
}

/// A SAR amount typed as text (accepts "2,500" and Arabic-Indic digits). The caller parses it
/// with `Amounts.positive`.
struct AmountField: View {
    var title: String
    @Binding var text: String
    var error: String?

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack {
                Text(title)
                Spacer(minLength: 12)
                TextField(title, text: $text, prompt: Text(verbatim: "0"))
                    .keyboardType(.decimalPad)
                    .multilineTextAlignment(.trailing)
                    .font(.body.monospacedDigit())
                    .frame(maxWidth: 160)
                    .accessibilityLabel(title)
                Text(L.t("sar"))
                    .foregroundStyle(Palette.muted)
            }
            if let error {
                Text(error).font(.footnote).foregroundStyle(Palette.danger)
            }
        }
    }
}

/// A text field with a label above it inside a Form row, and an optional error.
struct LabeledTextField: View {
    var title: String
    @Binding var text: String
    var prompt: String?
    var error: String?
    var keyboard: UIKeyboardType = .default
    var capitalization: TextInputAutocapitalization = .sentences

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            TextField(title, text: $text, prompt: prompt.map { Text($0) })
                .keyboardType(keyboard)
                .textInputAutocapitalization(capitalization)
            if let error {
                Text(error).font(.footnote).foregroundStyle(Palette.danger)
            }
        }
    }
}

/// Toolbar for form sheets: Cancel and a confirm button.
struct SheetToolbar: ToolbarContent {
    var confirmTitle: String
    var canConfirm = true
    var onCancel: () -> Void
    var onConfirm: () -> Void

    var body: some ToolbarContent {
        ToolbarItem(placement: .cancellationAction) {
            Button(role: .cancel, action: onCancel) {
                Label(L.t("cancel"), systemImage: "xmark")
            }
        }
        ToolbarItem(placement: .confirmationAction) {
            Button(action: onConfirm) {
                Label(confirmTitle, systemImage: "checkmark")
            }
            .disabled(!canConfirm)
        }
    }
}
