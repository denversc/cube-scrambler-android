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
            val grid = basis.normal + basis.u * (col - 1).toFloat() + basis.v * (row - 1).toFloat()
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
            val grid = basis.normal + basis.u * (col - 1).toFloat() + basis.v * (row - 1).toFloat()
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
  fun playbackSpeedCyclesAcrossAllSixSpeeds() {
    ScramblePlaybackSpeed.NORMAL.next() shouldBe ScramblePlaybackSpeed.DOUBLE
    ScramblePlaybackSpeed.DOUBLE.next() shouldBe ScramblePlaybackSpeed.HUNDREDTH
    ScramblePlaybackSpeed.HUNDREDTH.next() shouldBe ScramblePlaybackSpeed.TENTH
    ScramblePlaybackSpeed.TENTH.next() shouldBe ScramblePlaybackSpeed.QUARTER
    ScramblePlaybackSpeed.QUARTER.next() shouldBe ScramblePlaybackSpeed.HALF
    ScramblePlaybackSpeed.HALF.next() shouldBe ScramblePlaybackSpeed.NORMAL
    ScramblePlaybackSpeed.HUNDREDTH.label shouldBe "0.01×"
    ScramblePlaybackSpeed.TENTH.label shouldBe "0.1×"
    ScramblePlaybackSpeed.QUARTER.label shouldBe "0.25×"
    ScramblePlaybackSpeed.HALF.label shouldBe "0.5×"
    ScramblePlaybackSpeed.NORMAL.label shouldBe "1×"
    ScramblePlaybackSpeed.DOUBLE.label shouldBe "2×"
  }

  @Test
  fun animatedStepBackAndForwardHandleHoldReversalRapidTapsAndBoundaries() {
    val moves = requireNotNull(Move.parseMovesOrNull("R U F2"))
    val states = precomputeScrambleStates(moves)
    val finalState = states.last()

    // In solved hold: cannot step back, stepping forward animates move 0 from 0ms.
    val hold = ScramblePlaybackCursor(moveIndex = 0, elapsedMs = 120f, inSolvedHold = true)
    canStepPlaybackBack(hold, moves) shouldBe false
    canStepPlaybackForward(hold, moves) shouldBe true
    val step0Start = startStepForward(hold, moves)
    step0Start shouldBe
      ScramblePlaybackStepResult(
        cursor = ScramblePlaybackCursor(moveIndex = 0, elapsedMs = 0f, inSolvedHold = false),
        stepDirection = ScramblePlaybackStepDirection.FORWARD,
      )

    // Advance partway through move 0 (R, 400ms).
    val midStep0 =
      advanceStepAnimation(step0Start.cursor, moves, ScramblePlaybackStepDirection.FORWARD, 180f)
    midStep0 shouldBe
      ScramblePlaybackStepResult(
        cursor = ScramblePlaybackCursor(moveIndex = 0, elapsedMs = 180f, inSolvedHold = false),
        stepDirection = ScramblePlaybackStepDirection.FORWARD,
      )
    playbackFrameForCursor(midStep0.cursor, moves, states, finalState).activeMoveIndex shouldBe 0

    // Pressing Step Back mid-turn reverses smoothly from current elapsedMs back toward 0ms.
    canStepPlaybackBack(midStep0.cursor, moves, midStep0.stepDirection) shouldBe true
    val reverse0 = startStepBack(midStep0.cursor, moves, midStep0.stepDirection)
    reverse0 shouldBe
      ScramblePlaybackStepResult(
        cursor = ScramblePlaybackCursor(moveIndex = 0, elapsedMs = 180f, inSolvedHold = false),
        stepDirection = ScramblePlaybackStepDirection.BACKWARD,
      )
    // While already rewinding move 0, there is no earlier move to jump to.
    canStepPlaybackBack(reverse0.cursor, moves, reverse0.stepDirection) shouldBe false

    // Pressing Step Forward while rewinding reverses smoothly back forward on the same move.
    val reForward0 = startStepForward(reverse0.cursor, moves, reverse0.stepDirection)
    reForward0 shouldBe midStep0

    // Finish animating move 0 forward: settles at start of move 1 with no active step.
    val settledAt1 =
      advanceStepAnimation(reForward0.cursor, moves, ScramblePlaybackStepDirection.FORWARD, 250f)
    settledAt1 shouldBe
      ScramblePlaybackStepResult(
        cursor = ScramblePlaybackCursor(moveIndex = 1, elapsedMs = 0f, inSolvedHold = false),
        stepDirection = null,
      )

    // Pressing Step Back between moves starts rewinding move 0 from its full duration (400ms).
    val rewindMove0 = startStepBack(settledAt1.cursor, moves, null)
    rewindMove0 shouldBe
      ScramblePlaybackStepResult(
        cursor = ScramblePlaybackCursor(moveIndex = 0, elapsedMs = 400f, inSolvedHold = false),
        stepDirection = ScramblePlaybackStepDirection.BACKWARD,
      )
    val rewoundToStart =
      advanceStepAnimation(
        rewindMove0.cursor,
        moves,
        ScramblePlaybackStepDirection.BACKWARD,
        400f,
      )
    rewoundToStart shouldBe
      ScramblePlaybackStepResult(
        cursor = ScramblePlaybackCursor(moveIndex = 0, elapsedMs = 0f, inSolvedHold = false),
        stepDirection = null,
      )

    // Rapid double-tap forward snaps move 0 complete and immediately animates move 1.
    val rapidForward = startStepForward(step0Start.cursor, moves, step0Start.stepDirection)
    rapidForward shouldBe
      ScramblePlaybackStepResult(
        cursor = ScramblePlaybackCursor(moveIndex = 1, elapsedMs = 0f, inSolvedHold = false),
        stepDirection = ScramblePlaybackStepDirection.FORWARD,
      )

    // Stepping back from final scrambled state starts rewinding double turn F2 from 600ms.
    val atEnd = ScramblePlaybackCursor(moveIndex = 3, elapsedMs = 0f, inSolvedHold = false)
    canStepPlaybackForward(atEnd, moves) shouldBe false
    canStepPlaybackBack(atEnd, moves) shouldBe true
    val rewindLast = startStepBack(atEnd, moves, null)
    rewindLast shouldBe
      ScramblePlaybackStepResult(
        cursor = ScramblePlaybackCursor(moveIndex = 2, elapsedMs = 600f, inSolvedHold = false),
        stepDirection = ScramblePlaybackStepDirection.BACKWARD,
      )
    // Rapid second Step Back snaps move 2 to 0ms and immediately starts rewinding move 1 (400ms).
    val rapidBack = startStepBack(rewindLast.cursor, moves, rewindLast.stepDirection)
    rapidBack shouldBe
      ScramblePlaybackStepResult(
        cursor = ScramblePlaybackCursor(moveIndex = 1, elapsedMs = 400f, inSolvedHold = false),
        stepDirection = ScramblePlaybackStepDirection.BACKWARD,
      )

    // Stepping forward on the final move disables additional Step Forward until it settles.
    val steppingLast =
      startStepForward(ScramblePlaybackCursor(moveIndex = 2, elapsedMs = 0f), moves, null)
    canStepPlaybackForward(steppingLast.cursor, moves, steppingLast.stepDirection) shouldBe false
  }

  @Test
  fun continuousPlaybackExpiresSolvedHoldAndCarriesOverflowIntoMoves() {
    val moves = requireNotNull(Move.parseMovesOrNull("R U F2"))
    val start = ScramblePlaybackCursor(moveIndex = 0, elapsedMs = 0f, inSolvedHold = true)

    // Partial hold advance stays in solved hold.
    val midHold = advanceContinuousPlayback(start, moves, scaledDtMs = 180f)
    midHold shouldBe
      ContinuousPlaybackTickResult(
        cursor = ScramblePlaybackCursor(moveIndex = 0, elapsedMs = 180f, inSolvedHold = true),
        isEnded = false,
      )

    // Crossing the 300ms hold boundary carries the 50ms overflow into move 0.
    val afterHold = advanceContinuousPlayback(midHold.cursor, moves, scaledDtMs = 170f)
    afterHold shouldBe
      ContinuousPlaybackTickResult(
        cursor = ScramblePlaybackCursor(moveIndex = 0, elapsedMs = 50f, inSolvedHold = false),
        isEnded = false,
      )

    // A large frame tick from hold start spans both the 300ms hold and 400ms move 0 into move 1.
    val spanHoldAndFirstMove = advanceContinuousPlayback(start, moves, scaledDtMs = 825f)
    spanHoldAndFirstMove shouldBe
      ContinuousPlaybackTickResult(
        cursor = ScramblePlaybackCursor(moveIndex = 1, elapsedMs = 125f, inSolvedHold = false),
        isEnded = false,
      )
  }

  @Test
  fun continuousPlaybackCatchesUpAcrossMultipleMovesSkipsRotationsAndEnds() {
    val moves = listOf(Move.R, Move.Y, Move.U, Move.F2)
    val midFirst = ScramblePlaybackCursor(moveIndex = 0, elapsedMs = 300f, inSolvedHold = false)

    // 550ms finishes R (100ms remaining), skips Y (0ms), finishes U (400ms), and lands 50ms into
    // F2.
    val caughtUp = advanceContinuousPlayback(midFirst, moves, scaledDtMs = 550f)
    caughtUp shouldBe
      ContinuousPlaybackTickResult(
        cursor = ScramblePlaybackCursor(moveIndex = 3, elapsedMs = 50f, inSolvedHold = false),
        isEnded = false,
      )

    // Finishing the remaining 550ms of F2 settles cleanly at moves.size with isEnded = true.
    val finished = advanceContinuousPlayback(caughtUp.cursor, moves, scaledDtMs = 600f)
    finished shouldBe
      ContinuousPlaybackTickResult(
        cursor = ScramblePlaybackCursor(moveIndex = 4, elapsedMs = 0f, inSolvedHold = false),
        isEnded = true,
      )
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
