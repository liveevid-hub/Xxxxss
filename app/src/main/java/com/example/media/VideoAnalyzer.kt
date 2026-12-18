package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.AnalyzedVideo
import com.example.data.model.ClipSegment
import com.example.data.model.SourcePlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

class VideoAnalyzer(private val context: Context) {

    suspend fun analyzeLocalVideo(uri: Uri): Result<AnalyzedVideo> = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            val (width, height) = if (rotation == 90 || rotation == 270) rawH to rawW else rawW to rawH
            val fps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
                ?.toFloatOrNull() ?: 30f

            if (durationMs <= 0L) {
                return@withContext Result.failure(IllegalArgumentException("Durasi video tidak terbaca atau file rusak."))
            }

            val (displayName, sizeBytes) = queryDisplayNameAndSize(uri)
            val thumbDir = File(context.cacheDir, "thumbs").apply { mkdirs() }
            val thumbFile = File(thumbDir, "src_${System.currentTimeMillis()}.jpg")
            val frame = retriever.getFrameAtTime(
                (durationMs * 250L).coerceAtMost(durationMs * 1000L),
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            )
            if (frame != null) {
                FileOutputStream(thumbFile).use { out ->
                    frame.compress(Bitmap.CompressFormat.JPEG, 82, out)
                }
                frame.recycle()
            }

