package com.example.editor

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object VideoImportHelper {

  suspend fun loadClip(context: Context, uri: Uri, clipId: String): VideoClip? =
    withContext(Dispatchers.IO) {
      val retriever = MediaMetadataRetriever()
      try {
        retriever.setDataSource(context, uri)
        val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
        val durationMs = durationStr?.toLongOrNull() ?: 0L
        if (durationMs <= 0L) return@withContext null

        val width =
          retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
            ?: 1280
        val height =
          retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
            ?: 720
        val displayName = resolveDisplayName(context, uri)

        val durationSec = durationMs / 1000f
        val thumbCount = min(10, max(2, ceil(durationSec / 2f).toInt()))
        val thumbnails = extractThumbnails(retriever, durationMs, width, height, thumbCount)

        VideoClip(
          id = clipId,
          uriString = uri.toString(),
          name = displayName,
          sourceDurationMs = durationMs,
          sourceStartMs = 0L,
          sourceEndMs = durationMs,
          width = width,
          height = height,
          startTimeMs = 0L,
          endTimeMs = durationMs,
          allThumbnails = thumbnails,
        )
      } catch (_: Exception) {
        null
      } finally {
        try {
          retriever.release()
        } catch (_: Exception) {}
      }
    }

  private fun extractThumbnails(
    retriever: MediaMetadataRetriever,
    durationMs: Long,
    videoWidth: Int,
    videoHeight: Int,
    count: Int,
  ): List<ImageBitmap> {
    val frames = mutableListOf<ImageBitmap>()
    val targetHeight = 96
    val aspect =
      if (videoWidth > 0 && videoHeight > 0) videoWidth.toFloat() / videoHeight.toFloat()
      else 16f / 9f
    val targetWidth = max(54, (targetHeight * aspect).toInt())

    for (i in 0 until count) {
      val fraction = (i + 0.5f) / count.toFloat()
      val timeUs = ((fraction * durationMs).toLong().coerceIn(50L, max(50L, durationMs - 50L))) * 1000L
      val bitmap: Bitmap? =
        try {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            retriever.getScaledFrameAtTime(
              timeUs,
              MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
              targetWidth,
              targetHeight,
            )
          } else {
            val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            raw?.let { Bitmap.createScaledBitmap(it, targetWidth, targetHeight, true) }
          }
        } catch (_: Exception) {
          null
        }
      if (bitmap != null) {
        frames.add(bitmap.asImageBitmap())
      }
    }
    return frames
  }

  private fun resolveDisplayName(context: Context, uri: Uri): String {
    try {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
          if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) {
              val name = cursor.getString(idx)
              if (!name.isNullOrBlank()) return name
            }
          }
        }
    } catch (_: Exception) {}
    return uri.lastPathSegment?.substringAfterLast('/') ?: "Video Clip"
  }
}
