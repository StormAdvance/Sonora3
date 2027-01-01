package com.example.feature.canvas

import com.example.core.library.data.db.CanvasItemEntity
import com.example.core.library.data.db.CanvasItemType
import kotlin.math.abs
import kotlin.math.roundToInt

data class AlignmentGuide(
    val isVertical: Boolean,
    val position: Float
)

data class FitViewportResult(
    val viewportX: Float,
    val viewportY: Float,
    val zoom: Float
)

object CanvasGeometry {
    const val GRID_STEP_DP = 24f
    const val MIN_ZOOM = 0.35f
    const val MAX_ZOOM = 2.60f
    const val ALIGN_THRESHOLD_DP = 8f

    fun snapToGrid(value: Float, enabled: Boolean, gridStep: Float = GRID_STEP_DP): Float {
        if (!enabled) return value
        return (value / gridStep).roundToInt() * gridStep
    }

    /**
     * Returns true if [item] intersects the visible world rectangle (expanded by [marginDp])
     * so large boards (300+ items) only compose visible cards.
     */
    fun isVisibleInViewport(
        item: CanvasItemEntity,
        viewportX: Float,
        viewportY: Float,
        zoom: Float,
        screenWidthDp: Float,
        screenHeightDp: Float,
        marginDp: Float = 96f
    ): Boolean {
        val safeZoom = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val worldLeft = -viewportX / safeZoom - marginDp
        val worldTop = -viewportY / safeZoom - marginDp
        val worldRight = worldLeft + screenWidthDp / safeZoom + marginDp * 2f
        val worldBottom = worldTop + screenHeightDp / safeZoom + marginDp * 2f

        val itemRight = item.posX + item.widthDp
        val itemBottom = item.posY + item.heightDp
        return item.posX <= worldRight &&
            itemRight >= worldLeft &&
            item.posY <= worldBottom &&
            itemBottom >= worldTop
    }

    /**
     * Computes horizontal/vertical alignment guides when a dragged item aligns
     * with edges or centers of nearby stationary items.
     */
    fun findAlignmentGuides(
        dragged: CanvasItemEntity,
        others: List<CanvasItemEntity>,
        thresholdDp: Float = ALIGN_THRESHOLD_DP
    ): List<AlignmentGuide> {
        val guides = ArrayList<AlignmentGuide>(2)
        val dLeft = dragged.posX
        val dCenterX = dragged.posX + dragged.widthDp * 0.5f
        val dRight = dragged.posX + dragged.widthDp
        val dTop = dragged.posY
        val dCenterY = dragged.posY + dragged.heightDp * 0.5f
        val dBottom = dragged.posY + dragged.heightDp

        var bestV: Float? = null
        var bestVDist = thresholdDp
        var bestH: Float? = null
        var bestHDist = thresholdDp

        for (other in others) {
            if (other.id == dragged.id) continue
            val oXs = floatArrayOf(other.posX, other.posX + other.widthDp * 0.5f, other.posX + other.widthDp)
            val dXs = floatArrayOf(dLeft, dCenterX, dRight)
            for (ox in oXs) {
                for (dx in dXs) {
                    val dist = abs(ox - dx)
                    if (dist < bestVDist) {
                        bestVDist = dist
                        bestV = ox
                    }
                }
            }
            val oYs = floatArrayOf(other.posY, other.posY + other.heightDp * 0.5f, other.posY + other.heightDp)
            val dYs = floatArrayOf(dTop, dCenterY, dBottom)
            for (oy in oYs) {
                for (dy in dYs) {
                    val dist = abs(oy - dy)
                    if (dist < bestHDist) {
                        bestHDist = dist
                        bestH = oy
                    }
                }
            }
        }
        bestV?.let { guides += AlignmentGuide(isVertical = true, position = it) }
        bestH?.let { guides += AlignmentGuide(isVertical = false, position = it) }
        return guides
    }

