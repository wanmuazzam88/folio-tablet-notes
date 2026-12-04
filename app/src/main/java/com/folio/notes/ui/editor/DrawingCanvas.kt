package com.folio.notes.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke as ComposeStroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.folio.notes.canvas.HitTester
import com.folio.notes.canvas.PaperTemplateRenderer
import com.folio.notes.canvas.StrokeRenderer
import com.folio.notes.model.DrawingTool
import com.folio.notes.model.NotePage
import com.folio.notes.model.Stroke
import com.folio.notes.model.StrokePoint
import com.folio.notes.ui.theme.LocalFolioColors
import java.util.UUID
import kotlin.math.hypot
import kotlin.math.min

/**
 * Interactive tablet paper canvas supporting stylus pressure/velocity smoothing,
 * hardware stylus eraser detection, palm rejection, two-finger pinch-zoom & pan,
 * precision/stroke erasing, lasso move, and crisp vector rendering.
 */
@Composable
fun DrawingCanvas(
    page: NotePage,
    activeTool: DrawingTool,
    activeColorArgb: Long,
    activeStrokeWidth: Float,
    eraserRadius: Float,
    stylusOnlyMode: Boolean,
    selectedStrokeIds: Set<String>,
    resetViewportSignal: Int,
    onCommitStroke: (Stroke) -> Unit,
    onEraseAt: (x: Float, y: Float, precision: Boolean, isFirstHitInGesture: Boolean) -> Boolean,
    onLassoComplete: (List<StrokePoint>) -> Unit,
    onMoveSelectedStrokes: (dx: Float, dy: Float) -> Unit,
    onClearSelection: () -> Unit,
    onTapForText: (x: Float, y: Float) -> Unit,
    onZoomChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current

    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var userScale by remember(page.id) { mutableFloatStateOf(1f) }
    var userPan by remember(page.id) { mutableStateOf(Offset.Zero) }

    // Reset zoom & pan when user taps "Fit Page"
    LaunchedEffect(resetViewportSignal) {
        if (resetViewportSignal > 0) {
            userScale = 1f
            userPan = Offset.Zero
            onZoomChanged(100)
        }
    }

    // Live in-progress drawing state
    var activeStroke by remember(page.id) { mutableStateOf<Stroke?>(null) }
    var activeStrokeVersion by remember(page.id) { mutableIntStateOf(0) }
    var lassoPolygon by remember(page.id) { mutableStateOf<List<StrokePoint>>(emptyList()) }
    var selectionDragOffset by remember(page.id) { mutableStateOf(Offset.Zero) }
    var eraserCursorPagePos by remember(page.id) { mutableStateOf<Offset?>(null) }

    // Keep latest callback/state references for pointerInput
    val latestPage by rememberUpdatedState(page)
    val latestTool by rememberUpdatedState(activeTool)
    val latestColor by rememberUpdatedState(activeColorArgb)
    val latestWidth by rememberUpdatedState(activeStrokeWidth)
    val latestEraserRadius by rememberUpdatedState(eraserRadius)
    val latestStylusOnly by rememberUpdatedState(stylusOnlyMode)
    val latestSelectedIds by rememberUpdatedState(selectedStrokeIds)

    // Compute base fit transform from viewportSize & page dimensions
    val baseFit = remember(viewportSize, page.width, page.height) {
        if (viewportSize.width == 0 || viewportSize.height == 0) {
            Triple(1f, 0f, 0f)
        } else {
            val padding = 40f
            val availW = (viewportSize.width - padding * 2f).coerceAtLeast(100f)
            val availH = (viewportSize.height - padding * 2f).coerceAtLeast(100f)
            val scale = min(availW / page.width, availH / page.height)
            val offsetX = (viewportSize.width - page.width * scale) * 0.5f
            val offsetY = (viewportSize.height - page.height * scale) * 0.5f
            Triple(scale, offsetX, offsetY)
        }
    }

    val totalScale = baseFit.first * userScale
    val pageOriginX = baseFit.second + userPan.x + (page.width * baseFit.first * (1f - userScale) * 0.5f)
    val pageOriginY = baseFit.third + userPan.y + (page.height * baseFit.first * (1f - userScale) * 0.5f)

    val latestTotalScale by rememberUpdatedState(totalScale)
    val latestOriginX by rememberUpdatedState(pageOriginX)
    val latestOriginY by rememberUpdatedState(pageOriginY)

    fun screenToPage(screenPos: Offset): Offset {
        val s = latestTotalScale.coerceAtLeast(0.01f)
        return Offset(
            x = (screenPos.x - latestOriginX) / s,
            y = (screenPos.y - latestOriginY) / s
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(folioColors.desk)
            .onSizeChanged { viewportSize = it }
            .pointerInput(page.id) {
                awaitPointerEventScope {
                    var inMultiTouch = false
                    var prevMultiCentroid = Offset.Zero
                    var prevMultiSpan = 0f

                    var mode = GestureMode.NONE
                    var activePoints = mutableListOf<StrokePoint>()
                    var hasErasedInGesture = false
                    var dragStartPagePos = Offset.Zero
                    var lastPanScreenPos = Offset.Zero

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }

                        // Handle two-finger pinch-to-zoom and pan
                        if (pressed.size >= 2) {
                            // Cancel any accidental single-finger stroke that just started
                            if (mode == GestureMode.DRAWING && activePoints.size <= 4) {
                                activeStroke = null
                                activePoints.clear()
                            } else if (mode == GestureMode.DRAWING && activePoints.size > 4) {
                                activeStroke?.let(onCommitStroke)
                                activeStroke = null
                                activePoints.clear()
                            }
                            eraserCursorPagePos = null
                            lassoPolygon = emptyList()
                            selectionDragOffset = Offset.Zero
                            mode = GestureMode.MULTI_TOUCH

                            val p0 = pressed[0].position
                            val p1 = pressed[1].position
                            val centroid = Offset((p0.x + p1.x) * 0.5f, (p0.y + p1.y) * 0.5f)
                            val span = hypot((p1.x - p0.x).toDouble(), (p1.y - p0.y).toDouble())
                                .toFloat()
                                .coerceAtLeast(10f)

                            if (!inMultiTouch) {
                                inMultiTouch = true
                                prevMultiCentroid = centroid
                                prevMultiSpan = span
                            } else {
                                val zoomFactor = (span / prevMultiSpan).coerceIn(0.8f, 1.25f)
                                val nextScale = (userScale * zoomFactor).coerceIn(0.55f, 4.0f)
                                val panDelta = centroid - prevMultiCentroid

                                userScale = nextScale
                                userPan += panDelta
                                onZoomChanged((nextScale * 100f).toInt())

                                prevMultiCentroid = centroid
                                prevMultiSpan = span
                            }
                            event.changes.forEach { it.consume() }
                            continue
                        }

                        // Exit multi-touch once fewer than 2 fingers remain
                        if (inMultiTouch) {
                            if (pressed.isEmpty()) {
                                inMultiTouch = false
                                mode = GestureMode.NONE
                            }
                            event.changes.forEach { it.consume() }
                            continue
                        }

                        // All pointers released -> finalize current gesture
                        if (pressed.isEmpty()) {
                            when (mode) {
                                GestureMode.DRAWING -> {
                                    activeStroke?.let { finished ->
                                        if (finished.points.isNotEmpty()) {
                                            onCommitStroke(finished)
                                        }
                                    }
                                    activeStroke = null
                                    activePoints.clear()
                                }
                                GestureMode.ERASING -> {
                                    eraserCursorPagePos = null
                                    hasErasedInGesture = false
                                }
                                GestureMode.LASSO_DRAW -> {
                                    if (lassoPolygon.size >= 3) {
                                        onLassoComplete(lassoPolygon)
                                    } else {
                                        onClearSelection()
                                    }
                                    lassoPolygon = emptyList()
                                }
                                GestureMode.LASSO_MOVE -> {
                                    if (selectionDragOffset != Offset.Zero) {
                                        onMoveSelectedStrokes(
                                            selectionDragOffset.x,
                                            selectionDragOffset.y
                                        )
                                    }
                                    selectionDragOffset = Offset.Zero
                                }
                                else -> Unit
                            }
                            mode = GestureMode.NONE
                            continue
                        }

                        val change = pressed.first()
                        val screenPos = change.position
                        val pagePos = screenToPage(screenPos)
                        val isStylus = change.type == PointerType.Stylus
                        val isHardwareEraser = change.type == PointerType.Eraser
                        val isTouch = change.type == PointerType.Touch

                        // Gesture start
                        if (mode == GestureMode.NONE) {
                            val effectiveTool = when {
                                isHardwareEraser -> DrawingTool.STROKE_ERASER
                                latestStylusOnly && isTouch && latestTool != DrawingTool.TEXT -> DrawingTool.PAN
                                else -> latestTool
                            }

                            when (effectiveTool) {
                                DrawingTool.PAN -> {
                                    mode = GestureMode.PANNING
                                    lastPanScreenPos = screenPos
                                }

                                DrawingTool.TEXT -> {
                                    mode = GestureMode.TEXT_TAP
                                    if (pagePos.x in 0f..latestPage.width &&
                                        pagePos.y in 0f..latestPage.height
                                    ) {
                                        onTapForText(pagePos.x, pagePos.y)
                                    }
                                }

                                DrawingTool.STROKE_ERASER, DrawingTool.PRECISION_ERASER -> {
                                    mode = GestureMode.ERASING
                                    hasErasedInGesture = false
                                    eraserCursorPagePos = pagePos
                                    val precision = effectiveTool == DrawingTool.PRECISION_ERASER
                                    val erased = onEraseAt(pagePos.x, pagePos.y, precision, true)
                                    if (erased) hasErasedInGesture = true
                                }

                                DrawingTool.LASSO -> {
                                    val selectedStrokes = latestPage.strokes.filter {
                                        it.id in latestSelectedIds
                                    }
                                    val selBounds = HitTester.combinedBounds(selectedStrokes)?.expanded(18f)
                                    if (selBounds != null && selBounds.contains(pagePos.x, pagePos.y)) {
                                        mode = GestureMode.LASSO_MOVE
                                        dragStartPagePos = pagePos
                                        selectionDragOffset = Offset.Zero
                                    } else {
                                        onClearSelection()
                                        mode = GestureMode.LASSO_DRAW
                                        lassoPolygon = listOf(StrokePoint(pagePos.x, pagePos.y))
                                    }
                                }

                                DrawingTool.FOUNTAIN_PEN,
                                DrawingTool.BALLPOINT_PEN,
                                DrawingTool.HIGHLIGHTER -> {
                                    if (pagePos.x in -30f..(latestPage.width + 30f) &&
                                        pagePos.y in -30f..(latestPage.height + 30f)
                                    ) {
                                        mode = GestureMode.DRAWING
                                        val clampedX = pagePos.x.coerceIn(0f, latestPage.width)
                                        val clampedY = pagePos.y.coerceIn(0f, latestPage.height)
                                        val pressure = if (isStylus) {
                                            change.pressure.coerceIn(0.08f, 1f)
                                        } else {
                                            0.55f
                                        }
                                        val firstPt = StrokePoint(
                                            x = clampedX,
                                            y = clampedY,
                                            pressure = pressure,
                                            timestamp = change.uptimeMillis
                                        )
                                        activePoints = mutableListOf(firstPt)
                                        activeStroke = Stroke(
                                            id = UUID.randomUUID().toString(),
                                            tool = effectiveTool,
                                            colorArgb = latestColor,
                                            baseWidth = latestWidth,
                                            alpha = if (effectiveTool == DrawingTool.HIGHLIGHTER) 0.34f else 1f,
                                            points = activePoints.toList()
                                        )
                                        activeStrokeVersion++
                                    }
                                }
                            }
                            change.consume()
                        } else {
                            // Gesture continuation
                            when (mode) {
                                GestureMode.PANNING -> {
                                    val delta = screenPos - lastPanScreenPos
                                    userPan += delta
                                    lastPanScreenPos = screenPos
                                }

                                GestureMode.DRAWING -> {
                                    val clampedX = pagePos.x.coerceIn(0f, latestPage.width)
                                    val clampedY = pagePos.y.coerceIn(0f, latestPage.height)
                                    val lastPt = activePoints.lastOrNull()
                                    val dist = if (lastPt == null) {
                                        Float.MAX_VALUE
                                    } else {
                                        hypot(
                                            (clampedX - lastPt.x).toDouble(),
                                            (clampedY - lastPt.y).toDouble()
                                        ).toFloat()
                                    }
                                    if (dist >= 1.5f) {
                                        val pressure = if (isStylus) {
                                            change.pressure.coerceIn(0.08f, 1f)
                                        } else {
                                            0.55f
                                        }
                                        activePoints.add(
                                            StrokePoint(
                                                x = clampedX,
                                                y = clampedY,
                                                pressure = pressure,
                                                timestamp = change.uptimeMillis
                                            )
                                        )
                                        activeStroke = activeStroke?.copy(points = activePoints.toList())
                                        activeStrokeVersion++
                                    }
                                }

                                GestureMode.ERASING -> {
                                    eraserCursorPagePos = pagePos
                                    val precision = !isHardwareEraser &&
                                        latestTool == DrawingTool.PRECISION_ERASER
                                    val erased = onEraseAt(
                                        pagePos.x,
                                        pagePos.y,
                                        precision,
                                        !hasErasedInGesture
                                    )
                                    if (erased) hasErasedInGesture = true
                                }

                                GestureMode.LASSO_DRAW -> {
                                    val lastPt = lassoPolygon.lastOrNull()
                                    val dist = if (lastPt == null) {
                                        Float.MAX_VALUE
                                    } else {
                                        hypot(
                                            (pagePos.x - lastPt.x).toDouble(),
                                            (pagePos.y - lastPt.y).toDouble()
                                        ).toFloat()
                                    }
                                    if (dist >= 4f) {
                                        lassoPolygon = lassoPolygon + StrokePoint(pagePos.x, pagePos.y)
                                    }
                                }

                                GestureMode.LASSO_MOVE -> {
                                    selectionDragOffset = pagePos - dragStartPagePos
                                }

                                else -> Unit
                            }
                            change.consume()
                        }
                    }
                }
            }
    ) {
        val currentStrokeVersion = activeStrokeVersion
        val liveStroke = activeStroke

        Canvas(modifier = Modifier.fillMaxSize()) {
            // Observe activeStrokeVersion to guarantee redraw on every sample
            @Suppress("UNUSED_VARIABLE")
            val tick = currentStrokeVersion

            withTransform({
                translate(left = pageOriginX, top = pageOriginY)
                scale(scaleX = totalScale, scaleY = totalScale, pivot = Offset.Zero)
            }) {
                // Soft tactile page drop shadow on desk
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.08f),
                    topLeft = Offset(5f, 10f),
                    size = Size(page.width, page.height),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.04f),
                    topLeft = Offset(2f, 4f),
                    size = Size(page.width, page.height),
                    cornerRadius = CornerRadius(6f, 6f)
                )

                // Paper sheet & template ruling
                PaperTemplateRenderer.drawComposeTemplate(
                    scope = this,
                    pageWidth = page.width,
                    pageHeight = page.height,
                    template = page.template,
                    paperTone = page.paperTone
                )

                // Subtle paper edge outline
                drawRect(
                    color = Color(page.paperTone.lineArgb).copy(alpha = 0.7f),
                    topLeft = Offset.Zero,
                    size = Size(page.width, page.height),
                    style = ComposeStroke(width = 1.5f / userScale)
                )

                // Committed strokes
                StrokeRenderer.drawComposeStrokes(
                    scope = this,
                    strokes = page.strokes,
                    selectedStrokeIds = selectedStrokeIds,
                    selectionOffset = selectionDragOffset
                )

                // Live in-progress stroke
                if (liveStroke != null) {
                    StrokeRenderer.drawSingleComposeStroke(this, liveStroke)
                }

                // Text annotations
                StrokeRenderer.drawComposeTextAnnotations(this, page.textAnnotations)

                // Lasso loop preview
                if (lassoPolygon.size >= 2) {
                    val lassoPath = Path().apply {
                        moveTo(lassoPolygon.first().x, lassoPolygon.first().y)
                        for (i in 1 until lassoPolygon.size) {
                            lineTo(lassoPolygon[i].x, lassoPolygon[i].y)
                        }
                    }
                    drawPath(
                        path = lassoPath,
                        color = Color(0xFFB5623E),
                        style = ComposeStroke(
                            width = 2.6f / userScale,
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(12f / userScale, 8f / userScale)
                            )
                        )
                    )
                }

                // Selected strokes bounding box
                if (selectedStrokeIds.isNotEmpty()) {
                    val selectedStrokes = page.strokes.filter { it.id in selectedStrokeIds }
                    HitTester.combinedBounds(selectedStrokes)?.expanded(12f)?.let { b ->
                        val topLeft = Offset(
                            b.left + selectionDragOffset.x,
                            b.top + selectionDragOffset.y
                        )
                        drawRoundRect(
                            color = Color(0xFFB5623E).copy(alpha = 0.08f),
                            topLeft = topLeft,
                            size = Size(b.width, b.height),
                            cornerRadius = CornerRadius(10f, 10f)
                        )
                        drawRoundRect(
                            color = Color(0xFFB5623E),
                            topLeft = topLeft,
                            size = Size(b.width, b.height),
                            cornerRadius = CornerRadius(10f, 10f),
                            style = ComposeStroke(
                                width = 2.2f / userScale,
                                pathEffect = PathEffect.dashPathEffect(
                                    floatArrayOf(10f / userScale, 7f / userScale)
                                )
                            )
                        )
                    }
                }

                // Eraser ring cursor feedback
                eraserCursorPagePos?.let { cursor ->
                    drawCircle(
                        color = Color(0xFFB5623E).copy(alpha = 0.14f),
                        radius = eraserRadius,
                        center = cursor
                    )
                    drawCircle(
                        color = Color(0xFFB5623E),
                        radius = eraserRadius,
                        center = cursor,
                        style = ComposeStroke(width = 2f / userScale)
                    )
                }
            }
        }
    }
}

private enum class GestureMode {
    NONE,
    MULTI_TOUCH,
    PANNING,
    DRAWING,
    ERASING,
    LASSO_DRAW,
    LASSO_MOVE,
    TEXT_TAP
}
