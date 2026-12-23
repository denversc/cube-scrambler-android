package com.cubescrambler.app.ui.algorithms

import android.graphics.Paint
import android.graphics.Path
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
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.ui.theme.CubeFrameColors
import com.cubescrambler.app.ui.theme.CubeStickerColors
import kotlin.math.hypot

internal val BASE_DIAGRAM_SIZE: Dp = 60.dp

internal const val DIAGRAM_VIEWBOX_SIZE: Float = 80f

private const val FRAME_ORIGIN = 10f
private const val FRAME_SIZE = 60f
private const val FRAME_RADIUS = 6f

private val STICKER_POSITIONS = floatArrayOf(14f, 32f, 50f)
private const val STICKER_SIZE = 16f
private const val STICKER_RADIUS = 2f

private const val BAR_NEAR_OFFSET = 3f
private const val BAR_FAR_OFFSET = 72f
private const val BAR_THICKNESS = 5f
private const val BAR_RADIUS = 2f

// Exact SVG notched chevron marker (viewBox 0..10, refX=5.25, refY=5, markerWidth=5,
// strokeWidth=3).
private const val ARROW_HALF_STROKE = 1.5f
private const val ARROW_TIP_OFFSET = 3.375f
private const val ARROW_NOTCH_OFFSET = 5.625f
private const val ARROW_WING_OFFSET = 7.875f
private const val ARROW_WING_HALF_WIDTH = 6.0f

// Distance behind the arrow endpoint where the shaft edge (y = ±1.5) meets the chevron's back edge
// connecting (-7.875, ±6.0) to (-5.625, 0), giving a single seamless non-overlapping polygon.
private const val ARROW_JUNCTION_OFFSET =
  ARROW_NOTCH_OFFSET +
    (ARROW_HALF_STROKE / ARROW_WING_HALF_WIDTH) * (ARROW_WING_OFFSET - ARROW_NOTCH_OFFSET)

private const val SHADOW_BASE_CANVAS_PX = 60f
private const val SHADOW_BASE_RADIUS = 1.0f
private const val SHADOW_BASE_DY = 0.5f

private val LightStickerOffColor = Color(0xFF9AA4B2)
private val DarkStickerOffColor = Color(0xFF3D4452)

/** Returns the rendered square size for an algorithm diagram at [cubeScale] percent. */
internal fun algorithmDiagramSize(cubeScale: Int): Dp =
  BASE_DIAGRAM_SIZE * (cubeScale.coerceIn(AppSettings.MIN_SCALE, AppSettings.MAX_SCALE) / 100f)

/**
 * Computes the single closed perimeter polygon of [arrow] in `0..80` viewBox coordinates as
 * interleaved `(x, y)` pairs. Combining shaft and arrowhead(s) into one simple polygon avoids both
 * overlapping seams and an arrowhead casting a drop shadow onto its own shaft.
 */
