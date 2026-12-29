package com.cubescrambler.app.ui.scrambler

import com.cubescrambler.cube.CubeColor
import com.cubescrambler.cube.CubeState
import com.cubescrambler.cube.Face

private const val PEEK_BASE_ALPHA = 1f
internal const val PEEK_FLOW_LEADING_OUT_END = 0.16f
internal const val PEEK_FLOW_TRAILING_OUT_END = 0.24f
internal const val PEEK_FLOW_TRAILING_IN_START = 0.68f
internal const val PEEK_FLOW_LEADING_IN_START = 0.78f
private const val PEEK_INLINE_MIN_THICKNESS_FACTOR = 0.7f

/** Edge around the single cube face where a peek strip sits. */
internal enum class PeekEdge {
  TOP,
  BOTTOM,
  LEFT,
  RIGHT,
}

/** Single projected peek-strip sticker ready for rendering behind the rolling 3D faces. */
internal data class ProjectedPeekStrip(
  val edge: PeekEdge,
  val color: CubeColor,
  val shade: Float,
  val alpha: Float,
  val corners: List<ProjectedRoundedCorner>,
)

private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
  if (edge1 <= edge0) return if (x >= edge1) 1f else 0f
  val u = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
  return u * u * (3f - 2f * u)
}

private fun roundedRectCorners(
  left: Float,
  top: Float,
  right: Float,
  bottom: Float,
  radius: Float,
): List<ProjectedRoundedCorner> {
  val span = minOf((right - left).coerceAtLeast(0f), (bottom - top).coerceAtLeast(0f))
  val r = radius.coerceIn(0f, span / 2f)
  return listOf(
    ProjectedRoundedCorner(
      before = Point2D(left, top + r),
      control = Point2D(left, top),
      after = Point2D(left + r, top),
    ),
    ProjectedRoundedCorner(
      before = Point2D(right - r, top),
      control = Point2D(right, top),
      after = Point2D(right, top + r),
    ),
    ProjectedRoundedCorner(
      before = Point2D(right, bottom - r),
      control = Point2D(right, bottom),
      after = Point2D(right - r, bottom),
    ),
    ProjectedRoundedCorner(
      before = Point2D(left + r, bottom),
      control = Point2D(left, bottom),
      after = Point2D(left, bottom - r),
    ),
  )
}

private fun flatPeekStripCorners(
  edge: PeekEdge,
  trackPx: Float,
  stickerSizePx: Float,
  totalCanvasSizePx: Float,
  thicknessPx: Float,
  shiftPx: Float = 0f,
): List<ProjectedRoundedCorner> {
  val radius = thicknessPx / 2f
  return when (edge) {
    PeekEdge.TOP -> {
      val top = shiftPx
      roundedRectCorners(trackPx, top, trackPx + stickerSizePx, top + thicknessPx, radius)
    }
    PeekEdge.BOTTOM -> {
      val bottom = totalCanvasSizePx - shiftPx
      roundedRectCorners(trackPx, bottom - thicknessPx, trackPx + stickerSizePx, bottom, radius)
    }
    PeekEdge.LEFT -> {
      val left = shiftPx
      roundedRectCorners(left, trackPx, left + thicknessPx, trackPx + stickerSizePx, radius)
    }
    PeekEdge.RIGHT -> {
      val right = totalCanvasSizePx - shiftPx
      roundedRectCorners(right - thicknessPx, trackPx, right, trackPx + stickerSizePx, radius)
    }
  }
}

private fun neighborEdgeColors(state: CubeState, edge: PeekEdge): List<CubeColor> =
  when (edge) {
    PeekEdge.TOP -> state.face(Face.UP).let { listOf(it[6], it[7], it[8]) }
    PeekEdge.BOTTOM -> state.face(Face.DOWN).let { listOf(it[0], it[1], it[2]) }
    PeekEdge.LEFT -> state.face(Face.LEFT).let { listOf(it[2], it[5], it[8]) }
    PeekEdge.RIGHT -> state.face(Face.RIGHT).let { listOf(it[0], it[3], it[6]) }
  }

internal fun leadingInlineEdge(direction: CubeSwipeDirection): PeekEdge =
  when (direction) {
    CubeSwipeDirection.LEFT -> PeekEdge.RIGHT
    CubeSwipeDirection.RIGHT -> PeekEdge.LEFT
    CubeSwipeDirection.UP -> PeekEdge.BOTTOM
    CubeSwipeDirection.DOWN -> PeekEdge.TOP
  }

internal fun inlineEdgesForSwipe(direction: CubeSwipeDirection): List<PeekEdge> =
  when (direction) {
    CubeSwipeDirection.LEFT,
    CubeSwipeDirection.RIGHT -> listOf(PeekEdge.LEFT, PeekEdge.RIGHT)
    CubeSwipeDirection.UP,
    CubeSwipeDirection.DOWN -> listOf(PeekEdge.TOP, PeekEdge.BOTTOM)
  }

