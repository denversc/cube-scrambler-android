// GENERATED FILE — DO NOT EDIT DIRECTLY. Run "bun run codegen:parity" to regenerate.

package com.cubescrambler.cube

import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test

class ParityVectorsGeneratedTest {
  @Test
  fun vector_solved() {
    val moves = emptyList<String>()
    assertParityVector(moves, "GGGGGGGGGBBBBBBBBBRRRRRRRRROOOOOOOOOWWWWWWWWWYYYYYYYYY")
  }

  @Test
  fun vector_move_R() {
    val moves = listOf("R")
    assertParityVector(moves, "GGYGGYGGYWBBWBBWBBRRRRRRRRROOOOOOOOOWWGWWGWWGYYBYYBYYB")
  }

  @Test
  fun vector_move_R_prime() {
    val moves = listOf("R'")
    assertParityVector(moves, "GGWGGWGGWYBBYBBYBBRRRRRRRRROOOOOOOOOWWBWWBWWBYYGYYGYYG")
  }

  @Test
  fun vector_move_R2() {
    val moves = listOf("R2")
    assertParityVector(moves, "GGBGGBGGBGBBGBBGBBRRRRRRRRROOOOOOOOOWWYWWYWWYYYWYYWYYW")
  }

  @Test
  fun vector_move_L() {
    val moves = listOf("L")
    assertParityVector(moves, "WGGWGGWGGBBYBBYBBYRRRRRRRRROOOOOOOOOBWWBWWBWWGYYGYYGYY")
  }

  @Test
  fun vector_move_L_prime() {
    val moves = listOf("L'")
    assertParityVector(moves, "YGGYGGYGGBBWBBWBBWRRRRRRRRROOOOOOOOOGWWGWWGWWBYYBYYBYY")
  }

  @Test
  fun vector_move_L2() {
    val moves = listOf("L2")
    assertParityVector(moves, "BGGBGGBGGBBGBBGBBGRRRRRRRRROOOOOOOOOYWWYWWYWWWYYWYYWYY")
  }

  @Test
  fun vector_move_F() {
    val moves = listOf("F")
    assertParityVector(moves, "GGGGGGGGGBBBBBBBBBWRRWRRWRROOYOOYOOYWWWWWWOOORRRYYYYYY")
  }

  @Test
  fun vector_move_F_prime() {
    val moves = listOf("F'")
    assertParityVector(moves, "GGGGGGGGGBBBBBBBBBYRRYRRYRROOWOOWOOWWWWWWWRRROOOYYYYYY")
  }

  @Test
  fun vector_move_F2() {
    val moves = listOf("F2")
    assertParityVector(moves, "GGGGGGGGGBBBBBBBBBORRORRORROOROOROORWWWWWWYYYWWWYYYYYY")
  }

  @Test
  fun vector_move_B() {
    val moves = listOf("B")
    assertParityVector(moves, "GGGGGGGGGBBBBBBBBBRRYRRYRRYWOOWOOWOORRRWWWWWWYYYYYYOOO")
  }

  @Test
  fun vector_move_B_prime() {
    val moves = listOf("B'")
    assertParityVector(moves, "GGGGGGGGGBBBBBBBBBRRWRRWRRWYOOYOOYOOOOOWWWWWWYYYYYYRRR")
  }

  @Test
  fun vector_move_B2() {
    val moves = listOf("B2")
    assertParityVector(moves, "GGGGGGGGGBBBBBBBBBRRORRORROROOROOROOYYYWWWWWWYYYYYYWWW")
  }

  @Test
  fun vector_move_U() {
    val moves = listOf("U")
    assertParityVector(moves, "RRRGGGGGGOOOBBBBBBBBBRRRRRRGGGOOOOOOWWWWWWWWWYYYYYYYYY")
  }

  @Test
  fun vector_move_U_prime() {
    val moves = listOf("U'")
    assertParityVector(moves, "OOOGGGGGGRRRBBBBBBGGGRRRRRRBBBOOOOOOWWWWWWWWWYYYYYYYYY")
  }

  @Test
  fun vector_move_U2() {
    val moves = listOf("U2")
    assertParityVector(moves, "BBBGGGGGGGGGBBBBBBOOORRRRRRRRROOOOOOWWWWWWWWWYYYYYYYYY")
  }

