package com.cubescrambler.app.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Monitor
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.cubescrambler.app.R
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.data.ScramblerCubeStyle
import com.cubescrambler.app.data.ScramblerCubeViewMode
import com.cubescrambler.app.data.TimerLayout
import com.cubescrambler.app.data.TimerRotation
import com.cubescrambler.app.data.TimerStartMode
import com.cubescrambler.app.ui.components.COMPACT_SEGMENTED_CONTENT_PADDING
import com.cubescrambler.app.ui.components.HoldTimeSettingRow
import com.cubescrambler.app.ui.components.ScaleSettingRow
import com.cubescrambler.app.ui.components.SegmentedSettingRow
import com.cubescrambler.app.ui.components.SettingLabelAndSubtitle
import com.cubescrambler.app.ui.components.SwitchSettingRow
import com.cubescrambler.app.ui.theme.ThemeMode

private data class ThemeOption(
  val mode: ThemeMode,
  @param:StringRes val labelRes: Int,
  val icon: ImageVector,
)

private val THEME_OPTIONS: List<ThemeOption> =
  listOf(
    ThemeOption(
      mode = ThemeMode.LIGHT,
      labelRes = R.string.settings_theme_light,
      icon = Icons.Rounded.LightMode,
    ),
    ThemeOption(
      mode = ThemeMode.DARK,
      labelRes = R.string.settings_theme_dark,
      icon = Icons.Rounded.DarkMode,
    ),
    ThemeOption(
      mode = ThemeMode.SYSTEM,
      labelRes = R.string.settings_theme_auto,
      icon = Icons.Rounded.Monitor,
    ),
  )

private val TIMER_DECIMALS_OPTIONS: List<Int> =
  (AppSettings.MIN_TIMER_DECIMALS..AppSettings.MAX_TIMER_DECIMALS).toList()

@StringRes
private fun scramblerCubeViewModeLabelRes(mode: ScramblerCubeViewMode): Int =
  when (mode) {
    ScramblerCubeViewMode.NET -> R.string.settings_scrambler_cube_view_net
    ScramblerCubeViewMode.SINGLE_FACE -> R.string.settings_scrambler_cube_view_single_face
    ScramblerCubeViewMode.CUBE_3D -> R.string.settings_scrambler_cube_view_3d
  }

@StringRes
private fun scramblerCubeStyleLabelRes(style: ScramblerCubeStyle): Int =
  when (style) {
    ScramblerCubeStyle.STICKERED -> R.string.settings_scrambler_cube_style_stickered
    ScramblerCubeStyle.STICKERLESS -> R.string.settings_scrambler_cube_style_stickerless
    ScramblerCubeStyle.GHOST -> R.string.settings_scrambler_cube_style_ghost
  }

@StringRes
private fun timerStartModeLabelRes(mode: TimerStartMode): Int =
  when (mode) {
    TimerStartMode.HOLD -> R.string.settings_timer_start_mode_hold
    TimerStartMode.INSTANT -> R.string.settings_timer_start_mode_instant
  }

@StringRes
private fun timerLayoutLabelRes(layout: TimerLayout): Int =
  when (layout) {
    TimerLayout.PADS -> R.string.settings_timer_layout_pads
    TimerLayout.MINIMAL -> R.string.settings_timer_layout_minimal
  }

@Composable
internal fun SettingsSubpageColumn(
  innerPadding: PaddingValues,
  content: @Composable ColumnScope.() -> Unit,
) {
  val layoutDirection = LocalLayoutDirection.current
  Column(
    modifier =
      Modifier.fillMaxSize()
        .padding(
          top = innerPadding.calculateTopPadding(),
          start = innerPadding.calculateStartPadding(layoutDirection),
          end = innerPadding.calculateEndPadding(layoutDirection),
        )
        .verticalScroll(rememberScrollState())
        .padding(
          start = 16.dp,
          end = 16.dp,
          top = 12.dp,
          bottom = 16.dp + innerPadding.calculateBottomPadding(),
        ),
    verticalArrangement = Arrangement.spacedBy(20.dp),
    content = content,
  )
}

