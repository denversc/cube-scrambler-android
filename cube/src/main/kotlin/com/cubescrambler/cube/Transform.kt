package com.cubescrambler.cube

private const val TL = 0
private const val TM = 1
private const val TR = 2
private const val ML = 3
private const val MM = 4
private const val MR = 5
private const val BL = 6
private const val BM = 7
private const val BR = 8

private val FRONT = Face.FRONT.startIndex
private val BACK = Face.BACK.startIndex
private val RIGHT = Face.RIGHT.startIndex
private val LEFT = Face.LEFT.startIndex
private val UP = Face.UP.startIndex
private val DOWN = Face.DOWN.startIndex

/** Applies [move] in place to a 54-sticker array, matching `src/transform.ts` exactly. */
internal fun applyMoveInPlace(cube: Array<CubeColor>, move: Move) {
  repeat(move.clockwiseTurns) {
    when (move.family) {
      MoveFamily.B -> transformB(cube)
      MoveFamily.D -> transformD(cube)
      MoveFamily.E -> transformE(cube)
      MoveFamily.F -> transformF(cube)
      MoveFamily.L -> transformL(cube)
      MoveFamily.M -> transformM(cube)
      MoveFamily.R -> transformR(cube)
      MoveFamily.S -> transformS(cube)
      MoveFamily.U -> transformU(cube)
      MoveFamily.X -> transformX(cube)
      MoveFamily.Y -> transformY(cube)
      MoveFamily.Z -> transformZ(cube)
    }
  }
}

private fun transformB(cube: Array<CubeColor>) {
  rotateFaceClockwise(cube, BACK)
  cycle4(cube, UP + TL, RIGHT + TR, DOWN + BR, LEFT + BL)
  cycle4(cube, UP + TR, RIGHT + BR, DOWN + BL, LEFT + TL)
  cycle4(cube, UP + TM, RIGHT + MR, DOWN + BM, LEFT + ML)
}

private fun transformD(cube: Array<CubeColor>) {
  rotateFaceClockwise(cube, DOWN)
  cycle4(cube, FRONT + BR, LEFT + BR, BACK + BR, RIGHT + BR)
  cycle4(cube, FRONT + BL, LEFT + BL, BACK + BL, RIGHT + BL)
  cycle4(cube, FRONT + BM, LEFT + BM, BACK + BM, RIGHT + BM)
}

private fun transformE(cube: Array<CubeColor>) {
  cycle4(cube, FRONT + ML, LEFT + ML, BACK + ML, RIGHT + ML)
  cycle4(cube, FRONT + MM, LEFT + MM, BACK + MM, RIGHT + MM)
  cycle4(cube, FRONT + MR, LEFT + MR, BACK + MR, RIGHT + MR)
}

private fun transformF(cube: Array<CubeColor>) {
  rotateFaceClockwise(cube, FRONT)
  cycle4(cube, UP + BL, LEFT + BR, DOWN + TR, RIGHT + TL)
  cycle4(cube, UP + BR, LEFT + TR, DOWN + TL, RIGHT + BL)
  cycle4(cube, UP + BM, LEFT + MR, DOWN + TM, RIGHT + ML)
}

private fun transformL(cube: Array<CubeColor>) {
  rotateFaceClockwise(cube, LEFT)
  cycle4(cube, FRONT + TL, UP + TL, BACK + BR, DOWN + TL)
  cycle4(cube, FRONT + BL, UP + BL, BACK + TR, DOWN + BL)
  cycle4(cube, FRONT + ML, UP + ML, BACK + MR, DOWN + ML)
}

private fun transformM(cube: Array<CubeColor>) {
  cycle4(cube, FRONT + TM, UP + TM, BACK + BM, DOWN + TM)
  cycle4(cube, FRONT + MM, UP + MM, BACK + MM, DOWN + MM)
  cycle4(cube, FRONT + BM, UP + BM, BACK + TM, DOWN + BM)
}

private fun transformR(cube: Array<CubeColor>) {
  rotateFaceClockwise(cube, RIGHT)
  cycle4(cube, FRONT + TR, DOWN + TR, BACK + BL, UP + TR)
  cycle4(cube, FRONT + BR, DOWN + BR, BACK + TL, UP + BR)
  cycle4(cube, FRONT + MR, DOWN + MR, BACK + ML, UP + MR)
}

private fun transformS(cube: Array<CubeColor>) {
  cycle4(cube, UP + ML, LEFT + BM, DOWN + MR, RIGHT + TM)
  cycle4(cube, UP + MM, LEFT + MM, DOWN + MM, RIGHT + MM)
  cycle4(cube, UP + MR, LEFT + TM, DOWN + ML, RIGHT + BM)
}

private fun transformU(cube: Array<CubeColor>) {
  rotateFaceClockwise(cube, UP)
  cycle4(cube, FRONT + TR, RIGHT + TR, BACK + TR, LEFT + TR)
  cycle4(cube, FRONT + TL, RIGHT + TL, BACK + TL, LEFT + TL)
  cycle4(cube, FRONT + TM, RIGHT + TM, BACK + TM, LEFT + TM)
}

private fun transformX(cube: Array<CubeColor>) {
  transformR(cube)
  repeat(3) { transformL(cube) }
  repeat(3) { transformM(cube) }
}

private fun transformY(cube: Array<CubeColor>) {
  transformU(cube)
  repeat(3) { transformE(cube) }
  repeat(3) { transformD(cube) }
}

private fun transformZ(cube: Array<CubeColor>) {
  transformF(cube)
  transformS(cube)
  repeat(3) { transformB(cube) }
}

private fun rotateFaceClockwise(cube: Array<CubeColor>, faceStart: Int) {
  cycle4(cube, faceStart + TL, faceStart + BL, faceStart + BR, faceStart + TR)
  cycle4(cube, faceStart + TM, faceStart + ML, faceStart + BM, faceStart + MR)
}

/** Shifts values along a 4-cycle: `a <- b <- c <- d <- a`. */
private fun cycle4(cube: Array<CubeColor>, a: Int, b: Int, c: Int, d: Int) {
  val originalA = cube[a]
  cube[a] = cube[b]
  cube[b] = cube[c]
  cube[c] = cube[d]
  cube[d] = originalA
}
