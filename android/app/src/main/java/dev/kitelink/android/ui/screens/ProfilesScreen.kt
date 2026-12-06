package dev.kitelink.android.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.graphics.StrokeCap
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
import dev.kitelink.android.ui.components.KiteSwitch
import dev.kitelink.android.ui.components.OverrideEditorSheet
import dev.kitelink.android.ui.theme.LocalKiteColors
import dev.kitelink.android.util.NodeName

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilesScreen(
    ctrl: KiteController,
    tick: Int,
    openAddImmediately: Boolean,
    onConsumeOpenAdd: () -> Unit,
    onPickYamlFile: () -> Unit,
    onOpenTailnet: () -> Unit,
) {
    @Suppress("UNUSED_EXPRESSION")
    tick

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isExpanded = LocalConfiguration.current.screenWidthDp >= 840
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var section by rememberSaveable { mutableStateOf("proxy") } // "proxy" | "ai"
    var showAddSheet by remember { mutableStateOf(false) }
    var showMagpieSheet by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<Models.ProfileMeta?>(null) }
    var deleteCandidate by remember { mutableStateOf<Models.ProfileMeta?>(null) }
    var overrideTarget by remember { mutableStateOf<Pair<String, String>?>(null) }

    if (openAddImmediately && !showAddSheet) {
        section = "proxy"
        showAddSheet = true
        onConsumeOpenAdd()
    }

    val activeProfile = ctrl.getActiveProfile()
    val magpieConfigured = ctrl.settings.magpie.endpoint.trim().isNotEmpty()

    val copyText: (String, String) -> Unit = { label, value ->
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, value))
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        ctrl.notifyNotice("Copied $label", false)
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            if (isExpanded) {
                TopAppBar(
                    title = {
                        Text(
                            "Profiles",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    },
                    actions = {
                        ProfileSectionSwitch(
                            section = section,
                            onSelect = { next ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                section = next
                                if (next == "ai" && magpieConfigured && ctrl.magpieState == "unconfigured") {
                                    ctrl.probeMagpieGateway()
                                }
                            },
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .width(232.dp),
                        )
                        if (section == "proxy") {
                            IconButton(onClick = { overrideTarget = "global" to "Global Override" }) {
                                Icon(Icons.Rounded.Code, contentDescription = "Global override")
                            }
                            IconButton(onClick = { ctrl.updateAllProfiles() }) {
                                Icon(Icons.Rounded.Sync, contentDescription = "Update all subscriptions")
                            }
                        } else if (magpieConfigured) {
                            IconButton(onClick = { ctrl.probeMagpieGateway() }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Check Magpie gateway")
                            }
                        }
                    },
                )
            } else {
                LargeTopAppBar(
                    title = { Text("Profiles") },
                    actions = {
                        if (section == "proxy") {
                            IconButton(onClick = { overrideTarget = "global" to "Global Override" }) {
                                Icon(Icons.Rounded.Code, contentDescription = "Global override")
                            }
                            IconButton(onClick = { ctrl.updateAllProfiles() }) {
                                Icon(Icons.Rounded.Sync, contentDescription = "Update all subscriptions")
                            }
                        } else if (magpieConfigured) {
                            IconButton(onClick = { ctrl.probeMagpieGateway() }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Check Magpie gateway")
                            }
                        }
                    },
                    scrollBehavior = scrollBehavior,
                )
            }
        },
        floatingActionButton = {
            if (section == "proxy") {
                ExtendedFloatingActionButton(
                    onClick = { showAddSheet = true },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text("Add Profile") },
                )
            }
        },
    ) { innerPadding ->
        if (section == "proxy") {
            LazyVerticalGrid(
                columns = if (isExpanded) GridCells.Adaptive(minSize = 320.dp) else GridCells.Fixed(1),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(
                    start = if (isExpanded) 24.dp else 16.dp,
                    end = if (isExpanded) 24.dp else 16.dp,
                    top = 8.dp,
                    bottom = 96.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (!isExpanded) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "section-switch") {
                        ProfileSectionSwitch(
                            section = section,
                            onSelect = { next ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                section = next
                                if (next == "ai" && magpieConfigured && ctrl.magpieState == "unconfigured") {
                                    ctrl.probeMagpieGateway()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                if (ctrl.profiles.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Surface(
                            shape = MaterialTheme.shapes.extraLarge,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(24.dp)) {
                                Text("No profiles yet", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Tap \"Add Profile\" below to import a Clash / mihomo subscription URL or local YAML file.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                items(ctrl.profiles, key = { it.id }) { prof ->
                    val isActive = activeProfile?.id == prof.id
                    val updating = ctrl.updatingProfileIds.contains(prof.id)
                    ProfileCard(
                        prof = prof,
                        isActive = isActive,
                        updating = updating,
                        onActivate = { ctrl.activateProfile(prof.id) },
                        onUpdate = { ctrl.updateProfile(prof.id) },
                        onEdit = { editingProfile = prof },
                        onOverride = { overrideTarget = prof.id to "Override · ${prof.name}" },
                        onOpenHome = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(prof.homeURL)))
                            }
                        },
                        onDelete = { deleteCandidate = prof },
                    )
                }
            }
        } else {
            AiPlansContent(
                ctrl = ctrl,
                isExpanded = isExpanded,
                innerPadding = innerPadding,
                section = section,
                onSelectSection = { section = it },
                onConfigure = { showMagpieSheet = true },
                onRefresh = { ctrl.probeMagpieGateway() },
                onCopy = copyText,
                onOpenTailnet = onOpenTailnet,
            )
        }
    }

    if (showAddSheet) {
        AddProfileSheet(
            context = context,
            onDismiss = { showAddSheet = false },
            onImportUrl = { url, name ->
                showAddSheet = false
                ctrl.addSubscription(url, name, null)
            },
            onImportFile = {
                showAddSheet = false
                onPickYamlFile()
            },
        )
    }

    if (showMagpieSheet) {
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
        MagpieConfigSheet(
            current = ctrl.settings.magpie,
            suggestions = suggestedEndpoints,
            onDismiss = { showMagpieSheet = false },
            onSave = { updated ->
                showMagpieSheet = false
                ctrl.saveMagpieSettings(updated)
            },
        )
    }

    editingProfile?.let { prof ->
        EditProfileSheet(
            prof = prof,
            onDismiss = { editingProfile = null },
            onSave = { updated ->
                editingProfile = null
                ctrl.saveEditedProfile(updated)
            },
        )
    }

    overrideTarget?.let { (target, title) ->
        OverrideEditorSheet(
            title = title,
            initialYaml = ctrl.readOverride(target),
            onDismiss = { overrideTarget = null },
            onSave = { yaml ->
                ctrl.saveOverride(target, yaml) { ok, _ ->
                    if (ok) overrideTarget = null
                }
            },
        )
    }

    deleteCandidate?.let { prof ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Delete profile?") },
            text = { Text("Remove \"${prof.name}\" and its local YAML and override?") },
            confirmButton = {
                Button(onClick = {
                    ctrl.deleteProfile(prof.id)
                    deleteCandidate = null
                }) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun ProfileSectionSwitch(
    section: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = listOf(
        Triple("proxy", "Proxy", Icons.Rounded.Layers),
        Triple("ai", "AI Plans", Icons.Rounded.AutoAwesome),
    )
    SingleChoiceSegmentedButtonRow(modifier = modifier) {
        items.forEachIndexed { index, (key, label, icon) ->
            SegmentedButton(
                selected = section == key,
                onClick = { onSelect(key) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = items.size),
                icon = {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                label = { Text(label, maxLines = 1, softWrap = false) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiPlansContent(
    ctrl: KiteController,
    isExpanded: Boolean,
    innerPadding: PaddingValues,
    section: String,
    onSelectSection: (String) -> Unit,
    onConfigure: () -> Unit,
    onRefresh: () -> Unit,
    onCopy: (String, String) -> Unit,
    onOpenTailnet: () -> Unit,
) {
    val semantic = LocalKiteColors.current
    val endpoint = ctrl.settings.magpie.endpoint.trim()
    val configured = endpoint.isNotEmpty()
    val state = ctrl.magpieState
    val models = ctrl.magpieModels

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isExpanded) Modifier.widthIn(max = 760.dp) else Modifier)
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = if (isExpanded) 24.dp else 16.dp,
                    vertical = 8.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!isExpanded) {
                ProfileSectionSwitch(
                    section = section,
                    onSelect = onSelectSection,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (!configured) {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "AI Plans · Magpie Gateway",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Unified API hub for personal coding plans",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Text(
                            text = "Connect a local or Tailnet-hosted Magpie gateway to inspect pooled models (Claude, OpenAI, Copilot, GLM, Kimi) and share a single OpenAI/Anthropic endpoint across devices.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Button(onClick = onConfigure) {
                                Text("Connect Gateway")
                            }
                            if (!ctrl.settings.tailscale.enabled) {
                                OutlinedButton(onClick = onOpenTailnet) {
                                    Icon(Icons.Rounded.Hub, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Enable Tailnet")
                                }
                            }
                        }
                    }
                }
            } else {
                val isOnline = state == "online"
                val isChecking = state == "checking"
                val isError = state == "error"

                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = if (isOnline) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    contentColor = if (isOnline) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isOnline) {
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (isChecking) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.2.dp,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Magpie Gateway",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = endpoint,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            val statusColor = when {
                                isOnline -> semantic.latencyFast
                                isError -> semantic.latencySlow
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            val statusLabel = when {
                                isOnline -> "Online"
                                isChecking -> "Checking"
                                isError -> "Offline"
                                else -> "Ready"
                            }
                            Surface(
                                shape = CircleShape,
                                color = statusColor.copy(alpha = 0.14f),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(statusColor),
                                    )
                                    Text(
                                        text = statusLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = statusColor,
                                    )
                                }
                            }
                        }

                        if (isError && ctrl.magpieError.isNotEmpty()) {
                            Text(
                                text = ctrl.magpieError + if (endpoint.contains(".ts.net") && !ctrl.settings.tailscale.enabled) {
                                    " — enable Tailnet to reach .ts.net endpoints."
                                } else {
                                    ""
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = onRefresh, enabled = !isChecking) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Probe")
                            }
                            FilledTonalButton(onClick = { onCopy("Magpie URL", endpoint) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copy URL")
                            }
                            OutlinedButton(onClick = onConfigure) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Edit")
                            }
                        }
                    }
                }

                if (models.isNotEmpty()) {
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Pooled Models",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                ) {
                                    Text(
                                        text = "${models.size}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                Text(
                                    text = "Tap to copy",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                models.forEach { modelId ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onCopy("Model ID", modelId) },
                                    ) {
                                        Text(
                                            text = modelId,
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun MagpieConfigSheet(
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
                    TextButton(onClick = {
                        onSave(Models.MagpieSettings())
                    }) {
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

@Composable
private fun ProfileCard(
    prof: Models.ProfileMeta,
    isActive: Boolean,
    updating: Boolean,
    onActivate: () -> Unit,
    onUpdate: () -> Unit,
    onEdit: () -> Unit,
    onOverride: () -> Unit,
    onOpenHome: () -> Unit,
    onDelete: () -> Unit,
) {
    val bg = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
    val fg = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    val subFg = fg.copy(alpha = 0.76f)

    Surface(
        onClick = { if (!isActive) onActivate() },
        shape = MaterialTheme.shapes.large,
        color = bg,
        border = if (isActive) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                RadioButton(
                    selected = isActive,
                    onClick = { if (!isActive) onActivate() },
                )
                Spacer(Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = prof.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = buildString {
                        if (prof.updatedAt.isNotEmpty()) append("Updated ${NodeName.relativeTime(prof.updatedAt)}")
                        if (prof.isRemote() && prof.updateIntervalHours > 0) {
                            if (isNotEmpty()) append(" · ")
                            append("every ${prof.updateIntervalHours}h")
                        }
                        if (!prof.isRemote()) {
                            if (isNotEmpty()) append(" · ")
                            append("Local file")
                        }
                    }
                    if (meta.isNotEmpty()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = subFg,
                        )
                    }
                }
                if (updating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                    )
                }
            }

            if (prof.usage != null && prof.usage.total > 0) {
                val used = prof.usage.upload + prof.usage.download
                val progress = (used.toFloat() / prof.usage.total.toFloat()).coerceIn(0f, 1f)
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    strokeCap = StrokeCap.Round,
                    color = if (progress > 0.9f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    trackColor = fg.copy(alpha = 0.14f),
                )
                Spacer(Modifier.height(6.dp))
                val quotaText = buildString {
                    append("${NodeName.formatBytes(used.toDouble())} / ${NodeName.formatBytes(prof.usage.total.toDouble())}")
                    if (!prof.usage.expire.isNullOrEmpty()) {
                        append("  ·  exp ${NodeName.shortDate(prof.usage.expire)}")
                    }
                }
                Text(
                    text = quotaText,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = subFg,
                )
            }

            if (prof.lastError.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = prof.lastError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (prof.isRemote()) {
                    FilledTonalIconButton(onClick = onUpdate, enabled = !updating) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Update")
                    }
                }
                FilledTonalIconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit")
                }
                FilledTonalIconButton(onClick = onOverride) {
                    Icon(Icons.Rounded.Code, contentDescription = "Override")
                }
                if (prof.homeURL.isNotEmpty()) {
                    FilledTonalIconButton(onClick = onOpenHome) {
                        Icon(Icons.Rounded.OpenInBrowser, contentDescription = "Provider panel")
                    }
                }
                Spacer(Modifier.weight(1f))
                FilledTonalIconButton(
                    onClick = onDelete,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddProfileSheet(
    context: Context,
    onDismiss: () -> Unit,
    onImportUrl: (String, String) -> Unit,
    onImportFile: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialClip = remember {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val text = cm?.primaryClip?.getItemAt(0)?.text?.toString()?.trim().orEmpty()
            if (text.startsWith("http://") || text.startsWith("https://")) text else ""
        }.getOrDefault("")
    }
    var url by remember { mutableStateOf(initialClip) }
    var name by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Add Profile", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("Subscription URL") },
                placeholder = { Text("https://…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onImportFile,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Local YAML")
                }
                Button(
                    onClick = { onImportUrl(url.trim(), name.trim()) },
                    enabled = url.trim().isNotEmpty(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Import URL")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditProfileSheet(
    prof: Models.ProfileMeta,
    onDismiss: () -> Unit,
    onSave: (Models.ProfileMeta) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(prof.id) { mutableStateOf(prof.name) }
    var url by remember(prof.id) { mutableStateOf(prof.url) }
    var interval by remember(prof.id) { mutableStateOf(prof.updateIntervalHours.toString()) }
    var ua by remember(prof.id) { mutableStateOf(prof.userAgent) }
    var autoUpdate by remember(prof.id) { mutableStateOf(prof.autoUpdate) }
    var throughProxy by remember(prof.id) { mutableStateOf(prof.updateThroughProxy) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Edit Profile", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Profile Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
            )
            if (prof.isRemote()) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Subscription URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = interval,
                        onValueChange = { interval = it },
                        label = { Text("Refresh (h)") },
                        singleLine = true,
                        modifier = Modifier.weight(0.45f),
                        shape = MaterialTheme.shapes.medium,
                    )
                    OutlinedTextField(
                        value = ua,
                        onValueChange = { ua = it },
                        label = { Text("Custom UA") },
                        singleLine = true,
                        modifier = Modifier.weight(0.55f),
                        shape = MaterialTheme.shapes.medium,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Update automatically", style = MaterialTheme.typography.bodyLarge)
                    KiteSwitch(checked = autoUpdate, onCheckedChange = { autoUpdate = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Fetch through running proxy", style = MaterialTheme.typography.bodyLarge)
                    KiteSwitch(checked = throughProxy, onCheckedChange = { throughProxy = it })
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(onClick = {
                    val copy = Models.ProfileMeta.fromJson(prof.toJson())
                    if (name.trim().isNotEmpty()) copy.name = name.trim()
                    if (prof.isRemote()) {
                        copy.url = url.trim()
                        copy.userAgent = ua.trim()
                        copy.autoUpdate = autoUpdate
                        copy.updateThroughProxy = throughProxy
                        interval.trim().toIntOrNull()?.takeIf { it > 0 }?.let { copy.updateIntervalHours = it }
                    }
                    onSave(copy)
                }) {
                    Text("Save")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
