// Renders the KiteLink "Option G" swallowtail kite brand assets:
//   AppIcon.appiconset, StatusIcon / StatusIconOff template images, PNGs and SVGs.
//   swift brand/render.swift macos/KiteLink/Assets.xcassets brand
// No dependencies beyond AppKit: the mark is pure Bezier geometry, drawn fresh at every size.
import AppKit

let args = CommandLine.arguments.dropFirst()
let assets = args.first ?? "macos/KiteLink/Assets.xcassets"
let brandDir = args.dropFirst().first ?? "brand"
let fm = FileManager.default

// ------------------------------------------------------------------------------------------- palette (Option G)
func rgb(_ hex: UInt32, _ a: CGFloat = 1) -> CGColor {
    CGColor(
        srgbRed: CGFloat((hex >> 16) & 0xff) / 255,
        green: CGFloat((hex >> 8) & 0xff) / 255,
        blue: CGFloat(hex & 0xff) / 255,
        alpha: a
    )
}
let srgb = CGColorSpace(name: CGColorSpace.sRGB)!

// App icon 4-corner vibrant mesh palette
let hexGold: UInt32 = 0xFFE63B
let hexOrange: UInt32 = 0xFF8A2B
let hexCoral: UInt32 = 0xFF5E6C
let hexMagenta: UInt32 = 0xFF2EA6
let hexViolet: UInt32 = 0x6D35FF
let hexDeepViolet: UInt32 = 0x5E2BFF
let hexAzure: UInt32 = 0x008CFF
let hexCyan: UInt32 = 0x00F0FF

// Standalone brand mark sweep (indigo -> violet -> magenta)
let markStops: [(UInt32, CGFloat)] = [
    (0x5846FF, 0.00),
    (0x8C48FF, 0.48),
    (0xC842FF, 0.84),
    (0xFF52A8, 1.00),
]

// ------------------------------------------------------------------------------------------- geometry (0..24 space)
/// Option G swallowtail kite in normalized 0..24 viewBox (y down, pointing top-right).
enum Kite {
    /// Piece 0: Upper-left wing + forked swallowtail.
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

    /// Piece 1: Lower-right wing separated by the clean curved spine gap.
    static var rightWingPath: CGPath {
        let p = CGMutablePath()
        p.move(to: CGPoint(x: 22.25, y: 0.35))
        p.addQuadCurve(to: CGPoint(x: 23.18, y: 13.85), control: CGPoint(x: 22.92, y: 7.00))
        p.addCurve(to: CGPoint(x: 10.65, y: 18.45), control1: CGPoint(x: 18.60, y: 11.90), control2: CGPoint(x: 14.30, y: 13.80))
        p.addCurve(to: CGPoint(x: 22.25, y: 0.35), control1: CGPoint(x: 13.45, y: 12.75), control2: CGPoint(x: 17.55, y: 6.45))
        p.closeSubpath()
        return p
    }

    /// Combined solid silhouette.
    static var solidPath: CGPath {
        let p = CGMutablePath()
        p.addPath(leftWingPath)
        p.addPath(rightWingPath)
        return p
    }

