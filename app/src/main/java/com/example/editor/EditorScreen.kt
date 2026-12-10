package com.example.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoCameraBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.ui.theme.HighlightBlue
import com.example.ui.theme.NavyAccent
import com.example.ui.theme.NavyAccentBright
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioElevated
import com.example.ui.theme.StudioPanel
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
fun EditorScreen(
  uiState: EditorUiState,
  onBackHome: () -> Unit,
  onImportClick: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onPause: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onSelectClip: (String) -> Unit,
  onPinchZoom: (Float) -> Unit,
  onZoomIn: () -> Unit,
  onZoomOut: () -> Unit,
  onPlaybackTick: (String, Long) -> Unit,
  onClipCompleted: (String) -> Unit,
  onSplit: () -> Unit,
  onToggleTrimMode: () -> Unit,
  onBeginTrim: () -> Unit,
  onUpdateTrimStart: (String, Long) -> Unit,
  onUpdateTrimEnd: (String, Long) -> Unit,
  onCommitTrim: () -> Unit,
  onDelete: () -> Unit,
  onDuplicate: () -> Unit,
  onBeginReorder: () -> Unit,
  onSwapClips: (Int, Int) -> Unit,
  onCommitReorder: () -> Unit,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  onClearStatus: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val activeClip =
    remember(uiState.clips, uiState.activeClipId, uiState.currentTimeMs) {
      uiState.clips.firstOrNull { it.id == uiState.activeClipId }
        ?: uiState.clips.firstOrNull {
          uiState.currentTimeMs in it.startTimeMs..it.endTimeMs
        }
        ?: uiState.clips.firstOrNull()
    }

  val selectedClip =
    remember(uiState.clips, uiState.selectedClipId) {
      uiState.clips.firstOrNull { it.id == uiState.selectedClipId }
    }

  val canSplit =
    selectedClip != null &&
      uiState.currentTimeMs > selectedClip.startTimeMs + 200L &&
      uiState.currentTimeMs < selectedClip.endTimeMs - 200L

  LaunchedEffect(uiState.statusMessage) {
    if (uiState.statusMessage != null) {
      delay(2600L)
      onClearStatus()
    }
  }

  Box(modifier = modifier.fillMaxSize().background(StudioBackground)) {
    Column(modifier = Modifier.fillMaxSize()) {
      // Top Bar
      EditorTopBar(
        clipCount = uiState.clips.size,
        onBackHome = onBackHome,
        onImportClick = onImportClick,
      )

      // Top Preview Stage
      Box(
        modifier = Modifier.weight(1f).fillMaxWidth().background(Color(0xFF04060B)),
        contentAlignment = Alignment.Center,
      ) {
        if (uiState.clips.isEmpty()) {
          EmptyPreviewPlaceholder(onImportClick = onImportClick)
        } else {
          VideoPreviewPlayer(
            activeClip = activeClip,
            currentTimeMs = uiState.currentTimeMs,
            isPlaying = uiState.isPlaying,
            onPlaybackTick = onPlaybackTick,
            onClipCompleted = onClipCompleted,
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
          )
        }

        if (uiState.isImporting) {
          Box(
            modifier = Modifier.fillMaxSize().background(StudioBackground.copy(alpha = 0.85f)),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              CircularProgressIndicator(color = HighlightBlue)
              Text(
                text = uiState.importProgressText,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
              )
            }
          }
        }
      }

      // Playback Controls + Draggable Seek Bar
      PlayerControlsBar(
        hasClips = uiState.clips.isNotEmpty(),
        isPlaying = uiState.isPlaying,
        currentTimeMs = uiState.currentTimeMs,
        totalDurationMs = uiState.totalDurationMs,
        onTogglePlayPause = onTogglePlayPause,
        onPause = onPause,
        onSeekTo = onSeekTo,
      )

      // Bottom Timeline Workspace
      TimelineWorkspace(
        clips = uiState.clips,
        totalDurationMs = uiState.totalDurationMs,
        currentTimeMs = uiState.currentTimeMs,
        isPlaying = uiState.isPlaying,
        selectedClip = selectedClip,
        isTrimMode = uiState.isTrimMode,
        pxPerSecond = uiState.pxPerSecond,
        onPause = onPause,
        onSeekTo = onSeekTo,
        onSelectClip = onSelectClip,
        onImportClick = onImportClick,
        onPinchZoom = onPinchZoom,
        onZoomIn = onZoomIn,
        onZoomOut = onZoomOut,
        onBeginTrim = onBeginTrim,
        onUpdateTrimStart = onUpdateTrimStart,
        onUpdateTrimEnd = onUpdateTrimEnd,
        onCommitTrim = onCommitTrim,
        onBeginReorder = onBeginReorder,
        onSwapClips = onSwapClips,
        onCommitReorder = onCommitReorder,
      )

      // CapCut-style Horizontally Scrollable Bottom Toolbar
      EditorBottomToolbar(
        hasSelection = selectedClip != null,
        canSplit = canSplit,
        isTrimMode = uiState.isTrimMode,
        canUndo = uiState.canUndo,
        canRedo = uiState.canRedo,
        onSplit = onSplit,
        onTrim = onToggleTrimMode,
        onDelete = onDelete,
        onDuplicate = onDuplicate,
        onUndo = onUndo,
        onRedo = onRedo,
      )
    }

    // Toast status banner
    uiState.statusMessage?.let { message ->
      Surface(
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .padding(bottom = 286.dp, start = 16.dp, end = 16.dp),
        shape = RoundedCornerShape(999.dp),
        color = NavyAccent.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, HighlightBlue),
        shadowElevation = 8.dp,
      ) {
        Text(
          text = message,
          style = MaterialTheme.typography.labelLarge,
          color = Color.White,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
      }
    }
  }
}

