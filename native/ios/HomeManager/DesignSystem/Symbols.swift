import Foundation

/// SF Symbols for app concepts. Directional symbols use the `forward`/`backward` variants so
/// they mirror in Arabic.
enum Symbols {
    /// Icon names stored in data (`Category.icon`, `Store.icon`) come from the web's shared icon
    /// set; this maps them to SF Symbols. Unknown names fall back to a tag.
    static func symbol(forIconName name: String) -> String {
        switch name {
        case "cart": "cart"
        case "bolt": "bolt"
        case "wrench": "wrench.and.screwdriver"
        case "fuel": "fuelpump"
        case "box": "shippingbox"
        case "utensils": "fork.knife"
        case "pulse": "cross.case"
        case "home": "house"
        case "leaf": "leaf"
        case "car": "car"
        case "gift": "gift"
        case "receipt": "receipt"
        case "phone": "phone"
        case "wifi": "wifi"
        case "drop", "water": "drop"
        case "flame", "gas": "flame"
        case "shirt": "tshirt"
        case "book": "book"
        case "plane": "airplane"
        case "pet", "paw": "pawprint"
        case "child", "baby": "figure.and.child.holdinghands"
        case "sparkles", "cleaning": "sparkles"
        case "smile": "face.smiling"
        case "repeat": "repeat"
        case "hammer": "hammer"
        case "droplet": "drop"
        case "scan": "qrcode.viewfinder"
        default: "tag"
        }
    }

    /// Icon names offered when adding a store.
    static let storeIconNames = ["cart", "fuel", "utensils", "pulse", "wrench", "box", "bolt", "car", "shirt", "gift", "home", "tag"]

    static func property(_ kind: PropertyKind) -> String {
        switch kind {
        case .home: "house"
        case .farm: "leaf"
        case .apartment: "building.2"
        case .restHouse: "tent"
        case .other: "mappin.and.ellipse"
        }
    }

    static func benefit(_ type: BenefitType) -> String {
        switch type {
        case .ticket: "airplane"
        case .insurance: "cross.case"
        case .medical: "stethoscope"
        case .iqama: "person.text.rectangle"
        case .visa: "checkmark.seal"
        case .other: "gift"
        }
    }

    static func document(_ type: DocumentType) -> String {
        switch type {
        case .passport: "book.closed"
        case .iqama: "person.text.rectangle"
        case .contract: "doc.text"
        case .medical: "stethoscope"
        case .receipt: "receipt"
        case .warranty: "checkmark.shield"
        case .manual: "book"
        case .registration: "car.side"
        case .insurance: "shield"
        case .drawing: "pencil.and.ruler"
        case .other: "doc"
        }
    }

    static func asset(_ type: AssetType) -> String {
        switch type {
        case .vehicle: "car"
        case .system: "gearshape.2"
        case .appliance: "washer"
        case .electronics: "tv"
        case .smartDevice: "homekit"
        case .valuable: "diamond"
        case .property: "house.lodge"
        case .other: "shippingbox"
        }
    }

    static func trade(_ trade: ProviderTrade) -> String {
        switch trade {
        case .plumber: "drop"
        case .electrician: "bolt"
        case .ac: "air.conditioner.horizontal"
        case .pest: "ant"
        case .cleaning: "sparkles"
        case .carpenter: "hammer"
        case .painter: "paintbrush"
        case .mechanic: "car.side"
        case .landscaping: "tree"
        case .contractor: "building.2"
        case .other: "person.crop.circle"
        }
    }

    static func project(_ kind: ProjectKind) -> String {
        switch kind {
        case .landscape: "tree"
        case .facelift: "paintbrush"
        case .roof: "house"
        case .interior: "sofa"
        case .renovation: "hammer"
        case .other: "folder"
        }
    }

    static func alert(_ kind: StaffAlert.Kind) -> String {
        switch kind {
        case .salary: "banknote"
        case .iqama: "person.text.rectangle"
        case .passport: "book.closed"
        case .contract: "doc.text"
        }
    }

    static func assetAlert(_ kind: AssetAlert.Kind) -> String {
        switch kind {
        case .warranty: "checkmark.shield"
        case .istimara: "car.side"
        case .insurance: "shield"
        case .fahas: "checklist"
        case .oilChange: "drop.halffull"
        case .maintenance: "wrench.and.screwdriver"
        }
    }

    static let chevronForward = "chevron.forward"
}
