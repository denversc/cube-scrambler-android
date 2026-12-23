package com.cubescrambler.app.ui.timer

import com.cubescrambler.app.data.AppSettings
import com.cubescrambler.app.data.TimerLayout
import com.cubescrambler.app.data.TimerStartMode

/** Monotonic nanosecond clock for deterministic solve timing. */
fun interface MonotonicClock {
  fun nowNanos(): Long
}

/** Lifecycle phase of the StackMat-inspired solve timer. */
enum class TimerPhase {
  IDLE,
  HOLDING,
  ARMED,
  RUNNING,
  STOPPED,
}

/** Physical touch pad in [TimerLayout.PADS] mode. */
enum class TimerPad {
  LEFT,
  RIGHT,
}

/** Key timer transitions that trigger optional haptic feedback. */
enum class TimerHapticEvent {
  ARMED,
  STARTED,
  STOPPED,
}

/** Tokenized hold-delay request scheduled externally (e.g. by a coroutine in `TimerViewModel`). */
data class HoldSchedule(
  val token: Long,
  val delayMillis: Long,
)

/** Side-effect instruction describing how the host should manage the active hold timer. */
sealed interface HoldAction {
  data object None : HoldAction

  data object Cancel : HoldAction

  data class Schedule(val schedule: HoldSchedule) : HoldAction
}

/** Immutable snapshot of [TimerStateMachine] state. */
data class TimerSnapshot(
  val phase: TimerPhase = TimerPhase.IDLE,
  val elapsedMillis: Long = 0L,
  val solveId: Long = 0L,
  val isLeftPadPressed: Boolean = false,
  val isRightPadPressed: Boolean = false,
  val isDeckPressed: Boolean = false,
)

/** Result of applying an event to [TimerStateMachine]. */
data class TimerTransition(
  val snapshot: TimerSnapshot,
  val holdAction: HoldAction = HoldAction.None,
  val hapticEvent: TimerHapticEvent? = null,
)

/**
 * Pure Kotlin state machine for the solve timer.
 *
 * Enforces:
 * - Independent multi-touch pointer tracking for Left/Right pads (`PADS`) and full deck
 *   (`MINIMAL`).
 * - `HOLD` mode (including `0ms` immediate arming) and `INSTANT` mode (single-pad start in `PADS`).
 * - `BothSafe` safety: preserves the previous `STOPPED` solve time across aborted holds (resetting
 *   to `0L` only when entering `ARMED` or `RUNNING`), requires all active pointers to lift after a
 *   stop, and enforces a post-stop cooldown (`STOP_COOLDOWN_MILLIS`, default `300ms`) where any
 *   premature touch-down latches `ignoreUntilAllPointersUp` until lifted.
 * - Pointer cancellation (`on*PointerCancel`) and `onPause()` never start the timer.
 */
