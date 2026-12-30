package com.example.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.data.ClipMediaType
import com.example.data.Mp4ExportState
import com.example.data.VideoTimelineClip
import com.example.ui.components.StudioBadge
import com.example.ui.components.StudioCard
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldFree
import com.example.ui.theme.HairlineOutline
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnCobaltContainer
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseError
import com.example.ui.theme.SlateMuted

@OptIn(UnstableApi::class)
@Composable
fun VideoEditorScreen(viewModel: VideoEditorViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        viewModel.addMediaUris(uris)
    }

    val previewPlayer = remember(context) { ExoPlayer.Builder(context).build() }
    DisposableEffect(previewPlayer) {
        onDispose { previewPlayer.release() }
    }

    LaunchedEffect(state.selectedClip?.uri, state.selectedClip?.mediaType) {
        val clip = state.selectedClip
        if (clip != null && clip.mediaType == ClipMediaType.VIDEO) {
            previewPlayer.setMediaItem(MediaItem.fromUri(clip.uri))
            previewPlayer.prepare()
        } else {
            previewPlayer.stop()
            previewPlayer.clearMediaItems()
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Video Timeline",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Real H.264/AAC .mp4 export via Media3 Transformer",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted
                    )
                }
                StudioBadge(
                    label = formatMs(state.totalDurationMs),
                    containerColor = CobaltContainer,
                    contentColor = OnCobaltContainer
                )
            }
        }

        // Export Status Banner
        item {
            AnimatedVisibility(visible = exportState !is Mp4ExportState.Idle) {
                when (val es = exportState) {
                    is Mp4ExportState.Exporting -> {
                        StudioCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Exporting playable MP4… ${es.progressPercent}%", style = MaterialTheme.typography.titleSmall)
                                    TextButton(onClick = { viewModel.cancelExport() }) {
                                        Text("Cancel", color = RoseError)
                                    }
                                }
                                LinearProgressIndicator(
                                    progress = { es.progressPercent / 100f },
                                    color = CobaltBright,
                                    trackColor = HairlineOutline,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp)
                                )
                            }
                        }
                    }

                    is Mp4ExportState.Completed -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = EmeraldContainer,
                            border = BorderStroke(1.dp, EmeraldFree.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldFree, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Saved ${es.fileName} (${es.fileSizeBytes / 1024} KB)", color = EmeraldFree, style = MaterialTheme.typography.titleSmall)
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "video/mp4"
                                                putExtra(Intent.EXTRA_STREAM, es.outputUri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "Share MP4 Video"))
                                        }
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Share MP4")
                                    }
                                    TextButton(onClick = { viewModel.resetExportState() }) {
                                        Text("Dismiss", color = SlateMuted)
                                    }
                                }
                            }
                        }
                    }

                    is Mp4ExportState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = RoseContainer,
                            border = BorderStroke(1.dp, RoseError.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(es.message, color = RoseError, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                TextButton(onClick = { viewModel.resetExportState() }) { Text("OK", color = RoseError) }
                            }
                        }
                    }

                    Mp4ExportState.Idle -> {}
                }
            }
        }

        // Preview Stage
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CharcoalSurface,
                border = BorderStroke(1.dp, HairlineOutline),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
            ) {
                val selected = state.selectedClip
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    if (selected == null) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.MovieCreation,
                                contentDescription = null,
                                tint = SlateMuted,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Import videos or stills via Android Photo Picker",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted
                            )
                        }
                    } else if (selected.mediaType == ClipMediaType.VIDEO) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    player = previewPlayer
                                    useController = true
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            StudioBadge(label = "STILL IMAGE • ${formatMs(selected.effectiveDurationMs)}")
                            Spacer(Modifier.height(6.dp))
                            Text(selected.label, style = MaterialTheme.typography.titleSmall)
                            if (selected.captionText.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Surface(color = ObsidianBg.copy(alpha = 0.85f), shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        selected.captionText,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Primary Actions: Add Media + Export MP4
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        mediaPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, HairlineOutline),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("add_media_button")
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Media")
                }

                Button(
                    onClick = { viewModel.exportMp4() },
                    enabled = state.clips.isNotEmpty() && exportState !is Mp4ExportState.Exporting,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("export_mp4_button")
                ) {
                    Icon(Icons.Rounded.MovieCreation, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export MP4")
                }
            }
        }

        // Timeline Strip
        if (state.clips.isNotEmpty()) {
            item {
                Text("Timeline Sequence (${state.clips.size})", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(state.clips, key = { _, c -> c.id }) { idx, clip ->
                        val selected = clip.id == state.selectedClipId
                        Surface(
                            onClick = { viewModel.selectClip(clip.id) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) CobaltContainer else CharcoalSurface,
                            border = BorderStroke(1.dp, if (selected) CobaltBright else HairlineOutline),
                            modifier = Modifier
                                .width(136.dp)
                                .height(68.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${idx + 1}. ${clip.label}",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${if (clip.mediaType == ClipMediaType.VIDEO) "VID" else "IMG"} • ${formatMs(clip.effectiveDurationMs)} • ${clip.speed}x",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateMuted
                                )
                            }
                        }
                    }
                }
            }
        }

        // Selected Clip Inspector
        state.selectedClip?.let { clip ->
            item {
                ClipInspectorCard(
                    clip = clip,
                    onUpdate = { viewModel.updateSelectedClip(it) },
                    onMoveLeft = { viewModel.moveSelectedClip(-1) },
                    onMoveRight = { viewModel.moveSelectedClip(1) },
                    onRemove = { viewModel.removeSelectedClip() }
                )
            }
        }
    }
}

