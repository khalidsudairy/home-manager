import SwiftUI

/// Round avatar with initials on a soft "photo" gradient (no photos yet).
struct Avatar: View {
    var name: String
    var hue: Int
    var size: CGFloat = 46

    var body: some View {
        Circle()
            .fill(Palette.photoGradient(hue))
            .frame(width: size, height: size)
            .overlay {
                Text(initials)
                    .font(.system(size: size * 0.36, weight: .bold))
                    .foregroundStyle(.white)
                    .minimumScaleFactor(0.5)
            }
            .accessibilityHidden(true)
    }

    private var initials: String {
        let parts = name.split(separator: " ").prefix(2)
        let letters = parts.compactMap(\.first).map { String($0) }.joined()
        return letters.isEmpty ? "•" : letters.uppercased()
    }
}

/// Capsule badge in a status tone ("Unpaid", "Expires in 21 days").
struct StatusBadge: View {
    var text: String
    var tone: Tone = .neutral
    var systemImage: String?
    @Environment(\.accent) private var accent

    var body: some View {
        HStack(spacing: 4) {
            if let systemImage {
                Image(systemName: systemImage).imageScale(.small)
            }
            Text(text).lineLimit(1)
        }
        .font(.caption.weight(.semibold))
        .foregroundStyle(tone == .accent ? accent.accentText : tone.foreground)
        .padding(.horizontal, 9)
        .padding(.vertical, 4)
        .background(tone.background, in: Capsule())
    }
}

/// 46×46 icon tile on `soft` (DESIGN.md › List row).
struct IconTile: View {
    var systemImage: String
    var tone: Tone = .neutral
    var size: CGFloat = 46
    @Environment(\.accent) private var accent

    var body: some View {
        RoundedRectangle(cornerRadius: Radius.tile, style: .continuous)
            .fill(tone.background)
            .frame(width: size, height: size)
            .overlay {
                Image(systemName: systemImage)
                    .font(.system(size: size * 0.42, weight: .medium))
                    .foregroundStyle(tone == .accent ? accent.accentText : tone.foreground)
            }
            .accessibilityHidden(true)
    }
}

/// A colored tile for a store (its color and icon).
struct ShopTile: View {
    var shop: Shop?
    var fallbackIcon = "tag"
    var size: CGFloat = 46

    var body: some View {
        RoundedRectangle(cornerRadius: Radius.tile, style: .continuous)
            .fill(shop.map { Color(hexString: $0.color) } ?? Palette.soft)
            .frame(width: size, height: size)
            .overlay {
                Image(systemName: Symbols.symbol(forIconName: shop?.icon ?? fallbackIcon))
                    .font(.system(size: size * 0.42, weight: .medium))
                    .foregroundStyle(shop == nil ? Palette.ink : .white)
            }
            .accessibilityHidden(true)
    }
}

/// Three numbers side by side in a bordered box; stacks at accessibility text sizes.
struct StatStrip: View {
    struct Item: Identifiable {
        var label: String
        var value: String
        var tone: Tone?
        var id: String { label }
    }

    var items: [Item]
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        let layout = typeSize.isAccessibilitySize ? AnyLayout(VStackLayout(spacing: 12)) : AnyLayout(HStackLayout(spacing: 0))
        layout {
            ForEach(Array(items.enumerated()), id: \.element.id) { index, item in
                if index > 0 && !typeSize.isAccessibilitySize {
                    Rectangle().fill(Palette.line).frame(width: 1).padding(.vertical, 4)
                }
                VStack(spacing: 3) {
                    Text(item.value)
                        .font(.headline.monospacedDigit())
                        .foregroundStyle(item.tone?.foreground ?? Palette.ink)
                        .lineLimit(1)
                        .minimumScaleFactor(0.7)
                    Text(item.label)
                        .font(.caption)
                        .foregroundStyle(Palette.muted)
                        .multilineTextAlignment(.center)
                        .lineLimit(2)
                }
                .frame(maxWidth: .infinity)
                .accessibilityElement(children: .combine)
            }
        }
        .padding(.vertical, 14)
        .padding(.horizontal, 8)
        .background {
            RoundedRectangle(cornerRadius: Radius.card, style: .continuous)
                .strokeBorder(Palette.lineStrong, lineWidth: 1)
        }
    }
}

/// 18/700 section heading with an optional trailing action (DESIGN.md › Section header).
struct SectionHeader: View {
    var title: String
    var actionTitle: String?
    var action: (() -> Void)?

    var body: some View {
        HStack(alignment: .firstTextBaseline) {
            Text(title)
                .font(.title3.weight(.bold))
                .foregroundStyle(Palette.ink)
                .accessibilityAddTraits(.isHeader)
            Spacer(minLength: 8)
            if let actionTitle, let action {
                Button(actionTitle, action: action)
                    .font(.subheadline.weight(.semibold))
            }
        }
        .padding(.top, 24)
        .padding(.bottom, 8)
    }
}

/// A list row: leading tile, title and subtitle, trailing content (DESIGN.md › List row).
struct InfoRow<Leading: View, Trailing: View, Below: View>: View {
    var title: String
    var subtitle: String?
    @ViewBuilder var leading: () -> Leading
    @ViewBuilder var trailing: () -> Trailing
    @ViewBuilder var below: () -> Below

