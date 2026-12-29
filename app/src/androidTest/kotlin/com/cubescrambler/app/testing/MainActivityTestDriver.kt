package com.cubescrambler.app.testing

import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.cubescrambler.app.AppContainer
import com.cubescrambler.app.CubeScramblerApplication
import com.cubescrambler.app.MainActivity
import com.cubescrambler.app.R
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.data.SettingsRepository
import com.cubescrambler.app.ui.scrambler.ScramblerTestTags
import com.cubescrambler.app.ui.settings.SettingsTestTags
import com.cubescrambler.app.ui.timer.TimerTestTags
import kotlinx.coroutines.runBlocking

val AndroidComposeTestRule<*, MainActivity>.appContainer: AppContainer
  get() = (activity.application as CubeScramblerApplication).appContainer

val AndroidComposeTestRule<*, MainActivity>.settingsRepository: SettingsRepository
  get() = appContainer.settingsRepository

/**
 * Resets user preferences to defaults before a test and waits for [AppContainer.settings] to
 * reflect default values.
 *
 * Note: `createAndroidComposeRule<MainActivity>()` launches [MainActivity] before `@Before` runs,
 * so Scrambler tests that assert on the initial cold-launch scramble must leave [clearLastScramble]
 * as `false` so the already-generated scramble is not wiped from DataStore mid-flight.
 */
fun AndroidComposeTestRule<*, MainActivity>.resetSettingsForTest(
  clearLastScramble: Boolean = false,
) {
  runBlocking {
    settingsRepository.resetToDefaults()
    if (clearLastScramble) {
      settingsRepository.setLastScramble(null)
    }
  }
  waitUntilCondition { appContainer.settings.value.copy(lastScramble = null) == AppSettings() }
}

/**
 * Restores `mainClock.autoAdvance = true`, resets user preferences to defaults, and clears
 * `lastScramble` so subsequent cold launches start from an empty DataStore.
 */
fun AndroidComposeTestRule<*, MainActivity>.tearDownSettingsAndClock() {
  mainClock.autoAdvance = true
  runBlocking {
    settingsRepository.resetToDefaults()
    settingsRepository.setLastScramble(null)
  }
}

fun AndroidComposeTestRule<*, MainActivity>.clickBottomTab(@StringRes labelRes: Int) {
  val label = activity.getString(labelRes)
  onNode(hasText(label) and hasClickAction()).performClick()
}

fun AndroidComposeTestRule<*, MainActivity>.waitForScramblerLoaded() {
  waitUntilNode {
    onNodeWithTag(ScramblerTestTags.SCRAMBLE_CARD).assertIsDisplayed()
    onNodeWithTag(ScramblerTestTags.SCRAMBLE_TEXT).assertIsDisplayed()
    onNodeWithTag(ScramblerTestTags.CUBE_NET).assertIsDisplayed()
    onNodeWithTag(ScramblerTestTags.GENERATE_BUTTON).assertIsDisplayed()
  }
}

fun AndroidComposeTestRule<*, MainActivity>.openTimerTab() {
  clickBottomTab(R.string.nav_timer)
  waitUntilNode {
    onNodeWithTag(TimerTestTags.ROOT).assertIsDisplayed()
    onNodeWithTag(TimerTestTags.DIGITS).assertIsDisplayed()
  }
}

fun AndroidComposeTestRule<*, MainActivity>.openSettingsHub() {
  val settingsCd = activity.getString(R.string.settings)
  val navigateBackCd = activity.getString(R.string.navigate_back)
  onNodeWithContentDescription(settingsCd).performClick()
  waitUntilNode {
    onNodeWithContentDescription(navigateBackCd).assertIsDisplayed()
    onNodeWithTag(SettingsTestTags.HUB_APPEARANCE).assertIsDisplayed()
  }
}

fun AndroidComposeTestRule<*, MainActivity>.openSettingsSubpage(hubTag: String) {
  waitForTagDisplayed(hubTag)
  onNodeWithTag(hubTag).performClick()
}

fun AndroidComposeTestRule<*, MainActivity>.navigateSettingsBack(expectedTag: String? = null) {
  val navigateBackCd = activity.getString(R.string.navigate_back)
  onNodeWithContentDescription(navigateBackCd).performClick()
  if (expectedTag != null) {
    waitForTagDisplayed(expectedTag)
  }
}
