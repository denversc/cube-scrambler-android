package com.cubescrambler.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cubescrambler.app.ui.CubeScramblerApp
import com.cubescrambler.app.ui.theme.CubeScramblerTheme
import com.cubescrambler.app.ui.theme.isDarkTheme

class MainActivity : ComponentActivity() {
  private var currentUseDarkTheme = false
  private var keepFullScreen = true

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val appContainer = (application as CubeScramblerApplication).appContainer
    currentUseDarkTheme = appContainer.themeMode.value.isDarkTheme(resources.configuration)
    keepFullScreen = appContainer.fullScreenEnabled.value
    applyEdgeToEdge()
    setContent {
      val themeMode by appContainer.themeMode.collectAsStateWithLifecycle()
      val fullScreenEnabled by appContainer.fullScreenEnabled.collectAsStateWithLifecycle()
      val useDarkTheme = themeMode.isDarkTheme()

      DisposableEffect(useDarkTheme) {
        currentUseDarkTheme = useDarkTheme
        applyEdgeToEdge()
        onDispose {}
      }

      CubeScramblerTheme(darkTheme = useDarkTheme) {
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
          fullScreenEnabled = fullScreenEnabled,
          onFullScreenChanged = { enabled ->
            keepFullScreen = enabled
            applyFullScreen(enabled)
          },
        )
      }
    }
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (hasFocus) {
      applyFullScreen(enabled = keepFullScreen)
    }
  }

  private fun applyEdgeToEdge() {
    val barStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { currentUseDarkTheme }
    enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
  }

  private fun applyFullScreen(enabled: Boolean) {
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    if (enabled) {
      controller.systemBarsBehavior =
        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      controller.hide(WindowInsetsCompat.Type.statusBars())
    } else {
      controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
      controller.show(WindowInsetsCompat.Type.statusBars())
    }
  }
}
