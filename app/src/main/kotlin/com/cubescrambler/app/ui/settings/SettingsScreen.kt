package com.cubescrambler.app.ui.settings

import android.content.ActivityNotFoundException
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Monitor
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cubescrambler.app.BuildConfig
import com.cubescrambler.app.R
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.data.ScramblerCubeStyle
import com.cubescrambler.app.data.ScramblerCubeViewMode
import com.cubescrambler.app.data.TimerLayout
import com.cubescrambler.app.data.TimerRotation
import com.cubescrambler.app.data.TimerStartMode
import com.cubescrambler.app.ui.components.HoldTimeSettingRow
import com.cubescrambler.app.ui.components.ScaleSettingRow
import com.cubescrambler.app.ui.theme.ThemeMode
import kotlinx.coroutines.flow.collectLatest

private const val GITHUB_REPO_URL = "https://github.com/denversc/cube-scrambler"

internal object SettingsTestTags {
  const val THEME_LIGHT: String = "settings_theme_light"
  const val THEME_DARK: String = "settings_theme_dark"
  const val THEME_AUTO: String = "settings_theme_auto"
  const val SCRAMBLER_MOVES_SCALE_PREFIX: String = "settings_scrambler_moves_scale"
  const val SCRAMBLER_CUBE_SCALE_PREFIX: String = "settings_scrambler_cube_scale"
  const val SCRAMBLER_CUBE_VIEW_NET: String = "settings_scrambler_cube_view_net"
  const val SCRAMBLER_CUBE_VIEW_SINGLE_FACE: String = "settings_scrambler_cube_view_single_face"
  const val SCRAMBLER_CUBE_VIEW_3D: String = "settings_scrambler_cube_view_3d"
  const val SCRAMBLER_CUBE_STYLE_STICKERED: String = "settings_scrambler_cube_style_stickered"
  const val SCRAMBLER_CUBE_STYLE_STICKERLESS: String = "settings_scrambler_cube_style_stickerless"
  const val SCRAMBLER_CUBE_STYLE_GHOST: String = "settings_scrambler_cube_style_ghost"
  const val ALGORITHM_CUBE_SCALE_PREFIX: String = "settings_algorithm_cube_scale"
  const val ALGORITHM_TEXT_SCALE_PREFIX: String = "settings_algorithm_text_scale"
  const val TIMER_START_MODE_HOLD: String = "settings_timer_start_mode_hold"
  const val TIMER_START_MODE_INSTANT: String = "settings_timer_start_mode_instant"
  const val TIMER_HOLD_TIME_PREFIX: String = "settings_timer_hold_time"
  const val TIMER_LAYOUT_PADS: String = "settings_timer_layout_pads"
  const val TIMER_LAYOUT_MINIMAL: String = "settings_timer_layout_minimal"
  const val TIMER_ROTATION_0: String = "settings_timer_rotation_0"
  const val TIMER_ROTATION_90: String = "settings_timer_rotation_90"
  const val TIMER_ROTATION_180: String = "settings_timer_rotation_180"
  const val TIMER_ROTATION_270: String = "settings_timer_rotation_270"
  const val TIMER_DECIMALS_PREFIX: String = "settings_timer_decimals"
  const val TIMER_HIDE_WHILE_RUNNING: String = "settings_timer_hide_while_running"
  const val TIMER_KEEP_SCREEN_ON: String = "settings_timer_keep_screen_on"
  const val TIMER_HAPTICS_ENABLED: String = "settings_timer_haptics_enabled"
  const val RESET_DEFAULTS_BUTTON: String = "settings_reset_defaults"
  const val GITHUB_LINK_ROW: String = "settings_github_link"

  fun themeOptionTag(mode: ThemeMode): String =
    when (mode) {
      ThemeMode.LIGHT -> THEME_LIGHT
      ThemeMode.DARK -> THEME_DARK
      ThemeMode.SYSTEM -> THEME_AUTO
    }

  fun scramblerCubeViewModeTag(mode: ScramblerCubeViewMode): String =
    when (mode) {
      ScramblerCubeViewMode.NET -> SCRAMBLER_CUBE_VIEW_NET
      ScramblerCubeViewMode.SINGLE_FACE -> SCRAMBLER_CUBE_VIEW_SINGLE_FACE
      ScramblerCubeViewMode.CUBE_3D -> SCRAMBLER_CUBE_VIEW_3D
    }