internal fun computeArrowPolygon(arrow: DiagramArrow): FloatArray {
  val dx = arrow.endX - arrow.startX
  val dy = arrow.endY - arrow.startY
  val length = hypot(dx, dy)
  if (length <= 1e-4f) return FloatArray(0)

  val ux = dx / length
  val uy = dy / length
  val nx = -uy
  val ny = ux

  val maxJunction = if (arrow.bidirectional) length / 2f else length
  val junction = ARROW_JUNCTION_OFFSET.coerceAtMost(maxJunction)

  val endTipX = arrow.endX + ux * ARROW_TIP_OFFSET
  val endTipY = arrow.endY + uy * ARROW_TIP_OFFSET
  val endWingBaseX = arrow.endX - ux * ARROW_WING_OFFSET
  val endWingBaseY = arrow.endY - uy * ARROW_WING_OFFSET
  val endJuncX = arrow.endX - ux * junction
  val endJuncY = arrow.endY - uy * junction

  return if (!arrow.bidirectional) {
    floatArrayOf(
      arrow.startX - nx * ARROW_HALF_STROKE,
      arrow.startY - ny * ARROW_HALF_STROKE,
      endJuncX - nx * ARROW_HALF_STROKE,
      endJuncY - ny * ARROW_HALF_STROKE,
      endWingBaseX - nx * ARROW_WING_HALF_WIDTH,
      endWingBaseY - ny * ARROW_WING_HALF_WIDTH,
      endTipX,
      endTipY,
      endWingBaseX + nx * ARROW_WING_HALF_WIDTH,
      endWingBaseY + ny * ARROW_WING_HALF_WIDTH,
      endJuncX + nx * ARROW_HALF_STROKE,
      endJuncY + ny * ARROW_HALF_STROKE,
      arrow.startX + nx * ARROW_HALF_STROKE,
      arrow.startY + ny * ARROW_HALF_STROKE,
    )
  } else {
    val startTipX = arrow.startX - ux * ARROW_TIP_OFFSET
    val startTipY = arrow.startY - uy * ARROW_TIP_OFFSET
    val startWingBaseX = arrow.startX + ux * ARROW_WING_OFFSET
    val startWingBaseY = arrow.startY + uy * ARROW_WING_OFFSET
    val startJuncX = arrow.startX + ux * junction
    val startJuncY = arrow.startY + uy * junction
    floatArrayOf(
      startJuncX - nx * ARROW_HALF_STROKE,
      startJuncY - ny * ARROW_HALF_STROKE,
      endJuncX - nx * ARROW_HALF_STROKE,
      endJuncY - ny * ARROW_HALF_STROKE,
      endWingBaseX - nx * ARROW_WING_HALF_WIDTH,
      endWingBaseY - ny * ARROW_WING_HALF_WIDTH,
      endTipX,
      endTipY,
      endWingBaseX + nx * ARROW_WING_HALF_WIDTH,
      endWingBaseY + ny * ARROW_WING_HALF_WIDTH,
      endJuncX + nx * ARROW_HALF_STROKE,
      endJuncY + ny * ARROW_HALF_STROKE,
      startJuncX + nx * ARROW_HALF_STROKE,
      startJuncY + ny * ARROW_HALF_STROKE,
      startWingBaseX + nx * ARROW_WING_HALF_WIDTH,
      startWingBaseY + ny * ARROW_WING_HALF_WIDTH,
      startTipX,
      startTipY,
      startWingBaseX - nx * ARROW_WING_HALF_WIDTH,
      startWingBaseY - ny * ARROW_WING_HALF_WIDTH,
    )
  }
}

