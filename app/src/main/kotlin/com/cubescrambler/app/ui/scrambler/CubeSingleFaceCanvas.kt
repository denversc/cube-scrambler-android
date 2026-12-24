package com.cubescrambler.app.ui.scrambler

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cubescrambler.app.R
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.ui.theme.CubeFrameColors
import com.cubescrambler.cube.CubeState
import com.cubescrambler.cube.Face
import com.cubescrambler.cube.Move
import kotlin.math.abs
import kotlinx.coroutines.launch

private const val FACE_GRID_SIZE = 3
private const val BASE_MAX_FACE_SIZE_DP = 180f
private const val BASE_PEEK_THICKNESS_DP = 8f
private const val BASE_PEEK_GAP_DP = 6f
private const val DRAG_LOCK_THRESHOLD_DP = 6f
private const val SWIPE_COMMIT_FRACTION = 0.22f
private const val MAX_DRAG_TILT_DEGREES = 32f
private const val SNAP_ENTRY_DEGREES = 38f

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

private data class SingleFaceGeometry(
  val faceSize: Dp,
  val stickerSize: Dp,
  val stickerGap: Dp,
  val facePadding: Dp,
  val faceCornerRadius: Dp,
  val stickerCornerRadius: Dp,
  val peekThickness: Dp,
  val peekGap: Dp,
) {
  val totalSize: Dp = faceSize + (peekThickness + peekGap) * 2
}

private fun calculateSingleFaceGeometry(
  availableWidth: Dp,
  availableHeight: Dp,
  cubeScale: Int,
  reservedHeaderHeight: Dp,
): SingleFaceGeometry {
  val userScale =
    cubeScale.coerceIn(AppSettings.MIN_SCALE, AppSettings.MAX_SCRAMBLER_CUBE_SCALE) / 100f
  val baseTotal = BASE_MAX_FACE_SIZE_DP.dp + (BASE_PEEK_THICKNESS_DP.dp + BASE_PEEK_GAP_DP.dp) * 2
  val widthBound = if (availableWidth > 0.dp) availableWidth else baseTotal
  val heightBound =
    if (availableHeight != Dp.Unspecified && availableHeight > 0.dp) {
      (availableHeight - reservedHeaderHeight).coerceAtLeast(80.dp)
    } else {
      baseTotal
    }
  val maxTotal = minOf(widthBound, heightBound)
  val fitScale = if (baseTotal > maxTotal) maxTotal / baseTotal else 1f
  val effectiveScale = (fitScale * userScale).coerceAtMost(maxTotal / baseTotal)

  val peekThickness = BASE_PEEK_THICKNESS_DP.dp * effectiveScale
  val peekGap = BASE_PEEK_GAP_DP.dp * effectiveScale
  val faceSize = (BASE_MAX_FACE_SIZE_DP.dp * effectiveScale).coerceAtLeast(60.dp)
  val facePadding = faceSize * 0.055f
  val stickerGap = faceSize * 0.035f
  val stickerSize =
    ((faceSize - facePadding * 2 - stickerGap * (FACE_GRID_SIZE - 1)) / FACE_GRID_SIZE)
      .coerceAtLeast(4.dp)

  return SingleFaceGeometry(
    faceSize = faceSize,
    stickerSize = stickerSize,
    stickerGap = stickerGap,
    facePadding = facePadding,
    faceCornerRadius = faceSize * 0.06f,
    stickerCornerRadius = stickerSize * 0.16f,
    peekThickness = peekThickness,
    peekGap = peekGap,
  )
}

/**
 * Renders a single 3x3 face of [cubeState] with adjacent-face edge peek strips and swipe gestures
 * that apply whole-cube rotations (`x`, `x'`, `y`, `y'`).
 */
