package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectRepository
import com.example.media.MediaUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ProjectCardUi(
    val entity: ProjectEntity,
    val isMediaAccessible: Boolean,
)

data class HomeUiState(
    val projects: List<ProjectCardUi> = emptyList(),
    val isCheckingMedia: Boolean = false,
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ProjectRepository(AppDatabase.getInstance(application).projectDao())
    private val accessibilityMap = MutableStateFlow<Map<Long, Boolean>>(emptyMap())

    val uiState: StateFlow<HomeUiState> = combine(
        repository.allProjects,
        accessibilityMap,
    ) { entities, accessMap ->
        HomeUiState(
            projects = entities.map { entity ->
                ProjectCardUi(
                    entity = entity,
                    isMediaAccessible = accessMap[entity.id] ?: true,
                )
            }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState(),
    )

    init {
        viewModelScope.launch {
            repository.allProjects.collect { list ->
                refreshMediaAvailability(list)
            }
        }
    }

    private fun refreshMediaAvailability(list: List<ProjectEntity>) {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val result = mutableMapOf<Long, Boolean>()
            list.forEach { entity ->
                result[entity.id] = entity.primaryUri?.let { MediaUtils.isUriReadable(ctx, it) } ?: false
            }
            accessibilityMap.value = result
        }
    }

    fun deleteProject(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteById(id)
            withContext(Dispatchers.Main) {
                accessibilityMap.value = accessibilityMap.value - id
            }
        }
    }
}
