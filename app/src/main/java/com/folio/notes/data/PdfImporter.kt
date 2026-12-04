package com.folio.notes.data

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.folio.notes.model.DEFAULT_PAGE_WIDTH
import com.folio.notes.model.NotePage
import com.folio.notes.model.PaperTemplate
import com.folio.notes.model.PaperTone
import com.folio.notes.model.PdfBackgroundRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class ImportedPdfResult(
    val title: String,
    val pages: List<NotePage>
)

object PdfImporter {

    suspend fun importFromUri(
        context: Context,
        uri: Uri
    ): Result<ImportedPdfResult> = withContext(Dispatchers.IO) {
        runCatching {
            val rawName = resolveDisplayName(context, uri)
            val cleanTitle = rawName
                .removeSuffix(".pdf")
                .removeSuffix(".PDF")
                .trim()
                .ifEmpty { "Imported PDF" }

            val pdfDir = File(context.filesDir, "pdfs").apply { mkdirs() }
            val fileName = "${UUID.randomUUID()}.pdf"
            val relativePath = "pdfs/$fileName"
            val destFile = File(pdfDir, fileName)

            val input = context.contentResolver.openInputStream(uri)
                ?: error("Unable to open the selected PDF file")
            input.use { src ->
                FileOutputStream(destFile).use { dst ->
                    src.copyTo(dst)
                }
            }

            val pages = mutableListOf<NotePage>()
            ParcelFileDescriptor.open(destFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount
                    if (count <= 0) {
                        destFile.delete()
                        error("The selected PDF has no pages")
                    }
                    for (idx in 0 until count) {
                        renderer.openPage(idx).use { pdfPage ->
                            val aspect = pdfPage.height.toFloat() / pdfPage.width.coerceAtLeast(1).toFloat()
                            val pageWidth = DEFAULT_PAGE_WIDTH
                            val pageHeight = (pageWidth * aspect).coerceIn(400f, 2400f)
                            pages.add(
                                NotePage(
                                    id = UUID.randomUUID().toString(),
                                    width = pageWidth,
                                    height = pageHeight,
                                    template = PaperTemplate.BLANK,
                                    paperTone = PaperTone.SOFT_WHITE,
                                    pdfBackground = PdfBackgroundRef(
                                        pdfAssetPath = relativePath,
                                        pageIndex = idx
                                    )
                                )
                            )
                        }
                    }
                }
            }

            ImportedPdfResult(title = cleanTitle, pages = pages)
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val value = cursor.getString(idx)
                        if (!value.isNullOrBlank()) return value
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Imported PDF"
    }
}
