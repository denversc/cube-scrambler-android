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
  fun expandPeekStripsMorphOntoIncomingFaceTuckOthersAndRevealAtRest() {
    val peekThickness = 8f
    val peekGap = 6f
    val faceOffset = peekThickness + peekGap
    val faceSize = 180f
    val facePadding = 9.9f
    val stickerSize = 49.2f
    val stickerGap = 6.3f
    val center = faceOffset + faceSize / 2f

    fun peekStrips(
      direction: CubeSwipeDirection?,
      progress: Float,
      reveal: Float = 1f,
    ): List<ProjectedPeekStrip> {
      val faces =
        if (direction != null && progress > 0.001f) {
          projectHingeFaces(
            cubeState = scrambled,
            direction = direction,
            progress = progress,
            faceSizePx = faceSize,
            canvasCenterX = center,
            canvasCenterY = center,
            faceCornerRadiusPx = 10.8f,
            facePaddingPx = facePadding,
            stickerSizePx = stickerSize,
            stickerGapPx = stickerGap,
            stickerCornerRadiusPx = 7.87f,
          )
        } else {
          emptyList()
        }
      val incomingFace = direction?.let { dir ->
        faces.firstOrNull { it.face == incomingFaceForSwipe(dir) }
      }
      return computeExpandPeekStrips(
        cubeState = scrambled,
        direction = direction,
        progress = progress,
        reveal = reveal,
        projectedIncomingFace = incomingFace,
        faceOffsetPx = faceOffset,
        faceSizePx = faceSize,
        facePaddingPx = facePadding,
        stickerSizePx = stickerSize,
        stickerGapPx = stickerGap,
        peekThicknessPx = peekThickness,
        peekGapPx = peekGap,
      )
    }

    // At rest (reveal = 1f): all 12 peek stickers sit behind-cube at full brightness.
    val resting = peekStrips(direction = null, progress = 0f, reveal = 1f)
    resting shouldHaveSize 12
    resting.all { !it.drawAboveCube && it.shade == 1f } shouldBe true

    // Immediately after landing (reveal = 0f): strips are fully hidden before gliding back out.
    peekStrips(direction = null, progress = 0f, reveal = 0f) shouldHaveSize 0

    for (dir in CubeSwipeDirection.entries) {
      val incomingEdge = incomingPeekEdge(dir)
      val oppositeEdge = oppositePeekEdge(incomingEdge)

      // Mid-merge: incoming strip draws ABOVE the cube matching its target sticker color, while
      // opposite and perpendicular strips draw BEHIND the cube.
      val midProgress = PEEK_EXPAND_MERGE_PROGRESS * 0.5f
      val midStrips = peekStrips(dir, progress = midProgress)
      val incomingMid = midStrips.filter { it.edge == incomingEdge }
      incomingMid shouldHaveSize 3
      incomingMid.all { it.drawAboveCube } shouldBe true
      val otherMid = midStrips.filter { it.edge != incomingEdge }
      otherMid.all { !it.drawAboveCube } shouldBe true

      // Incoming strip sticker colors match the exact target row/column on the incoming face.
      val expectedFace = scrambled.face(incomingFaceForSwipe(dir))
      for (strip in incomingMid) {
        strip.color shouldBe expectedFace[incomingStickerIndex(dir, strip.index)]
      }

      // Opposite strip tucks strictly inward toward the center face compared to rest.
      val restOpp = resting.first { it.edge == oppositeEdge && it.index == 1 }
      val midOpp = midStrips.first { it.edge == oppositeEdge && it.index == 1 }
      val restOppDist =
        kotlin.math.abs(
          restOpp.corners.map { it.control }.let { (it[0].x + it[2].x) / 2f } - center,
        ) +
          kotlin.math.abs(
            restOpp.corners.map { it.control }.let { (it[0].y + it[2].y) / 2f } - center,
          )
      val midOppDist =
        kotlin.math.abs(
          midOpp.corners.map { it.control }.let { (it[0].x + it[2].x) / 2f } - center,
        ) +
          kotlin.math.abs(
            midOpp.corners.map { it.control }.let { (it[0].y + it[2].y) / 2f } - center,
          )
      midOppDist shouldBeLessThan restOppDist

      // Right at merge completion, all peek strips have handed off cleanly (0 strips remaining).
      peekStrips(dir, progress = PEEK_EXPAND_MERGE_PROGRESS) shouldHaveSize 0
    }
  }
}