  fun scramblerCubeStyleTag(style: ScramblerCubeStyle): String =
    when (style) {
      ScramblerCubeStyle.STICKERED -> SCRAMBLER_CUBE_STYLE_STICKERED
      ScramblerCubeStyle.STICKERLESS -> SCRAMBLER_CUBE_STYLE_STICKERLESS
      ScramblerCubeStyle.GHOST -> SCRAMBLER_CUBE_STYLE_GHOST
    }

  fun timerStartModeTag(mode: TimerStartMode): String =
    when (mode) {
      TimerStartMode.HOLD -> TIMER_START_MODE_HOLD
      TimerStartMode.INSTANT -> TIMER_START_MODE_INSTANT
    }

  fun timerLayoutTag(layout: TimerLayout): String =
    when (layout) {
      TimerLayout.PADS -> TIMER_LAYOUT_PADS
      TimerLayout.MINIMAL -> TIMER_LAYOUT_MINIMAL
    }

  fun timerRotationTag(rotation: TimerRotation): String =
    when (rotation) {
      TimerRotation.DEG_0 -> TIMER_ROTATION_0
      TimerRotation.DEG_90 -> TIMER_ROTATION_90
      TimerRotation.DEG_180 -> TIMER_ROTATION_180
      TimerRotation.DEG_270 -> TIMER_ROTATION_270
    }

  fun timerDecimalsTag(decimals: Int): String = "${TIMER_DECIMALS_PREFIX}_$decimals"
}

private val COMPACT_SEGMENTED_CONTENT_PADDING: PaddingValues = PaddingValues(horizontal = 4.dp)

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

private val TIMER_DECIMALS_OPTIONS: List<Int> =
  (AppSettings.MIN_TIMER_DECIMALS..AppSettings.MAX_TIMER_DECIMALS).toList()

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

