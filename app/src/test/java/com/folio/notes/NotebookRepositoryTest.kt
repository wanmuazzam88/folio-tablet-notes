package com.folio.notes

import com.folio.notes.data.FileNotebookRepository
import com.folio.notes.model.AppThemeMode
import com.folio.notes.model.NotebookCover
import com.folio.notes.model.PaperTemplate
import com.folio.notes.model.PaperTone
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class NotebookRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun persistsAndReloadsNotebooksFoldersAndPreferences() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val file = File(tempFolder.root, "library.json")

        val repo = FileNotebookRepository(file, ioDispatcher = dispatcher, seedIfMissing = false)
        repo.load()

        val folder = repo.createFolder("Architecture")
        val nb = repo.createNotebook(
            title = "Tablet Sketchbook",
            cover = NotebookCover.SAGE,
            template = PaperTemplate.DOTTED,
            paperTone = PaperTone.CREAM_VINTAGE,
            folderId = folder.id
        )
        repo.toggleFavorite(nb.id)
        repo.setThemeMode(AppThemeMode.DARK)
        repo.setStylusOnlyMode(true)

        // Reload in a brand new repository instance pointing at the same file
        val reloaded = FileNotebookRepository(file, ioDispatcher = dispatcher, seedIfMissing = false)
        reloaded.load()

        val snapshot = reloaded.libraryState.value
        assertEquals(AppThemeMode.DARK, snapshot.themeMode)
        assertTrue(snapshot.stylusOnlyMode)
        assertEquals(1, snapshot.folders.size)
        assertEquals("Architecture", snapshot.folders.first().name)
        assertEquals(1, snapshot.notebooks.size)
        val loadedNb = snapshot.notebooks.first()
        assertEquals("Tablet Sketchbook", loadedNb.title)
        assertEquals(NotebookCover.SAGE, loadedNb.cover)
        assertEquals(PaperTemplate.DOTTED, loadedNb.defaultTemplate)
        assertEquals(PaperTone.CREAM_VINTAGE, loadedNb.defaultPaperTone)
        assertTrue(loadedNb.isFavorite)
    }

    @Test
    fun duplicateAndDeleteNotebookWorkCorrectly() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val file = File(tempFolder.root, "library2.json")

        val repo = FileNotebookRepository(file, ioDispatcher = dispatcher, seedIfMissing = false)
        repo.load()

        val original = repo.createNotebook(
            title = "Drafts",
            cover = NotebookCover.TERRACOTTA,
            template = PaperTemplate.RULED,
            paperTone = PaperTone.WARM_IVORY,
            folderId = null
        )

        val copy = repo.duplicateNotebook(original.id)
        assertNotNull(copy)
        assertEquals(2, repo.libraryState.value.notebooks.size)
        assertEquals("Drafts (Copy)", copy?.title)

        repo.deleteNotebook(original.id)
        assertEquals(1, repo.libraryState.value.notebooks.size)
        assertEquals(copy?.id, repo.libraryState.value.notebooks.first().id)
    }
}
