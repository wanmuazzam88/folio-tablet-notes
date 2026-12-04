package com.folio.notes.canvas

import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.folio.notes.model.PaperTemplate
import com.folio.notes.model.PaperTone

/**
 * Renders paper backgrounds and ruling templates consistently on both Compose DrawScope
 * (interactive canvas & thumbnails) and Android Canvas (vector PDF export).
 */
object PaperTemplateRenderer {

    fun drawComposeTemplate(
        scope: DrawScope,
        pageWidth: Float,
        pageHeight: Float,
        template: PaperTemplate,
        paperTone: PaperTone
    ) {
        val bgColor = Color(paperTone.backgroundArgb)
        val lineColor = Color(paperTone.lineArgb)
        val marginColor = Color(paperTone.marginArgb)

        scope.drawRect(
            color = bgColor,
            topLeft = Offset.Zero,
            size = Size(pageWidth, pageHeight)
        )

        when (template) {
            PaperTemplate.BLANK -> Unit

            PaperTemplate.RULED -> {
                val topMargin = 118f
                val spacing = 42f
                val sidePadding = 56f
                var y = topMargin
                while (y < pageHeight - 56f) {
                    scope.drawLine(
                        color = lineColor,
                        start = Offset(sidePadding, y),
                        end = Offset(pageWidth - sidePadding, y),
                        strokeWidth = 1.4f
                    )
                    y += spacing
                }
            }

            PaperTemplate.COLLEGE_RULED -> {
                val topMargin = 112f
                val spacing = 32f
                val marginX = 128f
                var y = topMargin
                while (y < pageHeight - 48f) {
                    scope.drawLine(
                        color = lineColor,
                        start = Offset(0f, y),
                        end = Offset(pageWidth, y),
                        strokeWidth = 1.2f
                    )
                    y += spacing
                }
                scope.drawLine(
                    color = marginColor,
                    start = Offset(marginX, 0f),
                    end = Offset(marginX, pageHeight),
                    strokeWidth = 1.8f
                )
            }

            PaperTemplate.DOTTED -> {
                val spacing = 34f
                val startX = 48f
                val startY = 48f
                var y = startY
                while (y <= pageHeight - 44f) {
                    var x = startX
                    while (x <= pageWidth - 44f) {
                        scope.drawCircle(
                            color = lineColor,
                            radius = 1.9f,
                            center = Offset(x, y)
                        )
                        x += spacing
                    }
                    y += spacing
                }
            }

            PaperTemplate.GRID -> {
                val spacing = 34f
                val pad = 42f
                var x = pad
                while (x <= pageWidth - pad) {
                    scope.drawLine(
                        color = lineColor,
                        start = Offset(x, pad),
                        end = Offset(x, pageHeight - pad),
                        strokeWidth = 1.1f
                    )
                    x += spacing
                }
                var y = pad
                while (y <= pageHeight - pad) {
                    scope.drawLine(
                        color = lineColor,
                        start = Offset(pad, y),
                        end = Offset(pageWidth - pad, y),
                        strokeWidth = 1.1f
                    )
                    y += spacing
                }
            }

            PaperTemplate.CORNELL -> {
                val headerY = 136f
                val footerY = pageHeight - 210f
                val cueX = 270f
                val sidePad = 48f
                val spacing = 36f

                // Notes area horizontal lines
                var y = headerY + spacing
                while (y < footerY - 8f) {
                    scope.drawLine(
                        color = lineColor.copy(alpha = 0.85f),
                        start = Offset(cueX + 12f, y),
                        end = Offset(pageWidth - sidePad, y),
                        strokeWidth = 1.15f
                    )
                    y += spacing
                }

                // Summary area lines
                var sy = footerY + spacing
                while (sy < pageHeight - 48f) {
                    scope.drawLine(
                        color = lineColor.copy(alpha = 0.7f),
                        start = Offset(sidePad, sy),
                        end = Offset(pageWidth - sidePad, sy),
                        strokeWidth = 1.1f
                    )
                    sy += spacing
                }

                // Structural Cornell dividers
                scope.drawLine(
                    color = marginColor,
                    start = Offset(sidePad, headerY),
                    end = Offset(pageWidth - sidePad, headerY),
                    strokeWidth = 2.0f
                )
                scope.drawLine(
                    color = marginColor,
                    start = Offset(sidePad, footerY),
                    end = Offset(pageWidth - sidePad, footerY),
                    strokeWidth = 2.0f
                )
                scope.drawLine(
                    color = marginColor,
                    start = Offset(cueX, headerY),
                    end = Offset(cueX, footerY),
                    strokeWidth = 2.0f
                )
            }

            PaperTemplate.MUSIC -> {
                val sidePad = 68f
                val lineGap = 11f
                val staffGap = 104f
                var topY = 128f
                while (topY + (lineGap * 4) < pageHeight - 80f) {
                    for (lineIdx in 0 until 5) {
                        val y = topY + (lineIdx * lineGap)
                        scope.drawLine(
                            color = lineColor,
                            start = Offset(sidePad, y),
                            end = Offset(pageWidth - sidePad, y),
                            strokeWidth = 1.3f
                        )
                    }
                    topY += staffGap
                }
            }
        }
    }

