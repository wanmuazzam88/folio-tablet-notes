package com.folio.notes.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.folio.notes.canvas.ShapeRenderer
import com.folio.notes.model.ShapeAnnotation
import com.folio.notes.model.ShapeCategory
import com.folio.notes.model.ShapeType
import com.folio.notes.ui.theme.LocalFolioColors

@Composable
fun ShapePickerDialog(
    selectedShape: ShapeType,
    onDismiss: () -> Unit,
    onSelectShape: (ShapeType) -> Unit
) {
    val folioColors = LocalFolioColors.current
    var activeCategory by remember { mutableStateOf(selectedShape.category) }
    val previewColor = MaterialTheme.colorScheme.onSurface.toArgb().toLong() and 0xFFFFFFFFL

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth(0.92f)
                .heightIn(max = 660.dp),
            shape = RoundedCornerShape(22.dp),
            color = folioColors.cardElevated,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Shapes & Math Diagrams",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "Drag on the page to create, then adjust corner or orange control handles",
                            style = MaterialTheme.typography.bodyMedium,
                            color = folioColors.inkMuted
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Category tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ShapeCategory.entries.forEach { category ->
                        val active = category == activeCategory
                        Surface(
                            onClick = { activeCategory = category },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else folioColors.toolbar,
                            border = BorderStroke(
                                1.dp,
                                if (active) MaterialTheme.colorScheme.primary else folioColors.divider
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = category.displayName,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                val shapesInCategory = remember(activeCategory) {
                    ShapeType.entries.filter { it.category == activeCategory }
                }

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 132.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                ) {
                    items(shapesInCategory, key = { it.name }) { shapeType ->
                        val isSelected = shapeType == selectedShape
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            } else {
                                folioColors.toolbar
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.8.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else folioColors.divider
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectShape(shapeType) }
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1.25f)
                                        .padding(6.dp)
                                ) {
                                    val pad = 8f
                                    val previewShape = if (shapeType == ShapeType.LINE ||
                                        shapeType == ShapeType.ARROW ||
                                        shapeType == ShapeType.DOUBLE_ARROW
                                    ) {
                                        ShapeAnnotation(
                                            type = shapeType,
                                            startX = pad,
                                            startY = size.height - pad,
                                            endX = size.width - pad,
                                            endY = pad,
                                            strokeColorArgb = previewColor,
                                            strokeWidth = 3.2f
                                        )
                                    } else {
                                        ShapeAnnotation(
                                            type = shapeType,
                                            startX = pad,
                                            startY = pad,
                                            endX = size.width - pad,
                                            endY = size.height - pad,
                                            controlParam = if (shapeType == ShapeType.PARABOLA) 0.84f else 0.5f,
                                            strokeColorArgb = previewColor,
                                            strokeWidth = 3.0f
                                        )
                                    }
                                    ShapeRenderer.drawComposeShape(this, previewShape)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = shapeType.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
