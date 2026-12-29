package com.cubescrambler.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.data.TimerLayout
import com.cubescrambler.app.data.TimerRotation
import com.cubescrambler.app.testing.assertContainedIn
import com.cubescrambler.app.testing.clickBottomTab
import com.cubescrambler.app.testing.navigateSettingsBack
import com.cubescrambler.app.testing.openSettingsHub
import com.cubescrambler.app.testing.openSettingsSubpage
import com.cubescrambler.app.testing.readCubeStickerCodes
import com.cubescrambler.app.testing.readNodeText
import com.cubescrambler.app.testing.resetSettingsForTest
import com.cubescrambler.app.testing.settingsRepository
import com.cubescrambler.app.testing.tearDownSettingsAndClock
import com.cubescrambler.app.testing.unclippedBoundsInRootPx
import com.cubescrambler.app.testing.waitForScramblerLoaded
import com.cubescrambler.app.testing.waitForTagDisplayed
import com.cubescrambler.app.testing.waitForTagText
import com.cubescrambler.app.testing.waitUntilCondition
import com.cubescrambler.app.testing.waitUntilNode
import com.cubescrambler.app.ui.algorithms.AlgorithmSectionId
import com.cubescrambler.app.ui.algorithms.AlgorithmsTestTags
import com.cubescrambler.app.ui.scrambler.ScramblerTestTags
import com.cubescrambler.app.ui.settings.SettingsTestTags
import com.cubescrambler.app.ui.theme.ThemeMode
import com.cubescrambler.app.ui.timer.TimerTestTags
import com.cubescrambler.cube.Move
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.comparables.shouldBeLessThanOrEqualTo
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlin.math.abs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EndToEndPersistenceUiTest {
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
  fun crossScreenStatePersistsAcrossRecreationAndResetPreservesLastScramble() {
    val movesPrefix = SettingsTestTags.SCRAMBLER_MOVES_SCALE_PREFIX
    val algCubePrefix = SettingsTestTags.ALGORITHM_CUBE_SCALE_PREFIX
    val ollEdgesHeader = AlgorithmsTestTags.sectionHeaderTag(AlgorithmSectionId.OLL_EDGES)
    val ollEdgesContent = AlgorithmsTestTags.sectionContentTag(AlgorithmSectionId.OLL_EDGES)

    // 1. Regenerate a fresh scramble on Scrambler and capture moves + cube net.
    composeTestRule.waitForScramblerLoaded()
    val initialScramble = composeTestRule.readNodeText(ScramblerTestTags.SCRAMBLE_TEXT)
    composeTestRule.onNodeWithTag(ScramblerTestTags.GENERATE_BUTTON).performClick()
    composeTestRule.waitUntilCondition {
      runCatching {
          composeTestRule.readNodeText(ScramblerTestTags.SCRAMBLE_TEXT) != initialScramble
        }
        .getOrDefault(false)
    }
    val expectedScramble = composeTestRule.readNodeText(ScramblerTestTags.SCRAMBLE_TEXT)
    val expectedMoves = Move.parseMovesOrNull(expectedScramble).shouldNotBeNull()
    val expectedStickers = composeTestRule.readCubeStickerCodes()
    composeTestRule.waitUntilCondition {
      runBlocking {
        composeTestRule.settingsRepository.settings.first().lastScramble == expectedMoves
      }
    }

    // 2. Open Settings and update theme, scales, and timer options across subpages.
    composeTestRule.openSettingsHub()
    composeTestRule.openSettingsSubpage(SettingsTestTags.HUB_APPEARANCE)
    composeTestRule.waitForTagDisplayed(SettingsTestTags.THEME_DARK)
    composeTestRule.onNodeWithTag(SettingsTestTags.THEME_DARK).performScrollTo().performClick()
    composeTestRule.navigateSettingsBack()

    composeTestRule.openSettingsSubpage(SettingsTestTags.HUB_SCRAMBLER)
    composeTestRule.waitForTagDisplayed("${movesPrefix}_increase")
    composeTestRule.onNodeWithTag("${movesPrefix}_increase").performScrollTo().performClick()
    composeTestRule.waitForTagText("${movesPrefix}_value", "125%")
    composeTestRule.navigateSettingsBack()

    composeTestRule.openSettingsSubpage(SettingsTestTags.HUB_ALGORITHMS)
    composeTestRule.waitForTagDisplayed("${algCubePrefix}_increase")
    composeTestRule.onNodeWithTag("${algCubePrefix}_increase").performScrollTo().performClick()
    composeTestRule.waitForTagText("${algCubePrefix}_value", "125%")
    composeTestRule.navigateSettingsBack()

    composeTestRule.openSettingsSubpage(SettingsTestTags.HUB_TIMER)
    composeTestRule.waitForTagDisplayed(SettingsTestTags.TIMER_LAYOUT_MINIMAL)
    composeTestRule
      .onNodeWithTag(SettingsTestTags.TIMER_LAYOUT_MINIMAL)
      .performScrollTo()
      .performClick()
    composeTestRule
      .onNodeWithTag(SettingsTestTags.TIMER_ROTATION_90)
      .performScrollTo()
      .performClick()
    composeTestRule
      .onNodeWithTag(SettingsTestTags.timerDecimalsTag(2))
      .performScrollTo()
      .performClick()

    composeTestRule.waitUntilCondition {
      val saved = runBlocking { composeTestRule.settingsRepository.settings.first() }
      saved.themeMode == ThemeMode.DARK &&
        saved.scramblerTextScale == 125 &&
        saved.algorithmCubeScale == 125 &&
        saved.timerLayout == TimerLayout.MINIMAL &&
        saved.timerRotation == TimerRotation.DEG_90 &&
        saved.timerDecimals == 2
    }

    composeTestRule.navigateSettingsBack(expectedTag = SettingsTestTags.HUB_APPEARANCE)
    composeTestRule.navigateSettingsBack()
    composeTestRule.waitForScramblerLoaded()

    // 3. Switch to Algorithms and collapse OLL_EDGES.
    composeTestRule.clickBottomTab(R.string.nav_algorithms)
    composeTestRule.waitUntilNode {
      composeTestRule.onNodeWithTag(ollEdgesHeader).assertIsDisplayed()
      composeTestRule.onNodeWithTag(ollEdgesContent).assertExists()
    }
    composeTestRule.onNodeWithTag(ollEdgesHeader).performClick()
    composeTestRule.waitUntilCondition {
      runBlocking { composeTestRule.settingsRepository.settings.first().algOllEdgesCollapsed } &&
        runCatching {
            composeTestRule.onNodeWithTag(ollEdgesContent).assertDoesNotExist()
            true
          }
          .getOrDefault(false)
    }

    // 4. Recreate the Activity and wait for idle.
    composeTestRule.activityRule.scenario.recreate()
    composeTestRule.waitForIdle()

    // 5. Verify Scrambler restores exact scramble moves and cube net.
    composeTestRule.waitUntilNode {
      composeTestRule
        .onNode(hasText(activity.getString(R.string.nav_scrambler)) and hasClickAction())
        .assertIsDisplayed()
    }
    composeTestRule.clickBottomTab(R.string.nav_scrambler)
    composeTestRule.waitForScramblerLoaded()
    composeTestRule.readNodeText(ScramblerTestTags.SCRAMBLE_TEXT) shouldBe expectedScramble
    composeTestRule.readCubeStickerCodes() shouldBe expectedStickers

    // 6. Verify Algorithms still has OLL_EDGES collapsed.
    composeTestRule.clickBottomTab(R.string.nav_algorithms)
    val collapsedState = activity.getString(R.string.algorithms_state_collapsed)
    composeTestRule.waitUntilNode {
      composeTestRule
        .onNodeWithTag(ollEdgesHeader)
        .assertIsDisplayed()
        .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, collapsedState))
      composeTestRule.onNodeWithTag(ollEdgesContent).assertDoesNotExist()
    }

    // 7. Verify Timer renders in MINIMAL layout, 2 decimals ("0.00"), and 90° rotation.
    composeTestRule.clickBottomTab(R.string.nav_timer)
    val tolerancePx = with(composeTestRule.density) { BOUNDS_TOLERANCE.toPx() }
    composeTestRule.waitUntilNode {
      composeTestRule.onNodeWithTag(TimerTestTags.MINIMAL_SURFACE).assertIsDisplayed()
      composeTestRule.onNodeWithTag(TimerTestTags.LEFT_PAD).assertDoesNotExist()
      composeTestRule.onNodeWithTag(TimerTestTags.DIGITS).assertTextEquals("0.00")
      val surfaceCoords =
        composeTestRule
          .onNodeWithTag(TimerTestTags.MINIMAL_SURFACE)
          .fetchSemanticsNode()
          .layoutInfo
          .coordinates
      val axisX =
        surfaceCoords.localToRoot(Offset(ROTATION_PROBE_PX, 0f)) -
          surfaceCoords.localToRoot(Offset.Zero)
      // 90° clockwise rotation maps local +X to root +Y.
      axisX.y shouldBeGreaterThanOrEqualTo ROTATION_PROBE_PX - ROTATION_AXIS_TOLERANCE_PX
      abs(axisX.x) shouldBeLessThanOrEqualTo ROTATION_AXIS_TOLERANCE_PX
    }
    val rootBounds = composeTestRule.unclippedBoundsInRootPx(TimerTestTags.ROOT)
    val surfaceBounds = composeTestRule.unclippedBoundsInRootPx(TimerTestTags.MINIMAL_SURFACE)
    surfaceBounds.assertContainedIn(rootBounds, tolerancePx)

    // 8. Verify Settings retains theme, scales, and timer values across subpages.
    composeTestRule.openSettingsHub()
    composeTestRule.openSettingsSubpage(SettingsTestTags.HUB_APPEARANCE)
    composeTestRule.waitUntilNode {
      composeTestRule
        .onNodeWithTag(SettingsTestTags.THEME_DARK)
        .performScrollTo()
        .assertIsSelected()
    }
    composeTestRule.navigateSettingsBack()

    composeTestRule.openSettingsSubpage(SettingsTestTags.HUB_SCRAMBLER)
    composeTestRule.waitForTagDisplayed("${movesPrefix}_value")
    composeTestRule.onNodeWithTag("${movesPrefix}_value").performScrollTo().assertTextEquals("125%")
    composeTestRule.navigateSettingsBack()

    composeTestRule.openSettingsSubpage(SettingsTestTags.HUB_ALGORITHMS)
    composeTestRule.waitForTagDisplayed("${algCubePrefix}_value")
    composeTestRule
      .onNodeWithTag("${algCubePrefix}_value")
      .performScrollTo()
      .assertTextEquals("125%")
    composeTestRule.navigateSettingsBack()

    composeTestRule.openSettingsSubpage(SettingsTestTags.HUB_TIMER)
    composeTestRule.waitForTagDisplayed(SettingsTestTags.TIMER_LAYOUT_MINIMAL)
    composeTestRule
      .onNodeWithTag(SettingsTestTags.TIMER_LAYOUT_MINIMAL)
      .performScrollTo()
      .assertIsSelected()
    composeTestRule
      .onNodeWithTag(SettingsTestTags.TIMER_ROTATION_90)
      .performScrollTo()
      .assertIsSelected()
    composeTestRule
      .onNodeWithTag(SettingsTestTags.timerDecimalsTag(2))
      .performScrollTo()
      .assertIsSelected()
    composeTestRule.navigateSettingsBack()

    // 9. Reset to defaults inside Advanced subpage restores defaults while keeping lastScramble.
    composeTestRule.openSettingsSubpage(SettingsTestTags.HUB_ADVANCED)
    composeTestRule.waitForTagDisplayed(SettingsTestTags.RESET_DEFAULTS_BUTTON)
    composeTestRule
      .onNodeWithTag(SettingsTestTags.RESET_DEFAULTS_BUTTON)
      .performScrollTo()
      .performClick()
    composeTestRule.waitUntilCondition {
      val current = runBlocking { composeTestRule.settingsRepository.settings.first() }
      current.copy(lastScramble = null) == AppSettings() && current.lastScramble == expectedMoves
    }

    composeTestRule.navigateSettingsBack(expectedTag = SettingsTestTags.HUB_APPEARANCE)
    composeTestRule.navigateSettingsBack()
    composeTestRule.waitUntilNode {
      composeTestRule.onNodeWithTag(TimerTestTags.LEFT_PAD).assertIsDisplayed()
      composeTestRule.onNodeWithTag(TimerTestTags.DIGITS).assertTextEquals("0.000")
    }

    composeTestRule.clickBottomTab(R.string.nav_scrambler)
    composeTestRule.waitForScramblerLoaded()
    composeTestRule.readNodeText(ScramblerTestTags.SCRAMBLE_TEXT) shouldBe expectedScramble
    composeTestRule.readCubeStickerCodes() shouldBe expectedStickers

    composeTestRule.clickBottomTab(R.string.nav_algorithms)
    composeTestRule.waitUntilNode { composeTestRule.onNodeWithTag(ollEdgesContent).assertExists() }
  }

  private companion object {
    const val ROTATION_PROBE_PX = 100f
    const val ROTATION_AXIS_TOLERANCE_PX = 10f
    val BOUNDS_TOLERANCE = 1.dp
  }
}
