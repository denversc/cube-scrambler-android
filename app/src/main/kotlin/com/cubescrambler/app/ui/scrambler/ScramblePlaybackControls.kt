package com.cubescrambler.app.ui.scrambler

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.cubescrambler.app.R
import com.cubescrambler.app.data.ScramblerCubeViewMode
import com.cubescrambler.cube.CubeState
import com.cubescrambler.cube.Move

@Stable
internal data class ScramblePlaybackController(
  val isActive: Boolean,
  val effectiveStatus: ScramblePlaybackStatus,
  val speed: ScramblePlaybackSpeed,
  val frame: Cube3DPlaybackFrame,
  val activeMoveIndex: Int?,
  val canStepBack: Boolean,
  val canStepForward: Boolean,
  val onPlayPauseClick: () -> Unit,
  val onStepBackClick: () -> Unit,
  val onStepForwardClick: () -> Unit,
  val onSpeedClick: () -> Unit,
  val onStopClick: () -> Unit,
)

/**
 * Manages animated 3D scramble playback state, frame-clock progression, and transport callbacks for
 * [ScramblerScreenContent].
 */
@Composable
internal fun rememberScramblePlaybackController(
  moves: List<Move>,
  cubeState: CubeState,
  generationId: Long,
  cubeViewMode: ScramblerCubeViewMode,
): ScramblePlaybackController {
  val precomputedStates = remember(moves) { precomputeScrambleStates(moves) }
  var playbackStatus by remember { mutableStateOf(ScramblePlaybackStatus.IDLE) }
  var stepDirection by remember { mutableStateOf<ScramblePlaybackStepDirection?>(null) }
  var playbackCursor by remember { mutableStateOf(ScramblePlaybackCursor()) }
  var playbackSpeed by remember { mutableStateOf(ScramblePlaybackSpeed.NORMAL) }
  val currentPlaybackSpeed by rememberUpdatedState(playbackSpeed)
  var playbackFrame by remember {
    mutableStateOf(Cube3DPlaybackFrame.static(cubeState))
  }

  // Cancel playback and show final scrambled state on new scramble or leaving 3D mode.
  LaunchedEffect(generationId, cubeViewMode, cubeState) {
    playbackStatus = ScramblePlaybackStatus.IDLE
    stepDirection = null
    playbackCursor = ScramblePlaybackCursor()
    playbackFrame = Cube3DPlaybackFrame.static(cubeState)
  }

  val isAnimating = playbackStatus == ScramblePlaybackStatus.PLAYING || stepDirection != null
  LaunchedEffect(
    playbackStatus,
    stepDirection,
    generationId,
    moves,
    cubeState,
    precomputedStates,
  ) {
    if (!isAnimating) return@LaunchedEffect
    if (moves.isEmpty()) {
      playbackStatus = ScramblePlaybackStatus.IDLE
      stepDirection = null
      playbackCursor = ScramblePlaybackCursor()
      playbackFrame = Cube3DPlaybackFrame.static(cubeState)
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
              moves = moves,
              direction = activeStep,
              scaledDtMs = scaledDtMs,
            )
          playbackCursor = result.cursor
          stepDirection = result.stepDirection
          if (result.stepDirection == null && result.cursor.moveIndex >= moves.size) {
            playbackStatus = ScramblePlaybackStatus.ENDED
          }
          playbackFrame =
            playbackFrameForCursor(
              cursor = result.cursor,
              moves = moves,
              precomputedStates = precomputedStates,
              finalState = cubeState,
            )
          return@withFrameNanos
        }

        val tick =
          advanceContinuousPlayback(
            cursor = playbackCursor,
            moves = moves,
            scaledDtMs = scaledDtMs,
          )
        playbackCursor = tick.cursor
        if (tick.isEnded) {
          // Finished playing all moves: stay in ENDED state so controls remain available for
          // stepping back or replaying until Stop is tapped.
          playbackStatus = ScramblePlaybackStatus.ENDED
          stepDirection = null
          playbackFrame = Cube3DPlaybackFrame.static(cubeState)
        } else {
          playbackFrame =
            playbackFrameForCursor(
              cursor = tick.cursor,
              moves = moves,
              precomputedStates = precomputedStates,
              finalState = cubeState,
            )
        }
      }
    }
  }

  val onPlayPauseClick: () -> Unit = {
    when {
      playbackStatus == ScramblePlaybackStatus.IDLE ||
        playbackStatus == ScramblePlaybackStatus.ENDED -> {
        if (moves.isNotEmpty()) {
          val startCursor =
            ScramblePlaybackCursor(moveIndex = 0, elapsedMs = 0f, inSolvedHold = true)
          playbackCursor = startCursor
          stepDirection = null
          playbackFrame =
            playbackFrameForCursor(
              cursor = startCursor,
              moves = moves,
              precomputedStates = precomputedStates,
              finalState = cubeState,
            )
          playbackStatus = ScramblePlaybackStatus.PLAYING
        }
      }
      isAnimating -> {
        stepDirection = null
        playbackStatus = ScramblePlaybackStatus.PAUSED
      }
      else -> {
        if (playbackCursor.moveIndex >= moves.size && moves.isNotEmpty()) {
          val startCursor =
            ScramblePlaybackCursor(moveIndex = 0, elapsedMs = 0f, inSolvedHold = true)
          playbackCursor = startCursor
          playbackFrame =
            playbackFrameForCursor(
              cursor = startCursor,
              moves = moves,
              precomputedStates = precomputedStates,
              finalState = cubeState,
            )
        }
        stepDirection = null
        playbackStatus = ScramblePlaybackStatus.PLAYING
      }
    }
  }

  val onStepBackClick: () -> Unit = {
    val result = startStepBack(playbackCursor, moves, stepDirection)
    playbackStatus = ScramblePlaybackStatus.PAUSED
    playbackCursor = result.cursor
    stepDirection = result.stepDirection
    playbackFrame =
      playbackFrameForCursor(
        cursor = result.cursor,
        moves = moves,
        precomputedStates = precomputedStates,
        finalState = cubeState,
      )
  }

  val onStepForwardClick: () -> Unit = {
    val result = startStepForward(playbackCursor, moves, stepDirection)
    playbackStatus =
      if (result.stepDirection == null && result.cursor.moveIndex >= moves.size) {
        ScramblePlaybackStatus.ENDED
      } else {
        ScramblePlaybackStatus.PAUSED
      }
    playbackCursor = result.cursor
    stepDirection = result.stepDirection
    playbackFrame =
      playbackFrameForCursor(
        cursor = result.cursor,
        moves = moves,
        precomputedStates = precomputedStates,
        finalState = cubeState,
      )
  }

  val onSpeedClick: () -> Unit = { playbackSpeed = playbackSpeed.next() }

  val onStopClick: () -> Unit = {
    playbackStatus = ScramblePlaybackStatus.IDLE
    stepDirection = null
    playbackCursor = ScramblePlaybackCursor()
    playbackFrame = Cube3DPlaybackFrame.static(cubeState)
  }

  val isActive = playbackStatus != ScramblePlaybackStatus.IDLE
  // Expose PLAYING to child buttons while a single-move step animates so Play/Pause shows Pause.
  val effectiveStatus =
    if (stepDirection != null) ScramblePlaybackStatus.PLAYING else playbackStatus

  return ScramblePlaybackController(
    isActive = isActive,
    effectiveStatus = effectiveStatus,
    speed = playbackSpeed,
    frame = playbackFrame,
    activeMoveIndex = if (isActive) playbackFrame.activeMoveIndex else null,
    canStepBack = canStepPlaybackBack(playbackCursor, moves, stepDirection),
    canStepForward = canStepPlaybackForward(playbackCursor, moves, stepDirection),
    onPlayPauseClick = onPlayPauseClick,
    onStepBackClick = onStepBackClick,
    onStepForwardClick = onStepForwardClick,
    onSpeedClick = onSpeedClick,
    onStopClick = onStopClick,
  )
}

@Composable
internal fun PlaybackControlsBar(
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
  val playPauseIcon = playbackStatus.actionIcon
  val playPauseCd = stringResource(playbackStatus.actionContentDescriptionRes)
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
