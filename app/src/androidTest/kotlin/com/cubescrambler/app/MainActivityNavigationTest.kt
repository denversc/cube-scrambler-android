package com.cubescrambler.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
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
import com.cubescrambler.app.testing.waitUntilNode
import com.cubescrambler.app.ui.algorithms.AlgorithmSectionId
import com.cubescrambler.app.ui.algorithms.AlgorithmsTestTags
import com.cubescrambler.app.ui.settings.SettingsTestTags
import com.cubescrambler.app.ui.theme.ThemeMode
import com.cubescrambler.app.ui.timer.TimerTestTags
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityNavigationTest {
  @get:Rule val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Before
  fun setUp() {
    composeTestRule.resetSettingsForTest(clearLastScramble = false)
  }

  @After
  fun tearDown() {
    composeTestRule.tearDownSettingsAndClock()
  }

  @Test
  fun launchesOnScramblerAndSwitchesTabs() {
    val activity = composeTestRule.activity
    composeTestRule.waitForScramblerLoaded()

    composeTestRule.clickBottomTab(R.string.nav_algorithms)
    composeTestRule.waitUntilNode {
      composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_OLL).assertIsSelected()
      composeTestRule
        .onNodeWithTag(AlgorithmsTestTags.sectionHeaderTag(AlgorithmSectionId.OLL_EDGES))
        .assertIsDisplayed()
    }
    composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_OLL).assertIsSelected()
    composeTestRule
      .onNodeWithText(activity.getString(R.string.algorithms_section_oll_edges))
      .assertIsDisplayed()
    composeTestRule
      .onNodeWithText(activity.getString(R.string.algorithms_section_oll_corners))
      .performScrollTo()
      .assertIsDisplayed()

    composeTestRule.clickBottomTab(R.string.nav_timer)
    composeTestRule.waitUntilNode {
      composeTestRule
        .onNodeWithTag(TimerTestTags.DIGITS)
        .assertIsDisplayed()
        .assertTextEquals("0.000")
    }

    composeTestRule.clickBottomTab(R.string.nav_scrambler)
    composeTestRule.waitForScramblerLoaded()
  }

  @Test
  fun settingsScreenSwitchesThemeModeAndNavigatesBack() {
    val activity = composeTestRule.activity
    val scramblerTab = activity.getString(R.string.nav_scrambler)
    val algorithmsTab = activity.getString(R.string.nav_algorithms)
    val timerTab = activity.getString(R.string.nav_timer)

    composeTestRule.openSettingsHub()
    composeTestRule.waitUntilNode {
      composeTestRule.onNode(hasText(scramblerTab) and hasClickAction()).assertDoesNotExist()
    }
    composeTestRule.onNodeWithTag(SettingsTestTags.HUB_SCRAMBLER).assertIsDisplayed()
    composeTestRule.onNodeWithTag(SettingsTestTags.HUB_ALGORITHMS).assertIsDisplayed()
    composeTestRule.onNodeWithTag(SettingsTestTags.HUB_TIMER).assertIsDisplayed()
    composeTestRule.onNodeWithTag(SettingsTestTags.HUB_ADVANCED).assertIsDisplayed()
    composeTestRule.onNodeWithTag(SettingsTestTags.HUB_ABOUT).assertIsDisplayed()
    composeTestRule.onNode(hasText(scramblerTab) and hasClickAction()).assertDoesNotExist()
    composeTestRule.onNode(hasText(algorithmsTab) and hasClickAction()).assertDoesNotExist()
    composeTestRule.onNode(hasText(timerTab) and hasClickAction()).assertDoesNotExist()

    composeTestRule.openSettingsSubpage(SettingsTestTags.HUB_APPEARANCE)
    composeTestRule.waitForTagDisplayed(SettingsTestTags.THEME_AUTO)
    composeTestRule.waitForTagSelected(SettingsTestTags.THEME_AUTO)

    composeTestRule.onNodeWithTag(SettingsTestTags.THEME_DARK).performClick()
    composeTestRule.waitForTagSelected(SettingsTestTags.THEME_DARK)
    composeTestRule.onNodeWithTag(SettingsTestTags.THEME_DARK).assertIsSelected()
    composeTestRule.onNodeWithTag(SettingsTestTags.THEME_LIGHT).assertIsNotSelected()
    composeTestRule.onNodeWithTag(SettingsTestTags.THEME_AUTO).assertIsNotSelected()
    runBlocking { composeTestRule.settingsRepository.settings.first().themeMode } shouldBe
      ThemeMode.DARK

    composeTestRule.onNodeWithTag(SettingsTestTags.THEME_LIGHT).performClick()
    composeTestRule.waitForTagSelected(SettingsTestTags.THEME_LIGHT)
    composeTestRule.onNodeWithTag(SettingsTestTags.THEME_LIGHT).assertIsSelected()
    composeTestRule.onNodeWithTag(SettingsTestTags.THEME_DARK).assertIsNotSelected()
    runBlocking { composeTestRule.settingsRepository.settings.first().themeMode } shouldBe
      ThemeMode.LIGHT

    composeTestRule.onNodeWithTag(SettingsTestTags.THEME_AUTO).performClick()
    composeTestRule.waitForTagSelected(SettingsTestTags.THEME_AUTO)
    composeTestRule.onNodeWithTag(SettingsTestTags.THEME_AUTO).assertIsSelected()
    composeTestRule.onNodeWithTag(SettingsTestTags.THEME_LIGHT).assertIsNotSelected()
    runBlocking { composeTestRule.settingsRepository.settings.first().themeMode } shouldBe
      ThemeMode.SYSTEM

    composeTestRule.navigateSettingsBack(expectedTag = SettingsTestTags.HUB_APPEARANCE)
    composeTestRule.navigateSettingsBack()
    composeTestRule.waitForScramblerLoaded()
    composeTestRule.onNode(hasText(scramblerTab) and hasClickAction()).assertIsDisplayed()
    composeTestRule.onNode(hasText(algorithmsTab) and hasClickAction()).assertIsDisplayed()
    composeTestRule.onNode(hasText(timerTab) and hasClickAction()).assertIsDisplayed()
  }
}