@Composable
internal fun AppearanceSettingsPage(
  settings: AppSettings,
  innerPadding: PaddingValues,
  onThemeModeSelected: (ThemeMode) -> Unit,
  onFullScreenEnabledChanged: (Boolean) -> Unit,
) {
  SettingsSubpageColumn(innerPadding = innerPadding) {
    SegmentedSettingRow(
      label = stringResource(R.string.settings_theme_label),
      subtitle = stringResource(R.string.settings_theme_subtitle),
      options = THEME_OPTIONS,
      selectedOption = THEME_OPTIONS.first { it.mode == settings.themeMode },
      onOptionSelected = { onThemeModeSelected(it.mode) },
      optionLabel = { stringResource(it.labelRes) },
      optionTestTag = { SettingsTestTags.themeOptionTag(it.mode) },
      optionIcon = { option, _ ->
        Icon(
          imageVector = option.icon,
          contentDescription = null,
          modifier = Modifier.size(SegmentedButtonDefaults.IconSize),
        )
      },
    )
    HorizontalDivider()
    SwitchSettingRow(
      title = stringResource(R.string.settings_full_screen_label),
      subtitle = stringResource(R.string.settings_full_screen_subtitle),
      checked = settings.fullScreenEnabled,
      onCheckedChange = onFullScreenEnabledChanged,
      testTag = SettingsTestTags.FULL_SCREEN_ENABLED,
    )
  }
}

@Composable
internal fun ScramblerSettingsPage(
  settings: AppSettings,
  innerPadding: PaddingValues,
  onScramblerTextScaleChanged: (Int) -> Unit,
  onScramblerCubeViewModeSelected: (ScramblerCubeViewMode) -> Unit,
  onScramblerCubeStyleSelected: (ScramblerCubeStyle) -> Unit,
) {
  SettingsSubpageColumn(innerPadding = innerPadding) {
    ScaleSettingRow(
      label = stringResource(R.string.settings_scrambler_moves_label),
      subtitle = stringResource(R.string.settings_scrambler_moves_subtitle),
      value = settings.scramblerTextScale,
      onValueChange = onScramblerTextScaleChanged,
      testTagPrefix = SettingsTestTags.SCRAMBLER_MOVES_SCALE_PREFIX,
    )
    SegmentedSettingRow(
      label = stringResource(R.string.settings_scrambler_cube_view_label),
      subtitle = stringResource(R.string.settings_scrambler_cube_view_subtitle),
      options = ScramblerCubeViewMode.entries,
      selectedOption = settings.scramblerCubeViewMode,
      onOptionSelected = onScramblerCubeViewModeSelected,
      optionLabel = { mode -> stringResource(scramblerCubeViewModeLabelRes(mode)) },
      optionTestTag = SettingsTestTags::scramblerCubeViewModeTag,
    )
    SegmentedSettingRow(
      label = stringResource(R.string.settings_scrambler_cube_style_label),
      subtitle = stringResource(R.string.settings_scrambler_cube_style_subtitle),
      options = ScramblerCubeStyle.entries,
      selectedOption = settings.scramblerCubeStyle,
      onOptionSelected = onScramblerCubeStyleSelected,
      optionLabel = { style -> stringResource(scramblerCubeStyleLabelRes(style)) },
      optionTestTag = SettingsTestTags::scramblerCubeStyleTag,
    )
  }
}

@Composable
internal fun AlgorithmsSettingsPage(
  settings: AppSettings,
  innerPadding: PaddingValues,
  onAlgorithmCubeScaleChanged: (Int) -> Unit,
  onAlgorithmTextScaleChanged: (Int) -> Unit,
) {
  SettingsSubpageColumn(innerPadding = innerPadding) {
    ScaleSettingRow(
      label = stringResource(R.string.settings_algorithm_cube_scale),
      subtitle = stringResource(R.string.settings_algorithm_cube_scale_subtitle),
      value = settings.algorithmCubeScale,
      onValueChange = onAlgorithmCubeScaleChanged,
      testTagPrefix = SettingsTestTags.ALGORITHM_CUBE_SCALE_PREFIX,
    )
    ScaleSettingRow(
      label = stringResource(R.string.settings_algorithm_text_scale),
      subtitle = stringResource(R.string.settings_algorithm_text_scale_subtitle),
      value = settings.algorithmTextScale,
      onValueChange = onAlgorithmTextScaleChanged,
      testTagPrefix = SettingsTestTags.ALGORITHM_TEXT_SCALE_PREFIX,
    )
  }
}

