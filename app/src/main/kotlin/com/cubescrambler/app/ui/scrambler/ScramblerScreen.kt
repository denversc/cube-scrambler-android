package com.cubescrambler.app.ui.scrambler

import android.content.ClipData
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cubescrambler.app.R
import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.data.ScramblerCubeViewMode
import com.cubescrambler.app.ui.theme.CopyFeedbackDefaults
import com.cubescrambler.cube.CubeState
import com.cubescrambler.cube.Move
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Test tags exposed by the Scrambler screen and its subcomponents. */
object ScramblerTestTags {
  const val SCRAMBLE_CARD: String = "scrambler_scramble_card"
  const val SCRAMBLE_TEXT: String = "scrambler_scramble_text"
  const val COPY_BUTTON: String = "scrambler_copy_button"
  const val CUBE_NET_CARD: String = "scrambler_cube_net_card"
  const val CUBE_NET: String = "scrambler_cube_net"
  const val CUBE_SINGLE_FACE: String = "scrambler_cube_single_face"
  const val CUBE_SINGLE_FACE_RESET: String = "scrambler_cube_single_face_reset"
  const val CUBE_3D: String = "scrambler_cube_3d"
  const val CUBE_3D_RESET: String = "scrambler_cube_3d_reset"
  const val GENERATE_BUTTON: String = "scrambler_generate_button"
}

private const val MOVES_PER_ROW = 5

private val WIDE_LANDSCAPE_MIN_WIDTH = 560.dp
private val COMPACT_LANDSCAPE_MAX_HEIGHT = 260.dp
private val PORTRAIT_CARD_GAP = 12.dp
private val PORTRAIT_SCROLL_TOP_PADDING = 8.dp
private val PORTRAIT_SCROLL_BOTTOM_PADDING = 4.dp
private val MIN_PORTRAIT_CUBE_HEIGHT = 100.dp
private val COMPACT_CARD_INNER_WIDTH = 300.dp
private val WIDE_CARD_INNER_WIDTH = 420.dp
private val CardShape = RoundedCornerShape(16.dp)
private val RowStripeShape = RoundedCornerShape(8.dp)

/** Stateful Scrambler destination wired to [ScramblerViewModel]. */
@Composable
fun ScramblerScreen(
  viewModel: ScramblerViewModel,
  isDarkTheme: Boolean,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  ScramblerScreenContent(
    uiState = uiState,
    isDarkTheme = isDarkTheme,
    onGenerateNewScramble = viewModel::generateNewScramble,
    modifier = modifier,
  )
}

/** Stateless Scrambler screen content using an adaptive portrait/landscape layout. */
@Composable
fun ScramblerScreenContent(
  uiState: ScramblerUiState,
  isDarkTheme: Boolean,
  onGenerateNewScramble: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (!uiState.isLoaded) {
    Box(modifier = modifier.fillMaxSize())
    return
  }

  val cube3DAngleState = rememberCube3DAngleState()
  LaunchedEffect(uiState.cubeViewMode) {
    if (uiState.cubeViewMode != ScramblerCubeViewMode.CUBE_3D) {
      cube3DAngleState.reset()
    }
  }

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val isWideLandscape = maxWidth >= WIDE_LANDSCAPE_MIN_WIDTH && maxWidth > maxHeight
    if (isWideLandscape) {
      LandscapeScramblerLayout(
        uiState = uiState,
        cube3DAngleState = cube3DAngleState,
        isDarkTheme = isDarkTheme,
        onGenerateNewScramble = onGenerateNewScramble,
        availableHeight = maxHeight,
      )
    } else {
      PortraitScramblerLayout(
        uiState = uiState,
        cube3DAngleState = cube3DAngleState,
        isDarkTheme = isDarkTheme,
        onGenerateNewScramble = onGenerateNewScramble,
      )
    }
  }
}

private enum class PortraitScramblerSlot {
  SCRAMBLE,
  CUBE,
}

private fun cubeCardVerticalPadding(
  cubeViewMode: ScramblerCubeViewMode,
  basePadding: Dp,
): Dp =
  when (cubeViewMode) {
    ScramblerCubeViewMode.CUBE_3D -> minOf(basePadding, 4.dp)
    ScramblerCubeViewMode.SINGLE_FACE -> minOf(basePadding, 8.dp)
    ScramblerCubeViewMode.NET -> basePadding
  }

