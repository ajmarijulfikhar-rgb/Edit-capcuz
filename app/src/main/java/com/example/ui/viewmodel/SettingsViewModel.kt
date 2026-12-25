package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.media.MediaUtils
import com.example.media.StorageStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val stats: StorageStats? = null,
    val isLoading: Boolean = true,
    val isClearing: Boolean = false,
    val message: String? = null,
)

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        refreshStorage()
    }

    fun refreshStorage() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoading = true) }
            val stats = MediaUtils.computeStorageStats(getApplication())
            withContext(Dispatchers.Main) {
                _uiState.update { it.copy(stats = stats, isLoading = false) }
            }
        }
    }

    fun clearTempFiles() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isClearing = true) }
            val freed = MediaUtils.clearTemporaryCache(getApplication())
            val stats = MediaUtils.computeStorageStats(getApplication())
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        stats = stats,
                        isClearing = false,
                        message = if (freed > 0L) "Cleared ${MediaUtils.formatBytes(freed)} of temporary files." else "No temporary files to clear.",
                    )
                }
            }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }
}