    /**
     * Finds a clean non-overlapping slot near the current viewport center for newly added items.
     */
    fun findFreeSlotNearCenter(
        existing: List<CanvasItemEntity>,
        viewportX: Float,
        viewportY: Float,
        zoom: Float,
        screenWidthDp: Float = 380f,
        screenHeightDp: Float = 620f,
        cardWidthDp: Float = 184f,
        cardHeightDp: Float = 112f,
        indexOffset: Int = 0
    ): Pair<Float, Float> {
        val safeZoom = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val centerX = (-viewportX + screenWidthDp * 0.5f) / safeZoom - cardWidthDp * 0.5f
        val centerY = (-viewportY + screenHeightDp * 0.5f) / safeZoom - cardHeightDp * 0.5f
        val stepX = cardWidthDp + 20f
        val stepY = cardHeightDp + 20f

        for (ring in 0..16) {
            val idx = ring + indexOffset
            val col = (idx % 3) - 1
            val row = idx / 3
            val candidateX = snapToGrid(centerX + col * stepX * 0.65f, true)
            val candidateY = snapToGrid(centerY + (row - 1) * stepY * 0.72f, true)
            val overlaps = existing.any { item ->
                item.itemType != CanvasItemType.GROUP.id &&
                    abs(item.posX - candidateX) < cardWidthDp * 0.75f &&
                    abs(item.posY - candidateY) < cardHeightDp * 0.75f
            }
            if (!overlaps) return candidateX to candidateY
        }
        return snapToGrid(centerX + indexOffset * 24f, true) to snapToGrid(centerY + indexOffset * 24f, true)
    }

    fun fitAllBounds(
        items: List<CanvasItemEntity>,
        screenWidthDp: Float,
        screenHeightDp: Float,
        paddingDp: Float = 36f
    ): FitViewportResult {
        if (items.isEmpty()) return FitViewportResult(0f, 0f, 1f)
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (item in items) {
            if (item.posX < minX) minX = item.posX
            if (item.posY < minY) minY = item.posY
            if (item.posX + item.widthDp > maxX) maxX = item.posX + item.widthDp
            if (item.posY + item.heightDp > maxY) maxY = item.posY + item.heightDp
        }
        val contentW = (maxX - minX).coerceAtLeast(120f)
        val contentH = (maxY - minY).coerceAtLeast(120f)
        val availW = (screenWidthDp - paddingDp * 2f).coerceAtLeast(160f)
        val availH = (screenHeightDp - paddingDp * 2f).coerceAtLeast(160f)
        val zoom = minOf(availW / contentW, availH / contentH).coerceIn(MIN_ZOOM, 1.35f)
        val centerX = (minX + maxX) * 0.5f
        val centerY = (minY + maxY) * 0.5f
        val vx = screenWidthDp * 0.5f - centerX * zoom
        val vy = screenHeightDp * 0.5f - centerY * zoom
        return FitViewportResult(vx, vy, zoom)
    }
}

/**
 * Compact bounded undo/redo stack holding full item snapshots for a board.
 */
class CanvasUndoStack<T>(private val maxDepth: Int = 30) {
    private val undoList = ArrayDeque<T>()
    private val redoList = ArrayDeque<T>()

    val canUndo: Boolean get() = undoList.isNotEmpty()
    val canRedo: Boolean get() = redoList.isNotEmpty()

    fun pushSnapshot(snapshot: T) {
        undoList.addLast(snapshot)
        while (undoList.size > maxDepth) undoList.removeFirst()
        redoList.clear()
    }

    fun undo(current: T): T? {
        if (undoList.isEmpty()) return null
        val prev = undoList.removeLast()
        redoList.addLast(current)
        return prev
    }

    fun redo(current: T): T? {
        if (redoList.isEmpty()) return null
        val next = redoList.removeLast()
        undoList.addLast(current)
        return next
    }

    fun clear() {
        undoList.clear()
        redoList.clear()
    }
}
