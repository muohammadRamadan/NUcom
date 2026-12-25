package com.example

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.MainTab
import com.example.model.ThemeMode
import com.example.ui.components.RebootFlowDialog
import com.example.ui.components.RouterSettingsDialog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DevicesScreen
import com.example.ui.screens.RouterWebConsoleScreen
import com.example.ui.screens.WifiSettingsScreen
import com.example.ui.theme.NuComTheme
import com.example.viewmodel.RouterViewModel

private const val PERMISSION_ACCESS_LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"

private fun hasLocalNetworkAccess(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= 37) {
        ContextCompat.checkSelfPermission(context, PERMISSION_ACCESS_LOCAL_NETWORK) ==
            PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: RouterViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            val darkTheme = when (uiState.settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            NuComTheme(darkTheme = darkTheme) {
                NuComAppRoot(viewModel = viewModel)
            }
        }
    }
}

private data class NavDestination(
    val tab: MainTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val navDestinations = listOf(
    NavDestination(
        tab = MainTab.DASHBOARD,
        labelRes = R.string.nav_dashboard,
        selectedIcon = Icons.Rounded.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_dashboard"
    ),
    NavDestination(
        tab = MainTab.WIFI,
        labelRes = R.string.nav_wifi,
        selectedIcon = Icons.Rounded.Wifi,
        unselectedIcon = Icons.Outlined.Wifi,
        testTag = "nav_wifi"
    ),
    NavDestination(
        tab = MainTab.DEVICES,
        labelRes = R.string.nav_devices,
        selectedIcon = Icons.Rounded.Devices,
        unselectedIcon = Icons.Outlined.Devices,
        testTag = "nav_devices"
    ),
    NavDestination(
        tab = MainTab.CONSOLE,
        labelRes = R.string.nav_console,
        selectedIcon = Icons.Rounded.Language,
        unselectedIcon = Icons.Outlined.Language,
        testTag = "nav_console"
    )
)

@Composable
private fun NuComAppRoot(viewModel: RouterViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showSettingsDialog by remember { mutableStateOf(false) }

    var hasLocalNetPermission by remember { mutableStateOf(hasLocalNetworkAccess(context)) }
    var askedOnce by remember { mutableStateOf(false) }

    val localNetPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasLocalNetPermission = granted || hasLocalNetworkAccess(context)
        if (hasLocalNetPermission) {
            viewModel.refreshRouterStatus()
        }
    }

    val openAppSettings: () -> Unit = {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )
        runCatching { context.startActivity(intent) }
    }

    // Re-check permission whenever user returns from system App Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val nowGranted = hasLocalNetworkAccess(context)
                if (nowGranted && !hasLocalNetPermission) {
                    hasLocalNetPermission = true
                    viewModel.refreshRouterStatus()
                } else {
                    hasLocalNetPermission = nowGranted
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Automatically request Android 17 Local Network permission on first launch
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 37 && !hasLocalNetPermission && !askedOnce) {
            askedOnce = true
            localNetPermissionLauncher.launch(PERMISSION_ACCESS_LOCAL_NETWORK)
        }
    }

    LaunchedEffect(uiState.statusBannerMessage) {
        val message = uiState.statusBannerMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearBanner()
    }

    BackHandler(enabled = uiState.currentTab != MainTab.DASHBOARD) {
        viewModel.selectTab(MainTab.DASHBOARD)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar {
                        navDestinations.forEach { dest ->
                            val selected = uiState.currentTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail {
                        navDestinations.forEach { dest ->
                            val selected = uiState.currentTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {
                    if (!hasLocalNetPermission && uiState.currentTab != MainTab.CONSOLE) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "اسمح بإذن الشبكة المحلية للاتصال بالراوتر",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        if (Build.VERSION.SDK_INT >= 37) {
                                            localNetPermissionLauncher.launch(PERMISSION_ACCESS_LOCAL_NETWORK)
                                        }
                                    }
                                ) {
                                    Text("السماح")
                                }
                            }
                        }
                    }

                    Box(
                        contentAlignment = Alignment.TopCenter,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    ) {
                        val contentModifier = if (uiState.currentTab == MainTab.CONSOLE) {
                            Modifier.fillMaxSize()
                        } else {
                            Modifier
                                .fillMaxSize()
                                .widthIn(max = 720.dp)
                        }

                        when (uiState.currentTab) {
                            MainTab.DASHBOARD -> DashboardScreen(
                                uiState = uiState,
                                onRefresh = {
                                    if (!hasLocalNetPermission && Build.VERSION.SDK_INT >= 37) {
                                        localNetPermissionLauncher.launch(PERMISSION_ACCESS_LOCAL_NETWORK)
                                    } else {
                                        viewModel.refreshRouterStatus()
                                    }
                                },
                                onRebootClick = viewModel::requestRebootConfirmation,
                                onNavigateTab = { tab -> viewModel.selectTab(tab) },
                                onOpenSettings = { showSettingsDialog = true },
                                onPingGateway = viewModel::pingGateway,
                                onApplyDetectedGateway = viewModel::applyDetectedGateway,
                                onScanDevicesAndOpen = {
                                    viewModel.selectTab(MainTab.DEVICES)
                                    if (hasLocalNetPermission && uiState.devices.isEmpty()) {
                                        viewModel.scanLanDevices()
                                    }
                                },
                                modifier = contentModifier
                            )

                            MainTab.WIFI -> WifiSettingsScreen(
                                uiState = uiState,
                                onUpdateConfig = viewModel::updateWifiConfig,
                                onGeneratePassword = viewModel::generateStrongPassword,
                                onSaveAndApply = viewModel::saveAndApplyWifi,
                                onOpenWebConsole = {
                                    viewModel.selectTab(MainTab.CONSOLE, "${uiState.settings.baseUrl}/page/login/login.html")
                                },
                                modifier = contentModifier
                            )

                            MainTab.DEVICES -> DevicesScreen(
                                uiState = uiState,
                                onScanLan = {
                                    if (!hasLocalNetPermission && Build.VERSION.SDK_INT >= 37) {
                                        localNetPermissionLauncher.launch(PERMISSION_ACCESS_LOCAL_NETWORK)
                                    } else {
                                        viewModel.scanLanDevices()
                                    }
                                },
                                onRenameDevice = viewModel::renameDevice,
                                onToggleBlock = viewModel::toggleBlockDevice,
                                onOpenWebConsole = {
                                    viewModel.selectTab(MainTab.CONSOLE, "${uiState.settings.baseUrl}/page/login/login.html")
                                },
                                modifier = contentModifier
                            )

                            MainTab.CONSOLE -> RouterWebConsoleScreen(
                                settings = uiState.settings,
                                diagnostics = uiState.diagnostics,
                                hasLocalNetworkPermission = hasLocalNetPermission,
                                onRequestLocalNetworkPermission = {
                                    if (Build.VERSION.SDK_INT >= 37) {
                                        localNetPermissionLauncher.launch(PERMISSION_ACCESS_LOCAL_NETWORK)
                                    }
                                },
                                onOpenAppSettings = openAppSettings,
                                targetUrl = uiState.webConsoleTargetUrl,
                                onTargetConsumed = viewModel::consumeWebTargetUrl,
                                onImportHtml = viewModel::importHtmlFromWebView,
                                onBindToWifi = viewModel::bindWebConsoleToWifi,
                                onUnbindFromWifi = viewModel::unbindWebConsoleFromWifi,
                                modifier = contentModifier
                            )
                        }
                    }
                }
            }
        }
    }

    RebootFlowDialog(
        rebootState = uiState.rebootState,
        gatewayIp = uiState.settings.gatewayIp,
        onConfirm = viewModel::confirmReboot,
        onDismiss = viewModel::dismissRebootDialog,
        onCancelWatch = viewModel::cancelRebootWatch,
        onOpenWebConsole = {
            viewModel.selectTab(MainTab.CONSOLE, "${uiState.settings.baseUrl}/page/login/login.html")
        }
    )

    if (showSettingsDialog) {
        RouterSettingsDialog(
            currentSettings = uiState.settings,
            onSave = {
                viewModel.saveSettings(it)
                showSettingsDialog = false
            },
            onDismiss = { showSettingsDialog = false }
        )
    }
}
