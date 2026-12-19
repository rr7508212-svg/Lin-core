package com.example.core.design

import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

enum class DesignLayerType(val id: String, val label: String) {
    FRAME("frame", "Frame / Card"),
    TEXT("text", "Text Label"),
    BUTTON("button", "Button"),
    SHORTCUT("shortcut", "App Shortcut"),
    STATUS_PILL("status_pill", "Status Pill"),
    DIVIDER("divider", "Divider");

    companion object {
        fun fromId(id: String): DesignLayerType =
            entries.firstOrNull { it.id == id } ?: FRAME
    }
}

enum class DesignActionType(val id: String, val label: String) {
    NONE("none", "No Action"),
    OPEN_FILES("open_files", "Open Files"),
    OPEN_BROWSER("open_browser", "Open Browser"),
    OPEN_TERMINAL("open_terminal", "Open Terminal"),
    OPEN_EDITOR("open_editor", "Open Code Editor"),
    OPEN_MONITOR("open_monitor", "Open System Monitor"),
    OPEN_DISTROS("open_distros", "Open Distros & Root"),
    OPEN_DISPLAY("open_display", "Open Local Display"),
    OPEN_UI_STUDIO("open_ui_studio", "Open UI Studio"),
    TOGGLE_KEYBOARD("toggle_keyboard", "Toggle PC Keyboard"),
    OPEN_POWER("open_power", "Open Power Menu"),
    RUN_COMMAND("run_command", "Run Shell Command");

    companion object {
        fun fromId(id: String): DesignActionType =
            entries.firstOrNull { it.id == id } ?: NONE
    }
}

data class DesignLayer(
    val id: String = "layer-${UUID.randomUUID().toString().take(8)}",
    val name: String,
    val type: DesignLayerType,
    /** Normalized artboard coordinates (0f..1f) so designs adapt to every phone/tablet size. */
    val x: Float = 0.08f,
    val y: Float = 0.12f,
    val width: Float = 0.36f,
    val height: Float = 0.09f,
    val fillHex: String = "#1D2024",
    val strokeHex: String = "#44474F",
    val strokeWidthDp: Float = 0.5f,
    val cornerRadiusDp: Float = 20f,
    val opacity: Float = 0.96f,
    val text: String = "Label",
    val textHex: String = "#E2E2E9",
    val fontSizeSp: Float = 13f,
    val isBold: Boolean = true,
    val action: DesignActionType = DesignActionType.NONE,
    val commandPayload: String = "",
    val visible: Boolean = true,
    val locked: Boolean = false,
) {
    val fillColor: Color get() = parseColor(fillHex, Color(0xFF1D2024))
    val strokeColor: Color get() = parseColor(strokeHex, Color(0xFF44474F))
    val textColor: Color get() = parseColor(textHex, Color(0xFFE2E2E9))
}

