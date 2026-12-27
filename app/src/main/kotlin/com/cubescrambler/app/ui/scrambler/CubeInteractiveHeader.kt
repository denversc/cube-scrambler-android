package com.cubescrambler.app.ui.scrambler

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.math.sqrt

internal val CUBE_HEADER_RESET_BUTTON_SIZE: Dp = 32.dp
internal val CUBE_HEADER_STACKED_GAP: Dp = 4.dp
internal val CUBE_HEADER_OVERLAY_TOP_PADDING: Dp = 4.dp
internal val CUBE_HEADER_OVERLAY_GAP: Dp = 6.dp
internal val CUBE_HEADER_DEFAULT_STACKED_HEIGHT: Dp = 40.dp

/**
 * Returns `true` when the top-start hint label and top-end reset button fit beside a centered
 * circular cube viewport of [canvasDiameter] without overlapping its bounding circle.
 */
internal fun hasCircularOverlayClearance(
  availableWidth: Dp,
  canvasDiameter: Dp,
  hintWidth: Dp,
  hintHeight: Dp,
  resetButtonSize: Dp = CUBE_HEADER_RESET_BUTTON_SIZE,
  overlayTopPadding: Dp = CUBE_HEADER_OVERLAY_TOP_PADDING,
  overlayGap: Dp = CUBE_HEADER_OVERLAY_GAP,
): Boolean {
  val halfWidth = availableWidth.value / 2f
  val radius = canvasDiameter.value / 2f
  if (halfWidth <= 0f || radius <= 0f) return false

  fun clearanceAtY(y: Float): Float {
    if (y >= radius) return halfWidth - radius
    val dy = radius - y
    val chordHalf = sqrt((radius * radius - dy * dy).coerceAtLeast(0f))
    return halfWidth - chordHalf
  }

  val rowHeight = maxOf(resetButtonSize.value, hintHeight.value)
  val hintBottom = overlayTopPadding.value + (rowHeight + hintHeight.value) / 2f
  val resetBottom = overlayTopPadding.value + rowHeight
  return hintWidth.value + overlayGap.value <= clearanceAtY(hintBottom) &&
    resetButtonSize.value + overlayGap.value <= clearanceAtY(resetBottom)
}

/**
 * Returns `true` when the top-start hint label and top-end reset button fit beside a centered
 * square cube viewport of [canvasSize] without overlapping its edges.
 */
internal fun hasSquareOverlayClearance(
  availableWidth: Dp,
  canvasSize: Dp,
  hintWidth: Dp,
  resetButtonSize: Dp = CUBE_HEADER_RESET_BUTTON_SIZE,
  overlayGap: Dp = CUBE_HEADER_OVERLAY_GAP,
): Boolean {
  val sideSpace = (availableWidth.value - canvasSize.value) / 2f
  return hintWidth.value + overlayGap.value <= sideSpace &&
    resetButtonSize.value + overlayGap.value <= sideSpace
}

/** Measures the single-line [DpSize] of [hintText] rendered with [style]. */
@Composable
internal fun rememberMeasuredHintSize(hintText: String, style: TextStyle): DpSize {
  val textMeasurer = rememberTextMeasurer()
  val density = LocalDensity.current
  return remember(hintText, style, density) {
    val size = textMeasurer.measure(text = hintText, style = style, maxLines = 1).size
    with(density) { DpSize(size.width.toDp(), size.height.toDp()) }
  }
}

/**
 * Lays out an interactive cube's hint label and reset button either overlaid in the top corners of
 * [content] (when [overlayHeader] is `true`, saving vertical space) or stacked cleanly above it.
 */
@Composable
internal fun CubeInteractiveHeaderLayout(
  hintText: String,
  hintStyle: TextStyle,
  resetContentDescription: String,
  resetEnabled: Boolean,
  resetTestTag: String,
  onResetClick: () -> Unit,
  overlayHeader: Boolean,
  modifier: Modifier = Modifier,
  overlayTopPadding: Dp = CUBE_HEADER_OVERLAY_TOP_PADDING,
  hintHeight: Dp = 0.dp,
  extraAction: (@Composable () -> Unit)? = null,
  content: @Composable () -> Unit,
) {
  val headerRow: @Composable (Modifier) -> Unit = { rowModifier ->
    Row(
      modifier = rowModifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = hintText,
        style = hintStyle,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
      )
      Row(verticalAlignment = Alignment.CenterVertically) {
        extraAction?.invoke()
        IconButton(
          onClick = onResetClick,
          enabled = resetEnabled,
          modifier = Modifier.size(CUBE_HEADER_RESET_BUTTON_SIZE).testTag(resetTestTag),
        ) {
          Icon(
            imageVector = Icons.Rounded.RestartAlt,
            contentDescription = resetContentDescription,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }

  if (overlayHeader) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
      content()
      headerRow(Modifier.align(Alignment.TopCenter).padding(top = overlayTopPadding))
    }
  } else {
    val stackedTopPadding =
      overlayTopPadding + maxOf(CUBE_HEADER_RESET_BUTTON_SIZE, hintHeight) + CUBE_HEADER_STACKED_GAP
    Box(modifier = modifier.fillMaxWidth()) {
      headerRow(Modifier.align(Alignment.TopCenter).padding(top = overlayTopPadding))
      Box(
        modifier = Modifier.fillMaxWidth().padding(top = stackedTopPadding).align(Alignment.Center),
        contentAlignment = Alignment.Center,
      ) {
        content()
      }
    }
  }
}
