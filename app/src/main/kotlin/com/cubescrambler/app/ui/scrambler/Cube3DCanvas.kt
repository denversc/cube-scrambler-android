package com.cubescrambler.app.ui.scrambler

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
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
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val BASE_CANVAS_SIZE: Dp = 260.dp
private val MIN_CANVAS_SIZE: Dp = 80.dp
private val DARK_EDGE_STROKE_WIDTH: Dp = 1.dp
private val LIGHT_EDGE_STROKE_WIDTH: Dp = 0.75.dp
private val STROKE_MARGIN: Dp = 1.5.dp

private const val DRAG_DEGREES_PER_CANVAS_WIDTH: Float = 220f
private const val MAX_INERTIA_DEGREES_PER_SECOND: Float = 1_440f
private const val INERTIA_FRICTION_MULTIPLIER: Float = 2.2f
private const val ACCESSIBILITY_STEP_DEGREES: Float = 90f

private val LightEdgeHighlight: Color = Color.White.copy(alpha = 0.08f)

/**
 * Non-snapshot holder for the 3D cube's orbit angles so [rememberSaveable] preserves them across
 * tab switches and portrait/landscape rotations without recomposing parent layouts on every drag
 * frame.
 */
@Stable
internal class Cube3DAngleState(
  initialYawDegrees: Float = 0f,
  initialPitchDegrees: Float = 0f,
) {
  var yawDegrees: Float = normalizeYawDegrees(initialYawDegrees)
    private set

  var pitchDegrees: Float = clampPitchDegrees(initialPitchDegrees)
    private set

  fun update(yawDegrees: Float, pitchDegrees: Float) {
    this.yawDegrees = normalizeYawDegrees(yawDegrees)
    this.pitchDegrees = clampPitchDegrees(pitchDegrees)
  }

  fun reset() {
    yawDegrees = 0f
    pitchDegrees = 0f
  }

  companion object {
    val Saver: Saver<Cube3DAngleState, Any> =
      listSaver(
        save = { state -> listOf(state.yawDegrees, state.pitchDegrees) },
        restore = { saved -> Cube3DAngleState(saved[0], saved[1]) },
      )
  }
}

@Composable
internal fun rememberCube3DAngleState(): Cube3DAngleState =
  rememberSaveable(saver = Cube3DAngleState.Saver) { Cube3DAngleState() }

/**
 * Computes the square canvas size for the 3D cube at [cubeScale], matched to a `260.dp` base at
 * 100% and clamped to the enclosing card bounds so rotating corners never clip or trigger
 * scrolling.
 */
internal fun calculateCube3DCanvasSize(
  availableWidth: Dp,
  availableHeight: Dp,
  cubeScale: Int,
  reservedHeaderHeight: Dp = CUBE_HEADER_DEFAULT_STACKED_HEIGHT,
): Dp {
  val userScale = cubeScale.coerceIn(AppSettings.MIN_SCALE, AppSettings.MAX_SCALE) / 100f
  val widthBound = if (availableWidth > 0.dp) availableWidth else BASE_CANVAS_SIZE
  val heightBound =
    if (availableHeight != Dp.Unspecified && availableHeight > 0.dp) {
      (availableHeight - reservedHeaderHeight).coerceAtLeast(MIN_CANVAS_SIZE)
    } else {
      widthBound
    }
  val maxCanvas = minOf(widthBound, heightBound).coerceAtLeast(0.dp)
  val minCanvas = MIN_CANVAS_SIZE.coerceAtMost(maxCanvas)
  return (BASE_CANVAS_SIZE * userScale).coerceIn(minCanvas, maxCanvas)
}

private fun Color.withBrightness(factor: Float): Color =
  copy(
    red = (red * factor).coerceIn(0f, 1f),
    green = (green * factor).coerceIn(0f, 1f),
    blue = (blue * factor).coerceIn(0f, 1f),
  )

/**
 * Renders [cubeState] as a solid, opaque, perspective-projected 3D cube using Jetpack Compose
 * [Canvas]. Supports turntable orbit dragging with inertia, subtle directional shading, rounded
 * inset stickers, and reset to canonical WCA front (green front, white up) via button or
 * double-tap.
 */
