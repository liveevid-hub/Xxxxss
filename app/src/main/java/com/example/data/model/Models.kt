package com.example.data.model

import androidx.compose.runtime.Immutable

enum class SourcePlatform(val label: String) {
    YOUTUBE("YouTube"),
    TIKTOK("TikTok"),
    INSTAGRAM("Instagram"),
    LOCAL("Lokal"),
    UNKNOWN("Tidak Dikenal");

    companion object {
        fun fromUrl(rawUrl: String): SourcePlatform {
            val url = rawUrl.trim().lowercase()
            return when {
                url.contains("youtube.com") || url.contains("youtu.be") -> YOUTUBE
                url.contains("tiktok.com") -> TIKTOK
                url.contains("instagram.com") || url.contains("instagr.am") -> INSTAGRAM
                url.startsWith("content://") || url.startsWith("file://") -> LOCAL
                else -> UNKNOWN
            }
        }
    }
}

enum class AutoClipMode(val label: String, val description: String) {
    FIXED_DURATION("Durasi Tetap", "Potong merata sesuai durasi pilihan"),
    SCENE_DETECTION("Deteksi Scene", "Analisis perubahan visual antar frame nyata"),
    AI_HIGHLIGHT("Highlight AI", "Rekomendasi momen terbaik (memerlukan Firebase / Backend)")
}

enum class AspectRatioOption(val label: String, val ratioText: String, val widthRatio: Int, val heightRatio: Int) {
    PORTRAIT_9_16("9:16 Vertikal", "9:16", 9, 16),
    LANDSCAPE_16_9("16:9 Lanskap", "16:9", 16, 9),
    SQUARE_1_1("1:1 Persegi", "1:1", 1, 1);

    fun outputDimensions(resolution: ResolutionOption): Pair<Int, Int> = when (this) {
        PORTRAIT_9_16 -> when (resolution) {
            ResolutionOption.HD_1080P -> 1080 to 1920
            ResolutionOption.HD_720P -> 720 to 1280
            ResolutionOption.SD_480P -> 480 to 854
        }
        LANDSCAPE_16_9 -> when (resolution) {
            ResolutionOption.HD_1080P -> 1920 to 1080
            ResolutionOption.HD_720P -> 1280 to 720
            ResolutionOption.SD_480P -> 854 to 480
        }
        SQUARE_1_1 -> when (resolution) {
            ResolutionOption.HD_1080P -> 1080 to 1080
            ResolutionOption.HD_720P -> 720 to 720
            ResolutionOption.SD_480P -> 480 to 480
        }
    }

    fun ffmpegFilterPreview(resolution: ResolutionOption): String {
        val (w, h) = outputDimensions(resolution)
        return "scale=$w:$h:force_original_aspect_ratio=increase,crop=$w:$h"
    }
}

enum class ResolutionOption(val label: String, val shortLabel: String, val defaultBitrateMbps: Int) {
    HD_1080P("1080p HD (Default)", "1080p", 8),
    HD_720P("720p HD", "720p", 5),
    SD_480P("480p SD", "480p", 3)
}

enum class SubtitleLanguage(val label: String, val code: String) {
    INDONESIA("Indonesia", "id"),
    ENGLISH("English", "en"),
    AUTO("Otomatis", "auto")
}

enum class SubtitleFont(val label: String) {
    SANS("Sans Modern"),
    BOLD_DISPLAY("Display Tebal"),
    SERIF("Serif Klasik"),
    MONO("Monospace")
}

enum class SubtitleSize(val label: String, val scaleFactor: Float) {
    SMALL("Kecil", 0.036f),
    MEDIUM("Sedang", 0.046f),
    LARGE("Besar", 0.058f)
}

enum class SubtitleColor(val label: String, val argb: Int) {
    WHITE("Putih", 0xFFFFFFFF.toInt()),
    YELLOW("Kuning Viral", 0xFFFFEB3B.toInt()),
    CYAN("Cyan Neon", 0xFF00D4FF.toInt()),
    GREEN("Hijau Cerah", 0xFF4ADE80.toInt())
}

enum class SubtitlePosition(val label: String) {
    BOTTOM("Bawah"),
    CENTER("Tengah"),
    TOP("Atas")
}

enum class VideoCodec(val label: String, val mimeType: String) {
    H264("H.264 (AVC)", "video/avc"),
    H265("H.265 (HEVC)", "video/hevc")
}

enum class OutputFormat(val label: String, val extension: String) {
    MP4("MP4 (Universal)", "mp4"),
    MOV("MOV (QuickTime)", "mov")
}

