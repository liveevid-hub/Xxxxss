package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ClipEntity
import com.example.data.model.AspectRatioOption
import com.example.data.model.HistoryDateFilter
import com.example.data.model.SourcePlatform
import com.example.media.SrtParser
import com.example.ui.components.PlatformBadge
import com.example.ui.components.SpecBadge
import com.example.ui.components.VideoClipPlayer
import com.example.ui.components.formatFileSize
import com.example.ui.viewmodel.HistoryFilters
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    clips: List<ClipEntity>,
    filters: HistoryFilters,
    onUpdateFilters: ((HistoryFilters) -> HistoryFilters) -> Unit,
    onShareClip: (ClipEntity) -> Unit,
    onDeleteClip: (ClipEntity) -> Unit,
    onReEditClip: (ClipEntity) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var playingClip by remember { mutableStateOf<ClipEntity?>(null) }
    var clipToDelete by remember { mutableStateOf<ClipEntity?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Riwayat Clip", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        text = "${clips.size} clip tersimpan lokal",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (clips.isNotEmpty()) {
                    IconButton(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier.testTag("clear_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Hapus semua riwayat",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }

        // SEARCH
        item {
            OutlinedTextField(
                value = filters.query,
                onValueChange = { q -> onUpdateFilters { it.copy(query = q) } },
                placeholder = { Text("Cari judul clip atau platform...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("history_search_input"),
            )
        }

        // FILTERS
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = filters.platform == null,
                        onClick = { onUpdateFilters { it.copy(platform = null) } },
                        label = { Text("Semua Platform") },
                    )
                    listOf(
                        SourcePlatform.LOCAL,
                        SourcePlatform.YOUTUBE,
                        SourcePlatform.TIKTOK,
                        SourcePlatform.INSTAGRAM
                    ).forEach { p ->
                        FilterChip(
                            selected = filters.platform == p,
                            onClick = {
                                onUpdateFilters {
                                    it.copy(platform = if (it.platform == p) null else p)
                                }
                            },
                            label = { Text(p.label) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AspectRatioOption.entries.forEach { ratio ->
                        FilterChip(
                            selected = filters.aspectRatio == ratio,
                            onClick = {
                                onUpdateFilters {
                                    it.copy(aspectRatio = if (it.aspectRatio == ratio) null else ratio)
                                }
                            },
                            label = { Text(ratio.ratioText) },
                        )
                    }
                    HistoryDateFilter.entries.forEach { df ->
                        if (df != HistoryDateFilter.ALL) {
                            FilterChip(
                                selected = filters.dateFilter == df,
                                onClick = {
                                    onUpdateFilters {
                                        it.copy(dateFilter = if (it.dateFilter == df) HistoryDateFilter.ALL else df)
                                    }
                                },
                                label = { Text(df.label) },
                            )
                        }
                    }
                }
            }
        }

        if (clips.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_clips_1797628784557),
                            contentDescription = "Belum ada clip",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                        Text(
                            text = "Belum ada clip tersimpan",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Potong video pertama Anda dari Beranda. Semua hasil clip HD akan otomatis tercatat di sini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(clips, key = { it.id }) { clip ->
                val platform = SourcePlatform.entries.find { it.name == clip.platform } ?: SourcePlatform.LOCAL
                val dateLabel = remember(clip.createdAt) {
                    SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.getDefault()).format(Date(clip.createdAt))
                }
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_item_${clip.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 86.dp, height = 112.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center,
                            ) {
                                val thumbFile = clip.thumbnailPath?.let { File(it) }?.takeIf { it.exists() }
                                if (thumbFile != null) {
                                    AsyncImage(
                                        model = thumbFile,
                                        contentDescription = clip.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                IconButton(onClick = { playingClip = clip }) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = "Putar clip",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = clip.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = dateLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PlatformBadge(platform = platform)
                                    SpecBadge(label = clip.aspectRatio)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SpecBadge(label = clip.resolution, accent = MaterialTheme.colorScheme.tertiary)
                                    SpecBadge(label = SrtParser.formatShortTime(clip.durationMs), accent = MaterialTheme.colorScheme.secondary)
                                    SpecBadge(label = formatFileSize(clip.fileSizeBytes))
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (clip.isSavedToGallery) "✅ Galeri" else "Cache lokal",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (clip.isSavedToGallery) MaterialTheme.colorScheme.tertiary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                IconButton(onClick = { playingClip = clip }) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Putar")
                                }
                                IconButton(onClick = { onShareClip(clip) }) {
                                    Icon(Icons.Default.Share, contentDescription = "Bagikan")
                                }
                                IconButton(onClick = { onReEditClip(clip) }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit ulang")
                                }
                                IconButton(onClick = { clipToDelete = clip }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Hapus",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    playingClip?.let { clip ->
        val ratio = when (clip.aspectRatio) {
            "16:9" -> 16f / 9f
            "1:1" -> 1f
            else -> 9f / 16f
        }
        AlertDialog(
            onDismissRequest = { playingClip = null },
            title = { Text(clip.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                VideoClipPlayer(
                    filePath = clip.localFilePath,
                    galleryUri = clip.galleryUri,
                    aspectRatio = ratio,
                )
            },
            confirmButton = {
                Button(onClick = {
                    onShareClip(clip)
                    playingClip = null
                }) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Bagikan")
                }
            },
            dismissButton = {
                TextButton(onClick = { playingClip = null }) {
                    Text("Tutup")
                }
            }
        )
    }

    clipToDelete?.let { clip ->
        AlertDialog(
            onDismissRequest = { clipToDelete = null },
            title = { Text("Hapus Clip?") },
            text = { Text("Clip \"${clip.title}\" akan dihapus dari riwayat aplikasi.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onDeleteClip(clip)
                        clipToDelete = null
                    }
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { clipToDelete = null }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Bersihkan Semua Riwayat?") },
            text = { Text("Semua entri riwayat dan cache lokal akan dihapus.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onClearAll()
                        showClearConfirm = false
                    }
                ) {
                    Text("Bersihkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Batal")
                }
            }
        )
    }
}
