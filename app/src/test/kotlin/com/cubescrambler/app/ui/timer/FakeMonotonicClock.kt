package com.cubescrambler.app.ui.timer

internal class FakeMonotonicClock(initialMillis: Long = 10_000L) : MonotonicClock {
  var currentNanos: Long = initialMillis * 1_000_000L
    private set

  override fun nowNanos(): Long = currentNanos

  fun advanceMillis(millis: Long) {
    currentNanos += millis * 1_000_000L
  }

  fun advanceNanos(nanos: Long) {
    currentNanos += nanos
  }
}
