package dev.kitelink.android.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PhoneIphone
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TabletAndroid
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.kitelink.android.core.KiteController
import dev.kitelink.android.model.Models
import dev.kitelink.android.ui.components.ExpressiveSettingsGroup
import dev.kitelink.android.ui.components.KiteSwitch
import dev.kitelink.android.ui.components.SectionTitle
import dev.kitelink.android.ui.components.TailscaleMark
import dev.kitelink.android.ui.theme.LocalKiteColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TailnetScreen(
    ctrl: KiteController,
    tick: Int,
    onToggleVpn: () -> Unit,
    onOpenConsole: () -> Unit = {},
) {
    @Suppress("UNUSED_EXPRESSION")
    tick

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val config = LocalConfiguration.current
    val screenWidthDp = config.screenWidthDp
    val screenHeightDp = config.screenHeightDp
    val isCompactHeight = screenHeightDp < 560
    val isExpanded = screenWidthDp >= 840 || (screenWidthDp >= 600 && isCompactHeight)
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var searchExpanded by rememberSaveable { mutableStateOf(false) }

    var query by rememberSaveable { mutableStateOf("") }
    var showAuthSheet by remember { mutableStateOf(false) }
    var showExitNodeSheet by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val ts = ctrl.settings.tailscale
    val vpnRunning = ctrl.isCoreRunning()
    val tsState = ctrl.tailscaleState
    val hostname = ctrl.getEffectiveTailscaleHostname()
    val selfIp = ctrl.tailscaleSelfIp
    val suffix = ctrl.tailnetSnapshot.magicDnsSuffix
    val hasProfiles = ctrl.profiles.isNotEmpty()

    val sortedPeers = remember(tick, query) {
        val f = query.trim().lowercase()
        ctrl.tailnetSnapshot.peers
            .filter { peer ->
                if (f.isEmpty()) true
                else "${peer.hostName} ${peer.dnsName} ${peer.ip} ${peer.os}".lowercase().contains(f)
            }
            .sortedWith(
                compareByDescending<Models.TailscalePeer> { it.online }
                    .thenBy { it.hostName.lowercase() },
            )
    }
    val onlineCount = remember(tick) { ctrl.tailnetSnapshot.peers.count { it.online } }
    val exitCapablePeers = remember(tick) { ctrl.tailnetSnapshot.peers.filter { it.exitNodeOption } }

    val copyText: (String, String) -> Unit = { label, value ->
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, value))
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        ctrl.notifyNotice("Copied $label: $value", false)
    }

    val openAuthBrowser: (String) -> Unit = { url ->
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            copyText("Tailscale login URL", url)
        }
    }

    val routingGroup: @Composable () -> Unit = {
        val itemColors = ListItemDefaults.colors(containerColor = Color.Transparent)
        ExpressiveSettingsGroup(
            items = listOf(
                {
                    ListItem(
                        headlineContent = { Text("Subnet Routes", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text("Accept peer LAN subnets", maxLines = 2, overflow = TextOverflow.Ellipsis) },
                        leadingContent = if (isCompactHeight && screenWidthDp < 720) null else {
                            { Icon(Icons.Rounded.Route, contentDescription = null) }
                        },
                        trailingContent = {
                            KiteSwitch(
                                checked = ts.acceptRoutes,
                                onCheckedChange = { checked ->
                                    val next = ts.copy().apply { acceptRoutes = checked }
                                    ctrl.updateTailscaleSettings(next)
                                },
                            )
                        },
                        colors = itemColors,
                    )
                },
                {
                    val exitDisplay = if (ts.exitNode.isNullOrEmpty()) "Off" else ts.exitNode
                    ListItem(
                        headlineContent = { Text("Exit Node") },
                        supportingContent = { Text(exitDisplay, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingContent = { Icon(Icons.Rounded.Public, contentDescription = null) },
                        trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
                        colors = itemColors,
                        modifier = Modifier.clickable { showExitNodeSheet = true },
                    )
                },
                {
                    val controlLabel = if (ts.controlURL.isNullOrEmpty()) "Tailscale Cloud" else ts.controlURL
                    val authLabel = if (ts.authKey.isNullOrEmpty()) "Browser OAuth" else "Auth Key"
                    ListItem(
                        headlineContent = { Text("Identity & Control") },
                        supportingContent = {
                            Text(
                                "$authLabel · $controlLabel",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingContent = { Icon(Icons.Rounded.Key, contentDescription = null) },
                        trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
                        colors = itemColors,
                        modifier = Modifier.clickable { showAuthSheet = true },
                    )
                },
                {
                    ListItem(
                        headlineContent = { Text("Reset Node State") },
                        supportingContent = { Text("Sign out and re-authenticate this device") },
                        leadingContent = {
                            Icon(
                                Icons.Rounded.RestartAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        colors = itemColors,
                        modifier = Modifier.clickable { showResetConfirm = true },
                    )
                },
            ),
        )
    }

    val statusBanner: @Composable () -> Unit = {
        when {
            ts.enabled && !vpnRunning -> {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Shared single-tunnel mesh",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Tailscale runs inside KiteLink's mihomo core alongside your proxy — connect VPN to bring Tailnet online.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                        )
                        if (hasProfiles) {
                            Button(
                                onClick = onToggleVpn,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Connect Tunnel")
                            }
                        }
                    }
                }
            }
            ts.enabled && vpnRunning && tsState == "needs_auth" -> {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Sign in to join your tailnet",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Authenticate once in your browser, or paste a reusable auth key from the Tailscale admin console.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                        )
                        if (ctrl.tailscaleAuthUrl.isNotEmpty()) {
                            Button(
                                onClick = { openAuthBrowser(ctrl.tailscaleAuthUrl) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Sign in with Tailscale")
                            }
                        }
                        OutlinedButton(
                            onClick = { showAuthSheet = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Use Auth Key")
                        }
                        TextButton(
                            onClick = { ctrl.reconnectTailscale() },
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Refresh login link")
                        }
                    }
                }
            }
            ts.enabled && vpnRunning && tsState == "error" && ctrl.tailscaleError.isNotEmpty() -> {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = ctrl.tailscaleError,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TailscaleMark(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.primary,
                            active = ts.enabled && vpnRunning && tsState == "connected",
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Tailnet",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (suffix.isNotEmpty()) {
                            Spacer(Modifier.width(10.dp))
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = suffix,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                },
                actions = {
                    if (ts.enabled && vpnRunning) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (tsState == "needs_auth" || tsState == "error") {
                                    ctrl.reconnectTailscale()
                                } else {
                                    ctrl.refreshTailscaleStatusAsync()
                                }
                            },
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh Tailnet status")
                        }
                    }
                    IconButton(onClick = onOpenConsole) {
                        Icon(Icons.Rounded.Terminal, contentDescription = "Tailnet logs")
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        if (isExpanded) {
            val sidebarWidth = when {
                screenWidthDp >= 960 -> 310.dp
                screenWidthDp >= 840 -> 256.dp
                screenWidthDp >= 720 -> 244.dp
                else -> 204.dp
            }
            val outerPad = when {
                screenWidthDp >= 960 -> 24.dp
                screenWidthDp >= 720 -> 14.dp
                else -> 10.dp
            }
            val paneGap = when {
                screenWidthDp >= 960 -> 20.dp
                screenWidthDp >= 720 -> 12.dp
                else -> 10.dp
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(
                        start = outerPad,
                        end = outerPad,
                        top = if (isCompactHeight) 2.dp else 6.dp,
                        bottom = if (isCompactHeight) 8.dp else 20.dp,
                    ),
                horizontalArrangement = Arrangement.spacedBy(paneGap),
            ) {
                // Left Pane: Tailnet Hero + Action Banner + Routing Controls
                LazyColumn(
                    modifier = Modifier
                        .width(sidebarWidth)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                ) {
                    item(key = "hero") {
                        TailnetHeroCard(
                            enabled = ts.enabled,
                            vpnRunning = vpnRunning,
                            tsState = tsState,
                            hostname = hostname,
                            selfIp = selfIp,
                            onToggle = { checked ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                ctrl.toggleTailscale(checked)
                            },
                            onCopyIp = { ip -> copyText("Tailnet IP", ip) },
                        )
                    }
                    item(key = "banner") {
                        statusBanner()
                    }
                    item(key = "routing") {
                        Column {
                            Text(
                                text = "Routing & Identity",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
                            )
                            routingGroup()
                        }
                    }
                }

                // Right Pane: Devices Directory & Reachability
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Devices",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                text = "${sortedPeers.size}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                        if (onlineCount > 0) {
                            Surface(
                                shape = CircleShape,
                                color = LocalKiteColors.current.latencyFast.copy(alpha = 0.14f),
                            ) {
                                Text(
                                    text = "$onlineCount online",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = LocalKiteColors.current.latencyFast,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                )
                            }
                        }
                        if (isCompactHeight) {
                            Spacer(Modifier.weight(1f))
                            IconButton(
                                onClick = {
                                    searchExpanded = !searchExpanded
                                    if (!searchExpanded) query = ""
                                },
                            ) {
                                Icon(
                                    imageVector = if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                                    contentDescription = "Filter devices",
                                )
                            }
                        }
                    }

                    if (!isCompactHeight || searchExpanded) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text("Filter devices by name, IP, or OS…") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            trailingIcon = if (query.isNotEmpty()) {
                                {
                                    IconButton(onClick = { query = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                                    }
                                }
                            } else null,
                            singleLine = true,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = if (isCompactHeight) 8.dp else 12.dp),
                        )
                    }

                    if (sortedPeers.isEmpty()) {
                        TailnetEmptyDevicesCard(hasQuery = query.isNotEmpty())
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = if (isCompactHeight) 196.dp else 228.dp),
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 8.dp else 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(if (isCompactHeight) 8.dp else 10.dp),
                            contentPadding = PaddingValues(bottom = if (isCompactHeight) 8.dp else 12.dp),
                        ) {
                            items(
                                items = sortedPeers,
                                key = { "${it.hostName}:${it.ip}" },
                            ) { peer ->
                                val key = peer.ip.ifEmpty { peer.hostName }
                                val target = peer.ip.ifEmpty { peer.dnsName.ifEmpty { peer.hostName } }
                                TailnetPeerCard(
                                    peer = peer,
                                    isExitSelected = ts.exitNode.isNotEmpty() &&
                                        (ts.exitNode == peer.ip || ts.exitNode.equals(peer.hostName, ignoreCase = true)),
                                    canPing = vpnRunning && ts.enabled && target.isNotEmpty(),
                                    pinging = ctrl.pingingPeers.contains(key),
                                    latencyMs = ctrl.peerLatencies[key],
                                    onCopyIp = { if (peer.ip.isNotEmpty()) copyText(peer.hostName, peer.ip) },
                                    onCopyDns = {
                                        val dns = peer.dnsName.trimEnd('.')
                                        if (dns.isNotEmpty()) copyText("MagicDNS", dns)
                                    },
                                    onPing = { ctrl.pingTailnetPeer(key, target) },
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Compact Phone Layout
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "hero") {
                    TailnetHeroCard(
                        enabled = ts.enabled,
                        vpnRunning = vpnRunning,
                        tsState = tsState,
                        hostname = hostname,
                        selfIp = selfIp,
                        onToggle = { checked ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            ctrl.toggleTailscale(checked)
                        },
                        onCopyIp = { ip -> copyText("Tailnet IP", ip) },
                    )
                }

                item(key = "banner") {
                    statusBanner()
                }

                item(key = "devices-header") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 6.dp),
                        ) {
                            Text(
                                text = "Devices",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "${sortedPeers.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (onlineCount > 0) {
                                Spacer(Modifier.weight(1f))
                                Text(
                                    text = "$onlineCount online",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LocalKiteColors.current.latencyFast,
                                )
                            }
                        }
                        if (ctrl.tailnetSnapshot.peers.size > 4) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                placeholder = { Text("Filter devices…") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                trailingIcon = if (query.isNotEmpty()) {
                                    {
                                        IconButton(onClick = { query = "" }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                } else null,
                                singleLine = true,
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                if (sortedPeers.isEmpty()) {
                    item(key = "empty") {
                        TailnetEmptyDevicesCard(hasQuery = query.isNotEmpty())
                    }
                } else {
                    items(
                        count = sortedPeers.size,
                        key = { idx -> "${sortedPeers[idx].hostName}:${sortedPeers[idx].ip}" },
                    ) { idx ->
                        val peer = sortedPeers[idx]
                        val key = peer.ip.ifEmpty { peer.hostName }
                        val target = peer.ip.ifEmpty { peer.dnsName.ifEmpty { peer.hostName } }
                        TailnetPeerCard(
                            peer = peer,
                            isExitSelected = ts.exitNode.isNotEmpty() &&
                                (ts.exitNode == peer.ip || ts.exitNode.equals(peer.hostName, ignoreCase = true)),
                            canPing = vpnRunning && ts.enabled && target.isNotEmpty(),
                            pinging = ctrl.pingingPeers.contains(key),
                            latencyMs = ctrl.peerLatencies[key],
                            onCopyIp = { if (peer.ip.isNotEmpty()) copyText(peer.hostName, peer.ip) },
                            onCopyDns = {
                                val dns = peer.dnsName.trimEnd('.')
                                if (dns.isNotEmpty()) copyText("MagicDNS", dns)
                            },
                            onPing = { ctrl.pingTailnetPeer(key, target) },
                        )
                    }
                }

                item(key = "routing") {
                    Column {
                        SectionTitle("Routing & Identity", modifier = Modifier.padding(start = 0.dp))
                        routingGroup()
                    }
                }
            }
        }
    }

    if (showAuthSheet) {
        TailscaleAuthSheet(
            current = ts,
            defaultHostname = KiteController.defaultDeviceHostname(),
            onDismiss = { showAuthSheet = false },
            onSave = { updated ->
                showAuthSheet = false
                ctrl.updateTailscaleSettings(updated)
            },
        )
    }

    if (showExitNodeSheet) {
        ExitNodePickerSheet(
            current = ts,
            exitPeers = exitCapablePeers,
            onDismiss = { showExitNodeSheet = false },
            onSave = { updated ->
                showExitNodeSheet = false
                ctrl.updateTailscaleSettings(updated)
            },
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset Tailscale identity?") },
            text = { Text("This clears the embedded Tailnet state key on this device. You will need to sign in again.") },
            confirmButton = {
                Button(onClick = {
                    showResetConfirm = false
                    ctrl.resetTailscaleNode()
                }) {
                    Text("Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun TailnetHeroCard(
    enabled: Boolean,
    vpnRunning: Boolean,
    tsState: String,
    hostname: String,
    selfIp: String,
    onToggle: (Boolean) -> Unit,
    onCopyIp: (String) -> Unit,
) {
    val active = enabled && vpnRunning && tsState == "connected"
    val needsAuth = enabled && vpnRunning && tsState == "needs_auth"
    val starting = enabled && vpnRunning && tsState == "starting"

    val containerColor by animateColorAsState(
        targetValue = when {
            active -> MaterialTheme.colorScheme.primaryContainer
            needsAuth -> MaterialTheme.colorScheme.tertiaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tsHeroBg",
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            active -> MaterialTheme.colorScheme.onPrimaryContainer
            needsAuth -> MaterialTheme.colorScheme.onTertiaryContainer
            else -> MaterialTheme.colorScheme.onSurface
        },
        label = "tsHeroFg",
    )

    val statusText = when {
        !enabled -> "Disabled"
        !vpnRunning -> "Ready · starts with VPN"
        tsState == "connected" -> if (selfIp.isNotEmpty()) "Connected · $selfIp" else "Connected to Tailnet"
        tsState == "needs_auth" -> "Sign in required"
        tsState == "starting" -> "Joining tailnet…"
        tsState == "error" -> "Connection issue"
        else -> "Standby"
    }

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (active) {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        if (starting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.4.dp,
                            )
                        } else {
                            TailscaleMark(
                                modifier = Modifier.size(24.dp),
                                color = if (active) MaterialTheme.colorScheme.primary else contentColor,
                                active = active,
                            )
                        }
                    }
                }
                KiteSwitch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                )
            }

            Column {
                Text(
                    text = hostname,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = contentColor.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (selfIp.isNotEmpty() && active) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy IP",
                            tint = contentColor.copy(alpha = 0.72f),
                            modifier = Modifier
                                .size(15.dp)
                                .clickable { onCopyIp(selfIp) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TailnetPeerCard(
    peer: Models.TailscalePeer,
    isExitSelected: Boolean,
    canPing: Boolean,
    pinging: Boolean,
    latencyMs: Int?,
    onCopyIp: () -> Unit,
    onCopyDns: () -> Unit,
    onPing: () -> Unit,
) {
    val semantic = LocalKiteColors.current
    val shape = RoundedCornerShape(18.dp)

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = if (isExitSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = osIcon(peer.os),
                    contentDescription = peer.os,
                    tint = if (peer.online) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = peer.hostName.ifEmpty { peer.ip },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (peer.online) semantic.latencyFast
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (peer.ip.isNotEmpty()) {
                    Text(
                        text = peer.ip,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (peer.exitNodeOption) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isExitSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    ) {
                        Text(
                            text = if (isExitSelected) "Exit · Active" else "Exit",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isExitSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (peer.ip.isNotEmpty()) {
                    PeerActionPill(
                        icon = Icons.Rounded.ContentCopy,
                        label = "IP",
                        onClick = onCopyIp,
                    )
                }
                if (peer.dnsName.isNotEmpty()) {
                    PeerActionPill(
                        icon = Icons.Rounded.Dns,
                        label = "DNS",
                        onClick = onCopyDns,
                    )
                }
                Spacer(Modifier.weight(1f))
                if (canPing) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = !pinging, onClick = onPing),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        ) {
                            if (pinging) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 1.8.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = "Ping",
                                    modifier = Modifier.size(13.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            val label = when {
                                pinging -> "…"
                                latencyMs == null -> "Ping"
                                latencyMs <= 0 -> "—"
                                else -> "${latencyMs} ms"
                            }
                            val tint = when {
                                latencyMs == null || pinging -> MaterialTheme.colorScheme.onSurfaceVariant
                                latencyMs <= 0 -> semantic.latencySlow
                                latencyMs < 120 -> semantic.latencyFast
                                latencyMs < 350 -> semantic.latencyMedium
                                else -> semantic.latencySlow
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = tint,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PeerActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun TailnetEmptyDevicesCard(hasQuery: Boolean) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = if (hasQuery) "No matching devices" else "No synced Tailnet devices yet",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = if (hasQuery) {
                    "Try a different hostname, IP, or OS keyword."
                } else {
                    "Enable Tailnet above to route MagicDNS (*.ts.net) and 100.64.0.0/10 natively inside KiteLink. Run sync-config.sh from a Tailscale desktop to populate your device directory here."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TailscaleAuthSheet(
    current: Models.TailscaleSettings,
    defaultHostname: String,
    onDismiss: () -> Unit,
    onSave: (Models.TailscaleSettings) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var hostname by remember { mutableStateOf(current.hostname.ifEmpty { defaultHostname }) }
    var authKey by remember { mutableStateOf(current.authKey) }
    var controlUrl by remember { mutableStateOf(current.controlURL) }
    var dialerProxy by remember { mutableStateOf(current.dialerProxy) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Tailnet Identity & Control", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = hostname,
                onValueChange = { hostname = it },
                label = { Text("Device Hostname") },
                placeholder = { Text(defaultHostname) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
            )
            OutlinedTextField(
                value = authKey,
                onValueChange = { authKey = it },
                label = { Text("Auth Key (optional)") },
                placeholder = { Text("tskey-auth-… (leave empty for browser sign-in)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
            )
            OutlinedTextField(
                value = controlUrl,
                onValueChange = { controlUrl = it },
                label = { Text("Control Server URL (optional)") },
                placeholder = { Text("Default Tailscale Cloud or Headscale URL") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
            )
            OutlinedTextField(
                value = dialerProxy,
                onValueChange = { dialerProxy = it },
                label = { Text("Dialer Proxy Group (optional)") },
                placeholder = { Text("Direct by default; e.g. Proxy to reach control plane") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(onClick = {
                    val next = current.copy().apply {
                        this.hostname = hostname.trim()
                        this.authKey = authKey.trim()
                        this.controlURL = controlUrl.trim()
                        this.dialerProxy = dialerProxy.trim()
                    }
                    onSave(next)
                }) {
                    Text("Save")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExitNodePickerSheet(
    current: Models.TailscaleSettings,
    exitPeers: List<Models.TailscalePeer>,
    onDismiss: () -> Unit,
    onSave: (Models.TailscaleSettings) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedExit by remember { mutableStateOf(current.exitNode) }
    var allowLan by remember { mutableStateOf(current.exitNodeAllowLAN) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Tailscale Exit Node", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "Optional: route Tailscale outbound traffic through an advertised exit node.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { selectedExit = "" },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    RadioButton(selected = selectedExit.isEmpty(), onClick = { selectedExit = "" })
                    Spacer(Modifier.width(8.dp))
                    Text("None (Direct Tailnet mesh)", style = MaterialTheme.typography.bodyLarge)
                }
            }

            exitPeers.forEach { peer ->
                val value = peer.ip.ifEmpty { peer.hostName }
                val chosen = selectedExit == value || selectedExit.equals(peer.hostName, ignoreCase = true)
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedExit = value },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        RadioButton(selected = chosen, onClick = { selectedExit = value })
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(peer.hostName, style = MaterialTheme.typography.bodyLarge)
                            if (peer.ip.isNotEmpty()) {
                                Text(
                                    peer.ip,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = selectedExit,
                onValueChange = { selectedExit = it },
                label = { Text("Custom Exit Node IP or Hostname") },
                placeholder = { Text("100.x.y.z or hostname") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Allow local LAN access", style = MaterialTheme.typography.bodyLarge)
                KiteSwitch(checked = allowLan, onCheckedChange = { allowLan = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(onClick = {
                    val next = current.copy().apply {
                        exitNode = selectedExit.trim()
                        exitNodeAllowLAN = allowLan
                    }
                    onSave(next)
                }) {
                    Text("Apply")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

private fun osIcon(os: String): ImageVector {
    return when (os.lowercase()) {
        "macos", "darwin" -> Icons.Rounded.LaptopMac
        "ios" -> Icons.Rounded.PhoneIphone
        "android" -> Icons.Rounded.TabletAndroid
        else -> Icons.Rounded.Computer
    }
}
