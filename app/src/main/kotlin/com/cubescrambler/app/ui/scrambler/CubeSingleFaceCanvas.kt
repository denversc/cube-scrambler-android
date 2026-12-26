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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val FACE_GRID_SIZE = 3
private const val BASE_MAX_FACE_SIZE_DP = 180f
private const val BASE_PEEK_THICKNESS_DP = 8f
private const val BASE_PEEK_GAP_DP = 6f
private const val DRAG_LOCK_THRESHOLD_DP = 6f
private const val SWIPE_COMMIT_FRACTION = 0.22f
private const val PEEK_FADE_END_PROGRESS = 0.25f
private const val HINGE_MIN_SHADE = 0.68f
internal const val SINGLE_FACE_HINGE_CAMERA_DISTANCE = 5.0f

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

private data class HingeFaceBasis(
  val face: Face,
  val center: Vec3,
  val right: Vec3,
  val down: Vec3,
  val normal: Vec3,
)

private val HINGE_FACE_BASES: Map<Face, HingeFaceBasis> =
  mapOf(
    Face.FRONT to
      HingeFaceBasis(
        face = Face.FRONT,
        center = Vec3(0f, 0f, 1f),
        right = Vec3(1f, 0f, 0f),
        down = Vec3(0f, -1f, 0f),
        normal = Vec3(0f, 0f, 1f),
      ),
    Face.RIGHT to
      HingeFaceBasis(
        face = Face.RIGHT,
        center = Vec3(1f, 0f, 0f),
        right = Vec3(0f, 0f, -1f),
        down = Vec3(0f, -1f, 0f),
        normal = Vec3(1f, 0f, 0f),
      ),
    Face.LEFT to
      HingeFaceBasis(
        face = Face.LEFT,
        center = Vec3(-1f, 0f, 0f),
        right = Vec3(0f, 0f, 1f),
        down = Vec3(0f, -1f, 0f),
        normal = Vec3(-1f, 0f, 0f),
      ),
    Face.DOWN to
      HingeFaceBasis(
        face = Face.DOWN,
        center = Vec3(0f, -1f, 0f),
        right = Vec3(1f, 0f, 0f),
        down = Vec3(0f, 0f, -1f),
        normal = Vec3(0f, -1f, 0f),
      ),
    Face.UP to
      HingeFaceBasis(
        face = Face.UP,
        center = Vec3(0f, 1f, 0f),
        right = Vec3(1f, 0f, 0f),
        down = Vec3(0f, 0f, 1f),
        normal = Vec3(0f, 1f, 0f),
      ),
  )

/** Perspective-projected face participating in the two-face 3D hinge roll. */
internal data class ProjectedHingeFace(
  val face: Face,
  val centerZ: Float,
  val shade: Float,
  val frameCorners: List<ProjectedRoundedCorner>,
  val stickers: List<ProjectedRoundedSticker>,
)

private fun rotateForHinge(v: Vec3, direction: CubeSwipeDirection, progress: Float): Vec3 {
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

private fun projectRoundedRectOnHingeFace(
  basis: HingeFaceBasis,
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
    val world =
      Vec3(
        x = basis.center.x + basis.right.x * u + basis.down.x * v,
        y = basis.center.y + basis.right.y * u + basis.down.y * v,
        z = basis.center.z + basis.right.z * u + basis.down.z * v,
      )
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
      requireNotNull(HINGE_FACE_BASES[Face.FRONT]),
      requireNotNull(HINGE_FACE_BASES[incomingFaceForSwipe(direction)]),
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
          val row = index / FACE_GRID_SIZE
          val col = index % FACE_GRID_SIZE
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
  val userScale = cubeScale.coerceIn(AppSettings.MIN_SCALE, AppSettings.MAX_SCALE) / 100f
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
 * that roll the outgoing face and incoming adjacent face together in true 3D perspective (`x`,
 * `x'`, `y`, `y'`).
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
            customActions = buildList {
              add(
                CustomAccessibilityAction(rotateLeftLabel) {
                  commitSwipe(CubeSwipeDirection.LEFT, fromCurrentDrag = false)
                  true
                },
              )
              add(
                CustomAccessibilityAction(rotateRightLabel) {
                  commitSwipe(CubeSwipeDirection.RIGHT, fromCurrentDrag = false)
                  true
                },
              )
              add(
                CustomAccessibilityAction(rotateUpLabel) {
                  commitSwipe(CubeSwipeDirection.UP, fromCurrentDrag = false)
                  true
                },
              )
              add(
                CustomAccessibilityAction(rotateDownLabel) {
                  commitSwipe(CubeSwipeDirection.DOWN, fromCurrentDrag = false)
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
        val peekCorner = CornerRadius(peekThicknessPx / 2f, peekThicknessPx / 2f)
        val borderStroke = if (isDarkTheme) Stroke(width = 1.dp.toPx()) else null

        val dir = activeSwipeDirection
        val progress = hingeProgressAnim.value
        val peekAlpha = (1f - progress / PEEK_FADE_END_PROGRESS).coerceIn(0f, 1f)

        if (peekAlpha > 0.01f) {
          // Adjacent face edge peek strips so users can see neighboring sticker colors before
          // swiping; fade out smoothly as the 3D hinge opens.
          val upFace = orientedState.face(Face.UP)
          val downFace = orientedState.face(Face.DOWN)
          val leftFace = orientedState.face(Face.LEFT)
          val rightFace = orientedState.face(Face.RIGHT)

          for (i in 0 until FACE_GRID_SIZE) {
            val trackOffset = faceOffsetPx + facePaddingPx + i * (stickerSizePx + stickerGapPx)

            // Top edge: UP face bottom row (6, 7, 8)
            drawRoundRect(
              color = upFace[6 + i].toStickerColor().copy(alpha = peekAlpha),
              topLeft = Offset(trackOffset, 0f),
              size = Size(stickerSizePx, peekThicknessPx),
              cornerRadius = peekCorner,
            )
            // Bottom edge: DOWN face top row (0, 1, 2)
            drawRoundRect(
              color = downFace[i].toStickerColor().copy(alpha = peekAlpha),
              topLeft = Offset(trackOffset, faceOffsetPx + faceSizePxLocal + peekGapPx),
              size = Size(stickerSizePx, peekThicknessPx),
              cornerRadius = peekCorner,
            )
            // Left edge: LEFT face right column (2, 5, 8)
            drawRoundRect(
              color = leftFace[i * FACE_GRID_SIZE + 2].toStickerColor().copy(alpha = peekAlpha),
              topLeft = Offset(0f, trackOffset),
              size = Size(peekThicknessPx, stickerSizePx),
              cornerRadius = peekCorner,
            )
            // Right edge: RIGHT face left column (0, 3, 6)
            drawRoundRect(
              color = rightFace[i * FACE_GRID_SIZE].toStickerColor().copy(alpha = peekAlpha),
              topLeft = Offset(faceOffsetPx + faceSizePxLocal + peekGapPx, trackOffset),
              size = Size(peekThicknessPx, stickerSizePx),
              cornerRadius = peekCorner,
            )
          }
        }

        if (dir == null || progress <= 0.001f) {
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
          val projectedFaces =
            projectHingeFaces(
              cubeState = orientedState,
              direction = dir,
              progress = progress,
              faceSizePx = faceSizePxLocal,
              canvasCenterX = size.width / 2f,
              canvasCenterY = size.height / 2f,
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
