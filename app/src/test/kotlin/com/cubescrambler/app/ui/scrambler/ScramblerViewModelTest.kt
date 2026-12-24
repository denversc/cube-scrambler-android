package com.cubescrambler.app.ui.scrambler

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.cubescrambler.app.data.ScramblerCubeViewMode
import com.cubescrambler.app.data.SettingsRepository
import com.cubescrambler.cube.CubeState
import com.cubescrambler.cube.DEFAULT_SCRAMBLE_LENGTH
import com.cubescrambler.cube.Move
import com.cubescrambler.cube.ScrambledCube
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class ScramblerViewModelTest {
  @get:Rule val tempFolder = TemporaryFolder()

  private val testDispatcher = StandardTestDispatcher()
  private val viewModelStores = mutableListOf<ViewModelStore>()

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    viewModelStores.forEach { it.clear() }
    viewModelStores.clear()
    Dispatchers.resetMain()
  }

  private fun TestScope.createDataStore(): DataStore<Preferences> =
    PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { File(tempFolder.root, "scrambler_test.preferences_pb") },
    )

  private fun createViewModel(
    repository: SettingsRepository,
    scrambleGenerator: () -> ScrambledCube,
    persistScope: CoroutineScope? = null,
    onError: (String, IOException) -> Unit = { msg, e ->
      throw AssertionError("Unexpected error: $msg", e)
    },
  ): ScramblerViewModel {
    val store = ViewModelStore().also(viewModelStores::add)
    val factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
          ScramblerViewModel(
            settingsRepository = repository,
            scrambleGenerator = scrambleGenerator,
            persistScope = persistScope,
            onError = onError,
          )
            as T
      }
    return ViewModelProvider(store, factory)[ScramblerViewModel::class.java]
  }

  @Test
  fun restoresExistingLastScrambleOnColdStartWithoutOverwriting() =
    runTest(testDispatcher) {
      val backingDataStore = createDataStore()
      val seedRepository = SettingsRepository(backingDataStore)
      val savedScramble = listOf(Move.R, Move.U_PRIME, Move.F2, Move.D, Move.L2)
      seedRepository.setLastScramble(savedScramble)
      seedRepository.setScramblerTextScale(125)
      seedRepository.setScramblerCubeScale(75)
      seedRepository.setScramblerCubeViewMode(ScramblerCubeViewMode.SINGLE_FACE)

      val writeCount = AtomicInteger(0)
      val countingDataStore =
        object : DataStore<Preferences> by backingDataStore {
          override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences,
          ): Preferences {
            writeCount.incrementAndGet()
            return backingDataStore.updateData(transform)
          }
        }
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
      loaded.cubeScale shouldBe 75
      loaded.cubeViewMode shouldBe ScramblerCubeViewMode.SINGLE_FACE
      loaded.generationId shouldBe 0L
      generatorCalls shouldBe 0
      writeCount.get() shouldBe 0
    }

  @Test
  fun generatesAndPersistsFreshScrambleWhenLastScrambleIsNull() =
    runTest(testDispatcher) {
      val repository = SettingsRepository(createDataStore())
      val store = ViewModelStore().also(viewModelStores::add)
      val viewModel =
        ViewModelProvider(store, ScramblerViewModel.factory(repository))[
          ScramblerViewModel::class.java,
        ]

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
    runTest(testDispatcher) {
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
    runTest(testDispatcher) {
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
      repository.setScramblerCubeScale(175)
      repository.setScramblerCubeViewMode(ScramblerCubeViewMode.SINGLE_FACE)

      val updated =
        viewModel.uiState.first {
          it.textScale == 150 &&
            it.cubeScale == 175 &&
            it.cubeViewMode == ScramblerCubeViewMode.SINGLE_FACE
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
    runTest(testDispatcher) {
      val prefsFlow =
        MutableStateFlow<Preferences>(
          preferencesOf(
            SettingsRepository.Keys.SCRAMBLER_TEXT_SCALE to 100,
          ),
        )
      val failingDataStore =
        object : DataStore<Preferences> {
          override val data: Flow<Preferences> = prefsFlow

          override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences,
          ): Preferences {
            throw IOException("disk full")
          }
        }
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
      testDispatcher.scheduler.advanceUntilIdle()
      errors shouldHaveSize 1
      errors[0].second.shouldBeInstanceOf<IOException>()

      viewModel.generateNewScramble()
      val updated = viewModel.uiState.value
      updated.moves shouldBe secondScramble
      updated.generationId shouldBe 2L
      testDispatcher.scheduler.advanceUntilIdle()
      errors shouldHaveSize 2

      // Updating an unrelated preference must not clobber the active scramble when persist failed.
      prefsFlow.value =
        preferencesOf(
          SettingsRepository.Keys.SCRAMBLER_TEXT_SCALE to 125,
        )
      val rescaled = viewModel.uiState.first { it.textScale == 125 }
      rescaled.moves shouldBe secondScramble
    }

  @Test
  fun appliesExternalLastScrambleUpdateWhenIdle() =
    runTest(testDispatcher) {
      val prefsFlow = MutableStateFlow(emptyPreferences())
      val fakeDataStore =
        object : DataStore<Preferences> {
          override val data: Flow<Preferences> = prefsFlow

          override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences,
          ): Preferences {
            val next = transform(prefsFlow.value)
            prefsFlow.value = next
            return next
          }
        }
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
      testDispatcher.scheduler.advanceUntilIdle()

      prefsFlow.value =
        preferencesOf(
          SettingsRepository.Keys.LAST_SCRAMBLE to Move.formatMoves(externalScramble),
        )

      val updated = viewModel.uiState.first { it.moves == externalScramble }
      updated.cubeState shouldBe CubeState.solved().apply(externalScramble)
      updated.generationId shouldBe 2L
    }

  @Test
  fun rapidConsecutiveGenerateCallsWithSuspendedWritesConvergeToLastScramble() =
    runTest(testDispatcher) {
      val initialScramble = listOf(Move.R, Move.U)
      val secondScramble = listOf(Move.F2, Move.D_PRIME)
      val thirdScramble = listOf(Move.L, Move.B2)
      val fourthScramble = listOf(Move.U_PRIME, Move.R2)
      val queue = ArrayDeque(listOf(initialScramble, secondScramble, thirdScramble, fourthScramble))

      val mutex = Mutex()
      val writeGates = ArrayDeque<CompletableDeferred<Unit>>()
      val prefsFlow = MutableStateFlow(emptyPreferences())
      val gatedDataStore =
        object : DataStore<Preferences> {
          override val data: Flow<Preferences> = prefsFlow

          override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences,
          ): Preferences = mutex.withLock {
            writeGates.removeFirstOrNull()?.await()
            val next = transform(prefsFlow.value)
            prefsFlow.value = next
            next
          }
        }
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

      val gate1 = CompletableDeferred<Unit>().also(writeGates::addLast)
      val gate2 = CompletableDeferred<Unit>().also(writeGates::addLast)
      val gate3 = CompletableDeferred<Unit>().also(writeGates::addLast)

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
    runTest(testDispatcher) {
      val savedScramble = listOf(Move.U, Move.R, Move.F)
      val generatedScramble = listOf(Move.D2, Move.L_PRIME, Move.B)
      val initialGate = CompletableDeferred<Preferences>()
      val initMutex = Mutex()
      var initialized = false
      val prefsFlow = MutableStateFlow(emptyPreferences())
      suspend fun ensureInitialized() {
        val initial = initialGate.await()
        initMutex.withLock {
          if (!initialized) {
            prefsFlow.value = initial
            initialized = true
          }
        }
      }
      val delayedDataStore =
        object : DataStore<Preferences> {
          override val data: Flow<Preferences> = flow {
            ensureInitialized()
            emitAll(prefsFlow)
          }

          override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences,
          ): Preferences {
            ensureInitialized()
            return initMutex.withLock {
              val next = transform(prefsFlow.value)
              prefsFlow.value = next
              next
            }
          }
        }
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
          SettingsRepository.Keys.SCRAMBLER_CUBE_SCALE to 75,
        ),
      )
      advanceUntilIdle()

      val state = viewModel.uiState.value
      state.isLoaded.shouldBeTrue()
      state.moves shouldBe generatedScramble
      state.cubeState shouldBe CubeState.solved().apply(generatedScramble)
      state.generationId shouldBe 1L
      state.textScale shouldBe 125
      state.cubeScale shouldBe 75
      repository.settings.first().lastScramble shouldBe generatedScramble
    }

  @Test
  fun clearingViewModelStoreAfterGenerateStillPersistsViaPersistScope() =
    runTest(testDispatcher) {
      val initialScramble = listOf(Move.R, Move.U)
      val nextScramble = listOf(Move.L2, Move.D, Move.F_PRIME)
      val queue = ArrayDeque(listOf(initialScramble, nextScramble))
      val writeGates = ArrayDeque<CompletableDeferred<Unit>>()
      val prefsFlow = MutableStateFlow(emptyPreferences())
      val gatedDataStore =
        object : DataStore<Preferences> {
          override val data: Flow<Preferences> = prefsFlow

          override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences,
          ): Preferences {
            writeGates.removeFirstOrNull()?.await()
            val next = transform(prefsFlow.value)
            prefsFlow.value = next
            return next
          }
        }
      val repository = SettingsRepository(gatedDataStore)
      val viewModel =
        createViewModel(
          repository = repository,
          scrambleGenerator = {
            val moves = queue.removeFirst()
            ScrambledCube(CubeState.solved().apply(moves), moves)
          },
          persistScope = backgroundScope,
        )
      val vmStore = viewModelStores.last()

      viewModel.uiState.first { it.isLoaded }
      advanceUntilIdle()

      val gate = CompletableDeferred<Unit>().also(writeGates::addLast)
      viewModel.generateNewScramble()
      vmStore.clear()
      gate.complete(Unit)
      advanceUntilIdle()

      repository.settings.first().lastScramble shouldBe nextScramble
    }
}
