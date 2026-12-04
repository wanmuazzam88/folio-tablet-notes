package com.folio.notes.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SettingsBrightness
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.folio.notes.ai.GeminiSettings
import com.folio.notes.ai.GeminiSettingsStore
import com.folio.notes.ai.InMemoryGeminiSettingsStore
import com.folio.notes.data.PdfImporter
import com.folio.notes.model.AppThemeMode
import com.folio.notes.model.Notebook
import com.folio.notes.ui.editor.GeminiSettingsDialog
import com.folio.notes.ui.theme.LocalFolioColors
import com.folio.notes.viewmodel.LibraryFilter
import com.folio.notes.viewmodel.LibraryUiState
import com.folio.notes.viewmodel.LibraryViewModel
import com.folio.notes.viewmodel.SortOrder
import kotlinx.coroutines.launch

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onOpenNotebook: (String) -> Unit,
    geminiSettingsStore: GeminiSettingsStore? = null
) {
    val state by viewModel.uiState.collectAsState()
    val folioColors = LocalFolioColors.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val effectiveGeminiStore = geminiSettingsStore ?: remember { InMemoryGeminiSettingsStore() }
    val geminiSettings by effectiveGeminiStore.settingsFlow.collectAsState()

    var showCreateNotebook by remember { mutableStateOf(false) }
    var showCreateFolder by remember { mutableStateOf(false) }
    var showGeminiSettings by remember { mutableStateOf(false) }
    var notebookToRename by remember { mutableStateOf<Notebook?>(null) }

    val importPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val result = PdfImporter.importFromUri(context, uri)
            result.onSuccess { imported ->
                viewModel.importPdfNotebook(
                    title = imported.title,
                    pages = imported.pages,
                    onImported = { created -> onOpenNotebook(created.id) }
                )
            }.onFailure { err ->
                snackbarHostState.showSnackbar("Unable to import PDF: ${err.message}")
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = folioColors.desk
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(folioColors.desk)
        ) {
            val showPersistentSidebar = maxWidth >= 680.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (showPersistentSidebar) {
                    LibrarySidebar(
                        state = state,
                        geminiSettings = geminiSettings,
                        onSelectFilter = viewModel::selectFilter,
                        onCreateFolder = { showCreateFolder = true },
                        onDeleteFolder = viewModel::deleteFolder,
                        onOpenGeminiSettings = { showGeminiSettings = true },
                        onCycleTheme = viewModel::cycleThemeMode,
                        modifier = Modifier
                            .width(256.dp)
                            .fillMaxHeight()
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(folioColors.divider)
                    )
                }

                // Main bookshelf pane
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    LibraryHeaderBar(
                        state = state,
                        showCompactControls = !showPersistentSidebar,
                        onSearchChange = viewModel::updateSearchQuery,
                        onSelectSort = viewModel::setSortOrder,
                        onImportPdf = { importPdfLauncher.launch(arrayOf("application/pdf")) },
                        onNewNotebook = { showCreateNotebook = true },
                        onOpenGeminiSettings = { showGeminiSettings = true },
                        onCycleTheme = viewModel::cycleThemeMode
                    )

                    if (!showPersistentSidebar) {
                        CompactFilterStrip(
                            state = state,
                            onSelectFilter = viewModel::selectFilter,
                            onCreateFolder = { showCreateFolder = true }
                        )
                    }

                    if (state.filteredNotebooks.isEmpty() && !state.isLoading) {
                        EmptyBookshelfState(
                            isSearching = state.searchQuery.isNotBlank(),
                            onNewNotebook = { showCreateNotebook = true },
                            onImportPdf = { importPdfLauncher.launch(arrayOf("application/pdf")) }
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 195.dp),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(22.dp),
                            verticalArrangement = Arrangement.spacedBy(24.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(state.filteredNotebooks, key = { it.id }) { notebook ->
                                NotebookCoverCard(
                                    notebook = notebook,
                                    folders = state.folders,
                                    onOpen = { onOpenNotebook(notebook.id) },
                                    onToggleFavorite = { viewModel.toggleFavorite(notebook.id) },
                                    onRename = { notebookToRename = notebook },
                                    onDuplicate = { viewModel.duplicateNotebook(notebook.id) },
                                    onMoveToFolder = { folderId ->
                                        viewModel.moveNotebookToFolder(notebook.id, folderId)
                                    },
                                    onDelete = { viewModel.deleteNotebook(notebook.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateNotebook) {
        CreateNotebookDialog(
            folders = state.folders,
            initialFolderId = (state.activeFilter as? LibraryFilter.FolderFilter)?.folderId,
            onDismiss = { showCreateNotebook = false },
            onCreate = { title, cover, template, tone, folderId ->
                showCreateNotebook = false
                viewModel.createNotebook(
                    title = title,
                    cover = cover,
                    template = template,
                    paperTone = tone,
                    folderId = folderId,
                    onCreated = { created -> onOpenNotebook(created.id) }
                )
            }
        )
    }

    if (showCreateFolder) {
        CreateFolderDialog(
            onDismiss = { showCreateFolder = false },
            onConfirm = { name ->
                showCreateFolder = false
                viewModel.createFolder(name)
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

    notebookToRename?.let { nb ->
        RenameNotebookDialog(
            initialTitle = nb.title,
            onDismiss = { notebookToRename = null },
            onConfirm = { newTitle ->
                viewModel.renameNotebook(nb.id, newTitle)
                notebookToRename = null
            }
        )
    }
}

@Composable
private fun LibrarySidebar(
    state: LibraryUiState,
    geminiSettings: GeminiSettings,
    onSelectFilter: (LibraryFilter) -> Unit,
    onCreateFolder: () -> Unit,
    onDeleteFolder: (String) -> Unit,
    onOpenGeminiSettings: () -> Unit,
    onCycleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current

    Column(
        modifier = modifier
            .background(folioColors.sidebar)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 18.dp)
    ) {
        // Brand wordmark
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = "Folio",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Paper & Ink",
                    style = MaterialTheme.typography.labelMedium,
                    color = folioColors.inkMuted
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        SidebarItem(
            icon = Icons.AutoMirrored.Outlined.MenuBook,
            label = "All Notebooks",
            count = state.allNotebooksCount,
            selected = state.activeFilter == LibraryFilter.All,
            onClick = { onSelectFilter(LibraryFilter.All) }
        )

        Spacer(Modifier.height(4.dp))

        SidebarItem(
            icon = Icons.Outlined.StarBorder,
            label = "Favorites",
            count = state.favoritesCount,
            selected = state.activeFilter == LibraryFilter.Favorites,
            onClick = { onSelectFilter(LibraryFilter.Favorites) }
        )

        Spacer(Modifier.height(22.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "FOLDERS",
                style = MaterialTheme.typography.labelMedium,
                color = folioColors.inkMuted
            )
            IconButton(
                onClick = onCreateFolder,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CreateNewFolder,
                    contentDescription = "New folder",
                    modifier = Modifier.size(18.dp),
                    tint = folioColors.inkMuted
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            state.folders.forEach { folder ->
                val isSelected = state.activeFilter == LibraryFilter.FolderFilter(folder.id)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                        )
                        .clickable { onSelectFilter(LibraryFilter.FolderFilter(folder.id)) }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Folder,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else folioColors.inkMuted
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = folder.name,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { onDeleteFolder(folder.id) },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete folder",
                            modifier = Modifier.size(15.dp),
                            tint = folioColors.inkMuted.copy(alpha = 0.65f)
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = folioColors.divider)
        Spacer(Modifier.height(10.dp))

        // Gemini AI Settings Card
        Surface(
            onClick = onOpenGeminiSettings,
            shape = RoundedCornerShape(12.dp),
            color = folioColors.toolbar,
            border = BorderStroke(1.dp, folioColors.divider),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = "Gemini AI settings",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Gemini AI",
                        style = MaterialTheme.typography.labelMedium,
                        color = folioColors.inkMuted
                    )
                    Text(
                        text = if (geminiSettings.isConfigured) {
                            geminiSettings.modelDisplayName
                        } else {
                            "Set up API key"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Theme mode toggle button
        Surface(
            onClick = onCycleTheme,
            shape = RoundedCornerShape(12.dp),
            color = folioColors.toolbar,
            border = BorderStroke(1.dp, folioColors.divider),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val themeIcon = when (state.themeMode) {
                    AppThemeMode.LIGHT -> Icons.Outlined.LightMode
                    AppThemeMode.DARK -> Icons.Outlined.DarkMode
                    AppThemeMode.SYSTEM -> Icons.Outlined.SettingsBrightness
                }
                Icon(
                    imageVector = themeIcon,
                    contentDescription = "Switch theme",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Appearance",
                        style = MaterialTheme.typography.labelMedium,
                        color = folioColors.inkMuted
                    )
                    Text(
                        text = state.themeMode.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun SidebarItem(
    icon: ImageVector,
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val folioColors = LocalFolioColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(19.dp),
            tint = if (selected) MaterialTheme.colorScheme.primary else folioColors.inkMuted
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else folioColors.inkMuted
        )
    }
}

@Composable
private fun LibraryHeaderBar(
    state: LibraryUiState,
    showCompactControls: Boolean,
    onSearchChange: (String) -> Unit,
    onSelectSort: (SortOrder) -> Unit,
    onImportPdf: () -> Unit,
    onNewNotebook: () -> Unit,
    onOpenGeminiSettings: () -> Unit,
    onCycleTheme: () -> Unit
) {
    val folioColors = LocalFolioColors.current
    var showSortMenu by remember { mutableStateOf(false) }

    val sectionTitle = when (val f = state.activeFilter) {
        LibraryFilter.All -> "All Notebooks"
        LibraryFilter.Favorites -> "Favorites"
        is LibraryFilter.FolderFilter -> state.folders.find { it.id == f.folderId }?.name ?: "Folder"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = sectionTitle,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showCompactControls) {
                    IconButton(onClick = onOpenGeminiSettings) {
                        Icon(
                            Icons.Outlined.AutoAwesome,
                            contentDescription = "Gemini settings",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onCycleTheme) {
                        Icon(Icons.Outlined.DarkMode, contentDescription = "Switch theme")
                    }
                }

                Box {
                    Surface(
                        onClick = { showSortMenu = true },
                        shape = RoundedCornerShape(12.dp),
                        color = folioColors.toolbar,
                        border = BorderStroke(1.dp, folioColors.divider)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Sort,
                                contentDescription = "Sort",
                                modifier = Modifier.size(17.dp),
                                tint = folioColors.inkMuted
                            )
                            Text(
                                text = state.sortOrder.displayName,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        SortOrder.entries.forEach { order ->
                            DropdownMenuItem(
                                text = { Text(order.displayName) },
                                onClick = {
                                    showSortMenu = false
                                    onSelectSort(order)
                                }
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onImportPdf,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, folioColors.divider),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Icon(
                        Icons.Outlined.UploadFile,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Import PDF", color = MaterialTheme.colorScheme.onSurface)
                }

                Button(
                    onClick = onNewNotebook,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Notebook")
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search notebooks...") },
            leadingIcon = {
                Icon(Icons.Outlined.Search, contentDescription = null, tint = folioColors.inkMuted)
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = folioColors.cardElevated,
                unfocusedContainerColor = folioColors.cardElevated,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = folioColors.divider
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun CompactFilterStrip(
    state: LibraryUiState,
    onSelectFilter: (LibraryFilter) -> Unit,
    onCreateFolder: () -> Unit
) {
    val folioColors = LocalFolioColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterPill(
            label = "All (${state.allNotebooksCount})",
            selected = state.activeFilter == LibraryFilter.All,
            onClick = { onSelectFilter(LibraryFilter.All) }
        )
        FilterPill(
            label = "Favorites (${state.favoritesCount})",
            selected = state.activeFilter == LibraryFilter.Favorites,
            onClick = { onSelectFilter(LibraryFilter.Favorites) }
        )
        state.folders.forEach { folder ->
            FilterPill(
                label = folder.name,
                selected = state.activeFilter == LibraryFilter.FolderFilter(folder.id),
                onClick = { onSelectFilter(LibraryFilter.FolderFilter(folder.id)) }
            )
        }
        Surface(
            onClick = onCreateFolder,
            shape = RoundedCornerShape(18.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, folioColors.divider)
        ) {
            Text(
                text = "+ Folder",
                style = MaterialTheme.typography.labelMedium,
                color = folioColors.inkMuted,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val folioColors = LocalFolioColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else folioColors.toolbar,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else folioColors.divider
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun EmptyBookshelfState(
    isSearching: Boolean,
    onNewNotebook: () -> Unit,
    onImportPdf: () -> Unit
) {
    val folioColors = LocalFolioColors.current
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = folioColors.inkMuted.copy(alpha = 0.5f)
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = if (isSearching) "No matching notebooks" else "Your desk is clear",
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (isSearching) {
                    "Try a different search keyword."
                } else {
                    "Create a fresh notebook or import a PDF to annotate."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = folioColors.inkMuted
            )
            if (!isSearching) {
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onImportPdf) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import PDF")
                    }
                    Button(onClick = onNewNotebook) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create Notebook")
                    }
                }
            }
        }
    }
}
