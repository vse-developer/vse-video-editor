package com.example

import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.editor.EditorScreen
import com.example.editor.HomeScreen
import com.example.editor.VseEditorViewModel
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
    )

    setContent {
      MyApplicationTheme {
        VseEditorRoot()
      }
    }
  }
}

@Composable
fun VseEditorRoot(viewModel: VseEditorViewModel = viewModel()) {
  val context = LocalContext.current
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  val videoPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris: List<Uri> ->
      if (uris.isNotEmpty()) {
        viewModel.importVideos(context, uris)
      }
    }

  val launchVideoPicker = {
    videoPickerLauncher.launch(arrayOf("video/mp4", "video/quicktime", "video/webm", "video/*"))
  }

  BackHandler(enabled = !uiState.isHomeScreen) {
    viewModel.goHome()
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .windowInsetsPadding(WindowInsets.safeDrawing)
  ) {
    if (uiState.isHomeScreen) {
      HomeScreen(
        clipCount = uiState.clips.size,
        onNewProject = { viewModel.startNewProject() },
        onResumeProject = { viewModel.resumeProject() },
      )
    } else {
      EditorScreen(
        uiState = uiState,
        onBackHome = { viewModel.goHome() },
        onImportClick = launchVideoPicker,
        onTogglePlayPause = { viewModel.togglePlayPause() },
        onPause = { viewModel.pause() },
        onSeekTo = { viewModel.seekTo(it) },
        onSelectClip = { viewModel.selectClip(it) },
        onPinchZoom = { factor -> viewModel.zoomBy(factor) },
        onZoomIn = { viewModel.zoomIn() },
        onZoomOut = { viewModel.zoomOut() },
        onPlaybackTick = { clipId, localMs -> viewModel.onPlaybackTick(clipId, localMs) },
        onClipCompleted = { clipId -> viewModel.onClipCompleted(clipId) },
        onSplit = { viewModel.splitSelectedClip() },
        onToggleTrimMode = { viewModel.toggleTrimMode() },
        onBeginTrim = { viewModel.beginTrim() },
        onUpdateTrimStart = { clipId, ms -> viewModel.updateTrimStart(clipId, ms) },
        onUpdateTrimEnd = { clipId, ms -> viewModel.updateTrimEnd(clipId, ms) },
        onCommitTrim = { viewModel.commitTrim() },
        onDelete = { viewModel.deleteSelectedClip() },
        onDuplicate = { viewModel.duplicateSelectedClip() },
        onBeginReorder = { viewModel.beginReorder() },
        onSwapClips = { fromIdx, toIdx -> viewModel.swapClips(fromIdx, toIdx) },
        onCommitReorder = { viewModel.commitReorder() },
        onUndo = { viewModel.undo() },
        onRedo = { viewModel.redo() },
        onClearStatus = { viewModel.clearStatusMessage() },
      )
    }
  }
}
