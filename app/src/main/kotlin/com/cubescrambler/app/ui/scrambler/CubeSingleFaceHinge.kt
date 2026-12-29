package com.cubescrambler.app.ui.scrambler

import com.cubescrambler.cube.CubeColor
import com.cubescrambler.cube.CubeState
import com.cubescrambler.cube.Face
import com.cubescrambler.cube.Move
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal const val SINGLE_FACE_GRID_SIZE = 3
internal const val HINGE_MIN_SHADE = 0.68f
internal const val SINGLE_FACE_HINGE_CAMERA_DISTANCE = 5.0f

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

/** Direction a user swipes across the single-face cube viewer. */
internal enum class CubeSwipeDirection {
  LEFT,
  RIGHT,
  UP,
  DOWN,
}

/**
 * Returns the whole-cube rotation [Move] corresponding to swiping in [direction] so that dragging
 * pulls the adjacent face toward the viewer (matching a physical cube in hand).
 */
internal fun swipeDirectionToRotation(direction: CubeSwipeDirection): Move =
  when (direction) {
    CubeSwipeDirection.LEFT -> Move.Y
    CubeSwipeDirection.RIGHT -> Move.Y_PRIME
    CubeSwipeDirection.UP -> Move.X
    CubeSwipeDirection.DOWN -> Move.X_PRIME
  }

/** Returns the adjacent [Face] that rolls into the front position when swiping in [direction]. */
internal fun incomingFaceForSwipe(direction: CubeSwipeDirection): Face =
  when (direction) {
    CubeSwipeDirection.LEFT -> Face.RIGHT
    CubeSwipeDirection.RIGHT -> Face.LEFT
    CubeSwipeDirection.UP -> Face.DOWN
    CubeSwipeDirection.DOWN -> Face.UP
  }

/** Perspective-projected face participating in the two-face 3D hinge roll. */
internal data class ProjectedHingeFace(
  val face: Face,
  val centerZ: Float,
  val shade: Float,
  val frameCorners: List<ProjectedRoundedCorner>,
  val stickers: List<ProjectedRoundedSticker>,
)

internal fun rotateForHinge(v: Vec3, direction: CubeSwipeDirection, progress: Float): Vec3 {
  val angleRad = progress.coerceIn(0f, 1f) * (PI / 2.0)
  val signedAngle =
    when (direction) {
      CubeSwipeDirection.LEFT,
      CubeSwipeDirection.UP -> -angleRad
      CubeSwipeDirection.RIGHT,
      CubeSwipeDirection.DOWN -> angleRad
    }
  val c = cos(signedAngle).toFloat()
  val s = sin(signedAngle).toFloat()
  return when (direction) {
    CubeSwipeDirection.LEFT,
    CubeSwipeDirection.RIGHT ->
      // Right-handed rotation around +Y.
      Vec3(x = v.x * c + v.z * s, y = v.y, z = -v.x * s + v.z * c)
    CubeSwipeDirection.UP,
    CubeSwipeDirection.DOWN ->
      // Right-handed rotation around +X.
      Vec3(x = v.x, y = v.y * c - v.z * s, z = v.y * s + v.z * c)
  }
}

private fun projectHingePoint(
  point: Vec3,
  focalLengthPx: Float,
  canvasCenterX: Float,
  canvasCenterY: Float,
): Point2D {
  val denom = (SINGLE_FACE_HINGE_CAMERA_DISTANCE - point.z).coerceAtLeast(0.1f)
  val scale = focalLengthPx / denom
  return Point2D(
    x = canvasCenterX + point.x * scale,
    y = canvasCenterY - point.y * scale,
  )
}

internal fun projectRoundedRectOnHingeFace(
  basis: FaceBasis,
  direction: CubeSwipeDirection,
  progress: Float,
  left: Float,
  top: Float,
  right: Float,
  bottom: Float,
  cornerRadius: Float,
  focalLengthPx: Float,
  canvasCenterX: Float,
  canvasCenterY: Float,
): List<ProjectedRoundedCorner> {
  val r = cornerRadius.coerceIn(0f, minOf(right - left, bottom - top) / 2f)

  fun mapCorner(u: Float, v: Float): Point2D {
    val world = basis.center + basis.u * u + basis.v * v
    val rotated = rotateForHinge(world, direction, progress)
    return projectHingePoint(rotated, focalLengthPx, canvasCenterX, canvasCenterY)
  }

  return listOf(
    ProjectedRoundedCorner(
      before = mapCorner(left, top + r),
      control = mapCorner(left, top),
      after = mapCorner(left + r, top),
    ),
    ProjectedRoundedCorner(
      before = mapCorner(right - r, top),
      control = mapCorner(right, top),
      after = mapCorner(right, top + r),
    ),
    ProjectedRoundedCorner(
      before = mapCorner(right, bottom - r),
      control = mapCorner(right, bottom),
      after = mapCorner(right - r, bottom),
    ),
    ProjectedRoundedCorner(
      before = mapCorner(left + r, bottom),
      control = mapCorner(left, bottom),
      after = mapCorner(left, bottom - r),
    ),
  )
}

