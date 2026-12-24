package com.cubescrambler.app.ui.scrambler

import com.cubescrambler.cube.CubeColor
import com.cubescrambler.cube.CubeState
import com.cubescrambler.cube.Move
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import org.junit.Test

class Cube3DPlaybackTest {
  @Test
  fun sliceSpecMatchesTransformKtAcrossAllEighteenOuterFaceMoves() {
    val scrambled =
      CubeState.solved().apply(requireNotNull(Move.parseMovesOrNull("R U' F2 D L' B2 R' F")))

    for (move in Move.OUTER_FACE_MOVES) {
      val spec = sliceSpecForMove(move).shouldNotBeNull()
      val expectedState = scrambled.apply(move)

      // Map every sticker's (grid, normal) through the 3D slice rotation and verify it lands on the
      // exact same sticker color as CubeState.apply(move).
      val rotatedStickers =
        mutableMapOf<Pair<Triple<Int, Int, Int>, Triple<Int, Int, Int>>, CubeColor>()
      for (basis in CUBE_FACE_BASES) {
        val stickers = scrambled.face(basis.face)
        for (row in 0 until 3) {
          for (col in 0 until 3) {
            val grid =
              Vec3(
                basis.normal.x + basis.u.x * (col - 1) + basis.v.x * (row - 1),
                basis.normal.y + basis.u.y * (col - 1) + basis.v.y * (row - 1),
                basis.normal.z + basis.u.z * (col - 1) + basis.v.z * (row - 1),
              )
            val inSlice = grid.dot(spec.maskAxis) > 0.5f
            val newGrid = if (inSlice) rotateVec(grid, spec.axis, spec.targetAngleDegrees) else grid
            val newNormal =
              if (inSlice) rotateVec(basis.normal, spec.axis, spec.targetAngleDegrees)
              else basis.normal
            rotatedStickers[toIntTriple(newGrid) to toIntTriple(newNormal)] =
              stickers[row * 3 + col]
          }
        }
      }

      for (basis in CUBE_FACE_BASES) {
        val expectedFace = expectedState.face(basis.face)
        for (row in 0 until 3) {
          for (col in 0 until 3) {
            val grid =
              Vec3(
                basis.normal.x + basis.u.x * (col - 1) + basis.v.x * (row - 1),
                basis.normal.y + basis.u.y * (col - 1) + basis.v.y * (row - 1),
                basis.normal.z + basis.u.z * (col - 1) + basis.v.z * (row - 1),
              )
            val actualColor = rotatedStickers[toIntTriple(grid) to toIntTriple(basis.normal)]
            actualColor shouldBe expectedFace[row * 3 + col]
          }
        }
      }
    }
  }

  @Test
  fun sliceSpecReturnsNullForNonOuterFaceMovesAndSetsExpectedDurations() {
    for (move in Move.entries) {
      if (move in Move.OUTER_FACE_MOVES) {
        val spec = sliceSpecForMove(move).shouldNotBeNull()
        val expectedDuration =
          if (move.notation.endsWith("2")) SCRAMBLE_PLAYBACK_DOUBLE_TURN_MS
          else SCRAMBLE_PLAYBACK_QUARTER_TURN_MS
        spec.durationMillis shouldBe expectedDuration
      } else {
        sliceSpecForMove(move).shouldBeNull()
      }
    }
  }

  @Test
  fun precomputeScrambleStatesStartsSolvedAndEndsAtFinalScramble() {
    val moves = requireNotNull(Move.parseMovesOrNull("R U F' D2"))
    val states = precomputeScrambleStates(moves)

    states shouldHaveSize (moves.size + 1)
    states.first() shouldBe CubeState.solved()
    states.last() shouldBe CubeState.solved().apply(moves)
    states[1] shouldBe CubeState.solved().apply(Move.R)
    states[2] shouldBe CubeState.solved().apply(listOf(Move.R, Move.U))
  }

