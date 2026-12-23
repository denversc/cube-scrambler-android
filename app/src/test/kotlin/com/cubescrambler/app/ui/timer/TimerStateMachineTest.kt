package com.cubescrambler.app.ui.timer

import com.cubescrambler.app.data.TimerLayout
import com.cubescrambler.app.data.TimerStartMode
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.Test

class TimerStateMachineTest {
  private class FakeClock(initialMillis: Long = 10_000L) : MonotonicClock {
    private var currentNanos: Long = initialMillis * 1_000_000L

    override fun nowNanos(): Long = currentNanos

    fun advanceMillis(millis: Long) {
      currentNanos += millis * 1_000_000L
    }

    fun advanceNanos(nanos: Long) {
      currentNanos += nanos
    }
  }

  private fun completePadSolve(
    machine: TimerStateMachine,
    clock: FakeClock,
    holdMillis: Long = 800L,
    solveMillis: Long = 12_345L,
  ) {
    machine.onPadPointerDown(TimerPad.LEFT, 1L)
    val hold = machine.onPadPointerDown(TimerPad.RIGHT, 2L)
    if (holdMillis > 0L) {
      val schedule = hold.holdAction.shouldBeInstanceOf<HoldAction.Schedule>().schedule
      clock.advanceMillis(holdMillis)
      machine.onHoldElapsed(schedule.token)
    }
    machine.onPadPointerUp(TimerPad.LEFT, 1L)
    machine.onPadPointerUp(TimerPad.RIGHT, 2L)
    clock.advanceMillis(solveMillis)
    machine.onPadPointerDown(TimerPad.LEFT, 3L)
    machine.onPadPointerDown(TimerPad.RIGHT, 4L)
    machine.onPadPointerUp(TimerPad.LEFT, 3L)
    machine.onPadPointerUp(TimerPad.RIGHT, 4L)
  }

  @Test
  fun startsIdleWithZeroElapsedAndNoPressedInputs() {
    val machine = TimerStateMachine(clock = FakeClock())
    val snapshot = machine.snapshot
    snapshot.phase shouldBe TimerPhase.IDLE
    snapshot.elapsedMillis shouldBe 0L
    snapshot.solveId shouldBe 0L
    snapshot.isLeftPadPressed.shouldBeFalse()
    snapshot.isRightPadPressed.shouldBeFalse()
    snapshot.isDeckPressed.shouldBeFalse()
  }

  @Test
  fun padsHoldRequiresBothPadsToHoldArmStartAndStop() {
    val clock = FakeClock()
    val machine = TimerStateMachine(clock = clock)

    val leftOnly = machine.onPadPointerDown(TimerPad.LEFT, 1L)
    leftOnly.snapshot.phase shouldBe TimerPhase.IDLE
    leftOnly.snapshot.isLeftPadPressed.shouldBeTrue()
    leftOnly.snapshot.isRightPadPressed.shouldBeFalse()
    leftOnly.holdAction shouldBe HoldAction.None
    leftOnly.hapticEvent.shouldBeNull()

    val both = machine.onPadPointerDown(TimerPad.RIGHT, 2L)
    both.snapshot.phase shouldBe TimerPhase.HOLDING
    both.snapshot.isLeftPadPressed.shouldBeTrue()
    both.snapshot.isRightPadPressed.shouldBeTrue()
    val schedule = both.holdAction.shouldBeInstanceOf<HoldAction.Schedule>().schedule
    schedule.delayMillis shouldBe 800L
    both.hapticEvent.shouldBeNull()

    // Stale token is ignored.
    val stale = machine.onHoldElapsed(schedule.token + 99L)
    stale.snapshot.phase shouldBe TimerPhase.HOLDING
    stale.hapticEvent.shouldBeNull()

    val armed = machine.onHoldElapsed(schedule.token)
    armed.snapshot.phase shouldBe TimerPhase.ARMED
    armed.snapshot.elapsedMillis shouldBe 0L
    armed.hapticEvent shouldBe TimerHapticEvent.ARMED

    val started = machine.onPadPointerUp(TimerPad.LEFT, 1L)
    started.snapshot.phase shouldBe TimerPhase.RUNNING
    started.snapshot.elapsedMillis shouldBe 0L
    started.hapticEvent shouldBe TimerHapticEvent.STARTED

    // Lifting the remaining pad while running keeps running.
    val secondLift = machine.onPadPointerUp(TimerPad.RIGHT, 2L)
    secondLift.snapshot.phase shouldBe TimerPhase.RUNNING
    secondLift.hapticEvent.shouldBeNull()

    // Frame tick truncates fractional nanoseconds toward zero.
    clock.advanceNanos(5_432_999_999L)
    machine.onFrameTick().snapshot.elapsedMillis shouldBe 5_432L

    // Single pad press does not stop a running solve in PADS mode.
    val onePadStop = machine.onPadPointerDown(TimerPad.LEFT, 3L)
    onePadStop.snapshot.phase shouldBe TimerPhase.RUNNING
    onePadStop.hapticEvent.shouldBeNull()

    // Second pad stops immediately.
    clock.advanceMillis(10L)
    val stopped = machine.onPadPointerDown(TimerPad.RIGHT, 4L)
    stopped.snapshot.phase shouldBe TimerPhase.STOPPED
    stopped.snapshot.elapsedMillis shouldBe 5_442L
    stopped.snapshot.solveId shouldBe 1L
    stopped.hapticEvent shouldBe TimerHapticEvent.STOPPED
  }

