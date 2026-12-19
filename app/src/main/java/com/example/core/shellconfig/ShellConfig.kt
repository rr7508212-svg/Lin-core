package com.example.core.shellconfig

import androidx.compose.ui.graphics.Color
import org.json.JSONObject
import java.io.File

enum class ShellPreset(val id: String, val label: String, val subtitle: String) {
    WORKSTATION("workstation", "Linux Workstation", "Hyprland / Wayland style top bar + floating dock"),
    CLASSIC("classic", "Linux Classic", "XFCE style bottom taskbar + app menu"),
    CUSTOM("custom", "Custom Shell", "Driven directly by ~/.config/lincore/shell.json"),
}

data class ShellConfig(
    val presetId: String = "workstation",
    val panelPosition: String = "top", // "top" or "bottom"
    val panelHeightDp: Int = 44,
    val showDock: Boolean = true,
    val showDesktopIcons: Boolean = true,
    val showWorkspaces: Boolean = true,
    val showRamTray: Boolean = true,
    val windowCornerRadiusDp: Int = 12,
    val windowBorderWidthDp: Float = 1f,
    val windowTitleBarHeightDp: Int = 38,
    val windowOpacity: Float = 0.96f,
    val wallpaperDimAlpha: Float = 0.30f,
    val desktopGridColumns: Int = 3,
    val fontScale: Float = 1.0f,
    val bgHex: String = "#0A0E14",
    val windowBgHex: String = "#10161F",
    val titleBarHex: String = "#16202C",
    val panelBgHex: String = "#0E141D",
    val accentHex: String = "#39D353",
    val secondaryHex: String = "#38BDF8",
    val dangerHex: String = "#F43F5E",
    val textHex: String = "#E6EDF3",
    val mutedHex: String = "#94A3B8",
    val borderHex: String = "#263548",
) {
    val bgColor: Color get() = parseHexColor(bgHex, Color(0xFF0A0E14))
    val windowBgColor: Color get() = parseHexColor(windowBgHex, Color(0xFF10161F))
    val titleBarColor: Color get() = parseHexColor(titleBarHex, Color(0xFF16202C))
    val panelBgColor: Color get() = parseHexColor(panelBgHex, Color(0xFF0E141D))
    val accentColor: Color get() = parseHexColor(accentHex, Color(0xFF39D353))
    val secondaryColor: Color get() = parseHexColor(secondaryHex, Color(0xFF38BDF8))
    val dangerColor: Color get() = parseHexColor(dangerHex, Color(0xFFF43F5E))
    val textColor: Color get() = parseHexColor(textHex, Color(0xFFE6EDF3))
    val mutedColor: Color get() = parseHexColor(mutedHex, Color(0xFF94A3B8))
    val borderColor: Color get() = parseHexColor(borderHex, Color(0xFF263548))

    fun toPrettyJson(): String = JSONObject().apply {
        put("preset", presetId)
        put(
            "panel",
            JSONObject().apply {
                put("position", panelPosition)
                put("heightDp", panelHeightDp)
                put("showWorkspaces", showWorkspaces)
                put("showRamTray", showRamTray)
                put("background", panelBgHex)
            },
        )
        put(
            "desktop",
            JSONObject().apply {
                put("showDock", showDock)
                put("showIcons", showDesktopIcons)
                put("gridColumns", desktopGridColumns)
                put("wallpaperDim", wallpaperDimAlpha.toDouble())
                put("background", bgHex)
            },
        )
        put(
            "window",
            JSONObject().apply {
                put("cornerRadiusDp", windowCornerRadiusDp)
                put("borderWidthDp", windowBorderWidthDp.toDouble())
                put("titleBarHeightDp", windowTitleBarHeightDp)
                put("opacity", windowOpacity.toDouble())
                put("background", windowBgHex)
                put("titleBar", titleBarHex)
                put("border", borderHex)
            },
        )
        put(
            "tokens",
            JSONObject().apply {
                put("fontScale", fontScale.toDouble())
                put("accent", accentHex)
                put("secondary", secondaryHex)
                put("danger", dangerHex)
                put("text", textHex)
                put("muted", mutedHex)
            },
        )
    }.toString(2)

    companion object {
        val WorkstationDefault = ShellConfig()

        val ClassicDefault = ShellConfig(
            presetId = "classic",
            panelPosition = "bottom",
            panelHeightDp = 46,
            showDock = false,
            showDesktopIcons = true,
            showWorkspaces = true,
            showRamTray = true,
            windowCornerRadiusDp = 6,
            windowBorderWidthDp = 1.2f,
            windowTitleBarHeightDp = 36,
            windowOpacity = 0.99f,
            wallpaperDimAlpha = 0.36f,
            desktopGridColumns = 3,
            bgHex = "#12171E",
            windowBgHex = "#1B222C",
            titleBarHex = "#25303E",
            panelBgHex = "#151C25",
            accentHex = "#2DD4BF",
            secondaryHex = "#60A5FA",
            dangerHex = "#FB7185",
            textHex = "#F1F5F9",
            mutedHex = "#94A3B8",
            borderHex = "#334155",
        )

        fun forPreset(presetId: String): ShellConfig = when (presetId) {
            "classic" -> ClassicDefault
            else -> WorkstationDefault
        }
    }
}

