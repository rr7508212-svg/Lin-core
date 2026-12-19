package com.example.ui.desktop

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.StatFs
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.kernel.KernelSnapshot
import com.example.core.kernel.formatBytes
import com.example.core.kernel.formatKb
import com.example.core.power.PowerProfileMode
import com.example.core.power.PowerTelemetrySnapshot
import com.example.core.shellconfig.ShellConfig
import com.example.core.shellconfig.ShellPreset
import com.example.data.local.DistroEntity
import com.example.data.local.UserPreferences
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TerminalPalettes
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal fun openAndroidSettings(context: Context, action: String, onToast: (String) -> Unit) {
    runCatching {
        context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            onToast("System settings unavailable on this device")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LinuxSettingsDetailContent(
    category: LinuxSettingsCategory,
    preferences: UserPreferences,
    shellConfig: ShellConfig,
    kernelSnapshot: KernelSnapshot,
    powerTelemetry: PowerTelemetrySnapshot,
    installedDistros: List<DistroEntity>,
    cacheDir: File,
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
    onRunProbe: (String) -> Unit,
    onToggleKeyboard: () -> Unit,
    onCopyDiagnostics: () -> Unit,
    onToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (category) {
            LinuxSettingsCategory.NETWORK -> {
                val cm = remember { context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager }
                val activeCaps = remember(cm) {
                    runCatching { cm?.getNetworkCapabilities(cm.activeNetwork) }.getOrNull()
                }
                val connLabel = when {
                    activeCaps == null -> "Offline"
                    activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi Connected"
                    activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data Connected"
                    activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet Connected"
                    activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN Active"
                    else -> "Connected"
                }
                val hasInternet = activeCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
                SettingsSectionCard("Connection Status") {
                    InfoRow("Link State", connLabel)
                    InfoRow("Internet", if (hasInternet) "Available" else "Limited / Offline")
                    InfoRow("Default DNS", "1.1.1.1 / 8.8.8.8 (chroot resolv.conf)")
                }
                SettingsActionRow("Open Wi-Fi Settings") { openAndroidSettings(context, Settings.ACTION_WIFI_SETTINGS, onToast) }
                SettingsActionRow("Network & Hotspot Settings") { openAndroidSettings(context, Settings.ACTION_WIRELESS_SETTINGS, onToast) }
                SettingsActionRow("Data Usage Settings") { openAndroidSettings(context, Settings.ACTION_DATA_USAGE_SETTINGS, onToast) }
                FilledTonalButton(
                    onClick = { onRunProbe("ip addr 2>/dev/null || cat /proc/net/dev") },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Inspect Interfaces in Terminal")
                }
            }

            LinuxSettingsCategory.BLUETOOTH -> {
                SettingsSectionCard("Bluetooth Adapter") {
                    Text(
                        "Manage Bluetooth headphones, keyboards, mice, and file sharing using Android's system Bluetooth stack.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    InfoRow("Hardware Support", if (context.packageManager.hasSystemFeature("android.hardware.bluetooth")) "Available" else "Not present")
                }
                SettingsActionRow("Open Bluetooth Settings") { openAndroidSettings(context, Settings.ACTION_BLUETOOTH_SETTINGS, onToast) }
            }

            LinuxSettingsCategory.APPEARANCE -> {
                SettingsSectionCard("Theme & Style") {
                    SettingsSwitchRow("Dark Theme", "Google Material 3 dark surface scheme", preferences.darkTheme, onDarkThemeChange)
                    InfoRow("Dynamic Color", if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) "Material You Active (Android 12+)" else "Baseline Google Blue")
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                    Text("Desktop Layout Preset", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ShellPreset.entries.filter { it != ShellPreset.CUSTOM }.forEach { preset ->
                            val selected = shellConfig.presetId == preset.id
                            Surface(
                                color = if (selected) scheme.primaryContainer else scheme.surfaceContainerHighest,
                                shape = CircleShape,
                                modifier = Modifier.clickable { onApplyShellPreset(preset.id) },
                            ) {
                                Text(
                                    preset.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
                SettingsSectionCard("Panel & Desktop") {
                    SettingsSwitchRow(
                        "Panel at Top",
                        "Off places the taskbar shelf at the bottom",
                        shellConfig.panelPosition == "top",
                    ) { atTop ->
                        onUpdateShellConfig(shellConfig.copy(panelPosition = if (atTop) "top" else "bottom", presetId = "custom"))
                    }
                    SettingsSwitchRow("Show Floating Dock", "Pinned quick-launch pill dock", shellConfig.showDock) {
                        onUpdateShellConfig(shellConfig.copy(showDock = it, presetId = "custom"))
                    }
                    SettingsSwitchRow("Show Desktop Icons", "Display app icon grid on wallpaper", shellConfig.showDesktopIcons) {
                        onUpdateShellConfig(shellConfig.copy(showDesktopIcons = it, presetId = "custom"))
                    }
                    Text("Wallpaper Dim (${(shellConfig.wallpaperDimAlpha * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = shellConfig.wallpaperDimAlpha,
                        onValueChange = { onUpdateShellConfig(shellConfig.copy(wallpaperDimAlpha = it, presetId = "custom")) },
                        valueRange = 0f..0.75f,
                    )
                    Text("Desktop Icon Columns (${shellConfig.desktopGridColumns})", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = shellConfig.desktopGridColumns.toFloat(),
                        onValueChange = { onUpdateShellConfig(shellConfig.copy(desktopGridColumns = it.toInt(), presetId = "custom")) },
                        valueRange = 2f..5f,
                        steps = 2,
                    )
                }
                FilledTonalButton(onClick = { onOpenApp(DesktopAppType.UI_STUDIO) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Open Visual UI Studio")
                }
            }

            LinuxSettingsCategory.DISPLAYS -> {
                val dm = context.resources.displayMetrics
                SettingsSectionCard("Display Mode") {
                    SettingsSwitchRow(
                        "Hide Android Status Bar",
                        "Full desktop screen — swipe from top edge anytime to peek",
                        preferences.hideStatusBar,
                        onHideStatusBarChange,
                    )
                    InfoRow("Resolution", "${dm.widthPixels} × ${dm.heightPixels} px")
                    InfoRow("Density", "${dm.densityDpi} dpi (${String.format("%.2f", dm.density)}x)")
                    InfoRow("Font Scale", "${String.format("%.2f", context.resources.configuration.fontScale)}x")
                }
                SettingsActionRow("Open System Display Settings") { openAndroidSettings(context, Settings.ACTION_DISPLAY_SETTINGS, onToast) }
                FilledTonalButton(onClick = { onOpenApp(DesktopAppType.VNC) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Open On-Device Linux Display")
                }
            }

            LinuxSettingsCategory.SOUND -> {
                val am = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
                var mediaVol by remember { mutableIntStateOf(am?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 5) }
                var ringVol by remember { mutableIntStateOf(am?.getStreamVolume(AudioManager.STREAM_RING) ?: 5) }
                var alarmVol by remember { mutableIntStateOf(am?.getStreamVolume(AudioManager.STREAM_ALARM) ?: 5) }
                val mediaMax = (am?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
                val ringMax = (am?.getStreamMaxVolume(AudioManager.STREAM_RING) ?: 7).coerceAtLeast(1)
                val alarmMax = (am?.getStreamMaxVolume(AudioManager.STREAM_ALARM) ?: 7).coerceAtLeast(1)

                SettingsSectionCard("Output Volume") {
                    Text("Media (${(mediaVol * 100) / mediaMax}%)", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = mediaVol.toFloat(),
                        onValueChange = { v ->
                            mediaVol = v.toInt()
                            runCatching { am?.setStreamVolume(AudioManager.STREAM_MUSIC, mediaVol, 0) }
                        },
                        valueRange = 0f..mediaMax.toFloat(),
                    )
                    Text("Ring (${(ringVol * 100) / ringMax}%)", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = ringVol.toFloat(),
                        onValueChange = { v ->
                            ringVol = v.toInt()
                            runCatching { am?.setStreamVolume(AudioManager.STREAM_RING, ringVol, 0) }
                        },
                        valueRange = 0f..ringMax.toFloat(),
                    )
                    Text("Alarm (${(alarmVol * 100) / alarmMax}%)", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = alarmVol.toFloat(),
                        onValueChange = { v ->
                            alarmVol = v.toInt()
                            runCatching { am?.setStreamVolume(AudioManager.STREAM_ALARM, alarmVol, 0) }
                        },
                        valueRange = 0f..alarmMax.toFloat(),
                    )
                }
                SettingsActionRow("Open System Sound Settings") { openAndroidSettings(context, Settings.ACTION_SOUND_SETTINGS, onToast) }
            }

            LinuxSettingsCategory.NOTIFICATIONS -> {
                SettingsSectionCard("Alerts & Downloads") {
                    Text(
                        "Background HTTP/HTTPS downloads appear in Android's notification shade when notifications are allowed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                SettingsActionRow("Open App Notification Settings") {
                    openAndroidSettings(context, Settings.ACTION_APP_NOTIFICATION_SETTINGS, onToast)
                }
                SettingsActionRow("Open System Notification Settings") {
                    openAndroidSettings(context, Settings.ACTION_SOUND_SETTINGS, onToast)
                }
            }

            LinuxSettingsCategory.POWER -> {
                val bm = remember { context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager }
                val batPct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
                val batTemp = powerTelemetry.batteryTempC?.let { String.format("%.1f°C", it) } ?: "n/a"
                SettingsSectionCard("Battery & Thermal Governor") {
                    InfoRow("Battery", if (batPct >= 0) "$batPct%" else "n/a")
                    InfoRow("Temperature", batTemp)
                    InfoRow("Active State", powerTelemetry.effectiveState.label)
                    InfoRow("Thermal Guard", if (powerTelemetry.thermalGuardActive) "Active (cooling)" else "Standby")
                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.45f))
                    Text("Power Profile", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PowerProfileMode.entries.forEach { mode ->
                            val selected = powerTelemetry.selectedMode == mode
                            Surface(
                                color = if (selected) scheme.primaryContainer else scheme.surfaceContainerHighest,
                                shape = CircleShape,
                                modifier = Modifier.clickable { onSelectPowerMode(mode) },
                            ) {
                                Text(
                                    mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
                SettingsActionRow("Open System Battery Settings") { openAndroidSettings(context, Settings.ACTION_BATTERY_SAVER_SETTINGS, onToast) }
                FilledTonalButton(onClick = { onOpenApp(DesktopAppType.MONITOR) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Open Full System Monitor")
                }
            }

            LinuxSettingsCategory.KEYBOARD -> {
                SettingsSectionCard("Input & Virtual Keyboard") {
                    SettingsSwitchRow("Extra Control Keys Bar", "Show TAB, CTRL, ^C, arrows inside Terminal", preferences.showExtraKeysBar, onExtraKeysChange)
                    Text(
                        "Android's keyboard stays hidden by default until you tap the top-bar keyboard icon and choose System.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                    FilledTonalButton(onClick = onToggleKeyboard, modifier = Modifier.fillMaxWidth()) {
                        Text("Toggle PC Keyboard")
                    }
                }
                SettingsSectionCard("Keyboard Shortcuts") {
                    InfoRow("SYS / Super", "Open Start & Search Hub")
                    InfoRow("Alt + Tab", "Cycle open windows")
                    InfoRow("Ctrl + T", "New tab (Firefox / Terminal)")
                    InfoRow("Ctrl + W", "Close focused window")
                    InfoRow("Ctrl + S", "Save Editor file / shell.json")
                    InfoRow("Ctrl + C", "Interrupt running shell process")
                }
                SettingsActionRow("Open System Input Settings") { openAndroidSettings(context, Settings.ACTION_INPUT_METHOD_SETTINGS, onToast) }
            }

            LinuxSettingsCategory.TERMINAL -> {
                var prootDraft by remember(preferences.customProotPath) { mutableStateOf(preferences.customProotPath) }
                SettingsSectionCard("Terminal Appearance") {
                    Text("Font Size (${String.format("%.1f", preferences.terminalFontSizeSp)} sp)", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = preferences.terminalFontSizeSp,
                        onValueChange = onFontSizeChange,
                        valueRange = 9.5f..20f,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TerminalPalettes.forEach { pal ->
                            val selected = pal.id == preferences.terminalPaletteId
                            Surface(
                                color = if (selected) scheme.primaryContainer else pal.background,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.clickable { onPaletteChange(pal.id) },
                            ) {
                                Text(
                                    pal.label,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = if (selected) scheme.onPrimaryContainer else pal.foreground,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                    SettingsSwitchRow("Auto-scroll Output", "Follow new command output lines", preferences.autoScroll, onAutoScrollChange)
                }
                SettingsSectionCard("PRoot Userspace & History") {
                    InfoRow("Host Shell", kernelSnapshot.shellPath)
                    OutlinedTextField(
                        value = prootDraft,
                        onValueChange = { prootDraft = it },
                        singleLine = true,
                        label = { Text("Custom PRoot binary path") },
                        placeholder = { Text("/data/.../bin/proot") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onSaveProotPath(prootDraft) }) { Text("Save Path") }
                        OutlinedButton(onClick = onClearHistory) { Text("Clear History") }
                    }
                }
            }

            LinuxSettingsCategory.STORAGE -> {
                val stat = remember { runCatching { StatFs(context.filesDir.absolutePath) }.getOrNull() }
                val total = stat?.totalBytes ?: 1L
                val free = stat?.availableBytes ?: 0L
                val used = (total - free).coerceAtLeast(0L)
                val cacheBytes = remember(cacheDir) {
                    runCatching { cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() } }.getOrDefault(0L)
                }
                SettingsSectionCard("Disk Usage") {
                    LinearProgressIndicator(
                        progress = { (used.toFloat() / total.coerceAtLeast(1L)).coerceIn(0f, 1f) },
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                    )
                    InfoRow("Used / Total", "${formatBytes(used)} / ${formatBytes(total)}")
                    InfoRow("Free Space", formatBytes(free))
                    InfoRow("Temp Cache", formatBytes(cacheBytes))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { onOpenApp(DesktopAppType.FILES) }) { Text("Open Files") }
                        OutlinedButton(onClick = onClearCache) { Text("Clear Cache") }
                    }
                }
                SettingsActionRow("Open System Storage Settings") { openAndroidSettings(context, Settings.ACTION_INTERNAL_STORAGE_SETTINGS, onToast) }
            }

            LinuxSettingsCategory.APPS -> {
                SettingsSectionCard("Default Apps") {
                    InfoRow("Default Browser", "Firefox (Linux UA · Firefox Home)")
                    InfoRow("Default Terminal", kernelSnapshot.shellPath)
                    InfoRow("Installed Distros", installedDistros.size.toString())
                    InfoRow("LinCore Apps", DesktopAppType.entries.size.toString())
                }
                FilledTonalButton(onClick = { onOpenApp(DesktopAppType.DISTROS) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Manage Linux Distros")
                }
                SettingsActionRow("Open System Apps Settings") { openAndroidSettings(context, Settings.ACTION_APPLICATION_SETTINGS, onToast) }
            }

            LinuxSettingsCategory.PRIVACY -> {
                SettingsSectionCard("Security & Root Access") {
                    InfoRow("SELinux", kernelSnapshot.seLinuxStatus)
                    InfoRow("Root (su)", kernelSnapshot.suPath ?: "Not detected")
                    InfoRow("PRoot", kernelSnapshot.prootPath ?: "Not configured")
                    InfoRow("UID / PID", "${kernelSnapshot.uid} / ${kernelSnapshot.pid}")
                }
                FilledTonalButton(onClick = { onOpenApp(DesktopAppType.ROOT_GUIDE) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Open Root Assistant")
                }
                SettingsActionRow("Open Security Settings") { openAndroidSettings(context, Settings.ACTION_SECURITY_SETTINGS, onToast) }
                SettingsActionRow("Open Developer Options") { openAndroidSettings(context, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, onToast) }
            }

            LinuxSettingsCategory.DATETIME -> {
                val now = remember { SimpleDateFormat("EEE, MMM d · HH:mm:ss", Locale.getDefault()).format(Date()) }
                SettingsSectionCard("Clock & Locale") {
                    InfoRow("Current Time", now)
                    InfoRow("Time Zone", TimeZone.getDefault().id)
                    InfoRow("Locale", Locale.getDefault().toLanguageTag())
                }
                SettingsActionRow("Open Date & Time Settings") { openAndroidSettings(context, Settings.ACTION_DATE_SETTINGS, onToast) }
                SettingsActionRow("Open Language Settings") { openAndroidSettings(context, Settings.ACTION_LOCALE_SETTINGS, onToast) }
            }

            LinuxSettingsCategory.ACCESSIBILITY -> {
                SettingsSectionCard("Readability & Input") {
                    InfoRow("System Font Scale", "${String.format("%.2f", context.resources.configuration.fontScale)}x")
                    InfoRow("Terminal Font Size", "${String.format("%.1f", preferences.terminalFontSizeSp)} sp")
                    Text(
                        "LinCore scales UI text with your system font setting and includes a spacious PC keyboard layout.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                SettingsActionRow("Open System Accessibility Settings") { openAndroidSettings(context, Settings.ACTION_ACCESSIBILITY_SETTINGS, onToast) }
            }

            LinuxSettingsCategory.ABOUT -> {
                SettingsSectionCard("LinCore & Host Kernel") {
                    InfoRow("OS Shell", "LinCore 1.0 (Material 3)")
                    InfoRow("Device", kernelSnapshot.deviceModel)
                    InfoRow("Android", "${kernelSnapshot.androidRelease} (API ${kernelSnapshot.apiLevel})")
                    InfoRow("Linux Kernel", "${kernelSnapshot.sysname} ${kernelSnapshot.kernelRelease}")
                    InfoRow("CPU", "${kernelSnapshot.cpuCores} × ${kernelSnapshot.cpuModel}")
                    InfoRow("Architecture", "${kernelSnapshot.primaryAbi} → ${kernelSnapshot.alpineArch}")
                    InfoRow("RAM", "${formatKb(kernelSnapshot.memAvailableKb)} free / ${formatKb(kernelSnapshot.memTotalKb)}")
                }
                Button(onClick = onCopyDiagnostics, modifier = Modifier.fillMaxWidth()) {
                    Text("Copy Full System Report")
                }
                SettingsActionRow("Open Device Info Settings") { openAndroidSettings(context, Settings.ACTION_DEVICE_INFO_SETTINGS, onToast) }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun SettingsActionRow(
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Icon(
                Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(114.dp),
        )
        Text(
            value,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.5.sp,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}