@Composable
private fun EditorTopBar(
  clipCount: Int,
  onBackHome: () -> Unit,
  onImportClick: () -> Unit,
) {
  Surface(color = StudioSurface, modifier = Modifier.fillMaxWidth()) {
    Column {
      Row(
        modifier = Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        IconButton(
          onClick = onBackHome,
          modifier =
            Modifier.size(48.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(StudioElevated)
              .border(1.dp, SubtleBorder, RoundedCornerShape(12.dp))
              .testTag("back_home_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back to Home",
            tint = TextPrimary,
          )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            text = "Untitled Project",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
          )
          Text(
            text = "$clipCount clip${if (clipCount == 1) "" else "s"}",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
          )
        }

        Button(
          onClick = onImportClick,
          modifier = Modifier.height(42.dp).testTag("import_videos_button"),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 14.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = NavyAccentBright,
              contentColor = TextPrimary,
            ),
          border = BorderStroke(1.dp, NavyBorder),
        ) {
          Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(text = "Import", style = MaterialTheme.typography.labelLarge)
        }
      }
      HorizontalDivider(color = SubtleBorder)
    }
  }
}

@Composable
private fun EmptyPreviewPlaceholder(onImportClick: () -> Unit) {
  Column(
    modifier = Modifier.padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Box(
      modifier =
        Modifier.size(72.dp)
          .clip(RoundedCornerShape(22.dp))
          .background(NavyAccent)
          .border(1.dp, NavyBorder, RoundedCornerShape(22.dp)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Filled.VideoCameraBack,
        contentDescription = null,
        tint = HighlightBlue,
        modifier = Modifier.size(36.dp),
      )
    }
    Text(
      text = "Import videos to begin",
      style = MaterialTheme.typography.titleLarge,
      color = TextPrimary,
    )
    Text(
      text = "Select one or more MP4, MOV, or WebM clips from your device.",
      style = MaterialTheme.typography.bodyMedium,
      color = TextSecondary,
    )
    Spacer(modifier = Modifier.height(4.dp))
    Button(
      onClick = onImportClick,
      modifier = Modifier.height(52.dp).testTag("empty_import_button"),
      shape = RoundedCornerShape(16.dp),
      contentPadding = PaddingValues(horizontal = 24.dp),
      colors =
        ButtonDefaults.buttonColors(
          containerColor = NavyAccentBright,
          contentColor = TextPrimary,
        ),
      border = BorderStroke(1.dp, NavyBorder),
    ) {
      Icon(imageVector = Icons.Filled.Add, contentDescription = null)
      Spacer(modifier = Modifier.width(8.dp))
      Text(text = "Import Videos", style = MaterialTheme.typography.titleMedium)
    }
  }
}

