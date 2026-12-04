package com.folio.notes.export

import android.content.Context
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.folio.notes.canvas.PaperTemplateRenderer
import com.folio.notes.canvas.ShapeRenderer
import com.folio.notes.canvas.StrokeRenderer
import com.folio.notes.data.PdfPageBitmapCache
import com.folio.notes.model.NotePage
import com.folio.notes.model.Notebook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import kotlin.math.roundToInt

/**
 * Exports Folio notebooks or individual pages to multi-page vector PDF documents
 * preserving imported PDF backgrounds, paper templates, ink strokes, shapes, and text annotations.
 */
object PdfExporter {

    private const val PDF_SHORT_SIDE = 595

    suspend fun exportToUri(
        context: Context,
        notebook: Notebook,
        targetUri: Uri,
        pages: List<NotePage> = notebook.pages
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val out = context.contentResolver.openOutputStream(targetUri)
                ?: error("Unable to open output stream for selected file")
            out.use { stream ->
                writePdf(context.filesDir, pages, stream)
            }
        }
    }

    suspend fun exportToCacheFile(
        context: Context,
        notebook: Notebook,
        pages: List<NotePage> = notebook.pages
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = notebook.title
                .replace(Regex("[^a-zA-Z0-9._ -]"), "")
                .trim()
                .ifEmpty { "Folio_Notebook" }
                .replace(" ", "_")
            val file = File(exportDir, "${safeName}.pdf")
            FileOutputStream(file).use { stream ->
                writePdf(context.filesDir, pages, stream)
            }
            file
        }
    }

    private fun writePdf(
        filesDir: File,
        pages: List<NotePage>,
        outputStream: OutputStream
    ) {
        val pdfDocument = PdfDocument()
        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        try {
            pages.forEachIndexed { index, page ->
                val aspect = page.height / page.width.coerceAtLeast(1f)
                val outW: Int
                val outH: Int
                if (page.width > page.height) {
                    outW = 842
                    outH = (842f * aspect).roundToInt().coerceIn(300, 1400)
                } else {
                    outW = PDF_SHORT_SIDE
                    outH = (PDF_SHORT_SIDE * aspect).roundToInt().coerceIn(300, 1400)
                }

                val pageInfo = PdfDocument.PageInfo.Builder(outW, outH, index + 1).create()
                val pdfPage = pdfDocument.startPage(pageInfo)
                val canvas = pdfPage.canvas

                canvas.save()
                val scaleX = outW.toFloat() / page.width
                val scaleY = outH.toFloat() / page.height
                canvas.scale(scaleX, scaleY)

                val pdfRef = page.pdfBackground
                val pdfBitmap = if (pdfRef != null) {
                    PdfPageBitmapCache.renderPageBlocking(filesDir, pdfRef, targetWidth = 1400)
                } else {
                    null
                }

                if (pdfBitmap != null) {
                    canvas.drawBitmap(
                        pdfBitmap,
                        null,
                        RectF(0f, 0f, page.width, page.height),
                        bitmapPaint
                    )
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
                pdfDocument.finishPage(pdfPage)
            }
            pdfDocument.writeTo(outputStream)
        } finally {
            pdfDocument.close()
        }
    }
}