  @Test
  fun vector_move_D() {
    val moves = listOf("D")
    assertParityVector(moves, "GGGGGGOOOBBBBBBRRRRRRRRRGGGOOOOOOBBBWWWWWWWWWYYYYYYYYY")
  }

  @Test
  fun vector_move_D_prime() {
    val moves = listOf("D'")
    assertParityVector(moves, "GGGGGGRRRBBBBBBOOORRRRRRBBBOOOOOOGGGWWWWWWWWWYYYYYYYYY")
  }

  @Test
  fun vector_move_D2() {
    val moves = listOf("D2")
    assertParityVector(moves, "GGGGGGBBBBBBBBBGGGRRRRRROOOOOOOOORRRWWWWWWWWWYYYYYYYYY")
  }

  @Test
  fun vector_move_M() {
    val moves = listOf("M")
    assertParityVector(moves, "GWGGWGGWGBYBBYBBYBRRRRRRRRROOOOOOOOOWBWWBWWBWYGYYGYYGY")
  }

  @Test
  fun vector_move_M_prime() {
    val moves = listOf("M'")
    assertParityVector(moves, "GYGGYGGYGBWBBWBBWBRRRRRRRRROOOOOOOOOWGWWGWWGWYBYYBYYBY")
  }

  @Test
  fun vector_move_M2() {
    val moves = listOf("M2")
    assertParityVector(moves, "GBGGBGGBGBGBBGBBGBRRRRRRRRROOOOOOOOOWYWWYWWYWYWYYWYYWY")
  }

  @Test
  fun vector_move_E() {
    val moves = listOf("E")
    assertParityVector(moves, "GGGOOOGGGBBBRRRBBBRRRGGGRRROOOBBBOOOWWWWWWWWWYYYYYYYYY")
  }

  @Test
  fun vector_move_E_prime() {
    val moves = listOf("E'")
    assertParityVector(moves, "GGGRRRGGGBBBOOOBBBRRRBBBRRROOOGGGOOOWWWWWWWWWYYYYYYYYY")
  }

  @Test
  fun vector_move_E2() {
    val moves = listOf("E2")
    assertParityVector(moves, "GGGBBBGGGBBBGGGBBBRRROOORRROOORRROOOWWWWWWWWWYYYYYYYYY")
  }

  @Test
  fun vector_move_S() {
    val moves = listOf("S")
    assertParityVector(moves, "GGGGGGGGGBBBBBBBBBRWRRWRRWROYOOYOOYOWWWOOOWWWYYYRRRYYY")
  }

  @Test
  fun vector_move_S_prime() {
    val moves = listOf("S'")
    assertParityVector(moves, "GGGGGGGGGBBBBBBBBBRYRRYRRYROWOOWOOWOWWWRRRWWWYYYOOOYYY")
  }

  @Test
  fun vector_move_S2() {
    val moves = listOf("S2")
    assertParityVector(moves, "GGGGGGGGGBBBBBBBBBRORRORROROROOROOROWWWYYYWWWYYYWWWYYY")
  }

  @Test
  fun vector_move_x() {
    val moves = listOf("x")
    assertParityVector(moves, "YYYYYYYYYWWWWWWWWWRRRRRRRRROOOOOOOOOGGGGGGGGGBBBBBBBBB")
  }

  @Test
  fun vector_move_x_prime() {
    val moves = listOf("x'")
    assertParityVector(moves, "WWWWWWWWWYYYYYYYYYRRRRRRRRROOOOOOOOOBBBBBBBBBGGGGGGGGG")
  }

  @Test
  fun vector_move_x2() {
    val moves = listOf("x2")
    assertParityVector(moves, "BBBBBBBBBGGGGGGGGGRRRRRRRRROOOOOOOOOYYYYYYYYYWWWWWWWWW")
  }

  @Test
  fun vector_move_y() {
    val moves = listOf("y")
    assertParityVector(moves, "RRRRRRRRROOOOOOOOOBBBBBBBBBGGGGGGGGGWWWWWWWWWYYYYYYYYY")
  }

  @Test
  fun vector_move_y_prime() {
    val moves = listOf("y'")
    assertParityVector(moves, "OOOOOOOOORRRRRRRRRGGGGGGGGGBBBBBBBBBWWWWWWWWWYYYYYYYYY")
  }

