package com.folio.notes.canvas

import com.folio.notes.model.LineStyle
import com.folio.notes.model.ShapeAnnotation
import com.folio.notes.model.ShapeType
import com.folio.notes.model.Stroke
import com.folio.notes.model.StrokePoint
import java.util.UUID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object StrokeStabilizer {

    /**
     * Applies exponential moving-average smoothing to raw stylus/touch coordinates
     * so jittery hand strokes stay calm and fluid without excessive lag.
     */
    fun stabilizePoint(
        previous: StrokePoint?,
        rawX: Float,
        rawY: Float,
        pressure: Float,
        timestamp: Long,
        stabilization: Float
    ): StrokePoint {
        if (previous == null || stabilization <= 0.01f) {
            return StrokePoint(x = rawX, y = rawY, pressure = pressure, timestamp = timestamp)
        }
        val alpha = (1f - (stabilization.coerceIn(0f, 1f) * 0.78f)).coerceIn(0.18f, 1f)
        val x = previous.x + (rawX - previous.x) * alpha
        val y = previous.y + (rawY - previous.y) * alpha
        val p = previous.pressure + (pressure - previous.pressure) * alpha
        return StrokePoint(x = x, y = y, pressure = p, timestamp = timestamp)
    }
}

object SmartInkEngine {

    /**
     * Detects an intentional back-and-forth scribble gesture to erase underlying strokes/shapes.
     * Guarded against false positives on normal cursive writing or single circles/lines.
     */
    fun detectScribbleGesture(points: List<StrokePoint>): Boolean {
        if (points.size < 12) return false

        var arcLength = 0f
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY

        for (i in points.indices) {
            val pt = points[i]
            if (pt.x < minX) minX = pt.x
            if (pt.y < minY) minY = pt.y
            if (pt.x > maxX) maxX = pt.x
            if (pt.y > maxY) maxY = pt.y
            if (i > 0) {
                val prev = points[i - 1]
                arcLength += hypot((pt.x - prev.x).toDouble(), (pt.y - prev.y).toDouble()).toFloat()
            }
        }

        if (arcLength < 160f) return false
        val bboxDiag = hypot((maxX - minX).toDouble(), (maxY - minY).toDouble()).toFloat()
        if (bboxDiag < 24f) return false
        if (arcLength / bboxDiag < 2.6f) return false

        // Downsample by minimum 10-unit spacing to suppress micro-jitter before counting reversals
        val sampled = ArrayList<StrokePoint>(points.size)
        sampled.add(points.first())
        for (i in 1 until points.size) {
            val last = sampled.last()
            val p = points[i]
            if (hypot((p.x - last.x).toDouble(), (p.y - last.y).toDouble()) >= 10.0) {
                sampled.add(p)
            }
        }
        if (sampled.size < 6) return false

        var reversals = 0
        var prevUx = 0f
        var prevUy = 0f
        var hasPrevDir = false

        for (i in 1 until sampled.size) {
            val dx = sampled[i].x - sampled[i - 1].x
            val dy = sampled[i].y - sampled[i - 1].y
            val len = hypot(dx.toDouble(), dy.toDouble()).toFloat()
            if (len < 1e-3f) continue
            val ux = dx / len
            val uy = dy / len
            if (hasPrevDir) {
                val dot = prevUx * ux + prevUy * uy
                if (dot < -0.25f) {
                    reversals++
                }
            }
            prevUx = ux
            prevUy = uy
            hasPrevDir = true
        }

        return reversals >= 4
    }

