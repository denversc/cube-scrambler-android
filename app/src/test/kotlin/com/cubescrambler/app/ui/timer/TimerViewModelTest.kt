package com.cubescrambler.app.ui.timer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.CreationExtras
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.data.TimerLayout
import com.cubescrambler.app.data.TimerRotation
import com.cubescrambler.app.data.TimerStartMode
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TimerViewModelTest {
  private val mainDispatcher = StandardTestDispatcher()
  private val viewModelStores = mutableListOf<ViewModelStore>()

  private class FakeClock(initialMillis: Long = 1_000L) : MonotonicClock {
    private var currentNanos: Long = initialMillis * 1_000_000L

    override fun nowNanos(): Long = currentNanos

    fun advanceMillis(millis: Long) {
      currentNanos += millis * 1_000_000L
    }
  }

  private fun createViewModel(
    settings: MutableStateFlow<AppSettings>,
    clock: MonotonicClock = FakeClock(),
  ): TimerViewModel {
    val store = ViewModelStore().also(viewModelStores::add)
    val factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
          TimerViewModel(settings = settings, clock = clock) as T
      }
    return ViewModelProvider(store, factory)[TimerViewModel::class.java]
  }

  private fun TestScope.collectHaptics(viewModel: TimerViewModel): MutableList<TimerHapticEvent> {
    val events = mutableListOf<TimerHapticEvent>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      viewModel.hapticEvents.collect(events::add)
    }
    return events
  }

  @Before
  fun setUp() {
    Dispatchers.setMain(mainDispatcher)
  }

  @After
  fun tearDown() {
    viewModelStores.forEach { it.clear() }
    viewModelStores.clear()
    Dispatchers.resetMain()
  }

  @Test
  fun reflectsInitialSettingsSynchronously() {
    val settings =
      MutableStateFlow(
        AppSettings(
          timerLayout = TimerLayout.MINIMAL,
          timerStartMode = TimerStartMode.INSTANT,
          timerRotation = TimerRotation.DEG_90,
          timerDecimals = 2,
          timerShowWhileRunning = false,
          timerKeepScreenOn = false,
          timerHapticsEnabled = false,
        ),
      )
    val viewModel = createViewModel(settings)

    val state = viewModel.uiState.value
    state.phase shouldBe TimerPhase.IDLE
    state.stoppedDisplayText.shouldBeNull()
    viewModel.displayText.value shouldBe "0.00"
    state.layout shouldBe TimerLayout.MINIMAL
    state.startMode shouldBe TimerStartMode.INSTANT
    state.rotation shouldBe TimerRotation.DEG_90
    state.decimals shouldBe 2
    state.showWhileRunning.shouldBeFalse()
    state.keepScreenOn.shouldBeFalse()
    state.hapticsEnabled.shouldBeFalse()
    state.isChromeHidden.shouldBeFalse()
  }

  @Test
  fun drivesHoldDelayCoroutineAndCancelsOnEarlyRelease() =
    runTest(mainDispatcher) {
      val settings = MutableStateFlow(AppSettings(timerHoldTimeMillis = 800))
      val clock = FakeClock()
      val viewModel = createViewModel(settings, clock)
      val haptics = collectHaptics(viewModel)

      viewModel.onPadPointerDown(TimerPad.LEFT, 1L)
      viewModel.onPadPointerDown(TimerPad.RIGHT, 2L)
      viewModel.uiState.value.phase shouldBe TimerPhase.HOLDING
      viewModel.uiState.value.isChromeHidden.shouldBeTrue()

      advanceTimeBy(799L)
      runCurrent()
      viewModel.uiState.value.phase shouldBe TimerPhase.HOLDING
      haptics.shouldBeEmpty()

      // Release 1ms before arming -> cancelled and does not arm even after advancing time.
      viewModel.onPadPointerUp(TimerPad.LEFT, 1L)
      viewModel.uiState.value.phase shouldBe TimerPhase.IDLE
      viewModel.uiState.value.isChromeHidden.shouldBeFalse()
      advanceTimeBy(500L)
      runCurrent()
      viewModel.uiState.value.phase shouldBe TimerPhase.IDLE
      haptics.shouldBeEmpty()

      // Hold full 800ms -> arms and emits ARMED haptic.
      viewModel.onPadPointerDown(TimerPad.LEFT, 3L)
      advanceTimeBy(800L)
      runCurrent()
      viewModel.uiState.value.phase shouldBe TimerPhase.ARMED
      viewModel.uiState.value.isChromeHidden.shouldBeTrue()
      haptics shouldContainExactly listOf(TimerHapticEvent.ARMED)
    }

  @Test
  fun runsFullSolveWithFrameTicksHapticsAndShowWhileRunning() =
    runTest(mainDispatcher) {
      val settings =
        MutableStateFlow(
          AppSettings(
            timerHoldTimeMillis = 300,
            timerDecimals = 2,
            timerShowWhileRunning = false,
            timerHapticsEnabled = true,
          ),
        )
      val clock = FakeClock()
      val viewModel = createViewModel(settings, clock)
      val haptics = collectHaptics(viewModel)
      var uiStateEmissions = 0
      backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
        viewModel.uiState.collect { uiStateEmissions++ }
      }

      viewModel.onPadPointerDown(TimerPad.LEFT, 1L)
      viewModel.onPadPointerDown(TimerPad.RIGHT, 2L)
      advanceTimeBy(300L)
      runCurrent()

      viewModel.onPadPointerUp(TimerPad.LEFT, 1L)
      viewModel.onPadPointerUp(TimerPad.RIGHT, 2L)
      viewModel.uiState.value.phase shouldBe TimerPhase.RUNNING
      viewModel.uiState.value.isTimeHidden.shouldBeTrue()
      viewModel.uiState.value.stoppedDisplayText.shouldBeNull()
      viewModel.displayText.value shouldBe "-.--"
      viewModel.uiState.value.isChromeHidden.shouldBeTrue()

      // Frame ticks update displayText without emitting uiState while RUNNING.
      val emissionsBeforeHiddenTicks = uiStateEmissions
      clock.advanceMillis(7_659L)
      viewModel.onFrameTick()
      viewModel.displayText.value shouldBe "-.--"
      uiStateEmissions shouldBe emissionsBeforeHiddenTicks

      // Live toggle on showWhileRunning immediately reveals current clock time without a tick.
      clock.advanceMillis(100L)
      settings.value = settings.value.copy(timerShowWhileRunning = true)
      runCurrent()
      viewModel.displayText.value shouldBe "7.75"

      val emissionsBeforeVisibleTick = uiStateEmissions
      clock.advanceMillis(40L)
      viewModel.onFrameTick()
      viewModel.displayText.value shouldBe "7.79"
      uiStateEmissions shouldBe emissionsBeforeVisibleTick

      // Stop reveals final truncated time and emits STOPPED.
      clock.advanceMillis(20L)
      viewModel.onPadPointerDown(TimerPad.LEFT, 3L)
      viewModel.onPadPointerDown(TimerPad.RIGHT, 4L)
      val stopped = viewModel.uiState.value
      stopped.phase shouldBe TimerPhase.STOPPED
      stopped.stoppedDisplayText shouldBe "7.81"
      viewModel.displayText.value shouldBe "7.81"
      stopped.isChromeHidden.shouldBeFalse()
      stopped.solveId shouldBe 1L

      haptics shouldContainExactly
        listOf(TimerHapticEvent.ARMED, TimerHapticEvent.STARTED, TimerHapticEvent.STOPPED)
    }

  @Test
  fun suppressesHapticsWhenDisabled() =
    runTest(mainDispatcher) {
      val settings =
        MutableStateFlow(
          AppSettings(
            timerLayout = TimerLayout.MINIMAL,
            timerStartMode = TimerStartMode.INSTANT,
            timerHapticsEnabled = false,
          ),
        )
      val clock = FakeClock()
      val viewModel = createViewModel(settings, clock)
      val haptics = collectHaptics(viewModel)

      viewModel.onDeckPointerDown(1L)
      viewModel.onDeckPointerUp(1L)
      clock.advanceMillis(1_000L)
      viewModel.onDeckPointerDown(2L)
      viewModel.onDeckPointerUp(2L)
      advanceUntilIdle()

      haptics.shouldBeEmpty()
    }

  @Test
  fun lifecyclePauseCancelsPendingHoldWithoutStoppingRunning() =
    runTest(mainDispatcher) {
      val settings =
        MutableStateFlow(
          AppSettings(timerLayout = TimerLayout.MINIMAL, timerHoldTimeMillis = 500),
        )
      val clock = FakeClock()
      val viewModel = createViewModel(settings, clock)

      viewModel.onDeckPointerDown(1L)
      advanceTimeBy(250L)
      runCurrent()
      viewModel.onLifecyclePause()
      viewModel.uiState.value.phase shouldBe TimerPhase.IDLE

      advanceTimeBy(500L)
      runCurrent()
      viewModel.uiState.value.phase shouldBe TimerPhase.IDLE

      // Start running, then pause -> remains running.
      viewModel.onDeckPointerDown(2L)
      advanceTimeBy(500L)
      runCurrent()
      viewModel.onDeckPointerUp(2L)
      viewModel.uiState.value.phase shouldBe TimerPhase.RUNNING

      viewModel.onLifecyclePause()
      viewModel.uiState.value.phase shouldBe TimerPhase.RUNNING
    }

  @Test
  fun factoryCreatesViewModel() =
    runTest(mainDispatcher) {
      val settings = MutableStateFlow(AppSettings(timerDecimals = 1))
      val factory = TimerViewModel.factory(settings)
      val viewModel = factory.create(TimerViewModel::class, CreationExtras.Empty)
      advanceUntilIdle()
      viewModel.displayText.value shouldBe "0.0"
    }
}
