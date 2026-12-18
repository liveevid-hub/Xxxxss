package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiClipRepository
import com.example.data.ai.PlaceholderAiClipRepository
import com.example.data.local.AppDatabase
import com.example.data.local.ClipEntity
import com.example.data.local.ClipRepository
import com.example.data.local.SettingsRepository
import com.example.data.model.AnalyzedVideo
import com.example.data.model.AppSettings
import com.example.data.model.AspectRatioOption
import com.example.data.model.AutoClipMode
import com.example.data.model.ClipSegment
import com.example.data.model.GeneratedClipResult
import com.example.data.model.HistoryDateFilter
import com.example.data.model.PipelineStep
import com.example.data.model.ProcessingState
import com.example.data.model.SourcePlatform
import com.example.data.model.SubtitleLine
import com.example.data.remote.LinkMetadataService
import com.example.data.remote.LinkResult
import com.example.media.SrtParser
import com.example.media.VideoAnalyzer
import com.example.media.VideoProcessor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

enum class AppTab(val route: String) {
    HOME("home"),
    SETTINGS("settings"),
    HISTORY("history"),
    PROFILE("profile"),
}

data class HistoryFilters(
    val platform: SourcePlatform? = null,
    val aspectRatio: AspectRatioOption? = null,
    val dateFilter: HistoryDateFilter = HistoryDateFilter.ALL,
    val query: String = "",
)

class AutoClipViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val clipRepository = ClipRepository(database.clipDao())
    private val settingsRepository = SettingsRepository(application)
    private val linkService = LinkMetadataService()
    private val videoAnalyzer = VideoAnalyzer(application)
    private val videoProcessor = VideoProcessor(application)
    val aiRepository: AiClipRepository = PlaceholderAiClipRepository()

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings(),
    )

    private val _currentTab = MutableStateFlow(AppTab.HOME)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _showProcessScreen = MutableStateFlow(false)
    val showProcessScreen: StateFlow<Boolean> = _showProcessScreen.asStateFlow()

    private val _urlInput = MutableStateFlow("")
    val urlInput: StateFlow<String> = _urlInput.asStateFlow()

    private val _detectedPlatform = MutableStateFlow(SourcePlatform.UNKNOWN)
    val detectedPlatform: StateFlow<SourcePlatform> = _detectedPlatform.asStateFlow()

    private val _isAnalyzing = MutableStateFlow(false)
    val isAnalyzing: StateFlow<Boolean> = _isAnalyzing.asStateFlow()

    private val _analyzeError = MutableStateFlow<String?>(null)
    val analyzeError: StateFlow<String?> = _analyzeError.asStateFlow()

    private val _analyzedVideo = MutableStateFlow<AnalyzedVideo?>(null)
    val analyzedVideo: StateFlow<AnalyzedVideo?> = _analyzedVideo.asStateFlow()

    private val _customSubtitles = MutableStateFlow<List<SubtitleLine>>(emptyList())
    val customSubtitles: StateFlow<List<SubtitleLine>> = _customSubtitles.asStateFlow()

    private val _customSubtitleSourceName = MutableStateFlow<String?>(null)
    val customSubtitleSourceName: StateFlow<String?> = _customSubtitleSourceName.asStateFlow()

    private val _processingState = MutableStateFlow<ProcessingState>(ProcessingState.Idle)
    val processingState: StateFlow<ProcessingState> = _processingState.asStateFlow()

    private val _historyFilters = MutableStateFlow(HistoryFilters())
    val historyFilters: StateFlow<HistoryFilters> = _historyFilters.asStateFlow()

    private val _backendTestStatus = MutableStateFlow<String?>(null)
    val backendTestStatus: StateFlow<String?> = _backendTestStatus.asStateFlow()

    private val _isTestingBackend = MutableStateFlow(false)
    val isTestingBackend: StateFlow<Boolean> = _isTestingBackend.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>()
    val snackbarMessage = _snackbarMessage.asSharedFlow()

    private var activeProcessJob: Job? = null

    val allClips: StateFlow<List<ClipEntity>> = clipRepository.allClips.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val filteredClips: StateFlow<List<ClipEntity>> = combine(allClips, _historyFilters) { clips, f ->
        val now = System.currentTimeMillis()
        clips.filter { clip ->
            val matchPlatform = f.platform == null || clip.platform.equals(f.platform.name, ignoreCase = true)
            val matchRatio = f.aspectRatio == null || clip.aspectRatio == f.aspectRatio.ratioText
            val matchDate = when (f.dateFilter) {
                HistoryDateFilter.ALL -> true
                HistoryDateFilter.TODAY -> (now - clip.createdAt) <= 86_400_000L
                HistoryDateFilter.LAST_7_DAYS -> (now - clip.createdAt) <= 7L * 86_400_000L
                HistoryDateFilter.LAST_30_DAYS -> (now - clip.createdAt) <= 30L * 86_400_000L
            }
            val matchQuery = f.query.isBlank() ||
                clip.title.contains(f.query.trim(), ignoreCase = true) ||
                clip.platform.contains(f.query.trim(), ignoreCase = true)
            matchPlatform && matchRatio && matchDate && matchQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    fun selectTab(tab: AppTab) {
        _currentTab.value = tab
        _showProcessScreen.value = false
    }

    fun openProcessScreen() {
        _showProcessScreen.value = true
    }

    fun closeProcessScreen() {
        _showProcessScreen.value = false
    }

    fun onUrlChanged(newUrl: String) {
        _urlInput.value = newUrl
        _detectedPlatform.value = linkService.detectPlatform(newUrl)
        _analyzeError.value = null
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            settingsRepository.update(transform)
        }
    }

    fun resetSettings() {
        viewModelScope.launch {
            settingsRepository.resetDefaults()
            _snackbarMessage.emit("Pengaturan dikembalikan ke default.")
        }
    }

    fun analyzeUrl() {
        val raw = _urlInput.value.trim()
        viewModelScope.launch {
            _isAnalyzing.value = true
            _analyzeError.value = null
            when (val res = linkService.analyzeUrl(raw, settings.value.backendBaseUrl)) {
                is LinkResult.Success -> {
                    _analyzedVideo.value = res.data
                    _detectedPlatform.value = res.data.platform
                }
                is LinkResult.Error -> {
                    _analyzedVideo.value = null
                    _analyzeError.value = listOfNotNull(res.message, res.detail).joinToString("\n")
                }
            }
            _isAnalyzing.value = false
        }
    }

    fun onLocalVideoPicked(uri: Uri) {
        viewModelScope.launch {
            _isAnalyzing.value = true
            _analyzeError.value = null
            videoAnalyzer.analyzeLocalVideo(uri)
                .onSuccess { analyzed ->
                    _analyzedVideo.value = analyzed
                    _detectedPlatform.value = SourcePlatform.LOCAL
                    _urlInput.value = uri.toString()
                    _snackbarMessage.emit("Video lokal siap dipotong (${analyzed.width}×${analyzed.height}).")
                }
                .onFailure { err ->
                    _analyzeError.value = "Gagal membaca video lokal: ${err.localizedMessage ?: "format tidak didukung"}"
                }
            _isAnalyzing.value = false
        }
    }

    fun clearAnalyzedVideo() {
        _analyzedVideo.value = null
        _analyzeError.value = null
        _urlInput.value = ""
        _detectedPlatform.value = SourcePlatform.UNKNOWN
    }

    fun onSrtFilePicked(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.onSuccess { raw ->
                val parsed = SrtParser.parse(raw)
                if (parsed.isEmpty()) {
                    _snackbarMessage.emit("File .SRT kosong atau format timestamp tidak valid.")
                } else {
                    _customSubtitles.value = parsed
                    _customSubtitleSourceName.value = "File .SRT (${parsed.size} baris)"
                    _snackbarMessage.emit("Berhasil memuat ${parsed.size} baris subtitle asli dari .SRT!")
                }
            }.onFailure {
                _snackbarMessage.emit("Gagal membaca file subtitle: ${it.localizedMessage}")
            }
        }
    }

    fun setSingleCustomSubtitle(text: String) {
        val clean = text.trim()
        if (clean.isBlank()) {
            _customSubtitles.value = emptyList()
            _customSubtitleSourceName.value = null
            return
        }
        val lines = clean.lines().map { it.trim() }.filter { it.isNotBlank() }
        val durationMs = (settings.value.clipDurationSec * 1000L).coerceAtLeast(3_000L)
        val perLine = durationMs / lines.size.coerceAtLeast(1)
        _customSubtitles.value = lines.mapIndexed { i, line ->
            SubtitleLine(
                index = i + 1,
                startMs = i * perLine,
                endMs = ((i + 1) * perLine - 100L).coerceAtLeast(i * perLine + 500L),
                text = line,
                isPlaceholder = false,
            )
        }
        _customSubtitleSourceName.value = "Subtitle Manual (${lines.size} baris)"
    }

    fun clearCustomSubtitles() {
        _customSubtitles.value = emptyList()
        _customSubtitleSourceName.value = null
    }

    fun startAutoClip() {
        val video = _analyzedVideo.value
        if (video == null) {
            viewModelScope.launch {
                _snackbarMessage.emit("Pilih video lokal atau analisis link terlebih dahulu.")
            }
            return
        }

        activeProcessJob?.cancel()
        _showProcessScreen.value = true

        activeProcessJob = viewModelScope.launch {
            val cfg = settings.value
            val logs = mutableListOf<String>()
            var usedPlaceholderNotice = false

            fun pushLog(msg: String) {
                logs.add(msg)
                if (logs.size > 14) logs.removeAt(0)
            }

            try {
                // STEP 1: LOAD / DOWNLOAD
                pushLog("Menyiapkan sumber video (${video.platform.label})...")
                _processingState.value = ProcessingState.Running(
                    currentStep = PipelineStep.LOAD,
                    stepMessage = "Memuat sumber video...",
                    overallProgress = 0.05f,
                    currentClipIndex = 0,
                    totalClips = cfg.clipCount,
                    logs = logs.toList(),
                )

                val sourceUri: Uri
                val durationMs: Long
                if (!video.localVideoUri.isNullOrBlank()) {
                    sourceUri = Uri.parse(video.localVideoUri)
                    durationMs = video.durationMs.coerceAtLeast(2_000L)
                    pushLog("Video lokal terverifikasi: ${video.width}×${video.height} (${SrtParser.formatShortTime(durationMs)})")
                } else {
                    val backend = cfg.backendBaseUrl.trim()
                    if (backend.isBlank()) {
                        _processingState.value = ProcessingState.Error(
                            message = "Link ${video.platform.label} membutuhkan backend yt-dlp opsional.",
                            detail = "Anda tetap bisa mencoba semua fitur secara 100% nyata tanpa server dengan menekan tombol \"Pilih Video Lokal\" di Beranda, atau isi URL server FastAPI yt-dlp + faster-whisper di menu Pengaturan."
                        )
                        return@launch
                    }
                    pushLog("Mengunduh video via backend yt-dlp...")
                    val dlDir = File(getApplication<Application>().cacheDir, "downloads").apply { mkdirs() }
                    val dlFile = File(dlDir, "src_${System.currentTimeMillis()}.mp4")
                    when (val dlRes = linkService.downloadViaBackend(backend, video.sourceUrl, dlFile)) {
                        is LinkResult.Success -> {
                            sourceUri = Uri.fromFile(dlRes.data)
                            val meta = videoAnalyzer.analyzeLocalVideo(sourceUri).getOrNull()
                            durationMs = meta?.durationMs ?: video.durationMs.coerceAtLeast(15_000L)
                            pushLog("Download selesai (${dlRes.data.length() / 1024} KB).")
                        }
                        is LinkResult.Error -> {
                            _processingState.value = ProcessingState.Error(dlRes.message, dlRes.detail)
                            return@launch
                        }
                    }
                }

                // STEP 2: ANALYZE & SCENE DETECTION
                pushLog("Menganalisis video (${cfg.autoClipMode.label})...")
                _processingState.value = ProcessingState.Running(
                    currentStep = PipelineStep.ANALYZE,
                    stepMessage = "Menganalisis frame & durasi video...",
                    overallProgress = 0.16f,
                    currentClipIndex = 0,
                    totalClips = cfg.clipCount,
                    logs = logs.toList(),
                )

                val segments: List<ClipSegment> = if (!cfg.autoClipEnabled) {
                    listOf(
                        ClipSegment(
                            index = 1,
                            label = "Clip Utama",
                            startMs = 0L,
                            endMs = (cfg.clipDurationSec * 1000L).coerceAtMost(durationMs),
                            reason = "Auto Clip nonaktif — 1 clip dari awal video."
                        )
                    )
                } else {
                    when (cfg.autoClipMode) {
                        AutoClipMode.FIXED_DURATION -> videoAnalyzer.buildFixedSegments(
                            durationMs = durationMs,
                            targetClipCount = cfg.clipCount,
                            targetClipDurationSec = cfg.clipDurationSec,
                        )
                        AutoClipMode.SCENE_DETECTION -> videoAnalyzer.detectSceneSegments(
                            uri = sourceUri,
                            durationMs = durationMs,
                            targetClipCount = cfg.clipCount,
                            targetClipDurationSec = cfg.clipDurationSec,
                            onProgress = { p ->
                                _processingState.value = ProcessingState.Running(
                                    currentStep = PipelineStep.ANALYZE,
                                    stepMessage = "Deteksi perubahan scene (${(p * 100).toInt()}%)...",
                                    overallProgress = 0.14f + p * 0.12f,
                                    currentClipIndex = 0,
                                    totalClips = cfg.clipCount,
                                    logs = logs.toList(),
                                )
                            }
                        )
                        AutoClipMode.AI_HIGHLIGHT -> {
                            usedPlaceholderNotice = true
                            pushLog("Highlight AI: menggunakan contoh segmen (Firebase belum aktif).")
                            aiRepository.suggestHighlights(
                                videoTitle = video.title,
                                durationMs = durationMs,
                                targetClipCount = cfg.clipCount,
                                targetClipDurationSec = cfg.clipDurationSec,
                            )
                        }
                    }
                }

                // STEP 3: CLIP PLAN
                pushLog("${segments.size} segmen clip siap diproses.")
                _processingState.value = ProcessingState.Running(
                    currentStep = PipelineStep.CLIP,
                    stepMessage = "Menyusun ${segments.size} segmen clip...",
                    overallProgress = 0.28f,
                    currentClipIndex = 0,
                    totalClips = segments.size,
                    logs = logs.toList(),
                    usedPlaceholderNotice = usedPlaceholderNotice,
                )

                val clipDir = File(getApplication<Application>().cacheDir, "clips").apply { mkdirs() }
                val generatedResults = mutableListOf<GeneratedClipResult>()
                val customSubs = _customSubtitles.value

                // STEP 4-6: PER CLIP -> SUBTITLE -> RENDER -> SAVE
                segments.forEachIndexed { idx, segment ->
                    val clipNum = idx + 1
                    val perClipBase = 0.30f + (idx.toFloat() / segments.size.toFloat()) * 0.66f
                    val perClipSpan = 0.66f / segments.size.toFloat()

                    val clipSubtitles: List<SubtitleLine>
                    val isPlaceholderSub: Boolean
                    if (cfg.autoSubtitleEnabled) {
                        _processingState.value = ProcessingState.Running(
                            currentStep = PipelineStep.SUBTITLE,
                            stepMessage = "Menyiapkan subtitle clip #$clipNum/${segments.size}...",
                            overallProgress = perClipBase + perClipSpan * 0.10f,
                            currentClipIndex = clipNum,
                            totalClips = segments.size,
                            logs = logs.toList(),
                            usedPlaceholderNotice = usedPlaceholderNotice,
                        )
                        when {
                            customSubs.isNotEmpty() -> {
                                clipSubtitles = customSubs.filter {
                                    it.endMs > 0L && it.startMs <= segment.durationMs
                                }.map {
                                    it.copy(endMs = it.endMs.coerceAtMost(segment.durationMs))
                                }
                                isPlaceholderSub = false
                                pushLog("Clip #$clipNum: memakai ${clipSubtitles.size} baris subtitle asli.")
                            }
                            cfg.backendBaseUrl.isNotBlank() && video.localVideoUri.isNullOrBlank() -> {
                                val tr = linkService.transcribeViaBackend(
                                    cfg.backendBaseUrl,
                                    video.sourceUrl,
                                    cfg.subtitleLanguage.code,
                                )
                                if (tr is LinkResult.Success && tr.data.isNotEmpty()) {
                                    clipSubtitles = tr.data.filter {
                                        it.endMs >= segment.startMs && it.startMs <= segment.endMs
                                    }.map {
                                        it.copy(
                                            startMs = (it.startMs - segment.startMs).coerceAtLeast(0L),
                                            endMs = (it.endMs - segment.startMs).coerceAtMost(segment.durationMs),
                                        )
                                    }
                                    isPlaceholderSub = false
                                    pushLog("Clip #$clipNum: transkripsi Whisper backend berhasil.")
                                } else {
                                    clipSubtitles = aiRepository.generateSubtitles(
                                        video.title, segment.startMs, segment.endMs, cfg.subtitleLanguage
                                    )
                                    isPlaceholderSub = true
                                    usedPlaceholderNotice = true
                                }
                            }
                            else -> {
                                clipSubtitles = aiRepository.generateSubtitles(
                                    video.title, segment.startMs, segment.endMs, cfg.subtitleLanguage
                                )
                                isPlaceholderSub = true
                                usedPlaceholderNotice = true
                                pushLog("Clip #$clipNum: contoh subtitle AI (Firebase belum aktif).")
                            }
                        }
                    } else {
                        clipSubtitles = emptyList()
                        isPlaceholderSub = false
                    }

                    // RENDER WITH MEDIA3 TRANSFORMER
                    val ext = cfg.outputFormat.extension
                    val safeTitle = "${video.title.take(24)}_${cfg.aspectRatio.ratioText.replace(":", "x")}_C$clipNum"
                    val outFile = File(clipDir, "autoclip_${System.currentTimeMillis()}_$clipNum.$ext")
                    pushLog("Render clip #$clipNum (${cfg.aspectRatio.ratioText} ${cfg.resolution.shortLabel} ${cfg.videoCodec.label})...")

                    val renderedFile = videoProcessor.renderClip(
                        sourceUri = sourceUri,
                        segment = segment,
                        settings = cfg,
                        subtitles = clipSubtitles,
                        outputFile = outFile,
                        onProgress = { renderP ->
                            _processingState.value = ProcessingState.Running(
                                currentStep = PipelineStep.RENDER,
                                stepMessage = "Merender clip #$clipNum/${segments.size} (${(renderP * 100).toInt()}%)...",
                                overallProgress = perClipBase + perClipSpan * (0.15f + renderP * 0.72f),
                                currentClipIndex = clipNum,
                                totalClips = segments.size,
                                logs = logs.toList(),
                                usedPlaceholderNotice = usedPlaceholderNotice,
                            )
                        }
                    )

                    val thumbPath = videoAnalyzer.extractThumbnail(renderedFile.absolutePath, 600L)

                    // SAVE TO GALLERY (MediaStore)
                    var galleryUriStr: String? = null
                    var savedToGallery = false
                    if (cfg.autoSaveToGallery) {
                        _processingState.value = ProcessingState.Running(
                            currentStep = PipelineStep.SAVE,
                            stepMessage = "Menyimpan clip #$clipNum ke galeri...",
                            overallProgress = perClipBase + perClipSpan * 0.92f,
                            currentClipIndex = clipNum,
                            totalClips = segments.size,
                            logs = logs.toList(),
                            usedPlaceholderNotice = usedPlaceholderNotice,
                        )
                        val saveRes = videoProcessor.saveToGallery(renderedFile, safeTitle, cfg)
                        saveRes.onSuccess { gUri ->
                            galleryUriStr = gUri.toString()
                            savedToGallery = true
                            pushLog("Clip #$clipNum tersimpan ke galeri ✅")
                        }.onFailure { err ->
                            pushLog("Clip #$clipNum gagal masuk galeri: ${err.localizedMessage}")
                        }
                    }

                    val entityId = clipRepository.insert(
                        ClipEntity(
                            title = "$safeTitle",
                            sourceUrl = video.sourceUrl,
                            platform = video.platform.name,
                            localFilePath = renderedFile.absolutePath,
                            galleryUri = galleryUriStr,
                            thumbnailPath = thumbPath,
                            durationMs = segment.durationMs,
                            startMs = segment.startMs,
                            endMs = segment.endMs,
                            aspectRatio = cfg.aspectRatio.ratioText,
                            resolution = cfg.resolution.shortLabel,
                            codec = cfg.videoCodec.label,
                            format = cfg.outputFormat.extension.uppercase(),
                            fileSizeBytes = renderedFile.length(),
                            hasSubtitle = clipSubtitles.isNotEmpty(),
                            watermarkText = if (cfg.watermarkEnabled) cfg.watermarkText else "",
                            isSavedToGallery = savedToGallery,
                        )
                    )

                    generatedResults.add(
                        GeneratedClipResult(
                            id = entityId,
                            title = safeTitle,
                            localPath = renderedFile.absolutePath,
                            galleryUri = galleryUriStr,
                            thumbnailPath = thumbPath,
                            startMs = segment.startMs,
                            endMs = segment.endMs,
                            durationMs = segment.durationMs,
                            aspectRatio = cfg.aspectRatio.ratioText,
                            resolution = cfg.resolution.shortLabel,
                            format = cfg.outputFormat.extension.uppercase(),
                            fileSizeBytes = renderedFile.length(),
                            isSavedToGallery = savedToGallery,
                            usedPlaceholderSubtitle = isPlaceholderSub,
                            usedPlaceholderHighlights = segment.isAiPlaceholder,
                        )
                    )
                }

                _processingState.value = ProcessingState.Completed(
                    clips = generatedResults,
                    usedPlaceholderNotice = usedPlaceholderNotice,
                )
            } catch (e: CancellationException) {
                _processingState.value = ProcessingState.Idle
                throw e
            } catch (e: Exception) {
                _processingState.value = ProcessingState.Error(
                    message = "Gagal memproses video.",
                    detail = e.localizedMessage ?: "Periksa format video atau coba turunkan resolusi ke 720p."
                )
            }
        }
    }

    fun cancelProcessing() {
        activeProcessJob?.cancel()
        _processingState.value = ProcessingState.Idle
        _showProcessScreen.value = false
    }

    fun saveGeneratedClipToGallery(result: GeneratedClipResult) {
        viewModelScope.launch {
            val cfg = settings.value
            val saveRes = videoProcessor.saveToGallery(File(result.localPath), result.title, cfg)
            saveRes.onSuccess { uri ->
                val existing = clipRepository.getById(result.id)
                if (existing != null) {
                    clipRepository.update(existing.copy(galleryUri = uri.toString(), isSavedToGallery = true))
                }
                val current = _processingState.value
                if (current is ProcessingState.Completed) {
                    _processingState.value = current.copy(
                        clips = current.clips.map {
                            if (it.id == result.id) it.copy(galleryUri = uri.toString(), isSavedToGallery = true) else it
                        }
                    )
                }
                _snackbarMessage.emit("Clip berhasil disimpan ke galeri ✅")
            }.onFailure { err ->
                _snackbarMessage.emit("Gagal menyimpan ke galeri: ${err.localizedMessage}")
            }
        }
    }

    fun shareClip(localPath: String, galleryUri: String?, title: String) {
        runCatching {
            videoProcessor.shareClip(localPath, galleryUri, title)
        }.onFailure {
            viewModelScope.launch {
                _snackbarMessage.emit("Tidak dapat membagikan file video: ${it.localizedMessage}")
            }
        }
    }

    fun deleteClip(clip: ClipEntity) {
        viewModelScope.launch {
            clipRepository.deleteById(clip.id)
            runCatching { File(clip.localFilePath).delete() }
            runCatching { clip.thumbnailPath?.let { File(it).delete() } }
            _snackbarMessage.emit("Clip dihapus dari riwayat.")
        }
    }

    fun reEditClip(clip: ClipEntity) {
        viewModelScope.launch {
            val sourceUri = clip.sourceUrl
            val platform = SourcePlatform.entries.find { it.name == clip.platform } ?: SourcePlatform.LOCAL
            if (sourceUri.startsWith("content://") || sourceUri.startsWith("file://")) {
                videoAnalyzer.analyzeLocalVideo(Uri.parse(sourceUri))
                    .onSuccess {
                        _analyzedVideo.value = it
                        _urlInput.value = sourceUri
                        _detectedPlatform.value = platform
                        _currentTab.value = AppTab.HOME
                        _showProcessScreen.value = false
                        _snackbarMessage.emit("Video dimuat ulang untuk diedit.")
                    }
                    .onFailure {
                        _urlInput.value = sourceUri
                        _detectedPlatform.value = platform
                        _currentTab.value = AppTab.HOME
                        _showProcessScreen.value = false
                        _snackbarMessage.emit("Pilih ulang file video sumber di Beranda.")
                    }
            } else {
                _urlInput.value = sourceUri
                _detectedPlatform.value = platform
                _currentTab.value = AppTab.HOME
                _showProcessScreen.value = false
                analyzeUrl()
            }
        }
    }

    fun updateHistoryFilters(transform: (HistoryFilters) -> HistoryFilters) {
        _historyFilters.value = transform(_historyFilters.value)
    }

    fun testBackend(url: String) {
        viewModelScope.launch {
            _isTestingBackend.value = true
            _backendTestStatus.value = null
            when (val res = linkService.testBackendConnection(url)) {
                is LinkResult.Success -> _backendTestStatus.value = "✅ ${res.data}"
                is LinkResult.Error -> _backendTestStatus.value = "❌ ${res.message} ${res.detail.orEmpty()}"
            }
            _isTestingBackend.value = false
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            allClips.value.forEach { clip ->
                runCatching { File(clip.localFilePath).delete() }
                runCatching { clip.thumbnailPath?.let { File(it).delete() } }
            }
            clipRepository.clearAll()
            _snackbarMessage.emit("Semua riwayat clip telah dibersihkan.")
        }
    }
}
