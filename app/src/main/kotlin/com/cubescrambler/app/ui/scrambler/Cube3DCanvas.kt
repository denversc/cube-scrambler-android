package com.cubescrambler.app.ui.scrambler

import android.opengl.GLSurfaceView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cubescrambler.app.R
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.ui.theme.CubeFrameColors
import com.cubescrambler.cube.CubeState
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val BASE_CANVAS_SIZE: Dp = 260.dp
private val MIN_CANVAS_SIZE: Dp = 80.dp
private val STROKE_MARGIN: Dp = 1.5.dp

private const val DRAG_DEGREES_PER_CANVAS_WIDTH: Float = 220f
private const val MAX_INERTIA_DEGREES_PER_SECOND: Float = 1_440f
private const val INERTIA_FRICTION_MULTIPLIER: Float = 2.2f
private const val ACCESSIBILITY_STEP_DEGREES: Float = 90f

private val LightCoreColor: Color = Color(0xFF0C0E12)
private val DarkPlasticColor: Color = Color(0xFF1A1E26)
private val DarkCoreColor: Color = Color(0xFF050608)

/**
 * Non-snapshot holder for the 3D cube's orbit angles so [rememberSaveable] preserves them across
 * tab switches and portrait/landscape rotations without recomposing parent layouts on every drag
 * frame.
 */
@Stable
internal class Cube3DAngleState(
  initialYawDegrees: Float = 0f,
  initialPitchDegrees: Float = 0f,
  private val defaultYawDegrees: Float = 0f,
  private val defaultPitchDegrees: Float = 0f,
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
    yawDegrees = normalizeYawDegrees(defaultYawDegrees)
    pitchDegrees = clampPitchDegrees(defaultPitchDegrees)
  }

  companion object {
    fun saver(
      defaultYawDegrees: Float = 0f,
      defaultPitchDegrees: Float = 0f,
    ): Saver<Cube3DAngleState, Any> =
      listSaver(
        save = { state -> listOf(state.yawDegrees, state.pitchDegrees) },
        restore = { saved ->
          Cube3DAngleState(
            initialYawDegrees = saved[0],
            initialPitchDegrees = saved[1],
            defaultYawDegrees = defaultYawDegrees,
            defaultPitchDegrees = defaultPitchDegrees,
          )
        },
      )

    val Saver: Saver<Cube3DAngleState, Any> = saver()
  }
}

@Composable
internal fun rememberCube3DAngleState(): Cube3DAngleState =
  rememberSaveable(
    saver =
      Cube3DAngleState.saver(
        defaultYawDegrees = CUBE_3D_DEFAULT_YAW_DEGREES,
        defaultPitchDegrees = CUBE_3D_DEFAULT_PITCH_DEGREES,
      ),
  ) {
    Cube3DAngleState(
      initialYawDegrees = CUBE_3D_DEFAULT_YAW_DEGREES,
      initialPitchDegrees = CUBE_3D_DEFAULT_PITCH_DEGREES,
      defaultYawDegrees = CUBE_3D_DEFAULT_YAW_DEGREES,
      defaultPitchDegrees = CUBE_3D_DEFAULT_PITCH_DEGREES,
    )
  }

/**
 * Computes the square canvas size for the 3D cube at [cubeScale], matched to a `260.dp` base at
 * 100% and clamped to the enclosing card bounds so the viewport never triggers scrolling.
 */
