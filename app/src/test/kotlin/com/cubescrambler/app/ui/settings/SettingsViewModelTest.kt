package com.cubescrambler.app.ui.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.CreationExtras
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.data.ScramblerCubeViewMode
import com.cubescrambler.app.data.SettingsRepository
import com.cubescrambler.app.data.TimerLayout
import com.cubescrambler.app.data.TimerRotation
import com.cubescrambler.app.data.TimerStartMode
import com.cubescrambler.app.ui.components.snapScaleToStep
import com.cubescrambler.app.ui.components.stepDownHoldTimeMillis
import com.cubescrambler.app.ui.components.stepDownScale
import com.cubescrambler.app.ui.components.stepUpHoldTimeMillis
import com.cubescrambler.app.ui.components.stepUpScale
import com.cubescrambler.app.ui.theme.ThemeMode
import com.cubescrambler.cube.Move
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
  private val mainDispatcher = StandardTestDispatcher()
  private val viewModelStores = mutableListOf<ViewModelStore>()

  private class InMemoryDataStore(
    var failWrites: Boolean = false,
  ) : DataStore<Preferences> {
    private val mutex = Mutex()
    private val state = MutableStateFlow(emptyPreferences())
    private val writeGates = ArrayDeque<CompletableDeferred<Unit>>()
    var updateCount: Int = 0
      private set

    override val data: Flow<Preferences> = state

    fun enqueueWriteGate(): CompletableDeferred<Unit> =
      CompletableDeferred<Unit>().also(writeGates::addLast)

    override suspend fun updateData(
      transform: suspend (t: Preferences) -> Preferences,
    ): Preferences = mutex.withLock {
      writeGates.removeFirstOrNull()?.await()
      updateCount++
      if (failWrites) throw IOException("simulated disk failure")
      val updated = transform(state.value)
      state.value = updated
      return updated
    }
  }

  private fun createViewModelWithStore(
    repository: SettingsRepository,
    initialSettings: AppSettings = AppSettings(),
    persistScope: CoroutineScope? = null,
    onError: (String, IOException) -> Unit = { _, e -> throw e },
  ): Pair<SettingsViewModel, ViewModelStore> {
    val store = ViewModelStore().also(viewModelStores::add)
    val factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
          SettingsViewModel(
            settingsRepository = repository,
            initialSettings = initialSettings,
            persistScope = persistScope,
            onError = onError,
          )
            as T
      }
    return ViewModelProvider(store, factory)[SettingsViewModel::class.java] to store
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
  fun snapScaleToStepSnapsToTwentyFivePercentBoundariesAndClamps() {
    snapScaleToStep(50f) shouldBe 50
    snapScaleToStep(75f) shouldBe 75
    snapScaleToStep(100f) shouldBe 100
    snapScaleToStep(125f) shouldBe 125
    snapScaleToStep(150f) shouldBe 150
    snapScaleToStep(175f) shouldBe 175
    snapScaleToStep(200f) shouldBe 200

    snapScaleToStep(62.4f) shouldBe 50
    snapScaleToStep(62.5f) shouldBe 75
    snapScaleToStep(87.6f) shouldBe 100
    snapScaleToStep(112.4f) shouldBe 100
    snapScaleToStep(137.5f) shouldBe 150

    snapScaleToStep(-100f) shouldBe AppSettings.MIN_SCALE
    snapScaleToStep(0f) shouldBe AppSettings.MIN_SCALE
    snapScaleToStep(250f) shouldBe AppSettings.MAX_SCALE
    snapScaleToStep(Float.NEGATIVE_INFINITY) shouldBe AppSettings.MIN_SCALE
    snapScaleToStep(Float.POSITIVE_INFINITY) shouldBe AppSettings.MAX_SCALE
    snapScaleToStep(Float.NaN) shouldBe AppSettings.DEFAULT_SCALE
  }

  @Test
  fun stepDownScaleDecrementsByTwentyFivePercentAndClamps() {
    stepDownScale(20) shouldBe 50
    stepDownScale(50) shouldBe 50
    stepDownScale(75) shouldBe 50
    stepDownScale(100) shouldBe 75
    stepDownScale(125) shouldBe 100
    stepDownScale(150) shouldBe 125
    stepDownScale(175) shouldBe 150
    stepDownScale(200) shouldBe 175
    stepDownScale(250) shouldBe 175

    stepDownScale(110) shouldBe 100
    stepDownScale(120) shouldBe 100
  }

  @Test
  fun stepUpScaleIncrementsByTwentyFivePercentAndClamps() {
    stepUpScale(20) shouldBe 75
    stepUpScale(50) shouldBe 75
    stepUpScale(75) shouldBe 100
    stepUpScale(100) shouldBe 125
    stepUpScale(125) shouldBe 150
    stepUpScale(150) shouldBe 175
    stepUpScale(175) shouldBe 200
    stepUpScale(200) shouldBe 200
    stepUpScale(250) shouldBe 200

    stepUpScale(60) shouldBe 75
    stepUpScale(110) shouldBe 125

    snapScaleToStep(500f, AppSettings.MAX_SCRAMBLER_CUBE_SCALE) shouldBe 500
    snapScaleToStep(950f, AppSettings.MAX_SCRAMBLER_CUBE_SCALE) shouldBe 900
    stepUpScale(200, AppSettings.MAX_SCRAMBLER_CUBE_SCALE) shouldBe 225
    stepUpScale(875, AppSettings.MAX_SCRAMBLER_CUBE_SCALE) shouldBe 900
    stepUpScale(900, AppSettings.MAX_SCRAMBLER_CUBE_SCALE) shouldBe 900
    stepDownScale(900, AppSettings.MAX_SCRAMBLER_CUBE_SCALE) shouldBe 875
    stepDownScale(950, AppSettings.MAX_SCRAMBLER_CUBE_SCALE) shouldBe 875
  }

  @Test
  fun stepDownHoldTimeMillisDecrementsByOneHundredMillisAndClamps() {
    stepDownHoldTimeMillis(-500) shouldBe 0
    stepDownHoldTimeMillis(0) shouldBe 0
    stepDownHoldTimeMillis(100) shouldBe 0
    stepDownHoldTimeMillis(800) shouldBe 700
    stepDownHoldTimeMillis(1_000) shouldBe 900
    stepDownHoldTimeMillis(10_000) shouldBe 9_900
    stepDownHoldTimeMillis(12_000) shouldBe 9_900

    stepDownHoldTimeMillis(850) shouldBe 800
    stepDownHoldTimeMillis(150) shouldBe 100
    stepDownHoldTimeMillis(50) shouldBe 0
  }

  @Test
  fun stepUpHoldTimeMillisIncrementsByOneHundredMillisAndClamps() {
    stepUpHoldTimeMillis(-500) shouldBe 100
    stepUpHoldTimeMillis(0) shouldBe 100
    stepUpHoldTimeMillis(100) shouldBe 200
    stepUpHoldTimeMillis(800) shouldBe 900
    stepUpHoldTimeMillis(9_900) shouldBe 10_000
    stepUpHoldTimeMillis(10_000) shouldBe 10_000
    stepUpHoldTimeMillis(12_000) shouldBe 10_000

    stepUpHoldTimeMillis(50) shouldBe 100
    stepUpHoldTimeMillis(850) shouldBe 900
    stepUpHoldTimeMillis(9_950) shouldBe 10_000
  }

  @Test
  fun mutatorsPersistThemeAndScramblerScales() =
    runTest(mainDispatcher) {
      val repository = SettingsRepository(InMemoryDataStore())
      val errors = mutableListOf<Pair<String, IOException>>()
      val viewModel = SettingsViewModel(repository, onError = { msg, e -> errors += msg to e })
      val collectJob =
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
          viewModel.settings.collect {}
        }

      viewModel.setThemeMode(ThemeMode.DARK)
      viewModel.setScramblerTextScale(150)
      viewModel.setScramblerCubeScale(75)
      viewModel.setScramblerCubeViewMode(ScramblerCubeViewMode.SINGLE_FACE)
      advanceUntilIdle()

      val persisted = repository.settings.first()
      persisted.themeMode shouldBe ThemeMode.DARK
      persisted.scramblerTextScale shouldBe 150
      persisted.scramblerCubeScale shouldBe 75
      persisted.scramblerCubeViewMode shouldBe ScramblerCubeViewMode.SINGLE_FACE
      viewModel.settings.value shouldBe persisted

      viewModel.setScramblerCubeViewMode(ScramblerCubeViewMode.CUBE_3D)
      advanceUntilIdle()
      repository.settings.first().scramblerCubeViewMode shouldBe ScramblerCubeViewMode.CUBE_3D
      viewModel.settings.value.scramblerCubeViewMode shouldBe ScramblerCubeViewMode.CUBE_3D
      errors.shouldBeEmpty()
      collectJob.cancel()
    }

  @Test
  fun algorithmScaleMutatorsPersistAndClampValues() =
    runTest(mainDispatcher) {
      val repository = SettingsRepository(InMemoryDataStore())
      val errors = mutableListOf<Pair<String, IOException>>()
      val viewModel = SettingsViewModel(repository, onError = { msg, e -> errors += msg to e })
      val collectJob =
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
          viewModel.settings.collect {}
        }

      viewModel.setAlgorithmCubeScale(125)
      viewModel.setAlgorithmTextScale(175)
      advanceUntilIdle()

      repository.settings.first().algorithmCubeScale shouldBe 125
      repository.settings.first().algorithmTextScale shouldBe 175
      viewModel.settings.value.algorithmCubeScale shouldBe 125
      viewModel.settings.value.algorithmTextScale shouldBe 175

      viewModel.setAlgorithmCubeScale(AppSettings.MIN_SCALE - 25)
      viewModel.setAlgorithmTextScale(AppSettings.MAX_SCALE + 25)
      advanceUntilIdle()

      repository.settings.first().algorithmCubeScale shouldBe AppSettings.MIN_SCALE
      repository.settings.first().algorithmTextScale shouldBe AppSettings.MAX_SCALE
      viewModel.settings.value.algorithmCubeScale shouldBe AppSettings.MIN_SCALE
      viewModel.settings.value.algorithmTextScale shouldBe AppSettings.MAX_SCALE

      viewModel.setAlgorithmCubeScale(AppSettings.MAX_SCALE + 100)
      viewModel.setAlgorithmTextScale(AppSettings.MIN_SCALE - 100)
      advanceUntilIdle()

      repository.settings.first().algorithmCubeScale shouldBe AppSettings.MAX_SCALE
      repository.settings.first().algorithmTextScale shouldBe AppSettings.MIN_SCALE
      viewModel.settings.value.algorithmCubeScale shouldBe AppSettings.MAX_SCALE
      viewModel.settings.value.algorithmTextScale shouldBe AppSettings.MIN_SCALE
      errors.shouldBeEmpty()
      collectJob.cancel()
    }

  @Test
  fun resetToDefaultsAndUndoResetRestoreAlgorithmScalesAndCollapseFlags() =
    runTest(mainDispatcher) {
      val repository = SettingsRepository(InMemoryDataStore())
      val viewModel = SettingsViewModel(repository, onError = { _, e -> throw e })

      viewModel.setAlgorithmCubeScale(150)
      viewModel.setAlgorithmTextScale(75)
      advanceUntilIdle()
      repository.setAlgOllEdgesCollapsed(true)
      repository.setAlgOllCornersCollapsed(false)
      repository.setAlgPllCornersCollapsed(true)
      repository.setAlgPllEdgesCollapsed(true)

      viewModel.resetToDefaults()
      advanceUntilIdle()

      val afterReset = repository.settings.first()
      afterReset.algorithmCubeScale shouldBe AppSettings.DEFAULT_SCALE
      afterReset.algorithmTextScale shouldBe AppSettings.DEFAULT_SCALE
      afterReset.algOllEdgesCollapsed shouldBe false
      afterReset.algOllCornersCollapsed shouldBe false
      afterReset.algPllCornersCollapsed shouldBe false
      afterReset.algPllEdgesCollapsed shouldBe false

      viewModel.undoReset()
      advanceUntilIdle()

      val afterUndo = repository.settings.first()
      afterUndo.algorithmCubeScale shouldBe 150
      afterUndo.algorithmTextScale shouldBe 75
      afterUndo.algOllEdgesCollapsed shouldBe true
      afterUndo.algOllCornersCollapsed shouldBe false
      afterUndo.algPllCornersCollapsed shouldBe true
      afterUndo.algPllEdgesCollapsed shouldBe true
    }

  @Test
  fun resetToDefaultsEmitsUndoEventAndUndoRestoresSnapshotPreservingLastScramble() =
    runTest(mainDispatcher) {
      val repository = SettingsRepository(InMemoryDataStore())
      val initialScramble = listOf(Move.R, Move.U_PRIME, Move.F2)
      val customized =
        AppSettings(
          themeMode = ThemeMode.DARK,
          lastScramble = initialScramble,
          scramblerTextScale = 175,
          scramblerCubeScale = 50,
          scramblerCubeViewMode = ScramblerCubeViewMode.SINGLE_FACE,
          algorithmCubeScale = 125,
          algorithmTextScale = 150,
          algOllEdgesCollapsed = true,
          algOllCornersCollapsed = true,
          algPllCornersCollapsed = true,
          algPllEdgesCollapsed = true,
          timerStartMode = TimerStartMode.INSTANT,
          timerHoldTimeMillis = 1_200,
          timerLayout = TimerLayout.MINIMAL,
          timerRotation = TimerRotation.DEG_180,
          timerDecimals = 1,
          timerHideWhileRunning = true,
          timerKeepScreenOn = false,
          timerHapticsEnabled = false,
        )
      repository.setLastScramble(initialScramble)
      repository.restoreSettings(customized)

      val viewModel = SettingsViewModel(repository, onError = { _, e -> throw e })
      val events = mutableListOf<SettingsEvent>()
      val eventsJob =
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
          viewModel.events.collect { events += it }
        }

      viewModel.resetToDefaults()
      advanceUntilIdle()

      repository.settings.first() shouldBe AppSettings(lastScramble = initialScramble)
      events shouldContainExactly listOf(SettingsEvent.ShowResetUndoSnackbar)

      // Simulate a new scramble generated before tapping Undo.
      val updatedScramble = listOf(Move.L2, Move.D, Move.B_PRIME)
      repository.setLastScramble(updatedScramble)

      viewModel.undoReset()
      advanceUntilIdle()

      repository.settings.first() shouldBe customized.copy(lastScramble = updatedScramble)

      // Subsequent undo after snapshot was cleared is a no-op.
      viewModel.setThemeMode(ThemeMode.LIGHT)
      advanceUntilIdle()
      viewModel.undoReset()
      advanceUntilIdle()
      repository.settings.first().themeMode shouldBe ThemeMode.LIGHT

      eventsJob.cancel()
    }

  @Test
  fun undoResetWithoutPriorResetIsNoOp() =
    runTest(mainDispatcher) {
      val repository = SettingsRepository(InMemoryDataStore())
      repository.setThemeMode(ThemeMode.LIGHT)
      val viewModel = SettingsViewModel(repository, onError = { _, e -> throw e })

      viewModel.undoReset()
      advanceUntilIdle()

      repository.settings.first().themeMode shouldBe ThemeMode.LIGHT
    }

  @Test
  fun ioExceptionsAreReportedViaOnErrorWithoutCrashing() =
    runTest(mainDispatcher) {
      val store = InMemoryDataStore(failWrites = true)
      val repository = SettingsRepository(store)
      val errors = mutableListOf<Pair<String, IOException>>()
      val viewModel = SettingsViewModel(repository, onError = { msg, e -> errors += msg to e })
      val events = mutableListOf<SettingsEvent>()
      val eventsJob =
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
          viewModel.events.collect { events += it }
        }

      viewModel.setThemeMode(ThemeMode.DARK)
      viewModel.setScramblerTextScale(125)
      viewModel.setScramblerCubeScale(150)
      viewModel.setScramblerCubeViewMode(ScramblerCubeViewMode.SINGLE_FACE)
      viewModel.setAlgorithmCubeScale(125)
      viewModel.setAlgorithmTextScale(175)
      viewModel.resetToDefaults()
      advanceUntilIdle()

      errors shouldHaveSize 7
      events.shouldBeEmpty()

      // Succeed reset so a snapshot is saved, then fail undo.
      store.failWrites = false
      repository.setThemeMode(ThemeMode.LIGHT)
      repository.settings.first().themeMode shouldBe ThemeMode.LIGHT
      viewModel.resetToDefaults()
      advanceUntilIdle()
      errors shouldHaveSize 7
      repository.settings.first().themeMode shouldBe ThemeMode.SYSTEM
      events shouldContainExactly listOf(SettingsEvent.ShowResetUndoSnackbar)

      store.failWrites = true
      viewModel.undoReset()
      advanceUntilIdle()
      errors shouldHaveSize 8

      eventsJob.cancel()
    }

  @Test
  fun factorySuppliesInitialSettings() =
    runTest(mainDispatcher) {
      val repository = SettingsRepository(InMemoryDataStore())
      val initial = AppSettings(themeMode = ThemeMode.DARK, scramblerTextScale = 150)
      val factory = SettingsViewModel.factory(repository, initialSettings = { initial })

      val viewModel = factory.create(SettingsViewModel::class, CreationExtras.Empty)

      viewModel.settings.value shouldBe initial
    }

  @Test
  fun doubleTappingResetToDefaultsPreservesOriginalSnapshotForUndo() =
    runTest(mainDispatcher) {
      val store = InMemoryDataStore()
      val repository = SettingsRepository(store)
      val scramble = listOf(Move.R, Move.U2, Move.F_PRIME)
      repository.setLastScramble(scramble)
      repository.setThemeMode(ThemeMode.DARK)
      repository.setScramblerTextScale(150)
      repository.setScramblerCubeScale(75)

      val (viewModel, _) = createViewModelWithStore(repository)
      val firstGate = store.enqueueWriteGate()

      viewModel.resetToDefaults()
      viewModel.resetToDefaults()
      firstGate.complete(Unit)
      advanceUntilIdle()

      repository.settings.first() shouldBe AppSettings(lastScramble = scramble)

      // Double-tapping undo must also launch only a single restore.
      val updatesBeforeUndo = store.updateCount
      val undoGate = store.enqueueWriteGate()
      viewModel.undoReset()
      viewModel.undoReset()
      undoGate.complete(Unit)
      advanceUntilIdle()

      store.updateCount shouldBe updatesBeforeUndo + 1
      repository.settings.first() shouldBe
        AppSettings(
          themeMode = ThemeMode.DARK,
          lastScramble = scramble,
          scramblerTextScale = 150,
          scramblerCubeScale = 75,
        )
    }

  @Test
  fun setThemeModeImmediatelyFollowedByResetCapturesUpdatedModeAtomically() =
    runTest(mainDispatcher) {
      val store = InMemoryDataStore()
      val repository = SettingsRepository(store)
      repository.setThemeMode(ThemeMode.LIGHT)

      val (viewModel, _) = createViewModelWithStore(repository)
      val writeGate = store.enqueueWriteGate()

      viewModel.setThemeMode(ThemeMode.DARK)
      viewModel.resetToDefaults()
      writeGate.complete(Unit)
      advanceUntilIdle()

      repository.settings.first().themeMode shouldBe ThemeMode.SYSTEM

      viewModel.undoReset()
      advanceUntilIdle()

      repository.settings.first().themeMode shouldBe ThemeMode.DARK
    }

  @Test
  fun clearingViewModelStoreImmediatelyAfterMutatorAndUndoStillPersistsViaPersistScope() =
    runTest(mainDispatcher) {
      val store = InMemoryDataStore()
      val repository = SettingsRepository(store)
      val (viewModel1, vmStore1) =
        createViewModelWithStore(repository, persistScope = backgroundScope)

      val mutatorGate = store.enqueueWriteGate()
      viewModel1.setThemeMode(ThemeMode.DARK)
      vmStore1.clear()
      mutatorGate.complete(Unit)
      advanceUntilIdle()

      repository.settings.first().themeMode shouldBe ThemeMode.DARK

      val (viewModel2, vmStore2) =
        createViewModelWithStore(repository, persistScope = backgroundScope)
      viewModel2.resetToDefaults()
      advanceUntilIdle()
      repository.settings.first().themeMode shouldBe ThemeMode.SYSTEM

      val undoGate = store.enqueueWriteGate()
      viewModel2.undoReset()
      vmStore2.clear()
      undoGate.complete(Unit)
      advanceUntilIdle()

      repository.settings.first().themeMode shouldBe ThemeMode.DARK
    }

  @Test
  fun timerMutatorsPersistAllEightSettings() =
    runTest(mainDispatcher) {
      val repository = SettingsRepository(InMemoryDataStore())
      val errors = mutableListOf<Pair<String, IOException>>()
      val viewModel = SettingsViewModel(repository, onError = { msg, e -> errors += msg to e })
      val collectJob =
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
          viewModel.settings.collect {}
        }

      viewModel.setTimerStartMode(TimerStartMode.INSTANT)
      viewModel.setTimerHoldTimeMillis(1_500)
      viewModel.setTimerLayout(TimerLayout.MINIMAL)
      viewModel.setTimerRotation(TimerRotation.DEG_270)
      viewModel.setTimerDecimals(2)
      viewModel.setTimerHideWhileRunning(true)
      viewModel.setTimerKeepScreenOn(false)
      viewModel.setTimerHapticsEnabled(false)
      advanceUntilIdle()

      val persisted = repository.settings.first()
      persisted.timerStartMode shouldBe TimerStartMode.INSTANT
      persisted.timerHoldTimeMillis shouldBe 1_500
      persisted.timerLayout shouldBe TimerLayout.MINIMAL
      persisted.timerRotation shouldBe TimerRotation.DEG_270
      persisted.timerDecimals shouldBe 2
      persisted.timerHideWhileRunning shouldBe true
      persisted.timerKeepScreenOn shouldBe false
      persisted.timerHapticsEnabled shouldBe false
      viewModel.settings.value shouldBe persisted
      errors.shouldBeEmpty()
      collectJob.cancel()
    }

  @Test
  fun timerMutatorsClampHoldTimeAndDecimals() =
    runTest(mainDispatcher) {
      val repository = SettingsRepository(InMemoryDataStore())
      val errors = mutableListOf<Pair<String, IOException>>()
      val viewModel = SettingsViewModel(repository, onError = { msg, e -> errors += msg to e })
      val collectJob =
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
          viewModel.settings.collect {}
        }

      viewModel.setTimerHoldTimeMillis(AppSettings.MIN_TIMER_HOLD_TIME_MILLIS - 100)
      viewModel.setTimerDecimals(AppSettings.MIN_TIMER_DECIMALS - 1)
      advanceUntilIdle()

      repository.settings.first().timerHoldTimeMillis shouldBe
        AppSettings.MIN_TIMER_HOLD_TIME_MILLIS
      repository.settings.first().timerDecimals shouldBe AppSettings.MIN_TIMER_DECIMALS

      viewModel.setTimerHoldTimeMillis(AppSettings.MAX_TIMER_HOLD_TIME_MILLIS + 500)
      viewModel.setTimerDecimals(AppSettings.MAX_TIMER_DECIMALS + 2)
      advanceUntilIdle()

      repository.settings.first().timerHoldTimeMillis shouldBe
        AppSettings.MAX_TIMER_HOLD_TIME_MILLIS
      repository.settings.first().timerDecimals shouldBe AppSettings.MAX_TIMER_DECIMALS

      viewModel.setTimerHoldTimeMillis(0)
      viewModel.setTimerDecimals(0)
      advanceUntilIdle()

      repository.settings.first().timerHoldTimeMillis shouldBe 0
      repository.settings.first().timerDecimals shouldBe 0
      viewModel.settings.value.timerHoldTimeMillis shouldBe 0
      viewModel.settings.value.timerDecimals shouldBe 0
      errors.shouldBeEmpty()
      collectJob.cancel()
    }

  @Test
  fun resetToDefaultsAndUndoResetRestoreCustomizedTimerSettings() =
    runTest(mainDispatcher) {
      val repository = SettingsRepository(InMemoryDataStore())
      val scramble = listOf(Move.R, Move.U, Move.R_PRIME, Move.U_PRIME)
      repository.setLastScramble(scramble)
      val viewModel = SettingsViewModel(repository, onError = { _, e -> throw e })

      viewModel.setTimerStartMode(TimerStartMode.INSTANT)
      viewModel.setTimerHoldTimeMillis(300)
      viewModel.setTimerLayout(TimerLayout.MINIMAL)
      viewModel.setTimerRotation(TimerRotation.DEG_90)
      viewModel.setTimerDecimals(1)
      viewModel.setTimerHideWhileRunning(true)
      viewModel.setTimerKeepScreenOn(false)
      viewModel.setTimerHapticsEnabled(false)
      advanceUntilIdle()

      viewModel.resetToDefaults()
      advanceUntilIdle()

      val afterReset = repository.settings.first()
      afterReset shouldBe AppSettings(lastScramble = scramble)

      viewModel.undoReset()
      advanceUntilIdle()

      val afterUndo = repository.settings.first()
      afterUndo.timerStartMode shouldBe TimerStartMode.INSTANT
      afterUndo.timerHoldTimeMillis shouldBe 300
      afterUndo.timerLayout shouldBe TimerLayout.MINIMAL
      afterUndo.timerRotation shouldBe TimerRotation.DEG_90
      afterUndo.timerDecimals shouldBe 1
      afterUndo.timerHideWhileRunning shouldBe true
      afterUndo.timerKeepScreenOn shouldBe false
      afterUndo.timerHapticsEnabled shouldBe false
      afterUndo.lastScramble shouldBe scramble
    }

  @Test
  fun timerMutatorsReportIoExceptionsViaOnError() =
    runTest(mainDispatcher) {
      val repository = SettingsRepository(InMemoryDataStore(failWrites = true))
      val errors = mutableListOf<Pair<String, IOException>>()
      val viewModel = SettingsViewModel(repository, onError = { msg, e -> errors += msg to e })

      viewModel.setTimerStartMode(TimerStartMode.INSTANT)
      viewModel.setTimerHoldTimeMillis(500)
      viewModel.setTimerLayout(TimerLayout.MINIMAL)
      viewModel.setTimerRotation(TimerRotation.DEG_180)
      viewModel.setTimerDecimals(2)
      viewModel.setTimerHideWhileRunning(true)
      viewModel.setTimerKeepScreenOn(false)
      viewModel.setTimerHapticsEnabled(false)
      advanceUntilIdle()

      errors shouldHaveSize 8
    }
}
