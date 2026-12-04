package com.folio.notes.canvas

import android.graphics.Canvas as AndroidCanvas
import android.graphics.DashPathEffect
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as ComposeStroke
import com.folio.notes.model.LineStyle
import com.folio.notes.model.ShapeAnnotation
import com.folio.notes.model.ShapeType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

object ShapeRenderer {

    fun drawComposeShapes(
        scope: DrawScope,
        shapes: List<ShapeAnnotation>
    ) {
        for (shape in shapes) {
            drawComposeShape(scope, shape)
        }
    }

    fun drawComposeShape(scope: DrawScope, shape: ShapeAnnotation) {
        val strokeColor = Color(shape.strokeColorArgb)
        val fillColor = shape.fillColorArgb?.let { Color(it).copy(alpha = 0.16f) }
        val w = shape.strokeWidth
        val pathEffect = composePathEffect(shape.lineStyle, w)
        val strokeStyle = ComposeStroke(
            width = w,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
            pathEffect = pathEffect
        )
        val hiddenEdgeStyle = ComposeStroke(
            width = (w * 0.72f).coerceAtLeast(1.5f),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
        )

        val l = shape.left
        val t = shape.top
        val r = shape.right
        val b = shape.bottom
        val width = (r - l).coerceAtLeast(1f)
        val height = (b - t).coerceAtLeast(1f)

        when (shape.type) {
            ShapeType.LINE, ShapeType.ARROW, ShapeType.DOUBLE_ARROW -> {
                val sx = shape.startX
                val sy = shape.startY
                val ex = shape.endX
                val ey = shape.endY
                val isCurved = abs(shape.controlParam - 0.5f) > 0.02f
                val (cx, cy) = ShapeGeometry.linearCurveControlPoint(shape)

                val linePath = Path().apply {
                    moveTo(sx, sy)
                    if (isCurved) quadraticTo(cx, cy, ex, ey) else lineTo(ex, ey)
                }
                scope.drawPath(linePath, color = strokeColor, style = strokeStyle)

                val arrowSize = (w * 3.8f + 12f).coerceIn(14f, 36f)
                if (shape.type == ShapeType.ARROW || shape.type == ShapeType.DOUBLE_ARROW) {
                    val fromX = if (isCurved) cx else sx
                    val fromY = if (isCurved) cy else sy
                    drawComposeArrowHead(scope, fromX, fromY, ex, ey, arrowSize, strokeColor, w)
                }
                if (shape.type == ShapeType.DOUBLE_ARROW) {
                    val fromX = if (isCurved) cx else ex
                    val fromY = if (isCurved) cy else ey
                    drawComposeArrowHead(scope, fromX, fromY, sx, sy, arrowSize, strokeColor, w)
                }
            }

            ShapeType.RECTANGLE -> {
                if (fillColor != null) {
                    scope.drawRect(fillColor, topLeft = Offset(l, t), size = Size(width, height))
                }
                scope.drawRect(
                    color = strokeColor,
                    topLeft = Offset(l, t),
                    size = Size(width, height),
                    style = strokeStyle
                )
            }

            ShapeType.ROUNDED_RECT -> {
                val radius = min(width, height) * 0.45f * shape.controlParam
                val corner = CornerRadius(radius, radius)
                if (fillColor != null) {
                    scope.drawRoundRect(fillColor, topLeft = Offset(l, t), size = Size(width, height), cornerRadius = corner)
                }
                scope.drawRoundRect(
                    color = strokeColor,
                    topLeft = Offset(l, t),
                    size = Size(width, height),
                    cornerRadius = corner,
                    style = strokeStyle
                )
            }

            ShapeType.ELLIPSE -> {
                if (fillColor != null) {
                    scope.drawOval(fillColor, topLeft = Offset(l, t), size = Size(width, height))
                }
                scope.drawOval(
                    color = strokeColor,
                    topLeft = Offset(l, t),
                    size = Size(width, height),
                    style = strokeStyle
                )
            }

            ShapeType.TRIANGLE -> {
                val apexX = l + width * shape.controlParam
                val path = Path().apply {
                    moveTo(apexX, t)
                    lineTo(r, b)
                    lineTo(l, b)
                    close()
                }
                if (fillColor != null) scope.drawPath(path, fillColor)
                scope.drawPath(path, strokeColor, style = strokeStyle)
            }

            ShapeType.RIGHT_TRIANGLE -> {
                val path = Path().apply {
                    moveTo(l, t)
                    lineTo(r, b)
                    lineTo(l, b)
                    close()
                }
                if (fillColor != null) scope.drawPath(path, fillColor)
                scope.drawPath(path, strokeColor, style = strokeStyle)
                val sq = min(width, height).coerceAtLeast(18f) * 0.16f
                scope.drawLine(strokeColor, Offset(l, b - sq), Offset(l + sq, b - sq), strokeWidth = w * 0.7f)
                scope.drawLine(strokeColor, Offset(l + sq, b - sq), Offset(l + sq, b), strokeWidth = w * 0.7f)
            }

            ShapeType.DIAMOND -> {
                val path = Path().apply {
                    moveTo(l + width * 0.5f, t)
                    lineTo(r, t + height * 0.5f)
                    lineTo(l + width * 0.5f, b)
                    lineTo(l, t + height * 0.5f)
                    close()
                }
                if (fillColor != null) scope.drawPath(path, fillColor)
                scope.drawPath(path, strokeColor, style = strokeStyle)
            }

            ShapeType.PENTAGON -> drawComposeRegularPolygon(scope, l, t, width, height, 5, strokeColor, fillColor, strokeStyle)
            ShapeType.HEXAGON -> drawComposeRegularPolygon(scope, l, t, width, height, 6, strokeColor, fillColor, strokeStyle)
            ShapeType.STAR -> drawComposeStar(scope, l, t, width, height, strokeColor, fillColor, strokeStyle)

            ShapeType.CUBE -> {
                val depthRatio = 0.12f + 0.33f * shape.controlParam
                val dx = width * depthRatio
                val dy = height * depthRatio
                val fw = (width - dx).coerceAtLeast(8f)
                val fh = (height - dy).coerceAtLeast(8f)

                if (fillColor != null) {
                    val hull = Path().apply {
                        moveTo(l, t + dy)
                        lineTo(l + dx, t)
                        lineTo(r, t)
                        lineTo(r, t + fh)
                        lineTo(l + fw, b)
                        lineTo(l, b)
                        close()
                    }
                    scope.drawPath(hull, fillColor)
                }

                // Back hidden edges (dashed)
                scope.drawLine(strokeColor.copy(alpha = 0.55f), Offset(l + dx, t), Offset(l + dx, t + fh), strokeWidth = w * 0.7f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f)))
                scope.drawLine(strokeColor.copy(alpha = 0.55f), Offset(l + dx, t + fh), Offset(r, t + fh), strokeWidth = w * 0.7f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f)))
                scope.drawLine(strokeColor.copy(alpha = 0.55f), Offset(l, b), Offset(l + dx, t + fh), strokeWidth = w * 0.7f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f)))

                // Front face + visible edges
                val visible = Path().apply {
                    moveTo(l, t + dy)
                    lineTo(l + fw, t + dy)
                    lineTo(l + fw, b)
                    lineTo(l, b)
                    close()
                    moveTo(l, t + dy)
                    lineTo(l + dx, t)
                    lineTo(r, t)
                    lineTo(r, t + fh)
                    lineTo(l + fw, b)
                    moveTo(l + fw, t + dy)
                    lineTo(r, t)
                }
                scope.drawPath(visible, strokeColor, style = strokeStyle)
            }

            ShapeType.CYLINDER -> {
                val rx = width * 0.5f
                val ry = (height * (0.09f + 0.16f * shape.controlParam)).coerceAtMost(height * 0.28f)
                if (fillColor != null) {
                    val body = Path().apply {
                        moveTo(l, t + ry)
                        lineTo(l, b - ry)
                        arcTo(Rect(l, b - 2 * ry, r, b), 180f, -180f, false)
                        lineTo(r, t + ry)
                        arcTo(Rect(l, t, r, t + 2 * ry), 0f, -180f, false)
                        close()
                    }
                    scope.drawPath(body, fillColor)
                }
                // Top ellipse
                scope.drawOval(strokeColor, Offset(l, t), Size(width, 2 * ry), style = strokeStyle)
                // Side walls
                scope.drawLine(strokeColor, Offset(l, t + ry), Offset(l, b - ry), strokeWidth = w, cap = StrokeCap.Round, pathEffect = pathEffect)
                scope.drawLine(strokeColor, Offset(r, t + ry), Offset(r, b - ry), strokeWidth = w, cap = StrokeCap.Round, pathEffect = pathEffect)
                // Bottom front arc (solid) & back arc (dashed)
                val frontArc = Path().apply {
                    arcTo(Rect(l, b - 2 * ry, r, b), 0f, 180f, true)
                }
                scope.drawPath(frontArc, strokeColor, style = strokeStyle)
                val backArc = Path().apply {
                    arcTo(Rect(l, b - 2 * ry, r, b), 180f, 180f, true)
                }
                scope.drawPath(backArc, strokeColor.copy(alpha = 0.55f), style = hiddenEdgeStyle)
                // Optional radius mark on top ellipse
                scope.drawCircle(strokeColor, radius = w * 0.7f, center = Offset(l + rx, t + ry))
            }

            ShapeType.CONE -> {
                val ry = (height * 0.14f).coerceAtMost(height * 0.26f)
                val apexX = l + width * 0.5f
                if (fillColor != null) {
                    val fillPath = Path().apply {
                        moveTo(apexX, t)
                        lineTo(r, b - ry)
                        arcTo(Rect(l, b - 2 * ry, r, b), 0f, 180f, false)
                        close()
                    }
                    scope.drawPath(fillPath, fillColor)
                }
                scope.drawLine(strokeColor, Offset(apexX, t), Offset(l, b - ry), strokeWidth = w, cap = StrokeCap.Round, pathEffect = pathEffect)
                scope.drawLine(strokeColor, Offset(apexX, t), Offset(r, b - ry), strokeWidth = w, cap = StrokeCap.Round, pathEffect = pathEffect)
                val frontArc = Path().apply { arcTo(Rect(l, b - 2 * ry, r, b), 0f, 180f, true) }
                scope.drawPath(frontArc, strokeColor, style = strokeStyle)
                val backArc = Path().apply { arcTo(Rect(l, b - 2 * ry, r, b), 180f, 180f, true) }
                scope.drawPath(backArc, strokeColor.copy(alpha = 0.55f), style = hiddenEdgeStyle)
            }

            ShapeType.SPHERE -> {
                if (fillColor != null) {
                    scope.drawOval(fillColor, Offset(l, t), Size(width, height))
                }
                scope.drawOval(strokeColor, Offset(l, t), Size(width, height), style = strokeStyle)
                val eqHeight = height * 0.34f
                val eqTop = t + (height - eqHeight) * 0.5f
                val frontEq = Path().apply { arcTo(Rect(l, eqTop, r, eqTop + eqHeight), 0f, 180f, true) }
                scope.drawPath(frontEq, strokeColor.copy(alpha = 0.8f), style = strokeStyle)
                val backEq = Path().apply { arcTo(Rect(l, eqTop, r, eqTop + eqHeight), 180f, 180f, true) }
                scope.drawPath(backEq, strokeColor.copy(alpha = 0.5f), style = hiddenEdgeStyle)
            }

            ShapeType.PYRAMID -> {
                val depthRatio = 0.14f + 0.28f * shape.controlParam
                val dx = width * depthRatio
                val dy = height * depthRatio
                val apexX = l + width * 0.5f
                val baseLeft = l
                val baseRight = r - dx
                val backLeft = l + dx
                val backRight = r
                val frontY = b
                val backY = b - dy

                if (fillColor != null) {
                    val hull = Path().apply {
                        moveTo(apexX, t)
                        lineTo(backRight, backY)
                        lineTo(baseRight, frontY)
                        lineTo(baseLeft, frontY)
                        close()
                    }
                    scope.drawPath(hull, fillColor)
                }

                // Back hidden edges
                scope.drawLine(strokeColor.copy(alpha = 0.55f), Offset(baseLeft, frontY), Offset(backLeft, backY), strokeWidth = w * 0.7f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f)))
                scope.drawLine(strokeColor.copy(alpha = 0.55f), Offset(backLeft, backY), Offset(backRight, backY), strokeWidth = w * 0.7f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f)))
                scope.drawLine(strokeColor.copy(alpha = 0.55f), Offset(apexX, t), Offset(backLeft, backY), strokeWidth = w * 0.7f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f)))

                // Visible front/side edges
                val visible = Path().apply {
                    moveTo(apexX, t)
                    lineTo(baseLeft, frontY)
                    lineTo(baseRight, frontY)
                    lineTo(backRight, backY)
                    close()
                    moveTo(apexX, t)
                    lineTo(baseRight, frontY)
                }
                scope.drawPath(visible, strokeColor, style = strokeStyle)
            }

            ShapeType.AXES_2D -> {
                val cx = l + width * 0.5f
                val cy = t + height * 0.5f
                val arrowSize = (w * 3.2f + 10f).coerceIn(12f, 26f)
                scope.drawLine(strokeColor, Offset(l, cy), Offset(r, cy), strokeWidth = w, cap = StrokeCap.Round, pathEffect = pathEffect)
                scope.drawLine(strokeColor, Offset(cx, b), Offset(cx, t), strokeWidth = w, cap = StrokeCap.Round, pathEffect = pathEffect)
                drawComposeArrowHead(scope, l, cy, r, cy, arrowSize, strokeColor, w)
                drawComposeArrowHead(scope, cx, b, cx, t, arrowSize, strokeColor, w)

                val tickLen = min(width, height) * 0.032f + 4f
                for (i in -3..3) {
                    if (i == 0) continue
                    val tx = cx + (width * 0.11f) * i
                    val ty = cy + (height * 0.11f) * i
                    scope.drawLine(strokeColor, Offset(tx, cy - tickLen), Offset(tx, cy + tickLen), strokeWidth = w * 0.6f)
                    scope.drawLine(strokeColor, Offset(cx - tickLen, ty), Offset(cx + tickLen, ty), strokeWidth = w * 0.6f)
                }
            }

            ShapeType.AXES_3D -> {
                val ox = l + width * 0.44f
                val oy = t + height * 0.54f
                val arrowSize = (w * 3.0f + 9f).coerceIn(12f, 24f)
                val yTop = Offset(ox, t)
                val xRight = Offset(r, oy)
                val zFront = Offset(l + width * 0.12f, b - height * 0.06f)

                // Negative dashed extensions
                scope.drawLine(strokeColor.copy(alpha = 0.45f), Offset(ox, oy), Offset(ox, b), strokeWidth = w * 0.65f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)))
                scope.drawLine(strokeColor.copy(alpha = 0.45f), Offset(ox, oy), Offset(l, oy), strokeWidth = w * 0.65f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)))

                // Positive axes
                scope.drawLine(strokeColor, Offset(ox, oy), yTop, strokeWidth = w, cap = StrokeCap.Round)
                scope.drawLine(strokeColor, Offset(ox, oy), xRight, strokeWidth = w, cap = StrokeCap.Round)
                scope.drawLine(strokeColor, Offset(ox, oy), zFront, strokeWidth = w, cap = StrokeCap.Round)
                drawComposeArrowHead(scope, ox, oy, yTop.x, yTop.y, arrowSize, strokeColor, w)
                drawComposeArrowHead(scope, ox, oy, xRight.x, xRight.y, arrowSize, strokeColor, w)
                drawComposeArrowHead(scope, ox, oy, zFront.x, zFront.y, arrowSize, strokeColor, w)
            }

            ShapeType.NUMBER_LINE -> {
                val cy = t + height * 0.5f
                val arrowSize = (w * 3.2f + 10f).coerceIn(12f, 26f)
                scope.drawLine(strokeColor, Offset(l, cy), Offset(r, cy), strokeWidth = w, cap = StrokeCap.Round, pathEffect = pathEffect)
                drawComposeArrowHead(scope, r, cy, l, cy, arrowSize, strokeColor, w)
                drawComposeArrowHead(scope, l, cy, r, cy, arrowSize, strokeColor, w)
                val span = width * 0.78f
                val startTick = l + width * 0.11f
                for (i in 0..8) {
                    val tx = startTick + span * (i / 8f)
                    val tickHalf = if (i == 4) (height * 0.24f).coerceIn(10f, 24f) else (height * 0.14f).coerceIn(6f, 14f)
                    scope.drawLine(strokeColor, Offset(tx, cy - tickHalf), Offset(tx, cy + tickHalf), strokeWidth = if (i == 4) w * 0.9f else w * 0.65f)
                }
            }

            ShapeType.PARABOLA -> {
                val midX = l + width * 0.5f
                val vertexY = t + height * shape.controlParam
                val edgeY = if (shape.controlParam >= 0.45f) t + height * 0.08f else b - height * 0.08f

                // Subtle reference axes
                val axisColor = strokeColor.copy(alpha = 0.3f)
                scope.drawLine(axisColor, Offset(l, vertexY), Offset(r, vertexY), strokeWidth = w * 0.6f)
                scope.drawLine(axisColor, Offset(midX, t), Offset(midX, b), strokeWidth = w * 0.6f)

                val steps = 40
                val halfW = width * 0.44f
                val path = Path()
                for (i in 0..steps) {
                    val u = -1f + 2f * (i / steps.toFloat())
                    val px = midX + u * halfW
                    val py = vertexY + (edgeY - vertexY) * (u * u)
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                scope.drawPath(path, strokeColor, style = strokeStyle)
            }

            ShapeType.SINE_WAVE -> {
                val midY = t + height * 0.5f
                val amp = height * 0.42f
                val cycles = 1f + shape.controlParam * 3f
                scope.drawLine(strokeColor.copy(alpha = 0.3f), Offset(l, midY), Offset(r, midY), strokeWidth = w * 0.6f)
                scope.drawLine(strokeColor.copy(alpha = 0.3f), Offset(l, t), Offset(l, b), strokeWidth = w * 0.6f)

                val steps = 80
                val path = Path()
                for (i in 0..steps) {
                    val frac = i / steps.toFloat()
                    val px = l + width * frac
                    val py = midY - (sin(frac * cycles * 2.0 * PI) * amp).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                scope.drawPath(path, strokeColor, style = strokeStyle)
            }

            ShapeType.ANGLE_ARC -> {
                val vx = l + width * 0.12f
                val vy = b - height * 0.14f
                val rayLen = min(width * 0.78f, height * 0.76f)
                val angleDeg = 18f + shape.controlParam * 144f
                val angleRad = angleDeg * PI / 180.0
                val tipX = vx + (rayLen * cos(angleRad)).toFloat()
                val tipY = vy - (rayLen * sin(angleRad)).toFloat()

                scope.drawLine(strokeColor, Offset(vx, vy), Offset(vx + rayLen, vy), strokeWidth = w, cap = StrokeCap.Round, pathEffect = pathEffect)
                scope.drawLine(strokeColor, Offset(vx, vy), Offset(tipX, tipY), strokeWidth = w, cap = StrokeCap.Round, pathEffect = pathEffect)

                if (angleDeg in 86f..94f) {
                    val sq = rayLen * 0.22f
                    val box = Path().apply {
                        moveTo(vx + sq, vy)
                        lineTo(vx + sq, vy - sq)
                        lineTo(vx, vy - sq)
                    }
                    scope.drawPath(box, strokeColor, style = ComposeStroke(width = w * 0.75f))
                } else {
                    val arcR = rayLen * 0.32f
                    val arcPath = Path().apply {
                        arcTo(
                            rect = Rect(vx - arcR, vy - arcR, vx + arcR, vy + arcR),
                            startAngleDegrees = 0f,
                            sweepAngleDegrees = -angleDeg,
                            forceMoveTo = true
                        )
                    }
                    scope.drawPath(arcPath, strokeColor, style = ComposeStroke(width = w * 0.8f, cap = StrokeCap.Round))
                }
            }

            ShapeType.VENN_DIAGRAM -> {
                val radius = min(width * 0.34f, height * 0.48f)
                val cy = t + height * 0.5f
                val c1x = l + width * 0.36f
                val c2x = l + width * 0.64f
                if (fillColor != null) {
                    scope.drawCircle(fillColor, radius = radius, center = Offset(c1x, cy))
                    scope.drawCircle(fillColor, radius = radius, center = Offset(c2x, cy))
                }
                scope.drawCircle(strokeColor, radius = radius, center = Offset(c1x, cy), style = strokeStyle)
                scope.drawCircle(strokeColor, radius = radius, center = Offset(c2x, cy), style = strokeStyle)
            }
        }
    }

    fun drawComposeSelectionHandles(
        scope: DrawScope,
        shape: ShapeAnnotation,
        invScale: Float
    ) {
        val bounds = ShapeGeometry.boundsOf(shape)
        val accent = Color(0xFFB5623E)
        val controlOrange = Color(0xFFE67E22)

        scope.drawRoundRect(
            color = accent.copy(alpha = 0.06f),
            topLeft = Offset(bounds.left, bounds.top),
            size = Size(bounds.width, bounds.height),
            cornerRadius = CornerRadius(8f, 8f)
        )
        scope.drawRoundRect(
            color = accent,
            topLeft = Offset(bounds.left, bounds.top),
            size = Size(bounds.width, bounds.height),
            cornerRadius = CornerRadius(8f, 8f),
            style = ComposeStroke(
                width = 2.0f * invScale,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f * invScale, 6f * invScale))
            )
        )

        val handleRadius = 8.5f * invScale
        for (h in ShapeGeometry.handlesFor(shape)) {
            val fill = if (h.isControlHandle) controlOrange else Color.White
            val border = if (h.isControlHandle) Color.White else accent
            scope.drawCircle(color = fill, radius = handleRadius, center = Offset(h.x, h.y))
            scope.drawCircle(
                color = border,
                radius = handleRadius,
                center = Offset(h.x, h.y),
                style = ComposeStroke(width = 2.4f * invScale)
            )
        }
    }

    fun drawAndroidShapes(canvas: AndroidCanvas, shapes: List<ShapeAnnotation>) {
        for (shape in shapes) {
            drawAndroidShape(canvas, shape)
        }
    }

    private fun drawAndroidShape(canvas: AndroidCanvas, shape: ShapeAnnotation) {
        val w = shape.strokeWidth
        val strokePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = shape.strokeColorArgb.toInt()
            style = AndroidPaint.Style.STROKE
            strokeWidth = w
            strokeCap = AndroidPaint.Cap.ROUND
            strokeJoin = AndroidPaint.Join.ROUND
            pathEffect = androidPathEffect(shape.lineStyle, w)
        }
        val hiddenPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = shape.strokeColorArgb.toInt()
            alpha = 140
            style = AndroidPaint.Style.STROKE
            strokeWidth = (w * 0.72f).coerceAtLeast(1.5f)
            strokeCap = AndroidPaint.Cap.ROUND
            pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
        }
        val fillPaint = shape.fillColorArgb?.let { fillArgb ->
            AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                color = fillArgb.toInt()
                alpha = 42
                style = AndroidPaint.Style.FILL
            }
        }

        val l = shape.left
        val t = shape.top
        val r = shape.right
        val b = shape.bottom
        val width = (r - l).coerceAtLeast(1f)
        val height = (b - t).coerceAtLeast(1f)

        when (shape.type) {
            ShapeType.LINE, ShapeType.ARROW, ShapeType.DOUBLE_ARROW -> {
                val sx = shape.startX
                val sy = shape.startY
                val ex = shape.endX
                val ey = shape.endY
                val isCurved = abs(shape.controlParam - 0.5f) > 0.02f
                val (cx, cy) = ShapeGeometry.linearCurveControlPoint(shape)

                val path = AndroidPath().apply {
                    moveTo(sx, sy)
                    if (isCurved) quadTo(cx, cy, ex, ey) else lineTo(ex, ey)
                }
                canvas.drawPath(path, strokePaint)

                val arrowSize = (w * 3.8f + 12f).coerceIn(14f, 36f)
                if (shape.type == ShapeType.ARROW || shape.type == ShapeType.DOUBLE_ARROW) {
                    val fx = if (isCurved) cx else sx
                    val fy = if (isCurved) cy else sy
                    drawAndroidArrowHead(canvas, fx, fy, ex, ey, arrowSize, strokePaint)
                }
                if (shape.type == ShapeType.DOUBLE_ARROW) {
                    val fx = if (isCurved) cx else ex
                    val fy = if (isCurved) cy else ey
                    drawAndroidArrowHead(canvas, fx, fy, sx, sy, arrowSize, strokePaint)
                }
            }

            ShapeType.RECTANGLE -> {
                if (fillPaint != null) canvas.drawRect(l, t, r, b, fillPaint)
                canvas.drawRect(l, t, r, b, strokePaint)
            }

            ShapeType.ROUNDED_RECT -> {
                val radius = min(width, height) * 0.45f * shape.controlParam
                val rect = RectF(l, t, r, b)
                if (fillPaint != null) canvas.drawRoundRect(rect, radius, radius, fillPaint)
                canvas.drawRoundRect(rect, radius, radius, strokePaint)
            }

            ShapeType.ELLIPSE -> {
                val rect = RectF(l, t, r, b)
                if (fillPaint != null) canvas.drawOval(rect, fillPaint)
                canvas.drawOval(rect, strokePaint)
            }

            ShapeType.TRIANGLE -> {
                val apexX = l + width * shape.controlParam
                val path = AndroidPath().apply {
                    moveTo(apexX, t); lineTo(r, b); lineTo(l, b); close()
                }
                if (fillPaint != null) canvas.drawPath(path, fillPaint)
                canvas.drawPath(path, strokePaint)
            }

            ShapeType.RIGHT_TRIANGLE -> {
                val path = AndroidPath().apply {
                    moveTo(l, t); lineTo(r, b); lineTo(l, b); close()
                }
                if (fillPaint != null) canvas.drawPath(path, fillPaint)
                canvas.drawPath(path, strokePaint)
            }

            ShapeType.DIAMOND -> {
                val path = AndroidPath().apply {
                    moveTo(l + width * 0.5f, t); lineTo(r, t + height * 0.5f)
                    lineTo(l + width * 0.5f, b); lineTo(l, t + height * 0.5f); close()
                }
                if (fillPaint != null) canvas.drawPath(path, fillPaint)
                canvas.drawPath(path, strokePaint)
            }

            ShapeType.PENTAGON -> drawAndroidRegularPolygon(canvas, l, t, width, height, 5, strokePaint, fillPaint)
            ShapeType.HEXAGON -> drawAndroidRegularPolygon(canvas, l, t, width, height, 6, strokePaint, fillPaint)
            ShapeType.STAR -> drawAndroidStar(canvas, l, t, width, height, strokePaint, fillPaint)

            ShapeType.CUBE -> {
                val depthRatio = 0.12f + 0.33f * shape.controlParam
                val dx = width * depthRatio
                val dy = height * depthRatio
                val fw = (width - dx).coerceAtLeast(8f)
                val fh = (height - dy).coerceAtLeast(8f)

                if (fillPaint != null) {
                    val hull = AndroidPath().apply {
                        moveTo(l, t + dy); lineTo(l + dx, t); lineTo(r, t)
                        lineTo(r, t + fh); lineTo(l + fw, b); lineTo(l, b); close()
                    }
                    canvas.drawPath(hull, fillPaint)
                }
                canvas.drawLine(l + dx, t, l + dx, t + fh, hiddenPaint)
                canvas.drawLine(l + dx, t + fh, r, t + fh, hiddenPaint)
                canvas.drawLine(l, b, l + dx, t + fh, hiddenPaint)

                val visible = AndroidPath().apply {
                    moveTo(l, t + dy); lineTo(l + fw, t + dy); lineTo(l + fw, b); lineTo(l, b); close()
                    moveTo(l, t + dy); lineTo(l + dx, t); lineTo(r, t); lineTo(r, t + fh); lineTo(l + fw, b)
                    moveTo(l + fw, t + dy); lineTo(r, t)
                }
                canvas.drawPath(visible, strokePaint)
            }

            ShapeType.CYLINDER -> {
                val ry = (height * (0.09f + 0.16f * shape.controlParam)).coerceAtMost(height * 0.28f)
                canvas.drawOval(RectF(l, t, r, t + 2 * ry), strokePaint)
                canvas.drawLine(l, t + ry, l, b - ry, strokePaint)
                canvas.drawLine(r, t + ry, r, b - ry, strokePaint)
                val frontArc = AndroidPath().apply { addArc(RectF(l, b - 2 * ry, r, b), 0f, 180f) }
                canvas.drawPath(frontArc, strokePaint)
                val backArc = AndroidPath().apply { addArc(RectF(l, b - 2 * ry, r, b), 180f, 180f) }
                canvas.drawPath(backArc, hiddenPaint)
            }

            ShapeType.CONE -> {
                val ry = (height * 0.14f).coerceAtMost(height * 0.26f)
                val apexX = l + width * 0.5f
                canvas.drawLine(apexX, t, l, b - ry, strokePaint)
                canvas.drawLine(apexX, t, r, b - ry, strokePaint)
                val frontArc = AndroidPath().apply { addArc(RectF(l, b - 2 * ry, r, b), 0f, 180f) }
                canvas.drawPath(frontArc, strokePaint)
                val backArc = AndroidPath().apply { addArc(RectF(l, b - 2 * ry, r, b), 180f, 180f) }
                canvas.drawPath(backArc, hiddenPaint)
            }

            ShapeType.SPHERE -> {
                val rect = RectF(l, t, r, b)
                if (fillPaint != null) canvas.drawOval(rect, fillPaint)
                canvas.drawOval(rect, strokePaint)
                val eqH = height * 0.34f
                val eqTop = t + (height - eqH) * 0.5f
                val frontEq = AndroidPath().apply { addArc(RectF(l, eqTop, r, eqTop + eqH), 0f, 180f) }
                canvas.drawPath(frontEq, strokePaint)
                val backEq = AndroidPath().apply { addArc(RectF(l, eqTop, r, eqTop + eqH), 180f, 180f) }
                canvas.drawPath(backEq, hiddenPaint)
            }

            ShapeType.PYRAMID -> {
                val depthRatio = 0.14f + 0.28f * shape.controlParam
                val dx = width * depthRatio
                val dy = height * depthRatio
                val apexX = l + width * 0.5f
                val baseRight = r - dx
                val backLeft = l + dx
                val backY = b - dy

                canvas.drawLine(l, b, backLeft, backY, hiddenPaint)
                canvas.drawLine(backLeft, backY, r, backY, hiddenPaint)
                canvas.drawLine(apexX, t, backLeft, backY, hiddenPaint)

                val visible = AndroidPath().apply {
                    moveTo(apexX, t); lineTo(l, b); lineTo(baseRight, b); lineTo(r, backY); close()
                    moveTo(apexX, t); lineTo(baseRight, b)
                }
                canvas.drawPath(visible, strokePaint)
            }

            ShapeType.AXES_2D -> {
                val cx = l + width * 0.5f
                val cy = t + height * 0.5f
                val arrowSize = (w * 3.2f + 10f).coerceIn(12f, 26f)
                canvas.drawLine(l, cy, r, cy, strokePaint)
                canvas.drawLine(cx, b, cx, t, strokePaint)
                drawAndroidArrowHead(canvas, l, cy, r, cy, arrowSize, strokePaint)
                drawAndroidArrowHead(canvas, cx, b, cx, t, arrowSize, strokePaint)
                val tickLen = min(width, height) * 0.032f + 4f
                for (i in -3..3) {
                    if (i == 0) continue
                    val tx = cx + (width * 0.11f) * i
                    val ty = cy + (height * 0.11f) * i
                    canvas.drawLine(tx, cy - tickLen, tx, cy + tickLen, strokePaint)
                    canvas.drawLine(cx - tickLen, ty, cx + tickLen, ty, strokePaint)
                }
            }

            ShapeType.AXES_3D -> {
                val ox = l + width * 0.44f
                val oy = t + height * 0.54f
                val arrowSize = (w * 3.0f + 9f).coerceIn(12f, 24f)
                val zX = l + width * 0.12f
                val zY = b - height * 0.06f
                canvas.drawLine(ox, oy, ox, b, hiddenPaint)
                canvas.drawLine(ox, oy, l, oy, hiddenPaint)
                canvas.drawLine(ox, oy, ox, t, strokePaint)
                canvas.drawLine(ox, oy, r, oy, strokePaint)
                canvas.drawLine(ox, oy, zX, zY, strokePaint)
                drawAndroidArrowHead(canvas, ox, oy, ox, t, arrowSize, strokePaint)
                drawAndroidArrowHead(canvas, ox, oy, r, oy, arrowSize, strokePaint)
                drawAndroidArrowHead(canvas, ox, oy, zX, zY, arrowSize, strokePaint)
            }

            ShapeType.NUMBER_LINE -> {
                val cy = t + height * 0.5f
                val arrowSize = (w * 3.2f + 10f).coerceIn(12f, 26f)
                canvas.drawLine(l, cy, r, cy, strokePaint)
                drawAndroidArrowHead(canvas, r, cy, l, cy, arrowSize, strokePaint)
                drawAndroidArrowHead(canvas, l, cy, r, cy, arrowSize, strokePaint)
                val span = width * 0.78f
                val startTick = l + width * 0.11f
                for (i in 0..8) {
                    val tx = startTick + span * (i / 8f)
                    val tickHalf = if (i == 4) (height * 0.24f).coerceIn(10f, 24f) else (height * 0.14f).coerceIn(6f, 14f)
                    canvas.drawLine(tx, cy - tickHalf, tx, cy + tickHalf, strokePaint)
                }
            }

            ShapeType.PARABOLA -> {
                val midX = l + width * 0.5f
                val vertexY = t + height * shape.controlParam
                val edgeY = if (shape.controlParam >= 0.45f) t + height * 0.08f else b - height * 0.08f
                val steps = 40
                val halfW = width * 0.44f
                val path = AndroidPath()
                for (i in 0..steps) {
                    val u = -1f + 2f * (i / steps.toFloat())
                    val px = midX + u * halfW
                    val py = vertexY + (edgeY - vertexY) * (u * u)
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                canvas.drawPath(path, strokePaint)
            }

            ShapeType.SINE_WAVE -> {
                val midY = t + height * 0.5f
                val amp = height * 0.42f
                val cycles = 1f + shape.controlParam * 3f
                val steps = 80
                val path = AndroidPath()
                for (i in 0..steps) {
                    val frac = i / steps.toFloat()
                    val px = l + width * frac
                    val py = midY - (sin(frac * cycles * 2.0 * PI) * amp).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                canvas.drawPath(path, strokePaint)
            }

            ShapeType.ANGLE_ARC -> {
                val vx = l + width * 0.12f
                val vy = b - height * 0.14f
                val rayLen = min(width * 0.78f, height * 0.76f)
                val angleDeg = 18f + shape.controlParam * 144f
                val angleRad = angleDeg * PI / 180.0
                val tipX = vx + (rayLen * cos(angleRad)).toFloat()
                val tipY = vy - (rayLen * sin(angleRad)).toFloat()
                canvas.drawLine(vx, vy, vx + rayLen, vy, strokePaint)
                canvas.drawLine(vx, vy, tipX, tipY, strokePaint)
                val arcR = rayLen * 0.32f
                val arc = AndroidPath().apply {
                    addArc(RectF(vx - arcR, vy - arcR, vx + arcR, vy + arcR), 0f, -angleDeg)
                }
                canvas.drawPath(arc, strokePaint)
            }

            ShapeType.VENN_DIAGRAM -> {
                val radius = min(width * 0.34f, height * 0.48f)
                val cy = t + height * 0.5f
                val c1x = l + width * 0.36f
                val c2x = l + width * 0.64f
                if (fillPaint != null) {
                    canvas.drawCircle(c1x, cy, radius, fillPaint)
                    canvas.drawCircle(c2x, cy, radius, fillPaint)
                }
                canvas.drawCircle(c1x, cy, radius, strokePaint)
                canvas.drawCircle(c2x, cy, radius, strokePaint)
            }
        }
    }

    private fun composePathEffect(lineStyle: LineStyle, strokeWidth: Float): PathEffect? =
        when (lineStyle) {
            LineStyle.SOLID -> null
            LineStyle.DASHED -> PathEffect.dashPathEffect(floatArrayOf(strokeWidth * 3.4f + 8f, strokeWidth * 2.1f + 6f))
            LineStyle.DOTTED -> PathEffect.dashPathEffect(floatArrayOf(1.5f, strokeWidth * 2.1f + 5f))
        }

    private fun androidPathEffect(lineStyle: LineStyle, strokeWidth: Float): DashPathEffect? =
        when (lineStyle) {
            LineStyle.SOLID -> null
            LineStyle.DASHED -> DashPathEffect(floatArrayOf(strokeWidth * 3.4f + 8f, strokeWidth * 2.1f + 6f), 0f)
            LineStyle.DOTTED -> DashPathEffect(floatArrayOf(1.5f, strokeWidth * 2.1f + 5f), 0f)
        }

    private fun drawComposeArrowHead(
        scope: DrawScope,
        fromX: Float,
        fromY: Float,
        tipX: Float,
        tipY: Float,
        size: Float,
        color: Color,
        strokeWidth: Float
    ) {
        val angle = atan2((tipY - fromY).toDouble(), (tipX - fromX).toDouble())
        val spread = 0.45
        val x1 = tipX - (size * cos(angle - spread)).toFloat()
        val y1 = tipY - (size * sin(angle - spread)).toFloat()
        val x2 = tipX - (size * cos(angle + spread)).toFloat()
        val y2 = tipY - (size * sin(angle + spread)).toFloat()

        val headPath = Path().apply {
            moveTo(x1, y1)
            lineTo(tipX, tipY)
            lineTo(x2, y2)
        }
        scope.drawPath(
            path = headPath,
            color = color,
            style = ComposeStroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    private fun drawAndroidArrowHead(
        canvas: AndroidCanvas,
        fromX: Float,
        fromY: Float,
        tipX: Float,
        tipY: Float,
        size: Float,
        paint: AndroidPaint
    ) {
        val angle = atan2((tipY - fromY).toDouble(), (tipX - fromX).toDouble())
        val spread = 0.45
        val x1 = tipX - (size * cos(angle - spread)).toFloat()
        val y1 = tipY - (size * sin(angle - spread)).toFloat()
        val x2 = tipX - (size * cos(angle + spread)).toFloat()
        val y2 = tipY - (size * sin(angle + spread)).toFloat()

        val headPath = AndroidPath().apply {
            moveTo(x1, y1)
            lineTo(tipX, tipY)
            lineTo(x2, y2)
        }
        val origEffect = paint.pathEffect
        paint.pathEffect = null
        canvas.drawPath(headPath, paint)
        paint.pathEffect = origEffect
    }

    private fun drawComposeRegularPolygon(
        scope: DrawScope,
        l: Float,
        t: Float,
        w: Float,
        h: Float,
        sides: Int,
        strokeColor: Color,
        fillColor: Color?,
        strokeStyle: ComposeStroke
    ) {
        val cx = l + w * 0.5f
        val cy = t + h * 0.5f
        val rx = w * 0.5f
        val ry = h * 0.5f
        val path = Path()
        for (i in 0 until sides) {
            val angle = -PI / 2.0 + (2.0 * PI * i / sides)
            val px = cx + (rx * cos(angle)).toFloat()
            val py = cy + (ry * sin(angle)).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        if (fillColor != null) scope.drawPath(path, fillColor)
        scope.drawPath(path, strokeColor, style = strokeStyle)
    }

    private fun drawAndroidRegularPolygon(
        canvas: AndroidCanvas,
        l: Float,
        t: Float,
        w: Float,
        h: Float,
        sides: Int,
        strokePaint: AndroidPaint,
        fillPaint: AndroidPaint?
    ) {
        val cx = l + w * 0.5f
        val cy = t + h * 0.5f
        val rx = w * 0.5f
        val ry = h * 0.5f
        val path = AndroidPath()
        for (i in 0 until sides) {
            val angle = -PI / 2.0 + (2.0 * PI * i / sides)
            val px = cx + (rx * cos(angle)).toFloat()
            val py = cy + (ry * sin(angle)).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        if (fillPaint != null) canvas.drawPath(path, fillPaint)
        canvas.drawPath(path, strokePaint)
    }

    private fun drawComposeStar(
        scope: DrawScope,
        l: Float,
        t: Float,
        w: Float,
        h: Float,
        strokeColor: Color,
        fillColor: Color?,
        strokeStyle: ComposeStroke
    ) {
        val cx = l + w * 0.5f
        val cy = t + h * 0.5f
        val rx = w * 0.5f
        val ry = h * 0.5f
        val path = Path()
        for (i in 0 until 10) {
            val angle = -PI / 2.0 + (PI * i / 5.0)
            val scale = if (i % 2 == 0) 1.0 else 0.42
            val px = cx + (rx * scale * cos(angle)).toFloat()
            val py = cy + (ry * scale * sin(angle)).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        if (fillColor != null) scope.drawPath(path, fillColor)
        scope.drawPath(path, strokeColor, style = strokeStyle)
    }

    private fun drawAndroidStar(
        canvas: AndroidCanvas,
        l: Float,
        t: Float,
        w: Float,
        h: Float,
        strokePaint: AndroidPaint,
        fillPaint: AndroidPaint?
    ) {
        val cx = l + w * 0.5f
        val cy = t + h * 0.5f
        val rx = w * 0.5f
        val ry = h * 0.5f
        val path = AndroidPath()
        for (i in 0 until 10) {
            val angle = -PI / 2.0 + (PI * i / 5.0)
            val scale = if (i % 2 == 0) 1.0 else 0.42
            val px = cx + (rx * scale * cos(angle)).toFloat()
            val py = cy + (ry * scale * sin(angle)).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        if (fillPaint != null) canvas.drawPath(path, fillPaint)
        canvas.drawPath(path, strokePaint)
    }
}
