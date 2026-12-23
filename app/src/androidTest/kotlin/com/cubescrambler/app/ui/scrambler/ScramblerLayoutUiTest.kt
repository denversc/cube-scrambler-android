package com.cubescrambler.app.ui.scrambler

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cubescrambler.app.ui.theme.CubeScramblerTheme
import com.cubescrambler.app.ui.theme.ThemeMode
import com.cubescrambler.cube.CubeState
import com.cubescrambler.cube.Move
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.comparables.shouldBeLessThanOrEqualTo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScramblerLayoutUiTest {
  @get:Rule val composeTestRule = createComposeRule()

  private val sampleMoves =
    requireNotNull(
      Move.parseMovesOrNull(
        "R U R' U' F2 D L' B2 U2 R2 F' D2 B U L2 R' D' F U' B' L U2 R D' F2",
      ),
    )

  @Test
  fun wideLandscapeRendersTwoPaneLayoutWithoutClippingOrOverlap() {
    setScramblerContent(viewportWidth = 640.dp, viewportHeight = 360.dp)

    val container = boundsOf(CONTAINER_TAG)
    val scrambleCard = boundsOf(ScramblerTestTags.SCRAMBLE_CARD)
    val scrambleText = boundsOf(ScramblerTestTags.SCRAMBLE_TEXT)
    val copyButton = boundsOf(ScramblerTestTags.COPY_BUTTON)
    val generateButton = boundsOf(ScramblerTestTags.GENERATE_BUTTON)
    val cubeNetCard = boundsOf(ScramblerTestTags.CUBE_NET_CARD)
    val cubeNet = boundsOf(ScramblerTestTags.CUBE_NET)

    // Two-pane layout: scramble card & generate button sit to the left of the cube net card.
    scrambleCard.right shouldBeLessThanOrEqualTo cubeNetCard.left + TOLERANCE
    generateButton.right shouldBeLessThanOrEqualTo cubeNetCard.left + TOLERANCE
    scrambleCard.bottom shouldBeLessThanOrEqualTo generateButton.top + TOLERANCE

    // No clipping outside the landscape viewport or enclosing cards.
    scrambleCard.assertContainedIn(container)
    scrambleText.assertContainedIn(scrambleCard)
    copyButton.assertContainedIn(scrambleCard)
    generateButton.assertContainedIn(container)
    cubeNetCard.assertContainedIn(container)
    cubeNet.assertContainedIn(cubeNetCard)
  }

  @Test
  fun compactLandscapeRendersTwoPaneLayoutWithScrollableLeftPaneAndNoOverlap() {
    setScramblerContent(viewportWidth = 640.dp, viewportHeight = 240.dp)

    val container = boundsOf(CONTAINER_TAG)
    val scrambleCard = boundsOf(ScramblerTestTags.SCRAMBLE_CARD)
    val scrambleText = boundsOf(ScramblerTestTags.SCRAMBLE_TEXT)
    val copyButton = boundsOf(ScramblerTestTags.COPY_BUTTON)
    val generateButtonInitial = boundsOf(ScramblerTestTags.GENERATE_BUTTON)
    val cubeNetCard = boundsOf(ScramblerTestTags.CUBE_NET_CARD)
    val cubeNet = boundsOf(ScramblerTestTags.CUBE_NET)

    // Two-pane layout without horizontal overlap; cube net scales to fit compact height.
    scrambleCard.right shouldBeLessThanOrEqualTo cubeNetCard.left + TOLERANCE
    generateButtonInitial.right shouldBeLessThanOrEqualTo cubeNetCard.left + TOLERANCE
    scrambleCard.bottom shouldBeLessThanOrEqualTo generateButtonInitial.top + TOLERANCE

    scrambleCard.assertContainedHorizontallyIn(container)
    scrambleText.assertContainedIn(scrambleCard)
    copyButton.assertContainedIn(scrambleCard)
    generateButtonInitial.assertContainedHorizontallyIn(container)
    cubeNetCard.assertContainedIn(container)
    cubeNet.assertContainedIn(cubeNetCard)

    // Scrolling the compact left pane brings the Generate button cleanly into the viewport.
    composeTestRule.onNodeWithTag(ScramblerTestTags.GENERATE_BUTTON).performScrollTo()
    val containerAfterScroll = boundsOf(CONTAINER_TAG)
    val generateButtonAfterScroll = boundsOf(ScramblerTestTags.GENERATE_BUTTON)
    generateButtonAfterScroll.assertContainedIn(containerAfterScroll)
  }

  private fun setScramblerContent(viewportWidth: Dp, viewportHeight: Dp) {
    composeTestRule.setContent {
      val baseDensity = LocalDensity.current
      CompositionLocalProvider(
        LocalDensity provides Density(density = baseDensity.density, fontScale = 1f),
      ) {
        CubeScramblerTheme(themeMode = ThemeMode.LIGHT) {
          // Wrap in scrollable containers so fixed landscape dimensions are never clamped on
          // smaller portrait phone screens.
          Box(
            modifier =
              Modifier.fillMaxSize()
                .horizontalScroll(rememberScrollState())
                .verticalScroll(rememberScrollState()),
          ) {
            Box(
              modifier =
                Modifier.size(width = viewportWidth, height = viewportHeight)
                  .testTag(CONTAINER_TAG),
            ) {
              ScramblerScreenContent(
                uiState =
                  ScramblerUiState(
                    isLoaded = true,
                    moves = sampleMoves,
                    cubeState = CubeState.solved().apply(sampleMoves),
                  ),
                isDarkTheme = false,
                onGenerateNewScramble = {},
              )
            }
          }
        }
      }
    }
    composeTestRule.waitForIdle()
  }

  private fun boundsOf(testTag: String): DpRect =
    composeTestRule.onNodeWithTag(testTag).assertExists().getUnclippedBoundsInRoot()

  private fun DpRect.assertContainedIn(container: DpRect) {
    assertContainedHorizontallyIn(container)
    top shouldBeGreaterThanOrEqualTo container.top - TOLERANCE
    bottom shouldBeLessThanOrEqualTo container.bottom + TOLERANCE
  }

  private fun DpRect.assertContainedHorizontallyIn(container: DpRect) {
    left shouldBeGreaterThanOrEqualTo container.left - TOLERANCE
    right shouldBeLessThanOrEqualTo container.right + TOLERANCE
  }

  private companion object {
    const val CONTAINER_TAG = "scrambler_layout_test_container"
    val TOLERANCE = 1.dp
  }
}