@Composable
internal fun Cube3DCanvas(
  cubeState: CubeState,
  cubeScale: Int,
  isDarkTheme: Boolean,
  angleState: Cube3DAngleState,
  modifier: Modifier = Modifier,
  availableWidth: Dp = 300.dp,
  availableHeight: Dp = Dp.Unspecified,
) {
  val yawAnim = remember { Animatable(angleState.yawDegrees) }
  val pitchAnim = remember {
    Animatable(angleState.pitchDegrees).apply {
      updateBounds(lowerBound = CUBE_3D_MIN_PITCH_DEGREES, upperBound = CUBE_3D_MAX_PITCH_DEGREES)
    }
  }
  val coroutineScope = rememberCoroutineScope()
  var motionJob by remember { mutableStateOf<Job?>(null) }
  val decaySpec = remember {
    exponentialDecay<Float>(frictionMultiplier = INERTIA_FRICTION_MULTIPLIER)
  }
  val settleSpring = remember {
    spring<Float>(
      dampingRatio = Spring.DampingRatioNoBouncy,
      stiffness = Spring.StiffnessMediumLow,
    )
  }

  LaunchedEffect(yawAnim, pitchAnim, angleState) {
    snapshotFlow { yawAnim.value to pitchAnim.value }
      .collect { (yaw, pitch) ->
        angleState.update(yaw, pitch)
      }
  }

  val isRotated by remember {
    derivedStateOf { isCube3DRotated(yawAnim.value, pitchAnim.value) }
  }

  fun cancelMotion() {
    motionJob?.cancel()
    motionJob = null
    if (yawAnim.isRunning || pitchAnim.isRunning) {
      coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
        yawAnim.stop()
        pitchAnim.stop()
      }
    }
  }

  fun resetOrientation() {
    motionJob?.cancel()
    motionJob = coroutineScope.launch {
      val shortestYaw = normalizeYawDegrees(yawAnim.value)
      yawAnim.snapTo(shortestYaw)
      launch { yawAnim.animateTo(0f, settleSpring) }
      launch { pitchAnim.animateTo(0f, settleSpring) }
    }
  }

  fun stepRotate(deltaYaw: Float, deltaPitch: Float) {
    motionJob?.cancel()
    motionJob = coroutineScope.launch {
      val targetYaw = yawAnim.value + deltaYaw
      val targetPitch = clampPitchDegrees(pitchAnim.value + deltaPitch)
      launch { yawAnim.animateTo(targetYaw, settleSpring) }
      launch { pitchAnim.animateTo(targetPitch, settleSpring) }
    }
  }

  val hintText = stringResource(R.string.scrambler_cube_drag_hint)
  val hintStyle = MaterialTheme.typography.labelSmall
  val hintSize = rememberMeasuredHintSize(hintText = hintText, style = hintStyle)
  val overlayTopPadding = CUBE_HEADER_OVERLAY_TOP_PADDING
  val stackedHeaderHeight =
    overlayTopPadding +
      maxOf(CUBE_HEADER_RESET_BUTTON_SIZE, hintSize.height) +
      CUBE_HEADER_STACKED_GAP
  val (canvasSize, overlayHeader) =
    remember(availableWidth, availableHeight, cubeScale, hintSize, stackedHeaderHeight) {
      val overlaidSize =
        calculateCube3DCanvasSize(
          availableWidth = availableWidth,
          availableHeight = availableHeight,
          cubeScale = cubeScale,
          reservedHeaderHeight = 0.dp,
        )
      if (
        hasCircularOverlayClearance(
          availableWidth = availableWidth,
          canvasDiameter = overlaidSize,
          hintWidth = hintSize.width,
          hintHeight = hintSize.height,
          overlayTopPadding = overlayTopPadding,
        )
      ) {
        overlaidSize to true
      } else {
        calculateCube3DCanvasSize(
          availableWidth = availableWidth,
          availableHeight = availableHeight,
          cubeScale = cubeScale,
          reservedHeaderHeight = stackedHeaderHeight,
        ) to false
      }
    }
  val density = LocalDensity.current
  val canvasSizePx = with(density) { canvasSize.toPx() }
  val strokeMarginPx = with(density) { STROKE_MARGIN.toPx() }

  val reusablePath = remember { Path() }
  val canonicalStickerCodes = remember(cubeState) { cubeState.toStickerCodes() }
  val description = stringResource(R.string.scrambler_cube_3d_cd)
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
    resetTestTag = ScramblerTestTags.CUBE_3D_RESET,
    onResetClick = ::resetOrientation,
    overlayHeader = overlayHeader,
    modifier = modifier,
    overlayTopPadding = overlayTopPadding,
  ) {
    Box(
      modifier =
        Modifier.size(canvasSize)
          .pointerInput(Unit) {
            awaitEachGesture {
              awaitFirstDown(requireUnconsumed = false)
              cancelMotion()
            }
          }
          .pointerInput(canvasSizePx, angleState) {
            if (canvasSizePx <= 0f) return@pointerInput
            val degreesPerPx = DRAG_DEGREES_PER_CANVAS_WIDTH / canvasSizePx
            val velocityTracker = VelocityTracker()
            var dragYaw = 0f
            var dragPitch = 0f
            var isFirstDragEvent = true

            detectDragGestures(
              onDragStart = {
                cancelMotion()
                velocityTracker.resetTracking()
                dragYaw = yawAnim.value
                dragPitch = pitchAnim.value
                isFirstDragEvent = true
              },
              onDragCancel = { velocityTracker.resetTracking() },
              onDragEnd = {
                val velocity = velocityTracker.calculateVelocity()
                val yawVelocity =
                  (velocity.x * degreesPerPx)
                    .takeIf(Float::isFinite)
                    ?.coerceIn(-MAX_INERTIA_DEGREES_PER_SECOND, MAX_INERTIA_DEGREES_PER_SECOND)
                    ?: 0f
                val pitchVelocity =
                  (velocity.y * degreesPerPx)
                    .takeIf(Float::isFinite)
                    ?.coerceIn(-MAX_INERTIA_DEGREES_PER_SECOND, MAX_INERTIA_DEGREES_PER_SECOND)
                    ?: 0f

                if (yawVelocity != 0f || pitchVelocity != 0f) {
                  motionJob?.cancel()
                  motionJob = coroutineScope.launch {
                    if (yawVelocity != 0f) {
                      launch { yawAnim.animateDecay(yawVelocity, decaySpec) }
                    }
                    if (pitchVelocity != 0f) {
                      launch { pitchAnim.animateDecay(pitchVelocity, decaySpec) }
                    }
                  }
                }
              },
              onDrag = { change, dragAmount ->
                change.consume()
                if (isFirstDragEvent) {
                  velocityTracker.addPosition(change.previousUptimeMillis, change.previousPosition)
                  isFirstDragEvent = false
                }
                velocityTracker.addPosition(change.uptimeMillis, change.position)

                dragYaw += dragAmount.x * degreesPerPx
                dragPitch = clampPitchDegrees(dragPitch + dragAmount.y * degreesPerPx)
                angleState.update(dragYaw, dragPitch)
                motionJob?.cancel()
                motionJob = null
                coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                  yawAnim.snapTo(dragYaw)
                  pitchAnim.snapTo(dragPitch)
                }
              },
            )
          }
          .pointerInput(Unit) { detectTapGestures(onDoubleTap = { resetOrientation() }) }
          .testTag(ScramblerTestTags.CUBE_3D)
          .semantics {
            contentDescription = description
            cubeStickerCodes = canonicalStickerCodes
            customActions = buildList {
              add(
                CustomAccessibilityAction(rotateLeftLabel) {
                  stepRotate(deltaYaw = -ACCESSIBILITY_STEP_DEGREES, deltaPitch = 0f)
                  true
                },
              )
              add(
                CustomAccessibilityAction(rotateRightLabel) {
                  stepRotate(deltaYaw = ACCESSIBILITY_STEP_DEGREES, deltaPitch = 0f)
                  true
                },
              )
              add(
                CustomAccessibilityAction(rotateUpLabel) {
                  stepRotate(deltaYaw = 0f, deltaPitch = -ACCESSIBILITY_STEP_DEGREES)
                  true
                },
              )
              add(
                CustomAccessibilityAction(rotateDownLabel) {
                  stepRotate(deltaYaw = 0f, deltaPitch = ACCESSIBILITY_STEP_DEGREES)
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
      Canvas(modifier = Modifier.size(canvasSize)) {
        val visibleFaces =
          projectVisibleCubeFaces(
            cubeState = cubeState,
            yawDegrees = yawAnim.value,
            pitchDegrees = pitchAnim.value,
            canvasSizePx = size.minDimension,
            strokeMarginPx = strokeMarginPx,
          )
        val seamStroke = Stroke(width = 0.75.dp.toPx(), join = StrokeJoin.Round)
        val edgeStroke =
          Stroke(
            width = (if (isDarkTheme) DARK_EDGE_STROKE_WIDTH else LIGHT_EDGE_STROKE_WIDTH).toPx(),
            join = StrokeJoin.Round,
          )
        val edgeColor = if (isDarkTheme) CubeFrameColors.DarkBorder else LightEdgeHighlight

        for (face in visibleFaces) {
          val corners = face.frameCorners
          reusablePath.rewind()
          reusablePath.moveTo(corners[0].x, corners[0].y)
          reusablePath.lineTo(corners[1].x, corners[1].y)
          reusablePath.lineTo(corners[2].x, corners[2].y)
          reusablePath.lineTo(corners[3].x, corners[3].y)
          reusablePath.close()

          val shadedFrame = faceFrameColor.withBrightness(face.brightness)
          drawPath(path = reusablePath, color = shadedFrame)
          drawPath(path = reusablePath, color = shadedFrame, style = seamStroke)
          drawPath(path = reusablePath, color = edgeColor, style = edgeStroke)

          for (sticker in face.stickers) {
            val sc = sticker.corners
            reusablePath.rewind()
            reusablePath.moveTo(sc[0].after.x, sc[0].after.y)
            for (i in 1..3) {
              val corner = sc[i]
              reusablePath.lineTo(corner.before.x, corner.before.y)
              reusablePath.quadraticTo(
                corner.control.x,
                corner.control.y,
                corner.after.x,
                corner.after.y,
              )
            }
            reusablePath.lineTo(sc[0].before.x, sc[0].before.y)
            reusablePath.quadraticTo(sc[0].control.x, sc[0].control.y, sc[0].after.x, sc[0].after.y)
            reusablePath.close()

            drawPath(
              path = reusablePath,
              color = sticker.color.toStickerColor().withBrightness(face.brightness),
            )
          }
        }
      }
    }
  }
}
