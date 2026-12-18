package com.example.data.ai

import com.example.data.model.ClipSegment
import com.example.data.model.SubtitleLanguage
import com.example.data.model.SubtitleLine

/**
 * Contract for AI-powered highlight detection and auto-subtitle generation.
 *
 * NOTE: Because Firebase setup was declined in this environment, the default
 * implementation returns clearly labeled placeholder samples. Users can still
 * use real on-device Scene Detection, Fixed Duration clipping, custom manual
 * subtitles / SRT imports, or configure an optional self-hosted backend server.
 */
interface AiClipRepository {
    val isFirebaseAiConnected: Boolean

    suspend fun suggestHighlights(
        videoTitle: String,
        durationMs: Long,
        targetClipCount: Int,
        targetClipDurationSec: Int,
    ): List<ClipSegment>

    suspend fun generateSubtitles(
        videoTitle: String,
        clipStartMs: Long,
        clipEndMs: Long,
        language: SubtitleLanguage,
    ): List<SubtitleLine>
}

class PlaceholderAiClipRepository : AiClipRepository {
    override val isFirebaseAiConnected: Boolean = false

    override suspend fun suggestHighlights(
        videoTitle: String,
        durationMs: Long,
        targetClipCount: Int,
        targetClipDurationSec: Int,
    ): List<ClipSegment> {
        val safeDuration = durationMs.coerceAtLeast(5_000L)
        val clipLen = (targetClipDurationSec * 1000L).coerceIn(3_000L, safeDuration)
        val count = targetClipCount.coerceIn(1, 10)
        val maxStart = (safeDuration - clipLen).coerceAtLeast(0L)
        val step = if (count > 1 && maxStart > 0L) maxStart / (count - 1) else 0L

        return (0 until count).map { idx ->
            val start = (idx * step).coerceAtMost(maxStart)
            val end = (start + clipLen).coerceAtMost(safeDuration)
            ClipSegment(
                index = idx + 1,
                label = "Contoh Highlight #${idx + 1}",
                startMs = start,
                endMs = end,
                reason = "[CONTOH AI - Perlu Firebase] Estimasi segmen pembuka/klimaks.",
                isAiPlaceholder = true,
            )
        }
    }

    override suspend fun generateSubtitles(
        videoTitle: String,
        clipStartMs: Long,
        clipEndMs: Long,
        language: SubtitleLanguage,
    ): List<SubtitleLine> {
        val duration = (clipEndMs - clipStartMs).coerceAtLeast(3_000L)
        val lines = when (language) {
            SubtitleLanguage.ENGLISH -> listOf(
                "[Sample AI Subtitle] Hook starts here",
                "[Sample AI Subtitle] Enable Firebase for real AI",
                "[Sample AI Subtitle] Or import your own .SRT file",
                "[Sample AI Subtitle] Ready to share in HD!"
            )
            else -> listOf(
                "[Contoh Subtitle AI] Bagian pembuka clip",
                "[Contoh Subtitle AI] Aktifkan Firebase untuk AI asli",
                "[Contoh Subtitle AI] Atau impor file .SRT / edit manual",
                "[Contoh Subtitle AI] Siap simpan ke galeri HD!"
            )
        }
        val sliceCount = (duration / 4_000L).toInt().coerceIn(2, lines.size)
        val sliceMs = duration / sliceCount

        return (0 until sliceCount).map { i ->
            val s = i * sliceMs
            val e = if (i == sliceCount - 1) duration else ((i + 1) * sliceMs) - 150L
            SubtitleLine(
                index = i + 1,
                startMs = s,
                endMs = e.coerceAtLeast(s + 500L),
                text = lines[i % lines.size],
                isPlaceholder = true,
            )
        }
    }
}
