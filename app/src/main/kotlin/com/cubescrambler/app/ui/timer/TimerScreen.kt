package com.cubescrambler.app.ui.timer

import android.content.ClipData
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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
import com.cubescrambler.app.ui.theme.CopyFeedbackDefaults
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Test tags exposed by the Timer screen and its subcomponents. */
object TimerTestTags {
  const val ROOT: String = "timer_root"
  const val DECK: String = "timer_deck"
  const val LEDS: String = "timer_leds"
  const val LED_HOLDING: String = "timer_led_holding"
  const val LED_ARMED: String = "timer_led_armed"
  const val LED_RUNNING: String = "timer_led_running"
  const val DIGITS: String = "timer_digits"
  const val COPY_BUTTON: String = "timer_copy_button"
  const val COPY_SLOT: String = "timer_copy_slot"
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
private const val PORTRAIT_DISPLAY_WEIGHT = 0.45f
private const val PORTRAIT_PADS_WEIGHT = 0.55f
private const val WIDE_PAD_WEIGHT = 0.28f
private const val WIDE_DISPLAY_WEIGHT = 0.44f

private val StageOuterPadding = 12.dp
private val DeckElementGap = 12.dp
private val CenterDisplayGap = 16.dp
private val CopySlotHeight = 48.dp
private val ExitFullscreenButtonSize = 48.dp

/** Stateful Solve Timer destination wired to [TimerViewModel]. */
@Composable
fun TimerScreen(
  viewModel: TimerViewModel,
  isDarkTheme: Boolean,
  isFullscreen: Boolean,
  onExitFullscreen: () -> Unit,
  onChromeHiddenChanged: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val view = LocalView.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val currentOnChromeHiddenChanged by rememberUpdatedState(onChromeHiddenChanged)

  LaunchedEffect(uiState.isChromeHidden) {
    currentOnChromeHiddenChanged(uiState.isChromeHidden)
  }

  DisposableEffect(Unit) {
    onDispose { currentOnChromeHiddenChanged(false) }
  }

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
    // Placed as a sibling above the touch canvas so tapping the visible Copy button captures the
    // event without firing onDeckPointerDown, while touches on LEDs/digits fall through.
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

    Box(
      modifier = Modifier.height(CopySlotHeight).testTag(TimerTestTags.COPY_SLOT),
      contentAlignment = Alignment.Center,
    ) {
      val stoppedDisplayText = uiState.stoppedDisplayText
      if (stoppedDisplayText != null) {
        CopyTimeButton(
          formattedTime = stoppedDisplayText,
          solveId = uiState.solveId,
          isDarkTheme = isDarkTheme,
        )
      } else if (showMinimalHint) {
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
      Text(
        text = displayText,
        style =
          TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = fittedFontSizeSp.sp,
            fontFeatureSettings = "tnum",
            color = digitColor,
          ),
        textAlign = TextAlign.Center,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.testTag(TimerTestTags.DIGITS),
      )
    }
  }
}

@Composable
private fun CopyTimeButton(
  formattedTime: String,
  solveId: Long,
  isDarkTheme: Boolean,
) {
  val clipboard = LocalClipboard.current
  val coroutineScope = rememberCoroutineScope()
  val clipLabel = stringResource(R.string.timer_clip_label)
  var copyTrigger by remember(solveId, formattedTime) { mutableIntStateOf(0) }
  val copied = copyTrigger > 0

  LaunchedEffect(copyTrigger, solveId, formattedTime) {
    if (copyTrigger > 0) {
      delay(CopyFeedbackDefaults.DURATION_MILLIS)
      copyTrigger = 0
    }
  }

  val copiedTint =
    if (isDarkTheme) CopyFeedbackDefaults.DarkTint else CopyFeedbackDefaults.LightTint
  val copiedBackground =
    if (isDarkTheme) CopyFeedbackDefaults.DarkBackground else CopyFeedbackDefaults.LightBackground
  val copyCd = stringResource(R.string.timer_copy_cd)
  val copiedCd = stringResource(R.string.timer_copied_cd)

  IconButton(
    onClick = {
      coroutineScope.launch {
        clipboard.setClipEntry(
          ClipEntry(ClipData.newPlainText(clipLabel, formattedTime)),
        )
        copyTrigger++
      }
    },
    modifier =
      Modifier.size(CopySlotHeight)
        .semantics { contentDescription = if (copied) copiedCd else copyCd }
        .testTag(TimerTestTags.COPY_BUTTON),
  ) {
    AnimatedContent(
      targetState = copied,
      transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.8f)) togetherWith fadeOut() },
      label = "timer_copy_feedback",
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
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}
