package dev.kitelink.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kitelink.android.core.KiteController
import dev.kitelink.android.ui.theme.LocalKiteColors
import dev.kitelink.android.util.NodeName

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConsoleScreen(
    ctrl: KiteController,
    tick: Int,
    initialFilter: String = "",
    onBack: (() -> Unit)? = null,
) {
    @Suppress("UNUSED_EXPRESSION")
    tick

    val config = LocalConfiguration.current
    val isExpanded = config.screenWidthDp >= 840 || (config.screenWidthDp >= 600 && config.screenHeightDp < 560)
    var subTab by rememberSaveable { mutableStateOf("logs") }
    var logFilter by rememberSaveable(initialFilter) { mutableStateOf(initialFilter) }

    LaunchedEffect(Unit) {
        ctrl.fetchLogsAsync()
        ctrl.fetchConnectionsAsync()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Console", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    if (isExpanded || subTab == "logs") {
                        IconButton(onClick = { ctrl.fetchLogsAsync() }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh logs")
                        }
                        IconButton(onClick = { ctrl.clearLogs() }) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear logs")
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        if (isExpanded) {
            // Side-by-side Split Pane: Live Logs (left) + Active Connections (right)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 24.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Text(
                        text = "Core Logs",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    LogsPane(
                        ctrl = ctrl,
                        tick = tick,
                        logFilter = logFilter,
                        onFilterChange = { logFilter = it },
                        modifier = Modifier.weight(1f),
                    )
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Text(
                        text = "Connections (${ctrl.connections.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    ConnectionsPane(
                        ctrl = ctrl,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val tabs = listOf("logs" to "Logs", "connections" to "Connections (${ctrl.connections.size})")
                    tabs.forEachIndexed { idx, (key, label) ->
                        SegmentedButton(
                            selected = subTab == key,
                            onClick = {
                                subTab = key
                                if (key == "logs") ctrl.fetchLogsAsync() else ctrl.fetchConnectionsAsync()
                            },
                            shape = SegmentedButtonDefaults.itemShape(idx, tabs.size),
                            label = { Text(label) },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (subTab == "logs") {
                    LogsPane(
                        ctrl = ctrl,
                        tick = tick,
                        logFilter = logFilter,
                        onFilterChange = { logFilter = it },
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    ConnectionsPane(
                        ctrl = ctrl,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun LogsPane(
    ctrl: KiteController,
    tick: Int,
    logFilter: String,
    onFilterChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalKiteColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = logFilter,
            onValueChange = onFilterChange,
            placeholder = { Text("Filter core logs…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = if (logFilter.isNotEmpty()) {
                {
                    IconButton(onClick = { onFilterChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear")
                    }
                }
            } else null,
            singleLine = true,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))

        val filtered = remember(tick, logFilter) {
            val f = logFilter.trim().lowercase()
            if (f.isEmpty()) ctrl.logLines.toList()
            else ctrl.logLines.filter { "${it.type} ${it.payload}".lowercase().contains(f) }
        }
        val listState = rememberLazyListState()
        LaunchedEffect(filtered.size) {
            if (filtered.isNotEmpty()) {
                listState.scrollToItem(filtered.lastIndex)
            }
        }

        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(bottom = 12.dp),
        ) {
            if (filtered.isEmpty()) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "No core logs yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(filtered) { entry ->
                        val lvl = entry.type.uppercase().take(4)
                        val lvlColor = when (entry.type.lowercase()) {
                            "error", "fatal" -> semantic.latencySlow
                            "warning", "warn" -> semantic.latencyMedium
                            "debug" -> MaterialTheme.colorScheme.onSurfaceVariant
                            else -> MaterialTheme.colorScheme.primary
                        }
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = lvl,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = lvlColor,
                                modifier = Modifier.width(42.dp),
                            )
                            Text(
                                text = entry.payload,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectionsPane(
    ctrl: KiteController,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "↓ ${NodeName.formatBytes(ctrl.downloadTotal.toDouble())}   ↑ ${NodeName.formatBytes(ctrl.uploadTotal.toDouble())}",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FilledTonalButton(
                    onClick = { ctrl.closeAllConnections() },
                    enabled = ctrl.isCoreRunning() && ctrl.connections.isNotEmpty(),
                ) {
                    Text("Close All")
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(bottom = 12.dp),
        ) {
            if (ctrl.connections.isEmpty()) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = if (ctrl.isCoreRunning()) "No active connections." else "VPN is disconnected.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn {
                    items(ctrl.connections.take(80), key = { it.id }) { conn ->
                        val via = conn.viaLabel()
                        val meta = buildString {
                            if (via.isNotEmpty()) append("$via · ")
                            append(conn.rule)
                            append(" · ↓${NodeName.formatBytes(conn.download.toDouble())}")
                            append(" ↑${NodeName.formatBytes(conn.upload.toDouble())}")
                        }
                        ListItem(
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            headlineContent = {
                                Text(
                                    text = conn.hostLabel(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            supportingContent = {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            trailingContent = {
                                IconButton(onClick = { ctrl.closeConnection(conn.id) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Close connection")
                                }
                            },
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                        )
                    }
                }
            }
        }
    }
}
