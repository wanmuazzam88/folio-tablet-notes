package com.folio.notes.ui.editor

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
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.PanTool
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.folio.notes.model.DrawingTool
import com.folio.notes.model.InkPalettes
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
    onToggleStylusOnly: () -> Unit,
    onOpenPageOverview: () -> Unit,
    onOpenTemplatePicker: () -> Unit,
    onAddPage: () -> Unit,
    onOpenExport: () -> Unit,
    onClearPage: () -> Unit,
    onToggleOrientation: () -> Unit,
    onCycleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    val notebook = state.notebook
    var showStrokeMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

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
                        Text(
                            text = "Page ${state.currentPageIndex + 1} of $totalPages • ${
                                state.currentPage?.template?.displayName ?: ""
                            }",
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

                // Right cluster: Palm rejection, Pages, Template, Add Page, PDF, More
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    // Stylus-Only palm rejection chip
                    Surface(
                        onClick = onToggleStylusOnly,
                        shape = RoundedCornerShape(18.dp),
                        color = if (state.stylusOnlyMode) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            Color.Transparent
                        },
                        border = androidx.compose.foundation.BorderStroke(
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

                    IconButton(onClick = onAddPage) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.NoteAdd,
                            contentDescription = "Add new page",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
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

            // Secondary ink & tool rail — horizontally scrollable for compact or split-screen tablets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Tool selector group
                ToolButton(
                    icon = Icons.Outlined.Brush,
                    label = "Fountain",
                    selected = state.activeTool == DrawingTool.FOUNTAIN_PEN,
                    onClick = { onSelectTool(DrawingTool.FOUNTAIN_PEN) }
                )
                ToolButton(
                    icon = Icons.Outlined.Create,
                    label = "Pen",
                    selected = state.activeTool == DrawingTool.BALLPOINT_PEN,
                    onClick = { onSelectTool(DrawingTool.BALLPOINT_PEN) }
                )
                ToolButton(
                    icon = Icons.Outlined.BorderColor,
                    label = "Highlight",
                    selected = state.activeTool == DrawingTool.HIGHLIGHTER,
                    onClick = { onSelectTool(DrawingTool.HIGHLIGHTER) }
                )
                ToolButton(
                    icon = Icons.Outlined.AutoFixHigh,
                    label = "Erase Stroke",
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

                // Contextual Ink Color Swatches
                val isInkTool = state.activeTool == DrawingTool.FOUNTAIN_PEN ||
                    state.activeTool == DrawingTool.BALLPOINT_PEN ||
                    state.activeTool == DrawingTool.HIGHLIGHTER ||
                    state.activeTool == DrawingTool.TEXT

                if (isInkTool) {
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
                            val isSelected = state.activeColorArgb == argb
                            ColorSwatchDot(
                                color = Color(argb),
                                selected = isSelected,
                                onClick = { onSelectColor(argb) }
                            )
                        }
                    }

                    ToolbarDivider()
                }

                // Stroke width / Eraser size presets + slider dropdown
                val showWidthControls = state.activeTool != DrawingTool.LASSO &&
                    state.activeTool != DrawingTool.PAN &&
                    state.activeTool != DrawingTool.TEXT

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
                            IconButton(
                                onClick = { showStrokeMenu = true },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Tune,
                                    contentDescription = "Fine tune stroke width",
                                    modifier = Modifier.size(18.dp),
                                    tint = folioColors.inkMuted
                                )
                            }
                            DropdownMenu(
                                expanded = showStrokeMenu,
                                onDismissRequest = { showStrokeMenu = false }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .width(220.dp)
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    val range = when (state.activeTool) {
                                        DrawingTool.HIGHLIGHTER -> 12f..60f
                                        DrawingTool.STROKE_ERASER, DrawingTool.PRECISION_ERASER -> 10f..56f
                                        else -> 1.5f..20f
                                    }
                                    Text(
                                        text = "Size: ${"%.1f".format(state.activeStrokeWidth)} pt",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Slider(
                                        value = state.activeStrokeWidth.coerceIn(range.start, range.endInclusive),
                                        onValueChange = onSetStrokeWidth,
                                        valueRange = range,
                                        colors = SliderDefaults.colors(
                                            thumbColor = MaterialTheme.colorScheme.primary,
                                            activeTrackColor = MaterialTheme.colorScheme.primary
                                        )
                                    )
                                }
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
private fun ToolButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val folioColors = LocalFolioColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        border = if (selected) {
            androidx.compose.foundation.BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary)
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
                tint = if (selected) MaterialTheme.colorScheme.primary else folioColors.inkMuted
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