data class DesignDocument(
    val name: String = "My Desktop UI",
    val showLiveOnDesktop: Boolean = true,
    val snapToGrid: Boolean = true,
    val gridStepFraction: Float = 0.02f, // 2% artboard grid
    val layers: List<DesignLayer> = defaultStarterLayers(),
    val updatedAtMs: Long = System.currentTimeMillis(),
) {
    fun toJson(): String = JSONObject().apply {
        put("name", name)
        put("showLiveOnDesktop", showLiveOnDesktop)
        put("snapToGrid", snapToGrid)
        put("gridStepFraction", gridStepFraction.toDouble())
        put("updatedAtMs", updatedAtMs)
        put("layers", JSONArray().apply {
            layers.forEach { l ->
                put(JSONObject().apply {
                    put("id", l.id)
                    put("name", l.name)
                    put("type", l.type.id)
                    put("x", l.x.toDouble())
                    put("y", l.y.toDouble())
                    put("width", l.width.toDouble())
                    put("height", l.height.toDouble())
                    put("fillHex", l.fillHex)
                    put("strokeHex", l.strokeHex)
                    put("strokeWidthDp", l.strokeWidthDp.toDouble())
                    put("cornerRadiusDp", l.cornerRadiusDp.toDouble())
                    put("opacity", l.opacity.toDouble())
                    put("text", l.text)
                    put("textHex", l.textHex)
                    put("fontSizeSp", l.fontSizeSp.toDouble())
                    put("isBold", l.isBold)
                    put("action", l.action.id)
                    put("commandPayload", l.commandPayload)
                    put("visible", l.visible)
                    put("locked", l.locked)
                })
            }
        })
    }.toString(2)

    companion object {
        fun fromJson(raw: String): Result<DesignDocument> = runCatching {
            val root = JSONObject(raw)
            val arr = root.optJSONArray("layers") ?: JSONArray()
            val list = mutableListOf<DesignLayer>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    DesignLayer(
                        id = o.optString("id", "layer-$i"),
                        name = o.optString("name", "Layer ${i + 1}"),
                        type = DesignLayerType.fromId(o.optString("type", "frame")),
                        x = o.optDouble("x", 0.08).toFloat().coerceIn(0f, 0.96f),
                        y = o.optDouble("y", 0.12).toFloat().coerceIn(0f, 0.96f),
                        width = o.optDouble("width", 0.35).toFloat().coerceIn(0.06f, 1f),
                        height = o.optDouble("height", 0.09).toFloat().coerceIn(0.02f, 0.95f),
                        fillHex = validHex(o.optString("fillHex"), "#16202C"),
                        strokeHex = validHex(o.optString("strokeHex"), "#39D353"),
                        strokeWidthDp = o.optDouble("strokeWidthDp", 1.0).toFloat().coerceIn(0f, 6f),
                        cornerRadiusDp = o.optDouble("cornerRadiusDp", 12.0).toFloat().coerceIn(0f, 36f),
                        opacity = o.optDouble("opacity", 0.94).toFloat().coerceIn(0.05f, 1f),
                        text = o.optString("text", ""),
                        textHex = validHex(o.optString("textHex"), "#E6EDF3"),
                        fontSizeSp = o.optDouble("fontSizeSp", 13.0).toFloat().coerceIn(8f, 32f),
                        isBold = o.optBoolean("isBold", true),
                        action = DesignActionType.fromId(o.optString("action", "none")),
                        commandPayload = o.optString("commandPayload", ""),
                        visible = o.optBoolean("visible", true),
                        locked = o.optBoolean("locked", false),
                    ),
                )
            }
            DesignDocument(
                name = root.optString("name", "My Desktop UI"),
                showLiveOnDesktop = root.optBoolean("showLiveOnDesktop", false),
                snapToGrid = root.optBoolean("snapToGrid", true),
                gridStepFraction = root.optDouble("gridStepFraction", 0.02).toFloat().coerceIn(0.01f, 0.1f),
                layers = list,
                updatedAtMs = root.optLong("updatedAtMs", System.currentTimeMillis()),
            )
        }

        fun defaultStarterLayers(): List<DesignLayer> = listOf(
            DesignLayer(
                id = "starter-hero-card",
                name = "Quick Dock Card",
                type = DesignLayerType.FRAME,
                x = 0.06f,
                y = 0.72f,
                width = 0.88f,
                height = 0.14f,
                fillHex = "#1D2024",
                strokeHex = "#00000000",
                strokeWidthDp = 0f,
                cornerRadiusDp = 28f,
                opacity = 0.94f,
                text = "",
                action = DesignActionType.NONE,
            ),
            DesignLayer(
                id = "starter-title",
                name = "Greeting Label",
                type = DesignLayerType.TEXT,
                x = 0.11f,
                y = 0.74f,
                width = 0.48f,
                height = 0.05f,
                fillHex = "#00000000",
                strokeHex = "#00000000",
                strokeWidthDp = 0f,
                cornerRadiusDp = 0f,
                opacity = 1f,
                text = "My Linux Desk",
                textHex = "#E2E2E9",
                fontSizeSp = 13f,
                isBold = true,
            ),
            DesignLayer(
                id = "starter-pill",
                name = "Live Status Pill",
                type = DesignLayerType.STATUS_PILL,
                x = 0.62f,
                y = 0.74f,
                width = 0.28f,
                height = 0.045f,
                fillHex = "#282A2F",
                strokeHex = "#00000000",
                strokeWidthDp = 0f,
                cornerRadiusDp = 24f,
                opacity = 1f,
                text = "RAM • PWR",
                textHex = "#C2E7FF",
                fontSizeSp = 10.5f,
                action = DesignActionType.OPEN_MONITOR,
            ),
            DesignLayer(
                id = "starter-btn-term",
                name = "Launch Terminal",
                type = DesignLayerType.BUTTON,
                x = 0.10f,
                y = 0.79f,
                width = 0.38f,
                height = 0.055f,
                fillHex = "#0842A0",
                strokeHex = "#00000000",
                strokeWidthDp = 0f,
                cornerRadiusDp = 24f,
                opacity = 1f,
                text = "Terminal",
                textHex = "#D3E3FD",
                fontSizeSp = 12.5f,
                action = DesignActionType.OPEN_TERMINAL,
            ),
            DesignLayer(
                id = "starter-btn-files",
                name = "Launch Files",
                type = DesignLayerType.SHORTCUT,
                x = 0.52f,
                y = 0.79f,
                width = 0.38f,
                height = 0.055f,
                fillHex = "#282A2F",
                strokeHex = "#00000000",
                strokeWidthDp = 0f,
                cornerRadiusDp = 24f,
                opacity = 1f,
                text = "Files",
                textHex = "#E2E2E9",
                fontSizeSp = 12.5f,
                action = DesignActionType.OPEN_FILES,
            ),
        )
    }
}

