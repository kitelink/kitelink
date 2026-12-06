package dev.kitelink.android.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.graphics.Brush
import dev.kitelink.android.ui.components.DawnBgBottom
import dev.kitelink.android.ui.components.DawnBgTop
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kitelink.android.core.ClashApi
import dev.kitelink.android.core.KiteController
import dev.kitelink.android.model.Models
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
    onAddSubscription: () -> Unit,
) {
    // Reading tick ensures recomposition whenever KiteController pushes state updates
    @Suppress("UNUSED_EXPRESSION")
    tick

    val haptic = LocalHapticFeedback.current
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

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        KiteMark(modifier = Modifier.size(24.dp), active = true)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "KiteLink",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (activeProfile != null) {
                            Spacer(Modifier.width(10.dp))
                            AssistChip(
                                onClick = onOpenProfiles,
                                label = {
                                    Text(
                                        text = activeProfile.name,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.ExpandMore,
                                        contentDescription = "Switch profile",
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                shape = CircleShape,
                            )
                        }
                    }
                },
                actions = {
                    if (running && currentGroup != null) {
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
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                ctrl.testGroup(currentGroup.name)
                            },
                            enabled = !groupTesting,
                        ) {
                            if (groupTesting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.2.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = "Test latency",
                                )
                            }
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 162.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 1. Expressive Hero Connection Card
            item(span = { GridItemSpan(maxLineSpan) }, key = "hero") {
                ConnectionHeroCard(
                    running = running,
                    starting = starting,
                    failed = failed,
                    hasProfiles = hasProfiles,
                    title = when {
                        running -> ctrl.getStatusLine()
                        starting -> "Connecting…"
                        failed -> "Connection failed"
                        else -> "Disconnected"
                    },
                    subtitle = when {
                        running && (ctrl.downRate > 0 || ctrl.upRate > 0) ->
                            "↓ ${NodeName.formatRate(ctrl.downRate)}   ↑ ${NodeName.formatRate(ctrl.upRate)}"
                        running -> "Mixed :${ctrl.settings.core.mixedPort}  ·  ${activeProfile?.name ?: ""}"
                        failed && ctrl.coreError.isNotEmpty() -> ctrl.coreError
                        activeProfile != null -> "Ready  ·  ${activeProfile.name}"
                        else -> "Add a subscription to get started"
                    },
                    onToggle = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleVpn()
                    },
                )
            }

            // 2. Onboarding Card when no profiles exist
            if (!hasProfiles) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "onboard") {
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
            }

            // 3. Routing Mode Connected Button Group
            if (hasProfiles) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "mode") {
                    val modes = listOf(
                        Triple("rule", "Rule", Icons.AutoMirrored.Rounded.AltRoute),
                        Triple("global", "Global", Icons.Rounded.Public),
                        Triple("direct", "Direct", Icons.Rounded.NearMe),
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        modes.forEachIndexed { index, (value, label, icon) ->
                            val selected = ctrl.settings.core.mode == value
                            SegmentedButton(
                                selected = selected,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    ctrl.setMode(value)
                                },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                                icon = {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }

            // 4. Proxy Group Filter Chips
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

            // 5. Search bar & Sort / Auto-unfix toolbar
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
                            }
                        }
                    }
                }

                // 6. Adaptive Node Cards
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

@Composable
private fun ConnectionHeroCard(
    running: Boolean,
    starting: Boolean,
    failed: Boolean,
    hasProfiles: Boolean,
    title: String,
    subtitle: String,
    onToggle: () -> Unit,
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

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (running) DawnBgTop else MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.size(52.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = if (running) {
                        Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(DawnBgTop, DawnBgBottom)))
                    } else {
                        Modifier.fillMaxSize()
                    },
                ) {
                    if (starting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            strokeWidth = 2.6.dp,
                        )
                    } else {
                        KiteMark(
                            modifier = Modifier.size(34.dp),
                            color = contentColor.copy(alpha = 0.72f),
                            active = running,
                            crossed = !running && !failed,
                        )
                    }
                }
            }

            Spacer(Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = contentColor.copy(alpha = 0.80f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.width(12.dp))

            KiteSwitch(
                checked = running || starting,
                enabled = hasProfiles && !starting,
                onCheckedChange = { onToggle() },
            )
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
