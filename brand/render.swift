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

// ------------------------------------------------------------------------------------------- geometry (optically centered 0..24 space)
// Mass centroid baked at ~(12.40, 11.25) inside [0, 24] so every platform renders cleanly centered with zero manual nudges.
enum Kite {
    static var leftWingPath: CGPath {
        let p = CGMutablePath()
        p.move(to: CGPoint(x: 18.44, y: 3.95))
        p.addCurve(to: CGPoint(x: 3.27, y: 9.94), control1: CGPoint(x: 13.03, y: 4.44), control2: CGPoint(x: 7.70, y: 6.45))
        p.addCurve(to: CGPoint(x: 9.27, y: 13.01), control1: CGPoint(x: 6.92, y: 10.06), control2: CGPoint(x: 9.27, y: 11.37))
        p.addCurve(to: CGPoint(x: 1.36, y: 20.39), control1: CGPoint(x: 9.27, y: 14.57), control2: CGPoint(x: 4.95, y: 16.70))
        p.addCurve(to: CGPoint(x: 6.88, y: 18.46), control1: CGPoint(x: 3.81, y: 18.67), control2: CGPoint(x: 5.77, y: 17.93))
        p.addCurve(to: CGPoint(x: 5.31, y: 23.51), control1: CGPoint(x: 7.41, y: 18.75), control2: CGPoint(x: 6.59, y: 21.13))
        p.addCurve(to: CGPoint(x: 8.93, y: 17.85), control1: CGPoint(x: 7.46, y: 21.79), control2: CGPoint(x: 8.36, y: 19.98))
        p.addCurve(to: CGPoint(x: 18.44, y: 3.95), control1: CGPoint(x: 10.16, y: 13.83), control2: CGPoint(x: 13.52, y: 8.83))
        p.closeSubpath()
        return p
    }

    static var rightWingPath: CGPath {
        let p = CGMutablePath()
        p.move(to: CGPoint(x: 18.93, y: 4.20))
        p.addQuadCurve(to: CGPoint(x: 19.70, y: 15.27), control: CGPoint(x: 19.48, y: 9.65))
        p.addCurve(to: CGPoint(x: 9.42, y: 19.04), control1: CGPoint(x: 15.94, y: 13.67), control2: CGPoint(x: 12.42, y: 15.23))
        p.addCurve(to: CGPoint(x: 18.93, y: 4.20), control1: CGPoint(x: 11.72, y: 14.37), control2: CGPoint(x: 15.08, y: 9.20))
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
        p.move(to: CGPoint(x: 18.52, y: 4.61))
        p.addCurve(to: CGPoint(x: 3.52, y: 10.06), control1: CGPoint(x: 13.15, y: 5.02), control2: CGPoint(x: 7.87, y: 6.86))
        p.addCurve(to: CGPoint(x: 9.18, y: 13.01), control1: CGPoint(x: 7.00, y: 10.22), control2: CGPoint(x: 9.18, y: 11.45))
        p.addCurve(to: CGPoint(x: 1.80, y: 20.02), control1: CGPoint(x: 9.18, y: 14.53), control2: CGPoint(x: 5.08, y: 16.58))
        p.addCurve(to: CGPoint(x: 6.80, y: 18.46), control1: CGPoint(x: 3.97, y: 18.59), control2: CGPoint(x: 5.77, y: 17.93))
        p.addCurve(to: CGPoint(x: 5.49, y: 22.89), control1: CGPoint(x: 7.29, y: 18.75), control2: CGPoint(x: 6.55, y: 20.93))
        p.addCurve(to: CGPoint(x: 9.42, y: 18.26), control1: CGPoint(x: 7.50, y: 21.29), control2: CGPoint(x: 8.52, y: 19.70))
        p.addCurve(to: CGPoint(x: 19.51, y: 15.10), control1: CGPoint(x: 12.46, y: 15.02), control2: CGPoint(x: 15.98, y: 13.63))
        p.addQuadCurve(to: CGPoint(x: 18.52, y: 4.61), control: CGPoint(x: 19.34, y: 9.86))
        p.closeSubpath()
        return p
    }

