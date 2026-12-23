package com.cubescrambler.app.ui.timer

import com.cubescrambler.app.data.AppSettings

/**
 * Pure formatting helpers for solve timer display strings using exact truncation (never rounding).
 */
object TimerFormatter {
  private const val MILLIS_PER_SECOND = 1_000L
  private const val SECONDS_PER_MINUTE = 60L

  /**
   * Formats [elapsedMillis] with [decimals] fractional digits (`0..3`), truncating any sub-unit
   * remainder toward zero. Negative values are clamped to `0`.
   *
   * Examples:
   * - `formatTime(0, 3)` -> `"0.000"`
   * - `formatTime(9_429, 2)` -> `"9.42"`
   * - `formatTime(59_999, 0)` -> `"59"`
   * - `formatTime(60_000, 3)` -> `"1:00.000"`
   * - `formatTime(725_000, 0)` -> `"12:05"`
   */
  fun formatTime(
    elapsedMillis: Long,
    decimals: Int,
  ): String {
    val clampedMillis = elapsedMillis.coerceAtLeast(0L)
    val clampedDecimals =
      decimals.coerceIn(AppSettings.MIN_TIMER_DECIMALS, AppSettings.MAX_TIMER_DECIMALS)

    val totalSeconds = clampedMillis / MILLIS_PER_SECOND
    val millisPart = (clampedMillis % MILLIS_PER_SECOND).toInt()
    val minutes = totalSeconds / SECONDS_PER_MINUTE
    val seconds = (totalSeconds % SECONDS_PER_MINUTE).toInt()

    val integerPart =
      if (minutes > 0L) {
        "$minutes:${seconds.toString().padStart(2, '0')}"
      } else {
        seconds.toString()
      }

    val fractionPart =
      when (clampedDecimals) {
        0 -> ""
        1 -> ".${millisPart / 100}"
        2 -> ".${(millisPart / 10).toString().padStart(2, '0')}"
        else -> ".${millisPart.toString().padStart(3, '0')}"
      }

    return integerPart + fractionPart
  }

  /**
   * Returns the placeholder shown while the timer is running with "hide while running" enabled for
   * the requested [decimals] precision (`0..3`).
   */
  fun hiddenPlaceholder(decimals: Int): String =
    when (decimals.coerceIn(AppSettings.MIN_TIMER_DECIMALS, AppSettings.MAX_TIMER_DECIMALS)) {
      0 -> "-"
      1 -> "-.-"
      2 -> "-.--"
      else -> "-.---"
    }
}
