package com.cubescrambler.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.data.TimerLayout
import com.cubescrambler.app.data.TimerRotation
import com.cubescrambler.app.ui.algorithms.AlgorithmSectionId
import com.cubescrambler.app.ui.algorithms.AlgorithmsTestTags
import com.cubescrambler.app.ui.scrambler.CubeStickerCodesKey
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

  private val appContainer
    get() = (activity.application as CubeScramblerApplication).appContainer

  private val settingsRepository
    get() = appContainer.settingsRepository

  @Before
  fun setUp() {
    runBlocking {
      settingsRepository.resetToDefaults()
      settingsRepository.setLastScramble(null)
    }
    composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
      appContainer.settings.value.copy(lastScramble = null) == AppSettings()
    }
  }

  @After
  fun tearDown() {
    runBlocking {
      settingsRepository.resetToDefaults()
      settingsRepository.setLastScramble(null)
    }
  }

  @Test
  fun crossScreenStatePersistsAcrossRecreationAndResetPreservesLastScramble() {
    val movesPrefix = SettingsTestTags.SCRAMBLER_MOVES_SCALE_PREFIX
    val algCubePrefix = SettingsTestTags.ALGORITHM_CUBE_SCALE_PREFIX
    val ollEdgesHeader = AlgorithmsTestTags.sectionHeaderTag(AlgorithmSectionId.OLL_EDGES)
    val ollEdgesContent = AlgorithmsTestTags.sectionContentTag(AlgorithmSectionId.OLL_EDGES)

    // 1. Regenerate a fresh scramble on Scrambler and capture moves + cube net.
    waitForScramblerLoaded()
    val initialScramble = readScrambleText()
    composeTestRule.onNodeWithTag(ScramblerTestTags.GENERATE_BUTTON).performClick()
    composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
      runCatching { readScrambleText() != initialScramble }.getOrDefault(false)
    }
    val expectedScramble = readScrambleText()
    val expectedMoves = Move.parseMovesOrNull(expectedScramble).shouldNotBeNull()
    val expectedStickers = readCubeStickerCodes()
    composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
      runBlocking { settingsRepository.settings.first().lastScramble == expectedMoves }
    }

    // 2. Open Settings and update theme, scales, and timer options across subpages.
    val backCd = activity.getString(R.string.navigate_back)
    composeTestRule
      .onNodeWithContentDescription(activity.getString(R.string.settings))
      .performClick()
    waitUntilNode {
      composeTestRule.onNodeWithTag(SettingsTestTags.HUB_APPEARANCE).assertIsDisplayed()
    }
    composeTestRule.onNodeWithTag(SettingsTestTags.HUB_APPEARANCE).performClick()
    waitUntilNode { composeTestRule.onNodeWithTag(SettingsTestTags.THEME_DARK).assertIsDisplayed() }
    composeTestRule.onNodeWithTag(SettingsTestTags.THEME_DARK).performScrollTo().performClick()
    composeTestRule.onNodeWithContentDescription(backCd).performClick()

    waitUntilNode {
      composeTestRule.onNodeWithTag(SettingsTestTags.HUB_SCRAMBLER).assertIsDisplayed()
    }
    composeTestRule.onNodeWithTag(SettingsTestTags.HUB_SCRAMBLER).performClick()
    waitUntilNode {
      composeTestRule.onNodeWithTag("${movesPrefix}_increase").assertIsDisplayed()
    }
    composeTestRule.onNodeWithTag("${movesPrefix}_increase").performScrollTo().performClick()
    waitUntilNode { composeTestRule.onNodeWithTag("${movesPrefix}_value").assertTextEquals("125%") }
    composeTestRule.onNodeWithContentDescription(backCd).performClick()

    waitUntilNode {
      composeTestRule.onNodeWithTag(SettingsTestTags.HUB_ALGORITHMS).assertIsDisplayed()
    }
    composeTestRule.onNodeWithTag(SettingsTestTags.HUB_ALGORITHMS).performClick()
    waitUntilNode {
      composeTestRule.onNodeWithTag("${algCubePrefix}_increase").assertIsDisplayed()
    }
    composeTestRule.onNodeWithTag("${algCubePrefix}_increase").performScrollTo().performClick()
    waitUntilNode {
      composeTestRule.onNodeWithTag("${algCubePrefix}_value").assertTextEquals("125%")
    }
    composeTestRule.onNodeWithContentDescription(backCd).performClick()

    waitUntilNode { composeTestRule.onNodeWithTag(SettingsTestTags.HUB_TIMER).assertIsDisplayed() }
    composeTestRule.onNodeWithTag(SettingsTestTags.HUB_TIMER).performClick()
    waitUntilNode {
      composeTestRule.onNodeWithTag(SettingsTestTags.TIMER_LAYOUT_MINIMAL).assertIsDisplayed()
    }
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

    composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
      val saved = runBlocking { settingsRepository.settings.first() }
      saved.themeMode == ThemeMode.DARK &&
        saved.scramblerTextScale == 125 &&
        saved.algorithmCubeScale == 125 &&
        saved.timerLayout == TimerLayout.MINIMAL &&
        saved.timerRotation == TimerRotation.DEG_90 &&
        saved.timerDecimals == 2
    }

    composeTestRule.onNodeWithContentDescription(backCd).performClick()
    waitUntilNode {
      composeTestRule.onNodeWithTag(SettingsTestTags.HUB_APPEARANCE).assertIsDisplayed()
    }
    composeTestRule.onNodeWithContentDescription(backCd).performClick()
    waitForScramblerLoaded()

    // 3. Switch to Algorithms and collapse OLL_EDGES.
    clickTab(R.string.nav_algorithms)
    waitUntilNode {
      composeTestRule.onNodeWithTag(ollEdgesHeader).assertIsDisplayed()
      composeTestRule.onNodeWithTag(ollEdgesContent).assertExists()
    }
    composeTestRule.onNodeWithTag(ollEdgesHeader).performClick()
    composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
      runBlocking { settingsRepository.settings.first().algOllEdgesCollapsed } &&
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
    waitUntilNode {
      composeTestRule
        .onNode(hasText(activity.getString(R.string.nav_scrambler)) and hasClickAction())
        .assertIsDisplayed()
    }
    clickTab(R.string.nav_scrambler)
    waitForScramblerLoaded()
    readScrambleText() shouldBe expectedScramble
    readCubeStickerCodes() shouldBe expectedStickers

    // 6. Verify Algorithms still has OLL_EDGES collapsed.
    clickTab(R.string.nav_algorithms)
    val collapsedState = activity.getString(R.string.algorithms_state_collapsed)
    waitUntilNode {
      composeTestRule
        .onNodeWithTag(ollEdgesHeader)
        .assertIsDisplayed()
        .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, collapsedState))
      composeTestRule.onNodeWithTag(ollEdgesContent).assertDoesNotExist()
    }

    // 7. Verify Timer renders in MINIMAL layout, 2 decimals ("0.00"), and 90° rotation.
    clickTab(R.string.nav_timer)
    val tolerancePx = with(composeTestRule.density) { BOUNDS_TOLERANCE.toPx() }
    waitUntilNode {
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
    val rootBounds = unclippedBoundsInRoot(TimerTestTags.ROOT)
    val surfaceBounds = unclippedBoundsInRoot(TimerTestTags.MINIMAL_SURFACE)
    surfaceBounds.assertContainedIn(rootBounds, tolerancePx)

    // 8. Verify Settings retains theme, scales, and timer values across subpages.
    composeTestRule
      .onNodeWithContentDescription(activity.getString(R.string.settings))
      .performClick()
    waitUntilNode {
      composeTestRule.onNodeWithTag(SettingsTestTags.HUB_APPEARANCE).assertIsDisplayed()
    }
    composeTestRule.onNodeWithTag(SettingsTestTags.HUB_APPEARANCE).performClick()
    waitUntilNode {
      composeTestRule
        .onNodeWithTag(SettingsTestTags.THEME_DARK)
        .performScrollTo()
        .assertIsSelected()
    }
    composeTestRule.onNodeWithContentDescription(backCd).performClick()

    waitUntilNode {
      composeTestRule.onNodeWithTag(SettingsTestTags.HUB_SCRAMBLER).assertIsDisplayed()
    }
    composeTestRule.onNodeWithTag(SettingsTestTags.HUB_SCRAMBLER).performClick()
    waitUntilNode {
      composeTestRule.onNodeWithTag("${movesPrefix}_value").assertIsDisplayed()
    }
    composeTestRule.onNodeWithTag("${movesPrefix}_value").performScrollTo().assertTextEquals("125%")
    composeTestRule.onNodeWithContentDescription(backCd).performClick()

    waitUntilNode {
      composeTestRule.onNodeWithTag(SettingsTestTags.HUB_ALGORITHMS).assertIsDisplayed()
    }
    composeTestRule.onNodeWithTag(SettingsTestTags.HUB_ALGORITHMS).performClick()
    waitUntilNode {
      composeTestRule.onNodeWithTag("${algCubePrefix}_value").assertIsDisplayed()
    }
    composeTestRule
      .onNodeWithTag("${algCubePrefix}_value")
      .performScrollTo()
      .assertTextEquals("125%")
    composeTestRule.onNodeWithContentDescription(backCd).performClick()

    waitUntilNode { composeTestRule.onNodeWithTag(SettingsTestTags.HUB_TIMER).assertIsDisplayed() }
    composeTestRule.onNodeWithTag(SettingsTestTags.HUB_TIMER).performClick()
    waitUntilNode {
      composeTestRule.onNodeWithTag(SettingsTestTags.TIMER_LAYOUT_MINIMAL).assertIsDisplayed()
    }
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
    composeTestRule.onNodeWithContentDescription(backCd).performClick()

    // 9. Reset to defaults inside Advanced subpage restores defaults while keeping lastScramble.
    waitUntilNode {
      composeTestRule.onNodeWithTag(SettingsTestTags.HUB_ADVANCED).assertIsDisplayed()
    }
    composeTestRule.onNodeWithTag(SettingsTestTags.HUB_ADVANCED).performClick()
    waitUntilNode {
      composeTestRule.onNodeWithTag(SettingsTestTags.RESET_DEFAULTS_BUTTON).assertIsDisplayed()
    }
    composeTestRule
      .onNodeWithTag(SettingsTestTags.RESET_DEFAULTS_BUTTON)
      .performScrollTo()
      .performClick()
    composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
      val current = runBlocking { settingsRepository.settings.first() }
      current.copy(lastScramble = null) == AppSettings() && current.lastScramble == expectedMoves
    }

    composeTestRule.onNodeWithContentDescription(backCd).performClick()
    waitUntilNode {
      composeTestRule.onNodeWithTag(SettingsTestTags.HUB_APPEARANCE).assertIsDisplayed()
    }
    composeTestRule.onNodeWithContentDescription(backCd).performClick()
    waitUntilNode {
      composeTestRule.onNodeWithTag(TimerTestTags.LEFT_PAD).assertIsDisplayed()
      composeTestRule.onNodeWithTag(TimerTestTags.DIGITS).assertTextEquals("0.000")
    }

    clickTab(R.string.nav_scrambler)
    waitForScramblerLoaded()
    readScrambleText() shouldBe expectedScramble
    readCubeStickerCodes() shouldBe expectedStickers

    clickTab(R.string.nav_algorithms)
    waitUntilNode { composeTestRule.onNodeWithTag(ollEdgesContent).assertExists() }
  }

  private fun clickTab(labelRes: Int) {
    val label = activity.getString(labelRes)
    composeTestRule.onNode(hasText(label) and hasClickAction()).performClick()
  }

  private fun waitForScramblerLoaded() {
    waitUntilNode {
      composeTestRule.onNodeWithTag(ScramblerTestTags.SCRAMBLE_TEXT).assertIsDisplayed()
      composeTestRule.onNodeWithTag(ScramblerTestTags.CUBE_NET).assertIsDisplayed()
      composeTestRule.onNodeWithTag(ScramblerTestTags.GENERATE_BUTTON).assertIsDisplayed()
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

  private fun waitUntilNode(assertion: () -> Unit) {
    composeTestRule.waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
      runCatching {
          assertion()
          true
        }
        .getOrDefault(false)
    }
  }

  private fun unclippedBoundsInRoot(testTag: String): Rect {
    val coordinates =
      composeTestRule.onNodeWithTag(testTag).fetchSemanticsNode().layoutInfo.coordinates
    return coordinates.findRootCoordinates().localBoundingBoxOf(coordinates, clipBounds = false)
  }

  private fun Rect.assertContainedIn(container: Rect, tolerancePx: Float) {
    left shouldBeGreaterThanOrEqualTo container.left - tolerancePx
    top shouldBeGreaterThanOrEqualTo container.top - tolerancePx
    right shouldBeLessThanOrEqualTo container.right + tolerancePx
    bottom shouldBeLessThanOrEqualTo container.bottom + tolerancePx
  }

  private companion object {
    const val TIMEOUT_MILLIS = 5_000L
    const val ROTATION_PROBE_PX = 100f
    const val ROTATION_AXIS_TOLERANCE_PX = 10f
    val BOUNDS_TOLERANCE = 1.dp
  }
}
