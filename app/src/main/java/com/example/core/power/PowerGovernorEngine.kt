package com.example.core.power

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.view.WindowManager
import com.example.core.root.RootManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

enum class PowerProfileMode(val id: String, val label: String, val shortLabel: String) {
    ADAPTIVE("adaptive", "Adaptive Auto", "AUTO"),
    ECO("eco", "Low Power", "ECO"),
    BALANCED("balanced", "Balanced", "BAL"),
    PERFORMANCE("performance", "Full Throttle", "PERF");

    companion object {
        fun fromId(id: String): PowerProfileMode =
            entries.firstOrNull { it.id == id } ?: ADAPTIVE
    }
}

enum class EffectivePowerState(val label: String) {
    ECO("Low Power"),
    BALANCED("Balanced"),
    BURST("Peak Burst"),
    THERMAL_GUARD("Thermal Guard");
}

enum class ThermalLevel(val label: String) {
    COOL("Cool"),
    WARM("Warm"),
    MODERATE("Moderate"),
    HOT("Hot"),
    CRITICAL("Critical");
}

data class CpuCoreFreq(
    val coreIndex: Int,
    val curKhz: Long,
    val minKhz: Long,
    val maxKhz: Long,
    val governor: String,
) {
    val utilizationFraction: Float
        get() {
            val range = (maxKhz - minKhz).coerceAtLeast(1L)
            return ((curKhz - minKhz).toFloat() / range).coerceIn(0f, 1f)
        }
    val curMhz: Int get() = (curKhz / 1000L).toInt()
    val maxMhz: Int get() = (maxKhz / 1000L).toInt()
}

data class PowerTelemetrySnapshot(
    val selectedMode: PowerProfileMode = PowerProfileMode.ADAPTIVE,
    val effectiveState: EffectivePowerState = EffectivePowerState.BALANCED,
    val workloadReason: String = "Idle desktop",
    val thermalLevel: ThermalLevel = ThermalLevel.COOL,
    val thermalStatusRaw: Int = 0,
    val thermalHeadroom: Float? = null,
    val batteryTempC: Float? = null,
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val maxZoneTempC: Float? = null,
    val coreFreqs: List<CpuCoreFreq> = emptyList(),
    val availableGovernors: List<String> = emptyList(),
    val gpuGovernor: String? = null,
    val gpuFreqMhz: Int? = null,
    val rootGovernorControlAvailable: Boolean = false,
    val rootGovernorApplied: String? = null,
    val sustainedPerformanceSupported: Boolean = false,
    val sustainedPerformanceActive: Boolean = false,
    val recommendedPollIntervalMs: Long = 3000L,
    val thermalGuardActive: Boolean = false,
    val lastActionNote: String = "Adaptive monitor ready",
    val updatedAtMs: Long = System.currentTimeMillis(),
)

data class WorkloadSignals(
    val activeShellRunning: Boolean = false,
    val isDownloadingOrExtracting: Boolean = false,
    val isLocalDisplayRunning: Boolean = false,
    val isBrowserLoading: Boolean = false,
    val hasActiveUserInteraction: Boolean = false,
) {
    val isHeavy: Boolean
        get() = activeShellRunning || isDownloadingOrExtracting || isLocalDisplayRunning

    val isModerate: Boolean
        get() = isBrowserLoading || hasActiveUserInteraction

    fun describe(): String = when {
        isLocalDisplayRunning -> "Local Linux GUI active"
        isDownloadingOrExtracting -> "Installing / downloading files"
        activeShellRunning -> "Shell task running"
        isBrowserLoading -> "Browser loading page"
        hasActiveUserInteraction -> "Interactive desktop"
        else -> "Idle desktop"
    }
}

/**
 * Real adaptive power & thermal governor for LinCore.
 *
 * - Reads real OS thermal status, thermal headroom, battery temp, thermal zones, and cpufreq nodes.
 * - Dynamically switches LinCore's own workload priority, refresh-rate hints, sustained-performance
 *   hint, polling cadence, and (when rooted) real Linux CPU/GPU devfreq governors.
 * - Always enforces a hard anti-overheat Thermal Guard that steps clocks back down before the
 *   phone gets hot — never bypasses hardware thermal shutdown protections.
 */
object PowerGovernorEngine {

    const val TEMP_SOFT_THROTTLE_C = 41.5f
    const val TEMP_HARD_THROTTLE_C = 44.0f
    const val HEADROOM_SOFT_LIMIT = 0.85f
    const val HEADROOM_HARD_LIMIT = 0.96f

