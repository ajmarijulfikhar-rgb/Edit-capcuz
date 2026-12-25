package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectRepository
import com.example.data.model.AspectFitMode
import com.example.data.model.AudioTrackConfig
import com.example.data.model.ExportPresets
import com.example.data.model.ProjectJsonCodec
import com.example.data.model.ProjectType
import com.example.data.model.TextOverlayConfig
import com.example.data.model.VideoClip
import com.example.data.model.VideoExportOutput
import com.example.data.model.VideoProjectPayload
import com.example.media.MediaUtils
import com.example.media.VideoExportEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class VideoExportStatus {
    data object Idle : VideoExportStatus()
    data class Exporting(val progressPercent: Int, val stageLabel: String) : VideoExportStatus()
    data class Success(val output: VideoExportOutput) : VideoExportStatus()
    data class Error(val message: String) : VideoExportStatus()
}

data class VideoEditorUiState(
    val projectId: Long = 0L,
    val projectName: String = "Untitled Video",
    val payload: VideoProjectPayload = VideoProjectPayload(),
    val selectedClipIndex: Int = 0,
    val selectedOverlayId: String? = null,
    val isImporting: Boolean = false,
    val isSavingProject: Boolean = false,
    val infoMessage: String? = null,
    val errorMessage: String? = null,
    val exportStatus: VideoExportStatus = VideoExportStatus.Idle,
    val missingMediaDetected: Boolean = false,
    val pendingClipRelinkIndex: Int? = null,
    val projectLoaded: Boolean = false,
) {
    val activeClip: VideoClip?
        get() = payload.clips.getOrNull(selectedClipIndex)

    val totalDurationMs: Long
        get() = payload.clips.sumOf { it.trimmedDurationMs }

    val activeOverlay: TextOverlayConfig?
        get() = payload.textOverlays.firstOrNull { it.id == selectedOverlayId }
            ?: payload.textOverlays.firstOrNull()
}

class VideoEditorViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ProjectRepository(AppDatabase.getInstance(application).projectDao())
    val exportEngine = VideoExportEngine(application)

    private val _uiState = MutableStateFlow(VideoEditorUiState())
    val uiState: StateFlow<VideoEditorUiState> = _uiState.asStateFlow()

    fun initialize(projectId: Long, initialPresetId: String?) {
        if (_uiState.value.projectLoaded) return
        if (projectId > 0L) {
            loadProject(projectId)
        } else {
            val presetId = initialPresetId?.takeIf { id ->
                ExportPresets.videoPresets.any { it.id == id }
            } ?: ExportPresets.REELS_TIKTOK.id
            _uiState.update {
                it.copy(
                    payload = it.payload.copy(selectedPresetId = presetId),
                    projectLoaded = true,
                )
            }
        }
    }

    private fun loadProject(projectId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val entity = repository.getById(projectId)
            val ctx = getApplication<Application>()
            if (entity == null) {
                withContext(Dispatchers.Main) {
                    _uiState.update {
                        it.copy(
                            projectLoaded = true,
                            errorMessage = "Project could not be found locally.",
                        )
                    }
                }
                return@launch
            }
            val rawPayload = ProjectJsonCodec.decodeVideoPayload(entity.payloadJson)
            val verifiedClips = rawPayload.clips.map { clip ->
                clip.copy(isAccessible = MediaUtils.isUriReadable(ctx, clip.uriString))
            }
            val verifiedAudio = rawPayload.addedAudio.let { audio ->
                if (audio.uriString.isNullOrBlank()) audio
                else audio.copy(isAccessible = MediaUtils.isUriReadable(ctx, audio.uriString))
            }
            val missing = verifiedClips.any { !it.isAccessible } ||
                (!verifiedAudio.uriString.isNullOrBlank() && !verifiedAudio.isAccessible)
            val updatedPayload = rawPayload.copy(
                clips = verifiedClips,
                addedAudio = verifiedAudio,
            )
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        projectId = entity.id,
                        projectName = entity.name,
                        payload = updatedPayload,
                        selectedClipIndex = 0,
                        selectedOverlayId = updatedPayload.textOverlays.firstOrNull()?.id,
                        missingMediaDetected = missing,
                        projectLoaded = true,
                        infoMessage = if (missing) "Some source files are missing. Relink them to continue editing." else null,
                    )
                }
            }
        }
    }

    fun updateProjectName(name: String) {
        _uiState.update { it.copy(projectName = name) }
    }

    fun importVideos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isImporting = true, errorMessage = null) }
            val ctx = getApplication<Application>()
            val imported = mutableListOf<VideoClip>()
            val failures = mutableListOf<String>()
            uris.forEach { uri ->
                MediaUtils.tryTakePersistableReadPermission(ctx, uri)
                MediaUtils.inspectVideo(ctx, uri).fold(
                    onSuccess = { imported.add(it) },
                    onFailure = { failures.add(it.message ?: "Unsupported video") },
                )
            }
            withContext(Dispatchers.Main) {
                _uiState.update { state ->
                    val mergedClips = state.payload.clips + imported
                    val newIndex = if (state.payload.clips.isEmpty() && mergedClips.isNotEmpty()) 0 else state.selectedClipIndex
                    val firstTitle = if (state.projectName == "Untitled Video" && imported.isNotEmpty()) {
                        imported.first().displayName.substringBeforeLast('.').take(28)
                    } else {
                        state.projectName
                    }
                    state.copy(
                        projectName = firstTitle,
                        payload = state.payload.copy(clips = mergedClips),
                        selectedClipIndex = newIndex.coerceIn(0, (mergedClips.size - 1).coerceAtLeast(0)),
                        isImporting = false,
                        missingMediaDetected = mergedClips.any { !it.isAccessible },
                        infoMessage = if (imported.isNotEmpty()) "Added ${imported.size} clip(s)." else null,
                        errorMessage = if (failures.isNotEmpty()) failures.joinToString("\n") else null,
                    )
                }
            }
        }
    }

    fun relinkClipAt(index: Int, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            MediaUtils.tryTakePersistableReadPermission(ctx, uri)
            val result = MediaUtils.inspectVideo(ctx, uri)
            withContext(Dispatchers.Main) {
                result.fold(
                    onSuccess = { replacement ->
                        _uiState.update { state ->
                            val clips = state.payload.clips.toMutableList()
                            if (index in clips.indices) {
                                val old = clips[index]
                                clips[index] = replacement.copy(
                                    id = old.id,
                                    trimStartMs = old.trimStartMs.coerceIn(0L, (replacement.durationMs - 100L).coerceAtLeast(0L)),
                                    trimEndMs = old.trimEndMs.coerceIn(100L, replacement.durationMs.coerceAtLeast(100L)),
                                )
                            }
                            state.copy(
                                payload = state.payload.copy(clips = clips),
                                missingMediaDetected = clips.any { !it.isAccessible },
                                infoMessage = "Clip relinked successfully.",
                                errorMessage = null,
                            )
                        }
                    },
                    onFailure = { err ->
                        _uiState.update { it.copy(errorMessage = err.message ?: "Could not relink video.") }
                    },
                )
            }
        }
    }

    fun selectClip(index: Int) {
        _uiState.update { state ->
            if (index in state.payload.clips.indices) state.copy(selectedClipIndex = index) else state
        }
    }

    fun moveClipUp(index: Int) {
        _uiState.update { state ->
            val clips = state.payload.clips.toMutableList()
            if (index > 0 && index < clips.size) {
                val item = clips.removeAt(index)
                clips.add(index - 1, item)
                state.copy(
                    payload = state.payload.copy(clips = clips),
                    selectedClipIndex = if (state.selectedClipIndex == index) index - 1 else state.selectedClipIndex,
                )
            } else {
                state
            }
        }
    }

    fun moveClipDown(index: Int) {
        _uiState.update { state ->
            val clips = state.payload.clips.toMutableList()
            if (index >= 0 && index < clips.size - 1) {
                val item = clips.removeAt(index)
                clips.add(index + 1, item)
                state.copy(
                    payload = state.payload.copy(clips = clips),
                    selectedClipIndex = if (state.selectedClipIndex == index) index + 1 else state.selectedClipIndex,
                )
            } else {
                state
            }
        }
    }

    fun removeClip(index: Int) {
        _uiState.update { state ->
            val clips = state.payload.clips.toMutableList()
            if (index !in clips.indices) return@update state
            clips.removeAt(index)
            val newIdx = state.selectedClipIndex.coerceAtMost((clips.size - 1).coerceAtLeast(0))
            state.copy(
                payload = state.payload.copy(clips = clips),
                selectedClipIndex = newIdx,
                missingMediaDetected = clips.any { !it.isAccessible },
            )
        }
    }

    fun updateActiveClipTrim(startMs: Long, endMs: Long) {
        _uiState.update { state ->
            val idx = state.selectedClipIndex
            val clips = state.payload.clips.toMutableList()
            val clip = clips.getOrNull(idx) ?: return@update state
            val minLen = 200L.coerceAtMost(clip.durationMs)
            val clampedStart = startMs.coerceIn(0L, (clip.durationMs - minLen).coerceAtLeast(0L))
            val clampedEnd = endMs.coerceIn((clampedStart + minLen).coerceAtMost(clip.durationMs), clip.durationMs)
            clips[idx] = clip.copy(trimStartMs = clampedStart, trimEndMs = clampedEnd)
            state.copy(payload = state.payload.copy(clips = clips))
        }
    }

    fun resetActiveClipTrim() {
        val clip = _uiState.value.activeClip ?: return
        updateActiveClipTrim(0L, clip.durationMs)
    }

    fun setRemoveOriginalAudio(remove: Boolean) {
        _uiState.update { it.copy(payload = it.payload.copy(removeOriginalAudio = remove)) }
    }

    fun setOriginalAudioVolume(volume: Float) {
        _uiState.update {
            it.copy(payload = it.payload.copy(originalAudioVolume = volume.coerceIn(0f, 2f)))
        }
    }

    fun importAudio(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            MediaUtils.tryTakePersistableReadPermission(ctx, uri)
            val result = MediaUtils.inspectAudio(ctx, uri)
            withContext(Dispatchers.Main) {
                result.fold(
                    onSuccess = { meta ->
                        _uiState.update { state ->
                            state.copy(
                                payload = state.payload.copy(
                                    addedAudio = AudioTrackConfig(
                                        uriString = uri.toString(),
                                        displayName = meta.displayName,
                                        durationMs = meta.durationMs,
                                        volume = 0.8f,
                                        loopToMatchVideo = true,
                                        isAccessible = true,
                                    )
                                ),
                                infoMessage = "Audio track added: ${meta.displayName}",
                                errorMessage = null,
                            )
                        }
                    },
                    onFailure = { err ->
                        _uiState.update { it.copy(errorMessage = err.message ?: "Unsupported audio format.") }
                    },
                )
            }
        }
    }

    fun removeAddedAudio() {
        _uiState.update {
            it.copy(payload = it.payload.copy(addedAudio = AudioTrackConfig()))
        }
    }

    fun setAddedAudioVolume(volume: Float) {
        _uiState.update {
            it.copy(
                payload = it.payload.copy(
                    addedAudio = it.payload.addedAudio.copy(volume = volume.coerceIn(0f, 2f))
                )
            )
        }
    }

    fun setAddedAudioLoop(loop: Boolean) {
        _uiState.update {
            it.copy(
                payload = it.payload.copy(
                    addedAudio = it.payload.addedAudio.copy(loopToMatchVideo = loop)
                )
            )
        }
    }

    fun addTextOverlay() {
        val total = _uiState.value.totalDurationMs.coerceAtLeast(3000L)
        val overlay = TextOverlayConfig(
            text = "AJMERI EDITOR",
            fontSizeSp = 28f,
            colorArgb = 0xFFFFFFFF.toInt(),
            hasBackgroundPill = true,
            normalizedX = 0.5f,
            normalizedY = 0.82f,
            startMs = 0L,
            endMs = total.coerceAtMost(5000L),
        )
        _uiState.update { state ->
            state.copy(
                payload = state.payload.copy(textOverlays = state.payload.textOverlays + overlay),
                selectedOverlayId = overlay.id,
            )
        }
    }

    fun selectOverlay(id: String) {
        _uiState.update { it.copy(selectedOverlayId = id) }
    }

    fun updateSelectedOverlay(transform: (TextOverlayConfig) -> TextOverlayConfig) {
        _uiState.update { state ->
            val targetId = state.selectedOverlayId ?: state.payload.textOverlays.firstOrNull()?.id
                ?: return@update state
            val updated = state.payload.textOverlays.map {
                if (it.id == targetId) transform(it) else it
            }
            state.copy(payload = state.payload.copy(textOverlays = updated))
        }
    }

    fun removeOverlay(id: String) {
        _uiState.update { state ->
            val remaining = state.payload.textOverlays.filterNot { it.id == id }
            state.copy(
                payload = state.payload.copy(textOverlays = remaining),
                selectedOverlayId = remaining.firstOrNull()?.id,
            )
        }
    }

    fun selectPreset(presetId: String) {
        _uiState.update { it.copy(payload = it.payload.copy(selectedPresetId = presetId)) }
    }

    fun updateCustomExportSettings(
        width: Int? = null,
        height: Int? = null,
        bitrateMbps: Float? = null,
        fitMode: AspectFitMode? = null,
    ) {
        _uiState.update { state ->
            val p = state.payload
            state.copy(
                payload = p.copy(
                    selectedPresetId = ExportPresets.CUSTOM.id,
                    customWidth = width ?: p.customWidth,
                    customHeight = height ?: p.customHeight,
                    customBitrateMbps = bitrateMbps ?: p.customBitrateMbps,
                    customFitMode = fitMode ?: p.customFitMode,
                )
            )
        }
    }

    fun saveProject() {
        val state = _uiState.value
        val preset = ExportPresets.findVideoPreset(state.payload.selectedPresetId)
        val summary = if (preset.isCustom) {
            "Custom ${state.payload.customWidth}×${state.payload.customHeight} • ${"%.1f".format(state.payload.customBitrateMbps)} Mbps"
        } else {
            "${preset.name} • ${preset.aspectLabel}"
        }
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isSavingProject = true) }
            val now = System.currentTimeMillis()
            val entity = ProjectEntity(
                id = state.projectId,
                name = state.projectName.trim().ifEmpty { "Untitled Video" },
                type = ProjectType.VIDEO.storageValue,
                presetId = state.payload.selectedPresetId,
                presetSummary = summary,
                primaryUri = state.payload.clips.firstOrNull()?.uriString,
                payloadJson = ProjectJsonCodec.encodeVideoPayload(state.payload),
                createdAt = now,
                updatedAt = now,
            )
            val savedId = repository.save(entity)
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        projectId = savedId,
                        isSavingProject = false,
                        infoMessage = "Project saved locally.",
                    )
                }
            }
        }
    }

    fun startExport() {
        val state = _uiState.value
        if (state.payload.clips.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Please import at least one video clip first.") }
            return
        }
        saveProject()
        _uiState.update {
            it.copy(
                exportStatus = VideoExportStatus.Exporting(0, "Preparing local MP4 export…"),
                errorMessage = null,
            )
        }
        exportEngine.startExport(
            projectName = state.projectName,
            payload = state.payload,
            onProgress = { pct ->
                _uiState.update {
                    it.copy(
                        exportStatus = VideoExportStatus.Exporting(
                            progressPercent = pct,
                            stageLabel = if (pct < 5) "Initializing hardware encoder…" else "Encoding MP4 locally…",
                        )
                    )
                }
            },
            onCompleted = { output ->
                _uiState.update {
                    it.copy(exportStatus = VideoExportStatus.Success(output))
                }
            },
            onError = { message ->
                _uiState.update {
                    it.copy(exportStatus = VideoExportStatus.Error(message))
                }
            },
        )
    }

    fun cancelExport() {
        exportEngine.cancel()
        _uiState.update {
            it.copy(
                exportStatus = VideoExportStatus.Idle,
                infoMessage = "Export cancelled.",
            )
        }
    }

    fun clearExportStatus() {
        _uiState.update { it.copy(exportStatus = VideoExportStatus.Idle) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(infoMessage = null, errorMessage = null) }
    }

    override fun onCleared() {
        exportEngine.cancel()
        super.onCleared()
    }
}
