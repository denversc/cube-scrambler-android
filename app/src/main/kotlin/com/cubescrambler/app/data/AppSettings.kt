package com.cubescrambler.app.data

import com.cubescrambler.app.ui.theme.ThemeMode
import com.cubescrambler.cube.Move

/** Display mode for the cube preview on the Scrambler screen. */
enum class ScramblerCubeViewMode {
  NET,
  SINGLE_FACE,
  CUBE_3D,
}

/** Visual surface style for the 3D cube preview on the Scrambler screen. */
enum class ScramblerCubeStyle {
  STICKERED,
  STICKERLESS,
  GHOST,
}

/** How the solve timer transitions from idle to running. */
enum class TimerStartMode {
  HOLD,
  INSTANT,
}

/** Visual layout style for the solve timer screen. */
enum class TimerLayout {
  PADS,
  MINIMAL,
}

/** Clockwise rotation applied to the solve timer display. */
enum class TimerRotation(val degrees: Int) {
  DEG_0(0),
  DEG_90(90),
  DEG_180(180),
  DEG_270(270);

  companion object {
    /** Returns the [TimerRotation] matching [degrees], or [DEG_0] for unrecognized values. */
    fun fromDegreesOrDefault(degrees: Int): TimerRotation =
      entries.firstOrNull { it.degrees == degrees } ?: DEG_0
  }
}

/** Immutable snapshot of all persisted user preferences and the last generated scramble. */
data class AppSettings(
  val themeMode: ThemeMode = ThemeMode.SYSTEM,
  val fullScreenEnabled: Boolean = true,
  val lastScramble: List<Move>? = null,
  val scramblerTextScale: Int = DEFAULT_SCALE,
  val scramblerCubeViewMode: ScramblerCubeViewMode = ScramblerCubeViewMode.NET,
  val scramblerCubeStyle: ScramblerCubeStyle = ScramblerCubeStyle.STICKERED,
  val algorithmCubeScale: Int = DEFAULT_SCALE,
  val algorithmTextScale: Int = DEFAULT_SCALE,
  val algOllEdgesCollapsed: Boolean = false,
  val algOllCornersCollapsed: Boolean = false,
  val algPllCornersCollapsed: Boolean = false,
  val algPllEdgesCollapsed: Boolean = false,
  val timerStartMode: TimerStartMode = TimerStartMode.HOLD,
  val timerHoldTimeMillis: Int = DEFAULT_TIMER_HOLD_TIME_MILLIS,
  val timerLayout: TimerLayout = TimerLayout.PADS,
  val timerRotation: TimerRotation = TimerRotation.DEG_0,
  val timerDecimals: Int = DEFAULT_TIMER_DECIMALS,
  val timerShowWhileRunning: Boolean = true,
  val timerKeepScreenOn: Boolean = true,
  val timerHapticsEnabled: Boolean = true,
) {
  companion object {
    const val MIN_SCALE: Int = 50
    const val MAX_SCALE: Int = 200
    const val DEFAULT_SCALE: Int = 100

    const val MIN_TIMER_HOLD_TIME_MILLIS: Int = 0
    const val MAX_TIMER_HOLD_TIME_MILLIS: Int = 10_000
    const val DEFAULT_TIMER_HOLD_TIME_MILLIS: Int = 800

    const val MIN_TIMER_DECIMALS: Int = 0
    const val MAX_TIMER_DECIMALS: Int = 3
    const val DEFAULT_TIMER_DECIMALS: Int = 3

    fun clampScale(scale: Int): Int = scale.coerceIn(MIN_SCALE, MAX_SCALE)

    fun scaleFactor(scale: Int): Float = clampScale(scale) / 100f

    fun clampTimerHoldTimeMillis(millis: Int): Int =
      millis.coerceIn(MIN_TIMER_HOLD_TIME_MILLIS, MAX_TIMER_HOLD_TIME_MILLIS)

    fun clampTimerDecimals(decimals: Int): Int =
      decimals.coerceIn(MIN_TIMER_DECIMALS, MAX_TIMER_DECIMALS)
  }
}
