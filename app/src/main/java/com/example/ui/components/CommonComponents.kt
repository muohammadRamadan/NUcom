package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.model.RouterConnectionStatus
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.FiberEmerald
import com.example.ui.theme.MonoValueStyle

fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

@Composable
fun LtrMonoText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    fontWeight: FontWeight = FontWeight.Medium,
    maxLines: Int = 1
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(
            text = text,
            modifier = modifier,
            style = MonoValueStyle.copy(fontWeight = fontWeight),
            color = color,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ConnectionStatusPill(
    status: RouterConnectionStatus,
    modifier: Modifier = Modifier,
    onDarkBackground: Boolean = false
) {
    val (label, dotColor, icon) = when (status) {
        is RouterConnectionStatus.Checking -> Triple(
            "جارٍ الفحص...",
            MaterialTheme.colorScheme.primary,
            Icons.Rounded.Sync
        )
        is RouterConnectionStatus.Connected -> Triple(
            if (status.latencyMs > 0) "متصل (${status.latencyMs}ms)" else "متصل بالراوتر",
            FiberEmerald,
            Icons.Rounded.CheckCircle
        )
        is RouterConnectionStatus.AuthRequired -> Triple(
            "يلزم تسجيل الدخول",
            AmberWarn,
            Icons.Rounded.Lock
        )
        is RouterConnectionStatus.Offline -> Triple(
            "وضع عدم الاتصال",
            MaterialTheme.colorScheme.error,
            Icons.Rounded.WifiOff
        )
    }

    val containerColor = if (onDarkBackground) {
        Color.Black.copy(alpha = 0.34f)
    } else {
        dotColor.copy(alpha = 0.12f)
    }
    val textColor = if (onDarkBackground) Color.White else MaterialTheme.colorScheme.onSurface
    val borderColor = if (onDarkBackground) Color.White.copy(alpha = 0.22f) else dotColor.copy(alpha = 0.28f)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (onDarkBackground) dotColor else dotColor,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = textColor,
                maxLines = 1
            )
        }
    }
}
