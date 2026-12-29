package com.cubescrambler.app

import android.content.ClipboardManager
import android.os.SystemClock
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
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.data.TimerLayout
import com.cubescrambler.app.data.TimerRotation
import com.cubescrambler.app.data.TimerStartMode
import com.cubescrambler.app.testing.appContainer
import com.cubescrambler.app.testing.clearClipboard
import com.cubescrambler.app.testing.navigateSettingsBack
import com.cubescrambler.app.testing.openSettingsHub
import com.cubescrambler.app.testing.openSettingsSubpage
import com.cubescrambler.app.testing.openTimerTab
import com.cubescrambler.app.testing.readClipboardText
import com.cubescrambler.app.testing.readNodeText
import com.cubescrambler.app.testing.resetSettingsForTest
import com.cubescrambler.app.testing.settingsRepository
import com.cubescrambler.app.testing.tearDownSettingsAndClock
import com.cubescrambler.app.testing.waitForTagDisplayed
import com.cubescrambler.app.testing.waitForTagSelected
import com.cubescrambler.app.testing.waitForTagText
import com.cubescrambler.app.testing.waitUntilCondition
import com.cubescrambler.app.testing.waitUntilNode
import com.cubescrambler.app.ui.settings.SettingsTestTags
import com.cubescrambler.app.ui.timer.TimerTestTags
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
    assertHoldControlsEnabled(holdPrefix, enabled = true)
    composeTestRule.onNodeWithTag("${holdPrefix}_reset").performScrollTo().assertIsNotEnabled()

    // Switch to Instant: Hold Time controls disable.
    clickScrolledTag(SettingsTestTags.TIMER_START_MODE_INSTANT)
    composeTestRule.waitForTagSelected(SettingsTestTags.TIMER_START_MODE_INSTANT)
    assertHoldControlsEnabled(holdPrefix, enabled = false)
    composeTestRule.onNodeWithTag("${holdPrefix}_reset").performScrollTo().assertIsNotEnabled()

    // Switch back to Hold: Hold Time controls re-enable.
    clickScrolledTag(SettingsTestTags.TIMER_START_MODE_HOLD)
    composeTestRule.waitForTagSelected(SettingsTestTags.TIMER_START_MODE_HOLD)
    assertHoldControlsEnabled(holdPrefix, enabled = true)

    // Select 0.3s preset chip, then step up to 0.4s.
    clickScrolledTag("${holdPrefix}_preset_300")
    composeTestRule.waitForTagText("${holdPrefix}_value", "0.3s")
    clickScrolledTag("${holdPrefix}_increase")
    composeTestRule.waitForTagText("${holdPrefix}_value", "0.4s")

    // Layout -> Minimal, Rotation -> 90°, Decimals -> 2.
    clickScrolledTag(SettingsTestTags.TIMER_LAYOUT_MINIMAL)
    clickScrolledTag(SettingsTestTags.TIMER_ROTATION_90)
    clickScrolledTag(SettingsTestTags.timerDecimalsTag(2))

    // Toggle Show While Running, Keep Screen On, and Haptics.
    clickScrolledTag(SettingsTestTags.TIMER_SHOW_WHILE_RUNNING)
    clickScrolledTag(SettingsTestTags.TIMER_KEEP_SCREEN_ON)
    clickScrolledTag(SettingsTestTags.TIMER_HAPTICS_ENABLED)

    // Verify DataStore persistence.
    composeTestRule.waitUntilCondition {
      runBlocking { composeTestRule.settingsRepository.settings.first() }
        .hasCustomizedTimerSettings()
    }

    // Reset to Defaults inside Advanced subpage restores defaults in DataStore.
    composeTestRule.navigateSettingsBack()
    composeTestRule.openSettingsSubpage(SettingsTestTags.HUB_ADVANCED)
    composeTestRule.waitForTagDisplayed(SettingsTestTags.RESET_DEFAULTS_BUTTON)
    clickScrolledTag(SettingsTestTags.RESET_DEFAULTS_BUTTON)
    composeTestRule.waitUntilCondition {
      runBlocking { composeTestRule.settingsRepository.settings.first() }.hasDefaultTimerSettings()
    }

    // Undo restores all customized Timer settings.
    composeTestRule.waitUntilNode { composeTestRule.onNodeWithText(undoLabel).assertIsDisplayed() }
    composeTestRule.onNodeWithText(undoLabel).performClick()
    composeTestRule.waitUntilCondition {
      runBlocking { composeTestRule.settingsRepository.settings.first() }
        .hasCustomizedTimerSettings()
    }
  }

  @Test
  fun instantMinimalSolveFlowAndCopyButtonDoesNotRestartTimer() {
    val clipboardManager = activity.getSystemService(ClipboardManager::class.java).shouldNotBeNull()
    val settingsCd = activity.getString(R.string.settings)
    val runningCd = activity.getString(R.string.timer_status_running)
    val stoppedCd = activity.getString(R.string.timer_status_stopped)
    val copiedCd = activity.getString(R.string.timer_copied_cd)

    composeTestRule.openMinimalTimerTab(startMode = TimerStartMode.INSTANT)
    try {
      // Pause auto-advance while the timer runs so continuous withFrameNanos ticks do not stall
      // idling checks.
      composeTestRule.mainClock.autoAdvance = false

      composeTestRule.tapMinimalSurface()
      composeTestRule.waitForTimerStatus(runningCd)
      composeTestRule.waitUntilNode {
        composeTestRule.onNodeWithTag(TimerTestTags.FULLSCREEN_BUTTON).assertIsNotEnabled()
        composeTestRule.onNodeWithContentDescription(settingsCd).assertIsNotEnabled()
      }

      SystemClock.sleep(150L)
      composeTestRule.mainClock.advanceTimeByFrame()

      composeTestRule.tapMinimalSurface()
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
      composeTestRule.waitForTimerStatus(armedCd)

      // Lift one finger -> Running.
      composeTestRule.onNodeWithTag(TimerTestTags.ROOT).performTouchInput { up(0) }
      composeTestRule.waitForTimerStatus(runningCd)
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
  fun nonZeroHoldTimeAbortsEarlyReleaseAndPreservesPriorState() {
    val idleCd = activity.getString(R.string.timer_status_idle)
    val holdingCd = activity.getString(R.string.timer_status_holding)
    val armedCd = activity.getString(R.string.timer_status_armed)
    val runningCd = activity.getString(R.string.timer_status_running)
    val stoppedCd = activity.getString(R.string.timer_status_stopped)

    composeTestRule.openMinimalTimerTab(
      startMode = TimerStartMode.HOLD,
      holdTimeMillis = AppSettings.DEFAULT_TIMER_HOLD_TIME_MILLIS,
    )

    composeTestRule.mainClock.autoAdvance = false
    val stoppedTime: String
    try {
      // Early release (< 800ms) from IDLE aborts without starting.
      pressMinimalSurface()
      composeTestRule.waitForTimerStatus(holdingCd)
      releaseMinimalSurface()
      composeTestRule.waitForTimerStatus(idleCd)
      SystemClock.sleep(850L)
      composeTestRule.mainClock.advanceTimeByFrame()
      composeTestRule.onNodeWithTag(TimerTestTags.LEDS).assertTimerStatus(idleCd)
      readDigitsText() shouldBe "0.000"

      // Holding >= 800ms arms (ARMED), releasing starts (RUNNING), tapping stops (STOPPED).
      pressMinimalSurface()
      composeTestRule.waitForTimerStatus(holdingCd)
      composeTestRule.waitForTimerStatus(armedCd)
      releaseMinimalSurface()
      composeTestRule.waitForTimerStatus(runningCd)

      SystemClock.sleep(150L)
      composeTestRule.mainClock.advanceTimeByFrame()

      composeTestRule.tapMinimalSurface()
      composeTestRule.waitForTimerStatus(stoppedCd)
      stoppedTime = readDigitsText()
      stoppedTime shouldNotBe "0.000"

      // Early release (< 800ms) from STOPPED (after cooldown) preserves STOPPED state and time.
      SystemClock.sleep(350L)
      pressMinimalSurface()
      composeTestRule.waitForTimerStatus(holdingCd)
      releaseMinimalSurface()
      composeTestRule.waitForTimerStatus(stoppedCd)
      readDigitsText() shouldBe stoppedTime
    } finally {
      composeTestRule.mainClock.autoAdvance = true
    }
  }

  @Test
  fun showWhileRunningOffWithTwoDecimalsMasksDigitsUntilStopped() {
    val runningCd = activity.getString(R.string.timer_status_running)
    val stoppedCd = activity.getString(R.string.timer_status_stopped)

    composeTestRule.openMinimalTimerTab(
      startMode = TimerStartMode.INSTANT,
      showWhileRunning = false,
      decimals = 2,
    )
    composeTestRule.waitForTagText(TimerTestTags.DIGITS, "0.00")

    composeTestRule.mainClock.autoAdvance = false
    try {
      composeTestRule.tapMinimalSurface()
      composeTestRule.waitUntilNode {
        composeTestRule.onNodeWithTag(TimerTestTags.LEDS).assertTimerStatus(runningCd)
        composeTestRule.onNodeWithTag(TimerTestTags.HIDDEN_STOPWATCH).assertIsDisplayed()
        composeTestRule.onNodeWithTag(TimerTestTags.DIGITS).assertDoesNotExist()
      }

      SystemClock.sleep(150L)
      composeTestRule.mainClock.advanceTimeByFrame()

      composeTestRule.tapMinimalSurface()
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

  private fun assertHoldControlsEnabled(holdPrefix: String, enabled: Boolean) {
    for (suffix in listOf("decrease", "increase", "preset_300")) {
      val node = composeTestRule.onNodeWithTag("${holdPrefix}_$suffix").performScrollTo()
      if (enabled) node.assertIsEnabled() else node.assertIsNotEnabled()
    }
  }

  private fun readDigitsText(): String = composeTestRule.readNodeText(TimerTestTags.DIGITS)

  private fun clickScrolledTag(testTag: String) {
    composeTestRule.onNodeWithTag(testTag).performScrollTo().performClick()
  }

  private fun pressMinimalSurface() {
    composeTestRule.onNodeWithTag(TimerTestTags.MINIMAL_SURFACE).performTouchInput {
      down(Offset(width * 0.2f, height * 0.2f))
    }
  }

  private fun releaseMinimalSurface() {
    composeTestRule.onNodeWithTag(TimerTestTags.MINIMAL_SURFACE).performTouchInput { up() }
  }

  private fun AppSettings.hasCustomizedTimerSettings(): Boolean =
    timerStartMode == TimerStartMode.HOLD &&
      timerHoldTimeMillis == 400 &&
      timerLayout == TimerLayout.MINIMAL &&
      timerRotation == TimerRotation.DEG_90 &&
      timerDecimals == 2 &&
      !timerShowWhileRunning &&
      !timerKeepScreenOn &&
      !timerHapticsEnabled

  private fun AppSettings.hasDefaultTimerSettings(): Boolean =
    timerStartMode == TimerStartMode.HOLD &&
      timerHoldTimeMillis == AppSettings.DEFAULT_TIMER_HOLD_TIME_MILLIS &&
      timerLayout == TimerLayout.PADS &&
      timerRotation == TimerRotation.DEG_0 &&
      timerDecimals == AppSettings.DEFAULT_TIMER_DECIMALS &&
      timerShowWhileRunning &&
      timerKeepScreenOn &&
      timerHapticsEnabled
}

internal fun SemanticsNodeInteraction.assertTimerStatus(status: String): SemanticsNodeInteraction =
  assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, status))

internal fun AndroidComposeTestRule<*, MainActivity>.waitForTimerStatus(status: String) {
  waitUntilNode { onNodeWithTag(TimerTestTags.LEDS).assertTimerStatus(status) }
}
