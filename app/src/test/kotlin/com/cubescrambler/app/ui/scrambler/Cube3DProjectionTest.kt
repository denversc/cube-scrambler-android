package com.cubescrambler.app.ui.scrambler

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.floats.shouldBeGreaterThanOrEqual
import io.kotest.matchers.floats.shouldBeLessThan
import io.kotest.matchers.shouldBe
import org.junit.Test

class Cube3DProjectionTest {
  @Test
  fun normalizeYawDegreesWrapsIntoHalfOpenRange() {
    normalizeYawDegrees(0f) shouldBe 0f
    normalizeYawDegrees(-0f) shouldBe 0f
    normalizeYawDegrees(180f) shouldBe 180f
    normalizeYawDegrees(-180f) shouldBe 180f
    normalizeYawDegrees(360f) shouldBe 0f
    normalizeYawDegrees(-360f) shouldBe 0f
    normalizeYawDegrees(350f) shouldBe (-10f plusOrMinus 1e-4f)
    normalizeYawDegrees(-350f) shouldBe (10f plusOrMinus 1e-4f)
    normalizeYawDegrees(181f) shouldBe (-179f plusOrMinus 1e-4f)
    normalizeYawDegrees(-181f) shouldBe (179f plusOrMinus 1e-4f)
    normalizeYawDegrees(730f) shouldBe (10f plusOrMinus 1e-4f)
  }

  @Test
  fun clampPitchDegreesLimitsToNinetyDegrees() {
    clampPitchDegrees(0f) shouldBe 0f
    clampPitchDegrees(45f) shouldBe 45f
    clampPitchDegrees(-45f) shouldBe -45f
    clampPitchDegrees(120f) shouldBe 90f
    clampPitchDegrees(-120f) shouldBe -90f
  }

  @Test
  fun isCube3DRotatedIgnoresFullTurnsAndTinyEpsilon() {
    isCube3DRotated(0f, 0f).shouldBeFalse()
    isCube3DRotated(360f, 0f).shouldBeFalse()
    isCube3DRotated(-720f, 0.2f).shouldBeFalse()
    isCube3DRotated(0.4f, -0.4f).shouldBeFalse()
    isCube3DRotated(1f, 0f).shouldBeTrue()
    isCube3DRotated(0f, -1f).shouldBeTrue()
    isCube3DRotated(359f, 0f).shouldBeTrue()
  }

  @Test
  fun calculateCube3DCanvasSizeMatchesBaseAndClampsToBounds() {
    calculateCube3DCanvasSize(
      availableWidth = 300.dp,
      availableHeight = Dp.Unspecified,
      reservedHeaderHeight = 0.dp,
    ) shouldBe 300.dp
    calculateCube3DCanvasSize(
      availableWidth = 700.dp,
      availableHeight = Dp.Unspecified,
      reservedHeaderHeight = 0.dp,
    ) shouldBe 520.dp
    calculateCube3DCanvasSize(
      availableWidth = 0.dp,
      availableHeight = Dp.Unspecified,
      reservedHeaderHeight = 0.dp,
    ) shouldBe 260.dp
    calculateCube3DCanvasSize(
      availableWidth = 300.dp,
      availableHeight = 200.dp,
      reservedHeaderHeight = 40.dp,
    ) shouldBe 160.dp
    calculateCube3DCanvasSize(
      availableWidth = 300.dp,
      availableHeight = 100.dp,
      reservedHeaderHeight = 40.dp,
    ) shouldBe 80.dp
    calculateCube3DCanvasSize(
      availableWidth = 60.dp,
      availableHeight = Dp.Unspecified,
      reservedHeaderHeight = 0.dp,
    ) shouldBe 60.dp
  }

  @Test
  fun angleStateNormalizesYawClampsPitchAndResets() {
    val state = Cube3DAngleState(initialYawDegrees = 370f, initialPitchDegrees = 120f)
    state.yawDegrees shouldBe (10f plusOrMinus 1e-4f)
    state.pitchDegrees shouldBe 90f

    state.update(yawDegrees = -190f, pitchDegrees = -105f)
    state.yawDegrees shouldBe (170f plusOrMinus 1e-4f)
    state.pitchDegrees shouldBe -90f

    state.reset()
    state.yawDegrees shouldBe 0f
    state.pitchDegrees shouldBe 0f
  }

  @Test
  fun circularAndSquareOverlayClearanceDetectOverlapAccurately() {
    // Small phone (360x640dp): 300dp inner card width, ~131dp 3D cube and ~123dp Face square.
    hasCircularOverlayClearance(
        availableWidth = 300.dp,
        canvasDiameter = 131.dp,
        hintWidth = 74.dp,
        hintHeight = 16.dp,
      )
      .shouldBeTrue()
    hasSquareOverlayClearance(availableWidth = 300.dp, canvasSize = 123.dp, hintWidth = 79.dp)
      .shouldBeTrue()

    // Tall phone or bumped font scale falls back to stacked when hint text would touch the cube.
    hasCircularOverlayClearance(
        availableWidth = 300.dp,
        canvasDiameter = 260.dp,
        hintWidth = 110.dp,
        hintHeight = 24.dp,
      )
      .shouldBeFalse()
    hasSquareOverlayClearance(availableWidth = 351.dp, canvasSize = 208.dp, hintWidth = 79.dp)
      .shouldBeFalse()
    hasCircularOverlayClearance(
        availableWidth = 300.dp,
        canvasDiameter = 131.dp,
        hintWidth = 74.dp,
        hintHeight = 16.dp,
        resetButtonSize = 100.dp,
      )
      .shouldBeFalse()
  }