    private val _snapshot = MutableStateFlow(PowerTelemetrySnapshot())
    val snapshot: StateFlow<PowerTelemetrySnapshot> = _snapshot.asStateFlow()

    @Volatile
    private var savedOriginalCpuGovernors: Map<String, String> = emptyMap()

    @Volatile
    private var savedOriginalGpuGovernor: Pair<String, String>? = null

    @Volatile
    private var lastAppliedRootTag: String? = null

    /** Pure decision function — easy to unit test without hardware or root. */
    fun decideEffectiveState(
        mode: PowerProfileMode,
        workload: WorkloadSignals,
        thermalStatusRaw: Int,
        thermalHeadroom: Float?,
        batteryTempC: Float?,
        maxZoneTempC: Float?,
    ): Pair<EffectivePowerState, Boolean> {
        val hotByOs = thermalStatusRaw >= 2 // THERMAL_STATUS_MODERATE or higher
        val criticalByOs = thermalStatusRaw >= 3 // THERMAL_STATUS_SEVERE or higher
        val hotByBattery = batteryTempC != null && batteryTempC >= TEMP_SOFT_THROTTLE_C
        val criticalByBattery = batteryTempC != null && batteryTempC >= TEMP_HARD_THROTTLE_C
        val hotByHeadroom = thermalHeadroom != null && thermalHeadroom >= HEADROOM_SOFT_LIMIT
        val criticalByHeadroom = thermalHeadroom != null && thermalHeadroom >= HEADROOM_HARD_LIMIT
        val hotByZone = maxZoneTempC != null && maxZoneTempC >= 78f

        // Safety override: always protect the device from overheating in every mode
        if (criticalByOs || criticalByBattery || criticalByHeadroom || hotByZone) {
            return EffectivePowerState.THERMAL_GUARD to true
        }
        if (mode == PowerProfileMode.ADAPTIVE && (hotByOs || hotByBattery || hotByHeadroom)) {
            return EffectivePowerState.THERMAL_GUARD to true
        }
        if (mode == PowerProfileMode.PERFORMANCE && (hotByBattery || hotByHeadroom || hotByOs)) {
            return EffectivePowerState.THERMAL_GUARD to true
        }

        return when (mode) {
            PowerProfileMode.ECO -> EffectivePowerState.ECO to false
            PowerProfileMode.BALANCED -> {
                if (workload.isHeavy) EffectivePowerState.BALANCED to false
                else EffectivePowerState.BALANCED to false
            }
            PowerProfileMode.PERFORMANCE -> EffectivePowerState.BURST to false
            PowerProfileMode.ADAPTIVE -> when {
                workload.isHeavy -> EffectivePowerState.BURST to false
                workload.isModerate -> EffectivePowerState.BALANCED to false
                else -> EffectivePowerState.ECO to false
            }
        }
    }

    fun pollIntervalFor(state: EffectivePowerState): Long = when (state) {
        EffectivePowerState.ECO -> 8000L
        EffectivePowerState.BALANCED -> 3500L
        EffectivePowerState.BURST -> 1500L
        EffectivePowerState.THERMAL_GUARD -> 2500L
    }

    fun mapThermalLevel(thermalStatusRaw: Int, batteryTempC: Float?): ThermalLevel = when {
        thermalStatusRaw >= 4 || (batteryTempC != null && batteryTempC >= 46f) -> ThermalLevel.CRITICAL
        thermalStatusRaw == 3 || (batteryTempC != null && batteryTempC >= 43.5f) -> ThermalLevel.HOT
        thermalStatusRaw == 2 || (batteryTempC != null && batteryTempC >= 40.5f) -> ThermalLevel.MODERATE
        thermalStatusRaw == 1 || (batteryTempC != null && batteryTempC >= 37.5f) -> ThermalLevel.WARM
        else -> ThermalLevel.COOL
    }

