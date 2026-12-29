package com.cubescrambler.app.ui.components

/**
 * Returns the next lower [step]-aligned boundary below [value] (clamped to `[min, max]`), landing
 * on [min] once [value] is at or below [min].
 */
internal fun stepDownBounded(value: Int, min: Int, max: Int, step: Int): Int {
  val clamped = value.coerceIn(min, max)
  if (clamped <= min) return min
  val stepIndex = (clamped - min - 1) / step
  return (min + stepIndex * step).coerceAtLeast(min)
}

/**
 * Returns the next higher [step]-aligned boundary above [value] (clamped to `[min, max]`), landing
 * on [max] once [value] is at or above [max].
 */
internal fun stepUpBounded(value: Int, min: Int, max: Int, step: Int): Int {
  val clamped = value.coerceIn(min, max)
  if (clamped >= max) return max
  val stepIndex = (clamped - min) / step + 1
  return (min + stepIndex * step).coerceAtMost(max)
}
