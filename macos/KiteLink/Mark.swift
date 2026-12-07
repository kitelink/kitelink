import SwiftUI

/// The KiteLink "Option G" swallowtail kite mark in SwiftUI Canvas.
/// Follows the canonical brand VI palette:
///   - Light mode (A3 · Solar Sweep):      #00B8FF -> #6A42FF -> #EE3F98 -> #FFB02E
///   - Dark mode  (B3 · Graphite Spectrum): #2CE4FF -> #7E5CFF -> #FF5CA8 -> #FFD257
struct KiteMark: View {
    @Environment(\.colorScheme) private var colorScheme
    var size: CGFloat = 24
    var mono: Bool = false

    private static var leftWing: Path {
        var p = Path()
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

    private static var rightWing: Path {
        var p = Path()
        p.move(to: CGPoint(x: 22.25, y: 0.35))
        p.addQuadCurve(to: CGPoint(x: 23.18, y: 13.85), control: CGPoint(x: 22.92, y: 7.00))
        p.addCurve(to: CGPoint(x: 10.65, y: 18.45), control1: CGPoint(x: 18.60, y: 11.90), control2: CGPoint(x: 14.30, y: 13.80))
        p.addCurve(to: CGPoint(x: 22.25, y: 0.35), control1: CGPoint(x: 13.45, y: 12.75), control2: CGPoint(x: 17.55, y: 6.45))
        p.closeSubpath()
        return p
    }

    private var sweepStops: [Gradient.Stop] {
        if colorScheme == .dark {
            // B3 · Graphite Spectrum
            return [
                .init(color: Color(red: 0x2C / 255, green: 0xE4 / 255, blue: 0xFF / 255), location: 0.00),
                .init(color: Color(red: 0x7E / 255, green: 0x5C / 255, blue: 0xFF / 255), location: 0.34),
                .init(color: Color(red: 0xFF / 255, green: 0x5C / 255, blue: 0xA8 / 255), location: 0.70),
                .init(color: Color(red: 0xFF / 255, green: 0xD2 / 255, blue: 0x57 / 255), location: 1.00),
            ]
        } else {
            // A3 · Solar Sweep
            return [
                .init(color: Color(red: 0x00 / 255, green: 0xB8 / 255, blue: 0xFF / 255), location: 0.00),
                .init(color: Color(red: 0x6A / 255, green: 0x42 / 255, blue: 0xFF / 255), location: 0.32),
                .init(color: Color(red: 0xEE / 255, green: 0x3F / 255, blue: 0x98 / 255), location: 0.68),
                .init(color: Color(red: 0xFF / 255, green: 0xB0 / 255, blue: 0x2E / 255), location: 1.00),
            ]
        }
    }

    var body: some View {
        Canvas { ctx, sz in
            let side = min(sz.width, sz.height) * 0.92
            let k = side / 24.0
            ctx.translateBy(x: (sz.width - side) / 2, y: (sz.height - side) / 2)
            ctx.scaleBy(x: k, y: k)
            if mono {
                ctx.fill(Self.leftWing, with: .color(.primary))
                ctx.fill(Self.rightWing, with: .color(.primary))
            } else {
                let sweep = GraphicsContext.Shading.linearGradient(
                    Gradient(stops: sweepStops),
                    startPoint: CGPoint(x: 2, y: 23),
                    endPoint: CGPoint(x: 22, y: 1)
                )
                ctx.fill(Self.leftWing, with: sweep)
                ctx.fill(Self.rightWing, with: sweep)
            }
        }
        .frame(width: size, height: size)
    }
}

/// Mark + wordmark, for the window bar and About.
struct Lockup: View {
    var body: some View {
        HStack(spacing: 6) {
            KiteMark(size: 22)
            Text("KiteLink").font(.system(size: 14, weight: .semibold)).tracking(-0.2)
        }
    }
}