  @Test
  fun calculateCube3DCanvasSizeRespectsZeroReservedHeaderHeight() {
    calculateCube3DCanvasSize(
      availableWidth = 300.dp,
      availableHeight = 131.dp,
      reservedHeaderHeight = 0.dp,
    ) shouldBe 131.dp
  }

  @Test
  fun clampAndDetectCube3DZoomRespectsBoundsAndNonFiniteValues() {
    clampCubeViewZoom(Float.NaN) shouldBe CUBE_VIEW_DEFAULT_ZOOM
    clampCubeViewZoom(Float.POSITIVE_INFINITY) shouldBe CUBE_VIEW_DEFAULT_ZOOM
    clampCubeViewZoom(CUBE_VIEW_MIN_ZOOM - 0.1f) shouldBe CUBE_VIEW_MIN_ZOOM
    clampCubeViewZoom(1.0f) shouldBe 1.0f
    clampCubeViewZoom(CUBE_VIEW_MAX_ZOOM + 5.0f) shouldBe CUBE_VIEW_MAX_ZOOM

    isCube3DZoomed(1.0f).shouldBeFalse()
    isCube3DZoomed(1.005f).shouldBeFalse()
    isCube3DZoomed(1.1f).shouldBeTrue()
    isCube3DZoomed(0.8f).shouldBeTrue()
  }

  @Test
  fun cameraParamsBlendPullInWhilePreservingCenterMagnification() {
    val size = 300f
    val base = calculateCube3DCameraParams(zoom = 1.0f, canvasSizePx = size)
    base.cameraDistance shouldBe (CUBE_3D_CAMERA_DISTANCE plusOrMinus 1e-4f)
    base.focalLengthPx shouldBe (calculateCube3DFocalLength(size) plusOrMinus 1e-4f)

    val baseCenterScale = base.focalLengthPx / base.cameraDistance
    val mid = calculateCube3DCameraParams(zoom = 2.5f, canvasSizePx = size)
    val max = calculateCube3DCameraParams(zoom = CUBE_VIEW_MAX_ZOOM, canvasSizePx = size)
    val out = calculateCube3DCameraParams(zoom = CUBE_VIEW_MIN_ZOOM, canvasSizePx = size)

    // Camera stays at 5.0 when zooming out, and pulls in smoothly from 5.0 -> 3.2 when zooming in.
    out.cameraDistance shouldBe (CUBE_3D_CAMERA_DISTANCE plusOrMinus 1e-4f)
    mid.cameraDistance shouldBeLessThan base.cameraDistance
    max.cameraDistance shouldBe (CUBE_3D_MIN_ZOOM_CAMERA_DISTANCE plusOrMinus 1e-4f)
    // Always safely outside the cube's circumscribed sphere (sqrt(3) ~ 1.732) plus near plane
    // (0.5).
    max.cameraDistance shouldBeGreaterThanOrEqual (kotlin.math.sqrt(3f) + 0.5f)

    // Exact magnification at z = 0 matches zoom factor across the full range.
    (out.focalLengthPx / out.cameraDistance) shouldBe
      ((baseCenterScale * CUBE_VIEW_MIN_ZOOM) plusOrMinus 1e-3f)
    (mid.focalLengthPx / mid.cameraDistance) shouldBe ((baseCenterScale * 2.5f) plusOrMinus 1e-3f)
    (max.focalLengthPx / max.cameraDistance) shouldBe
      ((baseCenterScale * CUBE_VIEW_MAX_ZOOM) plusOrMinus 1e-3f)
  }

  @Test
  fun defaultTiltedPoseRevealsTopPeekAndResetsOrientationAndZoom() {
    isCube3DRotated(
        yawDegrees = CUBE_3D_DEFAULT_YAW_DEGREES,
        pitchDegrees = CUBE_3D_DEFAULT_PITCH_DEGREES,
        homeYawDegrees = CUBE_3D_DEFAULT_YAW_DEGREES,
        homePitchDegrees = CUBE_3D_DEFAULT_PITCH_DEGREES,
      )
      .shouldBeFalse()
    isCube3DRotated(
        yawDegrees = 0f,
        pitchDegrees = 0f,
        homeYawDegrees = CUBE_3D_DEFAULT_YAW_DEGREES,
        homePitchDegrees = CUBE_3D_DEFAULT_PITCH_DEGREES,
      )
      .shouldBeTrue()

    val state =
      Cube3DAngleState(
        initialYawDegrees = 40f,
        initialPitchDegrees = -20f,
        defaultYawDegrees = CUBE_3D_DEFAULT_YAW_DEGREES,
        defaultPitchDegrees = CUBE_3D_DEFAULT_PITCH_DEGREES,
        initialZoom = 2.5f,
        defaultZoom = CUBE_VIEW_DEFAULT_ZOOM,
      )
    state.zoom shouldBe (2.5f plusOrMinus 1e-4f)
    state.reset()
    state.yawDegrees shouldBe (CUBE_3D_DEFAULT_YAW_DEGREES plusOrMinus 1e-4f)
    state.pitchDegrees shouldBe (CUBE_3D_DEFAULT_PITCH_DEGREES plusOrMinus 1e-4f)
    state.zoom shouldBe (CUBE_VIEW_DEFAULT_ZOOM plusOrMinus 1e-4f)
  }
}
