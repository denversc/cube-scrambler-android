package com.cubescrambler.app

import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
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
import com.cubescrambler.app.testing.clickBottomTab
import com.cubescrambler.app.testing.openSettingsHub
import com.cubescrambler.app.testing.openTimerTab
import com.cubescrambler.app.testing.resetSettingsForTest
import com.cubescrambler.app.testing.settingsRepository
import com.cubescrambler.app.testing.tearDownSettingsAndClock
import com.cubescrambler.app.testing.unclippedBoundsInRootPx
import com.cubescrambler.app.testing.waitForTagDisplayed
import com.cubescrambler.app.testing.waitUntilCondition
import com.cubescrambler.app.testing.waitUntilNode
import com.cubescrambler.app.ui.scrambler.ScramblerTestTags
import com.cubescrambler.app.ui.settings.SettingsTestTags
import com.cubescrambler.app.ui.timer.TimerTestTags
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.comparables.shouldBeLessThanOrEqualTo
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TimerWindowAndRotationUiTest {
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

    composeTestRule.openMinimalTimerTab(startMode = TimerStartMode.INSTANT)
    composeTestRule.onNodeWithTag(TimerTestTags.FULLSCREEN_BUTTON).performClick()
    composeTestRule.waitForTagDisplayed(TimerTestTags.EXIT_FULLSCREEN_BUTTON)

    // While running in fullscreen, Exit Fullscreen button is omitted from composition.
    composeTestRule.mainClock.autoAdvance = false
    try {
      composeTestRule.tapMinimalSurface()
      composeTestRule.waitUntilNode {
        composeTestRule.onNodeWithTag(TimerTestTags.LEDS).assertTimerStatus(runningCd)
        composeTestRule.onNodeWithTag(TimerTestTags.EXIT_FULLSCREEN_BUTTON).assertDoesNotExist()
      }

      composeTestRule.tapMinimalSurface()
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
  fun softwareRotation90RendersPadsAndDigitsInsideScreenBounds() {
    assertSoftwareRotationRendersInBounds(TimerRotation.DEG_90) { left, right, tolerancePx ->
      // At 90° clockwise rotation, the wide deck rotates so LEFT sits above RIGHT.
      left.bottom shouldBeLessThanOrEqualTo right.top + tolerancePx
    }
  }

  @Test
  fun softwareRotation180RendersPadsAndDigitsInsideScreenBounds() {
    assertSoftwareRotationRendersInBounds(TimerRotation.DEG_180) { left, right, tolerancePx ->
      // At 180° rotation, LEFT swaps to the right of RIGHT.
      left.left shouldBeGreaterThanOrEqualTo right.right - tolerancePx
    }
  }

  @Test
  fun softwareRotation270RendersPadsAndDigitsInsideScreenBounds() {
    assertSoftwareRotationRendersInBounds(TimerRotation.DEG_270) { left, right, tolerancePx ->
      // At 270° clockwise rotation, the wide deck rotates so LEFT sits below RIGHT.
      left.top shouldBeGreaterThanOrEqualTo right.bottom - tolerancePx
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

  private fun assertSoftwareRotationRendersInBounds(
    rotation: TimerRotation,
    assertPadOrder: (left: Rect, right: Rect, tolerancePx: Float) -> Unit,
  ) {
    runBlocking { composeTestRule.settingsRepository.setTimerRotation(rotation) }
    composeTestRule.waitUntilCondition {
      composeTestRule.appContainer.settings.value.timerRotation == rotation
    }

    composeTestRule.openTimerTab()
    val tolerancePx = with(composeTestRule.density) { BOUNDS_TOLERANCE.toPx() }
    composeTestRule.waitUntilNode {
      val leftBounds = composeTestRule.unclippedBoundsInRootPx(TimerTestTags.LEFT_PAD)
      val rightBounds = composeTestRule.unclippedBoundsInRootPx(TimerTestTags.RIGHT_PAD)
      assertPadOrder(leftBounds, rightBounds, tolerancePx)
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

  private companion object {
    val BOUNDS_TOLERANCE = 1.dp
  }
}

internal fun AndroidComposeTestRule<*, MainActivity>.openMinimalTimerTab(
  startMode: TimerStartMode = TimerStartMode.INSTANT,
  holdTimeMillis: Int = AppSettings.DEFAULT_TIMER_HOLD_TIME_MILLIS,
  showWhileRunning: Boolean = true,
  decimals: Int = AppSettings.DEFAULT_TIMER_DECIMALS,
) {
  runBlocking {
    settingsRepository.setTimerLayout(TimerLayout.MINIMAL)
    settingsRepository.setTimerStartMode(startMode)
    settingsRepository.setTimerHoldTimeMillis(holdTimeMillis)
    settingsRepository.setTimerShowWhileRunning(showWhileRunning)
    settingsRepository.setTimerDecimals(decimals)
  }
  waitUntilCondition {
    val current = appContainer.settings.value
    current.timerLayout == TimerLayout.MINIMAL &&
      current.timerStartMode == startMode &&
      current.timerHoldTimeMillis == holdTimeMillis &&
      current.timerShowWhileRunning == showWhileRunning &&
      current.timerDecimals == decimals
  }
  openTimerTab()
  waitForTagDisplayed(TimerTestTags.MINIMAL_SURFACE)
}

internal fun AndroidComposeTestRule<*, MainActivity>.tapMinimalSurface() {
  onNodeWithTag(TimerTestTags.MINIMAL_SURFACE).performTouchInput {
    val tapPoint = Offset(width * 0.2f, height * 0.2f)
    down(tapPoint)
    up()
  }
}
