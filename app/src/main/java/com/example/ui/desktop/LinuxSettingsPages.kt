package com.example.ui.desktop

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiOff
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.core.app.NotificationManagerCompat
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
import java.net.Inet4Address
import java.net.NetworkInterface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal data class PhoneNetworkStatus(
    val transportLabel: String = "Offline",
    val isWifi: Boolean = false,
    val isCellular: Boolean = false,
    val hasInternet: Boolean = false,
    val isVpn: Boolean = false,
    val interfaceName: String = "none",
    val ipv4Address: String = "—",
    val downstreamKbps: Int = 0,
)

private fun readPhoneNetworkStatus(context: Context): PhoneNetworkStatus {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return PhoneNetworkStatus()
    val network = cm.activeNetwork ?: return PhoneNetworkStatus()
    val caps = runCatching { cm.getNetworkCapabilities(network) }.getOrNull() ?: return PhoneNetworkStatus()
    val linkProps = runCatching { cm.getLinkProperties(network) }.getOrNull()

    val isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    val isCellular = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
    val isEthernet = caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    val isVpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

    val label = when {
        isWifi -> "Wi-Fi"
        isCellular -> "Cellular Data"
        isEthernet -> "Ethernet"
        isVpn -> "VPN"
        else -> "Connected"
    }

    val iface = linkProps?.interfaceName ?: "auto"
    val ipv4 = linkProps?.linkAddresses
        ?.firstOrNull { it.address is Inet4Address && !it.address.isLoopbackAddress }
        ?.address?.hostAddress
        ?: runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList()
                ?.firstOrNull { it.isUp && !it.isLoopback && it.name == iface }
                ?.inetAddresses?.toList()
                ?.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
                ?.hostAddress
        }.getOrNull()
        ?: "—"

    return PhoneNetworkStatus(
        transportLabel = label,
        isWifi = isWifi,
        isCellular = isCellular,
        hasInternet = hasInternet || caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
        isVpn = isVpn,
        interfaceName = iface,
        ipv4Address = ipv4,
        downstreamKbps = caps.linkDownstreamBandwidthKbps.coerceAtLeast(0),
    )
}

@Composable
internal fun rememberPhoneNetworkStatus(): PhoneNetworkStatus {
    val context = LocalContext.current
    var status by remember { mutableStateOf(readPhoneNetworkStatus(context)) }

    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                status = readPhoneNetworkStatus(context)
            }

            override fun onLost(network: Network) {
                status = readPhoneNetworkStatus(context)
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                status = readPhoneNetworkStatus(context)
            }
        }
        runCatching {
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm?.registerNetworkCallback(req, callback)
        }
        onDispose {
            runCatching { cm?.unregisterNetworkCallback(callback) }
        }
    }

    return status
}