    /**
     * Recognizes geometric shapes, arrows, straight lines, and smooth curves when the user
     * draws a stroke and holds their stylus steady at the end.
     */
    fun recognizeHoldShape(
        points: List<StrokePoint>,
        colorArgb: Long,
        strokeWidth: Float,
        lineStyle: LineStyle
    ): ShapeAnnotation? {
        if (points.size < 5) return null

        var arcLength = 0f
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY

        for (i in points.indices) {
            val pt = points[i]
            if (pt.x < minX) minX = pt.x
            if (pt.y < minY) minY = pt.y
            if (pt.x > maxX) maxX = pt.x
            if (pt.y > maxY) maxY = pt.y
            if (i > 0) {
                val prev = points[i - 1]
                arcLength += hypot((pt.x - prev.x).toDouble(), (pt.y - prev.y).toDouble()).toFloat()
            }
        }

        if (arcLength < 40f) return null
        val w = maxX - minX
        val h = maxY - minY
        val diag = hypot(w.toDouble(), h.toDouble()).toFloat()
        if (diag < 28f) return null

        val first = points.first()
        val last = points.last()
        val startEndDist = hypot((last.x - first.x).toDouble(), (last.y - first.y).toDouble()).toFloat()

        // Closed contour recognition
        if (startEndDist <= max(45f, 0.25f * diag) && diag >= 36f) {
            val cx = (minX + maxX) * 0.5f
            val cy = (minY + maxY) * 0.5f
            val rx = (w * 0.5f).coerceAtLeast(1f)
            val ry = (h * 0.5f).coerceAtLeast(1f)

            // Normalized radial consistency test for ellipses / circles
            val radii = points.map { p ->
                val nx = (p.x - cx) / rx
                val ny = (p.y - cy) / ry
                hypot(nx.toDouble(), ny.toDouble()).toFloat()
            }
            val meanR = radii.average().toFloat()
            val variance = radii.sumOf { r ->
                val diff = (r - meanR).toDouble()
                diff * diff
            } / radii.size
            val stdDev = sqrt(variance).toFloat()

            if (stdDev < 0.145f) {
                val aspectDiff = abs(w - h) / max(w, h).coerceAtLeast(1f)
                val (sx, sy, ex, ey) = if (aspectDiff < 0.16f) {
                    val side = (w + h) * 0.5f
                    listOf(cx - side * 0.5f, cy - side * 0.5f, cx + side * 0.5f, cy + side * 0.5f)
                } else {
                    listOf(minX, minY, maxX, maxY)
                }
                return ShapeAnnotation(
                    id = UUID.randomUUID().toString(),
                    type = ShapeType.ELLIPSE,
                    startX = sx,
                    startY = sy,
                    endX = ex,
                    endY = ey,
                    strokeColorArgb = colorArgb,
                    strokeWidth = strokeWidth,
                    lineStyle = lineStyle
                )
            }

            // Simplify closed contour using Douglas-Peucker
            val contour = if (points.size > 4 && startEndDist < diag * 0.2f) {
                points.dropLast(1)
            } else {
                points
            }
            val simplified = simplifyClosedPolygon(contour, epsilon = 0.09f * diag)

            return when (simplified.size) {
                3 -> {
                    val topVertex = simplified.minByOrNull { it.y } ?: simplified.first()
                    val apexRatio = ((topVertex.x - minX) / w.coerceAtLeast(1f)).coerceIn(0.08f, 0.92f)
                    ShapeAnnotation(
                        id = UUID.randomUUID().toString(),
                        type = ShapeType.TRIANGLE,
                        startX = minX,
                        startY = minY,
                        endX = maxX,
                        endY = maxY,
                        controlParam = apexRatio,
                        strokeColorArgb = colorArgb,
                        strokeWidth = strokeWidth,
                        lineStyle = lineStyle
                    )
                }
                4 -> {
                    val polyArea = polygonArea(simplified)
                    val bboxArea = (w * h).coerceAtLeast(1f)
                    val shapeType = if (polyArea / bboxArea < 0.68f) {
                        ShapeType.DIAMOND
                    } else {
                        ShapeType.RECTANGLE
                    }
                    ShapeAnnotation(
                        id = UUID.randomUUID().toString(),
                        type = shapeType,
                        startX = minX,
                        startY = minY,
                        endX = maxX,
                        endY = maxY,
                        strokeColorArgb = colorArgb,
                        strokeWidth = strokeWidth,
                        lineStyle = lineStyle
                    )
                }
                5 -> ShapeAnnotation(
                    id = UUID.randomUUID().toString(),
                    type = ShapeType.PENTAGON,
                    startX = minX,
                    startY = minY,
                    endX = maxX,
                    endY = maxY,
                    strokeColorArgb = colorArgb,
                    strokeWidth = strokeWidth,
                    lineStyle = lineStyle
                )
                6 -> ShapeAnnotation(
                    id = UUID.randomUUID().toString(),
                    type = ShapeType.HEXAGON,
                    startX = minX,
                    startY = minY,
                    endX = maxX,
                    endY = maxY,
                    strokeColorArgb = colorArgb,
                    strokeWidth = strokeWidth,
                    lineStyle = lineStyle
                )
                else -> ShapeAnnotation(
                    id = UUID.randomUUID().toString(),
                    type = ShapeType.ELLIPSE,
                    startX = minX,
                    startY = minY,
                    endX = maxX,
                    endY = maxY,
                    strokeColorArgb = colorArgb,
                    strokeWidth = strokeWidth,
                    lineStyle = lineStyle
                )
            }
        }

        // Open contour: check Arrow -> Line -> Curved Line
        detectSingleStrokeArrow(points)?.let { (arrowStart, arrowTip) ->
            val (snappedStart, snappedEnd) = snapAxisEndpoints(arrowStart, arrowTip, toleranceDeg = 7.0)
            return ShapeAnnotation(
                id = UUID.randomUUID().toString(),
                type = ShapeType.ARROW,
                startX = snappedStart.x,
                startY = snappedStart.y,
                endX = snappedEnd.x,
                endY = snappedEnd.y,
                controlParam = 0.5f,
                strokeColorArgb = colorArgb,
                strokeWidth = strokeWidth,
                lineStyle = lineStyle
            )
        }

        val chordLen = startEndDist
        if (chordLen < 30f) return null

        val dx = last.x - first.x
        val dy = last.y - first.y
        val nx = -dy / chordLen
        val ny = dx / chordLen

        var maxAbsDev = 0f
        var signedMaxDev = 0f
        for (p in points) {
            val dev = (p.x - first.x) * nx + (p.y - first.y) * ny
            if (abs(dev) > maxAbsDev) {
                maxAbsDev = abs(dev)
                signedMaxDev = dev
            }
        }

        val devRatio = maxAbsDev / chordLen
        if (devRatio <= 0.14f) {
            val (snappedStart, snappedEnd) = snapAxisEndpoints(first, last, toleranceDeg = 7.0)
            return ShapeAnnotation(
                id = UUID.randomUUID().toString(),
                type = ShapeType.LINE,
                startX = snappedStart.x,
                startY = snappedStart.y,
                endX = snappedEnd.x,
                endY = snappedEnd.y,
                controlParam = 0.5f,
                strokeColorArgb = colorArgb,
                strokeWidth = strokeWidth,
                lineStyle = lineStyle
            )
        }

        if (devRatio <= 0.45f) {
            val ctrlParam = (0.5f + signedMaxDev / (chordLen * 0.8f)).coerceIn(0.05f, 0.95f)
            return ShapeAnnotation(
                id = UUID.randomUUID().toString(),
                type = ShapeType.LINE,
                startX = first.x,
                startY = first.y,
                endX = last.x,
                endY = last.y,
                controlParam = ctrlParam,
                strokeColorArgb = colorArgb,
                strokeWidth = strokeWidth,
                lineStyle = lineStyle
            )
        }

        return null
    }

