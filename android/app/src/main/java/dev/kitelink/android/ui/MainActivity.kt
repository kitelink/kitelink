package dev.kitelink.android.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Public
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
import dev.kitelink.android.ui.screens.AiPlansScreen
import dev.kitelink.android.ui.screens.ConsoleScreen
import dev.kitelink.android.ui.screens.NodesScreen
import dev.kitelink.android.ui.screens.ProfilesScreen
import dev.kitelink.android.ui.screens.SettingsScreen
import dev.kitelink.android.ui.screens.TailnetScreen
import dev.kitelink.android.ui.theme.KiteLinkTheme
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

/**
 * Primary top-level destinations: the three peer personal-web connectivity utilities.
 * Domain-specific views (Proxy Profiles, Proxy Settings, Console) live cleanly inside their utility.
 */
private enum class KiteUtility(
    val key: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    PROXY("nodes", "Proxy", Icons.Rounded.Public, Icons.Outlined.Public),
    TAILNET("tailnet", "Tailnet", Icons.Rounded.Hub, Icons.Outlined.Hub),
    AI_PLANS("ai_plans", "AI Plans", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
}

private enum class SubScreen {
    NONE,
    PROXY_PROFILES,
    PROXY_SETTINGS,
    CONSOLE,
}

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_AUTO_START_VPN = "auto_start_vpn"
    }

    private lateinit var ctrl: KiteController
    private var activeTabKey = "nodes"
    private var gamepadHandler: ((Int) -> Boolean)? = null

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
                    onRegisterGamepadHandler = { handler -> gamepadHandler = handler },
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

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            if (gamepadHandler?.invoke(event.keyCode) == true) return true
        }
        return super.dispatchKeyEvent(event)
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
    onRegisterGamepadHandler: (((Int) -> Boolean)?) -> Unit,
) {
    var currentUtility by rememberSaveable { mutableStateOf(KiteUtility.PROXY) }
    var subScreen by rememberSaveable { mutableStateOf(SubScreen.NONE) }
    var consoleInitialFilter by rememberSaveable { mutableStateOf("") }
    var openAddProfileFlag by rememberSaveable { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    BackHandler(enabled = subScreen != SubScreen.NONE) {
        subScreen = SubScreen.NONE
    }

    // Handheld controller support (Retroid Pocket Duo Lite / AYN Thor):
    // L1/R1 switch top-level utility domains (Proxy <-> Tailnet <-> AI Plans); B pops sub-screens.
    DisposableEffect(Unit) {
        val utilities = KiteUtility.entries
        onRegisterGamepadHandler { keyCode ->
            when (keyCode) {
                KeyEvent.KEYCODE_BUTTON_L1 -> {
                    val idx = (utilities.indexOf(currentUtility) - 1 + utilities.size) % utilities.size
                    currentUtility = utilities[idx]
                    subScreen = SubScreen.NONE
                    true
                }
                KeyEvent.KEYCODE_BUTTON_R1 -> {
                    val idx = (utilities.indexOf(currentUtility) + 1) % utilities.size
                    currentUtility = utilities[idx]
                    subScreen = SubScreen.NONE
                    true
                }
                KeyEvent.KEYCODE_BUTTON_B -> {
                    if (subScreen != SubScreen.NONE) {
                        subScreen = SubScreen.NONE
                        true
                    } else {
                        false
                    }
                }
                else -> false
            }
        }
        onDispose { onRegisterGamepadHandler(null) }
    }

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

    LaunchedEffect(currentUtility, subScreen) {
        val tabKey = when (subScreen) {
            SubScreen.CONSOLE -> "console"
            SubScreen.PROXY_PROFILES -> "profiles"
            SubScreen.PROXY_SETTINGS -> "settings"
            SubScreen.NONE -> currentUtility.key
        }
        onTabChanged(tabKey)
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
                KiteUtility.entries.forEach { utility ->
                    val selected = utility == currentUtility
                    item(
                        selected = selected,
                        onClick = {
                            currentUtility = utility
                            subScreen = SubScreen.NONE
                        },
                        icon = {
                            Icon(
                                imageVector = if (selected) utility.selectedIcon else utility.unselectedIcon,
                                contentDescription = utility.label,
                            )
                        },
                        label = { Text(utility.label) },
                    )
                }
            },
        ) {
            when (subScreen) {
                SubScreen.PROXY_PROFILES -> ProfilesScreen(
                    ctrl = ctrl,
                    tick = tick,
                    openAddImmediately = openAddProfileFlag,
                    onConsumeOpenAdd = { openAddProfileFlag = false },
                    onPickYamlFile = onPickYamlFile,
                    onBack = { subScreen = SubScreen.NONE },
                )
                SubScreen.PROXY_SETTINGS -> SettingsScreen(
                    ctrl = ctrl,
                    tick = tick,
                    onBack = { subScreen = SubScreen.NONE },
                )
                SubScreen.CONSOLE -> ConsoleScreen(
                    ctrl = ctrl,
                    tick = tick,
                    initialFilter = consoleInitialFilter,
                    onBack = { subScreen = SubScreen.NONE },
                )
                SubScreen.NONE -> when (currentUtility) {
                    KiteUtility.PROXY -> NodesScreen(
                        ctrl = ctrl,
                        tick = tick,
                        onToggleVpn = onToggleVpn,
                        onOpenProfiles = { subScreen = SubScreen.PROXY_PROFILES },
                        onOpenTailnet = {
                            currentUtility = KiteUtility.TAILNET
                            subScreen = SubScreen.NONE
                        },
                        onOpenConsole = {
                            consoleInitialFilter = ""
                            subScreen = SubScreen.CONSOLE
                        },
                        onOpenSettings = { subScreen = SubScreen.PROXY_SETTINGS },
                        onAddSubscription = {
                            openAddProfileFlag = true
                            subScreen = SubScreen.PROXY_PROFILES
                        },
                    )
                    KiteUtility.TAILNET -> TailnetScreen(
                        ctrl = ctrl,
                        tick = tick,
                        onToggleVpn = onToggleVpn,
                        onOpenConsole = {
                            consoleInitialFilter = "Tailscale"
                            subScreen = SubScreen.CONSOLE
                        },
                    )
                    KiteUtility.AI_PLANS -> AiPlansScreen(
                        ctrl = ctrl,
                        tick = tick,
                        onOpenTailnet = {
                            currentUtility = KiteUtility.TAILNET
                            subScreen = SubScreen.NONE
                        },
                    )
                }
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
