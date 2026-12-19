package com.example.ui.desktop

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Build
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.browser.BrowserDownloadState
import com.example.core.kernel.formatBytes
import com.example.data.local.BookmarkEntity
import com.example.data.local.DownloadEntity
import com.example.ui.theme.InterFontFamily

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserAppWindow(
    tabs: List<BrowserTab>,
    activeTabId: String,
    desktopMode: Boolean,
    bookmarks: List<BookmarkEntity>,
    downloads: List<DownloadEntity>,
    downloadState: BrowserDownloadState,
    onSelectTab: (String) -> Unit,
    onNewTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onUpdateTab: (id: String, title: String?, url: String?, loading: Boolean?) -> Unit,
    onToggleDesktopMode: () -> Unit,
    onDownloadFile: (url: String, contentDisposition: String?, userAgent: String?) -> Unit,
    onCancelDownload: () -> Unit,
    onResumeDownload: () -> Unit = {},
    onToggleBookmark: (title: String, url: String) -> Unit,
    onOpenDownloadsFolder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.firstOrNull()
    var urlDraft by remember(activeTab?.id, activeTab?.url) { mutableStateOf(activeTab?.url.orEmpty()) }
    var progress by remember { mutableIntStateOf(0) }
    var showDownloadsDrawer by remember { mutableStateOf(false) }
    var webViewGeneration by remember { mutableIntStateOf(0) }
    var rendererCrashed by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val webView = remember(webViewGeneration) {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.setSupportMultipleWindows(false)
            if (desktopMode) settings.userAgentString = DESKTOP_USER_AGENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, true)
            }
        }
    }

    var lastAppliedDesktopMode by remember(webView) { mutableStateOf(desktopMode) }
    var isWebViewDestroyed by remember(webView) { mutableStateOf(false) }

    fun safelyDestroyWebView(target: WebView) {
        if (isWebViewDestroyed) return
        isWebViewDestroyed = true
        runCatching {
            target.stopLoading()
            target.webChromeClient = null
            target.setDownloadListener(null)
            (target.parent as? ViewGroup)?.removeView(target)
            target.destroy()
        }
    }

    // Only toggle User-Agent and reload when user actually changes desktopMode,
    // avoiding a race with the initial loadUrl() before the WebView is attached.
    LaunchedEffect(webView, desktopMode, rendererCrashed) {
        if (!rendererCrashed && !isWebViewDestroyed && lastAppliedDesktopMode != desktopMode) {
            lastAppliedDesktopMode = desktopMode
            runCatching {
                webView.settings.userAgentString = if (desktopMode) DESKTOP_USER_AGENT else null
                webView.reload()
            }
        }
    }

    LaunchedEffect(webView, activeTab?.id, rendererCrashed) {
        val target = activeTab?.url ?: return@LaunchedEffect
        if (!rendererCrashed && !isWebViewDestroyed && webView.url != target) {
            runCatching { webView.loadUrl(target) }
        }
    }

    DisposableEffect(webView, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (isWebViewDestroyed) return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_PAUSE -> runCatching { webView.onPause() }
                Lifecycle.Event.ON_RESUME -> runCatching { webView.onResume() }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                return false
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                activeTab?.id?.let { id -> onUpdateTab(id, null, url, true) }
                if (url != null) urlDraft = url
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                activeTab?.id?.let { id -> onUpdateTab(id, view?.title, url, false) }
            }

            override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                // Handle renderer process crash/termination gracefully instead of crashing LinCore
                progress = 0
                activeTab?.id?.let { id -> onUpdateTab(id, null, null, false) }
                if (view != null) {
                    safelyDestroyWebView(view)
                }
                rendererCrashed = true
                return true
            }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progress = newProgress
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                activeTab?.id?.let { id -> onUpdateTab(id, title, null, null) }
            }
        }
        webView.setDownloadListener { url, userAgent, contentDisposition, _, _ ->
            showDownloadsDrawer = true
            onDownloadFile(url, contentDisposition, userAgent)
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (!isWebViewDestroyed) {
                safelyDestroyWebView(webView)
            }
        }
    }

    fun navigateTo(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return
        val resolved = when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> "https://duckduckgo.com/?q=${java.net.URLEncoder.encode(trimmed, "UTF-8")}"
        }
        urlDraft = resolved
        activeTab?.id?.let { id -> onUpdateTab(id, null, resolved, true) }
        if (rendererCrashed || isWebViewDestroyed) {
            rendererCrashed = false
            webViewGeneration++
        } else {
            runCatching { webView.loadUrl(resolved) }
        }
    }

    val isBookmarked = bookmarks.any { it.url == activeTab?.url }
    val scheme = MaterialTheme.colorScheme

    Column(modifier = modifier.fillMaxSize().background(scheme.surface)) {
        // Google Chrome Material 3 Tab Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(scheme.surfaceContainer)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val selected = tab.id == activeTab?.id
                Surface(
                    color = if (selected) scheme.primaryContainer else scheme.surfaceContainerHigh,
                    contentColor = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                    shape = CircleShape,
                    modifier = Modifier.clickable { onSelectTab(tab.id) },
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = tab.title.ifBlank { "New Tab" }.take(18),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (tabs.size > 1) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Close tab",
                                modifier = Modifier
                                    .size(14.dp)
                                    .clickable { onCloseTab(tab.id) },
                            )
                        } else {
                            Spacer(Modifier.width(6.dp))
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHigh)
                    .clickable { onNewTab("https://alpinelinux.org/downloads/") }
                    .testTag("browser_new_tab"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "New browser tab", modifier = Modifier.size(16.dp))
            }
        }

        // Google Chrome Material 3 Pill Omnibox Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(scheme.surfaceContainerLow)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    if (!rendererCrashed && !isWebViewDestroyed) {
                        runCatching { if (webView.canGoBack()) webView.goBack() }
                    }
                },
                modifier = Modifier.size(34.dp),
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = {
                    if (!rendererCrashed && !isWebViewDestroyed) {
                        runCatching { if (webView.canGoForward()) webView.goForward() }
                    }
                },
                modifier = Modifier.size(34.dp),
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = "Forward", modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = {
                    if (rendererCrashed || isWebViewDestroyed) {
                        rendererCrashed = false
                        webViewGeneration++
                    } else {
                        runCatching { webView.reload() }
                    }
                },
                modifier = Modifier.size(34.dp),
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = "Reload", modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(2.dp))
            Surface(
                color = scheme.surfaceContainerHighest,
                shape = CircleShape,
                modifier = Modifier.weight(1f),
            ) {
                Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)) {
                    BasicTextField(
                        value = urlDraft,
                        onValueChange = { urlDraft = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = InterFontFamily,
                            fontSize = 12.5.sp,
                            color = scheme.onSurface,
                        ),
                        cursorBrush = SolidColor(scheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { navigateTo(urlDraft) }),
                        modifier = Modifier.fillMaxWidth().testTag("browser_url_input"),
                    )
                }
            }
            Spacer(Modifier.width(2.dp))
            IconButton(
                onClick = { activeTab?.let { onToggleBookmark(it.title, it.url) } },
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = if (isBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = "Bookmark page",
                    tint = if (isBookmarked) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(onClick = onToggleDesktopMode, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = if (desktopMode) Icons.Outlined.DesktopWindows else Icons.Outlined.Smartphone,
                    contentDescription = if (desktopMode) "Desktop site active" else "Mobile site active",
                    tint = if (desktopMode) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(onClick = { showDownloadsDrawer = !showDownloadsDrawer }, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Download,
                    contentDescription = "Downloads",
                    tint = if (downloadState is BrowserDownloadState.Downloading) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // Bookmarks bar
        if (bookmarks.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(scheme.surfaceContainerLow)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                bookmarks.take(8).forEach { bm ->
                    Surface(
                        color = scheme.surfaceContainerHigh,
                        shape = CircleShape,
                        modifier = Modifier.clickable { navigateTo(bm.url) },
                    ) {
                        Text(
                            text = bm.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }

        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                strokeCap = StrokeCap.Round,
                modifier = Modifier.fillMaxWidth().height(3.dp),
            )
        } else {
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
        }

        // Rounded Downloads Drawer
        AnimatedVisibility(visible = showDownloadsDrawer) {
            Surface(
                color = scheme.surfaceContainerHigh,
                shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp),
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Downloads → ~/Downloads", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                        TextButton(onClick = onOpenDownloadsFolder) {
                            Icon(Icons.Outlined.FolderOpen, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Open")
                        }
                        IconButton(onClick = { showDownloadsDrawer = false }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Outlined.Close, null, modifier = Modifier.size(16.dp))
                        }
                    }
                    when (downloadState) {
                        is BrowserDownloadState.Downloading -> {
                            val bgNote = if (downloadState.backgroundSafe) " · continues in background" else ""
                            Text(
                                "${downloadState.fileName} · ${formatBytes(downloadState.bytesRead)}$bgNote",
                                style = MaterialTheme.typography.labelSmall,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LinearProgressIndicator(modifier = Modifier.weight(1f), strokeCap = StrokeCap.Round)
                                TextButton(onClick = onCancelDownload) { Text("Cancel") }
                            }
                        }
                        is BrowserDownloadState.Completed -> {
                            Text(
                                "Saved ${downloadState.file.name} (${formatBytes(downloadState.sizeBytes)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.primary,
                            )
                        }
                        is BrowserDownloadState.Failed -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Interrupted: ${downloadState.message}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.error,
                                    modifier = Modifier.weight(1f),
                                )
                                if (downloadState.canResume) {
                                    TextButton(onClick = onResumeDownload) { Text("Resume") }
                                }
                            }
                        }
                        BrowserDownloadState.Idle -> Unit
                    }
                    if (downloads.isNotEmpty()) {
                        LazyColumn(modifier = Modifier.height(78.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(downloads.take(6), key = { it.id }) { dl ->
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        dl.fileName,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        formatBytes(dl.sizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else if (downloadState is BrowserDownloadState.Idle) {
                        Text(
                            "Files downloaded here save permanently in ~/Downloads and stay available after shutdown.",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (rendererCrashed) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(scheme.surfaceContainerLowest)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = scheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(24.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Browser page stopped",
                            style = MaterialTheme.typography.titleMedium,
                            color = scheme.onSurface,
                        )
                        Text(
                            text = "The WebView renderer was interrupted by the system. Reload to restore this tab cleanly.",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = {
                                rendererCrashed = false
                                webViewGeneration++
                            },
                            shape = CircleShape,
                            modifier = Modifier.testTag("browser_recover_reload"),
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Reload Page")
                        }
                    }
                }
            }
        } else {
            key(webViewGeneration) {
                AndroidView(
                    factory = { webView },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
    }
}
