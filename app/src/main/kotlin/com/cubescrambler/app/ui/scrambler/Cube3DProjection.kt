package com.cubescrambler.app.ui.scrambler

import com.cubescrambler.cube.CubeColor
import com.cubescrambler.cube.CubeState
import com.cubescrambler.cube.Face
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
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

private const val FACE_GRID_SIZE: Int = 3
private const val FACE_HALF_EXTENT: Float = 1f
private const val FACE_PADDING_LOCAL: Float = 0.11f
private const val STICKER_GAP_LOCAL: Float = 0.07f
private const val STICKER_SIZE_LOCAL: Float =
  (FACE_HALF_EXTENT * 2f - FACE_PADDING_LOCAL * 2f - STICKER_GAP_LOCAL * (FACE_GRID_SIZE - 1)) /
    FACE_GRID_SIZE
private const val STICKER_CORNER_RADIUS_LOCAL: Float = STICKER_SIZE_LOCAL * 0.16f

private const val MIN_SHADE_BRIGHTNESS: Float = 0.84f
private const val SHADE_BRIGHTNESS_RANGE: Float = 0.16f
private const val DEGREES_TO_RADIANS: Double = PI / 180.0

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

/** Visible perspective-projected cube face ready for back-to-front canvas drawing. */
internal data class ProjectedCubeFace(
  val face: Face,
  val centerZ: Float,
  val brightness: Float,
  val frameCorners: List<Point2D>,
  val stickers: List<ProjectedRoundedSticker>,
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

/** Soft viewer-relative upper-front-right directional light for subtle face separation. */
internal val LIGHT_DIRECTION: Vec3 = Vec3(0.22f, 0.48f, 0.85f).normalized()

private class OrbitRotation(yawDegrees: Float, pitchDegrees: Float) {
  private val sinYaw: Float
  private val cosYaw: Float
  private val sinPitch: Float
  private val cosPitch: Float

  init {
    val yawRad = yawDegrees * DEGREES_TO_RADIANS
    val pitchRad = clampPitchDegrees(pitchDegrees) * DEGREES_TO_RADIANS
    sinYaw = sin(yawRad).toFloat()
    cosYaw = cos(yawRad).toFloat()
    sinPitch = sin(pitchRad).toFloat()
    cosPitch = cos(pitchRad).toFloat()
  }

  /** Applies turntable yaw around `+Y`, then pitch around `+X`. */
  fun apply(point: Vec3): Vec3 {
    val x1 = point.x * cosYaw + point.z * sinYaw
    val z1 = -point.x * sinYaw + point.z * cosYaw
    val y2 = point.y * cosPitch - z1 * sinPitch
    val z2 = point.y * sinPitch + z1 * cosPitch
    return Vec3(x1, y2, z2)
  }
}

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

/**
 * Projects all front-facing faces of [cubeState] under orbit angles ([yawDegrees], [pitchDegrees])
 * into canvas coordinates of size `[0, canvasSizePx]`, sorted back-to-front by center depth.
 */
internal fun projectVisibleCubeFaces(
  cubeState: CubeState,
  yawDegrees: Float,
  pitchDegrees: Float,
  canvasSizePx: Float,
  strokeMarginPx: Float = 0f,
  cameraDistance: Float = CUBE_3D_CAMERA_DISTANCE,
): List<ProjectedCubeFace> {
  if (canvasSizePx <= 0f) return emptyList()

  val rotation = OrbitRotation(yawDegrees, pitchDegrees)
  val focalLength = calculateCube3DFocalLength(canvasSizePx, strokeMarginPx, cameraDistance)
  val halfCanvas = canvasSizePx / 2f
  val visible = ArrayList<ProjectedCubeFace>(3)

  for (basis in CUBE_FACE_BASES) {
    val rotCenter = rotation.apply(basis.center)
    val rotNormal = rotation.apply(basis.normal)
    val toCamera = Vec3(-rotCenter.x, -rotCenter.y, cameraDistance - rotCenter.z)
    if (rotNormal.dot(toCamera) <= 0f) continue

    val rotU = rotation.apply(basis.u)
    val rotV = rotation.apply(basis.v)
    fun projectLocal(lu: Float, lv: Float): Point2D {
      val px = rotCenter.x + rotU.x * lu + rotV.x * lv
      val py = rotCenter.y + rotU.y * lu + rotV.y * lv
      val pz = rotCenter.z + rotU.z * lu + rotV.z * lv
      val scale = focalLength / (cameraDistance - pz)
      return Point2D(halfCanvas + px * scale, halfCanvas - py * scale)
    }

    val frameCorners =
      listOf(
        projectLocal(-FACE_HALF_EXTENT, -FACE_HALF_EXTENT),
        projectLocal(FACE_HALF_EXTENT, -FACE_HALF_EXTENT),
        projectLocal(FACE_HALF_EXTENT, FACE_HALF_EXTENT),
        projectLocal(-FACE_HALF_EXTENT, FACE_HALF_EXTENT),
      )

    val faceStickers = cubeState.face(basis.face)
    val projectedStickers =
      List(faceStickers.size) { index ->
        val row = index / FACE_GRID_SIZE
        val col = index % FACE_GRID_SIZE
        val left =
          -FACE_HALF_EXTENT + FACE_PADDING_LOCAL + col * (STICKER_SIZE_LOCAL + STICKER_GAP_LOCAL)
        val top =
          -FACE_HALF_EXTENT + FACE_PADDING_LOCAL + row * (STICKER_SIZE_LOCAL + STICKER_GAP_LOCAL)
        val right = left + STICKER_SIZE_LOCAL
        val bottom = top + STICKER_SIZE_LOCAL
        val r = STICKER_CORNER_RADIUS_LOCAL
        ProjectedRoundedSticker(
          color = faceStickers[index],
          corners =
            listOf(
              ProjectedRoundedCorner(
                before = projectLocal(left, top + r),
                control = projectLocal(left, top),
                after = projectLocal(left + r, top),
              ),
              ProjectedRoundedCorner(
                before = projectLocal(right - r, top),
                control = projectLocal(right, top),
                after = projectLocal(right, top + r),
              ),
              ProjectedRoundedCorner(
                before = projectLocal(right, bottom - r),
                control = projectLocal(right, bottom),
                after = projectLocal(right - r, bottom),
              ),
              ProjectedRoundedCorner(
                before = projectLocal(left + r, bottom),
                control = projectLocal(left, bottom),
                after = projectLocal(left, bottom - r),
              ),
            ),
        )
      }

    val ndotl = rotNormal.dot(LIGHT_DIRECTION).coerceIn(0f, 1f)
    val brightness = MIN_SHADE_BRIGHTNESS + SHADE_BRIGHTNESS_RANGE * ndotl
    visible.add(
      ProjectedCubeFace(
        face = basis.face,
        centerZ = rotCenter.z,
        brightness = brightness,
        frameCorners = frameCorners,
        stickers = projectedStickers,
      ),
    )
  }

  visible.sortBy { it.centerZ }
  return visible
}
