package com.cubescrambler.app.ui.settings

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Monitor
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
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
import kotlinx.coroutines.launch

private const val GITHUB_REPO_URL = "https://github.com/denversc/cube-scrambler-android"
private const val WEB_APP_URL = "https://denversc.github.io/cube-scrambler/"
private const val APACHE_LICENSE_URL = "https://www.apache.org/licenses/LICENSE-2.0"
private const val HUB_ROUTE = "settings_hub"
private const val SLIDE_DURATION_MS = 280
private const val TITLE_FADE_DURATION_MS = 180

private val HUB_CARD_SHAPE = RoundedCornerShape(16.dp)
private val ABOUT_ICON_SIZE = 72.dp
private val ABOUT_ICON_FOREGROUND_SIZE = 100.dp
private val ABOUT_ICON_SHAPE = RoundedCornerShape(18.dp)

internal enum class SettingsSubpage(
  val route: String,
  @param:StringRes val titleRes: Int,
  val icon: ImageVector,
) {
  APPEARANCE(
    route = "settings_appearance",
    titleRes = R.string.settings_section_appearance,
    icon = Icons.Rounded.Palette,
  ),
  SCRAMBLER(
    route = "settings_scrambler",
    titleRes = R.string.settings_section_scrambler,
    icon = Icons.Rounded.Shuffle,
  ),
  ALGORITHMS(
    route = "settings_algorithms",
    titleRes = R.string.settings_section_algorithms,
    icon = Icons.AutoMirrored.Rounded.MenuBook,
  ),
  TIMER(
    route = "settings_timer",
    titleRes = R.string.settings_section_timer,
    icon = Icons.Rounded.Timer,
  ),
  ADVANCED(
    route = "settings_advanced",
    titleRes = R.string.settings_section_advanced,
    icon = Icons.Rounded.Tune,
  ),
  ABOUT(
    route = "settings_about",
    titleRes = R.string.settings_section_about,
    icon = Icons.Rounded.Info,
  );

  companion object {
    fun fromRoute(route: String?): SettingsSubpage? = entries.firstOrNull { it.route == route }
  }
}

private val PRIMARY_HUB_SUBPAGES: List<SettingsSubpage> =
  listOf(
    SettingsSubpage.APPEARANCE,
    SettingsSubpage.SCRAMBLER,
    SettingsSubpage.ALGORITHMS,
    SettingsSubpage.TIMER,
  )

private val META_HUB_SUBPAGES: List<SettingsSubpage> =
  listOf(
    SettingsSubpage.ADVANCED,
    SettingsSubpage.ABOUT,
  )

internal object SettingsTestTags {
  const val HUB_APPEARANCE: String = "settings_hub_appearance"
  const val HUB_SCRAMBLER: String = "settings_hub_scrambler"
  const val HUB_ALGORITHMS: String = "settings_hub_algorithms"
  const val HUB_TIMER: String = "settings_hub_timer"
  const val HUB_ADVANCED: String = "settings_hub_advanced"
  const val HUB_ABOUT: String = "settings_hub_about"
  const val THEME_LIGHT: String = "settings_theme_light"
  const val THEME_DARK: String = "settings_theme_dark"
  const val THEME_AUTO: String = "settings_theme_auto"
  const val SCRAMBLER_MOVES_SCALE_PREFIX: String = "settings_scrambler_moves_scale"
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
  const val TIMER_SHOW_WHILE_RUNNING: String = "settings_timer_show_while_running"
  const val TIMER_KEEP_SCREEN_ON: String = "settings_timer_keep_screen_on"
  const val TIMER_HAPTICS_ENABLED: String = "settings_timer_haptics_enabled"
  const val RESET_DEFAULTS_BUTTON: String = "settings_reset_defaults"
  const val BUILD_TIME_LABEL: String = "settings_build_time_label"
  const val GITHUB_LINK_ROW: String = "settings_github_link"
  const val WEB_LINK_ROW: String = "settings_web_link"
  const val LICENSE_LINK_ROW: String = "settings_license_link"
  const val LINK_MENU_OPEN_WITH: String = "settings_link_menu_open_with"
  const val LINK_MENU_COPY: String = "settings_link_menu_copy"
  const val LINK_MENU_SHARE: String = "settings_link_menu_share"

