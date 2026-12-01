package com.uppergrades.videoprodpro.ui.scenes

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.uppergrades.videoprodpro.VideoProdProApp
import com.uppergrades.videoprodpro.data.Scene
import com.uppergrades.videoprodpro.data.Take
import com.uppergrades.videoprodpro.domain.ZipScriptImporter
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ScenesViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as VideoProdProApp).container
    private val sceneRepository = container.sceneRepository
    val takeStorageManager = container.takeStorageManager

    val scenes: StateFlow<List<Scene>> = sceneRepository.scenes

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun importZipUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = getApplication<Application>().contentResolver.openInputStream(uri)
                        ?: error("Unable to open selected ZIP file")
                    stream.use { ZipScriptImporter.importFromZip(it) }
                }
            }
            result.onSuccess { drafts ->
                if (drafts.isEmpty()) {
                    _messages.tryEmit("No .txt or .md script files found in that ZIP")
                } else {
                    sceneRepository.addImportedScenes(drafts)
                    val label = if (drafts.size == 1) "1 scene" else "${drafts.size} scenes"
                    _messages.tryEmit("Imported $label from ZIP")
                }
            }.onFailure { err ->
                _messages.tryEmit("ZIP import failed: ${err.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun importSingleTextUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = getApplication<Application>().contentResolver
                    val displayName = queryDisplayName(uri) ?: "Imported Script.md"
                    val stream = resolver.openInputStream(uri)
                        ?: error("Unable to open selected file")
                    val raw = stream.use { it.readBytes().toString(StandardCharsets.UTF_8) }
                    ZipScriptImporter.importSingleText(displayName, raw)
                }
            }
            result.onSuccess { draft ->
                sceneRepository.addImportedScenes(listOf(draft))
                _messages.tryEmit("Imported \"${draft.title}\"")
            }.onFailure { err ->
                _messages.tryEmit("File import failed: ${err.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun createScene(title: String, rawScript: String) {
        viewModelScope.launch {
            val created = sceneRepository.createScene(title, rawScript)
            _messages.tryEmit("Added \"${created.title}\"")
        }
    }

    fun updateScene(sceneId: String, title: String, rawScript: String) {
        viewModelScope.launch {
            sceneRepository.updateScene(sceneId, title, rawScript)
            _messages.tryEmit("Updated scene")
        }
    }

    fun deleteScene(sceneId: String) {
        viewModelScope.launch {
            sceneRepository.deleteScene(sceneId)
            _messages.tryEmit("Scene deleted")
        }
    }

    fun deleteAllScenes() {
        viewModelScope.launch {
            sceneRepository.deleteAllScenes()
            _messages.tryEmit("All scenes cleared")
        }
    }

    fun moveScene(sceneId: String, moveUp: Boolean) {
        viewModelScope.launch {
            sceneRepository.moveScene(sceneId, moveUp)
        }
    }

    fun loadSampleScenes() {
        viewModelScope.launch {
            sceneRepository.loadSampleScenes()
            _messages.tryEmit("Added 2 sample scenes")
        }
    }

    fun deleteTake(sceneId: String, takeId: String) {
        viewModelScope.launch {
            sceneRepository.deleteTake(sceneId, takeId)
            _messages.tryEmit("Take deleted")
        }
    }

    fun exportTakeToPhotos(sceneId: String, take: Take) {
        viewModelScope.launch {
            val res = takeStorageManager.exportTakeToPhotos(take)
            res.onSuccess { uri ->
                sceneRepository.markTakeExported(sceneId, take.id, uri.toString())
                _messages.tryEmit("Exported \"${take.displayName}\" to Photos (Movies/VideoProdPro)")
            }.onFailure { err ->
                _messages.tryEmit("Export failed: ${err.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun exportAllTakesToPhotos(scene: Scene) {
        viewModelScope.launch {
            val pending = scene.takes.filterNot { it.isExportedToPhotos }
            val targets = pending.ifEmpty { scene.takes }
            if (targets.isEmpty()) {
                _messages.tryEmit("No takes to export")
                return@launch
            }
            var exportedCount = 0
            for (take in targets) {
                val res = takeStorageManager.exportTakeToPhotos(take)
                res.onSuccess { uri ->
                    sceneRepository.markTakeExported(scene.id, take.id, uri.toString())
                    exportedCount++
                }
            }
            _messages.tryEmit("Exported $exportedCount of ${targets.size} takes to Photos")
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        val resolver = getApplication<Application>().contentResolver
        return resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else {
                null
            }
        }
    }
}
