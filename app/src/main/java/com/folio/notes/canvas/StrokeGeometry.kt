package com.folio.notes.canvas

import com.folio.notes.model.DrawingTool
import com.folio.notes.model.Stroke
import com.folio.notes.model.StrokePoint
import java.util.UUID
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

data class StrokeBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    fun expanded(padding: Float): StrokeBounds = StrokeBounds(
        left = left - padding,
        top = top - padding,
        right = right + padding,
        bottom = bottom + padding
    )

    fun contains(x: Float, y: Float): Boolean =
        x in left..right && y in top..bottom
}

data class RibbonSegment(
    val startX: Float,
    val startY: Float,
    val controlX: Float,
    val controlY: Float,
    val endX: Float,
    val endY: Float,
    val width: Float
)

object StrokeSmoother {

    /**
     * Computes dynamic fountain-pen width based on stylus pressure and stroke velocity.
     * Slower or firmer strokes produce richer ink weight; faster strokes taper gracefully.
     */
    fun computeSegmentWidth(
        tool: DrawingTool,
        baseWidth: Float,
        p0: StrokePoint,
        p1: StrokePoint
    ): Float {
        if (tool != DrawingTool.FOUNTAIN_PEN) {
            return baseWidth
        }

        val distance = hypot((p1.x - p0.x).toDouble(), (p1.y - p0.y).toDouble()).toFloat()
        val dt = max(1L, p1.timestamp - p0.timestamp).toFloat()
        val velocity = distance / dt // logical units per ms

        // Velocity factor: slow -> 1.18x, fast -> 0.65x
        val velocityFactor = (1.18f - (velocity * 0.28f)).coerceIn(0.62f, 1.2f)

        // Pressure factor: normalize typical stylus range 0.0..1.0 around 0.5
        val avgPressure = ((p0.pressure + p1.pressure) * 0.5f).coerceIn(0.1f, 1.0f)
        val pressureFactor = 0.55f + (avgPressure * 0.9f)

        val combined = (pressureFactor * 0.65f) + (velocityFactor * 0.35f)
        return (baseWidth * combined).coerceIn(baseWidth * 0.4f, baseWidth * 1.65f)
    }

    /**
     * Generates smooth quadratic Bézier segments connecting midpoints of stroke points,
     * with exponentially smoothed widths for calligraphy-like fountain strokes.
     */
    fun buildSmoothedSegments(stroke: Stroke): List<RibbonSegment> {
        val pts = stroke.points
        if (pts.size < 2) return emptyList()

        val result = ArrayList<RibbonSegment>(pts.size)
        var smoothedWidth = computeSegmentWidth(stroke.tool, stroke.baseWidth, pts[0], pts[1])

        if (pts.size == 2) {
            val midX = (pts[0].x + pts[1].x) * 0.5f
            val midY = (pts[0].y + pts[1].y) * 0.5f
            result.add(
                RibbonSegment(
                    startX = pts[0].x,
                    startY = pts[0].y,
                    controlX = midX,
                    controlY = midY,
                    endX = pts[1].x,
                    endY = pts[1].y,
                    width = smoothedWidth
                )
            )
            return result
        }

        var prevMidX = pts[0].x
        var prevMidY = pts[0].y

        for (i in 1 until pts.size - 1) {
            val curr = pts[i]
            val next = pts[i + 1]
            val midX = (curr.x + next.x) * 0.5f
            val midY = (curr.y + next.y) * 0.5f

            val targetWidth = computeSegmentWidth(stroke.tool, stroke.baseWidth, pts[i - 1], curr)
            smoothedWidth = smoothedWidth * 0.65f + targetWidth * 0.35f

            result.add(
                RibbonSegment(
                    startX = prevMidX,
                    startY = prevMidY,
                    controlX = curr.x,
                    controlY = curr.y,
                    endX = midX,
                    endY = midY,
                    width = smoothedWidth
                )
            )
            prevMidX = midX
            prevMidY = midY
        }

        val last = pts.last()
        val beforeLast = pts[pts.size - 2]
        val finalWidth = computeSegmentWidth(stroke.tool, stroke.baseWidth, beforeLast, last)
        smoothedWidth = smoothedWidth * 0.65f + finalWidth * 0.35f

        result.add(
            RibbonSegment(
                startX = prevMidX,
                startY = prevMidY,
                controlX = (prevMidX + last.x) * 0.5f,
                controlY = (prevMidY + last.y) * 0.5f,
                endX = last.x,
                endY = last.y,
                width = smoothedWidth
            )
        )

        return result
    }
}

object HitTester {

    fun boundsOf(stroke: Stroke): StrokeBounds? {
        if (stroke.points.isEmpty()) return null
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (p in stroke.points) {
            if (p.x < minX) minX = p.x
            if (p.y < minY) minY = p.y
            if (p.x > maxX) maxX = p.x
            if (p.y > maxY) maxY = p.y
        }
        val pad = stroke.baseWidth * 0.6f
        return StrokeBounds(minX - pad, minY - pad, maxX + pad, maxY + pad)
    }