internal fun perpendicularEdgesForSwipe(direction: CubeSwipeDirection): List<PeekEdge> =
  when (direction) {
    CubeSwipeDirection.LEFT,
    CubeSwipeDirection.RIGHT -> listOf(PeekEdge.TOP, PeekEdge.BOTTOM)
    CubeSwipeDirection.UP,
    CubeSwipeDirection.DOWN -> listOf(PeekEdge.LEFT, PeekEdge.RIGHT)
  }

/** Computes all 4 flat peek-strip rows/columns around the resting `FRONT` face. */
internal fun computeRestingPeekStrips(
  cubeState: CubeState,
  faceOffsetPx: Float,
  faceSizePx: Float,
  facePaddingPx: Float,
  stickerSizePx: Float,
  stickerGapPx: Float,
  peekThicknessPx: Float,
  peekGapPx: Float,
  baseAlpha: Float = PEEK_BASE_ALPHA,
): List<ProjectedPeekStrip> {
  val totalCanvasSizePx = faceOffsetPx + faceSizePx + peekGapPx + peekThicknessPx
  return buildList(PeekEdge.entries.size * SINGLE_FACE_GRID_SIZE) {
    for (edge in PeekEdge.entries) {
      val colors = neighborEdgeColors(cubeState, edge)
      for (i in 0 until SINGLE_FACE_GRID_SIZE) {
        val track = faceOffsetPx + facePaddingPx + i * (stickerSizePx + stickerGapPx)
        add(
          ProjectedPeekStrip(
            edge = edge,
            color = colors[i],
            shade = 1f,
            alpha = baseAlpha,
            corners =
              flatPeekStripCorners(
                edge = edge,
                trackPx = track,
                stickerSizePx = stickerSizePx,
                totalCanvasSizePx = totalCanvasSizePx,
                thicknessPx = peekThicknessPx,
              ),
          ),
        )
      }
    }
  }
}

/**
 * Computes **Flow** in-line peek strips:
 * - Outgoing strips retract smoothly behind the cube edges at the start of the swipe (leading edge
 *   slightly faster than trailing edge so motion carries across the cube).
 * - Incoming strips glide smoothly out from behind the new face edges near the end of the roll
 *   (trailing edge slightly earlier than leading edge), landing pixel-identically at `progress =
 *   1f`.
 */
internal fun computeFlowInlineStrips(
  cubeState: CubeState,
  direction: CubeSwipeDirection,
  progress: Float,
  faceOffsetPx: Float,
  faceSizePx: Float,
  facePaddingPx: Float,
  stickerSizePx: Float,
  stickerGapPx: Float,
  peekThicknessPx: Float,
  peekGapPx: Float,
  baseAlpha: Float = PEEK_BASE_ALPHA,
): List<ProjectedPeekStrip> {
  val clampedProgress = progress.coerceIn(0f, 1f)
  val inlineEdges = inlineEdgesForSwipe(direction)
  val leadingEdge = leadingInlineEdge(direction)
  val nextState = cubeState.apply(swipeDirectionToRotation(direction))
  val maxShiftPx = peekGapPx + peekThicknessPx
  val totalCanvasSizePx = faceOffsetPx + faceSizePx + peekGapPx + peekThicknessPx

  return buildList(inlineEdges.size * SINGLE_FACE_GRID_SIZE) {
    for (edge in inlineEdges) {
      val isLeading = edge == leadingEdge
      val showIncoming = clampedProgress > 0.5f
      val visibility =
        if (!showIncoming) {
          val outEnd = if (isLeading) PEEK_FLOW_LEADING_OUT_END else PEEK_FLOW_TRAILING_OUT_END
          1f - smoothStep(0f, outEnd, clampedProgress)
        } else {
          val inStart = if (isLeading) PEEK_FLOW_LEADING_IN_START else PEEK_FLOW_TRAILING_IN_START
          smoothStep(inStart, 1f, clampedProgress)
        }
      if (visibility <= 0.005f) continue

      val colors = neighborEdgeColors(if (showIncoming) nextState else cubeState, edge)
      val shift = maxShiftPx * (1f - visibility)
      val thickness =
        peekThicknessPx *
          (PEEK_INLINE_MIN_THICKNESS_FACTOR + (1f - PEEK_INLINE_MIN_THICKNESS_FACTOR) * visibility)

      for (i in 0 until SINGLE_FACE_GRID_SIZE) {
        val track = faceOffsetPx + facePaddingPx + i * (stickerSizePx + stickerGapPx)
        add(
          ProjectedPeekStrip(
            edge = edge,
            color = colors[i],
            shade = 1f,
            alpha = baseAlpha,
            corners =
              flatPeekStripCorners(
                edge = edge,
                trackPx = track,
                stickerSizePx = stickerSizePx,
                totalCanvasSizePx = totalCanvasSizePx,
                thicknessPx = thickness,
                shiftPx = shift,
              ),
          ),
        )
      }
    }
  }
}

