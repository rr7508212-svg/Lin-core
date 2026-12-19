package com.example

import com.example.core.design.DesignActionType
import com.example.core.design.DesignDocument
import com.example.core.design.DesignHistoryStack
import com.example.core.design.DesignLayerType
import com.example.core.design.FigmaDesignEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.io.path.createTempDirectory

@RunWith(RobolectricTestRunner::class)
class FigmaDesignModelTest {

    @Test
    fun designDocumentJsonRoundTripPreservesLayersAndActions() {
        val original = DesignDocument(
            name = "My Neon Desk",
            showLiveOnDesktop = true,
            snapToGrid = true,
            layers = listOf(
                FigmaDesignEngine.createLayer(DesignLayerType.BUTTON, 0).copy(
                    text = "Launch Shell",
                    action = DesignActionType.RUN_COMMAND,
                    commandPayload = "ls -la",
                ),
            ),
        )
        val parsed = DesignDocument.fromJson(original.toJson()).getOrThrow()
        assertEquals("My Neon Desk", parsed.name)
        assertTrue(parsed.showLiveOnDesktop)
        assertEquals(1, parsed.layers.size)
        assertEquals("Launch Shell", parsed.layers.first().text)
        assertEquals(DesignActionType.RUN_COMMAND, parsed.layers.first().action)
        assertEquals("ls -la", parsed.layers.first().commandPayload)
    }

    @Test
    fun duplicateAndReorderZOrderWork() {
        val doc = DesignDocument()
        val firstId = doc.layers.first().id
        val (withDup, newId) = FigmaDesignEngine.duplicateLayer(doc, firstId)
        assertNotNull(newId)
        assertEquals(doc.layers.size + 1, withDup.layers.size)

        val moved = FigmaDesignEngine.moveLayerZ(withDup, firstId, bringForward = true)
        assertEquals(1, moved.layers.indexOfFirst { it.id == firstId })
    }

    @Test
    fun undoRedoAndSnapWork() {
        val stack = DesignHistoryStack()
        val initial = DesignDocument(layers = emptyList())
        stack.pushSnapshot(initial)
        val added = initial.copy(layers = listOf(FigmaDesignEngine.createLayer(DesignLayerType.FRAME, 0)))

        assertTrue(stack.canUndo)
        val undone = stack.undo(added)
        assertEquals(0, undone?.layers?.size)

        assertTrue(stack.canRedo)
        val redone = stack.redo(undone!!)
        assertEquals(1, redone?.layers?.size)
        assertFalse(stack.canRedo)

        assertEquals(0.24f, FigmaDesignEngine.snapValue(0.233f, 0.02f, true), 0.001f)
        assertEquals(0.233f, FigmaDesignEngine.snapValue(0.233f, 0.02f, false), 0.001f)
    }

    @Test
    fun atomicSaveAndLoadPersistsDesignJson() {
        val tmp = createTempDirectory("lincore_design").toFile()
        try {
            val doc = DesignDocument(name = "Saved UI", showLiveOnDesktop = true)
            FigmaDesignEngine.save(tmp, doc).getOrThrow()
            val loaded = FigmaDesignEngine.loadOrCreate(tmp)
            assertEquals("Saved UI", loaded.name)
            assertTrue(loaded.showLiveOnDesktop)
            assertEquals(doc.layers.size, loaded.layers.size)
        } finally {
            tmp.deleteRecursively()
        }
    }
}