@Composable
private fun ClipInspectorCard(
    clip: VideoTimelineClip,
    onUpdate: ((VideoTimelineClip) -> VideoTimelineClip) -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onRemove: () -> Unit
) {
    StudioCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(clip.label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Row {
                    IconButton(onClick = onMoveLeft) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Move clip earlier", tint = SlateMuted)
                    }
                    IconButton(onClick = onMoveRight) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Move clip later", tint = SlateMuted)
                    }
                    IconButton(onClick = onRemove) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Remove clip", tint = RoseError)
                    }
                }
            }

            if (clip.mediaType == ClipMediaType.IMAGE) {
                Text("Still Duration: ${formatMs(clip.trimEndMs)}", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                Slider(
                    value = clip.trimEndMs.toFloat(),
                    onValueChange = { ms -> onUpdate { it.copy(trimStartMs = 0L, trimEndMs = ms.toLong(), originalDurationMs = ms.toLong()) } },
                    valueRange = 1000f..10000f,
                    colors = SliderDefaults.colors(thumbColor = CobaltBright, activeTrackColor = CobaltPrimary)
                )
            } else {
                Text("Trim In: ${formatMs(clip.trimStartMs)}  •  Trim Out: ${formatMs(clip.trimEndMs)}", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
                Slider(
                    value = clip.trimStartMs.toFloat(),
                    onValueChange = { ms -> onUpdate { it.copy(trimStartMs = ms.toLong().coerceAtMost(it.trimEndMs - 500L)) } },
                    valueRange = 0f..clip.originalDurationMs.coerceAtLeast(1000L).toFloat(),
                    colors = SliderDefaults.colors(thumbColor = CobaltBright, activeTrackColor = CobaltPrimary)
                )
                Slider(
                    value = clip.trimEndMs.toFloat(),
                    onValueChange = { ms -> onUpdate { it.copy(trimEndMs = ms.toLong().coerceAtLeast(it.trimStartMs + 500L)) } },
                    valueRange = 500f..clip.originalDurationMs.coerceAtLeast(1000L).toFloat(),
                    colors = SliderDefaults.colors(thumbColor = CobaltBright, activeTrackColor = CobaltPrimary)
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.75f, 1.0f, 1.5f, 2.0f).forEach { spd ->
                    FilterChip(
                        selected = kotlin.math.abs(clip.speed - spd) < 0.05f,
                        onClick = { onUpdate { it.copy(speed = spd) } },
                        label = { Text("${spd}x") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CobaltPrimary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
                if (clip.mediaType == ClipMediaType.VIDEO) {
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { onUpdate { it.copy(muted = !it.muted) } }) {
                        Icon(
                            imageVector = if (clip.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = if (clip.muted) "Unmute clip" else "Mute clip",
                            tint = if (clip.muted) RoseError else SlateMuted
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = clip.captionText,
                onValueChange = { txt -> onUpdate { it.copy(captionText = txt.take(48)) } },
                label = { Text("Burned-in Caption Overlay (optional)") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CobaltBright,
                    unfocusedBorderColor = HairlineOutline,
                    focusedContainerColor = ObsidianBg,
                    unfocusedContainerColor = ObsidianBg
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(java.util.Locale.US, "%d:%02d", mins, secs)
}