/**
 * Computes 3D **Orbit** perpendicular peek strips rigidly attached to the edges of the outgoing
 * `FRONT` face and incoming adjacent face along the axis of rotation, cross-fading smoothly across
 * the midpoint so there is never a hard swap or double silhouette.
 */
internal fun computeOrbitPerpendicularStrips(
  cubeState: CubeState,
  direction: CubeSwipeDirection,
  progress: Float,
  faceSizePx: Float,
  canvasCenterX: Float,
  canvasCenterY: Float,
  facePaddingPx: Float,
  stickerSizePx: Float,
  stickerGapPx: Float,
  peekThicknessPx: Float,
  peekGapPx: Float,
  baseAlpha: Float = PEEK_BASE_ALPHA,
): List<ProjectedPeekStrip> {
  if (faceSizePx <= 0f) return emptyList()
  val clampedProgress = progress.coerceIn(0f, 1f)
  val halfFacePx = faceSizePx / 2f
  val focalLengthPx = halfFacePx * (SINGLE_FACE_HINGE_CAMERA_DISTANCE - 1f)
  val pxToLocal = 2f / faceSizePx

  val thickLocal = peekThicknessPx * pxToLocal
  val gapLocal = peekGapPx * pxToLocal
  val padLocal = facePaddingPx * pxToLocal
  val stickerSizeLocal = stickerSizePx * pxToLocal
  val stickerGapLocal = stickerGapPx * pxToLocal
  val radiusLocal = thickLocal / 2f

  val perpEdges = perpendicularEdgesForSwipe(direction)
  val nextState = cubeState.apply(swipeDirectionToRotation(direction))
  val participating =
    listOf(
        Face.FRONT.basis() to cubeState,
        incomingFaceForSwipe(direction).basis() to nextState,
      )
      .sortedBy { (basis, _) -> rotateForHinge(basis.center, direction, clampedProgress).z }

  return buildList(participating.size * perpEdges.size * SINGLE_FACE_GRID_SIZE) {
    for ((basis, stateForFace) in participating) {
      val rotatedNormal = rotateForHinge(basis.normal, direction, clampedProgress)
      if (rotatedNormal.z <= 0.02f) continue
      val shade = HINGE_MIN_SHADE + (1f - HINGE_MIN_SHADE) * rotatedNormal.z.coerceIn(0f, 1f)

      val faceWeight =
        if (clampedProgress > 0.001f && clampedProgress < 0.999f) {
          if (basis.face == Face.FRONT) {
            (1f - clampedProgress * 1.4f + 0.3f).coerceIn(0f, 1f)
          } else {
            (clampedProgress * 1.4f - 0.1f).coerceIn(0f, 1f)
          }
        } else if (basis.face == Face.FRONT) {
          if (clampedProgress <= 0.001f) 1f else 0f
        } else {
          if (clampedProgress >= 0.999f) 1f else 0f
        }

      val finalAlpha = baseAlpha * faceWeight
      if (finalAlpha <= 0.02f) continue

      for (edge in perpEdges) {
        val colors = neighborEdgeColors(stateForFace, edge)
        for (i in 0 until SINGLE_FACE_GRID_SIZE) {
          val track = -1f + padLocal + i * (stickerSizeLocal + stickerGapLocal)
          val left: Float
          val top: Float
          val right: Float
          val bottom: Float
          when (edge) {
            PeekEdge.TOP -> {
              left = track
              top = -1f - gapLocal - thickLocal
              right = track + stickerSizeLocal
              bottom = -1f - gapLocal
            }
            PeekEdge.BOTTOM -> {
              left = track
              top = 1f + gapLocal
              right = track + stickerSizeLocal
              bottom = 1f + gapLocal + thickLocal
            }
            PeekEdge.LEFT -> {
              left = -1f - gapLocal - thickLocal
              top = track
              right = -1f - gapLocal
              bottom = track + stickerSizeLocal
            }
            PeekEdge.RIGHT -> {
              left = 1f + gapLocal
              top = track
              right = 1f + gapLocal + thickLocal
              bottom = track + stickerSizeLocal
            }
          }
          val corners =
            projectRoundedRectOnHingeFace(
              basis = basis,
              direction = direction,
              progress = clampedProgress,
              left = left,
              top = top,
              right = right,
              bottom = bottom,
              cornerRadius = radiusLocal,
              focalLengthPx = focalLengthPx,
              canvasCenterX = canvasCenterX,
              canvasCenterY = canvasCenterY,
            )
          add(
            ProjectedPeekStrip(
              edge = edge,
              color = colors[i],
              shade = shade,
              alpha = finalAlpha,
              corners = corners,
            ),
          )
        }
      }
    }
  }
}
