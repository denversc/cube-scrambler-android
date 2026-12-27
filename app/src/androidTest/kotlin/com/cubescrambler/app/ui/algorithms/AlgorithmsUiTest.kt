package com.cubescrambler.app.ui.algorithms

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cubescrambler.app.CubeScramblerApplication
import com.cubescrambler.app.MainActivity
import com.cubescrambler.app.R
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.ui.scrambler.ScramblerTestTags
import com.cubescrambler.app.ui.settings.SettingsTestTags
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.comparables.shouldBeLessThanOrEqualTo
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AlgorithmsUiTest {
  @get:Rule val composeTestRule = createAndroidComposeRule<MainActivity>()

  private val activity
    get() = composeTestRule.activity

  private val settingsRepository
    get() = (activity.application as CubeScramblerApplication).appContainer.settingsRepository

  @Test
  fun switchesTabsByTapAndHorizontalSwipe() {
    withCleanDefaults {
      openAlgorithmsTab()
      waitUntilTabSelected(AlgorithmsTestTags.TAB_OLL)
      assertSectionHeaderVisible(AlgorithmSectionId.OLL_EDGES)
      assertSectionHeaderVisible(AlgorithmSectionId.OLL_CORNERS)

      composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_PLL).performClick()
      waitUntilTabSelected(AlgorithmsTestTags.TAB_PLL)
      composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_OLL).assertIsNotSelected()
      assertSectionHeaderVisible(AlgorithmSectionId.PLL_CORNERS)
      assertSectionHeaderVisible(AlgorithmSectionId.PLL_EDGES)

      composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_OLL).performClick()
      waitUntilTabSelected(AlgorithmsTestTags.TAB_OLL)
      composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_PLL).assertIsNotSelected()
      assertSectionHeaderVisible(AlgorithmSectionId.OLL_EDGES)

      swipePagerLeft()
      waitUntilTabSelected(AlgorithmsTestTags.TAB_PLL)
      assertSectionHeaderVisible(AlgorithmSectionId.PLL_CORNERS)
      assertSectionHeaderVisible(AlgorithmSectionId.PLL_EDGES)

      swipePagerRight()
      waitUntilTabSelected(AlgorithmsTestTags.TAB_OLL)
      assertSectionHeaderVisible(AlgorithmSectionId.OLL_EDGES)
      assertSectionHeaderVisible(AlgorithmSectionId.OLL_CORNERS)
    }
  }

  @Test
  fun preservesActiveTabAcrossSettingsAndBottomNavSwitches() {
    withCleanDefaults {
      openAlgorithmsTab()
      composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_PLL).performClick()
      waitUntilTabSelected(AlgorithmsTestTags.TAB_PLL)

      openSettings()
      navigateBackFromSettings()
      waitUntilTabSelected(AlgorithmsTestTags.TAB_PLL)
      composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_OLL).assertIsNotSelected()

      openScramblerTab()
      openAlgorithmsTab(expectOllSelected = false)
      waitUntilTabSelected(AlgorithmsTestTags.TAB_PLL)
      composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_OLL).assertIsNotSelected()

      composeTestRule.activityRule.scenario.recreate()
      composeTestRule.waitForIdle()
      waitUntilTabSelected(AlgorithmsTestTags.TAB_PLL)
      composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_OLL).assertIsNotSelected()
    }
  }

  @Test
  fun togglesCollapsibleSectionAndPersistsAcrossNavigation() {
    val expanded = activity.getString(R.string.algorithms_state_expanded)
    val collapsed = activity.getString(R.string.algorithms_state_collapsed)
    val headerTag = AlgorithmsTestTags.sectionHeaderTag(AlgorithmSectionId.OLL_EDGES)
    val contentTag = AlgorithmsTestTags.sectionContentTag(AlgorithmSectionId.OLL_EDGES)
    val dotRowTag = AlgorithmsTestTags.caseRowTag("oll-dot")

    withCleanDefaults {
      openAlgorithmsTab()
      composeTestRule
        .onNodeWithTag(headerTag)
        .assertIsDisplayed()
        .assert(hasStateDescription(expanded))
      composeTestRule.onNodeWithTag(dotRowTag).assertIsDisplayed()

      composeTestRule.onNodeWithTag(headerTag).performClick()
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithTag(headerTag).assert(hasStateDescription(collapsed))
            composeTestRule.onNodeWithTag(contentTag).assertDoesNotExist()
            composeTestRule.onNodeWithTag(dotRowTag).assertDoesNotExist()
            true
          }
          .getOrDefault(false)
      }
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runBlocking { settingsRepository.settings.first().algOllEdgesCollapsed }
      }

      openSettings()
      navigateBackFromSettings()
      composeTestRule
        .onNodeWithTag(headerTag)
        .assertIsDisplayed()
        .assert(hasStateDescription(collapsed))
      composeTestRule.onNodeWithTag(contentTag).assertDoesNotExist()

      openScramblerTab()
      openAlgorithmsTab()
      composeTestRule
        .onNodeWithTag(headerTag)
        .assertIsDisplayed()
        .assert(hasStateDescription(collapsed))
      composeTestRule.onNodeWithTag(contentTag).assertDoesNotExist()

      composeTestRule.onNodeWithTag(headerTag).performClick()
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithTag(headerTag).assert(hasStateDescription(expanded))
            composeTestRule.onNodeWithTag(dotRowTag).assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runBlocking { !settingsRepository.settings.first().algOllEdgesCollapsed }
      }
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

    withCleanDefaults {
      openAlgorithmsTab()
      composeTestRule.onNodeWithTag(ollEdgesHeaderTag).performClick()
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runBlocking { settingsRepository.settings.first().algOllEdgesCollapsed }
      }

      openSettings()
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithTag(SettingsTestTags.HUB_ALGORITHMS).assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }
      composeTestRule.onNodeWithTag(SettingsTestTags.HUB_ALGORITHMS).performClick()
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule
              .onNodeWithText(activity.getString(R.string.settings_algorithm_cube_scale))
              .assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }
      composeTestRule
        .onNodeWithText(activity.getString(R.string.settings_algorithm_text_scale))
        .performScrollTo()
        .assertIsDisplayed()

      bumpScaleTo200(cubePrefix)
      bumpScaleTo200(textPrefix)
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        val current = runBlocking { settingsRepository.settings.first() }
        current.algorithmCubeScale == AppSettings.MAX_SCALE &&
          current.algorithmTextScale == AppSettings.MAX_SCALE
      }

      navigateBackFromSettings()
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithTag(SettingsTestTags.HUB_ALGORITHMS).assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }
      navigateBackFromSettings()
      waitUntilTabSelected(AlgorithmsTestTags.TAB_OLL)
      composeTestRule
        .onNodeWithTag(AlgorithmsTestTags.caseRowTag("oll-sune"))
        .performScrollTo()
        .assertIsDisplayed()

      swipePagerLeft()
      waitUntilTabSelected(AlgorithmsTestTags.TAB_PLL)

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

      openSettings()
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithTag(SettingsTestTags.HUB_ADVANCED).assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }
      composeTestRule.onNodeWithTag(SettingsTestTags.HUB_ADVANCED).performClick()
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule
              .onNodeWithTag(SettingsTestTags.RESET_DEFAULTS_BUTTON)
              .assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }
      composeTestRule
        .onNodeWithTag(SettingsTestTags.RESET_DEFAULTS_BUTTON)
        .performScrollTo()
        .performClick()

      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        val current = runBlocking { settingsRepository.settings.first() }
        current.algorithmCubeScale == AppSettings.DEFAULT_SCALE &&
          current.algorithmTextScale == AppSettings.DEFAULT_SCALE &&
          !current.algOllEdgesCollapsed
      }

      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithText(undoLabel).assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }
      composeTestRule.onNodeWithText(undoLabel).performClick()

      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        val current = runBlocking { settingsRepository.settings.first() }
        current.algorithmCubeScale == AppSettings.MAX_SCALE &&
          current.algorithmTextScale == AppSettings.MAX_SCALE &&
          current.algOllEdgesCollapsed
      }

      navigateBackFromSettings()
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithTag(SettingsTestTags.HUB_ALGORITHMS).assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }
      composeTestRule.onNodeWithTag(SettingsTestTags.HUB_ALGORITHMS).performClick()
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithTag("${cubePrefix}_value").assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }
      composeTestRule
        .onNodeWithTag("${cubePrefix}_value")
        .performScrollTo()
        .assertTextEquals("200%")
      composeTestRule
        .onNodeWithTag("${textPrefix}_value")
        .performScrollTo()
        .assertTextEquals("200%")

      val restored = runBlocking { settingsRepository.settings.first() }
      restored.algorithmCubeScale shouldBe AppSettings.MAX_SCALE
      restored.algorithmTextScale shouldBe AppSettings.MAX_SCALE
      restored.algOllEdgesCollapsed.shouldBeTrue()

      navigateBackFromSettings()
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithTag(SettingsTestTags.HUB_ALGORITHMS).assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }
      navigateBackFromSettings()
      waitUntilTabSelected(AlgorithmsTestTags.TAB_PLL)
      composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_OLL).performClick()
      waitUntilTabSelected(AlgorithmsTestTags.TAB_OLL)
      composeTestRule
        .onNodeWithTag(ollEdgesHeaderTag)
        .performScrollTo()
        .assertIsDisplayed()
        .assert(hasStateDescription(collapsed))
    }
  }

  @Test
  fun exposesTalkBackContentDescriptionsForRepresentativeDiagrams() {
    withCleanDefaults {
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
      waitUntilTabSelected(AlgorithmsTestTags.TAB_PLL)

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
  }

  private fun withCleanDefaults(block: () -> Unit) {
    runBlocking {
      settingsRepository.resetToDefaults()
      settingsRepository.setLastScramble(null)
    }
    try {
      block()
    } finally {
      runBlocking {
        settingsRepository.resetToDefaults()
        settingsRepository.setLastScramble(null)
      }
    }
  }

  private fun openAlgorithmsTab(expectOllSelected: Boolean = true) {
    val algorithmsTab = activity.getString(R.string.nav_algorithms)
    composeTestRule.onNode(hasText(algorithmsTab) and hasClickAction()).performClick()
    composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
      runCatching {
          composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_OLL).assertIsDisplayed()
          composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_PLL).assertIsDisplayed()
          if (expectOllSelected) {
            composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_OLL).assertIsSelected()
          }
          true
        }
        .getOrDefault(false)
    }
  }

  private fun openScramblerTab() {
    val scramblerTab = activity.getString(R.string.nav_scrambler)
    composeTestRule.onNode(hasText(scramblerTab) and hasClickAction()).performClick()
    composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
      runCatching {
          composeTestRule.onNodeWithTag(ScramblerTestTags.SCRAMBLE_CARD).assertIsDisplayed()
          true
        }
        .getOrDefault(false)
    }
  }

  private fun openSettings() {
    val settingsCd = activity.getString(R.string.settings)
    val navigateBackCd = activity.getString(R.string.navigate_back)
    composeTestRule.onNodeWithContentDescription(settingsCd).performClick()
    composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
      runCatching {
          composeTestRule.onNodeWithContentDescription(navigateBackCd).assertIsDisplayed()
          true
        }
        .getOrDefault(false)
    }
  }

  private fun navigateBackFromSettings() {
    val navigateBackCd = activity.getString(R.string.navigate_back)
    composeTestRule.onNodeWithContentDescription(navigateBackCd).performClick()
    composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
      runCatching {
          composeTestRule.onNodeWithTag(AlgorithmsTestTags.PAGER).assertIsDisplayed()
          true
        }
        .getOrDefault(false)
    }
  }

  private fun waitUntilTabSelected(tabTag: String) {
    composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
      runCatching {
          composeTestRule.onNodeWithTag(tabTag).assertIsSelected()
          true
        }
        .getOrDefault(false)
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
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithTag("${prefix}_value").assertTextEquals(expected)
            true
          }
          .getOrDefault(false)
      }
    }
  }

  private companion object {
    const val TIMEOUT_MILLIS = 5_000L
    const val NARROW_STACKING_WIDTH_DP = 420
  }
}
