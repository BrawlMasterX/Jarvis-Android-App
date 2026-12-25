package com.example.jarvis

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Zustand der Modell-Bibliothek UI.
 *
 * @property availableModels Alle aktuell registrierten KI-Modelle.
 * @property currentModel Das zurzeit in der App ausgewählte Modell.
 * @property isImporting True, wenn derzeit ein lokaler Modell-Import (GGUF/BIN) läuft.
 * @property importProgress Der Fortschritt des Modell-Imports von 0.0f bis 1.0f (-1f falls inaktiv).
 * @property importFileName Name der Datei, die gerade importiert wird.
 */
data class ModelLibraryUiState(
    val availableModels: List<ModelInfo> = emptyList(),
    val currentModel: ModelInfo = ModelInfo.Simulation,
    val isImporting: Boolean = false,
    val importProgress: Float = -1f,
    val importFileName: String = ""
)

/**
 * Einmalige UI-Ereignisse, die von der Activity abgefangen werden (Navigation, Toasts, SAF-Intent).
 */
sealed interface ModelLibraryUiEvent {
    /** Navigiert zurück zur Hauptansicht ([MainActivity]). */
    data object NavigateToMain : ModelLibraryUiEvent

    /** Zeigt eine Toast-Nachricht auf dem Bildschirm an. */
    data class ShowToast(val message: String, val isLong: Boolean = false) : ModelLibraryUiEvent

    /** Fordert die Activity auf, den Dateiauswahl-Dialog (Storage Access Framework) zu öffnen. */
    data object RequestFilePicker : ModelLibraryUiEvent
}

/**
 * ViewModel für die Modell-Bibliothek.
 *
 * Kapselt alle Geschäftslogiken für:
 *  - Importieren lokaler GGUF/BIN-Modelle
 *  - Speichern von Ollama Remote-Modellen
 *  - Aktualisieren von Modell-Metadaten
 *  - Löschen und Auswählen von Modellen
 *
 * Stellt den UI-Status reaktiv über [uiState] und Einmal-Events über [uiEvent] bereit.
 */
