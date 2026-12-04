package com.folio.notes

import android.app.Application
import com.folio.notes.ai.GeminiSettingsStore
import com.folio.notes.ai.SharedPrefsGeminiSettingsStore
import com.folio.notes.data.FileNotebookRepository
import com.folio.notes.data.NotebookRepository
import java.io.File

class FolioApplication : Application() {

    val repository: NotebookRepository by lazy {
        FileNotebookRepository(
            storageFile = File(filesDir, "folio_library.json")
        )
    }

    val geminiSettingsStore: GeminiSettingsStore by lazy {
        SharedPrefsGeminiSettingsStore(this)
    }
}