    static var outlineSpinePath: CGPath {
        let p = CGMutablePath()
        p.move(to: CGPoint(x: 18.52, y: 4.61))
        p.addCurve(to: CGPoint(x: 9.42, y: 18.26), control1: CGPoint(x: 14.18, y: 9.08), control2: CGPoint(x: 11.06, y: 13.96))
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
        start: CGPoint(x: 2.33, y: 22.77),
        end: CGPoint(x: 18.73, y: 4.73),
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

        // Spectrum swallowtail kite geometrically centered inside the tile (optical balance baked into 0..24)
        let k = (696 * u) / 24.0
        ctx.saveGState()
        ctx.translateBy(x: 512 * u - 12 * k, y: 512 * u - 12 * k)
        ctx.scaleBy(x: k, y: k)
        drawKiteGradient(ctx, scheme: scheme)
        ctx.restoreGState()
    } else {
        let k = (960 * u) / 24.0
        ctx.saveGState()
        ctx.translateBy(x: 512 * u - 12 * k, y: 512 * u - 12 * k)
        ctx.scaleBy(x: k, y: k)
        drawKiteGradient(ctx, scheme: scheme)
        ctx.restoreGState()
    }
}

func drawTemplate(_ ctx: CGContext, canvas: CGFloat, hollow: Bool = false) {
    let k = canvas / 24.0
    ctx.saveGState()
    ctx.scaleBy(x: k, y: k)
    ctx.setFillColor(CGColor.black)
    ctx.setStrokeColor(CGColor.black)
    if hollow {
        ctx.setLineJoin(.round)
        ctx.setLineCap(.round)
        ctx.setLineWidth(1.27)
        ctx.addPath(Kite.outlineOuterPath)
        ctx.strokePath()
        ctx.setLineWidth(1.19)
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
let leftWingD = "M18.44 3.95 C13.03 4.44 7.70 6.45 3.27 9.94 C6.92 10.06 9.27 11.37 9.27 13.01 C9.27 14.57 4.95 16.70 1.36 20.39 C3.81 18.67 5.77 17.93 6.88 18.46 C7.41 18.75 6.59 21.13 5.31 23.51 C7.46 21.79 8.36 19.98 8.93 17.85 C10.16 13.83 13.52 8.83 18.44 3.95 Z"
let rightWingD = "M18.93 4.20 Q19.48 9.65 19.70 15.27 C15.94 13.67 12.42 15.23 9.42 19.04 C11.72 14.37 15.08 9.20 18.93 4.20 Z"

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
        <linearGradient id="kiteSweep" x1="2.33" y1="22.77" x2="18.73" y2="4.73" gradientUnits="userSpaceOnUse">
    \(stops)
        </linearGradient>
        <filter id="lift" x="-20%" y="-20%" width="140%" height="140%">
          <feDropShadow dx="0" dy="14" stdDeviation="16" flood-color="\(hex(scheme.shadowHex))" flood-opacity="\(scheme.shadowAlpha)"/>
        </filter>
      </defs>
      <path d="\(sq)" fill="\(hex(scheme.bgHex))" filter="url(#lift)"/>
      <path d="\(sq)" fill="none" stroke="\(hex(scheme.borderHex))" stroke-opacity="\(scheme.borderAlpha)" stroke-width="3"/>
      <g transform="translate(164 164) scale(29)" fill="url(#kiteSweep)">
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
        <linearGradient id="markSweep" x1="2.33" y1="22.77" x2="18.73" y2="4.73" gradientUnits="userSpaceOnUse">
    \(stops)
        </linearGradient>
      </defs>
      <g transform="translate(32 32) scale(40)" fill="url(#markSweep)">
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
