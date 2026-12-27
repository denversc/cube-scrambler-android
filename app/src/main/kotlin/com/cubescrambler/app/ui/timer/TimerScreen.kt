package com.cubescrambler.app.ui.timer

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cubescrambler.app.R
import com.cubescrambler.app.data.TimerLayout
import com.cubescrambler.app.data.TimerRotation
import com.cubescrambler.app.data.TimerStartMode
import com.cubescrambler.app.ui.components.CopyPayload
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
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

private const val MIN_DIGIT_FONT_SIZE_SP = 12f
private const val MAX_DIGIT_FONT_SIZE_SP = 112f
private const val FONT_SEARCH_ITERATIONS = 12
private const val TEXT_MEASURER_CACHE_SIZE = 16
private const val STOPWATCH_SWEEP_DURATION_MS = 12_000
private const val STOPWATCH_TICK_COUNT = 12
private const val PORTRAIT_DISPLAY_WEIGHT = 0.45f
private const val PORTRAIT_PADS_WEIGHT = 0.55f
private const val WIDE_PAD_WEIGHT = 0.28f
private const val WIDE_DISPLAY_WEIGHT = 0.44f

private val StageOuterPadding = 12.dp
private val DeckElementGap = 12.dp
private val CenterDisplayGap = 16.dp
private val MinimalHintSlotHeight = 48.dp
private val ExitFullscreenButtonSize = 48.dp
private val MinStopwatchSize = 40.dp
private val MaxStopwatchSize = 128.dp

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
        TimerPadSurface(
          pad = TimerPad.LEFT,
          isPressed = uiState.isLeftPadPressed,
          phase = uiState.phase,
          isDarkTheme = isDarkTheme,
          onPointerDown = { pointerId -> onPadPointerDown(TimerPad.LEFT, pointerId) },
          onPointerUp = { pointerId -> onPadPointerUp(TimerPad.LEFT, pointerId) },
          onPointerCancel = { pointerId -> onPadPointerCancel(TimerPad.LEFT, pointerId) },
          modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        TimerPadSurface(
          pad = TimerPad.RIGHT,
          isPressed = uiState.isRightPadPressed,
          phase = uiState.phase,
          isDarkTheme = isDarkTheme,
          onPointerDown = { pointerId -> onPadPointerDown(TimerPad.RIGHT, pointerId) },
          onPointerUp = { pointerId -> onPadPointerUp(TimerPad.RIGHT, pointerId) },
          onPointerCancel = { pointerId -> onPadPointerCancel(TimerPad.RIGHT, pointerId) },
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
      TimerPadSurface(
        pad = TimerPad.LEFT,
        isPressed = uiState.isLeftPadPressed,
        phase = uiState.phase,
        isDarkTheme = isDarkTheme,
        onPointerDown = { pointerId -> onPadPointerDown(TimerPad.LEFT, pointerId) },
        onPointerUp = { pointerId -> onPadPointerUp(TimerPad.LEFT, pointerId) },
        onPointerCancel = { pointerId -> onPadPointerCancel(TimerPad.LEFT, pointerId) },
        modifier = Modifier.weight(WIDE_PAD_WEIGHT).fillMaxHeight(),
      )
      TimerCenterDisplay(
        uiState = uiState,
        displayTextFlow = displayTextFlow,
        isDarkTheme = isDarkTheme,
        showMinimalHint = false,
        modifier = Modifier.weight(WIDE_DISPLAY_WEIGHT).fillMaxHeight().padding(horizontal = 4.dp),
      )
      TimerPadSurface(
        pad = TimerPad.RIGHT,
        isPressed = uiState.isRightPadPressed,
        phase = uiState.phase,
        isDarkTheme = isDarkTheme,
        onPointerDown = { pointerId -> onPadPointerDown(TimerPad.RIGHT, pointerId) },
        onPointerUp = { pointerId -> onPadPointerUp(TimerPad.RIGHT, pointerId) },
        onPointerCancel = { pointerId -> onPadPointerCancel(TimerPad.RIGHT, pointerId) },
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

@Composable
private fun TimerCenterDisplay(
  uiState: TimerUiState,
  displayTextFlow: StateFlow<String>,
  isDarkTheme: Boolean,
  showMinimalHint: Boolean,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(CenterDisplayGap, Alignment.CenterVertically),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    TimerLeds(phase = uiState.phase, isDarkTheme = isDarkTheme)

    LiveTimerDigits(
      displayTextFlow = displayTextFlow,
      isTimeHidden = uiState.isTimeHidden,
      modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
    )

    if (uiState.layout == TimerLayout.MINIMAL) {
      Box(
        modifier = Modifier.height(MinimalHintSlotHeight),
        contentAlignment = Alignment.Center,
      ) {
        if (showMinimalHint) {
          Text(
            text =
              stringResource(
                when (uiState.startMode) {
                  TimerStartMode.HOLD -> R.string.timer_hint_hold
                  TimerStartMode.INSTANT -> R.string.timer_hint_tap
                },
              ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag(TimerTestTags.MINIMAL_HINT),
          )
        }
      }
    }
  }
}

@Composable
private fun LiveTimerDigits(
  displayTextFlow: StateFlow<String>,
  isTimeHidden: Boolean,
  modifier: Modifier = Modifier,
) {
  val displayText by displayTextFlow.collectAsStateWithLifecycle()
  AutoSizeTimerDigits(
    displayText = displayText,
    isTimeHidden = isTimeHidden,
    modifier = modifier,
  )
}

@Composable
private fun AutoSizeTimerDigits(
  displayText: String,
  isTimeHidden: Boolean,
  modifier: Modifier = Modifier,
) {
  val textMeasurer = rememberTextMeasurer(cacheSize = TEXT_MEASURER_CACHE_SIZE)
  val density = LocalDensity.current
  val digitColor =
    if (isTimeHidden) {
      MaterialTheme.colorScheme.onSurfaceVariant
    } else {
      MaterialTheme.colorScheme.onSurface
    }
  // Normalize digits to '0' so tabular monospace measurements stay cached and jitter-free.
  val measureTemplate =
    remember(displayText) {
      buildString(displayText.length) {
        for (ch in displayText) {
          append(if (ch.isDigit()) '0' else ch)
        }
      }
    }

  BoxWithConstraints(
    modifier = modifier,
    contentAlignment = Alignment.Center,
  ) {
    val maxWidthPx = constraints.maxWidth
    val maxHeightPx = if (constraints.hasBoundedHeight) constraints.maxHeight else Int.MAX_VALUE

    val fittedFontSizeSp =
      remember(measureTemplate, maxWidthPx, maxHeightPx, textMeasurer, density) {
        fun fits(fontSizeSp: Float): Boolean {
          val measured =
            textMeasurer
              .measure(
                text = measureTemplate,
                style =
                  TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = fontSizeSp.sp,
                    fontFeatureSettings = "tnum",
                  ),
                maxLines = 1,
                softWrap = false,
                layoutDirection = LayoutDirection.Ltr,
              )
              .size
          return measured.width <= maxWidthPx && measured.height <= maxHeightPx
        }

        if (maxWidthPx <= 0 || maxHeightPx <= 0) {
          MIN_DIGIT_FONT_SIZE_SP
        } else if (fits(MAX_DIGIT_FONT_SIZE_SP)) {
          MAX_DIGIT_FONT_SIZE_SP
        } else {
          var low = MIN_DIGIT_FONT_SIZE_SP
          var high = MAX_DIGIT_FONT_SIZE_SP
          repeat(FONT_SEARCH_ITERATIONS) {
            val mid = (low + high) / 2f
            if (fits(mid)) {
              low = mid
            } else {
              high = mid
            }
          }
          low
        }
      }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
      val digitsStyle =
        TextStyle(
          fontFamily = FontFamily.Monospace,
          fontWeight = FontWeight.Bold,
          fontSize = fittedFontSizeSp.sp,
          fontFeatureSettings = "tnum",
          color = digitColor,
        )
      if (isTimeHidden) {
        val stopwatchSize =
          remember(
            measureTemplate,
            fittedFontSizeSp,
            maxWidthPx,
            maxHeightPx,
            textMeasurer,
            density,
          ) {
            val measuredHeightPx =
              textMeasurer
                .measure(
                  text = measureTemplate,
                  style = digitsStyle,
                  maxLines = 1,
                  softWrap = false,
                  layoutDirection = LayoutDirection.Ltr,
                )
                .size
                .height
            val targetPx = minOf(measuredHeightPx, maxWidthPx, maxHeightPx)
            with(density) { targetPx.toDp() }.coerceIn(MinStopwatchSize, MaxStopwatchSize)
          }
        Box(contentAlignment = Alignment.Center) {
          // Invisible placeholder preserves exact digit height so the LEDs never shift.
          Text(
            text = displayText,
            style = digitsStyle,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.alpha(0f).clearAndSetSemantics {},
          )
          RunningStopwatchIndicator(
            modifier = Modifier.size(stopwatchSize).testTag(TimerTestTags.HIDDEN_STOPWATCH),
          )
        }
      } else {
        Text(
          text = displayText,
          style = digitsStyle,
          textAlign = TextAlign.Center,
          maxLines = 1,
          softWrap = false,
          modifier = Modifier.testTag(TimerTestTags.DIGITS),
        )
      }
    }
  }
}

@Composable
private fun RunningStopwatchIndicator(modifier: Modifier = Modifier) {
  val runningDescription = stringResource(R.string.timer_status_running)
  val strokeColor = MaterialTheme.colorScheme.onSurfaceVariant
  val transition = rememberInfiniteTransition(label = "timer_hidden_stopwatch")
  val handAngle by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = STOPWATCH_SWEEP_DURATION_MS, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "timer_stopwatch_hand_angle",
    )

  Canvas(
    modifier = modifier.semantics { contentDescription = runningDescription },
  ) {
    val side = size.minDimension
    val centerX = size.width / 2f
    val dialCenterY = (size.height - side) / 2f + side * 0.56f
    val dialCenter = Offset(centerX, dialCenterY)
    val dialRadius = side * 0.38f
    val bezelStrokeWidth = side * 0.055f

    // Top crown stem and button cap.
    val crownTopY = (size.height - side) / 2f + side * 0.08f
    drawLine(
      color = strokeColor,
      start = Offset(centerX, crownTopY),
      end = Offset(centerX, dialCenterY - dialRadius),
      strokeWidth = bezelStrokeWidth,
      cap = StrokeCap.Round,
    )
    drawLine(
      color = strokeColor,
      start = Offset(centerX - side * 0.12f, crownTopY),
      end = Offset(centerX + side * 0.12f, crownTopY),
      strokeWidth = bezelStrokeWidth,
      cap = StrokeCap.Round,
    )

    // Dial bezel.
    drawCircle(
      color = strokeColor,
      radius = dialRadius,
      center = dialCenter,
      style = Stroke(width = bezelStrokeWidth),
    )

    // Subtle 12-position tick marks inside the bezel.
    val outerTickRadius = dialRadius - bezelStrokeWidth * 1.15f
    val tickStrokeWidth = side * 0.03f
    for (index in 0 until STOPWATCH_TICK_COUNT) {
      val isCardinal = index % 3 == 0
      val angleRad = (index * (360f / STOPWATCH_TICK_COUNT) - 90f) * (PI / 180.0)
      val innerTickRadius = outerTickRadius - side * if (isCardinal) 0.055f else 0.03f
      val cosAngle = cos(angleRad).toFloat()
      val sinAngle = sin(angleRad).toFloat()
      drawLine(
        color = strokeColor.copy(alpha = if (isCardinal) 0.55f else 0.32f),
        start =
          Offset(centerX + cosAngle * innerTickRadius, dialCenterY + sinAngle * innerTickRadius),
        end =
          Offset(centerX + cosAngle * outerTickRadius, dialCenterY + sinAngle * outerTickRadius),
        strokeWidth = tickStrokeWidth,
        cap = StrokeCap.Round,
      )
    }

    // Slow sweeping hand (12s per full rotation) decoupled from actual elapsed solve time.
    rotate(degrees = handAngle, pivot = dialCenter) {
      drawLine(
        color = strokeColor,
        start = Offset(centerX, dialCenterY + side * 0.05f),
        end = Offset(centerX, dialCenterY - dialRadius * 0.72f),
        strokeWidth = side * 0.05f,
        cap = StrokeCap.Round,
      )
    }

    // Center pin.
    drawCircle(
      color = strokeColor,
      radius = side * 0.045f,
      center = dialCenter,
    )
  }
}