    fun drawAndroidCanvasTemplate(
        canvas: AndroidCanvas,
        pageWidth: Float,
        pageHeight: Float,
        template: PaperTemplate,
        paperTone: PaperTone
    ) {
        val bgPaint = AndroidPaint().apply {
            color = paperTone.backgroundArgb.toInt()
            style = AndroidPaint.Style.FILL
        }
        val linePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = paperTone.lineArgb.toInt()
            style = AndroidPaint.Style.STROKE
            strokeWidth = 1.3f
        }
        val dotPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = paperTone.lineArgb.toInt()
            style = AndroidPaint.Style.FILL
        }
        val marginPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = paperTone.marginArgb.toInt()
            style = AndroidPaint.Style.STROKE
            strokeWidth = 1.9f
        }

        canvas.drawRect(0f, 0f, pageWidth, pageHeight, bgPaint)

        when (template) {
            PaperTemplate.BLANK -> Unit

            PaperTemplate.RULED -> {
                val topMargin = 118f
                val spacing = 42f
                val sidePadding = 56f
                var y = topMargin
                while (y < pageHeight - 56f) {
                    canvas.drawLine(sidePadding, y, pageWidth - sidePadding, y, linePaint)
                    y += spacing
                }
            }

            PaperTemplate.COLLEGE_RULED -> {
                val topMargin = 112f
                val spacing = 32f
                val marginX = 128f
                var y = topMargin
                while (y < pageHeight - 48f) {
                    canvas.drawLine(0f, y, pageWidth, y, linePaint)
                    y += spacing
                }
                canvas.drawLine(marginX, 0f, marginX, pageHeight, marginPaint)
            }

            PaperTemplate.DOTTED -> {
                val spacing = 34f
                var y = 48f
                while (y <= pageHeight - 44f) {
                    var x = 48f
                    while (x <= pageWidth - 44f) {
                        canvas.drawCircle(x, y, 1.9f, dotPaint)
                        x += spacing
                    }
                    y += spacing
                }
            }

            PaperTemplate.GRID -> {
                val spacing = 34f
                val pad = 42f
                var x = pad
                while (x <= pageWidth - pad) {
                    canvas.drawLine(x, pad, x, pageHeight - pad, linePaint)
                    x += spacing
                }
                var y = pad
                while (y <= pageHeight - pad) {
                    canvas.drawLine(pad, y, pageWidth - pad, y, linePaint)
                    y += spacing
                }
            }

            PaperTemplate.CORNELL -> {
                val headerY = 136f
                val footerY = pageHeight - 210f
                val cueX = 270f
                val sidePad = 48f
                val spacing = 36f

                var y = headerY + spacing
                while (y < footerY - 8f) {
                    canvas.drawLine(cueX + 12f, y, pageWidth - sidePad, y, linePaint)
                    y += spacing
                }
                var sy = footerY + spacing
                while (sy < pageHeight - 48f) {
                    canvas.drawLine(sidePad, sy, pageWidth - sidePad, sy, linePaint)
                    sy += spacing
                }
                canvas.drawLine(sidePad, headerY, pageWidth - sidePad, headerY, marginPaint)
                canvas.drawLine(sidePad, footerY, pageWidth - sidePad, footerY, marginPaint)
                canvas.drawLine(cueX, headerY, cueX, footerY, marginPaint)
            }

            PaperTemplate.MUSIC -> {
                val sidePad = 68f
                val lineGap = 11f
                val staffGap = 104f
                var topY = 128f
                while (topY + (lineGap * 4) < pageHeight - 80f) {
                    for (lineIdx in 0 until 5) {
                        val y = topY + (lineIdx * lineGap)
                        canvas.drawLine(sidePad, y, pageWidth - sidePad, y, linePaint)
                    }
                    topY += staffGap
                }
            }
        }
    }
}
