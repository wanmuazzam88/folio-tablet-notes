package com.folio.notes.canvas

import com.folio.notes.model.ShapeAnnotation
import com.folio.notes.model.ShapeType
import com.folio.notes.model.StrokePoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class ShapeHandleKind {
    START,
    END,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    CONTROL
}

data class ShapeHandle(
    val kind: ShapeHandleKind,
    val x: Float,
    val y: Float,
    val isControlHandle: Boolean = false
)

object ShapeGeometry {

    private const val MIN_BOX_SIZE = 24f

    fun linearCurveControlPoint(shape: ShapeAnnotation): Pair<Float, Float> {
        val sx = shape.startX
        val sy = shape.startY
        val ex = shape.endX
        val ey = shape.endY
        val dx = ex - sx
        val dy = ey - sy
        val chordLen = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
        val nx = -dy / chordLen
        val ny = dx / chordLen
        val midX = (sx + ex) * 0.5f
        val midY = (sy + ey) * 0.5f
        // Handle sits at (controlParam - 0.5) * chordLen * 0.8; quadratic Bézier control point is 2x that offset
        val bezierOffset = (shape.controlParam - 0.5f) * chordLen * 1.6f
        return (midX + nx * bezierOffset) to (midY + ny * bezierOffset)
    }

    fun handlesFor(shape: ShapeAnnotation): List<ShapeHandle> {
        if (shape.isLinear) {
            val sx = shape.startX
            val sy = shape.startY
            val ex = shape.endX
            val ey = shape.endY
            val dx = ex - sx
            val dy = ey - sy
            val chordLen = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
            val nx = -dy / chordLen
            val ny = dx / chordLen
            val midX = (sx + ex) * 0.5f
            val midY = (sy + ey) * 0.5f
            val handleOffset = (shape.controlParam - 0.5f) * chordLen * 0.8f

            return listOf(
                ShapeHandle(ShapeHandleKind.START, sx, sy),
                ShapeHandle(ShapeHandleKind.END, ex, ey),
                ShapeHandle(
                    kind = ShapeHandleKind.CONTROL,
                    x = midX + nx * handleOffset,
                    y = midY + ny * handleOffset,
                    isControlHandle = true
                )
            )
        }

        val l = shape.left
        val t = shape.top
        val r = shape.right
        val b = shape.bottom
        val w = (r - l).coerceAtLeast(1f)
        val h = (b - t).coerceAtLeast(1f)

        val handles = mutableListOf(
            ShapeHandle(ShapeHandleKind.TOP_LEFT, l, t),
            ShapeHandle(ShapeHandleKind.TOP_RIGHT, r, t),
            ShapeHandle(ShapeHandleKind.BOTTOM_LEFT, l, b),
            ShapeHandle(ShapeHandleKind.BOTTOM_RIGHT, r, b)
        )

        if (shape.type.supportsControlPoint) {
            val controlHandle = when (shape.type) {
                ShapeType.TRIANGLE -> ShapeHandle(
                    ShapeHandleKind.CONTROL,
                    l + w * shape.controlParam,
                    t,
                    isControlHandle = true
                )
                ShapeType.ROUNDED_RECT -> ShapeHandle(
                    ShapeHandleKind.CONTROL,
                    l + min(w, h) * 0.45f * shape.controlParam,
                    t,
                    isControlHandle = true
                )
                ShapeType.PARABOLA -> ShapeHandle(
                    ShapeHandleKind.CONTROL,
                    l + w * 0.5f,
                    t + h * shape.controlParam,
                    isControlHandle = true
                )
                ShapeType.SINE_WAVE -> ShapeHandle(
                    ShapeHandleKind.CONTROL,
                    l + w * shape.controlParam,
                    t + h * 0.5f,
                    isControlHandle = true
                )
                ShapeType.CUBE, ShapeType.CYLINDER, ShapeType.PYRAMID -> ShapeHandle(
                    ShapeHandleKind.CONTROL,
                    l + w * (0.12f + 0.33f * shape.controlParam),
                    t + h * (0.12f + 0.33f * shape.controlParam),
                    isControlHandle = true
                )
                ShapeType.ANGLE_ARC -> {
                    val vx = l + w * 0.12f
                    val vy = b - h * 0.14f
                    val radius = min(w * 0.78f, h * 0.76f)
                    val angleRad = (18f + shape.controlParam * 144f) * PI / 180.0
                    ShapeHandle(
                        ShapeHandleKind.CONTROL,
                        vx + (radius * cos(angleRad)).toFloat(),
                        vy - (radius * sin(angleRad)).toFloat(),
                        isControlHandle = true
                    )
                }
                else -> null
            }
            if (controlHandle != null) handles.add(controlHandle)
        }

        return handles
    }

