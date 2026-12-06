package com.folio.notes.ui.editor

import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FitScreen
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material.icons.outlined.ViewDay
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.folio.notes.ai.GeminiChatTurn
import com.folio.notes.ai.GeminiClient
import com.folio.notes.ai.GeminiSettingsStore
import com.folio.notes.ai.InMemoryGeminiSettingsStore
import com.folio.notes.ai.PageRegionCapture
import com.folio.notes.ai.PageRegionRect
import com.folio.notes.canvas.HitTester
import com.folio.notes.data.PdfImporter
import com.folio.notes.export.PdfExporter
import com.folio.notes.model.InkPalettes
import com.folio.notes.model.LineStyle
import com.folio.notes.model.PageScrollMode
import com.folio.notes.ui.theme.LocalFolioColors
import com.folio.notes.viewmodel.NotebookEditorViewModel
import kotlinx.coroutines.launch

data class AiPanelPreviewState(
    val region: PageRegionRect,
    val turns: List<GeminiChatTurn>,
    val previewBitmap: Bitmap? = null
)

@Composable
fun NotebookEditorScreen(
    viewModel: NotebookEditorViewModel,
    onBack: () -> Unit,
    onCycleTheme: () -> Unit,
    geminiSettingsStore: GeminiSettingsStore? = null,
    initialPenSettingsExpanded: Boolean = false,
    initialAiPreview: AiPanelPreviewState? = null
) {
    val state by viewModel.uiState.collectAsState()
    val folioColors = LocalFolioColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val effectiveGeminiStore = geminiSettingsStore ?: remember { InMemoryGeminiSettingsStore() }
    val geminiSettings by effectiveGeminiStore.settingsFlow.collectAsState()

    var showTemplatePicker by remember { mutableStateOf(false) }
    var showPageOverview by remember { mutableStateOf(false) }
    var showShapePicker by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showGeminiSettings by remember { mutableStateOf(false) }
    var pendingTextLocation by remember { mutableStateOf<Offset?>(null) }
    var pendingExportCurrentOnly by remember { mutableStateOf(false) }
    var resetViewportSignal by remember { mutableIntStateOf(0) }

    // Ask Gemini panel state
    var aiRegion by remember { mutableStateOf(initialAiPreview?.region) }
    var aiCapturedBitmap by remember { mutableStateOf<Bitmap?>(initialAiPreview?.previewBitmap) }
    var aiCapturedBytes by remember { mutableStateOf<ByteArray?>(null) }
    var aiTurns by remember { mutableStateOf(initialAiPreview?.turns.orEmpty()) }
    var aiLoading by remember { mutableStateOf(false) }

    // Surface status banner notifications briefly
    LaunchedEffect(state.statusBanner) {
        val msg = state.statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusBanner()
    }

    // Populate preview crop if initialAiPreview was provided without a pre-rendered bitmap
    LaunchedEffect(initialAiPreview) {
        val preview = initialAiPreview ?: return@LaunchedEffect
        if (preview.previewBitmap != null) return@LaunchedEffect
        val page = state.currentPage ?: return@LaunchedEffect
        val (bmp, bytes) = PageRegionCapture.captureRegionPng(context.filesDir, page, preview.region)
        aiCapturedBitmap = bmp
        aiCapturedBytes = bytes
    }

    fun sendGeminiPrompt(promptText: String) {
        val trimmed = promptText.trim()
        if (trimmed.isEmpty()) return
        val historyBefore = aiTurns
        aiTurns = historyBefore + GeminiChatTurn(isUser = true, text = trimmed)
        aiLoading = true

        val activeSettings = effectiveGeminiStore.settingsFlow.value
        val bytes = aiCapturedBytes

        coroutineScope.launch {
            val result = GeminiClient.askGemini(
                apiKey = activeSettings.apiKey,
                modelId = activeSettings.modelId,
                imagePngBytes = bytes,
                history = historyBefore,
                prompt = trimmed
            )
            aiLoading = false
            result.onSuccess { answer ->
                aiTurns = aiTurns + GeminiChatTurn(isUser = false, text = answer)
            }.onFailure { err ->
                aiTurns = aiTurns + GeminiChatTurn(
                    isUser = false,
                    text = err.message ?: "Gemini request failed",
                    isError = true
                )
            }
        }
    }

    fun triggerGeminiForRegion(region: PageRegionRect) {
        val page = state.currentPage ?: return
        aiRegion = region
        aiTurns = emptyList()
        aiCapturedBitmap = null
        aiCapturedBytes = null

        coroutineScope.launch {
            val (bmp, bytes) = PageRegionCapture.captureRegionPng(context.filesDir, page, region)
            aiCapturedBitmap = bmp
            aiCapturedBytes = bytes
            if (effectiveGeminiStore.settingsFlow.value.isConfigured) {
                sendGeminiPrompt("Help me understand or solve the highlighted content clearly and step by step.")
            }
        }
    }

    // PDF Save Launcher
    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val nb = state.notebook ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        val pagesToExport = if (pendingExportCurrentOnly) {
            listOfNotNull(state.currentPage)
        } else {
            nb.pages
        }
        coroutineScope.launch {
            val result = PdfExporter.exportToUri(context, nb, uri, pagesToExport)
            snackbarHostState.showSnackbar(
                if (result.isSuccess) "PDF saved successfully" else "Export failed: ${result.exceptionOrNull()?.message}"
            )
        }
    }

    // Import PDF Pages Launcher
    val importPdfPagesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val result = PdfImporter.importFromUri(context, uri)
            result.onSuccess { imported ->
                viewModel.appendImportedPdfPages(imported.pages)
            }.onFailure { err ->
                snackbarHostState.showSnackbar("Failed to import PDF: ${err.message}")
            }
        }
    }

    val notebook = state.notebook
    val currentPage = state.currentPage

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = folioColors.desk,
        topBar = {
            EditorTopToolbar(
                state = state,
                onBack = onBack,
                onUndo = viewModel::undo,
                onRedo = viewModel::redo,
                onSelectTool = viewModel::selectTool,
                onSelectColor = viewModel::selectColor,
                onSetStrokeWidth = viewModel::setStrokeWidth,
                onUpdatePenSettings = viewModel::updatePenSettings,
                onOpenShapePicker = { showShapePicker = true },
                onToggleShapeFill = viewModel::toggleShapeFill,
                onToggleStylusOnly = viewModel::toggleStylusOnlyMode,
                onToggleScrollMode = viewModel::togglePageScrollMode,
                onOpenPageOverview = { showPageOverview = true },
                onOpenTemplatePicker = { showTemplatePicker = true },
                onAddPage = { viewModel.addPage() },
                onInsertPageBefore = { viewModel.insertPageAt(state.currentPageIndex) },
                onAddPageAtEnd = { viewModel.insertPageAt(notebook?.pages?.size ?: 0) },
                onImportPdfPages = { importPdfPagesLauncher.launch(arrayOf("application/pdf")) },
                onOpenExport = { showExportDialog = true },
                onClearPage = viewModel::clearCurrentPage,
                onToggleOrientation = viewModel::toggleCurrentPageOrientation,
                onCycleTheme = onCycleTheme,
                initialPenSettingsExpanded = initialPenSettingsExpanded
            )
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Left / Main Canvas workspace
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                if (notebook != null && notebook.pages.isNotEmpty()) {
                    DrawingCanvas(
                        filesDir = context.filesDir,
                        pages = notebook.pages,
                        currentPageIndex = state.currentPageIndex,
                        scrollMode = state.pageScrollMode,
                        scrollToPageSignal = state.scrollToPageSignal,
                        activeTool = state.activeTool,
                        activeColorArgb = state.activeColorArgb,
                        activeStrokeWidth = state.activeStrokeWidth,
                        eraserRadius = state.eraserRadius,
                        penSettings = state.penSettings,
                        activeShapeType = state.activeShapeType,
                        shapeFillEnabled = state.shapeFillEnabled,
                        stylusOnlyMode = state.stylusOnlyMode,
                        selectedStrokeIds = state.selectedStrokeIds,
                        selectedShapeId = state.selectedShapeId,
                        aiHighlightRegion = aiRegion,
                        resetViewportSignal = resetViewportSignal,
                        onActivePageChanged = viewModel::setActivePageQuietly,
                        onCommitStroke = viewModel::commitStroke,
                        onCommitShape = viewModel::commitShape,
                        onSelectShape = viewModel::selectShape,
                        onUpdateShape = viewModel::updateShape,
                        onEraseAt = viewModel::eraseAt,
                        onScribbleErase = viewModel::eraseByScribble,
                        onLassoComplete = viewModel::selectStrokesWithLasso,
                        onMoveSelectedStrokes = viewModel::translateSelectedStrokes,
                        onClearSelection = viewModel::clearSelection,
                        onTapForText = { x, y -> pendingTextLocation = Offset(x, y) },
                        onAiRegionSelected = { region -> triggerGeminiForRegion(region) },
                        onStatusMessage = viewModel::showStatusBanner,
                        onZoomChanged = viewModel::updateZoomPercent,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Floating Lasso Selection action bar (includes "Ask Gemini")
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.selectedStrokeIds.isNotEmpty(),
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = folioColors.toolbar,
                        shadowElevation = 6.dp,
                        border = BorderStroke(1.dp, folioColors.divider)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${state.selectedStrokeIds.size} selected — drag to move",
                                style = MaterialTheme.typography.labelLarge
                            )

                            Surface(
                                onClick = {
                                    val strokes = currentPage?.strokes?.filter {
                                        it.id in state.selectedStrokeIds
                                    }.orEmpty()
                                    HitTester.combinedBounds(strokes)?.expanded(28f)?.let { b ->
                                        triggerGeminiForRegion(
                                            PageRegionRect(b.left, b.top, b.right, b.bottom)
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AutoAwesome,
                                        contentDescription = "Ask Gemini",
                                        modifier = Modifier.size(15.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Ask Gemini",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            InkPalettes.penColors.take(5).forEach { argb ->
                                ColorSwatchDot(
                                    color = Color(argb),
                                    selected = false,
                                    onClick = { viewModel.recolorSelectedStrokes(argb) },
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            IconButton(
                                onClick = viewModel::deleteSelectedStrokes,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete selected strokes",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                            IconButton(
                                onClick = viewModel::clearSelection,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear selection")
                            }
                        }
                    }
                }

                // Floating Shape Properties Bar when a shape is selected
                val selectedShape = state.selectedShape
                androidx.compose.animation.AnimatedVisibility(
                    visible = selectedShape != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 14.dp)
                ) {
                    if (selectedShape != null) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = folioColors.toolbar,
                            shadowElevation = 6.dp,
                            border = BorderStroke(1.dp, folioColors.divider)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = selectedShape.type.displayName,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                )

                                IconButton(
                                    onClick = viewModel::toggleSelectedShapeFill,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.FormatColorFill,
                                        contentDescription = "Toggle fill",
                                        modifier = Modifier.size(18.dp),
                                        tint = if (selectedShape.fillColorArgb != null) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            folioColors.inkMuted
                                        }
                                    )
                                }

                                LineStyle.entries.forEach { ls ->
                                    val active = selectedShape.lineStyle == ls
                                    TextButton(
                                        onClick = { viewModel.setSelectedShapeLineStyle(ls) },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = ls.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (active) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                folioColors.inkMuted
                                            }
                                        )
                                    }
                                }

                                InkPalettes.penColors.take(4).forEach { argb ->
                                    ColorSwatchDot(
                                        color = Color(argb),
                                        selected = selectedShape.strokeColorArgb == argb,
                                        onClick = { viewModel.recolorSelectedShape(argb) },
                                        modifier = Modifier.size(22.dp)
                                    )
                                }

                                IconButton(
                                    onClick = viewModel::duplicateSelectedShape,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.ContentCopy,
                                        contentDescription = "Duplicate shape",
                                        modifier = Modifier.size(17.dp)
                                    )
                                }

                                IconButton(
                                    onClick = viewModel::deleteSelectedShape,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete shape",
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }

                                IconButton(
                                    onClick = { viewModel.selectShape(null) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Deselect shape")
                                }
                            }
                        }
                    }
                }

                // Bottom-left Zoom pill + Fit Page reset
                Surface(
                    onClick = { resetViewportSignal++ },
                    shape = RoundedCornerShape(20.dp),
                    color = folioColors.toolbar.copy(alpha = 0.94f),
                    shadowElevation = 3.dp,
                    border = BorderStroke(1.dp, folioColors.divider),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .navigationBarsPadding()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FitScreen,
                            contentDescription = "Fit page",
                            modifier = Modifier.size(16.dp),
                            tint = folioColors.inkMuted
                        )
                        Text(
                            text = "${state.zoomPercent}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Bottom-center floating Page Navigation pill
                if (notebook != null) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = folioColors.toolbar.copy(alpha = 0.96f),
                        shadowElevation = 4.dp,
                        border = BorderStroke(1.dp, folioColors.divider),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { viewModel.goToPage(state.currentPageIndex - 1) },
                                enabled = state.currentPageIndex > 0,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = "Previous page"
                                )
                            }

                            Text(
                                text = "${state.currentPageIndex + 1} / ${notebook.pages.size}",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            )

                            IconButton(
                                onClick = { viewModel.goToPage(state.currentPageIndex + 1) },
                                enabled = state.currentPageIndex < notebook.pages.lastIndex,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Next page"
                                )
                            }

                            Spacer(Modifier.width(4.dp))

                            IconButton(
                                onClick = { viewModel.addPage() },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Add,
                                    contentDescription = "Add new page",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }

                            val isVerticalScroll = state.pageScrollMode == PageScrollMode.VERTICAL_SCROLL
                            Surface(
                                onClick = viewModel::togglePageScrollMode,
                                shape = RoundedCornerShape(16.dp),
                                color = if (isVerticalScroll) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    Color.Transparent
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isVerticalScroll) MaterialTheme.colorScheme.primary else folioColors.divider
                                ),
                                modifier = Modifier.padding(start = 4.dp, end = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isVerticalScroll) {
                                            Icons.Outlined.ViewDay
                                        } else {
                                            Icons.Outlined.ViewCarousel
                                        },
                                        contentDescription = "Toggle scroll mode",
                                        modifier = Modifier.size(16.dp),
                                        tint = if (isVerticalScroll) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            folioColors.inkMuted
                                        }
                                    )
                                    Text(
                                        text = if (isVerticalScroll) "Scroll" else "Page",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isVerticalScroll) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Docked Right Gemini AI Study Assistant Panel
            val activeAiRegion = aiRegion
            if (activeAiRegion != null) {
                GeminiAssistantPanel(
                    capturedBitmap = aiCapturedBitmap,
                    geminiSettings = geminiSettings,
                    turns = aiTurns,
                    isLoading = aiLoading,
                    onAskPrompt = { prompt -> sendGeminiPrompt(prompt) },
                    onSaveApiSettings = { key, model -> effectiveGeminiStore.saveSettings(key, model) },
                    onOpenSettings = { showGeminiSettings = true },
                    onCopyText = { text ->
                        clipboard.setText(AnnotatedString(text))
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Copied Gemini response")
                        }
                    },
                    onInsertToPage = { text ->
                        val page = currentPage
                        if (page != null) {
                            val wrapped = wrapForPage(text, maxCharsPerLine = 48)
                            val targetX = activeAiRegion.left.coerceIn(48f, (page.width - 360f).coerceAtLeast(48f))
                            val targetY = (activeAiRegion.bottom + 42f).coerceIn(70f, (page.height - 160f).coerceAtLeast(70f))
                            viewModel.addTextAnnotation(targetX, targetY, wrapped, fontSize = 21f)
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Added Gemini answer to page")
                            }
                        }
                    },
                    onClose = {
                        aiRegion = null
                        aiCapturedBitmap = null
                        aiCapturedBytes = null
                        aiTurns = emptyList()
                    },
                    modifier = Modifier.width(388.dp)
                )
            }
        }
    }

    // Dialogs
    if (showShapePicker) {
        ShapePickerDialog(
            selectedShape = state.activeShapeType,
            onDismiss = { showShapePicker = false },
            onSelectShape = { shapeType ->
                viewModel.selectShapeType(shapeType)
                showShapePicker = false
            }
        )
    }

    if (showTemplatePicker && currentPage != null) {
        TemplatePickerDialog(
            initialTemplate = currentPage.template,
            initialTone = currentPage.paperTone,
            onDismiss = { showTemplatePicker = false },
            onApply = { template, tone, applyToAll ->
                viewModel.updatePageTemplate(template, tone, applyToAll)
                showTemplatePicker = false
            }
        )
    }

    if (showPageOverview && notebook != null) {
        PageOverviewDialog(
            pages = notebook.pages,
            currentPageIndex = state.currentPageIndex,
            onDismiss = { showPageOverview = false },
            onSelectPage = viewModel::goToPage,
            onAddPage = { viewModel.addPage() },
            onInsertPageAt = { index -> viewModel.insertPageAt(index) },
            onDuplicatePage = viewModel::duplicatePage,
            onDeletePage = viewModel::deletePage,
            onMovePage = viewModel::movePage
        )
    }

    pendingTextLocation?.let { loc ->
        TextNoteDialog(
            onDismiss = { pendingTextLocation = null },
            onConfirm = { text, fontSize ->
                viewModel.addTextAnnotation(loc.x, loc.y, text, fontSize)
                pendingTextLocation = null
            }
        )
    }

    if (showGeminiSettings) {
        GeminiSettingsDialog(
            currentSettings = geminiSettings,
            onDismiss = { showGeminiSettings = false },
            onSave = { key, model -> effectiveGeminiStore.saveSettings(key, model) },
            onClearKey = { effectiveGeminiStore.clearApiKey() }
        )
    }

    if (showExportDialog && notebook != null) {
        ExportPdfDialog(
            notebookTitle = notebook.title,
            pageCount = notebook.pages.size,
            currentPageNumber = state.currentPageIndex + 1,
            onDismiss = { showExportDialog = false },
            onSaveToFiles = { currentOnly ->
                showExportDialog = false
                pendingExportCurrentOnly = currentOnly
                val safeFile = notebook.title
                    .replace(Regex("[^a-zA-Z0-9._ -]"), "")
                    .trim()
                    .ifEmpty { "Folio_Notebook" }
                createPdfLauncher.launch("$safeFile.pdf")
            },
            onSharePdf = { currentOnly ->
                showExportDialog = false
                val pagesToExport = if (currentOnly) {
                    listOfNotNull(state.currentPage)
                } else {
                    notebook.pages
                }
                coroutineScope.launch {
                    val result = PdfExporter.exportToCacheFile(context, notebook, pagesToExport)
                    result.onSuccess { file ->
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            file
                        )
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_SUBJECT, notebook.title)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(
                            Intent.createChooser(shareIntent, "Share Notebook PDF")
                        )
                    }.onFailure { err ->
                        snackbarHostState.showSnackbar("Failed to export PDF: ${err.message}")
                    }
                }
            }
        )
    }
}

private fun wrapForPage(text: String, maxCharsPerLine: Int): String {
    val result = StringBuilder()
    for (paragraph in text.lines()) {
        if (paragraph.length <= maxCharsPerLine) {
            result.appendLine(paragraph)
        } else {
            var remaining = paragraph.trim()
            while (remaining.length > maxCharsPerLine) {
                val splitAt = remaining.lastIndexOf(' ', maxCharsPerLine).takeIf { it > 12 }
                    ?: maxCharsPerLine
                result.appendLine(remaining.substring(0, splitAt).trimEnd())
                remaining = remaining.substring(splitAt).trimStart()
            }
            if (remaining.isNotEmpty()) result.appendLine(remaining)
        }
    }
    return result.toString().trimEnd()
}