@Composable
fun CubeSingleFaceCanvas(
  cubeState: CubeState,
  generationId: Long,
  cubeScale: Int,
  isDarkTheme: Boolean,
  modifier: Modifier = Modifier,
  availableWidth: Dp = 300.dp,
  availableHeight: Dp = Dp.Unspecified,
) {
  var orientedState by remember(cubeState, generationId) { mutableStateOf(cubeState) }
  val isRotated = orientedState != cubeState
  val coroutineScope = rememberCoroutineScope()

  val rotationXAnim = remember { Animatable(0f) }
  val rotationYAnim = remember { Animatable(0f) }

  LaunchedEffect(cubeState, generationId) {
    rotationXAnim.snapTo(0f)
    rotationYAnim.snapTo(0f)
  }

  fun rotate(direction: CubeSwipeDirection) {
    val move = swipeDirectionToRotation(direction)
    orientedState = orientedState.apply(move)
    coroutineScope.launch {
      when (direction) {
        CubeSwipeDirection.LEFT -> {
          rotationXAnim.snapTo(0f)
          rotationYAnim.snapTo(SNAP_ENTRY_DEGREES)
          rotationYAnim.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
        }
        CubeSwipeDirection.RIGHT -> {
          rotationXAnim.snapTo(0f)
          rotationYAnim.snapTo(-SNAP_ENTRY_DEGREES)
          rotationYAnim.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
        }
        CubeSwipeDirection.UP -> {
          rotationYAnim.snapTo(0f)
          rotationXAnim.snapTo(-SNAP_ENTRY_DEGREES)
          rotationXAnim.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
        }
        CubeSwipeDirection.DOWN -> {
          rotationYAnim.snapTo(0f)
          rotationXAnim.snapTo(SNAP_ENTRY_DEGREES)
          rotationXAnim.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
        }
      }
    }
  }

  fun resetOrientation() {
    orientedState = cubeState
    coroutineScope.launch {
      launch { rotationXAnim.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
      launch { rotationYAnim.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
    }
  }

  val hintText = stringResource(R.string.scrambler_cube_swipe_hint)
  val hintStyle = MaterialTheme.typography.labelSmall
  val hintSize = rememberMeasuredHintSize(hintText = hintText, style = hintStyle)
  val stackedHeaderHeight =
    maxOf(CUBE_HEADER_RESET_BUTTON_SIZE, hintSize.height) + CUBE_HEADER_STACKED_GAP
  val (geometry, overlayHeader) =
    remember(availableWidth, availableHeight, cubeScale, hintSize, stackedHeaderHeight) {
      val overlaidGeometry =
        calculateSingleFaceGeometry(
          availableWidth = availableWidth,
          availableHeight = availableHeight,
          cubeScale = cubeScale,
          reservedHeaderHeight = 0.dp,
        )
      if (
        hasSquareOverlayClearance(
          availableWidth = availableWidth,
          canvasSize = overlaidGeometry.totalSize,
          hintWidth = hintSize.width,
        )
      ) {
        overlaidGeometry to true
      } else {
        calculateSingleFaceGeometry(
          availableWidth = availableWidth,
          availableHeight = availableHeight,
          cubeScale = cubeScale,
          reservedHeaderHeight = stackedHeaderHeight,
        ) to false
      }
    }
  val density = LocalDensity.current
  val faceSizePx = with(density) { geometry.faceSize.toPx() }
  val dragLockThresholdPx = with(density) { DRAG_LOCK_THRESHOLD_DP.dp.toPx() }
  val commitThresholdPx = (faceSizePx * SWIPE_COMMIT_FRACTION).coerceAtLeast(36f)
  val cameraDistancePx = with(density) { 10f * this.density * 4f }

  val canonicalStickerCodes = remember(cubeState) { cubeState.toStickerCodes() }
  val description = stringResource(R.string.scrambler_cube_single_face_cd)
  val rotateLeftLabel = stringResource(R.string.scrambler_cube_rotate_left_action)
  val rotateRightLabel = stringResource(R.string.scrambler_cube_rotate_right_action)
  val rotateUpLabel = stringResource(R.string.scrambler_cube_rotate_up_action)
  val rotateDownLabel = stringResource(R.string.scrambler_cube_rotate_down_action)
  val resetLabel = stringResource(R.string.scrambler_cube_reset_orientation_cd)
  val faceFrameColor = if (isDarkTheme) CubeFrameColors.DarkFrame else CubeFrameColors.LightFrame

  CubeInteractiveHeaderLayout(
    hintText = hintText,
    hintStyle = hintStyle,
    resetContentDescription = resetLabel,
    resetEnabled = isRotated,
    resetTestTag = ScramblerTestTags.CUBE_SINGLE_FACE_RESET,
    onResetClick = ::resetOrientation,
    overlayHeader = overlayHeader,
    modifier = modifier,
    overlayTopPadding = 0.dp,
  ) {
    Box(
      modifier =
        Modifier.size(geometry.totalSize)
          .pointerInput(faceSizePx, commitThresholdPx) {
            var totalDragX = 0f
            var totalDragY = 0f
            var lockedHorizontal: Boolean? = null

            detectDragGestures(
              onDragStart = {
                totalDragX = 0f
                totalDragY = 0f
                lockedHorizontal = null
              },
              onDragCancel = {
                totalDragX = 0f
                totalDragY = 0f
                lockedHorizontal = null
                coroutineScope.launch {
                  launch { rotationXAnim.animateTo(0f, spring(stiffness = Spring.StiffnessMedium)) }
                  launch { rotationYAnim.animateTo(0f, spring(stiffness = Spring.StiffnessMedium)) }
                }
              },
              onDragEnd = {
                val direction =
                  when (lockedHorizontal) {
                    true ->
                      when {
                        totalDragX <= -commitThresholdPx -> CubeSwipeDirection.LEFT
                        totalDragX >= commitThresholdPx -> CubeSwipeDirection.RIGHT
                        else -> null
                      }
                    false ->
                      when {
                        totalDragY <= -commitThresholdPx -> CubeSwipeDirection.UP
                        totalDragY >= commitThresholdPx -> CubeSwipeDirection.DOWN
                        else -> null
                      }
                    null -> null
                  }
                totalDragX = 0f
                totalDragY = 0f
                lockedHorizontal = null

                if (direction != null) {
                  rotate(direction)
                } else {
                  coroutineScope.launch {
                    launch {
                      rotationXAnim.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                    }
                    launch {
                      rotationYAnim.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                    }
                  }
                }
              },
              onDrag = { change, dragAmount ->
                change.consume()
                totalDragX += dragAmount.x
                totalDragY += dragAmount.y
                if (
                  lockedHorizontal == null &&
                    (abs(totalDragX) > dragLockThresholdPx || abs(totalDragY) > dragLockThresholdPx)
                ) {
                  lockedHorizontal = abs(totalDragX) >= abs(totalDragY)
                }
                coroutineScope.launch {
                  when (lockedHorizontal) {
                    true -> {
                      val fraction = (totalDragX / faceSizePx).coerceIn(-1f, 1f)
                      rotationXAnim.snapTo(0f)
                      rotationYAnim.snapTo(fraction * MAX_DRAG_TILT_DEGREES)
                    }
                    false -> {
                      val fraction = (totalDragY / faceSizePx).coerceIn(-1f, 1f)
                      rotationYAnim.snapTo(0f)
                      rotationXAnim.snapTo(-fraction * MAX_DRAG_TILT_DEGREES)
                    }
                    null -> Unit
                  }
                }
              },
            )
          }
          .testTag(ScramblerTestTags.CUBE_SINGLE_FACE)
          .semantics {
            contentDescription = description
            cubeStickerCodes = canonicalStickerCodes
            customActions = buildList {
              add(
                CustomAccessibilityAction(rotateLeftLabel) {
                  rotate(CubeSwipeDirection.LEFT)
                  true
                },
              )
              add(
                CustomAccessibilityAction(rotateRightLabel) {
                  rotate(CubeSwipeDirection.RIGHT)
                  true
                },
              )
              add(
                CustomAccessibilityAction(rotateUpLabel) {
                  rotate(CubeSwipeDirection.UP)
                  true
                },
              )
              add(
                CustomAccessibilityAction(rotateDownLabel) {
                  rotate(CubeSwipeDirection.DOWN)
                  true
                },
              )
              if (isRotated) {
                add(
                  CustomAccessibilityAction(resetLabel) {
                    resetOrientation()
                    true
                  },
                )
              }
            }
          },
      contentAlignment = Alignment.Center,
    ) {
      Canvas(
        modifier =
          Modifier.size(geometry.totalSize).graphicsLayer {
            rotationX = rotationXAnim.value
            rotationY = rotationYAnim.value
            cameraDistance = cameraDistancePx
          },
      ) {
        val peekThicknessPx = geometry.peekThickness.toPx()
        val peekGapPx = geometry.peekGap.toPx()
        val faceOffsetPx = peekThicknessPx + peekGapPx
        val faceSizePxLocal = geometry.faceSize.toPx()
        val facePaddingPx = geometry.facePadding.toPx()
        val stickerSizePx = geometry.stickerSize.toPx()
        val stickerGapPx = geometry.stickerGap.toPx()
        val faceCornerPx = geometry.faceCornerRadius.toPx()
        val stickerCornerPx = geometry.stickerCornerRadius.toPx()
        val peekCorner = CornerRadius(peekThicknessPx / 2f, peekThicknessPx / 2f)
        val borderStroke = if (isDarkTheme) Stroke(width = 1.dp.toPx()) else null

        drawCubeFace(
          stickers = orientedState.face(Face.FRONT),
          topLeft = Offset(faceOffsetPx, faceOffsetPx),
          faceSizePx = faceSizePxLocal,
          facePaddingPx = facePaddingPx,
          stickerSizePx = stickerSizePx,
          stickerGapPx = stickerGapPx,
          faceCornerPx = faceCornerPx,
          stickerCornerPx = stickerCornerPx,
          faceFrameColor = faceFrameColor,
          borderStroke = borderStroke,
        )

        // Adjacent face edge peek strips so users can see neighboring sticker colors before
        // swiping.
        val upFace = orientedState.face(Face.UP)
        val downFace = orientedState.face(Face.DOWN)
        val leftFace = orientedState.face(Face.LEFT)
        val rightFace = orientedState.face(Face.RIGHT)

        for (i in 0 until FACE_GRID_SIZE) {
          val trackOffset = faceOffsetPx + facePaddingPx + i * (stickerSizePx + stickerGapPx)

          // Top edge: UP face bottom row (6, 7, 8)
          drawRoundRect(
            color = upFace[6 + i].toStickerColor(),
            topLeft = Offset(trackOffset, 0f),
            size = Size(stickerSizePx, peekThicknessPx),
            cornerRadius = peekCorner,
          )
          // Bottom edge: DOWN face top row (0, 1, 2)
          drawRoundRect(
            color = downFace[i].toStickerColor(),
            topLeft = Offset(trackOffset, faceOffsetPx + faceSizePxLocal + peekGapPx),
            size = Size(stickerSizePx, peekThicknessPx),
            cornerRadius = peekCorner,
          )
          // Left edge: LEFT face right column (2, 5, 8)
          drawRoundRect(
            color = leftFace[i * FACE_GRID_SIZE + 2].toStickerColor(),
            topLeft = Offset(0f, trackOffset),
            size = Size(peekThicknessPx, stickerSizePx),
            cornerRadius = peekCorner,
          )
          // Right edge: RIGHT face left column (0, 3, 6)
          drawRoundRect(
            color = rightFace[i * FACE_GRID_SIZE].toStickerColor(),
            topLeft = Offset(faceOffsetPx + faceSizePxLocal + peekGapPx, trackOffset),
            size = Size(peekThicknessPx, stickerSizePx),
            cornerRadius = peekCorner,
          )
        }
      }
    }
  }
}
