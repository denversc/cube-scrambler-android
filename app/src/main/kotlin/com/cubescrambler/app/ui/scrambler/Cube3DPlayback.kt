package com.cubescrambler.app.ui.scrambler

import androidx.annotation.StringRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.ui.graphics.vector.ImageVector
import com.cubescrambler.app.R
import com.cubescrambler.cube.CubeState
import com.cubescrambler.cube.Move
import com.cubescrambler.cube.MoveFamily

internal const val SCRAMBLE_PLAYBACK_SOLVED_HOLD_MS: Long = 300L
internal const val SCRAMBLE_PLAYBACK_QUARTER_TURN_MS: Long = 400L
internal const val SCRAMBLE_PLAYBACK_DOUBLE_TURN_MS: Long = 600L

/** Lifecycle state of animated scramble playback on the 3D cube. */
internal enum class ScramblePlaybackStatus {
  IDLE,
  PLAYING,
  PAUSED,
  ENDED;

  val actionIcon: ImageVector
    get() =
      when (this) {
        PLAYING -> Icons.Rounded.Pause
        ENDED -> Icons.Rounded.Replay
        IDLE,
        PAUSED -> Icons.Rounded.PlayArrow
      }

  @get:StringRes
  val actionContentDescriptionRes: Int
    get() =
      when (this) {
        PLAYING -> R.string.scrambler_cube_pause_cd
        ENDED -> R.string.scrambler_playback_replay_cd
        IDLE,
        PAUSED -> R.string.scrambler_cube_play_cd
      }
}

/** Selectable playback speeds cycling `0.01×` -> `0.1×` -> `0.25×` -> `0.5×` -> `1×` -> `2×`. */
internal enum class ScramblePlaybackSpeed(val multiplier: Float, val label: String) {
  HUNDREDTH(0.01f, "0.01×"),
  TENTH(0.1f, "0.1×"),
  QUARTER(0.25f, "0.25×"),
  HALF(0.5f, "0.5×"),
  NORMAL(1.0f, "1×"),
  DOUBLE(2.0f, "2×");

  fun next(): ScramblePlaybackSpeed {
    val all = entries
    return all[(ordinal + 1) % all.size]
  }
}

/** Direction of an in-progress single-move step animation. */
internal enum class ScramblePlaybackStepDirection {
  BACKWARD,
  FORWARD,
}

/** Resulting cursor and active step direction for a step-control action or animation tick. */
internal data class ScramblePlaybackStepResult(
  val cursor: ScramblePlaybackCursor,
  val stepDirection: ScramblePlaybackStepDirection? = null,
)

/**
 * Pure position state for scramble playback.
 *
 * [elapsedMs] is always stored in nominal (`1×`) milliseconds so changing playback speed mid-turn
 * never causes the slice angle to jump.
 */
internal data class ScramblePlaybackCursor(
  val moveIndex: Int = 0,
  val elapsedMs: Float = 0f,
  val inSolvedHold: Boolean = false,
)

/**
 * Right-handed 3D rotation specification for animating a single outer-face move in OpenGL space
 * (`+X` right, `+Y` up, `+Z` toward viewer).
 *
 * A cubie at grid coordinate `(ix, iy, iz) in {-1, 0, 1}` belongs to the rotating slice iff
 * `dot(maskAxis, grid) > 0.5f`.
 */
internal data class SliceRotationSpec(
  val axis: Vec3,
  val maskAxis: Vec3,
  val targetAngleDegrees: Float,
  val durationMillis: Long,
)

/** Render snapshot emitted for the current frame of animated scramble playback. */
internal data class Cube3DPlaybackFrame(
  val displayCubeState: CubeState,
  val activeMove: Move? = null,
  val activeMoveIndex: Int? = null,
  val sliceAngleDegrees: Float = 0f,
) {
  companion object {
    fun static(cubeState: CubeState): Cube3DPlaybackFrame =
      Cube3DPlaybackFrame(displayCubeState = cubeState)
  }
}

