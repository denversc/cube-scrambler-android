package com.cubescrambler.app

import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.data.TimerLayout
import com.cubescrambler.app.data.TimerRotation
import com.cubescrambler.app.data.TimerStartMode
import com.cubescrambler.app.testing.appContainer
import com.cubescrambler.app.testing.assertContainedIn
import com.cubescrambler.app.testing.clickBottomTab
import com.cubescrambler.app.testing.navigateSettingsBack
import com.cubescrambler.app.testing.openSettingsHub
import com.cubescrambler.app.testing.openSettingsSubpage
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
  fun fullScreenSettingHidesBarsOnTabsAndRestoresInSettings() {
    composeTestRule.waitForTagDisplayed(ScramblerTestTags.GENERATE_BUTTON)
    composeTestRule.waitUntilCondition { !areSystemBarsVisible() }

    composeTestRule.openTimerTab()
    composeTestRule.waitUntilCondition { !areSystemBarsVisible() }

    composeTestRule.openSettingsHub()
    composeTestRule.waitUntilCondition { areSystemBarsVisible() }

    composeTestRule.openSettingsSubpage(SettingsTestTags.HUB_APPEARANCE)
    composeTestRule.waitForTagDisplayed(SettingsTestTags.FULL_SCREEN_ENABLED)
    composeTestRule
      .onNodeWithTag(SettingsTestTags.FULL_SCREEN_ENABLED)
      .performScrollTo()
      .assertIsDisplayed()
      .assertIsOn()
      .performClick()
    composeTestRule.waitUntilCondition { !composeTestRule.appContainer.fullScreenEnabled.value }
    composeTestRule.onNodeWithTag(SettingsTestTags.FULL_SCREEN_ENABLED).assertIsOff()

    composeTestRule.navigateSettingsBack()
    Espresso.pressBack()
    composeTestRule.waitForTagDisplayed(TimerTestTags.ROOT)
    composeTestRule.waitUntilCondition { areSystemBarsVisible() }
  }

  @Test
  fun systemBackReturnsFromSettingsToTimer() {
    composeTestRule.openTimerTab()
    composeTestRule.openSettingsHub()
    composeTestRule.waitUntilNode {
      composeTestRule.onNodeWithTag(TimerTestTags.ROOT).assertDoesNotExist()
    }

    Espresso.pressBack()
    composeTestRule.waitUntilNode {
      composeTestRule.onNodeWithTag(TimerTestTags.ROOT).assertIsDisplayed()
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

  private fun areSystemBarsVisible(): Boolean = composeTestRule.runOnUiThread {
    val insets = ViewCompat.getRootWindowInsets(activity.window.decorView) ?: return@runOnUiThread true
    insets.isVisible(WindowInsetsCompat.Type.systemBars())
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
