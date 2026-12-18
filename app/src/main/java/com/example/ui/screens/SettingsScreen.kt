package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BrandingWatermark
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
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
import com.example.ui.components.FirebaseNoticeBanner
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun SettingsScreen(
    settings: AppSettings,
    isTestingBackend: Boolean,
    backendTestStatus: String?,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onTestBackend: (String) -> Unit,
    onResetDefaults: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var watermarkDraft by remember(settings.watermarkText) { mutableStateOf(settings.watermarkText) }
    var backendDraft by remember(settings.backendBaseUrl) { mutableStateOf(settings.backendBaseUrl) }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            onUpdateSettings { it.copy(watermarkLogoUri = uri.toString()) }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Pengaturan Studio", style = MaterialTheme.typography.headlineLarge)
                Text(
                    text = "Semua parameter pemotongan, subtitle, watermark, encoding & penyimpanan galeri.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 1. AUTO CLIP MODE
        item {
            SettingsCard(title = "Mode Auto Clip", icon = Icons.Default.AutoAwesome) {
                ToggleRow(
                    title = "Aktifkan Auto Clip",
                    subtitle = "Otomatis membagi video menjadi beberapa clip pendek",
                    checked = settings.autoClipEnabled,
                    onCheckedChange = { checked -> onUpdateSettings { it.copy(autoClipEnabled = checked) } }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("Metode Deteksi Clip", style = MaterialTheme.typography.labelMedium)
                AutoClipMode.entries.forEach { mode ->
                    val selected = settings.autoClipMode == mode
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onUpdateSettings { it.copy(autoClipMode = mode) } }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(mode.label, style = MaterialTheme.typography.titleSmall)
                            Text(
                                mode.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (settings.autoClipMode == AutoClipMode.AI_HIGHLIGHT) {
                    FirebaseNoticeBanner(
                        message = "Mode Highlight AI memerlukan Firebase AI Logic. Saat ini akan menghasilkan contoh segmen sampai Firebase diaktifkan."
                    )
                }
            }
        }

        // 2. ASPECT RATIO & RESOLUTION
        item {
            SettingsCard(title = "Rasio Aspek & Resolusi", icon = Icons.Default.AspectRatio) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AspectRatioOption.entries.forEach { option ->
                        val selected = settings.aspectRatio == option
                        Surface(
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                if (selected) 2.dp else 1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onUpdateSettings { it.copy(aspectRatio = option) } }
                                .testTag("ratio_${option.ratioText}")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                val (boxW, boxH) = when (option) {
                                    AspectRatioOption.PORTRAIT_9_16 -> 18.dp to 30.dp
                                    AspectRatioOption.LANDSCAPE_16_9 -> 32.dp to 18.dp
                                    AspectRatioOption.SQUARE_1_1 -> 24.dp to 24.dp
                                }
                                Box(
                                    modifier = Modifier
                                        .size(width = boxW, height = boxH)
                                        .border(
                                            2.dp,
                                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            RoundedCornerShape(4.dp)
                                        )
                                )
                                Text(
                                    text = option.ratioText,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = when (option) {
                                        AspectRatioOption.PORTRAIT_9_16 -> "Reels/TikTok"
                                        AspectRatioOption.LANDSCAPE_16_9 -> "YouTube"
                                        AspectRatioOption.SQUARE_1_1 -> "Feed"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Text("Resolusi Output", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ResolutionOption.entries.forEach { res ->
                        FilterChip(
                            selected = settings.resolution == res,
                            onClick = {
                                onUpdateSettings {
                                    it.copy(resolution = res, bitrateMbps = res.defaultBitrateMbps)
                                }
                            },
                            label = { Text(res.label) },
                        )
                    }
                }

                // Exact Filter Spec preview matching user prompt FFmpeg formula
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Crop filter: ${settings.aspectRatio.ffmpegFilterPreview(settings.resolution)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
        }

        // 3. CLIP COUNT & DURATION
        item {
            SettingsCard(title = "Jumlah & Durasi Clip", icon = Icons.Default.Timer) {
                Text("Jumlah Clip per Video", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 3, 5, 10).forEach { count ->
                        FilterChip(
                            selected = settings.clipCount == count,
                            onClick = { onUpdateSettings { it.copy(clipCount = count) } },
                            label = { Text("$count Clip") },
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("Durasi per Clip", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(15, 30, 60).forEach { sec ->
                        FilterChip(
                            selected = !settings.useCustomDuration && settings.clipDurationSec == sec,
                            onClick = {
                                onUpdateSettings {
                                    it.copy(clipDurationSec = sec, useCustomDuration = false)
                                }
                            },
                            label = { Text("${sec}s") },
                        )
                    }
                    FilterChip(
                        selected = settings.useCustomDuration,
                        onClick = { onUpdateSettings { it.copy(useCustomDuration = true) } },
                        label = { Text("Custom") },
                    )
                }
                if (settings.useCustomDuration) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Durasi Kustom", style = MaterialTheme.typography.bodySmall)
                        Text(
                            "${settings.clipDurationSec} detik",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Slider(
                        value = settings.clipDurationSec.toFloat(),
                        onValueChange = { v -> onUpdateSettings { it.copy(clipDurationSec = v.toInt()) } },
                        valueRange = 5f..180f,
                    )
                }
            }
        }

        // 4. AUTO SUBTITLE & STYLING
        item {
            SettingsCard(title = "Auto Subtitle & Gaya Teks", icon = Icons.Default.Subtitles) {
                ToggleRow(
                    title = "Aktifkan Subtitle",
                    subtitle = "Bakar teks subtitle langsung ke frame video",
                    checked = settings.autoSubtitleEnabled,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(autoSubtitleEnabled = c) } }
                )

                if (settings.autoSubtitleEnabled) {
                    if (settings.backendBaseUrl.isBlank()) {
                        FirebaseNoticeBanner(
                            message = "Auto Subtitle AI memerlukan Firebase AI Logic atau backend Whisper. Impor file .SRT di Beranda untuk subtitle asli 100% offline."
                        )
                    }
                    Text("Bahasa Subtitle", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubtitleLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = settings.subtitleLanguage == lang,
                                onClick = { onUpdateSettings { it.copy(subtitleLanguage = lang) } },
                                label = { Text(lang.label) },
                            )
                        }
                    }

                    Text("Font", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SubtitleFont.entries.forEach { font ->
                            FilterChip(
                                selected = settings.subtitleFont == font,
                                onClick = { onUpdateSettings { it.copy(subtitleFont = font) } },
                                label = { Text(font.label) },
                            )
                        }
                    }

                    Text("Ukuran", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubtitleSize.entries.forEach { sz ->
                            FilterChip(
                                selected = settings.subtitleSize == sz,
                                onClick = { onUpdateSettings { it.copy(subtitleSize = sz) } },
                                label = { Text(sz.label) },
                            )
                        }
                    }

                    Text("Warna Teks", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SubtitleColor.entries.forEach { colorOpt ->
                            val selected = settings.subtitleColor == colorOpt
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { onUpdateSettings { it.copy(subtitleColor = colorOpt) } }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(Color(colorOpt.argb))
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                            shape = CircleShape
                                        )
                                )
                            }
                        }
                    }

                    Text("Posisi", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubtitlePosition.entries.forEach { pos ->
                            FilterChip(
                                selected = settings.subtitlePosition == pos,
                                onClick = { onUpdateSettings { it.copy(subtitlePosition = pos) } },
                                label = { Text(pos.label) },
                            )
                        }
                    }

                    ToggleRow(
                        title = "Background Subtitle",
                        subtitle = "Kotak gelap semi-transparan agar teks mudah dibaca",
                        checked = settings.subtitleBackground,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(subtitleBackground = c) } }
                    )

                    // Live Style Preview Box
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF141B29))
                            .padding(12.dp),
                        contentAlignment = when (settings.subtitlePosition) {
                            SubtitlePosition.TOP -> Alignment.TopCenter
                            SubtitlePosition.CENTER -> Alignment.Center
                            SubtitlePosition.BOTTOM -> Alignment.BottomCenter
                        }
                    ) {
                        val previewFamily = when (settings.subtitleFont) {
                            SubtitleFont.SANS -> FontFamily.SansSerif
                            SubtitleFont.BOLD_DISPLAY -> FontFamily.SansSerif
                            SubtitleFont.SERIF -> FontFamily.Serif
                            SubtitleFont.MONO -> JetBrainsMonoFontFamily
                        }
                        val previewSp = when (settings.subtitleSize) {
                            SubtitleSize.SMALL -> 13.sp
                            SubtitleSize.MEDIUM -> 16.sp
                            SubtitleSize.LARGE -> 20.sp
                        }
                        Surface(
                            color = if (settings.subtitleBackground) Color(0xCC090C12) else Color.Transparent,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = "Preview gaya subtitle AutoClip",
                                color = Color(settings.subtitleColor.argb),
                                fontFamily = previewFamily,
                                fontWeight = if (settings.subtitleFont == SubtitleFont.BOLD_DISPLAY) FontWeight.Bold else FontWeight.Medium,
                                fontSize = previewSp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }

        // 5. WATERMARK (OPTIONAL - DEFAULT OFF)
        item {
            SettingsCard(title = "Watermark (Opsional)", icon = Icons.Default.BrandingWatermark) {
                ToggleRow(
                    title = "Gunakan Watermark Kustom",
                    subtitle = "Default MATI — tidak ada watermark paksa",
                    checked = settings.watermarkEnabled,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(watermarkEnabled = c) } }
                )
                if (settings.watermarkEnabled) {
                    OutlinedTextField(
                        value = watermarkDraft,
                        onValueChange = {
                            watermarkDraft = it
                            onUpdateSettings { s -> s.copy(watermarkText = it) }
                        },
                        label = { Text("Teks Watermark (misal: @akunmu)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                logoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pilih Logo")
                        }
                        if (!settings.watermarkLogoUri.isNullOrBlank()) {
                            AsyncImage(
                                model = Uri.parse(settings.watermarkLogoUri),
                                contentDescription = "Logo watermark",
                                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp))
                            )
                            TextButton(onClick = { onUpdateSettings { it.copy(watermarkLogoUri = null) } }) {
                                Text("Hapus")
                            }
                        }
                    }
                }
            }
        }

        // 6. ENCODING QUALITY & OUTPUT
        item {
            SettingsCard(title = "Kualitas Encoding & Output", icon = Icons.Default.HighQuality) {
                Text("Codec Video", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VideoCodec.entries.forEach { codec ->
                        FilterChip(
                            selected = settings.videoCodec == codec,
                            onClick = { onUpdateSettings { it.copy(videoCodec = codec) } },
                            label = { Text(codec.label) },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Bitrate Video", style = MaterialTheme.typography.labelMedium)
                    Text(
                        "${settings.bitrateMbps} Mbps",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Slider(
                    value = settings.bitrateMbps.toFloat(),
                    onValueChange = { v -> onUpdateSettings { it.copy(bitrateMbps = v.toInt()) } },
                    valueRange = 2f..12f,
                    steps = 9,
                )

                Text("Format Output", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutputFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = settings.outputFormat == fmt,
                            onClick = { onUpdateSettings { it.copy(outputFormat = fmt) } },
                            label = { Text(fmt.label) },
                        )
                    }
                }
                if (settings.outputFormat == OutputFormat.MOV) {
                    Text(
                        "Catatan: Ekspor Android Media3 menghasilkan bitstream MP4/H.264-HEVC yang kompatibel luas dengan ekstensi .mov.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Text("Folder Output Galeri", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutputFolder.entries.forEach { folder ->
                        FilterChip(
                            selected = settings.outputFolder == folder,
                            onClick = { onUpdateSettings { it.copy(outputFolder = folder) } },
                            label = { Text(folder.label) },
                        )
                    }
                }

                ToggleRow(
                    title = "Auto Save ke Galeri",
                    subtitle = "Simpan otomatis hasil render ke MediaStore",
                    checked = settings.autoSaveToGallery,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(autoSaveToGallery = c) } }
                )
            }
        }

        // 7. OPTIONAL SELF-HOSTED BACKEND (yt-dlp + faster-whisper)
        item {
            SettingsCard(title = "Backend Lokal Opsional (yt-dlp)", icon = Icons.Default.Dns) {
                Text(
                    text = "Opsional: jika Anda menjalankan server FastAPI (yt-dlp + faster-whisper) di PC/VPS, masukkan URL-nya di sini untuk mengunduh langsung dari link YouTube/TikTok/Instagram.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = backendDraft,
                    onValueChange = {
                        backendDraft = it
                        onUpdateSettings { s -> s.copy(backendBaseUrl = it) }
                    },
                    label = { Text("URL Backend (contoh: http://192.168.1.10:8000)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("backend_url_input"),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { onTestBackend(backendDraft) },
                        enabled = !isTestingBackend && backendDraft.isNotBlank(),
                        modifier = Modifier.height(48.dp).testTag("test_backend_button")
                    ) {
                        if (isTestingBackend) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Tes Koneksi")
                    }
                    if (!backendTestStatus.isNullOrBlank()) {
                        Text(
                            text = backendTestStatus,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // 8. APPEARANCE THEME
        item {
            SettingsCard(title = "Tampilan & Tema", icon = Icons.Default.Palette) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                            label = { Text(mode.label) },
                        )
                    }
                }
            }
        }

        // 9. RESET BUTTON
        item {
            OutlinedButton(
                onClick = onResetDefaults,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("reset_settings_button")
            ) {
                Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Kembalikan Semua Pengaturan Default")
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