/**
 * Returns the 3D slice rotation spec matching `Transform.kt` for an outer-face [move], or `null`
 * for slice/rotation moves (`M`, `E`, `S`, `x`, `y`, `z`).
 */
internal fun sliceSpecForMove(move: Move): SliceRotationSpec? {
  val axis: Vec3
  val maskAxis: Vec3
  val baseAngle: Float
  when (move.family) {
    MoveFamily.R -> {
      axis = Vec3(1f, 0f, 0f)
      maskAxis = Vec3(1f, 0f, 0f)
      baseAngle = -90f
    }
    MoveFamily.L -> {
      axis = Vec3(1f, 0f, 0f)
      maskAxis = Vec3(-1f, 0f, 0f)
      baseAngle = 90f
    }
    MoveFamily.U -> {
      axis = Vec3(0f, 1f, 0f)
      maskAxis = Vec3(0f, 1f, 0f)
      baseAngle = -90f
    }
    MoveFamily.D -> {
      axis = Vec3(0f, 1f, 0f)
      maskAxis = Vec3(0f, -1f, 0f)
      baseAngle = 90f
    }
    MoveFamily.F -> {
      axis = Vec3(0f, 0f, 1f)
      maskAxis = Vec3(0f, 0f, 1f)
      baseAngle = -90f
    }
    MoveFamily.B -> {
      axis = Vec3(0f, 0f, 1f)
      maskAxis = Vec3(0f, 0f, -1f)
      baseAngle = 90f
    }
    else -> return null
  }

  val notation = move.notation
  val (multiplier, durationMillis) =
    when {
      notation.endsWith("2") -> 2f to SCRAMBLE_PLAYBACK_DOUBLE_TURN_MS
      notation.endsWith("'") -> -1f to SCRAMBLE_PLAYBACK_QUARTER_TURN_MS
      else -> 1f to SCRAMBLE_PLAYBACK_QUARTER_TURN_MS
    }

  return SliceRotationSpec(
    axis = axis,
    maskAxis = maskAxis,
    targetAngleDegrees = baseAngle * multiplier,
    durationMillis = durationMillis,
  )
}

/**
 * Precomputes cumulative [CubeState] snapshots before each move in [moves] (`size == moves.size +
 * 1`).
 */
internal fun precomputeScrambleStates(moves: List<Move>): List<CubeState> {
  val states = ArrayList<CubeState>(moves.size + 1)
  var current = CubeState.solved()
  states.add(current)
  for (move in moves) {
    current = current.apply(move)
    states.add(current)
  }
  return states
}

private fun findPreviousOuterMoveIndex(moves: List<Move>, beforeIndex: Int): Int? {
  var idx = (beforeIndex - 1).coerceAtMost(moves.lastIndex)
  while (idx >= 0) {
    if (sliceSpecForMove(moves[idx]) != null) return idx
    idx--
  }
  return null
}

private fun findNextOuterMoveIndex(moves: List<Move>, fromIndex: Int): Int? {
  var idx = fromIndex.coerceAtLeast(0)
  while (idx < moves.size) {
    if (sliceSpecForMove(moves[idx]) != null) return idx
    idx++
  }
  return null
}

/** Returns `true` when stepping backward from [cursor] can animate to an earlier state. */
internal fun canStepPlaybackBack(
  cursor: ScramblePlaybackCursor,
  moves: List<Move>,
  currentStep: ScramblePlaybackStepDirection? = null,
): Boolean {
  if (moves.isEmpty() || cursor.inSolvedHold) return false
  val hasPrevious = findPreviousOuterMoveIndex(moves, cursor.moveIndex) != null
  return if (currentStep == ScramblePlaybackStepDirection.BACKWARD) {
    hasPrevious
  } else {
    cursor.elapsedMs > 0f || hasPrevious
  }
}