            Result.success(
                AnalyzedVideo(
                    title = displayName.substringBeforeLast('.').ifBlank { "Video Lokal" },
                    author = "Perangkat Ini",
                    platform = SourcePlatform.LOCAL,
                    sourceUrl = uri.toString(),
                    localVideoUri = uri.toString(),
                    localThumbnailPath = thumbFile.takeIf { it.exists() }?.absolutePath,
                    durationMs = durationMs,
                    width = width,
                    height = height,
                    frameRate = fps,
                    fileSizeBytes = sizeBytes,
                    canProcessOnDevice = true,
                    infoMessage = "Siap dipotong, dideteksi scene, diberi subtitle, diubah rasio, & dirender langsung di perangkat."
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Real on-device scene cut detection using frame-to-frame RGB luminance difference
     * sampled via MediaMetadataRetriever.
     */
    suspend fun detectSceneSegments(
        uri: Uri,
        durationMs: Long,
        targetClipCount: Int,
        targetClipDurationSec: Int,
        onProgress: (Float) -> Unit = {},
    ): List<ClipSegment> = withContext(Dispatchers.IO) {
        val safeDuration = durationMs.coerceAtLeast(2_000L)
        val clipLenMs = (targetClipDurationSec * 1000L).coerceIn(2_000L, safeDuration)
        val desiredCount = targetClipCount.coerceIn(1, 10)

        if (safeDuration <= clipLenMs + 1_500L) {
            onProgress(1f)
            return@withContext listOf(
                ClipSegment(
                    index = 1,
                    label = "Clip Utama #1",
                    startMs = 0L,
                    endMs = safeDuration,
                    reason = "Durasi video pendek — seluruh video dipilih."
                )
            )
        }

        val retriever = MediaMetadataRetriever()
        val cutScores = mutableListOf<Pair<Long, Double>>()
        try {
            retriever.setDataSource(context, uri)
            val sampleCount = (safeDuration / 2_000L).toInt().coerceIn(8, 32)
            val stepMs = safeDuration / sampleCount
            var prevBitmap: Bitmap? = null

            for (i in 0 until sampleCount) {
                val timeMs = (i * stepMs).coerceAtMost(safeDuration - 100L)
                val raw = retriever.getFrameAtTime(timeMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                val scaled = raw?.let { Bitmap.createScaledBitmap(it, 48, 27, false) }
                if (raw != null && raw !== scaled) raw.recycle()

                if (prevBitmap != null && scaled != null) {
                    val score = meanFrameDifference(prevBitmap, scaled)
                    cutScores.add(timeMs to score)
                }
                prevBitmap?.recycle()
                prevBitmap = scaled
                onProgress((i + 1).toFloat() / sampleCount.toFloat())
            }
            prevBitmap?.recycle()
        } catch (_: Exception) {
            // Fall back to evenly spaced clips if codec fails frame extraction
        } finally {
            runCatching { retriever.release() }
        }

        val pickedStarts = mutableListOf<Long>()
        val sortedByScore = cutScores.sortedByDescending { it.second }
        val minSpacingMs = (clipLenMs * 0.7f).toLong().coerceAtLeast(3_000L)
        val maxStart = (safeDuration - clipLenMs).coerceAtLeast(0L)

        for ((ts, _) in sortedByScore) {
            if (pickedStarts.size >= desiredCount) break
            val clampedStart = ts.coerceIn(0L, maxStart)
            if (pickedStarts.none { abs(it - clampedStart) < minSpacingMs }) {
                pickedStarts.add(clampedStart)
            }
        }

        if (pickedStarts.size < desiredCount) {
            val fallbackStarts = buildEvenlySpacedStarts(safeDuration, clipLenMs, desiredCount)
            for (s in fallbackStarts) {
                if (pickedStarts.size >= desiredCount) break
                if (pickedStarts.none { abs(it - s) < 2_000L }) {
                    pickedStarts.add(s)
                }
            }
        }

        val finalStarts = pickedStarts.sorted().take(desiredCount)
        finalStarts.mapIndexed { idx, start ->
            val end = (start + clipLenMs).coerceAtMost(safeDuration)
            val matchedScore = cutScores.minByOrNull { abs(it.first - start) }?.second ?: 0.0
            ClipSegment(
                index = idx + 1,
                label = "Scene Clip #${idx + 1}",
                startMs = start,
                endMs = end,
                reason = if (matchedScore > 12.0) {
                    "Perubahan scene tajam terdeteksi (skor ${matchedScore.toInt()})"
                } else {
                    "Segmen visual terseleksi otomatis"
                }
            )
        }
    }

    fun buildFixedSegments(
        durationMs: Long,
        targetClipCount: Int,
        targetClipDurationSec: Int,
    ): List<ClipSegment> {
        val safeDuration = durationMs.coerceAtLeast(2_000L)
        val clipLenMs = (targetClipDurationSec * 1000L).coerceIn(2_000L, safeDuration)
        val count = targetClipCount.coerceIn(1, 10)
        val starts = buildEvenlySpacedStarts(safeDuration, clipLenMs, count)
        return starts.mapIndexed { idx, start ->
            val end = (start + clipLenMs).coerceAtMost(safeDuration)
            ClipSegment(
                index = idx + 1,
                label = "Clip #${idx + 1}",
                startMs = start,
                endMs = end,
                reason = "Durasi tetap ${targetClipDurationSec}d"
            )
        }
    }

    suspend fun extractThumbnail(
        filePath: String,
        atMs: Long = 500L,
    ): String? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(filePath)
            val frame = retriever.getFrameAtTime(atMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return@withContext null
            val thumbDir = File(context.cacheDir, "thumbs").apply { mkdirs() }
            val outFile = File(thumbDir, "clip_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { out ->
                frame.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
            frame.recycle()
            outFile.absolutePath
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun buildEvenlySpacedStarts(durationMs: Long, clipLenMs: Long, count: Int): List<Long> {
        val maxStart = (durationMs - clipLenMs).coerceAtLeast(0L)
        if (count <= 1 || maxStart == 0L) return listOf(0L)
        val step = maxStart / (count - 1)
        return (0 until count).map { (it * step).coerceAtMost(maxStart) }
    }

    private fun meanFrameDifference(a: Bitmap, b: Bitmap): Double {
        val w = minOf(a.width, b.width)
        val h = minOf(a.height, b.height)
        if (w == 0 || h == 0) return 0.0
        var sum = 0L
        var count = 0
        for (y in 0 until h) {
            for (x in 0 until w) {
                val p1 = a.getPixel(x, y)
                val p2 = b.getPixel(x, y)
                val r = abs(((p1 shr 16) and 0xFF) - ((p2 shr 16) and 0xFF))
                val g = abs(((p1 shr 8) and 0xFF) - ((p2 shr 8) and 0xFF))
                val bl = abs((p1 and 0xFF) - (p2 and 0xFF))
                sum += (r + g + bl)
                count++
            }
        }
        return if (count == 0) 0.0 else sum.toDouble() / (count * 3.0)
    }

    private fun queryDisplayNameAndSize(uri: Uri): Pair<String, Long> {
        var name = "video_clip.mp4"
        var size = 0L
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) name = cursor.getString(nameIdx)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
                }
            }
        }
        return name to size
    }
}
