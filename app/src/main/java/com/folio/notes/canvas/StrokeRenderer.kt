package com.folio.notes.canvas

import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as ComposeStroke
import androidx.compose.ui.graphics.nativeCanvas
import com.folio.notes.model.DrawingTool
import com.folio.notes.model.Stroke
import com.folio.notes.model.TextAnnotation

/**
 * Renders strokes (fountain pen, ballpoint, highlighter) and text annotations onto
 * both Compose DrawScope and Android Canvas (used for vector PDF export).
 */
object StrokeRenderer {

    fun drawComposeStrokes(
        scope: DrawScope,
        strokes: List<Stroke>,
        selectedStrokeIds: Set<String> = emptySet(),
        selectionOffset: Offset = Offset.Zero
    ) {
        // Draw highlighters first so ink always stays crisp above highlights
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

        val color = Color(stroke.colorArgb).copy(alpha = stroke.alpha)
        val cap = if (stroke.tool == DrawingTool.HIGHLIGHTER) StrokeCap.Square else StrokeCap.Round

        if (pts.size == 1) {
            scope.drawCircle(
                color = color,
                radius = stroke.baseWidth * 0.5f,
                center = Offset(pts[0].x + translation.x, pts[0].y + translation.y)
            )
            return
        }

        if (stroke.tool == DrawingTool.FOUNTAIN_PEN) {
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
            val path = Path().apply {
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
            scope.drawPath(
                path = path,
                color = color,
                style = ComposeStroke(
                    width = stroke.baseWidth,
                    cap = cap,
                    join = StrokeJoin.Round
                )
            )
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

        val alphaInt = (stroke.alpha.coerceIn(0f, 1f) * 255f).toInt()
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
        }

        if (pts.size == 1) {
            paint.style = AndroidPaint.Style.FILL
            canvas.drawCircle(pts[0].x, pts[0].y, stroke.baseWidth * 0.5f, paint)
            return
        }

        if (stroke.tool == DrawingTool.FOUNTAIN_PEN) {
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
            val path = AndroidPath().apply {
                moveTo(pts[0].x, pts[0].y)
                if (pts.size == 2) {
                    lineTo(pts[1].x, pts[1].y)
                } else {
                    for (i in 1 until pts.size - 1) {
                        val curr = pts[i]
                        val next = pts[i + 1]
                        val midX = (curr.x + next.x) * 0.5f
                        val midY = (curr.y + next.y) * 0.5f
                        quadTo(curr.x, curr.y, midX, midY)
                    }
                    val last = pts.last()
                    lineTo(last.x, last.y)
                }
            }
            canvas.drawPath(path, paint)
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
}
