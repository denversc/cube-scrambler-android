package com.cubescrambler.app.ui.timer

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cubescrambler.app.R
import kotlinx.coroutines.CancellationException

private val PadShape = RoundedCornerShape(24.dp)
private const val PAD_PRESSED_SCALE = 0.98f

/**
 * Tracks independent multi-touch pointers via [pointerInput] / `awaitPointerEventScope`.
 *
 * Consumes unconsumed downs/ups that belong to this surface, routes consumed ups (e.g.
 * `ACTION_CANCEL` or stolen gestures) and disappearing pointers to [onPointerCancel], and cancels
 * all still-active pointers if the input coroutine is cancelled (e.g. disposal or [key] change).
 */
internal fun Modifier.multiTouchSurface(
  key: Any?,
  onPointerDown: State<(Long) -> Unit>,
  onPointerUp: State<(Long) -> Unit>,
  onPointerCancel: State<(Long) -> Unit>,
): Modifier =
  pointerInput(key) {
    val activePointerIds = mutableSetOf<Long>()
    try {
      awaitPointerEventScope {
        while (true) {
          val event = awaitPointerEvent(pass = PointerEventPass.Main)
          for (change in event.changes) {
            val id = change.id.value
            when {
              change.changedToDown() -> {
                if (activePointerIds.add(id)) {
                  change.consume()
                  onPointerDown.value(id)
                }
              }
              change.changedToUp() -> {
                if (activePointerIds.remove(id)) {
                  change.consume()
                  onPointerUp.value(id)
                }
              }
              change.changedToUpIgnoreConsumed() -> {
                if (activePointerIds.remove(id)) {
                  onPointerCancel.value(id)
                }
              }
              change.pressed && id in activePointerIds && change.isConsumed -> {
                activePointerIds.remove(id)
                onPointerCancel.value(id)
              }
            }
          }

          val isTouchEvent =
            event.type == PointerEventType.Press ||
              event.type == PointerEventType.Release ||
              (event.type == PointerEventType.Move &&
                event.changes.any { it.pressed || it.previousPressed })
          if (isTouchEvent && activePointerIds.isNotEmpty()) {
            val iterator = activePointerIds.iterator()
            while (iterator.hasNext()) {
              val id = iterator.next()
              if (event.changes.none { it.id.value == id }) {
                iterator.remove()
                onPointerCancel.value(id)
              }
            }
          }
        }
      }
    } catch (e: CancellationException) {
      val remaining = activePointerIds.toList()
      activePointerIds.clear()
      for (id in remaining) {
        onPointerCancel.value(id)
      }
      throw e
    }
  }

private data class PadVisualStyle(
  val fill: Color,
  val borderColor: Color,
  val borderWidth: Dp,
  val labelColor: Color,
)

/** Tactile Left or Right hand pad surface with independent multi-touch pointer tracking. */
@Composable
internal fun TimerPadSurface(
  pad: TimerPad,
  isPressed: Boolean,
  phase: TimerPhase,
  isDarkTheme: Boolean,
  onPointerDown: (Long) -> Unit,
  onPointerUp: (Long) -> Unit,
  onPointerCancel: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val style = resolvePadVisualStyle(isPressed = isPressed, phase = phase, isDarkTheme = isDarkTheme)
  val scale by
    animateFloatAsState(
      targetValue = if (isPressed) PAD_PRESSED_SCALE else 1f,
      animationSpec = spring(stiffness = Spring.StiffnessHigh),
      label = "timer_pad_scale",
    )

  val label =
    stringResource(
      when (pad) {
        TimerPad.LEFT -> R.string.timer_pad_left_label
        TimerPad.RIGHT -> R.string.timer_pad_right_label
      },
    )
  val padDescription =
    stringResource(
      when (pad) {
        TimerPad.LEFT -> R.string.timer_pad_left_cd
        TimerPad.RIGHT -> R.string.timer_pad_right_cd
      },
    )
  val padState =
    stringResource(
      if (isPressed) R.string.timer_pad_state_pressed else R.string.timer_pad_state_released,
    )
  val tag =
    when (pad) {
      TimerPad.LEFT -> TimerTestTags.LEFT_PAD
      TimerPad.RIGHT -> TimerTestTags.RIGHT_PAD
    }
  val currentOnDown = rememberUpdatedState(onPointerDown)
  val currentOnUp = rememberUpdatedState(onPointerUp)
  val currentOnCancel = rememberUpdatedState(onPointerCancel)

  Box(
    modifier =
      modifier
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .clip(PadShape)
        .background(style.fill)
        .border(style.borderWidth, style.borderColor, PadShape)
        .multiTouchSurface(
          key = pad,
          onPointerDown = currentOnDown,
          onPointerUp = currentOnUp,
          onPointerCancel = currentOnCancel,
        )
        .semantics(mergeDescendants = true) {
          contentDescription = padDescription
          stateDescription = padState
        }
        .testTag(tag),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style =
        MaterialTheme.typography.labelLarge.copy(
          fontWeight = FontWeight.SemiBold,
          letterSpacing = 1.6.sp,
        ),
      color = style.labelColor,
      maxLines = 1,
      softWrap = false,
    )
  }
}

@Composable
private fun resolvePadVisualStyle(
  isPressed: Boolean,
  phase: TimerPhase,
  isDarkTheme: Boolean,
): PadVisualStyle {
  val colorScheme = MaterialTheme.colorScheme
  if (isPressed && phase == TimerPhase.HOLDING) {
    val red = timerHoldingColor(isDarkTheme)
    return PadVisualStyle(
      fill = red.copy(alpha = if (isDarkTheme) 0.18f else 0.11f),
      borderColor = red,
      borderWidth = 2.5.dp,
      labelColor = red,
    )
  }
  if (isPressed && phase == TimerPhase.ARMED) {
    val amber = timerArmedColor(isDarkTheme)
    return PadVisualStyle(
      fill = amber.copy(alpha = if (isDarkTheme) 0.20f else 0.13f),
      borderColor = amber,
      borderWidth = 2.5.dp,
      labelColor = amber,
    )
  }
  if (isPressed) {
    return PadVisualStyle(
      fill = colorScheme.primaryContainer.copy(alpha = if (isDarkTheme) 0.50f else 0.60f),
      borderColor = colorScheme.primary,
      borderWidth = 2.dp,
      labelColor = colorScheme.onPrimaryContainer,
    )
  }
  return PadVisualStyle(
    fill =
      if (isDarkTheme) {
        colorScheme.surfaceContainer
      } else {
        colorScheme.surfaceContainerLow
      },
    borderColor = colorScheme.outlineVariant,
    borderWidth = 1.5.dp,
    labelColor = colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
  )
}
