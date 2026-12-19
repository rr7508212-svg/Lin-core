package com.example.core.shellconfig

import androidx.compose.ui.graphics.Color
import org.json.JSONObject
import java.io.File

enum class ShellPreset(val id: String, val label: String, val subtitle: String) {
    WORKSTATION("workstation", "Material Dark", "Google Material 3 dark tonal bar + floating pill dock"),
    CLASSIC("classic", "Material Light", "ChromeOS style light bottom shelf + clean rounded windows"),
    CUSTOM("custom", "Custom Shell", "Driven directly by ~/.config/lincore/shell.json"),
}

data class ShellConfig(
    val presetId: String = "workstation",
    val panelPosition: String = "top", // "top" or "bottom"
    val panelHeightDp: Int = 48,
    val showDock: Boolean = true,
    val showDesktopIcons: Boolean = true,
    val showWorkspaces: Boolean = true,
    val showRamTray: Boolean = true,
    val windowCornerRadiusDp: Int = 24,
    val windowBorderWidthDp: Float = 0.5f,
    val windowTitleBarHeightDp: Int = 44,
    val windowOpacity: Float = 0.98f,
    val wallpaperDimAlpha: Float = 0.24f,
    val desktopGridColumns: Int = 3,
    val fontScale: Float = 1.0f,
    val bgHex: String = "#111318",
    val windowBgHex: String = "#191C20",
    val titleBarHex: String = "#22252B",
    val panelBgHex: String = "#1D2024",
    val accentHex: String = "#A8C7FA",
    val secondaryHex: String = "#7FCFFF",
    val dangerHex: String = "#F2B8B5",
    val textHex: String = "#E2E2E9",
    val mutedHex: String = "#C4C6D0",
    val borderHex: String = "#3A3D45",
) {
    val bgColor: Color get() = parseHexColor(bgHex, Color(0xFF111318))
    val windowBgColor: Color get() = parseHexColor(windowBgHex, Color(0xFF191C20))
    val titleBarColor: Color get() = parseHexColor(titleBarHex, Color(0xFF22252B))
    val panelBgColor: Color get() = parseHexColor(panelBgHex, Color(0xFF1D2024))
    val accentColor: Color get() = parseHexColor(accentHex, Color(0xFFA8C7FA))
    val secondaryColor: Color get() = parseHexColor(secondaryHex, Color(0xFF7FCFFF))
    val dangerColor: Color get() = parseHexColor(dangerHex, Color(0xFFF2B8B5))
    val textColor: Color get() = parseHexColor(textHex, Color(0xFFE2E2E9))
    val mutedColor: Color get() = parseHexColor(mutedHex, Color(0xFFC4C6D0))
    val borderColor: Color get() = parseHexColor(borderHex, Color(0xFF3A3D45))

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
            panelHeightDp = 52,
            showDock = false,
            showDesktopIcons = true,
            showWorkspaces = true,
            showRamTray = true,
            windowCornerRadiusDp = 22,
            windowBorderWidthDp = 0.5f,
            windowTitleBarHeightDp = 44,
            windowOpacity = 0.99f,
            wallpaperDimAlpha = 0.12f,
            desktopGridColumns = 3,
            bgHex = "#EFF3FA",
            windowBgHex = "#FFFFFF",
            titleBarHex = "#EDEEF4",
            panelBgHex = "#F3F6FC",
            accentHex = "#0B57D0",
            secondaryHex = "#00639B",
            dangerHex = "#B3261E",
            textHex = "#1A1C20",
            mutedHex = "#44474F",
            borderHex = "#C4C6D0",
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
        val parsed = parse(file.readText()).getOrElse { ShellConfig.WorkstationDefault }
        // Automatically migrate untouched legacy neon defaults to the Material 3 theme
        val isLegacyDefault = parsed.presetId == "workstation" &&
            parsed.accentHex.equals("#39D353", ignoreCase = true) &&
            parsed.bgHex.equals("#0A0E14", ignoreCase = true)
        if (isLegacyDefault) {
            val upgraded = ShellConfig.WorkstationDefault
            runCatching { file.writeText(upgraded.toPrettyJson() + "\n") }
            return upgraded
        }
        return parsed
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
            panelHeightDp = (panel?.optInt("heightDp", 48) ?: 48).coerceIn(36, 64),
            showWorkspaces = panel?.optBoolean("showWorkspaces", true) ?: true,
            showRamTray = panel?.optBoolean("showRamTray", true) ?: true,
            panelBgHex = validHex(panel?.optString("background"), "#1D2024"),
            showDock = desktop?.optBoolean("showDock", true) ?: true,
            showDesktopIcons = desktop?.optBoolean("showIcons", true) ?: true,
            desktopGridColumns = (desktop?.optInt("gridColumns", 3) ?: 3).coerceIn(2, 6),
            wallpaperDimAlpha = (desktop?.optDouble("wallpaperDim", 0.24) ?: 0.24).toFloat().coerceIn(0f, 0.85f),
            bgHex = validHex(desktop?.optString("background"), "#111318"),
            windowCornerRadiusDp = (window?.optInt("cornerRadiusDp", 24) ?: 24).coerceIn(0, 32),
            windowBorderWidthDp = (window?.optDouble("borderWidthDp", 0.5) ?: 0.5).toFloat().coerceIn(0f, 4f),
            windowTitleBarHeightDp = (window?.optInt("titleBarHeightDp", 44) ?: 44).coerceIn(32, 56),
            windowOpacity = (window?.optDouble("opacity", 0.98) ?: 0.98).toFloat().coerceIn(0.65f, 1.0f),
            windowBgHex = validHex(window?.optString("background"), "#191C20"),
            titleBarHex = validHex(window?.optString("titleBar"), "#22252B"),
            borderHex = validHex(window?.optString("border"), "#3A3D45"),
            fontScale = (tokens?.optDouble("fontScale", 1.0) ?: 1.0).toFloat().coerceIn(0.75f, 1.4f),
            accentHex = validHex(tokens?.optString("accent"), "#A8C7FA"),
            secondaryHex = validHex(tokens?.optString("secondary"), "#7FCFFF"),
            dangerHex = validHex(tokens?.optString("danger"), "#F2B8B5"),
            textHex = validHex(tokens?.optString("text"), "#E2E2E9"),
            mutedHex = validHex(tokens?.optString("muted"), "#C4C6D0"),
        )
    }
}

private fun parseHexColor(hex: String, fallback: Color): Color = runCatching {
    Color(android.graphics.Color.parseColor(hex))
}.getOrDefault(fallback)
