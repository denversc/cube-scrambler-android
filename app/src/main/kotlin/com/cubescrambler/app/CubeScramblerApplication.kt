package com.cubescrambler.app

import android.app.Application
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.ViewModelProvider
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.data.SettingsRepository
import com.cubescrambler.app.ui.algorithms.AlgorithmsViewModel
import com.cubescrambler.app.ui.scrambler.ScramblerViewModel
import com.cubescrambler.app.ui.settings.SettingsViewModel
import com.cubescrambler.app.ui.theme.ThemeMode
import com.cubescrambler.app.ui.timer.TimerViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private val Context.settingsDataStore: DataStore<Preferences> by
  preferencesDataStore(
    name = "cube_scrambler_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
  )

/** Manual dependency injection container for app-scoped services and repositories. */
class AppContainer(
  val application: Application,
) {
  val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

  val persistScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  val settingsRepository: SettingsRepository =
    SettingsRepository(application.applicationContext.settingsDataStore)

  val settings: StateFlow<AppSettings> =
    settingsRepository.settings.stateIn(
      scope = applicationScope,
      started = SharingStarted.Eagerly,
      initialValue = AppSettings(),
    )

  val themeMode: StateFlow<ThemeMode> =
    settings
      .map { it.themeMode }
      .distinctUntilChanged()
      .stateIn(
        scope = applicationScope,
        started = SharingStarted.Eagerly,
        initialValue = AppSettings().themeMode,
      )

  val fullScreenEnabled: StateFlow<Boolean> =
    settings
      .map { it.fullScreenEnabled }
      .distinctUntilChanged()
      .stateIn(
        scope = applicationScope,
        started = SharingStarted.Eagerly,
        initialValue = AppSettings().fullScreenEnabled,
      )

  fun settingsViewModelFactory(): ViewModelProvider.Factory =
    SettingsViewModel.factory(
      settingsRepository = settingsRepository,
      initialSettings = { settings.value },
      persistScope = persistScope,
    )

  fun scramblerViewModelFactory(): ViewModelProvider.Factory =
    ScramblerViewModel.factory(
      settingsRepository = settingsRepository,
      persistScope = persistScope,
    )

  fun algorithmsViewModelFactory(): ViewModelProvider.Factory =
    AlgorithmsViewModel.factory(
      settingsRepository = settingsRepository,
      persistScope = persistScope,
    )

  fun timerViewModelFactory(): ViewModelProvider.Factory =
    TimerViewModel.factory(settings = settings)
}

class CubeScramblerApplication : Application() {
  lateinit var appContainer: AppContainer
    private set

  override fun onCreate() {
    super.onCreate()
    appContainer = AppContainer(this)
  }
}
