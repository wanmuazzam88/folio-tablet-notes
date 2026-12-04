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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke as ComposeStroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.folio.notes.ai.PageRegionRect
import com.folio.notes.canvas.HitTester
import com.folio.notes.canvas.PaperTemplateRenderer
import com.folio.notes.canvas.ShapeGeometry
import com.folio.notes.canvas.ShapeHandleKind
import com.folio.notes.canvas.ShapeRenderer
import com.folio.notes.canvas.SmartInkEngine
import com.folio.notes.canvas.StrokeRenderer
import com.folio.notes.canvas.StrokeStabilizer
import com.folio.notes.data.PdfPageBitmapCache
import com.folio.notes.model.DrawingTool
import com.folio.notes.model.HighlighterLineMode
import com.folio.notes.model.NotePage
import com.folio.notes.model.PenSettings
import com.folio.notes.model.ShapeAnnotation
import com.folio.notes.model.ShapeType
import com.folio.notes.model.Stroke
import com.folio.notes.model.StrokePoint
import com.folio.notes.ui.theme.LocalFolioColors
import java.io.File
import java.util.UUID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Interactive tablet paper canvas supporting:
 * - Pressure & velocity Fountain Pen, Ballpoint, Textured Pencil, Highlighter
 * - Smart Ink: Stabilization, Hold-to-Draw shape snapping, Scribble-to-Erase
 * - 2D/3D/Math Shapes tool with interactive corner & orange control handles
 * - Imported PDF page backgrounds
 * - Ask Gemini highlight region selector
 * - Two-finger pinch-zoom & pan + Stylus-Only palm rejection
 */
