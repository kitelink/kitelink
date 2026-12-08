package dev.kitelink.android.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AssistChip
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import dev.kitelink.android.ui.components.SectionTitle
import dev.kitelink.android.ui.theme.LocalKiteColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiPlansScreen(
    ctrl: KiteController,
    tick: Int,
    onOpenTailnet: () -> Unit,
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

    var query by rememberSaveable { mutableStateOf("") }
    var showConfigSheet by remember { mutableStateOf(false) }

    val endpoint = ctrl.settings.magpie.endpoint.trim()
    val configured = endpoint.isNotEmpty()
    val state = ctrl.magpieState
    val baseUrl = endpoint.trimEnd('/')

    LaunchedEffect(configured) {
        if (configured && ctrl.magpieState == "unconfigured") {
            ctrl.probeMagpieGateway()
        }
    }

    val filteredModels = remember(tick, query) {
        val f = query.trim().lowercase()
        ctrl.magpieModels
            .filter { id -> f.isEmpty() || id.lowercase().contains(f) || modelFamily(id).lowercase().contains(f) }
            .sortedBy { it.lowercase() }
    }

    val copyText: (String, String) -> Unit = { label, value ->
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, value))
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        ctrl.notifyNotice("Copied $label", false)
    }

    val gatewaySettingsGroup: @Composable () -> Unit = {
        val itemColors = ListItemDefaults.colors(containerColor = Color.Transparent)
        val hasKey = ctrl.settings.magpie.apiKey.trim().isNotEmpty()
        val isTsEndpoint = endpoint.contains(".ts.net")

        ExpressiveSettingsGroup(
            items = buildList {
                add {
                    ListItem(
                        headlineContent = { Text("Gateway & Auth") },
                        supportingContent = {
                            Text(
                                text = if (!configured) "Not configured"
                                else (if (hasKey) "API Key set · " else "No key · ") + endpoint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingContent = { Icon(Icons.Rounded.Key, contentDescription = null) },
                        trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
                        colors = itemColors,
                        modifier = Modifier.clickable { showConfigSheet = true },
                    )
                }
                if (configured) {
                    add {
                        val openaiBase = "$baseUrl/v1"
                        ListItem(
                            headlineContent = { Text("OpenAI Base URL") },
                            supportingContent = {
                                Text(
                                    text = openaiBase,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontFamily = FontFamily.Monospace,
                                )
                            },
                            leadingContent = { Icon(Icons.Rounded.Link, contentDescription = null) },
                            trailingContent = {
                                Icon(
                                    Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy",
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            colors = itemColors,
                            modifier = Modifier.clickable { copyText("OpenAI Base URL", openaiBase) },
                        )
                    }
                    add {
                        ListItem(
                            headlineContent = { Text("Anthropic Base URL") },
                            supportingContent = {
                                Text(
                                    text = baseUrl,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontFamily = FontFamily.Monospace,
                                )
                            },
                            leadingContent = { Icon(Icons.Rounded.Link, contentDescription = null) },
                            trailingContent = {
                                Icon(
                                    Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy",
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            colors = itemColors,
                            modifier = Modifier.clickable { copyText("Anthropic Base URL", baseUrl) },
                        )
                    }
                }
                add {
                    val tsActive = ctrl.settings.tailscale.enabled && ctrl.isCoreRunning() && ctrl.tailscaleState == "connected"
                    ListItem(
                        headlineContent = { Text("Tailnet Transport") },
                        supportingContent = {
                            Text(
                                when {
                                    tsActive -> "Connected · *.ts.net gateways reachable"
                                    isTsEndpoint && !ctrl.settings.tailscale.enabled -> "Enable Tailnet to reach .ts.net gateway"
                                    ctrl.settings.tailscale.enabled -> "Tailnet enabled (${ctrl.tailscaleState})"
                                    else -> "Optional: reach desktop Magpie over Tailnet"
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingContent = { Icon(Icons.Rounded.Hub, contentDescription = null) },
                        trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
                        colors = itemColors,
                        modifier = Modifier.clickable(onClick = onOpenTailnet),
                    )
                }
            },
        )
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "AI Plans",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.width(10.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                text = "Magpie",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                },
                actions = {
                    if (configured) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                ctrl.probeMagpieGateway()
                            },
                            enabled = state != "checking",
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Probe gateway")
                        }
                    }
                    IconButton(onClick = { showConfigSheet = true }) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Gateway settings")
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
                // Left Pane: Gateway Hero + Scoped Gateway Settings
                LazyColumn(
                    modifier = Modifier
                        .width(sidebarWidth)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                ) {
                    item(key = "hero") {
                        GatewayHeroCard(
                            configured = configured,
                            endpoint = endpoint,
                            state = state,
                            error = ctrl.magpieError,
                            modelCount = ctrl.magpieModels.size,
                            onConfigure = { showConfigSheet = true },
                            onProbe = { ctrl.probeMagpieGateway() },
                        )
                    }
                    item(key = "settings") {
                        Column {
                            Text(
                                text = "Gateway Settings",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
                            )
                            gatewaySettingsGroup()
                        }
                    }
                }

                // Right Pane: Pooled Models Workspace
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    if (!configured) {
                        AiPlansEmptyWorkspace(
                            tailscaleEnabled = ctrl.settings.tailscale.enabled,
                            onConfigure = { showConfigSheet = true },
                            onOpenTailnet = onOpenTailnet,
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Models",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = "${filteredModels.size}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            FilledTonalButton(
                                onClick = { ctrl.probeMagpieGateway() },
                                enabled = state != "checking",
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                if (state == "checking") {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Refresh", maxLines = 1, softWrap = false)
                            }
                        }

                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text("Filter models by ID or provider… · Tap to copy") },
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
                                .padding(bottom = 12.dp),
                        )

                        if (filteredModels.isEmpty()) {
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
                                        text = when {
                                            query.isNotEmpty() -> "No matching models"
                                            state == "checking" -> "Probing Magpie gateway…"
                                            state == "error" -> "Gateway unreachable"
                                            else -> "No models returned"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = when {
                                            query.isNotEmpty() -> "Try a different keyword."
                                            state == "error" && ctrl.magpieError.isNotEmpty() -> ctrl.magpieError
                                            else -> "Ensure Magpie is running and exposing /v1/models on $endpoint."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 210.dp),
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 12.dp),
                            ) {
                                items(filteredModels, key = { it }) { modelId ->
                                    ModelCard(
                                        modelId = modelId,
                                        onCopy = { copyText("Model ID", modelId) },
                                    )
                                }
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
                    GatewayHeroCard(
                        configured = configured,
                        endpoint = endpoint,
                        state = state,
                        error = ctrl.magpieError,
                        modelCount = ctrl.magpieModels.size,
                        onConfigure = { showConfigSheet = true },
                        onProbe = { ctrl.probeMagpieGateway() },
                    )
                }

                if (configured && ctrl.magpieModels.isNotEmpty()) {
                    item(key = "models-header") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Pooled Models (${filteredModels.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                            if (ctrl.magpieModels.size > 5) {
                                OutlinedTextField(
                                    value = query,
                                    onValueChange = { query = it },
                                    placeholder = { Text("Filter models…") },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    singleLine = true,
                                    shape = CircleShape,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                    items(filteredModels.size, key = { idx -> filteredModels[idx] }) { idx ->
                        val id = filteredModels[idx]
                        ModelCard(
                            modelId = id,
                            onCopy = { copyText("Model ID", id) },
                        )
                    }
                }

                item(key = "settings") {
                    Column {
                        SectionTitle("Gateway Settings", modifier = Modifier.padding(start = 0.dp))
                        gatewaySettingsGroup()
                    }
                }
            }
        }
    }

    if (showConfigSheet) {
        val suggestedEndpoints = remember(tick) {
            val list = mutableListOf<Pair<String, String>>()
            ctrl.tailnetSnapshot.peers
                .filter { it.online && it.dnsName.isNotEmpty() && it.os.lowercase() in listOf("linux", "macos", "darwin", "windows") }
                .take(3)
                .forEach { p ->
                    val host = p.dnsName.trimEnd('.')
                    list.add(p.hostName to "http://$host:3425")
                }
            list.add("Localhost" to "http://127.0.0.1:3425")
            list
        }
        AiGatewayConfigSheet(
            current = ctrl.settings.magpie,
            suggestions = suggestedEndpoints,
            onDismiss = { showConfigSheet = false },
            onSave = { updated ->
                showConfigSheet = false
                ctrl.saveMagpieSettings(updated)
            },
        )
    }
}

@Composable
private fun GatewayHeroCard(
    configured: Boolean,
    endpoint: String,
    state: String,
    error: String,
    modelCount: Int,
    onConfigure: () -> Unit,
    onProbe: () -> Unit,
) {
    val isOnline = configured && state == "online"
    val isChecking = configured && state == "checking"
    val isError = configured && state == "error"

    val containerColor by animateColorAsState(
        targetValue = when {
            isOnline -> MaterialTheme.colorScheme.primaryContainer
            isError -> MaterialTheme.colorScheme.errorContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "aiHeroBg",
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            isOnline -> MaterialTheme.colorScheme.onPrimaryContainer
            isError -> MaterialTheme.colorScheme.onErrorContainer
            else -> MaterialTheme.colorScheme.onSurface
        },
        label = "aiHeroFg",
    )

    val subtitle = when {
        !configured -> "Not connected"
        isOnline -> "Online · $modelCount models"
        isChecking -> "Probing /v1/models…"
        isError -> error.ifEmpty { "Gateway offline" }
        else -> endpoint
    }

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .clickable { if (configured) onProbe() else onConfigure() },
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
                    color = if (isOnline) {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isChecking) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.4.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = if (isOnline) MaterialTheme.colorScheme.primary else contentColor.copy(alpha = 0.72f),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                val semantic = LocalKiteColors.current
                val dotColor = when {
                    isOnline -> semantic.latencyFast
                    isError -> semantic.latencySlow
                    else -> contentColor.copy(alpha = 0.35f)
                }
                Surface(
                    shape = CircleShape,
                    color = contentColor.copy(alpha = 0.08f),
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
                            text = when {
                                isOnline -> "Online"
                                isChecking -> "Checking"
                                isError -> "Offline"
                                configured -> "Ready"
                                else -> "Setup"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = contentColor.copy(alpha = 0.88f),
                        )
                    }
                }
            }

            Column {
                Text(
                    text = if (configured) "Magpie Gateway" else "Connect AI Plans",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.80f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiPlansEmptyWorkspace(
    tailscaleEnabled: Boolean,
    onConfigure: () -> Unit,
    onOpenTailnet: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(64.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
                Text(
                    text = "Magpie Coding Plan Hub",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Connect a local or Tailnet-hosted Magpie gateway to unify Claude, OpenAI, Copilot, GLM & Kimi subscriptions behind one endpoint.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(onClick = onConfigure) {
                        Text("Connect Gateway", maxLines = 1, softWrap = false)
                    }
                    if (!tailscaleEnabled) {
                        OutlinedButton(onClick = onOpenTailnet) {
                            Icon(Icons.Rounded.Hub, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Enable Tailnet", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelCard(
    modelId: String,
    onCopy: () -> Unit,
) {
    val family = remember(modelId) { modelFamily(modelId) }
    val shape = RoundedCornerShape(18.dp)

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onCopy),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = modelId,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace),
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        text = family,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Copy model ID",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AiGatewayConfigSheet(
    current: Models.MagpieSettings,
    suggestions: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onSave: (Models.MagpieSettings) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var endpoint by remember { mutableStateOf(current.endpoint) }
    var apiKey by remember { mutableStateOf(current.apiKey) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Magpie Gateway", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "Point to a Magpie server running on your desktop over Tailnet (*.ts.net:3425) or locally.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = endpoint,
                onValueChange = { endpoint = it },
                label = { Text("Gateway Endpoint URL") },
                placeholder = { Text("http://desktop.tailnet.ts.net:3425") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
            )

            if (suggestions.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    suggestions.forEach { (label, url) ->
                        AssistChip(
                            onClick = { endpoint = url },
                            label = { Text(label, maxLines = 1) },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = { Text("API Key (optional)") },
                placeholder = { Text("Bearer token if auth is enabled") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (current.endpoint.isNotEmpty()) {
                    TextButton(onClick = { onSave(Models.MagpieSettings()) }) {
                        Text("Disconnect", color = MaterialTheme.colorScheme.error)
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                Row {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val next = Models.MagpieSettings().apply {
                                this.enabled = endpoint.trim().isNotEmpty()
                                this.endpoint = endpoint.trim()
                                this.apiKey = apiKey.trim()
                            }
                            onSave(next)
                        },
                        enabled = endpoint.trim().isNotEmpty(),
                    ) {
                        Text("Save & Probe")
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

private fun modelFamily(id: String): String {
    val s = id.lowercase()
    return when {
        "claude" in s -> "Claude"
        "gpt" in s || "o1" in s || "o3" in s || "o4" in s || "codex" in s -> "OpenAI"
        "gemini" in s -> "Gemini"
        "glm" in s -> "GLM"
        "kimi" in s || "moonshot" in s -> "Kimi"
        "deepseek" in s -> "DeepSeek"
        "qwen" in s -> "Qwen"
        else -> "Model"
    }
}