  @Test
  fun padsHoldZeroMillisArmsImmediatelyAndStartsOnRelease() {
    val clock = FakeClock()
    val machine = TimerStateMachine(clock = clock, holdTimeMillis = 0)

    machine.onPadPointerDown(TimerPad.LEFT, 1L)
    val armed = machine.onPadPointerDown(TimerPad.RIGHT, 2L)
    armed.snapshot.phase shouldBe TimerPhase.ARMED
    armed.snapshot.elapsedMillis shouldBe 0L
    armed.holdAction shouldBe HoldAction.None
    armed.hapticEvent shouldBe TimerHapticEvent.ARMED

    val started = machine.onPadPointerUp(TimerPad.RIGHT, 2L)
    started.snapshot.phase shouldBe TimerPhase.RUNNING
    started.hapticEvent shouldBe TimerHapticEvent.STARTED
  }

  @Test
  fun abortedHoldFromIdleRestoresIdleAndCancelsHold() {
    val machine = TimerStateMachine(clock = FakeClock(), holdTimeMillis = 800)

    machine.onPadPointerDown(TimerPad.LEFT, 1L)
    val schedule =
      machine
        .onPadPointerDown(TimerPad.RIGHT, 2L)
        .holdAction
        .shouldBeInstanceOf<HoldAction.Schedule>()
        .schedule

    val aborted = machine.onPadPointerUp(TimerPad.LEFT, 1L)
    aborted.snapshot.phase shouldBe TimerPhase.IDLE
    aborted.snapshot.elapsedMillis shouldBe 0L
    aborted.holdAction shouldBe HoldAction.Cancel
    aborted.hapticEvent.shouldBeNull()

    // Old token firing later has no effect.
    machine.onHoldElapsed(schedule.token).snapshot.phase shouldBe TimerPhase.IDLE
  }

  @Test
  fun bothSafePreservesPreviousStoppedTimeOnAbortedHoldAndResetsOnlyWhenArmed() {
    val clock = FakeClock()
    val machine = TimerStateMachine(clock = clock)
    completePadSolve(machine, clock, solveMillis = 12_345L)
    clock.advanceMillis(TimerStateMachine.STOP_COOLDOWN_MILLIS)

    // Entering HOLDING from STOPPED keeps 12_345L intact.
    machine.onPadPointerDown(TimerPad.LEFT, 10L)
    val holding = machine.onPadPointerDown(TimerPad.RIGHT, 11L)
    holding.snapshot.phase shouldBe TimerPhase.HOLDING
    holding.snapshot.elapsedMillis shouldBe 12_345L

    // Early release restores STOPPED with 12_345L and same solveId.
    val aborted = machine.onPadPointerUp(TimerPad.RIGHT, 11L)
    aborted.snapshot.phase shouldBe TimerPhase.STOPPED
    aborted.snapshot.elapsedMillis shouldBe 12_345L
    aborted.snapshot.solveId shouldBe 1L
    aborted.holdAction shouldBe HoldAction.Cancel

    // Reaching ARMED resets elapsedMillis to 0L.
    val holdingAgain = machine.onPadPointerDown(TimerPad.RIGHT, 12L)
    val schedule = holdingAgain.holdAction.shouldBeInstanceOf<HoldAction.Schedule>().schedule
    val armed = machine.onHoldElapsed(schedule.token)
    armed.snapshot.phase shouldBe TimerPhase.ARMED
    armed.snapshot.elapsedMillis shouldBe 0L
  }