class TimerStateMachine(
  private val clock: MonotonicClock,
  startMode: TimerStartMode = TimerStartMode.HOLD,
  holdTimeMillis: Int = AppSettings.DEFAULT_TIMER_HOLD_TIME_MILLIS,
  layout: TimerLayout = TimerLayout.PADS,
  private val stopCooldownMillis: Long = STOP_COOLDOWN_MILLIS,
) {
  private var startMode: TimerStartMode = startMode
  private var holdTimeMillis: Long = clampHoldMillis(holdTimeMillis)
  private var layout: TimerLayout = layout

  private var phase: TimerPhase = TimerPhase.IDLE
  private var elapsedMillis: Long = 0L
  private var lastCompletedElapsedMillis: Long? = null
  private var solveId: Long = 0L
  private var runStartNanos: Long = 0L
  private var lastStopNanos: Long? = null
  private var ignoreUntilAllPointersUp: Boolean = false
  private var activeHoldToken: Long = NO_HOLD_TOKEN
  private var nextHoldToken: Long = 1L

  private val leftPointers: MutableSet<Long> = mutableSetOf()
  private val rightPointers: MutableSet<Long> = mutableSetOf()
  private val deckPointers: MutableSet<Long> = mutableSetOf()

  /** Current immutable snapshot. */
  val snapshot: TimerSnapshot
    get() = buildSnapshot()

  /**
   * Applies updated timer configuration without interrupting an active [TimerPhase.RUNNING] solve.
   */
  fun updateConfig(
    startMode: TimerStartMode,
    holdTimeMillis: Int,
    layout: TimerLayout,
  ): TimerTransition {
    val layoutChanged = this.layout != layout
    val startModeChanged = this.startMode != startMode
    val clampedHoldMillis = clampHoldMillis(holdTimeMillis)
    val holdTimeChanged = this.holdTimeMillis != clampedHoldMillis
    this.startMode = startMode
    this.holdTimeMillis = clampedHoldMillis
    this.layout = layout

    var holdAction: HoldAction = HoldAction.None
    if (layoutChanged) {
      clearPointers()
      if (phase == TimerPhase.HOLDING || phase == TimerPhase.ARMED) {
        holdAction = abortHoldOrArm()
      }
    } else if (
      (startModeChanged && (phase == TimerPhase.HOLDING || phase == TimerPhase.ARMED)) ||
        (holdTimeChanged && phase == TimerPhase.HOLDING)
    ) {
      holdAction = abortHoldOrArm()
    }
    return TimerTransition(snapshot = buildSnapshot(), holdAction = holdAction)
  }

  /** Handles a pointer pressing down on [pad] in [TimerLayout.PADS] mode. */
  fun onPadPointerDown(
    pad: TimerPad,
    pointerId: Long,
  ): TimerTransition {
    if (layout != TimerLayout.PADS) {
      return TimerTransition(buildSnapshot())
    }
    val targetSet = pointersFor(pad)
    if (!targetSet.add(pointerId)) {
      return TimerTransition(buildSnapshot())
    }

    if (ignoreUntilAllPointersUp) {
      return TimerTransition(buildSnapshot())
    }

    val nowNanos = clock.nowNanos()
    if (phase == TimerPhase.RUNNING) {
      return if (isBothPadsPressed()) {
        stopTimer(nowNanos)
      } else {
        TimerTransition(buildSnapshot())
      }
    }

    if (isInStopCooldown(nowNanos)) {
      ignoreUntilAllPointersUp = true
      return TimerTransition(buildSnapshot())
    }

    if (startMode == TimerStartMode.INSTANT) {
      return startTimer(nowNanos)
    }

    return if (isBothPadsPressed()) {
      beginHolding()
    } else {
      TimerTransition(buildSnapshot())
    }
  }

  /** Handles a pointer lifting cleanly from [pad]. */
  fun onPadPointerUp(
    pad: TimerPad,
    pointerId: Long,
  ): TimerTransition {
    val removed = pointersFor(pad).remove(pointerId)
    if (!removed) {
      return TimerTransition(buildSnapshot())
    }
    if (allPointersEmpty()) {
      ignoreUntilAllPointersUp = false
    }
    if (layout != TimerLayout.PADS) {
      return TimerTransition(buildSnapshot())
    }
    return if (!isBothPadsPressed()) {
      releaseHold(clock.nowNanos())
    } else {
      TimerTransition(buildSnapshot())
    }
  }

  /** Handles a cancelled/stolen pointer on [pad]. Never starts the timer. */
  fun onPadPointerCancel(
    pad: TimerPad,
    pointerId: Long,
  ): TimerTransition {
    val removed = pointersFor(pad).remove(pointerId)
    if (!removed) {
      return TimerTransition(buildSnapshot())
    }
    if (allPointersEmpty()) {
      ignoreUntilAllPointersUp = false
    }
    if (layout != TimerLayout.PADS) {
      return TimerTransition(buildSnapshot())
    }
    return if (!isBothPadsPressed() && (phase == TimerPhase.HOLDING || phase == TimerPhase.ARMED)) {
      TimerTransition(snapshot = buildSnapshotAfterAbort(), holdAction = HoldAction.Cancel)
    } else {
      TimerTransition(buildSnapshot())
    }
  }

  /** Handles a pointer pressing down anywhere on the deck in [TimerLayout.MINIMAL] mode. */
  fun onDeckPointerDown(pointerId: Long): TimerTransition {
    if (layout != TimerLayout.MINIMAL) {
      return TimerTransition(buildSnapshot())
    }
    if (!deckPointers.add(pointerId)) {
      return TimerTransition(buildSnapshot())
    }

    if (ignoreUntilAllPointersUp) {
      return TimerTransition(buildSnapshot())
    }

    val nowNanos = clock.nowNanos()
    if (phase == TimerPhase.RUNNING) {
      return stopTimer(nowNanos)
    }

    if (isInStopCooldown(nowNanos)) {
      ignoreUntilAllPointersUp = true
      return TimerTransition(buildSnapshot())
    }

    if (startMode == TimerStartMode.INSTANT) {
      return startTimer(nowNanos)
    }

    return beginHolding()
  }

  /** Handles a pointer lifting cleanly from the deck in [TimerLayout.MINIMAL] mode. */
  fun onDeckPointerUp(pointerId: Long): TimerTransition {
    val removed = deckPointers.remove(pointerId)
    if (!removed) {
      return TimerTransition(buildSnapshot())
    }
    if (allPointersEmpty()) {
      ignoreUntilAllPointersUp = false
    }
    if (layout != TimerLayout.MINIMAL) {
      return TimerTransition(buildSnapshot())
    }
    return if (deckPointers.isEmpty()) {
      releaseHold(clock.nowNanos())
    } else {
      TimerTransition(buildSnapshot())
    }
  }

  /** Handles a cancelled/stolen pointer on the deck. Never starts the timer. */
  fun onDeckPointerCancel(pointerId: Long): TimerTransition {
    val removed = deckPointers.remove(pointerId)
    if (!removed) {
      return TimerTransition(buildSnapshot())
    }
    if (allPointersEmpty()) {
      ignoreUntilAllPointersUp = false
    }
    if (layout != TimerLayout.MINIMAL) {
      return TimerTransition(buildSnapshot())
    }
    return if (
      deckPointers.isEmpty() && (phase == TimerPhase.HOLDING || phase == TimerPhase.ARMED)
    ) {
      TimerTransition(snapshot = buildSnapshotAfterAbort(), holdAction = HoldAction.Cancel)
    } else {
      TimerTransition(buildSnapshot())
    }
  }

  /** Called when a previously scheduled [HoldSchedule] finishes its delay. */
  fun onHoldElapsed(token: Long): TimerTransition {
    if (phase != TimerPhase.HOLDING || token == NO_HOLD_TOKEN || token != activeHoldToken) {
      return TimerTransition(buildSnapshot())
    }
    activeHoldToken = NO_HOLD_TOKEN
    phase = TimerPhase.ARMED
    elapsedMillis = 0L
    return TimerTransition(
      snapshot = buildSnapshot(),
      hapticEvent = TimerHapticEvent.ARMED,
    )
  }

  /** Updates [elapsedMillis] from [clock] while [TimerPhase.RUNNING]. */
  fun onFrameTick(): TimerTransition {
    if (phase != TimerPhase.RUNNING) {
      return TimerTransition(buildSnapshot())
    }
    elapsedMillis = computeElapsedMillis(clock.nowNanos())
    return TimerTransition(buildSnapshot())
  }

  /**
   * Handles lifecycle pause / focus loss: cancels `HOLDING`/`ARMED` restoring `STOPPED`/`IDLE` and
   * clears active pointers, without interrupting an active `RUNNING` solve.
   */
  fun onPause(): TimerTransition {
    clearPointers()
    val holdAction =
      if (phase == TimerPhase.HOLDING || phase == TimerPhase.ARMED) {
        abortHoldOrArm()
      } else {
        HoldAction.None
      }
    return TimerTransition(snapshot = buildSnapshot(), holdAction = holdAction)
  }

  private fun beginHolding(): TimerTransition {
    if (phase == TimerPhase.HOLDING || phase == TimerPhase.ARMED || phase == TimerPhase.RUNNING) {
      return TimerTransition(buildSnapshot())
    }
    if (holdTimeMillis <= 0L) {
      activeHoldToken = NO_HOLD_TOKEN
      phase = TimerPhase.ARMED
      elapsedMillis = 0L
      return TimerTransition(
        snapshot = buildSnapshot(),
        hapticEvent = TimerHapticEvent.ARMED,
      )
    }
    val token = nextHoldToken++
    activeHoldToken = token
    phase = TimerPhase.HOLDING
    // Intentionally preserve elapsedMillis from any prior STOPPED solve until ARMED/RUNNING.
    return TimerTransition(
      snapshot = buildSnapshot(),
      holdAction = HoldAction.Schedule(HoldSchedule(token = token, delayMillis = holdTimeMillis)),
    )
  }

  private fun releaseHold(nowNanos: Long): TimerTransition =
    when (phase) {
      TimerPhase.HOLDING ->
        TimerTransition(snapshot = buildSnapshotAfterAbort(), holdAction = HoldAction.Cancel)
      TimerPhase.ARMED -> startTimer(nowNanos)
      TimerPhase.IDLE,
      TimerPhase.RUNNING,
      TimerPhase.STOPPED -> TimerTransition(buildSnapshot())
    }

  private fun startTimer(nowNanos: Long): TimerTransition {
    val hadPendingHold = activeHoldToken != NO_HOLD_TOKEN
    activeHoldToken = NO_HOLD_TOKEN
    elapsedMillis = 0L
    runStartNanos = nowNanos
    phase = TimerPhase.RUNNING
    ignoreUntilAllPointersUp = !allPointersEmpty()
    return TimerTransition(
      snapshot = buildSnapshot(),
      holdAction = if (hadPendingHold) HoldAction.Cancel else HoldAction.None,
      hapticEvent = TimerHapticEvent.STARTED,
    )
  }

  private fun stopTimer(nowNanos: Long): TimerTransition {
    activeHoldToken = NO_HOLD_TOKEN
    elapsedMillis = computeElapsedMillis(nowNanos)
    lastCompletedElapsedMillis = elapsedMillis
    solveId++
    phase = TimerPhase.STOPPED
    lastStopNanos = nowNanos
    ignoreUntilAllPointersUp = true
    return TimerTransition(
      snapshot = buildSnapshot(),
      hapticEvent = TimerHapticEvent.STOPPED,
    )
  }

  private fun buildSnapshotAfterAbort(): TimerSnapshot {
    abortHoldOrArm()
    return buildSnapshot()
  }

  private fun abortHoldOrArm(): HoldAction {
    activeHoldToken = NO_HOLD_TOKEN
    val priorElapsed = lastCompletedElapsedMillis
    if (priorElapsed != null) {
      phase = TimerPhase.STOPPED
      elapsedMillis = priorElapsed
    } else {
      phase = TimerPhase.IDLE
      elapsedMillis = 0L
    }
    return HoldAction.Cancel
  }

  private fun clearPointers() {
    leftPointers.clear()
    rightPointers.clear()
    deckPointers.clear()
    ignoreUntilAllPointersUp = false
  }

  private fun pointersFor(pad: TimerPad): MutableSet<Long> =
    when (pad) {
      TimerPad.LEFT -> leftPointers
      TimerPad.RIGHT -> rightPointers
    }

  private fun isBothPadsPressed(): Boolean = leftPointers.isNotEmpty() && rightPointers.isNotEmpty()

  private fun allPointersEmpty(): Boolean =
    leftPointers.isEmpty() && rightPointers.isEmpty() && deckPointers.isEmpty()

  private fun isInStopCooldown(nowNanos: Long): Boolean {
    val stoppedAt = lastStopNanos ?: return false
    val cooldownNanos = stopCooldownMillis.coerceAtLeast(0L) * NANOS_PER_MILLI
    if (cooldownNanos == 0L) return false
    return (nowNanos - stoppedAt) < cooldownNanos
  }

  private fun computeElapsedMillis(nowNanos: Long): Long =
    (nowNanos - runStartNanos).coerceAtLeast(0L) / NANOS_PER_MILLI

  private fun buildSnapshot(): TimerSnapshot =
    TimerSnapshot(
      phase = phase,
      elapsedMillis = elapsedMillis,
      solveId = solveId,
      isLeftPadPressed = leftPointers.isNotEmpty(),
      isRightPadPressed = rightPointers.isNotEmpty(),
      isDeckPressed = deckPointers.isNotEmpty(),
    )

  companion object {
    const val STOP_COOLDOWN_MILLIS: Long = 300L
    private const val NANOS_PER_MILLI = 1_000_000L
    private const val NO_HOLD_TOKEN = 0L

    private fun clampHoldMillis(holdTimeMillis: Int): Long =
      holdTimeMillis
        .coerceIn(AppSettings.MIN_TIMER_HOLD_TIME_MILLIS, AppSettings.MAX_TIMER_HOLD_TIME_MILLIS)
        .toLong()
  }
}
