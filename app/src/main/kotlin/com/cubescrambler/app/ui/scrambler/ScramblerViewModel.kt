package com.cubescrambler.app.ui.scrambler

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
import com.cubescrambler.cube.CubeState
import com.cubescrambler.cube.Move
import com.cubescrambler.cube.ScrambledCube
import com.cubescrambler.cube.generateScrambledCube
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** UI state for the Scrambler screen. */
data class ScramblerUiState(
  val isLoaded: Boolean = false,
  val moves: List<Move> = emptyList(),
  val cubeState: CubeState = CubeState.solved(),
  val textScale: Int = AppSettings.DEFAULT_SCALE,
  val cubeScale: Int = AppSettings.DEFAULT_SCALE,
  val cubeViewMode: ScramblerCubeViewMode = ScramblerCubeViewMode.NET,
  val cubeStyle: ScramblerCubeStyle = ScramblerCubeStyle.STICKERED,
  val generationId: Long = 0L,
)

/**
 * ViewModel owning the active scramble sequence, derived [CubeState], and live scrambler display
 * scale preferences.
 */
class ScramblerViewModel(
  private val settingsRepository: SettingsRepository,
  private val scrambleGenerator: () -> ScrambledCube = ::generateScrambledCube,
  private val persistScope: CoroutineScope? = null,
  private val onError: (String, IOException) -> Unit = { msg, e -> Log.w(TAG, msg, e) },
) : ViewModel() {
  private val writeScope: CoroutineScope
    get() = persistScope ?: viewModelScope

  private val _uiState = MutableStateFlow(ScramblerUiState())
  val uiState: StateFlow<ScramblerUiState> = _uiState.asStateFlow()

  private var inFlightPersists: Int = 0
  private var lastObservedStoredScramble: List<Move>? = null
  private val unconfirmedLocalScrambles: MutableSet<List<Move>> = mutableSetOf()

  init {
    viewModelScope.launch {
      val initial = settingsRepository.settings.first()
      lastObservedStoredScramble = initial.lastScramble

      if (_uiState.value.generationId == 0L && !_uiState.value.isLoaded) {
        val savedScramble = initial.lastScramble
        if (!savedScramble.isNullOrEmpty()) {
          _uiState.update { current ->
            current.copy(
              isLoaded = true,
              moves = savedScramble,
              cubeState = CubeState.solved().apply(savedScramble),
              textScale = initial.scramblerTextScale,
              cubeScale = initial.scramblerCubeScale,
              cubeViewMode = initial.scramblerCubeViewMode,
              cubeStyle = initial.scramblerCubeStyle,
            )
          }
        } else {
          val generated = scrambleGenerator()
          _uiState.update { current ->
            current.copy(
              isLoaded = true,
              moves = generated.moves,
              cubeState = generated.cube,
              textScale = initial.scramblerTextScale,
              cubeScale = initial.scramblerCubeScale,
              cubeViewMode = initial.scramblerCubeViewMode,
              cubeStyle = initial.scramblerCubeStyle,
              generationId = 1L,
            )
          }
          persistScramble(generated.moves)
        }
      } else {
        _uiState.update { current ->
          current.copy(
            textScale = initial.scramblerTextScale,
            cubeScale = initial.scramblerCubeScale,
            cubeViewMode = initial.scramblerCubeViewMode,
            cubeStyle = initial.scramblerCubeStyle,
          )
        }
      }

      settingsRepository.settings.collect { settings ->
        val storedScramble = settings.lastScramble
        val storedChanged = storedScramble != lastObservedStoredScramble
        lastObservedStoredScramble = storedScramble

        val currentMoves = _uiState.value.moves
        val externalScramble =
          if (
            !storedScramble.isNullOrEmpty() &&
              storedChanged &&
              inFlightPersists == 0 &&
              storedScramble != currentMoves &&
              storedScramble !in unconfirmedLocalScrambles
          ) {
            storedScramble
          } else {
            null
          }

        if (storedScramble != null) {
          unconfirmedLocalScrambles.remove(storedScramble)
        }
        if (inFlightPersists == 0 && storedScramble == currentMoves) {
          unconfirmedLocalScrambles.clear()
        }

        _uiState.update { current ->
          if (externalScramble != null) {
            current.copy(
              moves = externalScramble,
              cubeState = CubeState.solved().apply(externalScramble),
              textScale = settings.scramblerTextScale,
              cubeScale = settings.scramblerCubeScale,
              cubeViewMode = settings.scramblerCubeViewMode,
              cubeStyle = settings.scramblerCubeStyle,
              generationId = current.generationId + 1L,
            )
          } else {
            current.copy(
              textScale = settings.scramblerTextScale,
              cubeScale = settings.scramblerCubeScale,
              cubeViewMode = settings.scramblerCubeViewMode,
              cubeStyle = settings.scramblerCubeStyle,
            )
          }
        }
      }
    }
  }

  /** Generates a fresh scramble immediately and persists it to [SettingsRepository]. */
  fun generateNewScramble() {
    val generated = scrambleGenerator()
    _uiState.update { current ->
      current.copy(
        isLoaded = true,
        moves = generated.moves,
        cubeState = generated.cube,
        generationId = current.generationId + 1L,
      )
    }
    persistScramble(generated.moves)
  }

  private fun persistScramble(moves: List<Move>) {
    inFlightPersists++
    unconfirmedLocalScrambles.add(moves)
    val persistDeferred = writeScope.async {
      try {
        settingsRepository.setLastScramble(moves)
        true
      } catch (e: IOException) {
        onError("Failed to persist last scramble", e)
        false
      }
    }
    viewModelScope.launch {
      try {
        val succeeded = persistDeferred.await()
        if (!succeeded) {
          unconfirmedLocalScrambles.remove(moves)
        }
      } finally {
        inFlightPersists--
      }
    }
  }

  companion object {
    private const val TAG = "ScramblerViewModel"

    /** Creates a [ViewModelProvider.Factory] backed by [settingsRepository]. */
    fun factory(
      settingsRepository: SettingsRepository,
      persistScope: CoroutineScope? = null,
    ): ViewModelProvider.Factory = viewModelFactory {
      initializer {
        ScramblerViewModel(
          settingsRepository = settingsRepository,
          persistScope = persistScope,
        )
      }
    }
  }
}
