// Renders the KiteLink "Option G" swallowtail kite brand VI assets:
//   - Light mode (A3 · Solar Sweep):      Warm Porcelain #FAF8F6 + Cyan -> Violet -> Rose -> Amber kite
//   - Dark mode  (B3 · Graphite Spectrum): Matte Graphite #1C1E26 + Luminous Cyan -> Violet -> Rose -> Gold kite
//   - StatusIcon / StatusIconOff monochrome template glyphs
//   swift brand/render.swift macos/KiteLink/Assets.xcassets brand
import AppKit

let args = CommandLine.arguments.dropFirst()
let assets = args.first ?? "macos/KiteLink/Assets.xcassets"
let brandDir = args.dropFirst().first ?? "brand"
let fm = FileManager.default

// ------------------------------------------------------------------------------------------- VI Palette (A3 + B3)
func rgb(_ hex: UInt32, _ a: CGFloat = 1) -> CGColor {
    CGColor(
        srgbRed: CGFloat((hex >> 16) & 0xff) / 255,
        green: CGFloat((hex >> 8) & 0xff) / 255,
        blue: CGFloat(hex & 0xff) / 255,
        alpha: a
    )
}
let srgb = CGColorSpace(name: CGColorSpace.sRGB)!

struct BrandScheme {
    let bgHex: UInt32
    let borderHex: UInt32
    let borderAlpha: CGFloat
    let shadowHex: UInt32
    let shadowAlpha: CGFloat
    let stops: [(UInt32, CGFloat)]
}

/// A3 · Solar Sweep (Light mode canonical VI)
let schemeLight = BrandScheme(
    bgHex: 0xFAF8F6,
    borderHex: 0x1C1412,
    borderAlpha: 0.08,
    shadowHex: 0x12101A,
    shadowAlpha: 0.16,
    stops: [
        (0x00B8FF, 0.00),
        (0x6A42FF, 0.32),
        (0xEE3F98, 0.68),
        (0xFFB02E, 1.00),
    ]
)

/// B3 · Graphite Spectrum (Dark mode canonical VI)
let schemeDark = BrandScheme(
    bgHex: 0x1C1E26,
    borderHex: 0xFFFFFF,
    borderAlpha: 0.11,
    shadowHex: 0x05060A,
    shadowAlpha: 0.34,
    stops: [
        (0x2CE4FF, 0.00),
        (0x7E5CFF, 0.34),
        (0xFF5CA8, 0.70),
        (0xFFD257, 1.00),
    ]
)

// ------------------------------------------------------------------------------------------- geometry (0..24 space)
enum Kite {
    static var leftWingPath: CGPath {
        let p = CGMutablePath()
        p.move(to: CGPoint(x: 21.65, y: 0.05))
        p.addCurve(to: CGPoint(x: 3.15, y: 7.35), control1: CGPoint(x: 15.05, y: 0.65), control2: CGPoint(x: 8.55, y: 3.10))
        p.addCurve(to: CGPoint(x: 10.46, y: 11.10), control1: CGPoint(x: 7.60, y: 7.50), control2: CGPoint(x: 10.46, y: 9.10))
        p.addCurve(to: CGPoint(x: 0.82, y: 20.10), control1: CGPoint(x: 10.46, y: 13.00), control2: CGPoint(x: 5.20, y: 15.60))
        p.addCurve(to: CGPoint(x: 7.55, y: 17.75), control1: CGPoint(x: 3.80, y: 18.00), control2: CGPoint(x: 6.20, y: 17.10))
        p.addCurve(to: CGPoint(x: 5.64, y: 23.90), control1: CGPoint(x: 8.20, y: 18.10), control2: CGPoint(x: 7.20, y: 21.00))
        p.addCurve(to: CGPoint(x: 10.05, y: 17.00), control1: CGPoint(x: 8.25, y: 21.80), control2: CGPoint(x: 9.35, y: 19.60))
        p.addCurve(to: CGPoint(x: 21.65, y: 0.05), control1: CGPoint(x: 11.55, y: 12.10), control2: CGPoint(x: 15.65, y: 6.00))
        p.closeSubpath()
        return p
    }

    static var rightWingPath: CGPath {
        let p = CGMutablePath()
        p.move(to: CGPoint(x: 22.25, y: 0.35))
        p.addQuadCurve(to: CGPoint(x: 23.18, y: 13.85), control: CGPoint(x: 22.92, y: 7.00))
        p.addCurve(to: CGPoint(x: 10.65, y: 18.45), control1: CGPoint(x: 18.60, y: 11.90), control2: CGPoint(x: 14.30, y: 13.80))
        p.addCurve(to: CGPoint(x: 22.25, y: 0.35), control1: CGPoint(x: 13.45, y: 12.75), control2: CGPoint(x: 17.55, y: 6.45))
        p.closeSubpath()
        return p
    }

