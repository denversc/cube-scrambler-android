package com.cubescrambler.app.ui.scrambler

import com.cubescrambler.cube.CubeState
import com.cubescrambler.cube.Face
import com.cubescrambler.cube.Move
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.floats.shouldBeGreaterThan
import io.kotest.matchers.floats.shouldBeLessThan
import io.kotest.matchers.shouldBe
import org.junit.Test

class CubeSingleFaceHingeTest {
  private val scrambled =
    CubeState.solved().apply(requireNotNull(Move.parseMovesOrNull("R U' F2 D L' B2 R' F")))

  private fun project(
    state: CubeState,
    direction: CubeSwipeDirection,
    progress: Float,
  ): List<ProjectedHingeFace> =
    projectHingeFaces(
      cubeState = state,
      direction = direction,
      progress = progress,
      faceSizePx = 180f,
      canvasCenterX = 120f,
      canvasCenterY = 120f,
      faceCornerRadiusPx = 10.8f,
      facePaddingPx = 9.9f,
      stickerSizePx = 49.2f,
      stickerGapPx = 6.3f,
      stickerCornerRadiusPx = 7.87f,
    )

  private fun stickerCenter(sticker: ProjectedRoundedSticker): Point2D {
    val sx = sticker.corners.sumOf { it.control.x.toDouble() }.toFloat()
    val sy = sticker.corners.sumOf { it.control.y.toDouble() }.toFloat()
    return Point2D(sx / sticker.corners.size, sy / sticker.corners.size)
  }

  @Test
  fun atRestMatchesExactFlatFaceBoundsAndFullBrightness() {
    for (dir in CubeSwipeDirection.entries) {
      val faces = project(scrambled, dir, progress = 0f)
      faces shouldHaveSize 1
      val front = faces.first()
      front.face shouldBe Face.FRONT
      front.shade shouldBe (1f plusOrMinus 1e-4f)
      val xs = front.frameCorners.map { it.control.x }
      val ys = front.frameCorners.map { it.control.y }
      xs.min() shouldBe (30f plusOrMinus 1e-3f)
      xs.max() shouldBe (210f plusOrMinus 1e-3f)
      ys.min() shouldBe (30f plusOrMinus 1e-3f)
      ys.max() shouldBe (210f plusOrMinus 1e-3f)
    }
  }

  @Test
  fun midpointShowsBothFacesWithSubtleShadingAndProtrudingSeam() {
    for (dir in CubeSwipeDirection.entries) {
      val faces = project(scrambled, dir, progress = 0.5f)
      faces shouldHaveSize 2
      faces.map { it.face }.toSet() shouldBe setOf(Face.FRONT, incomingFaceForSwipe(dir))
      for (face in faces) {
        face.shade shouldBeGreaterThan 0.68f
        face.shade shouldBeLessThan 1f
      }
      // At 45 degrees, the protruding shared seam approaches the camera so perspective expands
      // slightly beyond the resting 90px half-extent.
      val maxDistFromCenter =
        faces
          .flatMap { it.frameCorners }
          .maxOf {
            maxOf(kotlin.math.abs(it.control.x - 120f), kotlin.math.abs(it.control.y - 120f))
          }
      maxDistFromCenter shouldBeGreaterThan 90f
    }
  }

  @Test
  fun completedHingeMatchesRotatedStatePixelForPixelAcrossAllFourDirections() {
    for (dir in CubeSwipeDirection.entries) {
      val endFaces = project(scrambled, dir, progress = 1f)
      endFaces shouldHaveSize 1
      val incoming = endFaces.first()
      incoming.face shouldBe incomingFaceForSwipe(dir)
      incoming.shade shouldBe (1f plusOrMinus 1e-4f)

      val rotatedState = scrambled.apply(swipeDirectionToRotation(dir))
      val nextRestFaces = project(rotatedState, dir, progress = 0f)
      nextRestFaces shouldHaveSize 1
      val nextFront = nextRestFaces.first()

      incoming.stickers shouldHaveSize 9
      nextFront.stickers shouldHaveSize 9
      for (i in 0 until 9) {
        incoming.stickers[i].color shouldBe nextFront.stickers[i].color
        val pActual = stickerCenter(incoming.stickers[i])
        val pExpected = stickerCenter(nextFront.stickers[i])
        pActual.x shouldBe (pExpected.x plusOrMinus 1e-3f)
        pActual.y shouldBe (pExpected.y plusOrMinus 1e-3f)
      }
    }
  }

