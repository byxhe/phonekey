import UIKit

/// Colors and keycap shape for on-screen keys and the trackpad. Same values as Skin.kt.
struct Skin: Identifiable, Hashable {
    let id: String
    let name: String
    let dark: Bool
    let background: UIColor
    let onBackground: UIColor
    let accent: UIColor
    let padFace: UIColor
    let padEdge: UIColor
    let padText: UIColor
    let keyFace: UIColor
    let keySide: UIColor
    let modFace: UIColor
    let modSide: UIColor
    let specialFace: UIColor
    let specialSide: UIColor
    let keyText: UIColor
    let specialText: UIColor
    let keySubText: UIColor
    let keyPressed: UIColor
    let radius: CGFloat
    /// Keycap height: 0 is flat, more looks like a mechanical key that sinks when pressed.
    let depth: CGFloat
    var dish = false
    /// Rainbow edges that follow the key's position.
    var rgb = false

    static let basic = Skin(
        id: "basic", name: "기본", dark: false,
        background: .rgb(0xE9EDF1), onBackground: .rgb(0x1B1F24), accent: .rgb(0x1F5FD6),
        padFace: .rgb(0xFFFFFF), padEdge: .rgb(0xC5CDD6), padText: .rgb(0x8A94A0),
        keyFace: .rgb(0xFFFFFF), keySide: .rgb(0xC9D1DA), modFace: .rgb(0xD5DCE4), modSide: .rgb(0xAEB8C3),
        specialFace: .rgb(0x1F5FD6), specialSide: .rgb(0x174AA8),
        keyText: .rgb(0x1B1F24), specialText: .rgb(0xFFFFFF), keySubText: .rgb(0x1F5FD6), keyPressed: .rgb(0xBFD3F7),
        radius: 7, depth: 1.5)

    static let dark = Skin(
        id: "dark", name: "다크", dark: true,
        background: .rgb(0x111214), onBackground: .rgb(0xE8EAED), accent: .rgb(0x8AB4F8),
        padFace: .rgb(0x1E1F23), padEdge: .rgb(0x33353B), padText: .rgb(0x6F747C),
        keyFace: .rgb(0x2C2E33), keySide: .rgb(0x1B1C20), modFace: .rgb(0x3A3D44), modSide: .rgb(0x24262B),
        specialFace: .rgb(0x8AB4F8), specialSide: .rgb(0x5C84C4),
        keyText: .rgb(0xE8EAED), specialText: .rgb(0x0B1B33), keySubText: .rgb(0x8AB4F8), keyPressed: .rgb(0x4A4E57),
        radius: 7, depth: 1.5)

    static let mechanical = Skin(
        id: "mechanical", name: "기계식", dark: true,
        background: .rgb(0x34383D), onBackground: .rgb(0xE9E3D5), accent: .rgb(0xE0703A),
        padFace: .rgb(0x5A6068), padEdge: .rgb(0x24272B), padText: .rgb(0xB9BEC4),
        keyFace: .rgb(0xEDE6D6), keySide: .rgb(0xB7AD95), modFace: .rgb(0xA8A398), modSide: .rgb(0x706B61),
        specialFace: .rgb(0xE0703A), specialSide: .rgb(0x9E4A22),
        keyText: .rgb(0x2A2825), specialText: .rgb(0xFFF4EA), keySubText: .rgb(0xB0552A), keyPressed: .rgb(0xD9D1BE),
        radius: 5, depth: 5, dish: true)

    static let gaming = Skin(
        id: "gaming", name: "게이밍 RGB", dark: true,
        background: .rgb(0x07070B), onBackground: .rgb(0xE6E6FF), accent: .rgb(0x00E5FF),
        padFace: .rgb(0x101019), padEdge: .rgb(0x00E5FF), padText: .rgb(0x5D5D7A),
        keyFace: .rgb(0x16161F), keySide: .rgb(0x050507), modFace: .rgb(0x1C1C27), modSide: .rgb(0x050507),
        specialFace: .rgb(0x1C1C27), specialSide: .rgb(0x050507),
        keyText: .rgb(0xE6E6FF), specialText: .rgb(0xE6E6FF), keySubText: .rgb(0x9D8CFF), keyPressed: .rgb(0x2A2A3A),
        radius: 6, depth: 3, rgb: true)

    static let all = [basic, dark, mechanical, gaming]

    static func byID(_ id: String?) -> Skin { all.first { $0.id == id } ?? basic }

    static func == (a: Skin, b: Skin) -> Bool { a.id == b.id }

    func hash(into hasher: inout Hasher) { hasher.combine(id) }
}

extension UIColor {
    static func rgb(_ hex: UInt32) -> UIColor {
        UIColor(red: CGFloat(hex >> 16 & 0xFF) / 255, green: CGFloat(hex >> 8 & 0xFF) / 255, blue: CGFloat(hex & 0xFF) / 255, alpha: 1)
    }
}