object FigmaDesignEngine {

    fun designFile(homeDir: File): File {
        val dir = File(homeDir, ".config/lincore").also { it.mkdirs() }
        return File(dir, "design.json")
    }

    fun loadOrCreate(homeDir: File): DesignDocument {
        val file = designFile(homeDir)
        if (!file.exists()) {
            // Start with custom overlay hidden until user explicitly publishes from Canvas
            val starter = DesignDocument(showLiveOnDesktop = false)
            runCatching { save(homeDir, starter) }
            return starter
        }
        return runCatching {
            DesignDocument.fromJson(file.readText(Charsets.UTF_8)).getOrThrow()
        }.getOrElse { DesignDocument(showLiveOnDesktop = false) }
    }

    fun save(homeDir: File, doc: DesignDocument): Result<File> = runCatching {
        val file = designFile(homeDir)
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(doc.copy(updatedAtMs = System.currentTimeMillis()).toJson() + "\n", Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(tmp.readText(Charsets.UTF_8), Charsets.UTF_8)
            tmp.delete()
        }
        file
    }

    fun snapValue(value: Float, step: Float, enabled: Boolean): Float {
        if (!enabled || step <= 0f) return value
        return (value / step).roundToInt() * step
    }

    fun createLayer(type: DesignLayerType, existingCount: Int): DesignLayer {
        val offset = (existingCount % 5) * 0.03f
        return when (type) {
            DesignLayerType.FRAME -> DesignLayer(
                name = "Frame ${existingCount + 1}",
                type = type,
                x = (0.12f + offset).coerceAtMost(0.50f),
                y = (0.20f + offset).coerceAtMost(0.60f),
                width = 0.56f,
                height = 0.16f,
                fillHex = "#1D2024",
                strokeHex = "#00000000",
                strokeWidthDp = 0f,
                cornerRadiusDp = 24f,
                text = "",
            )
            DesignLayerType.TEXT -> DesignLayer(
                name = "Text ${existingCount + 1}",
                type = type,
                x = (0.14f + offset).coerceAtMost(0.55f),
                y = (0.24f + offset).coerceAtMost(0.70f),
                width = 0.44f,
                height = 0.06f,
                fillHex = "#00000000",
                strokeHex = "#00000000",
                strokeWidthDp = 0f,
                cornerRadiusDp = 0f,
                text = "Custom Text",
                textHex = "#E2E2E9",
                fontSizeSp = 15f,
            )
            DesignLayerType.BUTTON -> DesignLayer(
                name = "Button ${existingCount + 1}",
                type = type,
                x = (0.20f + offset).coerceAtMost(0.52f),
                y = (0.30f + offset).coerceAtMost(0.72f),
                width = 0.42f,
                height = 0.065f,
                fillHex = "#0842A0",
                strokeHex = "#00000000",
                strokeWidthDp = 0f,
                cornerRadiusDp = 24f,
                text = "Run Action",
                textHex = "#D3E3FD",
                fontSizeSp = 13f,
                action = DesignActionType.OPEN_TERMINAL,
            )
            DesignLayerType.SHORTCUT -> DesignLayer(
                name = "Shortcut ${existingCount + 1}",
                type = type,
                x = (0.18f + offset).coerceAtMost(0.66f),
                y = (0.36f + offset).coerceAtMost(0.72f),
                width = 0.24f,
                height = 0.10f,
                fillHex = "#282A2F",
                strokeHex = "#00000000",
                strokeWidthDp = 0f,
                cornerRadiusDp = 22f,
                text = "Browser",
                textHex = "#E2E2E9",
                fontSizeSp = 11.5f,
                action = DesignActionType.OPEN_BROWSER,
            )
            DesignLayerType.STATUS_PILL -> DesignLayer(
                name = "Status Pill ${existingCount + 1}",
                type = type,
                x = (0.26f + offset).coerceAtMost(0.58f),
                y = (0.14f + offset).coerceAtMost(0.70f),
                width = 0.34f,
                height = 0.048f,
                fillHex = "#004C69",
                strokeHex = "#00000000",
                strokeWidthDp = 0f,
                cornerRadiusDp = 24f,
                text = "RAM • PWR",
                textHex = "#C2E7FF",
                fontSizeSp = 11f,
                action = DesignActionType.OPEN_MONITOR,
            )
            DesignLayerType.DIVIDER -> DesignLayer(
                name = "Divider ${existingCount + 1}",
                type = type,
                x = 0.10f,
                y = (0.45f + offset).coerceAtMost(0.85f),
                width = 0.80f,
                height = 0.02f,
                fillHex = "#44474F",
                strokeHex = "#00000000",
                strokeWidthDp = 0f,
                cornerRadiusDp = 4f,
                text = "",
            )
        }
    }

