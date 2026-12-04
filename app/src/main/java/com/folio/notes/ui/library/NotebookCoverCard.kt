package com.folio.notes.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.folio.notes.model.Folder
import com.folio.notes.model.Notebook
import com.folio.notes.ui.theme.LocalFolioColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NotebookCoverCard(
    notebook: Notebook,
    folders: List<Folder>,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onMoveToFolder: (String?) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    var showMenu by remember { mutableStateOf(false) }
    var showMoveMenu by remember { mutableStateOf(false) }

    val coverShape = RoundedCornerShape(
        topStart = 4.dp,
        bottomStart = 4.dp,
        topEnd = 14.dp,
        bottomEnd = 14.dp
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen)
            .padding(4.dp)
    ) {
        // Tactile bound notebook cover
        Surface(
            shape = coverShape,
            shadowElevation = 4.dp,
            color = Color(notebook.cover.coverArgb),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.76f)
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Cloth bookbinding spine
                Box(
                    modifier = Modifier
                        .width(18.dp)
                        .fillMaxHeight()
                        .background(Color(notebook.cover.spineArgb))
                )

                // Cover front face
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(14.dp)
                ) {
                    // Favorite toggle in top-right
                    Surface(
                        onClick = onToggleFavorite,
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.14f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (notebook.isFavorite) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                                contentDescription = "Favorite",
                                modifier = Modifier.size(18.dp),
                                tint = if (notebook.isFavorite) Color(0xFFFFE082) else Color(notebook.cover.textOnCoverArgb)
                            )
                        }
                    }

                    // Minimalist archival paper label plate
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(notebook.cover.labelArgb).copy(alpha = 0.94f),
                        border = BorderStroke(0.8.dp, Color.Black.copy(alpha = 0.08f)),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
                        ) {
                            Text(
                                text = notebook.title,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    color = Color(0xFF2B2520)
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = notebook.defaultTemplate.displayName,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = Color(0xFF7A6D62)
                                )
                            )
                        }
                    }

                    // Page count pill at bottom-left
                    Text(
                        text = "${notebook.pages.size} ${if (notebook.pages.size == 1) "page" else "pages"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(notebook.cover.textOnCoverArgb).copy(alpha = 0.85f),
                        modifier = Modifier.align(Alignment.BottomStart)
                    )
                }

                // Subtle stacked paper pages edge on the right
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .padding(vertical = 4.dp)
                        .background(Color(0xFFF6F1E8).copy(alpha = 0.72f))
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Metadata row below cover
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = notebook.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = formatShortDate(notebook.updatedAt),
                    style = MaterialTheme.typography.labelMedium,
                    color = folioColors.inkMuted
                )
            }

            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreHoriz,
                        contentDescription = "Notebook actions",
                        tint = folioColors.inkMuted
                    )
                }

                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, null) },
                        onClick = {
                            showMenu = false
                            onRename()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Duplicate") },
                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                        onClick = {
                            showMenu = false
                            onDuplicate()
                        }
                    )
                    if (folders.isNotEmpty()) {
                        DropdownMenuItem(
                            text = { Text("Move to Folder...") },
                            leadingIcon = { Icon(Icons.Outlined.FolderOpen, null) },
                            onClick = {
                                showMenu = false
                                showMoveMenu = true
                            }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            showMenu = false
                            onDelete()
                        }
                    )
                }

                DropdownMenu(
                    expanded = showMoveMenu,
                    onDismissRequest = { showMoveMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("No Folder (Root)") },
                        onClick = {
                            showMoveMenu = false
                            onMoveToFolder(null)
                        }
                    )
                    folders.forEach { folder ->
                        DropdownMenuItem(
                            text = { Text(folder.name) },
                            onClick = {
                                showMoveMenu = false
                                onMoveToFolder(folder.id)
                            }
                        )
                    }
                }
            }
        }
    }
}

private fun formatShortDate(timestamp: Long): String {
    val formatter = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
    return formatter.format(Date(timestamp))
}
