package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ConnectedDevice
import com.example.model.DeviceConnectionType
import com.example.model.DeviceFilter
import com.example.model.MainUiState
import com.example.ui.components.LtrMonoText
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.FiberEmerald
import com.example.ui.theme.RebootCoral

@Composable
fun DevicesScreen(
    uiState: MainUiState,
    onScanLan: () -> Unit,
    onRenameDevice: (ConnectedDevice, String) -> Unit,
    onToggleBlock: (ConnectedDevice) -> Unit,
    onOpenWebConsole: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(DeviceFilter.ALL) }
    var deviceBeingRenamed by remember { mutableStateOf<ConnectedDevice?>(null) }

    val filteredDevices = remember(uiState.devices, searchQuery, activeFilter) {
        uiState.devices.filter { device ->
            val matchesFilter = when (activeFilter) {
                DeviceFilter.ALL -> true
                DeviceFilter.WIFI -> device.connectionType == DeviceConnectionType.WIFI_24 ||
                    device.connectionType == DeviceConnectionType.WIFI_5
                DeviceFilter.LAN -> device.connectionType == DeviceConnectionType.LAN
                DeviceFilter.BLOCKED -> device.isBlocked
            }
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                device.displayName.lowercase().contains(q) ||
                device.ipAddress.contains(q) ||
                device.macAddress.lowercase().contains(q) ||
                device.hostname.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    val blockedCount = remember(uiState.devices) { uiState.devices.count { it.isBlocked } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header & Scan button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "الأجهزة المتصلة",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "إدارة، تسمية، وحظر الأجهزة على الشبكة",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onScanLan,
                    enabled = !uiState.isScanningDevices,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("scan_devices_button")
                ) {
                    if (uiState.isScanningDevices) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (uiState.isScanningDevices) "جارٍ الفحص" else "فحص")
                }
            }
        }

        // Progress Bar during active LAN subnet scan
        if (uiState.isScanningDevices) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { uiState.scanProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                    )
                    Text(
                        text = "يتم فحص الشبكة المحلية (${(uiState.scanProgress * 100).toInt()}%)...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Counters strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatMiniCard(
                    title = "المكتشفة",
                    value = uiState.devices.size.toString(),
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                StatMiniCard(
                    title = "النشطة",
                    value = (uiState.devices.size - blockedCount).coerceAtLeast(0).toString(),
                    accent = FiberEmerald,
                    modifier = Modifier.weight(1f)
                )
                StatMiniCard(
                    title = "المحظورة",
                    value = blockedCount.toString(),
                    accent = RebootCoral,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Search input
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("ابحث بالاسم أو IP أو MAC...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("devices_search_input")
            )
        }

        // Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DeviceFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = activeFilter == filter,
                        onClick = { activeFilter = filter },
                        label = { Text(filter.labelAr) }
                    )
                }
            }
        }

        // Empty state
        if (filteredDevices.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Devices,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = if (uiState.devices.isEmpty()) {
                                "لا توجد أجهزة ممسوحة بعد"
                            } else {
                                "لا توجد أجهزة مطابقة للبحث"
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "اضغط «فحص» لاكتشاف الأجهزة النشطة على شبكة الواي فاي فوراً، أو افتح صفحة الراوتر لاستيراد قائمة DHCP الكاملة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onScanLan) {
                                Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("فحص الشبكة")
                            }
                            OutlinedButton(onClick = onOpenWebConsole) {
                                Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("صفحة الراوتر")
                            }
                        }
                    }
                }
            }
        } else {
            items(filteredDevices, key = { it.id }) { device ->
                DeviceItemCard(
                    device = device,
                    onCopyIp = {
                        copyToClipboard(context, "IP", device.ipAddress)
                        Toast.makeText(context, "تم نسخ ${device.ipAddress}", Toast.LENGTH_SHORT).show()
                    },
                    onCopyMac = {
                        if (device.macAddress.isNotBlank()) {
                            copyToClipboard(context, "MAC", device.macAddress)
                            Toast.makeText(context, "تم نسخ ${device.macAddress}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onRename = { deviceBeingRenamed = device },
                    onToggleBlock = { onToggleBlock(device) }
                )
            }
        }
    }

    deviceBeingRenamed?.let { target ->
        RenameDeviceDialog(
            device = target,
            onConfirm = { newName ->
                onRenameDevice(target, newName)
                deviceBeingRenamed = null
            },
            onDismiss = { deviceBeingRenamed = null }
        )
    }
}

@Composable
private fun StatMiniCard(
    title: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DeviceItemCard(
    device: ConnectedDevice,
    onCopyIp: () -> Unit,
    onCopyMac: () -> Unit,
    onRename: () -> Unit,
    onToggleBlock: () -> Unit
) {
    val icon = when {
        device.isGateway -> Icons.Rounded.Router
        device.isCurrentPhone -> Icons.Rounded.Smartphone
        device.connectionType == DeviceConnectionType.LAN -> Icons.Rounded.SettingsEthernet
        else -> Icons.Rounded.Wifi
    }
    val tint = when {
        device.isBlocked -> RebootCoral
        device.isGateway -> MaterialTheme.colorScheme.primary
        device.isCurrentPhone -> FiberEmerald
        else -> MaterialTheme.colorScheme.secondary
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (device.isBlocked) RebootCoral.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(tint.copy(alpha = 0.13f))
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = device.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1
                        )
                        if (device.isBlocked) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = RebootCoral.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = "محظور",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RebootCoral,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LtrMonoText(
                            text = device.ipAddress,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        device.responseMs?.let { ms ->
                            Text(
                                text = "• ${ms}ms",
                                style = MaterialTheme.typography.labelSmall,
                                color = FiberEmerald
                            )
                        }
                    }
                }
                IconButton(onClick = onRename) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "تعديل اسم الجهاز",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (device.macAddress.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "MAC Address",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LtrMonoText(
                        text = device.macAddress,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = if (device.macAddress.isNotBlank()) onCopyMac else onCopyIp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (device.macAddress.isNotBlank()) "نسخ MAC" else "نسخ IP",
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                if (!device.isGateway && !device.isCurrentPhone) {
                    OutlinedButton(
                        onClick = onToggleBlock,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        border = BorderStroke(
                            1.dp,
                            if (device.isBlocked) FiberEmerald else RebootCoral
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (device.isBlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                            contentDescription = null,
                            tint = if (device.isBlocked) FiberEmerald else RebootCoral,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (device.isBlocked) "إلغاء الحظر" else "حظر الجهاز",
                            color = if (device.isBlocked) FiberEmerald else RebootCoral,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RenameDeviceDialog(
    device: ConnectedDevice,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(device) { mutableStateOf(device.alias.ifBlank { device.hostname }) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تسمية الجهاز", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LtrMonoText(
                    text = device.ipAddress + (if (device.macAddress.isNotBlank()) " • ${device.macAddress}" else ""),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("مثال: تلفاز الصالة، هاتف أحمد") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name) }) {
                Text("حفظ الاسم")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
