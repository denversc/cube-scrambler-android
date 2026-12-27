package com.cubescrambler.app.ui.scrambler

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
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
import com.cubescrambler.app.data.ScramblerCubeStyle
import com.cubescrambler.app.data.ScramblerCubeViewMode
import com.cubescrambler.app.ui.components.CopyPayload
import com.cubescrambler.cube.CubeState
import com.cubescrambler.cube.Move

/** Test tags exposed by the Scrambler screen and its subcomponents. */
object ScramblerTestTags {
  const val SCRAMBLE_CARD: String = "scrambler_scramble_card"
  const val SCRAMBLE_TEXT: String = "scrambler_scramble_text"
  const val COPY_BUTTON: String = "scrambler_copy_button"
  const val CUBE_NET_CARD: String = "scrambler_cube_net_card"
  const val CUBE_NET: String = "scrambler_cube_net"
  const val CUBE_NET_RESET: String = "scrambler_cube_net_reset"
  const val CUBE_SINGLE_FACE: String = "scrambler_cube_single_face"
  const val CUBE_SINGLE_FACE_RESET: String = "scrambler_cube_single_face_reset"
  const val CUBE_3D: String = "scrambler_cube_3d"
  const val CUBE_3D_RESET: String = "scrambler_cube_3d_reset"
  const val CUBE_3D_PLAY_PAUSE: String = "scrambler_cube_3d_play_pause"
  const val GENERATE_BUTTON: String = "scrambler_generate_button"
  const val PLAYBACK_CONTROLS_BAR: String = "scrambler_playback_controls_bar"
  const val PLAYBACK_SPEED: String = "scrambler_playback_speed"
  const val PLAYBACK_STEP_BACK: String = "scrambler_playback_step_back"
  const val PLAYBACK_PLAY_PAUSE: String = "scrambler_playback_play_pause"
  const val PLAYBACK_STEP_FORWARD: String = "scrambler_playback_step_forward"
  const val PLAYBACK_STOP: String = "scrambler_playback_stop"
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
  onCopyPayloadChanged: (CopyPayload?) -> Unit,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val currentOnCopyPayloadChanged by rememberUpdatedState(onCopyPayloadChanged)

  LaunchedEffect(uiState.isLoaded, uiState.generationId, uiState.moves) {
    val payload =
      if (uiState.isLoaded && uiState.moves.isNotEmpty()) {
        CopyPayload(text = Move.formatMoves(uiState.moves), resetKey = uiState.generationId)
      } else {
        null
      }
    currentOnCopyPayloadChanged(payload)
  }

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
  val cubeNetZoomState = rememberCubeNetZoomState()
  val precomputedStates = remember(uiState.moves) { precomputeScrambleStates(uiState.moves) }
  var playbackStatus by remember { mutableStateOf(ScramblePlaybackStatus.IDLE) }
  var stepDirection by remember { mutableStateOf<ScramblePlaybackStepDirection?>(null) }
  var playbackCursor by remember { mutableStateOf(ScramblePlaybackCursor()) }
  var playbackSpeed by remember { mutableStateOf(ScramblePlaybackSpeed.NORMAL) }
  val currentPlaybackSpeed by rememberUpdatedState(playbackSpeed)
  var playbackFrame by remember {
    mutableStateOf(Cube3DPlaybackFrame.static(uiState.cubeState))
  }

  // Keep Net zoom and pan across new scrambles, resetting only when leaving Net mode.
  LaunchedEffect(uiState.cubeViewMode) {
    if (uiState.cubeViewMode != ScramblerCubeViewMode.NET) {
      cubeNetZoomState.reset()
    }
  }

  // Cancel playback and show final scrambled state on new scramble or leaving 3D mode.
  LaunchedEffect(uiState.generationId, uiState.cubeViewMode, uiState.cubeState) {
    if (uiState.cubeViewMode != ScramblerCubeViewMode.CUBE_3D) {
      cube3DAngleState.reset()
    }
    playbackStatus = ScramblePlaybackStatus.IDLE
    stepDirection = null
    playbackCursor = ScramblePlaybackCursor()
    playbackFrame = Cube3DPlaybackFrame.static(uiState.cubeState)
  }