/** Renders a top-down 2-Look OLL or PLL algorithm diagram in a `0..80` viewBox. */
@Composable
fun AlgorithmDiagramCanvas(
  diagram: AlgorithmDiagram,
  contentDescription: String,
  cubeSize: Dp,
  isDarkTheme: Boolean,
  modifier: Modifier = Modifier,
) {
  val frameColor = if (isDarkTheme) CubeFrameColors.DarkFrame else CubeFrameColors.LightFrame
  val stickerOffColor = if (isDarkTheme) DarkStickerOffColor else LightStickerOffColor
  val density = LocalDensity.current
  val darkBorderStrokeWidthPx = with(density) { 1.dp.toPx() }
  val darkBorderStroke =
    remember(isDarkTheme, darkBorderStrokeWidthPx) {
      if (isDarkTheme) Stroke(width = darkBorderStrokeWidthPx) else null
    }
  val ollTopYellow =
    remember(diagram) {
      if (diagram is AlgorithmDiagram.Oll) {
        BooleanArray(9) { index -> StickerCell(index / 3, index % 3) in diagram.topYellow }
      } else {
        null
      }
    }
  val isPll = diagram is AlgorithmDiagram.Pll
  val arrowPolygons =
    remember(diagram) {
      when (diagram) {
        is AlgorithmDiagram.Oll -> emptyList()
        is AlgorithmDiagram.Pll -> diagram.arrows.map(::computeArrowPolygon)
      }
    }
  val arrowPaint =
    remember(isPll) {
      if (isPll) {
        Paint().apply {
          isAntiAlias = true
          style = Paint.Style.FILL
          color = CubeStickerColors.White.toArgb()
        }
      } else {
        null
      }
    }
  val arrowPath = remember(isPll) { if (isPll) Path() else null }

  Canvas(
    modifier = modifier.size(cubeSize).semantics { this.contentDescription = contentDescription },
  ) {
    val minDim = size.minDimension
    val scale = minDim / DIAGRAM_VIEWBOX_SIZE

    val frameOriginPx = FRAME_ORIGIN * scale
    val frameSizePx = FRAME_SIZE * scale
    val frameRadiusPx = FRAME_RADIUS * scale

    drawRoundRect(
      color = frameColor,
      topLeft = Offset(frameOriginPx, frameOriginPx),
      size = Size(frameSizePx, frameSizePx),
      cornerRadius = CornerRadius(frameRadiusPx, frameRadiusPx),
    )

    if (darkBorderStroke != null) {
      val halfStroke = darkBorderStrokeWidthPx / 2f
      val insetSize = (frameSizePx - darkBorderStrokeWidthPx).coerceAtLeast(0f)
      drawRoundRect(
        color = CubeFrameColors.DarkBorder,
        topLeft = Offset(frameOriginPx + halfStroke, frameOriginPx + halfStroke),
        size = Size(insetSize, insetSize),
        cornerRadius = CornerRadius((frameRadiusPx - halfStroke).coerceAtLeast(0f)),
        style = darkBorderStroke,
      )
    }

    val stickerSizePx = STICKER_SIZE * scale
    val stickerSize = Size(stickerSizePx, stickerSizePx)
    val stickerCorner = CornerRadius(STICKER_RADIUS * scale)

    for (row in 0..2) {
      val topPx = STICKER_POSITIONS[row] * scale
      for (col in 0..2) {
        val leftPx = STICKER_POSITIONS[col] * scale
        val isYellow = ollTopYellow?.get(row * 3 + col) ?: true
        drawRoundRect(
          color = if (isYellow) CubeStickerColors.Yellow else stickerOffColor,
          topLeft = Offset(leftPx, topPx),
          size = stickerSize,
          cornerRadius = stickerCorner,
        )
      }
    }

    when (diagram) {
      is AlgorithmDiagram.Oll -> drawOllSideBars(diagram.sideBars, scale)
      is AlgorithmDiagram.Pll -> {
        val paint = arrowPaint ?: return@Canvas
        val path = arrowPath ?: return@Canvas
        val shadowScale = minDim / SHADOW_BASE_CANVAS_PX
        val shadowRadius = (SHADOW_BASE_RADIUS * shadowScale).coerceAtLeast(0.5f)
        val shadowDy = SHADOW_BASE_DY * shadowScale
        paint.setShadowLayer(shadowRadius, 0f, shadowDy, android.graphics.Color.BLACK)

        drawIntoCanvas { canvas ->
          val nativeCanvas = canvas.nativeCanvas
          for (polygon in arrowPolygons) {
            if (polygon.size < 6) continue
            path.reset()
            path.moveTo(polygon[0] * scale, polygon[1] * scale)
            var index = 2
            while (index < polygon.size) {
              path.lineTo(polygon[index] * scale, polygon[index + 1] * scale)
              index += 2
            }
            path.close()
            nativeCanvas.drawPath(path, paint)
          }
        }
      }
    }
  }
}

private fun DrawScope.drawOllSideBars(
  sideBars: Set<SideBar>,
  scale: Float,
) {
  val lengthPx = STICKER_SIZE * scale
  val thicknessPx = BAR_THICKNESS * scale
  val nearPx = BAR_NEAR_OFFSET * scale
  val farPx = BAR_FAR_OFFSET * scale
  val corner = CornerRadius(BAR_RADIUS * scale)
  val horizontalSize = Size(lengthPx, thicknessPx)
  val verticalSize = Size(thicknessPx, lengthPx)

  for (bar in sideBars) {
    val slotPx = STICKER_POSITIONS[bar.index] * scale
    val leftPx: Float
    val topPx: Float
    val barSize: Size
    when (bar.side) {
      SideBarSide.TOP -> {
        leftPx = slotPx
        topPx = nearPx
        barSize = horizontalSize
      }
      SideBarSide.BOTTOM -> {
        leftPx = slotPx
        topPx = farPx
        barSize = horizontalSize
      }
      SideBarSide.LEFT -> {
        leftPx = nearPx
        topPx = slotPx
        barSize = verticalSize
      }
      SideBarSide.RIGHT -> {
        leftPx = farPx
        topPx = slotPx
        barSize = verticalSize
      }
    }
    drawRoundRect(
      color = CubeStickerColors.Yellow,
      topLeft = Offset(leftPx, topPx),
      size = barSize,
      cornerRadius = corner,
    )
  }
}
