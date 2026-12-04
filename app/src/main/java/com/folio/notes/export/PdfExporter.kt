package com.folio.notes.export

import android.content.Context
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.folio.notes.canvas.PaperTemplateRenderer
import com.folio.notes.canvas.StrokeRenderer
import com.folio.notes.model.NotePage
import com.folio.notes.model.Notebook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

/**
 * Exports Folio notebooks or individual pages to multi-page vector PDF documents
 * preserving paper templates, ink strokes, highlights, and text annotations.
 */
object PdfExporter {

    // A4 proportions in PostScript points (72 dpi -> 595 x 842)
    private const val PDF_PAGE_WIDTH = 595
    private const val PDF_PAGE_HEIGHT = 842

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
                writePdf(pages, stream)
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
                writePdf(pages, stream)
            }
            file
        }
    }

    private fun writePdf(pages: List<NotePage>, outputStream: OutputStream) {
        val pdfDocument = PdfDocument()
        try {
            pages.forEachIndexed { index, page ->
                val isLandscape = page.width > page.height
                val outW = if (isLandscape) PDF_PAGE_HEIGHT else PDF_PAGE_WIDTH
                val outH = if (isLandscape) PDF_PAGE_WIDTH else PDF_PAGE_HEIGHT

                val pageInfo = PdfDocument.PageInfo.Builder(outW, outH, index + 1).create()
                val pdfPage = pdfDocument.startPage(pageInfo)
                val canvas = pdfPage.canvas

                canvas.save()
                val scaleX = outW.toFloat() / page.width
                val scaleY = outH.toFloat() / page.height
                canvas.scale(scaleX, scaleY)

                PaperTemplateRenderer.drawAndroidCanvasTemplate(
                    canvas = canvas,
                    pageWidth = page.width,
                    pageHeight = page.height,
                    template = page.template,
                    paperTone = page.paperTone
                )
                StrokeRenderer.drawAndroidStrokes(canvas, page.strokes)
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