    init(title: String, subtitle: String? = nil,
         @ViewBuilder leading: @escaping () -> Leading = { EmptyView() },
         @ViewBuilder trailing: @escaping () -> Trailing = { EmptyView() },
         @ViewBuilder below: @escaping () -> Below = { EmptyView() }) {
        self.title = title
        self.subtitle = subtitle
        self.leading = leading
        self.trailing = trailing
        self.below = below
    }

    var body: some View {
        HStack(alignment: .center, spacing: 14) {
            leading()
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.body.weight(.semibold))
                    .foregroundStyle(Palette.ink)
                if let subtitle, !subtitle.isEmpty {
                    Text(subtitle)
                        .font(.subheadline)
                        .foregroundStyle(Palette.muted)
                }
                below()
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            trailing()
        }
        .padding(.vertical, 10)
        .contentShape(Rectangle())
    }
}

/// Bold amount with tabular figures, and a small caption under it.
struct AmountLabel: View {
    var amount: String
    var caption: String?
    var muted = false

    var body: some View {
        VStack(alignment: .trailing, spacing: 2) {
            Text(amount)
                .font(.body.weight(.semibold).monospacedDigit())
                .foregroundStyle(muted ? Palette.muted : Palette.ink)
            if let caption {
                Text(caption)
                    .font(.caption)
                    .foregroundStyle(Palette.muted)
            }
        }
    }
}

/// Bordered card (no glass on content, per the Liquid Glass guidance).
struct Card<Content: View>: View {
    var padding: CGFloat = 16
    @ViewBuilder var content: () -> Content

    var body: some View {
        content()
            .padding(padding)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background {
                RoundedRectangle(cornerRadius: Radius.card, style: .continuous)
                    .strokeBorder(Palette.lineStrong, lineWidth: 1)
            }
    }
}

/// A divider in the `line` color.
struct LineDivider: View {
    var body: some View {
        Rectangle().fill(Palette.line).frame(height: 1)
    }
}

/// Muted explanatory note with an info icon.
struct NoteText: View {
    var text: String

    var body: some View {
        Label {
            Text(text)
        } icon: {
            Image(systemName: "info.circle")
        }
        .font(.footnote)
        .foregroundStyle(Palette.muted)
    }
}

extension View {
    /// Primary action: Liquid Glass prominent button in the accent, with `onAccent` text so
    /// Graphite in dark mode (near-white fill) stays readable.
    func primaryActionStyle(_ accent: AccentKey) -> some View {
        self
            .buttonStyle(.glassProminent)
            .tint(accent.accent)
            .foregroundStyle(accent.onAccent)
    }

    /// Secondary action: Liquid Glass button.
    func secondaryActionStyle() -> some View {
        buttonStyle(.glass)
    }

    /// Centers content at a readable width on iPad and large windows.
    func readableWidth(_ width: CGFloat = Space.readableWidth) -> some View {
        frame(maxWidth: width).frame(maxWidth: .infinity)
    }
}

/// A row of segments that scrolls sideways when they don't fit (DESIGN.md › Category row:
/// the active one in `ink` with a 2pt underline). Used where a segmented control would be too
/// cramped (the 7 staff profile segments, the 5 expense segments).
struct SegmentBar<Value: Hashable>: View {
    struct Item: Identifiable {
        var value: Value
        var title: String
        var systemImage: String
        var id: Value { value }
    }

    var items: [Item]
    @Binding var selection: Value

    var body: some View {
        ScrollViewReader { proxy in
            ScrollView(.horizontal) {
                HStack(spacing: 22) {
                    ForEach(items) { item in
                        let selected = item.value == selection
                        Button {
                            withAnimation(.snappy) { selection = item.value }
                        } label: {
                            VStack(spacing: 6) {
                                Image(systemName: item.systemImage)
                                    .font(.system(size: 18, weight: .medium))
                                Text(item.title)
                                    .font(.caption.weight(.semibold))
                                    .lineLimit(1)
                                Capsule()
                                    .fill(selected ? Palette.ink : .clear)
                                    .frame(height: 2)
                            }
                            .foregroundStyle(selected ? Palette.ink : Palette.muted)
                            .fixedSize()
                        }
                        .buttonStyle(.plain)
                        .id(item.value)
                        .accessibilityAddTraits(selected ? [.isSelected, .isButton] : .isButton)
                    }
                }
                .padding(.horizontal, Space.screen)
            }
            .scrollIndicators(.hidden)
            .overlay(alignment: .bottom) { LineDivider() }
            .onChange(of: selection) { _, value in
                withAnimation { proxy.scrollTo(value, anchor: .center) }
            }
        }
    }
}

/// A round tick box (tasks, shopping).
struct CheckCircle: View {
    var checked: Bool
    var systemImage: String?

    var body: some View {
        ZStack {
            Circle()
                .strokeBorder(checked ? Palette.success : Palette.lineStrong, lineWidth: 2)
                .background(Circle().fill(checked ? Palette.success : .clear))
            if checked {
                Image(systemName: "checkmark").font(.system(size: 14, weight: .bold)).foregroundStyle(.white)
            } else if let systemImage {
                Image(systemName: systemImage).font(.system(size: 12, weight: .semibold)).foregroundStyle(Palette.muted)
            }
        }
        .frame(width: 30, height: 30)
    }
}

/// A soft rounded box for a headline number ("Balance", "Extra benefits so far").
struct SoftCard<Content: View>: View {
    @ViewBuilder var content: () -> Content

    var body: some View {
        VStack(alignment: .leading, spacing: 4, content: content)
            .padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Palette.soft, in: RoundedRectangle(cornerRadius: Radius.card, style: .continuous))
    }
}
