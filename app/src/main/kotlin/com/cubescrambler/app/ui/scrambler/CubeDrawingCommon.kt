package com.cubescrambler.app.ui.scrambler

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import com.cubescrambler.app.R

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