  @Test
  fun flowInlineAndOrbitPerpendicularStripsMatchStatesAndStaggerCorrectly() {
    val peekThickness = 8f
    val peekGap = 6f
    val faceOffset = peekThickness + peekGap
    val faceSize = 180f
    val facePadding = 9.9f
    val stickerSize = 49.2f
    val stickerGap = 6.3f
    val center = faceOffset + faceSize / 2f

    fun inlineAt(dir: CubeSwipeDirection, progress: Float): List<ProjectedPeekStrip> =
      computeFlowInlineStrips(
        cubeState = scrambled,
        direction = dir,
        progress = progress,
        faceOffsetPx = faceOffset,
        faceSizePx = faceSize,
        facePaddingPx = facePadding,
        stickerSizePx = stickerSize,
        stickerGapPx = stickerGap,
        peekThicknessPx = peekThickness,
        peekGapPx = peekGap,
      )

    fun orbitAt(dir: CubeSwipeDirection, progress: Float): List<ProjectedPeekStrip> =
      computeOrbitPerpendicularStrips(
        cubeState = scrambled,
        direction = dir,
        progress = progress,
        faceSizePx = faceSize,
        canvasCenterX = center,
        canvasCenterY = center,
        facePaddingPx = facePadding,
        stickerSizePx = stickerSize,
        stickerGapPx = stickerGap,
        peekThicknessPx = peekThickness,
        peekGapPx = peekGap,
      )

    fun restingFor(state: CubeState): List<ProjectedPeekStrip> =
      computeRestingPeekStrips(
        cubeState = state,
        faceOffsetPx = faceOffset,
        faceSizePx = faceSize,
        facePaddingPx = facePadding,
        stickerSizePx = stickerSize,
        stickerGapPx = stickerGap,
        peekThicknessPx = peekThickness,
        peekGapPx = peekGap,
      )

    val restingStart = restingFor(scrambled)
    restingStart shouldHaveSize 12

    for (dir in CubeSwipeDirection.entries) {
      val leading = leadingInlineEdge(dir)
      val inlineEdges = inlineEdgesForSwipe(dir)
      val trailing = inlineEdges.first { it != leading }
      val nextState = scrambled.apply(swipeDirectionToRotation(dir))

      // At progress = 0f, Flow inline strips match resting strips pixel-for-pixel.
      inlineAt(dir, progress = 0f) shouldBe restingStart.filter { it.edge in inlineEdges }

      // Flow departure stagger: leading hides before trailing.
      val earlyOut = inlineAt(dir, progress = PEEK_FLOW_LEADING_OUT_END)
      earlyOut.any { it.edge == leading } shouldBe false
      earlyOut.any { it.edge == trailing } shouldBe true

      // Midpoint: both in-line strips are cleanly hidden behind the rolling cube.
      inlineAt(dir, progress = 0.5f) shouldHaveSize 0

      // Flow arrival stagger: trailing glides out before leading, carrying the new face colors.
      val earlyIn = inlineAt(dir, progress = PEEK_FLOW_LEADING_IN_START)
      earlyIn.any { it.edge == trailing } shouldBe true
      earlyIn.any { it.edge == leading } shouldBe false

      // At progress = 1f, both Flow inline strips and Orbit perpendicular strips match the rotated
      // state completely with 6 stickers each.
      val endInline = inlineAt(dir, progress = 1f)
      endInline shouldHaveSize 6
      endInline.map { it.edge }.toSet() shouldBe inlineEdges.toSet()
      endInline shouldBe restingFor(nextState).filter { it.edge in inlineEdges }

      val endOrbit = orbitAt(dir, progress = 1f)
      endOrbit shouldHaveSize 6
      endOrbit.map { it.edge }.toSet() shouldBe perpendicularEdgesForSwipe(dir).toSet()
      endOrbit.all { it.shade == 1f } shouldBe true

      // Verify Orbit perpendicular strips rest colors match nextState right after landing.
      val expectedTop = nextState.face(Face.UP).let { listOf(it[6], it[7], it[8]) }
      val expectedLeft = nextState.face(Face.LEFT).let { listOf(it[2], it[5], it[8]) }
      if (PeekEdge.TOP in perpendicularEdgesForSwipe(dir)) {
        endOrbit.filter { it.edge == PeekEdge.TOP }.map { it.color } shouldBe expectedTop
      } else {
        endOrbit.filter { it.edge == PeekEdge.LEFT }.map { it.color } shouldBe expectedLeft
      }
    }
  }
}
