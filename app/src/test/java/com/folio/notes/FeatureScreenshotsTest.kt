package com.folio.notes

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.folio.notes.data.FileNotebookRepository
import com.folio.notes.data.SampleNotebookFactory
import com.folio.notes.model.AppThemeMode
import com.folio.notes.model.DrawingTool
import com.folio.notes.model.PaperTemplate
import com.folio.notes.model.PaperTone
import com.folio.notes.model.StrokePoint
import com.folio.notes.ui.editor.ExportPdfDialog
import com.folio.notes.ui.editor.NotebookEditorScreen
import com.folio.notes.ui.editor.PageOverviewDialog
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

            // Composite any active Dialog windows on top with a subtle warm scrim
            val allWindowViews = getWindowManagerViews()
            val dialogViews = allWindowViews.filter { it !== decorView && it.visibility == View.VISIBLE }
            if (dialogViews.isNotEmpty()) {
                canvas.drawColor(Color.argb(110, 26, 22, 18))
                for (dialogView in dialogViews) {
                    val w = dialogView.width.takeIf { it > 0 } ?: 1280
                    val h = dialogView.height.takeIf { it > 0 } ?: 800
                    val dx = ((1280 - w) / 2f).coerceAtLeast(0f)
                    val dy = ((800 - h) / 2f).coerceAtLeast(0f)
                    canvas.save()
                    canvas.translate(dx, dy)
                    dialogView.draw(canvas)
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
            com.folio.notes.model.Stroke(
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
}
