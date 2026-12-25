package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.RebootState
import com.example.ui.theme.FiberEmerald

@Composable
fun RebootFlowDialog(
    rebootState: RebootState,
    gatewayIp: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onCancelWatch: () -> Unit,
    onOpenWebConsole: () -> Unit
) {
    when (rebootState) {
        RebootState.Idle -> Unit

        RebootState.Confirming -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(32.dp)
                    )
                },
                title = {
                    Text(
                        text = "إعادة تشغيل الراوتر؟",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "سيتم إرسال أمر إعادة التشغيل إلى راوتر NuCom NC-WR764TGV على العنوان:",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        LtrMonoText(
                            text = "http://$gatewayIp",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "ستنقطع شبكة الواي فاي لمدة دقيقة تقريباً ثم تعود تلقائياً.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = onConfirm,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier.testTag("confirm_reboot_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("نعم، أعد التشغيل")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("cancel_reboot_button")
                    ) {
                        Text("إلغاء")
                    }
                }
            )
        }

        is RebootState.Sending -> {
            AlertDialog(
                onDismissRequest = {},
                title = { Text("إرسال الأمر...", style = MaterialTheme.typography.titleLarge) },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                        Text(text = rebootState.message, style = MaterialTheme.typography.bodyMedium)
                    }
                },
                confirmButton = {}
            )
        }

        is RebootState.WaitingRestart -> {
            val progress = (rebootState.elapsedSeconds.toFloat() / rebootState.totalExpectedSeconds.toFloat())
                .coerceIn(0f, 1f)
            AlertDialog(
                onDismissRequest = {},
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                },
                title = {
                    Text("الراوتر يعيد التشغيل", style = MaterialTheme.typography.titleLarge)
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = rebootState.statusMessage,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Text(
                            text = "الوقت المنقضي: ${rebootState.elapsedSeconds} / ${rebootState.totalExpectedSeconds} ثانية",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = onCancelWatch) {
                        Text("إخفاء والعمل بالخلفية")
                    }
                }
            )
        }

        is RebootState.Success -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = FiberEmerald,
                        modifier = Modifier.size(36.dp)
                    )
                },
                title = { Text("تمت إعادة التشغيل", style = MaterialTheme.typography.titleLarge) },
                text = { Text(rebootState.message, style = MaterialTheme.typography.bodyMedium) },
                confirmButton = {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("reboot_done_button")
                    ) {
                        Text("موافق")
                    }
                }
            )
        }

        is RebootState.Failed -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(34.dp)
                    )
                },
                title = { Text("إكمال إعادة التشغيل", style = MaterialTheme.typography.titleLarge) },
                text = {
                    Text(
                        text = rebootState.message,
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                confirmButton = {
                    if (rebootState.suggestWebConsole) {
                        Button(
                            onClick = {
                                onDismiss()
                                onOpenWebConsole()
                            },
                            modifier = Modifier.testTag("open_web_for_reboot_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("فتح صفحة الراوتر")
                        }
                    } else {
                        Button(onClick = onDismiss) { Text("حسناً") }
                    }
                },
                dismissButton = {
                    OutlinedButton(onClick = onDismiss) {
                        Text("إغلاق")
                    }
                }
            )
        }
    }
}
