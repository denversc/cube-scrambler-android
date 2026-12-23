package com.cubescrambler.cube

import kotlin.random.Random

/** Default number of moves in a generated scramble. */
const val DEFAULT_SCRAMBLE_LENGTH: Int = 25

/** Result of generating a scramble and applying it to a solved cube. */
data class ScrambledCube(val cube: CubeState, val moves: List<Move>)

/**
 * Generates a random sequence of [moveCount] moves from [candidateMoves] using axis-aware
 * redundancy pruning matching `src/scramble.ts`: walks backwards from the last emitted move across
 * contiguous preceding moves sharing the same [MoveAxis], excludes every [MoveFamily] seen in that
 * contiguous suffix, and samples uniformly from the remaining candidates.
 *
 * @throws IllegalArgumentException if [moveCount] is negative, [candidateMoves] is empty when
 *   [moveCount] > 0, or pruning leaves zero eligible candidates.
 */
fun generateScramble(
  moveCount: Int = DEFAULT_SCRAMBLE_LENGTH,
  candidateMoves: List<Move> = Move.OUTER_FACE_MOVES,
  random: Random = Random.Default,
): List<Move> {
  require(moveCount >= 0) { "moveCount must be non-negative, got $moveCount" }
  if (moveCount == 0) return emptyList()
  require(candidateMoves.isNotEmpty()) { "candidateMoves must not be empty when moveCount > 0" }

  val moves = ArrayList<Move>(moveCount)
  while (moves.size < moveCount) {
    val excluded = excludedMoveFamilies(moves)
    val eligible = candidateMoves.filter { it.family !in excluded }
    require(eligible.isNotEmpty()) {
      "No eligible candidate moves remain after pruning families $excluded"
    }
    moves.add(eligible[random.nextInt(eligible.size)])
  }
  return moves
}

/** Generates a scramble with [generateScramble] and applies it to [CubeState.solved]. */
fun generateScrambledCube(
  moveCount: Int = DEFAULT_SCRAMBLE_LENGTH,
  candidateMoves: List<Move> = Move.OUTER_FACE_MOVES,
  random: Random = Random.Default,
): ScrambledCube {
  val moves = generateScramble(moveCount, candidateMoves, random)
  return ScrambledCube(cube = CubeState.solved().apply(moves), moves = moves)
}

private fun excludedMoveFamilies(moves: List<Move>): Set<MoveFamily> {
  if (moves.isEmpty()) return emptySet()
  val lastFamily = moves.last().family
  val lastAxis = lastFamily.axis
  val excluded = mutableSetOf(lastFamily)
  for (index in moves.lastIndex - 1 downTo 0) {
    val family = moves[index].family
    if (family.axis != lastAxis) {
      return excluded
    }
    excluded.add(family)
  }
  return excluded
}
