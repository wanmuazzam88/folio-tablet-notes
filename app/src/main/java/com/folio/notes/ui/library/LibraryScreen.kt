package com.folio.notes.ui.library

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
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SettingsBrightness
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import com.folio.notes.model.AppThemeMode
import com.folio.notes.model.Notebook
import com.folio.notes.ui.theme.LocalFolioColors
import com.folio.notes.viewmodel.LibraryFilter
import com.folio.notes.viewmodel.LibraryUiState
import com.folio.notes.viewmodel.LibraryViewModel
import com.folio.notes.viewmodel.SortOrder

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onOpenNotebook: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val folioColors = LocalFolioColors.current

    var showCreateNotebook by remember { mutableStateOf(false) }
    var showCreateFolder by remember { mutableStateOf(false) }
    var notebookToRename by remember { mutableStateOf<Notebook?>(null) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(folioColors.desk)
    ) {
        val showPersistentSidebar = maxWidth >= 680.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (showPersistentSidebar) {
                LibrarySidebar(
                    state = state,
                    onSelectFilter = viewModel::selectFilter,
                    onCreateFolder = { showCreateFolder = true },
                    onDeleteFolder = viewModel::deleteFolder,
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
                    onNewNotebook = { showCreateNotebook = true },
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
                        onNewNotebook = { showCreateNotebook = true }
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
    onSelectFilter: (LibraryFilter) -> Unit,
    onCreateFolder: () -> Unit,
    onDeleteFolder: (String) -> Unit,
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
        Spacer(Modifier.height(12.dp))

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
    onNewNotebook: () -> Unit,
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
    onNewNotebook: () -> Unit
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
                    "Create a fresh notebook with your favorite paper template."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = folioColors.inkMuted
            )
            if (!isSearching) {
                Spacer(Modifier.height(18.dp))
                Button(onClick = onNewNotebook) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Create Notebook")
                }
            }
        }
    }
}
