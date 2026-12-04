package com.folio.notes.canvas

import android.graphics.Canvas as AndroidCanvas
import android.graphics.DashPathEffect
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as ComposeStroke
import androidx.compose.ui.graphics.nativeCanvas
import com.folio.notes.model.DrawingTool
import com.folio.notes.model.LineStyle
import com.folio.notes.model.Stroke
import com.folio.notes.model.TextAnnotation

/**
 * Renders strokes (fountain pen, ballpoint, textured pencil, highlighter) with solid/dashed/dotted
 * line styles and text annotations onto both Compose DrawScope and Android Canvas.
 */
object StrokeRenderer {

    fun drawComposeStrokes(
        scope: DrawScope,
        strokes: List<Stroke>,
        selectedStrokeIds: Set<String> = emptySet(),
        selectionOffset: Offset = Offset.Zero
    ) {
        for (stroke in strokes) {
            if (stroke.tool == DrawingTool.HIGHLIGHTER) {
                val offset = if (stroke.id in selectedStrokeIds) selectionOffset else Offset.Zero
                drawSingleComposeStroke(scope, stroke, offset)
            }
        }
        for (stroke in strokes) {
            if (stroke.tool != DrawingTool.HIGHLIGHTER) {
                val offset = if (stroke.id in selectedStrokeIds) selectionOffset else Offset.Zero
                drawSingleComposeStroke(scope, stroke, offset)
            }
        }
    }

