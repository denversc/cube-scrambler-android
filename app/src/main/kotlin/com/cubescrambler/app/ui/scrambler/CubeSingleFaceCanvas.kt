package com.cubescrambler.app.ui.scrambler

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cubescrambler.app.R
import com.cubescrambler.app.ui.theme.CubeFrameColors
import com.cubescrambler.cube.CubeState
import com.cubescrambler.cube.Face
import kotlin.math.abs
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val BASE_MAX_FACE_SIZE_DP = 180f
private const val BASE_PEEK_THICKNESS_DP = 8f
private const val BASE_PEEK_GAP_DP = 6f
private const val DRAG_LOCK_THRESHOLD_DP = 6f
private const val SWIPE_COMMIT_FRACTION = 0.22f

private fun Path.buildProjectedRoundedQuad(corners: List<ProjectedRoundedCorner>) {
  reset()
  val first = corners[0]
  moveTo(first.before.x, first.before.y)
  for (corner in corners) {
    lineTo(corner.before.x, corner.before.y)
    quadraticTo(corner.control.x, corner.control.y, corner.after.x, corner.after.y)
  }
  close()
}

private fun Color.shaded(factor: Float): Color =
  Color(
    red = (red * factor).coerceIn(0f, 1f),
    green = (green * factor).coerceIn(0f, 1f),
    blue = (blue * factor).coerceIn(0f, 1f),
    alpha = alpha,
  )

private fun DrawScope.drawProjectedHingeFace(
  projectedFace: ProjectedHingeFace,
  faceFrameColor: Color,
  borderStroke: Stroke?,
  scratchPath: Path,
) {
  scratchPath.buildProjectedRoundedQuad(projectedFace.frameCorners)
  drawPath(path = scratchPath, color = faceFrameColor.shaded(projectedFace.shade))
  if (borderStroke != null) {
    drawPath(
      path = scratchPath,
      color = CubeFrameColors.DarkBorder.shaded(projectedFace.shade),
      style = borderStroke,
    )
  }
  for (sticker in projectedFace.stickers) {
    scratchPath.buildProjectedRoundedQuad(sticker.corners)
    drawPath(path = scratchPath, color = sticker.color.toStickerColor().shaded(projectedFace.shade))
  }
}

