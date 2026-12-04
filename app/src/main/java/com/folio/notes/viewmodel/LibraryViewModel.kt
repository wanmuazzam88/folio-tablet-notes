package com.folio.notes.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.folio.notes.data.NotebookRepository
import com.folio.notes.model.AppThemeMode
import com.folio.notes.model.Folder
import com.folio.notes.model.NotePage
import com.folio.notes.model.Notebook
import com.folio.notes.model.NotebookCover
import com.folio.notes.model.PaperTemplate
import com.folio.notes.model.PaperTone
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface LibraryFilter {
    data object All : LibraryFilter
    data object Favorites : LibraryFilter
    data class FolderFilter(val folderId: String) : LibraryFilter
}

enum class SortOrder(val displayName: String) {
    RECENT("Last Edited"),
    TITLE("Title A–Z"),
    CREATED("Date Created")
}

data class LibraryUiState(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val folders: List<Folder> = emptyList(),
    val allNotebooksCount: Int = 0,
    val favoritesCount: Int = 0,
    val filteredNotebooks: List<Notebook> = emptyList(),
    val activeFilter: LibraryFilter = LibraryFilter.All,
    val searchQuery: String = "",
    val sortOrder: SortOrder = SortOrder.RECENT,
    val isLoading: Boolean = true
)

class LibraryViewModel(
    private val repository: NotebookRepository
) : ViewModel() {

    private val activeFilter = MutableStateFlow<LibraryFilter>(LibraryFilter.All)
    private val searchQuery = MutableStateFlow("")
    private val sortOrder = MutableStateFlow(SortOrder.RECENT)
    private val isLoaded = MutableStateFlow(false)

    val uiState: StateFlow<LibraryUiState> = combine(
        repository.libraryState,
        activeFilter,
        searchQuery,
        sortOrder,
        isLoaded
    ) { snapshot, filter, query, sort, loaded ->
        val trimmedQuery = query.trim().lowercase()

        val filtered = snapshot.notebooks
            .filter { nb ->
                when (filter) {
                    LibraryFilter.All -> true
                    LibraryFilter.Favorites -> nb.isFavorite
                    is LibraryFilter.FolderFilter -> nb.folderId == filter.folderId
                }
            }
            .filter { nb ->
                trimmedQuery.isEmpty() || nb.title.lowercase().contains(trimmedQuery)
            }
            .let { list ->
                when (sort) {
                    SortOrder.RECENT -> list.sortedByDescending { it.updatedAt }
                    SortOrder.TITLE -> list.sortedBy { it.title.lowercase() }
                    SortOrder.CREATED -> list.sortedByDescending { it.createdAt }
                }
            }

        LibraryUiState(
            themeMode = snapshot.themeMode,
            folders = snapshot.folders,
            allNotebooksCount = snapshot.notebooks.size,
            favoritesCount = snapshot.notebooks.count { it.isFavorite },
            filteredNotebooks = filtered,
            activeFilter = filter,
            searchQuery = query,
            sortOrder = sort,
            isLoading = !loaded
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LibraryUiState()
    )

    init {
        viewModelScope.launch {
            repository.load()
            isLoaded.value = true
        }
    }

    fun selectFilter(filter: LibraryFilter) {
        activeFilter.value = filter
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun setSortOrder(order: SortOrder) {
        sortOrder.value = order
    }

    fun cycleThemeMode() {
        val current = repository.libraryState.value.themeMode
        val next = when (current) {
            AppThemeMode.SYSTEM -> AppThemeMode.LIGHT
            AppThemeMode.LIGHT -> AppThemeMode.DARK
            AppThemeMode.DARK -> AppThemeMode.SYSTEM
        }
        viewModelScope.launch {
            repository.setThemeMode(next)
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun createNotebook(
        title: String,
        cover: NotebookCover,
        template: PaperTemplate,
        paperTone: PaperTone,
        folderId: String?,
        onCreated: (Notebook) -> Unit = {}
    ) {
        viewModelScope.launch {
            val resolvedFolder = folderId ?: (activeFilter.value as? LibraryFilter.FolderFilter)?.folderId
            val created = repository.createNotebook(
                title = title,
                cover = cover,
                template = template,
                paperTone = paperTone,
                folderId = resolvedFolder
            )
            onCreated(created)
        }
    }

    fun importPdfNotebook(
        title: String,
        pages: List<NotePage>,
        onImported: (Notebook) -> Unit = {}
    ) {
        viewModelScope.launch {
            val resolvedFolder = (activeFilter.value as? LibraryFilter.FolderFilter)?.folderId
            val created = repository.importPdfNotebook(
                title = title,
                pages = pages,
                folderId = resolvedFolder
            )
            onImported(created)
        }
    }

    fun deleteNotebook(notebookId: String) {
        viewModelScope.launch {
            repository.deleteNotebook(notebookId)
        }
    }

    fun duplicateNotebook(notebookId: String) {
        viewModelScope.launch {
            repository.duplicateNotebook(notebookId)
        }
    }

    fun toggleFavorite(notebookId: String) {
        viewModelScope.launch {
            repository.toggleFavorite(notebookId)
        }
    }

    fun renameNotebook(notebookId: String, newTitle: String) {
        viewModelScope.launch {
            repository.renameNotebook(notebookId, newTitle)
        }
    }

    fun moveNotebookToFolder(notebookId: String, folderId: String?) {
        viewModelScope.launch {
            repository.moveNotebookToFolder(notebookId, folderId)
        }
    }

    fun createFolder(name: String) {
        viewModelScope.launch {
            repository.createFolder(name)
        }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch {
            if ((activeFilter.value as? LibraryFilter.FolderFilter)?.folderId == folderId) {
                activeFilter.value = LibraryFilter.All
            }
            repository.deleteFolder(folderId)
        }
    }

    class Factory(private val repository: NotebookRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LibraryViewModel(repository) as T
        }
    }
}
