package com.cubescrambler.app.ui.scrambler

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.cubescrambler.app.R
import com.cubescrambler.app.ui.theme.CubeFrameColors
import com.cubescrambler.app.ui.theme.CubeStickerColors
import com.cubescrambler.cube.CubeColor
import com.cubescrambler.cube.CubeState
import com.cubescrambler.cube.Face
import kotlin.math.abs
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Semantics key exposing [CubeState.toStickerCodes] on [CubeNetCanvas] for UI tests. */
val CubeStickerCodesKey: SemanticsPropertyKey<String> = SemanticsPropertyKey("CubeStickerCodes")

/** Canonical 54-character sticker encoding of the rendered cube net. */
var SemanticsPropertyReceiver.cubeStickerCodes: String by CubeStickerCodesKey

internal const val CUBE_NET_DEFAULT_ZOOM = 1.0f
internal const val CUBE_NET_MIN_ZOOM = 0.15f
internal const val CUBE_NET_MAX_ZOOM = 10.0f
internal const val CUBE_NET_ZOOM_EPSILON = 0.01f
internal const val CUBE_NET_PAN_EPSILON_PX = 0.5f

private const val NET_COLUMNS = 4
private const val NET_ROWS = 3
private const val FACE_GRID_SIZE = 3

private val COMPACT_AVAILABLE_WIDTH = 300.dp
private val WIDE_AVAILABLE_WIDTH = 440.dp

/** Clamps [zoom] to the supported 2D net zoom range, falling back to default for non-finite. */
internal fun clampCubeNetZoom(zoom: Float): Float =
  if (zoom.isFinite()) zoom.coerceIn(CUBE_NET_MIN_ZOOM, CUBE_NET_MAX_ZOOM)
  else CUBE_NET_DEFAULT_ZOOM

/** Returns `true` when the net view is zoomed or panned away from its default resting state. */
internal fun isCubeNetTransformed(
  zoom: Float,
  panX: Float,
  panY: Float,
): Boolean =
  abs(zoom - CUBE_NET_DEFAULT_ZOOM) > CUBE_NET_ZOOM_EPSILON ||
    abs(panX) > CUBE_NET_PAN_EPSILON_PX ||
    abs(panY) > CUBE_NET_PAN_EPSILON_PX

/**
 * Clamps [pan] symmetrically so the scaled net never drifts completely out of the viewport. When
 * the scaled net fits inside a viewport axis, that axis is locked centered at `0f`.
 */
internal fun clampCubeNetPan(
  pan: Offset,
  netWidthPx: Float,
  netHeightPx: Float,
  viewportWidthPx: Float,
  viewportHeightPx: Float,
  zoom: Float,
): Offset {
  if (!pan.x.isFinite() || !pan.y.isFinite() || !zoom.isFinite() || zoom <= 0f) {
    return Offset.Zero
  }
  val maxPanX = ((netWidthPx * zoom - viewportWidthPx) / 2f).coerceAtLeast(0f)
  val maxPanY = ((netHeightPx * zoom - viewportHeightPx) / 2f).coerceAtLeast(0f)
  return Offset(
    x = if (maxPanX == 0f) 0f else pan.x.coerceIn(-maxPanX, maxPanX),
    y = if (maxPanY == 0f) 0f else pan.y.coerceIn(-maxPanY, maxPanY),
  )
}

/**
 * Computes the new clamped pan offset so the net point under [centroid] stays anchored under the
 * fingers as zoom changes from [currentZoom] to [newZoom], then applies [panDelta].
 */
internal fun computeFocalPointZoomPan(
  currentPan: Offset,
  currentZoom: Float,
  newZoom: Float,
  centroid: Offset,
  panDelta: Offset,
  viewportWidthPx: Float,
  viewportHeightPx: Float,
  netWidthPx: Float,
  netHeightPx: Float,
): Offset {
  val safeCurrentZoom =
    if (currentZoom.isFinite() && currentZoom > 0f) currentZoom else CUBE_NET_DEFAULT_ZOOM
  val safeNewZoom = clampCubeNetZoom(newZoom)
  if (!centroid.x.isFinite() || !centroid.y.isFinite()) {
    return clampCubeNetPan(
      pan = currentPan + panDelta,
      netWidthPx = netWidthPx,
      netHeightPx = netHeightPx,
      viewportWidthPx = viewportWidthPx,
      viewportHeightPx = viewportHeightPx,
      zoom = safeNewZoom,
    )
  }
  val safePanDelta = if (panDelta.x.isFinite() && panDelta.y.isFinite()) panDelta else Offset.Zero
  val viewportCenter = Offset(viewportWidthPx / 2f, viewportHeightPx / 2f)
  val relativeCentroid = centroid - viewportCenter
  val zoomRatio = safeNewZoom / safeCurrentZoom
  val rawNewPan = relativeCentroid + safePanDelta - (relativeCentroid - currentPan) * zoomRatio
  return clampCubeNetPan(
    pan = rawNewPan,
    netWidthPx = netWidthPx,
    netHeightPx = netHeightPx,
    viewportWidthPx = viewportWidthPx,
    viewportHeightPx = viewportHeightPx,
    zoom = safeNewZoom,
  )
}