@Composable
internal fun TimerSettingsPage(
  settings: AppSettings,
  innerPadding: PaddingValues,
  onTimerStartModeSelected: (TimerStartMode) -> Unit,
  onTimerHoldTimeMillisChanged: (Int) -> Unit,
  onTimerLayoutSelected: (TimerLayout) -> Unit,
  onTimerRotationSelected: (TimerRotation) -> Unit,
  onTimerDecimalsSelected: (Int) -> Unit,
  onTimerShowWhileRunningChanged: (Boolean) -> Unit,
  onTimerKeepScreenOnChanged: (Boolean) -> Unit,
  onTimerHapticsEnabledChanged: (Boolean) -> Unit,
) {
  SettingsSubpageColumn(innerPadding = innerPadding) {
    SegmentedSettingRow(
      label = stringResource(R.string.settings_timer_start_mode_label),
      subtitle = stringResource(R.string.settings_timer_start_mode_subtitle),
      options = TimerStartMode.entries,
      selectedOption = settings.timerStartMode,
      onOptionSelected = onTimerStartModeSelected,
      optionLabel = { mode -> stringResource(timerStartModeLabelRes(mode)) },
      optionTestTag = SettingsTestTags::timerStartModeTag,
    )
    HoldTimeSettingRow(
      label = stringResource(R.string.settings_timer_hold_time_label),
      subtitle = stringResource(R.string.settings_timer_hold_time_subtitle),
      valueMillis = settings.timerHoldTimeMillis,
      onValueMillisChange = onTimerHoldTimeMillisChanged,
      enabled = settings.timerStartMode == TimerStartMode.HOLD,
      testTagPrefix = SettingsTestTags.TIMER_HOLD_TIME_PREFIX,
    )
    SegmentedSettingRow(
      label = stringResource(R.string.settings_timer_layout_label),
      subtitle = stringResource(R.string.settings_timer_layout_subtitle),
      options = TimerLayout.entries,
      selectedOption = settings.timerLayout,
      onOptionSelected = onTimerLayoutSelected,
      optionLabel = { layout -> stringResource(timerLayoutLabelRes(layout)) },
      optionTestTag = SettingsTestTags::timerLayoutTag,
    )
    SegmentedSettingRow(
      label = stringResource(R.string.settings_timer_rotation_label),
      subtitle = stringResource(R.string.settings_timer_rotation_subtitle),
      options = TimerRotation.entries,
      selectedOption = settings.timerRotation,
      onOptionSelected = onTimerRotationSelected,
      optionLabel = { rotation ->
        stringResource(R.string.settings_timer_rotation_degrees, rotation.degrees)
      },
      optionTestTag = SettingsTestTags::timerRotationTag,
      contentPadding = COMPACT_SEGMENTED_CONTENT_PADDING,
    )
    SegmentedSettingRow(
      label = stringResource(R.string.settings_timer_decimals_label),
      subtitle = stringResource(R.string.settings_timer_decimals_subtitle),
      options = TIMER_DECIMALS_OPTIONS,
      selectedOption = settings.timerDecimals,
      onOptionSelected = onTimerDecimalsSelected,
      optionLabel = { decimals ->
        stringResource(R.string.settings_timer_decimals_value, decimals)
      },
      optionTestTag = SettingsTestTags::timerDecimalsTag,
      contentPadding = COMPACT_SEGMENTED_CONTENT_PADDING,
    )
    HorizontalDivider()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      SwitchSettingRow(
        title = stringResource(R.string.settings_timer_show_while_running_title),
        subtitle = stringResource(R.string.settings_timer_show_while_running_subtitle),
        checked = settings.timerShowWhileRunning,
        onCheckedChange = onTimerShowWhileRunningChanged,
        testTag = SettingsTestTags.TIMER_SHOW_WHILE_RUNNING,
      )
      SwitchSettingRow(
        title = stringResource(R.string.settings_timer_keep_screen_on_title),
        subtitle = stringResource(R.string.settings_timer_keep_screen_on_subtitle),
        checked = settings.timerKeepScreenOn,
        onCheckedChange = onTimerKeepScreenOnChanged,
        testTag = SettingsTestTags.TIMER_KEEP_SCREEN_ON,
      )
      SwitchSettingRow(
        title = stringResource(R.string.settings_timer_haptics_title),
        subtitle = stringResource(R.string.settings_timer_haptics_subtitle),
        checked = settings.timerHapticsEnabled,
        onCheckedChange = onTimerHapticsEnabledChanged,
        testTag = SettingsTestTags.TIMER_HAPTICS_ENABLED,
      )
    }
  }
}

@Composable
internal fun AdvancedSettingsPage(
  innerPadding: PaddingValues,
  onResetToDefaults: () -> Unit,
) {
  SettingsSubpageColumn(innerPadding = innerPadding) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      SettingLabelAndSubtitle(
        label = stringResource(R.string.settings_reset_defaults),
        subtitle = stringResource(R.string.settings_reset_defaults_subtitle),
      )
      OutlinedButton(
        onClick = onResetToDefaults,
        modifier = Modifier.fillMaxWidth().testTag(SettingsTestTags.RESET_DEFAULTS_BUTTON),
      ) {
        Icon(
          imageVector = Icons.Rounded.RestartAlt,
          contentDescription = null,
          modifier = Modifier.size(ButtonDefaults.IconSize),
        )
        Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
        Text(text = stringResource(R.string.settings_reset_defaults))
      }
    }
  }
}
