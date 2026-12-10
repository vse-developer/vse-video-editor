package com.example.editor

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private data class TimelineSnapshot(
  val clips: List<VideoClip>,
  val selectedClipId: String?,
  val currentTimeMs: Long,
)

class VseEditorViewModel : ViewModel() {

  private val _uiState = MutableStateFlow(EditorUiState())
  val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

  private var nextClipSeq = 1
  private val undoStack = ArrayDeque<TimelineSnapshot>()
  private val redoStack = ArrayDeque<TimelineSnapshot>()
  private var pendingTrimSnapshot: TimelineSnapshot? = null
  private var pendingReorderSnapshot: TimelineSnapshot? = null

  fun startNewProject() {
    undoStack.clear()
    redoStack.clear()
    pendingTrimSnapshot = null
    pendingReorderSnapshot = null
    _uiState.value = EditorUiState(isHomeScreen = false)
  }

  internal fun setClipsForTest(clips: List<VideoClip>) {
    val bounded = recomputeBounds(clips)
    val total = bounded.lastOrNull()?.endTimeMs ?: 0L
    _uiState.value =
      EditorUiState(
        isHomeScreen = false,
        clips = bounded,
        totalDurationMs = total,
        currentTimeMs = 0L,
        selectedClipId = bounded.firstOrNull()?.id,
        activeClipId = bounded.firstOrNull()?.id,
      )
  }

  fun resumeProject() {
    _uiState.update { it.copy(isHomeScreen = false) }
  }

  fun goHome() {
    _uiState.update { it.copy(isHomeScreen = true, isPlaying = false) }
  }

