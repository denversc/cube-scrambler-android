package com.cubescrambler.app.ui.scrambler

import androidx.compose.animation.core.FastOutSlowInEasing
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
}

/** Selectable playback speeds cycling `0.5×` -> `1×` -> `2×` -> `0.5×`. */
internal enum class ScramblePlaybackSpeed(val multiplier: Float, val label: String) {
  HALF(0.5f, "0.5×"),
  NORMAL(1.0f, "1×"),
  DOUBLE(2.0f, "2×");

  fun next(): ScramblePlaybackSpeed =
    when (this) {
      HALF -> NORMAL
      NORMAL -> DOUBLE
      DOUBLE -> HALF
    }
}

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

/** Returns `true` when stepping backward from [cursor] can move to an earlier state. */
internal fun canStepPlaybackBack(cursor: ScramblePlaybackCursor): Boolean =
  cursor.moveIndex > 0 || (cursor.elapsedMs > 0f && !cursor.inSolvedHold)

/** Returns `true` when stepping forward from [cursor] can advance toward the final scramble. */
internal fun canStepPlaybackForward(cursor: ScramblePlaybackCursor, moveCount: Int): Boolean =
  moveCount > 0 && (cursor.inSolvedHold || cursor.moveIndex < moveCount)

/**
 * Computes the cursor after stepping backward once:
 * - Mid-turn (`elapsedMs > 0` outside solved hold): snaps to the start of the current move.
 * - Between moves (`moveIndex > 0`): jumps to the start of the previous move.
 * - At solved start: stays at index `0`.
 */
internal fun stepPlaybackBack(cursor: ScramblePlaybackCursor): ScramblePlaybackCursor =
  when {
    cursor.inSolvedHold ->
      ScramblePlaybackCursor(moveIndex = 0, elapsedMs = 0f, inSolvedHold = false)
    cursor.elapsedMs > 0f ->
      ScramblePlaybackCursor(moveIndex = cursor.moveIndex, elapsedMs = 0f, inSolvedHold = false)
    cursor.moveIndex > 0 ->
      ScramblePlaybackCursor(moveIndex = cursor.moveIndex - 1, elapsedMs = 0f, inSolvedHold = false)
    else -> ScramblePlaybackCursor(moveIndex = 0, elapsedMs = 0f, inSolvedHold = false)
  }

/**
 * Computes the cursor after stepping forward once:
 * - During solved hold: jumps cleanly to the start of move `0`.
 * - Before final move: advances to the start of `moveIndex + 1` (up to `moveCount`, representing
 *   the completed scrambled state).
 */
internal fun stepPlaybackForward(
  cursor: ScramblePlaybackCursor,
  moveCount: Int,
): ScramblePlaybackCursor {
  if (moveCount <= 0)
    return ScramblePlaybackCursor(moveIndex = 0, elapsedMs = 0f, inSolvedHold = false)
  return when {
    cursor.inSolvedHold ->
      ScramblePlaybackCursor(moveIndex = 0, elapsedMs = 0f, inSolvedHold = false)
    cursor.moveIndex < moveCount ->
      ScramblePlaybackCursor(moveIndex = cursor.moveIndex + 1, elapsedMs = 0f, inSolvedHold = false)
    else -> ScramblePlaybackCursor(moveIndex = moveCount, elapsedMs = 0f, inSolvedHold = false)
  }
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