@Composable
private fun PlayerControlsBar(
  hasClips: Boolean,
  isPlaying: Boolean,
  currentTimeMs: Long,
  totalDurationMs: Long,
  onTogglePlayPause: () -> Unit,
  onPause: () -> Unit,
  onSeekTo: (Long) -> Unit,
) {
  var isDraggingSlider by remember { mutableStateOf(false) }
  var sliderDragPositionMs by remember { mutableFloatStateOf(0f) }
  val sliderMax = max(1f, totalDurationMs.toFloat())
  val displayedMs =
    if (isDraggingSlider) sliderDragPositionMs.toLong() else currentTimeMs

  Surface(color = StudioSurface, modifier = Modifier.fillMaxWidth()) {
    Column {
      HorizontalDivider(color = SubtleBorder)
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        IconButton(
          onClick = onTogglePlayPause,
          enabled = hasClips,
          modifier =
            Modifier.size(48.dp)
              .clip(CircleShape)
              .background(if (hasClips) NavyAccent else NavyAccent.copy(alpha = 0.42f))
              .border(1.dp, NavyBorder, CircleShape)
              .testTag("play_pause_button"),
          colors =
            IconButtonDefaults.iconButtonColors(
              contentColor = Color.White,
              disabledContentColor = TextMuted,
            ),
        ) {
          Icon(
            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            contentDescription = if (isPlaying) "Pause" else "Play",
            modifier = Modifier.size(26.dp),
          )
        }

        Column(modifier = Modifier.weight(1f)) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = formatTimestamp(displayedMs),
              style = MaterialTheme.typography.labelLarge,
              color = TextPrimary,
            )
            Text(
              text = "/ ${formatTimestamp(totalDurationMs)}",
              style = MaterialTheme.typography.bodyMedium,
              color = TextSecondary,
            )
          }

          Slider(
            value = if (hasClips) displayedMs.toFloat().coerceIn(0f, sliderMax) else 0f,
            onValueChange = { value ->
              if (!hasClips) return@Slider
              if (isPlaying) onPause()
              isDraggingSlider = true
              sliderDragPositionMs = value
              onSeekTo(value.toLong())
            },
            onValueChangeFinished = { isDraggingSlider = false },
            valueRange = 0f..sliderMax,
            enabled = hasClips,
            colors =
              SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = HighlightBlue,
                inactiveTrackColor = Color(0xFF25314A),
              ),
            modifier = Modifier.fillMaxWidth().height(28.dp).testTag("preview_seek_bar"),
          )
        }
      }
      HorizontalDivider(color = SubtleBorder)
    }
  }
}

