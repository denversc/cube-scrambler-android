package com.cubescrambler.app

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.cubescrambler.app.ui.algorithms.AlgorithmsScreen
import com.cubescrambler.app.ui.algorithms.AlgorithmsViewModel
import com.cubescrambler.app.ui.components.CopyIconButton
import com.cubescrambler.app.ui.components.CopyPayload
import com.cubescrambler.app.ui.scrambler.ScramblerScreen
import com.cubescrambler.app.ui.scrambler.ScramblerTestTags
import com.cubescrambler.app.ui.scrambler.ScramblerViewModel
import com.cubescrambler.app.ui.settings.SettingsScreen
import com.cubescrambler.app.ui.settings.SettingsViewModel
import com.cubescrambler.app.ui.theme.CubeScramblerTheme
import com.cubescrambler.app.ui.theme.ThemeMode
import com.cubescrambler.app.ui.timer.TimerScreen
import com.cubescrambler.app.ui.timer.TimerTestTags
import com.cubescrambler.app.ui.timer.TimerViewModel

class MainActivity : ComponentActivity() {
  private var currentUseDarkTheme = false

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val appContainer = (application as CubeScramblerApplication).appContainer
    currentUseDarkTheme =
      when (appContainer.themeMode.value) {
        ThemeMode.SYSTEM ->
          (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
      }
    applyEdgeToEdge()
    setContent {
      val themeMode by appContainer.themeMode.collectAsStateWithLifecycle()
      val useDarkTheme =
        when (themeMode) {
          ThemeMode.SYSTEM -> isSystemInDarkTheme()
          ThemeMode.LIGHT -> false
          ThemeMode.DARK -> true
        }

      DisposableEffect(useDarkTheme) {
        currentUseDarkTheme = useDarkTheme
        applyEdgeToEdge()
        onDispose {}
      }

      CubeScramblerTheme(themeMode = themeMode) {
        val settingsViewModelFactory =
          remember(appContainer) { appContainer.settingsViewModelFactory() }
        val scramblerViewModelFactory =
          remember(appContainer) { appContainer.scramblerViewModelFactory() }
        val algorithmsViewModelFactory =
          remember(appContainer) { appContainer.algorithmsViewModelFactory() }
        val timerViewModelFactory = remember(appContainer) { appContainer.timerViewModelFactory() }
        CubeScramblerApp(
          settingsViewModelFactory = settingsViewModelFactory,
          scramblerViewModelFactory = scramblerViewModelFactory,
          algorithmsViewModelFactory = algorithmsViewModelFactory,
          timerViewModelFactory = timerViewModelFactory,
          isDarkTheme = useDarkTheme,
        )
      }
    }
  }

  private fun applyEdgeToEdge() {
    val barStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { currentUseDarkTheme }
    enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
  }
}

private const val MAIN_ROUTE = "main"
private const val SETTINGS_ROUTE = "settings"

internal enum class AppDestination(
  val route: String,
  @param:StringRes val labelRes: Int,
  val icon: ImageVector,
) {
  Scrambler(
    route = "scrambler",
    labelRes = R.string.nav_scrambler,
    icon = Icons.Rounded.Shuffle,
  ),
  Algorithms(
    route = "algorithms",
    labelRes = R.string.nav_algorithms,
    icon = Icons.AutoMirrored.Rounded.MenuBook,
  ),
  Timer(
    route = "timer",
    labelRes = R.string.nav_timer,
    icon = Icons.Rounded.Timer,
  ),
}

