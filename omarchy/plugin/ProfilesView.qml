import QtQuick
import QtQuick.Controls
import qs.Commons
import qs.Commons as Commons
import qs.Ui
import "NodeName.js" as NodeName

// Manage KiteLink profiles: activate, update, inspect quota, add subscription/file,
// edit metadata, edit global/profile overrides in $EDITOR, and delete.
Column {
  id: root

  required property var service
  required property var bar
  required property color foreground
  required property color urgent
  required property string fontFamily

  signal backRequested()
  signal confirmDeleteProfile(var profile)

  property bool showAddForm: false
  property string addUrl: ""
  property string addName: ""
  property string addFilePath: ""
  property string addError: ""

  property var editingProfile: null
  property string editName: ""
  property string editUrl: ""
  property string editInterval: ""
  property bool editAutoUpdate: true
  property bool editThroughProxy: false
  property string editUA: ""

  readonly property bool inputFocused:
    addUrlField.activeFocus || addNameField.activeFocus || addFileField.activeFocus ||
    editNameField.activeFocus || editUrlField.activeFocus || editIntervalField.activeFocus || editUaField.activeFocus

  readonly property color dim: Qt.darker(foreground, 1.55)
  readonly property color accent: Commons.Color.accent

  function startEdit(p) {
    editingProfile = p
    editName = p.name || ""
    editUrl = p.url || ""
    editInterval = p.updateIntervalHours ? String(p.updateIntervalHours) : "24"
    editAutoUpdate = p.autoUpdate !== false
    editThroughProxy = !!p.updateThroughProxy
    editUA = p.userAgent || ""
  }

  function launchOverrideEditor(target) {
    var cmd = "omarchy-launch-tui " + Util.shellQuote(service.ctlBin + " override edit " + target)
    if (bar && typeof bar.run === "function") bar.run(cmd)
  }

  spacing: Style.space(10)

  // ---------- Header ----------
  Item {
    width: parent.width
    height: Math.max(backBtn.implicitHeight, headerActions.implicitHeight)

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
        onClicked: {
          if (root.editingProfile) root.editingProfile = null
          else root.backRequested()
        }
      }

      Text {
        anchors.verticalCenter: parent.verticalCenter
        textFormat: Text.PlainText
        text: root.editingProfile ? ("Edit · " + root.editingProfile.name) : "Profiles"
        color: root.foreground
        font.family: root.fontFamily
        font.pixelSize: Style.font.subtitle
        font.bold: true
      }
    }

    Row {
      id: headerActions
      visible: !root.editingProfile
      anchors.right: parent.right
      anchors.verticalCenter: parent.verticalCenter
      spacing: Style.space(4)

      Button {
        text: "Override"
        iconText: "󰏫"
        bordered: true
        foreground: root.foreground
        fontFamily: root.fontFamily
        fontSize: Style.font.caption
        iconSize: Style.font.iconSmall
        verticalPadding: Style.space(4)
        horizontalPadding: Style.space(7)
        tooltipText: "Edit global YAML override in terminal editor"
        onClicked: root.launchOverrideEditor("global")
      }

      PanelActionButton {
        iconText: "󰑐"
        bordered: true
        enabled: !service.busy
        foreground: root.foreground
        hoverColor: root.accent
        fontFamily: root.fontFamily
        tooltipText: "Update all subscriptions"
        onClicked: service.updateAllProfiles()
      }

      PanelActionButton {
        iconText: root.showAddForm ? "󰅖" : "󰐕"
        bordered: true
        hasCursor: root.showAddForm
        foreground: root.foreground
        hoverColor: root.accent
        fontFamily: root.fontFamily
        tooltipText: root.showAddForm ? "Close add form" : "Add subscription or YAML file"
        onClicked: {
          root.showAddForm = !root.showAddForm
          root.addError = ""
        }
      }
    }
  }

  // ---------- Inline Add Subscription / File Card ----------
  BorderSurface {
    visible: root.showAddForm && !root.editingProfile
    width: parent.width
    implicitHeight: addCol.implicitHeight + Style.space(16)
    radius: Style.cornerRadius
    color: Style.normalFillFor(root.foreground, root.accent)
    borderSpec: Border.controlSpec("normal", root.foreground, root.accent)

    Column {
      id: addCol
      anchors.left: parent.left
      anchors.right: parent.right
      anchors.verticalCenter: parent.verticalCenter
      anchors.margins: Style.space(8)
      spacing: Style.space(6)

      PanelSectionHeader {
        text: "Add Subscription"
        foreground: root.foreground
        fontFamily: root.fontFamily
      }

      TextField {
        id: addUrlField
        width: parent.width
        verticalPadding: Style.space(4)
        placeholderText: "Subscription URL (https://…)"
        text: root.addUrl
        onTextChanged: root.addUrl = text
      }

      Row {
        width: parent.width
        spacing: Style.space(6)

        TextField {
          id: addNameField
          width: parent.width - addSubBtn.implicitWidth - parent.spacing
          verticalPadding: Style.space(4)
          placeholderText: "Name (optional)"
          text: root.addName
          onTextChanged: root.addName = text
          onAccepted: addSubBtn.clicked()
        }

        Button {
          id: addSubBtn
          text: service.busy ? "…" : "Import"
          bordered: true
          selected: root.addUrl.trim() !== ""
          enabled: !service.busy && root.addUrl.trim() !== ""
          foreground: root.foreground
          fontFamily: root.fontFamily
          fontSize: Style.font.bodySmall
          onClicked: {
            root.addError = ""
            service.addSubscription(root.addUrl.trim(), root.addName.trim(), function(ok, err) {
              if (ok) {
                root.addUrl = ""
                root.addName = ""
                addUrlField.text = ""
                addNameField.text = ""
                root.showAddForm = false
              } else {
                root.addError = err
              }
            })
          }
        }
      }

      Row {
        width: parent.width
        spacing: Style.space(6)

        TextField {
          id: addFileField
          width: parent.width - addFileBtn.implicitWidth - parent.spacing
          verticalPadding: Style.space(4)
          placeholderText: "Or local .yaml path (~/Downloads/profile.yaml)"
          text: root.addFilePath
          onTextChanged: root.addFilePath = text
          onAccepted: addFileBtn.clicked()
        }

        Button {
          id: addFileBtn
          text: "File"
          bordered: true
          enabled: !service.busy && root.addFilePath.trim() !== ""
          foreground: root.foreground
          fontFamily: root.fontFamily
          fontSize: Style.font.bodySmall
          onClicked: {
            root.addError = ""
            service.addProfileFile(root.addFilePath.trim(), function(ok, err) {
              if (ok) {
                root.addFilePath = ""
                addFileField.text = ""
                root.showAddForm = false
              } else {
                root.addError = err
              }
            })
          }
        }
      }

      Text {
        visible: root.addError !== ""
        width: parent.width
        textFormat: Text.PlainText
        text: root.addError
        color: root.urgent
        font.family: root.fontFamily
        font.pixelSize: Style.font.caption
        wrapMode: Text.WordWrap
      }
    }
  }

  // ---------- Inline Profile Editor ----------
  Column {
    visible: root.editingProfile !== null
    width: parent.width
    spacing: Style.space(8)

    TextField {
      id: editNameField
      width: parent.width
      placeholderText: "Profile Name"
      text: root.editName
      onTextChanged: root.editName = text
    }

    TextField {
      id: editUrlField
      visible: !!(root.editingProfile && root.editingProfile.url)
      width: parent.width
      placeholderText: "Subscription URL"
      text: root.editUrl
      onTextChanged: root.editUrl = text
    }

    Row {
      visible: !!(root.editingProfile && root.editingProfile.url)
      width: parent.width
      spacing: Style.space(8)

      Text {
        anchors.verticalCenter: parent.verticalCenter
        textFormat: Text.PlainText
        text: "Refresh interval (h):"
        color: root.dim
        font.family: root.fontFamily
        font.pixelSize: Style.font.bodySmall
      }

      TextField {
        id: editIntervalField
        width: Style.space(80)
        verticalPadding: Style.space(4)
        text: root.editInterval
        onTextChanged: root.editInterval = text
      }
    }

    Toggle {
      visible: !!(root.editingProfile && root.editingProfile.url)
      width: parent.width
      label: "Update automatically"
      checked: root.editAutoUpdate
      foreground: root.foreground
      accent: root.accent
      fontFamily: root.fontFamily
      titleSize: Style.font.bodySmall
      onClicked: root.editAutoUpdate = !root.editAutoUpdate
    }

    Toggle {
      visible: !!(root.editingProfile && root.editingProfile.url)
      width: parent.width
      label: "Fetch through running proxy"
      checked: root.editThroughProxy
      foreground: root.foreground
      accent: root.accent
      fontFamily: root.fontFamily
      titleSize: Style.font.bodySmall
      onClicked: root.editThroughProxy = !root.editThroughProxy
    }

    TextField {
      id: editUaField
      visible: !!(root.editingProfile && root.editingProfile.url)
      width: parent.width
      placeholderText: "Custom User-Agent (optional)"
      text: root.editUA
      onTextChanged: root.editUA = text
    }

    Row {
      anchors.right: parent.right
      spacing: Style.space(8)

      Button {
        text: "Cancel"
        bordered: true
        foreground: root.foreground
        fontFamily: root.fontFamily
        fontSize: Style.font.bodySmall
        onClicked: root.editingProfile = null
      }

      Button {
        text: "Save"
        bordered: true
        selected: true
        foreground: root.foreground
        accent: root.accent
        fontFamily: root.fontFamily
        fontSize: Style.font.bodySmall
        onClicked: {
          if (!root.editingProfile) return
          var hrs = parseInt(root.editInterval, 10)
          var patch = {
            name: root.editName.trim() || root.editingProfile.name,
            autoUpdate: root.editAutoUpdate,
            updateThroughProxy: root.editThroughProxy,
            userAgent: root.editUA.trim()
          }
          if (root.editingProfile.url) {
            patch.url = root.editUrl.trim()
            if (isFinite(hrs) && hrs > 0) patch.updateIntervalHours = hrs
          }
          service.editProfile(root.editingProfile.id, patch, function(ok) {
            if (ok) root.editingProfile = null
          })
        }
      }
    }
  }

  // ---------- Profile List ----------
  Flickable {
    visible: root.editingProfile === null
    width: parent.width
    height: Math.min(Style.space(360), Math.max(Style.space(120), profListCol.implicitHeight + Style.space(4)))
    contentWidth: width
    contentHeight: profListCol.implicitHeight
    clip: true
    boundsBehavior: Flickable.StopAtBounds
    flickableDirection: Flickable.VerticalFlick
    interactive: contentHeight > height

    ScrollBar.vertical: ScrollBar {
      id: profScroll
      policy: ScrollBar.AsNeeded
    }

    Column {
      id: profListCol
      width: parent.width - (parent.interactive ? profScroll.width + Style.space(4) : 0)
      spacing: Style.space(6)

      Repeater {
        model: service.profiles

        CursorSurface {
          id: profRow
          required property var modelData

          property bool isActive: !!(service.activeProfile && service.activeProfile.id === modelData.id)
          property bool isRemote: !!modelData.url
          property bool isUpdating: service.isUpdating(modelData.id)
          property var usage: modelData.usage || null
          property real usedBytes: usage ? (Number(usage.upload || 0) + Number(usage.download || 0)) : 0
          property real totalBytes: usage ? Number(usage.total || 0) : 0
          property real frac: totalBytes > 0 ? Math.min(1.0, usedBytes / totalBytes) : -1

          width: profListCol.width
          height: rowContent.implicitHeight + Style.space(14)
          current: isActive
          bordered: true
          foreground: root.foreground
          accent: root.accent

          MouseArea {
            anchors.fill: parent
            onClicked: if (!profRow.isActive) service.activateProfile(modelData.id)
          }

          Row {
            id: rowContent
            anchors.left: parent.left
            anchors.right: parent.right
            anchors.verticalCenter: parent.verticalCenter
            anchors.leftMargin: Style.space(10)
            anchors.rightMargin: Style.space(8)
            spacing: Style.space(8)

            // Active radio glyph
            Text {
              anchors.verticalCenter: parent.verticalCenter
              textFormat: Text.PlainText
              text: profRow.isActive ? "󰄴" : "󰄰"
              color: profRow.isActive ? root.accent : root.dim
              font.family: root.fontFamily
              font.pixelSize: Style.font.title
            }

            // Name, usage bar, metadata
            Column {
              width: parent.width - Style.space(26) - rowActions.implicitWidth - Style.space(8)
              spacing: Style.space(3)

              Row {
                spacing: Style.space(6)
                Text {
                  textFormat: Text.PlainText
                  text: modelData.name || "Profile"
                  color: root.foreground
                  font.family: root.fontFamily
                  font.pixelSize: Style.font.body
                  font.bold: true
                }
                Text {
                  visible: !profRow.isRemote
                  anchors.verticalCenter: parent.verticalCenter
                  textFormat: Text.PlainText
                  text: "[file]"
                  color: root.dim
                  font.family: root.fontFamily
                  font.pixelSize: Style.font.caption
                }
                Text {
                  visible: profRow.isUpdating
                  anchors.verticalCenter: parent.verticalCenter
                  textFormat: Text.PlainText
                  text: "updating…"
                  color: root.accent
                  font.family: root.fontFamily
                  font.pixelSize: Style.font.caption
                }
              }

              // Quota progress bar
              Rectangle {
                visible: profRow.frac >= 0
                width: Math.min(parent.width, Style.space(200))
                height: Style.space(4)
                radius: height / 2
                color: Util.alpha(root.foreground, 0.12)

                Rectangle {
                  width: Math.max(Style.space(4), parent.width * Math.max(0, profRow.frac))
                  height: parent.height
                  radius: height / 2
                  color: profRow.frac > 0.9 ? root.urgent : root.accent
                }
              }

              Text {
                visible: profRow.frac >= 0
                width: parent.width
                elide: Text.ElideRight
                textFormat: Text.PlainText
                text: NodeName.formatBytes(profRow.usedBytes) + " / " + NodeName.formatBytes(profRow.totalBytes)
                  + (profRow.usage && profRow.usage.expire ? (" · exp " + NodeName.shortDate(profRow.usage.expire)) : "")
                color: root.dim
                font.family: root.fontFamily
                font.pixelSize: Style.font.caption
              }

              Text {
                width: parent.width
                elide: Text.ElideRight
                textFormat: Text.PlainText
                text: {
                  var parts = []
                  if (modelData.updatedAt) parts.push("updated " + NodeName.relativeTime(modelData.updatedAt))
                  if (profRow.isRemote && modelData.updateIntervalHours) parts.push("every " + modelData.updateIntervalHours + "h")
                  return parts.join(" · ")
                }
                color: root.dim
                font.family: root.fontFamily
                font.pixelSize: Style.font.caption
              }

              Text {
                visible: !!(modelData.lastError && modelData.lastError !== "")
                width: parent.width
                elide: Text.ElideRight
                textFormat: Text.PlainText
                text: modelData.lastError || ""
                color: root.urgent
                font.family: root.fontFamily
                font.pixelSize: Style.font.caption
              }
            }

            // Inline actions
            Row {
              id: rowActions
              anchors.verticalCenter: parent.verticalCenter
              spacing: Style.space(2)

              PanelActionButton {
                visible: profRow.isRemote
                enabled: !profRow.isUpdating
                iconText: "󰑐"
                foreground: root.foreground
                hoverColor: root.accent
                fontFamily: root.fontFamily
                tooltipText: "Update now"
                onClicked: service.updateProfile(modelData.id)
              }

              PanelActionButton {
                visible: !!(modelData.homeURL && modelData.homeURL !== "")
                iconText: "󰖟"
                foreground: root.foreground
                hoverColor: root.accent
                fontFamily: root.fontFamily
                tooltipText: "Open provider panel"
                onClicked: if (bar && typeof bar.run === "function") bar.run("xdg-open " + Util.shellQuote(modelData.homeURL))
              }

              PanelActionButton {
                iconText: "󰏫"
                foreground: root.foreground
                hoverColor: root.accent
                fontFamily: root.fontFamily
                tooltipText: "Edit YAML override"
                onClicked: root.launchOverrideEditor(modelData.id)
              }

              PanelActionButton {
                iconText: "󰙏"
                foreground: root.foreground
                hoverColor: root.accent
                fontFamily: root.fontFamily
                tooltipText: "Edit profile"
                onClicked: root.startEdit(modelData)
              }

              PanelActionButton {
                iconText: "󰆴"
                foreground: root.foreground
                hoverColor: root.urgent
                fontFamily: root.fontFamily
                tooltipText: "Delete profile"
                onClicked: root.confirmDeleteProfile(modelData)
              }
            }
          }
        }
      }
    }
  }
}