  val isAnimating = playbackStatus == ScramblePlaybackStatus.PLAYING || stepDirection != null
  LaunchedEffect(
    playbackStatus,
    stepDirection,
    uiState.generationId,
    uiState.moves,
    precomputedStates,
  ) {
    if (!isAnimating) return@LaunchedEffect
    if (uiState.moves.isEmpty()) {
      playbackStatus = ScramblePlaybackStatus.IDLE
      stepDirection = null
      playbackCursor = ScramblePlaybackCursor()
      playbackFrame = Cube3DPlaybackFrame.static(uiState.cubeState)
      return@LaunchedEffect
    }

    var lastFrameNanos = 0L
    while (playbackStatus == ScramblePlaybackStatus.PLAYING || stepDirection != null) {
      withFrameNanos { frameNanos ->
        val rawDtMs =
          if (lastFrameNanos == 0L) 0f
          else ((frameNanos - lastFrameNanos) / 1_000_000f).coerceIn(0f, 100f)
        lastFrameNanos = frameNanos
        // Store elapsed time in nominal 1× ms so mid-turn speed toggles never jump.
        val scaledDtMs = rawDtMs * currentPlaybackSpeed.multiplier

        val activeStep = stepDirection
        if (activeStep != null) {
          val result =
            advanceStepAnimation(
              cursor = playbackCursor,
              moves = uiState.moves,
              direction = activeStep,
              scaledDtMs = scaledDtMs,
            )
          playbackCursor = result.cursor
          stepDirection = result.stepDirection
          if (result.stepDirection == null && result.cursor.moveIndex >= uiState.moves.size) {
            playbackStatus = ScramblePlaybackStatus.ENDED
          }
          playbackFrame =
            playbackFrameForCursor(
              cursor = result.cursor,
              moves = uiState.moves,
              precomputedStates = precomputedStates,
              finalState = uiState.cubeState,
            )
          return@withFrameNanos
        }

        var moveIndex = playbackCursor.moveIndex
        var elapsedMs = playbackCursor.elapsedMs
        var inSolvedHold = playbackCursor.inSolvedHold

        if (inSolvedHold) {
          elapsedMs += scaledDtMs
          if (elapsedMs >= SCRAMBLE_PLAYBACK_SOLVED_HOLD_MS) {
            elapsedMs -= SCRAMBLE_PLAYBACK_SOLVED_HOLD_MS
            inSolvedHold = false
          } else {
            val nextCursor =
              ScramblePlaybackCursor(
                moveIndex = moveIndex,
                elapsedMs = elapsedMs,
                inSolvedHold = true,
              )
            playbackCursor = nextCursor
            playbackFrame =
              playbackFrameForCursor(
                cursor = nextCursor,
                moves = uiState.moves,
                precomputedStates = precomputedStates,
                finalState = uiState.cubeState,
              )
            return@withFrameNanos
          }
        }

        var remainingDt = scaledDtMs
        while (moveIndex < uiState.moves.size) {
          val move = uiState.moves[moveIndex]
          val spec = sliceSpecForMove(move)
          if (spec == null) {
            moveIndex++
            elapsedMs = 0f
            continue
          }
          elapsedMs += remainingDt
          remainingDt = 0f
          if (elapsedMs >= spec.durationMillis) {
            remainingDt = elapsedMs - spec.durationMillis
            elapsedMs = 0f
            moveIndex++
            continue
          }
          val nextCursor =
            ScramblePlaybackCursor(
              moveIndex = moveIndex,
              elapsedMs = elapsedMs,
              inSolvedHold = false,
            )
          playbackCursor = nextCursor
          playbackFrame =
            playbackFrameForCursor(
              cursor = nextCursor,
              moves = uiState.moves,
              precomputedStates = precomputedStates,
              finalState = uiState.cubeState,
            )
          return@withFrameNanos
        }

        // Finished playing all moves: stay in ENDED state so controls remain available for
        // stepping back or replaying until Stop is tapped.
        playbackStatus = ScramblePlaybackStatus.ENDED
        stepDirection = null
        playbackCursor = ScramblePlaybackCursor(moveIndex = uiState.moves.size, elapsedMs = 0f)
        playbackFrame = Cube3DPlaybackFrame.static(uiState.cubeState)
      }
    }
  }