@Composable
private fun TimelineWorkspace(
  clips: List<VideoClip>,
  totalDurationMs: Long,
  currentTimeMs: Long,
  isPlaying: Boolean,
  selectedClip: VideoClip?,
  isTrimMode: Boolean,
  pxPerSecond: Float,
  onPause: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onSelectClip: (String) -> Unit,
  onImportClick: () -> Unit,
  onPinchZoom: (Float) -> Unit,
  onZoomIn: () -> Unit,
  onZoomOut: () -> Unit,
  onBeginTrim: () -> Unit,
  onUpdateTrimStart: (String, Long) -> Unit,
  onUpdateTrimEnd: (String, Long) -> Unit,
  onCommitTrim: () -> Unit,
  onBeginReorder: () -> Unit,
  onSwapClips: (Int, Int) -> Unit,
  onCommitReorder: () -> Unit,
) {
  val scrollState = rememberScrollState()
  val density = LocalDensity.current
  val pxPerSecondPx = with(density) { pxPerSecond.dp.toPx() }
  val latestClips by rememberUpdatedState(clips)
  val latestIsPlaying by rememberUpdatedState(isPlaying)
  val latestTotalDurationMs by rememberUpdatedState(totalDurationMs)
  val latestPxPerSecond by rememberUpdatedState(pxPerSecond)
  val latestPxPerSecondPx by rememberUpdatedState(pxPerSecondPx)
  val latestOnPause by rememberUpdatedState(onPause)
  val latestOnSeekTo by rememberUpdatedState(onSeekTo)
  val latestOnPinchZoom by rememberUpdatedState(onPinchZoom)

  var draggingClipId by remember { mutableStateOf<String?>(null) }
  var dragOffsetPx by remember { mutableFloatStateOf(0f) }

  // User manually scrolling the timeline pauses playback and updates preview time
  LaunchedEffect(scrollState) {
    snapshotFlow { scrollState.value to scrollState.isScrollInProgress }
      .collect { (scrollPx, inProgress) ->
        if (inProgress && latestTotalDurationMs > 0L && latestPxPerSecondPx > 0f) {
          if (latestIsPlaying) {
            latestOnPause()
          }
          val timeMs =
            ((scrollPx.toFloat() / latestPxPerSecondPx) * 1000f)
              .toLong()
              .coerceIn(0L, latestTotalDurationMs)
          latestOnSeekTo(timeMs)
        }
      }
  }

  // Playback or seekbar updates scroll the timeline to keep playhead centered
  LaunchedEffect(currentTimeMs, pxPerSecondPx) {
    if (!scrollState.isScrollInProgress) {
      val targetScrollPx = ((currentTimeMs / 1000f) * pxPerSecondPx).roundToInt()
      if (abs(scrollState.value - targetScrollPx) > 1) {
        scrollState.scrollTo(targetScrollPx)
      }
    }
  }

  Column(
    modifier = Modifier.fillMaxWidth().height(206.dp).background(StudioElevated),
  ) {
    // Timeline Header (Selected Clip Pill + Zoom Controls)
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .height(44.dp)
          .background(StudioSurface)
          .padding(horizontal = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Surface(
        shape = RoundedCornerShape(999.dp),
        color =
          if (selectedClip != null) NavyAccent.copy(alpha = 0.9f) else StudioPanel,
        border =
          BorderStroke(1.dp, if (selectedClip != null) HighlightBlue else SubtleBorder),
        modifier = Modifier.weight(1f, fill = false),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier =
              Modifier.size(8.dp)
                .clip(CircleShape)
                .background(if (selectedClip != null) HighlightBlue else TextMuted)
          )
          Text(
            text =
              when {
                selectedClip != null && isTrimMode ->
                  "Trimming: ${String.format(Locale.US, "%.1fs", selectedClip.durationMs / 1000f)} (drag edges)"
                selectedClip != null ->
                  "${selectedClip.name} (${String.format(Locale.US, "%.1fs", selectedClip.durationMs / 1000f)})"
                clips.isNotEmpty() -> "Tap a clip • Long-press to reorder"
                else -> "No clip selected"
              },
            style = MaterialTheme.typography.labelSmall,
            color = if (selectedClip != null) TextPrimary else TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Spacer(modifier = Modifier.width(8.dp))

      Surface(
        shape = RoundedCornerShape(12.dp),
        color = StudioPanel,
        border = BorderStroke(1.dp, SubtleBorder),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(
            modifier =
              Modifier.size(38.dp, 34.dp)
                .clickable(onClick = onZoomOut)
                .testTag("zoom_out_button"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "−",
              style = MaterialTheme.typography.titleMedium,
              color = TextPrimary,
            )
          }
          Text(
            text = String.format(Locale.US, "%.1fx", pxPerSecond / EditorUiState.BASE_PX_PER_SECOND),
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            modifier = Modifier.padding(horizontal = 6.dp),
          )
          Box(
            modifier =
              Modifier.size(38.dp, 34.dp)
                .clickable(onClick = onZoomIn)
                .testTag("zoom_in_button"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "+",
              style = MaterialTheme.typography.titleMedium,
              color = TextPrimary,
            )
          }
        }
      }
    }

    HorizontalDivider(color = SubtleBorder)

    // Scrollable Timeline Viewport + Pinch-to-Zoom + Fixed Center Playhead
    BoxWithConstraints(
      modifier =
        Modifier.fillMaxSize()
          .background(Color(0xFF0A0E17))
          .pointerInput(Unit) {
            awaitEachGesture {
              awaitFirstDown(requireUnconsumed = false)
              var prevDist = 0f
              do {
                val event = awaitPointerEvent()
                val pressed = event.changes.filter { it.pressed }
                if (pressed.size >= 2) {
                  val dist = (pressed[0].position - pressed[1].position).getDistance()
                  if (prevDist > 0f && dist > 0f) {
                    latestOnPinchZoom(dist / prevDist)
                  }
                  prevDist = dist
                  pressed.forEach { it.consume() }
                } else {
                  prevDist = 0f
                }
              } while (event.changes.any { it.pressed })
            }
          }
    ) {
      val halfViewportDp = maxWidth / 2f
      val trackSec = totalDurationMs / 1000f
      val rightSpacerDp = halfViewportDp.coerceAtLeast(96.dp)

      Column(
        modifier = Modifier.fillMaxSize().horizontalScroll(scrollState),
      ) {
        // Time Ruler Row
        Box(
          modifier =
            Modifier.width(halfViewportDp + (trackSec * pxPerSecond).dp + rightSpacerDp)
              .height(26.dp)
              .background(Color(0xFF0E1320)),
        ) {
          TimelineRulerCanvas(
            totalSec = trackSec,
            pxPerSecond = pxPerSecond,
            halfViewportDp = halfViewportDp,
            modifier = Modifier.fillMaxSize(),
          )
        }
        HorizontalDivider(color = SubtleBorder)

        // Clips Row
        Row(
          modifier = Modifier.fillMaxHeight().padding(vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Spacer(modifier = Modifier.width(halfViewportDp))

          Row(
            modifier = Modifier.height(84.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            clips.forEach { clip ->
              val isDragging = draggingClipId == clip.id
              ClipBlock(
                clip = clip,
                pxPerSecond = pxPerSecond,
                pxPerSecondPx = pxPerSecondPx,
                isSelected = clip.id == selectedClip?.id,
                isTrimMode = isTrimMode,
                isDragging = isDragging,
                dragOffsetPx = if (isDragging) dragOffsetPx else 0f,
                onClick = { onSelectClip(clip.id) },
                onBeginTrim = onBeginTrim,
                onUpdateTrimStart = onUpdateTrimStart,
                onUpdateTrimEnd = onUpdateTrimEnd,
                onCommitTrim = onCommitTrim,
                onStartDragReorder = {
                  onPause()
                  onSelectClip(clip.id)
                  draggingClipId = clip.id
                  dragOffsetPx = 0f
                  onBeginReorder()
                },
                onDragReorderDelta = { deltaX ->
                  dragOffsetPx += deltaX
                  val currentList = latestClips
                  val idx = currentList.indexOfFirst { it.id == clip.id }
                  if (idx != -1) {
                    if (dragOffsetPx > 0f && idx < currentList.lastIndex) {
                      val nextClip = currentList[idx + 1]
                      val nextWidthPx =
                        with(density) {
                          max(28f, (nextClip.durationMs / 1000f) * latestPxPerSecond).dp.toPx()
                        }
                      if (dragOffsetPx > nextWidthPx * 0.55f) {
                        onSwapClips(idx, idx + 1)
                        dragOffsetPx -= nextWidthPx
                      }
                    } else if (dragOffsetPx < 0f && idx > 0) {
                      val prevClip = currentList[idx - 1]
                      val prevWidthPx =
                        with(density) {
                          max(28f, (prevClip.durationMs / 1000f) * latestPxPerSecond).dp.toPx()
                        }
                      if (dragOffsetPx < -prevWidthPx * 0.55f) {
                        onSwapClips(idx, idx - 1)
                        dragOffsetPx += prevWidthPx
                      }
                    }
                  }
                },
                onEndDragReorder = {
                  draggingClipId = null
                  dragOffsetPx = 0f
                  onCommitReorder()
                },
              )
            }
          }

          Box(
            modifier = Modifier.width(rightSpacerDp).fillMaxHeight(),
            contentAlignment = Alignment.CenterStart,
          ) {
            Box(
              modifier =
                Modifier.padding(start = 14.dp)
                  .size(50.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(NavyAccent.copy(alpha = 0.72f))
                  .border(1.dp, NavyBorder, RoundedCornerShape(14.dp))
                  .clickable(onClick = onImportClick)
                  .testTag("timeline_add_button"),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "Add more video clips",
                tint = Color.White,
              )
            }
          }
        }
      }

      // Fixed Center Playhead Line
      Canvas(modifier = Modifier.fillMaxSize()) {
        val centerX = size.width / 2f
        drawLine(
          color = Color.White,
          start = Offset(centerX, 0f),
          end = Offset(centerX, size.height),
          strokeWidth = 2.5.dp.toPx(),
        )
        val capHalfW = 7.dp.toPx()
        val capH = 12.dp.toPx()
        val capPath =
          Path().apply {
            moveTo(centerX - capHalfW, 0f)
            lineTo(centerX + capHalfW, 0f)
            lineTo(centerX + capHalfW, capH * 0.55f)
            lineTo(centerX, capH)
            lineTo(centerX - capHalfW, capH * 0.55f)
            close()
          }
        drawPath(capPath, color = Color.White)
      }
    }
  }
}

@Composable
private fun TimelineRulerCanvas(
  totalSec: Float,
  pxPerSecond: Float,
  halfViewportDp: androidx.compose.ui.unit.Dp,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val startPx = halfViewportDp.toPx()
    val secPx = pxPerSecond.dp.toPx()
    val step =
      when {
        pxPerSecond < 28f -> 5f
        pxPerSecond < 48f -> 2f
        pxPerSecond > 130f -> 0.5f
        else -> 1f
      }
    var t = 0f
    while (t <= totalSec + step) {
      val x = startPx + t * secPx
      val isMajor = (t % (if (step >= 2f) step else 2f)) < 0.05f || t == 0f
      val tickHeight = if (isMajor) 12.dp.toPx() else 6.dp.toPx()
      drawLine(
        color = if (isMajor) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.24f),
        start = Offset(x, size.height - tickHeight),
        end = Offset(x, size.height),
        strokeWidth = 1.dp.toPx(),
      )
      t += step
    }
  }
}

