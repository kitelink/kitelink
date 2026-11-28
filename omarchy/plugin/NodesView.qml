import QtQuick
import QtQuick.Controls
import qs.Commons
import qs.Commons as Commons
import qs.Ui
import "NodeName.js" as NodeName

// Main KiteLink view: "The window is the node list."
// Mode switch + active profile pill, group tabs, filter/sort/test bar,
// and a responsive 2-column grid of nodes with flags, protocols, and latency.
Column {
  id: root

  required property var service
  required property color foreground
  required property color urgent
  required property string fontFamily
  property int cursorIndex: -1
  property bool cursorActive: false
  readonly property bool inputFocused: filterField.activeFocus || onboardField.activeFocus

  signal openProfiles()
  signal nodeCursorChanged(int idx)

  property string filterText: ""
  property bool sortByLatency: false
  property string onboardUrl: ""
  property string onboardError: ""

  readonly property color dim: Qt.darker(foreground, 1.55)
  readonly property color accent: Commons.Color.accent

  readonly property var currentNodes: {
    var g = service.currentGroup
    if (!g || !Array.isArray(g.all)) return []
    var f = filterText.trim().toLowerCase()
    var list = []
    for (var i = 0; i < g.all.length; i++) {
      var name = g.all[i]
      var info = service.proxies[name]
      if (!info) continue
      var parsed = NodeName.parse(info.name)
      var proto = NodeName.typeLabel(info.type)
      if (f !== "") {
        var hay = (info.name + " " + proto + " " + parsed.region).toLowerCase()
        if (hay.indexOf(f) === -1) continue
      }
      list.push({
        raw: info.name,
        info: info,
        parsed: parsed,
        proto: proto,
        delay: service.delayOf(info)
      })
    }
    if (sortByLatency) {
      list.sort(function(a, b) {
        var da = (a.delay !== null && a.delay > 0) ? a.delay : 999999
        var db = (b.delay !== null && b.delay > 0) ? b.delay : 999999
        return da - db
      })
    }
    return list
  }

  function activateCursorNode() {
    var g = service.currentGroup
    if (!g || cursorIndex < 0 || cursorIndex >= currentNodes.length) return
    service.selectNode(g.name, currentNodes[cursorIndex].raw)
  }

  function latencyColor(d) {
    if (d === null || d === undefined) return dim
    if (d <= 0) return urgent
    if (d < 220) return accent
    if (d < 600) return foreground
    return urgent
  }

  spacing: Style.space(10)

  // ---------- Onboarding (no profiles yet) ----------
  Column {
    visible: service.profiles.length === 0
    width: parent.width
    spacing: Style.space(10)

    PanelSeparator { foreground: root.foreground }

    Text {
      width: parent.width
      textFormat: Text.PlainText
      text: "Add your subscription"
      color: root.foreground
      font.family: root.fontFamily
      font.pixelSize: Style.font.title
      font.bold: true
    }

    Text {
      width: parent.width
      textFormat: Text.PlainText
      text: "Paste a Clash / mihomo subscription link to import nodes and start flying."
      color: root.dim
      font.family: root.fontFamily
      font.pixelSize: Style.font.bodySmall
      wrapMode: Text.WordWrap
    }

    Row {
      width: parent.width
      spacing: Style.space(6)

      TextField {
        id: onboardField
        width: parent.width - onboardImportBtn.implicitWidth - parent.spacing
        placeholderText: "https://… subscription link"
        text: root.onboardUrl
        onTextChanged: root.onboardUrl = text
        onAccepted: onboardImportBtn.clicked()
      }

      Button {
        id: onboardImportBtn
        text: service.busy ? "…" : "Import"
        bordered: true
        selected: root.onboardUrl.trim() !== ""
        enabled: !service.busy && root.onboardUrl.trim() !== ""
        foreground: root.foreground
        fontFamily: root.fontFamily
        onClicked: {
          root.onboardError = ""
          service.addSubscription(root.onboardUrl.trim(), "", function(ok, err) {
            if (ok) {
              root.onboardUrl = ""
              onboardField.text = ""
            } else {
              root.onboardError = err
            }
          })
        }
      }
    }

    Text {
      visible: root.onboardError !== ""
      width: parent.width
      textFormat: Text.PlainText
      text: root.onboardError
      color: root.urgent
      font.family: root.fontFamily
      font.pixelSize: Style.font.caption
      wrapMode: Text.WordWrap
    }
  }

  // ---------- Mode + Active Profile Row ----------
  Item {
    visible: service.profiles.length > 0
    width: parent.width
    height: Math.max(modeGroup.implicitHeight, profileChip.implicitHeight)

    ButtonGroup {
      id: modeGroup
      anchors.left: parent.left
      anchors.verticalCenter: parent.verticalCenter
      focusable: false
      foreground: root.foreground
      accent: root.accent
      fontFamily: root.fontFamily
      fontSize: Style.font.bodySmall
      value: service.mode
      options: [
        { value: "rule", label: "Rule" },
        { value: "global", label: "Global" },
        { value: "direct", label: "Direct" }
      ]
      onChanged: function(v) { service.setMode(v) }
    }

    Button {
      id: profileChip
      anchors.right: parent.right
      anchors.verticalCenter: parent.verticalCenter
      width: Math.min(implicitWidth, parent.width - modeGroup.implicitWidth - Style.space(8))
      bordered: true
      iconText: "󰘬"
      text: service.activeProfile ? service.activeProfile.name : "Profiles"
      tooltipText: "Manage profiles & subscriptions"
      foreground: root.foreground
      fontFamily: root.fontFamily
      fontSize: Style.font.bodySmall
      iconSize: Style.font.iconSmall
      onClicked: root.openProfiles()
    }
  }

  // ---------- Core Stopped / Failed State ----------
  BorderSurface {
    visible: service.profiles.length > 0 && !service.coreRunning
    width: parent.width
    implicitHeight: coreStateCol.implicitHeight + Style.space(20)
    radius: Style.cornerRadius
    color: Style.normalFillFor(root.foreground, root.accent)
    borderSpec: Border.controlSpec("normal", root.foreground, service.coreState === "failed" ? root.urgent : root.accent)

    Column {
      id: coreStateCol
      anchors.left: parent.left
      anchors.right: parent.right
      anchors.verticalCenter: parent.verticalCenter
      anchors.margins: Style.space(10)
      spacing: Style.space(6)

      Text {
        width: parent.width
        textFormat: Text.PlainText
        text: service.coreState === "failed"
          ? "Core failed to start"
          : (service.coreState === "starting" ? "Starting mihomo core…" : "Proxy core is stopped")
        color: service.coreState === "failed" ? root.urgent : root.foreground
        font.family: root.fontFamily
        font.pixelSize: Style.font.subtitle
        font.bold: true
      }

      Text {
        visible: service.coreError !== ""
        width: parent.width
        textFormat: Text.PlainText
        text: service.coreError
        color: root.dim
        font.family: root.fontFamily
        font.pixelSize: Style.font.caption
        wrapMode: Text.WordWrap
      }

      Row {
        spacing: Style.space(8)
        Button {
          text: service.coreState === "failed" ? "Retry" : "Start Core"
          iconText: "󰐊"
          bordered: true
          selected: true
          enabled: !service.busy && service.coreState !== "starting"
          foreground: root.foreground
          fontFamily: root.fontFamily
          fontSize: Style.font.bodySmall
          onClicked: service.startCore()
        }
      }
    }
  }

  // ---------- Proxy Groups Strip ----------
  Flickable {
    id: groupStrip
    visible: service.coreRunning && service.groups.length > 0
    width: parent.width
    height: groupRow.implicitHeight
    contentWidth: groupRow.implicitWidth
    contentHeight: groupRow.implicitHeight
    clip: true
    boundsBehavior: Flickable.StopAtBounds
    flickableDirection: Flickable.HorizontalFlick

    Row {
      id: groupRow
      spacing: Style.space(6)

      Repeater {
        model: service.groups

        Button {
          required property var modelData
          property bool isSelected: service.currentGroup && service.currentGroup.name === modelData.name
          text: modelData.name
          selected: isSelected
          bordered: true
          foreground: root.foreground
          accent: root.accent
          fontFamily: root.fontFamily
          fontSize: Style.font.bodySmall
          verticalPadding: Style.space(4)
          horizontalPadding: Style.space(8)
          tooltipText: modelData.now ? (modelData.name + " → " + NodeName.parse(modelData.now).display) : modelData.name
          onClicked: {
            service.selectedGroup = modelData.name
            root.cursorIndex = -1
          }
        }
      }
    }
  }

  // ---------- Filter + Sort + Test Toolbar ----------
  Item {
    visible: service.coreRunning && service.currentGroup !== null
    width: parent.width
    height: Math.max(filterField.implicitHeight, toolbarRight.implicitHeight)

    TextField {
      id: filterField
      anchors.left: parent.left
      anchors.right: toolbarRight.left
      anchors.rightMargin: Style.space(6)
      anchors.verticalCenter: parent.verticalCenter
      verticalPadding: Style.space(4)
      placeholderText: service.currentGroup
        ? ("Filter " + root.currentNodes.length + " nodes…")
        : "Filter nodes…"
      text: root.filterText
      onTextChanged: {
        root.filterText = text
        root.cursorIndex = -1
      }
      Keys.onEscapePressed: {
        if (text !== "") text = ""
        else focus = false
      }
    }

    Row {
      id: toolbarRight
      anchors.right: parent.right
      anchors.verticalCenter: parent.verticalCenter
      spacing: Style.space(4)

      Button {
        visible: !!(service.currentGroup && NodeName.isAutomatic(service.currentGroup.type) && service.currentGroup.fixed)
        text: "Auto"
        bordered: true
        tooltipText: "Clear manual pick so the group chooses automatically"
        foreground: root.foreground
        fontFamily: root.fontFamily
        fontSize: Style.font.caption
        verticalPadding: Style.space(4)
        horizontalPadding: Style.space(6)
        onClicked: if (service.currentGroup) service.unfixGroup(service.currentGroup.name)
      }

      PanelActionButton {
        iconText: "󰒺"
        bordered: true
        hasCursor: root.sortByLatency
        foreground: root.sortByLatency ? root.accent : root.foreground
        hoverColor: root.accent
        fontFamily: root.fontFamily
        tooltipText: root.sortByLatency ? "Sorted by latency (click for config order)" : "Sort by latency"
        onClicked: root.sortByLatency = !root.sortByLatency
      }

      Button {
        property bool groupTesting: !!(service.currentGroup && service.isTesting(service.currentGroup.name))
        iconText: groupTesting ? "󰑐" : "󱐋"
        iconSpinning: groupTesting
        bordered: true
        enabled: !groupTesting
        foreground: root.foreground
        accent: root.accent
        fontFamily: root.fontFamily
        iconSize: Style.font.iconSmall
        verticalPadding: Style.space(4)
        horizontalPadding: Style.space(7)
        tooltipText: "Test latency of every node in this group"
        onClicked: if (service.currentGroup) service.testGroup(service.currentGroup.name)
      }
    }
  }

  // ---------- 2-Column Node Grid ----------
  Flickable {
    id: nodeFlick
    visible: service.coreRunning && service.currentGroup !== null
    width: parent.width
    height: Math.min(Style.space(330), Math.max(Style.space(120), nodeGrid.implicitHeight + Style.space(4)))
    contentWidth: width
    contentHeight: nodeGrid.implicitHeight
    clip: true
    boundsBehavior: Flickable.StopAtBounds
    flickableDirection: Flickable.VerticalFlick
    interactive: contentHeight > height

    ScrollBar.vertical: ScrollBar {
      id: nodeScroll
      policy: ScrollBar.AsNeeded
    }

    readonly property real innerWidth: width - (interactive ? nodeScroll.width + Style.space(4) : 0)
    readonly property real cellWidth: Math.floor((innerWidth - Style.space(6)) / 2)

    Grid {
      id: nodeGrid
      width: nodeFlick.innerWidth
      columns: 2
      columnSpacing: Style.space(6)
      rowSpacing: Style.space(6)

      Repeater {
        model: root.currentNodes

        CursorSurface {
          id: cell
          required property var modelData
          required property int index

          property bool isSelected: !!(service.currentGroup && service.currentGroup.now === modelData.raw)
          property bool isNodeTesting: service.isTesting(modelData.raw)

          width: nodeFlick.cellWidth
          height: Style.space(46)
          current: isSelected
          hasCursor: root.cursorActive && root.cursorIndex === index
          bordered: true
          foreground: root.foreground
          accent: root.accent

          MouseArea {
            anchors.fill: parent
            hoverEnabled: true
            acceptedButtons: Qt.LeftButton | Qt.RightButton
            onEntered: root.nodeCursorChanged(index)
            onClicked: function(ev) {
              if (ev.button === Qt.RightButton) {
                service.testNode(modelData.raw)
              } else if (service.currentGroup) {
                service.selectNode(service.currentGroup.name, modelData.raw)
              }
            }
          }

          Row {
            anchors.fill: parent
            anchors.leftMargin: Style.space(8)
            anchors.rightMargin: Style.space(8)
            spacing: Style.space(7)

            // Flag or Region badge
            Item {
              width: Style.space(20)
              height: parent.height

              Text {
                anchors.centerIn: parent
                textFormat: Text.PlainText
                text: modelData.parsed.flag !== ""
                  ? modelData.parsed.flag
                  : (modelData.parsed.region !== "" ? modelData.parsed.region : (Array.isArray(modelData.info.all) ? "󰓾" : "󰖟"))
                color: modelData.parsed.flag !== "" ? root.foreground : root.dim
                font.family: root.fontFamily
                font.pixelSize: modelData.parsed.flag !== "" ? Style.font.title : Style.font.caption
                font.bold: modelData.parsed.flag === ""
              }
            }

            Column {
              width: parent.width - Style.space(27)
              anchors.verticalCenter: parent.verticalCenter
              spacing: Style.space(2)

              // Line 1: title + checkmark
              Item {
                width: parent.width
                height: titleTxt.implicitHeight

                Text {
                  id: titleTxt
                  anchors.left: parent.left
                  anchors.right: checkTxt.visible ? checkTxt.left : parent.right
                  anchors.rightMargin: checkTxt.visible ? Style.space(4) : 0
                  textFormat: Text.PlainText
                  text: modelData.parsed.title
                  elide: Text.ElideRight
                  color: cell.isSelected ? root.foreground : root.foreground
                  font.family: root.fontFamily
                  font.pixelSize: Style.font.bodySmall
                  font.bold: cell.isSelected
                }

                Text {
                  id: checkTxt
                  visible: cell.isSelected
                  anchors.right: parent.right
                  anchors.verticalCenter: parent.verticalCenter
                  textFormat: Text.PlainText
                  text: "󰄬"
                  color: root.accent
                  font.family: root.fontFamily
                  font.pixelSize: Style.font.bodySmall
                  font.bold: true
                }
              }

              // Line 2: protocol + latency
              Item {
                width: parent.width
                height: protoTxt.implicitHeight

                Text {
                  id: protoTxt
                  anchors.left: parent.left
                  textFormat: Text.PlainText
                  text: modelData.proto
                  color: root.dim
                  font.family: root.fontFamily
                  font.pixelSize: Style.font.caption
                }

                Text {
                  anchors.right: parent.right
                  textFormat: Text.PlainText
                  text: cell.isNodeTesting
                    ? "…"
                    : (modelData.delay !== null
                        ? (modelData.delay > 0 ? (modelData.delay + " ms") : "timeout")
                        : "—")
                  color: cell.isNodeTesting ? root.accent : root.latencyColor(modelData.delay)
                  font.family: root.fontFamily
                  font.pixelSize: Style.font.caption
                }
              }
            }
          }
        }
      }
    }
  }
}
