package com.example.ui.components

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.EXNESS_WEBTRADING_URL
import com.example.ui.WebCommand
import kotlinx.coroutines.flow.SharedFlow

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ExnessWebView(
    preferencesLoaded: Boolean,
    desktopModeEnabled: Boolean,
    webCommands: SharedFlow<WebCommand>,
    onProgressChanged: (Int) -> Unit,
    onPageStarted: (String) -> Unit,
    onPageFinished: (url: String, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    onNavigationUpdated: (canGoBack: Boolean, canGoForward: Boolean, url: String?) -> Unit,
    onMainFrameError: (String?) -> Unit,
    onBeforeLaunchSystemPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val surfaceBackgroundArgb = MaterialTheme.colorScheme.background.toArgb()

    val currentOnProgressChanged by rememberUpdatedState(onProgressChanged)
    val currentOnPageStarted by rememberUpdatedState(onPageStarted)
    val currentOnPageFinished by rememberUpdatedState(onPageFinished)
    val currentOnNavigationUpdated by rememberUpdatedState(onNavigationUpdated)
    val currentOnMainFrameError by rememberUpdatedState(onMainFrameError)
    val currentOnBeforeLaunchSystemPicker by rememberUpdatedState(onBeforeLaunchSystemPicker)
    val currentDesktopMode by rememberUpdatedState(desktopModeEnabled)

    var webViewGeneration by remember { mutableIntStateOf(0) }
    var lastLoadedUrl by remember { mutableStateOf(EXNESS_WEBTRADING_URL) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var hasLoadedInitialUrl by remember { mutableStateOf(false) }
    var popupWebView by remember { mutableStateOf<WebView?>(null) }
    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val callback = pendingFileCallback
        pendingFileCallback = null
        if (callback == null) return@rememberLauncherForActivityResult

        val uris: Array<Uri>? = if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val clipData = data?.clipData
            when {
                clipData != null && clipData.itemCount > 0 -> {
                    Array(clipData.itemCount) { index -> clipData.getItemAt(index).uri }
                }
                data?.data != null -> arrayOf(data.data!!)
                else -> WebChromeClient.FileChooserParams.parseResult(result.resultCode, data)
            }
        } else {
            null
        }
        callback.onReceiveValue(uris)
    }

    fun dismissPopup() {
        popupWebView?.let { popup ->
            popup.stopLoading()
            popup.destroy()
        }
        popupWebView = null
    }

    LaunchedEffect(preferencesLoaded, webViewRef, webViewGeneration) {
        val webView = webViewRef ?: return@LaunchedEffect
        if (preferencesLoaded && !hasLoadedInitialUrl) {
            hasLoadedInitialUrl = true
            applyViewportAndUserAgent(webView, currentDesktopMode)
            webView.loadUrl(lastLoadedUrl.ifBlank { EXNESS_WEBTRADING_URL })
        }
    }

    LaunchedEffect(webCommands) {
        webCommands.collect { command ->
            val webView = webViewRef ?: return@collect
            when (command) {
                WebCommand.GoBack -> {
                    if (webView.canGoBack()) {
                        webView.goBack()
                    }
                }
                WebCommand.GoForward -> {
                    if (webView.canGoForward()) {
                        webView.goForward()
                    }
                }
                WebCommand.Reload -> {
                    val activeUrl = webView.url
                    if (activeUrl.isNullOrBlank() || activeUrl == "about:blank") {
                        webView.loadUrl(EXNESS_WEBTRADING_URL)
                    } else {
                        webView.reload()
                    }
                }
                WebCommand.GoHome -> {
                    webView.loadUrl(EXNESS_WEBTRADING_URL)
                }
                WebCommand.ClearCache -> {
                    webView.clearCache(true)
                    webView.reload()
                }
                is WebCommand.ApplyDesktopMode -> {
                    applyViewportAndUserAgent(webView, command.enabled)
                    val activeUrl = webView.url
                    if (activeUrl.isNullOrBlank() || activeUrl == "about:blank") {
                        webView.loadUrl(EXNESS_WEBTRADING_URL)
                    } else {
                        webView.loadUrl(activeUrl)
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingFileCallback?.onReceiveValue(null)
            pendingFileCallback = null
            dismissPopup()
            runCatching { CookieManager.getInstance().flush() }
            webViewRef?.let { view ->
                view.stopLoading()
                view.destroy()
            }
            webViewRef = null
        }
    }

    key(webViewGeneration) {
        AndroidView(
            modifier = modifier
                .fillMaxSize()
                .testTag("exness_webview"),
            factory = { viewContext ->
                WebView(viewContext).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    setBackgroundColor(surfaceBackgroundArgb)
                    configureTradingWebView(
                        webView = this,
                        desktopMode = currentDesktopMode,
                    )

                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): Boolean {
                            val uri = request?.url ?: return false
                            return handleExternalUri(viewContext, view, uri)
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            super.onPageStarted(view, url, favicon)
                            val resolvedUrl = url.orEmpty()
                            if (resolvedUrl.startsWith("http://") || resolvedUrl.startsWith("https://")) {
                                lastLoadedUrl = resolvedUrl
                            }
                            currentOnPageStarted(resolvedUrl)
                        }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        runCatching { CookieManager.getInstance().flush() }
                        currentOnPageFinished(
                            url.orEmpty(),
                            view?.canGoBack() == true,
                            view?.canGoForward() == true,
                        )
                    }

                    override fun doUpdateVisitedHistory(
                        view: WebView?,
                        url: String?,
                        isReload: Boolean,
                    ) {
                        super.doUpdateVisitedHistory(view, url, isReload)
                        currentOnNavigationUpdated(
                            view?.canGoBack() == true,
                            view?.canGoForward() == true,
                            url,
                        )
                    }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?,
                        ) {
                            super.onReceivedError(view, request, error)
                            if (request?.isForMainFrame != true) return
                            val description = error?.description?.toString()
                            val code = error?.errorCode ?: 0
                            if (code == ERROR_UNSUPPORTED_SCHEME) return
                            if (description?.contains("ERR_ABORTED", ignoreCase = true) == true) return
                            currentOnMainFrameError(description)
                        }

                        override fun onRenderProcessGone(
                            view: WebView?,
                            detail: RenderProcessGoneDetail?,
                        ): Boolean {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                view?.let { crashedView ->
                                    (crashedView.parent as? ViewGroup)?.removeView(crashedView)
                                    crashedView.destroy()
                                }
                                webViewRef = null
                                hasLoadedInitialUrl = false
                                webViewGeneration += 1
                                return true
                            }
                            return super.onRenderProcessGone(view, detail)
                        }
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            super.onProgressChanged(view, newProgress)
                            currentOnProgressChanged(newProgress)
                        }

                        override fun onPermissionRequest(request: PermissionRequest?) {
                            request?.deny()
                        }

                    override fun onShowFileChooser(
                        webView: WebView?,
                        filePathCallback: ValueCallback<Array<Uri>>?,
                        fileChooserParams: FileChooserParams?,
                    ): Boolean {
                        pendingFileCallback?.onReceiveValue(null)
                        pendingFileCallback = filePathCallback

                        val chooserIntent = runCatching {
                            fileChooserParams?.createIntent()
                        }.getOrNull() ?: Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "*/*"
                        }

                        return try {
                            currentOnBeforeLaunchSystemPicker()
                            fileChooserLauncher.launch(chooserIntent)
                            true
                        } catch (_: ActivityNotFoundException) {
                            pendingFileCallback?.onReceiveValue(null)
                            pendingFileCallback = null
                            false
                        }
                    }

                    override fun onCreateWindow(
                        view: WebView?,
                        isDialog: Boolean,
                        isUserGesture: Boolean,
                        resultMsg: Message?,
                    ): Boolean {
                        val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                        dismissPopup()

                        val childWebView = WebView(viewContext).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            setBackgroundColor(surfaceBackgroundArgb)
                            configureTradingWebView(
                                webView = this,
                                desktopMode = currentDesktopMode,
                            )
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    popupView: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    val uri = request?.url ?: return false
                                    return handleExternalUri(viewContext, popupView, uri)
                                }

                                override fun onPageFinished(popupView: WebView?, url: String?) {
                                    super.onPageFinished(popupView, url)
                                    runCatching { CookieManager.getInstance().flush() }
                                }

                                override fun onRenderProcessGone(
                                    popupView: WebView?,
                                    detail: RenderProcessGoneDetail?,
                                ): Boolean {
                                    dismissPopup()
                                    return true
                                }
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onCloseWindow(window: WebView?) {
                                    dismissPopup()
                                }

                                override fun onPermissionRequest(request: PermissionRequest?) {
                                    request?.deny()
                                }
                            }
                        }

                        popupWebView = childWebView
                        transport.webView = childWebView
                        resultMsg.sendToTarget()
                        return true
                    }
                }

                    webViewRef = this
                }
            },
            update = { /* Persistent WebView controlled via SharedFlow WebCommands */ },
        )
    }

    popupWebView?.let { activePopup ->
        Dialog(
            onDismissRequest = { dismissPopup() },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = false,
            ),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(12.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .testTag("popup_webview_dialog"),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(20.dp),
                tonalElevation = 6.dp,
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.popup_window_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = { dismissPopup() },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("popup_close_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.popup_close),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .heightIn(min = 240.dp),
                    ) {
                        AndroidView(
                            factory = { activePopup },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun configureTradingWebView(
    webView: WebView,
    desktopMode: Boolean,
) {
    webView.settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        databaseEnabled = true
        setSupportZoom(true)
        builtInZoomControls = true
        displayZoomControls = false
        mediaPlaybackRequiresUserGesture = false
        javaScriptCanOpenWindowsAutomatically = true
        setSupportMultipleWindows(true)
        allowFileAccess = false
        allowContentAccess = true
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        cacheMode = WebSettings.LOAD_DEFAULT
    }

    val cookieManager = CookieManager.getInstance()
    cookieManager.setAcceptCookie(true)
    cookieManager.setAcceptThirdPartyCookies(webView, true)

    applyViewportAndUserAgent(webView, desktopMode)
}

private fun applyViewportAndUserAgent(
    webView: WebView,
    desktopMode: Boolean,
) {
    val defaultUa = WebSettings.getDefaultUserAgent(webView.context)
    val cleanMobileUa = defaultUa
        .replace("; wv)", ")")
        .replace("; wv;", ";")

    webView.settings.apply {
        userAgentString = if (desktopMode) DESKTOP_USER_AGENT else cleanMobileUa
        useWideViewPort = true
        loadWithOverviewMode = desktopMode
    }
    webView.setInitialScale(if (desktopMode) 1 else 0)
}

private fun handleExternalUri(
    context: Context,
    webView: WebView?,
    uri: Uri,
): Boolean {
    val scheme = uri.scheme?.lowercase() ?: return false
    if (scheme == "http" || scheme == "https" || scheme == "about" || scheme == "blob" || scheme == "data") {
        return false
    }

    if (scheme == "intent") {
        return runCatching {
            val intent = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
            try {
                context.startActivity(intent)
                true
            } catch (_: ActivityNotFoundException) {
                val fallbackUrl = intent.getStringExtra("browser_fallback_url")
                if (!fallbackUrl.isNullOrBlank()) {
                    webView?.loadUrl(fallbackUrl)
                }
                true
            }
        }.getOrDefault(true)
    }

    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    }
    return true
}
