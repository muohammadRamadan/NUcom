package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.HttpAuthHandler
import android.webkit.JsResult
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.model.NetworkDiagnostics
import com.example.model.RouterSettings
import com.example.ui.components.LtrMonoText
import org.json.JSONTokener

private data class JsDialogState(
    val message: String,
    val isConfirm: Boolean,
    val result: JsResult
)

@OptIn(ExperimentalLayoutApi::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun RouterWebConsoleScreen(
    settings: RouterSettings,
    diagnostics: NetworkDiagnostics,
    hasLocalNetworkPermission: Boolean,
    onRequestLocalNetworkPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    targetUrl: String?,
    onTargetConsumed: () -> Unit,
    onImportHtml: (String) -> Unit,
    onBindToWifi: () -> Unit,
    onUnbindFromWifi: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    // Exact NuCom NC-WR764TGV login URL confirmed by user's browser
    val loginUrl = remember(settings) { "${settings.baseUrl}/page/login/login.html" }
    val rootUrl = remember(settings) { "${settings.baseUrl}/" }
    var currentUrl by remember(loginUrl) { mutableStateOf(loginUrl) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var errorDetail by remember { mutableStateOf<String?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var jsDialog by remember { mutableStateOf<JsDialogState?>(null) }
    var fallbackTried by remember(loginUrl) { mutableStateOf(false) }

    BackHandler(enabled = canGoBack) {
        webViewRef?.goBack()
    }

    DisposableEffect(Unit) {
        onBindToWifi()
        onDispose {
            onUnbindFromWifi()
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    fun loadUrlClean(url: String) {
        onBindToWifi()
        loadError = null
        errorDetail = null
        currentUrl = url
        webViewRef?.loadUrl(url)
    }

    // Automatically reload the login page the moment user grants Local Network permission
    LaunchedEffect(hasLocalNetworkPermission) {
        if (hasLocalNetworkPermission && webViewRef != null) {
            loadUrlClean(currentUrl.ifBlank { loginUrl })
        }
    }

    LaunchedEffect(targetUrl) {
        if (!targetUrl.isNullOrBlank()) {
            val resolved = if (targetUrl.trimEnd('/') == settings.baseUrl.trimEnd('/')) loginUrl else targetUrl
            loadUrlClean(resolved)
            onTargetConsumed()
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Two-row clean toolbar showing full URL clearly
        Surface(
            tonalElevation = 2.dp,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { webViewRef?.goBack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = stringResource(R.string.cd_web_back)
                        )
                    }
                    IconButton(onClick = { webViewRef?.goForward() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_web_forward)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(onClick = {
                        if (!hasLocalNetworkPermission) {
                            onRequestLocalNetworkPermission()
                        } else {
                            loadUrlClean(currentUrl.ifBlank { loginUrl })
                        }
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.cd_web_reload)
                        )
                    }
                    IconButton(
                        onClick = {
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl.ifBlank { loginUrl }))
                                context.startActivity(intent)
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "فتح في متصفح Chrome"
                        )
                    }
                    IconButton(
                        onClick = {
                            webViewRef?.evaluateJavascript(
                                "(function(){ return document.documentElement ? document.documentElement.outerHTML : ''; })();"
                            ) { rawJson ->
                                if (!rawJson.isNullOrBlank() && rawJson != "null") {
                                    val unescaped = runCatching {
                                        JSONTokener(rawJson).nextValue() as? String
                                    }.getOrNull()
                                    if (!unescaped.isNullOrBlank()) {
                                        onImportHtml(unescaped)
                                    }
                                }
                            }
                        },
                        modifier = Modifier.testTag("web_sync_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DownloadDone,
                            contentDescription = stringResource(R.string.cd_web_sync),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Full readable URL bar
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                ) {
                    LtrMonoText(
                        text = currentUrl,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }

                // Quick Jump Chips tailored to NC-WR764TGV
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AssistChip(
                        onClick = { loadUrlClean(loginUrl) },
                        leadingIcon = { Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("تسجيل الدخول") }
                    )
                    AssistChip(
                        onClick = { loadUrlClean("${settings.baseUrl}/index.html") },
                        label = { Text("index.html") }
                    )
                    AssistChip(
                        onClick = { loadUrlClean(rootUrl) },
                        label = { Text("الرئيسية /") }
                    )
                    AssistChip(
                        onClick = { loadUrlClean("${settings.baseUrl}/wlbasic.asp") },
                        label = { Text("الواي فاي") }
                    )
                    AssistChip(
                        onClick = { loadUrlClean("${settings.baseUrl}/dhcpinfo.asp") },
                        label = { Text("الأجهزة") }
                    )
                    AssistChip(
                        onClick = { loadUrlClean("${settings.baseUrl}/reboot.cgi") },
                        label = { Text("Reboot") }
                    )
                }

                if (isLoading && loadProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { loadProgress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                    )
                }
            }
        }

        // Permission Gate for Android 17+ Local Network Access
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (!hasLocalNetworkPermission) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(24.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LockOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(52.dp)
                        )
                        Text(
                            text = "مطلوب إذن الشبكة المحلية",
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "في أندرويد 17، يجب السماح للتطبيق بالوصول إلى الشبكة المحلية (Local Network) حتى يتمكن من فتح راوتر NuCom على 192.168.1.1.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = onRequestLocalNetworkPermission,
                            modifier = Modifier.testTag("grant_local_network_button")
                        ) {
                            Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("السماح بالوصول للشبكة المحلية")
                        }
                        OutlinedButton(onClick = onOpenAppSettings) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("فتح أذونات التطبيق")
                        }
                    }
                }
            } else {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        onBindToWifi()
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            val cookieManager = CookieManager.getInstance()
                            cookieManager.setAcceptCookie(true)
                            cookieManager.setAcceptThirdPartyCookies(this, true)

                            this.settings.apply {
                                javaScriptEnabled = true
                                javaScriptCanOpenWindowsAutomatically = true
                                domStorageEnabled = true
                                allowContentAccess = true
                                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                cacheMode = WebSettings.LOAD_NO_CACHE
                                builtInZoomControls = true
                                displayZoomControls = false
                                useWideViewPort = true
                                loadWithOverviewMode = true
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    loadProgress = newProgress
                                    isLoading = newProgress in 1..99
                                }

                                override fun onJsAlert(
                                    view: WebView?,
                                    url: String?,
                                    message: String?,
                                    result: JsResult?
                                ): Boolean {
                                    if (result != null) {
                                        jsDialog = JsDialogState(message.orEmpty(), isConfirm = false, result = result)
                                        return true
                                    }
                                    return super.onJsAlert(view, url, message, result)
                                }

                                override fun onJsConfirm(
                                    view: WebView?,
                                    url: String?,
                                    message: String?,
                                    result: JsResult?
                                ): Boolean {
                                    if (result != null) {
                                        jsDialog = JsDialogState(message.orEmpty(), isConfirm = true, result = result)
                                        return true
                                    }
                                    return super.onJsConfirm(view, url, message, result)
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val host = request?.url?.host ?: return false
                                    return host != settings.gatewayIp
                                }

                                override fun onReceivedHttpAuthRequest(
                                    view: WebView?,
                                    handler: HttpAuthHandler?,
                                    host: String?,
                                    realm: String?
                                ) {
                                    if (host == settings.gatewayIp && settings.password.isNotBlank()) {
                                        handler?.proceed(settings.username, settings.password)
                                    } else {
                                        super.onReceivedHttpAuthRequest(view, handler, host, realm)
                                    }
                                }

                                override fun onReceivedSslError(
                                    view: WebView?,
                                    handler: SslErrorHandler?,
                                    error: SslError?
                                ) {
                                    val host = error?.url?.let { Uri.parse(it).host }
                                    if (host == settings.gatewayIp) {
                                        handler?.proceed()
                                    } else {
                                        handler?.cancel()
                                    }
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    isLoading = true
                                    loadError = null
                                    errorDetail = null
                                    url?.let { currentUrl = it }
                                    canGoBack = view?.canGoBack() == true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    isLoading = false
                                    url?.let { currentUrl = it }
                                    canGoBack = view?.canGoBack() == true
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        val desc = error?.description?.toString().orEmpty()
                                        val code = error?.errorCode ?: 0

                                        if (desc.contains("LOCAL_NETWORK_PERMISSION", ignoreCase = true)) {
                                            isLoading = false
                                            loadError = "مطلوب السماح بإذن الشبكة المحلية (Local Network) من إعدادات التطبيق."
                                            errorDetail = "السبب: $desc ($code)"
                                            return
                                        }

                                        if (!fallbackTried && request.url?.toString() == loginUrl) {
                                            fallbackTried = true
                                            view?.loadUrl(rootUrl)
                                            return
                                        }

                                        isLoading = false
                                        loadError = "تعذر فتح لوحة الراوتر على ${settings.gatewayIp}."
                                        errorDetail = buildString {
                                            append("السبب: ")
                                            append(desc.ifBlank { "Error" })
                                            append(" ($code)")
                                            if (diagnostics.transportLabel.isNotBlank()) {
                                                append("\nالشبكة: ${diagnostics.transportLabel}")
                                            }
                                            if (diagnostics.localIp.isNotBlank()) {
                                                append(" • IP الهاتف: ${diagnostics.localIp}")
                                            }
                                            if (diagnostics.gatewayIp.isNotBlank()) {
                                                append("\nالبوابة المكتشفة: ${diagnostics.gatewayIp}")
                                            }
                                        }
                                    }
                                }
                            }
                            loadUrl(loginUrl)
                            webViewRef = this
                        }
                    }
                )

                loadError?.let { errorMessage ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(24.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WifiOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = "صفحة الراوتر غير متاحة الآن",
                                style = MaterialTheme.typography.titleLarge,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            errorDetail?.let { detail ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = detail,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(onClick = {
                                fallbackTried = false
                                loadUrlClean(loginUrl)
                            }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("إعادة المحاولة")
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(onClick = onOpenAppSettings) {
                                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("الأذونات")
                                }
                                OutlinedButton(onClick = { loadUrlClean("http://${settings.gatewayIp}/page/login/login.html") }) {
                                    Text("صفحة الدخول")
                                }
                                OutlinedButton(onClick = { loadUrlClean("http://${settings.gatewayIp}/index.html") }) {
                                    Text("index.html")
                                }
                                OutlinedButton(onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("http://${settings.gatewayIp}/page/login/login.html")))
                                    }
                                }) {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Chrome")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    jsDialog?.let { dlg ->
        AlertDialog(
            onDismissRequest = {
                dlg.result.cancel()
                jsDialog = null
            },
            title = { Text("رسالة من الراوتر", style = MaterialTheme.typography.titleMedium) },
            text = { Text(dlg.message, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                Button(onClick = {
                    dlg.result.confirm()
                    jsDialog = null
                }) { Text("موافق") }
            },
            dismissButton = {
                if (dlg.isConfirm) {
                    TextButton(onClick = {
                        dlg.result.cancel()
                        jsDialog = null
                    }) { Text("إلغاء") }
                }
            }
        )
    }
}