@Composable
private fun PortraitScramblerLayout(
  uiState: ScramblerUiState,
  cube3DAngleState: Cube3DAngleState,
  isDarkTheme: Boolean,
  onGenerateNewScramble: () -> Unit,
) {
  val cardVerticalPadding = cubeCardVerticalPadding(uiState.cubeViewMode, 10.dp)
  Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
    BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
      val viewportHeight = maxHeight
      Box(
        modifier =
          Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = PORTRAIT_SCROLL_TOP_PADDING, bottom = PORTRAIT_SCROLL_BOTTOM_PADDING),
      ) {
        SubcomposeLayout(modifier = Modifier.fillMaxWidth()) { constraints ->
          val looseConstraints = constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
          val scramblePlaceables =
            subcompose(PortraitScramblerSlot.SCRAMBLE) {
                ScrambleCard(
                  moves = uiState.moves,
                  generationId = uiState.generationId,
                  textScale = uiState.textScale,
                  isDarkTheme = isDarkTheme,
                )
              }
              .map { it.measure(looseConstraints) }
          val scrambleHeight = scramblePlaceables.maxOfOrNull { it.height } ?: 0
          val gapPx = PORTRAIT_CARD_GAP.roundToPx()
          val reservedHeight =
            PORTRAIT_SCROLL_TOP_PADDING +
              PORTRAIT_SCROLL_BOTTOM_PADDING +
              scrambleHeight.toDp() +
              PORTRAIT_CARD_GAP +
              cardVerticalPadding * 2
          val cubeAvailableHeight =
            (viewportHeight - reservedHeight).coerceAtLeast(MIN_PORTRAIT_CUBE_HEIGHT)

          val cubePlaceables =
            subcompose(PortraitScramblerSlot.CUBE) {
                CubeNetCard(
                  cubeState = uiState.cubeState,
                  generationId = uiState.generationId,
                  cubeScale = uiState.cubeScale,
                  cubeViewMode = uiState.cubeViewMode,
                  cube3DAngleState = cube3DAngleState,
                  isDarkTheme = isDarkTheme,
                  verticalPadding = cardVerticalPadding,
                  availableHeight = cubeAvailableHeight,
                )
              }
              .map { it.measure(looseConstraints) }
          val cubeHeight = cubePlaceables.maxOfOrNull { it.height } ?: 0
          layout(width = constraints.maxWidth, height = scrambleHeight + gapPx + cubeHeight) {
            scramblePlaceables.forEach { it.placeRelative(0, 0) }
            cubePlaceables.forEach { it.placeRelative(0, scrambleHeight + gapPx) }
          }
        }
      }
    }
    Box(modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp)) {
      GenerateScrambleButton(onClick = onGenerateNewScramble)
    }
  }
}

@Composable
private fun LandscapeScramblerLayout(
  uiState: ScramblerUiState,
  cube3DAngleState: Cube3DAngleState,
  isDarkTheme: Boolean,
  onGenerateNewScramble: () -> Unit,
  availableHeight: Dp,
) {
  val isCompactHeight = availableHeight < COMPACT_LANDSCAPE_MAX_HEIGHT
  val verticalPadding = if (isCompactHeight) 8.dp else 16.dp
  val paneHeight = (availableHeight - verticalPadding * 2).coerceAtLeast(0.dp)
  val baseCubeCardVerticalPadding = if (isCompactHeight) 10.dp else 20.dp
  val cubeCardVerticalPadding =
    cubeCardVerticalPadding(uiState.cubeViewMode, baseCubeCardVerticalPadding)
  val cubeAvailableHeight = (paneHeight - cubeCardVerticalPadding * 2).coerceAtLeast(0.dp)

  Row(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = verticalPadding),
    horizontalArrangement = Arrangement.spacedBy(16.dp),
    verticalAlignment = Alignment.Top,
  ) {
    if (isCompactHeight) {
      Column(
        modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        ScrambleCard(
          moves = uiState.moves,
          generationId = uiState.generationId,
          textScale = uiState.textScale,
          isDarkTheme = isDarkTheme,
        )
        GenerateScrambleButton(onClick = onGenerateNewScramble)
      }
    } else {
      Column(
        modifier = Modifier.weight(1f).fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
          contentAlignment = Alignment.TopCenter,
        ) {
          ScrambleCard(
            moves = uiState.moves,
            generationId = uiState.generationId,
            textScale = uiState.textScale,
            isDarkTheme = isDarkTheme,
          )
        }
        GenerateScrambleButton(onClick = onGenerateNewScramble)
      }
    }

    Box(
      modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
    ) {
      Box(
        modifier = Modifier.fillMaxWidth().heightIn(min = paneHeight),
        contentAlignment = Alignment.Center,
      ) {
        CubeNetCard(
          cubeState = uiState.cubeState,
          generationId = uiState.generationId,
          cubeScale = uiState.cubeScale,
          cubeViewMode = uiState.cubeViewMode,
          cube3DAngleState = cube3DAngleState,
          isDarkTheme = isDarkTheme,
          verticalPadding = cubeCardVerticalPadding,
          availableHeight = cubeAvailableHeight,
        )
      }
    }
  }
}

