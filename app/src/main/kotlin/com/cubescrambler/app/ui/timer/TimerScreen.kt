package com.cubescrambler.app.ui.timer

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cubescrambler.app.R
import com.cubescrambler.app.data.TimerLayout
import com.cubescrambler.app.data.TimerRotation
import com.cubescrambler.app.ui.components.CopyPayload
import kotlinx.coroutines.flow.StateFlow

/** Test tags exposed by the Timer screen and its subcomponents. */
object TimerTestTags {
  const val ROOT: String = "timer_root"
  const val DECK: String = "timer_deck"
  const val LEDS: String = "timer_leds"
  const val LED_HOLDING: String = "timer_led_holding"
  const val LED_ARMED: String = "timer_led_armed"
  const val LED_RUNNING: String = "timer_led_running"
  const val DIGITS: String = "timer_digits"
  const val HIDDEN_STOPWATCH: String = "timer_hidden_stopwatch"
  const val COPY_BUTTON: String = "timer_copy_button"
  const val LEFT_PAD: String = "timer_left_pad"
  const val RIGHT_PAD: String = "timer_right_pad"
  const val MINIMAL_SURFACE: String = "timer_minimal_surface"
  const val MINIMAL_HINT: String = "timer_minimal_hint"
  const val FULLSCREEN_BUTTON: String = "timer_fullscreen_button"
  const val EXIT_FULLSCREEN_BUTTON: String = "timer_exit_fullscreen_button"
}

private const val PORTRAIT_DISPLAY_WEIGHT = 0.45f
private const val PORTRAIT_PADS_WEIGHT = 0.55f
private const val WIDE_PAD_WEIGHT = 0.28f
private const val WIDE_DISPLAY_WEIGHT = 0.44f

private val StageOuterPadding = 12.dp
private val DeckElementGap = 12.dp
private val ExitFullscreenButtonSize = 48.dp

/** Stateful Solve Timer destination wired to [TimerViewModel]. */
@Composable
fun TimerScreen(
  viewModel: TimerViewModel,
  isDarkTheme: Boolean,
  isFullscreen: Boolean,
  onExitFullscreen: () -> Unit,
  onChromeHiddenChanged: (Boolean) -> Unit,
  onCopyPayloadChanged: (CopyPayload?) -> Unit,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val view = LocalView.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val currentOnChromeHiddenChanged by rememberUpdatedState(onChromeHiddenChanged)
  val currentOnCopyPayloadChanged by rememberUpdatedState(onCopyPayloadChanged)

  LaunchedEffect(uiState.isChromeHidden) {
    currentOnChromeHiddenChanged(uiState.isChromeHidden)
  }

  LaunchedEffect(uiState.stoppedDisplayText, uiState.solveId) {
    val stopped = uiState.stoppedDisplayText
    currentOnCopyPayloadChanged(
      if (stopped != null) CopyPayload(text = stopped, resetKey = uiState.solveId) else null,
    )
  }

  DisposableEffect(Unit) { onDispose { currentOnChromeHiddenChanged(false) } }

  DisposableEffect(uiState.keepScreenOn, view) {
    val previousKeepScreenOn = view.keepScreenOn
    if (uiState.keepScreenOn) {
      view.keepScreenOn = true
    }
    onDispose { view.keepScreenOn = previousKeepScreenOn }
  }

  LaunchedEffect(viewModel, view) {
    viewModel.hapticEvents.collect { event ->
      val feedbackConstant =
        when (event) {
          TimerHapticEvent.ARMED -> HapticFeedbackConstants.CONFIRM
          TimerHapticEvent.STARTED -> HapticFeedbackConstants.CLOCK_TICK
          TimerHapticEvent.STOPPED -> HapticFeedbackConstants.CONFIRM
        }
      view.performHapticFeedback(feedbackConstant)
    }
  }

  LaunchedEffect(uiState.phase, uiState.isTimeHidden, viewModel) {
    if (uiState.phase == TimerPhase.RUNNING && !uiState.isTimeHidden) {
      while (true) {
        withFrameNanos { viewModel.onFrameTick() }
      }
    }
  }

  DisposableEffect(lifecycleOwner, viewModel) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_PAUSE) {
        viewModel.onLifecyclePause()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  TimerScreenContent(
    uiState = uiState,
    displayTextFlow = viewModel.displayText,
    isDarkTheme = isDarkTheme,
    isFullscreen = isFullscreen,
    onExitFullscreen = onExitFullscreen,
    onPadPointerDown = viewModel::onPadPointerDown,
    onPadPointerUp = viewModel::onPadPointerUp,
    onPadPointerCancel = viewModel::onPadPointerCancel,
    onDeckPointerDown = viewModel::onDeckPointerDown,
    onDeckPointerUp = viewModel::onDeckPointerUp,
    onDeckPointerCancel = viewModel::onDeckPointerCancel,
    modifier = modifier,
  )
}

/**
 * Stateless Solve Timer screen content supporting `Pads` and `Minimal` layouts and deck rotation.
 */