  val onPlayPauseClick: () -> Unit = {
    when {
      playbackStatus == ScramblePlaybackStatus.IDLE ||
        playbackStatus == ScramblePlaybackStatus.ENDED -> {
        if (uiState.moves.isNotEmpty()) {
          val startCursor =
            ScramblePlaybackCursor(moveIndex = 0, elapsedMs = 0f, inSolvedHold = true)
          playbackCursor = startCursor
          stepDirection = null
          playbackFrame =
            playbackFrameForCursor(
              cursor = startCursor,
              moves = uiState.moves,
              precomputedStates = precomputedStates,
              finalState = uiState.cubeState,
            )
          playbackStatus = ScramblePlaybackStatus.PLAYING
        }
      }
      isAnimating -> {
        stepDirection = null
        playbackStatus = ScramblePlaybackStatus.PAUSED
      }
      else -> {
        if (playbackCursor.moveIndex >= uiState.moves.size && uiState.moves.isNotEmpty()) {
          val startCursor =
            ScramblePlaybackCursor(moveIndex = 0, elapsedMs = 0f, inSolvedHold = true)
          playbackCursor = startCursor
          playbackFrame =
            playbackFrameForCursor(
              cursor = startCursor,
              moves = uiState.moves,
              precomputedStates = precomputedStates,
              finalState = uiState.cubeState,
            )
        }
        stepDirection = null
        playbackStatus = ScramblePlaybackStatus.PLAYING
      }
    }
  }

  val onStepBackClick: () -> Unit = {
    val result = startStepBack(playbackCursor, uiState.moves, stepDirection)
    playbackStatus = ScramblePlaybackStatus.PAUSED
    playbackCursor = result.cursor
    stepDirection = result.stepDirection
    playbackFrame =
      playbackFrameForCursor(
        cursor = result.cursor,
        moves = uiState.moves,
        precomputedStates = precomputedStates,
        finalState = uiState.cubeState,
      )
  }

  val onStepForwardClick: () -> Unit = {
    val result = startStepForward(playbackCursor, uiState.moves, stepDirection)
    playbackStatus =
      if (result.stepDirection == null && result.cursor.moveIndex >= uiState.moves.size) {
        ScramblePlaybackStatus.ENDED
      } else {
        ScramblePlaybackStatus.PAUSED
      }
    playbackCursor = result.cursor
    stepDirection = result.stepDirection
    playbackFrame =
      playbackFrameForCursor(
        cursor = result.cursor,
        moves = uiState.moves,
        precomputedStates = precomputedStates,
        finalState = uiState.cubeState,
      )
  }

  val onSpeedClick: () -> Unit = { playbackSpeed = playbackSpeed.next() }

  val onStopClick: () -> Unit = {
    playbackStatus = ScramblePlaybackStatus.IDLE
    stepDirection = null
    playbackCursor = ScramblePlaybackCursor()
    playbackFrame = Cube3DPlaybackFrame.static(uiState.cubeState)
  }

  // Expose PLAYING to child buttons while a single-move step animates so Play/Pause shows Pause.
  val effectivePlaybackStatus =
    if (stepDirection != null) ScramblePlaybackStatus.PLAYING else playbackStatus

  val activeMoveIndex =
    if (playbackStatus != ScramblePlaybackStatus.IDLE) playbackFrame.activeMoveIndex else null

  val bottomAction: @Composable () -> Unit = {
    if (playbackStatus != ScramblePlaybackStatus.IDLE) {
      PlaybackControlsBar(
        playbackStatus = effectivePlaybackStatus,
        playbackSpeed = playbackSpeed,
        canStepBack = canStepPlaybackBack(playbackCursor, uiState.moves, stepDirection),
        canStepForward = canStepPlaybackForward(playbackCursor, uiState.moves, stepDirection),
        onSpeedClick = onSpeedClick,
        onStepBackClick = onStepBackClick,
        onPlayPauseClick = onPlayPauseClick,
        onStepForwardClick = onStepForwardClick,
        onStopClick = onStopClick,
      )
    } else {
      GenerateScrambleButton(onClick = onGenerateNewScramble)
    }
  }

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val isWideLandscape = maxWidth >= WIDE_LANDSCAPE_MIN_WIDTH && maxWidth > maxHeight
    if (isWideLandscape) {
      LandscapeScramblerLayout(
        uiState = uiState,
        cube3DAngleState = cube3DAngleState,
        cubeNetZoomState = cubeNetZoomState,
        playbackFrame = playbackFrame,
        playbackStatus = effectivePlaybackStatus,
        activeMoveIndex = activeMoveIndex,
        onPlayPauseClick = onPlayPauseClick,
        isDarkTheme = isDarkTheme,
        bottomAction = bottomAction,
        availableHeight = maxHeight,
      )
    } else {
      PortraitScramblerLayout(
        uiState = uiState,
        cube3DAngleState = cube3DAngleState,
        cubeNetZoomState = cubeNetZoomState,
        playbackFrame = playbackFrame,
        playbackStatus = effectivePlaybackStatus,
        activeMoveIndex = activeMoveIndex,
        onPlayPauseClick = onPlayPauseClick,
        isDarkTheme = isDarkTheme,
        bottomAction = bottomAction,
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
  cubeNetZoomState: CubeNetZoomState,
  playbackFrame: Cube3DPlaybackFrame,
  playbackStatus: ScramblePlaybackStatus,
  activeMoveIndex: Int?,
  onPlayPauseClick: () -> Unit,
  isDarkTheme: Boolean,
  bottomAction: @Composable () -> Unit,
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
                  textScale = uiState.textScale,
                  isDarkTheme = isDarkTheme,
                  activeMoveIndex = activeMoveIndex,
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
                  cubeViewMode = uiState.cubeViewMode,
                  cubeStyle = uiState.cubeStyle,
                  cube3DAngleState = cube3DAngleState,
                  cubeNetZoomState = cubeNetZoomState,
                  playbackFrame = playbackFrame,
                  playbackStatus = playbackStatus,
                  playbackEnabled = uiState.moves.isNotEmpty(),
                  onPlayPauseClick = onPlayPauseClick,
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
      bottomAction()
    }
  }
}

