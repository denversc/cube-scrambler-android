package com.cubescrambler.app.ui.scrambler

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import com.cubescrambler.app.R
import com.cubescrambler.app.ui.theme.CubeFrameColors
import com.cubescrambler.app.ui.theme.CubeStickerColors
import com.cubescrambler.cube.CubeColor
import com.cubescrambler.cube.CubeState

/** Semantics key exposing [CubeState.toStickerCodes] on cube viewer canvases for UI tests. */
val CubeStickerCodesKey: SemanticsPropertyKey<String> = SemanticsPropertyKey("CubeStickerCodes")

/** Canonical 54-character sticker encoding of the rendered cube state. */
var SemanticsPropertyReceiver.cubeStickerCodes: String by CubeStickerCodesKey

internal const val CUBE_FACE_GRID_SIZE: Int = 3

internal const val CUBE_VIEW_DEFAULT_ZOOM: Float = 1.0f
internal const val CUBE_VIEW_MIN_ZOOM: Float = 0.15f
internal const val CUBE_VIEW_MAX_ZOOM: Float = 10.0f
internal const val CUBE_VIEW_ZOOM_EPSILON: Float = 0.01f

/**
 * Clamps [zoom] to `[CUBE_VIEW_MIN_ZOOM, CUBE_VIEW_MAX_ZOOM]`, falling back to
 * [CUBE_VIEW_DEFAULT_ZOOM] (`1.0f`) for non-finite values.
 */
internal fun clampCubeViewZoom(zoom: Float): Float =
  if (zoom.isFinite()) zoom.coerceIn(CUBE_VIEW_MIN_ZOOM, CUBE_VIEW_MAX_ZOOM)
  else CUBE_VIEW_DEFAULT_ZOOM

internal fun CubeColor.toStickerColor(): Color =
  when (this) {
    CubeColor.WHITE -> CubeStickerColors.White
    CubeColor.YELLOW -> CubeStickerColors.Yellow
    CubeColor.GREEN -> CubeStickerColors.Green
    CubeColor.BLUE -> CubeStickerColors.Blue
    CubeColor.RED -> CubeStickerColors.Red
    CubeColor.ORANGE -> CubeStickerColors.Orange
  }

internal fun DrawScope.drawCubeFace(
  stickers: List<CubeColor>,
  topLeft: Offset,
  faceSizePx: Float,
  facePaddingPx: Float,
  stickerSizePx: Float,
  stickerGapPx: Float,
  faceCornerPx: Float,
  stickerCornerPx: Float,
  faceFrameColor: Color,
  borderStroke: Stroke?,
) {
  drawRoundRect(
    color = faceFrameColor,
    topLeft = topLeft,
    size = Size(faceSizePx, faceSizePx),
    cornerRadius = CornerRadius(faceCornerPx, faceCornerPx),
  )
  if (borderStroke != null) {
    val halfStroke = borderStroke.width / 2f
    val insetSize = (faceSizePx - borderStroke.width).coerceAtLeast(0f)
    drawRoundRect(
      color = CubeFrameColors.DarkBorder,
      topLeft = Offset(topLeft.x + halfStroke, topLeft.y + halfStroke),
      size = Size(insetSize, insetSize),
      cornerRadius = CornerRadius((faceCornerPx - halfStroke).coerceAtLeast(0f)),
      style = borderStroke,
    )
  }

  val stickerSize = Size(stickerSizePx, stickerSizePx)
  val stickerCorner = CornerRadius(stickerCornerPx, stickerCornerPx)
  for (index in stickers.indices) {
    val stickerRow = index / CUBE_FACE_GRID_SIZE
    val stickerCol = index % CUBE_FACE_GRID_SIZE
    val stickerLeft = topLeft.x + facePaddingPx + stickerCol * (stickerSizePx + stickerGapPx)
    val stickerTop = topLeft.y + facePaddingPx + stickerRow * (stickerSizePx + stickerGapPx)
    drawRoundRect(
      color = stickers[index].toStickerColor(),
      topLeft = Offset(stickerLeft, stickerTop),
      size = stickerSize,
      cornerRadius = stickerCorner,
    )
  }
}

/**
 * Builds and memoizes the 4 directional cube-rotation [CustomAccessibilityAction]s plus the
 * conditional orientation/zoom reset action shared by [Cube3DCanvas] and [CubeSingleFaceCanvas].
 */
@Composable
internal fun rememberCubeRotationAccessibilityActions(
  isResetEnabled: Boolean,
  onRotate: (CubeSwipeDirection) -> Unit,
  onReset: () -> Unit,
): List<CustomAccessibilityAction> {
  val rotateLeftLabel = stringResource(R.string.scrambler_cube_rotate_left_action)
  val rotateRightLabel = stringResource(R.string.scrambler_cube_rotate_right_action)
  val rotateUpLabel = stringResource(R.string.scrambler_cube_rotate_up_action)
  val rotateDownLabel = stringResource(R.string.scrambler_cube_rotate_down_action)
  val resetLabel = stringResource(R.string.scrambler_cube_reset_orientation_cd)
  val currentOnRotate by rememberUpdatedState(onRotate)
  val currentOnReset by rememberUpdatedState(onReset)

  return remember(
    rotateLeftLabel,
    rotateRightLabel,
    rotateUpLabel,
    rotateDownLabel,
    resetLabel,
    isResetEnabled,
  ) {
    buildList {
      add(
        CustomAccessibilityAction(rotateLeftLabel) {
          currentOnRotate(CubeSwipeDirection.LEFT)
          true
        },
      )
      add(
        CustomAccessibilityAction(rotateRightLabel) {
          currentOnRotate(CubeSwipeDirection.RIGHT)
          true
        },
      )
      add(
        CustomAccessibilityAction(rotateUpLabel) {
          currentOnRotate(CubeSwipeDirection.UP)
          true
        },
      )
      add(
        CustomAccessibilityAction(rotateDownLabel) {
          currentOnRotate(CubeSwipeDirection.DOWN)
          true
        },
      )
      if (isResetEnabled) {
        add(
          CustomAccessibilityAction(resetLabel) {
            currentOnReset()
            true
          },
        )
      }
    }
  }
}