@Composable
private fun ScrambleCard(
  moves: List<Move>,
  generationId: Long,
  textScale: Int,
  isDarkTheme: Boolean,
) {
  val clipboard = LocalClipboard.current
  val coroutineScope = rememberCoroutineScope()
  val clipLabel = stringResource(R.string.nav_scrambler)
  val formattedMoves = remember(moves) { Move.formatMoves(moves) }
  var copyTrigger by remember(generationId, moves) { mutableIntStateOf(0) }
  val copied = copyTrigger > 0

  LaunchedEffect(copyTrigger, generationId, moves) {
    if (copyTrigger > 0) {
      delay(CopyFeedbackDefaults.DURATION_MILLIS)
      copyTrigger = 0
    }
  }

  OutlinedCard(
    modifier = Modifier.fillMaxWidth().testTag(ScramblerTestTags.SCRAMBLE_CARD),
    shape = CardShape,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 2.dp, bottom = 12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = stringResource(R.string.scrambler_card_header),
          style =
            MaterialTheme.typography.labelMedium.copy(
              fontWeight = FontWeight.SemiBold,
              letterSpacing = 0.8.sp,
            ),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        CopyScrambleButton(
          copied = copied,
          isDarkTheme = isDarkTheme,
          onClick = {
            if (moves.isNotEmpty()) {
              coroutineScope.launch {
                clipboard.setClipEntry(
                  ClipEntry(ClipData.newPlainText(clipLabel, formattedMoves)),
                )
                copyTrigger++
              }
            }
          },
        )
      }

      BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(end = 8.dp)) {
        val innerWidth = maxWidth
        Box(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
          Box(
            modifier = Modifier.widthIn(min = innerWidth),
            contentAlignment = Alignment.Center,
          ) {
            ScrambleMoveGrid(
              moves = moves,
              formattedMoves = formattedMoves,
              textScale = textScale,
              availableWidth = innerWidth,
              isDarkTheme = isDarkTheme,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun CopyScrambleButton(
  copied: Boolean,
  isDarkTheme: Boolean,
  onClick: () -> Unit,
) {
  val copiedTint =
    if (isDarkTheme) CopyFeedbackDefaults.DarkTint else CopyFeedbackDefaults.LightTint
  val copiedBackground =
    if (isDarkTheme) CopyFeedbackDefaults.DarkBackground else CopyFeedbackDefaults.LightBackground
  val copyCd = stringResource(R.string.scrambler_copy_cd)
  val copiedCd = stringResource(R.string.scrambler_copied_cd)

  IconButton(
    onClick = onClick,
    modifier =
      Modifier.size(48.dp)
        .semantics { contentDescription = if (copied) copiedCd else copyCd }
        .testTag(ScramblerTestTags.COPY_BUTTON),
  ) {
    AnimatedContent(
      targetState = copied,
      transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.8f)) togetherWith fadeOut() },
      label = "scramble_copy_feedback",
    ) { isCopied ->
      if (isCopied) {
        Box(
          modifier = Modifier.size(32.dp).clip(CircleShape).background(copiedBackground),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = copiedTint,
            modifier = Modifier.size(20.dp),
          )
        }
      } else {
        Icon(
          imageVector = Icons.Rounded.ContentCopy,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}

@Composable
private fun ScrambleMoveGrid(
  moves: List<Move>,
  formattedMoves: String,
  textScale: Int,
  availableWidth: Dp,
  isDarkTheme: Boolean,
) {
  val scale = textScale.coerceIn(AppSettings.MIN_SCALE, AppSettings.MAX_SCALE) / 100f
  val widthFraction =
    ((availableWidth - COMPACT_CARD_INNER_WIDTH) /
        (WIDE_CARD_INNER_WIDTH - COMPACT_CARD_INNER_WIDTH))
      .coerceIn(0f, 1f)
  val baseFontSizeSp = lerp(18.dp, 21.dp, widthFraction).value
  val scaledFontSize = (baseFontSizeSp * scale).sp
  val moveTextStyle =
    TextStyle(
      fontFamily = FontFamily.Monospace,
      fontWeight = FontWeight.SemiBold,
      fontSize = scaledFontSize,
      lineHeight = scaledFontSize * 1.25f,
      color = MaterialTheme.colorScheme.onSurface,
    )

  val textMeasurer = rememberTextMeasurer()
  val density = LocalDensity.current
  val moveCellWidth =
    remember(moveTextStyle, density) {
      with(density) { textMeasurer.measure(text = "WW", style = moveTextStyle).size.width.toDp() }
    }

  val columnGap = 8.dp * scale
  val cellHorizontalPadding = 12.dp * scale
  val rowHorizontalPadding = 6.dp * scale
  val rowVerticalPadding = (4.dp * scale).coerceAtLeast(2.dp)
  val minGridWidth =
    (moveCellWidth + cellHorizontalPadding) * MOVES_PER_ROW +
      columnGap * (MOVES_PER_ROW - 1) +
      rowHorizontalPadding * 2
  val gridWidth = max(availableWidth, minGridWidth)

  val stripeColor =
    if (isDarkTheme) {
      MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
      MaterialTheme.colorScheme.surfaceContainer
    }
  val rows = remember(moves) { moves.chunked(MOVES_PER_ROW) }

  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Column(
      modifier =
        Modifier.width(gridWidth).testTag(ScramblerTestTags.SCRAMBLE_TEXT).clearAndSetSemantics {
          text = AnnotatedString(formattedMoves)
        },
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      rows.forEachIndexed { rowIndex, rowMoves ->
        val isStriped = rowIndex % 2 == 0
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .then(if (isStriped) Modifier.background(stripeColor, RowStripeShape) else Modifier)
              .padding(horizontal = rowHorizontalPadding, vertical = rowVerticalPadding),
          horizontalArrangement = Arrangement.spacedBy(columnGap),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          for (colIndex in 0 until MOVES_PER_ROW) {
            val move = rowMoves.getOrNull(colIndex)
            Box(
              modifier = Modifier.weight(1f),
              contentAlignment = Alignment.Center,
            ) {
              Box(
                modifier = Modifier.width(moveCellWidth),
                contentAlignment = Alignment.CenterStart,
              ) {
                if (move != null) {
                  Text(
                    text = move.notation,
                    style = moveTextStyle,
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                    softWrap = false,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CubeNetCard(
  cubeState: CubeState,
  generationId: Long,
  cubeScale: Int,
  cubeViewMode: ScramblerCubeViewMode,
  cube3DAngleState: Cube3DAngleState,
  isDarkTheme: Boolean,
  verticalPadding: Dp = 12.dp,
  availableHeight: Dp = Dp.Unspecified,
) {
  OutlinedCard(
    modifier = Modifier.fillMaxWidth().testTag(ScramblerTestTags.CUBE_NET_CARD),
    shape = CardShape,
  ) {
    BoxWithConstraints(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = verticalPadding),
    ) {
      val innerWidth = maxWidth
      when (cubeViewMode) {
        ScramblerCubeViewMode.NET -> {
          Box(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            Box(
              modifier = Modifier.widthIn(min = innerWidth),
              contentAlignment = Alignment.Center,
            ) {
              CubeNetCanvas(
                cubeState = cubeState,
                cubeScale = cubeScale,
                isDarkTheme = isDarkTheme,
                availableWidth = innerWidth,
                availableHeight = availableHeight,
              )
            }
          }
        }
        ScramblerCubeViewMode.SINGLE_FACE -> {
          CubeSingleFaceCanvas(
            cubeState = cubeState,
            generationId = generationId,
            cubeScale = cubeScale,
            isDarkTheme = isDarkTheme,
            availableWidth = innerWidth,
            availableHeight = availableHeight,
          )
        }
        ScramblerCubeViewMode.CUBE_3D -> {
          Cube3DCanvas(
            cubeState = cubeState,
            cubeScale = cubeScale,
            isDarkTheme = isDarkTheme,
            angleState = cube3DAngleState,
            availableWidth = innerWidth,
            availableHeight = availableHeight,
          )
        }
      }
    }
  }
}

@Composable
private fun GenerateScrambleButton(onClick: () -> Unit) {
  Button(
    onClick = onClick,
    modifier =
      Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(ScramblerTestTags.GENERATE_BUTTON),
  ) {
    Text(
      text = stringResource(R.string.scrambler_generate_button),
      style = MaterialTheme.typography.titleSmall,
    )
  }
}