    fun hitTestHandle(
        shape: ShapeAnnotation,
        x: Float,
        y: Float,
        hitRadius: Float
    ): ShapeHandle? {
        // Test orange control handle first so it wins when near corners/midpoints
        val ordered = handlesFor(shape).sortedByDescending { it.isControlHandle }
        return ordered.firstOrNull { handle ->
            hypot((x - handle.x).toDouble(), (y - handle.y).toDouble()) <= hitRadius
        }
    }

    fun applyHandleDrag(
        shape: ShapeAnnotation,
        handle: ShapeHandleKind,
        x: Float,
        y: Float
    ): ShapeAnnotation {
        if (shape.isLinear) {
            return when (handle) {
                ShapeHandleKind.START -> shape.copy(startX = x, startY = y)
                ShapeHandleKind.END -> shape.copy(endX = x, endY = y)
                ShapeHandleKind.CONTROL -> {
                    val dx = shape.endX - shape.startX
                    val dy = shape.endY - shape.startY
                    val chordLen = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
                    val nx = -dy / chordLen
                    val ny = dx / chordLen
                    val midX = (shape.startX + shape.endX) * 0.5f
                    val midY = (shape.startY + shape.endY) * 0.5f
                    val proj = (x - midX) * nx + (y - midY) * ny
                    val nextParam = (0.5f + proj / (chordLen * 0.8f)).coerceIn(0.05f, 0.95f)
                    shape.copy(controlParam = nextParam)
                }
                else -> shape
            }
        }

        var l = shape.left
        var t = shape.top
        var r = shape.right
        var b = shape.bottom

        when (handle) {
            ShapeHandleKind.TOP_LEFT -> {
                l = min(x, r - MIN_BOX_SIZE)
                t = min(y, b - MIN_BOX_SIZE)
                return shape.copy(startX = l, startY = t, endX = r, endY = b)
            }
            ShapeHandleKind.TOP_RIGHT -> {
                r = max(x, l + MIN_BOX_SIZE)
                t = min(y, b - MIN_BOX_SIZE)
                return shape.copy(startX = l, startY = t, endX = r, endY = b)
            }
            ShapeHandleKind.BOTTOM_LEFT -> {
                l = min(x, r - MIN_BOX_SIZE)
                b = max(y, t + MIN_BOX_SIZE)
                return shape.copy(startX = l, startY = t, endX = r, endY = b)
            }
            ShapeHandleKind.BOTTOM_RIGHT -> {
                r = max(x, l + MIN_BOX_SIZE)
                b = max(y, t + MIN_BOX_SIZE)
                return shape.copy(startX = l, startY = t, endX = r, endY = b)
            }
            ShapeHandleKind.CONTROL -> {
                val w = (r - l).coerceAtLeast(1f)
                val h = (b - t).coerceAtLeast(1f)
                val nextParam = when (shape.type) {
                    ShapeType.TRIANGLE -> ((x - l) / w).coerceIn(0.05f, 0.95f)
                    ShapeType.ROUNDED_RECT -> {
                        val maxCorner = (min(w, h) * 0.45f).coerceAtLeast(1f)
                        ((x - l) / maxCorner).coerceIn(0.05f, 0.95f)
                    }
                    ShapeType.PARABOLA -> ((y - t) / h).coerceIn(0.05f, 0.95f)
                    ShapeType.SINE_WAVE -> ((x - l) / w).coerceIn(0.05f, 0.95f)
                    ShapeType.CUBE, ShapeType.CYLINDER, ShapeType.PYRAMID -> {
                        val rx = ((x - l) / w - 0.12f) / 0.33f
                        val ry = ((y - t) / h - 0.12f) / 0.33f
                        ((rx + ry) * 0.5f).coerceIn(0.05f, 0.95f)
                    }
                    ShapeType.ANGLE_ARC -> {
                        val vx = l + w * 0.12f
                        val vy = b - h * 0.14f
                        val deg = (atan2((vy - y).toDouble(), (x - vx).toDouble()) * 180.0 / PI)
                            .toFloat()
                            .coerceIn(18f, 162f)
                        ((deg - 18f) / 144f).coerceIn(0.05f, 0.95f)
                    }
                    else -> shape.controlParam
                }
                return shape.copy(controlParam = nextParam)
            }
            else -> return shape
        }
    }

