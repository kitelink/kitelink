package dev.kitelink.android.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.kitelink.android.core.KiteController
import dev.kitelink.android.model.Models
import dev.kitelink.android.ui.components.KiteSwitch
import dev.kitelink.android.ui.components.OverrideEditorSheet
import dev.kitelink.android.util.NodeName

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilesScreen(
    ctrl: KiteController,
    tick: Int,
    openAddImmediately: Boolean,
    onConsumeOpenAdd: () -> Unit,
    onPickYamlFile: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    @Suppress("UNUSED_EXPRESSION")
    tick

    val context = LocalContext.current
    val config = LocalConfiguration.current
    val isCompactHeight = config.screenHeightDp < 560
    val isExpanded = config.screenWidthDp >= 840 || (config.screenWidthDp >= 600 && isCompactHeight)
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var showAddSheet by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<Models.ProfileMeta?>(null) }
    var deleteCandidate by remember { mutableStateOf<Models.ProfileMeta?>(null) }
    var overrideTarget by remember { mutableStateOf<Pair<String, String>?>(null) }

    if (openAddImmediately && !showAddSheet) {
        showAddSheet = true
        onConsumeOpenAdd()
    }

    val activeProfile = ctrl.getActiveProfile()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            val navIcon: @Composable () -> Unit = {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            }
            if (isExpanded) {
                TopAppBar(
                    title = {
                        Text(
                            "Proxy Profiles",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    },
                    navigationIcon = navIcon,
                    actions = {
                        IconButton(onClick = { overrideTarget = "global" to "Global Override" }) {
                            Icon(Icons.Rounded.Code, contentDescription = "Global override")
                        }
                        IconButton(onClick = { ctrl.updateAllProfiles() }) {
                            Icon(Icons.Rounded.Sync, contentDescription = "Update all subscriptions")
                        }
                    },
                )
            } else {
                LargeTopAppBar(
                    title = { Text("Proxy Profiles") },
                    navigationIcon = navIcon,
                    actions = {
                        IconButton(onClick = { overrideTarget = "global" to "Global Override" }) {
                            Icon(Icons.Rounded.Code, contentDescription = "Global override")
                        }
                        IconButton(onClick = { ctrl.updateAllProfiles() }) {
                            Icon(Icons.Rounded.Sync, contentDescription = "Update all subscriptions")
                        }
                    },
                    scrollBehavior = scrollBehavior,
                )
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddSheet = true },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Add Profile") },
            )
        },
    ) { innerPadding ->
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
