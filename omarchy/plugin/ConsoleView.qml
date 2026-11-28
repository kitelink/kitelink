import QtQuick
import QtQuick.Controls
import qs.Commons
import qs.Commons as Commons
import qs.Ui
import "NodeName.js" as NodeName

// Logs & Active Connections console inside the Omarchy panel.
Column {
  id: root

  required property var service
  required property var bar
  required property color foreground
  required property color urgent
  required property string fontFamily

  signal backRequested()

  property string tab: "logs" // logs | connections
  property string logFilter: ""
  readonly property bool inputFocused: logFilterField.activeFocus

  readonly property color dim: Qt.darker(foreground, 1.55)
  readonly property color accent: Commons.Color.accent

  readonly property var filteredLogs: {
    var f = logFilter.trim().toLowerCase()
    var src = service.logLines || []
    if (f === "") return src
    var out = []
    for (var i = 0; i < src.length; i++) {
      var ln = src[i]
      if ((String(ln.payload || "") + " " + String(ln.type || "")).toLowerCase().indexOf(f) !== -1) {
        out.push(ln)
      }
    }
    return out
  }

  function levelColor(lvl) {
    var t = String(lvl || "").toLowerCase()
    if (t === "error" || t === "fatal") return urgent
    if (t === "warning" || t === "warn") return accent
    if (t === "debug") return dim
    return foreground
  }

  spacing: Style.space(10)

  // ---------- Header ----------
  Item {
    width: parent.width
    height: Math.max(backBtn.implicitHeight, tabGroup.implicitHeight)

    PanelActionButton {
      id: backBtn
      anchors.left: parent.left
      anchors.verticalCenter: parent.verticalCenter
      iconText: "󰁍"
      bordered: true
      foreground: root.foreground
      fontFamily: root.fontFamily
      tooltipText: "Back to nodes"
      onClicked: root.backRequested()
    }

    ButtonGroup {
      id: tabGroup
      anchors.left: backBtn.right
      anchors.leftMargin: Style.space(8)
      anchors.verticalCenter: parent.verticalCenter
      focusable: false
      foreground: root.foreground
      accent: root.accent
      fontFamily: root.fontFamily
      fontSize: Style.font.bodySmall
      value: root.tab
      options: [
        { value: "logs", label: "Logs" },
        { value: "connections", label: "Connections (" + (service.connections ? service.connections.length : 0) + ")" }
      ]
      onChanged: function(v) {
        root.tab = v
        if (v === "logs") service.fetchLogs()
        else service.fetchConnections()
      }
    }
  }

  // ---------- Logs Tab ----------
  Column {
    visible: root.tab === "logs"
    width: parent.width
    spacing: Style.space(6)

    Row {
      width: parent.width
      spacing: Style.space(6)

      TextField {
        id: logFilterField
        width: parent.width - logOpenBtn.implicitWidth - logRefreshBtn.implicitWidth - Style.space(12)
        verticalPadding: Style.space(4)
        placeholderText: "Filter logs…"
        text: root.logFilter
        onTextChanged: root.logFilter = text
      }

      PanelActionButton {
        id: logRefreshBtn
        anchors.verticalCenter: parent.verticalCenter
        iconText: "󰑐"
        bordered: true
        foreground: root.foreground
        hoverColor: root.accent
        fontFamily: root.fontFamily
        tooltipText: "Refresh logs"
        onClicked: service.fetchLogs()
      }

      Button {
        id: logOpenBtn
        text: "File"
        bordered: true
        foreground: root.foreground
        fontFamily: root.fontFamily
        fontSize: Style.font.caption
        verticalPadding: Style.space(4)
        horizontalPadding: Style.space(7)
        tooltipText: "Open core.log in terminal"
        onClicked: {
          if (bar && typeof bar.run === "function" && service.logFile) {
            bar.run("omarchy-launch-tui tail -n 200 -f " + Util.shellQuote(service.logFile))
          }
        }
      }
    }

    BorderSurface {
      width: parent.width
      height: Style.space(310)
      radius: Style.cornerRadius
      color: Style.normalFillFor(root.foreground, root.accent)
      borderSpec: Border.controlSpec("normal", root.foreground, root.accent)

      ListView {
        id: logList
        anchors.fill: parent
        anchors.margins: Style.space(6)
        clip: true
        model: root.filteredLogs
        spacing: Style.space(3)
        boundsBehavior: Flickable.StopAtBounds

        ScrollBar.vertical: ScrollBar { policy: ScrollBar.AsNeeded }

        onCountChanged: Qt.callLater(function() { if (count > 0) positionViewAtEnd() })

        delegate: Row {
          required property var modelData
          width: logList.width - Style.space(6)
          spacing: Style.space(6)

          Text {
            width: Style.space(36)
            textFormat: Text.PlainText
            text: String(modelData.type || "info").toUpperCase().slice(0, 4)
            color: root.levelColor(modelData.type)
            font.family: root.fontFamily
            font.pixelSize: Style.font.caption
            font.bold: true
          }

          Text {
            width: parent.width - Style.space(42)
            textFormat: Text.PlainText
            text: String(modelData.payload || "")
            color: root.foreground
            font.family: root.fontFamily
            font.pixelSize: Style.font.caption
            wrapMode: Text.WrapAnywhere
          }
        }
      }
    }
  }

  // ---------- Connections Tab ----------
  Column {
    visible: root.tab === "connections"
    width: parent.width
    spacing: Style.space(6)

    Item {
      width: parent.width
      height: closeAllBtn.implicitHeight

      Text {
        anchors.left: parent.left
        anchors.verticalCenter: parent.verticalCenter
        textFormat: Text.PlainText
        text: (service.connections ? service.connections.length : 0) + " active · ↓ "
          + NodeName.formatBytes(service.downloadTotal) + "  ↑ " + NodeName.formatBytes(service.uploadTotal)
        color: root.dim
        font.family: root.fontFamily
        font.pixelSize: Style.font.caption
      }

      Button {
        id: closeAllBtn
        anchors.right: parent.right
        text: "Close All"
        bordered: true
        enabled: service.coreRunning && service.connections.length > 0
        foreground: root.foreground
        fontFamily: root.fontFamily
        fontSize: Style.font.caption
        verticalPadding: Style.space(3)
        horizontalPadding: Style.space(7)
        onClicked: service.closeAllConnections()
      }
    }

    BorderSurface {
      width: parent.width
      height: Style.space(310)
      radius: Style.cornerRadius
      color: Style.normalFillFor(root.foreground, root.accent)
      borderSpec: Border.controlSpec("normal", root.foreground, root.accent)

      ListView {
        id: connList
        anchors.fill: parent
        anchors.margins: Style.space(6)
        clip: true
        model: service.connections
        spacing: Style.space(4)
        boundsBehavior: Flickable.StopAtBounds

        ScrollBar.vertical: ScrollBar { policy: ScrollBar.AsNeeded }

        delegate: Item {
          required property var modelData
          width: connList.width - Style.space(6)
          height: connCol.implicitHeight + Style.space(6)

          property string hostLabel: {
            var m = modelData.metadata || {}
            var h = (m.host && m.host !== "") ? m.host : (m.destinationIP || "?")
            return h + ":" + (m.destinationPort || "")
          }
          property string viaLabel: (Array.isArray(modelData.chains) && modelData.chains.length > 0) ? modelData.chains[0] : ""

          Column {
            id: connCol
            anchors.left: parent.left
            anchors.right: closeConnBtn.left
            anchors.rightMargin: Style.space(4)
            anchors.verticalCenter: parent.verticalCenter
            spacing: Style.space(1)

            Text {
              width: parent.width
              elide: Text.ElideRight
              textFormat: Text.PlainText
              text: hostLabel
              color: root.foreground
              font.family: root.fontFamily
              font.pixelSize: Style.font.bodySmall
            }

            Text {
              width: parent.width
              elide: Text.ElideRight
              textFormat: Text.PlainText
              text: (viaLabel !== "" ? viaLabel + " · " : "")
                + (modelData.rule || "")
                + " · ↓" + NodeName.formatBytes(modelData.download || 0)
                + " ↑" + NodeName.formatBytes(modelData.upload || 0)
              color: root.dim
              font.family: root.fontFamily
              font.pixelSize: Style.font.caption
            }
          }

          PanelActionButton {
            id: closeConnBtn
            anchors.right: parent.right
            anchors.verticalCenter: parent.verticalCenter
            iconText: "󰅖"
            foreground: root.dim
            hoverColor: root.urgent
            fontFamily: root.fontFamily
            tooltipText: "Close connection"
            onClicked: service.closeConnection(modelData.id)
          }
        }
      }
    }
  }
}
