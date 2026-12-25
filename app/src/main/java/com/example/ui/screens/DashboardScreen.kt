package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.MainTab
import com.example.model.MainUiState
import com.example.model.RouterConnectionStatus
import com.example.model.RouterInfo
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.components.LtrMonoText
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.FiberEmerald
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.HeroGradientMid
import com.example.ui.theme.HeroGradientStart
import com.example.ui.theme.RebootCoral

@Composable
fun DashboardScreen(
    uiState: MainUiState,
    onRefresh: () -> Unit,
    onRebootClick: () -> Unit,
    onNavigateTab: (MainTab) -> Unit,
    onOpenSettings: () -> Unit,
    onPingGateway: () -> Unit,
    onApplyDetectedGateway: (String) -> Unit,
    onScanDevicesAndOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Banner with NC-WR764TGV render & live status
        item {
            RouterHeroBanner(
                gatewayIp = uiState.settings.gatewayIp,
                routerInfo = uiState.routerInfo,
                connectionStatus = uiState.connectionStatus,
                isRefreshing = uiState.isRefreshing,
                onRefresh = onRefresh,
                onOpenSettings = onOpenSettings
            )
        }

        // Detected Gateway mismatch tip (real Android LinkProperties)
        val detectedGw = uiState.diagnostics.gatewayIp
        if (detectedGw.isNotBlank() && detectedGw != uiState.settings.gatewayIp && uiState.diagnostics.isWifi) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تم اكتشاف بوابة شبكة مختلفة",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            LtrMonoText(
                                text = detectedGw,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { onApplyDetectedGateway(detectedGw) },
                            modifier = Modifier.testTag("apply_detected_gateway_button")
                        ) {
                            Text("استخدام")
                        }
                    }
                }
            }
        }

        // PRIMARY HERO ACTION: Prominent Reboot Router Card
        item {
            RebootHeroCard(
                gatewayIp = uiState.settings.gatewayIp,
                onRebootClick = onRebootClick
            )
        }

        // Live Android Network Diagnostics Strip
        item {
            NetworkTelemetryCard(
                uiState = uiState,
                onPingGateway = onPingGateway
            )
        }

        // Quick Management Grid
        item {
            Text(
                text = "إدارة سريعة",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 2.dp, start = 4.dp)
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        title = "إعدادات الواي فاي",
                        subtitle = "الاسم وكلمة السر",
                        icon = Icons.Rounded.Wifi,
                        accentColor = MaterialTheme.colorScheme.primary,
                        onClick = { onNavigateTab(MainTab.WIFI) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_wifi_card")
                    )
                    QuickActionTile(
                        title = "الأجهزة المتصلة",
                        subtitle = if (uiState.devices.isNotEmpty()) "${uiState.devices.size} جهاز مكتشف" else "فحص وحظر",
                        icon = Icons.Rounded.Devices,
                        accentColor = FiberEmerald,
                        onClick = onScanDevicesAndOpen,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_devices_card")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        title = "صفحة الراوتر الكاملة",
                        subtitle = uiState.settings.gatewayIp,
                        icon = Icons.Rounded.Language,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        onClick = { onNavigateTab(MainTab.CONSOLE) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_console_card")
                    )
                    QuickActionTile(
                        title = "نسخ عنوان الراوتر",
                        subtitle = "http://${uiState.settings.gatewayIp}",
                        icon = Icons.Rounded.ContentCopy,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        onClick = {
                            copyToClipboard(context, "Router URL", uiState.settings.baseUrl)
                            Toast.makeText(context, "تم نسخ عنوان الراوتر", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_copy_ip_card")
                    )
                }
            }
        }

        // Exact Device Info Table matching the user's NC-WR764TGV screenshot
        item {
            DeviceInfoCard(
                info = uiState.routerInfo,
                lastSyncedLabel = uiState.lastSyncedLabel,
                onCopyValue = { label, value ->
                    copyToClipboard(context, label, value)
                    Toast.makeText(context, "تم نسخ $label", Toast.LENGTH_SHORT).show()
                }
            )
        }

        // Dual-band Wi-Fi Summary Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BandSummaryCard(
                    bandLabel = "2.4 GHz",
                    ssid = uiState.wifi24Config.ssid.ifBlank { "اضغط للإعداد" },
                    subtitle = "مدى تغطية أوسع",
                    onClick = { onNavigateTab(MainTab.WIFI) },
                    modifier = Modifier.weight(1f)
                )
                BandSummaryCard(
                    bandLabel = "5 GHz",
                    ssid = uiState.wifi5Config.ssid.ifBlank { "اضغط للإعداد" },
                    subtitle = "سرعة AC أعلى",
                    onClick = { onNavigateTab(MainTab.WIFI) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Connection guidance when offline
        if (uiState.connectionStatus is RouterConnectionStatus.Offline) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "كيف تتصل بالراوتر مباشرة؟",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Text(
                            text = "1. اتصل بشبكة Wi-Fi الخاصة براوتر NuCom.\n2. تأكد من أن عنوان البوابة هو ${uiState.settings.gatewayIp}.\n3. أدخل كلمة مرور المدير من زر الإعدادات ثم اضغط إعادة الفحص.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = onRefresh,
                            modifier = Modifier.testTag("offline_retry_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("إعادة الفحص الآن")
                        }
                    }
                }
            }
        }

        // Developer Credit Footer Card
        item {
            DeveloperFooterCard()
        }
    }
}

