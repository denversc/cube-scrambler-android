package com.cubescrambler.app

import com.cubescrambler.app.ui.AppDestination
import com.cubescrambler.app.ui.theme.CubeStickerColors
import com.cubescrambler.cube.CubeState
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotBeBlank
import org.junit.Test

class AppSmokeTest {
  @Test
  fun appMetadataAndDestinationsAreConfigured() {
    BuildConfig.APPLICATION_ID shouldBe "com.cubescrambler.app"
    BuildConfig.VERSION_NAME.shouldNotBeBlank()
    BuildConfig.VERSION_CODE shouldBeGreaterThan 0
    CubeState.solved().isSolved().shouldBeTrue()
    AppDestination.entries.map { it.route }.shouldContainExactly("scrambler", "algorithms", "timer")
  }

  @Test
  fun cubeStickerPaletteContainsSixDistinctColors() {
    val colors =
      setOf(
        CubeStickerColors.White,
        CubeStickerColors.Yellow,
        CubeStickerColors.Green,
        CubeStickerColors.Blue,
        CubeStickerColors.Red,
        CubeStickerColors.Orange,
      )
    colors shouldHaveSize 6
  }
}