  @Test
  fun pointerCancelNeverStartsTimerAndRestoresPreviousStoppedTime() {
    val clock = FakeClock()
    val machine = TimerStateMachine(clock = clock)
    completePadSolve(machine, clock, solveMillis = 9_876L)
    clock.advanceMillis(TimerStateMachine.STOP_COOLDOWN_MILLIS)

    // Two fingers on left pad, one on right pad.
    machine.onPadPointerDown(TimerPad.LEFT, 10L)
    machine.onPadPointerDown(TimerPad.LEFT, 11L)
    val schedule =
      machine
        .onPadPointerDown(TimerPad.RIGHT, 12L)
        .holdAction
        .shouldBeInstanceOf<HoldAction.Schedule>()
        .schedule
    machine.onHoldElapsed(schedule.token).snapshot.phase shouldBe TimerPhase.ARMED

    // Cancelling one of two left fingers stays ARMED.
    val partialCancel = machine.onPadPointerCancel(TimerPad.LEFT, 10L)
    partialCancel.snapshot.phase shouldBe TimerPhase.ARMED
    partialCancel.snapshot.isLeftPadPressed.shouldBeTrue()

    // Cancelling the remaining left finger aborts back to STOPPED without starting.
    val fullCancel = machine.onPadPointerCancel(TimerPad.LEFT, 11L)
    fullCancel.snapshot.phase shouldBe TimerPhase.STOPPED
    fullCancel.snapshot.elapsedMillis shouldBe 9_876L
    fullCancel.holdAction shouldBe HoldAction.Cancel
    fullCancel.hapticEvent.shouldBeNull()
  }

  @Test
  fun bothSafeRequiresAllPointersUpAndEnforcesPostStopCooldownLatch() {
    val clock = FakeClock()
    val machine = TimerStateMachine(clock = clock, stopCooldownMillis = 300L)

    // Start and stop a solve, leaving left pointer down.
    machine.onPadPointerDown(TimerPad.LEFT, 1L)
    val schedule =
      machine
        .onPadPointerDown(TimerPad.RIGHT, 2L)
        .holdAction
        .shouldBeInstanceOf<HoldAction.Schedule>()
        .schedule
    machine.onHoldElapsed(schedule.token)
    machine.onPadPointerUp(TimerPad.LEFT, 1L)
    machine.onPadPointerUp(TimerPad.RIGHT, 2L)
    clock.advanceMillis(5_000L)
    machine.onPadPointerDown(TimerPad.LEFT, 3L)
    machine.onPadPointerDown(TimerPad.RIGHT, 4L).snapshot.phase shouldBe TimerPhase.STOPPED

    // Lift only right, wait past cooldown, re-press right -> still blocked because left stayed
    // down.
    machine.onPadPointerUp(TimerPad.RIGHT, 4L)
    clock.advanceMillis(100L)
    machine.onPadPointerDown(TimerPad.RIGHT, 5L).snapshot.phase shouldBe TimerPhase.STOPPED

    // Lift both at t+100ms, then prematurely press left at t+200ms (inside 300ms cooldown).
    machine.onPadPointerUp(TimerPad.LEFT, 3L)
    machine.onPadPointerUp(TimerPad.RIGHT, 5L)
    clock.advanceMillis(100L)
    machine.onPadPointerDown(TimerPad.LEFT, 6L).snapshot.phase shouldBe TimerPhase.STOPPED
    machine.onPadPointerDown(TimerPad.RIGHT, 7L).snapshot.phase shouldBe TimerPhase.STOPPED

    // Even after cooldown expires (t+500ms), holding the premature pointer latches ignoreUntilUp.
    clock.advanceMillis(300L)
    machine.onPadPointerUp(TimerPad.RIGHT, 7L)
    machine.onPadPointerDown(TimerPad.RIGHT, 8L).snapshot.phase shouldBe TimerPhase.STOPPED

    // Once all pointers lift after cooldown, pressing both pads starts HOLDING.
    machine.onPadPointerUp(TimerPad.LEFT, 6L)
    machine.onPadPointerUp(TimerPad.RIGHT, 8L)
    machine.onPadPointerDown(TimerPad.LEFT, 9L)
    machine.onPadPointerDown(TimerPad.RIGHT, 10L).snapshot.phase shouldBe TimerPhase.HOLDING
  }

