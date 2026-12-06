package dev.kitelink.android.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import dev.kitelink.android.KiteApp
import dev.kitelink.android.core.KiteController
import dev.kitelink.android.ui.screens.ConsoleScreen
import dev.kitelink.android.ui.screens.NodesScreen
import dev.kitelink.android.ui.screens.ProfilesScreen
import dev.kitelink.android.ui.screens.SettingsScreen
import dev.kitelink.android.ui.screens.TailnetScreen
import dev.kitelink.android.ui.theme.KiteLinkTheme
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

private enum class KiteDestination(
    val key: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    NODES("nodes", "Nodes", Icons.Rounded.Public, Icons.Outlined.Public),
    TAILNET("tailnet", "Tailnet", Icons.Rounded.Hub, Icons.Outlined.Hub),
    PROFILES("profiles", "Profiles", Icons.Rounded.Layers, Icons.Outlined.Layers),
    CONSOLE("console", "Console", Icons.Rounded.Terminal, Icons.Outlined.Terminal),
    SETTINGS("settings", "Settings", Icons.Rounded.Tune, Icons.Outlined.Tune),
}

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_AUTO_START_VPN = "auto_start_vpn"
    }

    private lateinit var ctrl: KiteController
    private var activeTabKey = "nodes"

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            ctrl.startVpn()
        } else {
            ctrl.notifyNotice("VPN permission denied.", true)
        }
    }

    private val yamlPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) importPickedYaml(uri)
    }

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* optional notification permission */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ctrl = KiteApp.get().controller

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        handleIncomingIntent(intent)

        setContent {
            KiteLinkTheme {
                KiteLinkRoot(
                    ctrl = ctrl,
                    onTabChanged = { tab ->
                        activeTabKey = tab
                        ctrl.setUiState(true, tab)
                    },
                    onToggleVpn = { toggleVpnFlow() },
                    onPickYamlFile = { yamlPickerLauncher.launch(arrayOf("*/*")) },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        ctrl.setUiState(true, activeTabKey)
    }

    override fun onPause() {
        super.onPause()
        ctrl.setUiState(false, activeTabKey)
    }

    private fun toggleVpnFlow() {
        if (ctrl.isCoreRunning() || ctrl.coreState == "starting") {
            ctrl.stopVpn()
            return
        }
        val prep = VpnService.prepare(this)
        if (prep != null) {
            vpnPermissionLauncher.launch(prep)
        } else {
            ctrl.startVpn()
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(EXTRA_AUTO_START_VPN, false)) {
            intent.removeExtra(EXTRA_AUTO_START_VPN)
            if (!ctrl.isCoreRunning()) toggleVpnFlow()
            return
        }
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val uri = intent.data ?: return
                val scheme = uri.scheme?.lowercase().orEmpty()
                if (scheme in listOf("clash", "clashmeta", "kitelink")) {
                    val link = uri.getQueryParameter("url")?.trim().orEmpty()
                    val name = uri.getQueryParameter("name")?.trim().orEmpty()
                    if (link.isNotEmpty()) ctrl.addSubscription(link, name, null)
                }
            }
            Intent.ACTION_SEND -> {
                val shared = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
                if (shared.startsWith("http://") || shared.startsWith("https://")) {
                    ctrl.addSubscription(shared, "", null)
                }
            }
        }
    }

    private fun importPickedYaml(uri: Uri) {
        runCatching {
            val bytes = contentResolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                input.copyTo(out)
                out.toByteArray()
            } ?: return
            val text = String(bytes, StandardCharsets.UTF_8)
            var name = "Profile"
            contentResolver.query(uri, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) name = c.getString(idx)
                }
            }
            for (ext in listOf(".yaml", ".yml", ".txt")) {
                if (name.lowercase().endsWith(ext)) {
                    name = name.dropLast(ext.length)
                    break
                }
            }
            ctrl.addProfileYamlContent(name, text, null)
        }.onFailure { e ->
            ctrl.notifyNotice("Failed to read file: ${e.message}", true)
        }
    }
}

@Composable
private fun KiteLinkRoot(
    ctrl: KiteController,
    onTabChanged: (String) -> Unit,
    onToggleVpn: () -> Unit,
    onPickYamlFile: () -> Unit,
) {
    var currentDestination by rememberSaveable { mutableStateOf(KiteDestination.NODES) }
    var openAddProfileFlag by rememberSaveable { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    DisposableEffect(ctrl) {
        val listener = object : KiteController.Listener {
            override fun onStateChanged() {
                tick++
            }

            override fun onNotice(message: String, isError: Boolean) {
                scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        message = message,
                        duration = if (isError) SnackbarDuration.Long else SnackbarDuration.Short,
                    )
                }
            }
        }
        ctrl.addListener(listener)
        onDispose { ctrl.removeListener(listener) }
    }

    LaunchedEffect(currentDestination) {
        onTabChanged(currentDestination.key)
    }

    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val navLayoutType = if (screenWidthDp >= 600) {
        NavigationSuiteType.NavigationRail
    } else {
        NavigationSuiteType.NavigationBar
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavigationSuiteScaffold(
            layoutType = navLayoutType,
            navigationSuiteItems = {
                KiteDestination.entries.forEach { dest ->
                    val selected = dest == currentDestination
                    item(
                        selected = selected,
                        onClick = { currentDestination = dest },
                        icon = {
                            Icon(
                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = dest.label,
                            )
                        },
                        label = { Text(dest.label) },
                    )
                }
            },
        ) {
            when (currentDestination) {
                KiteDestination.NODES -> NodesScreen(
                    ctrl = ctrl,
                    tick = tick,
                    onToggleVpn = onToggleVpn,
                    onOpenProfiles = { currentDestination = KiteDestination.PROFILES },
                    onOpenTailnet = { currentDestination = KiteDestination.TAILNET },
                    onAddSubscription = {
                        openAddProfileFlag = true
                        currentDestination = KiteDestination.PROFILES
                    },
                )
                KiteDestination.TAILNET -> TailnetScreen(
                    ctrl = ctrl,
                    tick = tick,
                    onToggleVpn = onToggleVpn,
                )
                KiteDestination.PROFILES -> ProfilesScreen(
                    ctrl = ctrl,
                    tick = tick,
                    openAddImmediately = openAddProfileFlag,
                    onConsumeOpenAdd = { openAddProfileFlag = false },
                    onPickYamlFile = onPickYamlFile,
                    onOpenTailnet = { currentDestination = KiteDestination.TAILNET },
                )
                KiteDestination.CONSOLE -> ConsoleScreen(
                    ctrl = ctrl,
                    tick = tick,
                )
                KiteDestination.SETTINGS -> SettingsScreen(
                    ctrl = ctrl,
                    tick = tick,
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (screenWidthDp >= 600) 24.dp else 84.dp, start = 16.dp, end = 16.dp),
        )
    }
}
