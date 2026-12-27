package com.cubescrambler.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cubescrambler.app.R
import com.cubescrambler.app.data.AppSettings

/** Step size in milliseconds for the hold time stepper control (0.1s). */
const val HOLD_TIME_STEP_MILLIS: Int = 100

/** Quick preset hold durations in milliseconds (0.0s, 0.3s, 0.5s, 0.8s, 1.0s). */
val HOLD_TIME_PRESETS_MILLIS: List<Int> = listOf(0, 300, 500, 800, 1_000)

private const val DISABLED_CONTENT_ALPHA: Float = 0.38f

/**
 * Returns the next lower [HOLD_TIME_STEP_MILLIS] boundary, clamped at
 * [AppSettings.MIN_TIMER_HOLD_TIME_MILLIS].
 */
fun stepDownHoldTimeMillis(valueMillis: Int): Int {
  val clamped =
    valueMillis.coerceIn(
      AppSettings.MIN_TIMER_HOLD_TIME_MILLIS,
      AppSettings.MAX_TIMER_HOLD_TIME_MILLIS,
    )
  if (clamped <= AppSettings.MIN_TIMER_HOLD_TIME_MILLIS) {
    return AppSettings.MIN_TIMER_HOLD_TIME_MILLIS
  }
  val stepIndex = (clamped - AppSettings.MIN_TIMER_HOLD_TIME_MILLIS - 1) / HOLD_TIME_STEP_MILLIS
  return (AppSettings.MIN_TIMER_HOLD_TIME_MILLIS + stepIndex * HOLD_TIME_STEP_MILLIS).coerceAtLeast(
    AppSettings.MIN_TIMER_HOLD_TIME_MILLIS,
  )
}

/**
 * Returns the next higher [HOLD_TIME_STEP_MILLIS] boundary, clamped at
 * [AppSettings.MAX_TIMER_HOLD_TIME_MILLIS].
 */
fun stepUpHoldTimeMillis(valueMillis: Int): Int {
  val clamped =
    valueMillis.coerceIn(
      AppSettings.MIN_TIMER_HOLD_TIME_MILLIS,
      AppSettings.MAX_TIMER_HOLD_TIME_MILLIS,
    )
  if (clamped >= AppSettings.MAX_TIMER_HOLD_TIME_MILLIS) {
    return AppSettings.MAX_TIMER_HOLD_TIME_MILLIS
  }
  val stepIndex = (clamped - AppSettings.MIN_TIMER_HOLD_TIME_MILLIS) / HOLD_TIME_STEP_MILLIS + 1
  return (AppSettings.MIN_TIMER_HOLD_TIME_MILLIS + stepIndex * HOLD_TIME_STEP_MILLIS).coerceAtMost(
    AppSettings.MAX_TIMER_HOLD_TIME_MILLIS,
  )
}

@Composable
private fun formatHoldTimeSecondsText(millis: Int): String {
  val clamped =
    millis.coerceIn(AppSettings.MIN_TIMER_HOLD_TIME_MILLIS, AppSettings.MAX_TIMER_HOLD_TIME_MILLIS)
  val tenths = (clamped + HOLD_TIME_STEP_MILLIS / 2) / HOLD_TIME_STEP_MILLIS
  return stringResource(R.string.settings_timer_hold_time_seconds, tenths / 10, tenths % 10)
}

/**
 * Reusable Material 3 hold time stepper pairing decrement/increment [FilledTonalIconButton]s, a
 * tabular seconds readout, an inline reset-to-default button, and quick preset [FilterChip]s.
 */
@Composable
fun HoldTimeSettingRow(
  label: String,
  valueMillis: Int,
  onValueMillisChange: (Int) -> Unit,
  enabled: Boolean,
  testTagPrefix: String,
  modifier: Modifier = Modifier,
  defaultMillis: Int = AppSettings.DEFAULT_TIMER_HOLD_TIME_MILLIS,
  disabledHelperText: String? = null,
  subtitle: String? = null,
) {
  val clampedValue =
    valueMillis.coerceIn(
      AppSettings.MIN_TIMER_HOLD_TIME_MILLIS,
      AppSettings.MAX_TIMER_HOLD_TIME_MILLIS,
    )
  val clampedDefault =
    defaultMillis.coerceIn(
      AppSettings.MIN_TIMER_HOLD_TIME_MILLIS,
      AppSettings.MAX_TIMER_HOLD_TIME_MILLIS,
    )
  var displayMillis by remember { mutableIntStateOf(clampedValue) }
  LaunchedEffect(clampedValue) { displayMillis = clampedValue }

  val textAlpha = if (enabled) 1f else DISABLED_CONTENT_ALPHA
  val defaultFormatted = formatHoldTimeSecondsText(clampedDefault)

  val commitValue: (Int) -> Unit = { next ->
    val clampedNext =
      next.coerceIn(AppSettings.MIN_TIMER_HOLD_TIME_MILLIS, AppSettings.MAX_TIMER_HOLD_TIME_MILLIS)
    if (clampedNext != displayMillis) {
      displayMillis = clampedNext
      onValueMillisChange(clampedNext)
    }
  }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = label,
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurface.copy(alpha = textAlpha),
        )
        if (subtitle != null) {
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = textAlpha),
          )
        }
        if (!enabled && disabledHelperText != null) {
          Text(
            text = disabledHelperText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("${testTagPrefix}_helper"),
          )
        }
      }
      IconButton(
        onClick = { commitValue(clampedDefault) },
        enabled = enabled && displayMillis != clampedDefault,
        modifier = Modifier.testTag("${testTagPrefix}_reset"),
      ) {
        Icon(
          imageVector = Icons.Rounded.RestartAlt,
          contentDescription =
            stringResource(R.string.settings_timer_hold_time_reset_cd, defaultFormatted),
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      FilledTonalIconButton(
        onClick = { commitValue(stepDownHoldTimeMillis(displayMillis)) },
        enabled = enabled && displayMillis > AppSettings.MIN_TIMER_HOLD_TIME_MILLIS,
        modifier = Modifier.size(48.dp).testTag("${testTagPrefix}_decrease"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Remove,
          contentDescription = stringResource(R.string.settings_timer_hold_time_decrease_cd),
        )
      }
      Text(
        text = formatHoldTimeSecondsText(displayMillis),
        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = textAlpha),
        textAlign = TextAlign.Center,
        modifier = Modifier.weight(1f).testTag("${testTagPrefix}_value"),
      )
      FilledTonalIconButton(
        onClick = { commitValue(stepUpHoldTimeMillis(displayMillis)) },
        enabled = enabled && displayMillis < AppSettings.MAX_TIMER_HOLD_TIME_MILLIS,
        modifier = Modifier.size(48.dp).testTag("${testTagPrefix}_increase"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Add,
          contentDescription = stringResource(R.string.settings_timer_hold_time_increase_cd),
        )
      }
    }

    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      HOLD_TIME_PRESETS_MILLIS.forEach { presetMillis ->
        FilterChip(
          selected = displayMillis == presetMillis,
          onClick = { commitValue(presetMillis) },
          enabled = enabled,
          label = {
            Text(
              text = formatHoldTimeSecondsText(presetMillis),
              style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
              maxLines = 1,
            )
          },
          modifier = Modifier.testTag("${testTagPrefix}_preset_$presetMillis"),
        )
      }
    }
  }
}