  @Test
  fun cooldownAllowsReArmAtExactBoundaryAfterAllPointersLift() {
    val clock = FakeClock()
    val machine = TimerStateMachine(clock = clock, stopCooldownMillis = 300L)
    completePadSolve(machine, clock, solveMillis = 2_000L)

    clock.advanceMillis(300L)
    machine.onPadPointerDown(TimerPad.LEFT, 20L)
    machine.onPadPointerDown(TimerPad.RIGHT, 21L).snapshot.phase shouldBe TimerPhase.HOLDING
  }

  @Test
  fun padsInstantStartsOnSinglePadAndStopsOnBothPads() {
    val clock = FakeClock()
    val machine =
      TimerStateMachine(
        clock = clock,
        startMode = TimerStartMode.INSTANT,
        layout = TimerLayout.PADS,
      )

    val started = machine.onPadPointerDown(TimerPad.LEFT, 1L)
    started.snapshot.phase shouldBe TimerPhase.RUNNING
    started.hapticEvent shouldBe TimerHapticEvent.STARTED

    machine.onPadPointerUp(TimerPad.LEFT, 1L).snapshot.phase shouldBe TimerPhase.RUNNING
    clock.advanceMillis(1_500L)

    machine.onPadPointerDown(TimerPad.RIGHT, 2L).snapshot.phase shouldBe TimerPhase.RUNNING
    val stopped = machine.onPadPointerDown(TimerPad.LEFT, 3L)
    stopped.snapshot.phase shouldBe TimerPhase.STOPPED
    stopped.snapshot.elapsedMillis shouldBe 1_500L
    stopped.hapticEvent shouldBe TimerHapticEvent.STOPPED
  }

  @Test
  fun minimalHoldAndInstantFlowsAndCancelSafety() {
    val clock = FakeClock()
    val machine =
      TimerStateMachine(
        clock = clock,
        startMode = TimerStartMode.HOLD,
        holdTimeMillis = 500,
        layout = TimerLayout.MINIMAL,
      )

    val hold = machine.onDeckPointerDown(1L)
    hold.snapshot.phase shouldBe TimerPhase.HOLDING
    val schedule = hold.holdAction.shouldBeInstanceOf<HoldAction.Schedule>().schedule

    // Second finger keeps holding until all lift.
    machine.onDeckPointerDown(2L).snapshot.phase shouldBe TimerPhase.HOLDING
    machine.onHoldElapsed(schedule.token).snapshot.phase shouldBe TimerPhase.ARMED
    machine.onDeckPointerUp(1L).snapshot.phase shouldBe TimerPhase.ARMED

    // Cancel remaining finger while armed -> never starts.
    val cancelled = machine.onDeckPointerCancel(2L)
    cancelled.snapshot.phase shouldBe TimerPhase.IDLE
    cancelled.hapticEvent.shouldBeNull()

    // Normal minimal solve.
    val schedule2 =
      machine.onDeckPointerDown(3L).holdAction.shouldBeInstanceOf<HoldAction.Schedule>().schedule
    machine.onHoldElapsed(schedule2.token)
    machine.onDeckPointerUp(3L).snapshot.phase shouldBe TimerPhase.RUNNING
    clock.advanceMillis(3_210L)
    val stopped = machine.onDeckPointerDown(4L)
    stopped.snapshot.phase shouldBe TimerPhase.STOPPED
    stopped.snapshot.elapsedMillis shouldBe 3_210L
    machine.onDeckPointerUp(4L)

    // Switch to INSTANT; premature tap during cooldown is ignored and latches until lift.
    machine.updateConfig(TimerStartMode.INSTANT, 500, TimerLayout.MINIMAL)
    clock.advanceMillis(100L)
    machine.onDeckPointerDown(5L).snapshot.phase shouldBe TimerPhase.STOPPED
    clock.advanceMillis(400L)
    machine.onDeckPointerDown(6L).snapshot.phase shouldBe TimerPhase.STOPPED
    machine.onDeckPointerUp(5L)
    machine.onDeckPointerUp(6L)

    machine.onDeckPointerDown(7L).snapshot.phase shouldBe TimerPhase.RUNNING
  }

