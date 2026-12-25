package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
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
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showSettingsDialog by remember { mutableStateOf(false) }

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
                            onRefresh = viewModel::refreshRouterStatus,
                            onRebootClick = viewModel::requestRebootConfirmation,
                            onNavigateTab = { tab -> viewModel.selectTab(tab) },
                            onOpenSettings = { showSettingsDialog = true },
                            onPingGateway = viewModel::pingGateway,
                            onApplyDetectedGateway = viewModel::applyDetectedGateway,
                            onScanDevicesAndOpen = {
                                viewModel.selectTab(MainTab.DEVICES)
                                if (uiState.devices.isEmpty()) viewModel.scanLanDevices()
                            },
                            modifier = contentModifier
                        )

                        MainTab.WIFI -> WifiSettingsScreen(
                            uiState = uiState,
                            onUpdateConfig = viewModel::updateWifiConfig,
                            onGeneratePassword = viewModel::generateStrongPassword,
                            onSaveAndApply = viewModel::saveAndApplyWifi,
                            onOpenWebConsole = {
                                viewModel.selectTab(MainTab.CONSOLE, "${uiState.settings.baseUrl}/")
                            },
                            modifier = contentModifier
                        )

                        MainTab.DEVICES -> DevicesScreen(
                            uiState = uiState,
                            onScanLan = viewModel::scanLanDevices,
                            onRenameDevice = viewModel::renameDevice,
                            onToggleBlock = viewModel::toggleBlockDevice,
                            onOpenWebConsole = {
                                viewModel.selectTab(MainTab.CONSOLE, "${uiState.settings.baseUrl}/")
                            },
                            modifier = contentModifier
                        )

                        MainTab.CONSOLE -> RouterWebConsoleScreen(
                            settings = uiState.settings,
                            diagnostics = uiState.diagnostics,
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

    RebootFlowDialog(
        rebootState = uiState.rebootState,
        gatewayIp = uiState.settings.gatewayIp,
        onConfirm = viewModel::confirmReboot,
        onDismiss = viewModel::dismissRebootDialog,
        onCancelWatch = viewModel::cancelRebootWatch,
        onOpenWebConsole = {
            viewModel.selectTab(MainTab.CONSOLE, "${uiState.settings.baseUrl}/")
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