    fun duplicateLayer(doc: DesignDocument, layerId: String): Pair<DesignDocument, String?> {
        val target = doc.layers.firstOrNull { it.id == layerId } ?: return doc to null
        val copy = target.copy(
            id = "layer-${UUID.randomUUID().toString().take(8)}",
            name = "${target.name} Copy",
            x = (target.x + 0.03f).coerceAtMost(1f - target.width),
            y = (target.y + 0.03f).coerceAtMost(1f - target.height),
        )
        return doc.copy(layers = doc.layers + copy) to copy.id
    }

    fun moveLayerZ(doc: DesignDocument, layerId: String, bringForward: Boolean): DesignDocument {
        val idx = doc.layers.indexOfFirst { it.id == layerId }
        if (idx < 0) return doc
        val targetIdx = if (bringForward) idx + 1 else idx - 1
        if (targetIdx !in doc.layers.indices) return doc
        val mutable = doc.layers.toMutableList()
        val item = mutable.removeAt(idx)
        mutable.add(targetIdx, item)
        return doc.copy(layers = mutable)
    }

    fun updateLayer(doc: DesignDocument, layerId: String, transform: (DesignLayer) -> DesignLayer): DesignDocument {
        return doc.copy(
            layers = doc.layers.map { if (it.id == layerId) transform(it) else it },
        )
    }

    fun deleteLayer(doc: DesignDocument, layerId: String): DesignDocument {
        return doc.copy(layers = doc.layers.filterNot { it.id == layerId })
    }
}

class DesignHistoryStack(private val maxDepth: Int = 30) {
    private val undoStack = ArrayDeque<DesignDocument>()
    private val redoStack = ArrayDeque<DesignDocument>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun pushSnapshot(doc: DesignDocument) {
        if (undoStack.lastOrNull() == doc) return
        undoStack.addLast(doc)
        while (undoStack.size > maxDepth) undoStack.removeFirst()
        redoStack.clear()
    }

    fun undo(current: DesignDocument): DesignDocument? {
        if (undoStack.isEmpty()) return null
        redoStack.addLast(current)
        return undoStack.removeLast()
    }

    fun redo(current: DesignDocument): DesignDocument? {
        if (redoStack.isEmpty()) return null
        undoStack.addLast(current)
        return redoStack.removeLast()
    }
}

private fun validHex(input: String?, fallback: String): String {
    if (input.isNullOrBlank()) return fallback
    val norm = if (input.startsWith("#")) input else "#$input"
    return if (Regex("^#[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?$").matches(norm)) norm else fallback
}

private fun parseColor(hex: String, fallback: Color): Color = runCatching {
    Color(android.graphics.Color.parseColor(hex))
}.getOrDefault(fallback)
