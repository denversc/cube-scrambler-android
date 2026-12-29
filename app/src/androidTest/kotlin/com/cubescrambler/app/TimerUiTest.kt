package com.cubescrambler.app

import android.content.ClipboardManager
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.data.TimerLayout
import com.cubescrambler.app.data.TimerRotation
import com.cubescrambler.app.data.TimerStartMode
import com.cubescrambler.app.testing.appContainer
import com.cubescrambler.app.testing.assertContainedIn
import com.cubescrambler.app.testing.clearClipboard
import com.cubescrambler.app.testing.clickBottomTab
import com.cubescrambler.app.testing.navigateSettingsBack
import com.cubescrambler.app.testing.openSettingsHub
import com.cubescrambler.app.testing.openSettingsSubpage
import com.cubescrambler.app.testing.openTimerTab
import com.cubescrambler.app.testing.readClipboardText
import com.cubescrambler.app.testing.readNodeText
import com.cubescrambler.app.testing.resetSettingsForTest
import com.cubescrambler.app.testing.settingsRepository
import com.cubescrambler.app.testing.tearDownSettingsAndClock
import com.cubescrambler.app.testing.unclippedBoundsInRootPx
import com.cubescrambler.app.testing.waitForTagDisplayed
import com.cubescrambler.app.testing.waitForTagSelected
import com.cubescrambler.app.testing.waitForTagText
import com.cubescrambler.app.testing.waitUntilCondition
import com.cubescrambler.app.testing.waitUntilNode
import com.cubescrambler.app.ui.scrambler.ScramblerTestTags
import com.cubescrambler.app.ui.settings.SettingsTestTags
import com.cubescrambler.app.ui.timer.TimerTestTags
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.comparables.shouldBeLessThanOrEqualTo
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldMatch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TimerUiTest {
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
  fun defaultTimerTabRendersIdlePadsAndChrome() {
    composeTestRule.openTimerTab()

    composeTestRule
      .onNodeWithTag(TimerTestTags.DIGITS)
      .assertIsDisplayed()
      .assertTextEquals("0.000")
    composeTestRule
      .onNodeWithTag(TimerTestTags.LEDS)
      .assertIsDisplayed()
      .assertContentDescriptionEquals(activity.getString(R.string.timer_leds_cd))
      .assertTimerStatus(activity.getString(R.string.timer_status_idle))
    composeTestRule.onNodeWithTag(TimerTestTags.LED_HOLDING).assertIsDisplayed()
    composeTestRule.onNodeWithTag(TimerTestTags.LED_ARMED).assertIsDisplayed()
    composeTestRule.onNodeWithTag(TimerTestTags.LED_RUNNING).assertIsDisplayed()
    composeTestRule.onNodeWithTag(TimerTestTags.LEFT_PAD).assertIsDisplayed()
    composeTestRule.onNodeWithTag(TimerTestTags.RIGHT_PAD).assertIsDisplayed()
    composeTestRule
      .onNodeWithTag(TimerTestTags.FULLSCREEN_BUTTON)
      .assertIsDisplayed()
      .assertIsEnabled()
    composeTestRule.onNodeWithTag(TimerTestTags.COPY_BUTTON).assertDoesNotExist()
  }

  @Test
  fun timerSettingsEndToEndPersistAndResetUndo() {
    val holdPrefix = SettingsTestTags.TIMER_HOLD_TIME_PREFIX
    val undoLabel = activity.getString(R.string.settings_reset_snackbar_undo)

    composeTestRule.openSettingsHub()
    composeTestRule.openSettingsSubpage(SettingsTestTags.HUB_TIMER)
    composeTestRule.waitForTagDisplayed("${holdPrefix}_value")

    composeTestRule.onNodeWithTag("${holdPrefix}_value").performScrollTo().assertTextEquals("0.8s")
    composeTestRule.onNodeWithTag("${holdPrefix}_decrease").performScrollTo().assertIsEnabled()
    composeTestRule.onNodeWithTag("${holdPrefix}_increase").performScrollTo().assertIsEnabled()
    composeTestRule.onNodeWithTag("${holdPrefix}_preset_300").performScrollTo().assertIsEnabled()
    composeTestRule.onNodeWithTag("${holdPrefix}_reset").performScrollTo().assertIsNotEnabled()

    // Switch to Instant: Hold Time controls disable.
    composeTestRule
      .onNodeWithTag(SettingsTestTags.TIMER_START_MODE_INSTANT)
      .performScrollTo()
      .performClick()
    composeTestRule.waitForTagSelected(SettingsTestTags.TIMER_START_MODE_INSTANT)
    composeTestRule.onNodeWithTag("${holdPrefix}_decrease").performScrollTo().assertIsNotEnabled()
    composeTestRule.onNodeWithTag("${holdPrefix}_increase").performScrollTo().assertIsNotEnabled()
    composeTestRule.onNodeWithTag("${holdPrefix}_reset").performScrollTo().assertIsNotEnabled()
    composeTestRule.onNodeWithTag("${holdPrefix}_preset_300").performScrollTo().assertIsNotEnabled()

    // Switch back to Hold: Hold Time controls re-enable.
    composeTestRule
      .onNodeWithTag(SettingsTestTags.TIMER_START_MODE_HOLD)
      .performScrollTo()
      .performClick()
    composeTestRule.waitForTagSelected(SettingsTestTags.TIMER_START_MODE_HOLD)
    composeTestRule.onNodeWithTag("${holdPrefix}_decrease").performScrollTo().assertIsEnabled()
    composeTestRule.onNodeWithTag("${holdPrefix}_increase").performScrollTo().assertIsEnabled()
    composeTestRule.onNodeWithTag("${holdPrefix}_preset_300").performScrollTo().assertIsEnabled()

    // Select 0.3s preset chip, then step up to 0.4s.
    composeTestRule.onNodeWithTag("${holdPrefix}_preset_300").performScrollTo().performClick()
    composeTestRule.waitForTagText("${holdPrefix}_value", "0.3s")
    composeTestRule.onNodeWithTag("${holdPrefix}_increase").performScrollTo().performClick()
    composeTestRule.waitForTagText("${holdPrefix}_value", "0.4s")

    // Layout -> Minimal, Rotation -> 90°, Decimals -> 2.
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

    // Toggle Show While Running, Keep Screen On, and Haptics.
    composeTestRule
      .onNodeWithTag(SettingsTestTags.TIMER_SHOW_WHILE_RUNNING)
      .performScrollTo()
      .performClick()
    composeTestRule
      .onNodeWithTag(SettingsTestTags.TIMER_KEEP_SCREEN_ON)
      .performScrollTo()
      .performClick()
    composeTestRule
      .onNodeWithTag(SettingsTestTags.TIMER_HAPTICS_ENABLED)
      .performScrollTo()
      .performClick()

    // Verify DataStore persistence.
    composeTestRule.waitUntilCondition {
      val saved = runBlocking { composeTestRule.settingsRepository.settings.first() }
      saved.timerStartMode == TimerStartMode.HOLD &&
        saved.timerHoldTimeMillis == 400 &&
        saved.timerLayout == TimerLayout.MINIMAL &&
        saved.timerRotation == TimerRotation.DEG_90 &&
        saved.timerDecimals == 2 &&
        !saved.timerShowWhileRunning &&
        !saved.timerKeepScreenOn &&
        !saved.timerHapticsEnabled
    }

    // Reset to Defaults inside Advanced subpage restores defaults in DataStore.
    composeTestRule.navigateSettingsBack()
    composeTestRule.openSettingsSubpage(SettingsTestTags.HUB_ADVANCED)
    composeTestRule.waitForTagDisplayed(SettingsTestTags.RESET_DEFAULTS_BUTTON)
    composeTestRule
      .onNodeWithTag(SettingsTestTags.RESET_DEFAULTS_BUTTON)
      .performScrollTo()
      .performClick()
    composeTestRule.waitUntilCondition {
      runBlocking { composeTestRule.settingsRepository.settings.first() }.hasDefaultTimerSettings()
    }

    // Undo restores all customized Timer settings.
    composeTestRule.waitUntilNode { composeTestRule.onNodeWithText(undoLabel).assertIsDisplayed() }
    composeTestRule.onNodeWithText(undoLabel).performClick()
    composeTestRule.waitUntilCondition {
      val restored = runBlocking { composeTestRule.settingsRepository.settings.first() }
      restored.timerStartMode == TimerStartMode.HOLD &&
        restored.timerHoldTimeMillis == 400 &&
        restored.timerLayout == TimerLayout.MINIMAL &&
        restored.timerRotation == TimerRotation.DEG_90 &&
        restored.timerDecimals == 2 &&
        !restored.timerShowWhileRunning &&
        !restored.timerKeepScreenOn &&
        !restored.timerHapticsEnabled
    }
  }

  @Test
  fun instantMinimalSolveFlowAndCopyButtonDoesNotRestartTimer() {
    val clipboardManager = activity.getSystemService(ClipboardManager::class.java).shouldNotBeNull()
    val settingsCd = activity.getString(R.string.settings)
    val runningCd = activity.getString(R.string.timer_status_running)
    val stoppedCd = activity.getString(R.string.timer_status_stopped)
    val copiedCd = activity.getString(R.string.timer_copied_cd)

    runBlocking {
      composeTestRule.settingsRepository.setTimerStartMode(TimerStartMode.INSTANT)
      composeTestRule.settingsRepository.setTimerLayout(TimerLayout.MINIMAL)
    }
    composeTestRule.waitUntilCondition {
      val current = composeTestRule.appContainer.settings.value
      current.timerStartMode == TimerStartMode.INSTANT && current.timerLayout == TimerLayout.MINIMAL
    }
    try {
      composeTestRule.openTimerTab()
      composeTestRule.waitForTagDisplayed(TimerTestTags.MINIMAL_SURFACE)

      // Pause auto-advance while the timer runs so continuous withFrameNanos ticks do not stall
      // idling checks.
      composeTestRule.mainClock.autoAdvance = false

      composeTestRule.onNodeWithTag(TimerTestTags.MINIMAL_SURFACE).performTouchInput {
        val tapPoint = Offset(width * 0.2f, height * 0.2f)
        down(tapPoint)
        up()
      }

      composeTestRule.waitUntilNode {
        composeTestRule.onNodeWithTag(TimerTestTags.LEDS).assertTimerStatus(runningCd)
      }
      composeTestRule.waitUntilNode {
        composeTestRule.onNodeWithTag(TimerTestTags.FULLSCREEN_BUTTON).assertIsNotEnabled()
        composeTestRule.onNodeWithContentDescription(settingsCd).assertIsNotEnabled()
      }

      SystemClock.sleep(150L)
      composeTestRule.mainClock.advanceTimeByFrame()

      composeTestRule.onNodeWithTag(TimerTestTags.MINIMAL_SURFACE).performTouchInput {
        val tapPoint = Offset(width * 0.2f, height * 0.2f)
        down(tapPoint)
        up()
      }

      composeTestRule.waitUntilNode {
        composeTestRule.onNodeWithTag(TimerTestTags.LEDS).assertTimerStatus(stoppedCd)
        composeTestRule.onNodeWithTag(TimerTestTags.COPY_BUTTON).assertIsDisplayed()
      }

      composeTestRule.mainClock.autoAdvance = true

      val stoppedTime = readDigitsText()
      stoppedTime shouldNotBe "0.000"
      composeTestRule.waitUntilNode {
        composeTestRule.onNodeWithTag(TimerTestTags.FULLSCREEN_BUTTON).assertIsEnabled()
      }

      // Wait past the 300ms post-stop cooldown before clicking Copy to verify touch isolation.
      SystemClock.sleep(350L)
      composeTestRule.onNodeWithTag(TimerTestTags.COPY_BUTTON).performClick()
      composeTestRule.waitUntilNode {
        composeTestRule
          .onNodeWithTag(TimerTestTags.COPY_BUTTON)
          .assertContentDescriptionEquals(copiedCd)
      }

      // Verify timer stays Stopped with the exact same displayed time (did not restart).
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag(TimerTestTags.LEDS).assertTimerStatus(stoppedCd)
      readDigitsText() shouldBe stoppedTime
      composeTestRule.readClipboardText(clipboardManager) shouldBe stoppedTime
    } finally {
      composeTestRule.mainClock.autoAdvance = true
      composeTestRule.clearClipboard(clipboardManager)
    }
  }

  @Test
  fun twoHandMultiTouchPadsSolveFlow() {
    val armedCd = activity.getString(R.string.timer_status_armed)
    val runningCd = activity.getString(R.string.timer_status_running)
    val stoppedCd = activity.getString(R.string.timer_status_stopped)

    runBlocking { composeTestRule.settingsRepository.setTimerHoldTimeMillis(0) }
    composeTestRule.waitUntilCondition {
      composeTestRule.appContainer.settings.value.timerHoldTimeMillis == 0
    }

    composeTestRule.openTimerTab()
    composeTestRule.waitUntilNode {
      composeTestRule.onNodeWithTag(TimerTestTags.LEFT_PAD).assertIsDisplayed()
      composeTestRule.onNodeWithTag(TimerTestTags.RIGHT_PAD).assertIsDisplayed()
    }

    val rootBounds =
      composeTestRule.onNodeWithTag(TimerTestTags.ROOT).fetchSemanticsNode().boundsInRoot
    val leftCenter =
      composeTestRule
        .onNodeWithTag(TimerTestTags.LEFT_PAD)
        .fetchSemanticsNode()
        .boundsInRoot
        .center - rootBounds.topLeft
    val rightCenter =
      composeTestRule
        .onNodeWithTag(TimerTestTags.RIGHT_PAD)
        .fetchSemanticsNode()
        .boundsInRoot
        .center - rootBounds.topLeft

    composeTestRule.mainClock.autoAdvance = false
    try {
      // Place two simultaneous fingers on Left & Right pads -> Armed immediately (0.0s hold).
      composeTestRule.onNodeWithTag(TimerTestTags.ROOT).performTouchInput {
        down(0, leftCenter)
        down(1, rightCenter)
      }
      composeTestRule.waitUntilNode {
        composeTestRule.onNodeWithTag(TimerTestTags.LEDS).assertTimerStatus(armedCd)
      }

      // Lift one finger -> Running.
      composeTestRule.onNodeWithTag(TimerTestTags.ROOT).performTouchInput { up(0) }
      composeTestRule.waitUntilNode {
        composeTestRule.onNodeWithTag(TimerTestTags.LEDS).assertTimerStatus(runningCd)
      }
      composeTestRule.onNodeWithTag(TimerTestTags.ROOT).performTouchInput { up(1) }

      SystemClock.sleep(150L)
      composeTestRule.mainClock.advanceTimeByFrame()

      // Slam both pads -> Stopped with Copy button visible.
      composeTestRule.onNodeWithTag(TimerTestTags.ROOT).performTouchInput {
        down(0, leftCenter)
        down(1, rightCenter)
      }
      composeTestRule.waitUntilNode {
        composeTestRule.onNodeWithTag(TimerTestTags.LEDS).assertTimerStatus(stoppedCd)
        composeTestRule.onNodeWithTag(TimerTestTags.COPY_BUTTON).assertIsDisplayed()
      }
      composeTestRule.onNodeWithTag(TimerTestTags.ROOT).performTouchInput {
        up(0)
        up(1)
      }
    } finally {
      composeTestRule.mainClock.autoAdvance = true
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag(TimerTestTags.COPY_BUTTON).assertIsDisplayed()
    readDigitsText() shouldNotBe "0.000"
  }

  @Test
  fun fullscreenToggleHidesAndRestoresAppBars() {
    val scramblerTab = activity.getString(R.string.nav_scrambler)
    val settingsCd = activity.getString(R.string.settings)

    composeTestRule.openTimerTab()
    composeTestRule.onNodeWithTag(TimerTestTags.FULLSCREEN_BUTTON).assertIsDisplayed()
    composeTestRule.onNodeWithContentDescription(settingsCd).assertIsDisplayed()
    composeTestRule.onNode(hasText(scramblerTab) and hasClickAction()).assertIsDisplayed()
    composeTestRule.onNodeWithTag(TimerTestTags.EXIT_FULLSCREEN_BUTTON).assertDoesNotExist()

    composeTestRule.onNodeWithTag(TimerTestTags.FULLSCREEN_BUTTON).performClick()
    composeTestRule.waitUntilNode {
      composeTestRule.onNodeWithTag(TimerTestTags.EXIT_FULLSCREEN_BUTTON).assertIsDisplayed()
      composeTestRule.onNodeWithTag(TimerTestTags.FULLSCREEN_BUTTON).assertDoesNotExist()
      composeTestRule.onNodeWithContentDescription(settingsCd).assertDoesNotExist()
      composeTestRule.onNode(hasText(scramblerTab) and hasClickAction()).assertDoesNotExist()
    }

    composeTestRule.onNodeWithTag(TimerTestTags.EXIT_FULLSCREEN_BUTTON).performClick()
    composeTestRule.waitUntilNode {
      composeTestRule.onNodeWithTag(TimerTestTags.FULLSCREEN_BUTTON).assertIsDisplayed()
      composeTestRule.onNodeWithContentDescription(settingsCd).assertIsDisplayed()
      composeTestRule.onNode(hasText(scramblerTab) and hasClickAction()).assertIsDisplayed()
      composeTestRule.onNodeWithTag(TimerTestTags.EXIT_FULLSCREEN_BUTTON).assertDoesNotExist()
    }
  }

  @Test
  fun fullscreenSurvivesRecreationAndOmitsExitButtonWhileRunning() {
    val runningCd = activity.getString(R.string.timer_status_running)
    val stoppedCd = activity.getString(R.string.timer_status_stopped)

    runBlocking {
      composeTestRule.settingsRepository.setTimerStartMode(TimerStartMode.INSTANT)
      composeTestRule.settingsRepository.setTimerLayout(TimerLayout.MINIMAL)
    }
    composeTestRule.waitUntilCondition {
      val current = composeTestRule.appContainer.settings.value
      current.timerStartMode == TimerStartMode.INSTANT && current.timerLayout == TimerLayout.MINIMAL
    }

    composeTestRule.openTimerTab()
    composeTestRule.onNodeWithTag(TimerTestTags.FULLSCREEN_BUTTON).performClick()
    composeTestRule.waitForTagDisplayed(TimerTestTags.EXIT_FULLSCREEN_BUTTON)

    // While running in fullscreen, Exit Fullscreen button is omitted from composition.
    composeTestRule.mainClock.autoAdvance = false
    try {
      composeTestRule.onNodeWithTag(TimerTestTags.MINIMAL_SURFACE).performTouchInput {
        val tapPoint = Offset(width * 0.2f, height * 0.2f)
        down(tapPoint)
        up()
      }
      composeTestRule.waitUntilNode {
        composeTestRule.onNodeWithTag(TimerTestTags.LEDS).assertTimerStatus(runningCd)
        composeTestRule.onNodeWithTag(TimerTestTags.EXIT_FULLSCREEN_BUTTON).assertDoesNotExist()
      }

      composeTestRule.onNodeWithTag(TimerTestTags.MINIMAL_SURFACE).performTouchInput {
        val tapPoint = Offset(width * 0.2f, height * 0.2f)
        down(tapPoint)
        up()
      }
      composeTestRule.waitUntilNode {
        composeTestRule.onNodeWithTag(TimerTestTags.LEDS).assertTimerStatus(stoppedCd)
        composeTestRule.onNodeWithTag(TimerTestTags.EXIT_FULLSCREEN_BUTTON).assertIsDisplayed()
      }
    } finally {
      composeTestRule.mainClock.autoAdvance = true
    }

    // Recreate activity and confirm fullscreen state is preserved, then exit cleanly.
    composeTestRule.activityRule.scenario.recreate()
    composeTestRule.waitUntilNode {
      composeTestRule.onNodeWithTag(TimerTestTags.ROOT).assertIsDisplayed()
      composeTestRule.onNodeWithTag(TimerTestTags.EXIT_FULLSCREEN_BUTTON).assertIsDisplayed()
      composeTestRule.onNodeWithTag(TimerTestTags.FULLSCREEN_BUTTON).assertDoesNotExist()
    }

    composeTestRule.onNodeWithTag(TimerTestTags.EXIT_FULLSCREEN_BUTTON).performClick()
    composeTestRule.waitUntilNode {
      composeTestRule.onNodeWithTag(TimerTestTags.FULLSCREEN_BUTTON).assertIsDisplayed()
      composeTestRule.onNodeWithTag(TimerTestTags.EXIT_FULLSCREEN_BUTTON).assertDoesNotExist()
    }
  }

  @Test
  fun softwareRotation90RendersPadsAndDigitsInsideScreenBounds() {
    runBlocking { composeTestRule.settingsRepository.setTimerRotation(TimerRotation.DEG_90) }
    composeTestRule.waitUntilCondition {
      composeTestRule.appContainer.settings.value.timerRotation == TimerRotation.DEG_90
    }

    composeTestRule.openTimerTab()
    val tolerancePx = with(composeTestRule.density) { BOUNDS_TOLERANCE.toPx() }
    composeTestRule.waitUntilNode {
      val leftBounds = composeTestRule.unclippedBoundsInRootPx(TimerTestTags.LEFT_PAD)
      val rightBounds = composeTestRule.unclippedBoundsInRootPx(TimerTestTags.RIGHT_PAD)
      // At 90° clockwise rotation, the wide deck rotates so LEFT sits above RIGHT.
      leftBounds.bottom shouldBeLessThanOrEqualTo rightBounds.top + tolerancePx
    }

    val rootBounds = composeTestRule.unclippedBoundsInRootPx(TimerTestTags.ROOT)
    val leftBounds = composeTestRule.unclippedBoundsInRootPx(TimerTestTags.LEFT_PAD)
    val rightBounds = composeTestRule.unclippedBoundsInRootPx(TimerTestTags.RIGHT_PAD)
    val digitsBounds = composeTestRule.unclippedBoundsInRootPx(TimerTestTags.DIGITS)

    leftBounds.assertContainedIn(rootBounds, tolerancePx)
    rightBounds.assertContainedIn(rootBounds, tolerancePx)
    digitsBounds.assertContainedIn(rootBounds, tolerancePx)
  }

  @Test
  fun softwareRotation180RendersPadsAndDigitsInsideScreenBounds() {
    runBlocking { composeTestRule.settingsRepository.setTimerRotation(TimerRotation.DEG_180) }
    composeTestRule.waitUntilCondition {
      composeTestRule.appContainer.settings.value.timerRotation == TimerRotation.DEG_180
    }

    composeTestRule.openTimerTab()
    val tolerancePx = with(composeTestRule.density) { BOUNDS_TOLERANCE.toPx() }
    composeTestRule.waitUntilNode {
      val leftBounds = composeTestRule.unclippedBoundsInRootPx(TimerTestTags.LEFT_PAD)
      val rightBounds = composeTestRule.unclippedBoundsInRootPx(TimerTestTags.RIGHT_PAD)
      // At 180° rotation, LEFT swaps to the right of RIGHT.
      leftBounds.left shouldBeGreaterThanOrEqualTo rightBounds.right - tolerancePx
    }

    val rootBounds = composeTestRule.unclippedBoundsInRootPx(TimerTestTags.ROOT)
    composeTestRule
      .unclippedBoundsInRootPx(TimerTestTags.LEFT_PAD)
      .assertContainedIn(rootBounds, tolerancePx)
    composeTestRule
      .unclippedBoundsInRootPx(TimerTestTags.RIGHT_PAD)
      .assertContainedIn(rootBounds, tolerancePx)
    composeTestRule
      .unclippedBoundsInRootPx(TimerTestTags.DIGITS)
      .assertContainedIn(rootBounds, tolerancePx)
  }

  @Test
  fun softwareRotation270RendersPadsAndDigitsInsideScreenBounds() {
    runBlocking { composeTestRule.settingsRepository.setTimerRotation(TimerRotation.DEG_270) }
    composeTestRule.waitUntilCondition {
      composeTestRule.appContainer.settings.value.timerRotation == TimerRotation.DEG_270
    }

    composeTestRule.openTimerTab()
    val tolerancePx = with(composeTestRule.density) { BOUNDS_TOLERANCE.toPx() }
    composeTestRule.waitUntilNode {
      val leftBounds = composeTestRule.unclippedBoundsInRootPx(TimerTestTags.LEFT_PAD)
      val rightBounds = composeTestRule.unclippedBoundsInRootPx(TimerTestTags.RIGHT_PAD)
      // At 270° clockwise rotation, the wide deck rotates so LEFT sits below RIGHT.
      leftBounds.top shouldBeGreaterThanOrEqualTo rightBounds.bottom - tolerancePx
    }

    val rootBounds = composeTestRule.unclippedBoundsInRootPx(TimerTestTags.ROOT)
    composeTestRule
      .unclippedBoundsInRootPx(TimerTestTags.LEFT_PAD)
      .assertContainedIn(rootBounds, tolerancePx)
    composeTestRule
      .unclippedBoundsInRootPx(TimerTestTags.RIGHT_PAD)
      .assertContainedIn(rootBounds, tolerancePx)
    composeTestRule
      .unclippedBoundsInRootPx(TimerTestTags.DIGITS)
      .assertContainedIn(rootBounds, tolerancePx)
  }

  @Test
  fun nonZeroHoldTimeAbortsEarlyReleaseAndPreservesPriorState() {
    val idleCd = activity.getString(R.string.timer_status_idle)
    val holdingCd = activity.getString(R.string.timer_status_holding)
    val armedCd = activity.getString(R.string.timer_status_armed)
    val runningCd = activity.getString(R.string.timer_status_running)
    val stoppedCd = activity.getString(R.string.timer_status_stopped)

    runBlocking {
      composeTestRule.settingsRepository.setTimerStartMode(TimerStartMode.HOLD)
      composeTestRule.settingsRepository.setTimerHoldTimeMillis(
        AppSettings.DEFAULT_TIMER_HOLD_TIME_MILLIS,
      )
      composeTestRule.settingsRepository.setTimerLayout(TimerLayout.MINIMAL)
    }
    composeTestRule.waitUntilCondition {
      val current = composeTestRule.appContainer.settings.value
      current.timerStartMode == TimerStartMode.HOLD &&
        current.timerHoldTimeMillis == AppSettings.DEFAULT_TIMER_HOLD_TIME_MILLIS &&
        current.timerLayout == TimerLayout.MINIMAL
    }

    composeTestRule.openTimerTab()
    composeTestRule.waitForTagDisplayed(TimerTestTags.MINIMAL_SURFACE)

    composeTestRule.mainClock.autoAdvance = false
    val stoppedTime: String
    try {
      // Early release (< 800ms) from IDLE aborts without starting.
      composeTestRule.onNodeWithTag(TimerTestTags.MINIMAL_SURFACE).performTouchInput {
        down(Offset(width * 0.2f, height * 0.2f))
      }
      composeTestRule.waitUntilNode {
        composeTestRule.onNodeWithTag(TimerTestTags.LEDS).assertTimerStatus(holdingCd)
      }
      composeTestRule.onNodeWithTag(TimerTestTags.MINIMAL_SURFACE).performTouchInput { up() }
      composeTestRule.waitUntilNode {
        composeTestRule.onNodeWithTag(TimerTestTags.LEDS).assertTimerStatus(idleCd)
      }
      SystemClock.sleep(850L)
      composeTestRule.mainClock.advanceTimeByFrame()
      composeTestRule.onNodeWithTag(TimerTestTags.LEDS).assertTimerStatus(idleCd)
      readDigitsText() shouldBe "0.000"

      // Holding >= 800ms arms (ARMED), releasing starts (RUNNING), tapping stops (STOPPED).
      composeTestRule.onNodeWithTag(TimerTestTags.MINIMAL_SURFACE).performTouchInput {
        down(Offset(width * 0.2f, height * 0.2f))
      }
      composeTestRule.waitUntilNode {
        composeTestRule.onNodeWithTag(TimerTestTags.LEDS).assertTimerStatus(holdingCd)
      }
      composeTestRule.waitUntilNode {
        composeTestRule.onNodeWithTag(TimerTestTags.LEDS).assertTimerStatus(armedCd)
      }
      composeTestRule.onNodeWithTag(TimerTestTags.MINIMAL_SURFACE).performTouchInput { up() }
      composeTestRule.waitUntilNode {
        composeTestRule.onNodeWithTag(TimerTestTags.LEDS).assertTimerStatus(runningCd)
      }

      SystemClock.sleep(150L)
      composeTestRule.mainClock.advanceTimeByFrame()

      composeTestRule.onNodeWithTag(TimerTestTags.MINIMAL_SURFACE).performTouchInput {
        val tapPoint = Offset(width * 0.2f, height * 0.2f)
        down(tapPoint)
        up()
      }
      composeTestRule.waitUntilNode {
        composeTestRule.onNodeWithTag(TimerTestTags.LEDS).assertTimerStatus(stoppedCd)
      }
      stoppedTime = readDigitsText()
      stoppedTime shouldNotBe "0.000"

      // Early release (< 800ms) from STOPPED (after cooldown) preserves STOPPED state and time.
      SystemClock.sleep(350L)
      composeTestRule.onNodeWithTag(TimerTestTags.MINIMAL_SURFACE).performTouchInput {
        down(Offset(width * 0.2f, height * 0.2f))
      }
      composeTestRule.waitUntilNode {
        composeTestRule.onNodeWithTag(TimerTestTags.LEDS).assertTimerStatus(holdingCd)
      }
      composeTestRule.onNodeWithTag(TimerTestTags.MINIMAL_SURFACE).performTouchInput { up() }
      composeTestRule.waitUntilNode {
        composeTestRule.onNodeWithTag(TimerTestTags.LEDS).assertTimerStatus(stoppedCd)
      }
      readDigitsText() shouldBe stoppedTime
    } finally {
      composeTestRule.mainClock.autoAdvance = true
    }
  }

  @Test
  fun showWhileRunningOffWithTwoDecimalsMasksDigitsUntilStopped() {
    val runningCd = activity.getString(R.string.timer_status_running)
    val stoppedCd = activity.getString(R.string.timer_status_stopped)

    runBlocking {
      composeTestRule.settingsRepository.setTimerStartMode(TimerStartMode.INSTANT)
      composeTestRule.settingsRepository.setTimerLayout(TimerLayout.MINIMAL)
      composeTestRule.settingsRepository.setTimerShowWhileRunning(false)
      composeTestRule.settingsRepository.setTimerDecimals(2)
    }
    composeTestRule.waitUntilCondition {
      val current = composeTestRule.appContainer.settings.value
      current.timerStartMode == TimerStartMode.INSTANT &&
        current.timerLayout == TimerLayout.MINIMAL &&
        !current.timerShowWhileRunning &&
        current.timerDecimals == 2
    }

    composeTestRule.openTimerTab()
    composeTestRule.waitUntilNode {
      composeTestRule.onNodeWithTag(TimerTestTags.MINIMAL_SURFACE).assertIsDisplayed()
      composeTestRule.onNodeWithTag(TimerTestTags.DIGITS).assertTextEquals("0.00")
    }

    composeTestRule.mainClock.autoAdvance = false
    try {
      composeTestRule.onNodeWithTag(TimerTestTags.MINIMAL_SURFACE).performTouchInput {
        val tapPoint = Offset(width * 0.2f, height * 0.2f)
        down(tapPoint)
        up()
      }
      composeTestRule.waitUntilNode {
        composeTestRule.onNodeWithTag(TimerTestTags.LEDS).assertTimerStatus(runningCd)
        composeTestRule.onNodeWithTag(TimerTestTags.HIDDEN_STOPWATCH).assertIsDisplayed()
        composeTestRule.onNodeWithTag(TimerTestTags.DIGITS).assertDoesNotExist()
      }

      SystemClock.sleep(150L)
      composeTestRule.mainClock.advanceTimeByFrame()

      composeTestRule.onNodeWithTag(TimerTestTags.MINIMAL_SURFACE).performTouchInput {
        val tapPoint = Offset(width * 0.2f, height * 0.2f)
        down(tapPoint)
        up()
      }
      composeTestRule.waitUntilNode {
        composeTestRule.onNodeWithTag(TimerTestTags.LEDS).assertTimerStatus(stoppedCd)
        composeTestRule.onNodeWithTag(TimerTestTags.COPY_BUTTON).assertIsDisplayed()
      }
    } finally {
      composeTestRule.mainClock.autoAdvance = true
    }

    val stoppedTime = readDigitsText()
    stoppedTime shouldMatch Regex("""^(\d+:)?\d+\.\d{2}$""")
    stoppedTime shouldNotBe "0.00"
  }

  @Test
  fun systemBackExitsFullscreenAndReturnsFromSettings() {
    val scramblerTab = activity.getString(R.string.nav_scrambler)
    val settingsCd = activity.getString(R.string.settings)

    composeTestRule.openTimerTab()
    composeTestRule.onNodeWithTag(TimerTestTags.FULLSCREEN_BUTTON).performClick()
    composeTestRule.waitUntilNode {
      composeTestRule.onNodeWithTag(TimerTestTags.EXIT_FULLSCREEN_BUTTON).assertIsDisplayed()
      composeTestRule.onNodeWithTag(TimerTestTags.FULLSCREEN_BUTTON).assertDoesNotExist()
      composeTestRule.onNode(hasText(scramblerTab) and hasClickAction()).assertDoesNotExist()
    }

    Espresso.pressBack()
    composeTestRule.waitUntilNode {
      composeTestRule.onNodeWithTag(TimerTestTags.FULLSCREEN_BUTTON).assertIsDisplayed()
      composeTestRule.onNodeWithContentDescription(settingsCd).assertIsDisplayed()
      composeTestRule.onNode(hasText(scramblerTab) and hasClickAction()).assertIsDisplayed()
      composeTestRule.onNodeWithTag(TimerTestTags.EXIT_FULLSCREEN_BUTTON).assertDoesNotExist()
    }

    composeTestRule.openSettingsHub()
    composeTestRule.waitUntilNode {
      composeTestRule.onNodeWithTag(TimerTestTags.ROOT).assertDoesNotExist()
    }

    Espresso.pressBack()
    composeTestRule.waitUntilNode {
      composeTestRule.onNodeWithTag(TimerTestTags.ROOT).assertIsDisplayed()
      composeTestRule.onNodeWithTag(TimerTestTags.FULLSCREEN_BUTTON).assertIsDisplayed()
      composeTestRule.onNodeWithTag(SettingsTestTags.HUB_APPEARANCE).assertDoesNotExist()
    }
  }

  @Test
  fun keepScreenOnTracksTimerTabAndSetting() {
    composeTestRule.waitForTagDisplayed(ScramblerTestTags.GENERATE_BUTTON)
    hasKeepScreenOnView() shouldBe false

    composeTestRule.openTimerTab()
    composeTestRule.waitUntilCondition { hasKeepScreenOnView() }

    runBlocking { composeTestRule.settingsRepository.setTimerKeepScreenOn(false) }
    composeTestRule.waitUntilCondition { !hasKeepScreenOnView() }

    runBlocking { composeTestRule.settingsRepository.setTimerKeepScreenOn(true) }
    composeTestRule.waitUntilCondition { hasKeepScreenOnView() }

    composeTestRule.clickBottomTab(R.string.nav_scrambler)
    composeTestRule.waitForTagDisplayed(ScramblerTestTags.GENERATE_BUTTON)
    composeTestRule.waitUntilCondition { !hasKeepScreenOnView() }
  }

  private fun readDigitsText(): String = composeTestRule.readNodeText(TimerTestTags.DIGITS)

  private fun hasKeepScreenOnView(): Boolean = composeTestRule.runOnUiThread {
    val content = activity.findViewById<View>(android.R.id.content) ?: return@runOnUiThread false
    fun View.anyKeepScreenOn(): Boolean {
      if (keepScreenOn) return true
      if (this is ViewGroup) {
        for (index in 0 until childCount) {
          if (getChildAt(index).anyKeepScreenOn()) return true
        }
      }
      return false
    }
    content.anyKeepScreenOn()
  }

  private fun AppSettings.hasDefaultTimerSettings(): Boolean =
    timerStartMode == TimerStartMode.HOLD &&
      timerHoldTimeMillis == AppSettings.DEFAULT_TIMER_HOLD_TIME_MILLIS &&
      timerLayout == TimerLayout.PADS &&
      timerRotation == TimerRotation.DEG_0 &&
      timerDecimals == AppSettings.DEFAULT_TIMER_DECIMALS &&
      timerShowWhileRunning &&
      timerKeepScreenOn &&
      timerHapticsEnabled

  private companion object {
    val BOUNDS_TOLERANCE = 1.dp
  }
}

internal fun SemanticsNodeInteraction.assertTimerStatus(status: String): SemanticsNodeInteraction =
  assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, status))
