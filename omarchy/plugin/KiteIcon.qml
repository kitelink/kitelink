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

  width: iconSize
  height: iconSize
  implicitWidth: iconSize
  implicitHeight: iconSize

  // Canonical optically-centered 0..24 vector space scaled cleanly to iconSize
  Item {
    anchors.centerIn: parent
    width: 24
    height: 24
    scale: root.iconSize / 24.0

    // Transparent canonical 0..24 viewBox anchor so IconContentBounds preserves built-in optical centering
    Rectangle {
      anchors.fill: parent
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

        startX: 18.44; startY: 3.95
        PathCubic { control1X: 13.03; control1Y: 4.44; control2X: 7.70; control2Y: 6.45; x: 3.27; y: 9.94 }
        PathCubic { control1X: 6.92; control1Y: 10.06; control2X: 9.27; control2Y: 11.37; x: 9.27; y: 13.01 }
        PathCubic { control1X: 9.27; control1Y: 14.57; control2X: 4.95; control2Y: 16.70; x: 1.36; y: 20.39 }
        PathCubic { control1X: 3.81; control1Y: 18.67; control2X: 5.77; control2Y: 17.93; x: 6.88; y: 18.46 }
        PathCubic { control1X: 7.41; control1Y: 18.75; control2X: 6.59; control2Y: 21.13; x: 5.31; y: 23.51 }
        PathCubic { control1X: 7.46; control1Y: 21.79; control2X: 8.36; control2Y: 19.98; x: 8.93; y: 17.85 }
        PathCubic { control1X: 10.16; control1Y: 13.83; control2X: 13.52; control2Y: 8.83; x: 18.44; y: 3.95 }
      }

      // Piece 1: Lower-right wing separated by crisp curved spine gap
      ShapePath {
        strokeWidth: 0
        strokeColor: "transparent"
        fillColor: root.colorful ? "transparent" : root.color
        fillGradient: root.colorful ? brandGradient : null

        startX: 18.93; startY: 4.20
        PathQuad { controlX: 19.48; controlY: 9.65; x: 19.70; y: 15.27 }
        PathCubic { control1X: 15.94; control1Y: 13.67; control2X: 12.42; control2Y: 15.23; x: 9.42; y: 19.04 }
        PathCubic { control1X: 11.72; control1Y: 14.37; control2X: 15.08; control2Y: 9.20; x: 18.93; y: 4.20 }
      }

      LinearGradient {
        id: brandGradient
        // Canonical KiteLink VI: B3 Graphite Spectrum on dark surfaces, A3 Solar Sweep on light surfaces
        readonly property bool isDarkSurface: {
          var bg = Commons.Color.popups.background
          return (bg.r * 0.299 + bg.g * 0.587 + bg.b * 0.114) < 0.5
        }
        x1: 2.33; y1: 22.77
        x2: 18.73; y2: 4.73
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
        strokeWidth: 1.27
        joinStyle: ShapePath.RoundJoin
        capStyle: ShapePath.RoundCap

        startX: 18.52; startY: 4.61
        PathCubic { control1X: 13.15; control1Y: 5.02; control2X: 7.87; control2Y: 6.86; x: 3.52; y: 10.06 }
        PathCubic { control1X: 7.00; control1Y: 10.22; control2X: 9.18; control2Y: 11.45; x: 9.18; y: 13.01 }
        PathCubic { control1X: 9.18; control1Y: 14.53; control2X: 5.08; control2Y: 16.58; x: 1.80; y: 20.02 }
        PathCubic { control1X: 3.97; control1Y: 18.59; control2X: 5.77; control2Y: 17.93; x: 6.80; y: 18.46 }
        PathCubic { control1X: 7.29; control1Y: 18.75; control2X: 6.55; control2Y: 20.93; x: 5.49; y: 22.89 }
        PathCubic { control1X: 7.50; control1Y: 21.29; control2X: 8.52; control2Y: 19.70; x: 9.42; y: 18.26 }
        PathCubic { control1X: 12.46; control1Y: 15.02; control2X: 15.98; control2Y: 13.63; x: 19.51; y: 15.10 }
        PathQuad { controlX: 19.34; controlY: 9.86; x: 18.52; y: 4.61 }
      }

      ShapePath {
        fillColor: "transparent"
        strokeColor: root.color
        strokeWidth: 1.19
        joinStyle: ShapePath.RoundJoin
        capStyle: ShapePath.RoundCap

        startX: 18.52; startY: 4.61
        PathCubic { control1X: 14.18; control1Y: 9.08; control2X: 11.06; control2Y: 13.96; x: 9.42; y: 18.26 }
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
