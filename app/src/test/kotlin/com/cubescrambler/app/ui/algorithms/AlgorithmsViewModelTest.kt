package com.cubescrambler.app.ui.algorithms

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.CreationExtras
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.data.SettingsRepository
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AlgorithmsViewModelTest {
  private val mainDispatcher = StandardTestDispatcher()
  private val viewModelStores = mutableListOf<ViewModelStore>()

  private class InMemoryDataStore(
    var failWrites: Boolean = false,
  ) : DataStore<Preferences> {
    private val mutex = Mutex()
    private val state = MutableStateFlow(emptyPreferences())
    private val writeGates = ArrayDeque<CompletableDeferred<Unit>>()
    private val postCommitGates = ArrayDeque<CompletableDeferred<Unit>>()

    override val data: Flow<Preferences> = state

    fun enqueueWriteGate(): CompletableDeferred<Unit> =
      CompletableDeferred<Unit>().also(writeGates::addLast)

    fun enqueuePostCommitGate(): CompletableDeferred<Unit> =
      CompletableDeferred<Unit>().also(postCommitGates::addLast)

    override suspend fun updateData(
      transform: suspend (t: Preferences) -> Preferences,
    ): Preferences {
      val updated = mutex.withLock {
        writeGates.removeFirstOrNull()?.await()
        if (failWrites) throw IOException("simulated disk failure")
        val next = transform(state.value)
        state.value = next
        next
      }
      postCommitGates.removeFirstOrNull()?.await()
      return updated
    }
  }

  private fun createViewModelWithStore(
    repository: SettingsRepository,
    persistScope: CoroutineScope? = null,
    onError: (String, IOException) -> Unit = { _, e -> throw e },
  ): Pair<AlgorithmsViewModel, ViewModelStore> {
    val store = ViewModelStore().also(viewModelStores::add)
    val factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
          AlgorithmsViewModel(
            settingsRepository = repository,
            persistScope = persistScope,
            onError = onError,
          )
            as T
      }
    return ViewModelProvider(store, factory)[AlgorithmsViewModel::class.java] to store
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
  fun loadsInitialScalesAndCollapsedSectionsFromRepository() =
    runTest(mainDispatcher) {
      val repository = SettingsRepository(InMemoryDataStore())
      repository.setAlgorithmCubeScale(150)
      repository.setAlgorithmTextScale(125)
      repository.setAlgOllEdgesCollapsed(true)
      repository.setAlgPllEdgesCollapsed(true)

      val (viewModel, _) = createViewModelWithStore(repository)
      viewModel.uiState.value.isLoaded.shouldBeFalse()

      advanceUntilIdle()
      val state = viewModel.uiState.value
      state.isLoaded.shouldBeTrue()
      state.cubeScale shouldBe 150
      state.textScale shouldBe 125
      state.collapsedSections shouldContainExactlyInAnyOrder
        listOf(AlgorithmSectionId.OLL_EDGES, AlgorithmSectionId.PLL_EDGES)
    }

  @Test
  fun toggleSectionPersistsAllFourFlagsIndependently() =
    runTest(mainDispatcher) {
      val repository = SettingsRepository(InMemoryDataStore())
      val (viewModel, _) = createViewModelWithStore(repository)
      advanceUntilIdle()

      for (sectionId in AlgorithmSectionId.entries) {
        viewModel.toggleSection(sectionId)
      }
      advanceUntilIdle()

      val persistedAll = repository.settings.first()
      persistedAll.algOllEdgesCollapsed.shouldBeTrue()
      persistedAll.algOllCornersCollapsed.shouldBeTrue()
      persistedAll.algPllCornersCollapsed.shouldBeTrue()
      persistedAll.algPllEdgesCollapsed.shouldBeTrue()

      viewModel.toggleSection(AlgorithmSectionId.OLL_CORNERS)
      viewModel.toggleSection(AlgorithmSectionId.PLL_CORNERS)
      advanceUntilIdle()

      val persistedSome = repository.settings.first()
      persistedSome.algOllEdgesCollapsed.shouldBeTrue()
      persistedSome.algOllCornersCollapsed.shouldBeFalse()
      persistedSome.algPllCornersCollapsed.shouldBeFalse()
      persistedSome.algPllEdgesCollapsed.shouldBeTrue()
    }

  @Test
  fun rapidDoubleToggleWithSuspendedWritesConvergesWithoutFlicker() =
    runTest(mainDispatcher) {
      val store = InMemoryDataStore()
      val repository = SettingsRepository(store)
      val (viewModel, _) = createViewModelWithStore(repository)
      advanceUntilIdle()

      val gate1 = store.enqueueWriteGate()
      val gate2 = store.enqueueWriteGate()

      viewModel.toggleSection(AlgorithmSectionId.OLL_EDGES)
      viewModel.uiState.value.isCollapsed(AlgorithmSectionId.OLL_EDGES).shouldBeTrue()

      viewModel.toggleSection(AlgorithmSectionId.OLL_EDGES)
      viewModel.uiState.value.isCollapsed(AlgorithmSectionId.OLL_EDGES).shouldBeFalse()

      gate1.complete(Unit)
      advanceUntilIdle()
      // Intermediate emission (true) must not overwrite the newer in-flight toggle (false).
      viewModel.uiState.value.isCollapsed(AlgorithmSectionId.OLL_EDGES).shouldBeFalse()

      gate2.complete(Unit)
      advanceUntilIdle()
      viewModel.uiState.value.isCollapsed(AlgorithmSectionId.OLL_EDGES).shouldBeFalse()
      repository.settings.first().algOllEdgesCollapsed.shouldBeFalse()
    }

  @Test
  fun updatesLiveWhenExternalSettingsOrResetChange() =
    runTest(mainDispatcher) {
      val repository = SettingsRepository(InMemoryDataStore())
      val (viewModel, _) = createViewModelWithStore(repository)
      advanceUntilIdle()

      viewModel.toggleSection(AlgorithmSectionId.PLL_CORNERS)
      advanceUntilIdle()
      viewModel.uiState.value.isCollapsed(AlgorithmSectionId.PLL_CORNERS).shouldBeTrue()

      repository.setAlgorithmCubeScale(75)
      repository.setAlgorithmTextScale(175)
      advanceUntilIdle()
      viewModel.uiState.value.cubeScale shouldBe 75
      viewModel.uiState.value.textScale shouldBe 175

      repository.resetToDefaults()
      advanceUntilIdle()
      viewModel.uiState.value.cubeScale shouldBe AppSettings.DEFAULT_SCALE
      viewModel.uiState.value.textScale shouldBe AppSettings.DEFAULT_SCALE
      viewModel.uiState.value.collapsedSections.shouldBeEmpty()
    }

  @Test
  fun clearingViewModelStoreStillPersistsViaPersistScope() =
    runTest(mainDispatcher) {
      val store = InMemoryDataStore()
      val repository = SettingsRepository(store)
      val (viewModel, vmStore) =
        createViewModelWithStore(repository, persistScope = backgroundScope)
      advanceUntilIdle()

      val gate = store.enqueueWriteGate()
      viewModel.toggleSection(AlgorithmSectionId.PLL_EDGES)
      vmStore.clear()
      gate.complete(Unit)
      advanceUntilIdle()

      repository.settings.first().algPllEdgesCollapsed.shouldBeTrue()
    }

  @Test
  fun ioExceptionsAreReportedViaOnErrorWithoutCrashing() =
    runTest(mainDispatcher) {
      val store = InMemoryDataStore(failWrites = true)
      val repository = SettingsRepository(store)
      val errors = mutableListOf<Pair<String, IOException>>()
      val (viewModel, _) =
        createViewModelWithStore(repository, onError = { msg, e -> errors += msg to e })
      advanceUntilIdle()

      viewModel.toggleSection(AlgorithmSectionId.OLL_EDGES)
      viewModel.uiState.value.isCollapsed(AlgorithmSectionId.OLL_EDGES).shouldBeTrue()
      advanceUntilIdle()

      errors shouldHaveSize 1
      repository.settings.first().algOllEdgesCollapsed.shouldBeFalse()
      viewModel.uiState.value.isCollapsed(AlgorithmSectionId.OLL_EDGES).shouldBeFalse()
    }

  @Test
  fun externalResetWhileLocalWriteIsPendingConvergesToExpanded() =
    runTest(mainDispatcher) {
      val store = InMemoryDataStore()
      val repository = SettingsRepository(store)
      val (viewModel, _) = createViewModelWithStore(repository)
      advanceUntilIdle()

      val postCommitGate = store.enqueuePostCommitGate()
      viewModel.toggleSection(AlgorithmSectionId.OLL_EDGES)
      advanceUntilIdle()
      // Local write committed true and released the mutex, but its coroutine is still suspended.
      repository.settings.first().algOllEdgesCollapsed.shouldBeTrue()

      // External reset commits false while pendingWrites is still non-zero.
      repository.resetToDefaults()
      advanceUntilIdle()
      repository.settings.first().algOllEdgesCollapsed.shouldBeFalse()

      // Once the pending local write finishes, UI state reconciles back to expanded (false).
      postCommitGate.complete(Unit)
      advanceUntilIdle()
      viewModel.uiState.value.isCollapsed(AlgorithmSectionId.OLL_EDGES).shouldBeFalse()
      viewModel.uiState.value.collapsedSections.shouldBeEmpty()
    }

  @Test
  fun rapidDoubleToggleWhereSecondWriteFailsConvergesToPersistedValue() =
    runTest(mainDispatcher) {
      val store = InMemoryDataStore()
      val repository = SettingsRepository(store)
      val errors = mutableListOf<Pair<String, IOException>>()
      val (viewModel, _) =
        createViewModelWithStore(repository, onError = { msg, e -> errors += msg to e })
      advanceUntilIdle()

      val gate1 = store.enqueueWriteGate()
      val gate2 = store.enqueueWriteGate()

      viewModel.toggleSection(AlgorithmSectionId.OLL_EDGES)
      viewModel.uiState.value.isCollapsed(AlgorithmSectionId.OLL_EDGES).shouldBeTrue()

      viewModel.toggleSection(AlgorithmSectionId.OLL_EDGES)
      viewModel.uiState.value.isCollapsed(AlgorithmSectionId.OLL_EDGES).shouldBeFalse()

      gate1.complete(Unit)
      advanceUntilIdle()
      viewModel.uiState.value.isCollapsed(AlgorithmSectionId.OLL_EDGES).shouldBeFalse()

      store.failWrites = true
      gate2.complete(Unit)
      advanceUntilIdle()

      errors shouldHaveSize 1
      repository.settings.first().algOllEdgesCollapsed.shouldBeTrue()
      viewModel.uiState.value.isCollapsed(AlgorithmSectionId.OLL_EDGES).shouldBeTrue()
    }

  @Test
  fun factoryCreatesViewModel() =
    runTest(mainDispatcher) {
      val repository = SettingsRepository(InMemoryDataStore())
      val factory = AlgorithmsViewModel.factory(repository, persistScope = backgroundScope)
      val viewModel = factory.create(AlgorithmsViewModel::class, CreationExtras.Empty)

      advanceUntilIdle()
      viewModel.uiState.value.isLoaded.shouldBeTrue()
    }
}