/**
 * Projects both the outgoing `FRONT` face and the incoming adjacent face of [cubeState] rotating
 * together as a perpendicular 3D cube hinge from `0°` (`progress = 0f`) to `90°` (`progress = 1f`).
 * Focal length is calibrated so `FRONT` at `progress = 0f` matches [faceSizePx] exactly.
 */
internal fun projectHingeFaces(
  cubeState: CubeState,
  direction: CubeSwipeDirection,
  progress: Float,
  faceSizePx: Float,
  canvasCenterX: Float,
  canvasCenterY: Float,
  faceCornerRadiusPx: Float,
  facePaddingPx: Float,
  stickerSizePx: Float,
  stickerGapPx: Float,
  stickerCornerRadiusPx: Float,
): List<ProjectedHingeFace> {
  if (faceSizePx <= 0f) return emptyList()
  val clampedProgress = progress.coerceIn(0f, 1f)
  val halfFacePx = faceSizePx / 2f
  val focalLengthPx = halfFacePx * (SINGLE_FACE_HINGE_CAMERA_DISTANCE - 1f)
  val pxToLocal = 2f / faceSizePx

  val faceCornerLocal = faceCornerRadiusPx * pxToLocal
  val paddingLocal = facePaddingPx * pxToLocal
  val stickerSizeLocal = stickerSizePx * pxToLocal
  val stickerGapLocal = stickerGapPx * pxToLocal
  val stickerCornerLocal = stickerCornerRadiusPx * pxToLocal

  val participating =
    listOf(
      Face.FRONT.basis(),
      incomingFaceForSwipe(direction).basis(),
    )

  return participating
    .mapNotNull { basis ->
      val rotatedNormal = rotateForHinge(basis.normal, direction, clampedProgress)
      if (rotatedNormal.z <= 0.001f) return@mapNotNull null
      val rotatedCenter = rotateForHinge(basis.center, direction, clampedProgress)
      val shade = HINGE_MIN_SHADE + (1f - HINGE_MIN_SHADE) * rotatedNormal.z.coerceIn(0f, 1f)
      val frameCorners =
        projectRoundedRectOnHingeFace(
          basis = basis,
          direction = direction,
          progress = clampedProgress,
          left = -1f,
          top = -1f,
          right = 1f,
          bottom = 1f,
          cornerRadius = faceCornerLocal,
          focalLengthPx = focalLengthPx,
          canvasCenterX = canvasCenterX,
          canvasCenterY = canvasCenterY,
        )
      val faceColors = cubeState.face(basis.face)
      val stickers =
        List(faceColors.size) { index ->
          val row = index / SINGLE_FACE_GRID_SIZE
          val col = index % SINGLE_FACE_GRID_SIZE
          val left = -1f + paddingLocal + col * (stickerSizeLocal + stickerGapLocal)
          val top = -1f + paddingLocal + row * (stickerSizeLocal + stickerGapLocal)
          ProjectedRoundedSticker(
            color = faceColors[index],
            corners =
              projectRoundedRectOnHingeFace(
                basis = basis,
                direction = direction,
                progress = clampedProgress,
                left = left,
                top = top,
                right = left + stickerSizeLocal,
                bottom = top + stickerSizeLocal,
                cornerRadius = stickerCornerLocal,
                focalLengthPx = focalLengthPx,
                canvasCenterX = canvasCenterX,
                canvasCenterY = canvasCenterY,
              ),
          )
        }
      ProjectedHingeFace(
        face = basis.face,
        centerZ = rotatedCenter.z,
        shade = shade,
        frameCorners = frameCorners,
        stickers = stickers,
      )
    }
    .sortedBy { it.centerZ }
}