    fun combinedBounds(strokes: Collection<Stroke>): StrokeBounds? {
        var left = Float.POSITIVE_INFINITY
        var top = Float.POSITIVE_INFINITY
        var right = Float.NEGATIVE_INFINITY
        var bottom = Float.NEGATIVE_INFINITY
        var found = false
        for (stroke in strokes) {
            val b = boundsOf(stroke) ?: continue
            found = true
            left = min(left, b.left)
            top = min(top, b.top)
            right = max(right, b.right)
            bottom = max(bottom, b.bottom)
        }
        return if (found) StrokeBounds(left, top, right, bottom) else null
    }

    fun pointToSegmentDistance(
        px: Float,
        py: Float,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float
    ): Float {
        val dx = x2 - x1
        val dy = y2 - y1
        val lenSq = dx * dx + dy * dy
        if (lenSq <= 1e-6f) {
            return hypot((px - x1).toDouble(), (py - y1).toDouble()).toFloat()
        }
        val t = (((px - x1) * dx + (py - y1) * dy) / lenSq).coerceIn(0f, 1f)
        val projX = x1 + t * dx
        val projY = y1 + t * dy
        return hypot((px - projX).toDouble(), (py - projY).toDouble()).toFloat()
    }

    fun hitTestStroke(stroke: Stroke, x: Float, y: Float, eraserRadius: Float): Boolean {
        val pts = stroke.points
        if (pts.isEmpty()) return false
        val threshold = eraserRadius + (stroke.baseWidth * 0.55f)
        val bounds = boundsOf(stroke) ?: return false
        if (!bounds.expanded(eraserRadius).contains(x, y)) return false

        if (pts.size == 1) {
            return hypot((x - pts[0].x).toDouble(), (y - pts[0].y).toDouble()) <= threshold
        }
        for (i in 0 until pts.size - 1) {
            val d = pointToSegmentDistance(x, y, pts[i].x, pts[i].y, pts[i + 1].x, pts[i + 1].y)
            if (d <= threshold) return true
        }
        return false
    }

    /**
     * Splits a stroke by removing points inside the eraser radius.
     * Returns either the untouched stroke (if no hit), an empty list (if fully erased),
     * or one or more sub-strokes representing the surviving fragments.
     */
    fun splitStrokeByEraser(
        stroke: Stroke,
        x: Float,
        y: Float,
        eraserRadius: Float
    ): List<Stroke> {
        if (!hitTestStroke(stroke, x, y, eraserRadius)) {
            return listOf(stroke)
        }

        val threshold = eraserRadius + (stroke.baseWidth * 0.35f)
        val fragments = mutableListOf<List<StrokePoint>>()
        var current = mutableListOf<StrokePoint>()

        for (pt in stroke.points) {
            val dist = hypot((pt.x - x).toDouble(), (pt.y - y).toDouble()).toFloat()
            if (dist > threshold) {
                current.add(pt)
            } else {
                if (current.size >= 2) {
                    fragments.add(current)
                }
                current = mutableListOf()
            }
        }
        if (current.size >= 2) {
            fragments.add(current)
        }

        return fragments.map { pts ->
            stroke.copy(
                id = UUID.randomUUID().toString(),
                points = pts
            )
        }
    }

    /**
     * Standard even-odd ray-casting test to check whether a point falls inside a closed lasso polygon.
     */
    fun isPointInPolygon(x: Float, y: Float, polygon: List<StrokePoint>): Boolean {
        if (polygon.size < 3) return false
        var inside = false
        var j = polygon.size - 1
        for (i in polygon.indices) {
            val xi = polygon[i].x
            val yi = polygon[i].y
            val xj = polygon[j].x
            val yj = polygon[j].y

            val intersects = ((yi > y) != (yj > y)) &&
                (x < (xj - xi) * (y - yi) / ((yj - yi).takeIf { it != 0f } ?: 1e-6f) + xi)
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }

    /**
     * Selects strokes where at least 35% of their sample points fall inside the lasso polygon.
     */
    fun selectStrokesInLasso(strokes: List<Stroke>, polygon: List<StrokePoint>): Set<String> {
        if (polygon.size < 3) return emptySet()
        val selected = mutableSetOf<String>()
        for (stroke in strokes) {
            if (stroke.points.isEmpty()) continue
            var insideCount = 0
            for (pt in stroke.points) {
                if (isPointInPolygon(pt.x, pt.y, polygon)) {
                    insideCount++
                }
            }
            val ratio = insideCount.toFloat() / stroke.points.size.toFloat()
            if (ratio >= 0.35f) {
                selected.add(stroke.id)
            }
        }
        return selected
    }

    fun translateStroke(stroke: Stroke, dx: Float, dy: Float): Stroke {
        return stroke.copy(
            points = stroke.points.map { it.copy(x = it.x + dx, y = it.y + dy) }
        )
    }
}