    /**
     * Converts a highlighter stroke into a crisp 2-point straight highlight,
     * snapping nearly-horizontal or nearly-vertical highlights cleanly.
     */
    fun straightenHighlighterStroke(stroke: Stroke): Stroke {
        val pts = stroke.points
        if (pts.size < 2) return stroke
        val first = pts.first()
        val last = pts.last()
        val (snappedStart, snappedEnd) = snapAxisEndpoints(first, last, toleranceDeg = 8.0)
        return stroke.copy(points = listOf(snappedStart, snappedEnd))
    }

    private fun snapAxisEndpoints(
        start: StrokePoint,
        end: StrokePoint,
        toleranceDeg: Double
    ): Pair<StrokePoint, StrokePoint> {
        val dx = (end.x - start.x).toDouble()
        val dy = (end.y - start.y).toDouble()
        if (hypot(dx, dy) < 1e-3) return start to end
        val angleDeg = abs(atan2(dy, dx) * 180.0 / PI)
        return when {
            angleDeg <= toleranceDeg || abs(angleDeg - 180.0) <= toleranceDeg -> {
                start to end.copy(y = start.y)
            }
            abs(angleDeg - 90.0) <= toleranceDeg -> {
                start to end.copy(x = start.x)
            }
            else -> start to end
        }
    }

