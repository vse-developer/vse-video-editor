package com.example

import com.example.editor.VideoClip
import com.example.editor.VseEditorViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VseEditorViewModelTest {

  private fun makeClip(id: String, durationMs: Long = 5000L): VideoClip {
    return VideoClip(
      id = id,
      uriString = "content://test/$id.mp4",
      name = "$id.mp4",
      sourceDurationMs = durationMs,
      sourceStartMs = 0L,
      sourceEndMs = durationMs,
      width = 1280,
      height = 720,
      startTimeMs = 0L,
      endTimeMs = durationMs,
      allThumbnails = emptyList(),
    )
  }

  @Test
  fun split_trim_delete_duplicate_reorder_and_35_step_undo_redo() {
    val vm = VseEditorViewModel()
    vm.setClipsForTest(listOf(makeClip("a", 6000L), makeClip("b", 4000L)))

    // 1. Split clip "a" at 2500ms
    vm.seekTo(2500L)
    vm.splitSelectedClip()
    var state = vm.uiState.value
    assertEquals(3, state.clips.size)
    assertEquals(2500L, state.clips[0].durationMs)
    assertEquals(3500L, state.clips[1].durationMs)
    assertEquals(2500L, state.clips[1].sourceStartMs)
    assertEquals(10000L, state.totalDurationMs)

    // 2. Duplicate selected clip (the right half of split "a")
    vm.duplicateSelectedClip()
    state = vm.uiState.value
    assertEquals(4, state.clips.size)
    assertEquals(13500L, state.totalDurationMs)

    // 3. Trim selected clip start & end
    val trimmedId = state.selectedClipId!!
    vm.beginTrim()
    vm.updateTrimStart(trimmedId, 3000L)
    vm.updateTrimEnd(trimmedId, 5000L)
    vm.commitTrim()
    state = vm.uiState.value
    val trimmed = state.clips.first { it.id == trimmedId }
    assertEquals(2000L, trimmed.durationMs)
    assertEquals(12000L, state.totalDurationMs)

    // 4. Reorder clip from index 2 to index 0
    vm.beginReorder()
    vm.swapClips(2, 1)
    vm.swapClips(1, 0)
    vm.commitReorder()
    state = vm.uiState.value
    assertEquals(trimmedId, state.clips[0].id)
    assertEquals(0L, state.clips[0].startTimeMs)

    // 5. Delete selected clip and verify gap closes
    vm.deleteSelectedClip()
    state = vm.uiState.value
    assertEquals(3, state.clips.size)
    assertEquals(10000L, state.totalDurationMs)
    assertEquals(0L, state.clips[0].startTimeMs)
    assertEquals(state.clips[0].endTimeMs, state.clips[1].startTimeMs)

    // 6. Undo back through all 5 operations and verify Redo
    repeat(5) {
      assertTrue(vm.uiState.value.canUndo)
      vm.undo()
    }
    assertFalse(vm.uiState.value.canUndo)
    assertEquals(2, vm.uiState.value.clips.size)
    assertEquals(10000L, vm.uiState.value.totalDurationMs)

    repeat(5) {
      assertTrue(vm.uiState.value.canRedo)
      vm.redo()
    }
    assertFalse(vm.uiState.value.canRedo)
    assertEquals(3, vm.uiState.value.clips.size)

    // 7. Verify at least 35 steps of history are retained
    vm.setClipsForTest(listOf(makeClip("long", 60000L)))
    repeat(35) {
      val clip = vm.uiState.value.clips.last()
      vm.selectClip(clip.id)
      vm.seekTo(clip.startTimeMs + 500L)
      vm.splitSelectedClip()
    }
    assertEquals(36, vm.uiState.value.clips.size)
    repeat(35) {
      assertTrue(vm.uiState.value.canUndo)
      vm.undo()
    }
    assertEquals(1, vm.uiState.value.clips.size)
  }
}