    static var solidPath: CGPath {
        let p = CGMutablePath()
        p.addPath(leftWingPath)
        p.addPath(rightWingPath)
        return p
    }

    static var outlineOuterPath: CGPath {
        let p = CGMutablePath()
        p.move(to: CGPoint(x: 21.75, y: 0.85))
        p.addCurve(to: CGPoint(x: 3.45, y: 7.50), control1: CGPoint(x: 15.20, y: 1.35), control2: CGPoint(x: 8.75, y: 3.60))
        p.addCurve(to: CGPoint(x: 10.35, y: 11.10), control1: CGPoint(x: 7.70, y: 7.70), control2: CGPoint(x: 10.35, y: 9.20))
        p.addCurve(to: CGPoint(x: 1.35, y: 19.65), control1: CGPoint(x: 10.35, y: 12.95), control2: CGPoint(x: 5.35, y: 15.45))
        p.addCurve(to: CGPoint(x: 7.45, y: 17.75), control1: CGPoint(x: 4.00, y: 17.90), control2: CGPoint(x: 6.20, y: 17.10))
        p.addCurve(to: CGPoint(x: 5.85, y: 23.15), control1: CGPoint(x: 8.05, y: 18.10), control2: CGPoint(x: 7.15, y: 20.75))
        p.addCurve(to: CGPoint(x: 10.65, y: 17.50), control1: CGPoint(x: 8.30, y: 21.20), control2: CGPoint(x: 9.55, y: 19.25))
        p.addCurve(to: CGPoint(x: 22.95, y: 13.65), control1: CGPoint(x: 14.35, y: 13.55), control2: CGPoint(x: 18.65, y: 11.85))
        p.addQuadCurve(to: CGPoint(x: 21.75, y: 0.85), control: CGPoint(x: 22.75, y: 7.25))
        p.closeSubpath()
        return p
    }

    static var outlineSpinePath: CGPath {
        let p = CGMutablePath()
        p.move(to: CGPoint(x: 21.75, y: 0.85))
        p.addCurve(to: CGPoint(x: 10.65, y: 17.50), control1: CGPoint(x: 16.45, y: 6.30), control2: CGPoint(x: 12.65, y: 12.25))
        return p
    }
}

func superellipse(_ r: CGRect, n: CGFloat = 4.6) -> CGPath {
    let p = CGMutablePath()
    let a = r.width / 2, b = r.height / 2
    for i in 0...360 {
        let t = CGFloat(i) / 360 * 2 * .pi
        let c = cos(t), s = sin(t)
        let pt = CGPoint(
            x: r.midX + a * (c < 0 ? -1 : 1) * pow(abs(c), 2 / n),
            y: r.midY + b * (s < 0 ? -1 : 1) * pow(abs(s), 2 / n)
        )
        if i == 0 { p.move(to: pt) } else { p.addLine(to: pt) }
    }
    p.closeSubpath()
    return p
}

func drawKiteGradient(_ ctx: CGContext, scheme: BrandScheme) {
    ctx.addPath(Kite.solidPath)
    ctx.clip()
    let g = CGGradient(
        colorsSpace: srgb,
        colors: scheme.stops.map { rgb($0.0) } as CFArray,
        locations: scheme.stops.map { $0.1 }
    )!
    ctx.drawLinearGradient(
        g,
        start: CGPoint(x: 2, y: 23),
        end: CGPoint(x: 22, y: 1),
        options: [.drawsBeforeStartLocation, .drawsAfterEndLocation]
    )
}

func drawMark(_ ctx: CGContext, canvas: CGFloat, background: Bool, scheme: BrandScheme) {
    let u = canvas / 1024
    if background {
        let box = CGRect(x: 100 * u, y: 100 * u, width: 824 * u, height: 824 * u)
        let shape = superellipse(box)

        // Soft macOS dock shadow + solid tile background
        ctx.saveGState()
        ctx.setShadow(offset: CGSize(width: 0, height: -14 * u), blur: 32 * u, color: rgb(scheme.shadowHex, scheme.shadowAlpha))
        ctx.addPath(shape)
        ctx.setFillColor(rgb(scheme.bgHex))
        ctx.fillPath()
        ctx.restoreGState()

        // Subtle crisp hairline rim
        ctx.saveGState()
        ctx.addPath(superellipse(box.insetBy(dx: 1.5 * u, dy: 1.5 * u)))
        ctx.setStrokeColor(rgb(scheme.borderHex, scheme.borderAlpha))
        ctx.setLineWidth(3 * u)
        ctx.strokePath()
        ctx.restoreGState()

        // Spectrum swallowtail kite optically centered inside the tile
        let k = (576 * u) / 24.0
        ctx.saveGState()
        ctx.translateBy(x: 512 * u - 12 * k, y: 522 * u - 12 * k)
        ctx.scaleBy(x: k, y: k)
        drawKiteGradient(ctx, scheme: scheme)
        ctx.restoreGState()
    } else {
        let k = (860 * u) / 24.0
        ctx.saveGState()
        ctx.translateBy(x: 512 * u - 12 * k, y: 512 * u - 12 * k)
        ctx.scaleBy(x: k, y: k)
        drawKiteGradient(ctx, scheme: scheme)
        ctx.restoreGState()
    }
}

