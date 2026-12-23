package com.cubescrambler.cube

/** Sticker color on a standard 3x3 Rubik's cube. */
enum class CubeColor(val code: Char) {
  BLUE('B'),
  GREEN('G'),
  ORANGE('O'),
  RED('R'),
  WHITE('W'),
  YELLOW('Y');

  companion object {
    /** Returns the [CubeColor] matching the exact uppercase single-letter [code], or `null`. */
    fun fromCodeOrNull(code: Char): CubeColor? =
      when (code) {
        'B' -> BLUE
        'G' -> GREEN
        'O' -> ORANGE
        'R' -> RED
        'W' -> WHITE
        'Y' -> YELLOW
        else -> null
      }
  }
}

/**
 * The six faces of a 3x3 cube, ordered by their canonical storage ranges in [CubeState] (matching
 * `FaceRanges` in `src/cube.ts`).
 */
enum class Face(val startIndex: Int, val solvedColor: CubeColor) {
  FRONT(0, CubeColor.GREEN),
  BACK(9, CubeColor.BLUE),
  RIGHT(18, CubeColor.RED),
  LEFT(27, CubeColor.ORANGE),
  UP(36, CubeColor.WHITE),
  DOWN(45, CubeColor.YELLOW),
}

/** Rotation axis shared by parallel cube layers and whole-cube rotations. */
enum class MoveAxis {
  X,
  Y,
  Z,
}

/** Move layer or whole-cube rotation family, paired with its rotation [axis]. */
enum class MoveFamily(val axis: MoveAxis) {
  R(MoveAxis.X),
  L(MoveAxis.X),
  M(MoveAxis.X),
  X(MoveAxis.X),
  U(MoveAxis.Y),
  D(MoveAxis.Y),
  E(MoveAxis.Y),
  Y(MoveAxis.Y),
  F(MoveAxis.Z),
  B(MoveAxis.Z),
  S(MoveAxis.Z),
  Z(MoveAxis.Z),
}

/** All 36 Singmaster-notation cube moves: 18 outer-face turns, 9 slice turns, and 9 rotations. */
enum class Move(val notation: String, val family: MoveFamily) {
  // Outer faces (18)
  R("R", MoveFamily.R),
  R_PRIME("R'", MoveFamily.R),
  R2("R2", MoveFamily.R),
  L("L", MoveFamily.L),
  L_PRIME("L'", MoveFamily.L),
  L2("L2", MoveFamily.L),
  F("F", MoveFamily.F),
  F_PRIME("F'", MoveFamily.F),
  F2("F2", MoveFamily.F),
  B("B", MoveFamily.B),
  B_PRIME("B'", MoveFamily.B),
  B2("B2", MoveFamily.B),
  U("U", MoveFamily.U),
  U_PRIME("U'", MoveFamily.U),
  U2("U2", MoveFamily.U),
  D("D", MoveFamily.D),
  D_PRIME("D'", MoveFamily.D),
  D2("D2", MoveFamily.D),

  // Slices (9)
  M("M", MoveFamily.M),
  M_PRIME("M'", MoveFamily.M),
  M2("M2", MoveFamily.M),
  E("E", MoveFamily.E),
  E_PRIME("E'", MoveFamily.E),
  E2("E2", MoveFamily.E),
  S("S", MoveFamily.S),
  S_PRIME("S'", MoveFamily.S),
  S2("S2", MoveFamily.S),

  // Whole-cube rotations (9)
  X("x", MoveFamily.X),
  X_PRIME("x'", MoveFamily.X),
  X2("x2", MoveFamily.X),
  Y("y", MoveFamily.Y),
  Y_PRIME("y'", MoveFamily.Y),
  Y2("y2", MoveFamily.Y),
  Z("z", MoveFamily.Z),
  Z_PRIME("z'", MoveFamily.Z),
  Z2("z2", MoveFamily.Z);

  /** Returns the move that undoes this move. */
  fun inverse(): Move =
    when (this) {
      R -> R_PRIME
      R_PRIME -> R
      R2 -> R2
      L -> L_PRIME
      L_PRIME -> L
      L2 -> L2
      F -> F_PRIME
      F_PRIME -> F
      F2 -> F2
      B -> B_PRIME
      B_PRIME -> B
      B2 -> B2
      U -> U_PRIME
      U_PRIME -> U
      U2 -> U2
      D -> D_PRIME
      D_PRIME -> D
      D2 -> D2
      M -> M_PRIME
      M_PRIME -> M
      M2 -> M2
      E -> E_PRIME
      E_PRIME -> E
      E2 -> E2
      S -> S_PRIME
      S_PRIME -> S
      S2 -> S2
      X -> X_PRIME
      X_PRIME -> X
      X2 -> X2
      Y -> Y_PRIME
      Y_PRIME -> Y
      Y2 -> Y2
      Z -> Z_PRIME
      Z_PRIME -> Z
      Z2 -> Z2
    }