    /// Menubar-off outline: clean outer swallowtail contour + single central spine.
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

func drawMeshBackground(_ ctx: CGContext, box: CGRect) {
    // Base diagonal gradient
    let base = CGGradient(
        colorsSpace: srgb,
        colors: [rgb(hexGold), rgb(hexCoral), rgb(hexViolet), rgb(hexCyan)] as CFArray,
        locations: [0.0, 0.32, 0.68, 1.0]
    )!
    ctx.drawLinearGradient(
        base,
        start: CGPoint(x: box.minX, y: box.minY),
        end: CGPoint(x: box.maxX, y: box.maxY),
        options: [.drawsBeforeStartLocation, .drawsAfterEndLocation]
    )

    func radialGlow(cx: CGFloat, cy: CGFloat, r: CGFloat, colors: [(UInt32, CGFloat)], locs: [CGFloat]) {
        let g = CGGradient(
            colorsSpace: srgb,
            colors: colors.map { rgb($0.0, $0.1) } as CFArray,
            locations: locs
        )!
        let center = CGPoint(x: box.minX + box.width * cx, y: box.minY + box.height * cy)
        ctx.drawRadialGradient(g, startCenter: center, startRadius: 0, endCenter: center, endRadius: box.width * r, options: [])
    }

    radialGlow(cx: 0.12, cy: 0.10, r: 0.58, colors: [(hexGold, 0.98), (hexOrange, 0.45), (hexOrange, 0.0)], locs: [0, 0.55, 1])
    radialGlow(cx: 0.88, cy: 0.18, r: 0.54, colors: [(hexMagenta, 0.94), (0xA12BFF, 0.45), (0xA12BFF, 0.0)], locs: [0, 0.60, 1])
    radialGlow(cx: 0.18, cy: 0.90, r: 0.55, colors: [(hexDeepViolet, 0.95), (0x9A2EFF, 0.40), (0x9A2EFF, 0.0)], locs: [0, 0.60, 1])
    radialGlow(cx: 0.88, cy: 0.88, r: 0.58, colors: [(hexCyan, 0.98), (hexAzure, 0.65), (hexAzure, 0.0)], locs: [0, 0.55, 1])
}

func drawMark(_ ctx: CGContext, canvas: CGFloat, background: Bool) {
    let u = canvas / 1024
    if background {
        let box = CGRect(x: 100 * u, y: 100 * u, width: 824 * u, height: 824 * u)
        let shape = superellipse(box)

        // Soft macOS dock shadow
        ctx.saveGState()
        ctx.setShadow(offset: CGSize(width: 0, height: -14 * u), blur: 32 * u, color: rgb(0x160B35, 0.24))
        ctx.addPath(shape)
        ctx.setFillColor(rgb(hexViolet))
        ctx.fillPath()
        ctx.restoreGState()

        // Vibrant 4-corner mesh fill
        ctx.saveGState()
        ctx.addPath(shape)
        ctx.clip()
        drawMeshBackground(ctx, box: box)
        ctx.restoreGState()

        // Crisp subtle specular rim
        ctx.saveGState()
        ctx.addPath(superellipse(box.insetBy(dx: 2 * u, dy: 2 * u)))
        ctx.setStrokeColor(rgb(0xFFFFFF, 0.30))
        ctx.setLineWidth(4 * u)
        ctx.strokePath()
        ctx.restoreGState()

        // White Option G swallowtail kite centered optically inside the squircle
        let k = (576 * u) / 24.0
        ctx.saveGState()
        ctx.translateBy(x: 512 * u - 12 * k, y: 522 * u - 12 * k)
        ctx.scaleBy(x: k, y: k)
        ctx.addPath(Kite.solidPath)
        ctx.setFillColor(rgb(0xFFFFFF))
        ctx.fillPath()
        ctx.restoreGState()
    } else {
        let k = (860 * u) / 24.0
        ctx.saveGState()
        ctx.translateBy(x: 512 * u - 12 * k, y: 512 * u - 12 * k)
        ctx.scaleBy(x: k, y: k)
        ctx.addPath(Kite.solidPath)
        ctx.clip()
        let g = CGGradient(
            colorsSpace: srgb,
            colors: markStops.map { rgb($0.0) } as CFArray,
            locations: markStops.map { $0.1 }
        )!
        ctx.drawLinearGradient(
            g,
            start: CGPoint(x: 1, y: 22),
            end: CGPoint(x: 23, y: 1),
            options: [.drawsBeforeStartLocation, .drawsAfterEndLocation]
        )
        ctx.restoreGState()
    }
}

/// Monochrome template glyph for macOS menu bar:
///   hollow=false ("Menubar on"):  solid two-wing swallowtail
///   hollow=true  ("Menubar off"): crisp single-spine outline
func drawTemplate(_ ctx: CGContext, canvas: CGFloat, hollow: Bool = false) {
    let side = canvas * 0.86
    let k = side / 24.0
    ctx.saveGState()
    // Slight downward optical balance so the upper sail aligns with neighbouring menu bar glyphs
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
var images: [[String: String]] = []
for (pt, scale) in [(16, 1), (16, 2), (32, 1), (32, 2), (128, 1), (128, 2), (256, 1), (256, 2), (512, 1), (512, 2)] {
    let name = "icon_\(pt)x\(pt)\(scale == 2 ? "@2x" : "").png"
    try write(render(pt * scale) { drawMark($0, canvas: $1, background: true) }, "\(iconset)/\(name)")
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
try write(render(1024) { drawMark($0, canvas: $1, background: true) }, "\(brandDir)/icon-1024.png")
try write(render(512) { drawMark($0, canvas: $1, background: false) }, "\(brandDir)/mark-512.png")
try write(render(256) { drawTemplate($0, canvas: $1, hollow: false) }, "\(brandDir)/mark-mono-256.png")
try write(render(256) { drawTemplate($0, canvas: $1, hollow: true) }, "\(brandDir)/mark-mono-off-256.png")

// SVGs from the exact same Bezier coordinates
func f(_ v: CGFloat) -> String { String(format: "%g", Double((v * 10).rounded() / 10)) }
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

func iconSVG() -> String {
    let sq = squirclePath()
    return """
    <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1024 1024" width="1024" height="1024">
      <defs>
        <linearGradient id="bgDiag" x1="100" y1="100" x2="924" y2="924" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stop-color="#FFE63B"/>
          <stop offset="32%" stop-color="#FF5E6C"/>
          <stop offset="68%" stop-color="#6D35FF"/>
          <stop offset="100%" stop-color="#00F0FF"/>
        </linearGradient>
        <radialGradient id="gTL" cx="0.12" cy="0.10" r="0.58">
          <stop offset="0%" stop-color="#FFE63B" stop-opacity="0.98"/>
          <stop offset="55%" stop-color="#FF8A2B" stop-opacity="0.45"/>
          <stop offset="100%" stop-color="#FF8A2B" stop-opacity="0"/>
        </radialGradient>
        <radialGradient id="gTR" cx="0.88" cy="0.18" r="0.54">
          <stop offset="0%" stop-color="#FF2EA6" stop-opacity="0.94"/>
          <stop offset="60%" stop-color="#A12BFF" stop-opacity="0.45"/>
          <stop offset="100%" stop-color="#A12BFF" stop-opacity="0"/>
        </radialGradient>
        <radialGradient id="gBL" cx="0.18" cy="0.90" r="0.55">
          <stop offset="0%" stop-color="#5E2BFF" stop-opacity="0.95"/>
          <stop offset="60%" stop-color="#9A2EFF" stop-opacity="0.40"/>
          <stop offset="100%" stop-color="#9A2EFF" stop-opacity="0"/>
        </radialGradient>
        <radialGradient id="gBR" cx="0.88" cy="0.88" r="0.58">
          <stop offset="0%" stop-color="#00F0FF" stop-opacity="0.98"/>
          <stop offset="55%" stop-color="#008CFF" stop-opacity="0.65"/>
          <stop offset="100%" stop-color="#008CFF" stop-opacity="0"/>
        </radialGradient>
        <clipPath id="sqClip"><path d="\(sq)"/></clipPath>
        <filter id="lift" x="-20%" y="-20%" width="140%" height="140%">
          <feDropShadow dx="0" dy="14" stdDeviation="16" flood-color="#160B35" flood-opacity="0.24"/>
        </filter>
      </defs>
      <path d="\(sq)" fill="#6D35FF" filter="url(#lift)"/>
      <g clip-path="url(#sqClip)">
        <rect x="100" y="100" width="824" height="824" fill="url(#bgDiag)"/>
        <rect x="100" y="100" width="824" height="824" fill="url(#gTL)"/>
        <rect x="100" y="100" width="824" height="824" fill="url(#gTR)"/>
        <rect x="100" y="100" width="824" height="824" fill="url(#gBL)"/>
        <rect x="100" y="100" width="824" height="824" fill="url(#gBR)"/>
      </g>
      <path d="\(sq)" fill="none" stroke="#FFFFFF" stroke-opacity="0.30" stroke-width="4"/>
      <g transform="translate(224 234) scale(24)" fill="#FFFFFF">
        <path d="\(leftWingD)"/>
        <path d="\(rightWingD)"/>
      </g>
    </svg>
    """
}

func markSVG() -> String {
    return """
    <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1024 1024" width="1024" height="1024">
      <defs>
        <linearGradient id="markSweep" x1="1" y1="22" x2="23" y2="1" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stop-color="#5846FF"/>
          <stop offset="48%" stop-color="#8C48FF"/>
          <stop offset="84%" stop-color="#C842FF"/>
          <stop offset="100%" stop-color="#FF52A8"/>
        </linearGradient>
      </defs>
      <g transform="translate(82 82) scale(35.8333)" fill="url(#markSweep)">
        <path d="\(leftWingD)"/>
        <path d="\(rightWingD)"/>
      </g>
    </svg>
    """
}

try iconSVG().write(toFile: "\(brandDir)/icon.svg", atomically: true, encoding: .utf8)
try markSVG().write(toFile: "\(brandDir)/mark.svg", atomically: true, encoding: .utf8)
print("rendered Option G \(iconset), status icons, \(brandDir)/icon-1024.png, icon.svg, mark.svg")
