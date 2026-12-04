package com.folio.notes.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.folio.notes.ai.GeminiChatTurn
import com.folio.notes.ai.GeminiModelOption
import com.folio.notes.ai.GeminiSettings
import com.folio.notes.ui.theme.LocalFolioColors

private data class QuickStudyPrompt(val label: String, val prompt: String)

private val quickStudyPrompts = listOf(
    QuickStudyPrompt(
        "Explain",
        "Explain what is shown in this highlighted region clearly and step by step."
    ),
    QuickStudyPrompt(
        "Solve Math",
        "Solve the highlighted math equation or problem step by step and clearly state the final answer."
    ),
    QuickStudyPrompt(
        "Check Work",
        "Check the highlighted work for accuracy, point out any mistakes gently, and show the correction."
    ),
    QuickStudyPrompt(
        "Summarize",
        "Summarize the key takeaways from this highlighted section concisely."
    ),
    QuickStudyPrompt(
        "Transcribe",
        "Transcribe the handwritten notes or text in this region cleanly."
    )
)

@Composable
fun GeminiAssistantPanel(
    capturedBitmap: Bitmap?,
    geminiSettings: GeminiSettings,
    turns: List<GeminiChatTurn>,
    isLoading: Boolean,
    onAskPrompt: (String) -> Unit,
    onSaveApiSettings: (apiKey: String, modelId: String) -> Unit,
    onOpenSettings: () -> Unit,
    onCopyText: (String) -> Unit,
    onInsertToPage: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    var followUpText by remember { mutableStateOf("") }
    var setupKeyInput by remember(geminiSettings.apiKey) { mutableStateOf(geminiSettings.apiKey) }
    var setupModelId by remember(geminiSettings.modelId) { mutableStateOf(geminiSettings.modelId) }
    var showSetupKey by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(turns.size, isLoading) {
        val total = turns.size + if (isLoading) 1 else 0
        if (total > 0) {
            listState.scrollToItem(total - 1)
        }
    }

    Surface(
        modifier = modifier.fillMaxHeight(),
        color = folioColors.cardElevated,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, folioColors.divider)
    ) {
        Column(modifier = Modifier.fillMaxHeight()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(folioColors.toolbar)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Ask Gemini",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = geminiSettings.modelDisplayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = folioColors.inkMuted
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenSettings, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Gemini settings",
                            modifier = Modifier.size(19.dp),
                            tint = folioColors.inkMuted
                        )
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close Gemini panel",
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            HorizontalDivider(color = folioColors.divider)

            // Captured highlight crop preview
            if (capturedBitmap != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = folioColors.desk,
                    border = BorderStroke(1.dp, folioColors.divider),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text(
                            text = "Highlighted Selection",
                            style = MaterialTheme.typography.labelMedium,
                            color = folioColors.inkMuted,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                        Image(
                            bitmap = capturedBitmap.asImageBitmap(),
                            contentDescription = "Highlighted region",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp, max = 92.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White)
                        )
                    }
                }
            }

            if (!geminiSettings.isConfigured) {
                // Inline first-time Gemini setup card
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = folioColors.toolbar,
                        border = BorderStroke(1.dp, folioColors.divider)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Key,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Connect Gemini API",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                            Text(
                                text = "Paste your Google Gemini API key from aistudio.google.com/apikey. It stays private on your tablet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = folioColors.inkMuted
                            )
                            OutlinedTextField(
                                value = setupKeyInput,
                                onValueChange = { setupKeyInput = it },
                                label = { Text("Gemini API Key") },
                                placeholder = { Text("AIza...") },
                                singleLine = true,
                                visualTransformation = if (showSetupKey) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                trailingIcon = {
                                    IconButton(onClick = { showSetupKey = !showSetupKey }) {
                                        Icon(
                                            if (showSetupKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                            contentDescription = "Toggle key visibility"
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                GeminiModelOption.entries.forEach { option ->
                                    val active = setupModelId == option.modelId
                                    Surface(
                                        onClick = { setupModelId = option.modelId },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                        border = BorderStroke(
                                            1.dp,
                                            if (active) MaterialTheme.colorScheme.primary else folioColors.divider
                                        )
                                    ) {
                                        Text(
                                            text = option.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    onSaveApiSettings(setupKeyInput, setupModelId)
                                    onAskPrompt("Help me understand or solve the highlighted content clearly and step by step.")
                                },
                                enabled = setupKeyInput.isNotBlank(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.AutoAwesome, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save & Ask Gemini")
                            }
                        }
                    }
                }
            } else {
                // Quick Study Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickStudyPrompts.forEach { item ->
                        Surface(
                            onClick = { if (!isLoading) onAskPrompt(item.prompt) },
                            shape = RoundedCornerShape(16.dp),
                            color = folioColors.toolbar,
                            border = BorderStroke(1.dp, folioColors.divider)
                        ) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                // Conversation Thread
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(turns) { turn ->
                        GeminiTurnBubble(
                            turn = turn,
                            onCopy = { onCopyText(turn.text) },
                            onInsertToPage = { onInsertToPage(turn.text) },
                            onRetry = {
                                val lastUser = turns.lastOrNull { it.isUser }?.text
                                    ?: "Explain what is shown in this highlighted region."
                                onAskPrompt(lastUser)
                            }
                        )
                    }

                    if (isLoading) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = folioColors.toolbar,
                                border = BorderStroke(1.dp, folioColors.divider)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Text(
                                        text = "Gemini is reading your notes…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = folioColors.inkMuted
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = folioColors.divider)

                // Follow-up input bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(folioColors.toolbar)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = followUpText,
                        onValueChange = { followUpText = it },
                        placeholder = { Text("Ask a follow-up…") },
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = folioColors.cardElevated,
                            unfocusedContainerColor = folioColors.cardElevated
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            val q = followUpText.trim()
                            if (q.isNotEmpty() && !isLoading) {
                                followUpText = ""
                                onAskPrompt(q)
                            }
                        },
                        enabled = followUpText.isNotBlank() && !isLoading
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send question",
                            tint = if (followUpText.isNotBlank() && !isLoading) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                folioColors.inkMuted.copy(alpha = 0.4f)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GeminiTurnBubble(
    turn: GeminiChatTurn,
    onCopy: () -> Unit,
    onInsertToPage: () -> Unit,
    onRetry: () -> Unit
) {
    val folioColors = LocalFolioColors.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (turn.isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 14.dp,
                topEnd = 14.dp,
                bottomStart = if (turn.isUser) 14.dp else 4.dp,
                bottomEnd = if (turn.isUser) 4.dp else 14.dp
            ),
            color = when {
                turn.isError -> MaterialTheme.colorScheme.errorContainer
                turn.isUser -> MaterialTheme.colorScheme.primaryContainer
                else -> folioColors.toolbar
            },
            border = if (!turn.isUser && !turn.isError) {
                BorderStroke(1.dp, folioColors.divider)
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth(if (turn.isUser) 0.88f else 0.98f)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = turn.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = when {
                        turn.isError -> MaterialTheme.colorScheme.onErrorContainer
                        turn.isUser -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )

                if (turn.isError) {
                    Spacer(Modifier.height(6.dp))
                    TextButton(
                        onClick = onRetry,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Retry", style = MaterialTheme.typography.labelMedium)
                    }
                } else if (!turn.isUser) {
                    Spacer(Modifier.height(6.dp))
                    HorizontalDivider(color = folioColors.divider.copy(alpha = 0.6f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(
                            onClick = onCopy,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy", style = MaterialTheme.typography.labelMedium)
                        }
                        TextButton(
                            onClick = onInsertToPage,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Outlined.AddComment, null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add to Page", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GeminiSettingsDialog(
    currentSettings: GeminiSettings,
    onDismiss: () -> Unit,
    onSave: (apiKey: String, modelId: String) -> Unit,
    onClearKey: () -> Unit
) {
    val folioColors = LocalFolioColors.current
    var apiKey by remember(currentSettings.apiKey) { mutableStateOf(currentSettings.apiKey) }
    var modelId by remember(currentSettings.modelId) { mutableStateOf(currentSettings.modelId) }
    var showKey by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text("Gemini AI Settings")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Enter your Google Gemini API key from aistudio.google.com/apikey. It is saved privately on your tablet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = folioColors.inkMuted
                )

                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("Gemini API Key") },
                    placeholder = { Text("AIza...") },
                    singleLine = true,
                    visualTransformation = if (showKey) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = "Show or hide API key"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Model",
                    style = MaterialTheme.typography.labelLarge,
                    color = folioColors.inkMuted
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    GeminiModelOption.entries.forEach { option ->
                        val active = modelId == option.modelId
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else folioColors.toolbar,
                            border = BorderStroke(
                                1.dp,
                                if (active) MaterialTheme.colorScheme.primary else folioColors.divider
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { modelId = option.modelId }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = option.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = option.subtitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = folioColors.inkMuted
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = modelId,
                    onValueChange = { modelId = it },
                    label = { Text("Model ID (or custom)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (currentSettings.isConfigured) {
                    OutlinedButton(onClick = {
                        onClearKey()
                        onDismiss()
                    }) {
                        Text("Clear Key")
                    }
                }
                Button(
                    onClick = {
                        onSave(apiKey, modelId)
                        onDismiss()
                    },
                    enabled = apiKey.isNotBlank()
                ) {
                    Text("Save")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