@Composable
private fun ClipBlock(
  clip: VideoClip,
  pxPerSecond: Float,
  pxPerSecondPx: Float,
  isSelected: Boolean,
  isTrimMode: Boolean,
  isDragging: Boolean,
  dragOffsetPx: Float,
  onClick: () -> Unit,
  onBeginTrim: () -> Unit,
  onUpdateTrimStart: (String, Long) -> Unit,
  onUpdateTrimEnd: (String, Long) -> Unit,
  onCommitTrim: () -> Unit,
  onStartDragReorder: () -> Unit,
  onDragReorderDelta: (Float) -> Unit,
  onEndDragReorder: () -> Unit,
) {
  val haptic = LocalHapticFeedback.current
  val latestClip by rememberUpdatedState(clip)
  val latestPxPerSecondPx by rememberUpdatedState(pxPerSecondPx)
  val latestOnStartDragReorder by rememberUpdatedState(onStartDragReorder)
  val latestOnDragReorderDelta by rememberUpdatedState(onDragReorderDelta)
  val latestOnEndDragReorder by rememberUpdatedState(onEndDragReorder)
  val latestOnBeginTrim by rememberUpdatedState(onBeginTrim)
  val latestOnUpdateTrimStart by rememberUpdatedState(onUpdateTrimStart)
  val latestOnUpdateTrimEnd by rememberUpdatedState(onUpdateTrimEnd)
  val latestOnCommitTrim by rememberUpdatedState(onCommitTrim)

  val widthDp = max(28f, (clip.durationMs / 1000f) * pxPerSecond).dp
  val borderColor = if (isSelected) HighlightBlue else Color.White.copy(alpha = 0.24f)
  val borderWidth = if (isSelected) 3.dp else 1.5.dp

  Box(
    modifier =
      Modifier.zIndex(if (isDragging) 10f else if (isSelected) 4f else 0f)
        .graphicsLayer {
          translationX = dragOffsetPx
          scaleX = if (isDragging) 1.04f else 1f
          scaleY = if (isDragging) 1.04f else 1f
        }
        .width(widthDp)
        .height(82.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(NavyAccent)
        .border(borderWidth, borderColor, RoundedCornerShape(10.dp))
        .clickable(onClick = onClick)
        .pointerInput(clip.id) {
          detectDragGesturesAfterLongPress(
            onDragStart = {
              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              latestOnStartDragReorder()
            },
            onDrag = { change, dragAmount ->
              change.consume()
              latestOnDragReorderDelta(dragAmount.x)
            },
            onDragEnd = { latestOnEndDragReorder() },
            onDragCancel = { latestOnEndDragReorder() },
          )
        }
        .testTag("timeline_clip_${clip.id}"),
  ) {
    // Filmstrip thumbnails
    val thumbs = clip.thumbnails
    if (thumbs.isNotEmpty()) {
      val tileCount = max(1, ceil(widthDp.value / 52f).toInt())
      Row(modifier = Modifier.fillMaxSize()) {
        for (i in 0 until tileCount) {
          val thumbIdx =
            ((i.toFloat() / tileCount.toFloat()) * thumbs.size)
              .toInt()
              .coerceIn(0, thumbs.lastIndex)
          Image(
            bitmap = thumbs[thumbIdx],
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.weight(1f).fillMaxHeight(),
          )
        }
      }
    }

    // Readability gradient + labels
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              colors =
                listOf(
                  Color(0xA6070A12),
                  Color.Transparent,
                  Color(0xB8070A12),
                )
            )
          )
          .padding(horizontal = if (isSelected) 20.dp else 6.dp, vertical = 5.dp),
    ) {
      Text(
        text = clip.name,
        style = MaterialTheme.typography.labelSmall,
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.align(Alignment.TopStart),
      )

      Surface(
        shape = RoundedCornerShape(6.dp),
        color = NavyAccent.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = Modifier.align(Alignment.BottomStart),
      ) {
        Text(
          text = String.format(Locale.US, "%.1fs", clip.durationMs / 1000f),
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
          color = Color(0xFFEEF3FC),
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
      }
    }

    // Left & Right Trim Handles when selected
    if (isSelected && !isDragging) {
      val handleColor = if (isTrimMode) Color(0xFFFCA311) else HighlightBlue

      // Left Trim Handle
      Box(
        modifier =
          Modifier.align(Alignment.CenterStart)
            .width(20.dp)
            .fillMaxHeight()
            .background(handleColor)
            .pointerInput(clip.id) {
              var initialSourceStartMs = 0L
              var dragAccumPx = 0f
              detectHorizontalDragGestures(
                onDragStart = {
                  initialSourceStartMs = latestClip.sourceStartMs
                  dragAccumPx = 0f
                  latestOnBeginTrim()
                },
                onHorizontalDrag = { change, dragAmount ->
                  change.consume()
                  dragAccumPx += dragAmount
                  val pxPerSec = latestPxPerSecondPx.coerceAtLeast(1f)
                  val deltaMs = ((dragAccumPx / pxPerSec) * 1000f).toLong()
                  latestOnUpdateTrimStart(latestClip.id, initialSourceStartMs + deltaMs)
                },
                onDragEnd = { latestOnCommitTrim() },
                onDragCancel = { latestOnCommitTrim() },
              )
            }
            .testTag("trim_handle_left_${clip.id}"),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier =
            Modifier.width(3.dp)
              .height(26.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(Color(0xFF07090F))
        )
      }

      // Right Trim Handle
      Box(
        modifier =
          Modifier.align(Alignment.CenterEnd)
            .width(20.dp)
            .fillMaxHeight()
            .background(handleColor)
            .pointerInput(clip.id) {
              var initialSourceEndMs = 0L
              var dragAccumPx = 0f
              detectHorizontalDragGestures(
                onDragStart = {
                  initialSourceEndMs = latestClip.sourceEndMs
                  dragAccumPx = 0f
                  latestOnBeginTrim()
                },
                onHorizontalDrag = { change, dragAmount ->
                  change.consume()
                  dragAccumPx += dragAmount
                  val pxPerSec = latestPxPerSecondPx.coerceAtLeast(1f)
                  val deltaMs = ((dragAccumPx / pxPerSec) * 1000f).toLong()
                  latestOnUpdateTrimEnd(latestClip.id, initialSourceEndMs + deltaMs)
                },
                onDragEnd = { latestOnCommitTrim() },
                onDragCancel = { latestOnCommitTrim() },
              )
            }
            .testTag("trim_handle_right_${clip.id}"),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier =
            Modifier.width(3.dp)
              .height(26.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(Color(0xFF07090F))
        )
      }
    }
  }
}

