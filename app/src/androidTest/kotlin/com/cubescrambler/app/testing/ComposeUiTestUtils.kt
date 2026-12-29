package com.cubescrambler.app.testing

import android.content.ClipboardManager
import android.os.SystemClock
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import com.cubescrambler.app.ui.scrambler.CubeStickerCodesKey
import com.cubescrambler.app.ui.scrambler.ScramblerTestTags
import com.cubescrambler.app.ui.theme.CubeScramblerTheme
import com.cubescrambler.app.ui.theme.ThemeMode
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.comparables.shouldBeLessThanOrEqualTo

const val DEFAULT_UI_TIMEOUT_MILLIS: Long = 5_000L

/**
 * Waits up to [timeoutMillis] until [predicate] returns `true`. When `mainClock.autoAdvance` is
 * paused (for example during active `withFrameNanos` timer ticks), manually steps the test clock by
 * one frame per poll iteration so Compose state continues advancing without stalling idling checks.
 */
fun ComposeTestRule.waitUntilCondition(
  timeoutMillis: Long = DEFAULT_UI_TIMEOUT_MILLIS,
  predicate: () -> Boolean,
) {
  if (mainClock.autoAdvance) {
    waitUntil(timeoutMillis = timeoutMillis, condition = predicate)
  } else {
    val deadline = SystemClock.uptimeMillis() + timeoutMillis
    while (!predicate()) {
      if (SystemClock.uptimeMillis() >= deadline) {
        throw AssertionError("Condition not met within ${timeoutMillis}ms")
      }
      mainClock.advanceTimeByFrame()
      SystemClock.sleep(16L)
    }
  }
}

/**
 * Repeatedly evaluates [assertion] until it succeeds without throwing or [timeoutMillis] expires.
 */
fun ComposeTestRule.waitUntilNode(
  timeoutMillis: Long = DEFAULT_UI_TIMEOUT_MILLIS,
  assertion: () -> Unit,
) {
  waitUntilCondition(timeoutMillis = timeoutMillis) {
    runCatching {
        assertion()
        true
      }
      .getOrDefault(false)
  }
}

fun ComposeTestRule.waitForTagDisplayed(
  testTag: String,
  timeoutMillis: Long = DEFAULT_UI_TIMEOUT_MILLIS,
) {
  waitUntilNode(timeoutMillis = timeoutMillis) { onNodeWithTag(testTag).assertIsDisplayed() }
}

fun ComposeTestRule.waitForTagSelected(
  testTag: String,
  timeoutMillis: Long = DEFAULT_UI_TIMEOUT_MILLIS,
) {
  waitUntilNode(timeoutMillis = timeoutMillis) { onNodeWithTag(testTag).assertIsSelected() }
}

fun ComposeTestRule.waitForTagText(
  testTag: String,
  expected: String,
  timeoutMillis: Long = DEFAULT_UI_TIMEOUT_MILLIS,
) {
  waitUntilNode(timeoutMillis = timeoutMillis) {
    onNodeWithTag(testTag).assertTextEquals(expected)
  }
}

fun ComposeTestRule.readNodeText(testTag: String): String =
  onNodeWithTag(testTag).fetchSemanticsNode().config[SemanticsProperties.Text].joinToString(
    separator = "",
  ) {
    it.text
  }

fun ComposeTestRule.readCubeStickerCodes(testTag: String = ScramblerTestTags.CUBE_NET): String =
  onNodeWithTag(testTag).fetchSemanticsNode().config[CubeStickerCodesKey]

fun ComposeTestRule.readClipboardText(clipboardManager: ClipboardManager): String? = runOnUiThread {
  clipboardManager.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
}

fun ComposeTestRule.clearClipboard(clipboardManager: ClipboardManager) {
  runOnUiThread { clipboardManager.clearPrimaryClip() }
}

/**
 * Returns the unclipped bounding box of [testTag] in root coordinates via `localBoundingBoxOf`,
 * preserving graphics-layer rotation matrices (such as 90°/180°/270° `RotatedDeckContainer`
 * layers).
 */
fun ComposeTestRule.unclippedBoundsInRootPx(testTag: String): Rect {
  val coordinates = onNodeWithTag(testTag).fetchSemanticsNode().layoutInfo.coordinates
  return coordinates.findRootCoordinates().localBoundingBoxOf(coordinates, clipBounds = false)
}

fun Rect.assertContainedIn(container: Rect, tolerancePx: Float) {
  left shouldBeGreaterThanOrEqualTo container.left - tolerancePx
  top shouldBeGreaterThanOrEqualTo container.top - tolerancePx
  right shouldBeLessThanOrEqualTo container.right + tolerancePx
  bottom shouldBeLessThanOrEqualTo container.bottom + tolerancePx
}

/**
 * Renders [content] inside a deterministic `fontScale = 1f` + [CubeScramblerTheme] viewport of
 * [width] (and optional fixed [height]), wrapped in scrollable outer containers so wide or
 * landscape dimensions are never clamped by smaller device screens.
 */
fun ComposeContentTestRule.setFixedViewportContent(
  width: Dp,
  height: Dp? = null,
  containerTag: String? = null,
  themeMode: ThemeMode = ThemeMode.LIGHT,
  content: @Composable () -> Unit,
) {
  setContent {
    val baseDensity = LocalDensity.current
    CompositionLocalProvider(
      LocalDensity provides Density(density = baseDensity.density, fontScale = 1f),
    ) {
      CubeScramblerTheme(themeMode = themeMode) {
        val outerModifier =
          Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).let { modifier ->
            if (height != null) modifier.verticalScroll(rememberScrollState()) else modifier
          }
        val innerModifier =
          (if (height != null) {
              Modifier.size(width = width, height = height)
            } else {
              Modifier.width(width).fillMaxHeight()
            })
            .let { modifier ->
              if (containerTag != null) modifier.testTag(containerTag) else modifier
            }
        Box(modifier = outerModifier) { Box(modifier = innerModifier) { content() } }
      }
    }
  }
  waitForIdle()
}
