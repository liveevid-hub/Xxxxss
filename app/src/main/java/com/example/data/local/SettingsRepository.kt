package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppSettings
import com.example.data.model.AspectRatioOption
import com.example.data.model.AutoClipMode
import com.example.data.model.OutputFolder
import com.example.data.model.OutputFormat
import com.example.data.model.ResolutionOption
import com.example.data.model.SubtitleColor
import com.example.data.model.SubtitleFont
import com.example.data.model.SubtitleLanguage
import com.example.data.model.SubtitlePosition
import com.example.data.model.SubtitleSize
import com.example.data.model.ThemeMode
import com.example.data.model.VideoCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "autoclip_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val AUTO_CLIP_ENABLED = booleanPreferencesKey("auto_clip_enabled")
        val AUTO_CLIP_MODE = stringPreferencesKey("auto_clip_mode")
        val ASPECT_RATIO = stringPreferencesKey("aspect_ratio")
        val RESOLUTION = stringPreferencesKey("resolution")
        val AUTO_SUBTITLE_ENABLED = booleanPreferencesKey("auto_subtitle_enabled")
        val SUBTITLE_LANGUAGE = stringPreferencesKey("subtitle_language")
        val SUBTITLE_FONT = stringPreferencesKey("subtitle_font")
        val SUBTITLE_SIZE = stringPreferencesKey("subtitle_size")
        val SUBTITLE_COLOR = stringPreferencesKey("subtitle_color")
        val SUBTITLE_POSITION = stringPreferencesKey("subtitle_position")
        val SUBTITLE_BACKGROUND = booleanPreferencesKey("subtitle_background")
        val CLIP_COUNT = intPreferencesKey("clip_count")
        val CLIP_DURATION_SEC = intPreferencesKey("clip_duration_sec")
        val USE_CUSTOM_DURATION = booleanPreferencesKey("use_custom_duration")
        val WATERMARK_ENABLED = booleanPreferencesKey("watermark_enabled")
        val WATERMARK_TEXT = stringPreferencesKey("watermark_text")
        val WATERMARK_LOGO_URI = stringPreferencesKey("watermark_logo_uri")
        val VIDEO_CODEC = stringPreferencesKey("video_codec")
        val BITRATE_MBPS = intPreferencesKey("bitrate_mbps")
        val OUTPUT_FOLDER = stringPreferencesKey("output_folder")
        val AUTO_SAVE_GALLERY = booleanPreferencesKey("auto_save_gallery")
        val OUTPUT_FORMAT = stringPreferencesKey("output_format")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val BACKEND_BASE_URL = stringPreferencesKey("backend_base_url")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            autoClipEnabled = prefs[Keys.AUTO_CLIP_ENABLED] ?: true,
            autoClipMode = prefs[Keys.AUTO_CLIP_MODE]?.let { name ->
                AutoClipMode.entries.find { it.name == name }
            } ?: AutoClipMode.SCENE_DETECTION,
            aspectRatio = prefs[Keys.ASPECT_RATIO]?.let { name ->
                AspectRatioOption.entries.find { it.name == name }
            } ?: AspectRatioOption.PORTRAIT_9_16,
            resolution = prefs[Keys.RESOLUTION]?.let { name ->
                ResolutionOption.entries.find { it.name == name }
            } ?: ResolutionOption.HD_1080P,
            autoSubtitleEnabled = prefs[Keys.AUTO_SUBTITLE_ENABLED] ?: true,
            subtitleLanguage = prefs[Keys.SUBTITLE_LANGUAGE]?.let { name ->
                SubtitleLanguage.entries.find { it.name == name }
            } ?: SubtitleLanguage.INDONESIA,
            subtitleFont = prefs[Keys.SUBTITLE_FONT]?.let { name ->
                SubtitleFont.entries.find { it.name == name }
            } ?: SubtitleFont.BOLD_DISPLAY,
            subtitleSize = prefs[Keys.SUBTITLE_SIZE]?.let { name ->
                SubtitleSize.entries.find { it.name == name }
            } ?: SubtitleSize.MEDIUM,
            subtitleColor = prefs[Keys.SUBTITLE_COLOR]?.let { name ->
                SubtitleColor.entries.find { it.name == name }
            } ?: SubtitleColor.YELLOW,
            subtitlePosition = prefs[Keys.SUBTITLE_POSITION]?.let { name ->
                SubtitlePosition.entries.find { it.name == name }
            } ?: SubtitlePosition.BOTTOM,
            subtitleBackground = prefs[Keys.SUBTITLE_BACKGROUND] ?: true,
            clipCount = prefs[Keys.CLIP_COUNT] ?: 3,
            clipDurationSec = prefs[Keys.CLIP_DURATION_SEC] ?: 30,
            useCustomDuration = prefs[Keys.USE_CUSTOM_DURATION] ?: false,
            watermarkEnabled = prefs[Keys.WATERMARK_ENABLED] ?: false,
            watermarkText = prefs[Keys.WATERMARK_TEXT] ?: "",
            watermarkLogoUri = prefs[Keys.WATERMARK_LOGO_URI]?.takeIf { it.isNotBlank() },
            videoCodec = prefs[Keys.VIDEO_CODEC]?.let { name ->
                VideoCodec.entries.find { it.name == name }
            } ?: VideoCodec.H264,
            bitrateMbps = prefs[Keys.BITRATE_MBPS] ?: 8,
            outputFolder = prefs[Keys.OUTPUT_FOLDER]?.let { name ->
                OutputFolder.entries.find { it.name == name }
            } ?: OutputFolder.MOVIES_AUTOCLIP,
            autoSaveToGallery = prefs[Keys.AUTO_SAVE_GALLERY] ?: true,
            outputFormat = prefs[Keys.OUTPUT_FORMAT]?.let { name ->
                OutputFormat.entries.find { it.name == name }
            } ?: OutputFormat.MP4,
            themeMode = prefs[Keys.THEME_MODE]?.let { name ->
                ThemeMode.entries.find { it.name == name }
            } ?: ThemeMode.DARK,
            backendBaseUrl = prefs[Keys.BACKEND_BASE_URL] ?: "",
        )
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.settingsDataStore.edit { prefs ->
            val current = AppSettings(
                autoClipEnabled = prefs[Keys.AUTO_CLIP_ENABLED] ?: true,
                autoClipMode = prefs[Keys.AUTO_CLIP_MODE]?.let { n -> AutoClipMode.entries.find { it.name == n } } ?: AutoClipMode.SCENE_DETECTION,
                aspectRatio = prefs[Keys.ASPECT_RATIO]?.let { n -> AspectRatioOption.entries.find { it.name == n } } ?: AspectRatioOption.PORTRAIT_9_16,
                resolution = prefs[Keys.RESOLUTION]?.let { n -> ResolutionOption.entries.find { it.name == n } } ?: ResolutionOption.HD_1080P,
                autoSubtitleEnabled = prefs[Keys.AUTO_SUBTITLE_ENABLED] ?: true,
                subtitleLanguage = prefs[Keys.SUBTITLE_LANGUAGE]?.let { n -> SubtitleLanguage.entries.find { it.name == n } } ?: SubtitleLanguage.INDONESIA,
                subtitleFont = prefs[Keys.SUBTITLE_FONT]?.let { n -> SubtitleFont.entries.find { it.name == n } } ?: SubtitleFont.BOLD_DISPLAY,
                subtitleSize = prefs[Keys.SUBTITLE_SIZE]?.let { n -> SubtitleSize.entries.find { it.name == n } } ?: SubtitleSize.MEDIUM,
                subtitleColor = prefs[Keys.SUBTITLE_COLOR]?.let { n -> SubtitleColor.entries.find { it.name == n } } ?: SubtitleColor.YELLOW,
                subtitlePosition = prefs[Keys.SUBTITLE_POSITION]?.let { n -> SubtitlePosition.entries.find { it.name == n } } ?: SubtitlePosition.BOTTOM,
                subtitleBackground = prefs[Keys.SUBTITLE_BACKGROUND] ?: true,
                clipCount = prefs[Keys.CLIP_COUNT] ?: 3,
                clipDurationSec = prefs[Keys.CLIP_DURATION_SEC] ?: 30,
                useCustomDuration = prefs[Keys.USE_CUSTOM_DURATION] ?: false,
                watermarkEnabled = prefs[Keys.WATERMARK_ENABLED] ?: false,
                watermarkText = prefs[Keys.WATERMARK_TEXT] ?: "",
                watermarkLogoUri = prefs[Keys.WATERMARK_LOGO_URI]?.takeIf { it.isNotBlank() },
                videoCodec = prefs[Keys.VIDEO_CODEC]?.let { n -> VideoCodec.entries.find { it.name == n } } ?: VideoCodec.H264,
                bitrateMbps = prefs[Keys.BITRATE_MBPS] ?: 8,
                outputFolder = prefs[Keys.OUTPUT_FOLDER]?.let { n -> OutputFolder.entries.find { it.name == n } } ?: OutputFolder.MOVIES_AUTOCLIP,
                autoSaveToGallery = prefs[Keys.AUTO_SAVE_GALLERY] ?: true,
                outputFormat = prefs[Keys.OUTPUT_FORMAT]?.let { n -> OutputFormat.entries.find { it.name == n } } ?: OutputFormat.MP4,
                themeMode = prefs[Keys.THEME_MODE]?.let { n -> ThemeMode.entries.find { it.name == n } } ?: ThemeMode.DARK,
                backendBaseUrl = prefs[Keys.BACKEND_BASE_URL] ?: "",
            )
            val next = transform(current)
            prefs[Keys.AUTO_CLIP_ENABLED] = next.autoClipEnabled
            prefs[Keys.AUTO_CLIP_MODE] = next.autoClipMode.name
            prefs[Keys.ASPECT_RATIO] = next.aspectRatio.name
            prefs[Keys.RESOLUTION] = next.resolution.name
            prefs[Keys.AUTO_SUBTITLE_ENABLED] = next.autoSubtitleEnabled
            prefs[Keys.SUBTITLE_LANGUAGE] = next.subtitleLanguage.name
            prefs[Keys.SUBTITLE_FONT] = next.subtitleFont.name
            prefs[Keys.SUBTITLE_SIZE] = next.subtitleSize.name
            prefs[Keys.SUBTITLE_COLOR] = next.subtitleColor.name
            prefs[Keys.SUBTITLE_POSITION] = next.subtitlePosition.name
            prefs[Keys.SUBTITLE_BACKGROUND] = next.subtitleBackground
            prefs[Keys.CLIP_COUNT] = next.clipCount
            prefs[Keys.CLIP_DURATION_SEC] = next.clipDurationSec
            prefs[Keys.USE_CUSTOM_DURATION] = next.useCustomDuration
            prefs[Keys.WATERMARK_ENABLED] = next.watermarkEnabled
            prefs[Keys.WATERMARK_TEXT] = next.watermarkText
            prefs[Keys.WATERMARK_LOGO_URI] = next.watermarkLogoUri.orEmpty()
            prefs[Keys.VIDEO_CODEC] = next.videoCodec.name
            prefs[Keys.BITRATE_MBPS] = next.bitrateMbps
            prefs[Keys.OUTPUT_FOLDER] = next.outputFolder.name
            prefs[Keys.AUTO_SAVE_GALLERY] = next.autoSaveToGallery
            prefs[Keys.OUTPUT_FORMAT] = next.outputFormat.name
            prefs[Keys.THEME_MODE] = next.themeMode.name
            prefs[Keys.BACKEND_BASE_URL] = next.backendBaseUrl.trim()
        }
    }

    suspend fun resetDefaults() {
        update { AppSettings() }
    }
}