/** Returns `true` when stepping forward from [cursor] can animate toward the final scramble. */
internal fun canStepPlaybackForward(
  cursor: ScramblePlaybackCursor,
  moves: List<Move>,
  currentStep: ScramblePlaybackStepDirection? = null,
): Boolean {
  if (moves.isEmpty()) return false
  if (cursor.inSolvedHold) return findNextOuterMoveIndex(moves, 0) != null
  return if (currentStep == ScramblePlaybackStepDirection.FORWARD) {
    findNextOuterMoveIndex(moves, cursor.moveIndex + 1) != null
  } else {
    cursor.moveIndex < moves.size
  }
}

/**
 * Initiates or retargets an animated step backward:
 * - Mid-turn (paused, playing, or stepping forward): smoothly rewinds the current move to `0`.
 * - Already stepping backward: snaps the current rewind done and starts rewinding the previous
 *   outer-face move.
 * - Between moves (`elapsedMs == 0`): starts rewinding the previous outer-face move from its full
 *   duration back to `0`.
 */
internal fun startStepBack(
  cursor: ScramblePlaybackCursor,
  moves: List<Move>,
  currentStep: ScramblePlaybackStepDirection? = null,
): ScramblePlaybackStepResult {
  if (moves.isEmpty()) return ScramblePlaybackStepResult(ScramblePlaybackCursor())
  if (cursor.inSolvedHold) {
    return ScramblePlaybackStepResult(
      ScramblePlaybackCursor(moveIndex = 0, elapsedMs = 0f, inSolvedHold = false),
    )
  }
  if (currentStep != ScramblePlaybackStepDirection.BACKWARD && cursor.elapsedMs > 0f) {
    val idx = cursor.moveIndex.coerceIn(0, moves.lastIndex)
    val spec = sliceSpecForMove(moves[idx])
    if (spec != null) {
      val clampedElapsed = cursor.elapsedMs.coerceIn(0f, spec.durationMillis.toFloat())
      return ScramblePlaybackStepResult(
        cursor = ScramblePlaybackCursor(moveIndex = idx, elapsedMs = clampedElapsed),
        stepDirection = ScramblePlaybackStepDirection.BACKWARD,
      )
    }
  }
  val prevIdx = findPreviousOuterMoveIndex(moves, cursor.moveIndex)
  if (prevIdx == null) {
    return ScramblePlaybackStepResult(
      ScramblePlaybackCursor(moveIndex = 0, elapsedMs = 0f, inSolvedHold = false),
    )
  }
  val spec = requireNotNull(sliceSpecForMove(moves[prevIdx]))
  return ScramblePlaybackStepResult(
    cursor =
      ScramblePlaybackCursor(
        moveIndex = prevIdx,
        elapsedMs = spec.durationMillis.toFloat(),
        inSolvedHold = false,
      ),
    stepDirection = ScramblePlaybackStepDirection.BACKWARD,
  )
}

/**
 * Initiates or retargets an animated step forward:
 * - During solved hold: starts animating the first outer-face move from `0`.
 * - Already stepping forward: snaps the current move complete and starts animating the next
 *   outer-face move from `0`.
 * - Stepping backward, paused mid-turn, or between moves: animates the current (or next outer-face)
 *   move forward to completion.
 */