  @Test
  fun vector_move_y2() {
    val moves = listOf("y2")
    assertParityVector(moves, "BBBBBBBBBGGGGGGGGGOOOOOOOOORRRRRRRRRWWWWWWWWWYYYYYYYYY")
  }

  @Test
  fun vector_move_z() {
    val moves = listOf("z")
    assertParityVector(moves, "GGGGGGGGGBBBBBBBBBWWWWWWWWWYYYYYYYYYOOOOOOOOORRRRRRRRR")
  }

  @Test
  fun vector_move_z_prime() {
    val moves = listOf("z'")
    assertParityVector(moves, "GGGGGGGGGBBBBBBBBBYYYYYYYYYWWWWWWWWWRRRRRRRRROOOOOOOOO")
  }

  @Test
  fun vector_move_z2() {
    val moves = listOf("z2")
    assertParityVector(moves, "GGGGGGGGGBBBBBBBBBOOOOOOOOORRRRRRRRRYYYYYYYYYWWWWWWWWW")
  }

  @Test
  fun vector_sexy_move() {
    val moves = listOf("R", "U", "R'", "U'")
    assertParityVector(moves, "GGYGGWGGGBRRBBBBBBRRWBRRWRRBOOOOOOOOWWOWWGWWGYYRYYYYYY")
  }

  @Test
  fun vector_sune() {
    val moves = listOf("R", "U", "R'", "U", "R", "U2", "R'")
    assertParityVector(moves, "WGOGGGGGGGRRBBBBBBWOORRRRRRWBBOOOOOOGWWWWWRWBYYYYYYYYY")
  }

  @Test
  fun vector_t_perm() {
    val moves =
      listOf("R", "U", "R'", "U'", "R'", "F", "R2", "U'", "R'", "U'", "R", "U", "R'", "F'")
    assertParityVector(moves, "GGRGGGGGGRBBBBBBBBBOGRRRRRROROOOOOOOWWWWWWWWWYYYYYYYYY")
  }

  @Test
  fun vector_y_perm() {
    val moves =
      listOf(
        "F",
        "R",
        "U'",
        "R'",
        "U'",
        "R",
        "U",
        "R'",
        "F'",
        "R",
        "U",
        "R'",
        "U'",
        "R'",
        "F",
        "R",
        "F'",
      )
    assertParityVector(moves, "GGBGGGGGGBOGBBBBBBORRRRRRRRRBOOOOOOOWWWWWWWWWYYYYYYYYY")
  }

  @Test
  fun vector_superflip() {
    val moves =
      listOf(
        "U",
        "R2",
        "F",
        "B",
        "R",
        "B2",
        "R",
        "U2",
        "L",
        "B2",
        "R",
        "U'",
        "D'",
        "R2",
        "F",
        "R'",
        "L",
        "B2",
        "U2",
        "F2",
      )
    assertParityVector(moves, "GWGOGRGYGBWBRBOBYBRWRGRBRYROWOBOGOYOWBWOWRWGWYGYOYRYBY")
  }

  @Test
  fun vector_all_slices() {
    val moves = listOf("M", "E", "S", "M'", "E'", "S'", "M2", "E2", "S2")
    assertParityVector(moves, "GBGBBBGBGBGBGGGBGBROROROROROROROROROWYWYYYWYWYWYWWWYWY")
  }

  @Test
  fun vector_all_rotations() {
    val moves = listOf("x", "y", "z", "x'", "y'", "z'", "x2", "y2", "z2")
    assertParityVector(moves, "BBBBBBBBBGGGGGGGGGRRRRRRRRROOOOOOOOOYYYYYYYYYWWWWWWWWW")
  }

  @Test
  fun vector_mixed_slices_and_rotations() {
    val moves = listOf("R", "M", "U", "E", "F", "S", "x", "L'", "y'", "D2", "z")
    assertParityVector(moves, "RGBYGBBWOGBGGBYGBYRORRORYORWYWORROOOOWYGYBBWYWRBWWGGYW")
  }

  @Test
  fun vector_roundtrip_to_solved() {
    val moves =
      listOf(
        "R",
        "U'",
        "M",
        "F2",
        "x",
        "E'",
        "L",
        "D",
        "y2",
        "S'",
        "S",
        "y2",
        "D'",
        "L'",
        "E",
        "x'",
        "F2",
        "M'",
        "U",
        "R'",
      )
    assertParityVector(moves, "GGGGGGGGGBBBBBBBBBRRRRRRRRROOOOOOOOOWWWWWWWWWYYYYYYYYY")
  }

