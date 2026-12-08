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

    private static var rightWing: Path {
        var p = Path()
        p.move(to: CGPoint(x: 18.93, y: 4.20))
        p.addQuadCurve(to: CGPoint(x: 19.70, y: 15.27), control: CGPoint(x: 19.48, y: 9.65))
        p.addCurve(to: CGPoint(x: 9.42, y: 19.04), control1: CGPoint(x: 15.94, y: 13.67), control2: CGPoint(x: 12.42, y: 15.23))
        p.addCurve(to: CGPoint(x: 18.93, y: 4.20), control1: CGPoint(x: 11.72, y: 14.37), control2: CGPoint(x: 15.08, y: 9.20))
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
            let side = min(sz.width, sz.height)
            let k = side / 24.0
            ctx.translateBy(x: (sz.width - side) / 2, y: (sz.height - side) / 2)
            ctx.scaleBy(x: k, y: k)
            if mono {
                ctx.fill(Self.leftWing, with: .color(.primary))
                ctx.fill(Self.rightWing, with: .color(.primary))
            } else {
                let sweep = GraphicsContext.Shading.linearGradient(
                    Gradient(stops: sweepStops),
                    startPoint: CGPoint(x: 2.33, y: 22.77),
                    endPoint: CGPoint(x: 18.73, y: 4.73)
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