    fun translateShape(shape: ShapeAnnotation, dx: Float, dy: Float): ShapeAnnotation =
        shape.copy(
            startX = shape.startX + dx,
            startY = shape.startY + dy,
            endX = shape.endX + dx,
            endY = shape.endY + dy
        )

    fun boundsOf(shape: ShapeAnnotation): StrokeBounds {
        val pad = shape.strokeWidth * 0.6f + 6f
        if (shape.isLinear && abs(shape.controlParam - 0.5f) > 0.02f) {
            val (cx, cy) = linearCurveControlPoint(shape)
            val minX = minOf(shape.startX, shape.endX, cx)
            val minY = minOf(shape.startY, shape.endY, cy)
            val maxX = maxOf(shape.startX, shape.endX, cx)
            val maxY = maxOf(shape.startY, shape.endY, cy)
            return StrokeBounds(minX - pad, minY - pad, maxX + pad, maxY + pad)
        }
        return StrokeBounds(
            left = shape.left - pad,
            top = shape.top - pad,
            right = shape.right + pad,
            bottom = shape.bottom + pad
        )
    }

    fun hitTestShape(shape: ShapeAnnotation, x: Float, y: Float, tolerance: Float): Boolean {
        val b = boundsOf(shape).expanded(tolerance)
        if (!b.contains(x, y)) return false

        if (shape.isLinear) {
            val thresh = tolerance + shape.strokeWidth * 0.5f + 8f
            return if (abs(shape.controlParam - 0.5f) <= 0.02f) {
                HitTester.pointToSegmentDistance(
                    x, y, shape.startX, shape.startY, shape.endX, shape.endY
                ) <= thresh
            } else {
                val (cx, cy) = linearCurveControlPoint(shape)
                var prevX = shape.startX
                var prevY = shape.startY
                for (step in 1..16) {
                    val t = step / 16f
                    val u = 1f - t
                    val px = u * u * shape.startX + 2f * u * t * cx + t * t * shape.endX
                    val py = u * u * shape.startY + 2f * u * t * cy + t * t * shape.endY
                    if (HitTester.pointToSegmentDistance(x, y, prevX, prevY, px, py) <= thresh) {
                        return true
                    }
                    prevX = px
                    prevY = py
                }
                false
            }
        }

        // For boxed shapes: hit if inside bounds (or near border for empty shapes)
        return true
    }

    fun hitTestShapeByStroke(shape: ShapeAnnotation, points: List<StrokePoint>): Boolean {
        if (points.isEmpty()) return false
        val bounds = boundsOf(shape).expanded(10f)
        for (p in points) {
            if (bounds.contains(p.x, p.y) && hitTestShape(shape, p.x, p.y, tolerance = 12f)) {
                return true
            }
        }
        return false
    }
}