@Composable
private fun LandscapeScramblerLayout(
  uiState: ScramblerUiState,
  cube3DAngleState: Cube3DAngleState,
  cubeNetZoomState: CubeNetZoomState,
  playbackFrame: Cube3DPlaybackFrame,
  playbackStatus: ScramblePlaybackStatus,
  activeMoveIndex: Int?,
  onPlayPauseClick: () -> Unit,
  isDarkTheme: Boolean,
  bottomAction: @Composable () -> Unit,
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
          textScale = uiState.textScale,
          isDarkTheme = isDarkTheme,
          activeMoveIndex = activeMoveIndex,
        )
        bottomAction()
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
            textScale = uiState.textScale,
            isDarkTheme = isDarkTheme,
            activeMoveIndex = activeMoveIndex,
          )
        }
        bottomAction()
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
          cubeViewMode = uiState.cubeViewMode,
          cubeStyle = uiState.cubeStyle,
          cube3DAngleState = cube3DAngleState,
          cubeNetZoomState = cubeNetZoomState,
          playbackFrame = playbackFrame,
          playbackStatus = playbackStatus,
          playbackEnabled = uiState.moves.isNotEmpty(),
          onPlayPauseClick = onPlayPauseClick,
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
  textScale: Int,
  isDarkTheme: Boolean,
  activeMoveIndex: Int? = null,
) {
  val formattedMoves = remember(moves) { Move.formatMoves(moves) }

  OutlinedCard(
    modifier = Modifier.fillMaxWidth().testTag(ScramblerTestTags.SCRAMBLE_CARD),
    shape = CardShape,
  ) {
    BoxWithConstraints(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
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
            activeMoveIndex = activeMoveIndex,
          )
        }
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
  activeMoveIndex: Int? = null,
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
  val activePillColor = MaterialTheme.colorScheme.primaryContainer
  val activeTextColor = MaterialTheme.colorScheme.onPrimaryContainer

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
            val moveIndex = rowIndex * MOVES_PER_ROW + colIndex
            val move = rowMoves.getOrNull(colIndex)
            val isActive = move != null && moveIndex == activeMoveIndex
            Box(
              modifier =
                Modifier.weight(1f)
                  .then(
                    if (isActive) {
                      Modifier.background(activePillColor, RoundedCornerShape(6.dp))
                    } else {
                      Modifier
                    },
                  ),
              contentAlignment = Alignment.Center,
            ) {
              Box(
                modifier = Modifier.width(moveCellWidth),
                contentAlignment = Alignment.CenterStart,
              ) {
                if (move != null) {
                  Text(
                    text = move.notation,
                    style =
                      if (isActive) moveTextStyle.copy(color = activeTextColor) else moveTextStyle,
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
  cubeViewMode: ScramblerCubeViewMode,
  cubeStyle: ScramblerCubeStyle = ScramblerCubeStyle.STICKERED,
  cube3DAngleState: Cube3DAngleState,
  cubeNetZoomState: CubeNetZoomState,
  playbackFrame: Cube3DPlaybackFrame,
  playbackStatus: ScramblePlaybackStatus,
  playbackEnabled: Boolean,
  onPlayPauseClick: () -> Unit,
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
          CubeNetCanvas(
            cubeState = cubeState,
            zoomState = cubeNetZoomState,
            isDarkTheme = isDarkTheme,
            availableWidth = innerWidth,
            availableHeight = availableHeight,
          )
        }
        ScramblerCubeViewMode.SINGLE_FACE -> {
          CubeSingleFaceCanvas(
            cubeState = cubeState,
            generationId = generationId,
            isDarkTheme = isDarkTheme,
            availableWidth = innerWidth,
            availableHeight = availableHeight,
          )
        }
        ScramblerCubeViewMode.CUBE_3D -> {
          Cube3DCanvas(
            cubeState = cubeState,
            cubeStyle = cubeStyle,
            isDarkTheme = isDarkTheme,
            angleState = cube3DAngleState,
            playbackFrame = playbackFrame,
            playbackStatus = playbackStatus,
            playbackEnabled = playbackEnabled,
            onPlayPauseClick = onPlayPauseClick,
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

@Composable
private fun PlaybackControlsBar(
  playbackStatus: ScramblePlaybackStatus,
  playbackSpeed: ScramblePlaybackSpeed,
  canStepBack: Boolean,
  canStepForward: Boolean,
  onSpeedClick: () -> Unit,
  onStepBackClick: () -> Unit,
  onPlayPauseClick: () -> Unit,
  onStepForwardClick: () -> Unit,
  onStopClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val speedCd = stringResource(R.string.scrambler_playback_speed_cd, playbackSpeed.label)
  val stepBackCd = stringResource(R.string.scrambler_playback_step_back_cd)
  val playPauseIcon =
    when (playbackStatus) {
      ScramblePlaybackStatus.PLAYING -> Icons.Rounded.Pause
      ScramblePlaybackStatus.ENDED -> Icons.Rounded.Replay
      ScramblePlaybackStatus.IDLE,
      ScramblePlaybackStatus.PAUSED -> Icons.Rounded.PlayArrow
    }
  val playPauseCd =
    stringResource(
      when (playbackStatus) {
        ScramblePlaybackStatus.PLAYING -> R.string.scrambler_cube_pause_cd
        ScramblePlaybackStatus.ENDED -> R.string.scrambler_playback_replay_cd
        ScramblePlaybackStatus.IDLE,
        ScramblePlaybackStatus.PAUSED -> R.string.scrambler_cube_play_cd
      },
    )
  val stepForwardCd = stringResource(R.string.scrambler_playback_step_forward_cd)
  val stopCd = stringResource(R.string.scrambler_playback_stop_cd)

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .testTag(ScramblerTestTags.PLAYBACK_CONTROLS_BAR),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    FilledTonalButton(
      onClick = onSpeedClick,
      contentPadding = PaddingValues(horizontal = 8.dp),
      modifier =
        Modifier.widthIn(min = 64.dp)
          .heightIn(min = 48.dp)
          .semantics { contentDescription = speedCd }
          .testTag(ScramblerTestTags.PLAYBACK_SPEED),
    ) {
      Text(
        text = playbackSpeed.label,
        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.clearAndSetSemantics {},
      )
    }
    FilledTonalIconButton(
      onClick = onStepBackClick,
      enabled = canStepBack,
      modifier = Modifier.size(48.dp).testTag(ScramblerTestTags.PLAYBACK_STEP_BACK),
    ) {
      Icon(
        imageVector = Icons.Rounded.SkipPrevious,
        contentDescription = stepBackCd,
      )
    }
    Button(
      onClick = onPlayPauseClick,
      contentPadding = PaddingValues(horizontal = 8.dp),
      modifier =
        Modifier.weight(1f).heightIn(min = 48.dp).testTag(ScramblerTestTags.PLAYBACK_PLAY_PAUSE),
    ) {
      Icon(
        imageVector = playPauseIcon,
        contentDescription = playPauseCd,
      )
    }
    FilledTonalIconButton(
      onClick = onStepForwardClick,
      enabled = canStepForward,
      modifier = Modifier.size(48.dp).testTag(ScramblerTestTags.PLAYBACK_STEP_FORWARD),
    ) {
      Icon(
        imageVector = Icons.Rounded.SkipNext,
        contentDescription = stepForwardCd,
      )
    }
    FilledTonalIconButton(
      onClick = onStopClick,
      modifier = Modifier.size(48.dp).testTag(ScramblerTestTags.PLAYBACK_STOP),
    ) {
      Icon(
        imageVector = Icons.Rounded.Stop,
        contentDescription = stopCd,
      )
    }
  }
}