@Composable
private fun RouterHeroBanner(
    gatewayIp: String,
    routerInfo: RouterInfo,
    connectionStatus: RouterConnectionStatus,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(HeroGradientStart, HeroGradientMid, HeroGradientEnd)
                )
            )
    ) {
        Image(
            painter = painterResource(id = R.drawable.hero_nucom_gateway_1798195892892),
            contentDescription = stringResource(R.string.cd_router_hero),
            contentScale = ContentScale.Crop,
            alpha = 0.58f,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF041D2B).copy(alpha = 0.35f),
                            Color(0xFF041D2B).copy(alpha = 0.82f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ConnectionStatusPill(status = connectionStatus, onDarkBackground = true)

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("hero_refresh_button")
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.cd_refresh_button),
                                tint = Color.White
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("hero_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.cd_settings_button),
                            tint = Color.White
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Home Gateway • AC1750",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF9EE4FA)
                )
                Text(
                    text = "NuCom ${routerInfo.productType}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LtrMonoText(
                        text = gatewayIp,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                    Text(
                        text = "•",
                        color = Color.White.copy(alpha = 0.6f)
                    )
                    Text(
                        text = stringResource(R.string.developer_credit),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFC8EBF7)
                    )
                }
            }
        }
    }
}

@Composable
private fun RebootHeroCard(
    gatewayIp: String,
    onRebootClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, RebootCoral.copy(alpha = 0.28f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(RebootCoral.copy(alpha = 0.13f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = null,
                        tint = RebootCoral,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "إعادة تشغيل الراوتر",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "إنعاش فوري للشبكة عبر $gatewayIp",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Button(
                onClick = onRebootClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = RebootCoral,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier.testTag("dashboard_reboot_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.PowerSettingsNew,
                    contentDescription = stringResource(R.string.cd_reboot_button),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "ريستارت",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun NetworkTelemetryCard(
    uiState: MainUiState,
    onPingGateway: () -> Unit
) {
    val diag = uiState.diagnostics
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.NetworkCheck,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "حالة الشبكة المحلية",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                OutlinedButton(
                    onClick = onPingGateway,
                    enabled = !uiState.isPinging,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("ping_gateway_button")
                ) {
                    if (uiState.isPinging) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("اختبار Ping", style = MaterialTheme.typography.labelMedium)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TelemetryMiniCell(
                    label = "نوع الاتصال",
                    value = diag.transportLabel,
                    isLtr = false,
                    modifier = Modifier.weight(1f)
                )
                TelemetryMiniCell(
                    label = "عنوان الهاتف",
                    value = diag.localIp.ifBlank { "—" },
                    isLtr = true,
                    modifier = Modifier.weight(1f)
                )
                TelemetryMiniCell(
                    label = "البوابة (GW)",
                    value = diag.gatewayIp.ifBlank { uiState.settings.gatewayIp },
                    isLtr = true,
                    modifier = Modifier.weight(1f)
                )
            }

            if (diag.dnsServers.isNotEmpty() || uiState.pingResultText != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
            }

            if (diag.dnsServers.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "خوادم DNS",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LtrMonoText(
                        text = diag.dnsServers.take(2).joinToString("  •  "),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            uiState.pingResultText?.let { pingMsg ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = pingMsg,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TelemetryMiniCell(
    label: String,
    value: String,
    isLtr: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            if (isLtr) {
                LtrMonoText(text = value, color = MaterialTheme.colorScheme.onSurface)
            } else {
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.13f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun DeviceInfoCard(
    info: RouterInfo,
    lastSyncedLabel: String?,
    onCopyValue: (String, String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Router,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.device_info_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (info.isLiveFromRouter) {
                        FiberEmerald.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    }
                ) {
                    Text(
                        text = if (info.isLiveFromRouter) {
                            "بيانات حية ${lastSyncedLabel ?: ""}".trim()
                        } else {
                            "مرجعي NC-WR764TGV"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (info.isLiveFromRouter) FiberEmerald else MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            val rows = listOf(
                Triple("Product Type", info.productType, false),
                Triple("Device ID", info.deviceId, true),
                Triple("Hardware Version", info.hardwareVersion, false),
                Triple("Software Version", info.softwareVersion, true),
                Triple("MAC Address", info.macAddress, true),
                Triple("System Up Time", info.systemUpTime, false)
            )

            rows.forEachIndexed { index, (label, value, copyable) ->
                val zebraBg = if (index % 2 == 0) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                } else {
                    Color.Transparent
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(zebraBg)
                        .clickable(enabled = copyable) { onCopyValue(label, value) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(0.46f)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.weight(0.54f)
                    ) {
                        LtrMonoText(
                            text = value,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (copyable) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = stringResource(R.string.cd_copy_value),
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BandSummaryCard(
    bandLabel: String,
    ssid: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Wifi,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                LtrMonoText(
                    text = bandLabel,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = ssid,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DeveloperFooterCard() {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Code,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "NuCom NC-WR764TGV  •  من تطوير ",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.developer_name),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
