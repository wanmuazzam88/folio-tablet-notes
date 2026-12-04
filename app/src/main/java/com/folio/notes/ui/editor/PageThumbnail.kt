package com.folio.notes.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.folio.notes.canvas.PaperTemplateRenderer
import com.folio.notes.canvas.ShapeRenderer
import com.folio.notes.canvas.StrokeRenderer
import com.folio.notes.data.PdfPageBitmapCache
import com.folio.notes.model.NotePage
import com.folio.notes.model.PaperTemplate
import com.folio.notes.model.PaperTone
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Renders a live miniature preview of a NotePage (PDF background or template + strokes + shapes + text).
 */
@Composable
fun PageThumbnail(
    page: NotePage,
    isSelected: Boolean,
    borderColor: Color,
    modifier: Modifier = Modifier,
    filesDir: File? = null
) {
    val shape = RoundedCornerShape(10.dp)
    var pdfThumb by remember(page.id, page.pdfBackground) {
        mutableStateOf<ImageBitmap?>(null)
    }
    LaunchedEffect(page.id, page.pdfBackground, filesDir) {
        val ref = page.pdfBackground
        pdfThumb = if (ref != null && filesDir != null) {
            PdfPageBitmapCache.renderPage(filesDir, ref, targetWidth = 360)?.asImageBitmap()
        } else {
            null
        }
    }

    Canvas(
        modifier = modifier
            .clip(shape)
            .border(
                width = if (isSelected) 2.5.dp else 1.dp,
                color = borderColor,
                shape = shape
            )
    ) {
        val scale = min(size.width / page.width, size.height / page.height)
        val dx = (size.width - page.width * scale) * 0.5f
        val dy = (size.height - page.height * scale) * 0.5f

        withTransform({
            translate(left = dx, top = dy)
            scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
        }) {
            val pdfImg = pdfThumb
            if (pdfImg != null) {
                drawImage(
                    image = pdfImg,
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(page.width.roundToInt(), page.height.roundToInt())
                )
            } else {
                PaperTemplateRenderer.drawComposeTemplate(
                    scope = this,
                    pageWidth = page.width,
                    pageHeight = page.height,
                    template = page.template,
                    paperTone = page.paperTone
                )
            }
            StrokeRenderer.drawComposeStrokes(this, page.strokes)
            ShapeRenderer.drawComposeShapes(this, page.shapes)
            StrokeRenderer.drawComposeTextAnnotations(this, page.textAnnotations)
        }
    }
}

/**
 * Renders a clean miniature preview of a PaperTemplate + PaperTone for template pickers.
 */
@Composable
fun TemplatePreviewCard(
    template: PaperTemplate,
    paperTone: PaperTone,
    isSelected: Boolean,
    borderColor: Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(8.dp)
    Canvas(
        modifier = modifier
            .clip(shape)
            .border(
                width = if (isSelected) 2.5.dp else 1.dp,
                color = borderColor,
                shape = shape
            )
    ) {
        val pageW = 1000f
        val pageH = 1414f
        val scale = min(size.width / pageW, size.height / pageH)
        val dx = (size.width - pageW * scale) * 0.5f
        val dy = (size.height - pageH * scale) * 0.5f

        withTransform({
            translate(left = dx, top = dy)
            scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
        }) {
            PaperTemplateRenderer.drawComposeTemplate(
                scope = this,
                pageWidth = pageW,
                pageHeight = pageH,
                template = template,
                paperTone = paperTone
            )
        }
    }
}
