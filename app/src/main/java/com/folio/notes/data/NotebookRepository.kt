package com.folio.notes.data

import com.folio.notes.model.AppThemeMode
import com.folio.notes.model.Folder
import com.folio.notes.model.LibrarySnapshot
import com.folio.notes.model.NotePage
import com.folio.notes.model.Notebook
import com.folio.notes.model.NotebookCover
import com.folio.notes.model.PageScrollMode
import com.folio.notes.model.PaperTemplate
import com.folio.notes.model.PaperTone
import com.folio.notes.model.PenSettings
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

interface NotebookRepository {
    val libraryState: StateFlow<LibrarySnapshot>

    suspend fun load()
    suspend fun createNotebook(
        title: String,
        cover: NotebookCover,
        template: PaperTemplate,
        paperTone: PaperTone,
        folderId: String?
    ): Notebook

    suspend fun importPdfNotebook(
        title: String,
        pages: List<NotePage>,
        folderId: String?
    ): Notebook

    suspend fun updateNotebook(notebook: Notebook)
    suspend fun deleteNotebook(notebookId: String)
    suspend fun duplicateNotebook(notebookId: String): Notebook?
    suspend fun toggleFavorite(notebookId: String)
    suspend fun renameNotebook(notebookId: String, newTitle: String)
    suspend fun moveNotebookToFolder(notebookId: String, folderId: String?)

    suspend fun createFolder(name: String): Folder
    suspend fun deleteFolder(folderId: String)

    suspend fun setThemeMode(mode: AppThemeMode)
    suspend fun setStylusOnlyMode(enabled: Boolean)
    suspend fun setPageScrollMode(mode: PageScrollMode)
    suspend fun setPenSettings(settings: PenSettings)
}