@Composable
fun TimerScreenContent(
  uiState: TimerUiState,
  displayTextFlow: StateFlow<String>,
  isDarkTheme: Boolean,
  isFullscreen: Boolean,
  onExitFullscreen: () -> Unit,
  onPadPointerDown: (TimerPad, Long) -> Unit,
  onPadPointerUp: (TimerPad, Long) -> Unit,
  onPadPointerCancel: (TimerPad, Long) -> Unit,
  onDeckPointerDown: (Long) -> Unit,
  onDeckPointerUp: (Long) -> Unit,
  onDeckPointerCancel: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(enabled = isFullscreen, onBack = onExitFullscreen)

  Box(modifier = modifier.fillMaxSize().testTag(TimerTestTags.ROOT)) {
    RotatedDeckContainer(
      rotation = uiState.rotation,
      modifier =
        Modifier.fillMaxSize()
          .displayCutoutPadding()
          .padding(StageOuterPadding)
          .testTag(TimerTestTags.DECK),
    ) {
      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth > maxHeight
        when (uiState.layout) {
          TimerLayout.PADS ->
            if (isWide) {
              WidePadsDeck(
                uiState = uiState,
                displayTextFlow = displayTextFlow,
                isDarkTheme = isDarkTheme,
                onPadPointerDown = onPadPointerDown,
                onPadPointerUp = onPadPointerUp,
                onPadPointerCancel = onPadPointerCancel,
              )
            } else {
              PortraitPadsDeck(
                uiState = uiState,
                displayTextFlow = displayTextFlow,
                isDarkTheme = isDarkTheme,
                onPadPointerDown = onPadPointerDown,
                onPadPointerUp = onPadPointerUp,
                onPadPointerCancel = onPadPointerCancel,
              )
            }
          TimerLayout.MINIMAL ->
            MinimalDeck(
              uiState = uiState,
              displayTextFlow = displayTextFlow,
              isDarkTheme = isDarkTheme,
              onDeckPointerDown = onDeckPointerDown,
              onDeckPointerUp = onDeckPointerUp,
              onDeckPointerCancel = onDeckPointerCancel,
            )
        }
      }
    }

    if (isFullscreen && !uiState.isChromeHidden) {
      FilledTonalIconButton(
        onClick = onExitFullscreen,
        modifier =
          Modifier.align(Alignment.TopEnd)
            .windowInsetsPadding(WindowInsets.displayCutout.union(WindowInsets.statusBars))
            .padding(StageOuterPadding)
            .size(ExitFullscreenButtonSize)
            .testTag(TimerTestTags.EXIT_FULLSCREEN_BUTTON),
      ) {
        Icon(
          imageVector = Icons.Rounded.FullscreenExit,
          contentDescription = stringResource(R.string.timer_exit_fullscreen_cd),
        )
      }
    }
  }
}

/**
 * Rotates [content] clockwise by [rotation] without clipping. For `90°` and `270°`, width and
 * height measurement constraints are swapped so descendants measure against the rotated dimensions.
 */
@Composable
internal fun RotatedDeckContainer(
  rotation: TimerRotation,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val isQuarterTurn = rotation == TimerRotation.DEG_90 || rotation == TimerRotation.DEG_270
  Box(
    modifier =
      modifier.layout { measurable, constraints ->
        val childConstraints =
          if (isQuarterTurn) {
            Constraints(
              minWidth = constraints.minHeight,
              maxWidth = constraints.maxHeight,
              minHeight = constraints.minWidth,
              maxHeight = constraints.maxWidth,
            )
          } else {
            constraints
          }
        val placeable = measurable.measure(childConstraints)
        val layoutWidth =
          if (isQuarterTurn) {
            placeable.height.coerceIn(constraints.minWidth, constraints.maxWidth)
          } else {
            placeable.width.coerceIn(constraints.minWidth, constraints.maxWidth)
          }
        val layoutHeight =
          if (isQuarterTurn) {
            placeable.width.coerceIn(constraints.minHeight, constraints.maxHeight)
          } else {
            placeable.height.coerceIn(constraints.minHeight, constraints.maxHeight)
          }
        layout(layoutWidth, layoutHeight) {
          placeable.placeWithLayer(
            x = (layoutWidth - placeable.width) / 2,
            y = (layoutHeight - placeable.height) / 2,
          ) {
            rotationZ = rotation.degrees.toFloat()
          }
        }
      },
  ) {
    content()
  }
}