@Composable
private fun EditorBottomToolbar(
  hasSelection: Boolean,
  canSplit: Boolean,
  isTrimMode: Boolean,
  canUndo: Boolean,
  canRedo: Boolean,
  onSplit: () -> Unit,
  onTrim: () -> Unit,
  onDelete: () -> Unit,
  onDuplicate: () -> Unit,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
) {
  Surface(color = StudioSurface, modifier = Modifier.fillMaxWidth()) {
    Column {
      HorizontalDivider(color = SubtleBorder)
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .height(68.dp)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ToolbarActionButton(
          icon = Icons.Filled.ContentCut,
          label = "Split",
          enabled = canSplit,
          isActive = false,
          testTag = "toolbar_split_button",
          onClick = onSplit,
        )
        ToolbarActionButton(
          icon = Icons.Filled.Tune,
          label = "Trim",
          enabled = hasSelection,
          isActive = hasSelection && isTrimMode,
          testTag = "toolbar_trim_button",
          onClick = onTrim,
        )
        ToolbarActionButton(
          icon = Icons.Filled.DeleteOutline,
          label = "Delete",
          enabled = hasSelection,
          isActive = false,
          testTag = "toolbar_delete_button",
          onClick = onDelete,
        )
        ToolbarActionButton(
          icon = Icons.Filled.ContentCopy,
          label = "Duplicate",
          enabled = hasSelection,
          isActive = false,
          testTag = "toolbar_duplicate_button",
          onClick = onDuplicate,
        )
        ToolbarActionButton(
          icon = Icons.AutoMirrored.Filled.Undo,
          label = "Undo",
          enabled = canUndo,
          isActive = false,
          testTag = "toolbar_undo_button",
          onClick = onUndo,
        )
        ToolbarActionButton(
          icon = Icons.AutoMirrored.Filled.Redo,
          label = "Redo",
          enabled = canRedo,
          isActive = false,
          testTag = "toolbar_redo_button",
          onClick = onRedo,
        )
      }
    }
  }
}

