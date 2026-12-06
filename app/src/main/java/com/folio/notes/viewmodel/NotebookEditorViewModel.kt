package com.folio.notes.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.folio.notes.canvas.HitTester
import com.folio.notes.canvas.ShapeGeometry
import com.folio.notes.data.NotebookRepository
import com.folio.notes.model.DEFAULT_PAGE_HEIGHT
import com.folio.notes.model.DEFAULT_PAGE_WIDTH
import com.folio.notes.model.DrawingTool
import com.folio.notes.model.InkPalettes
import com.folio.notes.model.LineStyle
import com.folio.notes.model.NotePage
import com.folio.notes.model.Notebook
import com.folio.notes.model.PageScrollMode
import com.folio.notes.model.PaperTemplate
import com.folio.notes.model.PaperTone
import com.folio.notes.model.PenSettings
import com.folio.notes.model.ShapeAnnotation
import com.folio.notes.model.ShapeType
import com.folio.notes.model.Stroke
import com.folio.notes.model.StrokePoint
import com.folio.notes.model.TextAnnotation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

private const val MAX_HISTORY_PER_PAGE = 60

data class PageHistory(
    val undoStack: List<NotePage> = emptyList(),
    val redoStack: List<NotePage> = emptyList()
)

data class EditorUiState(
    val notebook: Notebook? = null,
    val currentPageIndex: Int = 0,
    val activeTool: DrawingTool = DrawingTool.FOUNTAIN_PEN,
    val penColorArgb: Long = InkPalettes.penColors.first(),
    val highlighterColorArgb: Long = InkPalettes.highlighterColors.first(),
    val penWidth: Float = 4.5f,
    val highlighterWidth: Float = 28f,
    val eraserRadius: Float = 22f,
    val penWidthPresets: List<Float> = listOf(2.5f, 4.5f, 8.5f),
    val highlighterWidthPresets: List<Float> = listOf(18f, 28f, 42f),
    val penSettings: PenSettings = PenSettings(),
    val activeShapeType: ShapeType = ShapeType.RECTANGLE,
    val shapeFillEnabled: Boolean = false,
    val selectedShapeId: String? = null,
    val stylusOnlyMode: Boolean = false,
    val pageScrollMode: PageScrollMode = PageScrollMode.SINGLE_PAGE,
    val scrollToPageSignal: Int = 0,
    val selectedStrokeIds: Set<String> = emptySet(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val zoomPercent: Int = 100,
    val statusBanner: String? = null
) {
    val currentPage: NotePage?
        get() = notebook?.pages?.getOrNull(currentPageIndex)

    val selectedShape: ShapeAnnotation?
        get() = currentPage?.shapes?.find { it.id == selectedShapeId }

    val activeColorArgb: Long
        get() = if (activeTool == DrawingTool.HIGHLIGHTER) highlighterColorArgb else penColorArgb

    val activeStrokeWidth: Float
        get() = when (activeTool) {
            DrawingTool.HIGHLIGHTER -> highlighterWidth
            DrawingTool.STROKE_ERASER, DrawingTool.PRECISION_ERASER -> eraserRadius
            else -> penWidth
        }
}

class NotebookEditorViewModel(
    private val notebookId: String,
    private val repository: NotebookRepository
) : ViewModel() {

    private val pageHistories = mutableMapOf<String, PageHistory>()

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    init {
        val snapshot = repository.libraryState.value
        val nb = snapshot.notebooks.find { it.id == notebookId }
        _uiState.value = EditorUiState(
            notebook = nb,
            currentPageIndex = 0,
            stylusOnlyMode = snapshot.stylusOnlyMode,
            pageScrollMode = snapshot.pageScrollMode,
            penSettings = snapshot.penSettings
        )
    }

    fun selectTool(tool: DrawingTool) {
        _uiState.update { state ->
            val keepStrokeSelection = tool == DrawingTool.LASSO
            val keepShapeSelection = tool == DrawingTool.SHAPES
            state.copy(
                activeTool = tool,
                selectedStrokeIds = if (keepStrokeSelection) state.selectedStrokeIds else emptySet(),
                selectedShapeId = if (keepShapeSelection) state.selectedShapeId else null
            )
        }
    }

    fun selectColor(colorArgb: Long) {
        _uiState.update { state ->
            when (state.activeTool) {
                DrawingTool.HIGHLIGHTER -> state.copy(highlighterColorArgb = colorArgb)
                else -> state.copy(penColorArgb = colorArgb)
            }
        }
    }

    fun setStrokeWidth(width: Float) {
        _uiState.update { state ->
            when (state.activeTool) {
                DrawingTool.HIGHLIGHTER -> state.copy(highlighterWidth = width.coerceIn(10f, 64f))
                DrawingTool.STROKE_ERASER, DrawingTool.PRECISION_ERASER ->
                    state.copy(eraserRadius = width.coerceIn(8f, 60f))
                else -> state.copy(penWidth = width.coerceIn(1.2f, 24f))
            }
        }
    }

    fun updatePenSettings(transform: (PenSettings) -> PenSettings) {
        val next = transform(_uiState.value.penSettings)
        _uiState.update { it.copy(penSettings = next) }
        viewModelScope.launch {
            repository.setPenSettings(next)
        }
    }

    fun selectShapeType(type: ShapeType) {
        _uiState.update {
            it.copy(
                activeTool = DrawingTool.SHAPES,
                activeShapeType = type,
                selectedStrokeIds = emptySet(),
                selectedShapeId = null
            )
        }
    }

    fun toggleShapeFill() {
        val nextFill = !_uiState.value.shapeFillEnabled
        val selectedId = _uiState.value.selectedShapeId
        _uiState.update { it.copy(shapeFillEnabled = nextFill) }
        if (selectedId != null) {
            val shape = _uiState.value.selectedShape ?: return
            val updated = shape.copy(
                fillColorArgb = if (nextFill) shape.strokeColorArgb else null
            )
            updateShape(updated, recordUndo = true)
        }
    }

    fun toggleStylusOnlyMode() {
        val next = !_uiState.value.stylusOnlyMode
        _uiState.update { it.copy(stylusOnlyMode = next) }
        viewModelScope.launch {
            repository.setStylusOnlyMode(next)
        }
    }

    fun togglePageScrollMode() {
        val next = if (_uiState.value.pageScrollMode == PageScrollMode.SINGLE_PAGE) {
            PageScrollMode.VERTICAL_SCROLL
        } else {
            PageScrollMode.SINGLE_PAGE
        }
        setPageScrollMode(next)
    }

    fun setPageScrollMode(mode: PageScrollMode) {
        _uiState.update {
            it.copy(
                pageScrollMode = mode,
                scrollToPageSignal = it.scrollToPageSignal + 1,
                statusBanner = "Switched to ${mode.displayName}"
            )
        }
        viewModelScope.launch {
            repository.setPageScrollMode(mode)
        }
    }

    fun updateZoomPercent(percent: Int) {
        _uiState.update { it.copy(zoomPercent = percent.coerceIn(50, 400)) }
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun showStatusBanner(message: String) {
        _uiState.update { it.copy(statusBanner = message) }
    }

    fun commitStroke(stroke: Stroke) {
        if (stroke.points.isEmpty()) return
        mutateCurrentPage(recordUndo = true) { page ->
            page.copy(strokes = page.strokes + stroke)
        }
    }

    fun commitShape(shape: ShapeAnnotation, selectAfterCommit: Boolean = true) {
        mutateCurrentPage(recordUndo = true) { page ->
            page.copy(shapes = page.shapes + shape)
        }
        if (selectAfterCommit) {
            _uiState.update { it.copy(selectedShapeId = shape.id) }
        }
    }

    fun selectShape(shapeId: String?) {
        _uiState.update { it.copy(selectedShapeId = shapeId) }
    }

    fun updateShape(shape: ShapeAnnotation, recordUndo: Boolean) {
        mutateCurrentPage(recordUndo = recordUndo) { page ->
            page.copy(
                shapes = page.shapes.map { existing ->
                    if (existing.id == shape.id) shape else existing
                }
            )
        }
    }

    fun recolorSelectedShape(colorArgb: Long) {
        val shape = _uiState.value.selectedShape ?: return
        val updated = shape.copy(
            strokeColorArgb = colorArgb,
            fillColorArgb = if (shape.fillColorArgb != null) colorArgb else null
        )
        updateShape(updated, recordUndo = true)
    }

    fun setSelectedShapeLineStyle(style: LineStyle) {
        val shape = _uiState.value.selectedShape ?: return
        updateShape(shape.copy(lineStyle = style), recordUndo = true)
    }

    fun toggleSelectedShapeFill() {
        val shape = _uiState.value.selectedShape ?: return
        val nextFill = if (shape.fillColorArgb == null) shape.strokeColorArgb else null
        _uiState.update { it.copy(shapeFillEnabled = nextFill != null) }
        updateShape(shape.copy(fillColorArgb = nextFill), recordUndo = true)
    }

    fun duplicateSelectedShape() {
        val shape = _uiState.value.selectedShape ?: return
        val duplicated = ShapeGeometry.translateShape(shape, 36f, 36f)
            .copy(id = UUID.randomUUID().toString())
        commitShape(duplicated, selectAfterCommit = true)
    }

    fun deleteSelectedShape() {
        val selectedId = _uiState.value.selectedShapeId ?: return
        mutateCurrentPage(recordUndo = true) { page ->
            page.copy(shapes = page.shapes.filterNot { it.id == selectedId })
        }
        _uiState.update { it.copy(selectedShapeId = null) }
    }

    fun eraseAt(x: Float, y: Float, precisionMode: Boolean, recordUndoIfFirst: Boolean): Boolean {
        val page = _uiState.value.currentPage ?: return false
        val radius = _uiState.value.eraserRadius

        val newStrokes = if (precisionMode) {
            var changed = false
            val rebuilt = buildList {
                for (stroke in page.strokes) {
                    val split = HitTester.splitStrokeByEraser(stroke, x, y, radius)
                    if (split.size != 1 || split[0] !== stroke) {
                        changed = true
                    }
                    addAll(split)
                }
            }
            if (!changed) return false
            rebuilt
        } else {
            val filtered = page.strokes.filterNot { HitTester.hitTestStroke(it, x, y, radius) }
            val filteredShapes = page.shapes.filterNot { ShapeGeometry.hitTestShape(it, x, y, radius) }
            if (filtered.size == page.strokes.size && filteredShapes.size == page.shapes.size) {
                return false
            }
            mutateCurrentPage(recordUndo = recordUndoIfFirst) { current ->
                current.copy(strokes = filtered, shapes = filteredShapes)
            }
            return true
        }

        mutateCurrentPage(recordUndo = recordUndoIfFirst) { current ->
            current.copy(strokes = newStrokes)
        }
        return true
    }

    fun eraseByScribble(scribblePoints: List<StrokePoint>): Boolean {
        val page = _uiState.value.currentPage ?: return false
        if (scribblePoints.isEmpty()) return false

        val survivingStrokes = page.strokes.filterNot { stroke ->
            scribblePoints.any { pt -> HitTester.hitTestStroke(stroke, pt.x, pt.y, 16f) }
        }
        val survivingShapes = page.shapes.filterNot { shape ->
            ShapeGeometry.hitTestShapeByStroke(shape, scribblePoints)
        }

        val removedCount = (page.strokes.size - survivingStrokes.size) +
            (page.shapes.size - survivingShapes.size)
        if (removedCount <= 0) return false

        mutateCurrentPage(recordUndo = true) { current ->
            current.copy(strokes = survivingStrokes, shapes = survivingShapes)
        }
        _uiState.update {
            it.copy(statusBanner = "Scribble erased $removedCount ${if (removedCount == 1) "item" else "items"}")
        }
        return true
    }

    fun selectStrokesWithLasso(polygon: List<StrokePoint>) {
        val page = _uiState.value.currentPage ?: return
        val selected = HitTester.selectStrokesInLasso(page.strokes, polygon)
        _uiState.update { it.copy(selectedStrokeIds = selected) }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedStrokeIds = emptySet(), selectedShapeId = null) }
    }

    fun translateSelectedStrokes(dx: Float, dy: Float) {
        val selected = _uiState.value.selectedStrokeIds
        if (selected.isEmpty() || (dx == 0f && dy == 0f)) return
        mutateCurrentPage(recordUndo = true) { page ->
            page.copy(
                strokes = page.strokes.map { stroke ->
                    if (stroke.id in selected) HitTester.translateStroke(stroke, dx, dy) else stroke
                }
            )
        }
    }

    fun recolorSelectedStrokes(colorArgb: Long) {
        val selected = _uiState.value.selectedStrokeIds
        if (selected.isEmpty()) return
        mutateCurrentPage(recordUndo = true) { page ->
            page.copy(
                strokes = page.strokes.map { stroke ->
                    if (stroke.id in selected) stroke.copy(colorArgb = colorArgb) else stroke
                }
            )
        }
    }

    fun deleteSelectedStrokes() {
        val selected = _uiState.value.selectedStrokeIds
        if (selected.isEmpty()) return
        mutateCurrentPage(recordUndo = true) { page ->
            page.copy(strokes = page.strokes.filterNot { it.id in selected })
        }
        _uiState.update { it.copy(selectedStrokeIds = emptySet()) }
    }

    fun addTextAnnotation(x: Float, y: Float, text: String, fontSize: Float = 26f) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val color = _uiState.value.penColorArgb
        mutateCurrentPage(recordUndo = true) { page ->
            page.copy(
                textAnnotations = page.textAnnotations + TextAnnotation(
                    id = UUID.randomUUID().toString(),
                    x = x,
                    y = y,
                    text = clean,
                    fontSize = fontSize,
                    colorArgb = color
                )
            )
        }
    }

    fun deleteTextAnnotation(annotationId: String) {
        mutateCurrentPage(recordUndo = true) { page ->
            page.copy(textAnnotations = page.textAnnotations.filterNot { it.id == annotationId })
        }
    }

    fun clearCurrentPage() {
        val page = _uiState.value.currentPage ?: return
        if (page.strokes.isEmpty() && page.shapes.isEmpty() && page.textAnnotations.isEmpty()) return
        mutateCurrentPage(recordUndo = true) { current ->
            current.copy(strokes = emptyList(), shapes = emptyList(), textAnnotations = emptyList())
        }
        _uiState.update { it.copy(selectedStrokeIds = emptySet(), selectedShapeId = null) }
    }

    fun undo() {
        val nb = _uiState.value.notebook ?: return
        val pageIndex = _uiState.value.currentPageIndex
        val currentPage = nb.pages.getOrNull(pageIndex) ?: return
        val history = pageHistories[currentPage.id] ?: return
        if (history.undoStack.isEmpty()) return

        val previousPage = history.undoStack.last()
        val nextHistory = PageHistory(
            undoStack = history.undoStack.dropLast(1),
            redoStack = (history.redoStack + currentPage).takeLast(MAX_HISTORY_PER_PAGE)
        )
        pageHistories[currentPage.id] = nextHistory

        val updatedPages = nb.pages.toMutableList().apply { this[pageIndex] = previousPage }
        val updatedNb = nb.copy(pages = updatedPages)
        applyNotebookUpdate(updatedNb, pageIndex, clearSelection = true)
    }

    fun redo() {
        val nb = _uiState.value.notebook ?: return
        val pageIndex = _uiState.value.currentPageIndex
        val currentPage = nb.pages.getOrNull(pageIndex) ?: return
        val history = pageHistories[currentPage.id] ?: return
        if (history.redoStack.isEmpty()) return

        val restoredPage = history.redoStack.last()
        val nextHistory = PageHistory(
            undoStack = (history.undoStack + currentPage).takeLast(MAX_HISTORY_PER_PAGE),
            redoStack = history.redoStack.dropLast(1)
        )
        pageHistories[currentPage.id] = nextHistory

        val updatedPages = nb.pages.toMutableList().apply { this[pageIndex] = restoredPage }
        val updatedNb = nb.copy(pages = updatedPages)
        applyNotebookUpdate(updatedNb, pageIndex, clearSelection = true)
    }

    fun goToPage(index: Int) {
        val nb = _uiState.value.notebook ?: return
        val clamped = index.coerceIn(0, (nb.pages.size - 1).coerceAtLeast(0))
        val targetPage = nb.pages.getOrNull(clamped)
        val history = targetPage?.let { pageHistories[it.id] } ?: PageHistory()
        _uiState.update {
            it.copy(
                currentPageIndex = clamped,
                scrollToPageSignal = it.scrollToPageSignal + 1,
                selectedStrokeIds = emptySet(),
                selectedShapeId = null,
                canUndo = history.undoStack.isNotEmpty(),
                canRedo = history.redoStack.isNotEmpty()
            )
        }
    }

    /**
     * Updates active page index as the user scrolls or starts writing on another page
     * in Vertical Scroll mode without jumping the viewport.
     */
    fun setActivePageQuietly(index: Int) {
        val nb = _uiState.value.notebook ?: return
        val clamped = index.coerceIn(0, (nb.pages.size - 1).coerceAtLeast(0))
        if (clamped == _uiState.value.currentPageIndex) return
        val targetPage = nb.pages.getOrNull(clamped)
        val history = targetPage?.let { pageHistories[it.id] } ?: PageHistory()
        _uiState.update {
            it.copy(
                currentPageIndex = clamped,
                selectedStrokeIds = emptySet(),
                selectedShapeId = null,
                canUndo = history.undoStack.isNotEmpty(),
                canRedo = history.redoStack.isNotEmpty()
            )
        }
    }

    fun insertPageAt(
        index: Int,
        template: PaperTemplate? = null,
        paperTone: PaperTone? = null
    ) {
        val nb = _uiState.value.notebook ?: return
        val clampedIndex = index.coerceIn(0, nb.pages.size)
        val referencePage = nb.pages.getOrNull((clampedIndex - 1).coerceAtLeast(0))
            ?: _uiState.value.currentPage
        val newPage = NotePage(
            id = UUID.randomUUID().toString(),
            width = referencePage?.width ?: DEFAULT_PAGE_WIDTH,
            height = referencePage?.height ?: DEFAULT_PAGE_HEIGHT,
            template = template ?: referencePage?.template ?: nb.defaultTemplate,
            paperTone = paperTone ?: referencePage?.paperTone ?: nb.defaultPaperTone
        )
        val updatedPages = nb.pages.toMutableList().apply { add(clampedIndex, newPage) }
        applyNotebookUpdate(nb.copy(pages = updatedPages), clampedIndex, clearSelection = true)
        _uiState.update {
            it.copy(
                scrollToPageSignal = it.scrollToPageSignal + 1,
                statusBanner = "Inserted Page ${clampedIndex + 1}"
            )
        }
    }

    fun addPage(
        template: PaperTemplate? = null,
        paperTone: PaperTone? = null,
        insertAfterCurrent: Boolean = true
    ) {
        val nb = _uiState.value.notebook ?: return
        val insertIndex = if (insertAfterCurrent) {
            (_uiState.value.currentPageIndex + 1).coerceAtMost(nb.pages.size)
        } else {
            nb.pages.size
        }
        insertPageAt(insertIndex, template = template, paperTone = paperTone)
    }

    fun appendImportedPdfPages(pages: List<NotePage>) {
        if (pages.isEmpty()) return
        val nb = _uiState.value.notebook ?: return
        val insertIndex = (_uiState.value.currentPageIndex + 1).coerceAtMost(nb.pages.size)
        val updatedPages = nb.pages.toMutableList().apply {
            addAll(insertIndex, pages)
        }
        applyNotebookUpdate(nb.copy(pages = updatedPages), insertIndex, clearSelection = true)
        _uiState.update {
            it.copy(
                scrollToPageSignal = it.scrollToPageSignal + 1,
                statusBanner = "Imported ${pages.size} PDF ${if (pages.size == 1) "page" else "pages"}"
            )
        }
    }

    fun duplicatePage(pageIndex: Int) {
        val nb = _uiState.value.notebook ?: return
        val source = nb.pages.getOrNull(pageIndex) ?: return
        val duplicated = source.copy(
            id = UUID.randomUUID().toString(),
            strokes = source.strokes.map { it.copy(id = UUID.randomUUID().toString()) },
            shapes = source.shapes.map { it.copy(id = UUID.randomUUID().toString()) },
            textAnnotations = source.textAnnotations.map { it.copy(id = UUID.randomUUID().toString()) }
        )
        val insertIndex = pageIndex + 1
        val updatedPages = nb.pages.toMutableList().apply { add(insertIndex, duplicated) }
        applyNotebookUpdate(nb.copy(pages = updatedPages), insertIndex, clearSelection = true)
    }

    fun deletePage(pageIndex: Int) {
        val nb = _uiState.value.notebook ?: return
        if (nb.pages.size <= 1) {
            clearCurrentPage()
            return
        }
        val removed = nb.pages.getOrNull(pageIndex) ?: return
        pageHistories.remove(removed.id)
        val updatedPages = nb.pages.toMutableList().apply { removeAt(pageIndex) }
        val nextIndex = _uiState.value.currentPageIndex
            .let { idx -> if (pageIndex <= idx) (idx - 1).coerceAtLeast(0) else idx }
            .coerceAtMost(updatedPages.lastIndex)
        applyNotebookUpdate(nb.copy(pages = updatedPages), nextIndex, clearSelection = true)
    }

    fun movePage(fromIndex: Int, toIndex: Int) {
        val nb = _uiState.value.notebook ?: return
        if (fromIndex !in nb.pages.indices || toIndex !in nb.pages.indices || fromIndex == toIndex) return
        val updatedPages = nb.pages.toMutableList().apply {
            val item = removeAt(fromIndex)
            add(toIndex, item)
        }
        val currentIdx = _uiState.value.currentPageIndex
        val nextIdx = when {
            currentIdx == fromIndex -> toIndex
            fromIndex < currentIdx && toIndex >= currentIdx -> currentIdx - 1
            fromIndex > currentIdx && toIndex <= currentIdx -> currentIdx + 1
            else -> currentIdx
        }
        applyNotebookUpdate(nb.copy(pages = updatedPages), nextIdx, clearSelection = false)
    }

    fun updatePageTemplate(
        template: PaperTemplate,
        paperTone: PaperTone,
        applyToAllPages: Boolean = false
    ) {
        val nb = _uiState.value.notebook ?: return
        if (applyToAllPages) {
            val updatedPages = nb.pages.map { it.copy(template = template, paperTone = paperTone) }
            val updatedNb = nb.copy(
                defaultTemplate = template,
                defaultPaperTone = paperTone,
                pages = updatedPages
            )
            applyNotebookUpdate(updatedNb, _uiState.value.currentPageIndex, clearSelection = false)
        } else {
            mutateCurrentPage(recordUndo = true) { page ->
                page.copy(template = template, paperTone = paperTone)
            }
        }
    }

    fun toggleCurrentPageOrientation() {
        mutateCurrentPage(recordUndo = true) { page ->
            page.copy(width = page.height, height = page.width)
        }
    }

    fun renameNotebook(newTitle: String) {
        val clean = newTitle.trim()
        val nb = _uiState.value.notebook ?: return
        if (clean.isEmpty()) return
        applyNotebookUpdate(nb.copy(title = clean), _uiState.value.currentPageIndex, clearSelection = false)
    }

    private fun mutateCurrentPage(
        recordUndo: Boolean,
        transform: (NotePage) -> NotePage
    ) {
        val nb = _uiState.value.notebook ?: return
        val pageIndex = _uiState.value.currentPageIndex
        val currentPage = nb.pages.getOrNull(pageIndex) ?: return

        if (recordUndo) {
            val prevHistory = pageHistories[currentPage.id] ?: PageHistory()
            pageHistories[currentPage.id] = PageHistory(
                undoStack = (prevHistory.undoStack + currentPage).takeLast(MAX_HISTORY_PER_PAGE),
                redoStack = emptyList()
            )
        }

        val updatedPage = transform(currentPage)
        val updatedPages = nb.pages.toMutableList().apply { this[pageIndex] = updatedPage }
        val updatedNb = nb.copy(pages = updatedPages)
        applyNotebookUpdate(updatedNb, pageIndex, clearSelection = false)
    }

    private fun applyNotebookUpdate(
        updatedNotebook: Notebook,
        nextPageIndex: Int,
        clearSelection: Boolean
    ) {
        val page = updatedNotebook.pages.getOrNull(nextPageIndex)
        val history = page?.let { pageHistories[it.id] } ?: PageHistory()

        _uiState.update { state ->
            state.copy(
                notebook = updatedNotebook,
                currentPageIndex = nextPageIndex,
                selectedStrokeIds = if (clearSelection) emptySet() else state.selectedStrokeIds,
                selectedShapeId = if (clearSelection) null else state.selectedShapeId,
                canUndo = history.undoStack.isNotEmpty(),
                canRedo = history.redoStack.isNotEmpty()
            )
        }

        viewModelScope.launch {
            repository.updateNotebook(updatedNotebook)
        }
    }

    class Factory(
        private val notebookId: String,
        private val repository: NotebookRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NotebookEditorViewModel(notebookId, repository) as T
        }
    }
}