  fun hubRowTag(subpage: SettingsSubpage): String =
    when (subpage) {
      SettingsSubpage.APPEARANCE -> HUB_APPEARANCE
      SettingsSubpage.SCRAMBLER -> HUB_SCRAMBLER
      SettingsSubpage.ALGORITHMS -> HUB_ALGORITHMS
      SettingsSubpage.TIMER -> HUB_TIMER
      SettingsSubpage.ADVANCED -> HUB_ADVANCED
      SettingsSubpage.ABOUT -> HUB_ABOUT
    }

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
    onScramblerCubeViewModeSelected = viewModel::setScramblerCubeViewMode,
    onScramblerCubeStyleSelected = viewModel::setScramblerCubeStyle,
    onAlgorithmCubeScaleChanged = viewModel::setAlgorithmCubeScale,
    onAlgorithmTextScaleChanged = viewModel::setAlgorithmTextScale,
    onTimerStartModeSelected = viewModel::setTimerStartMode,
    onTimerHoldTimeMillisChanged = viewModel::setTimerHoldTimeMillis,
    onTimerLayoutSelected = viewModel::setTimerLayout,
    onTimerRotationSelected = viewModel::setTimerRotation,
    onTimerDecimalsSelected = viewModel::setTimerDecimals,
    onTimerShowWhileRunningChanged = viewModel::setTimerShowWhileRunning,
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
  onScramblerCubeViewModeSelected: (ScramblerCubeViewMode) -> Unit,
  onScramblerCubeStyleSelected: (ScramblerCubeStyle) -> Unit,
  onAlgorithmCubeScaleChanged: (Int) -> Unit,
  onAlgorithmTextScaleChanged: (Int) -> Unit,
  onTimerStartModeSelected: (TimerStartMode) -> Unit,
  onTimerHoldTimeMillisChanged: (Int) -> Unit,
  onTimerLayoutSelected: (TimerLayout) -> Unit,
  onTimerRotationSelected: (TimerRotation) -> Unit,
  onTimerDecimalsSelected: (Int) -> Unit,
  onTimerShowWhileRunningChanged: (Boolean) -> Unit,
  onTimerKeepScreenOnChanged: (Boolean) -> Unit,
  onTimerHapticsEnabledChanged: (Boolean) -> Unit,
  onResetToDefaults: () -> Unit,
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier,
  snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
  val navController = rememberNavController()
  val coroutineScope = rememberCoroutineScope()
  val linkCopiedMessage = stringResource(R.string.settings_about_link_copied)
  val backStackEntry by navController.currentBackStackEntryAsState()
  val activeSubpage = SettingsSubpage.fromRoute(backStackEntry?.destination?.route)
  val titleRes = activeSubpage?.titleRes ?: R.string.settings
  val slideSpec = tween<IntOffset>(SLIDE_DURATION_MS, easing = FastOutSlowInEasing)
  val fadeSpec = tween<Float>(SLIDE_DURATION_MS, easing = FastOutSlowInEasing)

  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        title = {
          AnimatedContent(
            targetState = titleRes,
            transitionSpec = {
              fadeIn(tween(TITLE_FADE_DURATION_MS)) togetherWith
                fadeOut(tween(TITLE_FADE_DURATION_MS))
            },
            label = "settings_title",
          ) { targetTitleRes ->
            Text(text = stringResource(targetTitleRes))
          }
        },
        navigationIcon = {
          IconButton(
            onClick = {
              if (activeSubpage != null) {
                navController.popBackStack()
              } else {
                onNavigateBack()
              }
            },
          ) {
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
    NavHost(
      navController = navController,
      startDestination = HUB_ROUTE,
      modifier = Modifier.fillMaxSize(),
      enterTransition = {
        slideIntoContainer(SlideDirection.Start, animationSpec = slideSpec) +
          fadeIn(animationSpec = fadeSpec)
      },
      exitTransition = {
        slideOutOfContainer(
          SlideDirection.Start,
          animationSpec = slideSpec,
          targetOffset = { it / 4 },
        ) + fadeOut(animationSpec = fadeSpec)
      },
      popEnterTransition = {
        slideIntoContainer(
          SlideDirection.End,
          animationSpec = slideSpec,
          initialOffset = { it / 4 },
        ) + fadeIn(animationSpec = fadeSpec)
      },
      popExitTransition = {
        slideOutOfContainer(SlideDirection.End, animationSpec = slideSpec) +
          fadeOut(animationSpec = fadeSpec)
      },
      predictivePopEnterTransition = {
        slideIntoContainer(
          SlideDirection.End,
          animationSpec = slideSpec,
          initialOffset = { it / 4 },
        ) + fadeIn(animationSpec = fadeSpec)
      },
      predictivePopExitTransition = {
        slideOutOfContainer(SlideDirection.End, animationSpec = slideSpec) +
          fadeOut(animationSpec = fadeSpec)
      },
    ) {
      composable(route = HUB_ROUTE) {
        SettingsHubPage(
          innerPadding = innerPadding,
          onSubpageClick = { subpage ->
            navController.navigate(subpage.route) { launchSingleTop = true }
          },
        )
      }
      composable(route = SettingsSubpage.APPEARANCE.route) {
        AppearanceSettingsPage(
          settings = settings,
          innerPadding = innerPadding,
          onThemeModeSelected = onThemeModeSelected,
        )
      }
      composable(route = SettingsSubpage.SCRAMBLER.route) {
        ScramblerSettingsPage(
          settings = settings,
          innerPadding = innerPadding,
          onScramblerTextScaleChanged = onScramblerTextScaleChanged,
          onScramblerCubeViewModeSelected = onScramblerCubeViewModeSelected,
          onScramblerCubeStyleSelected = onScramblerCubeStyleSelected,
        )
      }
      composable(route = SettingsSubpage.ALGORITHMS.route) {
        AlgorithmsSettingsPage(
          settings = settings,
          innerPadding = innerPadding,
          onAlgorithmCubeScaleChanged = onAlgorithmCubeScaleChanged,
          onAlgorithmTextScaleChanged = onAlgorithmTextScaleChanged,
        )
      }
      composable(route = SettingsSubpage.TIMER.route) {
        TimerSettingsPage(
          settings = settings,
          innerPadding = innerPadding,
          onTimerStartModeSelected = onTimerStartModeSelected,
          onTimerHoldTimeMillisChanged = onTimerHoldTimeMillisChanged,
          onTimerLayoutSelected = onTimerLayoutSelected,
          onTimerRotationSelected = onTimerRotationSelected,
          onTimerDecimalsSelected = onTimerDecimalsSelected,
          onTimerShowWhileRunningChanged = onTimerShowWhileRunningChanged,
          onTimerKeepScreenOnChanged = onTimerKeepScreenOnChanged,
          onTimerHapticsEnabledChanged = onTimerHapticsEnabledChanged,
        )
      }
      composable(route = SettingsSubpage.ADVANCED.route) {
        AdvancedSettingsPage(
          innerPadding = innerPadding,
          onResetToDefaults = onResetToDefaults,
        )
      }
      composable(route = SettingsSubpage.ABOUT.route) {
        AboutSettingsPage(
          innerPadding = innerPadding,
          onLinkCopied = {
            coroutineScope.launch {
              snackbarHostState.currentSnackbarData?.dismiss()
              snackbarHostState.showSnackbar(
                message = linkCopiedMessage,
                duration = SnackbarDuration.Short,
              )
            }
          },
        )
      }
    }
  }
}

@Composable
private fun SettingsSubpageColumn(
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
private fun SettingsHubPage(
  innerPadding: PaddingValues,
  onSubpageClick: (SettingsSubpage) -> Unit,
) {
  SettingsSubpageColumn(innerPadding = innerPadding) {
    SettingsHubCard(subpages = PRIMARY_HUB_SUBPAGES, onSubpageClick = onSubpageClick)
    SettingsHubCard(subpages = META_HUB_SUBPAGES, onSubpageClick = onSubpageClick)
  }
}

@Composable
private fun SettingsHubCard(
  subpages: List<SettingsSubpage>,
  onSubpageClick: (SettingsSubpage) -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = HUB_CARD_SHAPE,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      subpages.forEachIndexed { index, subpage ->
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 60.dp)
              .clickable(role = Role.Button) { onSubpageClick(subpage) }
              .padding(horizontal = 16.dp, vertical = 14.dp)
              .testTag(SettingsTestTags.hubRowTag(subpage)),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Icon(
            imageVector = subpage.icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = stringResource(subpage.titleRes),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
          )
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (index < subpages.lastIndex) {
          HorizontalDivider(
            modifier = Modifier.padding(start = 56.dp, end = 16.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
          )
        }
      }
    }
  }
}

