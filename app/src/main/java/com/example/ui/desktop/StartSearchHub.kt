package com.example.ui.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.BookmarkEntity
import com.example.data.local.DistroEntity
import com.example.data.local.SnippetEntity
import com.example.ui.theme.InterFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

enum class StartSearchScope(val label: String) {
    COMBINED("Combined"),
    LOCAL("Local"),
    INTERNET("Internet"),
}

private val searchHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .build()
}

private suspend fun fetchDuckDuckGoSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
    runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val req = Request.Builder()
            .url("https://duckduckgo.com/ac/?q=$encoded&type=list")
            .header("User-Agent", "LinCore/1.0")
            .build()
        searchHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext emptyList()
            val body = resp.body?.string().orEmpty()
            val arr = JSONArray(body)
            if (arr.length() < 2) return@withContext emptyList()
            val suggestions = arr.getJSONArray(1)
            buildList {
                for (i in 0 until minOf(suggestions.length(), 6)) {
                    val item = suggestions.optString(i)
                    if (item.isNotBlank()) add(item)
                }
            }
        }
    }.getOrDefault(emptyList())
}

@Composable
fun StartSearchHub(
    homeDir: File,
    installedDistros: List<DistroEntity>,
    snippets: List<SnippetEntity>,
    bookmarks: List<BookmarkEntity>,
    userLabel: String,
    panelBg: Color,
    accent: Color,
    accentContainer: Color,
    onAccentContainer: Color,
    textColor: Color,
    mutedColor: Color,
    dangerColor: Color,
    onOpenApp: (DesktopAppType) -> Unit,
    onOpenSettingsCategory: (LinuxSettingsCategory) -> Unit,
    onOpenAllSettings: () -> Unit = { onOpenSettingsCategory(LinuxSettingsCategory.NETWORK) },
    onOpenLocalFile: (File) -> Unit,
    onRunCommand: (String) -> Unit,
    onOpenWebUrl: (String) -> Unit,
    onToggleKeyboard: () -> Unit,
    onRestart: () -> Unit,
    onPowerOff: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf(StartSearchScope.COMBINED) }
    var localFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var webSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }

    val scheme = MaterialTheme.colorScheme

    // Scan local files once when the hub opens
    LaunchedEffect(homeDir) {
        localFiles = withContext(Dispatchers.IO) {
            runCatching {
                homeDir.walkTopDown()
                    .maxDepth(3)
                    .filter { it.isFile && !it.name.startsWith(".") }
                    .take(120)
                    .toList()
            }.getOrDefault(emptyList())
        }
    }

    // Fetch live Internet autocomplete suggestions when searching Internet or Combined
    LaunchedEffect(query, scope) {
        val trimmed = query.trim()
        if (trimmed.length < 2 || scope == StartSearchScope.LOCAL) {
            webSuggestions = emptyList()
            return@LaunchedEffect
        }
        delay(220L)
        webSuggestions = fetchDuckDuckGoSuggestions(trimmed)
    }

    val trimmedQuery = query.trim()
    val qLower = trimmedQuery.lowercase()

    val matchedApps = remember(qLower) {
        if (qLower.isEmpty()) DesktopAppType.entries
        else DesktopAppType.entries.filter {
            it.label.lowercase().contains(qLower) ||
                it.shortLabel.lowercase().contains(qLower) ||
                it.id.lowercase().contains(qLower)
        }
    }
    val matchedSettings = remember(qLower) {
        if (qLower.isEmpty()) emptyList()
        else LinuxSettingsCategory.entries.filter { it.matches(qLower) }
    }
    val matchedFiles = remember(qLower, localFiles) {
        if (qLower.isEmpty()) localFiles.take(4)
        else localFiles.filter { it.name.lowercase().contains(qLower) }.take(8)
    }
    val matchedSnippets = remember(qLower, snippets) {
        if (qLower.isEmpty()) emptyList()
        else snippets.filter {
            it.title.lowercase().contains(qLower) ||
                it.command.lowercase().contains(qLower) ||
                it.category.lowercase().contains(qLower)
        }.take(5)
    }
    val matchedBookmarks = remember(qLower, bookmarks) {
        if (qLower.isEmpty()) emptyList()
        else bookmarks.filter {
            it.title.lowercase().contains(qLower) || it.url.lowercase().contains(qLower)
        }.take(5)
    }

    fun launchWebSearch(searchText: String, engine: String = "ddg") {
        val enc = URLEncoder.encode(searchText, "UTF-8")
        val url = when (engine) {
            "google" -> "https://www.google.com/search?q=$enc"
            "wiki" -> "https://en.wikipedia.org/wiki/Special:Search?search=$enc"
            "arch" -> "https://wiki.archlinux.org/index.php?search=$enc"
            "github" -> "https://github.com/search?q=$enc"
            "ubuntu" -> "https://askubuntu.com/search?q=$enc"
            else -> "https://duckduckgo.com/?q=$enc"
        }
        onDismiss()
        onOpenWebUrl(url)
    }

    Surface(
        color = panelBg,
        shape = RoundedCornerShape(28.dp),
        shadowElevation = 14.dp,
        tonalElevation = 6.dp,
        modifier = modifier
            .widthIn(min = 310.dp, max = 420.dp)
            .fillMaxWidth(0.94f)
            .heightIn(max = 580.dp)
            .testTag("start_search_hub"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Global Search Bar
            Surface(
                color = scheme.surfaceContainerHighest,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Search apps, settings, files, web…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = mutedColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                fontFamily = InterFontFamily,
                                fontSize = 14.sp,
                                color = textColor,
                            ),
                            cursorBrush = SolidColor(accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    if (trimmedQuery.isNotEmpty() && scope != StartSearchScope.LOCAL) {
                                        launchWebSearch(trimmedQuery)
                                    }
                                },
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("start_search_input"),
                        )
                    }
                    if (query.isNotEmpty()) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = "Clear search",
                            tint = mutedColor,
                            modifier = Modifier.size(18.dp).clickable { query = "" },
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // 3 Search Scope Chips: Combined / Local / Internet
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StartSearchScope.entries.forEach { tab ->
                    val selected = scope == tab
                    Surface(
                        color = if (selected) accentContainer else scheme.surfaceContainerHigh,
                        contentColor = if (selected) onAccentContainer else mutedColor,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { scope = tab }
                            .testTag("start_scope_${tab.name.lowercase()}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = tab.label,
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Scrollable Results / Home Grid
            LazyColumn(
                modifier = Modifier.weight(1f, fill = false).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val showLocal = scope == StartSearchScope.COMBINED || scope == StartSearchScope.LOCAL
                val showInternet = scope == StartSearchScope.COMBINED || scope == StartSearchScope.INTERNET

                if (trimmedQuery.isEmpty()) {
                    if (showLocal) {
                        item { SectionLabel("All Linux Apps", mutedColor) }
                        item {
                            val rows = DesktopAppType.entries.chunked(5)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                rows.forEach { chunk ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        chunk.forEach { app ->
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable { onOpenApp(app) }
                                                    .padding(vertical = 6.dp, horizontal = 2.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(accentContainer),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(app.icon(), contentDescription = app.label, tint = onAccentContainer, modifier = Modifier.size(20.dp))
                                                }
                                                Text(
                                                    text = app.shortLabel,
                                                    fontFamily = InterFontFamily,
                                                    fontSize = 10.sp,
                                                    color = textColor,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center,
                                                )
                                            }
                                        }
                                        repeat(5 - chunk.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }

                        item { Spacer(Modifier.height(4.dp)) }
                        item { SectionLabel("Quick System Settings", mutedColor) }
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                QuickSettingChip("Wi-Fi", Icons.Outlined.Wifi, scheme.surfaceContainerHigh, textColor) {
                                    onOpenSettingsCategory(LinuxSettingsCategory.NETWORK)
                                }
                                QuickSettingChip("Bluetooth", Icons.Outlined.Bluetooth, scheme.surfaceContainerHigh, textColor) {
                                    onOpenSettingsCategory(LinuxSettingsCategory.BLUETOOTH)
                                }
                                QuickSettingChip("Display", Icons.Outlined.DesktopWindows, scheme.surfaceContainerHigh, textColor) {
                                    onOpenSettingsCategory(LinuxSettingsCategory.DISPLAYS)
                                }
                                QuickSettingChip("Sound", Icons.Outlined.VolumeUp, scheme.surfaceContainerHigh, textColor) {
                                    onOpenSettingsCategory(LinuxSettingsCategory.SOUND)
                                }
                                QuickSettingChip("Power", Icons.Outlined.Bolt, scheme.surfaceContainerHigh, textColor) {
                                    onOpenSettingsCategory(LinuxSettingsCategory.POWER)
                                }
                                QuickSettingChip("Keyboard", Icons.Outlined.Keyboard, scheme.surfaceContainerHigh, textColor) {
                                    onDismiss()
                                    onToggleKeyboard()
                                }
                            }
                        }

                        if (installedDistros.isNotEmpty()) {
                            item { Spacer(Modifier.height(2.dp)) }
                            item { SectionLabel("Installed Distros", mutedColor) }
                            items(installedDistros.take(3)) { d ->
                                HubResultRow(
                                    icon = Icons.Outlined.Layers,
                                    title = d.name,
                                    subtitle = "${d.arch} · ${d.packageManager}",
                                    accent = accent,
                                    textColor = textColor,
                                    mutedColor = mutedColor,
                                    onClick = { onOpenApp(DesktopAppType.DISTROS) },
                                )
                            }
                        }

                        if (matchedFiles.isNotEmpty()) {
                            item { Spacer(Modifier.height(2.dp)) }
                            item { SectionLabel("Recent Files", mutedColor) }
                            items(matchedFiles.take(3)) { f ->
                                HubResultRow(
                                    icon = Icons.Outlined.InsertDriveFile,
                                    title = f.name,
                                    subtitle = f.parentFile?.name ?: "~",
                                    accent = accent,
                                    textColor = textColor,
                                    mutedColor = mutedColor,
                                    onClick = { onOpenLocalFile(f) },
                                )
                            }
                        }
                    }

                    if (showInternet) {
                        item { Spacer(Modifier.height(2.dp)) }
                        item { SectionLabel("Web & Firefox", mutedColor) }
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                QuickSettingChip("Firefox Home", Icons.Outlined.Language, accentContainer, onAccentContainer) {
                                    onDismiss()
                                    onOpenWebUrl(FIREFOX_HOME_URL)
                                }
                                QuickSettingChip("DuckDuckGo", Icons.Outlined.Public, scheme.surfaceContainerHigh, textColor) {
                                    onDismiss()
                                    onOpenWebUrl("https://duckduckgo.com/")
                                }
                                QuickSettingChip("GitHub", Icons.Outlined.Public, scheme.surfaceContainerHigh, textColor) {
                                    onDismiss()
                                    onOpenWebUrl("https://github.com/")
                                }
                                QuickSettingChip("Arch Wiki", Icons.Outlined.Public, scheme.surfaceContainerHigh, textColor) {
                                    onDismiss()
                                    onOpenWebUrl("https://wiki.archlinux.org/")
                                }
                            }
                        }
                    }
                } else {
                    // Active Search Query Results
                    if (showLocal) {
                        if (matchedApps.isNotEmpty()) {
                            item { SectionLabel("Local · Apps", mutedColor) }
                            items(matchedApps) { app ->
                                HubResultRow(
                                    icon = app.icon(),
                                    title = app.label,
                                    subtitle = "Open application",
                                    accent = accent,
                                    textColor = textColor,
                                    mutedColor = mutedColor,
                                    onClick = { onOpenApp(app) },
                                )
                            }
                        }
                        if (matchedSettings.isNotEmpty()) {
                            item { SectionLabel("Local · Linux Settings", mutedColor) }
                            items(matchedSettings) { cat ->
                                HubResultRow(
                                    icon = cat.icon(),
                                    title = cat.title,
                                    subtitle = cat.subtitle,
                                    accent = accent,
                                    textColor = textColor,
                                    mutedColor = mutedColor,
                                    onClick = { onOpenSettingsCategory(cat) },
                                )
                            }
                        }
                        if (matchedFiles.isNotEmpty()) {
                            item { SectionLabel("Local · Files", mutedColor) }
                            items(matchedFiles) { f ->
                                HubResultRow(
                                    icon = Icons.Outlined.InsertDriveFile,
                                    title = f.name,
                                    subtitle = f.parentFile?.absolutePath?.substringAfter("/files/home")?.let { "~$it" } ?: "~",
                                    accent = accent,
                                    textColor = textColor,
                                    mutedColor = mutedColor,
                                    onClick = { onOpenLocalFile(f) },
                                )
                            }
                        }
                        if (matchedSnippets.isNotEmpty()) {
                            item { SectionLabel("Local · Commands", mutedColor) }
                            items(matchedSnippets) { s ->
                                HubResultRow(
                                    icon = Icons.Outlined.Terminal,
                                    title = s.title,
                                    subtitle = s.command,
                                    accent = accent,
                                    textColor = textColor,
                                    mutedColor = mutedColor,
                                    onClick = {
                                        onDismiss()
                                        onRunCommand(s.command)
                                    },
                                )
                            }
                        }
                        if (matchedBookmarks.isNotEmpty()) {
                            item { SectionLabel("Local · Bookmarks", mutedColor) }
                            items(matchedBookmarks) { bm ->
                                HubResultRow(
                                    icon = Icons.Outlined.Bookmark,
                                    title = bm.title,
                                    subtitle = bm.url,
                                    accent = accent,
                                    textColor = textColor,
                                    mutedColor = mutedColor,
                                    onClick = {
                                        onDismiss()
                                        onOpenWebUrl(bm.url)
                                    },
                                )
                            }
                        }
                        if (scope == StartSearchScope.LOCAL &&
                            matchedApps.isEmpty() && matchedSettings.isEmpty() &&
                            matchedFiles.isEmpty() && matchedSnippets.isEmpty() && matchedBookmarks.isEmpty()
                        ) {
                            item {
                                Text(
                                    text = "No local matches for \"$trimmedQuery\". Switch to Combined or Internet to search the web.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = mutedColor,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }

                    if (showInternet) {
                        item { SectionLabel("Internet · Search via Firefox", mutedColor) }
                        item {
                            HubResultRow(
                                icon = Icons.Outlined.Public,
                                title = "Search \"$trimmedQuery\" on DuckDuckGo",
                                subtitle = "Opens directly in Firefox",
                                accent = accent,
                                textColor = textColor,
                                mutedColor = mutedColor,
                                onClick = { launchWebSearch(trimmedQuery, "ddg") },
                            )
                        }
                        items(webSuggestions) { sug ->
                            HubResultRow(
                                icon = Icons.Outlined.Search,
                                title = sug,
                                subtitle = "Web suggestion · Firefox",
                                accent = accent,
                                textColor = textColor,
                                mutedColor = mutedColor,
                                onClick = { launchWebSearch(sug, "ddg") },
                            )
                        }
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                QuickSettingChip("Google", Icons.Outlined.Public, scheme.surfaceContainerHigh, textColor) {
                                    launchWebSearch(trimmedQuery, "google")
                                }
                                QuickSettingChip("Wikipedia", Icons.Outlined.Public, scheme.surfaceContainerHigh, textColor) {
                                    launchWebSearch(trimmedQuery, "wiki")
                                }
                                QuickSettingChip("GitHub", Icons.Outlined.Public, scheme.surfaceContainerHigh, textColor) {
                                    launchWebSearch(trimmedQuery, "github")
                                }
                                QuickSettingChip("Arch Wiki", Icons.Outlined.Public, scheme.surfaceContainerHigh, textColor) {
                                    launchWebSearch(trimmedQuery, "arch")
                                }
                                QuickSettingChip("Ask Ubuntu", Icons.Outlined.Public, scheme.surfaceContainerHigh, textColor) {
                                    launchWebSearch(trimmedQuery, "ubuntu")
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(
                color = scheme.outlineVariant.copy(alpha = 0.55f),
                modifier = Modifier.padding(vertical = 8.dp),
            )

            // Bottom System Bar: User + Full Settings + Restart + Power Off
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = scheme.surfaceContainerHigh,
                    shape = CircleShape,
                    modifier = Modifier.clickable { onOpenSettingsCategory(LinuxSettingsCategory.ABOUT) },
                ) {
                    Text(
                        text = userLabel,
                        fontFamily = InterFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = textColor,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = onOpenAllSettings,
                    modifier = Modifier.testTag("start_hub_settings_button"),
                ) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Linux Settings", tint = textColor, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { onDismiss(); onRestart() }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Restart Desktop", tint = mutedColor, modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = { onDismiss(); onPowerOff() },
                    modifier = Modifier.testTag("start_hub_power_button"),
                ) {
                    Icon(Icons.Outlined.PowerSettingsNew, contentDescription = "Power menu", tint = dangerColor, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String, color: Color) {
    Text(
        text = text,
        fontFamily = InterFontFamily,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        color = color,
        modifier = Modifier.padding(start = 6.dp, top = 4.dp, bottom = 2.dp),
    )
}

@Composable
private fun QuickSettingChip(
    label: String,
    icon: ImageVector,
    bg: Color,
    fg: Color,
    onClick: () -> Unit,
) {
    Surface(
        color = bg,
        shape = CircleShape,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
            Text(label, fontFamily = InterFontFamily, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = fg)
        }
    }
}

@Composable
private fun HubResultRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    textColor: Color,
    mutedColor: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontFamily = InterFontFamily, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = textColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, fontFamily = InterFontFamily, fontSize = 11.sp, color = mutedColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
