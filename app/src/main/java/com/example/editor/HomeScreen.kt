package com.example.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.HighlightBlue
import com.example.ui.theme.NavyAccent
import com.example.ui.theme.NavyAccentBright
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioPanel
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun HomeScreen(
  clipCount: Int,
  onNewProject: () -> Unit,
  onResumeProject: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val scrollState = rememberScrollState()

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(
          Brush.radialGradient(
            colors = listOf(Color(0x9914213D), StudioBackground),
          )
        )
  ) {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .verticalScroll(scrollState)
          .padding(horizontal = 20.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
      ) {
        // Brand Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Image(
              painter = painterResource(id = R.drawable.vse_app_icon_1796910208340),
              contentDescription = stringResource(R.string.app_name),
              contentScale = ContentScale.Crop,
              modifier =
                Modifier.size(48.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .border(1.dp, NavyBorder, RoundedCornerShape(14.dp)),
            )
            Column {
              Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
              )
              Text(
                text = "BY VSE DEVELOPER",
                style = MaterialTheme.typography.labelSmall,
                color = HighlightBlue,
                letterSpacing = 1.sp,
              )
            }
          }

          Surface(
            shape = RoundedCornerShape(999.dp),
            color = NavyAccent.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, NavyBorder),
          ) {
            Text(
              text = "STAGE 1",
              style = MaterialTheme.typography.labelSmall,
              color = TextSecondary,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
          }
        }

        // Hero Card
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(24.dp),
          color = StudioSurface,
          border = BorderStroke(1.dp, HighlightBlue.copy(alpha = 0.25f)),
          tonalElevation = 4.dp,
        ) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .background(
                  Brush.verticalGradient(
                    colors = listOf(Color(0xFF131C2E), Color(0xFF0B101B))
                  )
                )
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = NavyAccent,
              border = BorderStroke(1.dp, NavyBorder),
            ) {
              Text(
                text = "MOBILE VIDEO STUDIO",
                style = MaterialTheme.typography.labelSmall,
                color = HighlightBlue,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              )
            }

            Text(
              text = "Craft sharp edits right on your device.",
              style = MaterialTheme.typography.headlineLarge,
              color = TextPrimary,
            )

            Text(
              text =
                "Import multiple MP4, MOV, or WebM clips, scrub frame-by-frame on a zoomable timeline, and preview seamless sequential playback.",
              style = MaterialTheme.typography.bodyLarge,
              color = TextSecondary,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Button(
              onClick = onNewProject,
              modifier = Modifier.fillMaxWidth().height(60.dp).testTag("new_project_button"),
              shape = RoundedCornerShape(18.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = NavyAccentBright,
                  contentColor = TextPrimary,
                ),
              border = BorderStroke(1.dp, NavyBorder),
            ) {
              Box(
                modifier =
                  Modifier.size(32.dp)
                    .clip(CircleShape)
                    .background(HighlightBlue.copy(alpha = 0.22f))
                    .border(1.dp, HighlightBlue.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Filled.Add,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(20.dp),
                )
              }
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = "New Project",
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                fontWeight = FontWeight.Bold,
              )
            }

            if (clipCount > 0) {
              OutlinedButton(
                onClick = onResumeProject,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("resume_project_button"),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, SubtleBorder),
                colors =
                  ButtonDefaults.outlinedButtonColors(
                    containerColor = StudioPanel,
                    contentColor = TextPrimary,
                  ),
              ) {
                Icon(
                  imageVector = Icons.Filled.PlayArrow,
                  contentDescription = null,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "Continue Project ($clipCount clip${if (clipCount == 1) "" else "s"})",
                  style = MaterialTheme.typography.labelLarge,
                )
              }
            }
          }
        }

        // Foundation Features Row
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          FoundationCard(
            icon = Icons.Filled.VideoLibrary,
            title = "Multi-Clip Import",
            description = "Pick MP4, MOV, and WebM videos directly from your device.",
            modifier = Modifier.weight(1f),
          )
          FoundationCard(
            icon = Icons.Filled.Tune,
            title = "Pinch-Zoom Timeline",
            description = "Scroll under the center playhead and pinch to inspect clips.",
            modifier = Modifier.weight(1f),
          )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
          text = "VSE Video Editor • VSE DEVELOPER",
          style = MaterialTheme.typography.bodyMedium,
          color = TextMuted,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  }
}

@Composable
private fun FoundationCard(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  description: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(18.dp),
    color = StudioSurface,
    border = BorderStroke(1.dp, SubtleBorder),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier =
          Modifier.size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(NavyAccent)
            .border(1.dp, NavyBorder, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = HighlightBlue,
          modifier = Modifier.size(22.dp),
        )
      }
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = TextPrimary,
      )
      Text(
        text = description,
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary,
      )
    }
  }
}
