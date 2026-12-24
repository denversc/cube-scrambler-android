package com.cubescrambler.app.ui.scrambler

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cubescrambler.cube.CubeColor
import com.cubescrambler.cube.CubeState
import com.cubescrambler.cube.Face
import com.cubescrambler.cube.Move
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.floats.shouldBeGreaterThanOrEqual
import io.kotest.matchers.floats.shouldBeLessThan
import io.kotest.matchers.floats.shouldBeLessThanOrEqual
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
  fun defaultFrontAngleShowsOnlyGreenFrontWithWhiteUp() {
    val solved = CubeState.solved()
    val faces =
      projectVisibleCubeFaces(solved, yawDegrees = 0f, pitchDegrees = 0f, canvasSizePx = 260f)

    faces shouldHaveSize 1
    faces.single().face shouldBe Face.FRONT
    faces.single().stickers.all { it.color == CubeColor.GREEN }.shouldBeTrue()

    // Tilting down slightly (grab drag down -> positive pitch) reveals WHITE UP above FRONT.
    val tilted =
      projectVisibleCubeFaces(solved, yawDegrees = 0f, pitchDegrees = 15f, canvasSizePx = 260f)
    tilted.map { it.face } shouldContainExactlyInAnyOrder listOf(Face.FRONT, Face.UP)
    val upFace = tilted.first { it.face == Face.UP }
    val frontFace = tilted.first { it.face == Face.FRONT }
    upFace.stickers.all { it.color == CubeColor.WHITE }.shouldBeTrue()
    upFace.frameCorners.map { it.y }.average().toFloat() shouldBeLessThan
      frontFace.frameCorners.map { it.y }.average().toFloat()
  }

  @Test
  fun orbitDirectionsMatchGrabManipulation() {
    val solved = CubeState.solved()

    // Positive yaw (drag right) brings LEFT (orange) to face the viewer.
    projectVisibleCubeFaces(solved, yawDegrees = 90f, pitchDegrees = 0f, canvasSizePx = 200f).map {
      it.face
    } shouldContainExactlyInAnyOrder listOf(Face.LEFT)

    // Negative yaw (drag left) brings RIGHT (red) to face the viewer.
    projectVisibleCubeFaces(solved, yawDegrees = -90f, pitchDegrees = 0f, canvasSizePx = 200f).map {
      it.face
    } shouldContainExactlyInAnyOrder listOf(Face.RIGHT)

    // 180° yaw brings BACK (blue) to face the viewer.
    projectVisibleCubeFaces(solved, yawDegrees = 180f, pitchDegrees = 0f, canvasSizePx = 200f).map {
      it.face
    } shouldContainExactlyInAnyOrder listOf(Face.BACK)

    // Positive pitch (drag down) brings UP (white) straight-on.
    projectVisibleCubeFaces(solved, yawDegrees = 0f, pitchDegrees = 90f, canvasSizePx = 200f).map {
      it.face
    } shouldContainExactlyInAnyOrder listOf(Face.UP)

    // Negative pitch (drag up) brings DOWN (yellow) straight-on.
    projectVisibleCubeFaces(solved, yawDegrees = 0f, pitchDegrees = -90f, canvasSizePx = 200f).map {
      it.face
    } shouldContainExactlyInAnyOrder listOf(Face.DOWN)
  }

  @Test
  fun allProjectedCornersStayInsideCanvasAcrossAllAngles() {
    val solved = CubeState.solved()
    val size = 260f
    val margin = 2f

    for (yaw in -180..180 step 15) {
      for (pitch in -90..90 step 15) {
        val faces =
          projectVisibleCubeFaces(
            cubeState = solved,
            yawDegrees = yaw.toFloat(),
            pitchDegrees = pitch.toFloat(),
            canvasSizePx = size,
            strokeMarginPx = margin,
          )
        faces.size shouldBe faces.size.coerceIn(1, 3)
        // Sorted back-to-front by centerZ.
        for (i in 0 until faces.lastIndex) {
          faces[i].centerZ shouldBeLessThanOrEqual faces[i + 1].centerZ + 1e-5f
        }
        for (face in faces) {
          face.brightness shouldBeGreaterThanOrEqual 0.84f
          face.brightness shouldBeLessThanOrEqual 1.0f + 1e-5f
          for (corner in face.frameCorners) {
            corner.x shouldBeGreaterThanOrEqual margin - 1e-3f
            corner.x shouldBeLessThanOrEqual size - margin + 1e-3f
            corner.y shouldBeGreaterThanOrEqual margin - 1e-3f
            corner.y shouldBeLessThanOrEqual size - margin + 1e-3f
          }
        }
      }
    }
  }

  @Test
  fun stickerCornerOrderMatchesTransformOrientationAcrossFaces() {
    // Verify top-left sticker (index 0) sits above and left of bottom-right sticker (index 8) when
    // viewing each face straight-on.
    val solved = CubeState.solved()
    val views =
      listOf(
        Triple(Face.FRONT, 0f, 0f),
        Triple(Face.RIGHT, -90f, 0f),
        Triple(Face.BACK, 180f, 0f),
        Triple(Face.LEFT, 90f, 0f),
        Triple(Face.UP, 0f, 90f),
        Triple(Face.DOWN, 0f, -90f),
      )

    for ((expectedFace, yaw, pitch) in views) {
      val face =
        projectVisibleCubeFaces(solved, yawDegrees = yaw, pitchDegrees = pitch, canvasSizePx = 200f)
          .single()
      face.face shouldBe expectedFace
      face.stickers shouldHaveSize 9
      val topLeft = face.stickers[0].corners[0].control
      val bottomRight = face.stickers[8].corners[2].control
      topLeft.x shouldBeLessThan bottomRight.x
      topLeft.y shouldBeLessThan bottomRight.y
    }
  }

  @Test
  fun perspectiveBackfaceCullingHidesGrazingFacesUntilLineOfSightClearsPlane() {
    val solved = CubeState.solved()
    // At cameraDistance = 5, UP enters view only once sin(pitch) > 1/5 (~11.54°).
    projectVisibleCubeFaces(solved, yawDegrees = 0f, pitchDegrees = 10f, canvasSizePx = 260f).map {
      it.face
    } shouldContainExactlyInAnyOrder listOf(Face.FRONT)
    projectVisibleCubeFaces(solved, yawDegrees = 0f, pitchDegrees = 12f, canvasSizePx = 260f).map {
      it.face
    } shouldContainExactlyInAnyOrder listOf(Face.FRONT, Face.UP)
  }

  @Test
  fun orbitStraightOnViewsMatchWholeCubeRotationsOnScrambledCube() {
    val moves = requireNotNull(Move.parseMovesOrNull("R U' F2 D L' B2 U2 R2 F' D2"))
    val scrambled = CubeState.solved().apply(moves)
    val cases =
      listOf(
        Triple(-90f, 0f, Move.Y),
        Triple(90f, 0f, Move.Y_PRIME),
        Triple(180f, 0f, Move.Y2),
        Triple(0f, -90f, Move.X),
        Triple(0f, 90f, Move.X_PRIME),
      )

    for ((yaw, pitch, rotationMove) in cases) {
      val orbited =
        projectVisibleCubeFaces(
            scrambled,
            yawDegrees = yaw,
            pitchDegrees = pitch,
            canvasSizePx = 200f,
          )
          .single()
      val rotated =
        projectVisibleCubeFaces(
            scrambled.apply(rotationMove),
            yawDegrees = 0f,
            pitchDegrees = 0f,
            canvasSizePx = 200f,
          )
          .single()
      orbited.stickers.map { it.color } shouldBe rotated.stickers.map { it.color }
      orbited.stickers.zip(rotated.stickers).forEach { (a, b) ->
        a.corners[0].control.x shouldBe (b.corners[0].control.x plusOrMinus 1e-3f)
        a.corners[0].control.y shouldBe (b.corners[0].control.y plusOrMinus 1e-3f)
      }
    }
  }

  @Test
  fun zeroCanvasSizeReturnsEmptyList() {
    projectVisibleCubeFaces(CubeState.solved(), 0f, 0f, canvasSizePx = 0f) shouldHaveSize 0
  }

  @Test
  fun calculateCube3DCanvasSizeMatchesBaseAndClampsToBounds() {
    calculateCube3DCanvasSize(
      availableWidth = 300.dp,
      availableHeight = Dp.Unspecified,
      cubeScale = 100,
    ) shouldBe 260.dp
    calculateCube3DCanvasSize(
      availableWidth = 300.dp,
      availableHeight = Dp.Unspecified,
      cubeScale = 150,
    ) shouldBe 300.dp
    calculateCube3DCanvasSize(
      availableWidth = 300.dp,
      availableHeight = Dp.Unspecified,
      cubeScale = 50,
    ) shouldBe 130.dp
    calculateCube3DCanvasSize(
      availableWidth = 300.dp,
      availableHeight = 200.dp,
      cubeScale = 100,
    ) shouldBe 160.dp
    calculateCube3DCanvasSize(
      availableWidth = 60.dp,
      availableHeight = Dp.Unspecified,
      cubeScale = 100,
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
      cubeScale = 100,
      reservedHeaderHeight = 0.dp,
    ) shouldBe 131.dp
  }

  @Test
  fun calculateCube3DZoomFactorScalesPastViewportBoundsUpTo900Percent() {
    calculateCube3DZoomFactor(cubeScale = 50, canvasSize = 130.dp) shouldBe (1f plusOrMinus 1e-4f)
    calculateCube3DZoomFactor(cubeScale = 100, canvasSize = 260.dp) shouldBe (1f plusOrMinus 1e-4f)
    calculateCube3DZoomFactor(cubeScale = 200, canvasSize = 260.dp) shouldBe (2f plusOrMinus 1e-4f)
    calculateCube3DZoomFactor(cubeScale = 900, canvasSize = 260.dp) shouldBe (9f plusOrMinus 1e-4f)
    calculateCube3DZoomFactor(cubeScale = 1200, canvasSize = 260.dp) shouldBe (9f plusOrMinus 1e-4f)
    calculateCube3DZoomFactor(cubeScale = 900, canvasSize = 300.dp) shouldBe
      ((260f * 9f / 300f) plusOrMinus 1e-4f)
    calculateCube3DZoomFactor(cubeScale = 900, canvasSize = 0.dp) shouldBe 1f
  }

  @Test
  fun defaultTiltedPoseRevealsTopPeekAndResetsToHomeAngles() {
    val solved = CubeState.solved()
    val faces =
      projectVisibleCubeFaces(
        cubeState = solved,
        yawDegrees = CUBE_3D_DEFAULT_YAW_DEGREES,
        pitchDegrees = CUBE_3D_DEFAULT_PITCH_DEGREES,
        canvasSizePx = 260f,
      )
    faces.map { it.face } shouldContainExactlyInAnyOrder listOf(Face.FRONT, Face.UP, Face.RIGHT)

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
      )
    state.reset()
    state.yawDegrees shouldBe (CUBE_3D_DEFAULT_YAW_DEGREES plusOrMinus 1e-4f)
    state.pitchDegrees shouldBe (CUBE_3D_DEFAULT_PITCH_DEGREES plusOrMinus 1e-4f)
  }
}
