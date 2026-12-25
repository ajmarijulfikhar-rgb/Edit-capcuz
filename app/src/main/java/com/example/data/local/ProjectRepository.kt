package com.example.data.local

import kotlinx.coroutines.flow.Flow

class ProjectRepository(private val projectDao: ProjectDao) {
    val allProjects: Flow<List<ProjectEntity>> = projectDao.getAllProjects()

    suspend fun getById(id: Long): ProjectEntity? = projectDao.getProjectById(id)

    suspend fun save(project: ProjectEntity): Long = projectDao.upsertProject(project)

    suspend fun deleteById(id: Long) = projectDao.deleteProjectById(id)
}
