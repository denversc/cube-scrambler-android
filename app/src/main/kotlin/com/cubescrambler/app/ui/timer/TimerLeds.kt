package com.cubescrambler.app.ui.timer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.cubescrambler.app.R

private val LightHoldingRed = Color(0xFFDC2626)
private val DarkHoldingRed = Color(0xFFEF4444)
private val LightArmedAmber = Color(0xFFCA8A04)
private val DarkArmedAmber = Color(0xFFFACC15)
private val LightRunningGreen = Color(0xFF16A34A)
private val DarkRunningGreen = Color(0xFF22C55E)

private val LedDiameter = 14.dp
private val LedGap = 20.dp
private val LedHaloRadius = 11.dp
private val LedOffBorderWidth = 1.dp

internal fun timerHoldingColor(isDarkTheme: Boolean): Color =
  if (isDarkTheme) DarkHoldingRed else LightHoldingRed

internal fun timerArmedColor(isDarkTheme: Boolean): Color =
  if (isDarkTheme) DarkArmedAmber else LightArmedAmber

internal fun timerRunningColor(isDarkTheme: Boolean): Color =
  if (isDarkTheme) DarkRunningGreen else LightRunningGreen

/** Three semantic StackMat-inspired status LEDs: Red (Holding), Amber (Armed), Green (Running). */
@Composable
internal fun TimerLeds(
  phase: TimerPhase,
  isDarkTheme: Boolean,
  modifier: Modifier = Modifier,
) {
  val ledsDescription = stringResource(R.string.timer_leds_cd)
  val statusDescription =
    stringResource(
      when (phase) {
        TimerPhase.IDLE -> R.string.timer_status_idle
        TimerPhase.HOLDING -> R.string.timer_status_holding
        TimerPhase.ARMED -> R.string.timer_status_armed
        TimerPhase.RUNNING -> R.string.timer_status_running
        TimerPhase.STOPPED -> R.string.timer_status_stopped
      },
    )

  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Row(
      modifier =
        modifier
          .semantics(mergeDescendants = false) {
            contentDescription = ledsDescription
            stateDescription = statusDescription
            liveRegion = LiveRegionMode.Polite
          }
          .testTag(TimerTestTags.LEDS),
      horizontalArrangement = Arrangement.spacedBy(LedGap),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      StatusLedDot(
        isLit = phase == TimerPhase.HOLDING,
        litColor = timerHoldingColor(isDarkTheme),
        isDarkTheme = isDarkTheme,
        modifier = Modifier.testTag(TimerTestTags.LED_HOLDING),
      )
      StatusLedDot(
        isLit = phase == TimerPhase.ARMED,
        litColor = timerArmedColor(isDarkTheme),
        isDarkTheme = isDarkTheme,
        modifier = Modifier.testTag(TimerTestTags.LED_ARMED),
      )
      StatusLedDot(
        isLit = phase == TimerPhase.RUNNING,
        litColor = timerRunningColor(isDarkTheme),
        isDarkTheme = isDarkTheme,
        modifier = Modifier.testTag(TimerTestTags.LED_RUNNING),
      )
    }
  }
}

@Composable
private fun StatusLedDot(
  isLit: Boolean,
  litColor: Color,
  isDarkTheme: Boolean,
  modifier: Modifier = Modifier,
) {
  val offFill =
    if (isDarkTheme) {
      MaterialTheme.colorScheme.surfaceContainerHighest
    } else {
      MaterialTheme.colorScheme.surfaceContainerHigh
    }
  val offBorder = MaterialTheme.colorScheme.outlineVariant
  val haloAlpha = if (isDarkTheme) 0.28f else 0.22f

  Box(
    modifier =
      modifier
        .size(LedDiameter)
        .then(
          if (isLit) {
            Modifier.drawBehind {
              drawCircle(
                color = litColor.copy(alpha = haloAlpha),
                radius = LedHaloRadius.toPx(),
              )
            }
          } else {
            Modifier
          },
        )
        .clip(CircleShape)
        .background(if (isLit) litColor else offFill)
        .then(
          if (isLit) Modifier else Modifier.border(LedOffBorderWidth, offBorder, CircleShape),
        ),
  )
}
