import QtQuick
import qs.Commons
import qs.Commons as Commons
import qs.Ui

// Native vector rendering of the KiteLink kite mark. Matches Omarchy's
// TailscaleIcon pattern: crisp at 12px bar slot sizes and 24px hero headers,
// fully theme-reactive with no blurry bitmap or SVG scaling quirks.
Item {
  id: root

  property real iconSize: Style.font.icon
  property color color: Commons.Color.foreground
  property color badgeColor: Commons.Color.urgent
  property bool active: true
  property bool crossed: false
  property bool warning: false

  width: iconSize
  height: iconSize
  implicitWidth: iconSize
  implicitHeight: iconSize

  onColorChanged: canvas.requestPaint()
  onActiveChanged: canvas.requestPaint()
  onIconSizeChanged: canvas.requestPaint()

  Canvas {
    id: canvas
    anchors.fill: parent
    antialiasing: true
    renderStrategy: Canvas.Cooperative

    onPaint: {
      var ctx = getContext("2d")
      ctx.reset()
      var w = width
      var h = height
      if (w <= 0 || h <= 0) return

      ctx.save()
      ctx.translate(w * 0.5, h * 0.5)
      ctx.rotate(16 * Math.PI / 180)
      var s = Math.min(w, h) / 24.0

      // Kite body silhouette (matches brand/mark.svg proportions)
      ctx.beginPath()
      ctx.moveTo(0, -10.4 * s)
      ctx.quadraticCurveTo(4.6 * s, -7.6 * s, 8.2 * s, -2.0 * s)
      ctx.quadraticCurveTo(4.6 * s, 5.1 * s, 0, 11.4 * s)
      ctx.quadraticCurveTo(-4.6 * s, 5.1 * s, -8.2 * s, -2.0 * s)
      ctx.quadraticCurveTo(-4.6 * s, -7.6 * s, 0, -10.4 * s)
      ctx.closePath()

      ctx.fillStyle = root.color
      if (root.active) {
        ctx.fill()
      } else {
        ctx.globalAlpha = 0.28
        ctx.fill()
        ctx.globalAlpha = 1.0
        ctx.strokeStyle = root.color
        ctx.lineWidth = Math.max(1.2, 1.5 * s)
        ctx.stroke()
      }

      // Inner spars & knot cutout (drawn in composite destination-out for crisp negative space)
      if (root.active) {
        ctx.globalCompositeOperation = "destination-out"
        ctx.strokeStyle = "#000000"
        ctx.lineWidth = Math.max(1.0, 1.3 * s)
        ctx.lineCap = "round"

        ctx.beginPath()
        ctx.moveTo(0, -10.4 * s)
        ctx.lineTo(0, -5.2 * s)
        ctx.moveTo(0, -0.6 * s)
        ctx.lineTo(0, 11.4 * s)
        ctx.moveTo(-8.2 * s, -2.0 * s)
        ctx.quadraticCurveTo(-4.1 * s, -3.0 * s, -2.4 * s, -3.0 * s)
        ctx.moveTo(2.4 * s, -3.0 * s)
        ctx.quadraticCurveTo(4.1 * s, -3.0 * s, 8.2 * s, -2.0 * s)
        ctx.stroke()

        ctx.beginPath()
        ctx.arc(0, -3.0 * s, 2.2 * s, 0, Math.PI * 2)
        ctx.fillStyle = "#000000"
        ctx.fill()

        // Center dot back in foreground color
        ctx.globalCompositeOperation = "source-over"
        ctx.beginPath()
        ctx.arc(0, -3.0 * s, 0.9 * s, 0, Math.PI * 2)
        ctx.fillStyle = root.color
        ctx.fill()
      }

      ctx.restore()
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
      text: "!"
      color: Commons.Color.background
      font.family: Style.font.family
      font.pixelSize: Math.max(6, parent.height * 0.72)
      font.bold: true
    }
  }
}
