package com.folio.notes.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.folio.notes.canvas.PaperTemplateRenderer
import com.folio.notes.canvas.ShapeRenderer
import com.folio.notes.canvas.StrokeRenderer
import com.folio.notes.data.PdfPageBitmapCache
import com.folio.notes.model.NotePage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class PageRegionRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

/**
 * Renders an exact page sub-region (PDF background or template + ink + shapes + text)
 * into a crisp PNG bitmap ready for Gemini multimodal vision analysis.
 */
object PageRegionCapture {

    suspend fun captureRegionPng(
        filesDir: File,
        page: NotePage,
        region: PageRegionRect,
        maxOutputPx: Int = 1024
    ): Pair<Bitmap, ByteArray> = withContext(Dispatchers.IO) {
        val pad = 16f
        val normLeft = min(region.left, region.right)
        val normTop = min(region.top, region.bottom)
        val normRight = max(region.left, region.right)
        val normBottom = max(region.top, region.bottom)

        val cropLeft = (normLeft - pad).coerceIn(0f, (page.width - 20f).coerceAtLeast(0f))
        val cropTop = (normTop - pad).coerceIn(0f, (page.height - 20f).coerceAtLeast(0f))
        val cropRight = (normRight + pad).coerceIn((cropLeft + 20f).coerceAtMost(page.width), page.width)
        val cropBottom = (normBottom + pad).coerceIn((cropTop + 20f).coerceAtMost(page.height), page.height)

        val cropW = (cropRight - cropLeft).coerceAtLeast(24f)
        val cropH = (cropBottom - cropTop).coerceAtLeast(24f)

        val maxSide = max(cropW, cropH)
        val scale = (maxOutputPx.toFloat() / maxSide).coerceIn(0.5f, 3.0f)
        val outW = (cropW * scale).roundToInt().coerceIn(128, maxOutputPx)
        val outH = (cropH * scale).roundToInt().coerceIn(128, maxOutputPx)

        val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)

        val canvas = Canvas(bitmap)
        canvas.save()
        canvas.scale(outW.toFloat() / cropW, outH.toFloat() / cropH)
        canvas.translate(-cropLeft, -cropTop)

        val pdfRef = page.pdfBackground
        val pdfBitmap = if (pdfRef != null) {
            PdfPageBitmapCache.renderPageBlocking(filesDir, pdfRef, targetWidth = 1400)
        } else {
            null
        }

        if (pdfBitmap != null) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(pdfBitmap, null, RectF(0f, 0f, page.width, page.height), paint)
        } else {
            PaperTemplateRenderer.drawAndroidCanvasTemplate(
                canvas = canvas,
                pageWidth = page.width,
                pageHeight = page.height,
                template = page.template,
                paperTone = page.paperTone
            )
        }

        StrokeRenderer.drawAndroidStrokes(canvas, page.strokes)
        ShapeRenderer.drawAndroidShapes(canvas, page.shapes)
        StrokeRenderer.drawAndroidTextAnnotations(canvas, page.textAnnotations)

        canvas.restore()

        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 95, baos)
        bitmap to baos.toByteArray()
    }
}