internal fun calculateCube3DCanvasSize(
  availableWidth: Dp,
  availableHeight: Dp,
  cubeScale: Int,
  reservedHeaderHeight: Dp = CUBE_HEADER_DEFAULT_STACKED_HEIGHT,
): Dp {
  val userScale =
    cubeScale.coerceIn(AppSettings.MIN_SCALE, AppSettings.MAX_SCRAMBLER_CUBE_SCALE) / 100f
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

/**
 * Computes the extra OpenGL perspective zoom multiplier applied once [cubeScale] grows past the
 * clamped [canvasSize], enabling true zoom up to [AppSettings.MAX_SCRAMBLER_CUBE_SCALE] (900%).
 */
internal fun calculateCube3DZoomFactor(
  cubeScale: Int,
  canvasSize: Dp,
): Float {
  if (canvasSize <= 0.dp) return 1f
  val userScale =
    cubeScale.coerceIn(AppSettings.MIN_SCALE, AppSettings.MAX_SCRAMBLER_CUBE_SCALE) / 100f
  val desiredSize = BASE_CANVAS_SIZE * userScale
  return (desiredSize / canvasSize).coerceAtLeast(1f)
}

/**
 * Renders [cubeState] as a 3D cube composed of 27 beveled cubies with subtle internal gaps, an
 * opaque inner core, and slightly raised rounded stickers using an OpenGL ES 3.0 [GLSurfaceView].
 * Supports turntable orbit dragging with inertia, Blinn-Phong satin/glossy shading, telephoto zoom
 * up to 900%, and reset to the default tilted peek orientation via button or double-tap.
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
    derivedStateOf {
      isCube3DRotated(
        yawDegrees = yawAnim.value,
        pitchDegrees = pitchAnim.value,
        homeYawDegrees = CUBE_3D_DEFAULT_YAW_DEGREES,
        homePitchDegrees = CUBE_3D_DEFAULT_PITCH_DEGREES,
      )
    }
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
      val shortestYaw =
        CUBE_3D_DEFAULT_YAW_DEGREES +
          normalizeYawDegrees(yawAnim.value - CUBE_3D_DEFAULT_YAW_DEGREES)
      yawAnim.snapTo(shortestYaw)
      launch { yawAnim.animateTo(CUBE_3D_DEFAULT_YAW_DEGREES, settleSpring) }
      launch { pitchAnim.animateTo(CUBE_3D_DEFAULT_PITCH_DEGREES, settleSpring) }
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

  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val canonicalStickerCodes = remember(cubeState) { cubeState.toStickerCodes() }
  val stickerRgb = remember(cubeState) { cubeState.toStickerRgbArray() }
  val backgroundColor = MaterialTheme.colorScheme.surface
  val plasticColor = if (isDarkTheme) DarkPlasticColor else CubeFrameColors.LightFrame
  val coreColor = if (isDarkTheme) DarkCoreColor else LightCoreColor
  val renderer = remember { Cube3DGLRenderer() }
  val glSurfaceView =
    remember(context) {
      GLSurfaceView(context).apply {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(Cube3DEglConfigChooser())
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
      }
    }

  DisposableEffect(lifecycleOwner, glSurfaceView) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> glSurfaceView.onResume()
        Lifecycle.Event.ON_PAUSE -> glSurfaceView.onPause()
        else -> Unit
      }
    }
    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
      glSurfaceView.onResume()
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      glSurfaceView.onPause()
    }
  }

  val zoomFactor =
    remember(cubeScale, canvasSize) {
      calculateCube3DZoomFactor(cubeScale = cubeScale, canvasSize = canvasSize)
    }

  LaunchedEffect(
    yawAnim,
    pitchAnim,
    renderer,
    glSurfaceView,
    stickerRgb,
    backgroundColor,
    plasticColor,
    coreColor,
    isDarkTheme,
    strokeMarginPx,
    zoomFactor,
  ) {
    snapshotFlow { yawAnim.value to pitchAnim.value }
      .collect { (yaw, pitch) ->
        renderer.updateState(
          next =
            Cube3DRenderState(
              yawDegrees = yaw,
              pitchDegrees = pitch,
              zoomFactor = zoomFactor,
              backgroundColor = backgroundColor,
              plasticColor = plasticColor,
              coreColor = coreColor,
              isDarkTheme = isDarkTheme,
              stickerRgb = stickerRgb,
            ),
          strokeMarginPx = strokeMarginPx,
        )
        glSurfaceView.requestRender()
      }
  }

  val description = stringResource(R.string.scrambler_cube_3d_cd)
  val rotateLeftLabel = stringResource(R.string.scrambler_cube_rotate_left_action)
  val rotateRightLabel = stringResource(R.string.scrambler_cube_rotate_right_action)
  val rotateUpLabel = stringResource(R.string.scrambler_cube_rotate_up_action)
  val rotateDownLabel = stringResource(R.string.scrambler_cube_rotate_down_action)
  val resetLabel = stringResource(R.string.scrambler_cube_reset_orientation_cd)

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
      AndroidView(
        factory = { glSurfaceView },
        modifier = Modifier.size(canvasSize),
      )
    }
  }
}
