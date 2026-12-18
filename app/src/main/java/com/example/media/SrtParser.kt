package com.example.media

import com.example.data.model.SubtitleLine
import java.util.Locale

object SrtParser {
    private val timeRegex = Regex("(\\d{2}):(\\d{2}):(\\d{2})[,.](\\d{3})\\s*-->\\s*(\\d{2}):(\\d{2}):(\\d{2})[,.](\\d{3})")

    fun parse(content: String): List<SubtitleLine> {
        val blocks = content.replace("\r\n", "\n").trim().split(Regex("\n\\s*\n"))
        val result = mutableListOf<SubtitleLine>()
        var idx = 1
        for (block in blocks) {
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) continue
            val timeLineIndex = lines.indexOfFirst { timeRegex.containsMatchIn(it) }
            if (timeLineIndex < 0) continue
            val match = timeRegex.find(lines[timeLineIndex]) ?: continue
            val startMs = toMillis(
                match.groupValues[1].toLong(),
                match.groupValues[2].toLong(),
                match.groupValues[3].toLong(),
                match.groupValues[4].toLong(),
            )
            val endMs = toMillis(
                match.groupValues[5].toLong(),
                match.groupValues[6].toLong(),
                match.groupValues[7].toLong(),
                match.groupValues[8].toLong(),
            )
            val text = lines.drop(timeLineIndex + 1).joinToString("\n").trim()
            if (text.isNotBlank() && endMs > startMs) {
                result.add(
                    SubtitleLine(
                        index = idx++,
                        startMs = startMs,
                        endMs = endMs,
                        text = text,
                        isPlaceholder = false,
                    )
                )
            }
        }
        return result
    }

    fun format(lines: List<SubtitleLine>): String {
        return lines.mapIndexed { idx, line ->
            "${idx + 1}\n${formatTimestamp(line.startMs)} --> ${formatTimestamp(line.endMs)}\n${line.text}"
        }.joinToString("\n\n")
    }

    fun formatShortTime(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        val hours = mins / 60L
        return if (hours > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, mins % 60L, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun formatTimestamp(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val hours = safe / 3_600_000L
        val minutes = (safe % 3_600_000L) / 60_000L
        val seconds = (safe % 60_000L) / 1000L
        val millis = safe % 1000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, seconds, millis)
    }

    private fun toMillis(h: Long, m: Long, s: Long, ms: Long): Long {
        return h * 3_600_000L + m * 60_000L + s * 1000L + ms
    }
}
