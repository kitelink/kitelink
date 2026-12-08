import QtQuick
import QtQuick.Controls
import qs.Commons
import qs.Commons as Commons
import qs.Ui

// Settings view matching KiteLink's General / Proxy / Core controls in native Omarchy style.
Column {
  id: root

  required property var service
  required property var bar
  required property color foreground
  required property color urgent
  required property string fontFamily

  signal backRequested()

  property string mixedPortText: String(service.mixedPort || 7890)
  property string controllerPortText: String(service.controllerPort || 9090)
  property string latencyUrlText: ""
  property string latencyTimeoutText: "5000"
  property string bypassText: ""
  property string terminalBypassText: ""
  property string uaText: ""

  readonly property bool inputFocused:
    mixedField.activeFocus || ctrlField.activeFocus || latencyUrlField.activeFocus ||
    latencyTimeoutField.activeFocus || bypassField.activeFocus ||
    terminalBypassField.activeFocus || uaField.activeFocus

  readonly property color dim: Qt.darker(foreground, 1.55)
  readonly property color accent: Commons.Color.accent

  function syncFromService() {
    var s = service.appSettings || {}
    var c = s.core || {}
    mixedPortText = String(c.mixedPort || 7890)
    controllerPortText = String(c.controllerPort || 9090)
    latencyUrlText = String(c.latencyURL || "https://www.gstatic.com/generate_204")
    latencyTimeoutText = String(c.latencyTimeoutMs || 5000)
    bypassText = String(s.bypass || "")
    terminalBypassText = String(s.terminalBypass || "")
    uaText = String(s.subscriptionUserAgent || "")
  }

  Component.onCompleted: syncFromService()

  spacing: Style.space(10)

  // ---------- Header ----------
  Item {
    width: parent.width
    height: backBtn.implicitHeight

    Row {
      anchors.left: parent.left
      anchors.verticalCenter: parent.verticalCenter
      spacing: Style.space(8)

      PanelActionButton {
        id: backBtn
        iconText: "󰁍"
        bordered: true
        foreground: root.foreground
        fontFamily: root.fontFamily
        tooltipText: "Back to nodes"
        onClicked: root.backRequested()
      }

      Text {
        anchors.verticalCenter: parent.verticalCenter
        textFormat: Text.PlainText
        text: "Settings"
        color: root.foreground
        font.family: root.fontFamily
        font.pixelSize: Style.font.subtitle
        font.bold: true
      }
    }

    Text {
      anchors.right: parent.right
      anchors.verticalCenter: parent.verticalCenter
      textFormat: Text.PlainText
      text: "v" + service.appVersion + (service.coreVersion ? (" · mihomo " + service.coreVersion) : "")
      color: root.dim
      font.family: root.fontFamily
      font.pixelSize: Style.font.caption
    }
  }

  Flickable {
    width: parent.width
    height: Math.min(Style.space(370), settingsCol.implicitHeight + Style.space(4))
    contentWidth: width
    contentHeight: settingsCol.implicitHeight
    clip: true
    boundsBehavior: Flickable.StopAtBounds
    flickableDirection: Flickable.VerticalFlick
    interactive: contentHeight > height

    ScrollBar.vertical: ScrollBar {
      id: setScroll
      policy: ScrollBar.AsNeeded
    }

    Column {
      id: settingsCol
      width: parent.width - (parent.interactive ? setScroll.width + Style.space(4) : 0)
      spacing: Style.space(10)

      // ---------- Core lifecycle ----------
      PanelSectionHeader {
        text: "Core"
        foreground: root.foreground
        fontFamily: root.fontFamily
      }

      Row {
        spacing: Style.space(6)

        Button {
          text: service.coreRunning ? "Restart" : "Start"
          iconText: service.coreRunning ? "󰑐" : "󰐊"
          bordered: true
          enabled: !service.busy
          foreground: root.foreground
          fontFamily: root.fontFamily
          fontSize: Style.font.bodySmall
          onClicked: service.coreRunning ? service.restartCore() : service.startCore()
        }

        Button {
          text: "Stop"
          iconText: "󰓛"
          bordered: true
          enabled: !service.busy && service.coreRunning
          foreground: root.foreground
          fontFamily: root.fontFamily
          fontSize: Style.font.bodySmall
          onClicked: service.stopCore()
        }

        Button {
          text: "Update Geo"
          bordered: true
          enabled: !service.busy && service.coreRunning
          foreground: root.foreground
          fontFamily: root.fontFamily
          fontSize: Style.font.bodySmall
          onClicked: service.updateGeo()
        }
      }

      PanelSeparator { foreground: root.foreground }

      // ---------- Listener Ports ----------
      PanelSectionHeader {
        text: "Listener"
        foreground: root.foreground
        fontFamily: root.fontFamily
      }

      Row {
        width: parent.width
        spacing: Style.space(8)

        Column {
          width: Style.space(110)
          spacing: Style.space(2)
          Text {
            textFormat: Text.PlainText
            text: "Mixed port"
            color: root.dim
            font.family: root.fontFamily
            font.pixelSize: Style.font.caption
          }
          TextField {
            id: mixedField
            width: parent.width
            verticalPadding: Style.space(4)
            text: root.mixedPortText
            onTextChanged: root.mixedPortText = text
          }
        }

        Column {
          width: Style.space(110)
          spacing: Style.space(2)
          Text {
            textFormat: Text.PlainText
            text: "Controller port"
            color: root.dim
            font.family: root.fontFamily
            font.pixelSize: Style.font.caption
          }
          TextField {
            id: ctrlField
            width: parent.width
            verticalPadding: Style.space(4)
            text: root.controllerPortText
            onTextChanged: root.controllerPortText = text
          }
        }

        Button {
          anchors.bottom: parent.bottom
          text: "Apply"
          bordered: true
          selected: true
          enabled: !service.busy
          foreground: root.foreground
          accent: root.accent
          fontFamily: root.fontFamily
          fontSize: Style.font.bodySmall
          onClicked: {
            var mp = parseInt(root.mixedPortText, 10)
            var cp = parseInt(root.controllerPortText, 10)
            if (!isFinite(mp) || mp < 1 || mp > 65535 || !isFinite(cp) || cp < 1 || cp > 65535 || mp === cp) {
              service.showNotice("Ports must be valid distinct numbers (1-65535).", true)
              return
            }
            service.updateSettings({ core: { mixedPort: mp, controllerPort: cp } })
          }
        }
      }

      Toggle {
        width: parent.width
        label: "Allow connections from LAN"
        checked: !!(service.appSettings && service.appSettings.core && service.appSettings.core.allowLAN)
        foreground: root.foreground
        accent: root.accent
        fontFamily: root.fontFamily
        titleSize: Style.font.bodySmall
        onClicked: service.updateSettings({ core: { allowLAN: !checked } })
      }

      PanelSeparator { foreground: root.foreground }

      // ---------- Core Options ----------
      PanelSectionHeader {
        text: "Engine"
        foreground: root.foreground
        fontFamily: root.fontFamily
      }

      ButtonGroup {
        focusable: false
        foreground: root.foreground
        accent: root.accent
        fontFamily: root.fontFamily
        fontSize: Style.font.caption
        value: (service.appSettings && service.appSettings.core && service.appSettings.core.logLevel) || "info"
        options: ["silent", "error", "warning", "info", "debug"]
        onChanged: function(v) { service.updateSettings({ core: { logLevel: v } }) }
      }

      Toggle {
        width: parent.width
        label: "IPv6"
        checked: !!(service.appSettings && service.appSettings.core && service.appSettings.core.ipv6)
        foreground: root.foreground
        accent: root.accent
        fontFamily: root.fontFamily
        titleSize: Style.font.bodySmall
        onClicked: service.updateSettings({ core: { ipv6: !checked } })
      }

      Toggle {
        width: parent.width
        label: "Unified delay"
        description: "Exclude handshake so nodes compare fairly"
        checked: !!(service.appSettings && service.appSettings.core && service.appSettings.core.unifiedDelay)
        foreground: root.foreground
        accent: root.accent
        fontFamily: root.fontFamily
        titleSize: Style.font.bodySmall
        onClicked: service.updateSettings({ core: { unifiedDelay: !checked } })
      }

      Toggle {
        width: parent.width
        label: "TCP concurrent"
        checked: !!(service.appSettings && service.appSettings.core && service.appSettings.core.tcpConcurrent)
        foreground: root.foreground
        accent: root.accent
        fontFamily: root.fontFamily
        titleSize: Style.font.bodySmall
        onClicked: service.updateSettings({ core: { tcpConcurrent: !checked } })
      }

      Toggle {
        width: parent.width
        label: "Update subscriptions automatically"
        checked: !!(service.appSettings && service.appSettings.autoUpdateProfiles)
        foreground: root.foreground
        accent: root.accent
        fontFamily: root.fontFamily
        titleSize: Style.font.bodySmall
        onClicked: service.updateSettings({ autoUpdateProfiles: !checked })
      }

      PanelSeparator { foreground: root.foreground }

      // ---------- Terminal Proxy ----------
      PanelSectionHeader {
        text: "Terminal"
        foreground: root.foreground
        fontFamily: root.fontFamily
      }

      ButtonGroup {
        focusable: false
        foreground: root.foreground
        accent: root.accent
        fontFamily: root.fontFamily
        fontSize: Style.font.caption
        value: (service.appSettings && service.appSettings.terminalProxyMode) || "off"
        options: [
          { value: "off", label: "Off", tooltip: "Keep terminals direct by default" },
          { value: "follow", label: "Follow System", tooltip: "Match the System Proxy switch" },
          { value: "on", label: "Always On", tooltip: "Proxy terminals whenever Core is running" }
        ]
        onChanged: function(v) { service.setTerminalProxyMode(v) }
      }

      Text {
        width: parent.width
        textFormat: Text.PlainText
        text: "Per-shell override: kp on|off|auto|status · Per-command: noproxy / withproxy"
        color: root.dim
        font.family: root.fontFamily
        font.pixelSize: Style.font.caption
        wrapMode: Text.WordWrap
      }

      Toggle {
        width: parent.width
        label: "Export ALL_PROXY (socks5h)"
        description: "Off avoids breaking npm, pip, and curl"
        checked: !!(service.appSettings && service.appSettings.terminalExportAllProxy)
        foreground: root.foreground
        accent: root.accent
        fontFamily: root.fontFamily
        titleSize: Style.font.bodySmall
        onClicked: service.updateSettings({ terminalExportAllProxy: !checked })
      }

      TextField {
        id: terminalBypassField
        width: parent.width
        verticalPadding: Style.space(4)
        placeholderText: "Extra terminal bypass hosts (e.g. registry.npmjs.org)"
        text: root.terminalBypassText
        onTextChanged: root.terminalBypassText = text
      }

      PanelSeparator { foreground: root.foreground }

      // ---------- Latency, Bypass & User-Agent ----------
      PanelSectionHeader {
        text: "Proxy & Subscriptions"
        foreground: root.foreground
        fontFamily: root.fontFamily
      }

      TextField {
        id: latencyUrlField
        width: parent.width
        verticalPadding: Style.space(4)
        placeholderText: "Latency test URL"
        text: root.latencyUrlText
        onTextChanged: root.latencyUrlText = text
      }

      Row {
        width: parent.width
        spacing: Style.space(8)
        Text {
          anchors.verticalCenter: parent.verticalCenter
          textFormat: Text.PlainText
          text: "Timeout (ms):"
          color: root.dim
          font.family: root.fontFamily
          font.pixelSize: Style.font.caption
        }
        TextField {
          id: latencyTimeoutField
          width: Style.space(90)
          verticalPadding: Style.space(4)
          text: root.latencyTimeoutText
          onTextChanged: root.latencyTimeoutText = text
        }
      }

      TextField {
        id: bypassField
        width: parent.width
        verticalPadding: Style.space(4)
        placeholderText: "System proxy bypass hosts (comma separated)"
        text: root.bypassText
        onTextChanged: root.bypassText = text
      }

      TextField {
        id: uaField
        width: parent.width
        verticalPadding: Style.space(4)
        placeholderText: "Subscription User-Agent (default: ClashMeta/1.19.34 KiteLink/0.1.0)"
        text: root.uaText
        onTextChanged: root.uaText = text
      }

      Row {
        spacing: Style.space(8)

        Button {
          text: "Save Changes"
          bordered: true
          selected: true
          enabled: !service.busy
          foreground: root.foreground
          accent: root.accent
          fontFamily: root.fontFamily
          fontSize: Style.font.bodySmall
          onClicked: {
            var ms = parseInt(root.latencyTimeoutText, 10)
            service.updateSettings({
              bypass: root.bypassText.trim(),
              terminalBypass: root.terminalBypassText.trim(),
              subscriptionUserAgent: root.uaText.trim(),
              core: {
                latencyURL: root.latencyUrlText.trim() || "https://www.gstatic.com/generate_204",
                latencyTimeoutMs: (isFinite(ms) && ms >= 500) ? ms : 5000
              }
            })
          }
        }

        Button {
          text: "Global Override"
          bordered: true
          foreground: root.foreground
          fontFamily: root.fontFamily
          fontSize: Style.font.bodySmall
          onClicked: {
            if (bar && typeof bar.run === "function") {
              bar.run("omarchy-launch-tui " + Util.shellQuote(service.ctlBin + " override edit global"))
            }
          }
        }

        Button {
          text: "Data Folder"
          bordered: true
          foreground: root.foreground
          fontFamily: root.fontFamily
          fontSize: Style.font.bodySmall
          onClicked: {
            if (bar && typeof bar.run === "function" && service.dataDir) {
              bar.run("xdg-open " + Util.shellQuote(service.dataDir))
            }
          }
        }
      }
    }
  }
}