@Composable
private fun AppearanceSettingsPage(
  settings: AppSettings,
  innerPadding: PaddingValues,
  onThemeModeSelected: (ThemeMode) -> Unit,
) {
  SettingsSubpageColumn(innerPadding = innerPadding) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      SettingLabelAndSubtitle(
        label = stringResource(R.string.settings_theme_label),
        subtitle = stringResource(R.string.settings_theme_subtitle),
      )
      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        THEME_OPTIONS.forEachIndexed { index, option ->
          SegmentedButton(
            shape = SegmentedButtonDefaults.itemShape(index = index, count = THEME_OPTIONS.size),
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
}

@Composable
private fun ScramblerSettingsPage(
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
private fun AlgorithmsSettingsPage(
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
private fun TimerSettingsPage(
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
private fun AdvancedSettingsPage(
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

@Composable
private fun AboutSettingsPage(
  innerPadding: PaddingValues,
  onLinkCopied: () -> Unit,
) {
  SettingsSubpageColumn(innerPadding = innerPadding) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(
        modifier =
          Modifier.size(ABOUT_ICON_SIZE)
            .clip(ABOUT_ICON_SHAPE)
            .background(colorResource(R.color.ic_launcher_background)),
        contentAlignment = Alignment.Center,
      ) {
        Image(
          painter = painterResource(R.mipmap.ic_launcher_foreground),
          contentDescription = null,
          modifier = Modifier.requiredSize(ABOUT_ICON_FOREGROUND_SIZE),
        )
      }
      Spacer(modifier = Modifier.size(6.dp))
      Text(
        text = stringResource(R.string.version_label, BuildConfig.VERSION_NAME),
        style = MaterialTheme.typography.titleMedium,
      )
      Text(
        text = stringResource(R.string.build_time_label, BuildConfig.BUILD_TIME_UTC),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag(SettingsTestTags.BUILD_TIME_LABEL),
      )
    }
    HorizontalDivider()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      AboutLinkRow(
        iconPainter = painterResource(R.drawable.ic_github_mark),
        title = stringResource(R.string.settings_about_github_title),
        subtitle = stringResource(R.string.settings_about_github_subtitle),
        url = GITHUB_REPO_URL,
        testTag = SettingsTestTags.GITHUB_LINK_ROW,
        onLinkCopied = onLinkCopied,
      )
      AboutLinkRow(
        iconPainter = rememberVectorPainter(Icons.Rounded.Language),
        title = stringResource(R.string.settings_about_web_title),
        subtitle = stringResource(R.string.settings_about_web_subtitle),
        url = WEB_APP_URL,
        testTag = SettingsTestTags.WEB_LINK_ROW,
        onLinkCopied = onLinkCopied,
      )
      AboutLinkRow(
        iconPainter = rememberVectorPainter(Icons.Rounded.Gavel),
        title = stringResource(R.string.settings_about_license_title),
        subtitle = stringResource(R.string.settings_about_license_subtitle),
        url = APACHE_LICENSE_URL,
        testTag = SettingsTestTags.LICENSE_LINK_ROW,
        onLinkCopied = onLinkCopied,
      )
    }
  }
}

@Composable
private fun AboutLinkRow(
  iconPainter: Painter,
  title: String,
  subtitle: String,
  url: String,
  testTag: String,
  onLinkCopied: () -> Unit,
) {
  val uriHandler = LocalUriHandler.current
  val context = LocalContext.current
  val clipboard = LocalClipboard.current
  val hapticFeedback = LocalHapticFeedback.current
  val coroutineScope = rememberCoroutineScope()
  val longClickLabel = stringResource(R.string.settings_about_link_more_options)
  val openWithLabel = stringResource(R.string.settings_about_link_open_with)
  val copyLabel = stringResource(R.string.settings_about_link_copy)
  val shareLabel = stringResource(R.string.settings_about_link_share)
  var menuExpanded by remember { mutableStateOf(false) }

  Box(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .heightIn(min = 48.dp)
          .clip(MaterialTheme.shapes.small)
          .combinedClickable(
            role = Role.Button,
            onLongClickLabel = longClickLabel,
            onLongClick = {
              hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
              menuExpanded = true
            },
            onClick = {
              try {
                uriHandler.openUri(url)
              } catch (_: IllegalArgumentException) {
                // AndroidUriHandler rethrows ActivityNotFoundException as IllegalArgumentException.
              } catch (_: ActivityNotFoundException) {
                // Ignore when no browser or activity is available to handle the URL.
              }
            },
          )
          .padding(vertical = 8.dp)
          .testTag(testTag),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        painter = iconPainter,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(24.dp),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(text = title, style = MaterialTheme.typography.bodyLarge)
        Text(
          text = subtitle,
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

    DropdownMenu(
      expanded = menuExpanded,
      onDismissRequest = { menuExpanded = false },
    ) {
      DropdownMenuItem(
        text = { Text(text = openWithLabel) },
        leadingIcon = {
          Icon(imageVector = Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
        },
        onClick = {
          menuExpanded = false
          val viewIntent = Intent(Intent.ACTION_VIEW, url.toUri())
          try {
            context.startActivity(Intent.createChooser(viewIntent, openWithLabel))
          } catch (_: ActivityNotFoundException) {
            // Ignore when no browser or activity is available to handle the URL.
          }
        },
        modifier = Modifier.testTag(SettingsTestTags.LINK_MENU_OPEN_WITH),
      )
      DropdownMenuItem(
        text = { Text(text = copyLabel) },
        leadingIcon = { Icon(imageVector = Icons.Rounded.ContentCopy, contentDescription = null) },
        onClick = {
          menuExpanded = false
          coroutineScope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(title, url)))
            onLinkCopied()
          }
        },
        modifier = Modifier.testTag(SettingsTestTags.LINK_MENU_COPY),
      )
      DropdownMenuItem(
        text = { Text(text = shareLabel) },
        leadingIcon = { Icon(imageVector = Icons.Rounded.Share, contentDescription = null) },
        onClick = {
          menuExpanded = false
          val shareIntent =
            Intent(Intent.ACTION_SEND).apply {
              type = "text/plain"
              putExtra(Intent.EXTRA_TEXT, url)
            }
          try {
            context.startActivity(Intent.createChooser(shareIntent, shareLabel))
          } catch (_: ActivityNotFoundException) {
            // Ignore when no activity is available to handle sharing.
          }
        },
        modifier = Modifier.testTag(SettingsTestTags.LINK_MENU_SHARE),
      )
    }
  }
}

@Composable
private fun SettingLabelAndSubtitle(
  label: String,
  subtitle: String? = null,
) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(text = label, style = MaterialTheme.typography.bodyLarge)
    if (subtitle != null) {
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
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
  subtitle: String? = null,
  contentPadding: PaddingValues = SegmentedButtonDefaults.ContentPadding,
) {
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    SettingLabelAndSubtitle(label = label, subtitle = subtitle)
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
