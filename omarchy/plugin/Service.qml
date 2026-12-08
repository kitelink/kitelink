import QtQuick
import Quickshell
import Quickshell.Io
import "NodeName.js" as NodeName

// Reactive backend service for the KiteLink Omarchy plugin.
// - Talks directly to mihomo's external controller via XMLHttpRequest for fast
//   proxy listing, latency testing, and live connections/traffic rates.
// - Delegates config builds, profile persistence, overrides, core lifecycle,
//   and polite system proxy management to `~/.local/bin/kitelink-ctl`.
QtObject {
  id: root

  property var settings: ({})
  property bool panelOpen: false
  property string activeView: "nodes"

  // State from kitelink-ctl state
  property string appVersion: "0.1.0"
  property var appSettings: ({
    activeProfileID: "",
    autoUpdateProfiles: true,
    bypass: "127.0.0.1,localhost,*.local,10.0.0.0/8,172.16.0.0/12,192.168.0.0/16,<local>",
    systemProxy: false,
    terminalProxyMode: "off",
    terminalExportAllProxy: false,
    terminalBypass: "",
    subscriptionUserAgent: "",
    core: {
      mixedPort: 7890,
      controllerPort: 9090,
      allowLAN: false,
      mode: "rule",
      logLevel: "info",
      ipv6: false,
      unifiedDelay: true,
      tcpConcurrent: true,
      latencyURL: "https://www.gstatic.com/generate_204",
      latencyTimeoutMs: 5000
    }
  })
  property var profiles: []
  property string coreState: "stopped" // stopped | starting | running | failed
  property string coreVersion: ""
  property string coreError: ""
  property string controllerHost: "127.0.0.1"
  property int controllerPort: 9090
  property string controllerSecret: ""
  property int mixedPort: 7890
  property bool systemProxy: false
  property bool terminalProxyActual: false
  property string shellExport: ""
  property string shellHookFile: ""
  property string dataDir: ""
  property string logFile: ""
  property bool hasGlobalOverride: false

  // Live proxy data from mihomo
  property var proxies: ({})
  property var groups: []
  property string selectedGroup: ""
  property var testingMap: ({})
  property var updatingMap: ({})
  property var _autoTested: ({})
  property bool busy: false

  // Traffic & Console state
  property real downRate: 0
  property real upRate: 0
  property real _lastDownTotal: -1
  property real _lastUpTotal: -1
  property real _lastConnSampleMs: 0
  property var connections: []
  property real downloadTotal: 0
  property real uploadTotal: 0
  property var logLines: []

  // Notice toast
  property string noticeText: ""
  property bool noticeError: false

  readonly property string home: Quickshell.env("HOME")
  readonly property string ctlBin: home + "/.local/bin/kitelink-ctl"
  readonly property bool coreRunning: coreState === "running"
  readonly property string mode: (appSettings && appSettings.core && appSettings.core.mode) ? String(appSettings.core.mode) : "rule"
  readonly property string terminalProxyMode: (appSettings && appSettings.terminalProxyMode) ? String(appSettings.terminalProxyMode) : "off"
  readonly property string terminalProxyLabel: {
    if (terminalProxyMode === "on") return "On"
    if (terminalProxyMode === "follow") return "Follow"
    return "Off"
  }

  readonly property var activeProfile: {
    var aid = appSettings ? appSettings.activeProfileID : ""
    for (var i = 0; i < profiles.length; i++) {
      if (profiles[i].id === aid) return profiles[i]
    }
    return profiles.length > 0 ? profiles[0] : null
  }

  readonly property var primaryGroup: groups.length > 0 ? groups[0] : null

  readonly property var currentGroup: {
    for (var i = 0; i < groups.length; i++) {
      if (groups[i].name === selectedGroup) return groups[i]
    }
    return primaryGroup
  }

  readonly property string statusLine: {
    if (coreState === "running") {
      if (primaryGroup && primaryGroup.now) {
        return NodeName.parse(primaryGroup.now).display
      }
      return "mihomo " + coreVersion
    }
    if (coreState === "starting") return "Starting…"
    if (coreState === "failed") return "Core failed"
    return "Stopped"
  }

  readonly property string tooltipText: {
    var lines = []
    var profName = activeProfile ? activeProfile.name : "No profile"
    if (coreRunning) {
      lines.push("KiteLink · " + profName)
      lines.push(statusLine + " · " + mode.charAt(0).toUpperCase() + mode.slice(1))
      lines.push("System Proxy: " + (systemProxy ? "On" : "Off") + " (:" + mixedPort + ")")
      lines.push("Terminal: " + (terminalProxyActual ? "On" : "Off") + " (" + terminalProxyMode + ")")
      if (downRate > 0 || upRate > 0) {
        lines.push("↓ " + NodeName.formatRate(downRate) + "  ↑ " + NodeName.formatRate(upRate))
      }
    } else {
      lines.push("KiteLink · " + statusLine)
      if (coreError) lines.push(coreError)
    }
    return lines.join("\n")
  }

  function showNotice(text, isError) {
    noticeText = String(text || "")
    noticeError = !!isError
    noticeTimer.interval = isError ? 6000 : 3000
    noticeTimer.restart()
  }

  function clearNotice() {
    noticeText = ""
    noticeError = false
    noticeTimer.stop()
  }

  function setFlag(mapName, key, val) {
    var cur = root[mapName] || {}
    var next = {}
    for (var k in cur) next[k] = cur[k]
    if (val) next[key] = true
    else delete next[key]
    root[mapName] = next
  }

  function isTesting(name) { return !!(testingMap && testingMap[name]) }
  function isUpdating(id) { return !!(updatingMap && updatingMap[id]) }

  // Resolve latency of a node or group (follows active hops up to 8 levels)
  function delayOf(proxyObj) {
    if (!proxyObj) return null
    var cur = proxyObj
    var hops = 0
    while (cur && Array.isArray(cur.all) && cur.now && proxies[cur.now] && hops < 8) {
      cur = proxies[cur.now]
      hops++
    }
    if (!cur || Array.isArray(cur.all)) return null
    if (!cur.history || cur.history.length === 0) return null
    var last = cur.history[cur.history.length - 1]
    return (last && typeof last.delay === "number") ? last.delay : null
  }

  // Ordered proxy groups matching ClashAPI.orderedGroups in KiteKit
  function computeOrderedGroups(all) {
    var out = []
    if (!all) return out
    var g = all["GLOBAL"]
    if (g && Array.isArray(g.all)) {
      for (var i = 0; i < g.all.length; i++) {
        var name = g.all[i]
        var p = all[name]
        if (p && Array.isArray(p.all) && p.hidden !== true) out.push(p)
      }
      return out
    }
    var keys = Object.keys(all).sort()
    for (var j = 0; j < keys.length; j++) {
      var item = all[keys[j]]
      if (item && Array.isArray(item.all) && item.name !== "GLOBAL" && item.hidden !== true) {
        out.push(item)
      }
    }
    return out
  }

  function maybeAutoTestCurrentGroup() {
    if (!coreRunning || !panelOpen) return
    var g = currentGroup
    if (!g || !Array.isArray(g.all) || _autoTested[g.name] || isTesting(g.name)) return
    var hasTestable = false
    var anyHasDelay = false
    for (var i = 0; i < g.all.length; i++) {
      var p = proxies[g.all[i]]
      if (!p || NodeName.isBuiltin(p.type)) continue
      hasTestable = true
      if (delayOf(p) !== null) {
        anyHasDelay = true
        break
      }
    }
    if (hasTestable && !anyHasDelay) {
      var next = {}
      for (var k in _autoTested) next[k] = _autoTested[k]
      next[g.name] = true
      _autoTested = next
      testGroup(g.name)
    }
  }

  // ----------------------------------------------------------- REST API (mihomo)

  function apiRequest(method, path, bodyObj, callback, timeoutMs) {
    var xhr = new XMLHttpRequest()
    var url = "http://" + controllerHost + ":" + controllerPort + path
    xhr.open(method, url)
    xhr.timeout = timeoutMs || 8000
    if (controllerSecret !== "") {
      xhr.setRequestHeader("Authorization", "Bearer " + controllerSecret)
    }
    if (bodyObj !== null && bodyObj !== undefined) {
      xhr.setRequestHeader("Content-Type", "application/json")
    }
    xhr.onreadystatechange = function() {
      if (xhr.readyState !== XMLHttpRequest.DONE) return
      var ok = xhr.status >= 200 && xhr.status < 300
      var parsed = null
      if (xhr.responseText) {
        try { parsed = JSON.parse(xhr.responseText) } catch (e) { parsed = xhr.responseText }
      }
      if (callback) callback(ok, xhr.status, parsed)
    }
    xhr.ontimeout = function() {
      if (callback) callback(false, 0, { message: "Request timed out" })
    }
    xhr.send(bodyObj !== null && bodyObj !== undefined ? JSON.stringify(bodyObj) : null)
  }

  function fetchProxies() {
    if (!coreRunning) return
    apiRequest("GET", "/proxies", null, function(ok, status, data) {
      if (!ok || !data || !data.proxies) return
      proxies = data.proxies
      groups = computeOrderedGroups(data.proxies)
      var found = false
      for (var i = 0; i < groups.length; i++) {
        if (groups[i].name === selectedGroup) { found = true; break }
      }
      if (!found) {
        selectedGroup = groups.length > 0 ? groups[0].name : ""
      }
      maybeAutoTestCurrentGroup()
    }, 5000)
  }

  function fetchConnections() {
    if (!coreRunning) {
      downRate = 0
      upRate = 0
      connections = []
      return
    }
    apiRequest("GET", "/connections", null, function(ok, status, data) {
      if (!ok || !data) return
      var now = Date.now()
      var dl = Number(data.downloadTotal || 0)
      var ul = Number(data.uploadTotal || 0)
      if (_lastConnSampleMs > 0 && now > _lastConnSampleMs && dl >= _lastDownTotal && ul >= _lastUpTotal) {
        var dtSec = (now - _lastConnSampleMs) / 1000.0
        downRate = (dl - _lastDownTotal) / dtSec
        upRate = (ul - _lastUpTotal) / dtSec
      }
      _lastDownTotal = dl
      _lastUpTotal = ul
      _lastConnSampleMs = now
      downloadTotal = dl
      uploadTotal = ul
      if (panelOpen && activeView === "console") {
        connections = Array.isArray(data.connections) ? data.connections : []
      }
    }, 4000)
  }

  function testGroup(groupName) {
    if (!coreRunning || !groupName || isTesting(groupName)) return
    setFlag("testingMap", groupName, true)
    var testUrl = (appSettings && appSettings.core && appSettings.core.latencyURL) || "https://www.gstatic.com/generate_204"
    var timeoutMs = (appSettings && appSettings.core && appSettings.core.latencyTimeoutMs) || 5000
    var path = "/group/" + encodeURIComponent(groupName) + "/delay?url=" + encodeURIComponent(testUrl) + "&timeout=" + timeoutMs
    apiRequest("GET", path, null, function(ok) {
      setFlag("testingMap", groupName, false)
      fetchProxies()
    }, timeoutMs * 3 + 5000)
  }

  function testNode(nodeName) {
    if (!coreRunning || !nodeName || isTesting(nodeName)) return
    setFlag("testingMap", nodeName, true)
    var testUrl = (appSettings && appSettings.core && appSettings.core.latencyURL) || "https://www.gstatic.com/generate_204"
    var timeoutMs = (appSettings && appSettings.core && appSettings.core.latencyTimeoutMs) || 5000
    var path = "/proxies/" + encodeURIComponent(nodeName) + "/delay?url=" + encodeURIComponent(testUrl) + "&timeout=" + timeoutMs
    apiRequest("GET", path, null, function(ok) {
      setFlag("testingMap", nodeName, false)
      fetchProxies()
    }, timeoutMs + 5000)
  }

  function closeAllConnections() {
    if (!coreRunning) return
    apiRequest("DELETE", "/connections", null, function() {
      fetchConnections()
      showNotice("Closed all connections.", false)
    })
  }

  function closeConnection(id) {
    if (!coreRunning || !id) return
    apiRequest("DELETE", "/connections/" + encodeURIComponent(id), null, function() {
      fetchConnections()
    })
  }

  // ----------------------------------------------------------- kitelink-ctl runner

  function runCtl(args, callback) {
    var proc = ctlProcComponent.createObject(root, {
      cmdArgs: [ctlBin].concat(args),
      onFinished: callback || null
    })
    proc.running = true
  }

  function refreshState(andProxies) {
    runCtl(["state"], function(ok, data, err) {
      if (!ok || !data) {
        if (err) coreError = err
        return
      }
      appVersion = data.appVersion || "0.1.0"
      appSettings = data.settings || appSettings
      profiles = Array.isArray(data.profiles) ? data.profiles : []
      var c = data.core || {}
      coreState = c.state || "stopped"
      coreVersion = c.version || ""
      coreError = c.error || ""
      controllerHost = c.controllerHost || "127.0.0.1"
      controllerPort = c.controllerPort || 9090
      controllerSecret = c.secret || ""
      mixedPort = c.mixedPort || 7890
      systemProxy = !!(data.settings && data.settings.systemProxy)
      terminalProxyActual = !!data.terminalProxyActual
      shellExport = data.shellExport || ""
      shellHookFile = data.shellHookFile || ""
      dataDir = data.dataDir || ""
      logFile = data.logFile || ""
      hasGlobalOverride = !!data.hasGlobalOverride

      if (coreState === "running") {
        if (andProxies !== false) fetchProxies()
        fetchConnections()
      } else {
        proxies = ({})
        groups = []
        downRate = 0
        upRate = 0
        _lastConnSampleMs = 0
      }
    })
  }

  function setMode(newMode) {
    if (!newMode || newMode === mode) return
    // Optimistic update
    var next = JSON.parse(JSON.stringify(appSettings))
    next.core.mode = newMode
    appSettings = next
    runCtl(["mode", newMode], function(ok, data, err) {
      if (!ok) showNotice(err || "Failed to change mode", true)
      refreshState(false)
    })
  }

  function setSystemProxy(on) {
    var want = !!on
    systemProxy = want
    busy = true
    runCtl(["proxy", want ? "on" : "off"], function(ok, data, err) {
      busy = false
      if (!ok) {
        showNotice(err || "Failed to toggle System Proxy", true)
      }
      refreshState(true)
    })
  }

  function toggleSystemProxy() {
    setSystemProxy(!systemProxy)
  }

  function setTerminalProxyMode(newMode) {
    if (!newMode || newMode === terminalProxyMode) return
    var next = JSON.parse(JSON.stringify(appSettings))
    next.terminalProxyMode = newMode
    appSettings = next
    runCtl(["terminal-proxy", newMode], function(ok, data, err) {
      if (!ok) {
        showNotice(err || "Failed to change terminal proxy mode", true)
      } else {
        var label = newMode === "on" ? "Always On" : (newMode === "follow" ? "Follow System" : "Off")
        showNotice("New terminals default proxy: " + label, false)
      }
      refreshState(false)
    })
  }

  function cycleTerminalProxyMode() {
    var order = ["off", "follow", "on"]
    var idx = order.indexOf(terminalProxyMode)
    var next = order[(idx + 1) % order.length]
    setTerminalProxyMode(next)
  }

  function selectNode(groupName, nodeName) {
    if (!coreRunning || !groupName || !nodeName) return
    // Optimistic highlight
    if (proxies[groupName]) {
      var nextProxies = Object.assign({}, proxies)
      nextProxies[groupName] = Object.assign({}, proxies[groupName], { now: nodeName })
      proxies = nextProxies
      groups = computeOrderedGroups(nextProxies)
    }
    runCtl(["select", groupName, nodeName], function(ok, data, err) {
      if (!ok) showNotice(err || "Failed to select node", true)
      fetchProxies()
    })
  }

  function unfixGroup(groupName) {
    if (!coreRunning || !groupName) return
    runCtl(["unfix", groupName], function(ok, data, err) {
      if (!ok) showNotice(err || "Failed to reset group", true)
      fetchProxies()
    })
  }

  function startCore() {
    coreState = "starting"
    busy = true
    runCtl(["core", "start"], function(ok, data, err) {
      busy = false
      if (!ok) {
        coreState = "failed"
        coreError = err || "Failed to start core"
        showNotice(coreError, true)
      }
      _autoTested = ({})
      refreshState(true)
    })
  }

  function stopCore() {
    busy = true
    runCtl(["core", "stop", "--user"], function(ok, data, err) {
      busy = false
      if (!ok) showNotice(err || "Failed to stop core", true)
      refreshState(false)
    })
  }

  function restartCore() {
    coreState = "starting"
    busy = true
    runCtl(["core", "restart"], function(ok, data, err) {
      busy = false
      if (!ok) showNotice(err || "Failed to restart core", true)
      _autoTested = ({})
      refreshState(true)
    })
  }

  function activateProfile(id) {
    if (!id) return
    busy = true
    selectedGroup = ""
    _autoTested = ({})
    runCtl(["profile", "activate", id], function(ok, data, err) {
      busy = false
      if (!ok) showNotice(err || "Failed to switch profile", true)
      else showNotice("Switched profile.", false)
      refreshState(true)
    })
  }

  function addSubscription(url, name, callback) {
    var args = ["profile", "add-url", url]
    if (name && name.trim() !== "") args.push("--name", name.trim())
    busy = true
    runCtl(args, function(ok, data, err) {
      busy = false
      if (!ok) {
        showNotice(err || "Import failed", true)
        if (callback) callback(false, err || "Import failed")
      } else {
        showNotice("Imported " + ((data && data.profile && data.profile.name) || "subscription") + ".", false)
        _autoTested = ({})
        refreshState(true)
        if (callback) callback(true, "")
      }
    })
  }

  function addProfileFile(path, callback) {
    busy = true
    runCtl(["profile", "add-file", path], function(ok, data, err) {
      busy = false
      if (!ok) {
        showNotice(err || "Failed to import file", true)
        if (callback) callback(false, err || "Failed to import file")
      } else {
        showNotice("Imported " + ((data && data.profile && data.profile.name) || "profile") + ".", false)
        refreshState(true)
        if (callback) callback(true, "")
      }
    })
  }

  function updateProfile(id) {
    if (!id || isUpdating(id)) return
    setFlag("updatingMap", id, true)
    runCtl(["profile", "update", id], function(ok, data, err) {
      setFlag("updatingMap", id, false)
      if (!ok) showNotice(err || "Update failed", true)
      else showNotice("Profile updated.", false)
      refreshState(true)
    })
  }

  function updateAllProfiles() {
    busy = true
    runCtl(["profile", "update-all"], function(ok, data, err) {
      busy = false
      if (!ok) showNotice(err || "Update failed", true)
      else showNotice("Updated remote profiles.", false)
      refreshState(true)
    })
  }

  function editProfile(id, patch, callback) {
    runCtl(["profile", "edit", id, "--json", JSON.stringify(patch)], function(ok, data, err) {
      if (!ok) showNotice(err || "Failed to save profile", true)
      else showNotice("Profile saved.", false)
      refreshState(false)
      if (callback) callback(ok, err || "")
    })
  }

  function deleteProfile(id) {
    runCtl(["profile", "delete", id], function(ok, data, err) {
      if (!ok) showNotice(err || "Failed to delete profile", true)
      else showNotice("Profile deleted.", false)
      refreshState(true)
    })
  }

  function updateSettings(patch, callback) {
    busy = true
    runCtl(["settings", "--json", JSON.stringify(patch)], function(ok, data, err) {
      busy = false
      if (!ok) showNotice(err || "Failed to apply settings", true)
      else showNotice("Settings applied.", false)
      refreshState(true)
      if (callback) callback(ok, err || "")
    })
  }

  function updateGeo() {
    busy = true
    runCtl(["update-geo"], function(ok, data, err) {
      busy = false
      if (!ok) showNotice(err || "Geo update failed", true)
      else showNotice("Geo databases updated.", false)
    })
  }

  function fetchLogs() {
    runCtl(["logs", "--lines", "180"], function(ok, data) {
      if (ok && data && Array.isArray(data.lines)) {
        logLines = data.lines
      }
    })
  }

  function copyShellExport() {
    runCtl(["copy-export"], function(ok) {
      if (ok) showNotice("Copied shell proxy command to clipboard.", false)
    })
  }

  function copyText(text, label) {
    if (!text) return
    var proc = copyProcComponent.createObject(root, { textToCopy: String(text) })
    proc.running = true
    showNotice("Copied " + (label || "text") + ".", false)
  }

  // ----------------------------------------------------------- Timers & Processes

  property Timer noticeTimer: Timer {
    repeat: false
    onTriggered: root.clearNotice()
  }

  property Timer pollTimer: Timer {
    interval: root.panelOpen
      ? (root.activeView === "console" ? 1500 : 2500)
      : Math.max(3000, Number((root.settings && root.settings.pollIntervalMs) || 4000))
    running: true
    repeat: true
    onTriggered: {
      if (!root.coreRunning) {
        root.refreshState(true)
        return
      }
      root.fetchConnections()
      if (root.panelOpen) {
        if (root.activeView === "nodes") root.fetchProxies()
        else if (root.activeView === "console") root.fetchLogs()
      }
    }
  }

  property Component ctlProcComponent: Component {
    Process {
      id: proc
      property var cmdArgs: []
      property var onFinished: null
      property string outBuf: ""
      property string errBuf: ""
      property bool exitedFlag: false
      property bool outDone: false
      property bool errDone: false
      property bool delivered: false
      property int exitCodeVal: 0

      function maybeDeliver() {
        if (delivered || !exitedFlag || !outDone || !errDone) return
        delivered = true
        var parsed = null
        var errMsg = ""
        if (outBuf.trim() !== "") {
          try { parsed = JSON.parse(outBuf.trim()) } catch (e) {}
        }
        if (exitCodeVal !== 0) {
          if (errBuf.trim() !== "") {
            try {
              var ep = JSON.parse(errBuf.trim())
              errMsg = ep.error || errBuf.trim()
            } catch (e) {
              errMsg = errBuf.trim()
            }
          } else if (parsed && parsed.error) {
            errMsg = parsed.error
          } else {
            errMsg = "Command failed (" + exitCodeVal + ")"
          }
        }
        if (typeof onFinished === "function") {
          onFinished(exitCodeVal === 0, parsed, errMsg)
        }
        proc.destroy()
      }

      command: cmdArgs
      stdout: StdioCollector {
        waitForEnd: true
        onStreamFinished: { proc.outBuf = text; proc.outDone = true; proc.maybeDeliver() }
      }
      stderr: StdioCollector {
        waitForEnd: true
        onStreamFinished: { proc.errBuf = text; proc.errDone = true; proc.maybeDeliver() }
      }
      onExited: function(code) {
        proc.exitCodeVal = code
        proc.exitedFlag = true
        proc.maybeDeliver()
      }
    }
  }

  property Component copyProcComponent: Component {
    Process {
      id: cp
      property string textToCopy: ""
      command: ["wl-copy", textToCopy]
      onExited: cp.destroy()
    }
  }

  onSelectedGroupChanged: maybeAutoTestCurrentGroup()
  onPanelOpenChanged: {
    if (panelOpen) {
      refreshState(true)
      if (activeView === "console") fetchLogs()
    }
  }
  onActiveViewChanged: {
    if (panelOpen && activeView === "console") {
      fetchLogs()
      fetchConnections()
    } else if (panelOpen && activeView === "nodes") {
      fetchProxies()
    }
  }

  Component.onCompleted: refreshState(true)
}
