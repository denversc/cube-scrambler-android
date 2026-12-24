package com.cubescrambler.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.cubescrambler.app.R
import com.cubescrambler.app.data.AppSettings
import kotlin.math.roundToInt

/** Step size in percentage points for discrete scale settings (50%, 75%, ..., maxScale). */
const val SCALE_STEP: Int = 25

/**
 * Snaps [raw] to the nearest [SCALE_STEP] percentage boundary within
 * [AppSettings.MIN_SCALE]..[maxScale].
 */
fun snapScaleToStep(raw: Float, maxScale: Int = AppSettings.MAX_SCALE): Int {
  if (raw.isNaN()) return AppSettings.DEFAULT_SCALE
  val clamped = raw.coerceIn(AppSettings.MIN_SCALE.toFloat(), maxScale.toFloat())
  val stepIndex = ((clamped - AppSettings.MIN_SCALE) / SCALE_STEP).roundToInt()
  return (AppSettings.MIN_SCALE + stepIndex * SCALE_STEP).coerceIn(
    AppSettings.MIN_SCALE,
    maxScale,
  )
}

/** Returns the next lower [SCALE_STEP] boundary, clamped at [AppSettings.MIN_SCALE]..[maxScale]. */
fun stepDownScale(value: Int, maxScale: Int = AppSettings.MAX_SCALE): Int {
  val clamped = value.coerceIn(AppSettings.MIN_SCALE, maxScale)
  if (clamped <= AppSettings.MIN_SCALE) return AppSettings.MIN_SCALE
  val stepIndex = (clamped - AppSettings.MIN_SCALE - 1) / SCALE_STEP
  return (AppSettings.MIN_SCALE + stepIndex * SCALE_STEP).coerceAtLeast(AppSettings.MIN_SCALE)
}

/** Returns the next higher [SCALE_STEP] boundary, clamped at [maxScale]. */
fun stepUpScale(value: Int, maxScale: Int = AppSettings.MAX_SCALE): Int {
  val clamped = value.coerceIn(AppSettings.MIN_SCALE, maxScale)
  if (clamped >= maxScale) return maxScale
  val stepIndex = (clamped - AppSettings.MIN_SCALE) / SCALE_STEP + 1
  return (AppSettings.MIN_SCALE + stepIndex * SCALE_STEP).coerceAtMost(maxScale)
}

/**
 * Reusable hybrid Material 3 scale control pairing a stepped [Slider] with decrement/increment
 * nudge buttons, a tabular percentage readout, and an inline reset-to-100% button.
 */
@Composable
fun ScaleSettingRow(
  label: String,
  value: Int,
  onValueChange: (Int) -> Unit,
  testTagPrefix: String,
  modifier: Modifier = Modifier,
  maxScale: Int = AppSettings.MAX_SCALE,
) {
  val clampedValue = value.coerceIn(AppSettings.MIN_SCALE, maxScale)
  val sliderSteps = ((maxScale - AppSettings.MIN_SCALE) / SCALE_STEP - 1).coerceAtLeast(0)
  val sliderState =
    rememberSliderState(
      value = clampedValue.toFloat(),
      steps = sliderSteps,
      trackRange = AppSettings.MIN_SCALE.toFloat()..maxScale.toFloat(),
    )
  LaunchedEffect(clampedValue) {
    if (!sliderState.isDragging) {
      sliderState.value = clampedValue.toFloat()
    }
  }
  val displayValue = snapScaleToStep(sliderState.value, maxScale)

  val commitButtonStep: (Int) -> Unit = { next ->
    val snapped = snapScaleToStep(next.toFloat(), maxScale)
    sliderState.value = snapped.toFloat()
    if (snapped != clampedValue || snapped != displayValue) {
      onValueChange(snapped)
    }
  }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.weight(1f),
      )
      Text(
        text = stringResource(R.string.settings_scale_percent, displayValue),
        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("${testTagPrefix}_value"),
      )
      IconButton(
        onClick = { commitButtonStep(AppSettings.DEFAULT_SCALE) },
        enabled = displayValue != AppSettings.DEFAULT_SCALE,
        modifier = Modifier.testTag("${testTagPrefix}_reset"),
      ) {
        Icon(
          imageVector = Icons.Rounded.RestartAlt,
          contentDescription = stringResource(R.string.settings_scale_reset_description, label),
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      IconButton(
        onClick = { commitButtonStep(stepDownScale(displayValue, maxScale)) },
        enabled = displayValue > AppSettings.MIN_SCALE,
        modifier = Modifier.testTag("${testTagPrefix}_decrease"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Remove,
          contentDescription = stringResource(R.string.settings_scale_decrease_description, label),
        )
      }
      Slider(
        state = sliderState,
        onValueChange = { raw -> sliderState.value = snapScaleToStep(raw, maxScale).toFloat() },
        onValueChangeFinished = {
          val finalValue = snapScaleToStep(sliderState.value, maxScale)
          if (finalValue != clampedValue) {
            onValueChange(finalValue)
          }
        },
        modifier =
          Modifier.weight(1f)
            .semantics { contentDescription = label }
            .testTag("${testTagPrefix}_slider"),
      )
      IconButton(
        onClick = { commitButtonStep(stepUpScale(displayValue, maxScale)) },
        enabled = displayValue < maxScale,
        modifier = Modifier.testTag("${testTagPrefix}_increase"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Add,
          contentDescription = stringResource(R.string.settings_scale_increase_description, label),
        )
      }
    }
  }
}
