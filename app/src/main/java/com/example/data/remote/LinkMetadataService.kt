package com.example.data.remote

import com.example.data.model.AnalyzedVideo
import com.example.data.model.SourcePlatform
import com.example.data.model.SubtitleLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

sealed interface LinkResult<out T> {
    data class Success<T>(val data: T) : LinkResult<T>
    data class Error(val message: String, val detail: String? = null) : LinkResult<Nothing>
}

class LinkMetadataService {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun detectPlatform(url: String): SourcePlatform = SourcePlatform.fromUrl(url)

    fun isValidHttpUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        return (trimmed.startsWith("https://") || trimmed.startsWith("http://")) &&
            trimmed.contains(".") &&
            !trimmed.contains(" ")
    }

    suspend fun analyzeUrl(
        rawUrl: String,
        backendBaseUrl: String = "",
    ): LinkResult<AnalyzedVideo> = withContext(Dispatchers.IO) {
        val url = rawUrl.trim()
        if (url.isBlank()) {
            return@withContext LinkResult.Error("Masukkan link YouTube, TikTok, atau Instagram terlebih dahulu.")
        }
        if (!isValidHttpUrl(url)) {
            return@withContext LinkResult.Error(
                "Format link tidak valid.",
                "Pastikan URL diawali dengan https:// (contoh: https://youtu.be/...)"
            )
        }
        val platform = detectPlatform(url)
        if (platform == SourcePlatform.UNKNOWN) {
            return@withContext LinkResult.Error(
                "Platform tidak dikenali.",
                "Saat ini hanya mendukung link YouTube, TikTok, dan Instagram, atau pilih video lokal dari perangkat."
            )
        }

        // 1) If user configured a self-hosted yt-dlp + faster-whisper FastAPI backend, query it first.
        val cleanBackend = backendBaseUrl.trim().trimEnd('/')
        if (cleanBackend.isNotBlank()) {
            val backendResult = analyzeViaBackend(cleanBackend, url, platform)
            if (backendResult is LinkResult.Success) {
                return@withContext backendResult
            }
        }

        // 2) Fallback to real public oEmbed endpoints (YouTube & TikTok)
        return@withContext when (platform) {
            SourcePlatform.YOUTUBE -> fetchYouTubeOEmbed(url)
            SourcePlatform.TIKTOK -> fetchTikTokOEmbed(url)
            SourcePlatform.INSTAGRAM -> LinkResult.Error(
                "Instagram tidak menyediakan oEmbed publik tanpa token.",
                "Untuk memproses video Instagram, unduh video ke perangkat lalu pilih lewat tombol \"Pilih Video Lokal\", atau hubungkan server backend yt-dlp opsional di menu Pengaturan."
            )
            else -> LinkResult.Error("Platform belum didukung untuk analisis link langsung.")
        }
    }

    private fun fetchYouTubeOEmbed(url: String): LinkResult<AnalyzedVideo> {
        return try {
            val encoded = URLEncoder.encode(url, "UTF-8")
            val request = Request.Builder()
                .url("https://www.youtube.com/oembed?url=$encoded&format=json")
                .header("User-Agent", "AutoClipPro-Android/1.0")
                .build()
            client.newCall(request).execute().use { response ->
                when (response.code) {
                    200 -> {
                        val body = response.body?.string().orEmpty()
                        val json = JSONObject(body)
                        val title = json.optString("title", "Video YouTube")
                        val author = json.optString("author_name", "YouTube Creator")
                        val thumb = json.optString("thumbnail_url").takeIf { it.isNotBlank() }
                        val w = json.optInt("thumbnail_width", 1280)
                        val h = json.optInt("thumbnail_height", 720)
                        LinkResult.Success(
                            AnalyzedVideo(
                                title = title,
                                author = author,
                                platform = SourcePlatform.YOUTUBE,
                                sourceUrl = url,
                                thumbnailUrl = thumb,
                                width = w,
                                height = h,
                                canProcessOnDevice = false,
                                infoMessage = "Metadata asli berhasil diambil dari YouTube. Untuk download & clip langsung dari link, aktifkan backend yt-dlp opsional di Pengaturan — atau pilih file video lokal di bawah untuk pemotongan 100% di perangkat."
                            )
                        )
                    }
                    401, 403 -> LinkResult.Error(
                        "Video private atau dibatasi.",
                        "Video YouTube ini tidak bisa diakses publik atau embedding dinonaktifkan."
                    )
                    404 -> LinkResult.Error(
                        "Video tidak ditemukan.",
                        "Pastikan link YouTube benar dan video belum dihapus."
                    )
                    else -> LinkResult.Error(
                        "Gagal mengambil info video (HTTP ${response.code}).",
                        "Coba periksa kembali URL atau koneksi internet Anda."
                    )
                }
            }
        } catch (e: IOException) {
            LinkResult.Error(
                "Koneksi gagal ke YouTube.",
                e.localizedMessage ?: "Periksa koneksi internet Anda lalu coba lagi."
            )
        } catch (e: Exception) {
            LinkResult.Error("Gagal membaca metadata YouTube.", e.localizedMessage)
        }
    }

    private fun fetchTikTokOEmbed(url: String): LinkResult<AnalyzedVideo> {
        return try {
            val encoded = URLEncoder.encode(url, "UTF-8")
            val request = Request.Builder()
                .url("https://www.tiktok.com/oembed?url=$encoded")
                .header("User-Agent", "AutoClipPro-Android/1.0")
                .build()
            client.newCall(request).execute().use { response ->
                when (response.code) {
                    200 -> {
                        val body = response.body?.string().orEmpty()
                        val json = JSONObject(body)
                        val title = json.optString("title", "Video TikTok")
                        val author = json.optString("author_name", "TikTok Creator")
                        val thumb = json.optString("thumbnail_url").takeIf { it.isNotBlank() }
                        LinkResult.Success(
                            AnalyzedVideo(
                                title = title,
                                author = author,
                                platform = SourcePlatform.TIKTOK,
                                sourceUrl = url,
                                thumbnailUrl = thumb,
                                width = 1080,
                                height = 1920,
                                canProcessOnDevice = false,
                                infoMessage = "Metadata asli berhasil diambil dari TikTok. Untuk download & clip otomatis dari link, hubungkan backend yt-dlp di Pengaturan atau pilih video lokal dari perangkat."
                            )
                        )
                    }
                    400, 404 -> LinkResult.Error(
                        "Video TikTok tidak ditemukan atau private.",
                        "Pastikan link TikTok lengkap (bukan private) dan masih aktif."
                    )
                    else -> LinkResult.Error(
                        "Gagal mengambil info TikTok (HTTP ${response.code}).",
                        "Coba gunakan link TikTok versi web atau pilih video lokal."
                    )
                }
            }
        } catch (e: IOException) {
            LinkResult.Error(
                "Koneksi gagal ke TikTok.",
                e.localizedMessage ?: "Periksa koneksi internet Anda."
            )
        } catch (e: Exception) {
            LinkResult.Error("Gagal membaca metadata TikTok.", e.localizedMessage)
        }
    }

    private fun analyzeViaBackend(
        baseUrl: String,
        url: String,
        platform: SourcePlatform,
    ): LinkResult<AnalyzedVideo> {
        return try {
            val payload = JSONObject().put("url", url).toString()
            val req = Request.Builder()
                .url("$baseUrl/api/analyze")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return LinkResult.Error("Backend gagal (${resp.code}).")
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                LinkResult.Success(
                    AnalyzedVideo(
                        title = json.optString("title", "Video ${platform.label}"),
                        author = json.optString("uploader", platform.label),
                        platform = platform,
                        sourceUrl = url,
                        thumbnailUrl = json.optString("thumbnail").takeIf { it.isNotBlank() },
                        durationMs = (json.optDouble("duration", 0.0) * 1000).toLong(),
                        width = json.optInt("width", 1920),
                        height = json.optInt("height", 1080),
                        canProcessOnDevice = true,
                        infoMessage = "Terhubung ke backend yt-dlp lokal. Video siap diunduh dan dipotong otomatis."
                    )
                )
            }
        } catch (e: Exception) {
            LinkResult.Error("Backend tidak dapat dijangkau.", e.localizedMessage)
        }
    }

    suspend fun downloadViaBackend(
        baseUrl: String,
        url: String,
        destFile: File,
    ): LinkResult<File> = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        if (cleanBase.isBlank()) {
            return@withContext LinkResult.Error("URL Backend belum diatur di Pengaturan.")
        }
        return@withContext try {
            val payload = JSONObject().put("url", url).toString()
            val req = Request.Builder()
                .url("$cleanBase/api/download")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext LinkResult.Error(
                        "Gagal mengunduh dari backend (HTTP ${resp.code}).",
                        "Pastikan server FastAPI yt-dlp berjalan dan link video publik."
                    )
                }
                val body = resp.body ?: return@withContext LinkResult.Error("Respon unduhan kosong.")
                destFile.parentFile?.mkdirs()
                body.byteStream().use { input ->
                    destFile.outputStream().use { output -> input.copyTo(output) }
                }
                if (destFile.length() == 0L) {
                    return@withContext LinkResult.Error("File video hasil unduhan kosong.")
                }
                LinkResult.Success(destFile)
            }
        } catch (e: Exception) {
            LinkResult.Error(
                "Gagal mengunduh video dari server lokal.",
                e.localizedMessage
            )
        }
    }

    suspend fun transcribeViaBackend(
        baseUrl: String,
        url: String,
        languageCode: String,
    ): LinkResult<List<SubtitleLine>> = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        if (cleanBase.isBlank()) {
            return@withContext LinkResult.Error("URL Backend belum diatur.")
        }
        return@withContext try {
            val payload = JSONObject()
                .put("url", url)
                .put("language", languageCode)
                .toString()
            val req = Request.Builder()
                .url("$cleanBase/api/transcribe")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext LinkResult.Error("Transkripsi backend gagal (HTTP ${resp.code}).")
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                val arr = json.optJSONArray("segments") ?: return@withContext LinkResult.Success(emptyList())
                val lines = (0 until arr.length()).map { i ->
                    val seg = arr.getJSONObject(i)
                    SubtitleLine(
                        index = i + 1,
                        startMs = (seg.optDouble("start", 0.0) * 1000).toLong(),
                        endMs = (seg.optDouble("end", 1.0) * 1000).toLong(),
                        text = seg.optString("text", "").trim(),
                        isPlaceholder = false,
                    )
                }.filter { it.text.isNotBlank() }
                LinkResult.Success(lines)
            }
        } catch (e: Exception) {
            LinkResult.Error("Gagal menghubungi endpoint Whisper backend.", e.localizedMessage)
        }
    }

    suspend fun testBackendConnection(baseUrl: String): LinkResult<String> = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        if (cleanBase.isBlank()) {
            return@withContext LinkResult.Error("Masukkan URL server backend terlebih dahulu (contoh: http://192.168.1.10:8000).")
        }
        return@withContext try {
            val req = Request.Builder().url("$cleanBase/health").get().build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    LinkResult.Success("Terhubung ke server backend yt-dlp & Whisper (${resp.code}).")
                } else {
                    LinkResult.Error("Server merespon HTTP ${resp.code}.")
                }
            }
        } catch (e: Exception) {
            LinkResult.Error("Tidak dapat terhubung ke server.", e.localizedMessage)
        }
    }
}
