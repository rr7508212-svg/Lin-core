package com.example.ui.desktop

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.kernel.KernelSnapshot
import com.example.core.power.PowerProfileMode
import com.example.core.power.PowerTelemetrySnapshot
import com.example.core.shellconfig.ShellConfig
import com.example.data.local.DistroEntity
import com.example.data.local.UserPreferences
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LinCoreMotion
import java.io.File

@Composable
fun LinuxSettingsWindow(
    initialCategory: LinuxSettingsCategory?,
    openToDetailToken: Int = 0,
    preferences: UserPreferences,
    shellConfig: ShellConfig,
    kernelSnapshot: KernelSnapshot,
    powerTelemetry: PowerTelemetrySnapshot,
    installedDistros: List<DistroEntity>,
    cacheDir: File,
    onSelectCategory: (LinuxSettingsCategory) -> Unit,
    onDarkThemeChange: (Boolean) -> Unit,
    onHideStatusBarChange: (Boolean) -> Unit,
    onPaletteChange: (String) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onExtraKeysChange: (Boolean) -> Unit,
    onAutoScrollChange: (Boolean) -> Unit,
    onSaveProotPath: (String) -> Unit,
    onSelectPowerMode: (PowerProfileMode) -> Unit,
    onUpdateShellConfig: (ShellConfig) -> Unit,
    onApplyShellPreset: (String) -> Unit,
    onClearHistory: () -> Unit,
    onClearCache: () -> Unit,
    onOpenApp: (DesktopAppType) -> Unit,
    onOpenDockEditor: () -> Unit = {},
    onRunProbe: (String) -> Unit,
    onToggleKeyboard: () -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var selectedCategory by remember { mutableStateOf(initialCategory ?: LinuxSettingsCategory.NETWORK) }
    var searchQuery by remember { mutableStateOf("") }
    // On compact phones, start on the full category list unless a specific category was explicitly requested.
    var compactShowDetail by remember { mutableStateOf(false) }

    LaunchedEffect(initialCategory, openToDetailToken) {
        if (initialCategory != null) {
            selectedCategory = initialCategory
            compactShowDetail = true
        } else {
            compactShowDetail = false
        }
    }

    val filteredCategories = remember(searchQuery) {
        LinuxSettingsCategory.entries.filter { it.matches(searchQuery) }
    }

    fun copyDiagnostics() {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("LinCore System Report", kernelSnapshot.formatDiagnosticReport()))
        onToast("Copied system report")
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.surfaceContainerLowest),
    ) {
        val twoPane = maxWidth >= 560.dp

        if (twoPane) {
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .width(210.dp)
                        .fillMaxHeight()
                        .background(scheme.surfaceContainerLow)
                        .padding(10.dp),
                ) {
                    SettingsSearchBar(query = searchQuery, onQueryChange = { searchQuery = it })
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        items(filteredCategories, key = { it.id }) { cat ->
                            val active = cat == selectedCategory
                            SettingsCategoryRow(
                                category = cat,
                                selected = active,
                                showSubtitle = false,
                                onClick = {
                                    selectedCategory = cat
                                    onSelectCategory(cat)
                                },
                            )
                        }
                    }
                }
                VerticalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                AnimatedContent(
                    targetState = selectedCategory,
                    transitionSpec = {
                        (fadeIn(LinCoreMotion.MediumFade) +
                            slideInHorizontally(LinCoreMotion.SmoothOffsetSpring) { it / 16 })
                            .togetherWith(
                                fadeOut(LinCoreMotion.QuickFadeOut) +
                                    slideOutHorizontally(LinCoreMotion.SnappyOffsetSpring) { -it / 24 },
                            )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    label = "settings_two_pane_detail",
                ) { cat ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                    ) {
                        Text(
                            text = cat.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = cat.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(14.dp))
                        LinuxSettingsDetailContent(
                            category = cat,
                            preferences = preferences,
                            shellConfig = shellConfig,
                            kernelSnapshot = kernelSnapshot,
                            powerTelemetry = powerTelemetry,
                            installedDistros = installedDistros,
                            cacheDir = cacheDir,
                            onDarkThemeChange = onDarkThemeChange,
                            onHideStatusBarChange = onHideStatusBarChange,
                            onPaletteChange = onPaletteChange,
                            onFontSizeChange = onFontSizeChange,
                            onExtraKeysChange = onExtraKeysChange,
                            onAutoScrollChange = onAutoScrollChange,
                            onSaveProotPath = onSaveProotPath,
                            onSelectPowerMode = onSelectPowerMode,
                            onUpdateShellConfig = onUpdateShellConfig,
                            onApplyShellPreset = onApplyShellPreset,
                            onClearHistory = onClearHistory,
                            onClearCache = onClearCache,
                            onOpenApp = onOpenApp,
                            onOpenDockEditor = onOpenDockEditor,
                            onRunProbe = onRunProbe,
                            onToggleKeyboard = onToggleKeyboard,
                            onCopyDiagnostics = ::copyDiagnostics,
                            onToast = onToast,
                        )
                    }
                }
            }
        } else {
            AnimatedContent(
                targetState = compactShowDetail,
                transitionSpec = {
                    if (targetState) {
                        (slideInHorizontally(LinCoreMotion.SmoothOffsetSpring) { it } +
                            fadeIn(LinCoreMotion.QuickFadeIn))
                            .togetherWith(
                                slideOutHorizontally(LinCoreMotion.SmoothOffsetSpring) { -it / 4 } +
                                    fadeOut(LinCoreMotion.QuickFadeOut),
                            )
                    } else {
                        (slideInHorizontally(LinCoreMotion.SmoothOffsetSpring) { -it / 4 } +
                            fadeIn(LinCoreMotion.QuickFadeIn))
                            .togetherWith(
                                slideOutHorizontally(LinCoreMotion.SmoothOffsetSpring) { it } +
                                    fadeOut(LinCoreMotion.QuickFadeOut),
                            )
                    }
                },
                modifier = Modifier.fillMaxSize(),
                label = "settings_compact_nav",
            ) { showDetail ->
                if (!showDetail) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                    ) {
                        SettingsSearchBar(query = searchQuery, onQueryChange = { searchQuery = it })
                        Spacer(Modifier.height(8.dp))
                        LiveConnectionSummaryBanner(
                            onClick = {
                                selectedCategory = LinuxSettingsCategory.NETWORK
                                onSelectCategory(LinuxSettingsCategory.NETWORK)
                                compactShowDetail = true
                            },
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(filteredCategories, key = { it.id }) { cat ->
                                SettingsCategoryRow(
                                    category = cat,
                                    selected = false,
                                    showSubtitle = true,
                                    onClick = {
                                        selectedCategory = cat
                                        onSelectCategory(cat)
                                        compactShowDetail = true
                                    },
                                )
                            }
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(scheme.surfaceContainerLow)
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = { compactShowDetail = false }) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "All Settings")
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(selectedCategory.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    selectedCategory.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp),
                        ) {
                            LinuxSettingsDetailContent(
                                category = selectedCategory,
                                preferences = preferences,
                                shellConfig = shellConfig,
                                kernelSnapshot = kernelSnapshot,
                                powerTelemetry = powerTelemetry,
                                installedDistros = installedDistros,
                                cacheDir = cacheDir,
                                onDarkThemeChange = onDarkThemeChange,
                                onHideStatusBarChange = onHideStatusBarChange,
                                onPaletteChange = onPaletteChange,
                                onFontSizeChange = onFontSizeChange,
                                onExtraKeysChange = onExtraKeysChange,
                                onAutoScrollChange = onAutoScrollChange,
                                onSaveProotPath = onSaveProotPath,
                                onSelectPowerMode = onSelectPowerMode,
                                onUpdateShellConfig = onUpdateShellConfig,
                                onApplyShellPreset = onApplyShellPreset,
                                onClearHistory = onClearHistory,
                                onClearCache = onClearCache,
                                onOpenApp = onOpenApp,
                                onOpenDockEditor = onOpenDockEditor,
                                onRunProbe = onRunProbe,
                                onToggleKeyboard = onToggleKeyboard,
                                onCopyDiagnostics = ::copyDiagnostics,
                                onToast = onToast,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.surfaceContainerHighest,
        shape = CircleShape,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Outlined.Search, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text("Search settings…", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(fontFamily = InterFontFamily, fontSize = 13.sp, color = scheme.onSurface),
                    cursorBrush = SolidColor(scheme.primary),
                    modifier = Modifier.fillMaxWidth().testTag("linux_settings_search"),
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = "Clear",
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp).clickable { onQueryChange("") },
                )
            }
        }
    }
}

@Composable
private fun SettingsCategoryRow(
    category: LinuxSettingsCategory,
    selected: Boolean,
    showSubtitle: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) scheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .testTag("settings_cat_${category.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (selected) scheme.primary.copy(alpha = 0.16f) else scheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = category.icon(),
                contentDescription = null,
                tint = if (selected) scheme.onPrimaryContainer else scheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                category.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (showSubtitle) {
                Text(
                    category.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