/**
 * Session-scoped zoom and pan state for [CubeNetCanvas], surviving new scrambles and configuration
 * changes while in Net view and resetting when leaving Net view.
 */
@Stable
internal class CubeNetZoomState(
  initialZoom: Float = CUBE_NET_DEFAULT_ZOOM,
  initialPanX: Float = 0f,
  initialPanY: Float = 0f,
) {
  var zoom: Float = clampCubeNetZoom(initialZoom)
    private set

  var panX: Float = if (initialPanX.isFinite()) initialPanX else 0f
    private set

  var panY: Float = if (initialPanY.isFinite()) initialPanY else 0f
    private set

  fun update(
    zoom: Float,
    panX: Float,
    panY: Float,
  ) {
    this.zoom = clampCubeNetZoom(zoom)
    this.panX = if (panX.isFinite()) panX else 0f
    this.panY = if (panY.isFinite()) panY else 0f
  }

  fun reset() {
    zoom = CUBE_NET_DEFAULT_ZOOM
    panX = 0f
    panY = 0f
  }

  companion object {
    val Saver: Saver<CubeNetZoomState, Any> =
      listSaver(
        save = { state -> listOf(state.zoom, state.panX, state.panY) },
        restore = { saved ->
          CubeNetZoomState(
            initialZoom = saved.getOrNull(0) ?: CUBE_NET_DEFAULT_ZOOM,
            initialPanX = saved.getOrNull(1) ?: 0f,
            initialPanY = saved.getOrNull(2) ?: 0f,
          )
        },
      )
  }
}

@Composable
internal fun rememberCubeNetZoomState(): CubeNetZoomState =
  rememberSaveable(saver = CubeNetZoomState.Saver) { CubeNetZoomState() }

private data class FacePlacement(val face: Face, val row: Int, val col: Int)

private val WCA_NET_LAYOUT: List<FacePlacement> =
  listOf(
    FacePlacement(Face.UP, row = 0, col = 1),
    FacePlacement(Face.LEFT, row = 1, col = 0),
    FacePlacement(Face.FRONT, row = 1, col = 1),
    FacePlacement(Face.RIGHT, row = 1, col = 2),
    FacePlacement(Face.BACK, row = 1, col = 3),
    FacePlacement(Face.DOWN, row = 2, col = 1),
  )

private data class CubeNetGeometry(
  val stickerSize: Dp,
  val stickerGap: Dp,
  val facePadding: Dp,
  val netGap: Dp,
  val faceCornerRadius: Dp,
  val stickerCornerRadius: Dp,
) {
  val faceSize: Dp =
    stickerSize * FACE_GRID_SIZE + stickerGap * (FACE_GRID_SIZE - 1) + facePadding * 2
  val totalWidth: Dp = faceSize * NET_COLUMNS + netGap * (NET_COLUMNS - 1)
  val totalHeight: Dp = faceSize * NET_ROWS + netGap * (NET_ROWS - 1)
}

private fun calculateGeometry(
  availableWidth: Dp,
  availableHeight: Dp,
): CubeNetGeometry {
  val widthFraction =
    ((availableWidth - COMPACT_AVAILABLE_WIDTH) / (WIDE_AVAILABLE_WIDTH - COMPACT_AVAILABLE_WIDTH))
      .coerceIn(0f, 1f)
  val base =
    CubeNetGeometry(
      stickerSize = lerp(19.dp, 28.dp, widthFraction),
      stickerGap = lerp(2.dp, 3.dp, widthFraction),
      facePadding = lerp(3.dp, 4.5.dp, widthFraction),
      netGap = lerp(5.dp, 7.dp, widthFraction),
      faceCornerRadius = lerp(6.dp, 8.dp, widthFraction),
      stickerCornerRadius = lerp(3.dp, 4.dp, widthFraction),
    )
  val widthFit =
    if (availableWidth > 0.dp && base.totalWidth > availableWidth) {
      availableWidth / base.totalWidth
    } else {
      1f
    }
  val heightFit =
    if (
      availableHeight != Dp.Unspecified &&
        availableHeight > 0.dp &&
        base.totalHeight > availableHeight
    ) {
      availableHeight / base.totalHeight
    } else {
      1f
    }
  val scale = minOf(widthFit, heightFit)
  return CubeNetGeometry(
    stickerSize = base.stickerSize * scale,
    stickerGap = base.stickerGap * scale,
    facePadding = base.facePadding * scale,
    netGap = base.netGap * scale,
    faceCornerRadius = base.faceCornerRadius * scale,
    stickerCornerRadius = base.stickerCornerRadius * scale,
  )
}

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
    val stickerRow = index / FACE_GRID_SIZE
    val stickerCol = index % FACE_GRID_SIZE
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
 * Renders an unlabeled 2D unfolded 4x3 Rubik's cube net in standard WCA orientation (`UP` on top;
 * `LEFT`, `FRONT`, `RIGHT`, `BACK` across the middle; `DOWN` on the bottom) with pinch-to-zoom,
 * clamped panning while zoomed in, double-tap reset, and a minimal top-right reset button.
 */