    fun drawSingleComposeStroke(
        scope: DrawScope,
        stroke: Stroke,
        translation: Offset = Offset.Zero
    ) {
        val pts = stroke.points
        if (pts.isEmpty()) return

        val baseColor = Color(stroke.colorArgb)
        val effectiveAlpha = if (stroke.tool == DrawingTool.PENCIL) {
            val avgPressure = pts.map { it.pressure }.average().toFloat().coerceIn(0.25f, 1f)
            (stroke.alpha * (0.48f + avgPressure * 0.4f)).coerceIn(0.35f, 0.88f)
        } else {
            stroke.alpha
        }
        val color = baseColor.copy(alpha = effectiveAlpha)
        val cap = if (stroke.tool == DrawingTool.HIGHLIGHTER) StrokeCap.Square else StrokeCap.Round
        val pathEffect = composePathEffect(stroke.lineStyle, stroke.baseWidth)

        if (pts.size == 1) {
            scope.drawCircle(
                color = color,
                radius = stroke.baseWidth * 0.5f,
                center = Offset(pts[0].x + translation.x, pts[0].y + translation.y)
            )
            return
        }

        if (stroke.tool == DrawingTool.FOUNTAIN_PEN && stroke.lineStyle == LineStyle.SOLID) {
            val segments = StrokeSmoother.buildSmoothedSegments(stroke)
            val segPath = Path()
            for (seg in segments) {
                segPath.reset()
                segPath.moveTo(seg.startX + translation.x, seg.startY + translation.y)
                segPath.quadraticTo(
                    seg.controlX + translation.x,
                    seg.controlY + translation.y,
                    seg.endX + translation.x,
                    seg.endY + translation.y
                )
                scope.drawPath(
                    path = segPath,
                    color = color,
                    style = ComposeStroke(
                        width = seg.width,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        } else {
            val path = buildSmoothedComposePath(pts, translation)
            scope.drawPath(
                path = path,
                color = color,
                style = ComposeStroke(
                    width = stroke.baseWidth,
                    cap = cap,
                    join = StrokeJoin.Round,
                    pathEffect = pathEffect
                )
            )
            // Subtle graphite grain pass for Pencil brush
            if (stroke.tool == DrawingTool.PENCIL) {
                val grainPath = buildSmoothedComposePath(pts, translation + Offset(0.95f, 0.85f))
                scope.drawPath(
                    path = grainPath,
                    color = baseColor.copy(alpha = effectiveAlpha * 0.34f),
                    style = ComposeStroke(
                        width = (stroke.baseWidth * 0.62f).coerceAtLeast(1f),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = pathEffect
                    )
                )
            }
        }
    }

    fun drawComposeTextAnnotations(
        scope: DrawScope,
        annotations: List<TextAnnotation>
    ) {
        if (annotations.isEmpty()) return
        val nativeCanvas = scope.drawContext.canvas.nativeCanvas
        drawAndroidTextAnnotations(nativeCanvas, annotations)
    }

    fun drawAndroidStrokes(
        canvas: AndroidCanvas,
        strokes: List<Stroke>
    ) {
        for (stroke in strokes) {
            if (stroke.tool == DrawingTool.HIGHLIGHTER) {
                drawSingleAndroidStroke(canvas, stroke)
            }
        }
        for (stroke in strokes) {
            if (stroke.tool != DrawingTool.HIGHLIGHTER) {
                drawSingleAndroidStroke(canvas, stroke)
            }
        }
    }

    private fun drawSingleAndroidStroke(canvas: AndroidCanvas, stroke: Stroke) {
        val pts = stroke.points
        if (pts.isEmpty()) return

        val effectiveAlpha = if (stroke.tool == DrawingTool.PENCIL) {
            val avgPressure = pts.map { it.pressure }.average().toFloat().coerceIn(0.25f, 1f)
            (stroke.alpha * (0.48f + avgPressure * 0.4f)).coerceIn(0.35f, 0.88f)
        } else {
            stroke.alpha
        }

        val alphaInt = (effectiveAlpha.coerceIn(0f, 1f) * 255f).toInt()
        val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = stroke.colorArgb.toInt()
            alpha = alphaInt
            style = AndroidPaint.Style.STROKE
            strokeJoin = AndroidPaint.Join.ROUND
            strokeCap = if (stroke.tool == DrawingTool.HIGHLIGHTER) {
                AndroidPaint.Cap.SQUARE
            } else {
                AndroidPaint.Cap.ROUND
            }
            strokeWidth = stroke.baseWidth
            pathEffect = androidPathEffect(stroke.lineStyle, stroke.baseWidth)
        }

        if (pts.size == 1) {
            paint.style = AndroidPaint.Style.FILL
            paint.pathEffect = null
            canvas.drawCircle(pts[0].x, pts[0].y, stroke.baseWidth * 0.5f, paint)
            return
        }

        if (stroke.tool == DrawingTool.FOUNTAIN_PEN && stroke.lineStyle == LineStyle.SOLID) {
            val segments = StrokeSmoother.buildSmoothedSegments(stroke)
            val segPath = AndroidPath()
            for (seg in segments) {
                segPath.reset()
                segPath.moveTo(seg.startX, seg.startY)
                segPath.quadTo(seg.controlX, seg.controlY, seg.endX, seg.endY)
                paint.strokeWidth = seg.width
                canvas.drawPath(segPath, paint)
            }
        } else {
            val path = buildSmoothedAndroidPath(pts, 0f, 0f)
            canvas.drawPath(path, paint)

            if (stroke.tool == DrawingTool.PENCIL) {
                paint.alpha = (alphaInt * 0.34f).toInt()
                paint.strokeWidth = (stroke.baseWidth * 0.62f).coerceAtLeast(1f)
                val grainPath = buildSmoothedAndroidPath(pts, 0.95f, 0.85f)
                canvas.drawPath(grainPath, paint)
            }
        }
    }

    fun drawAndroidTextAnnotations(
        canvas: AndroidCanvas,
        annotations: List<TextAnnotation>
    ) {
        val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        for (item in annotations) {
            paint.color = item.colorArgb.toInt()
            paint.textSize = item.fontSize
            val lines = item.text.split("\n")
            val lineHeight = item.fontSize * 1.35f
            lines.forEachIndexed { idx, line ->
                canvas.drawText(line, item.x, item.y + (idx * lineHeight), paint)
            }
        }
    }

    private fun buildSmoothedComposePath(
        pts: List<com.folio.notes.model.StrokePoint>,
        translation: Offset
    ): Path = Path().apply {
        moveTo(pts[0].x + translation.x, pts[0].y + translation.y)
        if (pts.size == 2) {
            lineTo(pts[1].x + translation.x, pts[1].y + translation.y)
        } else {
            for (i in 1 until pts.size - 1) {
                val curr = pts[i]
                val next = pts[i + 1]
                val midX = (curr.x + next.x) * 0.5f
                val midY = (curr.y + next.y) * 0.5f
                quadraticTo(
                    curr.x + translation.x,
                    curr.y + translation.y,
                    midX + translation.x,
                    midY + translation.y
                )
            }
            val last = pts.last()
            lineTo(last.x + translation.x, last.y + translation.y)
        }
    }

    private fun buildSmoothedAndroidPath(
        pts: List<com.folio.notes.model.StrokePoint>,
        dx: Float,
        dy: Float
    ): AndroidPath = AndroidPath().apply {
        moveTo(pts[0].x + dx, pts[0].y + dy)
        if (pts.size == 2) {
            lineTo(pts[1].x + dx, pts[1].y + dy)
        } else {
            for (i in 1 until pts.size - 1) {
                val curr = pts[i]
                val next = pts[i + 1]
                val midX = (curr.x + next.x) * 0.5f
                val midY = (curr.y + next.y) * 0.5f
                quadTo(curr.x + dx, curr.y + dy, midX + dx, midY + dy)
            }
            val last = pts.last()
            lineTo(last.x + dx, last.y + dy)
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
}