  @Test
  fun vector_scramble_25_1() {
    val moves =
      listOf(
        "B",
        "F'",
        "R'",
        "L",
        "B2",
        "L",
        "D2",
        "U'",
        "L2",
        "F",
        "D'",
        "R'",
        "B'",
        "R",
        "U2",
        "F'",
        "L2",
        "U2",
        "B'",
        "U",
        "B'",
        "D2",
        "R'",
        "D2",
        "U2",
      )
    assertParityVector(moves, "YOWBGWBBOBWWRBYWROBGYBRGGBGOGGOOOYWWGRRYWWRGORRYOYYBYR")
  }

  @Test
  fun vector_scramble_25_2() {
    val moves =
      listOf(
        "F2",
        "D'",
        "U'",
        "L'",
        "D2",
        "U'",
        "F",
        "D2",
        "U'",
        "B",
        "D'",
        "B'",
        "D2",
        "B'",
        "D",
        "U2",
        "B'",
        "R2",
        "B2",
        "L'",
        "B2",
        "R'",
        "F'",
        "R'",
        "D'",
      )
    assertParityVector(moves, "WOROGGOBRYBWRBRRGYWGBWRWWOGBYGYOBRRYOYOOWYOGGGWBBYWBRY")
  }

  @Test
  fun vector_scramble_25_3() {
    val moves =
      listOf(
        "F'",
        "R'",
        "L2",
        "F'",
        "B2",
        "R'",
        "B'",
        "D2",
        "R'",
        "F'",
        "U2",
        "F",
        "B2",
        "D'",
        "L",
        "B",
        "U2",
        "R",
        "F",
        "R'",
        "D'",
        "B",
        "D",
        "R2",
        "U",
      )
    assertParityVector(moves, "RWYRGRYWGWOWYBWYYRGOOGRROORRBGROBBBOBYBYWGWBOBGWOYWYGG")
  }

  @Test
  fun vector_scramble_25_4() {
    val moves =
      listOf(
        "L2",
        "F",
        "L2",
        "R'",
        "B",
        "F'",
        "R'",
        "B'",
        "R'",
        "F'",
        "U",
        "L'",
        "U",
        "R2",
        "L2",
        "F2",
        "D'",
        "B2",
        "R2",
        "L'",
        "D2",
        "B2",
        "F'",
        "L2",
        "B",
      )
    assertParityVector(moves, "YYWYGRWWRWGBRBOYBYBGRWRYWOGYRGWOBRROOYGBWWROOGBBGYGBOO")
  }

  @Test
  fun vector_scramble_25_5() {
    val moves =
      listOf(
        "L'",
        "D'",
        "U2",
        "L'",
        "U'",
        "D2",
        "B",
        "D2",
        "R'",
        "D'",
        "L2",
        "D",
        "B",
        "R",
        "F'",
        "L",
        "R",
        "D",
        "B'",
        "U2",
        "D2",
        "B'",
        "D'",
        "F'",
        "D'",
      )
    assertParityVector(moves, "OOBWGYYYBRYGGBYGWGORWGRRYORWWYOOORRGORBGWBBBWOBRWYGYBW")
  }

  private fun assertParityVector(moves: List<String>, expectedStickers: String) {
    val parsedMoves = moves.mapIndexed { index, token ->
      withClue("Invalid move token '$token' at index $index in $moves") {
        Move.fromNotationOrNull(token).shouldNotBeNull()
      }
    }

    val actual = CubeState.solved().apply(parsedMoves)
    withClue("Sticker mismatch for moves $moves") {
      actual.toStickerCodes() shouldBe expectedStickers
    }

    withClue("fromStickerCodesOrNull did not match computed state for moves $moves") {
      CubeState.fromStickerCodesOrNull(expectedStickers) shouldBe actual
    }

    val sequential = parsedMoves.fold(CubeState.solved()) { state, move -> state.apply(move) }
    withClue("Sequential apply(move) did not match apply(Iterable<Move>) for moves $moves") {
      sequential shouldBe actual
    }
  }
}
