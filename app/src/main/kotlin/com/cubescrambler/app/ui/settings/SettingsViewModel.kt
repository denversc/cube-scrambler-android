package com.cubescrambler.app.ui.settings

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.data.ScramblerCubeStyle
import com.cubescrambler.app.data.ScramblerCubeViewMode
import com.cubescrambler.app.data.SettingsRepository
import com.cubescrambler.app.data.TimerLayout
import com.cubescrambler.app.data.TimerRotation
import com.cubescrambler.app.data.TimerStartMode
import com.cubescrambler.app.ui.theme.ThemeMode
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One-shot UI events emitted by [SettingsViewModel]. */
sealed interface SettingsEvent {
  data object ShowResetUndoSnackbar : SettingsEvent
}

/**
 * ViewModel for the Settings screen, exposing current [AppSettings], IO-safe preference mutators,
 * and a Reset-to-Defaults flow backed by an in-memory Undo snapshot.
 */
class SettingsViewModel(
  private val settingsRepository: SettingsRepository,
  initialSettings: AppSettings = AppSettings(),
  private val persistScope: CoroutineScope? = null,
  private val onError: (String, IOException) -> Unit = { msg, e -> Log.w(TAG, msg, e) },
) : ViewModel() {
  private val writeScope: CoroutineScope
    get() = persistScope ?: viewModelScope

  val settings: StateFlow<AppSettings> =
    settingsRepository.settings.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = initialSettings,
    )

  private val _events = Channel<SettingsEvent>(Channel.BUFFERED)
  val events: Flow<SettingsEvent> = _events.receiveAsFlow()

  private var lastResetSnapshot: AppSettings? = null

  fun setThemeMode(mode: ThemeMode) {
    enqueueWrite("Failed to persist theme mode") { settingsRepository.setThemeMode(mode) }
  }

  fun setScramblerTextScale(scale: Int) {
    enqueueWrite("Failed to persist scrambler text scale") {
      settingsRepository.setScramblerTextScale(scale)
    }
  }

  fun setScramblerCubeScale(scale: Int) {
    enqueueWrite("Failed to persist scrambler cube scale") {
      settingsRepository.setScramblerCubeScale(scale)
    }
  }

  fun setScramblerCubeViewMode(mode: ScramblerCubeViewMode) {
    enqueueWrite("Failed to persist scrambler cube view mode") {
      settingsRepository.setScramblerCubeViewMode(mode)
    }
  }

  fun setScramblerCubeStyle(style: ScramblerCubeStyle) {
    enqueueWrite("Failed to persist scrambler cube style") {
      settingsRepository.setScramblerCubeStyle(style)
    }
  }

  fun setAlgorithmCubeScale(scale: Int) {
    enqueueWrite("Failed to persist algorithm cube scale") {
      settingsRepository.setAlgorithmCubeScale(scale)
    }
  }

  fun setAlgorithmTextScale(scale: Int) {
    enqueueWrite("Failed to persist algorithm text scale") {
      settingsRepository.setAlgorithmTextScale(scale)
    }
  }

  fun setTimerStartMode(mode: TimerStartMode) {
    enqueueWrite("Failed to persist timer start mode") {
      settingsRepository.setTimerStartMode(mode)
    }
  }

  fun setTimerHoldTimeMillis(millis: Int) {
    val clamped =
      millis.coerceIn(
        AppSettings.MIN_TIMER_HOLD_TIME_MILLIS,
        AppSettings.MAX_TIMER_HOLD_TIME_MILLIS,
      )
    enqueueWrite("Failed to persist timer hold time") {
      settingsRepository.setTimerHoldTimeMillis(clamped)
    }
  }

  fun setTimerLayout(layout: TimerLayout) {
    enqueueWrite("Failed to persist timer layout") { settingsRepository.setTimerLayout(layout) }
  }

  fun setTimerRotation(rotation: TimerRotation) {
    enqueueWrite("Failed to persist timer rotation") {
      settingsRepository.setTimerRotation(rotation)
    }
  }

  fun setTimerDecimals(decimals: Int) {
    val clamped = decimals.coerceIn(AppSettings.MIN_TIMER_DECIMALS, AppSettings.MAX_TIMER_DECIMALS)
    enqueueWrite("Failed to persist timer decimals") {
      settingsRepository.setTimerDecimals(clamped)
    }
  }

  fun setTimerHideWhileRunning(hide: Boolean) {
    enqueueWrite("Failed to persist timer hide-while-running setting") {
      settingsRepository.setTimerHideWhileRunning(hide)
    }
  }

  fun setTimerKeepScreenOn(keepScreenOn: Boolean) {
    enqueueWrite("Failed to persist timer keep-screen-on setting") {
      settingsRepository.setTimerKeepScreenOn(keepScreenOn)
    }
  }

  fun setTimerHapticsEnabled(enabled: Boolean) {
    enqueueWrite("Failed to persist timer haptics setting") {
      settingsRepository.setTimerHapticsEnabled(enabled)
    }
  }

  fun resetToDefaults() {
    val resetDeferred = writeScope.async {
      try {
        Result.success(settingsRepository.resetToDefaults())
      } catch (e: IOException) {
        onError("Failed to reset settings to defaults", e)
        Result.failure(e)
      }
    }
    viewModelScope.launch {
      val previous = resetDeferred.await().getOrNull() ?: return@launch
      if (lastResetSnapshot == null || previous.copy(lastScramble = null) != AppSettings()) {
        lastResetSnapshot = previous
      }
      _events.send(SettingsEvent.ShowResetUndoSnackbar)
    }
  }

  fun undoReset() {
    val snapshot = lastResetSnapshot ?: return
    lastResetSnapshot = null
    val restoreDeferred = writeScope.async {
      try {
        settingsRepository.restoreSettings(snapshot)
        true
      } catch (e: IOException) {
        onError("Failed to restore previous settings", e)
        false
      }
    }
    viewModelScope.launch {
      val succeeded = restoreDeferred.await()
      if (!succeeded && lastResetSnapshot == null) {
        lastResetSnapshot = snapshot
      }
    }
  }

  private fun enqueueWrite(errorMessage: String, block: suspend () -> Unit) {
    val deferred = writeScope.async {
      try {
        block()
      } catch (e: IOException) {
        onError(errorMessage, e)
      }
    }
    viewModelScope.launch { deferred.await() }
  }

  companion object {
    private const val TAG = "SettingsViewModel"

    fun factory(
      settingsRepository: SettingsRepository,
      initialSettings: () -> AppSettings,
      persistScope: CoroutineScope? = null,
    ): ViewModelProvider.Factory = viewModelFactory {
      initializer {
        SettingsViewModel(
          settingsRepository = settingsRepository,
          initialSettings = initialSettings(),
          persistScope = persistScope,
        )
      }
    }
  }
}
