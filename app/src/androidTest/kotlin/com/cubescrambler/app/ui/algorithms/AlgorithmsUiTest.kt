package com.cubescrambler.app.ui.algorithms

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cubescrambler.app.MainActivity
import com.cubescrambler.app.R
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.testing.clickBottomTab
import com.cubescrambler.app.testing.navigateSettingsBack
import com.cubescrambler.app.testing.openSettingsHub
import com.cubescrambler.app.testing.openSettingsSubpage
import com.cubescrambler.app.testing.resetSettingsForTest
import com.cubescrambler.app.testing.settingsRepository
import com.cubescrambler.app.testing.tearDownSettingsAndClock
import com.cubescrambler.app.testing.waitForScramblerLoaded
import com.cubescrambler.app.testing.waitForTagDisplayed
import com.cubescrambler.app.testing.waitForTagSelected
import com.cubescrambler.app.testing.waitForTagText
import com.cubescrambler.app.testing.waitUntilCondition
import com.cubescrambler.app.testing.waitUntilNode
import com.cubescrambler.app.ui.settings.SettingsTestTags
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.comparables.shouldBeLessThanOrEqualTo
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AlgorithmsUiTest {
  @get:Rule val composeTestRule = createAndroidComposeRule<MainActivity>()

  private val activity
    get() = composeTestRule.activity

  @Before
  fun setUp() {
    composeTestRule.resetSettingsForTest(clearLastScramble = true)
  }

  @After
  fun tearDown() {
    composeTestRule.tearDownSettingsAndClock()
  }

  @Test
  fun switchesTabsByTapAndHorizontalSwipe() {
    openAlgorithmsTab()
    composeTestRule.waitForTagSelected(AlgorithmsTestTags.TAB_OLL)
    assertSectionHeaderVisible(AlgorithmSectionId.OLL_EDGES)
    assertSectionHeaderVisible(AlgorithmSectionId.OLL_CORNERS)

    composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_PLL).performClick()
    composeTestRule.waitForTagSelected(AlgorithmsTestTags.TAB_PLL)
    composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_OLL).assertIsNotSelected()
    assertSectionHeaderVisible(AlgorithmSectionId.PLL_CORNERS)
    assertSectionHeaderVisible(AlgorithmSectionId.PLL_EDGES)

    composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_OLL).performClick()
    composeTestRule.waitForTagSelected(AlgorithmsTestTags.TAB_OLL)
    composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_PLL).assertIsNotSelected()
    assertSectionHeaderVisible(AlgorithmSectionId.OLL_EDGES)

    swipePagerLeft()
    composeTestRule.waitForTagSelected(AlgorithmsTestTags.TAB_PLL)
    assertSectionHeaderVisible(AlgorithmSectionId.PLL_CORNERS)
    assertSectionHeaderVisible(AlgorithmSectionId.PLL_EDGES)

    swipePagerRight()
    composeTestRule.waitForTagSelected(AlgorithmsTestTags.TAB_OLL)
    assertSectionHeaderVisible(AlgorithmSectionId.OLL_EDGES)
    assertSectionHeaderVisible(AlgorithmSectionId.OLL_CORNERS)
  }

  @Test
  fun preservesActiveTabAcrossSettingsAndBottomNavSwitches() {
    openAlgorithmsTab()
    composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_PLL).performClick()
    composeTestRule.waitForTagSelected(AlgorithmsTestTags.TAB_PLL)

    composeTestRule.openSettingsHub()
    composeTestRule.navigateSettingsBack(expectedTag = AlgorithmsTestTags.PAGER)
    composeTestRule.waitForTagSelected(AlgorithmsTestTags.TAB_PLL)
    composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_OLL).assertIsNotSelected()

    composeTestRule.clickBottomTab(R.string.nav_scrambler)
    composeTestRule.waitForScramblerLoaded()
    openAlgorithmsTab(expectOllSelected = false)
    composeTestRule.waitForTagSelected(AlgorithmsTestTags.TAB_PLL)
    composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_OLL).assertIsNotSelected()

    composeTestRule.activityRule.scenario.recreate()
    composeTestRule.waitForIdle()
    composeTestRule.waitForTagSelected(AlgorithmsTestTags.TAB_PLL)
    composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_OLL).assertIsNotSelected()
  }

  @Test
  fun togglesCollapsibleSectionAndPersistsAcrossNavigation() {
    val expanded = activity.getString(R.string.algorithms_state_expanded)
    val collapsed = activity.getString(R.string.algorithms_state_collapsed)
    val headerTag = AlgorithmsTestTags.sectionHeaderTag(AlgorithmSectionId.OLL_EDGES)
    val contentTag = AlgorithmsTestTags.sectionContentTag(AlgorithmSectionId.OLL_EDGES)
    val dotRowTag = AlgorithmsTestTags.caseRowTag("oll-dot")

    openAlgorithmsTab()
    composeTestRule
      .onNodeWithTag(headerTag)
      .assertIsDisplayed()
      .assert(hasStateDescription(expanded))
    composeTestRule.onNodeWithTag(dotRowTag).assertIsDisplayed()

    composeTestRule.onNodeWithTag(headerTag).performClick()
    composeTestRule.waitUntilNode {
      composeTestRule.onNodeWithTag(headerTag).assert(hasStateDescription(collapsed))
      composeTestRule.onNodeWithTag(contentTag).assertDoesNotExist()
      composeTestRule.onNodeWithTag(dotRowTag).assertDoesNotExist()
    }
    composeTestRule.waitUntilCondition {
      runBlocking { composeTestRule.settingsRepository.settings.first().algOllEdgesCollapsed }
    }

    composeTestRule.openSettingsHub()
    composeTestRule.navigateSettingsBack(expectedTag = AlgorithmsTestTags.PAGER)
    composeTestRule
      .onNodeWithTag(headerTag)
      .assertIsDisplayed()
      .assert(hasStateDescription(collapsed))
    composeTestRule.onNodeWithTag(contentTag).assertDoesNotExist()

    composeTestRule.clickBottomTab(R.string.nav_scrambler)
    composeTestRule.waitForScramblerLoaded()
    openAlgorithmsTab()
    composeTestRule
      .onNodeWithTag(headerTag)
      .assertIsDisplayed()
      .assert(hasStateDescription(collapsed))
    composeTestRule.onNodeWithTag(contentTag).assertDoesNotExist()

    composeTestRule.onNodeWithTag(headerTag).performClick()
    composeTestRule.waitUntilNode {
      composeTestRule.onNodeWithTag(headerTag).assert(hasStateDescription(expanded))
      composeTestRule.onNodeWithTag(dotRowTag).assertIsDisplayed()
    }
    composeTestRule.waitUntilCondition {
      runBlocking { !composeTestRule.settingsRepository.settings.first().algOllEdgesCollapsed }
    }
  }

  @Test
  fun settingsScale200StacksOverflowSwipesAndResetUndoRestores() {
    val cubePrefix = SettingsTestTags.ALGORITHM_CUBE_SCALE_PREFIX
    val textPrefix = SettingsTestTags.ALGORITHM_TEXT_SCALE_PREFIX
    val undoLabel = activity.getString(R.string.settings_reset_snackbar_undo)
    val collapsed = activity.getString(R.string.algorithms_state_collapsed)
    val ollEdgesHeaderTag = AlgorithmsTestTags.sectionHeaderTag(AlgorithmSectionId.OLL_EDGES)
    val tPermCase = AlgorithmsCatalog.allCases.first { it.id == "pll-t" }

    openAlgorithmsTab()
    composeTestRule.onNodeWithTag(ollEdgesHeaderTag).performClick()
    composeTestRule.waitUntilCondition {
      runBlocking { composeTestRule.settingsRepository.settings.first().algOllEdgesCollapsed }
    }

    composeTestRule.openSettingsHub()
    composeTestRule.openSettingsSubpage(SettingsTestTags.HUB_ALGORITHMS)
    composeTestRule.waitUntilNode {
      composeTestRule
        .onNodeWithText(activity.getString(R.string.settings_algorithm_cube_scale))
        .assertIsDisplayed()
    }
    composeTestRule
      .onNodeWithText(activity.getString(R.string.settings_algorithm_text_scale))
      .performScrollTo()
      .assertIsDisplayed()

    bumpScaleTo200(cubePrefix)
    bumpScaleTo200(textPrefix)
    composeTestRule.waitUntilCondition {
      val current = runBlocking { composeTestRule.settingsRepository.settings.first() }
      current.algorithmCubeScale == AppSettings.MAX_SCALE &&
        current.algorithmTextScale == AppSettings.MAX_SCALE
    }

    composeTestRule.navigateSettingsBack(expectedTag = SettingsTestTags.HUB_ALGORITHMS)
    composeTestRule.navigateSettingsBack(expectedTag = AlgorithmsTestTags.PAGER)
    composeTestRule.waitForTagSelected(AlgorithmsTestTags.TAB_OLL)
    composeTestRule
      .onNodeWithTag(AlgorithmsTestTags.caseRowTag("oll-sune"))
      .performScrollTo()
      .assertIsDisplayed()

    swipePagerLeft()
    composeTestRule.waitForTagSelected(AlgorithmsTestTags.TAB_PLL)

    composeTestRule
      .onNodeWithTag(AlgorithmsTestTags.caseRowTag("pll-t"))
      .performScrollTo()
      .assertIsDisplayed()
    val tPermDiagramBounds =
      composeTestRule
        .onNodeWithTag(AlgorithmsTestTags.caseDiagramTag("pll-t"))
        .assertIsDisplayed()
        .getUnclippedBoundsInRoot()
    val tPermNotationBounds =
      composeTestRule
        .onNodeWithText(tPermCase.notation)
        .assertIsDisplayed()
        .getUnclippedBoundsInRoot()
    if (activity.resources.configuration.screenWidthDp <= NARROW_STACKING_WIDTH_DP) {
      tPermDiagramBounds.bottom shouldBeLessThanOrEqualTo tPermNotationBounds.top
    } else {
      val stacked = tPermDiagramBounds.bottom <= tPermNotationBounds.top
      val sideBySide = tPermDiagramBounds.right <= tPermNotationBounds.left
      (stacked || sideBySide).shouldBeTrue()
    }

    composeTestRule.openSettingsHub()
    composeTestRule.openSettingsSubpage(SettingsTestTags.HUB_ADVANCED)
    composeTestRule.waitForTagDisplayed(SettingsTestTags.RESET_DEFAULTS_BUTTON)
    composeTestRule
      .onNodeWithTag(SettingsTestTags.RESET_DEFAULTS_BUTTON)
      .performScrollTo()
      .performClick()

    composeTestRule.waitUntilCondition {
      val current = runBlocking { composeTestRule.settingsRepository.settings.first() }
      current.algorithmCubeScale == AppSettings.DEFAULT_SCALE &&
        current.algorithmTextScale == AppSettings.DEFAULT_SCALE &&
        !current.algOllEdgesCollapsed
    }

    composeTestRule.waitUntilNode { composeTestRule.onNodeWithText(undoLabel).assertIsDisplayed() }
    composeTestRule.onNodeWithText(undoLabel).performClick()

    composeTestRule.waitUntilCondition {
      val current = runBlocking { composeTestRule.settingsRepository.settings.first() }
      current.algorithmCubeScale == AppSettings.MAX_SCALE &&
        current.algorithmTextScale == AppSettings.MAX_SCALE &&
        current.algOllEdgesCollapsed
    }

    composeTestRule.navigateSettingsBack()
    composeTestRule.openSettingsSubpage(SettingsTestTags.HUB_ALGORITHMS)
    composeTestRule.waitForTagDisplayed("${cubePrefix}_value")
    composeTestRule.onNodeWithTag("${cubePrefix}_value").performScrollTo().assertTextEquals("200%")
    composeTestRule.onNodeWithTag("${textPrefix}_value").performScrollTo().assertTextEquals("200%")

    val restored = runBlocking { composeTestRule.settingsRepository.settings.first() }
    restored.algorithmCubeScale shouldBe AppSettings.MAX_SCALE
    restored.algorithmTextScale shouldBe AppSettings.MAX_SCALE
    restored.algOllEdgesCollapsed.shouldBeTrue()

    composeTestRule.navigateSettingsBack(expectedTag = SettingsTestTags.HUB_ALGORITHMS)
    composeTestRule.navigateSettingsBack(expectedTag = AlgorithmsTestTags.PAGER)
    composeTestRule.waitForTagSelected(AlgorithmsTestTags.TAB_PLL)
    composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_OLL).performClick()
    composeTestRule.waitForTagSelected(AlgorithmsTestTags.TAB_OLL)
    composeTestRule
      .onNodeWithTag(ollEdgesHeaderTag)
      .performScrollTo()
      .assertIsDisplayed()
      .assert(hasStateDescription(collapsed))
  }

  @Test
  fun exposesTalkBackContentDescriptionsForRepresentativeDiagrams() {
    openAlgorithmsTab()
    composeTestRule
      .onNodeWithTag(AlgorithmsTestTags.caseDiagramTag("oll-dot"))
      .performScrollTo()
      .assertIsDisplayed()
      .assertContentDescriptionEquals(activity.getString(R.string.algorithms_case_oll_dot))
    composeTestRule
      .onNodeWithTag(AlgorithmsTestTags.caseDiagramTag("oll-sune"))
      .performScrollTo()
      .assertIsDisplayed()
      .assertContentDescriptionEquals(activity.getString(R.string.algorithms_case_oll_sune))

    composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_PLL).performClick()
    composeTestRule.waitForTagSelected(AlgorithmsTestTags.TAB_PLL)

    composeTestRule
      .onNodeWithTag(AlgorithmsTestTags.caseDiagramTag("pll-t"))
      .performScrollTo()
      .assertIsDisplayed()
      .assertContentDescriptionEquals(activity.getString(R.string.algorithms_case_pll_t))
    composeTestRule
      .onNodeWithTag(AlgorithmsTestTags.caseDiagramTag("pll-ua"))
      .performScrollTo()
      .assertIsDisplayed()
      .assertContentDescriptionEquals(activity.getString(R.string.algorithms_case_pll_ua))
  }

  private fun openAlgorithmsTab(expectOllSelected: Boolean = true) {
    composeTestRule.clickBottomTab(R.string.nav_algorithms)
    composeTestRule.waitUntilNode {
      composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_OLL).assertIsDisplayed()
      composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_PLL).assertIsDisplayed()
      if (expectOllSelected) {
        composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_OLL).assertIsSelected()
      }
    }
  }

  private fun assertSectionHeaderVisible(sectionId: AlgorithmSectionId) {
    val headerTag = AlgorithmsTestTags.sectionHeaderTag(sectionId)
    val title = activity.getString(sectionId.titleRes)
    composeTestRule.onNodeWithTag(headerTag).performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText(title).assertIsDisplayed()
  }

  private fun swipePagerLeft() {
    composeTestRule.onNodeWithTag(AlgorithmsTestTags.PAGER).performTouchInput {
      swipeLeft(startX = width * 0.85f, endX = width * 0.15f)
    }
  }

  private fun swipePagerRight() {
    composeTestRule.onNodeWithTag(AlgorithmsTestTags.PAGER).performTouchInput {
      swipeRight(startX = width * 0.15f, endX = width * 0.85f)
    }
  }

  private fun bumpScaleTo200(prefix: String) {
    val expectedSteps = listOf("125%", "150%", "175%", "200%")
    composeTestRule.onNodeWithTag("${prefix}_value").performScrollTo().assertTextEquals("100%")
    for (expected in expectedSteps) {
      composeTestRule.onNodeWithTag("${prefix}_increase").performScrollTo().performClick()
      composeTestRule.waitForTagText("${prefix}_value", expected)
    }
  }

  private companion object {
    const val NARROW_STACKING_WIDTH_DP = 420
  }
}
