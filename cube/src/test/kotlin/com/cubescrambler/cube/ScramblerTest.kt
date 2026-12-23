package com.cubescrambler.cube

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldBeIn
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlin.random.Random
import org.junit.Test

class ScramblerTest {
  @Test
  fun defaultScrambleHasTwentyFiveOuterFaceMoves() {
    DEFAULT_SCRAMBLE_LENGTH shouldBe 25
    val moves = generateScramble(random = Random(1234))
    moves shouldHaveSize 25
    moves.forAll { it shouldBeIn Move.OUTER_FACE_MOVES }
  }

  @Test
  fun zeroMoveCountReturnsEmptyList() {
    generateScramble(moveCount = 0).shouldBeEmpty()
    generateScramble(moveCount = 0, candidateMoves = emptyList()).shouldBeEmpty()

    val scrambled = generateScrambledCube(moveCount = 0)
    scrambled.moves.shouldBeEmpty()
    scrambled.cube shouldBe CubeState.solved()
  }

  @Test
  fun deterministicWithSeededRandom() {
    val first = generateScramble(random = Random(98765))
    val second = generateScramble(random = Random(98765))
    val different = generateScramble(random = Random(54321))
    second shouldBe first
    different shouldNotBe first
  }

  @Test
  fun generateScrambledCubeMatchesApplyingMovesToSolved() {
    val result = generateScrambledCube(moveCount = 30, random = Random(777))
    result.moves shouldHaveSize 30
    result.cube shouldBe CubeState.solved().apply(result.moves)
  }

  @Test
  fun axisPruningInvariantHoldsAcrossTwoThousandScrambles() {
    val random = Random(2026)
    repeat(2_000) {
      val moves = generateScramble(random = random)
      assertAxisPruningInvariant(moves)
    }

    // Also verify with all 36 moves (outer faces, slices, and rotations).
    repeat(500) {
      val moves = generateScramble(candidateMoves = Move.entries, random = random)
      assertAxisPruningInvariant(moves)
    }
  }

  @Test
  fun oppositeFaceSameAxisAllowsTwoMovesButNotThree() {
    val xAxisOnly = listOf(Move.R, Move.L)
    val twoMoves = generateScramble(moveCount = 2, candidateMoves = xAxisOnly, random = Random(1))
    twoMoves shouldHaveSize 2
    twoMoves[0].family shouldNotBe twoMoves[1].family

    shouldThrow<IllegalArgumentException> {
      generateScramble(moveCount = 3, candidateMoves = xAxisOnly, random = Random(1))
    }
  }

  @Test
  fun invalidArgumentsThrowIllegalArgumentException() {
    shouldThrow<IllegalArgumentException> { generateScramble(moveCount = -1) }
    shouldThrow<IllegalArgumentException> {
      generateScramble(moveCount = 1, candidateMoves = emptyList())
    }
    shouldThrow<IllegalArgumentException> {
      generateScramble(moveCount = 2, candidateMoves = listOf(Move.R, Move.R_PRIME, Move.R2))
    }
  }

  private fun assertAxisPruningInvariant(moves: List<Move>) {
    var currentAxis: MoveAxis? = null
    val seenFamiliesOnAxis = mutableSetOf<MoveFamily>()
    for (move in moves) {
      val axis = move.family.axis
      if (axis != currentAxis) {
        currentAxis = axis
        seenFamiliesOnAxis.clear()
      }
      withClue("Redundant family ${move.family} on axis $axis in ${Move.formatMoves(moves)}") {
        seenFamiliesOnAxis shouldNotContain move.family
      }
      seenFamiliesOnAxis.add(move.family)
    }
  }
}