@Composable
fun CubeScramblerApp(
  settingsViewModelFactory: ViewModelProvider.Factory,
  scramblerViewModelFactory: ViewModelProvider.Factory,
  algorithmsViewModelFactory: ViewModelProvider.Factory,
  timerViewModelFactory: ViewModelProvider.Factory,
  isDarkTheme: Boolean,
) {
  val rootNavController = rememberNavController()

  val fadeSpec = tween<Float>(durationMillis = 700)
  NavHost(
    navController = rootNavController,
    startDestination = MAIN_ROUTE,
    modifier = Modifier.fillMaxSize(),
    enterTransition = { fadeIn(animationSpec = fadeSpec) },
    exitTransition = { fadeOut(animationSpec = fadeSpec) },
    popEnterTransition = { fadeIn(animationSpec = fadeSpec) },
    popExitTransition = { fadeOut(animationSpec = fadeSpec) },
    predictivePopEnterTransition = { fadeIn(animationSpec = fadeSpec) },
    predictivePopExitTransition = { fadeOut(animationSpec = fadeSpec) },
  ) {
    composable(route = MAIN_ROUTE) {
      MainTabsScaffold(
        scramblerViewModelFactory = scramblerViewModelFactory,
        algorithmsViewModelFactory = algorithmsViewModelFactory,
        timerViewModelFactory = timerViewModelFactory,
        isDarkTheme = isDarkTheme,
        onOpenSettings = { rootNavController.navigate(SETTINGS_ROUTE) { launchSingleTop = true } },
      )
    }
    composable(route = SETTINGS_ROUTE) {
      val settingsViewModel: SettingsViewModel = viewModel(factory = settingsViewModelFactory)
      SettingsScreen(
        viewModel = settingsViewModel,
        onNavigateBack = { rootNavController.popBackStack() },
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainTabsScaffold(
  scramblerViewModelFactory: ViewModelProvider.Factory,
  algorithmsViewModelFactory: ViewModelProvider.Factory,
  timerViewModelFactory: ViewModelProvider.Factory,
  isDarkTheme: Boolean,
  onOpenSettings: () -> Unit,
) {
  val tabNavController = rememberNavController()
  val navBackStackEntry by tabNavController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination
  val currentRoute = currentDestination?.route
  val isScramblerScreen = currentRoute == AppDestination.Scrambler.route
  val isTimerScreen = currentRoute == AppDestination.Timer.route

  var isTimerFullscreen by rememberSaveable { mutableStateOf(false) }
  var isTimerChromeHidden by remember { mutableStateOf(false) }
  var scramblerCopyPayload by remember { mutableStateOf<CopyPayload?>(null) }
  var timerCopyPayload by remember { mutableStateOf<CopyPayload?>(null) }

  LaunchedEffect(currentRoute) {
    if (currentRoute != null && currentRoute != AppDestination.Timer.route) {
      isTimerFullscreen = false
      isTimerChromeHidden = false
    }
  }

  val context = LocalContext.current
  val view = LocalView.current
  DisposableEffect(isTimerFullscreen, view) {
    if (!isTimerFullscreen) {
      return@DisposableEffect onDispose {}
    }
    val window = context.findActivity()?.window
    val controller = window?.let { WindowCompat.getInsetsController(it, view) }
    val previousBehavior = controller?.systemBarsBehavior
    controller?.systemBarsBehavior =
      WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    controller?.hide(WindowInsetsCompat.Type.systemBars())
    onDispose {
      if (previousBehavior != null) {
        controller.systemBarsBehavior = previousBehavior
      }
      controller?.show(WindowInsetsCompat.Type.systemBars())
    }
  }

  val hideChromeInPlace = isTimerScreen && isTimerChromeHidden
  val chromeAlpha by
    animateFloatAsState(
      targetValue = if (hideChromeInPlace) 0f else 1f,
      animationSpec = tween(durationMillis = 150),
      label = "timer_chrome_alpha",
    )
  val chromeModifier =
    Modifier.graphicsLayer { alpha = chromeAlpha }
      .then(
        if (hideChromeInPlace) {
          Modifier.pointerInput(Unit) {
            awaitPointerEventScope {
              while (true) {
                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                event.changes.forEach { it.consume() }
              }
            }
          }
        } else {
          Modifier
        },
      )

  val hideChromeSemantics =
    if (hideChromeInPlace) Modifier.semantics { hideFromAccessibility() } else Modifier

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    contentWindowInsets =
      if (isTimerFullscreen) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
    topBar = {
      if (!isTimerFullscreen) {
        Box(modifier = chromeModifier) {
          TopAppBar(
            title = {
              Text(text = stringResource(R.string.app_name), modifier = hideChromeSemantics)
            },
            actions = {
              if (isScramblerScreen) {
                val payload = scramblerCopyPayload
                if (payload != null) {
                  CopyIconButton(
                    text = payload.text,
                    resetKey = payload.resetKey,
                    clipLabel = stringResource(R.string.nav_scrambler),
                    copyContentDescription = stringResource(R.string.scrambler_copy_cd),
                    copiedContentDescription = stringResource(R.string.scrambler_copied_cd),
                    isDarkTheme = isDarkTheme,
                    testTag = ScramblerTestTags.COPY_BUTTON,
                  )
                }
              }
              if (isTimerScreen) {
                val payload = timerCopyPayload
                if (payload != null) {
                  CopyIconButton(
                    text = payload.text,
                    resetKey = payload.resetKey,
                    clipLabel = stringResource(R.string.timer_clip_label),
                    copyContentDescription = stringResource(R.string.timer_copy_cd),
                    copiedContentDescription = stringResource(R.string.timer_copied_cd),
                    isDarkTheme = isDarkTheme,
                    testTag = TimerTestTags.COPY_BUTTON,
                    enabled = !hideChromeInPlace,
                    modifier = hideChromeSemantics,
                  )
                }
                IconButton(
                  onClick = { isTimerFullscreen = true },
                  enabled = !hideChromeInPlace,
                  modifier = hideChromeSemantics.testTag(TimerTestTags.FULLSCREEN_BUTTON),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Fullscreen,
                    contentDescription = stringResource(R.string.action_fullscreen),
                  )
                }
              }
              IconButton(
                onClick = onOpenSettings,
                enabled = !hideChromeInPlace,
                modifier = hideChromeSemantics,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Settings,
                  contentDescription = stringResource(R.string.settings),
                )
              }
            },
          )
        }
      }
    },
    bottomBar = {
      if (!isTimerFullscreen) {
        Box(modifier = chromeModifier) {
          NavigationBar {
            AppDestination.entries.forEach { destination ->
              val label = stringResource(destination.labelRes)
              val selected =
                currentDestination?.hierarchy?.any { it.route == destination.route } == true
              NavigationBarItem(
                selected = selected,
                enabled = !hideChromeInPlace,
                modifier = hideChromeSemantics,
                onClick = {
                  tabNavController.navigate(destination.route) {
                    popUpTo(tabNavController.graph.findStartDestination().id) {
                      saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                icon = { Icon(imageVector = destination.icon, contentDescription = null) },
                label = { Text(text = label) },
              )
            }
          }
        }
      }
    },
  ) { innerPadding ->
    NavHost(
      navController = tabNavController,
      startDestination = AppDestination.Scrambler.route,
      modifier = Modifier.fillMaxSize(),
    ) {
      composable(route = AppDestination.Scrambler.route) {
        val scramblerViewModel: ScramblerViewModel = viewModel(factory = scramblerViewModelFactory)
        ScramblerScreen(
          viewModel = scramblerViewModel,
          isDarkTheme = isDarkTheme,
          onCopyPayloadChanged = { scramblerCopyPayload = it },
          modifier = Modifier.padding(innerPadding),
        )
      }
      composable(route = AppDestination.Algorithms.route) {
        val algorithmsViewModel: AlgorithmsViewModel =
          viewModel(factory = algorithmsViewModelFactory)
        AlgorithmsScreen(
          viewModel = algorithmsViewModel,
          isDarkTheme = isDarkTheme,
          modifier = Modifier.padding(innerPadding),
        )
      }
      composable(route = AppDestination.Timer.route) {
        val timerViewModel: TimerViewModel = viewModel(factory = timerViewModelFactory)
        TimerScreen(
          viewModel = timerViewModel,
          isDarkTheme = isDarkTheme,
          isFullscreen = isTimerFullscreen,
          onExitFullscreen = { isTimerFullscreen = false },
          onChromeHiddenChanged = { isTimerChromeHidden = it },
          onCopyPayloadChanged = { timerCopyPayload = it },
          modifier =
            if (isTimerFullscreen) {
              Modifier.fillMaxSize()
            } else {
              Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)
            },
        )
      }
    }
  }
}

private tailrec fun Context.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }
