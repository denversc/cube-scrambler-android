package com.cubescrambler.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Shared title + optional secondary subtitle stack used across all Settings row controls, with
 * optional [contentAlpha] dimming when a control is disabled.
 */
@Composable
fun SettingLabelAndSubtitle(
  label: String,
  subtitle: String? = null,
  modifier: Modifier = Modifier,
  contentAlpha: Float = 1f,
) {
  val labelColor =
    if (contentAlpha < 1f) {
      MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha)
    } else {
      Color.Unspecified
    }
  val subtitleColor =
    if (contentAlpha < 1f) {
      MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha)
    } else {
      MaterialTheme.colorScheme.onSurfaceVariant
    }
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(text = label, style = MaterialTheme.typography.bodyLarge, color = labelColor)
    if (subtitle != null) {
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = subtitleColor,
      )
    }
  }
}