@HiltViewModel
class ModelLibraryViewModel @Inject constructor(
    private val modelManager: ModelManager
) : ViewModel() {

    private val _importState = MutableStateFlow(ImportInternalState())
    private val _uiEventChannel = Channel<ModelLibraryUiEvent>(Channel.BUFFERED)

    /** Stream einmaliger UI-Events. */
    val uiEvent = _uiEventChannel.receiveAsFlow()

    /** Temporärer Speicher für die Metadaten des bevorstehenden Datei-Imports. */
    private var pendingImportName: String? = null
    private var pendingImportDesc: String? = null
    private var pendingImportFiles: Boolean = false
    private var pendingImportVision: Boolean = false
    private var pendingImportThinking: Boolean = false

    /**
     * Reaktiver UI-Zustand, kombinierend verfügbare/aktuelle Modelle aus dem [ModelManager]
     * mit dem lokalen Import-Fortschritt.
     */
    val uiState: StateFlow<ModelLibraryUiState> = combine(
        modelManager.availableModels,
        modelManager.currentModel,
        _importState
    ) { available, current, importState ->
        ModelLibraryUiState(
            availableModels = available,
            currentModel = current,
            isImporting = importState.isImporting,
            importProgress = importState.importProgress,
            importFileName = importState.importFileName
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ModelLibraryUiState(
            availableModels = modelManager.availableModels.value,
            currentModel = modelManager.currentModel.value
        )
    )

    /**
     * Bereitet den Import-Vorgang vor, speichert temporäre Metadaten und fordert die Öffnung des SAF-Dateipickers an.
     */
    fun prepareFileImport(
        customName: String?,
        description: String?,
        supportsFileUploads: Boolean,
        supportsVision: Boolean,
        supportsThinking: Boolean
    ) {
        pendingImportName = customName
        pendingImportDesc = description
        pendingImportFiles = supportsFileUploads
        pendingImportVision = supportsVision
        pendingImportThinking = supportsThinking

        sendEvent(ModelLibraryUiEvent.RequestFilePicker)
    }

    /**
     * Verarbeitet das Auswahlergebnis des SAF-Dateipickers.
     *
     * @param uri Die ausgewählte Datei-URI oder null, falls der Vorgang abgebrochen wurde.
     */
    fun onFileSelected(uri: Uri?) {
        if (uri == null) return

        if (!modelManager.validateModelFile(uri)) {
            sendEvent(ModelLibraryUiEvent.ShowToast("Ungültige Datei! Bitte .gguf/.bin wählen.", isLong = true))
            return
        }

        val fileName = modelManager.getFileName(uri)
        _importState.update {
            ImportInternalState(
                isImporting = true,
                importProgress = 0f,
                importFileName = fileName
            )
        }

        viewModelScope.launch {
            try {
                val success = modelManager.saveModelUri(
                    uri = uri,
                    customName = pendingImportName,
                    description = pendingImportDesc,
                    supportsFileUploads = pendingImportFiles,
                    supportsVision = pendingImportVision,
                    supportsThinking = pendingImportThinking,
                    onProgress = { progress ->
                        _importState.update { it.copy(importProgress = progress) }
                    }
                )

                if (success) {
                    sendEvent(ModelLibraryUiEvent.ShowToast("Modell erfolgreich geladen!"))
                    sendEvent(ModelLibraryUiEvent.NavigateToMain)
                } else {
                    sendEvent(ModelLibraryUiEvent.ShowToast("Modellname bereits vergeben!", isLong = true))
                }
            } finally {
                // Import-Status in jedem Fall zurücksetzen (auch bei Abbruch/Exception)
                resetImportState()
                clearPendingImportMetadata()
            }
        }
    }

    /**
     * Speichert ein neues Ollama Remote-Modell.
     */
    fun saveRemoteModel(
        url: String,
        remoteModelName: String?,
        customName: String?,
        description: String?,
        supportsFileUploads: Boolean,
        supportsVision: Boolean,
        supportsThinking: Boolean
    ) {
        viewModelScope.launch {
            val success = modelManager.saveRemoteModel(
                url = url,
                remoteModelName = remoteModelName,
                customName = customName,
                description = description,
                supportsFileUploads = supportsFileUploads,
                supportsVision = supportsVision,
                supportsThinking = supportsThinking
            )
            if (success) {
                sendEvent(ModelLibraryUiEvent.ShowToast("Ollama Modell hinzugefügt!"))
                sendEvent(ModelLibraryUiEvent.NavigateToMain)
            } else {
                sendEvent(ModelLibraryUiEvent.ShowToast("Fehler beim Speichern des Modells!", isLong = true))
            }
        }
    }

    /**
     * Überprüft, ob AICore / Gemini Nano auf dem Gerät verfügbar ist.
     */
    fun checkAiCoreStatus(onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val result = modelManager.checkAiCoreAvailability()
            if (result.isSuccess) {
                onResult(true, result.getOrNull() ?: "AICore verfügbar")
            } else {
                onResult(false, result.exceptionOrNull()?.message ?: "AICore nicht verfügbar auf diesem Gerät")
            }
        }
    }

    /**
     * Speichert das AICore Modell.
     */
    fun saveAiCoreModel() {
        viewModelScope.launch {
            val success = modelManager.saveAiCoreModel()
            if (success) {
                sendEvent(ModelLibraryUiEvent.ShowToast("AICore hinzugefügt!"))
                sendEvent(ModelLibraryUiEvent.NavigateToMain)
            } else {
                sendEvent(ModelLibraryUiEvent.ShowToast("Fehler beim Hinzufügen von AICore!", isLong = true))
            }
        }
    }

    /**
     * Löscht ein Modell aus der Modellverwaltung.
     */
    fun deleteModel(modelInfo: ModelInfo) {
        viewModelScope.launch {
            modelManager.removeModel(modelInfo.id)
            sendEvent(ModelLibraryUiEvent.ShowToast("Gelöscht"))
        }
    }

    /**
     * Aktualisiert die Metadaten eines bestehenden Modells.
     */
    fun updateModelMetadata(
        path: String,
        customName: String?,
        description: String?,
        supportsFileUploads: Boolean,
        supportsVision: Boolean,
        supportsThinking: Boolean,
        remoteUrl: String?,
        remoteModelName: String?
    ) {
        viewModelScope.launch {
            modelManager.updateModelMetadata(
                path = path,
                customName = customName,
                description = description,
                supportsFileUploads = supportsFileUploads,
                supportsVision = supportsVision,
                supportsThinking = supportsThinking,
                remoteUrl = remoteUrl,
                remoteModelName = remoteModelName
            )
            sendEvent(ModelLibraryUiEvent.ShowToast("Modell aktualisiert"))
        }
    }

    /**
     * Wählt ein Modell als aktives Hauptmodell aus.
     */
    fun selectModel(modelInfo: ModelInfo) {
        viewModelScope.launch {
            if (modelInfo.isSimulation) {
                modelManager.switchToSimulation()
                sendEvent(ModelLibraryUiEvent.ShowToast("Simulation ausgewählt"))
            } else {
                modelManager.switchModel(modelInfo.id)
                sendEvent(ModelLibraryUiEvent.ShowToast("Modell '${modelInfo.displayName}' ausgewählt"))
            }
            sendEvent(ModelLibraryUiEvent.NavigateToMain)
        }
    }

    private fun sendEvent(event: ModelLibraryUiEvent) {
        viewModelScope.launch {
            _uiEventChannel.send(event)
        }
    }

    private fun resetImportState() {
        _importState.update { ImportInternalState() }
    }

    private fun clearPendingImportMetadata() {
        pendingImportName = null
        pendingImportDesc = null
        pendingImportFiles = false
        pendingImportVision = false
        pendingImportThinking = false
    }

    private data class ImportInternalState(
        val isImporting: Boolean = false,
        val importProgress: Float = -1f,
        val importFileName: String = ""
    )
}