package com.example.ui.desktop

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.browser.BrowserDownloadState
import com.example.core.kernel.formatBytes
import com.example.data.local.BookmarkEntity
import com.example.data.local.DownloadEntity
import com.example.ui.theme.JetBrainsMonoFontFamily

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
    onToggleBookmark: (title: String, url: String) -> Unit,
    onOpenDownloadsFolder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.firstOrNull()
    var urlDraft by remember(activeTab?.id, activeTab?.url) { mutableStateOf(activeTab?.url.orEmpty()) }
    var progress by remember { mutableIntStateOf(0) }
    var showDownloadsDrawer by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val webView = remember {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.setSupportMultipleWindows(false)
            if (desktopMode) settings.userAgentString = DESKTOP_USER_AGENT
        }
    }

    LaunchedEffect(desktopMode) {
        webView.settings.userAgentString = if (desktopMode) DESKTOP_USER_AGENT else null
        webView.reload()
    }

    LaunchedEffect(activeTab?.id) {
        val target = activeTab?.url ?: return@LaunchedEffect
        if (webView.url != target) {
            webView.loadUrl(target)
        }
    }

    DisposableEffect(webView) {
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
            webView.destroy()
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
        webView.loadUrl(resolved)
    }

    val isBookmarked = bookmarks.any { it.url == activeTab?.url }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        // Tab Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val selected = tab.id == activeTab?.id
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (selected) MaterialTheme.colorScheme.surface
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        )
                        .border(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(6.dp),
                        )
                        .clickable { onSelectTab(tab.id) }
                        .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = tab.title.ifBlank { "New Tab" }.take(18),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (tabs.size > 1) {
                        Spacer(Modifier.width(4.dp))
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
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onNewTab("https://alpinelinux.org/downloads/") }
                    .testTag("browser_new_tab"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "New browser tab", modifier = Modifier.size(16.dp))
            }
        }

        // Toolbar / Address bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { if (webView.canGoBack()) webView.goBack() }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", modifier = Modifier.size(17.dp))
            }
            IconButton(onClick = { if (webView.canGoForward()) webView.goForward() }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = "Forward", modifier = Modifier.size(17.dp))
            }
            IconButton(onClick = { webView.reload() }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Outlined.Refresh, contentDescription = "Reload", modifier = Modifier.size(17.dp))
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.background)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                BasicTextField(
                    value = urlDraft,
                    onValueChange = { urlDraft = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { navigateTo(urlDraft) }),
                    modifier = Modifier.fillMaxWidth().testTag("browser_url_input"),
                )
            }
            IconButton(
                onClick = { activeTab?.let { onToggleBookmark(it.title, it.url) } },
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = if (isBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = "Bookmark page",
                    tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp),
                )
            }
            IconButton(onClick = onToggleDesktopMode, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = if (desktopMode) Icons.Outlined.DesktopWindows else Icons.Outlined.Smartphone,
                    contentDescription = if (desktopMode) "Desktop site active" else "Mobile site active",
                    tint = if (desktopMode) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp),
                )
            }
            IconButton(onClick = { showDownloadsDrawer = !showDownloadsDrawer }, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Download,
                    contentDescription = "Downloads",
                    tint = if (downloadState is BrowserDownloadState.Downloading) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp),
                )
            }
        }

        // Bookmarks bar
        if (bookmarks.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                bookmarks.take(8).forEach { bm ->
                    Text(
                        text = bm.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { navigateTo(bm.url) }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }

        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.fillMaxWidth().height(2.dp),
            )
        } else {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }

        // Collapsible Downloads Drawer
        AnimatedVisibility(visible = showDownloadsDrawer) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Downloads → ~/Downloads", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                        TextButton(onClick = onOpenDownloadsFolder) {
                            Icon(Icons.Outlined.FolderOpen, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Open")
                        }
                        IconButton(onClick = { showDownloadsDrawer = false }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Outlined.Close, null, modifier = Modifier.size(15.dp))
                        }
                    }
                    when (downloadState) {
                        is BrowserDownloadState.Downloading -> {
                            Text(
                                "${downloadState.fileName} · ${formatBytes(downloadState.bytesRead)}",
                                style = MaterialTheme.typography.labelSmall,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LinearProgressIndicator(modifier = Modifier.weight(1f))
                                TextButton(onClick = onCancelDownload) { Text("Cancel") }
                            }
                        }
                        is BrowserDownloadState.Completed -> {
                            Text(
                                "Saved ${downloadState.file.name} (${formatBytes(downloadState.sizeBytes)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        is BrowserDownloadState.Failed -> {
                            Text(
                                "Failed: ${downloadState.message}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        BrowserDownloadState.Idle -> Unit
                    }
                    if (downloads.isNotEmpty()) {
                        LazyColumn(modifier = Modifier.height(78.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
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
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else if (downloadState is BrowserDownloadState.Idle) {
                        Text(
                            "Files downloaded here save permanently in ~/Downloads and stay available after shutdown.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Real WebView
        AndroidView(
            factory = { webView },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
    }
}
