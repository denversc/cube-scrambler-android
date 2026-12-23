package com.cubescrambler.app.ui.algorithms

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.ui.theme.CubeScramblerTheme
import com.cubescrambler.app.ui.theme.ThemeMode
import io.kotest.matchers.comparables.shouldBeLessThan
import io.kotest.matchers.comparables.shouldBeLessThanOrEqualTo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AlgorithmsLayoutUiTest {
  @get:Rule val composeTestRule = createComposeRule()

  private val tPermCase = AlgorithmsCatalog.allCases.first { it.id == "pll-t" }

  @Test
  fun tPermStacksVerticallyAt200ScaleInNarrowViewport() {
    setAlgorithmsContent(viewportWidth = 320.dp)
    openPllTab()

    composeTestRule.onNodeWithTag(AlgorithmsTestTags.caseRowTag("pll-t")).performScrollTo()
    val diagramBounds =
      composeTestRule
        .onNodeWithTag(AlgorithmsTestTags.caseDiagramTag("pll-t"))
        .assertExists()
        .getUnclippedBoundsInRoot()
    val notationBounds =
      composeTestRule.onNodeWithText(tPermCase.notation).assertExists().getUnclippedBoundsInRoot()

    diagramBounds.bottom shouldBeLessThanOrEqualTo notationBounds.top
  }

  @Test
  fun tPermStaysSideBySideAt200ScaleInWideViewport() {
    setAlgorithmsContent(viewportWidth = 640.dp)
    openPllTab()

    composeTestRule.onNodeWithTag(AlgorithmsTestTags.caseRowTag("pll-t")).performScrollTo()
    val diagramBounds =
      composeTestRule
        .onNodeWithTag(AlgorithmsTestTags.caseDiagramTag("pll-t"))
        .assertExists()
        .getUnclippedBoundsInRoot()
    val notationBounds =
      composeTestRule.onNodeWithText(tPermCase.notation).assertExists().getUnclippedBoundsInRoot()

    diagramBounds.right shouldBeLessThanOrEqualTo notationBounds.left
    diagramBounds.top shouldBeLessThan notationBounds.bottom
    notationBounds.top shouldBeLessThan diagramBounds.bottom
  }

  private fun setAlgorithmsContent(viewportWidth: Dp) {
    composeTestRule.setContent {
      val baseDensity = LocalDensity.current
      CompositionLocalProvider(
        LocalDensity provides Density(density = baseDensity.density, fontScale = 1f),
      ) {
        CubeScramblerTheme(themeMode = ThemeMode.LIGHT) {
          // Wrap in a horizontalScroll viewport so wide widths (e.g. 640.dp) are not clamped on
          // narrow phone screens while keeping tabs and rows scrollable for interaction.
          Box(modifier = Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
            Box(modifier = Modifier.width(viewportWidth).fillMaxHeight()) {
              AlgorithmsScreenContent(
                uiState =
                  AlgorithmsUiState(
                    isLoaded = true,
                    cubeScale = AppSettings.MAX_SCALE,
                    textScale = AppSettings.MAX_SCALE,
                  ),
                isDarkTheme = false,
                onToggleSection = {},
              )
            }
          }
        }
      }
    }
  }

  private fun openPllTab() {
    composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_PLL).performScrollTo().performClick()
    composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
      runCatching {
          composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_PLL).assertIsSelected()
          true
        }
        .getOrDefault(false)
    }
  }

  private companion object {
    const val TIMEOUT_MILLIS = 5_000L
  }
}