object ShellConfigEngine {
    fun configFile(homeDir: File): File {
        val dir = File(homeDir, ".config/lincore").also { it.mkdirs() }
        return File(dir, "shell.json")
    }

    fun loadOrCreate(homeDir: File): ShellConfig {
        val file = configFile(homeDir)
        if (!file.exists()) {
            val default = ShellConfig.WorkstationDefault
            runCatching { file.writeText(default.toPrettyJson() + "\n") }
            return default
        }
        return parse(file.readText()).getOrElse { ShellConfig.WorkstationDefault }
    }

    fun save(homeDir: File, config: ShellConfig): Result<File> = runCatching {
        val file = configFile(homeDir)
        file.parentFile?.mkdirs()
        file.writeText(config.toPrettyJson() + "\n")
        file
    }

    fun saveRawAndParse(homeDir: File, rawJson: String): Result<ShellConfig> {
        val parsed = parse(rawJson)
        return parsed.mapCatching { cfg ->
            val file = configFile(homeDir)
            file.parentFile?.mkdirs()
            file.writeText(cfg.toPrettyJson() + "\n")
            cfg
        }
    }

    fun parse(rawJson: String): Result<ShellConfig> = runCatching {
        val root = JSONObject(rawJson)
        val panel = root.optJSONObject("panel")
        val desktop = root.optJSONObject("desktop")
        val window = root.optJSONObject("window")
        val tokens = root.optJSONObject("tokens")

        fun validHex(input: String?, fallback: String): String {
            if (input.isNullOrBlank()) return fallback
            val normalized = if (input.startsWith("#")) input else "#$input"
            return if (Regex("^#[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?$").matches(normalized)) normalized else fallback
        }

        val pos = panel?.optString("position", "top")?.lowercase().orEmpty()
        ShellConfig(
            presetId = root.optString("preset", "custom"),
            panelPosition = if (pos == "bottom") "bottom" else "top",
            panelHeightDp = (panel?.optInt("heightDp", 44) ?: 44).coerceIn(36, 64),
            showWorkspaces = panel?.optBoolean("showWorkspaces", true) ?: true,
            showRamTray = panel?.optBoolean("showRamTray", true) ?: true,
            panelBgHex = validHex(panel?.optString("background"), "#0E141D"),
            showDock = desktop?.optBoolean("showDock", true) ?: true,
            showDesktopIcons = desktop?.optBoolean("showIcons", true) ?: true,
            desktopGridColumns = (desktop?.optInt("gridColumns", 3) ?: 3).coerceIn(2, 6),
            wallpaperDimAlpha = (desktop?.optDouble("wallpaperDim", 0.30) ?: 0.30).toFloat().coerceIn(0f, 0.85f),
            bgHex = validHex(desktop?.optString("background"), "#0A0E14"),
            windowCornerRadiusDp = (window?.optInt("cornerRadiusDp", 12) ?: 12).coerceIn(0, 28),
            windowBorderWidthDp = (window?.optDouble("borderWidthDp", 1.0) ?: 1.0).toFloat().coerceIn(0f, 4f),
            windowTitleBarHeightDp = (window?.optInt("titleBarHeightDp", 38) ?: 38).coerceIn(32, 56),
            windowOpacity = (window?.optDouble("opacity", 0.96) ?: 0.96).toFloat().coerceIn(0.65f, 1.0f),
            windowBgHex = validHex(window?.optString("background"), "#10161F"),
            titleBarHex = validHex(window?.optString("titleBar"), "#16202C"),
            borderHex = validHex(window?.optString("border"), "#263548"),
            fontScale = (tokens?.optDouble("fontScale", 1.0) ?: 1.0).toFloat().coerceIn(0.75f, 1.4f),
            accentHex = validHex(tokens?.optString("accent"), "#39D353"),
            secondaryHex = validHex(tokens?.optString("secondary"), "#38BDF8"),
            dangerHex = validHex(tokens?.optString("danger"), "#F43F5E"),
            textHex = validHex(tokens?.optString("text"), "#E6EDF3"),
            mutedHex = validHex(tokens?.optString("muted"), "#94A3B8"),
        )
    }
}

private fun parseHexColor(hex: String, fallback: Color): Color = runCatching {
    Color(android.graphics.Color.parseColor(hex))
}.getOrDefault(fallback)
