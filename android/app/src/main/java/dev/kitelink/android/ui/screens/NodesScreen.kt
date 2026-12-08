package dev.kitelink.android.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kitelink.android.core.ClashApi
import dev.kitelink.android.core.KiteController
import dev.kitelink.android.model.Models
import dev.kitelink.android.ui.components.KiteAppBadge
import dev.kitelink.android.ui.components.KiteMark
import dev.kitelink.android.ui.components.KiteSwitch
import dev.kitelink.android.ui.theme.LocalKiteColors
import dev.kitelink.android.util.NodeName

private data class NodeDisplayItem(
    val raw: String,
    val info: Models.ProxyItem,
    val parsed: NodeName.Parsed,
    val proto: String,
    val delay: Int?,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun NodesScreen(
    ctrl: KiteController,
    tick: Int,
    onToggleVpn: () -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenTailnet: () -> Unit,
    onOpenConsole: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddSubscription: () -> Unit,
) {
    @Suppress("UNUSED_EXPRESSION")
    tick

    val haptic = LocalHapticFeedback.current
    val config = LocalConfiguration.current
    val screenWidthDp = config.screenWidthDp
    val screenHeightDp = config.screenHeightDp
    val isCompactHeight = screenHeightDp < 560
    val isExpanded = screenWidthDp >= 840 || (screenWidthDp >= 600 && isCompactHeight)
    val showModeInTopBar = isExpanded && screenWidthDp >= 720
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var filterQuery by rememberSaveable { mutableStateOf("") }
    var sortByLatency by rememberSaveable { mutableStateOf(false) }

    val running = ctrl.isCoreRunning()
    val starting = ctrl.coreState == "starting"
    val failed = ctrl.coreState == "failed"
    val hasProfiles = ctrl.profiles.isNotEmpty()
    val activeProfile = ctrl.getActiveProfile()
    val currentGroup = ctrl.getCurrentGroup()
    val groupTesting = currentGroup != null && ctrl.testingNames.contains(currentGroup.name)

    val filteredNodes = remember(tick, currentGroup, filterQuery, sortByLatency) {
        if (!running || currentGroup == null || currentGroup.all == null) {
            emptyList()
        } else {
            val f = filterQuery.trim().lowercase()
            val list = currentGroup.all.mapNotNull { name ->
                val info = ctrl.proxies[name] ?: return@mapNotNull null
                val parsed = NodeName.parse(info.name)
                val proto = NodeName.typeLabel(info.type)
                if (f.isNotEmpty()) {
                    val hay = "${info.name} $proto ${parsed.region}".lowercase()
                    if (!hay.contains(f)) return@mapNotNull null
                }
                NodeDisplayItem(
                    raw = info.name,
                    info = info,
                    parsed = parsed,
                    proto = proto,
                    delay = ClashApi.resolveDelay(info, ctrl.proxies),
                )
            }
            if (sortByLatency) {
                list.sortedBy { if (it.delay != null && it.delay > 0) it.delay else 999_999 }
            } else {
                list
            }
        }
    }

    val heroTitle = when {
        running -> ctrl.getStatusLine()
        starting -> "Connecting…"
        failed -> "Connection failed"
        else -> "Disconnected"
    }
    val heroSubtitle = when {
        running && (ctrl.downRate > 0 || ctrl.upRate > 0) ->
            "↓ ${NodeName.formatRate(ctrl.downRate)}   ↑ ${NodeName.formatRate(ctrl.upRate)}"
        running -> "Mixed :${ctrl.settings.core.mixedPort}  ·  ${activeProfile?.name ?: ""}"
        failed && ctrl.coreError.isNotEmpty() -> ctrl.coreError
        activeProfile != null -> "Ready  ·  ${activeProfile.name}"
        else -> "Add a subscription to get started"
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        KiteMark(modifier = Modifier.size(24.dp), active = true)
                        if (isExpanded) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Proxy",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        AssistChip(
                            onClick = onOpenProfiles,
                            label = {
                                Text(
                                    text = activeProfile?.name ?: "Profiles",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = "Manage profiles",
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            shape = CircleShape,
                        )
                    }
                },
                actions = {
                    if (showModeInTopBar && hasProfiles) {
                        ModeSegmentedRow(
                            currentMode = ctrl.settings.core.mode,
                            onSelect = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                ctrl.setMode(it)
                            },
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .width(if (screenWidthDp >= 840) 292.dp else 248.dp),
                        )
                    } else if (!isExpanded && running && currentGroup != null) {
                        IconButton(
                            onClick = {
                                searchExpanded = !searchExpanded
                                if (!searchExpanded) filterQuery = ""
                            },
                        ) {
                            Icon(
                                imageVector = if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = "Filter nodes",
                            )
                        }
                    }
                    IconButton(onClick = onOpenConsole) {
                        Icon(Icons.Rounded.Terminal, contentDescription = "Proxy console")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Proxy settings")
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
                screenWidthDp >= 720 -> 232.dp
                else -> 196.dp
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

            // Canonical Material 3 Large-Screen & Landscape Handheld Two-Pane Workspace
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
                // Left Pane: Connection Hero Card + Vertical Proxy Group Sidebar
                Column(
                    modifier = Modifier
                        .width(sidebarWidth)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 8.dp else 14.dp),
                ) {
                    ConnectionHeroCard(
                        running = running,
                        starting = starting,
                        failed = failed,
                        hasProfiles = hasProfiles,
                        title = heroTitle,
                        subtitle = heroSubtitle,
                        tailscaleEnabled = ctrl.settings.tailscale.enabled,
                        tailscaleState = ctrl.tailscaleState,
                        stacked = true,
                        compact = isCompactHeight,
                        onToggle = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleVpn()
                        },
                        onOpenTailnet = onOpenTailnet,
                    )

                    if (!showModeInTopBar && hasProfiles) {
                        ModeSegmentedRow(
                            currentMode = ctrl.settings.core.mode,
                            onSelect = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                ctrl.setMode(it)
                            },
                            compact = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    if (running && ctrl.groups.isNotEmpty()) {
                        Surface(
                            shape = MaterialTheme.shapes.extraLarge,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        ) {
                            LazyColumn(
                                contentPadding = PaddingValues(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                items(ctrl.groups, key = { it.name }) { group ->
                                    val selected = currentGroup?.name == group.name
                                    GroupSidebarItem(
                                        group = group,
                                        selected = selected,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            ctrl.selectGroupTab(group.name)
                                        },
                                    )
                                }
                            }
                        }
                    } else if (!hasProfiles) {
                        OnboardingCard(onAddSubscription = onAddSubscription)
                    } else {
                        Surface(
                            shape = MaterialTheme.shapes.extraLarge,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                Text(
                                    text = "Groups",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Connect the tunnel to inspect proxy groups and test node latency.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Right Pane: Main Node Grid Workspace
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    if (running && currentGroup != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = if (isCompactHeight) 8.dp else 12.dp),
                            verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 10.dp),
                        ) {
                            val tightHeader = screenWidthDp < 720
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(if (tightHeader) 6.dp else 8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(
                                        text = currentGroup.name,
                                        style = if (tightHeader) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    ) {
                                        Text(
                                            text = "${filteredNodes.size}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        )
                                    }
                                }

                                if (NodeName.isAutomatic(currentGroup.type) && !currentGroup.fixed.isNullOrEmpty()) {
                                    AssistChip(
                                        onClick = { ctrl.unfixGroup(currentGroup.name) },
                                        label = { Text("Auto", maxLines = 1, softWrap = false) },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.AutoMode, contentDescription = null, modifier = Modifier.size(16.dp))
                                        },
                                    )
                                }

                                if (isCompactHeight) {
                                    IconButton(
                                        onClick = {
                                            searchExpanded = !searchExpanded
                                            if (!searchExpanded) filterQuery = ""
                                        },
                                        modifier = if (tightHeader) Modifier.size(36.dp) else Modifier,
                                    ) {
                                        Icon(
                                            imageVector = if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                                            contentDescription = "Filter nodes",
                                            modifier = if (tightHeader) Modifier.size(20.dp) else Modifier,
                                        )
                                    }
                                }

                                FilterChip(
                                    selected = sortByLatency,
                                    onClick = { sortByLatency = !sortByLatency },
                                    label = { Text("Latency", maxLines = 1, softWrap = false) },
                                    leadingIcon = {
                                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                )

                                FilledTonalButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        ctrl.testGroup(currentGroup.name)
                                    },
                                    enabled = !groupTesting,
                                    contentPadding = PaddingValues(horizontal = if (tightHeader) 10.dp else 14.dp, vertical = 8.dp),
                                ) {
                                    if (groupTesting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                        )
                                    } else {
                                        Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.width(4.dp))
                                    Text("Ping", maxLines = 1, softWrap = false)
                                }
                            }

                            if (!isCompactHeight || searchExpanded) {
                                OutlinedTextField(
                                    value = filterQuery,
                                    onValueChange = { filterQuery = it },
                                    placeholder = { Text("Filter ${filteredNodes.size} nodes… · Hold card to ping") },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    trailingIcon = if (filterQuery.isNotEmpty()) {
                                        {
                                            IconButton(onClick = { filterQuery = "" }) {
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

                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = if (isCompactHeight) 148.dp else 176.dp),
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 8.dp else 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(if (isCompactHeight) 8.dp else 10.dp),
                            contentPadding = PaddingValues(bottom = if (isCompactHeight) 8.dp else 12.dp),
                        ) {
                            items(
                                items = filteredNodes,
                                key = { "${currentGroup.name}:${it.raw}" },
                            ) { item ->
                                val selected = currentGroup.now == item.raw
                                val testing = ctrl.testingNames.contains(item.raw)
                                NodeCard(
                                    item = item,
                                    selected = selected,
                                    testing = testing,
                                    onSelect = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        ctrl.selectNode(currentGroup.name, item.raw)
                                    },
                                    onTest = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        ctrl.testNode(item.raw)
                                    },
                                    modifier = Modifier.animateItem(),
                                )
                            }
                        }
                    } else if (hasProfiles) {
                        Surface(
                            shape = MaterialTheme.shapes.extraLarge,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(32.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(22.dp),
                                        modifier = Modifier.size(72.dp),
                                    ) {
                                        KiteAppBadge(modifier = Modifier.fillMaxSize())
                                    }
                                    Text(
                                        text = if (starting) "Starting mihomo core…" else "Ready to fly",
                                        style = MaterialTheme.typography.headlineSmall,
                                    )
                                    Text(
                                        text = activeProfile?.let { "Profile: ${it.name}" } ?: "",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (!starting) {
                                        Button(onClick = onToggleVpn) {
                                            Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Connect VPN")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Compact / Medium Phone & Fold Cover Single-Pane Layout
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 162.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "hero") {
                    ConnectionHeroCard(
                        running = running,
                        starting = starting,
                        failed = failed,
                        hasProfiles = hasProfiles,
                        title = heroTitle,
                        subtitle = heroSubtitle,
                        tailscaleEnabled = ctrl.settings.tailscale.enabled,
                        tailscaleState = ctrl.tailscaleState,
                        stacked = true,
                        onToggle = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleVpn()
                        },
                        onOpenTailnet = onOpenTailnet,
                    )
                }

                if (!hasProfiles) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "onboard") {
                        OnboardingCard(onAddSubscription = onAddSubscription)
                    }
                }

                if (hasProfiles) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "mode") {
                        ModeSegmentedRow(
                            currentMode = ctrl.settings.core.mode,
                            onSelect = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                ctrl.setMode(it)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                if (running && ctrl.groups.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "groups") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            items(ctrl.groups, key = { it.name }) { group ->
                                val selected = currentGroup?.name == group.name
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        ctrl.selectGroupTab(group.name)
                                    },
                                    label = { Text(group.name, maxLines = 1) },
                                    leadingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(FilterChipDefaults.IconSize),
                                            )
                                        }
                                    } else null,
                                )
                            }
                        }
                    }
                }

                if (running && currentGroup != null) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "toolbar") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AnimatedVisibility(visible = searchExpanded) {
                                OutlinedTextField(
                                    value = filterQuery,
                                    onValueChange = { filterQuery = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = { Text("Filter ${filteredNodes.size} nodes…") },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                    trailingIcon = if (filterQuery.isNotEmpty()) {
                                        {
                                            IconButton(onClick = { filterQuery = "" }) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Clear")
                                            }
                                        }
                                    } else null,
                                    singleLine = true,
                                    shape = CircleShape,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${filteredNodes.size} nodes · Hold card to ping",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (NodeName.isAutomatic(currentGroup.type) && !currentGroup.fixed.isNullOrEmpty()) {
                                        AssistChip(
                                            onClick = { ctrl.unfixGroup(currentGroup.name) },
                                            label = { Text("Auto") },
                                            leadingIcon = {
                                                Icon(Icons.Rounded.AutoMode, contentDescription = null, modifier = Modifier.size(16.dp))
                                            },
                                        )
                                    }
                                    FilterChip(
                                        selected = sortByLatency,
                                        onClick = { sortByLatency = !sortByLatency },
                                        label = { Text("Latency") },
                                        leadingIcon = {
                                            Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = null, modifier = Modifier.size(16.dp))
                                        },
                                    )
                                    AssistChip(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            ctrl.testGroup(currentGroup.name)
                                        },
                                        enabled = !groupTesting,
                                        label = { Text("Ping") },
                                        leadingIcon = {
                                            if (groupTesting) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(14.dp),
                                                    strokeWidth = 1.8.dp,
                                                )
                                            } else {
                                                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }

                    items(
                        items = filteredNodes,
                        key = { "${currentGroup.name}:${it.raw}" },
                    ) { item ->
                        val selected = currentGroup.now == item.raw
                        val testing = ctrl.testingNames.contains(item.raw)
                        NodeCard(
                            item = item,
                            selected = selected,
                            testing = testing,
                            onSelect = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                ctrl.selectNode(currentGroup.name, item.raw)
                            },
                            onTest = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                ctrl.testNode(item.raw)
                            },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeSegmentedRow(
    currentMode: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val modes = listOf(
        Triple("rule", "Rule", Icons.AutoMirrored.Rounded.AltRoute),
        Triple("global", "Global", Icons.Rounded.Public),
        Triple("direct", "Direct", Icons.Rounded.NearMe),
    )
    SingleChoiceSegmentedButtonRow(modifier = modifier) {
        modes.forEachIndexed { index, (value, label, icon) ->
            SegmentedButton(
                selected = currentMode == value,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                icon = if (compact) {
                    {}
                } else {
                    {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                },
                label = { Text(label, maxLines = 1, softWrap = false) },
            )
        }
    }
}

@Composable
private fun GroupSidebarItem(
    group: Models.ProxyItem,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        label = "groupBg",
    )
    val fg = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
    val subFg = if (selected) fg.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant
    val nowDisplay = remember(group.now) {
        if (group.now.isNullOrEmpty()) "" else NodeName.parse(group.now).display
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = group.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (nowDisplay.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = nowDisplay,
                        style = MaterialTheme.typography.bodySmall,
                        color = subFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (NodeName.isAutomatic(group.type)) {
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                ) {
                    Text(
                        text = NodeName.typeLabel(group.type),
                        style = MaterialTheme.typography.labelSmall,
                        color = subFg,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingCard(onAddSubscription: () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = "Add your subscription",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Import a Clash / mihomo subscription link or local YAML profile to start flying.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            Button(onClick = onAddSubscription) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Add Subscription")
            }
        }
    }
}

@Composable
private fun ConnectionHeroCard(
    running: Boolean,
    starting: Boolean,
    failed: Boolean,
    hasProfiles: Boolean,
    title: String,
    subtitle: String,
    tailscaleEnabled: Boolean = false,
    tailscaleState: String = "off",
    stacked: Boolean = false,
    compact: Boolean = false,
    onToggle: () -> Unit,
    onOpenTailnet: () -> Unit = {},
) {
    val containerColor by animateColorAsState(
        targetValue = when {
            running -> MaterialTheme.colorScheme.primaryContainer
            failed -> MaterialTheme.colorScheme.errorContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "heroBg",
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            running -> MaterialTheme.colorScheme.onPrimaryContainer
            failed -> MaterialTheme.colorScheme.onErrorContainer
            else -> MaterialTheme.colorScheme.onSurface
        },
        label = "heroFg",
    )

    val kiteBadge: @Composable () -> Unit = {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier.size(if (stacked) 44.dp else 50.dp),
        ) {
            when {
                starting -> {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.6.dp,
                        )
                    }
                }
                running -> {
                    KiteAppBadge(modifier = Modifier.fillMaxSize())
                }
                else -> {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        KiteMark(
                            modifier = Modifier.size(if (stacked) 24.dp else 28.dp),
                            color = contentColor.copy(alpha = 0.72f),
                            active = false,
                        )
                    }
                }
            }
        }
    }

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (stacked) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (compact) 12.dp else 16.dp,
                        vertical = if (compact) 10.dp else 14.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    kiteBadge()
                    KiteSwitch(
                        checked = running || starting,
                        enabled = hasProfiles && !starting,
                        onCheckedChange = { onToggle() },
                    )
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = contentColor.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (tailscaleEnabled) {
                    val semantic = LocalKiteColors.current
                    val dotColor = when {
                        running && tailscaleState == "connected" -> semantic.latencyFast
                        running && tailscaleState == "needs_auth" -> semantic.latencyMedium
                        running && tailscaleState == "error" -> semantic.latencySlow
                        else -> contentColor.copy(alpha = 0.45f)
                    }
                    val tsLabel = when {
                        !running -> "Tailnet · Standby"
                        tailscaleState == "connected" -> "Tailnet · Online"
                        tailscaleState == "needs_auth" -> "Tailnet · Sign in"
                        tailscaleState == "starting" -> "Tailnet · Joining…"
                        tailscaleState == "error" -> "Tailnet · Issue"
                        else -> "Tailnet"
                    }
                    Surface(
                        shape = CircleShape,
                        color = contentColor.copy(alpha = 0.08f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onOpenTailnet),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                            Text(
                                text = tsLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = contentColor.copy(alpha = 0.88f),
                                maxLines = 1,
                                softWrap = false,
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = contentColor.copy(alpha = 0.65f),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                kiteBadge()
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = contentColor.copy(alpha = 0.80f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(10.dp))
                KiteSwitch(
                    checked = running || starting,
                    enabled = hasProfiles && !starting,
                    onCheckedChange = { onToggle() },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NodeCard(
    item: NodeDisplayItem,
    selected: Boolean,
    testing: Boolean,
    onSelect: () -> Unit,
    onTest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalKiteColors.current
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        label = "nodeBg",
    )
    val fg = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
    val shape = RoundedCornerShape(18.dp)

    Surface(
        shape = shape,
        color = bg,
        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .combinedClickable(
                onClick = onSelect,
                onLongClick = onTest,
            ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                val badge = when {
                    item.parsed.flag.isNotEmpty() -> item.parsed.flag
                    item.parsed.region.isNotEmpty() -> item.parsed.region
                    else -> "🌐"
                }
                Text(
                    text = badge,
                    fontSize = if (item.parsed.flag.isNotEmpty()) 18.sp else 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = item.parsed.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (selected) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                ) {
                    Text(
                        text = item.proto,
                        style = MaterialTheme.typography.labelSmall,
                        color = fg.copy(alpha = 0.78f),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }

                if (testing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(13.dp),
                        strokeWidth = 1.8.dp,
                    )
                } else {
                    val delayText = when {
                        item.delay == null -> "—"
                        item.delay <= 0 -> "timeout"
                        else -> "${item.delay} ms"
                    }
                    val delayColor = when {
                        item.delay == null -> MaterialTheme.colorScheme.onSurfaceVariant
                        item.delay <= 0 -> semantic.latencySlow
                        item.delay < 220 -> semantic.latencyFast
                        item.delay < 600 -> semantic.latencyMedium
                        else -> semantic.latencySlow
                    }
                    Text(
                        text = delayText,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = delayColor,
                    )
                }
            }
        }
    }
}
