package com.example.editor

import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.abs
import kotlinx.coroutines.delay

@Composable
fun VideoPreviewPlayer(
  activeClip: VideoClip?,
  currentTimeMs: Long,
  isPlaying: Boolean,
  onPlaybackTick: (clipId: String, localPosMs: Long) -> Unit,
  onClipCompleted: (clipId: String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val latestIsPlaying by rememberUpdatedState(isPlaying)
  val latestCurrentTimeMs by rememberUpdatedState(currentTimeMs)
  val latestActiveClip by rememberUpdatedState(activeClip)
  val latestOnTick by rememberUpdatedState(onPlaybackTick)
  val latestOnComplete by rememberUpdatedState(onClipCompleted)

  var surface by remember { mutableStateOf<Surface?>(null) }
  var preparedUri by remember { mutableStateOf<Uri?>(null) }
  var loadedUri by remember { mutableStateOf<Uri?>(null) }

  val mediaPlayer = remember { MediaPlayer() }

  DisposableEffect(Unit) {
    onDispose {
      try {
        if (mediaPlayer.isPlaying) mediaPlayer.stop()
      } catch (_: Exception) {}
      try {
        mediaPlayer.release()
      } catch (_: Exception) {}
      surface?.release()
      surface = null
    }
  }

  // Load clip URI when activeClip or surface changes; reuse prepared player if URI matches
  LaunchedEffect(activeClip?.id, activeClip?.uri, surface) {
    val targetSurface = surface ?: return@LaunchedEffect
    val clip = activeClip
    if (clip == null) {
      preparedUri = null
      loadedUri = null
      try {
        mediaPlayer.reset()
      } catch (_: Exception) {}
      return@LaunchedEffect
    }

    if (loadedUri == clip.uri && preparedUri == clip.uri) {
      try {
        mediaPlayer.setSurface(targetSurface)
        mediaPlayer.setOnCompletionListener {
          latestActiveClip?.let { latestOnComplete(it.id) }
        }
        val localTargetMs = (latestCurrentTimeMs - clip.startTimeMs).coerceIn(0L, clip.durationMs)
        val sourceTargetMs =
          (clip.sourceStartMs + localTargetMs).coerceIn(clip.sourceStartMs, clip.sourceEndMs)
        if (abs(mediaPlayer.currentPosition - sourceTargetMs) > 40L) {
          seekMediaPlayer(mediaPlayer, sourceTargetMs)
        }
        if (latestIsPlaying && !mediaPlayer.isPlaying) {
          mediaPlayer.start()
        }
      } catch (_: Exception) {}
      return@LaunchedEffect
    }

    preparedUri = null
    loadedUri = clip.uri
    try {
      mediaPlayer.reset()
      mediaPlayer.setSurface(targetSurface)
      mediaPlayer.setDataSource(context, clip.uri)
      mediaPlayer.setOnPreparedListener { mp ->
        val currentClip = latestActiveClip ?: return@setOnPreparedListener
        if (currentClip.uri != clip.uri) return@setOnPreparedListener
        preparedUri = clip.uri
        val localTargetMs =
          (latestCurrentTimeMs - currentClip.startTimeMs).coerceIn(0L, currentClip.durationMs)
        val sourceTargetMs =
          (currentClip.sourceStartMs + localTargetMs)
            .coerceIn(currentClip.sourceStartMs, currentClip.sourceEndMs)
        seekMediaPlayer(mp, sourceTargetMs)
        if (latestIsPlaying) {
          try {
            mp.start()
          } catch (_: Exception) {}
        }
      }
      mediaPlayer.setOnCompletionListener {
        latestActiveClip?.let { latestOnComplete(it.id) }
      }
      mediaPlayer.setOnErrorListener { _, _, _ ->
        preparedUri = null
        true
      }
      mediaPlayer.prepareAsync()
    } catch (_: Exception) {
      preparedUri = null
    }
  }

  // Sync play / pause state
  LaunchedEffect(isPlaying, preparedUri, activeClip?.id) {
    val clip = activeClip ?: return@LaunchedEffect
    if (preparedUri != clip.uri) return@LaunchedEffect
    try {
      if (isPlaying) {
        if (!mediaPlayer.isPlaying) {
          val localTargetMs = (currentTimeMs - clip.startTimeMs).coerceIn(0L, clip.durationMs)
          val sourceTargetMs =
            (clip.sourceStartMs + localTargetMs).coerceIn(clip.sourceStartMs, clip.sourceEndMs)
          if (abs(mediaPlayer.currentPosition - sourceTargetMs) > 120L) {
            seekMediaPlayer(mediaPlayer, sourceTargetMs)
          }
          mediaPlayer.start()
        }
      } else {
        if (mediaPlayer.isPlaying) {
          mediaPlayer.pause()
        }
      }
    } catch (_: Exception) {}
  }

  // Sync manual scrubbing, trimming, and undo/redo seeks
  LaunchedEffect(
    currentTimeMs,
    activeClip?.id,
    activeClip?.sourceStartMs,
    activeClip?.sourceEndMs,
    preparedUri,
  ) {
    val clip = activeClip ?: return@LaunchedEffect
    if (preparedUri != clip.uri) return@LaunchedEffect
    val localTargetMs = (currentTimeMs - clip.startTimeMs).coerceIn(0L, clip.durationMs)
    val sourceTargetMs =
      (clip.sourceStartMs + localTargetMs).coerceIn(clip.sourceStartMs, clip.sourceEndMs)
    try {
      val threshold = if (isPlaying) 250L else 28L
      if (abs(mediaPlayer.currentPosition - sourceTargetMs) > threshold) {
        seekMediaPlayer(mediaPlayer, sourceTargetMs)
      }
    } catch (_: Exception) {}
  }

  // Playback progress ticker honoring sourceEndMs trim boundary
  LaunchedEffect(
    isPlaying,
    activeClip?.id,
    activeClip?.sourceStartMs,
    activeClip?.sourceEndMs,
    preparedUri,
  ) {
    val clip = activeClip ?: return@LaunchedEffect
    if (!isPlaying || preparedUri != clip.uri) return@LaunchedEffect
    while (latestIsPlaying && latestActiveClip?.id == clip.id) {
      try {
        if (mediaPlayer.isPlaying) {
          val rawPosMs = mediaPlayer.currentPosition.toLong()
          if (rawPosMs >= clip.sourceEndMs - 25L) {
            latestOnComplete(clip.id)
          } else {
            val localPosMs = (rawPosMs - clip.sourceStartMs).coerceIn(0L, clip.durationMs)
            latestOnTick(clip.id, localPosMs)
          }
        }
      } catch (_: Exception) {}
      delay(33L)
    }
  }

  val videoAspect =
    if (activeClip != null && activeClip.width > 0 && activeClip.height > 0) {
      (activeClip.width.toFloat() / activeClip.height.toFloat()).coerceIn(0.4f, 2.5f)
    } else {
      16f / 9f
    }

  Box(modifier = modifier, contentAlignment = Alignment.Center) {
    Box(
      modifier =
        Modifier.fillMaxHeight()
          .aspectRatio(videoAspect, matchHeightConstraintsFirst = true)
          .clip(RoundedCornerShape(12.dp))
          .background(Color.Black),
      contentAlignment = Alignment.Center,
    ) {
      AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { viewContext ->
          TextureView(viewContext).apply {
            surfaceTextureListener =
              object : TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(
                  st: SurfaceTexture,
                  width: Int,
                  height: Int,
                ) {
                  surface?.release()
                  surface = Surface(st)
                }

                override fun onSurfaceTextureSizeChanged(
                  st: SurfaceTexture,
                  width: Int,
                  height: Int,
                ) {}

                override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                  try {
                    mediaPlayer.setSurface(null)
                  } catch (_: Exception) {}
                  surface?.release()
                  surface = null
                  return true
                }

                override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
              }
          }
        },
      )
    }
  }
}

private fun seekMediaPlayer(mp: MediaPlayer, positionMs: Long) {
  try {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      mp.seekTo(positionMs, MediaPlayer.SEEK_CLOSEST)
    } else {
      mp.seekTo(positionMs.toInt())
    }
  } catch (_: Exception) {}
}