enum class OutputFolder(val label: String, val relativePath: String) {
    MOVIES_AUTOCLIP("Movies/AutoClipPro", "Movies/AutoClipPro"),
    MOVIES_CLIPS("Movies/Clips", "Movies/Clips"),
    DCIM_AUTOCLIP("DCIM/AutoClipPro", "DCIM/AutoClipPro")
}

enum class ThemeMode(val label: String) {
    DARK("Gelap"),
    LIGHT("Terang"),
    SYSTEM("Sistem")
}

@Immutable
data class AppSettings(
    val autoClipEnabled: Boolean = true,
    val autoClipMode: AutoClipMode = AutoClipMode.SCENE_DETECTION,
    val aspectRatio: AspectRatioOption = AspectRatioOption.PORTRAIT_9_16,
    val resolution: ResolutionOption = ResolutionOption.HD_1080P,
    val autoSubtitleEnabled: Boolean = true,
    val subtitleLanguage: SubtitleLanguage = SubtitleLanguage.INDONESIA,
    val subtitleFont: SubtitleFont = SubtitleFont.BOLD_DISPLAY,
    val subtitleSize: SubtitleSize = SubtitleSize.MEDIUM,
    val subtitleColor: SubtitleColor = SubtitleColor.YELLOW,
    val subtitlePosition: SubtitlePosition = SubtitlePosition.BOTTOM,
    val subtitleBackground: Boolean = true,
    val clipCount: Int = 3,
    val clipDurationSec: Int = 30,
    val useCustomDuration: Boolean = false,
    val watermarkEnabled: Boolean = false,
    val watermarkText: String = "",
    val watermarkLogoUri: String? = null,
    val videoCodec: VideoCodec = VideoCodec.H264,
    val bitrateMbps: Int = 8,
    val outputFolder: OutputFolder = OutputFolder.MOVIES_AUTOCLIP,
    val autoSaveToGallery: Boolean = true,
    val outputFormat: OutputFormat = OutputFormat.MP4,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val backendBaseUrl: String = "",
)

@Immutable
data class AnalyzedVideo(
    val title: String,
    val author: String,
    val platform: SourcePlatform,
    val sourceUrl: String,
    val localVideoUri: String? = null,
    val thumbnailUrl: String? = null,
    val localThumbnailPath: String? = null,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val frameRate: Float = 30f,
    val fileSizeBytes: Long = 0L,
    val canProcessOnDevice: Boolean = false,
    val infoMessage: String? = null,
)

@Immutable
data class ClipSegment(
    val index: Int,
    val label: String,
    val startMs: Long,
    val endMs: Long,
    val reason: String,
    val isAiPlaceholder: Boolean = false,
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(1000L)
}

@Immutable
data class SubtitleLine(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val isPlaceholder: Boolean = false,
)

enum class PipelineStep(val label: String) {
    LOAD("Siapkan"),
    ANALYZE("Analisis"),
    CLIP("Potong"),
    SUBTITLE("Subtitle"),
    RENDER("Render"),
    SAVE("Simpan")
}

@Immutable
data class GeneratedClipResult(
    val id: Long = 0L,
    val title: String,
    val localPath: String,
    val galleryUri: String? = null,
    val thumbnailPath: String? = null,
    val startMs: Long,
    val endMs: Long,
    val durationMs: Long,
    val aspectRatio: String,
    val resolution: String,
    val format: String,
    val fileSizeBytes: Long,
    val isSavedToGallery: Boolean,
    val usedPlaceholderSubtitle: Boolean = false,
    val usedPlaceholderHighlights: Boolean = false,
)

sealed interface ProcessingState {
    data object Idle : ProcessingState
    data class Running(
        val currentStep: PipelineStep,
        val stepMessage: String,
        val overallProgress: Float,
        val currentClipIndex: Int,
        val totalClips: Int,
        val logs: List<String> = emptyList(),
        val usedPlaceholderNotice: Boolean = false,
    ) : ProcessingState
    data class Completed(
        val clips: List<GeneratedClipResult>,
        val usedPlaceholderNotice: Boolean = false,
    ) : ProcessingState
    data class Error(
        val message: String,
        val detail: String? = null,
    ) : ProcessingState
}

enum class HistoryDateFilter(val label: String) {
    ALL("Semua Tanggal"),
    TODAY("Hari Ini"),
    LAST_7_DAYS("7 Hari"),
    LAST_30_DAYS("30 Hari")
}
