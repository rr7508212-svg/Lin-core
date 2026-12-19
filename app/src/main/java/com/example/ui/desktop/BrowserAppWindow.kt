package com.example.ui.desktop

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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

const val FIREFOX_HOME_URL = "about:firefox-home"
private const val FIREFOX_LINUX_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64; rv:128.0) Gecko/20100101 Firefox/128.0"

private fun buildFirefoxHomeHtml(dark: Boolean): String {
    val bg = if (dark) "#1C1B22" else "#F9F9FB"
    val surface = if (dark) "#2B2A33" else "#FFFFFF"
    val text = if (dark) "#FBFBFE" else "#15141A"
    val muted = if (dark) "#B1B1B3" else "#5B5B66"
    val border = if (dark) "#42414D" else "#DCDCE2"
    val accent = if (dark) "#FF7139" else "#E25822"
    return """
        <!DOCTYPE html>
        <html lang="en">
        <head>
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <style>
          * { box-sizing: border-box; margin: 0; padding: 0; }
          body { font-family: -apple-system, Roboto, sans-serif; background: $bg; color: $text; padding: 28px 18px 40px; }
          .brand { display: flex; flex-direction: column; align-items: center; gap: 10px; margin-bottom: 22px; }
          .logo { width: 58px; height: 58px; border-radius: 50%; background: linear-gradient(135deg, #FF9800 0%, #FF4F5E 48%, #7542E5 100%); display: flex; align-items: center; justify-content: center; box-shadow: 0 8px 24px rgba(117,66,229,0.28); }
          .logo span { color: #FFF; font-weight: 800; font-size: 24px; letter-spacing: -1px; }
          h1 { font-size: 22px; font-weight: 700; letter-spacing: -0.3px; }
          .sub { font-size: 12px; color: $muted; }
          .search { display: flex; gap: 8px; max-width: 520px; margin: 0 auto 26px; }
          input { flex: 1; padding: 13px 16px; border-radius: 999px; border: 1px solid $border; background: $surface; color: $text; font-size: 14px; outline: none; }
          input:focus { border-color: $accent; }
          button { padding: 0 18px; border-radius: 999px; border: none; background: $accent; color: #FFF; font-weight: 600; font-size: 13px; cursor: pointer; }
          .section { max-width: 520px; margin: 0 auto; }
          .label { font-size: 11px; font-weight: 600; text-transform: uppercase; letter-spacing: 0.6px; color: $muted; margin-bottom: 12px; }
          .grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; }
          a.tile { display: flex; flex-direction: column; align-items: center; gap: 6px; text-decoration: none; color: $text; font-size: 11px; text-align: center; }
          .icon { width: 48px; height: 48px; border-radius: 14px; background: $surface; border: 1px solid $border; display: flex; align-items: center; justify-content: center; font-weight: 700; font-size: 16px; color: $accent; }
        </style>
        </head>
        <body>
          <div class="brand">
            <div class="logo"><span>FF</span></div>
            <h1>Firefox Home</h1>
            <div class="sub">Linux Desktop Browser Mode</div>
          </div>
          <form class="search" action="https://duckduckgo.com/" method="GET">
            <input name="q" placeholder="Search the web or enter address…" />
            <button type="submit">Go</button>
          </form>
          <div class="section">
            <div class="label">Shortcuts</div>
            <div class="grid">
              <a class="tile" href="https://duckduckgo.com/"><div class="icon">D</div><span>DuckDuckGo</span></a>
              <a class="tile" href="https://www.mozilla.org/en-US/firefox/"><div class="icon">M</div><span>Mozilla</span></a>
              <a class="tile" href="https://github.com/"><div class="icon">GH</div><span>GitHub</span></a>
              <a class="tile" href="https://wiki.archlinux.org/"><div class="icon">AW</div><span>Arch Wiki</span></a>
              <a class="tile" href="https://alpinelinux.org/downloads/"><div class="icon">AL</div><span>Alpine</span></a>
              <a class="tile" href="https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/"><div class="icon">UB</div><span>Ubuntu</span></a>
              <a class="tile" href="https://www.kernel.org/"><div class="icon">K</div><span>Kernel.org</span></a>
              <a class="tile" href="https://flathub.org/"><div class="icon">FH</div><span>Flathub</span></a>
            </div>
          </div>
        </body>
        </html>
    """.trimIndent()
}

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
    var pendingFileChooser by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        pendingFileChooser?.onReceiveValue(if (uris.isEmpty()) null else uris.toTypedArray())
        pendingFileChooser = null
    }

    val isDark = androidx.compose.foundation.isSystemInDarkTheme()
    val webView = remember(webViewGeneration) {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.setSupportZoom(true)
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.setSupportMultipleWindows(false)
            settings.allowContentAccess = true
            settings.allowFileAccess = false
            settings.mediaPlaybackRequiresUserGesture = false
            runCatching {
                val cm = CookieManager.getInstance()
                cm.setAcceptCookie(true)
                cm.setAcceptThirdPartyCookies(this, true)
            }
            if (desktopMode) settings.userAgentString = FIREFOX_LINUX_USER_AGENT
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

    fun loadTargetUrl(target: String) {
        if (target == FIREFOX_HOME_URL || target.isBlank()) {
            runCatching {
                webView.loadDataWithBaseURL(
                    "https://www.mozilla.org/",
                    buildFirefoxHomeHtml(dark = isDark),
                    "text/html",
                    "UTF-8",
                    null,
                )
            }
        } else {
            runCatching { webView.loadUrl(target) }
        }
    }

    LaunchedEffect(webView, desktopMode, rendererCrashed) {
        if (!rendererCrashed && !isWebViewDestroyed && lastAppliedDesktopMode != desktopMode) {
            lastAppliedDesktopMode = desktopMode
            runCatching {
                webView.settings.userAgentString = if (desktopMode) FIREFOX_LINUX_USER_AGENT else null
                if (activeTab?.url == FIREFOX_HOME_URL) loadTargetUrl(FIREFOX_HOME_URL) else webView.reload()
            }
        }
    }

    LaunchedEffect(webView, activeTab?.id, activeTab?.url, rendererCrashed) {
        val target = activeTab?.url ?: FIREFOX_HOME_URL
        if (!rendererCrashed && !isWebViewDestroyed) {
            val currentUrl = webView.url
            if (target == FIREFOX_HOME_URL) {
                if (currentUrl == null || !currentUrl.startsWith("https://www.mozilla.org/")) {
                    loadTargetUrl(FIREFOX_HOME_URL)
                }
            } else if (currentUrl != target) {
                loadTargetUrl(target)
            }
        }
    }

    DisposableEffect(webView, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (isWebViewDestroyed) return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_PAUSE -> runCatching {
                    CookieManager.getInstance().flush()
                    webView.onPause()
                }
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
                if (url == "https://www.mozilla.org/" && activeTab?.url == FIREFOX_HOME_URL) {
                    urlDraft = ""
                    return
                }
                activeTab?.id?.let { id -> onUpdateTab(id, null, url, true) }
                if (url != null) urlDraft = url
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                runCatching { CookieManager.getInstance().flush() }
                if (url == "https://www.mozilla.org/" && activeTab?.url == FIREFOX_HOME_URL) {
                    activeTab?.id?.let { id -> onUpdateTab(id, "Firefox Home", FIREFOX_HOME_URL, false) }
                    return
                }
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

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?,
            ): Boolean {
                pendingFileChooser?.onReceiveValue(null)
                pendingFileChooser = filePathCallback
                val mimeTypes = fileChooserParams?.acceptTypes
                    ?.filter { it.isNotBlank() }
                    ?.toTypedArray()
                    ?.takeIf { it.isNotEmpty() }
                    ?: arrayOf("*/*")
                return runCatching {
                    fileChooserLauncher.launch(mimeTypes)
                    true
                }.getOrElse {
                    pendingFileChooser?.onReceiveValue(null)
                    pendingFileChooser = null
                    false
                }
            }
        }
        webView.setDownloadListener { url, userAgent, contentDisposition, _, _ ->
            showDownloadsDrawer = true
            onDownloadFile(url, contentDisposition, userAgent)
        }
        onDispose {
            pendingFileChooser?.onReceiveValue(null)
            pendingFileChooser = null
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
            trimmed == FIREFOX_HOME_URL -> FIREFOX_HOME_URL
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> "https://duckduckgo.com/?q=${java.net.URLEncoder.encode(trimmed, "UTF-8")}"
        }
        urlDraft = if (resolved == FIREFOX_HOME_URL) "" else resolved
        activeTab?.id?.let { id ->
            val label = if (resolved == FIREFOX_HOME_URL) "Firefox Home" else null
            onUpdateTab(id, label, resolved, resolved != FIREFOX_HOME_URL)
        }
        if (rendererCrashed || isWebViewDestroyed) {
            rendererCrashed = false
            webViewGeneration++
        } else {
            loadTargetUrl(resolved)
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
                    .clickable { onNewTab(FIREFOX_HOME_URL) }
                    .testTag("browser_new_tab"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "New Firefox tab", modifier = Modifier.size(16.dp))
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
                    } else if (activeTab?.url == FIREFOX_HOME_URL) {
                        loadTargetUrl(FIREFOX_HOME_URL)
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
