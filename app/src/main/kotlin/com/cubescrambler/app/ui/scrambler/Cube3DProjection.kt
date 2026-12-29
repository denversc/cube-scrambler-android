package com.cubescrambler.app.ui.scrambler

import com.cubescrambler.cube.CubeColor
import com.cubescrambler.cube.Face
import kotlin.math.abs
import kotlin.math.sqrt

internal const val CUBE_3D_CAMERA_DISTANCE: Float = 5.0f
internal const val CUBE_3D_MIN_ZOOM_CAMERA_DISTANCE: Float = 3.2f
internal const val CUBE_3D_DEFAULT_ZOOM: Float = 1.0f
internal const val CUBE_3D_MIN_ZOOM: Float = 0.15f
internal const val CUBE_3D_MAX_ZOOM: Float = 10.0f
internal const val CUBE_3D_ZOOM_EPSILON: Float = 0.01f
internal const val CUBE_3D_DEFAULT_YAW_DEGREES: Float = -14f
internal const val CUBE_3D_DEFAULT_PITCH_DEGREES: Float = 24f
internal const val CUBE_3D_MIN_PITCH_DEGREES: Float = -90f
internal const val CUBE_3D_MAX_PITCH_DEGREES: Float = 90f
internal const val CUBE_3D_ROTATED_EPSILON_DEGREES: Float = 0.5f

/** 3D vector in right-handed space (`+X` right, `+Y` up, `+Z` toward viewer). */
internal data class Vec3(val x: Float, val y: Float, val z: Float) {
  fun dot(other: Vec3): Float = x * other.x + y * other.y + z * other.z

  fun normalized(): Vec3 {
    val length = sqrt(x * x + y * y + z * z)
    return if (length == 0f) this else Vec3(x / length, y / length, z / length)
  }
}

/** 2D projected point in canvas coordinates (`+x` right, `+y` down). */
internal data class Point2D(val x: Float, val y: Float)

/** One corner of a perspective-projected rounded sticker quad. */
internal data class ProjectedRoundedCorner(
  val before: Point2D,
  val control: Point2D,
  val after: Point2D,
)

/** Perspective-projected rounded sticker in canvas coordinates. */
internal data class ProjectedRoundedSticker(
  val color: CubeColor,
  val corners: List<ProjectedRoundedCorner>,
)

/**
 * Local 3D basis for a canonical cube face matching `Transform.kt` sticker ordering: `u` points
 * along increasing sticker columns (`0 -> 2`), `v` points along increasing sticker rows (`0 -> 2`),
 * and `normal = v x u` points outward.
 */
internal data class FaceBasis(
  val face: Face,
  val center: Vec3,
  val u: Vec3,
  val v: Vec3,
  val normal: Vec3,
)

internal val CUBE_FACE_BASES: List<FaceBasis> =
  listOf(
    FaceBasis(
      face = Face.FRONT,
      center = Vec3(0f, 0f, 1f),
      u = Vec3(1f, 0f, 0f),
      v = Vec3(0f, -1f, 0f),
      normal = Vec3(0f, 0f, 1f),
    ),
    FaceBasis(
      face = Face.BACK,
      center = Vec3(0f, 0f, -1f),
      u = Vec3(-1f, 0f, 0f),
      v = Vec3(0f, -1f, 0f),
      normal = Vec3(0f, 0f, -1f),
    ),
    FaceBasis(
      face = Face.RIGHT,
      center = Vec3(1f, 0f, 0f),
      u = Vec3(0f, 0f, -1f),
      v = Vec3(0f, -1f, 0f),
      normal = Vec3(1f, 0f, 0f),
    ),
    FaceBasis(
      face = Face.LEFT,
      center = Vec3(-1f, 0f, 0f),
      u = Vec3(0f, 0f, 1f),
      v = Vec3(0f, -1f, 0f),
      normal = Vec3(-1f, 0f, 0f),
    ),
    FaceBasis(
      face = Face.UP,
      center = Vec3(0f, 1f, 0f),
      u = Vec3(1f, 0f, 0f),
      v = Vec3(0f, 0f, 1f),
      normal = Vec3(0f, 1f, 0f),
    ),
    FaceBasis(
      face = Face.DOWN,
      center = Vec3(0f, -1f, 0f),
      u = Vec3(1f, 0f, 0f),
      v = Vec3(0f, 0f, -1f),
      normal = Vec3(0f, -1f, 0f),
    ),
  )

private val CUBE_FACE_BASES_BY_FACE: Map<Face, FaceBasis> = CUBE_FACE_BASES.associateBy { it.face }

/** Returns the canonical 3D [FaceBasis] for this [Face]. */
internal fun Face.basis(): FaceBasis = CUBE_FACE_BASES_BY_FACE.getValue(this)

