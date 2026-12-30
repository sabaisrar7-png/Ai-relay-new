package com.example.ui

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ClipMediaType
import com.example.data.Mp4ExportState
import com.example.data.VideoTimelineClip
import com.example.video.Media3ExportManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class VideoEditorUiState(
    val clips: List<VideoTimelineClip> = emptyList(),
    val selectedClipId: String? = null
) {
    val selectedClip: VideoTimelineClip?
        get() = clips.firstOrNull { it.id == selectedClipId }

    val totalDurationMs: Long
        get() = clips.sumOf { it.effectiveDurationMs }
}

class VideoEditorViewModel(
    private val appContext: Context,
    val exportManager: Media3ExportManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(VideoEditorUiState())
    val uiState: StateFlow<VideoEditorUiState> = _uiState.asStateFlow()

    val exportState: StateFlow<Mp4ExportState> = exportManager.exportState

    fun addMediaUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val newClips = withContext(Dispatchers.IO) {
                uris.map { uri -> inspectUri(uri) }
            }
            _uiState.update { state ->
                val combined = state.clips + newClips
                state.copy(
                    clips = combined,
                    selectedClipId = state.selectedClipId ?: newClips.firstOrNull()?.id
                )
            }
        }
    }

    private fun inspectUri(uri: Uri): VideoTimelineClip {
        val mime = appContext.contentResolver.getType(uri).orEmpty()
        val isVideo = mime.startsWith("video/")
        val label = resolveDisplayName(uri) ?: if (isVideo) "Video Clip" else "Still Frame"
        val durationMs = if (isVideo) {
            try {
                val retriever = MediaMetadataRetriever()
                retriever.setDataSource(appContext, uri)
                val raw = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                retriever.release()
                (raw ?: 5000L).coerceAtLeast(1000L)
            } catch (_: Exception) {
                5000L
            }
        } else {
            3500L
        }

        return VideoTimelineClip(
            id = UUID.randomUUID().toString(),
            uri = uri,
            label = label.take(28),
            mediaType = if (isVideo) ClipMediaType.VIDEO else ClipMediaType.IMAGE,
            originalDurationMs = durationMs,
            trimStartMs = 0L,
            trimEndMs = durationMs
        )
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return try {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        } catch (_: Exception) {
            null
        }
    }

    fun selectClip(id: String) {
        _uiState.update { it.copy(selectedClipId = id) }
    }

    fun updateSelectedClip(transform: (VideoTimelineClip) -> VideoTimelineClip) {
        val id = _uiState.value.selectedClipId ?: return
        _uiState.update { state ->
            state.copy(clips = state.clips.map { if (it.id == id) transform(it) else it })
        }
    }

    fun moveSelectedClip(direction: Int) {
        _uiState.update { state ->
            val idx = state.clips.indexOfFirst { it.id == state.selectedClipId }
            val targetIdx = idx + direction
            if (idx == -1 || targetIdx !in state.clips.indices) return@update state
            val mutable = state.clips.toMutableList()
            val item = mutable.removeAt(idx)
            mutable.add(targetIdx, item)
            state.copy(clips = mutable)
        }
    }

    fun removeSelectedClip() {
        val id = _uiState.value.selectedClipId ?: return
        _uiState.update { state ->
            val remaining = state.clips.filterNot { it.id == id }
            state.copy(clips = remaining, selectedClipId = remaining.firstOrNull()?.id)
        }
    }

    fun exportMp4() {
        exportManager.startExport(_uiState.value.clips)
    }

    fun cancelExport() {
        exportManager.cancelExport()
    }

    fun resetExportState() {
        exportManager.resetState()
    }
}
