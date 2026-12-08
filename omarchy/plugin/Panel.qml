import QtQuick
import QtQuick.Controls
import Quickshell
import Quickshell.Io
import qs.Commons
import qs.Commons as Commons
import qs.Ui
import "NodeName.js" as NodeName

// KiteLink native Omarchy 4.0 bar widget & KeyboardPanel popup.
Panel {
  id: root
  moduleName: "kitelink"
  ipcTarget: "kitelink"
  manageIpc: false

  property string activeView: "nodes" // nodes | profiles | console | settings
  property int nodeCursorIndex: -1
  property bool cursorActive: false
  property var pendingDeleteProfile: null

  readonly property color foreground: bar ? bar.foreground : Commons.Color.foreground
  readonly property color urgent: bar ? bar.urgent : Commons.Color.urgent
  readonly property color accent: Commons.Color.accent
  readonly property color dim: Qt.darker(foreground, 1.55)
  readonly property string fontFamily: bar ? bar.fontFamily : Style.font.family
  readonly property color barIconColor: {
    if (!kite.coreRunning) return Qt.darker(barForeground, 1.7)
    return kite.systemProxy ? barForeground : Qt.darker(barForeground, 1.35)
  }

  implicitWidth: button.implicitWidth
  implicitHeight: button.implicitHeight

  onOpenedChanged: {
    kite.panelOpen = opened
    if (opened) {
      cursorActive = false
      nodeCursorIndex = -1
      Qt.callLater(function() {
        if (panel.loadedContent) panel.loadedContent.forceActiveFocus()
      })
    } else {
      pendingDeleteProfile = null
      activeView = "nodes"
    }
  }

  onActiveViewChanged: kite.activeView = activeView

  Service {
    id: kite
    settings: root.settings
    panelOpen: root.opened
    activeView: root.activeView
  }

  ShellIpc {
    target: root.ipcTarget
    function open(): void { root.open() }
    function close(): void { root.close() }
    function show(): void { root.open() }
    function hide(): void { root.close() }
    function toggle(): void { root.toggle() }
    function refresh(): string { kite.refreshState(true); return "ok" }
    function toggleProxy(): string { kite.toggleSystemProxy(); return "ok" }
    function setMode(m: string): string { kite.setMode(m); return "ok" }
    function status(): string { return kite.statusLine }
  }

  BarIconButton {
    id: button
    anchors.fill: parent
    bar: root.bar
    active: root.opened
    tooltipText: root.opened ? "" : kite.tooltipText
    iconComponent: Component {
      Item {
        KiteIcon {
          x: (parent.width - width) / 2
          y: (parent.height - height) / 2
          iconSize: button.iconSize
          color: root.barIconColor
          badgeColor: root.urgent
          active: kite.coreRunning && kite.systemProxy
          crossed: false
          warning: kite.coreState === "failed"
        }
      }
    }
    onPressed: function(buttonCode) {
      if (root.bar) root.bar.hideTooltip(button)
      if (buttonCode === Qt.RightButton) kite.toggleSystemProxy()
      else if (buttonCode === Qt.MiddleButton) {
        if (kite.currentGroup) kite.testGroup(kite.currentGroup.name)
        else kite.refreshState(true)
      } else {
        root.toggle()
      }
    }
  }

  KeyboardPanel {
    id: panel
    anchorItem: button
    owner: root
    bar: root.bar
    open: root.opened
    focusTarget: panel.loadedContent
    contentWidth: panel.fittedContentWidth(Style.space(456))
    contentHeight: panel.fittedContentHeight(panel.loadedContentHeight, Style.space(620))

    content: PanelKeyCatcher {
      id: keyCatcher
      anchors.fill: parent
      implicitHeight: mainCol.implicitHeight
      blocked: root.pendingDeleteProfile !== null || (
        (root.activeView === "nodes" && nodesView.inputFocused) ||
        (root.activeView === "profiles" && profilesView.inputFocused) ||
        (root.activeView === "console" && consoleView.inputFocused) ||
        (root.activeView === "settings" && settingsView.inputFocused)
      )

      onCloseRequested: {
        if (root.activeView === "nodes" && nodesView.dismissOverlays()) return
        if (root.activeView !== "nodes") root.activeView = "nodes"
        else root.close()
      }

      onMoveRequested: function(dx, dy) {
        if (root.activeView !== "nodes") return
        var total = nodesView.currentNodes.length
        if (total <= 0) return
        root.cursorActive = true
        if (root.nodeCursorIndex < 0) {
          root.nodeCursorIndex = 0
          return
        }
        var step = dy !== 0 ? dy * 2 : dx
        root.nodeCursorIndex = Math.max(0, Math.min(total - 1, root.nodeCursorIndex + step))
      }

      onActivateRequested: {
        if (root.activeView === "nodes" && root.cursorActive) {
          nodesView.activateCursorNode()
        }
      }

      onTextKey: function(t, modifiers) {
        if (root.activeView !== "nodes") return
        if (t === "1") kite.setMode("rule")
        else if (t === "2") kite.setMode("global")
        else if (t === "3") kite.setMode("direct")
        else if (t === "t" && kite.currentGroup) kite.testGroup(kite.currentGroup.name)
        else if (t === "r") kite.refreshState(true)
        else if (t === "/") nodesView.openFilter()
        else if (t === "g") nodesView.toggleGroups()
        else if (t === "p") root.activeView = "profiles"
        else if (t === "c") root.activeView = "console"
      }

      Column {
        id: mainCol
        width: parent.width
        spacing: Style.space(12)

        // ---------- PanelHero ----------
        PanelHero {
          width: parent.width
          title: "KiteLink"
          meta: {
            if (kite.coreRunning) {
              var extra = (kite.downRate > 0 || kite.upRate > 0)
                ? (" · ↓ " + NodeName.formatRate(kite.downRate))
                : (" · :" + kite.mixedPort)
              return kite.statusLine + extra
            }
            return kite.statusLine
          }
          foreground: root.foreground
          fontFamily: root.fontFamily

          iconComponent: Component {
            KiteIcon {
              iconSize: Style.font.display
              color: kite.coreRunning ? root.foreground : root.dim
              badgeColor: root.urgent
              active: kite.coreRunning && kite.systemProxy
              colorful: kite.coreRunning && kite.systemProxy
              crossed: false
              warning: kite.coreState === "failed"
            }
          }

          trailingControl: Component {
            Row {
              spacing: Style.space(5)

              PanelActionButton {
                anchors.verticalCenter: parent.verticalCenter
                iconText: "󰘬"
                bordered: true
                hasCursor: root.activeView === "profiles"
                foreground: root.activeView === "profiles" ? root.accent : root.foreground
                hoverColor: root.accent
                fontFamily: root.fontFamily
                tooltipText: kite.activeProfile
                  ? ("Profiles · " + String(kite.activeProfile.name || "").replace(/</g, "&lt;"))
                  : "Profiles & Subscriptions"
                onClicked: root.activeView = (root.activeView === "profiles" ? "nodes" : "profiles")
              }

              PanelActionButton {
                anchors.verticalCenter: parent.verticalCenter
                iconText: "󰆍"
                bordered: true
                hasCursor: root.activeView === "console"
                foreground: root.activeView === "console" ? root.accent : root.foreground
                hoverColor: root.accent
                fontFamily: root.fontFamily
                tooltipText: "Logs & Connections"
                onClicked: root.activeView = (root.activeView === "console" ? "nodes" : "console")
              }

              PanelActionButton {
                anchors.verticalCenter: parent.verticalCenter
                iconText: "󰒓"
                bordered: true
                hasCursor: root.activeView === "settings"
                foreground: root.activeView === "settings" ? root.accent : root.foreground
                hoverColor: root.accent
                fontFamily: root.fontFamily
                tooltipText: "Settings"
                onClicked: {
                  if (root.activeView === "settings") {
                    root.activeView = "nodes"
                  } else {
                    settingsView.syncFromService()
                    root.activeView = "settings"
                  }
                }
              }

              ToggleSwitch {
                anchors.verticalCenter: parent.verticalCenter
                checked: kite.systemProxy
                busy: kite.busy
                foreground: root.foreground
                accent: root.accent
                onToggled: kite.toggleSystemProxy()
              }
            }
          }
        }

        // ---------- Inline Toast Notice ----------
        BorderSurface {
          visible: kite.noticeText !== ""
          width: parent.width
          implicitHeight: noticeRow.implicitHeight + Style.space(10)
          radius: Style.cornerRadius
          color: Util.alpha(kite.noticeError ? root.urgent : root.accent, 0.16)
          borderSpec: Border.flat(kite.noticeError ? root.urgent : root.accent, 1)

          MouseArea {
            anchors.fill: parent
            onClicked: kite.clearNotice()
          }

          Row {
            id: noticeRow
            anchors.left: parent.left
            anchors.right: parent.right
            anchors.verticalCenter: parent.verticalCenter
            anchors.margins: Style.space(8)
            spacing: Style.space(6)

            Text {
              textFormat: Text.PlainText
              text: kite.noticeError ? "󰀨" : "󰄬"
              color: kite.noticeError ? root.urgent : root.accent
              font.family: root.fontFamily
              font.pixelSize: Style.font.bodySmall
            }

            Text {
              width: parent.width - Style.space(22)
              textFormat: Text.PlainText
              text: kite.noticeText
              color: root.foreground
              font.family: root.fontFamily
              font.pixelSize: Style.font.caption
              wrapMode: Text.WordWrap
            }
          }
        }

        // ---------- Active View ----------
        NodesView {
          id: nodesView
          visible: root.activeView === "nodes"
          width: parent.width
          service: kite
          foreground: root.foreground
          urgent: root.urgent
          fontFamily: root.fontFamily
          cursorIndex: root.nodeCursorIndex
          cursorActive: root.cursorActive
          onOpenProfiles: root.activeView = "profiles"
          onNodeCursorChanged: function(idx) {
            root.cursorActive = true
            root.nodeCursorIndex = idx
          }
        }

        ProfilesView {
          id: profilesView
          visible: root.activeView === "profiles"
          width: parent.width
          service: kite
          bar: root.bar
          foreground: root.foreground
          urgent: root.urgent
          fontFamily: root.fontFamily
          onBackRequested: root.activeView = "nodes"
          onConfirmDeleteProfile: function(p) { root.pendingDeleteProfile = p }
        }

        ConsoleView {
          id: consoleView
          visible: root.activeView === "console"
          width: parent.width
          service: kite
          bar: root.bar
          foreground: root.foreground
          urgent: root.urgent
          fontFamily: root.fontFamily
          onBackRequested: root.activeView = "nodes"
        }

        SettingsView {
          id: settingsView
          visible: root.activeView === "settings"
          width: parent.width
          service: kite
          bar: root.bar
          foreground: root.foreground
          urgent: root.urgent
          fontFamily: root.fontFamily
          onBackRequested: root.activeView = "nodes"
        }

        // ---------- Footer (Nodes View) ----------
        Column {
          visible: root.activeView === "nodes" && kite.profiles.length > 0
          width: parent.width
          spacing: Style.space(8)

          PanelSeparator { foreground: root.foreground }

          Item {
            width: parent.width
            height: Math.max(ratesRow.implicitHeight, portBtn.implicitHeight)

            Row {
              id: ratesRow
              anchors.left: parent.left
              anchors.verticalCenter: parent.verticalCenter
              spacing: Style.space(10)

              Text {
                textFormat: Text.PlainText
                text: "↓ " + NodeName.formatRate(kite.downRate)
                color: root.dim
                font.family: root.fontFamily
                font.pixelSize: Style.font.caption
              }

              Text {
                textFormat: Text.PlainText
                text: "↑ " + NodeName.formatRate(kite.upRate)
                color: root.dim
                font.family: root.fontFamily
                font.pixelSize: Style.font.caption
              }
            }

            Row {
              anchors.right: parent.right
              anchors.verticalCenter: parent.verticalCenter
              spacing: Style.space(6)

              Button {
                id: termBtn
                text: kite.terminalProxyLabel
                iconText: "󰞷"
                bordered: true
                selected: kite.terminalProxyActual
                foreground: kite.terminalProxyActual ? root.accent : root.dim
                accent: root.accent
                fontFamily: root.fontFamily
                fontSize: Style.font.caption
                iconSize: Style.font.caption
                verticalPadding: Style.space(2)
                horizontalPadding: Style.space(6)
                tooltipText: "New terminals default proxy: " + kite.terminalProxyLabel
                  + (kite.terminalProxyActual ? " (Active)" : " (Direct)")
                  + " — click to cycle Off / Follow / On"
                onClicked: kite.cycleTerminalProxyMode()
              }

              Button {
                id: portBtn
                text: ":" + kite.mixedPort
                iconText: "󰆏"
                bordered: true
                foreground: root.dim
                fontFamily: root.fontFamily
                fontSize: Style.font.caption
                iconSize: Style.font.caption
                verticalPadding: Style.space(2)
                horizontalPadding: Style.space(6)
                tooltipText: "Copy shell proxy export command (127.0.0.1:" + kite.mixedPort + ")"
                onClicked: kite.copyShellExport()
              }

              PanelActionButton {
                anchors.verticalCenter: parent.verticalCenter
                iconText: kite.coreRunning ? "󰓛" : "󰐊"
                bordered: true
                enabled: !kite.busy
                foreground: kite.coreRunning ? root.dim : root.accent
                hoverColor: kite.coreRunning ? root.urgent : root.accent
                fontFamily: root.fontFamily
                tooltipText: kite.coreRunning ? "Stop proxy core" : "Start proxy core"
                onClicked: kite.coreRunning ? kite.stopCore() : kite.startCore()
              }
            }
          }
        }
      }

      // ---------- Delete Confirmation Overlay ----------
      ConfirmDialog {
        anchors.fill: parent
        opened: root.pendingDeleteProfile !== null
        message: root.pendingDeleteProfile
          ? ("Delete profile \"" + root.pendingDeleteProfile.name + "\"? Its local YAML and override will be removed.")
          : ""
        confirmText: "Delete"
        cancelText: "Cancel"
        fontFamily: root.fontFamily
        onCanceled: root.pendingDeleteProfile = null
        onConfirmed: {
          if (root.pendingDeleteProfile) {
            kite.deleteProfile(root.pendingDeleteProfile.id)
          }
          root.pendingDeleteProfile = null
        }
      }
    }
  }
}
