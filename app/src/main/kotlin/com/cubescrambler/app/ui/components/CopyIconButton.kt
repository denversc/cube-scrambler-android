package com.cubescrambler.app.ui.components

import android.content.ClipData
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.cubescrambler.app.ui.theme.CopyFeedbackDefaults
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Text exposed by a destination for the shared top-bar copy action, with a feedback reset key. */
data class CopyPayload(
  val text: String,
  val resetKey: Any,
)

/**
 * Icon button that copies [text] to the system clipboard and shows temporary checkmark feedback,
 * resetting automatically when [resetKey] or [text] changes.
 */
@Composable
fun CopyIconButton(
  text: String,
  resetKey: Any,
  clipLabel: String,
  copyContentDescription: String,
  copiedContentDescription: String,
  isDarkTheme: Boolean,
  testTag: String,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
) {
  val clipboard = LocalClipboard.current
  val coroutineScope = rememberCoroutineScope()
  var copyTrigger by remember(resetKey, text) { mutableIntStateOf(0) }
  val copied = copyTrigger > 0

  LaunchedEffect(copyTrigger, resetKey, text) {
    if (copyTrigger > 0) {
      delay(CopyFeedbackDefaults.DURATION_MILLIS)
      copyTrigger = 0
    }
  }

  val copiedTint =
    if (isDarkTheme) CopyFeedbackDefaults.DarkTint else CopyFeedbackDefaults.LightTint
  val copiedBackground =
    if (isDarkTheme) CopyFeedbackDefaults.DarkBackground else CopyFeedbackDefaults.LightBackground

  IconButton(
    onClick = {
      coroutineScope.launch {
        clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(clipLabel, text)))
        copyTrigger++
      }
    },
    enabled = enabled,
    modifier =
      modifier
        .size(48.dp)
        .semantics {
          contentDescription = if (copied) copiedContentDescription else copyContentDescription
        }
        .testTag(testTag),
  ) {
    AnimatedContent(
      targetState = copied,
      transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.8f)) togetherWith fadeOut() },
      label = "${testTag}_feedback",
    ) { isCopied ->
      if (isCopied) {
        Box(
          modifier = Modifier.size(32.dp).clip(CircleShape).background(copiedBackground),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = copiedTint,
            modifier = Modifier.size(20.dp),
          )
        }
      } else {
        Icon(
          imageVector = Icons.Rounded.ContentCopy,
          contentDescription = null,
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}