  companion object {
    private val byNotation: Map<String, Move> = entries.associateBy { it.notation }
    private val whitespaceRegex: Regex = Regex("\\s+")

    /** The 18 standard outer-face moves, matching `DefaultScrambleOptions.candidateMoves`. */
    val OUTER_FACE_MOVES: List<Move> =
      listOf(
        R,
        R_PRIME,
        R2,
        L,
        L_PRIME,
        L2,
        F,
        F_PRIME,
        F2,
        B,
        B_PRIME,
        B2,
        U,
        U_PRIME,
        U2,
        D,
        D_PRIME,
        D2,
      )

    /** Returns the [Move] for an exact, case-sensitive notation [token], or `null`. */
    fun fromNotationOrNull(token: String): Move? = byNotation[token]

    /** Formats [moves] as a single space-delimited notation string. */
    fun formatMoves(moves: List<Move>): String = moves.joinToString(" ") { it.notation }

    /**
     * Parses a whitespace-delimited sequence of move notations from [text]. Returns `null` if
     * [text] is blank or any token is not a valid case-sensitive move notation.
     */
    fun parseMovesOrNull(text: String): List<Move>? {
      val trimmed = text.trim()
      if (trimmed.isEmpty()) return null
      val tokens = trimmed.split(whitespaceRegex)
      val moves = ArrayList<Move>(tokens.size)
      for (token in tokens) {
        val move = fromNotationOrNull(token) ?: return null
        moves.add(move)
      }
      return moves
    }
  }
}

/**
 * Immutable 54-sticker representation of a 3x3 Rubik's cube in canonical face order: `FRONT`
 * (0..8), `BACK` (9..17), `RIGHT` (18..26), `LEFT` (27..35), `UP` (36..44), `DOWN` (45..53).
 */
class CubeState private constructor(private val stickers: Array<CubeColor>) {
  /** Returns the sticker color at the canonical flat [index] (`0 until STICKER_COUNT`). */
  operator fun get(index: Int): CubeColor = stickers[index]

  /** Returns the sticker color at [position] (`0 until FACE_STICKER_COUNT`) on [face]. */
  fun get(face: Face, position: Int): CubeColor {
    require(position in 0 until FACE_STICKER_COUNT) {
      "Face position must be in 0 until $FACE_STICKER_COUNT, got $position"
    }
    return stickers[face.startIndex + position]
  }

  /**
   * Returns an immutable snapshot list of the 9 stickers on [face] from top-left to bottom-right.
   */
  fun face(face: Face): List<CubeColor> =
    List(FACE_STICKER_COUNT) { offset -> stickers[face.startIndex + offset] }

  /** Returns `true` if every face matches its canonical [Face.solvedColor]. */
  fun isSolved(): Boolean = stickers.contentEquals(SOLVED.stickers)

  /**
   * Encodes all 54 stickers as a single `G/B/R/O/W/Y` string in `FRONT`, `BACK`, `RIGHT`, `LEFT`,
   * `UP`, `DOWN` index order (`0..53`).
   */
  fun toStickerCodes(): String = CharArray(STICKER_COUNT) { stickers[it].code }.concatToString()

  /** Returns a new [CubeState] with [move] applied. */
  fun apply(move: Move): CubeState {
    val copy = stickers.copyOf()
    applyMoveInPlace(copy, move)
    return CubeState(copy)
  }

  /**
   * Returns a new [CubeState] with all [moves] applied in order, copying the backing sticker array
   * once for the entire sequence. Returns `this` if [moves] is empty.
   */
  fun apply(moves: Iterable<Move>): CubeState {
    val iterator = moves.iterator()
    if (!iterator.hasNext()) return this
    val copy = stickers.copyOf()
    while (iterator.hasNext()) {
      applyMoveInPlace(copy, iterator.next())
    }
    return CubeState(copy)
  }

  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is CubeState) return false
    return stickers.contentEquals(other.stickers)
  }

  override fun hashCode(): Int = stickers.contentHashCode()

  override fun toString(): String = "CubeState(${toStickerCodes()})"

  companion object {
    /** Total number of stickers on a 3x3 cube. */
    const val STICKER_COUNT: Int = 54

    /** Number of stickers on each face of a 3x3 cube. */
    const val FACE_STICKER_COUNT: Int = 9

    private val SOLVED: CubeState =
      CubeState(
        Array(STICKER_COUNT) { index ->
          when (index / FACE_STICKER_COUNT) {
            0 -> Face.FRONT.solvedColor
            1 -> Face.BACK.solvedColor
            2 -> Face.RIGHT.solvedColor
            3 -> Face.LEFT.solvedColor
            4 -> Face.UP.solvedColor
            else -> Face.DOWN.solvedColor
          }
        },
      )

    /** Returns the canonically solved cube state (green front, white up). */
    fun solved(): CubeState = SOLVED

    /**
     * Parses a [CubeState] from a strictly 54-character string of uppercase color codes (`G`, `B`,
     * `R`, `O`, `W`, `Y`) in canonical face order, or returns `null` if invalid.
     */
    fun fromStickerCodesOrNull(codes: String): CubeState? {
      if (codes.length != STICKER_COUNT) return null
      val stickers =
        Array(STICKER_COUNT) { index -> CubeColor.fromCodeOrNull(codes[index]) ?: return null }
      return CubeState(stickers)
    }
  }
}