func drawTemplate(_ ctx: CGContext, canvas: CGFloat, hollow: Bool = false) {
    let side = canvas * 0.86
    let k = side / 24.0
    ctx.saveGState()
    ctx.translateBy(x: (canvas - side) * 0.5, y: (canvas - side) * 0.5 + canvas * 0.03)
    ctx.scaleBy(x: k, y: k)
    ctx.setFillColor(CGColor.black)
    ctx.setStrokeColor(CGColor.black)
    if hollow {
        ctx.setLineJoin(.round)
        ctx.setLineCap(.round)
        ctx.setLineWidth(1.55)
        ctx.addPath(Kite.outlineOuterPath)
        ctx.strokePath()
        ctx.setLineWidth(1.45)
        ctx.addPath(Kite.outlineSpinePath)
        ctx.strokePath()
    } else {
        ctx.addPath(Kite.solidPath)
        ctx.fillPath()
    }
    ctx.restoreGState()
}

func render(_ size: Int, _ draw: (CGContext, CGFloat) -> Void) -> Data {
    let ctx = CGContext(
        data: nil,
        width: size,
        height: size,
        bitsPerComponent: 8,
        bytesPerRow: 0,
        space: srgb,
        bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
    )!
    ctx.translateBy(x: 0, y: CGFloat(size))
    ctx.scaleBy(x: 1, y: -1)
    ctx.setAllowsAntialiasing(true)
    ctx.setShouldAntialias(true)
    ctx.interpolationQuality = .high
    draw(ctx, CGFloat(size))
    return NSBitmapImageRep(cgImage: ctx.makeImage()!).representation(using: .png, properties: [:])!
}

func write(_ data: Data, _ path: String) throws { try data.write(to: URL(fileURLWithPath: path)) }
func writeJSON(_ object: Any, _ path: String) throws {
    try write(JSONSerialization.data(withJSONObject: object, options: [.prettyPrinted, .sortedKeys]), path)
}

// ------------------------------------------------------------------------------------------- asset catalog
let iconset = "\(assets)/AppIcon.appiconset"
try fm.createDirectory(atPath: iconset, withIntermediateDirectories: true)
var images: [[String: Any]] = []
for (pt, scale) in [(16, 1), (16, 2), (32, 1), (32, 2), (128, 1), (128, 2), (256, 1), (256, 2), (512, 1), (512, 2)] {
    let name = "icon_\(pt)x\(pt)\(scale == 2 ? "@2x" : "").png"
    try write(render(pt * scale) { drawMark($0, canvas: $1, background: true, scheme: schemeLight) }, "\(iconset)/\(name)")
    images.append(["idiom": "mac", "size": "\(pt)x\(pt)", "scale": "\(scale)x", "filename": name])
}
try writeJSON(["images": images, "info": ["version": 1, "author": "xcode"]], "\(iconset)/Contents.json")

for (set, hollow) in [("StatusIcon", false), ("StatusIconOff", true)] {
    let dir = "\(assets)/\(set).imageset"
    try fm.createDirectory(atPath: dir, withIntermediateDirectories: true)
    for (file, px) in [("status.png", 20), ("status@2x.png", 40), ("status@3x.png", 60)] {
        try write(render(px) { drawTemplate($0, canvas: $1, hollow: hollow) }, "\(dir)/\(file)")
    }
    try writeJSON([
        "images": [
            ["idiom": "universal", "scale": "1x", "filename": "status.png"],
            ["idiom": "universal", "scale": "2x", "filename": "status@2x.png"],
            ["idiom": "universal", "scale": "3x", "filename": "status@3x.png"],
        ],
        "info": ["version": 1, "author": "xcode"],
        "properties": ["template-rendering-intent": "template"],
    ], "\(dir)/Contents.json")
}
try writeJSON(["info": ["version": 1, "author": "xcode"]], "\(assets)/Contents.json")

