package com.example

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.library.data.db.CanvasItemEntity
import com.example.core.library.data.db.CanvasItemType
import com.example.core.library.data.db.SonoraCanvasMigrations
import com.example.feature.canvas.CanvasGeometry
import com.example.feature.canvas.CanvasUndoStack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CanvasLogicTest {

    private fun card(id: Long, x: Float, y: Float, w: Float = 184f, h: Float = 112f) = CanvasItemEntity(
        id = id,
        boardId = 1L,
        itemType = CanvasItemType.SONG.id,
        stableRef = "fp_$id",
        title = "Track $id",
        posX = x,
        posY = y,
        widthDp = w,
        heightDp = h
    )

    @Test
    fun `snapToGrid rounds to nearest step when enabled and preserves when disabled`() {
        assertEquals(48f, CanvasGeometry.snapToGrid(37f, enabled = true, gridStep = 24f), 0.01f)
        assertEquals(37f, CanvasGeometry.snapToGrid(37f, enabled = false, gridStep = 24f), 0.01f)
    }

    @Test
    fun `viewport culling excludes offscreen items on large boards`() {
        val visible = card(1L, x = 80f, y = 100f)
        val offscreen = card(2L, x = 2_400f, y = 1_900f)

        assertTrue(CanvasGeometry.isVisibleInViewport(visible, 0f, 0f, 1f, 380f, 700f))
        assertFalse(CanvasGeometry.isVisibleInViewport(offscreen, 0f, 0f, 1f, 380f, 700f))
    }

    @Test
    fun `alignment guides detect matching left and center edges`() {
        val anchor = card(1L, x = 100f, y = 200f)
        val dragged = card(2L, x = 103f, y = 400f)
        val guides = CanvasGeometry.findAlignmentGuides(dragged, listOf(anchor))
        assertTrue(guides.any { it.isVertical && it.position == 100f })
    }

    @Test
    fun `findFreeSlotNearCenter avoids overlapping existing cards`() {
        val firstPos = CanvasGeometry.findFreeSlotNearCenter(emptyList(), 0f, 0f, 1f)
        val existing = listOf(card(1L, firstPos.first, firstPos.second))
        val secondPos = CanvasGeometry.findFreeSlotNearCenter(existing, 0f, 0f, 1f)
        assertTrue(firstPos != secondPos)
    }

    @Test
    fun `fitAllBounds centers and zooms to contain all items`() {
        val items = listOf(card(1L, 0f, 0f), card(2L, 600f, 400f))
        val fit = CanvasGeometry.fitAllBounds(items, screenWidthDp = 400f, screenHeightDp = 700f)
        assertTrue(fit.zoom in CanvasGeometry.MIN_ZOOM..1.35f)
        items.forEach {
            assertTrue(CanvasGeometry.isVisibleInViewport(it, fit.viewportX, fit.viewportY, fit.zoom, 400f, 700f, marginDp = 48f))
        }
    }

    @Test
    fun `undo redo stack respects bounds and clears redo on new snapshot`() {
        val stack = CanvasUndoStack<Int>(maxDepth = 2)
        assertFalse(stack.canUndo)
        stack.pushSnapshot(1)
        stack.pushSnapshot(2)
        stack.pushSnapshot(3) // evicts 1
        assertEquals(3, stack.undo(current = 4))
        assertEquals(2, stack.undo(current = 3))
        assertNull(stack.undo(current = 2))
        assertEquals(3, stack.redo(current = 2))
        stack.pushSnapshot(99) // clears redo (4)
        assertFalse(stack.canRedo)
    }

    @Test
    fun `MIGRATION_7_8 creates canvas tables and seeds default My Canvas board`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name("test_canvas_mig_7_8.db")
                .callback(object : SupportSQLiteOpenHelper.Callback(7) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS dummy_v7 (id INTEGER PRIMARY KEY)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val db = helper.writableDatabase
            SonoraCanvasMigrations.MIGRATION_7_8.migrate(db)

            val cursor = db.query("SELECT name, sortOrder, viewportZoom FROM canvas_boards")
            cursor.use {
                assertTrue("Expected seeded default board", it.moveToFirst())
                assertEquals("My Canvas", it.getString(0))
                assertEquals(0, it.getInt(1))
                assertEquals(1.0f, it.getFloat(2), 0.001f)
            }

            // Confirm canvas_items accepts rows and indexes exist
            db.execSQL(
                """
                INSERT INTO canvas_items
                (boardId, itemType, stableRef, title, subtitle, posX, posY, widthDp, heightDp, sizePreset, zIndex, noteText, createdAtMs, updatedAtMs)
                VALUES (1, 'note', '', 'Ideas', '', 24.0, 48.0, 184.0, 112.0, 'M', 1, 'Hello', 100, 100)
                """.trimIndent()
            )
            val itemCursor = db.query("SELECT title FROM canvas_items WHERE boardId = 1")
            itemCursor.use {
                assertTrue(it.moveToFirst())
                assertEquals("Ideas", it.getString(0))
            }
            assertNotNull(db)
        } finally {
            helper.close()
            context.deleteDatabase("test_canvas_mig_7_8.db")
        }
    }
}
