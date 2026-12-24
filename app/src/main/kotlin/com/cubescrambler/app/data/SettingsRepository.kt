package com.cubescrambler.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.cubescrambler.app.ui.theme.ThemeMode
import com.cubescrambler.cube.Move
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/**
 * Persistence layer for [AppSettings] backed by Jetpack Preferences DataStore.
 *
 * All enum values, move sequences, and bounded numeric ranges are validated and clamped on both
 * write and read so corrupt or hand-edited preference files never crash the app.
 */
class SettingsRepository(
  private val dataStore: DataStore<Preferences>,
) {
  /** Stream of current settings, falling back to defaults when a DataStore read fails with IO. */
  val settings: Flow<AppSettings> =
    dataStore.data
      .catch { exception ->
        if (exception is IOException) {
          emit(emptyPreferences())
        } else {
          throw exception
        }
      }
      .map(::mapPreferences)

  suspend fun setThemeMode(mode: ThemeMode) {
    dataStore.edit { prefs -> prefs[Keys.THEME_MODE] = mode.name }
  }

  suspend fun setLastScramble(moves: List<Move>?) {
    dataStore.edit { prefs ->
      if (moves.isNullOrEmpty()) {
        prefs.remove(Keys.LAST_SCRAMBLE)
      } else {
        prefs[Keys.LAST_SCRAMBLE] = Move.formatMoves(moves)
      }
    }
  }

  suspend fun setScramblerTextScale(scale: Int) {
    dataStore.edit { prefs -> prefs[Keys.SCRAMBLER_TEXT_SCALE] = clampScale(scale) }
  }

  suspend fun setScramblerCubeScale(scale: Int) {
    dataStore.edit { prefs -> prefs[Keys.SCRAMBLER_CUBE_SCALE] = clampScale(scale) }
  }

  suspend fun setScramblerCubeViewMode(mode: ScramblerCubeViewMode) {
    dataStore.edit { prefs -> prefs[Keys.SCRAMBLER_CUBE_VIEW_MODE] = mode.name }
  }

  suspend fun setScramblerCubeStyle(style: ScramblerCubeStyle) {
    dataStore.edit { prefs -> prefs[Keys.SCRAMBLER_CUBE_STYLE] = style.name }
  }

  suspend fun setAlgorithmCubeScale(scale: Int) {
    dataStore.edit { prefs -> prefs[Keys.ALGORITHM_CUBE_SCALE] = clampScale(scale) }
  }

  suspend fun setAlgorithmTextScale(scale: Int) {
    dataStore.edit { prefs -> prefs[Keys.ALGORITHM_TEXT_SCALE] = clampScale(scale) }
  }

  suspend fun setAlgOllEdgesCollapsed(collapsed: Boolean) {
    dataStore.edit { prefs -> prefs[Keys.ALG_OLL_EDGES_COLLAPSED] = collapsed }
  }

  suspend fun setAlgOllCornersCollapsed(collapsed: Boolean) {
    dataStore.edit { prefs -> prefs[Keys.ALG_OLL_CORNERS_COLLAPSED] = collapsed }
  }

  suspend fun setAlgPllCornersCollapsed(collapsed: Boolean) {
    dataStore.edit { prefs -> prefs[Keys.ALG_PLL_CORNERS_COLLAPSED] = collapsed }
  }

  suspend fun setAlgPllEdgesCollapsed(collapsed: Boolean) {
    dataStore.edit { prefs -> prefs[Keys.ALG_PLL_EDGES_COLLAPSED] = collapsed }
  }

  suspend fun setTimerStartMode(mode: TimerStartMode) {
    dataStore.edit { prefs -> prefs[Keys.TIMER_START_MODE] = mode.name }
  }

  suspend fun setTimerHoldTimeMillis(millis: Int) {
    dataStore.edit { prefs ->
      prefs[Keys.TIMER_HOLD_TIME_MILLIS] = clampTimerHoldTimeMillis(millis)
    }
  }

  suspend fun setTimerLayout(layout: TimerLayout) {
    dataStore.edit { prefs -> prefs[Keys.TIMER_LAYOUT] = layout.name }
  }

  suspend fun setTimerRotation(rotation: TimerRotation) {
    dataStore.edit { prefs -> prefs[Keys.TIMER_ROTATION] = rotation.degrees }
  }

  suspend fun setTimerDecimals(decimals: Int) {
    dataStore.edit { prefs -> prefs[Keys.TIMER_DECIMALS] = clampTimerDecimals(decimals) }
  }

  suspend fun setTimerHideWhileRunning(hide: Boolean) {
    dataStore.edit { prefs -> prefs[Keys.TIMER_HIDE_WHILE_RUNNING] = hide }
  }

  suspend fun setTimerKeepScreenOn(keepScreenOn: Boolean) {
    dataStore.edit { prefs -> prefs[Keys.TIMER_KEEP_SCREEN_ON] = keepScreenOn }
  }

  suspend fun setTimerHapticsEnabled(enabled: Boolean) {
    dataStore.edit { prefs -> prefs[Keys.TIMER_HAPTICS_ENABLED] = enabled }
  }

  /**
   * Resets all 19 user settings to their defaults while keeping the last scramble untouched,
   * returning the pre-reset [AppSettings] snapshot captured atomically inside the transaction.
   */
  suspend fun resetToDefaults(): AppSettings {
    var previous = AppSettings()
    dataStore.edit { prefs ->
      previous = mapPreferences(prefs)
      prefs.remove(Keys.THEME_MODE)
      prefs.remove(Keys.SCRAMBLER_TEXT_SCALE)
      prefs.remove(Keys.SCRAMBLER_CUBE_SCALE)
      prefs.remove(Keys.SCRAMBLER_CUBE_VIEW_MODE)
      prefs.remove(Keys.SCRAMBLER_CUBE_STYLE)
      prefs.remove(Keys.ALGORITHM_CUBE_SCALE)
      prefs.remove(Keys.ALGORITHM_TEXT_SCALE)
      prefs.remove(Keys.ALG_OLL_EDGES_COLLAPSED)
      prefs.remove(Keys.ALG_OLL_CORNERS_COLLAPSED)
      prefs.remove(Keys.ALG_PLL_CORNERS_COLLAPSED)
      prefs.remove(Keys.ALG_PLL_EDGES_COLLAPSED)
      prefs.remove(Keys.TIMER_START_MODE)
      prefs.remove(Keys.TIMER_HOLD_TIME_MILLIS)
      prefs.remove(Keys.TIMER_LAYOUT)
      prefs.remove(Keys.TIMER_ROTATION)
      prefs.remove(Keys.TIMER_DECIMALS)
      prefs.remove(Keys.TIMER_HIDE_WHILE_RUNNING)
      prefs.remove(Keys.TIMER_KEEP_SCREEN_ON)
      prefs.remove(Keys.TIMER_HAPTICS_ENABLED)
    }
    return previous
  }

  /**
   * Atomically restores all 19 user settings from [snapshot] (clamping bounded numeric values)
   * while leaving the stored last scramble untouched.
   */
  suspend fun restoreSettings(snapshot: AppSettings) {
    dataStore.edit { prefs ->
      prefs[Keys.THEME_MODE] = snapshot.themeMode.name
      prefs[Keys.SCRAMBLER_TEXT_SCALE] = clampScale(snapshot.scramblerTextScale)
      prefs[Keys.SCRAMBLER_CUBE_SCALE] = clampScale(snapshot.scramblerCubeScale)
      prefs[Keys.SCRAMBLER_CUBE_VIEW_MODE] = snapshot.scramblerCubeViewMode.name
      prefs[Keys.SCRAMBLER_CUBE_STYLE] = snapshot.scramblerCubeStyle.name
      prefs[Keys.ALGORITHM_CUBE_SCALE] = clampScale(snapshot.algorithmCubeScale)
      prefs[Keys.ALGORITHM_TEXT_SCALE] = clampScale(snapshot.algorithmTextScale)
      prefs[Keys.ALG_OLL_EDGES_COLLAPSED] = snapshot.algOllEdgesCollapsed
      prefs[Keys.ALG_OLL_CORNERS_COLLAPSED] = snapshot.algOllCornersCollapsed
      prefs[Keys.ALG_PLL_CORNERS_COLLAPSED] = snapshot.algPllCornersCollapsed
      prefs[Keys.ALG_PLL_EDGES_COLLAPSED] = snapshot.algPllEdgesCollapsed
      prefs[Keys.TIMER_START_MODE] = snapshot.timerStartMode.name
      prefs[Keys.TIMER_HOLD_TIME_MILLIS] = clampTimerHoldTimeMillis(snapshot.timerHoldTimeMillis)
      prefs[Keys.TIMER_LAYOUT] = snapshot.timerLayout.name
      prefs[Keys.TIMER_ROTATION] = snapshot.timerRotation.degrees
      prefs[Keys.TIMER_DECIMALS] = clampTimerDecimals(snapshot.timerDecimals)
      prefs[Keys.TIMER_HIDE_WHILE_RUNNING] = snapshot.timerHideWhileRunning
      prefs[Keys.TIMER_KEEP_SCREEN_ON] = snapshot.timerKeepScreenOn
      prefs[Keys.TIMER_HAPTICS_ENABLED] = snapshot.timerHapticsEnabled
    }
  }

  private fun mapPreferences(prefs: Preferences): AppSettings =
    AppSettings(
      themeMode = parseEnumOrDefault(prefs[Keys.THEME_MODE], ThemeMode.entries, ThemeMode.SYSTEM),
      lastScramble = prefs[Keys.LAST_SCRAMBLE]?.let(Move::parseMovesOrNull),
      scramblerTextScale =
        clampScale(prefs[Keys.SCRAMBLER_TEXT_SCALE] ?: AppSettings.DEFAULT_SCALE),
      scramblerCubeScale =
        clampScale(prefs[Keys.SCRAMBLER_CUBE_SCALE] ?: AppSettings.DEFAULT_SCALE),
      scramblerCubeViewMode =
        parseEnumOrDefault(
          prefs[Keys.SCRAMBLER_CUBE_VIEW_MODE],
          ScramblerCubeViewMode.entries,
          ScramblerCubeViewMode.NET,
        ),
      scramblerCubeStyle =
        parseEnumOrDefault(
          prefs[Keys.SCRAMBLER_CUBE_STYLE],
          ScramblerCubeStyle.entries,
          ScramblerCubeStyle.STICKERED,
        ),
      algorithmCubeScale =
        clampScale(prefs[Keys.ALGORITHM_CUBE_SCALE] ?: AppSettings.DEFAULT_SCALE),
      algorithmTextScale =
        clampScale(prefs[Keys.ALGORITHM_TEXT_SCALE] ?: AppSettings.DEFAULT_SCALE),
      algOllEdgesCollapsed = prefs[Keys.ALG_OLL_EDGES_COLLAPSED] ?: false,
      algOllCornersCollapsed = prefs[Keys.ALG_OLL_CORNERS_COLLAPSED] ?: false,
      algPllCornersCollapsed = prefs[Keys.ALG_PLL_CORNERS_COLLAPSED] ?: false,
      algPllEdgesCollapsed = prefs[Keys.ALG_PLL_EDGES_COLLAPSED] ?: false,
      timerStartMode =
        parseEnumOrDefault(
          prefs[Keys.TIMER_START_MODE],
          TimerStartMode.entries,
          TimerStartMode.HOLD,
        ),
      timerHoldTimeMillis =
        clampTimerHoldTimeMillis(
          prefs[Keys.TIMER_HOLD_TIME_MILLIS] ?: AppSettings.DEFAULT_TIMER_HOLD_TIME_MILLIS,
        ),
      timerLayout =
        parseEnumOrDefault(prefs[Keys.TIMER_LAYOUT], TimerLayout.entries, TimerLayout.PADS),
      timerRotation =
        TimerRotation.fromDegreesOrDefault(
          prefs[Keys.TIMER_ROTATION] ?: TimerRotation.DEG_0.degrees,
        ),
      timerDecimals =
        clampTimerDecimals(prefs[Keys.TIMER_DECIMALS] ?: AppSettings.DEFAULT_TIMER_DECIMALS),
      timerHideWhileRunning = prefs[Keys.TIMER_HIDE_WHILE_RUNNING] ?: false,
      timerKeepScreenOn = prefs[Keys.TIMER_KEEP_SCREEN_ON] ?: true,
      timerHapticsEnabled = prefs[Keys.TIMER_HAPTICS_ENABLED] ?: true,
    )

  private fun clampScale(scale: Int): Int =
    scale.coerceIn(AppSettings.MIN_SCALE, AppSettings.MAX_SCALE)

  private fun clampTimerHoldTimeMillis(millis: Int): Int =
    millis.coerceIn(AppSettings.MIN_TIMER_HOLD_TIME_MILLIS, AppSettings.MAX_TIMER_HOLD_TIME_MILLIS)

  private fun clampTimerDecimals(decimals: Int): Int =
    decimals.coerceIn(AppSettings.MIN_TIMER_DECIMALS, AppSettings.MAX_TIMER_DECIMALS)

  private fun <T : Enum<T>> parseEnumOrDefault(raw: String?, entries: List<T>, default: T): T =
    if (raw == null) default else entries.firstOrNull { it.name == raw } ?: default

  internal object Keys {
    val THEME_MODE: Preferences.Key<String> = stringPreferencesKey("theme_mode")
    val LAST_SCRAMBLE: Preferences.Key<String> = stringPreferencesKey("last_scramble")
    val SCRAMBLER_TEXT_SCALE: Preferences.Key<Int> = intPreferencesKey("scrambler_text_scale")
    val SCRAMBLER_CUBE_SCALE: Preferences.Key<Int> = intPreferencesKey("scrambler_cube_scale")
    val SCRAMBLER_CUBE_VIEW_MODE: Preferences.Key<String> =
      stringPreferencesKey("scrambler_cube_view_mode")
    val SCRAMBLER_CUBE_STYLE: Preferences.Key<String> =
      stringPreferencesKey("scrambler_cube_style")
    val ALGORITHM_CUBE_SCALE: Preferences.Key<Int> = intPreferencesKey("algorithm_cube_scale")
    val ALGORITHM_TEXT_SCALE: Preferences.Key<Int> = intPreferencesKey("algorithm_text_scale")
    val ALG_OLL_EDGES_COLLAPSED: Preferences.Key<Boolean> =
      booleanPreferencesKey("alg_oll_edges_collapsed")
    val ALG_OLL_CORNERS_COLLAPSED: Preferences.Key<Boolean> =
      booleanPreferencesKey("alg_oll_corners_collapsed")
    val ALG_PLL_CORNERS_COLLAPSED: Preferences.Key<Boolean> =
      booleanPreferencesKey("alg_pll_corners_collapsed")
    val ALG_PLL_EDGES_COLLAPSED: Preferences.Key<Boolean> =
      booleanPreferencesKey("alg_pll_edges_collapsed")
    val TIMER_START_MODE: Preferences.Key<String> = stringPreferencesKey("timer_start_mode")
    val TIMER_HOLD_TIME_MILLIS: Preferences.Key<Int> = intPreferencesKey("timer_hold_time_millis")
    val TIMER_LAYOUT: Preferences.Key<String> = stringPreferencesKey("timer_layout")
    val TIMER_ROTATION: Preferences.Key<Int> = intPreferencesKey("timer_rotation")
    val TIMER_DECIMALS: Preferences.Key<Int> = intPreferencesKey("timer_decimals")
    val TIMER_HIDE_WHILE_RUNNING: Preferences.Key<Boolean> =
      booleanPreferencesKey("timer_hide_while_running")
    val TIMER_KEEP_SCREEN_ON: Preferences.Key<Boolean> =
      booleanPreferencesKey("timer_keep_screen_on")
    val TIMER_HAPTICS_ENABLED: Preferences.Key<Boolean> =
      booleanPreferencesKey("timer_haptics_enabled")
  }
}