@Composable
fun SettingsScreen(
  viewModel: SettingsViewModel,
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val settings by viewModel.settings.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }
  val resetMessage = stringResource(R.string.settings_reset_snackbar_message)
  val undoLabel = stringResource(R.string.settings_reset_snackbar_undo)

  LaunchedEffect(viewModel, snackbarHostState, resetMessage, undoLabel) {
    viewModel.events.collectLatest { event ->
      when (event) {
        SettingsEvent.ShowResetUndoSnackbar -> {
          snackbarHostState.currentSnackbarData?.dismiss()
          val result =
            snackbarHostState.showSnackbar(
              message = resetMessage,
              actionLabel = undoLabel,
              duration = SnackbarDuration.Long,
            )
          if (result == SnackbarResult.ActionPerformed) {
            viewModel.undoReset()
          }
        }
      }
    }
  }

  SettingsScreenContent(
    settings = settings,
    onThemeModeSelected = viewModel::setThemeMode,
    onScramblerTextScaleChanged = viewModel::setScramblerTextScale,
    onScramblerCubeScaleChanged = viewModel::setScramblerCubeScale,
    onScramblerCubeViewModeSelected = viewModel::setScramblerCubeViewMode,
    onScramblerCubeStyleSelected = viewModel::setScramblerCubeStyle,
    onAlgorithmCubeScaleChanged = viewModel::setAlgorithmCubeScale,
    onAlgorithmTextScaleChanged = viewModel::setAlgorithmTextScale,
    onTimerStartModeSelected = viewModel::setTimerStartMode,
    onTimerHoldTimeMillisChanged = viewModel::setTimerHoldTimeMillis,
    onTimerLayoutSelected = viewModel::setTimerLayout,
    onTimerRotationSelected = viewModel::setTimerRotation,
    onTimerDecimalsSelected = viewModel::setTimerDecimals,
    onTimerHideWhileRunningChanged = viewModel::setTimerHideWhileRunning,
    onTimerKeepScreenOnChanged = viewModel::setTimerKeepScreenOn,
    onTimerHapticsEnabledChanged = viewModel::setTimerHapticsEnabled,
    onResetToDefaults = viewModel::resetToDefaults,
    onNavigateBack = onNavigateBack,
    modifier = modifier,
    snackbarHostState = snackbarHostState,
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreenContent(
  settings: AppSettings,
  onThemeModeSelected: (ThemeMode) -> Unit,
  onScramblerTextScaleChanged: (Int) -> Unit,
  onScramblerCubeScaleChanged: (Int) -> Unit,
  onScramblerCubeViewModeSelected: (ScramblerCubeViewMode) -> Unit,
  onScramblerCubeStyleSelected: (ScramblerCubeStyle) -> Unit,
  onAlgorithmCubeScaleChanged: (Int) -> Unit,
  onAlgorithmTextScaleChanged: (Int) -> Unit,
  onTimerStartModeSelected: (TimerStartMode) -> Unit,
  onTimerHoldTimeMillisChanged: (Int) -> Unit,
  onTimerLayoutSelected: (TimerLayout) -> Unit,
  onTimerRotationSelected: (TimerRotation) -> Unit,
  onTimerDecimalsSelected: (Int) -> Unit,
  onTimerHideWhileRunningChanged: (Boolean) -> Unit,
  onTimerKeepScreenOnChanged: (Boolean) -> Unit,
  onTimerHapticsEnabledChanged: (Boolean) -> Unit,
  onResetToDefaults: () -> Unit,
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier,
  snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
  val uriHandler = LocalUriHandler.current
  val layoutDirection = LocalLayoutDirection.current

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        title = { Text(text = stringResource(R.string.settings)) },
        navigationIcon = {
          IconButton(onClick = onNavigateBack) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.navigate_back),
            )
          }
        },
      )
    },
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
  ) { innerPadding ->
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
            bottom = 12.dp + innerPadding.calculateBottomPadding(),
          ),
      verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = stringResource(R.string.settings_section_appearance),
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.primary,
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = stringResource(R.string.settings_theme_label),
            style = MaterialTheme.typography.bodyLarge,
          )
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            THEME_OPTIONS.forEachIndexed { index, option ->
              SegmentedButton(
                shape =
                  SegmentedButtonDefaults.itemShape(index = index, count = THEME_OPTIONS.size),
                onClick = { onThemeModeSelected(option.mode) },
                selected = settings.themeMode == option.mode,
                icon = {
                  Icon(
                    imageVector = option.icon,
                    contentDescription = null,
                    modifier = Modifier.size(SegmentedButtonDefaults.IconSize),
                  )
                },
                modifier = Modifier.testTag(SettingsTestTags.themeOptionTag(option.mode)),
              ) {
                Text(text = stringResource(option.labelRes), maxLines = 1)
              }
            }
          }
        }
      }

      HorizontalDivider()

      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = stringResource(R.string.settings_section_scrambler),
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.primary,
        )
        ScaleSettingRow(
          label = stringResource(R.string.settings_scrambler_moves_label),
          value = settings.scramblerTextScale,
          onValueChange = onScramblerTextScaleChanged,
          testTagPrefix = SettingsTestTags.SCRAMBLER_MOVES_SCALE_PREFIX,
        )
        ScaleSettingRow(
          label = stringResource(R.string.settings_scrambler_cube_label),
          value = settings.scramblerCubeScale,
          onValueChange = onScramblerCubeScaleChanged,
          testTagPrefix = SettingsTestTags.SCRAMBLER_CUBE_SCALE_PREFIX,
        )
        SegmentedSettingRow(
          label = stringResource(R.string.settings_scrambler_cube_view_label),
          options = ScramblerCubeViewMode.entries,
          selectedOption = settings.scramblerCubeViewMode,
          onOptionSelected = onScramblerCubeViewModeSelected,
          optionLabel = { mode -> stringResource(scramblerCubeViewModeLabelRes(mode)) },
          optionTestTag = SettingsTestTags::scramblerCubeViewModeTag,
        )
        SegmentedSettingRow(
          label = stringResource(R.string.settings_scrambler_cube_style_label),
          options = ScramblerCubeStyle.entries,
          selectedOption = settings.scramblerCubeStyle,
          onOptionSelected = onScramblerCubeStyleSelected,
          optionLabel = { style -> stringResource(scramblerCubeStyleLabelRes(style)) },
          optionTestTag = SettingsTestTags::scramblerCubeStyleTag,
        )
      }

      HorizontalDivider()

      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = stringResource(R.string.settings_section_algorithms),
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.primary,
        )
        ScaleSettingRow(
          label = stringResource(R.string.settings_algorithm_cube_scale),
          value = settings.algorithmCubeScale,
          onValueChange = onAlgorithmCubeScaleChanged,
          testTagPrefix = SettingsTestTags.ALGORITHM_CUBE_SCALE_PREFIX,
        )
        ScaleSettingRow(
          label = stringResource(R.string.settings_algorithm_text_scale),
          value = settings.algorithmTextScale,
          onValueChange = onAlgorithmTextScaleChanged,
          testTagPrefix = SettingsTestTags.ALGORITHM_TEXT_SCALE_PREFIX,
        )
      }

      HorizontalDivider()

      Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
          text = stringResource(R.string.settings_section_timer),
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.primary,
        )
        SegmentedSettingRow(
          label = stringResource(R.string.settings_timer_start_mode_label),
          options = TimerStartMode.entries,
          selectedOption = settings.timerStartMode,
          onOptionSelected = onTimerStartModeSelected,
          optionLabel = { mode -> stringResource(timerStartModeLabelRes(mode)) },
          optionTestTag = SettingsTestTags::timerStartModeTag,
        )
        HoldTimeSettingRow(
          label = stringResource(R.string.settings_timer_hold_time_label),
          valueMillis = settings.timerHoldTimeMillis,
          onValueMillisChange = onTimerHoldTimeMillisChanged,
          enabled = settings.timerStartMode == TimerStartMode.HOLD,
          testTagPrefix = SettingsTestTags.TIMER_HOLD_TIME_PREFIX,
          disabledHelperText = stringResource(R.string.settings_timer_hold_time_disabled_hint),
        )
        SegmentedSettingRow(
          label = stringResource(R.string.settings_timer_layout_label),
          options = TimerLayout.entries,
          selectedOption = settings.timerLayout,
          onOptionSelected = onTimerLayoutSelected,
          optionLabel = { layout -> stringResource(timerLayoutLabelRes(layout)) },
          optionTestTag = SettingsTestTags::timerLayoutTag,
        )
        SegmentedSettingRow(
          label = stringResource(R.string.settings_timer_rotation_label),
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
          options = TIMER_DECIMALS_OPTIONS,
          selectedOption = settings.timerDecimals,
          onOptionSelected = onTimerDecimalsSelected,
          optionLabel = { decimals ->
            stringResource(R.string.settings_timer_decimals_value, decimals)
          },
          optionTestTag = SettingsTestTags::timerDecimalsTag,
          contentPadding = COMPACT_SEGMENTED_CONTENT_PADDING,
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          SwitchSettingRow(
            title = stringResource(R.string.settings_timer_hide_while_running_title),
            subtitle = stringResource(R.string.settings_timer_hide_while_running_subtitle),
            checked = settings.timerHideWhileRunning,
            onCheckedChange = onTimerHideWhileRunningChanged,
            testTag = SettingsTestTags.TIMER_HIDE_WHILE_RUNNING,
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

      HorizontalDivider()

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

      HorizontalDivider()

      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = stringResource(R.string.settings_section_about),
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = stringResource(R.string.version_label, BuildConfig.VERSION_NAME),
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 48.dp)
              .clip(MaterialTheme.shapes.small)
              .clickable(role = Role.Button) {
                try {
                  uriHandler.openUri(GITHUB_REPO_URL)
                } catch (_: IllegalArgumentException) {
                  // AndroidUriHandler rethrows ActivityNotFoundException as
                  // IllegalArgumentException.
                } catch (_: ActivityNotFoundException) {
                  // Ignore when no browser or activity is available to handle the URL.
                }
              }
              .padding(vertical = 8.dp)
              .testTag(SettingsTestTags.GITHUB_LINK_ROW),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Code,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.settings_about_github_title),
              style = MaterialTheme.typography.bodyLarge,
            )
            Text(
              text = stringResource(R.string.settings_about_github_subtitle),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun <T> SegmentedSettingRow(
  label: String,
  options: List<T>,
  selectedOption: T,
  onOptionSelected: (T) -> Unit,
  optionLabel: @Composable (T) -> String,
  optionTestTag: (T) -> String,
  modifier: Modifier = Modifier,
  contentPadding: PaddingValues = SegmentedButtonDefaults.ContentPadding,
) {
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(text = label, style = MaterialTheme.typography.bodyLarge)
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
      options.forEachIndexed { index, option ->
        SegmentedButton(
          shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
          onClick = { onOptionSelected(option) },
          selected = selectedOption == option,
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
private fun SwitchSettingRow(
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
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(text = title, style = MaterialTheme.typography.bodyLarge)
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(checked = checked, onCheckedChange = null)
  }
}