private fun DrawScope.drawProjectedPeekStrip(
  strip: ProjectedPeekStrip,
  scratchPath: Path,
  peekBorderColor: Color,
  peekBorderStroke: Stroke,
) {
  scratchPath.buildProjectedRoundedQuad(strip.corners)
  val base = strip.color.toStickerColor().shaded(strip.shade)
  drawPath(path = scratchPath, color = base.copy(alpha = strip.alpha))
  drawPath(
    path = scratchPath,
    color = peekBorderColor.shaded(strip.shade).copy(alpha = peekBorderColor.alpha * strip.alpha),
    style = peekBorderStroke,
  )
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
  reservedHeaderHeight: Dp,
): SingleFaceGeometry {
  val baseTotal = BASE_MAX_FACE_SIZE_DP.dp + (BASE_PEEK_THICKNESS_DP.dp + BASE_PEEK_GAP_DP.dp) * 2
  val widthBound = if (availableWidth > 0.dp) availableWidth else baseTotal
  val heightBound =
    if (availableHeight != Dp.Unspecified && availableHeight > 0.dp) {
      (availableHeight - reservedHeaderHeight).coerceAtLeast(80.dp)
    } else {
      baseTotal
    }
  val maxTotal = minOf(widthBound, heightBound)
  val effectiveScale = (maxTotal / baseTotal).coerceAtLeast(0.1f)

  val peekThickness = BASE_PEEK_THICKNESS_DP.dp * effectiveScale
  val peekGap = BASE_PEEK_GAP_DP.dp * effectiveScale
  val faceSize = (BASE_MAX_FACE_SIZE_DP.dp * effectiveScale).coerceAtLeast(60.dp)
  val facePadding = faceSize * 0.055f
  val stickerGap = faceSize * 0.035f
  val stickerSize =
    ((faceSize - facePadding * 2 - stickerGap * (SINGLE_FACE_GRID_SIZE - 1)) /
        SINGLE_FACE_GRID_SIZE)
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
 * that roll the outgoing face and incoming adjacent face together in true 3D perspective (`x`,
 * `x'`, `y`, `y'`).
 */
@Composable
fun CubeSingleFaceCanvas(
  cubeState: CubeState,
  generationId: Long,
  isDarkTheme: Boolean,
  modifier: Modifier = Modifier,
  availableWidth: Dp = 300.dp,
  availableHeight: Dp = Dp.Unspecified,
) {
  var orientedState by remember(cubeState, generationId) { mutableStateOf(cubeState) }
  var activeSwipeDirection by remember { mutableStateOf<CubeSwipeDirection?>(null) }
  var pendingCommitDirection by remember { mutableStateOf<CubeSwipeDirection?>(null) }
  var hingeJob by remember { mutableStateOf<Job?>(null) }
  val isRotated = orientedState != cubeState || pendingCommitDirection != null
  val coroutineScope = rememberCoroutineScope()
  val hingeProgressAnim = remember { Animatable(0f) }
  val scratchPath = remember { Path() }

  fun snapProgressToZero() {
    coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) { hingeProgressAnim.snapTo(0f) }
  }

  fun flushPendingCommit() {
    val pending = pendingCommitDirection
    hingeJob?.cancel()
    hingeJob = null
    if (pending != null) {
      orientedState = orientedState.apply(swipeDirectionToRotation(pending))
      pendingCommitDirection = null
    }
    activeSwipeDirection = null
    snapProgressToZero()
  }

  LaunchedEffect(cubeState, generationId) {
    hingeJob?.cancel()
    hingeJob = null
    pendingCommitDirection = null
    activeSwipeDirection = null
    hingeProgressAnim.snapTo(0f)
  }

  fun commitSwipe(direction: CubeSwipeDirection, fromCurrentDrag: Boolean) {
    if (!fromCurrentDrag) {
      flushPendingCommit()
    } else {
      hingeJob?.cancel()
      hingeJob = null
    }
    activeSwipeDirection = direction
    pendingCommitDirection = direction
    val job = coroutineScope.launch {
      hingeProgressAnim.animateTo(
        targetValue = 1f,
        animationSpec =
          spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
          ),
      )
      // Incoming face at progress == 1f is pixel-identical to the new FRONT face at 0f.
      orientedState = orientedState.apply(swipeDirectionToRotation(direction))
      pendingCommitDirection = null
      activeSwipeDirection = null
      hingeProgressAnim.snapTo(0f)
    }
    hingeJob = job
  }

  fun settleBackToRest() {
    hingeJob?.cancel()
    hingeJob = coroutineScope.launch {
      hingeProgressAnim.animateTo(
        targetValue = 0f,
        animationSpec =
          spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
          ),
      )
      activeSwipeDirection = null
    }
  }

  fun resetOrientation() {
    hingeJob?.cancel()
    hingeJob = null
    pendingCommitDirection = null
    activeSwipeDirection = null
    orientedState = cubeState
    snapProgressToZero()
  }

  val hintText = stringResource(R.string.scrambler_cube_swipe_hint)
  val hintStyle = MaterialTheme.typography.labelSmall
  val hintSize = rememberMeasuredHintSize(hintText = hintText, style = hintStyle)
  val stackedHeaderHeight =
    maxOf(CUBE_HEADER_RESET_BUTTON_SIZE, hintSize.height) + CUBE_HEADER_STACKED_GAP
  val (geometry, overlayHeader) =
    remember(availableWidth, availableHeight, hintSize, stackedHeaderHeight) {
      val overlaidGeometry =
        calculateSingleFaceGeometry(
          availableWidth = availableWidth,
          availableHeight = availableHeight,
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
          reservedHeaderHeight = stackedHeaderHeight,
        ) to false
      }
    }
  val density = LocalDensity.current
  val faceSizePx = with(density) { geometry.faceSize.toPx() }
  val dragLockThresholdPx = with(density) { DRAG_LOCK_THRESHOLD_DP.dp.toPx() }

  val canonicalStickerCodes = remember(cubeState) { cubeState.toStickerCodes() }
  val description = stringResource(R.string.scrambler_cube_single_face_cd)
  val resetLabel = stringResource(R.string.scrambler_cube_reset_orientation_cd)
  val accessibilityActions =
    rememberCubeRotationAccessibilityActions(
      isResetEnabled = isRotated,
      onRotate = { direction -> commitSwipe(direction, fromCurrentDrag = false) },
      onReset = ::resetOrientation,
    )
  val faceFrameColor = if (isDarkTheme) CubeFrameColors.DarkFrame else CubeFrameColors.LightFrame

  val headerModifier =
    if (availableHeight != Dp.Unspecified && availableHeight > 0.dp) {
      modifier.heightIn(min = availableHeight)
    } else {
      modifier
    }

  CubeInteractiveHeaderLayout(
    hintText = hintText,
    hintStyle = hintStyle,
    resetContentDescription = resetLabel,
    resetEnabled = isRotated,
    resetTestTag = ScramblerTestTags.CUBE_SINGLE_FACE_RESET,
    onResetClick = ::resetOrientation,
    overlayHeader = overlayHeader,
    modifier = headerModifier,
    overlayTopPadding = 0.dp,
    hintHeight = hintSize.height,
  ) {
    Box(
      modifier =
        Modifier.size(geometry.totalSize)
          .pointerInput(faceSizePx) {
            var totalDragX = 0f
            var totalDragY = 0f
            var lockedHorizontal: Boolean? = null

            detectDragGestures(
              onDragStart = {
                flushPendingCommit()
                totalDragX = 0f
                totalDragY = 0f
                lockedHorizontal = null
              },
              onDragCancel = {
                totalDragX = 0f
                totalDragY = 0f
                lockedHorizontal = null
                settleBackToRest()
              },
              onDragEnd = {
                val dragDir = activeSwipeDirection
                val progress = hingeProgressAnim.value
                totalDragX = 0f
                totalDragY = 0f
                lockedHorizontal = null

                if (dragDir != null && progress >= SWIPE_COMMIT_FRACTION) {
                  commitSwipe(dragDir, fromCurrentDrag = true)
                } else {
                  settleBackToRest()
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
                val direction: CubeSwipeDirection?
                val progress: Float
                when (lockedHorizontal) {
                  true -> {
                    direction =
                      if (totalDragX <= 0f) CubeSwipeDirection.LEFT else CubeSwipeDirection.RIGHT
                    progress = (abs(totalDragX) / faceSizePx).coerceIn(0f, 1f)
                  }
                  false -> {
                    direction =
                      if (totalDragY <= 0f) CubeSwipeDirection.UP else CubeSwipeDirection.DOWN
                    progress = (abs(totalDragY) / faceSizePx).coerceIn(0f, 1f)
                  }
                  null -> {
                    direction = null
                    progress = 0f
                  }
                }
                if (direction != null) {
                  activeSwipeDirection = direction
                  coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    hingeProgressAnim.snapTo(progress)
                  }
                }
              },
            )
          }
          .testTag(ScramblerTestTags.CUBE_SINGLE_FACE)
          .semantics {
            contentDescription = description
            cubeStickerCodes = canonicalStickerCodes
            customActions = accessibilityActions
          },
      contentAlignment = Alignment.Center,
    ) {
      Canvas(modifier = Modifier.size(geometry.totalSize)) {
        val peekThicknessPx = geometry.peekThickness.toPx()
        val peekGapPx = geometry.peekGap.toPx()
        val faceOffsetPx = peekThicknessPx + peekGapPx
        val faceSizePxLocal = geometry.faceSize.toPx()
        val facePaddingPx = geometry.facePadding.toPx()
        val stickerSizePx = geometry.stickerSize.toPx()
        val stickerGapPx = geometry.stickerGap.toPx()
        val faceCornerPx = geometry.faceCornerRadius.toPx()
        val stickerCornerPx = geometry.stickerCornerRadius.toPx()
        val borderStroke = if (isDarkTheme) Stroke(width = 1.dp.toPx()) else null
        val peekBorderColor =
          if (isDarkTheme) CubeFrameColors.DarkBorder
          else CubeFrameColors.LightFrame.copy(alpha = 0.26f)
        val peekBorderStroke = Stroke(width = 1.dp.toPx())
        val dir = activeSwipeDirection
        val progress = hingeProgressAnim.value
        val centerX = size.width / 2f
        val centerY = size.height / 2f

        if (dir == null || progress <= 0.001f) {
          // Resting peek strips around the flat face.
          val restingStrips =
            computeRestingPeekStrips(
              cubeState = orientedState,
              faceOffsetPx = faceOffsetPx,
              faceSizePx = faceSizePxLocal,
              facePaddingPx = facePaddingPx,
              stickerSizePx = stickerSizePx,
              stickerGapPx = stickerGapPx,
              peekThicknessPx = peekThicknessPx,
              peekGapPx = peekGapPx,
            )
          for (strip in restingStrips) {
            drawProjectedPeekStrip(strip, scratchPath, peekBorderColor, peekBorderStroke)
          }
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
        } else {
          // 1. In-line Flow strips tucked cleanly behind the cube edges.
          val inlineStrips =
            computeFlowInlineStrips(
              cubeState = orientedState,
              direction = dir,
              progress = progress,
              faceOffsetPx = faceOffsetPx,
              faceSizePx = faceSizePxLocal,
              facePaddingPx = facePaddingPx,
              stickerSizePx = stickerSizePx,
              stickerGapPx = stickerGapPx,
              peekThicknessPx = peekThicknessPx,
              peekGapPx = peekGapPx,
            )
          for (strip in inlineStrips) {
            drawProjectedPeekStrip(strip, scratchPath, peekBorderColor, peekBorderStroke)
          }

          // 2. Perpendicular Orbit strips rotating in 3D along the turn axis.
          val orbitStrips =
            computeOrbitPerpendicularStrips(
              cubeState = orientedState,
              direction = dir,
              progress = progress,
              faceSizePx = faceSizePxLocal,
              canvasCenterX = centerX,
              canvasCenterY = centerY,
              facePaddingPx = facePaddingPx,
              stickerSizePx = stickerSizePx,
              stickerGapPx = stickerGapPx,
              peekThicknessPx = peekThicknessPx,
              peekGapPx = peekGapPx,
            )
          for (strip in orbitStrips) {
            drawProjectedPeekStrip(strip, scratchPath, peekBorderColor, peekBorderStroke)
          }

          // 3. The two 3D rolling cube faces on top.
          val projectedFaces =
            projectHingeFaces(
              cubeState = orientedState,
              direction = dir,
              progress = progress,
              faceSizePx = faceSizePxLocal,
              canvasCenterX = centerX,
              canvasCenterY = centerY,
              faceCornerRadiusPx = faceCornerPx,
              facePaddingPx = facePaddingPx,
              stickerSizePx = stickerSizePx,
              stickerGapPx = stickerGapPx,
              stickerCornerRadiusPx = stickerCornerPx,
            )
          for (projectedFace in projectedFaces) {
            drawProjectedHingeFace(
              projectedFace = projectedFace,
              faceFrameColor = faceFrameColor,
              borderStroke = borderStroke,
              scratchPath = scratchPath,
            )
          }
        }
      }
    }
  }
}
