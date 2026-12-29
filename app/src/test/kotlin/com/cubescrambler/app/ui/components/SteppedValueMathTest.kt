package com.cubescrambler.app.ui.components

import com.cubescrambler.app.data.AppSettings
import io.kotest.matchers.shouldBe
import org.junit.Test

class SteppedValueMathTest {
  @Test
  fun snapScaleToStepSnapsToTwentyFivePercentBoundariesAndClamps() {
    snapScaleToStep(50f) shouldBe 50
    snapScaleToStep(75f) shouldBe 75
    snapScaleToStep(100f) shouldBe 100
    snapScaleToStep(125f) shouldBe 125
    snapScaleToStep(150f) shouldBe 150
    snapScaleToStep(175f) shouldBe 175
    snapScaleToStep(200f) shouldBe 200

    snapScaleToStep(62.4f) shouldBe 50
    snapScaleToStep(62.5f) shouldBe 75
    snapScaleToStep(87.6f) shouldBe 100
    snapScaleToStep(112.4f) shouldBe 100
    snapScaleToStep(137.5f) shouldBe 150

    snapScaleToStep(-100f) shouldBe AppSettings.MIN_SCALE
    snapScaleToStep(0f) shouldBe AppSettings.MIN_SCALE
    snapScaleToStep(250f) shouldBe AppSettings.MAX_SCALE
    snapScaleToStep(Float.NEGATIVE_INFINITY) shouldBe AppSettings.MIN_SCALE
    snapScaleToStep(Float.POSITIVE_INFINITY) shouldBe AppSettings.MAX_SCALE
    snapScaleToStep(Float.NaN) shouldBe AppSettings.DEFAULT_SCALE
  }

  @Test
  fun stepDownScaleDecrementsByTwentyFivePercentAndClamps() {
    stepDownScale(20) shouldBe 50
    stepDownScale(50) shouldBe 50
    stepDownScale(75) shouldBe 50
    stepDownScale(100) shouldBe 75
    stepDownScale(125) shouldBe 100
    stepDownScale(150) shouldBe 125
    stepDownScale(175) shouldBe 150
    stepDownScale(200) shouldBe 175
    stepDownScale(250) shouldBe 175

    stepDownScale(110) shouldBe 100
    stepDownScale(120) shouldBe 100
  }

  @Test
  fun stepUpScaleIncrementsByTwentyFivePercentAndClamps() {
    stepUpScale(20) shouldBe 75
    stepUpScale(50) shouldBe 75
    stepUpScale(75) shouldBe 100
    stepUpScale(100) shouldBe 125
    stepUpScale(125) shouldBe 150
    stepUpScale(150) shouldBe 175
    stepUpScale(175) shouldBe 200
    stepUpScale(200) shouldBe 200
    stepUpScale(250) shouldBe 200

    stepUpScale(60) shouldBe 75
    stepUpScale(110) shouldBe 125
  }

  @Test
  fun stepDownHoldTimeMillisDecrementsByOneHundredMillisAndClamps() {
    stepDownHoldTimeMillis(-500) shouldBe 0
    stepDownHoldTimeMillis(0) shouldBe 0
    stepDownHoldTimeMillis(100) shouldBe 0
    stepDownHoldTimeMillis(800) shouldBe 700
    stepDownHoldTimeMillis(1_000) shouldBe 900
    stepDownHoldTimeMillis(10_000) shouldBe 9_900
    stepDownHoldTimeMillis(12_000) shouldBe 9_900

    stepDownHoldTimeMillis(850) shouldBe 800
    stepDownHoldTimeMillis(150) shouldBe 100
    stepDownHoldTimeMillis(50) shouldBe 0
  }

  @Test
  fun stepUpHoldTimeMillisIncrementsByOneHundredMillisAndClamps() {
    stepUpHoldTimeMillis(-500) shouldBe 100
    stepUpHoldTimeMillis(0) shouldBe 100
    stepUpHoldTimeMillis(100) shouldBe 200
    stepUpHoldTimeMillis(800) shouldBe 900
    stepUpHoldTimeMillis(9_900) shouldBe 10_000
    stepUpHoldTimeMillis(10_000) shouldBe 10_000
    stepUpHoldTimeMillis(12_000) shouldBe 10_000

    stepUpHoldTimeMillis(50) shouldBe 100
    stepUpHoldTimeMillis(850) shouldBe 900
    stepUpHoldTimeMillis(9_950) shouldBe 10_000
  }
}
