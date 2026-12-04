package com.folio.notes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.folio.notes.ui.editor.NotebookEditorScreen
import com.folio.notes.ui.library.LibraryScreen
import com.folio.notes.ui.theme.FolioTheme
import com.folio.notes.viewmodel.LibraryViewModel
import com.folio.notes.viewmodel.NotebookEditorViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as FolioApplication
        val repository = app.repository
        val geminiSettingsStore = app.geminiSettingsStore

        setContent {
            val libraryViewModel: LibraryViewModel = viewModel(
                factory = LibraryViewModel.Factory(repository)
            )
            val libraryState by libraryViewModel.uiState.collectAsState()
            var openNotebookId by rememberSaveable { mutableStateOf<String?>(null) }

            FolioTheme(themeMode = libraryState.themeMode) {
                Crossfade(
                    targetState = openNotebookId,
                    animationSpec = tween(durationMillis = 220),
                    label = "ScreenTransition"
                ) { notebookId ->
                    if (notebookId == null) {
                        LibraryScreen(
                            viewModel = libraryViewModel,
                            onOpenNotebook = { id -> openNotebookId = id },
                            geminiSettingsStore = geminiSettingsStore
                        )
                    } else {
                        BackHandler {
                            openNotebookId = null
                        }
                        val editorViewModel: NotebookEditorViewModel = viewModel(
                            key = "editor_$notebookId",
                            factory = NotebookEditorViewModel.Factory(notebookId, repository)
                        )
                        NotebookEditorScreen(
                            viewModel = editorViewModel,
                            onBack = { openNotebookId = null },
                            onCycleTheme = libraryViewModel::cycleThemeMode,
                            geminiSettingsStore = geminiSettingsStore
                        )
                    }
                }
            }
        }
    }
}
