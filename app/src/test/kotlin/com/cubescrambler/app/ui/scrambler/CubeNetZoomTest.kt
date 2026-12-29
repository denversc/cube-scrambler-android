package com.cubescrambler.app.ui.scrambler

import androidx.compose.ui.geometry.Offset
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.shouldBe
import org.junit.Test

class CubeNetZoomTest {
  @Test
  fun clampCubeViewZoomEnforcesBoundsAndHandlesNonFinite() {
    clampCubeViewZoom(Float.NaN) shouldBe CUBE_VIEW_DEFAULT_ZOOM
    clampCubeViewZoom(Float.POSITIVE_INFINITY) shouldBe CUBE_VIEW_DEFAULT_ZOOM
    clampCubeViewZoom(Float.NEGATIVE_INFINITY) shouldBe CUBE_VIEW_DEFAULT_ZOOM
    clampCubeViewZoom(CUBE_VIEW_MIN_ZOOM - 0.1f) shouldBe CUBE_VIEW_MIN_ZOOM
    clampCubeViewZoom(0.5f) shouldBe 0.5f
    clampCubeViewZoom(CUBE_VIEW_DEFAULT_ZOOM) shouldBe CUBE_VIEW_DEFAULT_ZOOM
    clampCubeViewZoom(4.25f) shouldBe 4.25f
    clampCubeViewZoom(CUBE_VIEW_MAX_ZOOM + 5.0f) shouldBe CUBE_VIEW_MAX_ZOOM
  }

  @Test
  fun isCubeNetTransformedRespectsZoomAndPanEpsilons() {
    isCubeNetTransformed(CUBE_VIEW_DEFAULT_ZOOM, 0f, 0f).shouldBeFalse()
    isCubeNetTransformed(CUBE_VIEW_DEFAULT_ZOOM + CUBE_VIEW_ZOOM_EPSILON * 0.5f, 0.2f, -0.2f)
      .shouldBeFalse()
    isCubeNetTransformed(CUBE_VIEW_DEFAULT_ZOOM + 0.05f, 0f, 0f).shouldBeTrue()
    isCubeNetTransformed(CUBE_VIEW_MIN_ZOOM, 0f, 0f).shouldBeTrue()
    isCubeNetTransformed(CUBE_VIEW_DEFAULT_ZOOM, 1.0f, 0f).shouldBeTrue()
    isCubeNetTransformed(CUBE_VIEW_DEFAULT_ZOOM, 0f, -1.0f).shouldBeTrue()
  }

  @Test
  fun clampCubeNetPanCentersWhenNetFitsAndClampsToOverflowWhenZoomed() {
    clampCubeNetPan(
      pan = Offset(50f, -40f),
      netWidthPx = 300f,
      netHeightPx = 225f,
      viewportWidthPx = 300f,
      viewportHeightPx = 225f,
      zoom = 1.0f,
    ) shouldBe Offset.Zero

    clampCubeNetPan(
      pan = Offset(50f, -40f),
      netWidthPx = 300f,
      netHeightPx = 225f,
      viewportWidthPx = 300f,
      viewportHeightPx = 225f,
      zoom = 0.5f,
    ) shouldBe Offset.Zero

    // At 2x zoom: scaled = 600x450 inside 300x225 -> maxPan = (150, 112.5).
    val clamped =
      clampCubeNetPan(
        pan = Offset(250f, -200f),
        netWidthPx = 300f,
        netHeightPx = 225f,
        viewportWidthPx = 300f,
        viewportHeightPx = 225f,
        zoom = 2.0f,
      )
    clamped.x shouldBe (150f plusOrMinus 1e-4f)
    clamped.y shouldBe (-112.5f plusOrMinus 1e-4f)

    // Non-finite inputs safely reset to centered origin.
    clampCubeNetPan(
      pan = Offset(Float.NaN, 10f),
      netWidthPx = 300f,
      netHeightPx = 225f,
      viewportWidthPx = 300f,
      viewportHeightPx = 225f,
      zoom = 2.0f,
    ) shouldBe Offset.Zero
  }

  @Test
  fun computeFocalPointZoomPanKeepsPointUnderCentroidFixed() {
    val viewportW = 400f
    val viewportH = 300f
    val netW = 400f
    val netH = 300f
    val center = Offset(viewportW / 2f, viewportH / 2f)
    val centroid = center + Offset(60f, -30f)

    // Zoom from 1x -> 2x at off-center centroid with zero drag delta.
    val newPan =
      computeFocalPointZoomPan(
        currentPan = Offset.Zero,
        currentZoom = 1.0f,
        newZoom = 2.0f,
        centroid = centroid,
        panDelta = Offset.Zero,
        viewportWidthPx = viewportW,
        viewportHeightPx = viewportH,
        netWidthPx = netW,
        netHeightPx = netH,
      )

    // Point (60, -30) in unscaled net space should still map to centroid on screen.
    val mappedPoint = center + newPan + (centroid - center) * 2.0f
    mappedPoint.x shouldBe (centroid.x plusOrMinus 1e-3f)
    mappedPoint.y shouldBe (centroid.y plusOrMinus 1e-3f)
  }

  @Test
  fun computeFocalPointZoomPanAppliesPurePanAndClampsEdges() {
    val pan =
      computeFocalPointZoomPan(
        currentPan = Offset(20f, -10f),
        currentZoom = 2.0f,
        newZoom = 2.0f,
        centroid = Offset(200f, 150f),
        panDelta = Offset(30f, -25f),
        viewportWidthPx = 400f,
        viewportHeightPx = 300f,
        netWidthPx = 400f,
        netHeightPx = 300f,
      )
    pan.x shouldBe (50f plusOrMinus 1e-4f)
    pan.y shouldBe (-35f plusOrMinus 1e-4f)

    // Zooming back out below 1x recenters the net cleanly.
    computeFocalPointZoomPan(
      currentPan = pan,
      currentZoom = 2.0f,
      newZoom = 0.8f,
      centroid = Offset(350f, 250f),
      panDelta = Offset(100f, 100f),
      viewportWidthPx = 400f,
      viewportHeightPx = 300f,
      netWidthPx = 400f,
      netHeightPx = 300f,
    ) shouldBe Offset.Zero
  }

  @Test
  fun cubeNetZoomStateUpdatesClampsAndResets() {
    val state = CubeNetZoomState()
    state.zoom shouldBe CUBE_VIEW_DEFAULT_ZOOM
    state.panX shouldBe 0f
    state.panY shouldBe 0f

    state.update(zoom = 50f, panX = 120f, panY = -80f)
    state.zoom shouldBe CUBE_VIEW_MAX_ZOOM
    state.panX shouldBe 120f
    state.panY shouldBe -80f

    state.update(zoom = Float.NaN, panX = Float.POSITIVE_INFINITY, panY = -12f)
    state.zoom shouldBe CUBE_VIEW_DEFAULT_ZOOM
    state.panX shouldBe 0f
    state.panY shouldBe -12f

    state.reset()
    state.zoom shouldBe CUBE_VIEW_DEFAULT_ZOOM
    state.panX shouldBe 0f
    state.panY shouldBe 0f
  }
}
