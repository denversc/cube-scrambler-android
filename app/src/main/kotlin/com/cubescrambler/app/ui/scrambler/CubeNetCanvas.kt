package com.cubescrambler.app.ui.scrambler

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.ui.theme.CubeFrameColors
import com.cubescrambler.app.ui.theme.CubeStickerColors
import com.cubescrambler.cube.CubeColor
import com.cubescrambler.cube.CubeState
import com.cubescrambler.cube.Face

/** Semantics key exposing [CubeState.toStickerCodes] on [CubeNetCanvas] for UI tests. */
val CubeStickerCodesKey: SemanticsPropertyKey<String> = SemanticsPropertyKey("CubeStickerCodes")

/** Canonical 54-character sticker encoding of the rendered cube net. */
var SemanticsPropertyReceiver.cubeStickerCodes: String by CubeStickerCodesKey

private const val NET_COLUMNS = 4
private const val NET_ROWS = 3
private const val FACE_GRID_SIZE = 3

private val COMPACT_AVAILABLE_WIDTH = 300.dp
private val WIDE_AVAILABLE_WIDTH = 440.dp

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
  cubeScale: Int,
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
  val userScale =
    cubeScale.coerceIn(AppSettings.MIN_SCALE, AppSettings.MAX_SCRAMBLER_CUBE_SCALE) / 100f
  val scale = minOf(widthFit, heightFit) * userScale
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
 * `LEFT`, `FRONT`, `RIGHT`, `BACK` across the middle; `DOWN` on the bottom).
 */
@Composable
fun CubeNetCanvas(
  cubeState: CubeState,
  cubeScale: Int,
  isDarkTheme: Boolean,
  modifier: Modifier = Modifier,
  availableWidth: Dp = COMPACT_AVAILABLE_WIDTH,
  availableHeight: Dp = Dp.Unspecified,
) {
  val geometry =
    remember(availableWidth, availableHeight, cubeScale) {
      calculateGeometry(availableWidth, availableHeight, cubeScale)
    }
  val stickerCodes = remember(cubeState) { cubeState.toStickerCodes() }
  val description = stringResource(R.string.scrambler_cube_net_cd)
  val faceFrameColor = if (isDarkTheme) CubeFrameColors.DarkFrame else CubeFrameColors.LightFrame

  Canvas(
    modifier =
      modifier
        .size(width = geometry.totalWidth, height = geometry.totalHeight)
        .testTag(ScramblerTestTags.CUBE_NET)
        .semantics {
          contentDescription = description
          cubeStickerCodes = stickerCodes
        },
  ) {
    val stickerSizePx = geometry.stickerSize.toPx()
    val stickerGapPx = geometry.stickerGap.toPx()
    val facePaddingPx = geometry.facePadding.toPx()
    val netGapPx = geometry.netGap.toPx()
    val faceSizePx = geometry.faceSize.toPx()
    val faceCornerPx = geometry.faceCornerRadius.toPx()
    val stickerCornerPx = geometry.stickerCornerRadius.toPx()
    val borderStroke = if (isDarkTheme) Stroke(width = 1.dp.toPx()) else null

    for (placement in WCA_NET_LAYOUT) {
      val faceLeft = placement.col * (faceSizePx + netGapPx)
      val faceTop = placement.row * (faceSizePx + netGapPx)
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
}
