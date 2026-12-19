package com.example.core.session

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class SavedWindowRecord(
    val id: String,
    val appType: String,
    val title: String,
    val workspace: Int,
    val xFraction: Float,
    val yFraction: Float,
    val widthFraction: Float,
    val heightFraction: Float,
    val zOrder: Int,
    val isMinimized: Boolean,
    val isMaximized: Boolean,
    val payload: String,
)

data class SavedBrowserTab(
    val id: String,
    val title: String,
    val url: String,
)

data class SavedTerminalTab(
    val title: String,
    val cwd: String,
    val recentTranscript: String,
    val mode: String,
)

data class DesktopSessionSnapshot(
    val setupComplete: Boolean = false,
    val activeWorkspace: Int = 1,
    val workspaceCount: Int = 1,
    val activeWindowId: String? = null,
    val windows: List<SavedWindowRecord> = emptyList(),
    val browserTabs: List<SavedBrowserTab> = listOf(
        SavedBrowserTab("tab-1", "Alpine Linux", "https://alpinelinux.org/downloads/"),
    ),
    val activeBrowserTabId: String = "tab-1",
    val browserDesktopMode: Boolean = true,
    val editorOpenFilePath: String? = null,
    val editorDraftContent: String = "",
    val editorIsDirty: Boolean = false,
    val filesCurrentDirPath: String? = null,
    val uiStudioDraftJson: String = "",
    val terminalTabs: List<SavedTerminalTab> = emptyList(),
    val completedRootSteps: Set<String> = emptySet(),
    val lastDistroIdForVnc: String? = null,
    val savedAtMs: Long = System.currentTimeMillis(),
)

object SessionPersistence {
    fun sessionFile(homeDir: File): File {
        val dir = File(homeDir, ".config/lincore").also { it.mkdirs() }
        return File(dir, "session.json")
    }