@Composable
internal fun LiveConnectionSummaryBanner(onClick: () -> Unit) {
    val net = rememberPhoneNetworkStatus()
    val scheme = MaterialTheme.colorScheme
    val icon = when {
        net.isWifi -> Icons.Outlined.Wifi
        net.isCellular -> Icons.Outlined.SignalCellularAlt
        else -> Icons.Outlined.WifiOff
    }
    val tint = if (net.hasInternet) scheme.primary else scheme.onSurfaceVariant
    val bg = if (net.hasInternet) scheme.primaryContainer.copy(alpha = 0.55f) else scheme.surfaceContainerHigh

    Surface(
        color = bg,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (net.hasInternet) "Connected via ${net.transportLabel}" else "Offline",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                )
                Text(
                    text = if (net.hasInternet) "Using your phone's internet automatically · ${net.ipv4Address}" else "Connect to Wi-Fi or cellular on your phone",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

internal fun openAndroidSettings(context: Context, action: String, onToast: (String) -> Unit) {
    runCatching {
        val intent = Intent(action).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (action == Settings.ACTION_APP_NOTIFICATION_SETTINGS) {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        }
        context.startActivity(intent)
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
    onOpenDockEditor: () -> Unit = {},
    onSaveLinuxAccount: (username: String, displayName: String, hostname: String) -> Unit = { _, _, _ -> },
    onOpenSetupWizard: () -> Unit = {},
    onRunProbe: (String) -> Unit,
    onToggleKeyboard: () -> Unit,
    onCopyDiagnostics: () -> Unit,
    onToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (category) {
            LinuxSettingsCategory.ACCOUNT -> {
                var userDraft by remember(preferences.linuxUsername) {
                    mutableStateOf(preferences.linuxUsername.ifBlank { "user" })
                }
                var displayDraft by remember(preferences.linuxDisplayName) {
                    mutableStateOf(preferences.linuxDisplayName)
                }
                var hostDraft by remember(preferences.linuxHostname) {
                    mutableStateOf(preferences.linuxHostname.ifBlank { "lincore" })
                }
                val cleanUser = userDraft.trim().lowercase().replace(Regex("[^a-z0-9_-]"), "").ifBlank { "user" }
                val cleanHost = hostDraft.trim().lowercase().replace(Regex("[^a-z0-9-]"), "").ifBlank { "lincore" }

                SettingsSectionCard("Local Linux Account") {
                    Text(
                        "Stored locally on this device and used in your Terminal prompt and Start Hub header.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = userDraft,
                        onValueChange = { userDraft = it.take(24) },
                        singleLine = true,
                        label = { Text("Username") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = displayDraft,
                        onValueChange = { displayDraft = it.take(40) },
                        singleLine = true,
                        label = { Text("Display name") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = hostDraft,
                        onValueChange = { hostDraft = it.take(24) },
                        singleLine = true,
                        label = { Text("Hostname") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    InfoRow("Prompt Preview", "$cleanUser@$cleanHost:~\$ ")
                    Button(
                        onClick = { onSaveLinuxAccount(cleanUser, displayDraft.trim(), cleanHost) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Save Local Account")
                    }
                }
                SettingsSectionCard("Local Linux OS / Rootfs") {
                    InfoRow("Active Kernel", "${kernelSnapshot.sysname} ${kernelSnapshot.kernelRelease} (${kernelSnapshot.alpineArch})")
                    InfoRow("Host Shell", kernelSnapshot.shellPath)
                    InfoRow("Installed Distros", if (installedDistros.isEmpty()) "None (Host Shell only)" else installedDistros.joinToString { it.name })
                    InfoRow("Root (chroot)", kernelSnapshot.suPath ?: "Not detected")
                    InfoRow("PRoot", kernelSnapshot.prootPath ?: "Not configured")
                    Text(
                        "Host /system/bin/sh does not include sudo or apt. To run real apk/apt packages, install an ARM64 Linux rootfs (or import a .tar.gz/.tar.xz archive) and launch it via root chroot or a configured PRoot binary. x86_64-only desktop apps (e.g. DaVinci Resolve) cannot run natively on ARM64 phones.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                FilledTonalButton(onClick = onOpenSetupWizard, modifier = Modifier.fillMaxWidth()) {
                    Text("Choose Linux OS / Import Local Archive")
                }
                OutlinedButton(onClick = { onOpenApp(DesktopAppType.DISTROS) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Open Distros & Root Manager")
                }
            }

            LinuxSettingsCategory.NETWORK -> {
                val net = rememberPhoneNetworkStatus()
                SettingsSectionCard("Phone Internet Status (Automatic)") {
                    Text(
                        "LinCore automatically uses your phone's active Wi-Fi or cellular data connection — no separate data setup needed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    InfoRow("Connection", if (net.hasInternet) "${net.transportLabel} (Online)" else "Offline")
                    InfoRow("VPN", if (net.isVpn) "Active" else "Off")
                    InfoRow("Interface", net.interfaceName)
                    InfoRow("Local IPv4", net.ipv4Address)
                    if (net.downstreamKbps > 0) {
                        val mbps = net.downstreamKbps / 1000.0
                        InfoRow("Link Capacity", String.format(Locale.US, "~%.1f Mbps", mbps))
                    }
                    InfoRow("Default DNS", "1.1.1.1 / 8.8.8.8 (chroot resolv.conf)")
                }
                SettingsActionRow("Open Phone Wi-Fi Settings") { openAndroidSettings(context, Settings.ACTION_WIFI_SETTINGS, onToast) }
                SettingsActionRow("Open Phone Network Settings") { openAndroidSettings(context, Settings.ACTION_WIRELESS_SETTINGS, onToast) }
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
                        "Connect Bluetooth keyboards, mice, headphones, and speakers directly through Android's Bluetooth stack. Connected HID keyboards and mice work inside LinCore automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    InfoRow("Hardware", if (context.packageManager.hasSystemFeature("android.hardware.bluetooth")) "Available" else "Not present")
                    InfoRow("BLE Support", if (context.packageManager.hasSystemFeature("android.hardware.bluetooth_le")) "Supported" else "Unavailable")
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
                SettingsSectionCard("Panel, Dock & Windows") {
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
                    InfoRow("Pinned Dock Apps", "${preferences.dockAppIds.size} shortcuts")
                    OutlinedButton(onClick = onOpenDockEditor, modifier = Modifier.fillMaxWidth()) {
                        Text("Add / Remove Bottom Dock Shortcuts")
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
                    Text("Window Corner Radius (${shellConfig.windowCornerRadiusDp} dp)", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = shellConfig.windowCornerRadiusDp.toFloat(),
                        onValueChange = { onUpdateShellConfig(shellConfig.copy(windowCornerRadiusDp = it.toInt(), presetId = "custom")) },
                        valueRange = 8f..32f,
                    )
                    Text("Window Opacity (${(shellConfig.windowOpacity * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = shellConfig.windowOpacity,
                        onValueChange = { onUpdateShellConfig(shellConfig.copy(windowOpacity = it, presetId = "custom")) },
                        valueRange = 0.72f..1.0f,
                    )
                }
                FilledTonalButton(onClick = { onOpenApp(DesktopAppType.UI_STUDIO) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Open Visual UI Studio")
                }
            }

            LinuxSettingsCategory.DISPLAYS -> {
                val dm = context.resources.displayMetrics
                val refreshHz = remember {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        runCatching { context.display?.refreshRate }.getOrNull()
                    } else null
                }
                SettingsSectionCard("Display Mode") {
                    SettingsSwitchRow(
                        "Hide Android Status Bar",
                        "Full desktop screen — swipe from top edge anytime to peek",
                        preferences.hideStatusBar,
                        onHideStatusBarChange,
                    )
                    InfoRow("Resolution", "${dm.widthPixels} × ${dm.heightPixels} px")
                    InfoRow("Density", "${dm.densityDpi} dpi (${String.format(Locale.US, "%.2f", dm.density)}x)")
                    if (refreshHz != null && refreshHz > 0f) {
                        InfoRow("Refresh Rate", String.format(Locale.US, "%.0f Hz", refreshHz))
                    }
                    InfoRow("Font Scale", "${String.format(Locale.US, "%.2f", context.resources.configuration.fontScale)}x")
                    Text("UI Scale (${String.format(Locale.US, "%.2f", shellConfig.fontScale)}x)", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = shellConfig.fontScale,
                        onValueChange = { onUpdateShellConfig(shellConfig.copy(fontScale = it, presetId = "custom")) },
                        valueRange = 0.85f..1.35f,
                    )
                    Text("Top Panel Height (${shellConfig.panelHeightDp} dp)", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = shellConfig.panelHeightDp.toFloat(),
                        onValueChange = { onUpdateShellConfig(shellConfig.copy(panelHeightDp = it.toInt(), presetId = "custom")) },
                        valueRange = 40f..64f,
                    )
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
                var notifVol by remember { mutableIntStateOf(am?.getStreamVolume(AudioManager.STREAM_NOTIFICATION) ?: 5) }
                val mediaMax = (am?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
                val ringMax = (am?.getStreamMaxVolume(AudioManager.STREAM_RING) ?: 7).coerceAtLeast(1)
                val alarmMax = (am?.getStreamMaxVolume(AudioManager.STREAM_ALARM) ?: 7).coerceAtLeast(1)
                val notifMax = (am?.getStreamMaxVolume(AudioManager.STREAM_NOTIFICATION) ?: 7).coerceAtLeast(1)
                val ringerLabel = when (am?.ringerMode) {
                    AudioManager.RINGER_MODE_SILENT -> "Silent"
                    AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"
                    else -> "Normal"
                }

                SettingsSectionCard("Output Volume") {
                    InfoRow("Ringer Mode", ringerLabel)
                    Text("Media (${(mediaVol * 100) / mediaMax}%)", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = mediaVol.toFloat(),
                        onValueChange = { v ->
                            mediaVol = v.toInt()
                            runCatching { am?.setStreamVolume(AudioManager.STREAM_MUSIC, mediaVol, 0) }
                        },
                        valueRange = 0f..mediaMax.toFloat(),
                    )
                    Text("Notifications (${(notifVol * 100) / notifMax}%)", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = notifVol.toFloat(),
                        onValueChange = { v ->
                            notifVol = v.toInt()
                            runCatching { am?.setStreamVolume(AudioManager.STREAM_NOTIFICATION, notifVol, 0) }
                        },
                        valueRange = 0f..notifMax.toFloat(),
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
                val allowed = remember { NotificationManagerCompat.from(context).areNotificationsEnabled() }
                SettingsSectionCard("Alerts & Downloads") {
                    InfoRow("System Permission", if (allowed) "Allowed" else "Blocked")
                    Text(
                        "Background HTTP/HTTPS downloads appear in Android's notification shade when notifications are allowed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                SettingsActionRow("Open LinCore Notification Settings") {
                    openAndroidSettings(context, Settings.ACTION_APP_NOTIFICATION_SETTINGS, onToast)
                }
                SettingsActionRow("Open System Sound & DND Settings") {
                    openAndroidSettings(context, Settings.ACTION_SOUND_SETTINGS, onToast)
                }
            }

            LinuxSettingsCategory.POWER -> {
                val bm = remember { context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager }
                val batPct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
                val batTemp = powerTelemetry.batteryTempC?.let { String.format(Locale.US, "%.1f°C", it) } ?: "n/a"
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
                SettingsSectionCard("Mouse & Touch Gestures") {
                    InfoRow("Tap", "Left click / open app")
                    InfoRow("Hold (Long Press)", "Right-click menu (apps, files & empty space)")
                    InfoRow("Click & Drag", "Box-select multiple icons on desktop")
                    InfoRow("Drag / 2-Finger Drag", "Scroll lists & desktop (like mouse wheel)")
                    InfoRow("Pinch In / Out", "Zoom desktop, Terminal text & Firefox")
                    InfoRow("Back Gesture", "Close active software window")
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
                    Text("Font Size (${String.format(Locale.US, "%.1f", preferences.terminalFontSizeSp)} sp)", style = MaterialTheme.typography.labelMedium)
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
                val downloadsBytes = remember {
                    val dl = File(context.filesDir, "home/Downloads")
                    runCatching { dl.walkTopDown().filter { it.isFile }.sumOf { it.length() } }.getOrDefault(0L)
                }
                SettingsSectionCard("Disk Usage") {
                    LinearProgressIndicator(
                        progress = { (used.toFloat() / total.coerceAtLeast(1L)).coerceIn(0f, 1f) },
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                    )
                    InfoRow("Used / Total", "${formatBytes(used)} / ${formatBytes(total)}")
                    InfoRow("Free Space", formatBytes(free))
                    InfoRow("~/Downloads", formatBytes(downloadsBytes))
                    InfoRow("Temp Cache", formatBytes(cacheBytes))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { onOpenApp(DesktopAppType.FILES) }) { Text("Open Files") }
                        OutlinedButton(onClick = onClearCache) { Text("Clear Cache") }
                    }
                }
                SettingsActionRow("Open System Storage Settings") { openAndroidSettings(context, Settings.ACTION_INTERNAL_STORAGE_SETTINGS, onToast) }
            }

            LinuxSettingsCategory.APPS -> {
                SettingsSectionCard("Default Apps & Shortcuts") {
                    InfoRow("Default Browser", "Firefox (Linux UA · Firefox Home)")
                    InfoRow("Default Terminal", kernelSnapshot.shellPath)
                    InfoRow("Installed Distros", installedDistros.size.toString())
                    InfoRow("LinCore Apps", DesktopAppType.entries.size.toString())
                    InfoRow("Dock Shortcuts", "${preferences.dockAppIds.size} pinned")
                }
                FilledTonalButton(onClick = onOpenDockEditor, modifier = Modifier.fillMaxWidth()) {
                    Text("Customize Bottom Dock Shortcuts")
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
                val is24h = remember { android.text.format.DateFormat.is24HourFormat(context) }
                SettingsSectionCard("Clock & Locale") {
                    InfoRow("Current Time", now)
                    InfoRow("Clock Format", if (is24h) "24-hour" else "12-hour")
                    InfoRow("Time Zone", TimeZone.getDefault().id)
                    InfoRow("Locale", Locale.getDefault().toLanguageTag())
                }
                SettingsActionRow("Open Date & Time Settings") { openAndroidSettings(context, Settings.ACTION_DATE_SETTINGS, onToast) }
                SettingsActionRow("Open Language Settings") { openAndroidSettings(context, Settings.ACTION_LOCALE_SETTINGS, onToast) }
            }

            LinuxSettingsCategory.ACCESSIBILITY -> {
                SettingsSectionCard("Readability & Input") {
                    InfoRow("System Font Scale", "${String.format(Locale.US, "%.2f", context.resources.configuration.fontScale)}x")
                    InfoRow("Terminal Font Size", "${String.format(Locale.US, "%.1f", preferences.terminalFontSizeSp)} sp")
                    Text("LinCore UI Text Scale (${String.format(Locale.US, "%.2f", shellConfig.fontScale)}x)", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = shellConfig.fontScale,
                        onValueChange = { onUpdateShellConfig(shellConfig.copy(fontScale = it, presetId = "custom")) },
                        valueRange = 0.85f..1.35f,
                    )
                    Text(
                        "All controls keep large touch targets and support tap (left click), hold (right click), click-and-drag box select, finger-drag scroll, and pinch zoom.",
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
                    LinearProgressIndicator(
                        progress = { kernelSnapshot.memUsedFraction.coerceIn(0f, 1f) },
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                    )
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
