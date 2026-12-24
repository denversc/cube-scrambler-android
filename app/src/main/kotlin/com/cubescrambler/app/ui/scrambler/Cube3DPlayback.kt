package com.cubescrambler.app.ui.scrambler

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
