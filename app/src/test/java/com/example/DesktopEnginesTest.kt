package com.example

import com.example.core.keyboard.PcKeyEvent
import com.example.core.keyboard.PcSpecialKey
import com.example.core.session.DesktopSessionSnapshot
import com.example.core.session.SavedBrowserTab
import com.example.core.session.SavedTerminalTab
import com.example.core.session.SavedWindowRecord
import com.example.core.session.SessionPersistence
import com.example.core.shellconfig.ShellConfig
import com.example.core.shellconfig.ShellConfigEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DesktopEnginesTest {

    @Test
    fun `shell config round trips cleanly to json`() {
        val dir = Files.createTempDirectory("lincore_cfg").toFile()
        try {
            val cfg = ShellConfig.WorkstationDefault.copy(
                presetId = "custom",
                panelPosition = "bottom",
                windowCornerRadiusDp = 18,
                accentHex = "#38BDF8",
            )
            assertTrue(ShellConfigEngine.save(dir, cfg).isSuccess)
            val loaded = ShellConfigEngine.loadOrCreate(dir)
            assertEquals("bottom", loaded.panelPosition)
            assertEquals(18, loaded.windowCornerRadiusDp)
            assertEquals("#38BDF8", loaded.accentHex)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `invalid shell json reports error cleanly`() {
        val result = ShellConfigEngine.parse("{not valid json")
        assertTrue(result.isFailure)
    }

    @Test
    fun `session persistence saves and restores windows drafts tabs and root steps`() {
        val dir = Files.createTempDirectory("lincore_sess").toFile()
        try {
            val snapshot = DesktopSessionSnapshot(
                setupComplete = true,
                activeWorkspace = 2,
                activeWindowId = "w1",
                windows = listOf(
                    SavedWindowRecord("w1", "editor", "notes.sh", 2, 0.05f, 0.05f, 0.9f, 0.7f, 12, false, false, ""),
                ),
                browserTabs = listOf(SavedBrowserTab("t1", "Alpine", "https://alpinelinux.org/downloads/")),
                activeBrowserTabId = "t1",
                editorOpenFilePath = "/tmp/notes.sh",
                editorDraftContent = "echo unsaved draft",
                editorIsDirty = true,
                terminalTabs = listOf(SavedTerminalTab("sh 1", "/home", "uname -a\nLinux", "HOST_SHELL")),
                completedRootSteps = setOf("backup", "dev_opts"),
            )
            assertTrue(SessionPersistence.save(dir, snapshot).isSuccess)
            val restored = SessionPersistence.load(dir)
            assertNotNull(restored)
            assertEquals(2, restored!!.activeWorkspace)
            assertEquals(1, restored.windows.size)
            assertEquals("echo unsaved draft", restored.editorDraftContent)
            assertTrue(restored.editorIsDirty)
            assertEquals(setOf("backup", "dev_opts"), restored.completedRootSteps)
            assertEquals("sh 1", restored.terminalTabs.first().title)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `pc keyboard maps special keys to X11 keysyms`() {
        assertEquals(0xFF0D, PcKeyEvent(PcSpecialKey.ENTER).toX11KeySym())
        assertEquals(0xFF1B, PcKeyEvent(PcSpecialKey.ESCAPE).toX11KeySym())
        assertEquals(0xFF09, PcKeyEvent(PcSpecialKey.TAB).toX11KeySym())
        assertEquals(0xFF52, PcKeyEvent(PcSpecialKey.ARROW_UP).toX11KeySym())
        assertEquals(0xFFBE, PcKeyEvent(PcSpecialKey.F1).toX11KeySym())
        assertEquals('a'.code, PcKeyEvent(PcSpecialKey.CHAR, char = 'a').toX11KeySym())
    }
}