@Composable
private fun ToolbarActionButton(
  icon: ImageVector,
  label: String,
  enabled: Boolean,
  isActive: Boolean,
  testTag: String,
  onClick: () -> Unit,
) {
  val bgColor =
    when {
      isActive -> NavyAccent
      else -> StudioPanel
    }
  val borderColor =
    when {
      isActive -> HighlightBlue
      enabled -> SubtleBorder
      else -> Color.Transparent
    }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = bgColor,
    border = BorderStroke(1.dp, borderColor),
    modifier =
      Modifier.widthIn(min = 66.dp)
        .height(54.dp)
        .alpha(if (enabled) 1f else 0.35f)
        .clip(RoundedCornerShape(14.dp))
        .clickable(enabled = enabled, onClick = onClick)
        .testTag(testTag),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (isActive) HighlightBlue else if (enabled) TextPrimary else TextMuted,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.height(3.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = if (isActive) HighlightBlue else if (enabled) TextSecondary else TextMuted,
        maxLines = 1,
      )
    }
  }
}

private fun formatTimestamp(ms: Long): String {
  val safeMs = ms.coerceAtLeast(0L)
  val totalSeconds = safeMs / 1000L
  val mins = totalSeconds / 60L
  val secs = totalSeconds % 60L
  val tenths = (safeMs % 1000L) / 100L
  return String.format(Locale.US, "%02d:%02d.%d", mins, secs, tenths)
}