class FileNotebookRepository(
    private val storageFile: File,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val seedIfMissing: Boolean = true
) : NotebookRepository {

    private val json = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val writeMutex = Mutex()

    private val _libraryState = MutableStateFlow(LibrarySnapshot())
    override val libraryState: StateFlow<LibrarySnapshot> = _libraryState.asStateFlow()

    override suspend fun load() {
        val loaded = withContext(ioDispatcher) {
            if (storageFile.exists() && storageFile.length() > 0L) {
                runCatching {
                    json.decodeFromString<LibrarySnapshot>(storageFile.readText())
                }.getOrNull()
            } else {
                null
            }
        }

        if (loaded != null) {
            _libraryState.value = loaded
        } else if (seedIfMissing) {
            val initial = SampleNotebookFactory.createInitialLibrary()
            _libraryState.value = initial
            persist(initial)
        }
    }

    override suspend fun createNotebook(
        title: String,
        cover: NotebookCover,
        template: PaperTemplate,
        paperTone: PaperTone,
        folderId: String?
    ): Notebook {
        val now = System.currentTimeMillis()
        val notebook = Notebook(
            id = UUID.randomUUID().toString(),
            title = title.trim().ifEmpty { "Untitled Notebook" },
            folderId = folderId,
            cover = cover,
            defaultTemplate = template,
            defaultPaperTone = paperTone,
            createdAt = now,
            updatedAt = now,
            pages = listOf(
                NotePage(
                    id = UUID.randomUUID().toString(),
                    template = template,
                    paperTone = paperTone
                )
            )
        )
        mutateAndPersist { snapshot ->
            snapshot.copy(notebooks = listOf(notebook) + snapshot.notebooks)
        }
        return notebook
    }

    override suspend fun importPdfNotebook(
        title: String,
        pages: List<NotePage>,
        folderId: String?
    ): Notebook {
        val now = System.currentTimeMillis()
        val resolvedPages = if (pages.isNotEmpty()) pages else listOf(NotePage())
        val notebook = Notebook(
            id = UUID.randomUUID().toString(),
            title = title.trim().ifEmpty { "Imported PDF" },
            folderId = folderId,
            cover = NotebookCover.SLATE,
            defaultTemplate = PaperTemplate.BLANK,
            defaultPaperTone = PaperTone.SOFT_WHITE,
            createdAt = now,
            updatedAt = now,
            pages = resolvedPages
        )
        mutateAndPersist { snapshot ->
            snapshot.copy(notebooks = listOf(notebook) + snapshot.notebooks)
        }
        return notebook
    }

    override suspend fun updateNotebook(notebook: Notebook) {
        val updated = notebook.copy(updatedAt = System.currentTimeMillis())
        mutateAndPersist { snapshot ->
            val exists = snapshot.notebooks.any { it.id == updated.id }
            val nextList = if (exists) {
                snapshot.notebooks.map { if (it.id == updated.id) updated else it }
            } else {
                listOf(updated) + snapshot.notebooks
            }
            snapshot.copy(notebooks = nextList)
        }
    }

    override suspend fun deleteNotebook(notebookId: String) {
        mutateAndPersist { snapshot ->
            snapshot.copy(notebooks = snapshot.notebooks.filterNot { it.id == notebookId })
        }
    }

    override suspend fun duplicateNotebook(notebookId: String): Notebook? {
        val original = _libraryState.value.notebooks.find { it.id == notebookId } ?: return null
        val now = System.currentTimeMillis()
        val copy = original.copy(
            id = UUID.randomUUID().toString(),
            title = "${original.title} (Copy)",
            createdAt = now,
            updatedAt = now,
            pages = original.pages.map { page ->
                page.copy(
                    id = UUID.randomUUID().toString(),
                    strokes = page.strokes.map { it.copy(id = UUID.randomUUID().toString()) },
                    shapes = page.shapes.map { it.copy(id = UUID.randomUUID().toString()) },
                    textAnnotations = page.textAnnotations.map { it.copy(id = UUID.randomUUID().toString()) }
                )
            }
        )
        mutateAndPersist { snapshot ->
            snapshot.copy(notebooks = listOf(copy) + snapshot.notebooks)
        }
        return copy
    }

    override suspend fun toggleFavorite(notebookId: String) {
        mutateAndPersist { snapshot ->
            snapshot.copy(
                notebooks = snapshot.notebooks.map { nb ->
                    if (nb.id == notebookId) nb.copy(isFavorite = !nb.isFavorite) else nb
                }
            )
        }
    }

    override suspend fun renameNotebook(notebookId: String, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        mutateAndPersist { snapshot ->
            snapshot.copy(
                notebooks = snapshot.notebooks.map { nb ->
                    if (nb.id == notebookId) {
                        nb.copy(title = clean, updatedAt = System.currentTimeMillis())
                    } else {
                        nb
                    }
                }
            )
        }
    }

    override suspend fun moveNotebookToFolder(notebookId: String, folderId: String?) {
        mutateAndPersist { snapshot ->
            snapshot.copy(
                notebooks = snapshot.notebooks.map { nb ->
                    if (nb.id == notebookId) nb.copy(folderId = folderId) else nb
                }
            )
        }
    }

    override suspend fun createFolder(name: String): Folder {
        val folder = Folder(
            id = UUID.randomUUID().toString(),
            name = name.trim().ifEmpty { "New Folder" }
        )
        mutateAndPersist { snapshot ->
            snapshot.copy(folders = snapshot.folders + folder)
        }
        return folder
    }

    override suspend fun deleteFolder(folderId: String) {
        mutateAndPersist { snapshot ->
            snapshot.copy(
                folders = snapshot.folders.filterNot { it.id == folderId },
                notebooks = snapshot.notebooks.map { nb ->
                    if (nb.folderId == folderId) nb.copy(folderId = null) else nb
                }
            )
        }
    }

    override suspend fun setThemeMode(mode: AppThemeMode) {
        mutateAndPersist { snapshot ->
            snapshot.copy(themeMode = mode)
        }
    }

    override suspend fun setStylusOnlyMode(enabled: Boolean) {
        mutateAndPersist { snapshot ->
            snapshot.copy(stylusOnlyMode = enabled)
        }
    }

    override suspend fun setPageScrollMode(mode: PageScrollMode) {
        mutateAndPersist { snapshot ->
            snapshot.copy(pageScrollMode = mode)
        }
    }

    override suspend fun setPenSettings(settings: PenSettings) {
        mutateAndPersist { snapshot ->
            snapshot.copy(penSettings = settings)
        }
    }

    private suspend fun mutateAndPersist(transform: (LibrarySnapshot) -> LibrarySnapshot) {
        var nextSnapshot: LibrarySnapshot? = null
        _libraryState.update { current ->
            val updated = transform(current)
            nextSnapshot = updated
            updated
        }
        nextSnapshot?.let { persist(it) }
    }

    private suspend fun persist(snapshot: LibrarySnapshot) {
        writeMutex.withLock {
            withContext(ioDispatcher) {
                storageFile.parentFile?.mkdirs()
                val tmpFile = File(storageFile.parentFile, "${storageFile.name}.tmp")
                tmpFile.writeText(json.encodeToString(snapshot))
                if (!tmpFile.renameTo(storageFile)) {
                    storageFile.writeText(tmpFile.readText())
                    tmpFile.delete()
                }
            }
        }
    }
}
