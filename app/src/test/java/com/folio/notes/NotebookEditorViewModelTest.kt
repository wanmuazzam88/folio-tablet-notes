package com.folio.notes

import com.folio.notes.data.FileNotebookRepository
import com.folio.notes.model.DrawingTool
import com.folio.notes.model.LineStyle
import com.folio.notes.model.NotebookCover
import com.folio.notes.model.PaperTemplate
import com.folio.notes.model.PaperTone
import com.folio.notes.model.ShapeAnnotation
import com.folio.notes.model.ShapeType
import com.folio.notes.model.Stroke
import com.folio.notes.model.StrokePoint
import com.folio.notes.viewmodel.NotebookEditorViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class NotebookEditorViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun commitStrokeAndUndoRedoUpdatePageState() = runTest {
        val repo = FileNotebookRepository(
            File(tempFolder.root, "editor_test.json"),
            ioDispatcher = testDispatcher,
            seedIfMissing = false
        )
        repo.load()
        val nb = repo.createNotebook(
            title = "Math Notes",
            cover = NotebookCover.INDIGO,
            template = PaperTemplate.GRID,
            paperTone = PaperTone.WARM_IVORY,
            folderId = null
        )

        val vm = NotebookEditorViewModel(nb.id, repo)
        val stroke = Stroke(
            id = "s1",
            tool = DrawingTool.FOUNTAIN_PEN,
            points = listOf(StrokePoint(10f, 10f), StrokePoint(80f, 80f))
        )

        vm.commitStroke(stroke)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.currentPage?.strokes?.size)
        assertTrue(vm.uiState.value.canUndo)
        assertFalse(vm.uiState.value.canRedo)

        vm.undo()
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.currentPage?.strokes?.size)
        assertFalse(vm.uiState.value.canUndo)
        assertTrue(vm.uiState.value.canRedo)

        vm.redo()
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.currentPage?.strokes?.size)
    }

    @Test
    fun pageOperationsAddDuplicateMoveAndDeletePages() = runTest {
        val repo = FileNotebookRepository(
            File(tempFolder.root, "pages_test.json"),
            ioDispatcher = testDispatcher,
            seedIfMissing = false
        )
        repo.load()
        val nb = repo.createNotebook(
            title = "Multi-page",
            cover = NotebookCover.OCHRE,
            template = PaperTemplate.RULED,
            paperTone = PaperTone.WARM_IVORY,
            folderId = null
        )

        val vm = NotebookEditorViewModel(nb.id, repo)
        assertEquals(1, vm.uiState.value.notebook?.pages?.size)

        vm.addPage(template = PaperTemplate.CORNELL)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.notebook?.pages?.size)
        assertEquals(1, vm.uiState.value.currentPageIndex)
        assertEquals(PaperTemplate.CORNELL, vm.uiState.value.currentPage?.template)

        vm.movePage(1, 0)
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.currentPageIndex)
        assertEquals(PaperTemplate.CORNELL, vm.uiState.value.notebook?.pages?.first()?.template)

        vm.deletePage(0)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.notebook?.pages?.size)
        assertEquals(PaperTemplate.RULED, vm.uiState.value.currentPage?.template)
    }

    @Test
    fun lassoSelectMoveAndRecolorStrokes() = runTest {
        val repo = FileNotebookRepository(
            File(tempFolder.root, "lasso_test.json"),
            ioDispatcher = testDispatcher,
            seedIfMissing = false
        )
        repo.load()
        val nb = repo.createNotebook(
            title = "Sketches",
            cover = NotebookCover.LINEN,
            template = PaperTemplate.BLANK,
            paperTone = PaperTone.WARM_IVORY,
            folderId = null
        )

        val vm = NotebookEditorViewModel(nb.id, repo)
        vm.commitStroke(
            Stroke(
                id = "s1",
                colorArgb = 0xFF2C2621,
                points = listOf(StrokePoint(50f, 50f), StrokePoint(70f, 70f))
            )
        )
        advanceUntilIdle()

        vm.selectStrokesWithLasso(
            listOf(
                StrokePoint(0f, 0f),
                StrokePoint(100f, 0f),
                StrokePoint(100f, 100f),
                StrokePoint(0f, 100f)
            )
        )
        assertEquals(setOf("s1"), vm.uiState.value.selectedStrokeIds)

        vm.translateSelectedStrokes(dx = 25f, dy = 10f)
        vm.recolorSelectedStrokes(0xFFB5623E)
        advanceUntilIdle()

        val updated = vm.uiState.value.currentPage!!.strokes.first()
        assertEquals(75f, updated.points.first().x, 0.001f)
        assertEquals(60f, updated.points.first().y, 0.001f)
        assertEquals(0xFFB5623E, updated.colorArgb)
    }

    @Test
    fun shapesAndScribbleToEraseSupportUndoRedoAndPenSettingsPersist() = runTest {
        val repo = FileNotebookRepository(
            File(tempFolder.root, "shapes_vm_test.json"),
            ioDispatcher = testDispatcher,
            seedIfMissing = false
        )
        repo.load()
        val nb = repo.createNotebook(
            title = "Geometry",
            cover = NotebookCover.SAGE,
            template = PaperTemplate.GRID,
            paperTone = PaperTone.WARM_IVORY,
            folderId = null
        )

        val vm = NotebookEditorViewModel(nb.id, repo)
        vm.updatePenSettings { it.copy(stabilization = 0.8f, lineStyle = LineStyle.DASHED) }
        advanceUntilIdle()
        assertEquals(0.8f, repo.libraryState.value.penSettings.stabilization, 0.001f)
        assertEquals(LineStyle.DASHED, repo.libraryState.value.penSettings.lineStyle)

        val cube = ShapeAnnotation(
            id = "shape-cube",
            type = ShapeType.CUBE,
            startX = 100f,
            startY = 100f,
            endX = 240f,
            endY = 240f
        )
        vm.commitShape(cube)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.currentPage?.shapes?.size)
        assertEquals("shape-cube", vm.uiState.value.selectedShapeId)

        val erased = vm.eraseByScribble(listOf(StrokePoint(160f, 160f), StrokePoint(190f, 180f)))
        advanceUntilIdle()
        assertTrue(erased)
        assertEquals(0, vm.uiState.value.currentPage?.shapes?.size)

        vm.undo()
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.currentPage?.shapes?.size)
    }
}