  fun importVideos(context: Context, uris: List<Uri>) {
    if (uris.isEmpty()) return

    val appContext = context.applicationContext
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isPlaying = false,
          isImporting = true,
          importProgressText = "Importing 1 of ${uris.size}...",
        )
      }

      val loaded = mutableListOf<VideoClip>()
      uris.forEachIndexed { index, uri ->
        try {
          appContext.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION,
          )
        } catch (_: Exception) {}

        _uiState.update {
          it.copy(importProgressText = "Importing ${index + 1} of ${uris.size}...")
        }

        val clip = VideoImportHelper.loadClip(appContext, uri, "clip-${nextClipSeq++}")
        if (clip != null) {
          loaded.add(clip)
        }
      }

      _uiState.update { current ->
        if (loaded.isEmpty()) {
          current.copy(
            isImporting = false,
            importProgressText = "",
            statusMessage = "Unable to decode selected video format.",
          )
        } else {
          val combined = recomputeBounds(current.clips + loaded)
          val totalDurationMs = combined.lastOrNull()?.endTimeMs ?: 0L
          val currentTimeMs = current.currentTimeMs.coerceIn(0L, totalDurationMs)
          val activeClip = findClipAtTime(combined, currentTimeMs)?.first
          val selectedClipId = current.selectedClipId ?: combined.firstOrNull()?.id

          current.copy(
            clips = combined,
            totalDurationMs = totalDurationMs,
            currentTimeMs = currentTimeMs,
            activeClipId = activeClip?.id,
            selectedClipId = selectedClipId,
            isImporting = false,
            importProgressText = "",
            statusMessage = "Added ${loaded.size} clip${if (loaded.size == 1) "" else "s"}",
          )
        }
      }
    }
  }

  fun selectClip(clipId: String) {
    _uiState.update { state ->
      val keepTrim = if (state.selectedClipId == clipId) state.isTrimMode else false
      state.copy(selectedClipId = clipId, isTrimMode = keepTrim)
    }
  }

  fun toggleTrimMode() {
    _uiState.update { state ->
      if (state.selectedClipId == null) return@update state
      state.copy(isTrimMode = !state.isTrimMode)
    }
  }

  fun splitSelectedClip() {
    _uiState.update { state ->
      val selectedId = state.selectedClipId ?: return@update state
      val idx = state.clips.indexOfFirst { it.id == selectedId }
      if (idx == -1) return@update state
      val target = state.clips[idx]
      val minSideMs = 200L
      if (state.currentTimeMs <= target.startTimeMs + minSideMs ||
        state.currentTimeMs >= target.endTimeMs - minSideMs
      ) {
        return@update state.copy(statusMessage = "Move playhead inside the selected clip to split.")
      }

      pushUndoSnapshot(state)

      val localSplitMs = state.currentTimeMs - target.startTimeMs
      val splitSourceMs = target.sourceStartMs + localSplitMs

      val leftClip =
        target.copy(
          id = "clip-${nextClipSeq++}",
          sourceEndMs = splitSourceMs,
        )
      val rightClip =
        target.copy(
          id = "clip-${nextClipSeq++}",
          sourceStartMs = splitSourceMs,
        )

      val updatedList =
        state.clips.toMutableList().apply {
          removeAt(idx)
          add(idx, rightClip)
          add(idx, leftClip)
        }
      val bounded = recomputeBounds(updatedList)
      val totalDurationMs = bounded.lastOrNull()?.endTimeMs ?: 0L
      val clampedTime = state.currentTimeMs.coerceIn(0L, totalDurationMs)
      val activeClip = findClipAtTime(bounded, clampedTime)?.first

      state.copy(
        isPlaying = false,
        clips = bounded,
        totalDurationMs = totalDurationMs,
        currentTimeMs = clampedTime,
        selectedClipId = rightClip.id,
        activeClipId = activeClip?.id,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
        statusMessage = "Clip split",
      )
    }
  }

  fun deleteSelectedClip() {
    _uiState.update { state ->
      val selectedId = state.selectedClipId ?: return@update state
      val idx = state.clips.indexOfFirst { it.id == selectedId }
      if (idx == -1) return@update state

      pushUndoSnapshot(state)

      val remaining = state.clips.toMutableList().apply { removeAt(idx) }
      val bounded = recomputeBounds(remaining)
      val totalDurationMs = bounded.lastOrNull()?.endTimeMs ?: 0L
      val clampedTime = state.currentTimeMs.coerceIn(0L, totalDurationMs)
      val nextSelected =
        when {
          bounded.isEmpty() -> null
          idx < bounded.size -> bounded[idx].id
          else -> bounded.last().id
        }
      val activeClip = findClipAtTime(bounded, clampedTime)?.first

      state.copy(
        isPlaying = false,
        clips = bounded,
        totalDurationMs = totalDurationMs,
        currentTimeMs = clampedTime,
        selectedClipId = nextSelected,
        activeClipId = activeClip?.id,
        isTrimMode = if (nextSelected == null) false else state.isTrimMode,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
        statusMessage = "Clip deleted",
      )
    }
  }

  fun duplicateSelectedClip() {
    _uiState.update { state ->
      val selectedId = state.selectedClipId ?: return@update state
      val idx = state.clips.indexOfFirst { it.id == selectedId }
      if (idx == -1) return@update state

      pushUndoSnapshot(state)

      val original = state.clips[idx]
      val duplicate = original.copy(id = "clip-${nextClipSeq++}")
      val updatedList = state.clips.toMutableList().apply { add(idx + 1, duplicate) }
      val bounded = recomputeBounds(updatedList)
      val totalDurationMs = bounded.lastOrNull()?.endTimeMs ?: 0L
      val clampedTime = state.currentTimeMs.coerceIn(0L, totalDurationMs)
      val activeClip = findClipAtTime(bounded, clampedTime)?.first

      state.copy(
        isPlaying = false,
        clips = bounded,
        totalDurationMs = totalDurationMs,
        currentTimeMs = clampedTime,
        selectedClipId = duplicate.id,
        activeClipId = activeClip?.id,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
        statusMessage = "Clip duplicated",
      )
    }
  }

  fun beginTrim() {
    val state = _uiState.value
    pendingTrimSnapshot =
      TimelineSnapshot(
        clips = state.clips,
        selectedClipId = state.selectedClipId,
        currentTimeMs = state.currentTimeMs,
      )
  }

  fun updateTrimStart(clipId: String, newSourceStartMs: Long) {
    _uiState.update { state ->
      val idx = state.clips.indexOfFirst { it.id == clipId }
      if (idx == -1) return@update state
      val target = state.clips[idx]
      val clampedStart =
        newSourceStartMs.coerceIn(
          0L,
          (target.sourceEndMs - EditorUiState.MIN_CLIP_DURATION_MS).coerceAtLeast(0L),
        )
      if (clampedStart == target.sourceStartMs) return@update state

      val updatedList =
        state.clips.toMutableList().apply { set(idx, target.copy(sourceStartMs = clampedStart)) }
      val bounded = recomputeBounds(updatedList)
      val updatedClip = bounded[idx]
      val totalDurationMs = bounded.lastOrNull()?.endTimeMs ?: 0L
      val previewTime = updatedClip.startTimeMs.coerceIn(0L, totalDurationMs)

      state.copy(
        isPlaying = false,
        clips = bounded,
        totalDurationMs = totalDurationMs,
        currentTimeMs = previewTime,
        activeClipId = updatedClip.id,
      )
    }
  }

  fun updateTrimEnd(clipId: String, newSourceEndMs: Long) {
    _uiState.update { state ->
      val idx = state.clips.indexOfFirst { it.id == clipId }
      if (idx == -1) return@update state
      val target = state.clips[idx]
      val clampedEnd =
        newSourceEndMs.coerceIn(
          (target.sourceStartMs + EditorUiState.MIN_CLIP_DURATION_MS).coerceAtMost(
            target.sourceDurationMs
          ),
          target.sourceDurationMs,
        )
      if (clampedEnd == target.sourceEndMs) return@update state

      val updatedList =
        state.clips.toMutableList().apply { set(idx, target.copy(sourceEndMs = clampedEnd)) }
      val bounded = recomputeBounds(updatedList)
      val updatedClip = bounded[idx]
      val totalDurationMs = bounded.lastOrNull()?.endTimeMs ?: 0L
      val previewTime =
        (updatedClip.endTimeMs - 1L).coerceIn(updatedClip.startTimeMs, totalDurationMs)

      state.copy(
        isPlaying = false,
        clips = bounded,
        totalDurationMs = totalDurationMs,
        currentTimeMs = previewTime,
        activeClipId = updatedClip.id,
      )
    }
  }

  fun commitTrim() {
    val snapshot = pendingTrimSnapshot ?: return
    pendingTrimSnapshot = null
    val current = _uiState.value
    if (snapshot.clips != current.clips) {
      pushSnapshotToUndo(snapshot)
      _uiState.update {
        it.copy(
          canUndo = undoStack.isNotEmpty(),
          canRedo = redoStack.isNotEmpty(),
        )
      }
    }
  }

  fun beginReorder() {
    val state = _uiState.value
    pendingReorderSnapshot =
      TimelineSnapshot(
        clips = state.clips,
        selectedClipId = state.selectedClipId,
        currentTimeMs = state.currentTimeMs,
      )
  }

  fun swapClips(fromIndex: Int, toIndex: Int) {
    _uiState.update { state ->
      if (fromIndex !in state.clips.indices || toIndex !in state.clips.indices || fromIndex == toIndex) {
        return@update state
      }
      val mutable = state.clips.toMutableList()
      val moved = mutable.removeAt(fromIndex)
      mutable.add(toIndex, moved)
      val bounded = recomputeBounds(mutable)
      val totalDurationMs = bounded.lastOrNull()?.endTimeMs ?: 0L
      val clampedTime = state.currentTimeMs.coerceIn(0L, totalDurationMs)
      val activeClip = findClipAtTime(bounded, clampedTime)?.first

      state.copy(
        isPlaying = false,
        clips = bounded,
        totalDurationMs = totalDurationMs,
        currentTimeMs = clampedTime,
        activeClipId = activeClip?.id,
      )
    }
  }

  fun commitReorder() {
    val snapshot = pendingReorderSnapshot ?: return
    pendingReorderSnapshot = null
    val current = _uiState.value
    if (snapshot.clips.map { it.id } != current.clips.map { it.id }) {
      pushSnapshotToUndo(snapshot)
      _uiState.update {
        it.copy(
          canUndo = undoStack.isNotEmpty(),
          canRedo = redoStack.isNotEmpty(),
          statusMessage = "Clip reordered",
        )
      }
    }
  }

  fun undo() {
    if (undoStack.isEmpty()) return
    _uiState.update { current ->
      val previous = undoStack.removeLast()
      redoStack.addLast(
        TimelineSnapshot(
          clips = current.clips,
          selectedClipId = current.selectedClipId,
          currentTimeMs = current.currentTimeMs,
        )
      )
      trimHistorySize(redoStack)
      restoreSnapshot(current, previous, "Undo")
    }
  }

  fun redo() {
    if (redoStack.isEmpty()) return
    _uiState.update { current ->
      val next = redoStack.removeLast()
      undoStack.addLast(
        TimelineSnapshot(
          clips = current.clips,
          selectedClipId = current.selectedClipId,
          currentTimeMs = current.currentTimeMs,
        )
      )
      trimHistorySize(undoStack)
      restoreSnapshot(current, next, "Redo")
    }
  }

  private fun restoreSnapshot(
    current: EditorUiState,
    snapshot: TimelineSnapshot,
    label: String,
  ): EditorUiState {
    val bounded = recomputeBounds(snapshot.clips)
    val totalDurationMs = bounded.lastOrNull()?.endTimeMs ?: 0L
    val clampedTime = snapshot.currentTimeMs.coerceIn(0L, totalDurationMs)
    val activeClip = findClipAtTime(bounded, clampedTime)?.first
    val validSelection =
      snapshot.selectedClipId?.takeIf { id -> bounded.any { it.id == id } }

    return current.copy(
      isPlaying = false,
      clips = bounded,
      totalDurationMs = totalDurationMs,
      currentTimeMs = clampedTime,
      selectedClipId = validSelection,
      activeClipId = activeClip?.id,
      isTrimMode = if (validSelection == null) false else current.isTrimMode,
      canUndo = undoStack.isNotEmpty(),
      canRedo = redoStack.isNotEmpty(),
      statusMessage = label,
    )
  }

  private fun pushUndoSnapshot(state: EditorUiState) {
    pushSnapshotToUndo(
      TimelineSnapshot(
        clips = state.clips,
        selectedClipId = state.selectedClipId,
        currentTimeMs = state.currentTimeMs,
      )
    )
  }

  private fun pushSnapshotToUndo(snapshot: TimelineSnapshot) {
    undoStack.addLast(snapshot)
    trimHistorySize(undoStack)
    redoStack.clear()
  }

  private fun trimHistorySize(stack: ArrayDeque<TimelineSnapshot>) {
    while (stack.size > EditorUiState.MAX_HISTORY_STEPS) {
      stack.removeFirst()
    }
  }

  fun togglePlayPause() {
    val state = _uiState.value
    if (state.clips.isEmpty()) return

    if (state.isPlaying) {
      _uiState.update { it.copy(isPlaying = false) }
    } else {
      val restart = state.currentTimeMs >= (state.totalDurationMs - 40L).coerceAtLeast(0L)
      val nextTime = if (restart) 0L else state.currentTimeMs
      val activeClip = findClipAtTime(state.clips, nextTime)?.first
      _uiState.update {
        it.copy(
          isPlaying = true,
          currentTimeMs = nextTime,
          activeClipId = activeClip?.id,
        )
      }
    }
  }

  fun pause() {
    _uiState.update { if (it.isPlaying) it.copy(isPlaying = false) else it }
  }

  fun seekTo(timeMs: Long) {
    _uiState.update { state ->
      if (state.clips.isEmpty()) return@update state
      val clamped = timeMs.coerceIn(0L, state.totalDurationMs)
      val activeClip = findClipAtTime(state.clips, clamped)?.first
      state.copy(
        currentTimeMs = clamped,
        activeClipId = activeClip?.id,
      )
    }
  }

  fun onPlaybackTick(clipId: String, localPositionMs: Long) {
    _uiState.update { state ->
      if (!state.isPlaying || state.activeClipId != clipId) return@update state
      val clip = state.clips.firstOrNull { it.id == clipId } ?: return@update state
      val globalTime = (clip.startTimeMs + localPositionMs.coerceIn(0L, clip.durationMs))
        .coerceIn(0L, state.totalDurationMs)
      state.copy(currentTimeMs = globalTime)
    }
  }

  fun onClipCompleted(clipId: String) {
    _uiState.update { state ->
      if (!state.isPlaying || state.activeClipId != clipId) return@update state
      val index = state.clips.indexOfFirst { it.id == clipId }
      val nextIndex = index + 1
      if (index != -1 && nextIndex < state.clips.size) {
        val nextClip = state.clips[nextIndex]
        state.copy(
          activeClipId = nextClip.id,
          currentTimeMs = nextClip.startTimeMs,
        )
      } else {
        state.copy(
          isPlaying = false,
          currentTimeMs = state.totalDurationMs,
        )
      }
    }
  }

  fun setZoom(newPxPerSecond: Float) {
    _uiState.update { state ->
      state.copy(
        pxPerSecond =
          newPxPerSecond.coerceIn(
            EditorUiState.MIN_PX_PER_SECOND,
            EditorUiState.MAX_PX_PER_SECOND,
          )
      )
    }
  }

  fun zoomBy(factor: Float) {
    setZoom(_uiState.value.pxPerSecond * factor)
  }

  fun zoomIn() {
    setZoom(_uiState.value.pxPerSecond * 1.25f)
  }

  fun zoomOut() {
    setZoom(_uiState.value.pxPerSecond * 0.8f)
  }

  fun clearStatusMessage() {
    _uiState.update { it.copy(statusMessage = null) }
  }

  fun findClipAtTime(
    clips: List<VideoClip> = _uiState.value.clips,
    timeMs: Long = _uiState.value.currentTimeMs,
  ): Pair<VideoClip, Long>? {
    if (clips.isEmpty()) return null
    val total = clips.last().endTimeMs
    val clamped = timeMs.coerceIn(0L, total)
    clips.forEachIndexed { index, clip ->
      if (clamped < clip.endTimeMs || index == clips.lastIndex) {
        val local = (clamped - clip.startTimeMs).coerceIn(0L, clip.durationMs)
        return clip to local
      }
    }
    return null
  }

  private fun recomputeBounds(clips: List<VideoClip>): List<VideoClip> {
    var cursor = 0L
    return clips.map { clip ->
      val updated = clip.copy(startTimeMs = cursor, endTimeMs = cursor + clip.durationMs)
      cursor = updated.endTimeMs
      updated
    }
  }
}