/** Soft viewer-relative upper-front-right directional light for subtle face separation. */
internal val LIGHT_DIRECTION: Vec3 = Vec3(0.22f, 0.48f, 0.85f).normalized()

/** Wraps [yawDegrees] into `(-180f, 180f]` for shortest-path reset animations. */
internal fun normalizeYawDegrees(yawDegrees: Float): Float {
  var wrapped = yawDegrees % 360f
  if (wrapped <= -180f) wrapped += 360f
  if (wrapped > 180f) wrapped -= 360f
  return if (wrapped == 0f) 0f else wrapped
}

/** Clamps [pitchDegrees] to `[-90f, 90f]` so `UP` and `DOWN` stay upright without flipping. */
internal fun clampPitchDegrees(pitchDegrees: Float): Float =
  pitchDegrees.coerceIn(CUBE_3D_MIN_PITCH_DEGREES, CUBE_3D_MAX_PITCH_DEGREES)

/**
 * Returns `true` when the cube is rotated noticeably away from ([homeYawDegrees],
 * [homePitchDegrees]).
 */
internal fun isCube3DRotated(
  yawDegrees: Float,
  pitchDegrees: Float,
  homeYawDegrees: Float = 0f,
  homePitchDegrees: Float = 0f,
): Boolean =
  abs(normalizeYawDegrees(yawDegrees - homeYawDegrees)) > CUBE_3D_ROTATED_EPSILON_DEGREES ||
    abs(pitchDegrees - homePitchDegrees) > CUBE_3D_ROTATED_EPSILON_DEGREES

/**
 * Computes the perspective focal length so the cube's circumscribed sphere (radius `sqrt(3)`) stays
 * completely inside a square canvas of [canvasSizePx] (minus [strokeMarginPx]) at every orbit
 * angle.
 */
internal fun calculateCube3DFocalLength(
  canvasSizePx: Float,
  strokeMarginPx: Float = 0f,
  cameraDistance: Float = CUBE_3D_CAMERA_DISTANCE,
): Float {
  val usableRadius = (canvasSizePx / 2f - strokeMarginPx).coerceAtLeast(0f)
  val cornerRadiusSquared = 3f
  val cornerRadius = sqrt(cornerRadiusSquared)
  return usableRadius * sqrt(cameraDistance * cameraDistance - cornerRadiusSquared) / cornerRadius
}

/** Synchronized OpenGL camera distance and perspective focal length for a given zoom level. */
internal data class Cube3DCameraParams(
  val cameraDistance: Float,
  val focalLengthPx: Float,
)

/**
 * Clamps [zoom] to `[CUBE_3D_MIN_ZOOM, CUBE_3D_MAX_ZOOM]`, returning `1.0f` for non-finite input.
 */
internal fun clampCube3DZoom(zoom: Float): Float =
  if (!zoom.isFinite()) CUBE_3D_DEFAULT_ZOOM else zoom.coerceIn(CUBE_3D_MIN_ZOOM, CUBE_3D_MAX_ZOOM)

/** Returns `true` when [zoom] differs noticeably from `1.0f`. */
internal fun isCube3DZoomed(zoom: Float): Boolean =
  abs(clampCube3DZoom(zoom) - CUBE_3D_DEFAULT_ZOOM) > CUBE_3D_ZOOM_EPSILON

/**
 * Computes synchronized camera distance and focal length for [zoom], blending a gentle camera
 * pull-in (`5.0f` -> `3.2f`) with focal length so close-ups gain natural bevel perspective while
 * preserving exact magnification `zoom` at the cube center (`z = 0`).
 */
internal fun calculateCube3DCameraParams(
  zoom: Float,
  canvasSizePx: Float,
  strokeMarginPx: Float = 0f,
): Cube3DCameraParams {
  val safeZoom = clampCube3DZoom(zoom)
  val baseFocal =
    calculateCube3DFocalLength(
      canvasSizePx = canvasSizePx,
      strokeMarginPx = strokeMarginPx,
      cameraDistance = CUBE_3D_CAMERA_DISTANCE,
    )
  val pullInFraction =
    ((safeZoom - CUBE_3D_DEFAULT_ZOOM) / (CUBE_3D_MAX_ZOOM - CUBE_3D_DEFAULT_ZOOM)).coerceIn(0f, 1f)
  val cameraDistance =
    CUBE_3D_CAMERA_DISTANCE +
      (CUBE_3D_MIN_ZOOM_CAMERA_DISTANCE - CUBE_3D_CAMERA_DISTANCE) * pullInFraction
  val focalLengthPx = baseFocal * safeZoom * (cameraDistance / CUBE_3D_CAMERA_DISTANCE)
  return Cube3DCameraParams(cameraDistance = cameraDistance, focalLengthPx = focalLengthPx)
}
