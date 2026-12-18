package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.annotation.OptIn
import androidx.media3.common.OverlaySettings
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.StaticOverlaySettings
import com.example.data.model.AppSettings
import com.example.data.model.SubtitleFont
import com.example.data.model.SubtitleLine
import com.example.data.model.SubtitlePosition

/**
 * Renders timed subtitles and optional text/logo watermark directly onto video frames
 * via Media3 BitmapOverlay during Transformer export.
 */
@OptIn(UnstableApi::class)
class SubtitleAndWatermarkOverlay(
    private val context: Context,
    private val frameWidth: Int,
    private val frameHeight: Int,
    private val settings: AppSettings,
    private val subtitles: List<SubtitleLine>,
) : BitmapOverlay() {

    private var lastSubtitleKey: String = "__INIT__"
    private var cachedBitmap: Bitmap? = null
    private val logoBitmap: Bitmap? = loadWatermarkLogo()

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        val timeMs = presentationTimeUs / 1000L
        val activeLine = if (settings.autoSubtitleEnabled && subtitles.isNotEmpty()) {
            subtitles.firstOrNull { timeMs in it.startMs..it.endMs }?.text.orEmpty()
        } else {
            ""
        }
        val key = "$activeLine|${settings.watermarkEnabled}|${settings.watermarkText}"
        if (key == lastSubtitleKey && cachedBitmap != null && !cachedBitmap!!.isRecycled) {
            return cachedBitmap!!
        }

        val bitmap = Bitmap.createBitmap(frameWidth, frameHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Optional Watermark (only when user turns it ON — never forced!)
        if (settings.watermarkEnabled) {
            drawWatermark(canvas)
        }

        // 2. Active Subtitle
        if (activeLine.isNotBlank()) {
            drawSubtitle(canvas, activeLine)
        }

        cachedBitmap?.recycle()
        cachedBitmap = bitmap
        lastSubtitleKey = key
        return bitmap
    }

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        return StaticOverlaySettings.Builder()
            .setAlphaScale(1.0f)
            .build()
    }

    override fun release() {
        super.release()
        cachedBitmap?.recycle()
        cachedBitmap = null
        logoBitmap?.recycle()
    }

    private fun drawWatermark(canvas: Canvas) {
        val pad = (minOf(frameWidth, frameHeight) * 0.045f)
        var offsetX = pad
        logoBitmap?.let { logo ->
            val targetH = (minOf(frameWidth, frameHeight) * 0.065f).toInt().coerceAtLeast(32)
            val aspect = logo.width.toFloat() / logo.height.coerceAtLeast(1).toFloat()
            val targetW = (targetH * aspect).toInt().coerceAtLeast(32)
            val dst = RectF(pad, pad, pad + targetW, pad + targetH)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha = 215 }
            canvas.drawBitmap(logo, null, dst, paint)
            offsetX = dst.right + pad * 0.4f
        }
        val text = settings.watermarkText.trim()
        if (text.isNotEmpty()) {
            val textSize = minOf(frameWidth, frameHeight) * 0.030f
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(145, 13, 17, 26)
            }
            val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(235, 255, 255, 255)
                this.textSize = textSize
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val textWidth = textPaint.measureText(text)
            val fm = textPaint.fontMetrics
            val boxH = (fm.descent - fm.ascent) + pad * 0.45f
            val boxRect = RectF(
                offsetX,
                pad,
                offsetX + textWidth + pad * 0.9f,
                pad + boxH
            )
            canvas.drawRoundRect(boxRect, boxH * 0.35f, boxH * 0.35f, bgPaint)
            canvas.drawText(
                text,
                boxRect.left + pad * 0.45f,
                boxRect.centerY() - (fm.ascent + fm.descent) / 2f,
                textPaint
            )
        }
    }

    private fun drawSubtitle(canvas: Canvas, text: String) {
        val baseSize = minOf(frameWidth, frameHeight) * settings.subtitleSize.scaleFactor
        val typeface = when (settings.subtitleFont) {
            SubtitleFont.SANS -> Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            SubtitleFont.BOLD_DISPLAY -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            SubtitleFont.SERIF -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
            SubtitleFont.MONO -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = settings.subtitleColor.argb
            textSize = baseSize
            this.typeface = typeface
            setShadowLayer(6f, 0f, 3f, Color.argb(210, 0, 0, 0))
        }

        val maxWidth = (frameWidth * 0.84f).toInt().coerceAtLeast(100)
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, textPaint, maxWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(4f, 1.15f)
            .setIncludePad(false)
            .build()

        val blockW = (0 until layout.lineCount).maxOfOrNull { layout.getLineWidth(it) } ?: maxWidth.toFloat()
        val blockH = layout.height.toFloat()
        val hPad = baseSize * 0.65f
        val vPad = baseSize * 0.42f

        val centerY = when (settings.subtitlePosition) {
            SubtitlePosition.TOP -> frameHeight * 0.16f
            SubtitlePosition.CENTER -> frameHeight * 0.50f
            SubtitlePosition.BOTTOM -> frameHeight * 0.82f
        }

        val left = (frameWidth - maxWidth) / 2f
        val top = centerY - blockH / 2f

        if (settings.subtitleBackground) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(185, 9, 12, 18)
            }
            val bgLeft = (frameWidth - blockW) / 2f - hPad
            val bgRight = (frameWidth + blockW) / 2f + hPad
            val bgRect = RectF(bgLeft, top - vPad, bgRight, top + blockH + vPad)
            canvas.drawRoundRect(bgRect, baseSize * 0.45f, baseSize * 0.45f, bgPaint)
        }

        canvas.save()
        canvas.translate(left, top)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun loadWatermarkLogo(): Bitmap? {
        val raw = settings.watermarkLogoUri ?: return null
        return runCatching {
            val uri = Uri.parse(raw)
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }.getOrNull()
    }
}