internal fun startStepForward(
  cursor: ScramblePlaybackCursor,
  moves: List<Move>,
  currentStep: ScramblePlaybackStepDirection? = null,
): ScramblePlaybackStepResult {
  if (moves.isEmpty()) return ScramblePlaybackStepResult(ScramblePlaybackCursor())
  if (cursor.inSolvedHold) {
    val firstIdx = findNextOuterMoveIndex(moves, 0) ?: moves.size
    return if (firstIdx < moves.size) {
      ScramblePlaybackStepResult(
        cursor = ScramblePlaybackCursor(moveIndex = firstIdx, elapsedMs = 0f, inSolvedHold = false),
        stepDirection = ScramblePlaybackStepDirection.FORWARD,
      )
    } else {
      ScramblePlaybackStepResult(
        ScramblePlaybackCursor(moveIndex = moves.size, elapsedMs = 0f, inSolvedHold = false),
      )
    }
  }
  val searchFrom =
    if (currentStep == ScramblePlaybackStepDirection.FORWARD) {
      cursor.moveIndex + 1
    } else {
      cursor.moveIndex
    }
  val nextIdx = findNextOuterMoveIndex(moves, searchFrom)
  if (nextIdx == null) {
    return ScramblePlaybackStepResult(
      ScramblePlaybackCursor(moveIndex = moves.size, elapsedMs = 0f, inSolvedHold = false),
    )
  }
  val resumeElapsed =
    if (currentStep != ScramblePlaybackStepDirection.FORWARD && nextIdx == cursor.moveIndex) {
      val spec = requireNotNull(sliceSpecForMove(moves[nextIdx]))
      cursor.elapsedMs.coerceIn(0f, spec.durationMillis.toFloat())
    } else {
      0f
    }
  return ScramblePlaybackStepResult(
    cursor =
      ScramblePlaybackCursor(
        moveIndex = nextIdx,
        elapsedMs = resumeElapsed,
        inSolvedHold = false,
      ),
    stepDirection = ScramblePlaybackStepDirection.FORWARD,
  )
}

/**
 * Advances an active single-move step animation by [scaledDtMs] nominal (`1×`) milliseconds and
 * returns `stepDirection = null` once the move settles cleanly at its boundary.
 */
internal fun advanceStepAnimation(
  cursor: ScramblePlaybackCursor,
  moves: List<Move>,
  direction: ScramblePlaybackStepDirection,
  scaledDtMs: Float,
): ScramblePlaybackStepResult {
  if (moves.isEmpty() || cursor.moveIndex !in moves.indices) {
    return ScramblePlaybackStepResult(
      ScramblePlaybackCursor(moveIndex = moves.size, elapsedMs = 0f, inSolvedHold = false),
    )
  }
  val spec = sliceSpecForMove(moves[cursor.moveIndex])
  if (spec == null) {
    val settledIndex =
      if (direction == ScramblePlaybackStepDirection.FORWARD) {
        cursor.moveIndex + 1
      } else {
        cursor.moveIndex
      }
    return ScramblePlaybackStepResult(
      ScramblePlaybackCursor(moveIndex = settledIndex, elapsedMs = 0f, inSolvedHold = false),
    )
  }
  return when (direction) {
    ScramblePlaybackStepDirection.FORWARD -> {
      val nextElapsed = cursor.elapsedMs + scaledDtMs
      if (nextElapsed >= spec.durationMillis) {
        ScramblePlaybackStepResult(
          ScramblePlaybackCursor(
            moveIndex = cursor.moveIndex + 1,
            elapsedMs = 0f,
            inSolvedHold = false,
          ),
        )
      } else {
        ScramblePlaybackStepResult(
          cursor =
            ScramblePlaybackCursor(
              moveIndex = cursor.moveIndex,
              elapsedMs = nextElapsed,
              inSolvedHold = false,
            ),
          stepDirection = direction,
        )
      }
    }
    ScramblePlaybackStepDirection.BACKWARD -> {
      val nextElapsed = cursor.elapsedMs - scaledDtMs
      if (nextElapsed <= 0f) {
        ScramblePlaybackStepResult(
          ScramblePlaybackCursor(
            moveIndex = cursor.moveIndex,
            elapsedMs = 0f,
            inSolvedHold = false,
          ),
        )
      } else {
        ScramblePlaybackStepResult(
          cursor =
            ScramblePlaybackCursor(
              moveIndex = cursor.moveIndex,
              elapsedMs = nextElapsed,
              inSolvedHold = false,
            ),
          stepDirection = direction,
        )
      }
    }
  }
}

/** Resulting cursor and completion flag for a continuous-playback frame tick. */
internal data class ContinuousPlaybackTickResult(
  val cursor: ScramblePlaybackCursor,
  val isEnded: Boolean = false,
)