    suspend fun evaluateAndApply(
        context: Context,
        mode: PowerProfileMode,
        workload: WorkloadSignals,
        isRootActive: Boolean,
        activity: Activity? = null,
    ): PowerTelemetrySnapshot = withContext(Dispatchers.IO) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val thermalRaw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { pm?.currentThermalStatus ?: 0 }.getOrDefault(0)
        } else 0
        val headroom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val h = pm?.getThermalHeadroom(10) ?: Float.NaN
                if (h.isNaN() || h <= 0f) null else h
            }.getOrNull()
        } else null
        val sustainedSupported = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching { pm?.isSustainedPerformanceModeSupported == true }.getOrDefault(false)
        } else false

        val (batTemp, batPct, isCharging) = readBatteryInfo(context)
        val coreFreqs = readCpuCoreFreqs()
        val availableGovs = readAvailableGovernors()
        val maxZoneTemp = readMaxThermalZoneTempC()
        val (gpuGov, gpuMhz) = readGpuInfo()

        val (effective, thermalGuard) = decideEffectiveState(
            mode = mode,
            workload = workload,
            thermalStatusRaw = thermalRaw,
            thermalHeadroom = headroom,
            batteryTempC = batTemp,
            maxZoneTempC = maxZoneTemp,
        )

        val thermalLevel = mapThermalLevel(thermalRaw, batTemp)
        val pollMs = pollIntervalFor(effective)

        // 1. Apply process thread priority tuning (always works without root)
        applyWorkerThreadPriority(effective)

        // 2. Apply real Android Window thermal/refresh hints if Activity attached
        // Only enable sustainedPerformanceMode during Thermal Guard (on many SoCs it caps peak clocks!)
        val sustainedActive = sustainedSupported && effective == EffectivePowerState.THERMAL_GUARD
        activity?.let { act ->
            applyWindowHints(act, effective, sustainedActive)
        }

        // 3. Apply rooted kernel CPU/GPU governor tuning when root is verified
        var rootAppliedTag = lastAppliedRootTag
        var note = when {
            thermalGuard -> "Thermal Guard active — throttling clocks down to keep device cool"
            effective == EffectivePowerState.BURST -> "Peak Burst active for ${workload.describe().lowercase()}"
            effective == EffectivePowerState.ECO -> "Eco idle active — minimal CPU & GPU wakeups"
            else -> "Balanced scaling for ${workload.describe().lowercase()}"
        }

        if (isRootActive) {
            val targetGov = selectTargetCpuGovernor(effective, availableGovs)
            val targetGpuGov = selectTargetGpuGovernor(effective)
            val desiredTag = "${effective.name}:$targetGov:${targetGpuGov.orEmpty()}"
            if (desiredTag != lastAppliedRootTag) {
                val applied = applyRootGovernors(targetGov, targetGpuGov)
                if (applied != null) {
                    lastAppliedRootTag = desiredTag
                    rootAppliedTag = applied
                    note = "$note · kernel=$applied"
                }
            }
        }

        val snap = PowerTelemetrySnapshot(
            selectedMode = mode,
            effectiveState = effective,
            workloadReason = workload.describe(),
            thermalLevel = thermalLevel,
            thermalStatusRaw = thermalRaw,
            thermalHeadroom = headroom,
            batteryTempC = batTemp,
            batteryPercent = batPct,
            isCharging = isCharging,
            maxZoneTempC = maxZoneTemp,
            coreFreqs = coreFreqs,
            availableGovernors = availableGovs,
            gpuGovernor = gpuGov,
            gpuFreqMhz = gpuMhz,
            rootGovernorControlAvailable = isRootActive,
            rootGovernorApplied = rootAppliedTag,
            sustainedPerformanceSupported = sustainedSupported,
            sustainedPerformanceActive = sustainedActive,
            recommendedPollIntervalMs = pollMs,
            thermalGuardActive = thermalGuard,
            lastActionNote = note,
            updatedAtMs = System.currentTimeMillis(),
        )
        _snapshot.value = snap
        snap
    }

    /** Restores original CPU/GPU governors cleanly when shutting down or powering off. */
    suspend fun restoreDefaultsOnShutdown(isRootActive: Boolean) = withContext(Dispatchers.IO) {
        if (!isRootActive) return@withContext
        val cpuSaved = savedOriginalCpuGovernors
        val gpuSaved = savedOriginalGpuGovernor
        if (cpuSaved.isEmpty() && gpuSaved == null) return@withContext

        val script = buildString {
            cpuSaved.forEach { (path, gov) ->
                appendLine("echo '${gov.replace("'", "")}' > '$path' 2>/dev/null || true")
            }
            gpuSaved?.let { (path, gov) ->
                appendLine("echo '${gov.replace("'", "")}' > '$path' 2>/dev/null || true")
            }
            appendLine("echo 1 > /sys/class/kgsl/kgsl-3d0/throttling 2>/dev/null || true")
        }
        runCatching { RootManager.runRootCommand(script) }
        lastAppliedRootTag = null
    }

    private fun applyWorkerThreadPriority(state: EffectivePowerState) {
        val prio = when (state) {
            EffectivePowerState.ECO -> Process.THREAD_PRIORITY_BACKGROUND
            EffectivePowerState.BALANCED -> Process.THREAD_PRIORITY_DEFAULT
            EffectivePowerState.BURST -> Process.THREAD_PRIORITY_MORE_FAVORABLE
            EffectivePowerState.THERMAL_GUARD -> Process.THREAD_PRIORITY_LESS_FAVORABLE
        }
        runCatching { Process.setThreadPriority(prio) }
    }

    @Volatile
    private var lastAppliedSustained: Boolean? = null

    @Volatile
    private var lastAppliedRefreshRate: Float = -1f

    private fun applyWindowHints(activity: Activity, state: EffectivePowerState, sustained: Boolean) {
        val targetRefresh = when (state) {
            EffectivePowerState.THERMAL_GUARD -> 60f
            // Let Eco still run smoothly on touch; never force laggy 60Hz when interacting
            EffectivePowerState.ECO,
            EffectivePowerState.BALANCED,
            EffectivePowerState.BURST,
            -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                activity.display?.supportedModes?.maxOfOrNull { it.refreshRate } ?: 0f
            } else 0f
        }
        if (lastAppliedSustained == sustained && lastAppliedRefreshRate == targetRefresh) return
        lastAppliedSustained = sustained
        lastAppliedRefreshRate = targetRefresh

        activity.runOnUiThread {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    activity.window?.setSustainedPerformanceMode(sustained)
                }
                val lp = activity.window?.attributes ?: return@runCatching
                if (lp.preferredRefreshRate != targetRefresh) {
                    lp.preferredRefreshRate = targetRefresh
                    activity.window?.attributes = lp
                }
            }
        }
    }

    private fun selectTargetCpuGovernor(state: EffectivePowerState, available: List<String>): String {
        val set = available.map { it.lowercase() }.toSet()
        return when (state) {
            EffectivePowerState.BURST -> when {
                "performance" in set -> "performance"
                "schedutil" in set -> "schedutil"
                else -> available.firstOrNull() ?: "schedutil"
            }
            EffectivePowerState.ECO, EffectivePowerState.THERMAL_GUARD -> when {
                "powersave" in set && state == EffectivePowerState.ECO -> "powersave"
                "schedutil" in set -> "schedutil"
                "ondemand" in set -> "ondemand"
                else -> available.firstOrNull() ?: "schedutil"
            }
            EffectivePowerState.BALANCED -> when {
                "schedutil" in set -> "schedutil"
                "interactive" in set -> "interactive"
                else -> available.firstOrNull() ?: "schedutil"
            }
        }
    }

    private fun selectTargetGpuGovernor(state: EffectivePowerState): String? = when (state) {
        EffectivePowerState.BURST -> "performance"
        EffectivePowerState.ECO -> "powersave"
        EffectivePowerState.BALANCED, EffectivePowerState.THERMAL_GUARD -> "msm-adreno-tz"
    }

    private suspend fun applyRootGovernors(targetCpuGov: String, targetGpuGov: String?): String? {
        val captureAndApply = buildString {
            // Capture original governors once before modifying
            if (savedOriginalCpuGovernors.isEmpty()) {
                appendLine("for f in /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor; do [ -f \"\$f\" ] && echo \"ORIG_CPU:\$f=\$(cat \"\$f\")\"; done")
            }
            if (savedOriginalGpuGovernor == null) {
                appendLine("for f in /sys/class/kgsl/kgsl-3d0/devfreq/governor /sys/class/devfreq/*gpu*/governor; do [ -f \"\$f\" ] && echo \"ORIG_GPU:\$f=\$(cat \"\$f\")\" && break; done")
            }
            appendLine("for f in /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor; do [ -w \"\$f\" ] && echo '$targetCpuGov' > \"\$f\" 2>/dev/null || true; done")
            if (targetGpuGov != null) {
                appendLine("for f in /sys/class/kgsl/kgsl-3d0/devfreq/governor /sys/class/devfreq/*gpu*/governor; do")
                appendLine("  if [ -w \"\$f\" ]; then echo '$targetGpuGov' > \"\$f\" 2>/dev/null || echo 'simple_ondemand' > \"\$f\" 2>/dev/null || true; break; fi")
                appendLine("done")
            }
            // Always keep hardware throttling enabled for safety!
            appendLine("[ -w /sys/class/kgsl/kgsl-3d0/throttling ] && echo 1 > /sys/class/kgsl/kgsl-3d0/throttling 2>/dev/null || true")
            appendLine("echo APPLIED:$targetCpuGov")
        }

        val res = RootManager.runRootCommand(captureAndApply).getOrNull() ?: return null
        if (savedOriginalCpuGovernors.isEmpty()) {
            val captured = mutableMapOf<String, String>()
            res.lineSequence().filter { it.startsWith("ORIG_CPU:") }.forEach { line ->
                val pair = line.removePrefix("ORIG_CPU:")
                val idx = pair.indexOf('=')
                if (idx > 0) captured[pair.substring(0, idx)] = pair.substring(idx + 1).trim()
            }
            if (captured.isNotEmpty()) savedOriginalCpuGovernors = captured
        }
        if (savedOriginalGpuGovernor == null) {
            val gLine = res.lineSequence().firstOrNull { it.startsWith("ORIG_GPU:") }
            if (gLine != null) {
                val pair = gLine.removePrefix("ORIG_GPU:")
                val idx = pair.indexOf('=')
                if (idx > 0) savedOriginalGpuGovernor = pair.substring(0, idx) to pair.substring(idx + 1).trim()
            }
        }
        return if (res.contains("APPLIED:")) targetCpuGov else null
    }

    private fun readBatteryInfo(context: Context): Triple<Float?, Int, Boolean> = runCatching {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val rawTemp = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        val tempC = if (rawTemp > 0) rawTemp / 10f else null
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt() else 100
        val plugged = (intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        Triple(tempC, pct, plugged)
    }.getOrDefault(Triple(null, 100, false))

    private fun readCpuCoreFreqs(): List<CpuCoreFreq> = runCatching {
        val cpuDir = File("/sys/devices/system/cpu")
        val cores = cpuDir.listFiles { f ->
            f.isDirectory && Regex("^cpu\\d+$").matches(f.name)
        }?.sortedBy { it.name.removePrefix("cpu").toIntOrNull() ?: 0 }.orEmpty()

        cores.mapNotNull { dir ->
            val idx = dir.name.removePrefix("cpu").toIntOrNull() ?: return@mapNotNull null
            val cpufreq = File(dir, "cpufreq")
            val cur = readLongFile(File(cpufreq, "scaling_cur_freq")) ?: return@mapNotNull null
            val min = readLongFile(File(cpufreq, "scaling_min_freq")) ?: 0L
            val max = readLongFile(File(cpufreq, "scaling_max_freq")) ?: cur.coerceAtLeast(1L)
            val gov = readTextFile(File(cpufreq, "scaling_governor")) ?: "unknown"
            CpuCoreFreq(idx, cur, min, max, gov)
        }
    }.getOrDefault(emptyList())

    private fun readAvailableGovernors(): List<String> = runCatching {
        val f = File("/sys/devices/system/cpu/cpu0/cpufreq/scaling_available_governors")
        readTextFile(f)?.split(Regex("\\s+"))?.filter { it.isNotBlank() }.orEmpty()
    }.getOrDefault(emptyList())

    private fun readMaxThermalZoneTempC(): Float? = runCatching {
        val base = File("/sys/class/thermal")
        val zones = base.listFiles { f -> f.isDirectory && f.name.startsWith("thermal_zone") }.orEmpty()
        var maxC: Float? = null
        zones.take(24).forEach { z ->
            val type = readTextFile(File(z, "type"))?.lowercase().orEmpty()
            if (type.contains("cpu") || type.contains("gpu") || type.contains("soc") || type.contains("tsens") || type.contains("ap")) {
                val raw = readLongFile(File(z, "temp")) ?: return@forEach
                val c = if (raw > 1000L) raw / 1000f else raw.toFloat()
                if (c in 10f..115f && (maxC == null || c > maxC!!)) {
                    maxC = c
                }
            }
        }
        maxC
    }.getOrNull()

    private fun readGpuInfo(): Pair<String?, Int?> = runCatching {
        val kgslGov = readTextFile(File("/sys/class/kgsl/kgsl-3d0/devfreq/governor"))
        val kgslFreq = readLongFile(File("/sys/class/kgsl/kgsl-3d0/gpuclk"))?.let { (it / 1_000_000L).toInt() }
        if (kgslGov != null || kgslFreq != null) return@runCatching kgslGov to kgslFreq

        val devfreqBase = File("/sys/class/devfreq")
        val gpuNode = devfreqBase.listFiles()?.firstOrNull { it.name.contains("gpu", ignoreCase = true) }
        if (gpuNode != null) {
            val gov = readTextFile(File(gpuNode, "governor"))
            val freq = readLongFile(File(gpuNode, "cur_freq"))?.let { (it / 1_000_000L).toInt() }
            return@runCatching gov to freq
        }
        null to null
    }.getOrDefault(null to null)

    private fun readLongFile(file: File): Long? = readTextFile(file)?.toLongOrNull()

    private fun readTextFile(file: File): String? = runCatching {
        if (file.exists() && file.canRead()) file.readText().trim().takeIf { it.isNotEmpty() } else null
    }.getOrNull()
}