@Composable
private fun BoundTimerPad(
  pad: TimerPad,
  uiState: TimerUiState,
  isDarkTheme: Boolean,
  onPadPointerDown: (TimerPad, Long) -> Unit,
  onPadPointerUp: (TimerPad, Long) -> Unit,
  onPadPointerCancel: (TimerPad, Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val isPressed =
    when (pad) {
      TimerPad.LEFT -> uiState.isLeftPadPressed
      TimerPad.RIGHT -> uiState.isRightPadPressed
    }
  TimerPadSurface(
    pad = pad,
    isPressed = isPressed,
    phase = uiState.phase,
    isDarkTheme = isDarkTheme,
    onPointerDown = { pointerId -> onPadPointerDown(pad, pointerId) },
    onPointerUp = { pointerId -> onPadPointerUp(pad, pointerId) },
    onPointerCancel = { pointerId -> onPadPointerCancel(pad, pointerId) },
    modifier = modifier,
  )
}

@Composable
private fun PortraitPadsDeck(
  uiState: TimerUiState,
  displayTextFlow: StateFlow<String>,
  isDarkTheme: Boolean,
  onPadPointerDown: (TimerPad, Long) -> Unit,
  onPadPointerUp: (TimerPad, Long) -> Unit,
  onPadPointerCancel: (TimerPad, Long) -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxSize(),
    verticalArrangement = Arrangement.spacedBy(DeckElementGap),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    TimerCenterDisplay(
      uiState = uiState,
      displayTextFlow = displayTextFlow,
      isDarkTheme = isDarkTheme,
      showMinimalHint = false,
      modifier = Modifier.weight(PORTRAIT_DISPLAY_WEIGHT).fillMaxWidth().padding(horizontal = 8.dp),
    )
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
      Row(
        modifier = Modifier.weight(PORTRAIT_PADS_WEIGHT).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(DeckElementGap),
      ) {
        BoundTimerPad(
          pad = TimerPad.LEFT,
          uiState = uiState,
          isDarkTheme = isDarkTheme,
          onPadPointerDown = onPadPointerDown,
          onPadPointerUp = onPadPointerUp,
          onPadPointerCancel = onPadPointerCancel,
          modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        BoundTimerPad(
          pad = TimerPad.RIGHT,
          uiState = uiState,
          isDarkTheme = isDarkTheme,
          onPadPointerDown = onPadPointerDown,
          onPadPointerUp = onPadPointerUp,
          onPadPointerCancel = onPadPointerCancel,
          modifier = Modifier.weight(1f).fillMaxHeight(),
        )
      }
    }
  }
}

@Composable
private fun WidePadsDeck(
  uiState: TimerUiState,
  displayTextFlow: StateFlow<String>,
  isDarkTheme: Boolean,
  onPadPointerDown: (TimerPad, Long) -> Unit,
  onPadPointerUp: (TimerPad, Long) -> Unit,
  onPadPointerCancel: (TimerPad, Long) -> Unit,
) {
  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Row(
      modifier = Modifier.fillMaxSize(),
      horizontalArrangement = Arrangement.spacedBy(DeckElementGap),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      BoundTimerPad(
        pad = TimerPad.LEFT,
        uiState = uiState,
        isDarkTheme = isDarkTheme,
        onPadPointerDown = onPadPointerDown,
        onPadPointerUp = onPadPointerUp,
        onPadPointerCancel = onPadPointerCancel,
        modifier = Modifier.weight(WIDE_PAD_WEIGHT).fillMaxHeight(),
      )
      TimerCenterDisplay(
        uiState = uiState,
        displayTextFlow = displayTextFlow,
        isDarkTheme = isDarkTheme,
        showMinimalHint = false,
        modifier = Modifier.weight(WIDE_DISPLAY_WEIGHT).fillMaxHeight().padding(horizontal = 4.dp),
      )
      BoundTimerPad(
        pad = TimerPad.RIGHT,
        uiState = uiState,
        isDarkTheme = isDarkTheme,
        onPadPointerDown = onPadPointerDown,
        onPadPointerUp = onPadPointerUp,
        onPadPointerCancel = onPadPointerCancel,
        modifier = Modifier.weight(WIDE_PAD_WEIGHT).fillMaxHeight(),
      )
    }
  }
}

@Composable
private fun MinimalDeck(
  uiState: TimerUiState,
  displayTextFlow: StateFlow<String>,
  isDarkTheme: Boolean,
  onDeckPointerDown: (Long) -> Unit,
  onDeckPointerUp: (Long) -> Unit,
  onDeckPointerCancel: (Long) -> Unit,
) {
  val surfaceDescription = stringResource(R.string.timer_minimal_surface_cd)
  val currentOnDown = rememberUpdatedState(onDeckPointerDown)
  val currentOnUp = rememberUpdatedState(onDeckPointerUp)
  val currentOnCancel = rememberUpdatedState(onDeckPointerCancel)
  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .multiTouchSurface(
            key = TimerLayout.MINIMAL,
            onPointerDown = currentOnDown,
            onPointerUp = currentOnUp,
            onPointerCancel = currentOnCancel,
          )
          .semantics { contentDescription = surfaceDescription }
          .testTag(TimerTestTags.MINIMAL_SURFACE),
    )
    // Placed as a sibling above the touch canvas so touches on LEDs, digits, and hint fall through.
    TimerCenterDisplay(
      uiState = uiState,
      displayTextFlow = displayTextFlow,
      isDarkTheme = isDarkTheme,
      showMinimalHint = uiState.phase == TimerPhase.IDLE,
      modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
    )
  }
}
