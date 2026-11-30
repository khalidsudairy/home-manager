import Foundation

/// Any JSON value. Used to keep the raw `records.data` of every object so that fields this
/// app version doesn't know about survive an edit (docs/DATA_MODEL.md: "Unknown fields must be kept").
enum JSONValue: Codable, Sendable, Equatable, Hashable {
    case null
    case bool(Bool)
    case number(Double)
    case string(String)
    case array([JSONValue])
    case object([String: JSONValue])

    init(from decoder: any Decoder) throws {
        let container = try decoder.singleValueContainer()
        if container.decodeNil() {
            self = .null
        } else if let value = try? container.decode(Bool.self) {
            self = .bool(value)
        } else if let value = try? container.decode(Double.self) {
            self = .number(value)
        } else if let value = try? container.decode(String.self) {
            self = .string(value)
        } else if let value = try? container.decode([JSONValue].self) {
            self = .array(value)
        } else if let value = try? container.decode([String: JSONValue].self) {
            self = .object(value)
        } else {
            throw DecodingError.dataCorruptedError(in: container, debugDescription: "Unsupported JSON value")
        }
    }

    func encode(to encoder: any Encoder) throws {
        var container = encoder.singleValueContainer()
        switch self {
        case .null: try container.encodeNil()
        case .bool(let value): try container.encode(value)
        case .number(let value):
            // Whole numbers are written without a fraction so the web app reads `2300`, not `2300.0`.
            if value.rounded() == value, abs(value) < 9_007_199_254_740_992 {
                try container.encode(Int64(value))
            } else {
                try container.encode(value)
            }
        case .string(let value): try container.encode(value)
        case .array(let value): try container.encode(value)
        case .object(let value): try container.encode(value)
        }
    }

    var objectValue: [String: JSONValue]? {
        if case .object(let value) = self { return value }
        return nil
    }

    var stringValue: String? {
        if case .string(let value) = self { return value }
        return nil
    }
}

typealias JSONObject = [String: JSONValue]

enum JSONCoding {
    static func encoder() -> JSONEncoder {
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.sortedKeys, .withoutEscapingSlashes]
        return encoder
    }

    static func decoder() -> JSONDecoder { JSONDecoder() }

    /// Encodes any value to a JSON object (models are always objects).
    static func object(from value: some Encodable) throws -> JSONObject {
        let data = try encoder().encode(value)
        let json = try decoder().decode(JSONValue.self, from: data)
        guard case .object(let object) = json else {
            throw EncodingError.invalidValue(value, .init(codingPath: [], debugDescription: "Expected a JSON object"))
        }
        return object
    }

    static func decode<T: Decodable>(_ type: T.Type, from object: JSONObject) throws -> T {
        let data = try encoder().encode(JSONValue.object(object))
        return try decoder().decode(type, from: data)
    }

    static func data(from object: JSONObject) throws -> Data {
        try encoder().encode(JSONValue.object(object))
    }

    static func object(fromJSON data: Data) throws -> JSONObject {
        guard case .object(let object) = try decoder().decode(JSONValue.self, from: data) else {
            throw DecodingError.dataCorrupted(.init(codingPath: [], debugDescription: "Expected a JSON object"))
        }
        return object
    }
}

/// Keeps unknown fields when a known model is saved over its earlier raw JSON.
enum UnknownFields {
    /// What the model doesn't read: whole keys it doesn't know, and unknown keys inside
    /// nested objects it does know.
    struct Extras: Equatable, Sendable {
        var whole: JSONObject = [:]
        var nested: [String: Extras] = [:]
        var isEmpty: Bool { whole.isEmpty && nested.isEmpty }
    }

    /// Compares `raw` with `roundTrip` (the model decoded from `raw` and encoded again).
    static func extras(raw: JSONObject, roundTrip: JSONObject) -> Extras {
        var out = Extras()
        for (key, value) in raw {
            guard let known = roundTrip[key] else {
                out.whole[key] = value
                continue
            }
            if case .object(let rawChild) = value, case .object(let knownChild) = known {
                let child = extras(raw: rawChild, roundTrip: knownChild)
                if !child.isEmpty { out.nested[key] = child }
            }
        }
        return out
    }

    /// Puts `extras` back into a freshly encoded model. Known fields always win, and a known
    /// nested object the user cleared stays cleared.
    static func merge(encoded: JSONObject, extras: Extras) -> JSONObject {
        var out = encoded
        for (key, value) in extras.whole where out[key] == nil {
            out[key] = value
        }
        for (key, child) in extras.nested {
            if case .object(let object)? = out[key] {
                out[key] = .object(merge(encoded: object, extras: child))
            }
        }
        return out
    }

    /// Encodes `model`, keeping any unknown fields from `previousRaw`.
    ///
    /// A field the edit didn't change keeps its stored JSON exactly. That keeps what this version
    /// can't represent: an enum value from a newer app ("drone", read here as `other`) and unknown
    /// keys inside arrays of objects (salary levels, photos, quotes).
    static func encode<T: Codable>(_ model: T, over previousRaw: JSONObject?) throws -> JSONObject {
        let encoded = try JSONCoding.object(from: model)
        guard let previousRaw else { return encoded }
        guard let previous = try? JSONCoding.decode(T.self, from: previousRaw) else { return encoded }
        let roundTrip = try JSONCoding.object(from: previous)
        var out = merge(encoded: encoded, extras: extras(raw: previousRaw, roundTrip: roundTrip))
        for (key, known) in roundTrip where encoded[key] == known {
            if let raw = previousRaw[key] { out[key] = raw }
        }
        return out
    }
}

enum DeviceOnlyFields {
    /// `dataUrl` holds sample-data files kept on the device; it must never reach the server
    /// (DATA_MODEL.md › Files). Removes it at any depth.
    static func stripped(_ value: JSONValue) -> JSONValue {
        switch value {
        case .object(let object):
            var out: JSONObject = [:]
            for (key, child) in object where key != "dataUrl" {
                out[key] = stripped(child)
            }
            return .object(out)
        case .array(let items):
            return .array(items.map(stripped))
        default:
            return value
        }
    }
}
