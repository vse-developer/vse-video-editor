package com.example.editor

import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import kotlin.math.max
import kotlin.math.min

data class VideoClip(
  val id: String,
  val uriString: String,
  val name: String,
  val sourceDurationMs: Long,
  val sourceStartMs: Long = 0L,
  val sourceEndMs: Long = sourceDurationMs,
  val width: Int,
  val height: Int,
  val startTimeMs: Long,
  val endTimeMs: Long,
  val allThumbnails: List<ImageBitmap>,
) {
  val uri: Uri
    get() = Uri.parse(uriString)

  val durationMs: Long
    get() = (sourceEndMs - sourceStartMs).coerceAtLeast(0L)

  val thumbnails: List<ImageBitmap>
    get() {
      if (allThumbnails.isEmpty() || sourceDurationMs <= 0L) return allThumbnails
      val count = allThumbnails.size
      val startIdx =
        ((sourceStartMs.toFloat() / sourceDurationMs.toFloat()) * count)
          .toInt()
          .coerceIn(0, count - 1)
      val endIdx =
        (((sourceEndMs.toFloat() / sourceDurationMs.toFloat()) * count) - 0.001f)
          .toInt()
          .coerceIn(startIdx, count - 1)
      return allThumbnails.subList(startIdx, min(count, max(startIdx + 1, endIdx + 1)))
    }
}

data class EditorUiState(
  val isHomeScreen: Boolean = true,
  val clips: List<VideoClip> = emptyList(),
  val totalDurationMs: Long = 0L,
  val currentTimeMs: Long = 0L,
  val isPlaying: Boolean = false,
  val selectedClipId: String? = null,
  val activeClipId: String? = null,
  val pxPerSecond: Float = BASE_PX_PER_SECOND,
  val isTrimMode: Boolean = false,
  val canUndo: Boolean = false,
  val canRedo: Boolean = false,
  val isImporting: Boolean = false,
  val importProgressText: String = "",
  val statusMessage: String? = null,
) {
  companion object {
    const val BASE_PX_PER_SECOND = 56f
    const val MIN_PX_PER_SECOND = 18f
    const val MAX_PX_PER_SECOND = 224f
    const val MIN_CLIP_DURATION_MS = 300L
    const val MAX_HISTORY_STEPS = 50
  }
}
