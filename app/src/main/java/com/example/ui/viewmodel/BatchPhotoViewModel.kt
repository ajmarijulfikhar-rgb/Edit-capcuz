package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BatchItemStatus
import com.example.data.model.BatchPhotoItem
import com.example.data.model.BatchPhotoSettings
import com.example.data.model.BatchResizeMode
import com.example.data.model.BatchResultSummary
import com.example.data.model.ImageOutputFormat
import com.example.media.MediaUtils
import com.example.media.PhotoProcessingEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class BatchPhotoUiState(
    val items: List<BatchPhotoItem> = emptyList(),
    val selectedPreviewIndex: Int = 0,
    val previewBitmap: Bitmap? = null,
    val isLoadingSelection: Boolean = false,
    val isRenderingPreview: Boolean = false,
    val settings: BatchPhotoSettings = BatchPhotoSettings(),
    val isProcessing: Boolean = false,
    val processedCount: Int = 0,
    val currentFileLabel: String = "",
    val summary: BatchResultSummary? = null,
    val errorMessage: String? = null,
)

class BatchPhotoViewModel(application: Application) : AndroidViewModel(application) {

    private val engine = PhotoProcessingEngine(application)
    private var previewJob: Job? = null
    private var batchJob: Job? = null
    @Volatile private var cancelFlag = false

    private val _uiState = MutableStateFlow(BatchPhotoUiState())
    val uiState: StateFlow<BatchPhotoUiState> = _uiState.asStateFlow()

