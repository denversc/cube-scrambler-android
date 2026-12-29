package com.cubescrambler.app

import android.content.ClipboardManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.testing.clearClipboard
import com.cubescrambler.app.testing.clickBottomTab
import com.cubescrambler.app.testing.navigateSettingsBack
import com.cubescrambler.app.testing.openSettingsHub
import com.cubescrambler.app.testing.openSettingsSubpage
import com.cubescrambler.app.testing.readClipboardText
import com.cubescrambler.app.testing.readCubeStickerCodes
import com.cubescrambler.app.testing.readNodeText
import com.cubescrambler.app.testing.resetSettingsForTest
import com.cubescrambler.app.testing.settingsRepository
import com.cubescrambler.app.testing.tearDownSettingsAndClock
import com.cubescrambler.app.testing.waitForScramblerLoaded
import com.cubescrambler.app.testing.waitForTagDisplayed
import com.cubescrambler.app.testing.waitForTagSelected
import com.cubescrambler.app.testing.waitForTagText
import com.cubescrambler.app.testing.waitUntilCondition
import com.cubescrambler.app.testing.waitUntilNode
import com.cubescrambler.app.ui.algorithms.AlgorithmsTestTags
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
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScramblerAndSettingsUiTest {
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
  fun coldLaunchRendersValidScrambleAndMatchingCubeNet() {
    composeTestRule.waitForScramblerLoaded()

    val scrambleText = readScrambleText()
    val parsedMoves = Move.parseMovesOrNull(scrambleText).shouldNotBeNull()
    parsedMoves shouldHaveSize EXPECTED_SCRAMBLE_LENGTH
    Move.formatMoves(parsedMoves) shouldBe scrambleText

    composeTestRule.readCubeStickerCodes() shouldBe
      CubeState.solved().apply(parsedMoves).toStickerCodes()

    composeTestRule.waitUntilCondition {
      runBlocking {
        composeTestRule.settingsRepository.settings.first().lastScramble == parsedMoves
      }
    }
  }

  @Test
  fun switchingTabsPreservesActiveScramble() {
    composeTestRule.waitForScramblerLoaded()
    val initialScramble = readScrambleText()
    val initialStickers = composeTestRule.readCubeStickerCodes()

    composeTestRule.clickBottomTab(R.string.nav_algorithms)
    composeTestRule.waitUntilNode {
      composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_OLL).assertIsDisplayed()
      composeTestRule.onNodeWithTag(AlgorithmsTestTags.TAB_OLL).assertIsSelected()
    }

    composeTestRule.clickBottomTab(R.string.nav_timer)
    composeTestRule.waitUntilNode {
      composeTestRule
        .onNodeWithTag(TimerTestTags.DIGITS)
        .assertIsDisplayed()
        .assertTextEquals("0.000")
    }

    composeTestRule.clickBottomTab(R.string.nav_scrambler)
    composeTestRule.waitForScramblerLoaded()

    readScrambleText() shouldBe initialScramble
    composeTestRule.readCubeStickerCodes() shouldBe initialStickers
  }

  @Test
  fun generateNewScrambleUpdatesMovesAndCubeNet() {
    composeTestRule.waitForScramblerLoaded()
    val initialScramble = readScrambleText()

    composeTestRule.onNodeWithTag(ScramblerTestTags.GENERATE_BUTTON).performClick()

    composeTestRule.waitUntilCondition {
      runCatching { readScrambleText() != initialScramble }.getOrDefault(false)
    }

    val updatedScramble = readScrambleText()
    updatedScramble shouldNotBe initialScramble
    val parsedMoves = Move.parseMovesOrNull(updatedScramble).shouldNotBeNull()
    parsedMoves shouldHaveSize EXPECTED_SCRAMBLE_LENGTH
    Move.formatMoves(parsedMoves) shouldBe updatedScramble
    composeTestRule.readCubeStickerCodes() shouldBe
      CubeState.solved().apply(parsedMoves).toStickerCodes()
  }

  @Test
  fun copyButtonCopiesScrambleAndResetsOnGenerate() {
    val activity = composeTestRule.activity
    val copyCd = activity.getString(R.string.scrambler_copy_cd)
    val copiedCd = activity.getString(R.string.scrambler_copied_cd)
    val clipboardManager = activity.getSystemService(ClipboardManager::class.java).shouldNotBeNull()

    try {
      composeTestRule.waitForScramblerLoaded()
      val initialScramble = readScrambleText()
      val initialMoves = Move.parseMovesOrNull(initialScramble).shouldNotBeNull()
      val expectedClip = Move.formatMoves(initialMoves)

      composeTestRule
        .onNodeWithTag(ScramblerTestTags.COPY_BUTTON)
        .assertContentDescriptionEquals(copyCd)
        .performClick()

      composeTestRule.waitUntilCondition {
        val clipMatches = composeTestRule.readClipboardText(clipboardManager) == expectedClip
        val descriptionMatches = runCatching {
          composeTestRule
            .onNodeWithTag(ScramblerTestTags.COPY_BUTTON)
            .assertContentDescriptionEquals(copiedCd)
          true
        }
          .getOrDefault(false)
        clipMatches && descriptionMatches
      }

      composeTestRule.readClipboardText(clipboardManager) shouldBe expectedClip

      composeTestRule.onNodeWithTag(ScramblerTestTags.GENERATE_BUTTON).performClick()

      composeTestRule.waitUntilNode {
        (readScrambleText() != initialScramble).shouldBeTrue()
        composeTestRule
          .onNodeWithTag(ScramblerTestTags.COPY_BUTTON)
          .assertContentDescriptionEquals(copyCd)
      }
    } finally {
      composeTestRule.clearClipboard(clipboardManager)
    }
  }

  @Test
  fun settingsScalesAboutResetAndUndoPreserveLastScramble() {
    val activity = composeTestRule.activity
    val undoLabel = activity.getString(R.string.settings_reset_snackbar_undo)
    val expectedVersionLabel = activity.getString(R.string.version_label, BuildConfig.VERSION_NAME)
    val movesPrefix = SettingsTestTags.SCRAMBLER_MOVES_SCALE_PREFIX

    composeTestRule.waitForScramblerLoaded()
    val initialMoves = Move.parseMovesOrNull(readScrambleText()).shouldNotBeNull()
    composeTestRule.waitUntilCondition {
      runBlocking {
        composeTestRule.settingsRepository.settings.first().lastScramble == initialMoves
      }
    }

    composeTestRule.openSettingsHub()

    // Moves scale inside Scrambler subpage: 100% -> 125% -> slider 150% -> 125% -> 100% -> 125%
    composeTestRule.openSettingsSubpage(SettingsTestTags.HUB_SCRAMBLER)
    composeTestRule.waitForTagDisplayed("${movesPrefix}_value")
    composeTestRule.onNodeWithTag("${movesPrefix}_value").performScrollTo()
    composeTestRule.waitForTagText("${movesPrefix}_value", "100%")
    composeTestRule.onNodeWithTag("${movesPrefix}_reset").performScrollTo().assertIsNotEnabled()
    composeTestRule.onNodeWithTag("${movesPrefix}_increase").performScrollTo().performClick()
    composeTestRule.waitForTagText("${movesPrefix}_value", "125%")
    composeTestRule.onNodeWithTag("${movesPrefix}_reset").assertIsEnabled()
    composeTestRule.onNodeWithTag("${movesPrefix}_slider").performScrollTo().performSemanticsAction(
      SemanticsActions.SetProgress,
    ) {
      it(150f).shouldBeTrue()
    }
    composeTestRule.waitForTagText("${movesPrefix}_value", "150%")
    composeTestRule.waitUntilCondition {
      runBlocking { composeTestRule.settingsRepository.settings.first().scramblerTextScale == 150 }
    }
    composeTestRule.onNodeWithTag("${movesPrefix}_decrease").performScrollTo().performClick()
    composeTestRule.waitForTagText("${movesPrefix}_value", "125%")
    composeTestRule.onNodeWithTag("${movesPrefix}_reset").performScrollTo().performClick()
    composeTestRule.waitForTagText("${movesPrefix}_value", "100%")
    composeTestRule.onNodeWithTag("${movesPrefix}_reset").assertIsNotEnabled()
    composeTestRule.onNodeWithTag("${movesPrefix}_increase").performScrollTo().performClick()
    composeTestRule.waitForTagText("${movesPrefix}_value", "125%")
    composeTestRule.navigateSettingsBack()

    // Theme -> Dark inside Appearance subpage
    composeTestRule.openSettingsSubpage(SettingsTestTags.HUB_APPEARANCE)
    composeTestRule.waitForTagDisplayed(SettingsTestTags.THEME_DARK)
    composeTestRule.onNodeWithTag(SettingsTestTags.THEME_DARK).performScrollTo().performClick()
    composeTestRule.waitForTagSelected(SettingsTestTags.THEME_DARK)
    composeTestRule.navigateSettingsBack()

    // Verify About subpage displays version, build time, GitHub link, and Web link
    composeTestRule.openSettingsSubpage(SettingsTestTags.HUB_ABOUT)
    BuildConfig.VERSION_NAME.shouldNotBeBlank()
    BuildConfig.BUILD_TIME_UTC.shouldNotBeBlank()
    expectedVersionLabel shouldContain "v${BuildConfig.VERSION_NAME}"
    composeTestRule.waitUntilNode {
      composeTestRule.onNodeWithText(expectedVersionLabel).assertIsDisplayed()
    }
    composeTestRule
      .onNodeWithTag(SettingsTestTags.BUILD_TIME_LABEL)
      .assertIsDisplayed()
      .assertTextEquals(BuildConfig.BUILD_TIME_UTC)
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
    composeTestRule.navigateSettingsBack()

    // Reset to Defaults inside Advanced subpage: scale & theme reset while lastScramble is kept
    composeTestRule.openSettingsSubpage(SettingsTestTags.HUB_ADVANCED)
    composeTestRule.waitForTagDisplayed(SettingsTestTags.RESET_DEFAULTS_BUTTON)
    composeTestRule
      .onNodeWithTag(SettingsTestTags.RESET_DEFAULTS_BUTTON)
      .performScrollTo()
      .performClick()

    composeTestRule.waitUntilCondition {
      val current = runBlocking { composeTestRule.settingsRepository.settings.first() }
      current.themeMode == ThemeMode.SYSTEM &&
        current.scramblerTextScale == AppSettings.DEFAULT_SCALE
    }
    runBlocking { composeTestRule.settingsRepository.settings.first().lastScramble } shouldBe
      initialMoves

    // Tap Undo in Snackbar: scale & theme restored while lastScramble is still preserved
    composeTestRule.waitUntilNode { composeTestRule.onNodeWithText(undoLabel).assertIsDisplayed() }
    composeTestRule.onNodeWithText(undoLabel).performClick()

    composeTestRule.waitUntilCondition {
      val current = runBlocking { composeTestRule.settingsRepository.settings.first() }
      current.themeMode == ThemeMode.DARK && current.scramblerTextScale == 125
    }
    runBlocking { composeTestRule.settingsRepository.settings.first().lastScramble } shouldBe
      initialMoves

    composeTestRule.navigateSettingsBack()
    composeTestRule.openSettingsSubpage(SettingsTestTags.HUB_SCRAMBLER)
    composeTestRule.waitForTagDisplayed("${movesPrefix}_value")
    composeTestRule.onNodeWithTag("${movesPrefix}_value").performScrollTo().assertTextEquals("125%")
    composeTestRule.navigateSettingsBack()
    composeTestRule.openSettingsSubpage(SettingsTestTags.HUB_APPEARANCE)
    composeTestRule.waitForTagDisplayed(SettingsTestTags.THEME_DARK)
    composeTestRule.onNodeWithTag(SettingsTestTags.THEME_DARK).performScrollTo().assertIsSelected()
  }

  @Test
  fun aboutLinkLongPressShowsMenuAndCopiesUrl() {
    val activity = composeTestRule.activity
    val copiedMessage = activity.getString(R.string.settings_about_link_copied)
    val clipboardManager = activity.getSystemService(ClipboardManager::class.java).shouldNotBeNull()

    try {
      composeTestRule.openSettingsHub()
      composeTestRule.openSettingsSubpage(SettingsTestTags.HUB_ABOUT)
      composeTestRule.waitForTagDisplayed(SettingsTestTags.GITHUB_LINK_ROW)

      composeTestRule
        .onNodeWithTag(SettingsTestTags.GITHUB_LINK_ROW)
        .performScrollTo()
        .performTouchInput { longClick() }

      composeTestRule.waitUntilNode {
        composeTestRule.onNodeWithTag(SettingsTestTags.LINK_MENU_COPY).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTestTags.LINK_MENU_SHARE).assertIsDisplayed()
      }

      composeTestRule.onNodeWithTag(SettingsTestTags.LINK_MENU_COPY).performClick()
      composeTestRule.waitUntilCondition {
        composeTestRule.readClipboardText(clipboardManager) ==
          "https://github.com/denversc/cube-scrambler-android"
      }
      composeTestRule.waitUntilNode {
        composeTestRule.onNodeWithText(copiedMessage).assertIsDisplayed()
      }
    } finally {
      composeTestRule.clearClipboard(clipboardManager)
    }
  }

  private fun readScrambleText(): String =
    composeTestRule.readNodeText(ScramblerTestTags.SCRAMBLE_TEXT)

  private companion object {
    const val EXPECTED_SCRAMBLE_LENGTH = 25
  }
}