/**
 * Advances continuous scramble playback from [cursor] by [scaledDtMs] nominal (`1×`) milliseconds,
 * expiring any initial solved hold, catching up across multiple moves (and instant non-outer moves)
 * within a single frame delta, and signaling [ContinuousPlaybackTickResult.isEnded] once all moves
 * finish.
 */
internal fun advanceContinuousPlayback(
  cursor: ScramblePlaybackCursor,
  moves: List<Move>,
  scaledDtMs: Float,
): ContinuousPlaybackTickResult {
  if (moves.isEmpty()) {
    return ContinuousPlaybackTickResult(
      cursor = ScramblePlaybackCursor(moveIndex = 0, elapsedMs = 0f, inSolvedHold = false),
      isEnded = true,
    )
  }

  var moveIndex = cursor.moveIndex.coerceAtLeast(0)
  var elapsedMs = cursor.elapsedMs.coerceAtLeast(0f)
  var remainingDt = scaledDtMs.coerceAtLeast(0f)

  if (cursor.inSolvedHold) {
    val holdElapsed = elapsedMs + remainingDt
    if (holdElapsed < SCRAMBLE_PLAYBACK_SOLVED_HOLD_MS) {
      return ContinuousPlaybackTickResult(
        cursor =
          ScramblePlaybackCursor(
            moveIndex = moveIndex,
            elapsedMs = holdElapsed,
            inSolvedHold = true,
          ),
        isEnded = false,
      )
    }
    remainingDt = holdElapsed - SCRAMBLE_PLAYBACK_SOLVED_HOLD_MS
    elapsedMs = 0f
  }

  while (moveIndex < moves.size) {
    val spec = sliceSpecForMove(moves[moveIndex])
    if (spec == null) {
      moveIndex++
      elapsedMs = 0f
      continue
    }
    elapsedMs += remainingDt
    remainingDt = 0f
    if (elapsedMs >= spec.durationMillis) {
      remainingDt = elapsedMs - spec.durationMillis
      elapsedMs = 0f
      moveIndex++
      continue
    }
    return ContinuousPlaybackTickResult(
      cursor =
        ScramblePlaybackCursor(
          moveIndex = moveIndex,
          elapsedMs = elapsedMs,
          inSolvedHold = false,
        ),
      isEnded = false,
    )
  }

  return ContinuousPlaybackTickResult(
    cursor = ScramblePlaybackCursor(moveIndex = moves.size, elapsedMs = 0f, inSolvedHold = false),
    isEnded = true,
  )
}

/** Builds the render snapshot corresponding to [cursor] against [moves] and [precomputedStates]. */
internal fun playbackFrameForCursor(
  cursor: ScramblePlaybackCursor,
  moves: List<Move>,
  precomputedStates: List<CubeState>,
  finalState: CubeState,
): Cube3DPlaybackFrame {
  if (moves.isEmpty() || precomputedStates.size < moves.size + 1) {
    return Cube3DPlaybackFrame.static(finalState)
  }
  if (cursor.inSolvedHold) {
    return Cube3DPlaybackFrame(displayCubeState = precomputedStates[0])
  }
  val idx = cursor.moveIndex.coerceIn(0, moves.size)
  if (idx == moves.size) {
    return Cube3DPlaybackFrame.static(precomputedStates[moves.size])
  }
  val move = moves[idx]
  val spec = sliceSpecForMove(move)
  if (spec == null || cursor.elapsedMs <= 0f) {
    return Cube3DPlaybackFrame(
      displayCubeState = precomputedStates[idx],
      activeMove = move.takeIf { spec != null },
      activeMoveIndex = idx,
      sliceAngleDegrees = 0f,
    )
  }
  val fraction = (cursor.elapsedMs / spec.durationMillis.toFloat()).coerceIn(0f, 1f)
  val eased = FastOutSlowInEasing.transform(fraction)
  return Cube3DPlaybackFrame(
    displayCubeState = precomputedStates[idx],
    activeMove = move,
    activeMoveIndex = idx,
    sliceAngleDegrees = spec.targetAngleDegrees * eased,
  )
}
