package com.cubescrambler.app.ui.algorithms

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.data.SettingsRepository
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** UI state for the Algorithms screen. */
data class AlgorithmsUiState(
  val isLoaded: Boolean = false,
  val cubeScale: Int = AppSettings.DEFAULT_SCALE,
  val textScale: Int = AppSettings.DEFAULT_SCALE,
  val collapsedSections: Set<AlgorithmSectionId> = emptySet(),
) {
  /** Returns `true` when [sectionId] is currently collapsed. */
  fun isCollapsed(sectionId: AlgorithmSectionId): Boolean = sectionId in collapsedSections
}

/**
 * ViewModel owning live display scale preferences and persisted collapsible-section state for the
 * 2-Look OLL & PLL Algorithms screen.
 *
 * The active OLL/PLL tab is kept in session-only `rememberPagerState` inside `AlgorithmsScreen`.
 */
class AlgorithmsViewModel(
  private val settingsRepository: SettingsRepository,
  private val persistScope: CoroutineScope? = null,
  private val onError: (String, IOException) -> Unit = { msg, e -> Log.w(TAG, msg, e) },
) : ViewModel() {
  private val writeScope: CoroutineScope
    get() = persistScope ?: viewModelScope

  private val _uiState = MutableStateFlow(AlgorithmsUiState())
  val uiState: StateFlow<AlgorithmsUiState> = _uiState.asStateFlow()

  private val pendingWrites: MutableMap<AlgorithmSectionId, Int> = mutableMapOf()
  private val lastRequestedCollapsed: MutableMap<AlgorithmSectionId, Boolean> = mutableMapOf()
  private var observedStoreEmissions: Long = 0L

  init {
    viewModelScope.launch {
      settingsRepository.settings.collect { settings ->
        observedStoreEmissions++
        val storedCollapsed = settings.toCollapsedSections()
        _uiState.update { current ->
          val mergedCollapsed = buildSet {
            for (sectionId in AlgorithmSectionId.entries) {
              val isPending = (pendingWrites[sectionId] ?: 0) > 0
              val collapsed =
                if (isPending) {
                  lastRequestedCollapsed[sectionId] ?: (sectionId in current.collapsedSections)
                } else {
                  sectionId in storedCollapsed
                }
              if (collapsed) add(sectionId)
            }
          }
          current.copy(
            isLoaded = true,
            cubeScale = settings.algorithmCubeScale,
            textScale = settings.algorithmTextScale,
            collapsedSections = mergedCollapsed,
          )
        }
      }
    }
  }

  /** Toggles the collapsed state of [sectionId] immediately and persists it. */
  fun toggleSection(sectionId: AlgorithmSectionId) {
    val nextCollapsed = sectionId !in _uiState.value.collapsedSections
    setSectionCollapsed(sectionId, nextCollapsed)
  }

  /** Sets the collapsed state of [sectionId] immediately and persists it. */
  fun setSectionCollapsed(
    sectionId: AlgorithmSectionId,
    collapsed: Boolean,
  ) {
    pendingWrites[sectionId] = (pendingWrites[sectionId] ?: 0) + 1
    lastRequestedCollapsed[sectionId] = collapsed

    _uiState.update { current ->
      val nextCollapsed =
        if (collapsed) current.collapsedSections + sectionId
        else current.collapsedSections - sectionId
      current.copy(collapsedSections = nextCollapsed)
    }

    val persistJob = writeScope.launch {
      try {
        persistSectionCollapsed(sectionId, collapsed)
      } catch (e: IOException) {
        onError("Failed to persist collapse state for $sectionId", e)
      }
    }
    viewModelScope.launch {
      try {
        persistJob.join()
      } finally {
        val remaining = (pendingWrites[sectionId] ?: 1) - 1
        if (remaining <= 0) {
          pendingWrites.remove(sectionId)
          lastRequestedCollapsed.remove(sectionId)
        } else {
          pendingWrites[sectionId] = remaining
        }
      }
      if ((pendingWrites[sectionId] ?: 0) == 0) {
        val emissionsBeforeRead = observedStoreEmissions
        val actualCollapsed = sectionId in settingsRepository.settings.first().toCollapsedSections()
        if ((pendingWrites[sectionId] ?: 0) == 0 && observedStoreEmissions == emissionsBeforeRead) {
          _uiState.update { current ->
            val updated =
              if (actualCollapsed) {
                current.collapsedSections + sectionId
              } else {
                current.collapsedSections - sectionId
              }
            current.copy(collapsedSections = updated)
          }
        }
      }
    }
  }

  private suspend fun persistSectionCollapsed(
    sectionId: AlgorithmSectionId,
    collapsed: Boolean,
  ) {
    when (sectionId) {
      AlgorithmSectionId.OLL_EDGES -> settingsRepository.setAlgOllEdgesCollapsed(collapsed)
      AlgorithmSectionId.OLL_CORNERS -> settingsRepository.setAlgOllCornersCollapsed(collapsed)
      AlgorithmSectionId.PLL_CORNERS -> settingsRepository.setAlgPllCornersCollapsed(collapsed)
      AlgorithmSectionId.PLL_EDGES -> settingsRepository.setAlgPllEdgesCollapsed(collapsed)
    }
  }

  private fun AppSettings.toCollapsedSections(): Set<AlgorithmSectionId> = buildSet {
    if (algOllEdgesCollapsed) add(AlgorithmSectionId.OLL_EDGES)
    if (algOllCornersCollapsed) add(AlgorithmSectionId.OLL_CORNERS)
    if (algPllCornersCollapsed) add(AlgorithmSectionId.PLL_CORNERS)
    if (algPllEdgesCollapsed) add(AlgorithmSectionId.PLL_EDGES)
  }

  companion object {
    private const val TAG = "AlgorithmsViewModel"

    /** Creates a [ViewModelProvider.Factory] backed by [settingsRepository]. */
    fun factory(
      settingsRepository: SettingsRepository,
      persistScope: CoroutineScope? = null,
    ): ViewModelProvider.Factory = viewModelFactory {
      initializer {
        AlgorithmsViewModel(
          settingsRepository = settingsRepository,
          persistScope = persistScope,
        )
      }
    }
  }
}
