package com.cubescrambler.app.ui.timer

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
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
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cubescrambler.app.R
import com.cubescrambler.app.data.TimerLayout
import com.cubescrambler.app.data.TimerStartMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.flow.StateFlow

private const val MIN_DIGIT_FONT_SIZE_SP = 12f
private const val MAX_DIGIT_FONT_SIZE_SP = 112f
private const val FONT_SEARCH_ITERATIONS = 12
private const val TEXT_MEASURER_CACHE_SIZE = 16
private const val STOPWATCH_SWEEP_DURATION_MS = 12_000
private const val STOPWATCH_TICK_COUNT = 12

private val CenterDisplayGap = 16.dp
private val MinimalHintSlotHeight = 48.dp
private val MinStopwatchSize = 40.dp
private val MaxStopwatchSize = 128.dp

@Composable
internal fun TimerCenterDisplay(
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
          color = MaterialTheme.colorScheme.onSurface,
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
