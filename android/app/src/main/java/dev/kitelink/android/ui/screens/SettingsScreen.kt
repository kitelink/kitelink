package dev.kitelink.android.ui.screens

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Web
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.kitelink.android.core.KiteController
import dev.kitelink.android.model.Models
import dev.kitelink.android.ui.components.ExpressiveSettingsGroup
import dev.kitelink.android.ui.components.KiteSwitch
import dev.kitelink.android.ui.components.OverrideEditorSheet
import dev.kitelink.android.ui.components.SectionTitle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    ctrl: KiteController,
    tick: Int,
    onBack: (() -> Unit)? = null,
) {
    @Suppress("UNUSED_EXPRESSION")
    tick

    val config = LocalConfiguration.current
    val screenWidthDp = config.screenWidthDp
    val isCompactHeight = config.screenHeightDp < 560
    val isWideTwoCol = screenWidthDp >= 960 || (screenWidthDp >= 640 && isCompactHeight)
    val isMediumOrWider = screenWidthDp >= 600 || isCompactHeight
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val s = ctrl.settings

    var showBypassSheet by remember { mutableStateOf(false) }
    var showPortsSheet by remember { mutableStateOf(false) }
    var showProbeSheet by remember { mutableStateOf(false) }
    var showGlobalOverride by remember { mutableStateOf(false) }

    val transparentList = ListItemDefaults.colors(containerColor = Color.Transparent)

    val vpnRoutingSection: @Composable () -> Unit = {
        SectionTitle("VPN & Routing")
        ExpressiveSettingsGroup(
            items = listOf(
                {
                    val count = s.bypassApps.size
                    ListItem(
                        colors = transparentList,
                        modifier = Modifier.clickable { showBypassSheet = true },
                        leadingContent = { Icon(Icons.Rounded.Apps, contentDescription = null) },
                        headlineContent = { Text("Bypass Apps (Split Tunnel)") },
                        supportingContent = {
                            Text(
                                if (count == 0) "All apps routed through VPN"
                                else "$count app(s) excluded from VPN",
                            )
                        },
                        trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
                    )
                },
                {
                    ListItem(
                        colors = transparentList,
                        modifier = Modifier.clickable { showGlobalOverride = true },
                        leadingContent = { Icon(Icons.Rounded.Code, contentDescription = null) },
                        headlineContent = { Text("Global YAML Override") },
                        supportingContent = { Text("Tailscale rules, DNS & fake-ip-filter") },
                        trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
                    )
                },
                {
                    ListItem(
                        colors = transparentList,
                        modifier = Modifier.clickable {
                            if (ctrl.isCoreRunning()) ctrl.restartVpn() else ctrl.startVpn()
                        },
                        leadingContent = { Icon(Icons.Rounded.RestartAlt, contentDescription = null) },
                        headlineContent = { Text(if (ctrl.isCoreRunning()) "Restart Core" else "Start Core") },
                        supportingContent = { Text("Rebuild config and restart mihomo") },
                    )
                },
                {
                    ListItem(
                        colors = transparentList,
                        modifier = Modifier.clickable { ctrl.updateGeoDatabases() },
                        leadingContent = { Icon(Icons.Rounded.Public, contentDescription = null) },
                        headlineContent = { Text("Update Geo Databases") },
                        supportingContent = { Text("Refresh GeoIP & GeoSite rule files") },
                    )
                },
            ),
        )
    }

    val engineSection: @Composable () -> Unit = {
        SectionTitle("Engine")
        ExpressiveSettingsGroup(
            items = listOf(
                {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Text("Log Level", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(10.dp))
                        val levels = listOf(
                            "silent" to "Silent",
                            "error" to "Err",
                            "warning" to "Warn",
                            "info" to "Info",
                            "debug" to "Dbg",
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            levels.forEachIndexed { i, (v, label) ->
                                SegmentedButton(
                                    selected = s.core.logLevel == v,
                                    onClick = {
                                        val next = s.copy()
                                        next.core.logLevel = v
                                        ctrl.applySettings(next, true)
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(i, levels.size),
                                    icon = {},
                                    label = { Text(label, maxLines = 1) },
                                )
                            }
                        }
                    }
                },
                {
                    ListItem(
                        colors = transparentList,
                        modifier = Modifier.clickable {
                            val next = s.copy()
                            next.core.ipv6 = !s.core.ipv6
                            ctrl.applySettings(next, true)
                        },
                        headlineContent = { Text("IPv6 Routing") },
                        supportingContent = { Text("Enable IPv6 inside the VPN TUN") },
                        trailingContent = {
                            KiteSwitch(
                                checked = s.core.ipv6,
                                onCheckedChange = {
                                    val next = s.copy()
                                    next.core.ipv6 = it
                                    ctrl.applySettings(next, true)
                                },
                            )
                        },
                    )
                },
                {
                    ListItem(
                        colors = transparentList,
                        modifier = Modifier.clickable {
                            val next = s.copy()
                            next.core.unifiedDelay = !s.core.unifiedDelay
                            ctrl.applySettings(next, true)
                        },
                        headlineContent = { Text("Unified Delay") },
                        supportingContent = { Text("Exclude handshake so nodes compare fairly") },
                        trailingContent = {
                            KiteSwitch(
                                checked = s.core.unifiedDelay,
                                onCheckedChange = {
                                    val next = s.copy()
                                    next.core.unifiedDelay = it
                                    ctrl.applySettings(next, true)
                                },
                            )
                        },
                    )
                },
                {
                    ListItem(
                        colors = transparentList,
                        modifier = Modifier.clickable {
                            val next = s.copy()
                            next.core.tcpConcurrent = !s.core.tcpConcurrent
                            ctrl.applySettings(next, true)
                        },
                        headlineContent = { Text("TCP Concurrent") },
                        supportingContent = { Text("Race resolved IPs in parallel") },
                        trailingContent = {
                            KiteSwitch(
                                checked = s.core.tcpConcurrent,
                                onCheckedChange = {
                                    val next = s.copy()
                                    next.core.tcpConcurrent = it
                                    ctrl.applySettings(next, true)
                                },
                            )
                        },
                    )
                },
                {
                    ListItem(
                        colors = transparentList,
                        modifier = Modifier.clickable {
                            val next = s.copy()
                            next.core.allowLAN = !s.core.allowLAN
                            ctrl.applySettings(next, true)
                        },
                        headlineContent = { Text("Allow LAN") },
                        supportingContent = { Text("Expose local mixed port on Wi-Fi") },
                        trailingContent = {
                            KiteSwitch(
                                checked = s.core.allowLAN,
                                onCheckedChange = {
                                    val next = s.copy()
                                    next.core.allowLAN = it
                                    ctrl.applySettings(next, true)
                                },
                            )
                        },
                    )
                },
                {
                    ListItem(
                        colors = transparentList,
                        modifier = Modifier.clickable {
                            val next = s.copy()
                            next.autoUpdateProfiles = !s.autoUpdateProfiles
                            ctrl.applySettings(next, false)
                        },
                        headlineContent = { Text("Auto-update Subscriptions") },
                        trailingContent = {
                            KiteSwitch(
                                checked = s.autoUpdateProfiles,
                                onCheckedChange = {
                                    val next = s.copy()
                                    next.autoUpdateProfiles = it
                                    ctrl.applySettings(next, false)
                                },
                            )
                        },
                    )
                },
            ),
        )
    }

    val networkAboutSection: @Composable () -> Unit = {
        SectionTitle("Network & Subscriptions")
        ExpressiveSettingsGroup(
            items = listOf(
                {
                    ListItem(
                        colors = transparentList,
                        modifier = Modifier.clickable { showPortsSheet = true },
                        leadingContent = { Icon(Icons.Rounded.Router, contentDescription = null) },
                        headlineContent = { Text("Listener Ports") },
                        supportingContent = {
                            Text("Mixed :${s.core.mixedPort}  ·  Controller :${s.core.controllerPort}")
                        },
                        trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
                    )
                },
                {
                    ListItem(
                        colors = transparentList,
                        modifier = Modifier.clickable { showProbeSheet = true },
                        leadingContent = { Icon(Icons.Rounded.Speed, contentDescription = null) },
                        headlineContent = { Text("Latency Probe & User-Agent") },
                        supportingContent = {
                            Text("${s.core.latencyTimeoutMs} ms · ${s.core.latencyURL}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
                    )
                },
            ),
        )

        SectionTitle("About")
        ExpressiveSettingsGroup(
            items = listOf(
                {
                    ListItem(
                        colors = transparentList,
                        leadingContent = { Icon(Icons.Rounded.Info, contentDescription = null) },
                        headlineContent = { Text("KiteLink for Android") },
                        supportingContent = {
                            val ver = if (ctrl.coreVersion.isNotEmpty()) "mihomo ${ctrl.coreVersion}" else "mihomo v1.19.34"
                            Text("v0.2.0  ·  $ver")
                        },
                    )
                },
            ),
        )
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            if (isMediumOrWider) {
                TopAppBar(
                    title = { Text("Proxy Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold) },
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                            }
                        }
                    },
                )
            } else {
                LargeTopAppBar(
                    title = { Text("Proxy Settings") },
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                            }
                        }
                    },
                    scrollBehavior = scrollBehavior,
                )
            }
        },
    ) { innerPadding ->
        if (isWideTwoCol) {
            Box(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 1120.dp)
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        vpnRoutingSection()
                        networkAboutSection()
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        engineSection()
                    }
                }
            }
        } else {
            Box(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
                ) {
                    item { vpnRoutingSection() }
                    item { engineSection() }
                    item { networkAboutSection() }
                }
            }
        }
    }

    if (showBypassSheet) {
        BypassAppsSheet(
            initialBypass = s.bypassApps.toSet(),
            onDismiss = { showBypassSheet = false },
            onApply = { selected ->
                val next = s.copy()
                next.bypassApps = selected.toMutableList()
                ctrl.applySettings(next, true)
                showBypassSheet = false
            },
        )
    }

    if (showPortsSheet) {
        PortsEditorSheet(
            mixedPort = s.core.mixedPort,
            controllerPort = s.core.controllerPort,
            onDismiss = { showPortsSheet = false },
            onSave = { mp, cp ->
                if (mp !in 1..65535 || cp !in 1..65535 || mp == cp) {
                    ctrl.notifyNotice("Ports must be distinct numbers (1–65535).", true)
                    return@PortsEditorSheet
                }
                val next = s.copy()
                next.core.mixedPort = mp
                next.core.controllerPort = cp
                ctrl.applySettings(next, true)
                showPortsSheet = false
            },
        )
    }

    if (showProbeSheet) {
        ProbeEditorSheet(
            url = s.core.latencyURL,
            timeoutMs = s.core.latencyTimeoutMs,
            userAgent = s.subscriptionUserAgent,
            onDismiss = { showProbeSheet = false },
            onSave = { url, timeout, ua ->
                val next = s.copy()
                next.core.latencyURL = url.ifBlank { Models.DEFAULT_LATENCY_URL }
                next.core.latencyTimeoutMs = timeout.coerceAtLeast(500)
                next.subscriptionUserAgent = ua.trim()
                ctrl.applySettings(next, false)
                showProbeSheet = false
            },
        )
    }

    if (showGlobalOverride) {
        OverrideEditorSheet(
            title = "Global Override",
            initialYaml = ctrl.readOverride("global"),
            onDismiss = { showGlobalOverride = false },
            onSave = { yaml ->
                ctrl.saveOverride("global", yaml) { ok, _ ->
                    if (ok) showGlobalOverride = false
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BypassAppsSheet(
    initialBypass: Set<String>,
    onDismiss: () -> Unit,
    onApply: (Set<String>) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(initialBypass) }

    val apps = remember {
        val pm = context.packageManager
        val selfPkg = context.packageName
        pm.getInstalledApplications(0)
            .filter {
                it.packageName != selfPkg &&
                    ((it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 ||
                        (it.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0)
            }
            .map { it.packageName to pm.getApplicationLabel(it).toString() }
            .sortedBy { it.second.lowercase() }
    }

    val filtered = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps
        else apps.filter { it.second.lowercase().contains(q) || it.first.lowercase().contains(q) }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Bypass Apps", style = MaterialTheme.typography.titleLarge)
                Row {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Button(onClick = { onApply(selected) }) { Text("Apply") }
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search apps…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp),
            ) {
                items(filtered, key = { it.first }) { (pkg, label) ->
                    val checked = selected.contains(pkg)
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable {
                            selected = if (checked) selected - pkg else selected + pkg
                        },
                        headlineContent = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text(pkg, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        trailingContent = {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    selected = if (it) selected + pkg else selected - pkg
                                },
                            )
                        },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PortsEditorSheet(
    mixedPort: Int,
    controllerPort: Int,
    onDismiss: () -> Unit,
    onSave: (Int, Int) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var mp by remember { mutableStateOf(mixedPort.toString()) }
    var cp by remember { mutableStateOf(controllerPort.toString()) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Listener Ports", style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = mp,
                    onValueChange = { mp = it },
                    label = { Text("Mixed port") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = cp,
                    onValueChange = { cp = it },
                    label = { Text("Controller port") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium,
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.width(8.dp))
                Button(onClick = {
                    onSave(mp.trim().toIntOrNull() ?: -1, cp.trim().toIntOrNull() ?: -1)
                }) { Text("Apply") }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProbeEditorSheet(
    url: String,
    timeoutMs: Int,
    userAgent: String,
    onDismiss: () -> Unit,
    onSave: (String, Int, String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var u by remember { mutableStateOf(url) }
    var t by remember { mutableStateOf(timeoutMs.toString()) }
    var ua by remember { mutableStateOf(userAgent) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Latency Probe & Subscriptions", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = u,
                onValueChange = { u = it },
                label = { Text("Latency test URL") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
            )
            OutlinedTextField(
                value = t,
                onValueChange = { t = it },
                label = { Text("Timeout (ms)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
            )
            OutlinedTextField(
                value = ua,
                onValueChange = { ua = it },
                label = { Text("Subscription User-Agent (optional)") },
                placeholder = { Text(Models.DEFAULT_USER_AGENT) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.width(8.dp))
                Button(onClick = {
                    onSave(u.trim(), t.trim().toIntOrNull() ?: 5000, ua.trim())
                }) { Text("Save") }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
