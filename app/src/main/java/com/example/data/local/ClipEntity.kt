package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "clips")
data class ClipEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val sourceUrl: String,
    val platform: String,
    val localFilePath: String,
    val galleryUri: String? = null,
    val thumbnailPath: String? = null,
    val durationMs: Long,
    val startMs: Long,
    val endMs: Long,
    val aspectRatio: String,
    val resolution: String,
    val codec: String,
    val format: String,
    val fileSizeBytes: Long,
    val hasSubtitle: Boolean,
    val watermarkText: String,
    val isSavedToGallery: Boolean,
    val createdAt: Long = System.currentTimeMillis(),
)
