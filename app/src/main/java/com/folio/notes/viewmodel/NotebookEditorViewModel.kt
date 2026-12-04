package com.folio.notes.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.folio.notes.canvas.HitTester
import com.folio.notes.data.NotebookRepository
import com.folio.notes.model.DEFAULT_PAGE_HEIGHT
import com.folio.notes.model.DEFAULT_PAGE_WIDTH
import com.folio.notes.model.DrawingTool
import com.folio.notes.model.InkPalettes
import com.folio.notes.model.NotePage
import com.folio.notes.model.Notebook
import com.folio.notes.model.PaperTemplate
import com.folio.notes.model.PaperTone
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
    val stylusOnlyMode: Boolean = false,
    val selectedStrokeIds: Set<String> = emptySet(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val zoomPercent: Int = 100
) {
    val currentPage: NotePage?
        get() = notebook?.pages?.getOrNull(currentPageIndex)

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
            stylusOnlyMode = snapshot.stylusOnlyMode
        )
    }

    fun selectTool(tool: DrawingTool) {
        _uiState.update { state ->
            val keepSelection = tool == DrawingTool.LASSO
            state.copy(
                activeTool = tool,
                selectedStrokeIds = if (keepSelection) state.selectedStrokeIds else emptySet()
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

    fun toggleStylusOnlyMode() {
        val next = !_uiState.value.stylusOnlyMode
        _uiState.update { it.copy(stylusOnlyMode = next) }
        viewModelScope.launch {
            repository.setStylusOnlyMode(next)
        }
    }

    fun updateZoomPercent(percent: Int) {
        _uiState.update { it.copy(zoomPercent = percent.coerceIn(50, 400)) }
    }

    fun commitStroke(stroke: Stroke) {
        if (stroke.points.isEmpty()) return
        mutateCurrentPage(recordUndo = true) { page ->
            page.copy(strokes = page.strokes + stroke)
        }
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
            if (filtered.size == page.strokes.size) return false
            filtered
        }

        mutateCurrentPage(recordUndo = recordUndoIfFirst) { current ->
            current.copy(strokes = newStrokes)
        }
        return true
    }

    fun selectStrokesWithLasso(polygon: List<StrokePoint>) {
        val page = _uiState.value.currentPage ?: return
        val selected = HitTester.selectStrokesInLasso(page.strokes, polygon)
        _uiState.update { it.copy(selectedStrokeIds = selected) }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedStrokeIds = emptySet()) }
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
        if (page.strokes.isEmpty() && page.textAnnotations.isEmpty()) return
        mutateCurrentPage(recordUndo = true) { current ->
            current.copy(strokes = emptyList(), textAnnotations = emptyList())
        }
        _uiState.update { it.copy(selectedStrokeIds = emptySet()) }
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
                selectedStrokeIds = emptySet(),
                canUndo = history.undoStack.isNotEmpty(),
                canRedo = history.redoStack.isNotEmpty()
            )
        }
    }

    fun addPage(
        template: PaperTemplate? = null,
        paperTone: PaperTone? = null,
        insertAfterCurrent: Boolean = true
    ) {
        val nb = _uiState.value.notebook ?: return
        val current = _uiState.value.currentPage
        val newPage = NotePage(
            id = UUID.randomUUID().toString(),
            width = current?.width ?: DEFAULT_PAGE_WIDTH,
            height = current?.height ?: DEFAULT_PAGE_HEIGHT,
            template = template ?: current?.template ?: nb.defaultTemplate,
            paperTone = paperTone ?: current?.paperTone ?: nb.defaultPaperTone
        )
        val insertIndex = if (insertAfterCurrent) {
            (_uiState.value.currentPageIndex + 1).coerceAtMost(nb.pages.size)
        } else {
            nb.pages.size
        }
        val updatedPages = nb.pages.toMutableList().apply { add(insertIndex, newPage) }
        applyNotebookUpdate(nb.copy(pages = updatedPages), insertIndex, clearSelection = true)
    }

    fun duplicatePage(pageIndex: Int) {
        val nb = _uiState.value.notebook ?: return
        val source = nb.pages.getOrNull(pageIndex) ?: return
        val duplicated = source.copy(
            id = UUID.randomUUID().toString(),
            strokes = source.strokes.map { it.copy(id = UUID.randomUUID().toString()) },
            textAnnotations = source.textAnnotations.map { it.copy(id = UUID.randomUUID().toString()) }
        )
        val insertIndex = pageIndex + 1
        val updatedPages = nb.pages.toMutableList().apply { add(insertIndex, duplicated) }
        applyNotebookUpdate(nb.copy(pages = updatedPages), insertIndex, clearSelection = true)
    }

    fun deletePage(pageIndex: Int) {
        val nb = _uiState.value.notebook ?: return
        if (nb.pages.size <= 1) {
            // Reset single remaining page instead of deleting the notebook's only page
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
