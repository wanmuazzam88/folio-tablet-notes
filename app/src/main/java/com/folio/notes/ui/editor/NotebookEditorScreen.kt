package com.folio.notes.ui.editor

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FitScreen
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.folio.notes.export.PdfExporter
import com.folio.notes.model.InkPalettes
import com.folio.notes.ui.theme.LocalFolioColors
import com.folio.notes.viewmodel.NotebookEditorViewModel
import kotlinx.coroutines.launch

@Composable
fun NotebookEditorScreen(
    viewModel: NotebookEditorViewModel,
    onBack: () -> Unit,
    onCycleTheme: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val folioColors = LocalFolioColors.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showTemplatePicker by remember { mutableStateOf(false) }
    var showPageOverview by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var pendingTextLocation by remember { mutableStateOf<Offset?>(null) }
    var pendingExportCurrentOnly by remember { mutableStateOf(false) }
    var resetViewportSignal by remember { mutableIntStateOf(0) }

    // Storage Access Framework launcher for saving PDF directly to tablet storage / Drive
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
                onToggleStylusOnly = viewModel::toggleStylusOnlyMode,
                onOpenPageOverview = { showPageOverview = true },
                onOpenTemplatePicker = { showTemplatePicker = true },
                onAddPage = { viewModel.addPage() },
                onOpenExport = { showExportDialog = true },
                onClearPage = viewModel::clearCurrentPage,
                onToggleOrientation = viewModel::toggleCurrentPageOrientation,
                onCycleTheme = onCycleTheme
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (currentPage != null) {
                DrawingCanvas(
                    page = currentPage,
                    activeTool = state.activeTool,
                    activeColorArgb = state.activeColorArgb,
                    activeStrokeWidth = state.activeStrokeWidth,
                    eraserRadius = state.eraserRadius,
                    stylusOnlyMode = state.stylusOnlyMode,
                    selectedStrokeIds = state.selectedStrokeIds,
                    resetViewportSignal = resetViewportSignal,
                    onCommitStroke = viewModel::commitStroke,
                    onEraseAt = viewModel::eraseAt,
                    onLassoComplete = viewModel::selectStrokesWithLasso,
                    onMoveSelectedStrokes = viewModel::translateSelectedStrokes,
                    onClearSelection = viewModel::clearSelection,
                    onTapForText = { x, y -> pendingTextLocation = Offset(x, y) },
                    onZoomChanged = viewModel::updateZoomPercent,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Floating Lasso Selection action bar
            AnimatedVisibility(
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
                    }
                }
            }
        }
    }

    // Dialogs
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
