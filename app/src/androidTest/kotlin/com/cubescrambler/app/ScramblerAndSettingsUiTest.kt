package com.cubescrambler.app

import android.content.ClipboardManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.ui.algorithms.AlgorithmsTestTags
import com.cubescrambler.app.ui.scrambler.CubeStickerCodesKey
import com.cubescrambler.app.ui.scrambler.ScramblerTestTags
import com.cubescrambler.app.ui.settings.SettingsTestTags
import com.cubescrambler.app.ui.theme.ThemeMode
import com.cubescrambler.app.ui.timer.TimerTestTags
import com.cubescrambler.cube.CubeState
import com.cubescrambler.cube.Move
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotBeBlank
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScramblerAndSettingsUiTest {
  @get:Rule val composeTestRule = createAndroidComposeRule<MainActivity>()

  private val settingsRepository
    get() =
      (composeTestRule.activity.application as CubeScramblerApplication)
        .appContainer
        .settingsRepository

  @Test
  fun coldLaunchRendersValidScrambleAndMatchingCubeNet() {
    runBlocking { settingsRepository.resetToDefaults() }
    try {
      waitForScramblerLoaded()

      val scrambleText = readScrambleText()
      val parsedMoves = Move.parseMovesOrNull(scrambleText).shouldNotBeNull()
      parsedMoves shouldHaveSize EXPECTED_SCRAMBLE_LENGTH
      Move.formatMoves(parsedMoves) shouldBe scrambleText

      readCubeStickerCodes() shouldBe CubeState.solved().apply(parsedMoves).toStickerCodes()

      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runBlocking { settingsRepository.settings.first().lastScramble == parsedMoves }
      }
    } finally {
      runBlocking {
        settingsRepository.resetToDefaults()
        settingsRepository.setLastScramble(null)
      }
    }
  }

  @Test
  fun switchingTabsPreservesActiveScramble() {
    val activity = composeTestRule.activity
    val scramblerTab = activity.getString(R.string.nav_scrambler)
    val algorithmsTab = activity.getString(R.string.nav_algorithms)
    val timerTab = activity.getString(R.string.nav_timer)

    runBlocking { settingsRepository.resetToDefaults() }
    try {
      waitForScramblerLoaded()
      val initialScramble = readScrambleText()
      val initialStickers = readCubeStickerCodes()

      composeTestRule.onNode(hasText(algorithmsTab) and hasClickAction()).performClick()
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_OLL).assertIsDisplayed()
            composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_OLL).assertIsSelected()
            true
          }
          .getOrDefault(false)
      }

      composeTestRule.onNode(hasText(timerTab) and hasClickAction()).performClick()
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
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
      waitForScramblerLoaded()

      readScrambleText() shouldBe initialScramble
      readCubeStickerCodes() shouldBe initialStickers
    } finally {
      runBlocking {
        settingsRepository.resetToDefaults()
        settingsRepository.setLastScramble(null)
      }
    }
  }

  @Test
  fun generateNewScrambleUpdatesMovesAndCubeNet() {
    runBlocking { settingsRepository.resetToDefaults() }
    try {
      waitForScramblerLoaded()
      val initialScramble = readScrambleText()

      composeTestRule.onNodeWithTag(ScramblerTestTags.GENERATE_BUTTON).performClick()

      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching { readScrambleText() != initialScramble }.getOrDefault(false)
      }

      val updatedScramble = readScrambleText()
      updatedScramble shouldNotBe initialScramble
      val parsedMoves = Move.parseMovesOrNull(updatedScramble).shouldNotBeNull()
      parsedMoves shouldHaveSize EXPECTED_SCRAMBLE_LENGTH
      Move.formatMoves(parsedMoves) shouldBe updatedScramble
      readCubeStickerCodes() shouldBe CubeState.solved().apply(parsedMoves).toStickerCodes()
    } finally {
      runBlocking {
        settingsRepository.resetToDefaults()
        settingsRepository.setLastScramble(null)
      }
    }
  }

  @Test
  fun copyButtonCopiesScrambleAndResetsOnGenerate() {
    val activity = composeTestRule.activity
    val copyCd = activity.getString(R.string.scrambler_copy_cd)
    val copiedCd = activity.getString(R.string.scrambler_copied_cd)
    val clipboardManager = activity.getSystemService(ClipboardManager::class.java).shouldNotBeNull()

    runBlocking { settingsRepository.resetToDefaults() }
    try {
      waitForScramblerLoaded()
      val initialScramble = readScrambleText()
      val initialMoves = Move.parseMovesOrNull(initialScramble).shouldNotBeNull()
      val expectedClip = Move.formatMoves(initialMoves)

      composeTestRule
        .onNodeWithTag(ScramblerTestTags.COPY_BUTTON)
        .assertContentDescriptionEquals(copyCd)
        .performClick()

      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        val clipMatches = readClipboardText(clipboardManager) == expectedClip
        val descriptionMatches = runCatching {
          composeTestRule
            .onNodeWithTag(ScramblerTestTags.COPY_BUTTON)
            .assertContentDescriptionEquals(copiedCd)
          true
        }
          .getOrDefault(false)
        clipMatches && descriptionMatches
      }

      readClipboardText(clipboardManager) shouldBe expectedClip

      composeTestRule.onNodeWithTag(ScramblerTestTags.GENERATE_BUTTON).performClick()

      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            readScrambleText() != initialScramble &&
              run {
                composeTestRule
                  .onNodeWithTag(ScramblerTestTags.COPY_BUTTON)
                  .assertContentDescriptionEquals(copyCd)
                true
              }
          }
          .getOrDefault(false)
      }
    } finally {
      composeTestRule.runOnUiThread { clipboardManager.clearPrimaryClip() }
      runBlocking {
        settingsRepository.resetToDefaults()
        settingsRepository.setLastScramble(null)
      }
    }
  }

  @Test
  fun settingsScalesAboutResetAndUndoPreserveLastScramble() {
    val activity = composeTestRule.activity
    val settingsCd = activity.getString(R.string.settings)
    val undoLabel = activity.getString(R.string.settings_reset_snackbar_undo)
    val expectedVersionLabel = activity.getString(R.string.version_label, BuildConfig.VERSION_NAME)
    val movesPrefix = SettingsTestTags.SCRAMBLER_MOVES_SCALE_PREFIX

    runBlocking { settingsRepository.resetToDefaults() }
    try {
      waitForScramblerLoaded()
      val initialMoves = Move.parseMovesOrNull(readScrambleText()).shouldNotBeNull()
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runBlocking { settingsRepository.settings.first().lastScramble == initialMoves }
      }

      val navigateBackCd = activity.getString(R.string.navigate_back)
      composeTestRule.onNodeWithContentDescription(settingsCd).performClick()
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithTag(SettingsTestTags.HUB_SCRAMBLER).assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }

      // Moves scale inside Scrambler subpage: 100% -> 125% -> slider 150% -> 125% -> 100% -> 125%
      composeTestRule.onNodeWithTag(SettingsTestTags.HUB_SCRAMBLER).performClick()
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithTag("${movesPrefix}_value").assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }
      composeTestRule.onNodeWithTag("${movesPrefix}_value").performScrollTo()
      waitForText("${movesPrefix}_value", "100%")
      composeTestRule.onNodeWithTag("${movesPrefix}_reset").performScrollTo().assertIsNotEnabled()
      composeTestRule.onNodeWithTag("${movesPrefix}_increase").performScrollTo().performClick()
      waitForText("${movesPrefix}_value", "125%")
      composeTestRule.onNodeWithTag("${movesPrefix}_reset").assertIsEnabled()
      composeTestRule
        .onNodeWithTag("${movesPrefix}_slider")
        .performScrollTo()
        .performSemanticsAction(SemanticsActions.SetProgress) { it(150f).shouldBeTrue() }
      waitForText("${movesPrefix}_value", "150%")
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runBlocking { settingsRepository.settings.first().scramblerTextScale == 150 }
      }
      composeTestRule.onNodeWithTag("${movesPrefix}_decrease").performScrollTo().performClick()
      waitForText("${movesPrefix}_value", "125%")
      composeTestRule.onNodeWithTag("${movesPrefix}_reset").performScrollTo().performClick()
      waitForText("${movesPrefix}_value", "100%")
      composeTestRule.onNodeWithTag("${movesPrefix}_reset").assertIsNotEnabled()
      composeTestRule.onNodeWithTag("${movesPrefix}_increase").performScrollTo().performClick()
      waitForText("${movesPrefix}_value", "125%")
      composeTestRule.onNodeWithContentDescription(navigateBackCd).performClick()

      // Theme -> Dark inside Appearance subpage
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithTag(SettingsTestTags.HUB_APPEARANCE).assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }
      composeTestRule.onNodeWithTag(SettingsTestTags.HUB_APPEARANCE).performClick()
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithTag(SettingsTestTags.THEME_DARK).assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }
      composeTestRule.onNodeWithTag(SettingsTestTags.THEME_DARK).performScrollTo().performClick()
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithTag(SettingsTestTags.THEME_DARK).assertIsSelected()
            true
          }
          .getOrDefault(false)
      }
      composeTestRule.onNodeWithContentDescription(navigateBackCd).performClick()

      // Verify About subpage displays version, build time, GitHub link, and Web link
      val expectedBuildTimeLabel =
        activity.getString(R.string.build_time_label, BuildConfig.BUILD_TIME_UTC)
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithTag(SettingsTestTags.HUB_ABOUT).assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }
      composeTestRule.onNodeWithTag(SettingsTestTags.HUB_ABOUT).performClick()
      BuildConfig.VERSION_NAME.shouldNotBeBlank()
      BuildConfig.BUILD_TIME_UTC.shouldNotBeBlank()
      expectedVersionLabel shouldContain "v${BuildConfig.VERSION_NAME}"
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithText(expectedVersionLabel).assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }
      composeTestRule
        .onNodeWithTag(SettingsTestTags.BUILD_TIME_LABEL)
        .assertIsDisplayed()
        .assertTextEquals(expectedBuildTimeLabel)
      composeTestRule
        .onNodeWithTag(SettingsTestTags.GITHUB_LINK_ROW)
        .performScrollTo()
        .assertIsDisplayed()
      composeTestRule
        .onNodeWithText(activity.getString(R.string.settings_about_github_title))
        .assertIsDisplayed()
      composeTestRule
        .onNodeWithTag(SettingsTestTags.WEB_LINK_ROW)
        .performScrollTo()
        .assertIsDisplayed()
      composeTestRule
        .onNodeWithText(activity.getString(R.string.settings_about_web_title))
        .assertIsDisplayed()
      composeTestRule
        .onNodeWithTag(SettingsTestTags.LICENSE_LINK_ROW)
        .performScrollTo()
        .assertIsDisplayed()
      composeTestRule
        .onNodeWithText(activity.getString(R.string.settings_about_license_title))
        .assertIsDisplayed()
      composeTestRule
        .onNodeWithText(activity.getString(R.string.settings_about_license_subtitle))
        .assertIsDisplayed()
      composeTestRule.onNodeWithContentDescription(navigateBackCd).performClick()

      // Reset to Defaults inside Advanced subpage: scale & theme reset while lastScramble is kept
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
        current.themeMode == ThemeMode.SYSTEM &&
          current.scramblerTextScale == AppSettings.DEFAULT_SCALE
      }
      runBlocking { settingsRepository.settings.first().lastScramble } shouldBe initialMoves

      // Tap Undo in Snackbar: scale & theme restored while lastScramble is still preserved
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
        current.themeMode == ThemeMode.DARK && current.scramblerTextScale == 125
      }
      runBlocking { settingsRepository.settings.first().lastScramble } shouldBe initialMoves

      composeTestRule.onNodeWithContentDescription(navigateBackCd).performClick()
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithTag(SettingsTestTags.HUB_SCRAMBLER).assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }
      composeTestRule.onNodeWithTag(SettingsTestTags.HUB_SCRAMBLER).performClick()
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithTag("${movesPrefix}_value").assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }
      composeTestRule
        .onNodeWithTag("${movesPrefix}_value")
        .performScrollTo()
        .assertTextEquals("125%")
      composeTestRule.onNodeWithContentDescription(navigateBackCd).performClick()
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithTag(SettingsTestTags.HUB_APPEARANCE).assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }
      composeTestRule.onNodeWithTag(SettingsTestTags.HUB_APPEARANCE).performClick()
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithTag(SettingsTestTags.THEME_DARK).assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }
      composeTestRule
        .onNodeWithTag(SettingsTestTags.THEME_DARK)
        .performScrollTo()
        .assertIsSelected()
    } finally {
      runBlocking {
        settingsRepository.resetToDefaults()
        settingsRepository.setLastScramble(null)
      }
    }
  }

  @Test
  fun aboutLinkLongPressShowsMenuAndCopiesUrl() {
    val activity = composeTestRule.activity
    val settingsCd = activity.getString(R.string.settings)
    val copiedMessage = activity.getString(R.string.settings_about_link_copied)
    val clipboardManager = activity.getSystemService(ClipboardManager::class.java).shouldNotBeNull()

    try {
      composeTestRule.onNodeWithContentDescription(settingsCd).performClick()
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithTag(SettingsTestTags.HUB_ABOUT).assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }
      composeTestRule.onNodeWithTag(SettingsTestTags.HUB_ABOUT).performClick()
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithTag(SettingsTestTags.GITHUB_LINK_ROW).assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }

      composeTestRule
        .onNodeWithTag(SettingsTestTags.GITHUB_LINK_ROW)
        .performScrollTo()
        .performTouchInput { longClick() }

      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithTag(SettingsTestTags.LINK_MENU_OPEN_WITH).assertIsDisplayed()
            composeTestRule.onNodeWithTag(SettingsTestTags.LINK_MENU_COPY).assertIsDisplayed()
            composeTestRule.onNodeWithTag(SettingsTestTags.LINK_MENU_SHARE).assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }

      composeTestRule.onNodeWithTag(SettingsTestTags.LINK_MENU_COPY).performClick()
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        readClipboardText(clipboardManager) == "https://github.com/denversc/cube-scrambler-android"
      }
      composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        runCatching {
            composeTestRule.onNodeWithText(copiedMessage).assertIsDisplayed()
            true
          }
          .getOrDefault(false)
      }
    } finally {
      composeTestRule.runOnUiThread { clipboardManager.clearPrimaryClip() }
    }
  }

  private fun waitForScramblerLoaded() {
    composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
      runCatching {
          composeTestRule.onNodeWithTag(ScramblerTestTags.SCRAMBLE_TEXT).assertIsDisplayed()
          composeTestRule.onNodeWithTag(ScramblerTestTags.CUBE_NET).assertIsDisplayed()
          composeTestRule.onNodeWithTag(ScramblerTestTags.GENERATE_BUTTON).assertIsDisplayed()
          true
        }
        .getOrDefault(false)
    }
  }

  private fun waitForText(testTag: String, expected: String) {
    composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
      runCatching {
          composeTestRule.onNodeWithTag(testTag).assertTextEquals(expected)
          true
        }
        .getOrDefault(false)
    }
  }

  private fun readScrambleText(): String =
    composeTestRule
      .onNodeWithTag(ScramblerTestTags.SCRAMBLE_TEXT)
      .fetchSemanticsNode()
      .config[SemanticsProperties.Text]
      .joinToString(separator = "") { it.text }

  private fun readCubeStickerCodes(): String =
    composeTestRule
      .onNodeWithTag(ScramblerTestTags.CUBE_NET)
      .fetchSemanticsNode()
      .config[CubeStickerCodesKey]

  private fun readClipboardText(clipboardManager: ClipboardManager): String? =
    composeTestRule.runOnUiThread {
      clipboardManager.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
    }

  private companion object {
    const val EXPECTED_SCRAMBLE_LENGTH = 25
    const val TIMEOUT_MILLIS = 5_000L
  }
}
