// Draws the iOS app icon from icon-shapes.json (see icon.py): the phone scaled up for the
// iOS squircle, on a brand gradient. Opaque, as the App Store requires.
import CoreGraphics
import Foundation
import ImageIO
import UniformTypeIdentifiers

let json = try JSONSerialization.jsonObject(with: Data(contentsOf: URL(fileURLWithPath: CommandLine.arguments[1]))) as! [String: Any]
let shapes = json["shapes"] as! [[Any]]
let size = 1024
let scale = Double(size) / 108 * 1.32
let offset = Double(size) / 2 - 54 * scale

func color(_ hex: String) -> CGColor {
    let v = UInt32(hex.dropFirst(), radix: 16)!
    return CGColor(srgbRed: CGFloat(v >> 16 & 0xFF) / 255, green: CGFloat(v >> 8 & 0xFF) / 255, blue: CGFloat(v & 0xFF) / 255, alpha: 1)
}

let ctx = CGContext(data: nil, width: size, height: size, bitsPerComponent: 8, bytesPerRow: 0,
                    space: CGColorSpace(name: CGColorSpace.sRGB)!, bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)!
// Flip to a top-left origin like the Android grid.
ctx.translateBy(x: 0, y: CGFloat(size))
ctx.scaleBy(x: 1, y: -1)
let gradient = CGGradient(colorsSpace: nil, colors: [color("#3A7BFF"), color(json["brand"] as! String)] as CFArray, locations: [0, 1])!
ctx.drawLinearGradient(gradient, start: .zero, end: CGPoint(x: 0, y: size), options: [])
for s in shapes {
    let n = s.prefix(5).map { ($0 as! NSNumber).doubleValue }
    let rect = CGRect(x: offset + n[0] * scale, y: offset + n[1] * scale, width: n[2] * scale, height: n[3] * scale)
    ctx.setFillColor(color(s[5] as! String))
    ctx.addPath(CGPath(roundedRect: rect, cornerWidth: n[4] * scale, cornerHeight: n[4] * scale, transform: nil))
    ctx.fillPath()
}
for polygon in json["polygons"] as! [[Any]] {
    let points = (polygon[0] as! [[NSNumber]]).map { CGPoint(x: offset + $0[0].doubleValue * scale, y: offset + $0[1].doubleValue * scale) }
    ctx.setFillColor(color(polygon[1] as! String))
    ctx.addLines(between: points)
    ctx.closePath()
    ctx.fillPath()
}
let out = CGImageDestinationCreateWithURL(URL(fileURLWithPath: CommandLine.arguments[2]) as CFURL, UTType.png.identifier as CFString, 1, nil)!
CGImageDestinationAddImage(out, ctx.makeImage()!, nil)
CGImageDestinationFinalize(out)
