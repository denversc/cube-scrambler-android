package com.cubescrambler.cube

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.maps.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldBeEmpty
import io.kotest.matchers.string.shouldHaveLength
import io.kotest.matchers.types.shouldBeSameInstanceAs
import kotlin.random.Random
import org.junit.Test

class CubeAndTransformTest {
  @Test
  fun solvedStateMatchesCanonicalLayout() {
    val solved = CubeState.solved()
    solved.isSolved().shouldBeTrue()
    solved.toStickerCodes() shouldBe "GGGGGGGGGBBBBBBBBBRRRRRRRRROOOOOOOOOWWWWWWWWWYYYYYYYYY"

    for (face in Face.entries) {
      val stickers = solved.face(face)
      stickers shouldHaveSize CubeState.FACE_STICKER_COUNT
      stickers.forAll { it shouldBe face.solvedColor }
      for (pos in 0 until CubeState.FACE_STICKER_COUNT) {
        solved.get(face, pos) shouldBe face.solvedColor
        solved[face.startIndex + pos] shouldBe face.solvedColor
      }
    }
  }

  @Test
  fun facePositionBoundsAreValidated() {
    val solved = CubeState.solved()
    shouldThrow<IllegalArgumentException> { solved.get(Face.FRONT, -1) }
    shouldThrow<IllegalArgumentException> { solved.get(Face.FRONT, 9) }
    shouldThrow<IllegalArgumentException> { solved.get(Face.DOWN, 100) }
  }

  @Test
  fun immutabilityAndStructuralEquality() {
    val solved = CubeState.solved()
    val afterR = solved.apply(Move.R)
    solved.isSolved().shouldBeTrue()
    afterR.isSolved().shouldBeFalse()
    afterR shouldNotBe solved

    val afterSequence = solved.apply(listOf(Move.R, Move.R_PRIME))
    afterSequence shouldBe solved
    afterSequence.hashCode() shouldBe solved.hashCode()
    afterSequence.toString() shouldBe "CubeState(${solved.toStickerCodes()})"

    solved.apply(emptyList()) shouldBeSameInstanceAs solved
    afterR.apply(emptyList()) shouldBeSameInstanceAs afterR

    // Single-pass Iterable behaves identically to chained apply(move) calls.
    val sequence = listOf(Move.R, Move.U, Move.R_PRIME, Move.U_PRIME)
    var consumed = false
    val singlePass = Iterable {
      check(!consumed) { "Iterable should only be traversed once" }
      consumed = true
      sequence.iterator()
    }
    val chained = sequence.fold(solved) { acc, move -> acc.apply(move) }
    solved.apply(singlePass) shouldBe chained
  }

  @Test
  fun colorAndStickerCodeParsing() {
    CubeColor.fromCodeOrNull('B') shouldBe CubeColor.BLUE
    CubeColor.fromCodeOrNull('G') shouldBe CubeColor.GREEN
    CubeColor.fromCodeOrNull('O') shouldBe CubeColor.ORANGE
    CubeColor.fromCodeOrNull('R') shouldBe CubeColor.RED
    CubeColor.fromCodeOrNull('W') shouldBe CubeColor.WHITE
    CubeColor.fromCodeOrNull('Y') shouldBe CubeColor.YELLOW
    CubeColor.fromCodeOrNull('g').shouldBeNull()
    CubeColor.fromCodeOrNull('X').shouldBeNull()
    CubeColor.fromCodeOrNull(' ').shouldBeNull()

    val scrambled =
      CubeState.solved().apply(Move.parseMovesOrNull("R U2 F' D L2 B").shouldNotBeNull())
    val encoded = scrambled.toStickerCodes()
    encoded shouldHaveLength CubeState.STICKER_COUNT
    CubeState.fromStickerCodesOrNull(encoded) shouldBe scrambled

    CubeState.fromStickerCodesOrNull("").shouldBeNull()
    CubeState.fromStickerCodesOrNull(encoded.dropLast(1)).shouldBeNull()
    CubeState.fromStickerCodesOrNull(encoded + "G").shouldBeNull()
    CubeState.fromStickerCodesOrNull(encoded.lowercase()).shouldBeNull()
    CubeState.fromStickerCodesOrNull("X" + encoded.drop(1)).shouldBeNull()
  }

  @Test
  fun moveNotationParsingFormattingAndInverse() {
    Move.entries shouldHaveSize 36
    Move.OUTER_FACE_MOVES shouldHaveSize 18
    Move.entries.map { it.notation }.toSet() shouldHaveSize 36

    for (move in Move.entries) {
      Move.fromNotationOrNull(move.notation) shouldBe move
      move.inverse().inverse() shouldBe move
    }

    Move.fromNotationOrNull("").shouldBeNull()
    Move.fromNotationOrNull("r").shouldBeNull()
    Move.fromNotationOrNull("X").shouldBeNull()
    Move.fromNotationOrNull("Y'").shouldBeNull()
    Move.fromNotationOrNull("Z2").shouldBeNull()
    Move.fromNotationOrNull("R3").shouldBeNull()
    Move.fromNotationOrNull("R ").shouldBeNull()

    val parsed = Move.parseMovesOrNull("  R\tU'  F2\nx  y' z2 ").shouldNotBeNull()
    parsed.shouldContainExactly(Move.R, Move.U_PRIME, Move.F2, Move.X, Move.Y_PRIME, Move.Z2)
    Move.formatMoves(parsed) shouldBe "R U' F2 x y' z2"
    Move.formatMoves(emptyList()).shouldBeEmpty()

    Move.parseMovesOrNull("").shouldBeNull()
    Move.parseMovesOrNull("   \t\n  ").shouldBeNull()
    Move.parseMovesOrNull("R U invalid").shouldBeNull()
    Move.parseMovesOrNull("R X").shouldBeNull()
  }