@Composable
internal fun CubeNetCanvas(
  cubeState: CubeState,
  zoomState: CubeNetZoomState,
  isDarkTheme: Boolean,
  modifier: Modifier = Modifier,
  availableWidth: Dp = COMPACT_AVAILABLE_WIDTH,
  availableHeight: Dp = Dp.Unspecified,
) {
  val geometry =
    remember(availableWidth, availableHeight) {
      calculateGeometry(availableWidth, availableHeight)
    }
  val density = LocalDensity.current
  val baseTotalWidthPx = with(density) { geometry.totalWidth.toPx() }
  val baseTotalHeightPx = with(density) { geometry.totalHeight.toPx() }

  val coroutineScope = rememberCoroutineScope()
  val zoomAnim = remember(zoomState) { Animatable(zoomState.zoom) }
  val panXAnim = remember(zoomState) { Animatable(zoomState.panX) }
  val panYAnim = remember(zoomState) { Animatable(zoomState.panY) }
  var motionJob by remember { mutableStateOf<Job?>(null) }

  val isTransformed =
    isCubeNetTransformed(
      zoom = zoomAnim.value,
      panX = panXAnim.value,
      panY = panYAnim.value,
    )

  fun cancelMotion() {
    if (motionJob != null) {
      motionJob?.cancel()
      motionJob = null
      zoomState.update(zoomAnim.value, panXAnim.value, panYAnim.value)
    }
  }

  fun resetZoomAndPan() {
    motionJob?.cancel()
    zoomState.reset()
    val resetSpec =
      spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
      )
    motionJob = coroutineScope.launch {
      launch { zoomAnim.animateTo(CUBE_NET_DEFAULT_ZOOM, resetSpec) }
      launch { panXAnim.animateTo(0f, resetSpec) }
      launch { panYAnim.animateTo(0f, resetSpec) }
    }
  }

  val stickerCodes = remember(cubeState) { cubeState.toStickerCodes() }
  val description = stringResource(R.string.scrambler_cube_net_cd)
  val resetLabel = stringResource(R.string.scrambler_cube_reset_zoom_cd)
  val faceFrameColor = if (isDarkTheme) CubeFrameColors.DarkFrame else CubeFrameColors.LightFrame
  val resetContainerColor =
    if (isTransformed) {
      MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
    } else {
      Color.Transparent
    }

  Box(
    modifier = modifier.fillMaxWidth().height(geometry.totalHeight),
  ) {
    Canvas(
      modifier =
        Modifier.fillMaxSize()
          .clipToBounds()
          .pointerInput(zoomState) { detectTapGestures(onDoubleTap = { resetZoomAndPan() }) }
          .pointerInput(baseTotalWidthPx, baseTotalHeightPx, zoomState) {
            val touchSlop = viewConfiguration.touchSlop

            awaitEachGesture {
              awaitFirstDown(requireUnconsumed = false)
              cancelMotion()

              var currentZoom = zoomAnim.value
              var currentPan = Offset(panXAnim.value, panYAnim.value)
              var totalPan = Offset.Zero
              var gestureActive = false

              do {
                val event = awaitPointerEvent()
                val pressedChanges = event.changes.filter { it.pressed }
                val pressedCount = pressedChanges.size
                if (pressedCount == 0) break

                if (event.changes.any { it.isConsumed }) {
                  break
                }

                val zoomChange = event.calculateZoom()
                val panChange = event.calculatePan()
                val centroid = event.calculateCentroid(useCurrent = true)
                val viewportW = size.width.toFloat()
                val viewportH = size.height.toFloat()
                val canPan =
                  currentZoom > CUBE_NET_DEFAULT_ZOOM + CUBE_NET_ZOOM_EPSILON ||
                    abs(currentPan.x) > CUBE_NET_PAN_EPSILON_PX ||
                    abs(currentPan.y) > CUBE_NET_PAN_EPSILON_PX

                if (pressedCount >= 2) {
                  gestureActive = true
                } else if (!gestureActive && canPan) {
                  totalPan += panChange
                  if (totalPan.getDistance() > touchSlop) {
                    gestureActive = true
                  }
                }

                if (gestureActive) {
                  val targetZoom =
                    if (pressedCount >= 2 && zoomChange.isFinite() && zoomChange > 0f) {
                      clampCubeNetZoom(currentZoom * zoomChange)
                    } else {
                      currentZoom
                    }
                  val nextPan =
                    if (pressedCount >= 2) {
                      computeFocalPointZoomPan(
                        currentPan = currentPan,
                        currentZoom = currentZoom,
                        newZoom = targetZoom,
                        centroid = centroid,
                        panDelta = panChange,
                        viewportWidthPx = viewportW,
                        viewportHeightPx = viewportH,
                        netWidthPx = baseTotalWidthPx,
                        netHeightPx = baseTotalHeightPx,
                      )
                    } else {
                      clampCubeNetPan(
                        pan = currentPan + panChange,
                        netWidthPx = baseTotalWidthPx,
                        netHeightPx = baseTotalHeightPx,
                        viewportWidthPx = viewportW,
                        viewportHeightPx = viewportH,
                        zoom = targetZoom,
                      )
                    }

                  currentZoom = targetZoom
                  currentPan = nextPan
                  zoomState.update(currentZoom, currentPan.x, currentPan.y)
                  motionJob?.cancel()
                  motionJob = null
                  coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    zoomAnim.snapTo(currentZoom)
                    panXAnim.snapTo(currentPan.x)
                    panYAnim.snapTo(currentPan.y)
                  }
                  event.changes.forEach { change ->
                    if (change.positionChanged() || pressedCount >= 2) {
                      change.consume()
                    }
                  }
                }
              } while (true)
            }
          }
          .testTag(ScramblerTestTags.CUBE_NET)
          .semantics {
            contentDescription = description
            cubeStickerCodes = stickerCodes
          },
    ) {
      val zoom = zoomAnim.value
      val clampedPan =
        clampCubeNetPan(
          pan = Offset(panXAnim.value, panYAnim.value),
          netWidthPx = baseTotalWidthPx,
          netHeightPx = baseTotalHeightPx,
          viewportWidthPx = size.width,
          viewportHeightPx = size.height,
          zoom = zoom,
        )

      val stickerSizePx = geometry.stickerSize.toPx() * zoom
      val stickerGapPx = geometry.stickerGap.toPx() * zoom
      val facePaddingPx = geometry.facePadding.toPx() * zoom
      val netGapPx = geometry.netGap.toPx() * zoom
      val faceSizePx = geometry.faceSize.toPx() * zoom
      val faceCornerPx = geometry.faceCornerRadius.toPx() * zoom
      val stickerCornerPx = geometry.stickerCornerRadius.toPx() * zoom
      val scaledTotalWidthPx = geometry.totalWidth.toPx() * zoom
      val scaledTotalHeightPx = geometry.totalHeight.toPx() * zoom
      val originX = (size.width - scaledTotalWidthPx) / 2f + clampedPan.x
      val originY = (size.height - scaledTotalHeightPx) / 2f + clampedPan.y
      val borderStroke = if (isDarkTheme) Stroke(width = 1.dp.toPx()) else null

      for (placement in WCA_NET_LAYOUT) {
        val faceLeft = originX + placement.col * (faceSizePx + netGapPx)
        val faceTop = originY + placement.row * (faceSizePx + netGapPx)
        drawCubeFace(
          stickers = cubeState.face(placement.face),
          topLeft = Offset(faceLeft, faceTop),
          faceSizePx = faceSizePx,
          facePaddingPx = facePaddingPx,
          stickerSizePx = stickerSizePx,
          stickerGapPx = stickerGapPx,
          faceCornerPx = faceCornerPx,
          stickerCornerPx = stickerCornerPx,
          faceFrameColor = faceFrameColor,
          borderStroke = borderStroke,
        )
      }
    }

    IconButton(
      onClick = ::resetZoomAndPan,
      enabled = isTransformed,
      colors = IconButtonDefaults.iconButtonColors(containerColor = resetContainerColor),
      modifier =
        Modifier.align(Alignment.TopEnd)
          .size(CUBE_HEADER_RESET_BUTTON_SIZE)
          .testTag(ScramblerTestTags.CUBE_NET_RESET),
    ) {
      Icon(
        imageVector = Icons.Rounded.RestartAlt,
        contentDescription = resetLabel,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}