  @Test
  fun playbackSpeedCyclesHalfNormalDouble() {
    ScramblePlaybackSpeed.NORMAL.next() shouldBe ScramblePlaybackSpeed.DOUBLE
    ScramblePlaybackSpeed.DOUBLE.next() shouldBe ScramblePlaybackSpeed.HALF
    ScramblePlaybackSpeed.HALF.next() shouldBe ScramblePlaybackSpeed.NORMAL
    ScramblePlaybackSpeed.HALF.label shouldBe "0.5×"
    ScramblePlaybackSpeed.NORMAL.label shouldBe "1×"
    ScramblePlaybackSpeed.DOUBLE.label shouldBe "2×"
  }

  @Test
  fun stepBackAndForwardHandleHoldMidTurnAndBoundaries() {
    val moves = requireNotNull(Move.parseMovesOrNull("R U F'"))
    val states = precomputeScrambleStates(moves)
    val finalState = states.last()

    // In solved hold: cannot step back, stepping forward enters move 0.
    val hold = ScramblePlaybackCursor(moveIndex = 0, elapsedMs = 120f, inSolvedHold = true)
    canStepPlaybackBack(hold) shouldBe false
    canStepPlaybackForward(hold, moves.size) shouldBe true
    val atStart = stepPlaybackForward(hold, moves.size)
    atStart shouldBe ScramblePlaybackCursor(moveIndex = 0, elapsedMs = 0f, inSolvedHold = false)
    playbackFrameForCursor(atStart, moves, states, finalState).activeMoveIndex shouldBe 0
    playbackFrameForCursor(atStart, moves, states, finalState).displayCubeState shouldBe states[0]

    // At move 0 start: stepping back stays at 0.
    canStepPlaybackBack(atStart) shouldBe false
    stepPlaybackBack(atStart) shouldBe atStart

    // Mid-turn on move 1: stepping back snaps to start of move 1 first.
    val midMove1 = ScramblePlaybackCursor(moveIndex = 1, elapsedMs = 180f, inSolvedHold = false)
    canStepPlaybackBack(midMove1) shouldBe true
    val startMove1 = stepPlaybackBack(midMove1)
    startMove1 shouldBe ScramblePlaybackCursor(moveIndex = 1, elapsedMs = 0f, inSolvedHold = false)
    // Stepping back again jumps to start of move 0.
    stepPlaybackBack(startMove1) shouldBe atStart

    // Stepping forward through last move reaches final scrambled state (moveIndex == moves.size).
    val atMove2 = ScramblePlaybackCursor(moveIndex = 2, elapsedMs = 0f, inSolvedHold = false)
    val atEnd = stepPlaybackForward(atMove2, moves.size)
    atEnd shouldBe ScramblePlaybackCursor(moveIndex = 3, elapsedMs = 0f, inSolvedHold = false)
    canStepPlaybackForward(atEnd, moves.size) shouldBe false
    canStepPlaybackBack(atEnd) shouldBe true
    val endFrame = playbackFrameForCursor(atEnd, moves, states, finalState)
    endFrame.displayCubeState shouldBe finalState
    endFrame.activeMoveIndex.shouldBeNull()
    endFrame.activeMove.shouldBeNull()
    // Stepping forward at end clamps safely; stepping back returns to move 2.
    stepPlaybackForward(atEnd, moves.size) shouldBe atEnd
    stepPlaybackBack(atEnd) shouldBe atMove2
  }

  private fun rotateVec(v: Vec3, axis: Vec3, angleDegrees: Float): Vec3 {
    val rad = angleDegrees * PI / 180.0
    val c = cos(rad).toFloat()
    val s = sin(rad).toFloat()
    return when {
      axis.x == 1f -> Vec3(v.x, v.y * c - v.z * s, v.y * s + v.z * c)
      axis.y == 1f -> Vec3(v.x * c + v.z * s, v.y, -v.x * s + v.z * c)
      axis.z == 1f -> Vec3(v.x * c - v.y * s, v.x * s + v.y * c, v.z)
      else -> error("Unexpected axis: $axis")
    }
  }

  private fun toIntTriple(v: Vec3): Triple<Int, Int, Int> =
    Triple(v.x.roundToInt(), v.y.roundToInt(), v.z.roundToInt())
}