  @Test
  fun onPauseCancelsHoldingAndArmedWithoutStoppingRunning() {
    val clock = FakeClock()
    val machine = TimerStateMachine(clock = clock)
    completePadSolve(machine, clock, solveMillis = 4_000L)
    clock.advanceMillis(300L)

    // Pause during HOLDING restores STOPPED.
    machine.onPadPointerDown(TimerPad.LEFT, 10L)
    machine.onPadPointerDown(TimerPad.RIGHT, 11L).snapshot.phase shouldBe TimerPhase.HOLDING
    val pausedHolding = machine.onPause()
    pausedHolding.snapshot.phase shouldBe TimerPhase.STOPPED
    pausedHolding.snapshot.elapsedMillis shouldBe 4_000L
    pausedHolding.snapshot.isLeftPadPressed.shouldBeFalse()
    pausedHolding.snapshot.isRightPadPressed.shouldBeFalse()
    pausedHolding.holdAction shouldBe HoldAction.Cancel

    // Pause during ARMED restores STOPPED.
    machine.onPadPointerDown(TimerPad.LEFT, 12L)
    val schedule =
      machine
        .onPadPointerDown(TimerPad.RIGHT, 13L)
        .holdAction
        .shouldBeInstanceOf<HoldAction.Schedule>()
        .schedule
    machine.onHoldElapsed(schedule.token).snapshot.phase shouldBe TimerPhase.ARMED
    val pausedArmed = machine.onPause()
    pausedArmed.snapshot.phase shouldBe TimerPhase.STOPPED
    pausedArmed.snapshot.elapsedMillis shouldBe 4_000L

    // Pause during RUNNING does NOT stop the solve.
    machine.onPadPointerDown(TimerPad.LEFT, 14L)
    val schedule2 =
      machine
        .onPadPointerDown(TimerPad.RIGHT, 15L)
        .holdAction
        .shouldBeInstanceOf<HoldAction.Schedule>()
        .schedule
    machine.onHoldElapsed(schedule2.token)
    machine.onPadPointerUp(TimerPad.LEFT, 14L).snapshot.phase shouldBe TimerPhase.RUNNING
    val pausedRunning = machine.onPause()
    pausedRunning.snapshot.phase shouldBe TimerPhase.RUNNING
    pausedRunning.snapshot.isRightPadPressed.shouldBeFalse()
    clock.advanceMillis(2_500L)
    machine.onFrameTick().snapshot.elapsedMillis shouldBe 2_500L
  }

