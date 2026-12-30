package com.example.video

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.data.ClipMediaType
import com.example.data.Mp4ExportState
import com.example.data.VideoTimelineClip
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "Media3Export"

/**
 * Exports a genuine, playable progressive H.264/AAC `.mp4` video using
 * Jetpack Media3 Transformer. Combines multiple trimmed video clips and still
 * images (with duration), playback speed adjustments, audio muting, and
 * burned-in caption overlays.
 */
@OptIn(UnstableApi::class)
class Media3ExportManager(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeTransformer: Transformer? = null
    private var progressRunnable: Runnable? = null

    private val _exportState = MutableStateFlow<Mp4ExportState>(Mp4ExportState.Idle)
    val exportState: StateFlow<Mp4ExportState> = _exportState.asStateFlow()

    fun startExport(clips: List<VideoTimelineClip>) {
        if (clips.isEmpty()) {
            _exportState.value = Mp4ExportState.Error("Add at least one clip or image before exporting.")
            return
        }

        mainHandler.post {
            cancelInternal()
            _exportState.value = Mp4ExportState.Exporting(0)

            try {
                val editedItems = clips.map { clip -> buildEditedMediaItem(clip) }
                val sequence = EditedMediaItemSequence.Builder(editedItems).build()
                val composition = Composition.Builder(listOf(sequence)).build()

                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val fileName = "ai_relay_$timestamp.mp4"
                val outputDir = File(context.cacheDir, "exports").apply { mkdirs() }
                val outputFile = File(outputDir, fileName)
                if (outputFile.exists()) outputFile.delete()

                val listener = object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        stopProgressPolling()
                        activeTransformer = null
                        val savedUri = publishToMediaStore(outputFile, fileName)
                        val sizeBytes = outputFile.length()
                        _exportState.value = Mp4ExportState.Completed(
                            outputUri = savedUri ?: Uri.fromFile(outputFile),
                            fileName = fileName,
                            fileSizeBytes = sizeBytes
                        )
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        stopProgressPolling()
                        activeTransformer = null
                        Log.e(TAG, "Media3 MP4 export failed", exportException)
                        _exportState.value = Mp4ExportState.Error(
                            exportException.localizedMessage ?: "MP4 export failed."
                        )
                    }
                }

                val transformer = Transformer.Builder(context)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(listener)
                    .build()

                activeTransformer = transformer
                transformer.start(composition, outputFile.absolutePath)
                startProgressPolling(transformer)
            } catch (e: Exception) {
                stopProgressPolling()
                activeTransformer = null
                Log.e(TAG, "Unable to initialize Media3 Transformer", e)
                _exportState.value = Mp4ExportState.Error(
                    e.localizedMessage ?: "Unable to start MP4 export."
                )
            }
        }
    }

    fun cancelExport() {
        mainHandler.post {
            cancelInternal()
            _exportState.value = Mp4ExportState.Idle
        }
    }

    fun resetState() {
        _exportState.value = Mp4ExportState.Idle
    }

    private fun cancelInternal() {
        stopProgressPolling()
        try {
            activeTransformer?.cancel()
        } catch (e: Exception) {
            Log.w(TAG, "Error cancelling transformer", e)
        }
        activeTransformer = null
    }

    private fun buildEditedMediaItem(clip: VideoTimelineClip): EditedMediaItem {
        val durationMs = (clip.trimEndMs - clip.trimStartMs).coerceAtLeast(500L)
        val mediaItemBuilder = MediaItem.Builder().setUri(clip.uri)

        if (clip.mediaType == ClipMediaType.IMAGE) {
            mediaItemBuilder.setImageDurationMs(durationMs)
        } else {
            mediaItemBuilder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
                    .setEndPositionMs(clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 500L))
                    .build()
            )
        }

        val videoEffects = mutableListOf<Effect>()
        val audioProcessors = mutableListOf<androidx.media3.common.audio.AudioProcessor>()

        val clampedSpeed = clip.speed.coerceIn(0.5f, 2.0f)
        if (kotlin.math.abs(clampedSpeed - 1.0f) > 0.01f) {
            videoEffects.add(SpeedChangeEffect(clampedSpeed))
            if (clip.mediaType == ClipMediaType.VIDEO && !clip.muted) {
                audioProcessors.add(SonicAudioProcessor().apply { setSpeed(clampedSpeed) })
            }
        }

        if (clip.captionText.isNotBlank()) {
            val overlayBitmap = renderCaptionBitmap(clip.captionText.trim())
            val overlay = BitmapOverlay.createStaticBitmapOverlay(overlayBitmap)
            videoEffects.add(OverlayEffect(listOf(overlay)))
        }

        return EditedMediaItem.Builder(mediaItemBuilder.build())
            .setRemoveAudio(clip.muted || clip.mediaType == ClipMediaType.IMAGE)
            .setEffects(Effects(audioProcessors, videoEffects))
            .build()
    }

    private fun renderCaptionBitmap(text: String): Bitmap {
        val width = 1080
        val height = 192
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 44f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val trimmed = text.take(48)
        val textWidth = paint.measureText(trimmed)
        val padH = 36f
        val rect = RectF(
            ((width - textWidth) / 2f - padH).coerceAtLeast(24f),
            40f,
            ((width + textWidth) / 2f + padH).coerceAtMost(width - 24f),
            148f
        )
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(190, 9, 9, 11)
        }
        canvas.drawRoundRect(rect, 24f, 24f, bgPaint)
        canvas.drawText(trimmed, width / 2f, 109f, paint)
        return bitmap
    }

    private fun startProgressPolling(transformer: Transformer) {
        val holder = ProgressHolder()
        val runnable = object : Runnable {
            override fun run() {
                if (activeTransformer !== transformer) return
                val state = transformer.getProgress(holder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    _exportState.value = Mp4ExportState.Exporting(holder.progress.coerceIn(0, 99))
                }
                if (state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                    mainHandler.postDelayed(this, 300L)
                }
            }
        }
        progressRunnable = runnable
        mainHandler.post(runnable)
    }

    private fun stopProgressPolling() {
        progressRunnable?.let { mainHandler.removeCallbacks(it) }
        progressRunnable = null
    }

    private fun publishToMediaStore(sourceFile: File, fileName: String): Uri? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/AIRelayStudio")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(sourceFile).use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            } else {
                Uri.fromFile(sourceFile)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Falling back to cache URI for exported MP4", e)
            null
        }
    }
}
