package com.cubescrambler.app.ui.timer

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.data.TimerLayout
import com.cubescrambler.app.data.TimerRotation
import com.cubescrambler.app.data.TimerStartMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** UI state rendered by [TimerScreen]. */
data class TimerUiState(
  val phase: TimerPhase = TimerPhase.IDLE,
  val stoppedDisplayText: String? = null,
  val solveId: Long = 0L,
  val isLeftPadPressed: Boolean = false,
  val isRightPadPressed: Boolean = false,
  val isDeckPressed: Boolean = false,
  val layout: TimerLayout = TimerLayout.PADS,
  val startMode: TimerStartMode = TimerStartMode.HOLD,
  val rotation: TimerRotation = TimerRotation.DEG_0,
  val decimals: Int = AppSettings.DEFAULT_TIMER_DECIMALS,
  val showWhileRunning: Boolean = true,
  val keepScreenOn: Boolean = true,
  val hapticsEnabled: Boolean = true,
) {
  /** `true` when the active running solve's digits should be masked. */
  val isTimeHidden: Boolean
    get() = phase == TimerPhase.RUNNING && !showWhileRunning

  /** `true` when navigation chrome and the fullscreen exit button should fade out and disable. */
  val isChromeHidden: Boolean
    get() = phase == TimerPhase.HOLDING || phase == TimerPhase.ARMED || phase == TimerPhase.RUNNING
}

/**
 * ViewModel owning the solve timer [TimerStateMachine], tokenized hold-delay coroutine, frame tick
 * updates, and optional haptic feedback events derived from live [AppSettings].
 */
