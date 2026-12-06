package com.folio.notes

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.folio.notes.ai.GeminiChatTurn
import com.folio.notes.ai.GeminiSettings
import com.folio.notes.ai.InMemoryGeminiSettingsStore
import com.folio.notes.ai.PageRegionCapture
import com.folio.notes.ai.PageRegionRect
import com.folio.notes.data.FileNotebookRepository
import com.folio.notes.data.SampleNotebookFactory
import com.folio.notes.model.AppThemeMode
import com.folio.notes.model.DrawingTool
import com.folio.notes.model.LineStyle
import com.folio.notes.model.NotebookCover
import com.folio.notes.model.PageScrollMode
import com.folio.notes.model.PaperTemplate
import com.folio.notes.model.PaperTone
import com.folio.notes.model.ShapeAnnotation
import com.folio.notes.model.ShapeType
import com.folio.notes.model.Stroke
import com.folio.notes.model.StrokePoint
import com.folio.notes.ui.editor.AiPanelPreviewState
import com.folio.notes.ui.editor.ExportPdfDialog
import com.folio.notes.ui.editor.NotebookEditorScreen
import com.folio.notes.ui.editor.PageOverviewDialog
import com.folio.notes.ui.editor.ShapePickerDialog
import com.folio.notes.ui.editor.TemplatePickerDialog
import com.folio.notes.ui.library.CreateNotebookDialog
import com.folio.notes.ui.library.LibraryScreen
import com.folio.notes.ui.theme.FolioTheme
import com.folio.notes.viewmodel.LibraryViewModel
import com.folio.notes.viewmodel.NotebookEditorViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-mdpi")
class FeatureScreenshotsTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val outputDir: File
        get() = File(
            System.getProperty("folio.screenshot.dir")
                ?: "/home/antigravity/.gemini/jetski/brain/v1/default/jetski_remote_agents_3p_devbox/108f2b33-bdda-4806-b826-f0ef79be1b15/screenshots"
        ).apply { mkdirs() }

    private fun captureWindow(filename: String) {
        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()

        val bitmap = Bitmap.createBitmap(1280, 800, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        composeRule.runOnUiThread {
            val decorView = composeRule.activity.window.decorView
            decorView.measure(
                View.MeasureSpec.makeMeasureSpec(1280, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY)
            )
            decorView.layout(0, 0, 1280, 800)
            decorView.draw(canvas)

            // Composite any active Dialog or Popup windows
            val allWindowViews = getWindowManagerViews()
            val overlayViews = allWindowViews.filter { it !== decorView && it.visibility == View.VISIBLE }
            if (overlayViews.isNotEmpty()) {
                val hasDim = overlayViews.any { view ->
                    val lp = view.layoutParams as? WindowManager.LayoutParams
                    lp != null && (lp.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND) != 0
                }
                if (hasDim) {
                    canvas.drawColor(Color.argb(110, 26, 22, 18))
                }
                for (overlayView in overlayViews) {
                    val lp = overlayView.layoutParams as? WindowManager.LayoutParams
                    val isDim = lp != null && (lp.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND) != 0
                    val w = overlayView.width.takeIf { it > 0 } ?: 1280
                    val h = overlayView.height.takeIf { it > 0 } ?: 800
                    val dx: Float
                    val dy: Float
                    if (isDim) {
                        dx = ((1280 - w) / 2f).coerceAtLeast(0f)
                        dy = ((800 - h) / 2f).coerceAtLeast(0f)
                    } else {
                        val loc = IntArray(2)
                        overlayView.getLocationOnScreen(loc)
                        val px = if (loc[0] != 0) loc[0].toFloat() else (lp?.x?.toFloat() ?: 0f)
                        val py = if (loc[1] != 0) loc[1].toFloat() else (lp?.y?.toFloat() ?: 0f)
                        dx = px.coerceIn(0f, (1280 - w).coerceAtLeast(0).toFloat())
                        dy = py.coerceIn(0f, (800 - h).coerceAtLeast(0).toFloat())
                    }
                    canvas.save()
                    canvas.translate(dx, dy)
                    overlayView.draw(canvas)
                    canvas.restore()
                }
            }
        }

        val outFile = File(outputDir, filename)
        FileOutputStream(outFile).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        bitmap.recycle()
    }

    @Suppress("UNCHECKED_CAST")
    private fun getWindowManagerViews(): List<View> {
        return runCatching {
            val wmgClass = Class.forName("android.view.WindowManagerGlobal")
            val instance = wmgClass.getMethod("getInstance").invoke(null)
            val mViewsField = wmgClass.getDeclaredField("mViews").apply { isAccessible = true }
            (mViewsField.get(instance) as? List<View>).orEmpty()
        }.getOrDefault(emptyList())
    }

    private fun createSeededRepo(name: String, themeMode: AppThemeMode = AppThemeMode.LIGHT): FileNotebookRepository {
        val repo = FileNotebookRepository(File(tempFolder.root, "$name.json"), seedIfMissing = true)
        runBlocking {
            repo.load()
            repo.setThemeMode(themeMode)
        }
        return repo
    }

    @Test
    fun capture01_LibraryLightMode() {
        val repo = createSeededRepo("lib_light", AppThemeMode.LIGHT)
        val vm = LibraryViewModel(repo)

        composeRule.setContent {
            FolioTheme(themeMode = AppThemeMode.LIGHT) {
                LibraryScreen(viewModel = vm, onOpenNotebook = {})
            }
        }
        captureWindow("01_library_light.png")
    }

    @Test
    fun capture02_LibraryDarkMode() {
        val repo = createSeededRepo("lib_dark", AppThemeMode.DARK)
        val vm = LibraryViewModel(repo)

        composeRule.setContent {
            FolioTheme(themeMode = AppThemeMode.DARK) {
                LibraryScreen(viewModel = vm, onOpenNotebook = {})
            }
        }
        captureWindow("02_library_dark.png")
    }

    @Test
    fun capture03_EditorRuledWelcomeLight() {
        val repo = createSeededRepo("editor_light", AppThemeMode.LIGHT)
        val vm = NotebookEditorViewModel("nb-welcome", repo)

        composeRule.setContent {
            FolioTheme(themeMode = AppThemeMode.LIGHT) {
                NotebookEditorScreen(
                    viewModel = vm,
                    onBack = {},
                    onCycleTheme = {}
                )
            }
        }
        captureWindow("03_editor_ruled_fountain.png")
    }

    @Test
    fun capture04_EditorDottedLassoSelection() {
        val repo = createSeededRepo("editor_lasso", AppThemeMode.LIGHT)
        val vm = NotebookEditorViewModel("nb-welcome", repo)
        vm.goToPage(1) // Dotted Sketchpad page
        vm.selectTool(DrawingTool.LASSO)
        vm.toggleStylusOnlyMode()
        vm.selectStrokesWithLasso(
            listOf(
                StrokePoint(90f, 180f),
                StrokePoint(460f, 180f),
                StrokePoint(460f, 400f),
                StrokePoint(90f, 400f)
            )
        )

        composeRule.setContent {
            FolioTheme(themeMode = AppThemeMode.LIGHT) {
                NotebookEditorScreen(
                    viewModel = vm,
                    onBack = {},
                    onCycleTheme = {}
                )
            }
        }
        captureWindow("04_editor_dotted_lasso.png")
    }

    @Test
    fun capture05_EditorCornellDarkMode() {
        val repo = createSeededRepo("editor_dark", AppThemeMode.DARK)
        val vm = NotebookEditorViewModel("nb-cornell", repo)
        vm.updatePageTemplate(PaperTemplate.CORNELL, PaperTone.WARM_SLATE, applyToAllPages = false)
        vm.clearCurrentPage()
        vm.selectColor(0xFFF2ECE2) // Chalk Ivory ink for Dark Paper
        vm.addTextAnnotation(64f, 104f, "Topic: Tablet Ink Ergonomics", fontSize = 32f)
        vm.addTextAnnotation(64f, 200f, "Key Questions:\n\n• Low latency?\n• Palm rejection?\n• Dark paper?", fontSize = 20f)
        vm.addTextAnnotation(304f, 200f, "Dark Charcoal paper reduces eye strain\nduring late-night study sessions.\n\nPair with Chalk Ivory ink and soft\npastel highlighters for high contrast.", fontSize = 22f)
        vm.selectTool(DrawingTool.HIGHLIGHTER)
        vm.commitStroke(
            Stroke(
                tool = DrawingTool.HIGHLIGHTER,
                colorArgb = 0xFFF4D35E,
                baseWidth = 30f,
                alpha = 0.34f,
                points = listOf(
                    StrokePoint(60f, 94f, 0.5f, 10L),
                    StrokePoint(280f, 92f, 0.5f, 30L),
                    StrokePoint(490f, 94f, 0.5f, 50L)
                )
            )
        )

        composeRule.setContent {
            FolioTheme(themeMode = AppThemeMode.DARK) {
                NotebookEditorScreen(
                    viewModel = vm,
                    onBack = {},
                    onCycleTheme = {}
                )
            }
        }
        captureWindow("05_editor_cornell_dark.png")
    }

    @Test
    fun capture06_TemplatePickerDialog() {
        val repo = createSeededRepo("tpl_dlg", AppThemeMode.LIGHT)
        val vm = NotebookEditorViewModel("nb-welcome", repo)

        composeRule.setContent {
            FolioTheme(themeMode = AppThemeMode.LIGHT) {
                NotebookEditorScreen(viewModel = vm, onBack = {}, onCycleTheme = {})
                TemplatePickerDialog(
                    initialTemplate = PaperTemplate.CORNELL,
                    initialTone = PaperTone.WARM_IVORY,
                    onDismiss = {},
                    onApply = { _, _, _ -> }
                )
            }
        }
        captureWindow("06_template_picker.png")
    }

    @Test
    fun capture07_PageOverviewDialog() {
        val repo = createSeededRepo("page_ov", AppThemeMode.LIGHT)
        val vm = NotebookEditorViewModel("nb-welcome", repo)
        val welcomeNb = SampleNotebookFactory.createInitialLibrary().notebooks.first()

        composeRule.setContent {
            FolioTheme(themeMode = AppThemeMode.LIGHT) {
                NotebookEditorScreen(viewModel = vm, onBack = {}, onCycleTheme = {})
                PageOverviewDialog(
                    pages = welcomeNb.pages,
                    currentPageIndex = 0,
                    onDismiss = {},
                    onSelectPage = {},
                    onAddPage = {},
                    onDuplicatePage = {},
                    onDeletePage = {},
                    onMovePage = { _, _ -> }
                )
            }
        }
        captureWindow("07_page_overview.png")
    }

    @Test
    fun capture08_NewNotebookDialog() {
        val repo = createSeededRepo("new_nb", AppThemeMode.LIGHT)
        val vm = LibraryViewModel(repo)
        val sample = SampleNotebookFactory.createInitialLibrary()

        composeRule.setContent {
            FolioTheme(themeMode = AppThemeMode.LIGHT) {
                LibraryScreen(viewModel = vm, onOpenNotebook = {})
                CreateNotebookDialog(
                    folders = sample.folders,
                    initialFolderId = sample.folders.first().id,
                    onDismiss = {},
                    onCreate = { _, _, _, _, _ -> }
                )
            }
        }
        captureWindow("08_create_notebook.png")
    }

    @Test
    fun capture09_ExportPdfDialog() {
        val repo = createSeededRepo("export_dlg", AppThemeMode.LIGHT)
        val vm = NotebookEditorViewModel("nb-welcome", repo)

        composeRule.setContent {
            FolioTheme(themeMode = AppThemeMode.LIGHT) {
                NotebookEditorScreen(viewModel = vm, onBack = {}, onCycleTheme = {})
                ExportPdfDialog(
                    notebookTitle = "Welcome to Folio",
                    pageCount = 2,
                    currentPageNumber = 1,
                    onDismiss = {},
                    onSaveToFiles = {},
                    onSharePdf = {}
                )
            }
        }
        captureWindow("09_export_pdf.png")
    }

    @Test
    fun capture10_ShapesAndAdvancedMath() {
        val repo = createSeededRepo("shapes_math", AppThemeMode.LIGHT)
        val nb = runBlocking {
            repo.createNotebook(
                title = "Calculus & Geometry",
                cover = NotebookCover.INDIGO,
                template = PaperTemplate.GRID,
                paperTone = PaperTone.WARM_IVORY,
                folderId = null
            )
        }
        val vm = NotebookEditorViewModel(nb.id, repo)
        vm.selectShapeType(ShapeType.PARABOLA)
        vm.addTextAnnotation(72f, 165f, "Calculus & Solid Geometry", fontSize = 34f)
        vm.commitShape(
            ShapeAnnotation(
                id = "s-axes",
                type = ShapeType.AXES_2D,
                startX = 80f,
                startY = 230f,
                endX = 430f,
                endY = 540f,
                strokeColorArgb = 0xFF2C2621,
                strokeWidth = 3.5f
            ),
            selectAfterCommit = false
        )
        vm.commitShape(
            ShapeAnnotation(
                id = "s-parabola",
                type = ShapeType.PARABOLA,
                startX = 120f,
                startY = 250f,
                endX = 390f,
                endY = 510f,
                controlParam = 0.85f,
                strokeColorArgb = 0xFFB5623E,
                strokeWidth = 4.5f
            ),
            selectAfterCommit = true
        )
        vm.commitShape(
            ShapeAnnotation(
                id = "s-cube",
                type = ShapeType.CUBE,
                startX = 520f,
                startY = 240f,
                endX = 760f,
                endY = 480f,
                controlParam = 0.55f,
                strokeColorArgb = 0xFF2F557F,
                fillColorArgb = 0xFF2F557F,
                strokeWidth = 4f
            ),
            selectAfterCommit = false
        )
        vm.commitShape(
            ShapeAnnotation(
                id = "s-cylinder",
                type = ShapeType.CYLINDER,
                startX = 540f,
                startY = 580f,
                endX = 750f,
                endY = 850f,
                controlParam = 0.6f,
                strokeColorArgb = 0xFF3B6E5C,
                fillColorArgb = 0xFF3B6E5C,
                strokeWidth = 4f
            ),
            selectAfterCommit = false
        )
        vm.commitShape(
            ShapeAnnotation(
                id = "s-sine",
                type = ShapeType.SINE_WAVE,
                startX = 80f,
                startY = 610f,
                endX = 460f,
                endY = 830f,
                controlParam = 0.55f,
                strokeColorArgb = 0xFF6E4E82,
                strokeWidth = 4f
            ),
            selectAfterCommit = false
        )

        composeRule.setContent {
            FolioTheme(themeMode = AppThemeMode.LIGHT) {
                NotebookEditorScreen(viewModel = vm, onBack = {}, onCycleTheme = {})
            }
        }
        captureWindow("10_shapes_and_math.png")
    }

    @Test
    fun capture11_ShapePickerDialog() {
        val repo = createSeededRepo("shape_picker", AppThemeMode.LIGHT)
        val vm = NotebookEditorViewModel("nb-welcome", repo)

        composeRule.setContent {
            FolioTheme(themeMode = AppThemeMode.LIGHT) {
                NotebookEditorScreen(viewModel = vm, onBack = {}, onCycleTheme = {})
                ShapePickerDialog(
                    selectedShape = ShapeType.PARABOLA,
                    onDismiss = {},
                    onSelectShape = {}
                )
            }
        }
        captureWindow("11_shape_picker_dialog.png")
    }

    @Test
    fun capture12_SmartPenSettings() {
        val repo = createSeededRepo("smart_pen", AppThemeMode.LIGHT)
        val vm = NotebookEditorViewModel("nb-welcome", repo)
        vm.selectTool(DrawingTool.PENCIL)
        vm.updatePenSettings {
            it.copy(
                holdToDrawShape = true,
                scribbleToErase = true,
                stabilization = 0.65f,
                lineStyle = LineStyle.DASHED
            )
        }
        vm.commitStroke(
            Stroke(
                tool = DrawingTool.PENCIL,
                colorArgb = 0xFF2F557F,
                baseWidth = 5f,
                lineStyle = LineStyle.DASHED,
                points = listOf(
                    StrokePoint(80f, 520f, 0.6f, 10L),
                    StrokePoint(280f, 518f, 0.7f, 40L),
                    StrokePoint(480f, 522f, 0.6f, 70L)
                )
            )
        )

        composeRule.setContent {
            FolioTheme(themeMode = AppThemeMode.LIGHT) {
                NotebookEditorScreen(
                    viewModel = vm,
                    onBack = {},
                    onCycleTheme = {},
                    initialPenSettingsExpanded = true
                )
            }
        }
        captureWindow("12_smart_pen_settings.png")
    }

    @Test
    fun capture13_GeminiMagicSelect() {
        val repo = createSeededRepo("gemini_ai", AppThemeMode.LIGHT)
        val nb = runBlocking {
            repo.createNotebook(
                title = "Algebra Revision",
                cover = NotebookCover.TERRACOTTA,
                template = PaperTemplate.GRID,
                paperTone = PaperTone.WARM_IVORY,
                folderId = null
            )
        }
        val vm = NotebookEditorViewModel(nb.id, repo)
        vm.selectTool(DrawingTool.AI_SELECT)
        vm.addTextAnnotation(90f, 130f, "Quadratic Equations Practice", fontSize = 32f)
        vm.addTextAnnotation(96f, 240f, "Solve for x:\n\nx² − 5x + 6 = 0", fontSize = 30f)
        vm.commitStroke(
            Stroke(
                tool = DrawingTool.HIGHLIGHTER,
                colorArgb = 0xFFF4D35E,
                baseWidth = 34f,
                alpha = 0.36f,
                points = listOf(
                    StrokePoint(92f, 294f, 0.5f, 10L),
                    StrokePoint(345f, 294f, 0.5f, 40L)
                )
            )
        )

        val geminiStore = InMemoryGeminiSettingsStore(
            GeminiSettings(apiKey = "demo-configured-key", modelId = "gemini-3.5-flash-lite")
        )
        val region = PageRegionRect(72f, 195f, 410f, 345f)
        val capturedCrop = runBlocking {
            PageRegionCapture.captureRegionPng(tempFolder.root, vm.uiState.value.currentPage!!, region).first
        }
        val previewState = AiPanelPreviewState(
            region = region,
            previewBitmap = capturedCrop,
            turns = listOf(
                GeminiChatTurn(
                    isUser = true,
                    text = "Solve the highlighted math equation step by step."
                ),
                GeminiChatTurn(
                    isUser = false,
                    text = "Let's solve x² − 5x + 6 = 0 by factoring:\n\n" +
                        "1. Find two numbers that multiply to +6 and add to −5: −2 and −3.\n" +
                        "2. Factor the quadratic:\n   (x − 2)(x − 3) = 0\n" +
                        "3. Set each factor to zero:\n   x − 2 = 0  →  x = 2\n   x − 3 = 0  →  x = 3\n\n" +
                        "Final Answer: x = 2 or x = 3"
                )
            )
        )

        composeRule.setContent {
            FolioTheme(themeMode = AppThemeMode.LIGHT) {
                NotebookEditorScreen(
                    viewModel = vm,
                    onBack = {},
                    onCycleTheme = {},
                    geminiSettingsStore = geminiStore,
                    initialAiPreview = previewState
                )
            }
        }
        captureWindow("13_gemini_magic_select.png")
    }

    @Test
    fun capture14_VerticalScrollMode() {
        val repo = createSeededRepo("vertical_scroll", AppThemeMode.LIGHT)
        val vm = NotebookEditorViewModel("nb-welcome", repo)
        vm.setPageScrollMode(PageScrollMode.VERTICAL_SCROLL)

        composeRule.setContent {
            FolioTheme(themeMode = AppThemeMode.LIGHT) {
                NotebookEditorScreen(
                    viewModel = vm,
                    onBack = {},
                    onCycleTheme = {}
                )
            }
        }
        captureWindow("14_vertical_scroll_mode.png")
    }
}