  @Test
  fun allThirtySixMovesSatisfyGroupOrdersAndInverses() {
    val startStates =
      listOf(
        CubeState.solved(),
        CubeState.solved().apply(Move.parseMovesOrNull("R U2 F' D L2 B M' E S'").shouldNotBeNull()),
      )

    for (start in startStates) {
      for (move in Move.entries) {
        val afterOne = start.apply(move)
        withClue("Move $move should change cube state") { afterOne shouldNotBe start }
        withClue("Move $move followed by inverse should restore state") {
          afterOne.apply(move.inverse()) shouldBe start
        }

        val isDouble = move.notation.endsWith("2")
        if (isDouble) {
          move.inverse() shouldBe move
          withClue("Move $move should have order 2") { afterOne.apply(move) shouldBe start }
        } else {
          move.inverse() shouldNotBe move
          val afterTwo = afterOne.apply(move)
          val afterThree = afterTwo.apply(move)
          val afterFour = afterThree.apply(move)
          withClue("Move $move should not have order 2") { afterTwo shouldNotBe start }
          withClue("Move $move should not have order 3") { afterThree shouldNotBe start }
          withClue("Move $move should have order 4") { afterFour shouldBe start }

          val baseNotation = move.notation.removeSuffix("'")
          val doubleMove = Move.fromNotationOrNull("${baseNotation}2").shouldNotBeNull()
          withClue("Two applications of $move should equal $doubleMove") {
            afterTwo shouldBe start.apply(doubleMove)
          }
        }
      }
    }
  }

  @Test
  fun wholeCubeRotationsMatchCompositeMoves() {
    val startStates =
      listOf(
        CubeState.solved(),
        CubeState.solved().apply(Move.parseMovesOrNull("F R U' B2 L D' M S2").shouldNotBeNull()),
      )

    for (start in startStates) {
      start.apply(Move.X) shouldBe start.apply(listOf(Move.R, Move.L_PRIME, Move.M_PRIME))
      start.apply(Move.Y) shouldBe start.apply(listOf(Move.U, Move.E_PRIME, Move.D_PRIME))
      start.apply(Move.Z) shouldBe start.apply(listOf(Move.F, Move.S, Move.B_PRIME))
    }
  }

  @Test
  fun colorCountsAreConservedAcrossArbitrarySequences() {
    val random = Random(42)
    var cube = CubeState.solved()
    repeat(100) {
      val batch = List(30) { Move.entries[random.nextInt(Move.entries.size)] }
      cube = cube.apply(batch)
      val counts = cube.toStickerCodes().groupingBy { it }.eachCount()
      counts shouldHaveSize 6
      for (color in CubeColor.entries) {
        counts[color.code] shouldBe 9
      }
    }
  }

  @Test
  fun spotChecksMatchTypeScriptTransform() {
    // Verified directly against `transform()` in `src/transform.ts`.
    val cases =
      listOf(
        "R" to "GGYGGYGGYWBBWBBWBBRRRRRRRRROOOOOOOOOWWGWWGWWGYYBYYBYYB",
        "U" to "RRRGGGGGGOOOBBBBBBBBBRRRRRRGGGOOOOOOWWWWWWWWWYYYYYYYYY",
        "F" to "GGGGGGGGGBBBBBBBBBWRRWRRWRROOYOOYOOYWWWWWWOOORRRYYYYYY",
        "L" to "WGGWGGWGGBBYBBYBBYRRRRRRRRROOOOOOOOOBWWBWWBWWGYYGYYGYY",
        "D" to "GGGGGGOOOBBBBBBRRRRRRRRRGGGOOOOOOBBBWWWWWWWWWYYYYYYYYY",
        "B" to "GGGGGGGGGBBBBBBBBBRRYRRYRRYWOOWOOWOORRRWWWWWWYYYYYYOOO",
        "M" to "GWGGWGGWGBYBBYBBYBRRRRRRRRROOOOOOOOOWBWWBWWBWYGYYGYYGY",
        "E" to "GGGOOOGGGBBBRRRBBBRRRGGGRRROOOBBBOOOWWWWWWWWWYYYYYYYYY",
        "S" to "GGGGGGGGGBBBBBBBBBRWRRWRRWROYOOYOOYOWWWOOOWWWYYYRRRYYY",
        "x" to "YYYYYYYYYWWWWWWWWWRRRRRRRRROOOOOOOOOGGGGGGGGGBBBBBBBBB",
        "y" to "RRRRRRRRROOOOOOOOOBBBBBBBBBGGGGGGGGGWWWWWWWWWYYYYYYYYY",
        "z" to "GGGGGGGGGBBBBBBBBBWWWWWWWWWYYYYYYYYYOOOOOOOOORRRRRRRRR",
        "R U R' U'" to "GGYGGWGGGBRRBBBBBBRRWBRRWRRBOOOOOOOOWWOWWGWWGYYRYYYYYY",
        "R U2 F' D L2 B" to "RYYBGGYOGYWGRBGBBOBOOYRBWGOWBWWOOYRRORGYWWBRRGYRGYOBWW",
      )

    for ((notation, expectedCodes) in cases) {
      val moves = Move.parseMovesOrNull(notation).shouldNotBeNull()
      val actual = CubeState.solved().apply(moves).toStickerCodes()
      withClue("Mismatch for sequence: $notation") { actual shouldBe expectedCodes }
    }
  }
}
