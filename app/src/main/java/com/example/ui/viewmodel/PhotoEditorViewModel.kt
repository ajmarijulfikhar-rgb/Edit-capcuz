package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectRepository
import com.example.data.model.ExportPresets
import com.example.data.model.ImageOutputFormat
import com.example.data.model.PhotoEditState
import com.example.data.model.PhotoTextOverlay
import com.example.data.model.ProjectJsonCodec
import com.example.data.model.ProjectType
import com.example.media.MediaUtils
import com.example.media.PhotoExportResult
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
import kotlin.math.roundToInt

sealed class PhotoExportStatus {
    data object Idle : PhotoExportStatus()
    data object Saving : PhotoExportStatus()
    data class Success(val result: PhotoExportResult) : PhotoExportStatus()
    data class Error(val message: String) : PhotoExportStatus()
}

data class PhotoEditorUiState(
    val projectId: Long = 0L,
    val projectName: String = "Untitled Photo",
    val editState: PhotoEditState = PhotoEditState(),
    val previewBitmap: Bitmap? = null,
    val isRenderingPreview: Boolean = false,
    val isMediaMissing: Boolean = false,
    val exportStatus: PhotoExportStatus = PhotoExportStatus.Idle,
    val infoMessage: String? = null,
    val errorMessage: String? = null,
    val projectLoaded: Boolean = false,
) {
    val estimatedOutputWidth: Int
        get() {
            if (editState.targetWidth > 0) return editState.targetWidth
            val baseW = if (editState.rotationDegrees % 180 == 90) editState.originalHeight else editState.originalWidth
            return (baseW * (editState.cropRight - editState.cropLeft)).roundToInt().coerceAtLeast(0)
        }

    val estimatedOutputHeight: Int
        get() {
            if (editState.targetHeight > 0) return editState.targetHeight
            val baseH = if (editState.rotationDegrees % 180 == 90) editState.originalWidth else editState.originalHeight
            return (baseH * (editState.cropBottom - editState.cropTop)).roundToInt().coerceAtLeast(0)
        }
}

class PhotoEditorViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ProjectRepository(AppDatabase.getInstance(application).projectDao())
    private val engine = PhotoProcessingEngine(application)
    private var previewJob: Job? = null

    private val _uiState = MutableStateFlow(PhotoEditorUiState())
    val uiState: StateFlow<PhotoEditorUiState> = _uiState.asStateFlow()

    fun initialize(projectId: Long) {
        if (_uiState.value.projectLoaded) return
        if (projectId > 0L) {
            loadProject(projectId)
        } else {
            _uiState.update { it.copy(projectLoaded = true) }
        }
    }

    private fun loadProject(projectId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val entity = repository.getById(projectId)
            val ctx = getApplication<Application>()
            if (entity == null) {
                withContext(Dispatchers.Main) {
                    _uiState.update {
                        it.copy(projectLoaded = true, errorMessage = "Project not found locally.")
                    }
                }
                return@launch
            }
            val edit = ProjectJsonCodec.decodePhotoPayload(entity.payloadJson)
            val readable = MediaUtils.isUriReadable(ctx, edit.sourceUriString)
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        projectId = entity.id,
                        projectName = entity.name,
                        editState = edit,
                        isMediaMissing = !readable,
                        projectLoaded = true,
                        infoMessage = if (!readable) "Original photo is missing. Pick a photo to relink." else null,
                    )
                }
                if (readable) schedulePreviewRender()
            }
        }
    }

    fun importPhoto(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            MediaUtils.tryTakePersistableReadPermission(ctx, uri)
            val result = MediaUtils.inspectImage(ctx, uri)
            withContext(Dispatchers.Main) {
                result.fold(
                    onSuccess = { meta ->
                        val name = if (_uiState.value.projectName == "Untitled Photo") {
                            meta.displayName.substringBeforeLast('.').take(28)
                        } else {
                            _uiState.value.projectName
                        }
                        _uiState.update {
                            it.copy(
                                projectName = name,
                                isMediaMissing = false,
                                editState = PhotoEditState(
                                    sourceUriString = uri.toString(),
                                    displayName = meta.displayName,
                                    originalWidth = meta.width,
                                    originalHeight = meta.height,
                                    targetWidth = meta.width,
                                    targetHeight = meta.height,
                                ),
                                infoMessage = "Loaded ${meta.displayName} (${meta.width}×${meta.height})",
                                errorMessage = null,
                            )
                        }
                        schedulePreviewRender(debounceMs = 0L)
                    },
                    onFailure = { err ->
                        _uiState.update {
                            it.copy(errorMessage = err.message ?: "Could not load selected image.")
                        }
                    },
                )
            }
        }
    }

    fun updateProjectName(name: String) {
        _uiState.update { it.copy(projectName = name) }
    }

    fun setCropAspect(aspectLabel: String, aspectRatio: Float?) {
        _uiState.update { state ->
            val e = state.editState
            val baseW = (if (e.rotationDegrees % 180 == 90) e.originalHeight else e.originalWidth).coerceAtLeast(1).toFloat()
            val baseH = (if (e.rotationDegrees % 180 == 90) e.originalWidth else e.originalHeight).coerceAtLeast(1).toFloat()
            val updated = if (aspectRatio == null) {
                e.copy(cropLeft = 0f, cropTop = 0f, cropRight = 1f, cropBottom = 1f, cropAspectLabel = aspectLabel)
            } else {
                val srcRatio = baseW / baseH
                if (srcRatio > aspectRatio) {
                    val cropWidthFrac = (aspectRatio / srcRatio).coerceIn(0.1f, 1f)
                    val margin = (1f - cropWidthFrac) / 2f
                    e.copy(cropLeft = margin, cropRight = 1f - margin, cropTop = 0f, cropBottom = 1f, cropAspectLabel = aspectLabel)
                } else {
                    val cropHeightFrac = (srcRatio / aspectRatio).coerceIn(0.1f, 1f)
                    val margin = (1f - cropHeightFrac) / 2f
                    e.copy(cropLeft = 0f, cropRight = 1f, cropTop = margin, cropBottom = 1f - margin, cropAspectLabel = aspectLabel)
                }
            }
            state.copy(editState = updated)
        }
        schedulePreviewRender(debounceMs = 40L)
    }

    fun updateCropBounds(left: Float, top: Float, right: Float, bottom: Float) {
        _uiState.update { state ->
            val l = left.coerceIn(0f, 0.9f)
            val t = top.coerceIn(0f, 0.9f)
            val r = right.coerceIn(l + 0.1f, 1f)
            val b = bottom.coerceIn(t + 0.1f, 1f)
            state.copy(
                editState = state.editState.copy(
                    cropLeft = l,
                    cropTop = t,
                    cropRight = r,
                    cropBottom = b,
                    cropAspectLabel = "Custom",
                )
            )
        }
        schedulePreviewRender(debounceMs = 60L)
    }

    fun rotateBy(deltaDegrees: Int) {
        _uiState.update { state ->
            val newRot = ((state.editState.rotationDegrees + deltaDegrees) % 360 + 360) % 360
            state.copy(editState = state.editState.copy(rotationDegrees = newRot))
        }
        schedulePreviewRender(debounceMs = 0L)
    }

    fun toggleFlipHorizontal() {
        _uiState.update { state ->
            state.copy(editState = state.editState.copy(flipHorizontal = !state.editState.flipHorizontal))
        }
        schedulePreviewRender(debounceMs = 0L)
    }

    fun toggleFlipVertical() {
        _uiState.update { state ->
            state.copy(editState = state.editState.copy(flipVertical = !state.editState.flipVertical))
        }
        schedulePreviewRender(debounceMs = 0L)
    }

    fun resetTransform() {
        _uiState.update { state ->
            state.copy(
                editState = state.editState.copy(
                    rotationDegrees = 0,
                    flipHorizontal = false,
                    flipVertical = false,
                )
            )
        }
        schedulePreviewRender(debounceMs = 0L)
    }

    fun setBrightness(value: Float) {
        _uiState.update { it.copy(editState = it.editState.copy(brightness = value.coerceIn(-100f, 100f))) }
        schedulePreviewRender(debounceMs = 50L)
    }

    fun setContrast(value: Float) {
        _uiState.update { it.copy(editState = it.editState.copy(contrast = value.coerceIn(-100f, 100f))) }
        schedulePreviewRender(debounceMs = 50L)
    }

    fun resetAdjustments() {
        _uiState.update { it.copy(editState = it.editState.copy(brightness = 0f, contrast = 0f)) }
        schedulePreviewRender(debounceMs = 0L)
    }

    fun setLockAspectRatio(locked: Boolean) {
        _uiState.update { it.copy(editState = it.editState.copy(lockAspectRatio = locked)) }
    }

    fun applyResizeWidth(newWidth: Int) {
        _uiState.update { state ->
            val e = state.editState
            val safeW = newWidth.coerceIn(64, 4096)
            val newH = if (e.lockAspectRatio && e.originalWidth > 0 && e.originalHeight > 0) {
                val baseW = (if (e.rotationDegrees % 180 == 90) e.originalHeight else e.originalWidth) * (e.cropRight - e.cropLeft)
                val baseH = (if (e.rotationDegrees % 180 == 90) e.originalWidth else e.originalHeight) * (e.cropBottom - e.cropTop)
                val ratio = (baseH / baseW.coerceAtLeast(1f)).coerceAtLeast(0.1f)
                (safeW * ratio).roundToInt().coerceIn(64, 4096)
            } else {
                e.targetHeight.coerceIn(64, 4096)
            }
            state.copy(
                editState = e.copy(
                    targetWidth = safeW,
                    targetHeight = newH,
                    selectedPresetId = ExportPresets.PHOTO_ORIGINAL.id,
                )
            )
        }
    }

    fun applyResizeHeight(newHeight: Int) {
        _uiState.update { state ->
            val e = state.editState
            val safeH = newHeight.coerceIn(64, 4096)
            val newW = if (e.lockAspectRatio && e.originalWidth > 0 && e.originalHeight > 0) {
                val baseW = (if (e.rotationDegrees % 180 == 90) e.originalHeight else e.originalWidth) * (e.cropRight - e.cropLeft)
                val baseH = (if (e.rotationDegrees % 180 == 90) e.originalWidth else e.originalHeight) * (e.cropBottom - e.cropTop)
                val ratio = (baseW / baseH.coerceAtLeast(1f)).coerceAtLeast(0.1f)
                (safeH * ratio).roundToInt().coerceIn(64, 4096)
            } else {
                e.targetWidth.coerceIn(64, 4096)
            }
            state.copy(
                editState = e.copy(
                    targetWidth = newW,
                    targetHeight = safeH,
                    selectedPresetId = ExportPresets.PHOTO_ORIGINAL.id,
                )
            )
        }
    }

    fun applyPhotoPreset(presetId: String) {
        val preset = ExportPresets.findPhotoPreset(presetId)
        _uiState.update { state ->
            val e = state.editState
            if (preset.isOriginal) {
                state.copy(
                    editState = e.copy(
                        selectedPresetId = preset.id,
                        targetWidth = e.originalWidth,
                        targetHeight = e.originalHeight,
                        cropLeft = 0f,
                        cropTop = 0f,
                        cropRight = 1f,
                        cropBottom = 1f,
                        cropAspectLabel = "Free",
                    )
                )
            } else {
                state.copy(
                    editState = e.copy(
                        selectedPresetId = preset.id,
                        targetWidth = preset.width,
                        targetHeight = preset.height,
                    )
                )
            }
        }
        if (!preset.isOriginal) {
            setCropAspect(preset.aspectLabel, preset.width.toFloat() / preset.height.toFloat())
        } else {
            schedulePreviewRender(debounceMs = 0L)
        }
    }

    fun updateTextOverlay(transform: (PhotoTextOverlay) -> PhotoTextOverlay) {
        _uiState.update { state ->
            state.copy(editState = state.editState.copy(textOverlay = transform(state.editState.textOverlay)))
        }
        schedulePreviewRender(debounceMs = 60L)
    }

    fun setOutputFormat(format: ImageOutputFormat) {
        _uiState.update { it.copy(editState = it.editState.copy(outputFormat = format)) }
    }

    fun setJpgQuality(quality: Int) {
        _uiState.update { it.copy(editState = it.editState.copy(jpgQuality = quality.coerceIn(50, 100))) }
    }

    fun saveProjectLocally() {
        val state = _uiState.value
        val preset = ExportPresets.findPhotoPreset(state.editState.selectedPresetId)
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val entity = ProjectEntity(
                id = state.projectId,
                name = state.projectName.trim().ifEmpty { "Untitled Photo" },
                type = ProjectType.PHOTO.storageValue,
                presetId = state.editState.selectedPresetId,
                presetSummary = "${preset.name} • ${state.editState.outputFormat.label}",
                primaryUri = state.editState.sourceUriString,
                payloadJson = ProjectJsonCodec.encodePhotoPayload(state.editState),
                createdAt = now,
                updatedAt = now,
            )
            val savedId = repository.save(entity)
            withContext(Dispatchers.Main) {
                _uiState.update { it.copy(projectId = savedId, infoMessage = "Project saved locally.") }
            }
        }
    }

    fun exportPhoto() {
        val state = _uiState.value
        if (state.editState.sourceUriString.isNullOrBlank()) {
            _uiState.update { it.copy(errorMessage = "Please import a photo first.") }
            return
        }
        saveProjectLocally()
        _uiState.update { it.copy(exportStatus = PhotoExportStatus.Saving, errorMessage = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val name = "${state.projectName}_${System.currentTimeMillis()}"
            val result = engine.exportPhoto(state.editState, name)
            withContext(Dispatchers.Main) {
                result.fold(
                    onSuccess = { exportResult ->
                        _uiState.update { it.copy(exportStatus = PhotoExportStatus.Success(exportResult)) }
                    },
                    onFailure = { err ->
                        _uiState.update {
                            it.copy(
                                exportStatus = PhotoExportStatus.Error(
                                    err.message ?: "Failed to save edited photo."
                                )
                            )
                        }
                    },
                )
            }
        }
    }

    fun clearExportStatus() {
        _uiState.update { it.copy(exportStatus = PhotoExportStatus.Idle) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(infoMessage = null, errorMessage = null) }
    }

    private fun schedulePreviewRender(debounceMs: Long = 50L) {
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            _uiState.update { it.copy(isRenderingPreview = true) }
            val currentEdit = _uiState.value.editState
            val rendered = withContext(Dispatchers.IO) {
                engine.renderPreview(currentEdit, maxEdge = 1080)
            }
            _uiState.update { it.copy(previewBitmap = rendered, isRenderingPreview = false) }
        }
    }
}
