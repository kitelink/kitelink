import QtQuick
import QtQuick.Shapes
import qs.Commons
import qs.Commons as Commons
import qs.Ui

// Native GPU-antialiased vector rendering of the KiteLink "Option G" swallowtail kite.
// Uses QtQuick.Shapes CurveRenderer so curves stay razor-sharp at any HiDPI scale
// (14-18px bar slots up to large panel headers):
//   - active=true:  filled two-wing swallowtail silhouette ("Menubar on")
//   - active=false: clean single-spine outline ("Menubar off")
//   - colorful=true (when active): vibrant Option G gradient lockup
Item {
  id: root

  property real iconSize: Style.font.icon
  property color color: Commons.Color.foreground
  property color badgeColor: Commons.Color.urgent
  property bool active: true
  property bool colorful: false
  property bool crossed: false
  property bool warning: false
  // Positive values add top optical headroom (in 0..24 units) so BarIconContent's
  // tight-bounds centering places the heavier upper sail lower in the bar slot.
  property real opticalShiftY: 0

  width: iconSize
  height: iconSize
  implicitWidth: iconSize
  implicitHeight: iconSize

  // Normalized 0..24 vector space scaled cleanly to iconSize
  Item {
    anchors.centerIn: parent
    width: 24
    height: 24
    scale: (root.iconSize * 0.94) / 24.0

    // Transparent optical headroom anchor recognised by Omarchy's IconContentBounds
    Rectangle {
      visible: root.opticalShiftY > 0
      x: 11
      y: -root.opticalShiftY
      width: 2
      height: root.opticalShiftY
      color: "transparent"
    }

    // --- Active ("Menubar on" / brand lockup): two-piece swallowtail silhouette ---
    Shape {
      anchors.fill: parent
      visible: root.active
      preferredRendererType: Shape.CurveRenderer
      antialiasing: true

      // Piece 0: Upper-left wing + forked swallowtail
      ShapePath {
        strokeWidth: 0
        strokeColor: "transparent"
        fillColor: root.colorful ? "transparent" : root.color
        fillGradient: root.colorful ? brandGradient : null

        startX: 21.65; startY: 0.05
        PathCubic { control1X: 15.05; control1Y: 0.65; control2X: 8.55; control2Y: 3.10; x: 3.15; y: 7.35 }
        PathCubic { control1X: 7.60; control1Y: 7.50; control2X: 10.46; control2Y: 9.10; x: 10.46; y: 11.10 }
        PathCubic { control1X: 10.46; control1Y: 13.00; control2X: 5.20; control2Y: 15.60; x: 0.82; y: 20.10 }
        PathCubic { control1X: 3.80; control1Y: 18.00; control2X: 6.20; control2Y: 17.10; x: 7.55; y: 17.75 }
        PathCubic { control1X: 8.20; control1Y: 18.10; control2X: 7.20; control2Y: 21.00; x: 5.64; y: 23.90 }
        PathCubic { control1X: 8.25; control1Y: 21.80; control2X: 9.35; control2Y: 19.60; x: 10.05; y: 17.00 }
        PathCubic { control1X: 11.55; control1Y: 12.10; control2X: 15.65; control2Y: 6.00; x: 21.65; y: 0.05 }
      }

      // Piece 1: Lower-right wing separated by crisp curved spine gap
      ShapePath {
        strokeWidth: 0
        strokeColor: "transparent"
        fillColor: root.colorful ? "transparent" : root.color
        fillGradient: root.colorful ? brandGradient : null

        startX: 22.25; startY: 0.35
        PathQuad { controlX: 22.92; controlY: 7.00; x: 23.18; y: 13.85 }
        PathCubic { control1X: 18.60; control1Y: 11.90; control2X: 14.30; control2Y: 13.80; x: 10.65; y: 18.45 }
        PathCubic { control1X: 13.45; control1Y: 12.75; control2X: 17.55; control2Y: 6.45; x: 22.25; y: 0.35 }
      }

      LinearGradient {
        id: brandGradient
        // Canonical KiteLink VI: B3 Graphite Spectrum on dark surfaces, A3 Solar Sweep on light surfaces
        readonly property bool isDarkSurface: {
          var bg = Commons.Color.popups.background
          return (bg.r * 0.299 + bg.g * 0.587 + bg.b * 0.114) < 0.5
        }
        x1: 2.0; y1: 23.0
        x2: 22.0; y2: 1.0
        GradientStop { position: 0.00; color: brandGradient.isDarkSurface ? "#2CE4FF" : "#00B8FF" }
        GradientStop { position: 0.33; color: brandGradient.isDarkSurface ? "#7E5CFF" : "#6A42FF" }
        GradientStop { position: 0.69; color: brandGradient.isDarkSurface ? "#FF5CA8" : "#EE3F98" }
        GradientStop { position: 1.00; color: brandGradient.isDarkSurface ? "#FFD257" : "#FFB02E" }
      }
    }

    // --- Inactive ("Menubar off"): crisp single-spine outline ---
    Shape {
      anchors.fill: parent
      visible: !root.active
      preferredRendererType: Shape.CurveRenderer
      antialiasing: true

      ShapePath {
        fillColor: "transparent"
        strokeColor: root.color
        strokeWidth: 1.55
        joinStyle: ShapePath.RoundJoin
        capStyle: ShapePath.RoundCap

        startX: 21.75; startY: 0.85
        PathCubic { control1X: 15.20; control1Y: 1.35; control2X: 8.75; control2Y: 3.60; x: 3.45; y: 7.50 }
        PathCubic { control1X: 7.70; control1Y: 7.70; control2X: 10.35; control2Y: 9.20; x: 10.35; y: 11.10 }
        PathCubic { control1X: 10.35; control1Y: 12.95; control2X: 5.35; control2Y: 15.45; x: 1.35; y: 19.65 }
        PathCubic { control1X: 4.00; control1Y: 17.90; control2X: 6.20; control2Y: 17.10; x: 7.45; y: 17.75 }
        PathCubic { control1X: 8.05; control1Y: 18.10; control2X: 7.15; control2Y: 20.75; x: 5.85; y: 23.15 }
        PathCubic { control1X: 8.30; control1Y: 21.20; control2X: 9.55; control2Y: 19.25; x: 10.65; y: 17.50 }
        PathCubic { control1X: 14.35; control1Y: 13.55; control2X: 18.65; control2Y: 11.85; x: 22.95; y: 13.65 }
        PathQuad { controlX: 22.75; controlY: 7.25; x: 21.75; y: 0.85 }
      }

      ShapePath {
        fillColor: "transparent"
        strokeColor: root.color
        strokeWidth: 1.45
        joinStyle: ShapePath.RoundJoin
        capStyle: ShapePath.RoundCap

        startX: 21.75; startY: 0.85
        PathCubic { control1X: 16.45; control1Y: 6.30; control2X: 12.65; control2Y: 12.25; x: 10.65; y: 17.50 }
      }
    }
  }

  Rectangle {
    visible: root.crossed
    anchors.centerIn: parent
    width: parent.width * 1.18
    height: Math.max(1.5, parent.height * 0.12)
    radius: height / 2
    color: root.color
    rotation: -45
  }

  BorderSurface {
    visible: root.warning
    width: Math.max(7, parent.width * 0.42)
    height: width
    radius: width / 2
    color: root.badgeColor
    anchors.right: parent.right
    anchors.bottom: parent.bottom
    borderSpec: Border.flat(Commons.Color.popups.background, 1)

    Text {
      anchors.centerIn: parent
      textFormat: Text.PlainText
      text: "!"
      color: Commons.Color.background
      font.family: Style.font.family
      font.pixelSize: Math.max(6, parent.height * 0.72)
      font.bold: true
    }
  }
}