    private fun detectSingleStrokeArrow(points: List<StrokePoint>): Pair<StrokePoint, StrokePoint>? {
        if (points.size < 7) return null
        val first = points.first()
        val last = points.last()

        // Find the farthest point from `first` in the latter half (candidate arrow tip)
        var tipIndex = -1
        var maxDist = 0f
        val startSearch = points.size / 2
        for (i in startSearch until points.size - 1) {
            val d = hypot((points[i].x - first.x).toDouble(), (points[i].y - first.y).toDouble()).toFloat()
            if (d > maxDist) {
                maxDist = d
                tipIndex = i
            }
        }
        if (tipIndex <= 2 || maxDist < 45f) return null

        val tip = points[tipIndex]
        val tailLen = hypot((last.x - tip.x).toDouble(), (last.y - tip.y).toDouble()).toFloat()
        if (tailLen < 12f || tailLen > maxDist * 0.45f) return null

        val stemUx = (tip.x - first.x) / maxDist
        val stemUy = (tip.y - first.y) / maxDist
        val tailUx = (last.x - tip.x) / tailLen
        val tailUy = (last.y - tip.y) / tailLen

        // Barb must fold back toward the stem (dot < -0.15)
        val dot = stemUx * tailUx + stemUy * tailUy
        if (dot > -0.15f) return null

        // Verify the stem (first .. tip) is fairly straight
        var maxStemDev = 0f
        for (i in 0..tipIndex) {
            val d = HitTester.pointToSegmentDistance(
                points[i].x, points[i].y, first.x, first.y, tip.x, tip.y
            )
            if (d > maxStemDev) maxStemDev = d
        }
        if (maxStemDev / maxDist > 0.2f) return null

        return first to tip
    }

    private fun simplifyClosedPolygon(points: List<StrokePoint>, epsilon: Float): List<StrokePoint> {
        if (points.size <= 3) return points
        // Find point farthest from first to split into two open chains
        val first = points.first()
        var splitIdx = 1
        var maxDist = -1f
        for (i in 1 until points.size) {
            val d = hypot((points[i].x - first.x).toDouble(), (points[i].y - first.y).toDouble()).toFloat()
            if (d > maxDist) {
                maxDist = d
                splitIdx = i
            }
        }
        val chain1 = douglasPeucker(points.subList(0, splitIdx + 1), epsilon)
        val chain2 = douglasPeucker(points.subList(splitIdx, points.size) + first, epsilon)
        val combined = chain1.dropLast(1) + chain2.dropLast(1)

        // Merge first & last if very close
        return if (combined.size >= 4) {
            val f = combined.first()
            val l = combined.last()
            if (hypot((l.x - f.x).toDouble(), (l.y - f.y).toDouble()) < epsilon) {
                combined.dropLast(1)
            } else {
                combined
            }
        } else {
            combined
        }
    }

    private fun douglasPeucker(points: List<StrokePoint>, epsilon: Float): List<StrokePoint> {
        if (points.size <= 2) return points
        val start = points.first()
        val end = points.last()
        var maxDist = 0f
        var index = 0
        for (i in 1 until points.size - 1) {
            val d = HitTester.pointToSegmentDistance(
                points[i].x, points[i].y, start.x, start.y, end.x, end.y
            )
            if (d > maxDist) {
                maxDist = d
                index = i
            }
        }
        return if (maxDist > epsilon) {
            val left = douglasPeucker(points.subList(0, index + 1), epsilon)
            val right = douglasPeucker(points.subList(index, points.size), epsilon)
            left.dropLast(1) + right
        } else {
            listOf(start, end)
        }
    }

    private fun polygonArea(pts: List<StrokePoint>): Float {
        if (pts.size < 3) return 0f
        var sum = 0f
        for (i in pts.indices) {
            val a = pts[i]
            val b = pts[(i + 1) % pts.size]
            sum += (a.x * b.y) - (b.x * a.y)
        }
        return abs(sum) * 0.5f
    }
}
