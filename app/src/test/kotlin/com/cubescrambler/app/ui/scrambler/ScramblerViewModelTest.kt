package com.cubescrambler.app.ui.scrambler

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.preferencesOf
import androidx.lifecycle.ViewModelStore
import com.cubescrambler.app.data.ScramblerCubeViewMode
import com.cubescrambler.app.data.SettingsRepository
import com.cubescrambler.app.testing.CountingPreferencesDataStore
import com.cubescrambler.app.testing.FakePreferencesDataStore
import com.cubescrambler.app.testing.ViewModelTestRule
import com.cubescrambler.app.testing.createFilePreferencesDataStore
import com.cubescrambler.cube.CubeState
import com.cubescrambler.cube.DEFAULT_SCRAMBLE_LENGTH
import com.cubescrambler.cube.Move
import com.cubescrambler.cube.ScrambledCube
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class ScramblerViewModelTest {
  @get:Rule val tempFolder = TemporaryFolder()
  @get:Rule val viewModelRule = ViewModelTestRule()

  private fun TestScope.createDataStore(): DataStore<Preferences> =
    createFilePreferencesDataStore(tempFolder, fileName = "scrambler_test.preferences_pb")

  private fun createViewModelWithStore(
    repository: SettingsRepository,
    scrambleGenerator: () -> ScrambledCube,
    persistScope: CoroutineScope? = null,
    onError: (String, IOException) -> Unit = { msg, e ->
      throw AssertionError("Unexpected error: $msg", e)
    },
  ): Pair<ScramblerViewModel, ViewModelStore> = viewModelRule.createWithStore {
    ScramblerViewModel(
      settingsRepository = repository,
      scrambleGenerator = scrambleGenerator,
      persistScope = persistScope,
      onError = onError,
    )
  }

  private fun createViewModel(
    repository: SettingsRepository,
    scrambleGenerator: () -> ScrambledCube,
    persistScope: CoroutineScope? = null,
    onError: (String, IOException) -> Unit = { msg, e ->
      throw AssertionError("Unexpected error: $msg", e)
    },
  ): ScramblerViewModel =
    createViewModelWithStore(repository, scrambleGenerator, persistScope, onError).first

  @Test
  fun restoresExistingLastScrambleOnColdStartWithoutOverwriting() =
    runTest(viewModelRule.dispatcher) {
      val backingDataStore = createDataStore()
      val seedRepository = SettingsRepository(backingDataStore)
      val savedScramble = listOf(Move.R, Move.U_PRIME, Move.F2, Move.D, Move.L2)
      seedRepository.setLastScramble(savedScramble)
      seedRepository.setScramblerTextScale(125)
      seedRepository.setScramblerCubeViewMode(ScramblerCubeViewMode.SINGLE_FACE)

      val countingDataStore = CountingPreferencesDataStore(backingDataStore)
      val repository = SettingsRepository(countingDataStore)
      var generatorCalls = 0

      val viewModel =
        createViewModel(
          repository = repository,
          scrambleGenerator = {
            generatorCalls++
            ScrambledCube(CubeState.solved(), emptyList())
          },
        )

      val loaded = viewModel.uiState.first { it.isLoaded }
      loaded.isLoaded.shouldBeTrue()
      loaded.moves shouldBe savedScramble
      loaded.cubeState shouldBe CubeState.solved().apply(savedScramble)
      loaded.textScale shouldBe 125
      loaded.cubeViewMode shouldBe ScramblerCubeViewMode.SINGLE_FACE
      loaded.generationId shouldBe 0L
      generatorCalls shouldBe 0
      countingDataStore.updateCount shouldBe 0
    }

  @Test
  fun generatesAndPersistsFreshScrambleWhenLastScrambleIsNull() =
    runTest(viewModelRule.dispatcher) {
      val repository = SettingsRepository(createDataStore())
      val viewModel =
        viewModelRule.create<ScramblerViewModel>(ScramblerViewModel.factory(repository))

      val loaded = viewModel.uiState.first { it.isLoaded }
      loaded.isLoaded.shouldBeTrue()
      loaded.moves shouldHaveSize DEFAULT_SCRAMBLE_LENGTH
      loaded.cubeState shouldBe CubeState.solved().apply(loaded.moves)
      loaded.generationId shouldBe 1L

      val persisted = repository.settings.first { it.lastScramble != null }
      persisted.lastScramble shouldBe loaded.moves
    }

  @Test
  fun generateNewScrambleUpdatesStateAndPersistsToDataStore() =
    runTest(viewModelRule.dispatcher) {
      val repository = SettingsRepository(createDataStore())
      val firstScramble = listOf(Move.R, Move.U, Move.R_PRIME, Move.U_PRIME)
      val secondScramble = listOf(Move.F2, Move.B_PRIME, Move.L, Move.D2, Move.U)
      val queue = ArrayDeque(listOf(firstScramble, secondScramble))

      val viewModel =
        createViewModel(
          repository = repository,
          scrambleGenerator = {
            val moves = queue.removeFirst()
            ScrambledCube(CubeState.solved().apply(moves), moves)
          },
        )

      val initial = viewModel.uiState.first { it.isLoaded }
      initial.moves shouldBe firstScramble
      initial.generationId shouldBe 1L

      viewModel.generateNewScramble()

      val updated = viewModel.uiState.value
      updated.moves shouldBe secondScramble
      updated.cubeState shouldBe CubeState.solved().apply(secondScramble)
      updated.generationId shouldBe 2L

      val persisted = repository.settings.first { it.lastScramble == secondScramble }
      persisted.lastScramble shouldBe secondScramble
    }

  @Test
  fun updatesScalesLiveWhenSettingsRepositoryChanges() =
    runTest(viewModelRule.dispatcher) {
      val repository = SettingsRepository(createDataStore())
      val savedScramble = listOf(Move.U2, Move.R_PRIME, Move.F)
      repository.setLastScramble(savedScramble)

      val viewModel =
        createViewModel(
          repository = repository,
          scrambleGenerator = { ScrambledCube(CubeState.solved(), emptyList()) },
        )

      viewModel.uiState.first { it.isLoaded }

      repository.setScramblerTextScale(150)
      repository.setScramblerCubeViewMode(ScramblerCubeViewMode.SINGLE_FACE)

      val updated =
        viewModel.uiState.first {
          it.textScale == 150 && it.cubeViewMode == ScramblerCubeViewMode.SINGLE_FACE
        }
      updated.moves shouldBe savedScramble
      updated.generationId shouldBe 0L

      repository.setScramblerCubeViewMode(ScramblerCubeViewMode.CUBE_3D)
      val cube3D = viewModel.uiState.first { it.cubeViewMode == ScramblerCubeViewMode.CUBE_3D }
      cube3D.moves shouldBe savedScramble
      cube3D.generationId shouldBe 0L
    }

  @Test
  fun swipeDirectionToRotationMatchesPhysicalCubeTurns() {
    swipeDirectionToRotation(CubeSwipeDirection.LEFT) shouldBe Move.Y
    swipeDirectionToRotation(CubeSwipeDirection.RIGHT) shouldBe Move.Y_PRIME
    swipeDirectionToRotation(CubeSwipeDirection.UP) shouldBe Move.X
    swipeDirectionToRotation(CubeSwipeDirection.DOWN) shouldBe Move.X_PRIME
  }

  @Test
  fun survivesDataStoreIoExceptionViaOnError() =
    runTest(viewModelRule.dispatcher) {
      val failingDataStore =
        FakePreferencesDataStore(
          initial =
            preferencesOf(
              SettingsRepository.Keys.SCRAMBLER_TEXT_SCALE to 100,
            ),
          failWrites = true,
        )
      val repository = SettingsRepository(failingDataStore)
      val errors = mutableListOf<Pair<String, IOException>>()
      val firstScramble = listOf(Move.R, Move.F_PRIME)
      val secondScramble = listOf(Move.L2, Move.D)
      val queue = ArrayDeque(listOf(firstScramble, secondScramble))

      val viewModel =
        createViewModel(
          repository = repository,
          scrambleGenerator = {
            val moves = queue.removeFirst()
            ScrambledCube(CubeState.solved().apply(moves), moves)
          },
          onError = { msg, e -> errors.add(msg to e) },
        )

      val initial = viewModel.uiState.first { it.isLoaded }
      initial.moves shouldBe firstScramble
      initial.generationId shouldBe 1L
      advanceUntilIdle()
      errors shouldHaveSize 1
      errors[0].second.shouldBeInstanceOf<IOException>()

      viewModel.generateNewScramble()
      val updated = viewModel.uiState.value
      updated.moves shouldBe secondScramble
      updated.generationId shouldBe 2L
      advanceUntilIdle()
      errors shouldHaveSize 2

      // Updating an unrelated preference must not clobber the active scramble when persist failed.
      failingDataStore.setExternalPreferences(
        preferencesOf(
          SettingsRepository.Keys.SCRAMBLER_TEXT_SCALE to 125,
        ),
      )
      val rescaled = viewModel.uiState.first { it.textScale == 125 }
      rescaled.moves shouldBe secondScramble
    }

  @Test
  fun appliesExternalLastScrambleUpdateWhenIdle() =
    runTest(viewModelRule.dispatcher) {
      val fakeDataStore = FakePreferencesDataStore()
      val repository = SettingsRepository(fakeDataStore)
      val initialScramble = listOf(Move.R, Move.U)
      val externalScramble = listOf(Move.B2, Move.L_PRIME, Move.D)

      val viewModel =
        createViewModel(
          repository = repository,
          scrambleGenerator = {
            ScrambledCube(CubeState.solved().apply(initialScramble), initialScramble)
          },
        )

      viewModel.uiState.first { it.isLoaded }
      advanceUntilIdle()

      fakeDataStore.setExternalPreferences(
        preferencesOf(
          SettingsRepository.Keys.LAST_SCRAMBLE to Move.formatMoves(externalScramble),
        ),
      )

      val updated = viewModel.uiState.first { it.moves == externalScramble }
      updated.cubeState shouldBe CubeState.solved().apply(externalScramble)
      updated.generationId shouldBe 2L
    }

  @Test
  fun rapidConsecutiveGenerateCallsWithSuspendedWritesConvergeToLastScramble() =
    runTest(viewModelRule.dispatcher) {
      val initialScramble = listOf(Move.R, Move.U)
      val secondScramble = listOf(Move.F2, Move.D_PRIME)
      val thirdScramble = listOf(Move.L, Move.B2)
      val fourthScramble = listOf(Move.U_PRIME, Move.R2)
      val queue = ArrayDeque(listOf(initialScramble, secondScramble, thirdScramble, fourthScramble))

      val gatedDataStore = FakePreferencesDataStore()
      val repository = SettingsRepository(gatedDataStore)

      val viewModel =
        createViewModel(
          repository = repository,
          scrambleGenerator = {
            val moves = queue.removeFirst()
            ScrambledCube(CubeState.solved().apply(moves), moves)
          },
        )
      viewModel.uiState.first { it.isLoaded }
      advanceUntilIdle()

      val gate1 = gatedDataStore.enqueueWriteGate()
      val gate2 = gatedDataStore.enqueueWriteGate()
      val gate3 = gatedDataStore.enqueueWriteGate()

      viewModel.generateNewScramble()
      viewModel.generateNewScramble()
      viewModel.generateNewScramble()
      viewModel.uiState.value.moves shouldBe fourthScramble

      gate1.complete(Unit)
      advanceUntilIdle()
      viewModel.uiState.value.moves shouldBe fourthScramble

      gate2.complete(Unit)
      advanceUntilIdle()
      viewModel.uiState.value.moves shouldBe fourthScramble

      gate3.complete(Unit)
      advanceUntilIdle()
      viewModel.uiState.value.moves shouldBe fourthScramble
      viewModel.uiState.value.cubeState shouldBe CubeState.solved().apply(fourthScramble)
      repository.settings.first().lastScramble shouldBe fourthScramble
    }

  @Test
  fun generateNewScrambleBeforeInitialLoadCompletesIsNotOverwritten() =
    runTest(viewModelRule.dispatcher) {
      val savedScramble = listOf(Move.U, Move.R, Move.F)
      val generatedScramble = listOf(Move.D2, Move.L_PRIME, Move.B)
      val initialGate = CompletableDeferred<Preferences>()
      val delayedDataStore = FakePreferencesDataStore(initialReadGate = initialGate)
      val repository = SettingsRepository(delayedDataStore)
      val viewModel =
        createViewModel(
          repository = repository,
          scrambleGenerator = {
            ScrambledCube(CubeState.solved().apply(generatedScramble), generatedScramble)
          },
        )

      // Generate before initialGate completes (before first() emits).
      viewModel.generateNewScramble()
      viewModel.uiState.value.moves shouldBe generatedScramble
      viewModel.uiState.value.generationId shouldBe 1L

      initialGate.complete(
        preferencesOf(
          SettingsRepository.Keys.LAST_SCRAMBLE to Move.formatMoves(savedScramble),
          SettingsRepository.Keys.SCRAMBLER_TEXT_SCALE to 125,
        ),
      )
      advanceUntilIdle()

      val state = viewModel.uiState.value
      state.isLoaded.shouldBeTrue()
      state.moves shouldBe generatedScramble
      state.cubeState shouldBe CubeState.solved().apply(generatedScramble)
      state.generationId shouldBe 1L
      state.textScale shouldBe 125
      repository.settings.first().lastScramble shouldBe generatedScramble
    }

  @Test
  fun clearingViewModelStoreAfterGenerateStillPersistsViaPersistScope() =
    runTest(viewModelRule.dispatcher) {
      val initialScramble = listOf(Move.R, Move.U)
      val nextScramble = listOf(Move.L2, Move.D, Move.F_PRIME)
      val queue = ArrayDeque(listOf(initialScramble, nextScramble))
      val gatedDataStore = FakePreferencesDataStore()
      val repository = SettingsRepository(gatedDataStore)
      val (viewModel, vmStore) =
        createViewModelWithStore(
          repository = repository,
          scrambleGenerator = {
            val moves = queue.removeFirst()
            ScrambledCube(CubeState.solved().apply(moves), moves)
          },
          persistScope = backgroundScope,
        )

      viewModel.uiState.first { it.isLoaded }
      advanceUntilIdle()

      val gate = gatedDataStore.enqueueWriteGate()
      viewModel.generateNewScramble()
      vmStore.clear()
      gate.complete(Unit)
      advanceUntilIdle()

      repository.settings.first().lastScramble shouldBe nextScramble
    }
}
