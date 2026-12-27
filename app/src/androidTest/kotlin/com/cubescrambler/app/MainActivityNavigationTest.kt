package com.cubescrambler.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cubescrambler.app.ui.algorithms.AlgorithmSectionId
import com.cubescrambler.app.ui.algorithms.AlgorithmsTestTags
import com.cubescrambler.app.ui.scrambler.ScramblerTestTags
import com.cubescrambler.app.ui.settings.SettingsTestTags
import com.cubescrambler.app.ui.theme.ThemeMode
import com.cubescrambler.app.ui.timer.TimerTestTags
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityNavigationTest {
  @get:Rule val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun launchesOnScramblerAndSwitchesTabs() {
    val activity = composeTestRule.activity
    val settingsRepository =
      (activity.application as CubeScramblerApplication).appContainer.settingsRepository
    val scramblerTab = activity.getString(R.string.nav_scrambler)
    val algorithmsTab = activity.getString(R.string.nav_algorithms)
    val timerTab = activity.getString(R.string.nav_timer)

    runBlocking { settingsRepository.resetToDefaults() }
    try {
      waitForScramblerDisplayed()

      composeTestRule.onNode(hasText(algorithmsTab) and hasClickAction()).performClick()
      composeTestRule.waitUntil(timeoutMillis = 5_000) {
        runCatching {
            composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_OLL).assertIsSelected()
            composeTestRule
              .onNodeWithTag(AlgorithmsTestTags.sectionHeaderTag(AlgorithmSectionId.OLL_EDGES))
              .assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }
      composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_OLL).assertIsSelected()
      composeTestRule
        .onNodeWithText(activity.getString(R.string.algorithms_section_oll_edges))
        .assertIsDisplayed()
      composeTestRule
        .onNodeWithText(activity.getString(R.string.algorithms_section_oll_corners))
        .performScrollTo()
        .assertIsDisplayed()

      composeTestRule.onNode(hasText(timerTab) and hasClickAction()).performClick()
      composeTestRule.waitUntil(timeoutMillis = 5_000) {
        runCatching {
            composeTestRule
              .onNodeWithTag(TimerTestTags.DIGITS)
              .assertIsDisplayed()
              .assertTextEquals("0.000")
            true
          }
          .getOrDefault(false)
      }

      composeTestRule.onNode(hasText(scramblerTab) and hasClickAction()).performClick()
      waitForScramblerDisplayed()
    } finally {
      runBlocking {
        settingsRepository.resetToDefaults()
        settingsRepository.setLastScramble(null)
      }
    }
  }

  @Test
  fun settingsScreenSwitchesThemeModeAndNavigatesBack() {
    val activity = composeTestRule.activity
    val settingsRepository =
      (activity.application as CubeScramblerApplication).appContainer.settingsRepository
    val scramblerTab = activity.getString(R.string.nav_scrambler)
    val algorithmsTab = activity.getString(R.string.nav_algorithms)
    val timerTab = activity.getString(R.string.nav_timer)
    val navigateBackDescription = activity.getString(R.string.navigate_back)
    runBlocking { settingsRepository.resetToDefaults() }
    try {
      val settingsDescription = activity.getString(R.string.settings)
      composeTestRule.onNodeWithContentDescription(settingsDescription).performClick()

      composeTestRule.waitUntil(timeoutMillis = 5_000) {
        runCatching {
            composeTestRule
              .onNodeWithContentDescription(navigateBackDescription)
              .assertIsDisplayed()
            composeTestRule.onNodeWithTag(SettingsTestTags.HUB_APPEARANCE).assertIsDisplayed()
            composeTestRule.onNode(hasText(scramblerTab) and hasClickAction()).assertDoesNotExist()
            true
          }
          .getOrDefault(false)
      }
      composeTestRule.onNodeWithTag(SettingsTestTags.HUB_SCRAMBLER).assertIsDisplayed()
      composeTestRule.onNodeWithTag(SettingsTestTags.HUB_ALGORITHMS).assertIsDisplayed()
      composeTestRule.onNodeWithTag(SettingsTestTags.HUB_TIMER).assertIsDisplayed()
      composeTestRule.onNodeWithTag(SettingsTestTags.HUB_ADVANCED).assertIsDisplayed()
      composeTestRule.onNodeWithTag(SettingsTestTags.HUB_ABOUT).assertIsDisplayed()
      composeTestRule.onNode(hasText(scramblerTab) and hasClickAction()).assertDoesNotExist()
      composeTestRule.onNode(hasText(algorithmsTab) and hasClickAction()).assertDoesNotExist()
      composeTestRule.onNode(hasText(timerTab) and hasClickAction()).assertDoesNotExist()

      composeTestRule.onNodeWithTag(SettingsTestTags.HUB_APPEARANCE).performClick()
      composeTestRule.waitUntil(timeoutMillis = 5_000) {
        runCatching {
            composeTestRule.onNodeWithTag(SettingsTestTags.THEME_AUTO).assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }
      waitUntilSelected(SettingsTestTags.THEME_AUTO)

      composeTestRule.onNodeWithTag(SettingsTestTags.THEME_DARK).performClick()
      waitUntilSelected(SettingsTestTags.THEME_DARK)
      composeTestRule.onNodeWithTag(SettingsTestTags.THEME_DARK).assertIsSelected()
      composeTestRule.onNodeWithTag(SettingsTestTags.THEME_LIGHT).assertIsNotSelected()
      composeTestRule.onNodeWithTag(SettingsTestTags.THEME_AUTO).assertIsNotSelected()
      runBlocking { settingsRepository.settings.first().themeMode } shouldBe ThemeMode.DARK

      composeTestRule.onNodeWithTag(SettingsTestTags.THEME_LIGHT).performClick()
      waitUntilSelected(SettingsTestTags.THEME_LIGHT)
      composeTestRule.onNodeWithTag(SettingsTestTags.THEME_LIGHT).assertIsSelected()
      composeTestRule.onNodeWithTag(SettingsTestTags.THEME_DARK).assertIsNotSelected()
      runBlocking { settingsRepository.settings.first().themeMode } shouldBe ThemeMode.LIGHT

      composeTestRule.onNodeWithTag(SettingsTestTags.THEME_AUTO).performClick()
      waitUntilSelected(SettingsTestTags.THEME_AUTO)
      composeTestRule.onNodeWithTag(SettingsTestTags.THEME_AUTO).assertIsSelected()
      composeTestRule.onNodeWithTag(SettingsTestTags.THEME_LIGHT).assertIsNotSelected()
      runBlocking { settingsRepository.settings.first().themeMode } shouldBe ThemeMode.SYSTEM

      composeTestRule.onNodeWithContentDescription(navigateBackDescription).performClick()
      composeTestRule.waitUntil(timeoutMillis = 5_000) {
        runCatching {
            composeTestRule.onNodeWithTag(SettingsTestTags.HUB_APPEARANCE).assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }
      composeTestRule.onNodeWithContentDescription(navigateBackDescription).performClick()
      waitForScramblerDisplayed()
      composeTestRule.onNode(hasText(scramblerTab) and hasClickAction()).assertIsDisplayed()
      composeTestRule.onNode(hasText(algorithmsTab) and hasClickAction()).assertIsDisplayed()
      composeTestRule.onNode(hasText(timerTab) and hasClickAction()).assertIsDisplayed()
    } finally {
      runBlocking {
        settingsRepository.resetToDefaults()
        settingsRepository.setLastScramble(null)
      }
    }
  }

  private fun waitForScramblerDisplayed() {
    composeTestRule.waitUntil(timeoutMillis = 5_000) {
      runCatching {
          composeTestRule.onNodeWithTag(ScramblerTestTags.SCRAMBLE_CARD).assertIsDisplayed()
          composeTestRule.onNodeWithTag(ScramblerTestTags.SCRAMBLE_TEXT).assertIsDisplayed()
          composeTestRule.onNodeWithTag(ScramblerTestTags.CUBE_NET).assertIsDisplayed()
          composeTestRule.onNodeWithTag(ScramblerTestTags.GENERATE_BUTTON).assertIsDisplayed()
          true
        }
        .getOrDefault(false)
    }
  }

  private fun waitUntilSelected(testTag: String) {
    composeTestRule.waitUntil(timeoutMillis = 5_000) {
      runCatching {
          composeTestRule.onNodeWithTag(testTag).assertIsSelected()
          true
        }
        .getOrDefault(false)
    }
  }
}