  @Test
  fun updateConfigLayoutChangeCancelsHoldAndPreservesRunningAndIgnoresInactiveInputs() {
    val clock = FakeClock()
    val machine = TimerStateMachine(clock = clock, layout = TimerLayout.PADS)

    // Deck input ignored while in PADS mode.
    machine.onDeckPointerDown(1L).snapshot.phase shouldBe TimerPhase.IDLE
    machine.snapshot.isDeckPressed.shouldBeFalse()

    // Layout change while HOLDING cancels hold and clears pointers.
    machine.onPadPointerDown(TimerPad.LEFT, 2L)
    machine.onPadPointerDown(TimerPad.RIGHT, 3L).snapshot.phase shouldBe TimerPhase.HOLDING
    val switched = machine.updateConfig(TimerStartMode.HOLD, 800, TimerLayout.MINIMAL)
    switched.snapshot.phase shouldBe TimerPhase.IDLE
    switched.snapshot.isLeftPadPressed.shouldBeFalse()
    switched.snapshot.isRightPadPressed.shouldBeFalse()
    switched.holdAction shouldBe HoldAction.Cancel

    // Start in MINIMAL, switch back to PADS while RUNNING -> stays RUNNING.
    machine.updateConfig(TimerStartMode.INSTANT, 0, TimerLayout.MINIMAL)
    machine.onDeckPointerDown(4L).snapshot.phase shouldBe TimerPhase.RUNNING
    val switchedRunning = machine.updateConfig(TimerStartMode.INSTANT, 0, TimerLayout.PADS)
    switchedRunning.snapshot.phase shouldBe TimerPhase.RUNNING
    switchedRunning.snapshot.isDeckPressed.shouldBeFalse()
  }

  @Test
  fun padsInstantStaggeredTwoHandTouchDownDoesNotStopUntilBothLift() {
    val clock = FakeClock()
    val machine =
      TimerStateMachine(
        clock = clock,
        startMode = TimerStartMode.INSTANT,
        layout = TimerLayout.PADS,
      )

    machine.onPadPointerDown(TimerPad.LEFT, 1L).snapshot.phase shouldBe TimerPhase.RUNNING
    clock.advanceMillis(15L)

    // Right hand touching down while Left is still held must not prematurely stop the solve.
    machine.onPadPointerDown(TimerPad.RIGHT, 2L).snapshot.phase shouldBe TimerPhase.RUNNING

    // Lifting only Left still keeps latch active until Right also lifts.
    machine.onPadPointerUp(TimerPad.LEFT, 1L).snapshot.phase shouldBe TimerPhase.RUNNING
    machine.onPadPointerDown(TimerPad.LEFT, 3L).snapshot.phase shouldBe TimerPhase.RUNNING

    // After both hands lift, placing both pads stops cleanly.
    machine.onPadPointerUp(TimerPad.LEFT, 3L)
    machine.onPadPointerUp(TimerPad.RIGHT, 2L)
    clock.advanceMillis(1_000L)
    machine.onPadPointerDown(TimerPad.LEFT, 4L).snapshot.phase shouldBe TimerPhase.RUNNING
    val stopped = machine.onPadPointerDown(TimerPad.RIGHT, 5L)
    stopped.snapshot.phase shouldBe TimerPhase.STOPPED
    stopped.snapshot.elapsedMillis shouldBe 1_015L
  }

  @Test
  fun minimalInstantTwoFingerTouchDownDoesNotStopUntilBothLift() {
    val clock = FakeClock()
    val machine =
      TimerStateMachine(
        clock = clock,
        startMode = TimerStartMode.INSTANT,
        layout = TimerLayout.MINIMAL,
      )

    machine.onDeckPointerDown(1L).snapshot.phase shouldBe TimerPhase.RUNNING
    clock.advanceMillis(10L)

    // Second finger while finger 1 is still pressed must not stop the solve.
    machine.onDeckPointerDown(2L).snapshot.phase shouldBe TimerPhase.RUNNING

    // Lifting only finger 1 keeps latch active until finger 2 lifts too.
    machine.onDeckPointerUp(1L).snapshot.phase shouldBe TimerPhase.RUNNING
    machine.onDeckPointerDown(3L).snapshot.phase shouldBe TimerPhase.RUNNING

    machine.onDeckPointerUp(2L)
    machine.onDeckPointerUp(3L)
    clock.advanceMillis(500L)
    val stopped = machine.onDeckPointerDown(4L)
    stopped.snapshot.phase shouldBe TimerPhase.STOPPED
    stopped.snapshot.elapsedMillis shouldBe 510L
  }

