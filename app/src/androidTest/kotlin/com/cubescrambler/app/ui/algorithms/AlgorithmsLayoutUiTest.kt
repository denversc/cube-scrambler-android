package com.cubescrambler.app.ui.algorithms

import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.testing.setFixedViewportContent
import com.cubescrambler.app.testing.waitForTagSelected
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
    composeTestRule.setFixedViewportContent(width = viewportWidth) {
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

  private fun openPllTab() {
    composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_PLL).performScrollTo().performClick()
    composeTestRule.waitForTagSelected(AlgorithmsTestTags.TAB_PLL)
  }
}
