package com.cubescrambler.app.ui.timer

import io.kotest.matchers.shouldBe
import org.junit.Test

class TimerFormatterTest {
  @Test
  fun formatsZeroAcrossAllPrecisions() {
    TimerFormatter.formatTime(0L, 0) shouldBe "0"
    TimerFormatter.formatTime(0L, 1) shouldBe "0.0"
    TimerFormatter.formatTime(0L, 2) shouldBe "0.00"
    TimerFormatter.formatTime(0L, 3) shouldBe "0.000"
  }

  @Test
  fun clampsNegativeMillisToZero() {
    TimerFormatter.formatTime(-1L, 3) shouldBe "0.000"
    TimerFormatter.formatTime(-99_999L, 2) shouldBe "0.00"
    TimerFormatter.formatTime(Long.MIN_VALUE, 0) shouldBe "0"
  }

  @Test
  fun clampsDecimalsToSupportedRange() {
    TimerFormatter.formatTime(1_234L, -3) shouldBe "1"
    TimerFormatter.formatTime(1_234L, -1) shouldBe "1"
    TimerFormatter.formatTime(1_234L, 4) shouldBe "1.234"
    TimerFormatter.formatTime(1_234L, 10) shouldBe "1.234"
  }

  @Test
  fun truncatesWithoutRounding() {
    TimerFormatter.formatTime(999L, 0) shouldBe "0"
    TimerFormatter.formatTime(999L, 1) shouldBe "0.9"
    TimerFormatter.formatTime(999L, 2) shouldBe "0.99"
    TimerFormatter.formatTime(999L, 3) shouldBe "0.999"

    TimerFormatter.formatTime(9_429L, 2) shouldBe "9.42"
    TimerFormatter.formatTime(59_999L, 0) shouldBe "59"
    TimerFormatter.formatTime(59_999L, 1) shouldBe "59.9"
    TimerFormatter.formatTime(59_999L, 2) shouldBe "59.99"
    TimerFormatter.formatTime(59_999L, 3) shouldBe "59.999"
  }

  @Test
  fun padsLeadingZerosInFractionalDigits() {
    TimerFormatter.formatTime(1_005L, 3) shouldBe "1.005"
    TimerFormatter.formatTime(1_005L, 2) shouldBe "1.00"
    TimerFormatter.formatTime(1_005L, 1) shouldBe "1.0"
    TimerFormatter.formatTime(1_059L, 2) shouldBe "1.05"
  }

  @Test
  fun rollsOverToMinutesWithZeroPaddedSeconds() {
    TimerFormatter.formatTime(60_000L, 3) shouldBe "1:00.000"
    TimerFormatter.formatTime(65_005L, 3) shouldBe "1:05.005"
    TimerFormatter.formatTime(725_000L, 0) shouldBe "12:05"
    TimerFormatter.formatTime(3_599_999L, 3) shouldBe "59:59.999"
    TimerFormatter.formatTime(3_600_000L, 3) shouldBe "60:00.000"
  }

  @Test
  fun returnsHiddenPlaceholderForEachPrecisionWithClamping() {
    TimerFormatter.hiddenPlaceholder(-1) shouldBe "-"
    TimerFormatter.hiddenPlaceholder(0) shouldBe "-"
    TimerFormatter.hiddenPlaceholder(1) shouldBe "-.-"
    TimerFormatter.hiddenPlaceholder(2) shouldBe "-.--"
    TimerFormatter.hiddenPlaceholder(3) shouldBe "-.---"
    TimerFormatter.hiddenPlaceholder(5) shouldBe "-.---"
  }
}
