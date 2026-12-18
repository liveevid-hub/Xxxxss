package com.example.media

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.example.R
import com.example.data.model.AppSettings
import com.example.data.model.ClipSegment
import com.example.data.model.SubtitleLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class VideoProcessor(private val context: Context) {

    companion object {
        const val CHANNEL_ID = "autoclip_export_channel"
    }

    init {
        ensureNotificationChannel()
    }

    /**
     * Real on-device video clipping, center-crop aspect ratio scaling, resolution
     * export, bitrate/codec encoding, watermark & subtitle burn-in via Media3 Transformer.
     */
    @OptIn(UnstableApi::class)
    suspend fun renderClip(
        sourceUri: Uri,
        segment: ClipSegment,
        settings: AppSettings,
        subtitles: List<SubtitleLine>,
        outputFile: File,
        onProgress: (Float) -> Unit,
    ): File = withContext(Dispatchers.Main) {
        outputFile.parentFile?.mkdirs()
        if (outputFile.exists()) outputFile.delete()

        val (targetW, targetH) = settings.aspectRatio.outputDimensions(settings.resolution)

        val videoEffects = mutableListOf<Effect>(
            Presentation.createForWidthAndHeight(
                targetW,
                targetH,
                Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
            )
        )

        val shouldDrawOverlay = (settings.autoSubtitleEnabled && subtitles.isNotEmpty()) ||
            (settings.watermarkEnabled && (settings.watermarkText.isNotBlank() || !settings.watermarkLogoUri.isNullOrBlank()))

        if (shouldDrawOverlay) {
            val overlay = SubtitleAndWatermarkOverlay(
                context = context,
                frameWidth = targetW,
                frameHeight = targetH,
                settings = settings,
                subtitles = subtitles,
            )
            videoEffects.add(OverlayEffect(listOf(overlay)))
        }

        val mediaItem = MediaItem.Builder()
            .setUri(sourceUri)
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(segment.startMs)
                    .setEndPositionMs(segment.endMs)
                    .build()
            )
            .build()

        val editedMediaItem = EditedMediaItem.Builder(mediaItem)
            .setEffects(Effects(emptyList(), videoEffects))
            .build()

        val encoderFactory = DefaultEncoderFactory.Builder(context)
            .setRequestedVideoEncoderSettings(
                VideoEncoderSettings.Builder()
                    .setBitrate((settings.bitrateMbps.coerceIn(2, 16)) * 1_000_000)
                    .build()
            )
            .build()

        suspendCancellableCoroutine { cont ->
            val transformer = Transformer.Builder(context)
                .setVideoMimeType(settings.videoCodec.mimeType)
                .setEncoderFactory(encoderFactory)
                .build()

            val progressHolder = ProgressHolder()
            val progressJob = kotlinx.coroutines.CoroutineScope(Dispatchers.Main).launch {
                while (isActive) {
                    val state = transformer.getProgress(progressHolder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onProgress((progressHolder.progress / 100f).coerceIn(0f, 0.99f))
                    }
                    delay(180L)
                }
            }

            transformer.addListener(object : Transformer.Listener {
                override fun onCompleted(composition: androidx.media3.transformer.Composition, exportResult: ExportResult) {
                    progressJob.cancel()
                    onProgress(1f)
                    if (cont.isActive) cont.resume(outputFile)
                }

                override fun onError(
                    composition: androidx.media3.transformer.Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    progressJob.cancel()
                    if (cont.isActive) cont.resumeWithException(exportException)
                }
            })

            cont.invokeOnCancellation {
                progressJob.cancel()
                transformer.cancel()
            }

            try {
                transformer.start(editedMediaItem, outputFile.absolutePath)
            } catch (e: Exception) {
                progressJob.cancel()
                if (cont.isActive) cont.resumeWithException(e)
            }
        }
    }

    /**
     * Truly saves a rendered video file into the device Gallery via MediaStore.
     */
    suspend fun saveToGallery(
        localFile: File,
        displayName: String,
        settings: AppSettings,
    ): Result<Uri> = withContext(Dispatchers.IO) {
        if (!localFile.exists() || localFile.length() == 0L) {
            return@withContext Result.failure(IllegalStateException("File video hasil render tidak ditemukan."))
        }
        val extension = settings.outputFormat.extension
        val mimeType = if (extension == "mov") "video/quicktime" else "video/mp4"
        val cleanName = displayName.replace(Regex("[^a-zA-Z0-9_\\- ]"), "").trim()
            .replace(" ", "_").ifBlank { "AutoClip_${System.currentTimeMillis()}" }
        val fileName = "${cleanName}.$extension"

        val resolver = context.contentResolver
        val contentValues = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, mimeType)
            put(MediaStore.Video.Media.DATE_ADDED, System.currentTimeMillis() / 1000L)
            put(MediaStore.Video.Media.DATE_MODIFIED, System.currentTimeMillis() / 1000L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, settings.outputFolder.relativePath)
                put(MediaStore.Video.Media.IS_PENDING, 1)
            } else {
                val moviesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
                val targetDir = File(moviesDir, "AutoClipPro").apply { mkdirs() }
                val dest = File(targetDir, fileName)
                put(MediaStore.Video.Media.DATA, dest.absolutePath)
            }
        }

        var insertedUri: Uri? = null
        return@withContext try {
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
            insertedUri = resolver.insert(collection, contentValues)
                ?: return@withContext Result.failure(IllegalStateException("Gagal membuat entri MediaStore di galeri."))

            resolver.openOutputStream(insertedUri)?.use { out ->
                FileInputStream(localFile).use { input -> input.copyTo(out) }
            } ?: return@withContext Result.failure(IllegalStateException("Tidak dapat membuka aliran penyimpanan galeri."))

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val doneValues = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }
                resolver.update(insertedUri, doneValues, null, null)
            }

            postSavedNotification(displayName, settings.outputFolder.label)
            Result.success(insertedUri)
        } catch (e: Exception) {
            insertedUri?.let { runCatching { resolver.delete(it, null, null) } }
            Result.failure(e)
        }
    }

    fun shareClip(localPath: String, galleryUri: String?, title: String) {
        val shareUri: Uri? = when {
            !galleryUri.isNullOrBlank() -> Uri.parse(galleryUri)
            File(localPath).exists() -> FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                File(localPath)
            )
            else -> null
        }
        shareUri ?: return

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, shareUri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Bagikan Clip").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun postSavedNotification(clipTitle: String, folderLabel: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.clip_saved_title))
            .setContentText(context.getString(R.string.clip_saved_body, clipTitle, folderLabel))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify((System.currentTimeMillis() % 100000).toInt(), notification)
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
            }
            val nm = context.getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }
}