class TimerViewModel(
  private val settings: StateFlow<AppSettings>,
  clock: MonotonicClock = MonotonicClock(SystemClock::elapsedRealtimeNanos),
) : ViewModel() {
  private var appliedSettings: AppSettings = settings.value

  private val stateMachine: TimerStateMachine = appliedSettings.let { initial ->
    TimerStateMachine(
      clock = clock,
      startMode = initial.timerStartMode,
      holdTimeMillis = initial.timerHoldTimeMillis,
      layout = initial.timerLayout,
    )
  }

  private val initialDisplayText = formatDisplayText(stateMachine.snapshot, appliedSettings)

  private val _uiState =
    MutableStateFlow(buildUiState(stateMachine.snapshot, appliedSettings, initialDisplayText))
  val uiState: StateFlow<TimerUiState> = _uiState.asStateFlow()

  private val _displayText = MutableStateFlow(initialDisplayText)
  val displayText: StateFlow<String> = _displayText.asStateFlow()

  private val _hapticEvents = MutableSharedFlow<TimerHapticEvent>(extraBufferCapacity = 8)
  val hapticEvents: SharedFlow<TimerHapticEvent> = _hapticEvents.asSharedFlow()

  private var holdJob: Job? = null

  init {
    viewModelScope.launch {
      settings.collect { currentSettings ->
        val wasHiddenWhileRunning =
          stateMachine.snapshot.phase == TimerPhase.RUNNING &&
            !appliedSettings.timerShowWhileRunning
        appliedSettings = currentSettings
        val transition =
          stateMachine.updateConfig(
            startMode = currentSettings.timerStartMode,
            holdTimeMillis = currentSettings.timerHoldTimeMillis,
            layout = currentSettings.timerLayout,
          )
        val effectiveTransition =
          if (
            wasHiddenWhileRunning &&
              currentSettings.timerShowWhileRunning &&
              transition.snapshot.phase == TimerPhase.RUNNING
          ) {
            transition.copy(snapshot = stateMachine.onFrameTick().snapshot)
          } else {
            transition
          }
        applyTransition(effectiveTransition)
      }
    }
  }

  fun onPadPointerDown(
    pad: TimerPad,
    pointerId: Long,
  ) {
    applyTransition(stateMachine.onPadPointerDown(pad, pointerId))
  }

  fun onPadPointerUp(
    pad: TimerPad,
    pointerId: Long,
  ) {
    applyTransition(stateMachine.onPadPointerUp(pad, pointerId))
  }

  fun onPadPointerCancel(
    pad: TimerPad,
    pointerId: Long,
  ) {
    applyTransition(stateMachine.onPadPointerCancel(pad, pointerId))
  }

  fun onDeckPointerDown(pointerId: Long) {
    applyTransition(stateMachine.onDeckPointerDown(pointerId))
  }

  fun onDeckPointerUp(pointerId: Long) {
    applyTransition(stateMachine.onDeckPointerUp(pointerId))
  }

  fun onDeckPointerCancel(pointerId: Long) {
    applyTransition(stateMachine.onDeckPointerCancel(pointerId))
  }

  /** Driven by Compose `withFrameNanos` while [TimerPhase.RUNNING] and digits are visible. */
  fun onFrameTick() {
    val transition = stateMachine.onFrameTick()
    val nextDisplayText = formatDisplayText(transition.snapshot, appliedSettings)
    if (nextDisplayText != _displayText.value) {
      _displayText.value = nextDisplayText
    }
  }

  /** Cancels any pending hold/arm on lifecycle `ON_PAUSE` without interrupting a running solve. */
  fun onLifecyclePause() {
    applyTransition(stateMachine.onPause())
  }

  private fun applyTransition(transition: TimerTransition) {
    val currentSettings = appliedSettings
    when (val action = transition.holdAction) {
      HoldAction.None -> Unit
      HoldAction.Cancel -> {
        holdJob?.cancel()
        holdJob = null
      }
      is HoldAction.Schedule -> {
        holdJob?.cancel()
        val schedule = action.schedule
        holdJob = viewModelScope.launch {
          delay(schedule.delayMillis)
          applyTransition(stateMachine.onHoldElapsed(schedule.token))
        }
      }
    }

    val nextDisplayText = formatDisplayText(transition.snapshot, currentSettings)
    if (nextDisplayText != _displayText.value) {
      _displayText.value = nextDisplayText
    }

    val nextState = buildUiState(transition.snapshot, currentSettings, nextDisplayText)
    if (nextState != _uiState.value) {
      _uiState.value = nextState
    }

    val haptic = transition.hapticEvent
    if (haptic != null && currentSettings.timerHapticsEnabled) {
      _hapticEvents.tryEmit(haptic)
    }
  }

  private fun formatDisplayText(
    snapshot: TimerSnapshot,
    currentSettings: AppSettings,
  ): String {
    val decimals = currentSettings.timerDecimals
    val isHidden = snapshot.phase == TimerPhase.RUNNING && !currentSettings.timerShowWhileRunning
    return if (isHidden) {
      TimerFormatter.hiddenPlaceholder(decimals)
    } else {
      TimerFormatter.formatTime(snapshot.elapsedMillis, decimals)
    }
  }

  private fun buildUiState(
    snapshot: TimerSnapshot,
    currentSettings: AppSettings,
    displayText: String,
  ): TimerUiState =
    TimerUiState(
      phase = snapshot.phase,
      stoppedDisplayText = if (snapshot.phase == TimerPhase.STOPPED) displayText else null,
      solveId = snapshot.solveId,
      isLeftPadPressed = snapshot.isLeftPadPressed,
      isRightPadPressed = snapshot.isRightPadPressed,
      isDeckPressed = snapshot.isDeckPressed,
      layout = currentSettings.timerLayout,
      startMode = currentSettings.timerStartMode,
      rotation = currentSettings.timerRotation,
      decimals = currentSettings.timerDecimals,
      showWhileRunning = currentSettings.timerShowWhileRunning,
      keepScreenOn = currentSettings.timerKeepScreenOn,
      hapticsEnabled = currentSettings.timerHapticsEnabled,
    )

  companion object {
    /** Creates a [ViewModelProvider.Factory] backed by [settings]. */
    fun factory(settings: StateFlow<AppSettings>): ViewModelProvider.Factory = viewModelFactory {
      initializer { TimerViewModel(settings = settings) }
    }
  }
}
