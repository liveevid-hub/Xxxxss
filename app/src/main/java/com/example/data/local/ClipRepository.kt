package com.example.data.local

import kotlinx.coroutines.flow.Flow

class ClipRepository(private val clipDao: ClipDao) {
    val allClips: Flow<List<ClipEntity>> = clipDao.getAllClips()

    suspend fun insert(clip: ClipEntity): Long = clipDao.insertClip(clip)

    suspend fun update(clip: ClipEntity) = clipDao.updateClip(clip)

    suspend fun deleteById(id: Long) = clipDao.deleteClipById(id)

    suspend fun getById(id: Long): ClipEntity? = clipDao.getClipById(id)

    suspend fun clearAll() = clipDao.clearAll()
}
