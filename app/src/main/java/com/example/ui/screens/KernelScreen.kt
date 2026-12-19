package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.kernel.KernelSnapshot
import com.example.core.kernel.formatBytes
import com.example.core.kernel.formatKb
import com.example.core.power.EffectivePowerState
import com.example.core.power.PowerProfileMode
import com.example.core.power.PowerTelemetrySnapshot
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KernelScreen(
    snapshot: KernelSnapshot,
    powerTelemetry: PowerTelemetrySnapshot = PowerTelemetrySnapshot(),
    onSelectPowerMode: (PowerProfileMode) -> Unit = {},
    onRefresh: () -> Unit,
    onRunProbe: (String) -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    // Gently refresh live /proc telemetry while inspecting Kernel screen
    LaunchedEffect(Unit) {
        while (true) {
            delay(4000L)
            onRefresh()
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Kernel Inspector",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = "${snapshot.sysname} ${snapshot.kernelRelease} · ${snapshot.machine}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(onClick = {
                    val report = snapshot.formatDiagnosticReport()
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Kernel Report", report))
                    onToast("Copied kernel report")
                }, modifier = Modifier.testTag("kernel_copy_report")) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy kernel report")
                }
                IconButton(onClick = onRefresh, modifier = Modifier.testTag("kernel_refresh")) {
                    Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.action_refresh))
                }
            }
        }

        // Architecture Truth Banner: Zero VM, Zero Emulation
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), MaterialTheme.shapes.large),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Verified,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Direct Host Kernel Execution",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Hypervisor: None · CPU Emulation: None · Native ${snapshot.primaryAbi} instructions run directly on Android's Linux kernel.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f),
                        )
                    }
                }
            }
        }

        // Adaptive Power & Thermal Governor Control Card
        item {
            PowerThermalCard(
                power = powerTelemetry,
                onSelectMode = onSelectPowerMode,
            )
        }

        // Live Resource Gauges (RAM & App Storage)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GaugeCard(
                    title = "Memory",
                    fraction = snapshot.memUsedFraction,
                    centerText = "${(snapshot.memUsedFraction * 100).toInt()}%",
                    subtitle = "${formatKb(snapshot.memUsedKb)} / ${formatKb(snapshot.memTotalKb)}",
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                GaugeCard(
                    title = "Storage",
                    fraction = snapshot.storageUsedFraction,
                    centerText = "${(snapshot.storageUsedFraction * 100).toInt()}%",
                    subtitle = "${formatBytes(snapshot.storageUsedBytes)} / ${formatBytes(snapshot.storageTotalBytes)}",
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // One-tap Live Shell Probes
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Terminal, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Run Live Kernel Probes", style = MaterialTheme.typography.titleMedium)
                    }
                    val probes = listOf(
                        "uname -a",
                        "id",
                        "df -h",
                        "ps -A",
                        "ip addr",
                        "env",
                        "cat /proc/cpuinfo",
                        "free -m",
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        probes.forEach { cmd ->
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                                    .clickable { onRunProbe(cmd) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = cmd,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Detailed Spec Table
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Memory, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Hardware & Kernel Details", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(2.dp))
                    TelemetryRow("Device", snapshot.deviceModel)
                    TelemetryRow("Android", "${snapshot.androidRelease} (API ${snapshot.apiLevel})")
                    TelemetryRow("Architecture", "${snapshot.primaryAbi} → ${snapshot.alpineArch}")
                    TelemetryRow("CPU Cores", "${snapshot.cpuCores} × ${snapshot.cpuModel}")
                    TelemetryRow("Load Average", "${snapshot.loadAvg1}  ${snapshot.loadAvg5}  ${snapshot.loadAvg15}")
                    TelemetryRow("Uptime", snapshot.formatUptime())
                    TelemetryRow("Page Size", "${snapshot.pageSizeBytes} bytes")
                    TelemetryRow("Host Shell", snapshot.shellPath)
                    TelemetryRow("Toybox", if (snapshot.hasToybox) "Present" else "Not found")
                    TelemetryRow("Process / UID", "PID ${snapshot.pid} · UID ${snapshot.uid}")
                    TelemetryRow("SELinux", snapshot.seLinuxStatus)
                    TelemetryRow("Root (su)", snapshot.suPath ?: "Not detected")
                    TelemetryRow("PRoot", snapshot.prootPath ?: "Not configured")
                }
            }
        }

        // Supported Kernel Filesystems
        if (snapshot.filesystems.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Kernel Filesystems (/proc/filesystems)",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            snapshot.filesystems.take(24).forEach { fs ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = fs,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun GaugeCard(
    title: String,
    fraction: Float,
    centerText: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large,
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            Box(modifier = Modifier.size(92.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = 10.dp.toPx()
                    val diameter = size.minDimension - strokeWidth
                    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                    drawArc(
                        color = trackColor,
                        startAngle = 135f,
                        sweepAngle = 270f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = Size(diameter, diameter),
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = accent,
                        startAngle = 135f,
                        sweepAngle = (270f * fraction.coerceIn(0f, 1f)),
                        useCenter = false,
                        topLeft = topLeft,
                        size = Size(diameter, diameter),
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                }
                Text(
                    text = centerText,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = subtitle,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TelemetryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(108.dp),
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PowerThermalCard(
    power: PowerTelemetrySnapshot,
    onSelectMode: (PowerProfileMode) -> Unit,
) {
    val stateColor = when (power.effectiveState) {
        EffectivePowerState.BURST -> MaterialTheme.colorScheme.primary
        EffectivePowerState.BALANCED -> MaterialTheme.colorScheme.secondary
        EffectivePowerState.ECO -> MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
        EffectivePowerState.THERMAL_GUARD -> MaterialTheme.colorScheme.error
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, stateColor.copy(alpha = 0.45f), MaterialTheme.shapes.large),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (power.thermalGuardActive) Icons.Outlined.Thermostat else Icons.Outlined.Bolt,
                    contentDescription = null,
                    tint = stateColor,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Adaptive Power & Thermal Governor",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = power.lastActionNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(stateColor.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = power.effectiveState.label.uppercase(),
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = stateColor,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            // Mode Selector Pills (48dp touch targets)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PowerProfileMode.entries.forEach { mode ->
                    val selected = power.selectedMode == mode
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant,
                            )
                            .border(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(8.dp),
                            )
                            .clickable { onSelectMode(mode) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("power_mode_${mode.id}"),
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }

            // Live thermal/battery/control readouts
            val batTempText = power.batteryTempC?.let { String.format("%.1f°C", it) } ?: "n/a"
            val zoneTempText = power.maxZoneTempC?.let { String.format("%.1f°C", it) } ?: "restricted"
            val headroomText = power.thermalHeadroom?.let { String.format("%.0f%%", it * 100f) } ?: "n/a"
            TelemetryRow("Workload", power.workloadReason)
            TelemetryRow("Thermal State", "${power.thermalLevel.label} · Battery $batTempText · SoC $zoneTempText")
            TelemetryRow("Headroom", "$headroomText · Poll ${power.recommendedPollIntervalMs / 1000.0}s")
            TelemetryRow(
                "Control Scope",
                if (power.rootGovernorControlAvailable) {
                    "Root kernel governors (${power.rootGovernorApplied ?: "ready"})"
                } else {
                    "OS-safe adaptive mode (root needed for direct CPU/GPU clocks)"
                },
            )
            if (power.gpuGovernor != null || power.gpuFreqMhz != null) {
                TelemetryRow(
                    "GPU",
                    listOfNotNull(power.gpuGovernor, power.gpuFreqMhz?.let { "$it MHz" }).joinToString(" · "),
                )
            }
            if (power.sustainedPerformanceSupported) {
                TelemetryRow(
                    "Sustained Hint",
                    if (power.sustainedPerformanceActive) "Active (anti-throttle)" else "Standby",
                )
            }

            // Live per-core CPU frequency bars when readable
            if (power.coreFreqs.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "CPU Core Clocks",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    power.coreFreqs.take(8).forEach { core ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "cpu${core.coreIndex}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.width(34.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            LinearProgressIndicator(
                                progress = { core.utilizationFraction },
                                modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)),
                                color = stateColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            )
                            Text(
                                text = "${core.curMhz}/${core.maxMhz} MHz",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.width(96.dp),
                            )
                        }
                    }
                }
            }

            Text(
                text = "Safety note: Thermal Guard automatically throttles back at ≥41.5°C battery / moderate OS heat to keep your phone cool. Hardware thermal shutdown cannot be overridden.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
            )
        }
    }
}