    fun addPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoadingSelection = true, errorMessage = null, summary = null) }
            val ctx = getApplication<Application>()
            val existingUris = _uiState.value.items.map { it.uriString }.toSet()
            val added = mutableListOf<BatchPhotoItem>()
            val failures = mutableListOf<String>()

            uris.forEach { uri ->
                if (uri.toString() in existingUris) return@forEach
                MediaUtils.tryTakePersistableReadPermission(ctx, uri)
                MediaUtils.inspectImage(ctx, uri).fold(
                    onSuccess = { meta ->
                        added.add(
                            BatchPhotoItem(
                                uriString = uri.toString(),
                                displayName = meta.displayName,
                                originalWidth = meta.width,
                                originalHeight = meta.height,
                                sizeBytes = meta.sizeBytes,
                            )
                        )
                    },
                    onFailure = { err ->
                        failures.add(err.message ?: "Unsupported image")
                    },
                )
            }
            withContext(Dispatchers.Main) {
                _uiState.update { state ->
                    val merged = state.items + added
                    state.copy(
                        items = merged,
                        selectedPreviewIndex = state.selectedPreviewIndex.coerceIn(0, (merged.size - 1).coerceAtLeast(0)),
                        isLoadingSelection = false,
                        errorMessage = if (failures.isNotEmpty()) failures.joinToString("\n") else null,
                    )
                }
                schedulePreview(debounceMs = 0L)
            }
        }
    }

    fun selectPreviewItem(index: Int) {
        _uiState.update { state ->
            if (index in state.items.indices) state.copy(selectedPreviewIndex = index) else state
        }
        schedulePreview(debounceMs = 0L)
    }

    fun removeItem(index: Int) {
        _uiState.update { state ->
            val updated = state.items.toMutableList()
            if (index !in updated.indices) return@update state
            updated.removeAt(index)
            state.copy(
                items = updated,
                selectedPreviewIndex = state.selectedPreviewIndex.coerceAtMost((updated.size - 1).coerceAtLeast(0)),
                previewBitmap = if (updated.isEmpty()) null else state.previewBitmap,
            )
        }
        schedulePreview(debounceMs = 0L)
    }

    fun clearAll() {
        _uiState.update {
            it.copy(items = emptyList(), previewBitmap = null, selectedPreviewIndex = 0, summary = null, processedCount = 0)
        }
    }

    fun setBrightness(value: Float) {
        _uiState.update { it.copy(settings = it.settings.copy(brightness = value.coerceIn(-100f, 100f))) }
        schedulePreview()
    }

    fun setContrast(value: Float) {
        _uiState.update { it.copy(settings = it.settings.copy(contrast = value.coerceIn(-100f, 100f))) }
        schedulePreview()
    }

    fun rotateBatchBy(delta: Int) {
        _uiState.update {
            val rot = ((it.settings.rotationDegrees + delta) % 360 + 360) % 360
            it.copy(settings = it.settings.copy(rotationDegrees = rot))
        }
        schedulePreview(debounceMs = 0L)
    }

    fun toggleFlipHorizontal() {
        _uiState.update { it.copy(settings = it.settings.copy(flipHorizontal = !it.settings.flipHorizontal)) }
        schedulePreview(debounceMs = 0L)
    }

    fun setResizeMode(mode: BatchResizeMode) {
        _uiState.update { it.copy(settings = it.settings.copy(resizeMode = mode)) }
        schedulePreview(debounceMs = 0L)
    }

    fun setMaxEdgePx(edge: Int) {
        _uiState.update { it.copy(settings = it.settings.copy(maxEdgePx = edge.coerceIn(240, 4096))) }
        schedulePreview(debounceMs = 40L)
    }

    fun setScalePercent(pct: Int) {
        _uiState.update { it.copy(settings = it.settings.copy(scalePercent = pct.coerceIn(10, 100))) }
        schedulePreview(debounceMs = 40L)
    }

    fun setPresetId(presetId: String) {
        _uiState.update { it.copy(settings = it.settings.copy(presetId = presetId)) }
        schedulePreview(debounceMs = 0L)
    }

    fun setOutputFormat(format: ImageOutputFormat) {
        _uiState.update { it.copy(settings = it.settings.copy(outputFormat = format)) }
    }

    fun setJpgQuality(quality: Int) {
        _uiState.update { it.copy(settings = it.settings.copy(jpgQuality = quality.coerceIn(50, 100))) }
    }

    fun setFilePrefix(prefix: String) {
        _uiState.update { it.copy(settings = it.settings.copy(filePrefix = prefix)) }
    }

    fun resetAdjustments() {
        _uiState.update {
            it.copy(
                settings = it.settings.copy(
                    brightness = 0f,
                    contrast = 0f,
                    rotationDegrees = 0,
                    flipHorizontal = false,
                    flipVertical = false,
                )
            )
        }
        schedulePreview(debounceMs = 0L)
    }

    fun startBatchProcessing() {
        val currentItems = _uiState.value.items
        if (currentItems.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Please select at least one photo.") }
            return
        }
        cancelFlag = false
        val resetItems = currentItems.map { it.copy(status = BatchItemStatus.PENDING, errorMessage = null) }
        _uiState.update {
            it.copy(
                items = resetItems,
                isProcessing = true,
                processedCount = 0,
                currentFileLabel = resetItems.first().displayName,
                summary = null,
                errorMessage = null,
            )
        }

        val settings = _uiState.value.settings
        batchJob = viewModelScope.launch {
            val summary = engine.processBatch(
                items = resetItems,
                settings = settings,
                isCancelled = { cancelFlag },
                onItemUpdate = { index, status, error ->
                    viewModelScope.launch(Dispatchers.Main) {
                        _uiState.update { state ->
                            val list = state.items.toMutableList()
                            if (index in list.indices) {
                                list[index] = list[index].copy(status = status, errorMessage = error)
                            }
                            val doneCount = list.count {
                                it.status == BatchItemStatus.DONE || it.status == BatchItemStatus.FAILED
                            }
                            val label = list.getOrNull(index)?.displayName ?: state.currentFileLabel
                            state.copy(
                                items = list,
                                processedCount = doneCount,
                                currentFileLabel = label,
                            )
                        }
                    }
                },
            )
            _uiState.update {
                it.copy(
                    isProcessing = false,
                    summary = if (cancelFlag) null else summary,
                    errorMessage = if (cancelFlag) "Batch processing cancelled." else null,
                )
            }
        }
    }

    fun cancelBatch() {
        cancelFlag = true
        batchJob?.cancel()
        _uiState.update { it.copy(isProcessing = false, errorMessage = "Batch processing cancelled.") }
    }

    fun dismissSummary() {
        _uiState.update { it.copy(summary = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun schedulePreview(debounceMs: Long = 60L) {
        val state = _uiState.value
        val activeItem = state.items.getOrNull(state.selectedPreviewIndex) ?: return
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            _uiState.update { it.copy(isRenderingPreview = true) }
            val settings = _uiState.value.settings
            val bmp = withContext(Dispatchers.IO) {
                engine.renderBatchPreview(activeItem.uriString, settings, maxEdge = 800)
            }
            _uiState.update { it.copy(previewBitmap = bmp, isRenderingPreview = false) }
        }
    }
}