// ------------------------------------------------------------------------------------------- brand files
try fm.createDirectory(atPath: brandDir, withIntermediateDirectories: true)
try write(render(1024) { drawMark($0, canvas: $1, background: true, scheme: schemeLight) }, "\(brandDir)/icon-1024.png")
try write(render(1024) { drawMark($0, canvas: $1, background: true, scheme: schemeDark) }, "\(brandDir)/icon-dark-1024.png")
try write(render(512) { drawMark($0, canvas: $1, background: false, scheme: schemeLight) }, "\(brandDir)/mark-512.png")
try write(render(512) { drawMark($0, canvas: $1, background: false, scheme: schemeDark) }, "\(brandDir)/mark-dark-512.png")
try write(render(256) { drawTemplate($0, canvas: $1, hollow: false) }, "\(brandDir)/mark-mono-256.png")
try write(render(256) { drawTemplate($0, canvas: $1, hollow: true) }, "\(brandDir)/mark-mono-off-256.png")

func f(_ v: CGFloat) -> String { String(format: "%g", Double((v * 10).rounded() / 10)) }
func hex(_ v: UInt32) -> String { String(format: "#%06X", v) }
let leftWingD = "M21.65 0.05 C15.05 0.65 8.55 3.1 3.15 7.35 C7.6 7.5 10.46 9.1 10.46 11.1 C10.46 13 5.2 15.6 0.82 20.1 C3.8 18 6.2 17.1 7.55 17.75 C8.2 18.1 7.2 21 5.64 23.9 C8.25 21.8 9.35 19.6 10.05 17 C11.55 12.1 15.65 6 21.65 0.05 Z"
let rightWingD = "M22.25 0.35 Q22.92 7 23.18 13.85 C18.6 11.9 14.3 13.8 10.65 18.45 C13.45 12.75 17.55 6.45 22.25 0.35 Z"

func squirclePath() -> String {
    var d = ""
    let n: CGFloat = 4.6
    for i in 0..<180 {
        let t = CGFloat(i) / 180 * 2 * .pi
        let c = cos(t), s = sin(t)
        let x = 512 + 412 * (c < 0 ? -1 : 1) * pow(abs(c), 2 / n)
        let y = 512 + 412 * (s < 0 ? -1 : 1) * pow(abs(s), 2 / n)
        d += (i == 0 ? "M" : "L") + "\(f(x)) \(f(y))"
    }
    return d + "Z"
}

func iconSVG(scheme: BrandScheme) -> String {
    let sq = squirclePath()
    let stops = scheme.stops.map { "      <stop offset=\"\(f($0.1 * 100))%\" stop-color=\"\(hex($0.0))\"/>" }.joined(separator: "\n")
    return """
    <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1024 1024" width="1024" height="1024">
      <defs>
        <linearGradient id="kiteSweep" x1="2" y1="23" x2="22" y2="1" gradientUnits="userSpaceOnUse">
    \(stops)
        </linearGradient>
        <filter id="lift" x="-20%" y="-20%" width="140%" height="140%">
          <feDropShadow dx="0" dy="14" stdDeviation="16" flood-color="\(hex(scheme.shadowHex))" flood-opacity="\(scheme.shadowAlpha)"/>
        </filter>
      </defs>
      <path d="\(sq)" fill="\(hex(scheme.bgHex))" filter="url(#lift)"/>
      <path d="\(sq)" fill="none" stroke="\(hex(scheme.borderHex))" stroke-opacity="\(scheme.borderAlpha)" stroke-width="3"/>
      <g transform="translate(224 234) scale(24)" fill="url(#kiteSweep)">
        <path d="\(leftWingD)"/>
        <path d="\(rightWingD)"/>
      </g>
    </svg>
    """
}

func markSVG(scheme: BrandScheme) -> String {
    let stops = scheme.stops.map { "      <stop offset=\"\(f($0.1 * 100))%\" stop-color=\"\(hex($0.0))\"/>" }.joined(separator: "\n")
    return """
    <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1024 1024" width="1024" height="1024">
      <defs>
        <linearGradient id="markSweep" x1="2" y1="23" x2="22" y2="1" gradientUnits="userSpaceOnUse">
    \(stops)
        </linearGradient>
      </defs>
      <g transform="translate(82 82) scale(35.8333)" fill="url(#markSweep)">
        <path d="\(leftWingD)"/>
        <path d="\(rightWingD)"/>
      </g>
    </svg>
    """
}

try iconSVG(scheme: schemeLight).write(toFile: "\(brandDir)/icon.svg", atomically: true, encoding: .utf8)
try iconSVG(scheme: schemeDark).write(toFile: "\(brandDir)/icon-dark.svg", atomically: true, encoding: .utf8)
try markSVG(scheme: schemeLight).write(toFile: "\(brandDir)/mark.svg", atomically: true, encoding: .utf8)
try markSVG(scheme: schemeDark).write(toFile: "\(brandDir)/mark-dark.svg", atomically: true, encoding: .utf8)
print("rendered Option G VI (A3 Light + B3 Dark) assets cleanly")
