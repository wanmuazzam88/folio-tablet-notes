package com.folio.notes.data

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import com.folio.notes.model.PdfBackgroundRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Thread-safe LRU cache and renderer for imported PDF pages.
 * Renders transparent PDF backgrounds onto crisp white pages to avoid black-canvas artifacts.
 */
object PdfPageBitmapCache {

    private val renderMutex = Mutex()
    private val blockingLock = Any()

    // 32 MB bitmap cache measured in kilobytes
    private val cache = object : LruCache<String, Bitmap>(32 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return (value.byteCount / 1024).coerceAtLeast(1)
        }
    }

    suspend fun renderPage(
        filesDir: File,
        ref: PdfBackgroundRef,
        targetWidth: Int = 1400
    ): Bitmap? = withContext(Dispatchers.IO) {
        renderMutex.withLock {
            renderPageBlocking(filesDir, ref, targetWidth)
        }
    }

    fun renderPageBlocking(
        filesDir: File,
        ref: PdfBackgroundRef,
        targetWidth: Int = 1400
    ): Bitmap? = synchronized(blockingLock) {
        val cacheKey = "${ref.pdfAssetPath}#${ref.pageIndex}@$targetWidth"
        cache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return@synchronized cached
        }

        val pdfFile = File(filesDir, ref.pdfAssetPath)
        if (!pdfFile.exists()) return@synchronized null

        return@synchronized runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (ref.pageIndex !in 0 until renderer.pageCount) return@runCatching null
                    renderer.openPage(ref.pageIndex).use { page ->
                        val safeW = targetWidth.coerceIn(64, 2400)
                        val ratio = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        val safeH = (safeW * ratio).toInt().coerceIn(64, 2800)

                        val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        cache.put(cacheKey, bitmap)
                        bitmap
                    }
                }
            }
        }.getOrNull()
    }
}