  @Test
  fun padsHoldLiftBounceDoesNotPrematurelyStopBeforeBothHandsLift() {
    val clock = FakeClock()
    val machine =
      TimerStateMachine(
        clock = clock,
        startMode = TimerStartMode.HOLD,
        holdTimeMillis = 300,
        layout = TimerLayout.PADS,
      )

    machine.onPadPointerDown(TimerPad.LEFT, 1L)
    val schedule =
      machine
        .onPadPointerDown(TimerPad.RIGHT, 2L)
        .holdAction
        .shouldBeInstanceOf<HoldAction.Schedule>()
        .schedule
    machine.onHoldElapsed(schedule.token).snapshot.phase shouldBe TimerPhase.ARMED

    // Lifting Left starts RUNNING while Right is still pressed.
    machine.onPadPointerUp(TimerPad.LEFT, 1L).snapshot.phase shouldBe TimerPhase.RUNNING
    clock.advanceMillis(5L)

    // Bouncing Left back down before Right lifts must not prematurely stop the solve.
    machine.onPadPointerDown(TimerPad.LEFT, 3L).snapshot.phase shouldBe TimerPhase.RUNNING

    // Once both lift, placing both stops cleanly.
    machine.onPadPointerUp(TimerPad.LEFT, 3L)
    machine.onPadPointerUp(TimerPad.RIGHT, 2L)
    clock.advanceMillis(2_000L)
    machine.onPadPointerDown(TimerPad.LEFT, 4L).snapshot.phase shouldBe TimerPhase.RUNNING
    val stopped = machine.onPadPointerDown(TimerPad.RIGHT, 5L)
    stopped.snapshot.phase shouldBe TimerPhase.STOPPED
    stopped.snapshot.elapsedMillis shouldBe 2_005L
  }

  @Test
  fun zeroInitialClockDoesNotTriggerStopCooldown() {
    val clock = FakeClock(initialMillis = 0L)
    val machine =
      TimerStateMachine(
        clock = clock,
        startMode = TimerStartMode.INSTANT,
        layout = TimerLayout.MINIMAL,
      )

    clock.nowNanos() shouldBe 0L
    machine.onDeckPointerDown(1L).snapshot.phase shouldBe TimerPhase.RUNNING
  }

  @Test
  fun updateConfigHoldTimeChangeMidHoldCancelsAndRestoresPriorState() {
    val clock = FakeClock()
    val machine =
      TimerStateMachine(
        clock = clock,
        startMode = TimerStartMode.HOLD,
        holdTimeMillis = 800,
        layout = TimerLayout.PADS,
      )

    // Mid-hold from IDLE cancels back to IDLE.
    machine.onPadPointerDown(TimerPad.LEFT, 1L)
    val schedule1 =
      machine
        .onPadPointerDown(TimerPad.RIGHT, 2L)
        .holdAction
        .shouldBeInstanceOf<HoldAction.Schedule>()
        .schedule
    val cancelledIdle = machine.updateConfig(TimerStartMode.HOLD, 500, TimerLayout.PADS)
    cancelledIdle.snapshot.phase shouldBe TimerPhase.IDLE
    cancelledIdle.holdAction shouldBe HoldAction.Cancel
    machine.onHoldElapsed(schedule1.token).snapshot.phase shouldBe TimerPhase.IDLE
    machine.onPadPointerUp(TimerPad.LEFT, 1L)
    machine.onPadPointerUp(TimerPad.RIGHT, 2L)

    // Mid-hold from STOPPED cancels back to STOPPED with prior elapsed time preserved.
    completePadSolve(machine, clock, holdMillis = 500L, solveMillis = 6_789L)
    clock.advanceMillis(TimerStateMachine.STOP_COOLDOWN_MILLIS)
    machine.onPadPointerDown(TimerPad.LEFT, 10L)
    val schedule2 =
      machine
        .onPadPointerDown(TimerPad.RIGHT, 11L)
        .holdAction
        .shouldBeInstanceOf<HoldAction.Schedule>()
        .schedule
    val cancelledStopped = machine.updateConfig(TimerStartMode.HOLD, 300, TimerLayout.PADS)
    cancelledStopped.snapshot.phase shouldBe TimerPhase.STOPPED
    cancelledStopped.snapshot.elapsedMillis shouldBe 6_789L
    cancelledStopped.holdAction shouldBe HoldAction.Cancel
    machine.onHoldElapsed(schedule2.token).snapshot.phase shouldBe TimerPhase.STOPPED
  }
}