@Composable
fun DrawingCanvas(
    filesDir: File,
    page: NotePage,
    activeTool: DrawingTool,
    activeColorArgb: Long,
    activeStrokeWidth: Float,
    eraserRadius: Float,
    penSettings: PenSettings,
    activeShapeType: ShapeType,
    shapeFillEnabled: Boolean,
    stylusOnlyMode: Boolean,
    selectedStrokeIds: Set<String>,
    selectedShapeId: String?,
    aiHighlightRegion: PageRegionRect?,
    resetViewportSignal: Int,
    onCommitStroke: (Stroke) -> Unit,
    onCommitShape: (ShapeAnnotation, Boolean) -> Unit,
    onSelectShape: (String?) -> Unit,
    onUpdateShape: (ShapeAnnotation, Boolean) -> Unit,
    onEraseAt: (x: Float, y: Float, precision: Boolean, isFirstHitInGesture: Boolean) -> Boolean,
    onScribbleErase: (List<StrokePoint>) -> Boolean,
    onLassoComplete: (List<StrokePoint>) -> Unit,
    onMoveSelectedStrokes: (dx: Float, dy: Float) -> Unit,
    onClearSelection: () -> Unit,
    onTapForText: (x: Float, y: Float) -> Unit,
    onAiRegionSelected: (PageRegionRect) -> Unit,
    onStatusMessage: (String) -> Unit,
    onZoomChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    val haptic = LocalHapticFeedback.current

    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var userScale by remember(page.id) { mutableFloatStateOf(1f) }
    var userPan by remember(page.id) { mutableStateOf(Offset.Zero) }

    // Load PDF page background bitmap asynchronously when present
    var pdfImageBitmap by remember(page.id, page.pdfBackground) {
        mutableStateOf<ImageBitmap?>(null)
    }
    LaunchedEffect(page.id, page.pdfBackground) {
        val ref = page.pdfBackground
        pdfImageBitmap = if (ref != null) {
            PdfPageBitmapCache.renderPage(filesDir, ref, targetWidth = 1400)?.asImageBitmap()
        } else {
            null
        }
    }

    LaunchedEffect(resetViewportSignal) {
        if (resetViewportSignal > 0) {
            userScale = 1f
            userPan = Offset.Zero
            onZoomChanged(100)
        }
    }

    // Live in-progress drawing/shape/AI selection states
    var activeStroke by remember(page.id) { mutableStateOf<Stroke?>(null) }
    var activeStrokeVersion by remember(page.id) { mutableIntStateOf(0) }
    var liveSnappedShape by remember(page.id) { mutableStateOf<ShapeAnnotation?>(null) }
    var draftShape by remember(page.id) { mutableStateOf<ShapeAnnotation?>(null) }
    var liveModifiedShape by remember(page.id) { mutableStateOf<ShapeAnnotation?>(null) }
    var draftAiRect by remember(page.id) { mutableStateOf<PageRegionRect?>(null) }
    var lassoPolygon by remember(page.id) { mutableStateOf<List<StrokePoint>>(emptyList()) }
    var selectionDragOffset by remember(page.id) { mutableStateOf(Offset.Zero) }
    var eraserCursorPagePos by remember(page.id) { mutableStateOf<Offset?>(null) }

    // Keep latest state references for pointerInput
    val latestPage by rememberUpdatedState(page)
    val latestTool by rememberUpdatedState(activeTool)
    val latestColor by rememberUpdatedState(activeColorArgb)
    val latestWidth by rememberUpdatedState(activeStrokeWidth)
    val latestPenSettings by rememberUpdatedState(penSettings)
    val latestShapeType by rememberUpdatedState(activeShapeType)
    val latestShapeFill by rememberUpdatedState(shapeFillEnabled)
    val latestStylusOnly by rememberUpdatedState(stylusOnlyMode)
    val latestSelectedIds by rememberUpdatedState(selectedStrokeIds)
    val latestSelectedShapeId by rememberUpdatedState(selectedShapeId)
    val latestHaptic by rememberUpdatedState(haptic)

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
                    var drawingToolInGesture = DrawingTool.FOUNTAIN_PEN
                    var activePoints = mutableListOf<StrokePoint>()
                    var lastSignificantMoveMs = 0L
                    var holdAnchor = Offset.Zero
                    var hasSnappedInGesture = false

                    var hasErasedInGesture = false
                    var dragStartPagePos = Offset.Zero
                    var lastPanScreenPos = Offset.Zero

                    var shapeOrigin = Offset.Zero
                    var activeEditingShape: ShapeAnnotation? = null
                    var activeHandleKind: ShapeHandleKind? = null
                    var aiDragOrigin = Offset.Zero

                    while (true) {
                        val shouldPollForHold = mode == GestureMode.DRAWING &&
                            !hasSnappedInGesture &&
                            (
                                (drawingToolInGesture in setOf(
                                    DrawingTool.FOUNTAIN_PEN,
                                    DrawingTool.BALLPOINT_PEN,
                                    DrawingTool.PENCIL
                                ) && latestPenSettings.holdToDrawShape) ||
                                    (drawingToolInGesture == DrawingTool.HIGHLIGHTER &&
                                        latestPenSettings.highlighterLineMode == HighlighterLineMode.HOLD_TO_STRAIGHT)
                                )

                        val event = if (shouldPollForHold) {
                            withTimeoutOrNull(120L) { awaitPointerEvent() }
                        } else {
                            awaitPointerEvent()
                        }

                        // Motionless hold detection on timeout
                        if (event == null) {
                            val elapsed = System.currentTimeMillis() - lastSignificantMoveMs
                            if (elapsed >= 450L && activePoints.size >= 5 && !hasSnappedInGesture) {
                                if (drawingToolInGesture == DrawingTool.HIGHLIGHTER) {
                                    activeStroke = activeStroke?.let {
                                        SmartInkEngine.straightenHighlighterStroke(it)
                                    }
                                    hasSnappedInGesture = true
                                    activeStrokeVersion++
                                    latestHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onStatusMessage("Straightened highlight")
                                } else {
                                    val snapped = SmartInkEngine.recognizeHoldShape(
                                        points = activePoints,
                                        colorArgb = latestColor,
                                        strokeWidth = latestWidth,
                                        lineStyle = latestPenSettings.lineStyle
                                    )
                                    if (snapped != null) {
                                        liveSnappedShape = snapped
                                        activeStroke = null
                                        hasSnappedInGesture = true
                                        activeStrokeVersion++
                                        latestHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onStatusMessage("Snapped to ${snapped.type.displayName}")
                                    }
                                }
                            }
                            continue
                        }

                        val pressed = event.changes.filter { it.pressed }

                        // Two-finger pinch-to-zoom & pan
                        if (pressed.size >= 2) {
                            if (mode == GestureMode.DRAWING && activePoints.size <= 4 && !hasSnappedInGesture) {
                                activeStroke = null
                                activePoints.clear()
                            } else if (mode == GestureMode.DRAWING) {
                                liveSnappedShape?.let { onCommitShape(it, false) }
                                    ?: activeStroke?.let(onCommitStroke)
                                liveSnappedShape = null
                                activeStroke = null
                                activePoints.clear()
                            }
                            eraserCursorPagePos = null
                            lassoPolygon = emptyList()
                            selectionDragOffset = Offset.Zero
                            draftShape = null
                            liveModifiedShape = null
                            draftAiRect = null
                            hasSnappedInGesture = false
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

                        if (inMultiTouch) {
                            if (pressed.isEmpty()) {
                                inMultiTouch = false
                                mode = GestureMode.NONE
                            }
                            event.changes.forEach { it.consume() }
                            continue
                        }

                        // Finalize gesture on release
                        if (pressed.isEmpty()) {
                            when (mode) {
                                GestureMode.DRAWING -> {
                                    val snapped = liveSnappedShape
                                    if (snapped != null) {
                                        onCommitShape(snapped, false)
                                    } else {
                                        val finished = activeStroke
                                        if (finished != null && finished.points.isNotEmpty()) {
                                            val canScribble = !hasSnappedInGesture &&
                                                latestPenSettings.scribbleToErase &&
                                                drawingToolInGesture in setOf(
                                                    DrawingTool.FOUNTAIN_PEN,
                                                    DrawingTool.BALLPOINT_PEN,
                                                    DrawingTool.PENCIL
                                                )
                                            val erased = canScribble &&
                                                SmartInkEngine.detectScribbleGesture(activePoints) &&
                                                onScribbleErase(activePoints)
                                            if (erased) {
                                                latestHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            } else {
                                                onCommitStroke(finished)
                                            }
                                        }
                                    }
                                    activeStroke = null
                                    liveSnappedShape = null
                                    activePoints.clear()
                                    hasSnappedInGesture = false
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
                                GestureMode.SHAPE_CREATE -> {
                                    val finalDraft = draftShape
                                    if (finalDraft != null && (finalDraft.width >= 16f || finalDraft.height >= 16f)) {
                                        onCommitShape(finalDraft, true)
                                    }
                                    draftShape = null
                                }
                                GestureMode.SHAPE_HANDLE_DRAG, GestureMode.SHAPE_MOVE -> {
                                    liveModifiedShape?.let { updated ->
                                        onUpdateShape(updated, true)
                                    }
                                    liveModifiedShape = null
                                    activeEditingShape = null
                                    activeHandleKind = null
                                }
                                GestureMode.AI_REGION_DRAG -> {
                                    val finalRect = draftAiRect
                                    draftAiRect = null
                                    if (finalRect != null && finalRect.width >= 24f && finalRect.height >= 24f) {
                                        onAiRegionSelected(finalRect)
                                    } else {
                                        onStatusMessage("Drag a highlight box over the area you want Gemini to explain")
                                    }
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

                        // Start new gesture
                        if (mode == GestureMode.NONE) {
                            val effectiveTool = when {
                                isHardwareEraser -> DrawingTool.STROKE_ERASER
                                latestStylusOnly && isTouch &&
                                    latestTool != DrawingTool.TEXT &&
                                    latestTool != DrawingTool.AI_SELECT -> DrawingTool.PAN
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

                                DrawingTool.AI_SELECT -> {
                                    mode = GestureMode.AI_REGION_DRAG
                                    val cx = pagePos.x.coerceIn(0f, latestPage.width)
                                    val cy = pagePos.y.coerceIn(0f, latestPage.height)
                                    aiDragOrigin = Offset(cx, cy)
                                    draftAiRect = PageRegionRect(cx, cy, cx, cy)
                                }

                                DrawingTool.SHAPES -> {
                                    val currentSelected = latestPage.shapes.find {
                                        it.id == latestSelectedShapeId
                                    }
                                    val hitRadius = (24f / latestTotalScale.coerceAtLeast(0.25f))
                                    val hitHandle = currentSelected?.let {
                                        ShapeGeometry.hitTestHandle(it, pagePos.x, pagePos.y, hitRadius)
                                    }

                                    if (currentSelected != null && hitHandle != null) {
                                        mode = GestureMode.SHAPE_HANDLE_DRAG
                                        activeEditingShape = currentSelected
                                        activeHandleKind = hitHandle.kind
                                        liveModifiedShape = currentSelected
                                    } else {
                                        val hitShape = latestPage.shapes.lastOrNull { shape ->
                                            ShapeGeometry.hitTestShape(shape, pagePos.x, pagePos.y, tolerance = 14f)
                                        }
                                        if (hitShape != null) {
                                            onSelectShape(hitShape.id)
                                            mode = GestureMode.SHAPE_MOVE
                                            activeEditingShape = hitShape
                                            dragStartPagePos = pagePos
                                            liveModifiedShape = hitShape
                                        } else {
                                            onSelectShape(null)
                                            if (pagePos.x in -30f..(latestPage.width + 30f) &&
                                                pagePos.y in -30f..(latestPage.height + 30f)
                                            ) {
                                                mode = GestureMode.SHAPE_CREATE
                                                val sx = pagePos.x.coerceIn(0f, latestPage.width)
                                                val sy = pagePos.y.coerceIn(0f, latestPage.height)
                                                shapeOrigin = Offset(sx, sy)
                                                draftShape = ShapeAnnotation(
                                                    id = UUID.randomUUID().toString(),
                                                    type = latestShapeType,
                                                    startX = sx,
                                                    startY = sy,
                                                    endX = sx,
                                                    endY = sy,
                                                    strokeColorArgb = latestColor,
                                                    fillColorArgb = if (latestShapeFill) latestColor else null,
                                                    strokeWidth = latestWidth,
                                                    lineStyle = latestPenSettings.lineStyle
                                                )
                                            }
                                        }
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
                                DrawingTool.PENCIL,
                                DrawingTool.HIGHLIGHTER -> {
                                    if (pagePos.x in -30f..(latestPage.width + 30f) &&
                                        pagePos.y in -30f..(latestPage.height + 30f)
                                    ) {
                                        mode = GestureMode.DRAWING
                                        drawingToolInGesture = effectiveTool
                                        hasSnappedInGesture = false
                                        liveSnappedShape = null
                                        val clampedX = pagePos.x.coerceIn(0f, latestPage.width)
                                        val clampedY = pagePos.y.coerceIn(0f, latestPage.height)
                                        holdAnchor = Offset(clampedX, clampedY)
                                        lastSignificantMoveMs = System.currentTimeMillis()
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
                                            lineStyle = latestPenSettings.lineStyle,
                                            points = activePoints.toList()
                                        )
                                        activeStrokeVersion++
                                    }
                                }
                            }
                            change.consume()
                        } else {
                            // Continue current gesture
                            when (mode) {
                                GestureMode.PANNING -> {
                                    val delta = screenPos - lastPanScreenPos
                                    userPan += delta
                                    lastPanScreenPos = screenPos
                                }

                                GestureMode.DRAWING -> {
                                    val clampedX = pagePos.x.coerceIn(0f, latestPage.width)
                                    val clampedY = pagePos.y.coerceIn(0f, latestPage.height)
                                    val pressure = if (isStylus) {
                                        change.pressure.coerceIn(0.08f, 1f)
                                    } else {
                                        0.55f
                                    }

                                    // Update hold timer whenever pointer moves significantly
                                    val distFromAnchor = hypot(
                                        (clampedX - holdAnchor.x).toDouble(),
                                        (clampedY - holdAnchor.y).toDouble()
                                    ).toFloat()
                                    if (distFromAnchor > 8f) {
                                        holdAnchor = Offset(clampedX, clampedY)
                                        lastSignificantMoveMs = System.currentTimeMillis()
                                    }

                                    val snapped = liveSnappedShape
                                    if (snapped != null) {
                                        if (snapped.isLinear && abs(snapped.controlParam - 0.5f) <= 0.02f) {
                                            val (endX, endY) = snapAxisPoint(
                                                snapped.startX,
                                                snapped.startY,
                                                clampedX,
                                                clampedY,
                                                7.0
                                            )
                                            liveSnappedShape = snapped.copy(endX = endX, endY = endY)
                                            activeStrokeVersion++
                                        }
                                    } else if (drawingToolInGesture == DrawingTool.HIGHLIGHTER &&
                                        latestPenSettings.highlighterLineMode == HighlighterLineMode.ALWAYS_STRAIGHT
                                    ) {
                                        val first = activePoints.first()
                                        val (sx, sy) = snapAxisPoint(first.x, first.y, clampedX, clampedY, 8.0)
                                        val endPt = StrokePoint(sx, sy, pressure, change.uptimeMillis)
                                        activePoints = mutableListOf(first, endPt)
                                        activeStroke = activeStroke?.copy(points = activePoints.toList())
                                        activeStrokeVersion++
                                    } else {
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
                                            val stabilized = StrokeStabilizer.stabilizePoint(
                                                previous = lastPt,
                                                rawX = clampedX,
                                                rawY = clampedY,
                                                pressure = pressure,
                                                timestamp = change.uptimeMillis,
                                                stabilization = latestPenSettings.stabilization
                                            )
                                            activePoints.add(stabilized)
                                            activeStroke = activeStroke?.copy(points = activePoints.toList())
                                            activeStrokeVersion++
                                        }
                                    }
                                }

                                GestureMode.SHAPE_CREATE -> {
                                    val cx = pagePos.x.coerceIn(0f, latestPage.width)
                                    val cy = pagePos.y.coerceIn(0f, latestPage.height)
                                    val currentDraft = draftShape
                                    if (currentDraft != null) {
                                        draftShape = if (currentDraft.isLinear) {
                                            val (ex, ey) = snapAxisPoint(shapeOrigin.x, shapeOrigin.y, cx, cy, 5.0)
                                            currentDraft.copy(
                                                startX = shapeOrigin.x,
                                                startY = shapeOrigin.y,
                                                endX = ex,
                                                endY = ey
                                            )
                                        } else {
                                            currentDraft.copy(
                                                startX = min(shapeOrigin.x, cx),
                                                startY = min(shapeOrigin.y, cy),
                                                endX = max(shapeOrigin.x, cx),
                                                endY = max(shapeOrigin.y, cy)
                                            )
                                        }
                                    }
                                }

                                GestureMode.SHAPE_HANDLE_DRAG -> {
                                    val baseShape = activeEditingShape
                                    val kind = activeHandleKind
                                    if (baseShape != null && kind != null) {
                                        val cx = pagePos.x.coerceIn(0f, latestPage.width)
                                        val cy = pagePos.y.coerceIn(0f, latestPage.height)
                                        liveModifiedShape = ShapeGeometry.applyHandleDrag(baseShape, kind, cx, cy)
                                    }
                                }

                                GestureMode.SHAPE_MOVE -> {
                                    val baseShape = activeEditingShape
                                    if (baseShape != null) {
                                        val dx = pagePos.x - dragStartPagePos.x
                                        val dy = pagePos.y - dragStartPagePos.y
                                        liveModifiedShape = ShapeGeometry.translateShape(baseShape, dx, dy)
                                    }
                                }

                                GestureMode.AI_REGION_DRAG -> {
                                    val cx = pagePos.x.coerceIn(0f, latestPage.width)
                                    val cy = pagePos.y.coerceIn(0f, latestPage.height)
                                    draftAiRect = PageRegionRect(
                                        left = min(aiDragOrigin.x, cx),
                                        top = min(aiDragOrigin.y, cy),
                                        right = max(aiDragOrigin.x, cx),
                                        bottom = max(aiDragOrigin.y, cy)
                                    )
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
        val liveSnapped = liveSnappedShape
        val activeModifiedShape = liveModifiedShape
        val activeDraftShape = draftShape
        val activeAiBox = draftAiRect ?: aiHighlightRegion

        Canvas(modifier = Modifier.fillMaxSize()) {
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

                // Paper background: Imported PDF page or Paper template
                val pdfImg = pdfImageBitmap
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

                // Committed shapes (substituting liveModifiedShape while user is dragging handles)
                val renderedShapes = if (activeModifiedShape != null) {
                    page.shapes.map { s -> if (s.id == activeModifiedShape.id) activeModifiedShape else s }
                } else {
                    page.shapes
                }
                ShapeRenderer.drawComposeShapes(this, renderedShapes)

                // Live in-progress stroke / snapped hold shape / dragged new shape
                if (liveStroke != null) {
                    StrokeRenderer.drawSingleComposeStroke(this, liveStroke)
                }
                if (liveSnapped != null) {
                    ShapeRenderer.drawComposeShape(this, liveSnapped)
                }
                if (activeDraftShape != null) {
                    ShapeRenderer.drawComposeShape(this, activeDraftShape)
                }

                // Text annotations
                StrokeRenderer.drawComposeTextAnnotations(this, page.textAnnotations)

                // Selected shape resize & orange control handles
                val selectedShapeToHighlight = activeModifiedShape
                    ?: page.shapes.find { it.id == selectedShapeId }
                if (selectedShapeToHighlight != null) {
                    ShapeRenderer.drawComposeSelectionHandles(
                        scope = this,
                        shape = selectedShapeToHighlight,
                        invScale = 1f / userScale.coerceAtLeast(0.25f)
                    )
                }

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

                // Glowing Ask Gemini highlight box
                if (activeAiBox != null && activeAiBox.width > 4f && activeAiBox.height > 4f) {
                    drawRoundRect(
                        color = Color(0xFFE67E22).copy(alpha = 0.14f),
                        topLeft = Offset(activeAiBox.left, activeAiBox.top),
                        size = Size(activeAiBox.width, activeAiBox.height),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                    drawRoundRect(
                        color = Color(0xFFD35400),
                        topLeft = Offset(activeAiBox.left, activeAiBox.top),
                        size = Size(activeAiBox.width, activeAiBox.height),
                        cornerRadius = CornerRadius(12f, 12f),
                        style = ComposeStroke(
                            width = 2.8f / userScale,
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(12f / userScale, 7f / userScale)
                            )
                        )
                    )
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

private fun snapAxisPoint(
    sx: Float,
    sy: Float,
    ex: Float,
    ey: Float,
    toleranceDeg: Double
): Pair<Float, Float> {
    val dx = (ex - sx).toDouble()
    val dy = (ey - sy).toDouble()
    if (hypot(dx, dy) < 12.0) return ex to ey
    val angleDeg = abs(atan2(dy, dx) * 180.0 / PI)
    return when {
        angleDeg <= toleranceDeg || abs(angleDeg - 180.0) <= toleranceDeg -> ex to sy
        abs(angleDeg - 90.0) <= toleranceDeg -> sx to ey
        else -> ex to ey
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
    SHAPE_CREATE,
    SHAPE_MOVE,
    SHAPE_HANDLE_DRAG,
    AI_REGION_DRAG,
    TEXT_TAP
}
