package com.cubescrambler.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

val COMPACT_SEGMENTED_CONTENT_PADDING: PaddingValues = PaddingValues(horizontal = 4.dp)

/**
 * Shared title + optional secondary subtitle stack used across all Settings row controls, with
 * optional [contentAlpha] dimming when a control is disabled.
 */
@Composable
fun SettingLabelAndSubtitle(
  label: String,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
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

@Composable
fun <T> SegmentedSettingRow(
  label: String,
  options: List<T>,
  selectedOption: T,
  onOptionSelected: (T) -> Unit,
  optionLabel: @Composable (T) -> String,
  optionTestTag: (T) -> String,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  contentPadding: PaddingValues = SegmentedButtonDefaults.ContentPadding,
  optionIcon: (@Composable (T, Boolean) -> Unit)? = null,
) {
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    SettingLabelAndSubtitle(label = label, subtitle = subtitle)
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
      options.forEachIndexed { index, option ->
        val isSelected = selectedOption == option
        SegmentedButton(
          shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
          onClick = { onOptionSelected(option) },
          selected = isSelected,
          icon = {
            if (optionIcon != null) {
              optionIcon(option, isSelected)
            } else {
              SegmentedButtonDefaults.Icon(isSelected)
            }
          },
          contentPadding = contentPadding,
          modifier = Modifier.testTag(optionTestTag(option)),
        ) {
          Text(
            text = optionLabel(option),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
fun SwitchSettingRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .clip(MaterialTheme.shapes.small)
        .toggleable(value = checked, onValueChange = onCheckedChange, role = Role.Switch)
        .padding(vertical = 8.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    SettingLabelAndSubtitle(
      label = title,
      subtitle = subtitle,
      modifier = Modifier.weight(1f),
    )
    Switch(checked = checked, onCheckedChange = null)
  }
}
