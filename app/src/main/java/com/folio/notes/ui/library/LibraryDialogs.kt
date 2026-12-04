package com.folio.notes.ui.library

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.folio.notes.model.Folder
import com.folio.notes.model.NotebookCover
import com.folio.notes.model.PaperTemplate
import com.folio.notes.model.PaperTone
import com.folio.notes.ui.editor.TemplatePreviewCard
import com.folio.notes.ui.theme.LocalFolioColors

@Composable
fun CreateNotebookDialog(
    folders: List<Folder>,
    initialFolderId: String?,
    onDismiss: () -> Unit,
    onCreate: (
        title: String,
        cover: NotebookCover,
        template: PaperTemplate,
        tone: PaperTone,
        folderId: String?
    ) -> Unit
) {
    val folioColors = LocalFolioColors.current
    var title by remember { mutableStateOf("") }
    var selectedCover by remember { mutableStateOf(NotebookCover.TERRACOTTA) }
    var selectedTemplate by remember { mutableStateOf(PaperTemplate.RULED) }
    var selectedTone by remember { mutableStateOf(PaperTone.WARM_IVORY) }
    var selectedFolderId by remember { mutableStateOf(initialFolderId) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth(0.92f)
                .heightIn(max = 720.dp),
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
                    Text(
                        text = "New Notebook",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    Spacer(Modifier.height(10.dp))

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Notebook Title") },
                        placeholder = { Text("e.g., Design Sketches, Lecture Notes...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(18.dp))

                    Text(
                        text = "Cover Cloth",
                        style = MaterialTheme.typography.labelLarge,
                        color = folioColors.inkMuted
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NotebookCover.entries.forEach { cover ->
                            val isSelected = cover == selectedCover
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { selectedCover = cover }
                                    .padding(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 46.dp, height = 56.dp)
                                        .clip(
                                            RoundedCornerShape(
                                                topStart = 3.dp,
                                                bottomStart = 3.dp,
                                                topEnd = 8.dp,
                                                bottomEnd = 8.dp
                                            )
                                        )
                                        .background(Color(cover.coverArgb))
                                        .border(
                                            width = if (isSelected) 2.5.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            shape = RoundedCornerShape(
                                                topStart = 3.dp,
                                                bottomStart = 3.dp,
                                                topEnd = 8.dp,
                                                bottomEnd = 8.dp
                                            )
                                        )
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(9.dp)
                                            .height(56.dp)
                                            .background(Color(cover.spineArgb))
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = cover.displayName.split(" ").first(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else folioColors.inkMuted
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    Text(
                        text = "Paper Tone",
                        style = MaterialTheme.typography.labelLarge,
                        color = folioColors.inkMuted
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PaperTone.entries.forEach { tone ->
                            val isSelected = tone == selectedTone
                            Surface(
                                onClick = { selectedTone = tone },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else folioColors.divider
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(Color(tone.backgroundArgb))
                                            .border(1.dp, Color(tone.lineArgb), CircleShape)
                                    )
                                    Text(
                                        text = tone.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    Text(
                        text = "Default Paper Template",
                        style = MaterialTheme.typography.labelLarge,
                        color = folioColors.inkMuted
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PaperTemplate.entries.forEach { template ->
                            val isSelected = template == selectedTemplate
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(88.dp)
                                    .clickable { selectedTemplate = template }
                            ) {
                                TemplatePreviewCard(
                                    template = template,
                                    paperTone = selectedTone,
                                    isSelected = isSelected,
                                    borderColor = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        folioColors.divider
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(0.74f)
                                )
                                Spacer(Modifier.height(5.dp))
                                Text(
                                    text = template.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else folioColors.inkMuted,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (folders.isNotEmpty()) {
                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = "Folder",
                            style = MaterialTheme.typography.labelLarge,
                            color = folioColors.inkMuted
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FolderChoiceChip(
                                label = "None",
                                selected = selectedFolderId == null,
                                onClick = { selectedFolderId = null }
                            )
                            folders.forEach { folder ->
                                FolderChoiceChip(
                                    label = folder.name,
                                    selected = selectedFolderId == folder.id,
                                    onClick = { selectedFolderId = folder.id }
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = folioColors.divider)
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onCreate(
                                title.ifBlank { "Untitled Notebook" },
                                selectedCover,
                                selectedTemplate,
                                selectedTone,
                                selectedFolderId
                            )
                        }
                    ) {
                        Text("Create Notebook")
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val folioColors = LocalFolioColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else folioColors.divider
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@Composable
fun CreateFolderDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Folder") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text("Folder name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name) },
                enabled = name.isNotBlank()
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun RenameNotebookDialog(
    initialTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename Notebook") },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title) },
                enabled = title.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
