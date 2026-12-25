package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiLock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.MainUiState
import com.example.model.WifiBand
import com.example.model.WifiBandConfig
import com.example.model.WifiSecurityMode
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.FiberEmerald
import com.example.ui.theme.RebootCoral

@Composable
fun WifiSettingsScreen(
    uiState: MainUiState,
    onUpdateConfig: (WifiBandConfig) -> Unit,
    onGeneratePassword: (WifiBand) -> Unit,
    onSaveAndApply: (WifiBand) -> Unit,
    onOpenWebConsole: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedBand by remember { mutableStateOf(WifiBand.BAND_24GHZ) }
    var showPassword by remember { mutableStateOf(true) }

    val config = if (selectedBand == WifiBand.BAND_24GHZ) uiState.wifi24Config else uiState.wifi5Config
    val strength = remember(config.password) { evaluatePasswordStrength(config.password) }
    val channelOptions = remember(selectedBand) {
        if (selectedBand == WifiBand.BAND_24GHZ) {
            listOf("Auto", "1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12", "13")
        } else {
            listOf("Auto", "36", "40", "44", "48", "149", "153", "157", "161")
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "إعدادات شبكة الواي فاي",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "تغيير اسم الشبكة (SSID) وكلمة السر لترددات 2.4 GHz و 5 GHz",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Band Segmented Selector
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                WifiBand.entries.forEachIndexed { index, band ->
                    SegmentedButton(
                        selected = selectedBand == band,
                        onClick = { selectedBand = band },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = WifiBand.entries.size),
                        icon = {
                            SegmentedButtonDefaults.Icon(active = selectedBand == band) {
                                Icon(
                                    imageVector = Icons.Rounded.Wifi,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        },
                        modifier = Modifier.testTag("band_tab_${band.id}")
                    ) {
                        Text(
                            text = band.shortLabel,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Primary Credentials Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = config.band.labelAr,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "المعرّف داخل الراوتر: ${config.band.defaultSsidIndex}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = config.enabled,
                            onCheckedChange = { onUpdateConfig(config.copy(enabled = it)) },
                            modifier = Modifier.testTag("wifi_enable_switch")
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = config.ssid,
                            onValueChange = { onUpdateConfig(config.copy(ssid = it)) },
                            label = { Text("اسم الشبكة (SSID)") },
                            placeholder = { Text(if (selectedBand == WifiBand.BAND_24GHZ) "NuCom_Home" else "NuCom_Home_5G") },
                            leadingIcon = { Icon(Icons.Rounded.Wifi, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wifi_ssid_input")
                        )

                        if (config.securityMode != WifiSecurityMode.OPEN) {
                            OutlinedTextField(
                                value = config.password,
                                onValueChange = { onUpdateConfig(config.copy(password = it)) },
                                label = { Text("كلمة سر الواي فاي الجديدة") },
                                placeholder = { Text("8 أحرف على الأقل") },
                                leadingIcon = { Icon(Icons.Rounded.WifiLock, contentDescription = null) },
                                trailingIcon = {
                                    Row {
                                        IconButton(onClick = { showPassword = !showPassword }) {
                                            Icon(
                                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = stringResource(R.string.cd_toggle_password)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onGeneratePassword(selectedBand) },
                                            modifier = Modifier.testTag("wifi_generate_password_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoAwesome,
                                                contentDescription = stringResource(R.string.cd_generate_password),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                },
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("wifi_password_input")
                            )
                        }
                    }

                    // Password Strength Indicator
                    if (config.securityMode != WifiSecurityMode.OPEN && config.password.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "قوة كلمة السر",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = strength.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = strength.color,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            LinearProgressIndicator(
                                progress = { strength.score },
                                color = strength.color,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                        }
                    }

                    // Quick Copy & Share
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val text = if (config.password.isNotBlank()) config.password else config.ssid
                                copyToClipboard(context, "Wi-Fi", text)
                                Toast.makeText(context, "تم نسخ بيانات الواي فاي", Toast.LENGTH_SHORT).show()
                            },
                            enabled = config.ssid.isNotBlank() || config.password.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("نسخ الكلمة")
                        }
                        OutlinedButton(
                            onClick = {
                                val shareBody = buildString {
                                    append("شبكة Wi-Fi (${selectedBand.shortLabel})\n")
                                    append("الاسم: ${config.ssid}\n")
                                    if (config.securityMode != WifiSecurityMode.OPEN) {
                                        append("كلمة السر: ${config.password}")
                                    }
                                }
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareBody)
                                }
                                context.startActivity(Intent.createChooser(intent, "مشاركة شبكة الواي فاي"))
                            },
                            enabled = config.ssid.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("مشاركة")
                        }
                    }
                }
            }
        }

        // Security Mode & Channel Settings
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "الأمان والقناة اللاسلكية",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }

                    Text(
                        text = "نوع التشفير",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WifiSecurityMode.entries.forEach { mode ->
                            FilterChip(
                                selected = config.securityMode == mode,
                                onClick = { onUpdateConfig(config.copy(securityMode = mode)) },
                                label = { Text(mode.label, maxLines = 1) }
                            )
                        }
                    }

                    Text(
                        text = "القناة (Channel)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        channelOptions.forEach { ch ->
                            FilterChip(
                                selected = config.channel == ch,
                                onClick = { onUpdateConfig(config.copy(channel = ch)) },
                                label = { Text(if (ch == "Auto") "تلقائي" else ch) }
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "إخفاء اسم الشبكة (Hide SSID)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "لن تظهر الشبكة عند البحث، يجب إدخال الاسم يدوياً",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = config.hideSsid,
                            onCheckedChange = { onUpdateConfig(config.copy(hideSsid = it)) }
                        )
                    }
                }
            }
        }

        // Apply CTA
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { onSaveAndApply(selectedBand) },
                    enabled = !uiState.isSavingWifi,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(vertical = 15.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wifi_save_apply_button")
                ) {
                    if (uiState.isSavingWifi) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("جارٍ الإرسال إلى الراوتر...")
                    } else {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_save_apply),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Helpful exact path guide for NuCom NC-WR764TGV
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                text = "المسار داخل صفحة NuCom NC-WR764TGV",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Text(
                            text = "Basic Setup ← Wireless ← Security Settings ← Choose SSID (${config.band.defaultSsidIndex}) ← WPA Preshare Key ← Apply",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = onOpenWebConsole,
                            modifier = Modifier.testTag("wifi_open_web_button")
                        ) {
                            Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("فتح صفحة الراوتر المباشرة")
                        }
                    }
                }
            }
        }
    }
}

private data class PasswordStrength(val score: Float, val label: String, val color: Color)

private fun evaluatePasswordStrength(password: String): PasswordStrength {
    var points = 0
    if (password.length >= 8) points++
    if (password.length >= 12) points++
    if (password.any { it.isUpperCase() } && password.any { it.isLowerCase() }) points++
    if (password.any { it.isDigit() }) points++
    if (password.any { !it.isLetterOrDigit() }) points++

    return when {
        password.length < 8 -> PasswordStrength(0.2f, "قصيرة جداً (أقل من 8)", RebootCoral)
        points <= 2 -> PasswordStrength(0.45f, "متوسطة", AmberWarn)
        points <= 3 -> PasswordStrength(0.72f, "جيدة", Color(0xFF0B86B8))
        else -> PasswordStrength(1f, "قوية جداً", FiberEmerald)
    }
}
