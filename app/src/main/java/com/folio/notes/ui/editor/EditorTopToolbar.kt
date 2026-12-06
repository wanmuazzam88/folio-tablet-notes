package com.folio.notes.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.PanTool
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material.icons.outlined.ViewDay
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.folio.notes.model.DrawingTool
import com.folio.notes.model.HighlighterLineMode
import com.folio.notes.model.InkPalettes
import com.folio.notes.model.LineStyle
import com.folio.notes.model.PageScrollMode
import com.folio.notes.model.PenSettings
import com.folio.notes.ui.theme.LocalFolioColors
import com.folio.notes.viewmodel.EditorUiState

@Composable
fun EditorTopToolbar(
    state: EditorUiState,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSelectTool: (DrawingTool) -> Unit,
    onSelectColor: (Long) -> Unit,
    onSetStrokeWidth: (Float) -> Unit,
    onUpdatePenSettings: ((PenSettings) -> PenSettings) -> Unit,
    onOpenShapePicker: () -> Unit,
    onToggleShapeFill: () -> Unit,
    onToggleStylusOnly: () -> Unit,
    onToggleScrollMode: () -> Unit,
    onOpenPageOverview: () -> Unit,
    onOpenTemplatePicker: () -> Unit,
    onAddPage: () -> Unit,
    onInsertPageBefore: () -> Unit = {},
    onAddPageAtEnd: () -> Unit = {},
    onImportPdfPages: () -> Unit,
    onOpenExport: () -> Unit,
    onClearPage: () -> Unit,
    onToggleOrientation: () -> Unit,
    onCycleTheme: () -> Unit,
    modifier: Modifier = Modifier,
    initialPenSettingsExpanded: Boolean = false
) {
    val folioColors = LocalFolioColors.current
    val notebook = state.notebook
    var showSmartPenMenu by remember { mutableStateOf(initialPenSettingsExpanded) }
    var showAddPageMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    val isPenLikeTool = state.activeTool in setOf(
        DrawingTool.FOUNTAIN_PEN,
        DrawingTool.BALLPOINT_PEN,
        DrawingTool.PENCIL,
        DrawingTool.HIGHLIGHTER
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = folioColors.toolbar,
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            // Primary header row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left cluster: Back, Title, Page Overview, Undo/Redo
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to library",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Column(
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .clickable { onOpenPageOverview() }
                    ) {
                        Text(
                            text = notebook?.title ?: "Notebook",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val totalPages = notebook?.pages?.size ?: 1
                        val pageDesc = if (state.currentPage?.pdfBackground != null) {
                            "PDF Page"
                        } else {
                            state.currentPage?.template?.displayName ?: ""
                        }
                        Text(
                            text = "Page ${state.currentPageIndex + 1} of $totalPages • $pageDesc",
                            style = MaterialTheme.typography.labelMedium,
                            color = folioColors.inkMuted
                        )
                    }

                    ToolbarDivider()

                    IconButton(onClick = onUndo, enabled = state.canUndo) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = "Undo",
                            tint = if (state.canUndo) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                folioColors.inkMuted.copy(alpha = 0.35f)
                            }
                        )
                    }
                    IconButton(onClick = onRedo, enabled = state.canRedo) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Redo,
                            contentDescription = "Redo",
                            tint = if (state.canRedo) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                folioColors.inkMuted.copy(alpha = 0.35f)
                            }
                        )
                    }
                }

                // Right cluster: Palm rejection, Pages, Template, Add Page, Export PDF, More
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Surface(
                        onClick = onToggleStylusOnly,
                        shape = RoundedCornerShape(18.dp),
                        color = if (state.stylusOnlyMode) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            Color.Transparent
                        },
                        border = BorderStroke(
                            1.dp,
                            if (state.stylusOnlyMode) MaterialTheme.colorScheme.primary else folioColors.divider
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Draw,
                                contentDescription = "Stylus only mode",
                                modifier = Modifier.size(16.dp),
                                tint = if (state.stylusOnlyMode) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    folioColors.inkMuted
                                }
                            )
                            Text(
                                text = if (state.stylusOnlyMode) "Stylus Only" else "Touch + Stylus",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (state.stylusOnlyMode) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    folioColors.inkMuted
                                }
                            )
                        }
                    }

                    IconButton(onClick = onOpenPageOverview) {
                        Icon(
                            imageVector = Icons.Outlined.GridView,
                            contentDescription = "Page overview",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    IconButton(onClick = onOpenTemplatePicker) {
                        Icon(
                            imageVector = Icons.Outlined.Description,
                            contentDescription = "Paper template",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Box {
                        IconButton(onClick = { showAddPageMenu = true }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.NoteAdd,
                                contentDescription = "Insert or add page",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        val totalPages = notebook?.pages?.size ?: 1
                        val currentNum = state.currentPageIndex + 1
                        DropdownMenu(
                            expanded = showAddPageMenu,
                            onDismissRequest = { showAddPageMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Insert Page After (as Page ${currentNum + 1})") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.NoteAdd, null) },
                                onClick = {
                                    showAddPageMenu = false
                                    onAddPage()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Insert Page Before (as Page $currentNum)") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.NoteAdd, null) },
                                onClick = {
                                    showAddPageMenu = false
                                    onInsertPageBefore()
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Add Page at End (Page ${totalPages + 1})") },
                                leadingIcon = { Icon(Icons.Outlined.Description, null) },
                                onClick = {
                                    showAddPageMenu = false
                                    onAddPageAtEnd()
                                }
                            )
                        }
                    }

                    IconButton(onClick = onOpenExport) {
                        Icon(
                            imageVector = Icons.Outlined.PictureAsPdf,
                            contentDescription = "Export PDF",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = "More options",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false }
                        ) {
                            val isVertical = state.pageScrollMode == PageScrollMode.VERTICAL_SCROLL
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (isVertical) "Switch to Single Page"
                                        else "Switch to Vertical Scroll"
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        if (isVertical) Icons.Outlined.ViewCarousel else Icons.Outlined.ViewDay,
                                        null
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    onToggleScrollMode()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Import PDF Pages…") },
                                leadingIcon = { Icon(Icons.Outlined.UploadFile, null) },
                                onClick = {
                                    showMoreMenu = false
                                    onImportPdfPages()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Rotate Page (Portrait / Landscape)") },
                                leadingIcon = { Icon(Icons.Outlined.OpenWith, null) },
                                onClick = {
                                    showMoreMenu = false
                                    onToggleOrientation()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Switch Theme (Light / Dark)") },
                                leadingIcon = { Icon(Icons.Outlined.DarkMode, null) },
                                onClick = {
                                    showMoreMenu = false
                                    onCycleTheme()
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Clear Current Page") },
                                leadingIcon = { Icon(Icons.Outlined.DeleteSweep, null) },
                                onClick = {
                                    showMoreMenu = false
                                    onClearPage()
                                }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = folioColors.divider, thickness = 1.dp)

            // Secondary ink & tool rail
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToolButton(
                    icon = Icons.Outlined.Brush,
                    label = "Fountain",
                    selected = state.activeTool == DrawingTool.FOUNTAIN_PEN,
                    onClick = {
                        if (state.activeTool == DrawingTool.FOUNTAIN_PEN) showSmartPenMenu = true
                        else onSelectTool(DrawingTool.FOUNTAIN_PEN)
                    }
                )
                ToolButton(
                    icon = Icons.Outlined.Create,
                    label = "Pen",
                    selected = state.activeTool == DrawingTool.BALLPOINT_PEN,
                    onClick = {
                        if (state.activeTool == DrawingTool.BALLPOINT_PEN) showSmartPenMenu = true
                        else onSelectTool(DrawingTool.BALLPOINT_PEN)
                    }
                )
                ToolButton(
                    icon = Icons.Outlined.Gesture,
                    label = "Pencil",
                    selected = state.activeTool == DrawingTool.PENCIL,
                    onClick = {
                        if (state.activeTool == DrawingTool.PENCIL) showSmartPenMenu = true
                        else onSelectTool(DrawingTool.PENCIL)
                    }
                )
                ToolButton(
                    icon = Icons.Outlined.BorderColor,
                    label = "Highlight",
                    selected = state.activeTool == DrawingTool.HIGHLIGHTER,
                    onClick = {
                        if (state.activeTool == DrawingTool.HIGHLIGHTER) showSmartPenMenu = true
                        else onSelectTool(DrawingTool.HIGHLIGHTER)
                    }
                )
                ToolButton(
                    icon = Icons.Outlined.Category,
                    label = "Shapes",
                    selected = state.activeTool == DrawingTool.SHAPES,
                    onClick = {
                        if (state.activeTool == DrawingTool.SHAPES) onOpenShapePicker()
                        else onSelectTool(DrawingTool.SHAPES)
                    }
                )
                ToolButton(
                    icon = Icons.Outlined.AutoFixHigh,
                    label = "Erase",
                    selected = state.activeTool == DrawingTool.STROKE_ERASER,
                    onClick = { onSelectTool(DrawingTool.STROKE_ERASER) }
                )
                ToolButton(
                    icon = Icons.Outlined.Edit,
                    label = "Precision",
                    selected = state.activeTool == DrawingTool.PRECISION_ERASER,
                    onClick = { onSelectTool(DrawingTool.PRECISION_ERASER) }
                )
                ToolButton(
                    icon = Icons.Outlined.SelectAll,
                    label = "Lasso",
                    selected = state.activeTool == DrawingTool.LASSO,
                    onClick = { onSelectTool(DrawingTool.LASSO) }
                )
                ToolButton(
                    icon = Icons.Outlined.AutoAwesome,
                    label = "Ask Gemini",
                    selected = state.activeTool == DrawingTool.AI_SELECT,
                    accentTint = true,
                    onClick = { onSelectTool(DrawingTool.AI_SELECT) }
                )
                ToolButton(
                    icon = Icons.Outlined.TextFields,
                    label = "Text",
                    selected = state.activeTool == DrawingTool.TEXT,
                    onClick = { onSelectTool(DrawingTool.TEXT) }
                )
                ToolButton(
                    icon = Icons.Outlined.PanTool,
                    label = "Pan",
                    selected = state.activeTool == DrawingTool.PAN,
                    onClick = { onSelectTool(DrawingTool.PAN) }
                )

                ToolbarDivider()

                // Contextual Shape controls when Shapes tool is active
                if (state.activeTool == DrawingTool.SHAPES) {
                    Surface(
                        onClick = onOpenShapePicker,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = state.activeShapeType.displayName,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Icon(
                                imageVector = Icons.Outlined.KeyboardArrowDown,
                                contentDescription = "Choose shape",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Surface(
                        onClick = onToggleShapeFill,
                        shape = RoundedCornerShape(10.dp),
                        color = if (state.shapeFillEnabled) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        border = BorderStroke(
                            1.dp,
                            if (state.shapeFillEnabled) MaterialTheme.colorScheme.primary else folioColors.divider
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FormatColorFill,
                                contentDescription = "Fill shape",
                                modifier = Modifier.size(15.dp),
                                tint = if (state.shapeFillEnabled) MaterialTheme.colorScheme.primary else folioColors.inkMuted
                            )
                            Text(
                                text = "Fill",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (state.shapeFillEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    ToolbarDivider()
                }

                // Contextual Ink Color Swatches
                val isInkOrShapeTool = isPenLikeTool ||
                    state.activeTool == DrawingTool.SHAPES ||
                    state.activeTool == DrawingTool.TEXT

                if (isInkOrShapeTool) {
                    val palette = if (state.activeTool == DrawingTool.HIGHLIGHTER) {
                        InkPalettes.highlighterColors
                    } else {
                        InkPalettes.penColors
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        palette.forEach { argb ->
                            ColorSwatchDot(
                                color = Color(argb),
                                selected = state.activeColorArgb == argb,
                                onClick = { onSelectColor(argb) }
                            )
                        }
                    }

                    ToolbarDivider()
                }

                // Stroke width presets + Smart Pen Settings popover
                val showWidthControls = state.activeTool !in setOf(
                    DrawingTool.LASSO,
                    DrawingTool.PAN,
                    DrawingTool.TEXT,
                    DrawingTool.AI_SELECT
                )

                if (showWidthControls) {
                    val presets = when (state.activeTool) {
                        DrawingTool.HIGHLIGHTER -> state.highlighterWidthPresets
                        DrawingTool.STROKE_ERASER, DrawingTool.PRECISION_ERASER -> listOf(14f, 24f, 40f)
                        else -> state.penWidthPresets
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEachIndexed { idx, presetWidth ->
                            val isSelected = kotlin.math.abs(state.activeStrokeWidth - presetWidth) < 1.5f
                            val dotSize = (6 + idx * 5).dp
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                        else Color.Transparent
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else folioColors.divider,
                                        shape = CircleShape
                                    )
                                    .clickable { onSetStrokeWidth(presetWidth) },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(dotSize)
                                        .clip(CircleShape)
                                        .background(
                                            if (state.activeTool == DrawingTool.STROKE_ERASER ||
                                                state.activeTool == DrawingTool.PRECISION_ERASER
                                            ) {
                                                folioColors.inkMuted
                                            } else {
                                                Color(state.activeColorArgb)
                                            }
                                        )
                                )
                            }
                        }

                        Box {
                            Surface(
                                onClick = { showSmartPenMenu = true },
                                shape = RoundedCornerShape(10.dp),
                                color = if (showSmartPenMenu) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    Color.Transparent
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (showSmartPenMenu) MaterialTheme.colorScheme.primary else folioColors.divider
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Tune,
                                        contentDescription = "Smart Pen Settings",
                                        modifier = Modifier.size(16.dp),
                                        tint = if (showSmartPenMenu) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            folioColors.inkMuted
                                        }
                                    )
                                    if (isPenLikeTool || state.activeTool == DrawingTool.SHAPES) {
                                        Text(
                                            text = "Smart Ink",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (showSmartPenMenu) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                    }
                                }
                            }

                            DropdownMenu(
                                expanded = showSmartPenMenu,
                                onDismissRequest = { showSmartPenMenu = false }
                            ) {
                                SmartPenSettingsMenuContent(
                                    state = state,
                                    isPenLikeTool = isPenLikeTool,
                                    onSetStrokeWidth = onSetStrokeWidth,
                                    onUpdatePenSettings = onUpdatePenSettings
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = folioColors.divider, thickness = 1.dp)
        }
    }
}

@Composable
private fun SmartPenSettingsMenuContent(
    state: EditorUiState,
    isPenLikeTool: Boolean,
    onSetStrokeWidth: (Float) -> Unit,
    onUpdatePenSettings: ((PenSettings) -> PenSettings) -> Unit
) {
    val folioColors = LocalFolioColors.current
    val pen = state.penSettings

    Column(
        modifier = Modifier
            .width(300.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Brush & Smart Ink",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )

        // Size slider
        val range = when (state.activeTool) {
            DrawingTool.HIGHLIGHTER -> 12f..60f
            DrawingTool.STROKE_ERASER, DrawingTool.PRECISION_ERASER -> 10f..56f
            else -> 1.5f..20f
        }
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Thickness", style = MaterialTheme.typography.labelLarge)
                Text(
                    "${"%.1f".format(state.activeStrokeWidth)} pt",
                    style = MaterialTheme.typography.labelMedium,
                    color = folioColors.inkMuted
                )
            }
            Slider(
                value = state.activeStrokeWidth.coerceIn(range.start, range.endInclusive),
                onValueChange = onSetStrokeWidth,
                valueRange = range,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = folioColors.divider
                )
            )
        }

        if (isPenLikeTool || state.activeTool == DrawingTool.SHAPES) {
            // Line style selector (Solid / Dashed / Dotted)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Line Style", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LineStyle.entries.forEach { style ->
                        val active = pen.lineStyle == style
                        Surface(
                            onClick = { onUpdatePenSettings { it.copy(lineStyle = style) } },
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            border = BorderStroke(
                                1.dp,
                                if (active) MaterialTheme.colorScheme.primary else folioColors.divider
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = style.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                textAlign = TextAlign.Center,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 7.dp, horizontal = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        if (isPenLikeTool) {
            // Stabilization slider
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Stabilization", style = MaterialTheme.typography.labelLarge)
                    Text(
                        "${(pen.stabilization * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = folioColors.inkMuted
                    )
                }
                Slider(
                    value = pen.stabilization,
                    onValueChange = { v -> onUpdatePenSettings { it.copy(stabilization = v) } },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = folioColors.divider
                    )
                )
            }

            if (state.activeTool == DrawingTool.HIGHLIGHTER) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Straight Highlighter", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HighlighterLineMode.entries.forEach { hMode ->
                            val active = pen.highlighterLineMode == hMode
                            val shortLabel = when (hMode) {
                                HighlighterLineMode.FREEHAND -> "Free"
                                HighlighterLineMode.HOLD_TO_STRAIGHT -> "Hold"
                                HighlighterLineMode.ALWAYS_STRAIGHT -> "Always"
                            }
                            Surface(
                                onClick = { onUpdatePenSettings { it.copy(highlighterLineMode = hMode) } },
                                shape = RoundedCornerShape(8.dp),
                                color = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                border = BorderStroke(
                                    1.dp,
                                    if (active) MaterialTheme.colorScheme.primary else folioColors.divider
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = shortLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    textAlign = TextAlign.Center,
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 7.dp, horizontal = 6.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                HorizontalDivider(color = folioColors.divider)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Hold to Draw Shape", style = MaterialTheme.typography.labelLarge)
                        Text(
                            "Pause at end to snap lines & shapes",
                            style = MaterialTheme.typography.labelMedium,
                            color = folioColors.inkMuted
                        )
                    }
                    Switch(
                        checked = pen.holdToDrawShape,
                        onCheckedChange = { checked ->
                            onUpdatePenSettings { it.copy(holdToDrawShape = checked) }
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Scribble to Erase", style = MaterialTheme.typography.labelLarge)
                        Text(
                            "Zig-zag over ink to delete quickly",
                            style = MaterialTheme.typography.labelMedium,
                            color = folioColors.inkMuted
                        )
                    }
                    Switch(
                        checked = pen.scribbleToErase,
                        onCheckedChange = { checked ->
                            onUpdatePenSettings { it.copy(scribbleToErase = checked) }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    accentTint: Boolean = false,
    onClick: () -> Unit
) {
    val folioColors = LocalFolioColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        border = if (selected) {
            BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(18.dp),
                tint = when {
                    selected -> MaterialTheme.colorScheme.primary
                    accentTint -> MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                    else -> folioColors.inkMuted
                }
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun ColorSwatchDot(
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    Box(
        modifier = modifier
            .size(28.dp)
            .clip(CircleShape)
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else folioColors.divider,
                shape = CircleShape
            )
            .padding(3.dp)
            .clip(CircleShape)
            .background(color)
            .clickable(onClick = onClick)
    )
}

@Composable
private fun ToolbarDivider() {
    val folioColors = LocalFolioColors.current
    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .width(1.dp)
            .height(22.dp)
            .background(folioColors.divider)
    )
}