    fun load(homeDir: File): DesktopSessionSnapshot? {
        val file = sessionFile(homeDir)
        if (!file.exists()) return null
        return runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))

            val windows = mutableListOf<SavedWindowRecord>()
            val winArr = root.optJSONArray("windows") ?: JSONArray()
            for (i in 0 until winArr.length()) {
                val o = winArr.getJSONObject(i)
                windows.add(
                    SavedWindowRecord(
                        id = o.getString("id"),
                        appType = o.getString("appType"),
                        title = o.getString("title"),
                        workspace = o.optInt("workspace", 1).coerceIn(1, 8),
                        xFraction = o.optDouble("x", 0.04).toFloat(),
                        yFraction = o.optDouble("y", 0.04).toFloat(),
                        widthFraction = o.optDouble("w", 0.92).toFloat(),
                        heightFraction = o.optDouble("h", 0.72).toFloat(),
                        zOrder = o.optInt("z", i),
                        isMinimized = o.optBoolean("min", false),
                        isMaximized = o.optBoolean("max", false),
                        payload = o.optString("payload", ""),
                    ),
                )
            }

            val bTabs = mutableListOf<SavedBrowserTab>()
            val bArr = root.optJSONArray("browserTabs") ?: JSONArray()
            for (i in 0 until bArr.length()) {
                val o = bArr.getJSONObject(i)
                bTabs.add(
                    SavedBrowserTab(
                        id = o.getString("id"),
                        title = o.optString("title", "New Tab"),
                        url = o.optString("url", "https://alpinelinux.org"),
                    ),
                )
            }

            val tTabs = mutableListOf<SavedTerminalTab>()
            val tArr = root.optJSONArray("terminalTabs") ?: JSONArray()
            for (i in 0 until tArr.length()) {
                val o = tArr.getJSONObject(i)
                tTabs.add(
                    SavedTerminalTab(
                        title = o.optString("title", "sh 1"),
                        cwd = o.optString("cwd", homeDir.absolutePath),
                        recentTranscript = o.optString("transcript", ""),
                        mode = o.optString("mode", "HOST_SHELL"),
                    ),
                )
            }

            val rootSteps = mutableSetOf<String>()
            val rArr = root.optJSONArray("completedRootSteps") ?: JSONArray()
            for (i in 0 until rArr.length()) {
                rootSteps.add(rArr.getString(i))
            }

            val maxWinWs = windows.maxOfOrNull { it.workspace } ?: 1
            val savedActiveWs = root.optInt("activeWorkspace", 1).coerceIn(1, 8)
            val savedWsCount = maxOf(root.optInt("workspaceCount", 1), maxWinWs, savedActiveWs).coerceIn(1, 8)

            DesktopSessionSnapshot(
                setupComplete = root.optBoolean("setupComplete", false),
                activeWorkspace = savedActiveWs,
                workspaceCount = savedWsCount,
                activeWindowId = root.optString("activeWindowId").takeIf { it.isNotBlank() },
                windows = windows,
                browserTabs = bTabs.ifEmpty {
                    listOf(SavedBrowserTab("tab-1", "Alpine Linux", "https://alpinelinux.org/downloads/"))
                },
                activeBrowserTabId = root.optString("activeBrowserTabId", bTabs.firstOrNull()?.id ?: "tab-1"),
                browserDesktopMode = root.optBoolean("browserDesktopMode", true),
                editorOpenFilePath = root.optString("editorOpenFilePath").takeIf { it.isNotBlank() },
                editorDraftContent = root.optString("editorDraftContent", ""),
                editorIsDirty = root.optBoolean("editorIsDirty", false),
                filesCurrentDirPath = root.optString("filesCurrentDirPath").takeIf { it.isNotBlank() },
                uiStudioDraftJson = root.optString("uiStudioDraftJson", ""),
                terminalTabs = tTabs,
                completedRootSteps = rootSteps,
                lastDistroIdForVnc = root.optString("lastDistroIdForVnc").takeIf { it.isNotBlank() },
                savedAtMs = root.optLong("savedAtMs", System.currentTimeMillis()),
            )
        }.getOrNull()
    }

    fun save(homeDir: File, snapshot: DesktopSessionSnapshot): Result<Unit> = runCatching {
        val file = sessionFile(homeDir)
        file.parentFile?.mkdirs()

        val root = JSONObject().apply {
            put("setupComplete", snapshot.setupComplete)
            put("activeWorkspace", snapshot.activeWorkspace)
            put("workspaceCount", snapshot.workspaceCount)
            put("activeWindowId", snapshot.activeWindowId.orEmpty())
            put("windows", JSONArray().apply {
                snapshot.windows.forEach { w ->
                    put(JSONObject().apply {
                        put("id", w.id)
                        put("appType", w.appType)
                        put("title", w.title)
                        put("workspace", w.workspace)
                        put("x", w.xFraction.toDouble())
                        put("y", w.yFraction.toDouble())
                        put("w", w.widthFraction.toDouble())
                        put("h", w.heightFraction.toDouble())
                        put("z", w.zOrder)
                        put("min", w.isMinimized)
                        put("max", w.isMaximized)
                        put("payload", w.payload)
                    })
                }
            })
            put("browserTabs", JSONArray().apply {
                snapshot.browserTabs.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("title", t.title)
                        put("url", t.url)
                    })
                }
            })
            put("activeBrowserTabId", snapshot.activeBrowserTabId)
            put("browserDesktopMode", snapshot.browserDesktopMode)
            put("editorOpenFilePath", snapshot.editorOpenFilePath.orEmpty())
            put("editorDraftContent", snapshot.editorDraftContent)
            put("editorIsDirty", snapshot.editorIsDirty)
            put("filesCurrentDirPath", snapshot.filesCurrentDirPath.orEmpty())
            put("uiStudioDraftJson", snapshot.uiStudioDraftJson)
            put("terminalTabs", JSONArray().apply {
                snapshot.terminalTabs.forEach { t ->
                    put(JSONObject().apply {
                        put("title", t.title)
                        put("cwd", t.cwd)
                        put("transcript", t.recentTranscript.takeLast(8000))
                        put("mode", t.mode)
                    })
                }
            })
            put("completedRootSteps", JSONArray().apply {
                snapshot.completedRootSteps.forEach { put(it) }
            })
            put("lastDistroIdForVnc", snapshot.lastDistroIdForVnc.orEmpty())
            put("savedAtMs", System.currentTimeMillis())
        }

        // Write atomically via temp file + rename so crashes never corrupt session
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(root.toString(2), Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(root.toString(2), Charsets.UTF_8)
            tmp.delete()
        }
    }
}
