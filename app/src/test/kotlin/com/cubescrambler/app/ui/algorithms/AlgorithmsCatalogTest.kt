package com.cubescrambler.app.ui.algorithms

import androidx.compose.ui.unit.dp
import com.cubescrambler.app.R
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldBeUnique
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.floats.shouldBeWithinPercentageOf
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlin.math.hypot
import org.junit.Test

class AlgorithmsCatalogTest {
  @Test
  fun catalogContainsExpectedSectionAndCaseCounts() {
    AlgorithmsCatalog.sections.map { it.id } shouldContainExactly
      listOf(
        AlgorithmSectionId.OLL_EDGES,
        AlgorithmSectionId.OLL_CORNERS,
        AlgorithmSectionId.PLL_CORNERS,
        AlgorithmSectionId.PLL_EDGES,
      )
    AlgorithmsCatalog.sectionsFor(AlgorithmTab.OLL).flatMap { it.cases } shouldHaveSize 10
    AlgorithmsCatalog.sectionsFor(AlgorithmTab.PLL).flatMap { it.cases } shouldHaveSize 6
    AlgorithmsCatalog.allCases shouldHaveSize 16

    AlgorithmsCatalog.allCases.map { it.id }.shouldBeUnique()
    AlgorithmsCatalog.allCases.map { it.nameRes }.shouldBeUnique()
  }

  @Test
  fun ollCasesMatchExactNotationAndStickerGeometry() {
    val cross =
      setOf(
        StickerCell(0, 1),
        StickerCell(1, 0),
        StickerCell(1, 1),
        StickerCell(1, 2),
        StickerCell(2, 1),
      )

    fun assertOll(
      id: String,
      expectedNameRes: Int,
      expectedChunks: List<String>,
      expectedTop: Set<StickerCell>,
      expectedBars: Set<SideBar>,
    ) {
      val entry = AlgorithmsCatalog.allCases.first { it.id == id }
      entry.nameRes shouldBe expectedNameRes
      entry.chunks shouldContainExactly expectedChunks
      val diagram = entry.diagram.shouldBeInstanceOf<AlgorithmDiagram.Oll>()
      diagram.topYellow shouldBe expectedTop
      diagram.sideBars shouldBe expectedBars
    }

    assertOll(
      id = "oll-dot",
      expectedNameRes = R.string.algorithms_case_oll_dot,
      expectedChunks = listOf("F R U R' U' F'", "f R U R' U' f'"),
      expectedTop = setOf(StickerCell(1, 1)),
      expectedBars =
        setOf(
          SideBar(SideBarSide.TOP, 1),
          SideBar(SideBarSide.BOTTOM, 1),
          SideBar(SideBarSide.LEFT, 1),
          SideBar(SideBarSide.RIGHT, 1),
        ),
    )
    assertOll(
      id = "oll-line",
      expectedNameRes = R.string.algorithms_case_oll_line,
      expectedChunks = listOf("F R U R' U' F'"),
      expectedTop = setOf(StickerCell(1, 0), StickerCell(1, 1), StickerCell(1, 2)),
      expectedBars = setOf(SideBar(SideBarSide.TOP, 1), SideBar(SideBarSide.BOTTOM, 1)),
    )
    assertOll(
      id = "oll-l-shape",
      expectedNameRes = R.string.algorithms_case_oll_l_shape,
      expectedChunks = listOf("f R U R' U' f'"),
      expectedTop = setOf(StickerCell(1, 1), StickerCell(1, 2), StickerCell(2, 1)),
      expectedBars = setOf(SideBar(SideBarSide.TOP, 1), SideBar(SideBarSide.LEFT, 1)),
    )
    assertOll(
      id = "oll-sune",
      expectedNameRes = R.string.algorithms_case_oll_sune,
      expectedChunks = listOf("R U R' U", "R U2 R'"),
      expectedTop = cross + StickerCell(2, 0),
      expectedBars =
        setOf(
          SideBar(SideBarSide.TOP, 0),
          SideBar(SideBarSide.RIGHT, 0),
          SideBar(SideBarSide.BOTTOM, 2),
        ),
    )
    assertOll(
      id = "oll-antisune",
      expectedNameRes = R.string.algorithms_case_oll_antisune,
      expectedChunks = listOf("R U2 R' U'", "R U' R'"),
      expectedTop = cross + StickerCell(0, 2),
      expectedBars =
        setOf(
          SideBar(SideBarSide.LEFT, 0),
          SideBar(SideBarSide.BOTTOM, 0),
          SideBar(SideBarSide.RIGHT, 2),
        ),
    )
    assertOll(
      id = "oll-h",
      expectedNameRes = R.string.algorithms_case_oll_h,
      expectedChunks = listOf("R U R' U", "R U' R' U", "R U2 R'"),
      expectedTop = cross,
      expectedBars =
        setOf(
          SideBar(SideBarSide.LEFT, 0),
          SideBar(SideBarSide.LEFT, 2),
          SideBar(SideBarSide.RIGHT, 0),
          SideBar(SideBarSide.RIGHT, 2),
        ),
    )
    assertOll(
      id = "oll-pi",
      expectedNameRes = R.string.algorithms_case_oll_pi,
      expectedChunks = listOf("R U2 R2 U'", "R2 U' R2 U2 R"),
      expectedTop = cross,
      expectedBars =
        setOf(
          SideBar(SideBarSide.LEFT, 0),
          SideBar(SideBarSide.LEFT, 2),
          SideBar(SideBarSide.TOP, 2),
          SideBar(SideBarSide.BOTTOM, 2),
        ),
    )
    assertOll(
      id = "oll-l",
      expectedNameRes = R.string.algorithms_case_oll_l,
      expectedChunks = listOf("F R' F'", "r U R U' r'"),
      expectedTop = cross + setOf(StickerCell(0, 0), StickerCell(2, 2)),
      expectedBars = setOf(SideBar(SideBarSide.BOTTOM, 0), SideBar(SideBarSide.RIGHT, 0)),
    )
    assertOll(
      id = "oll-t",
      expectedNameRes = R.string.algorithms_case_oll_t,
      expectedChunks = listOf("r U R' U' r'", "F R F'"),
      expectedTop = cross + setOf(StickerCell(0, 2), StickerCell(2, 2)),
      expectedBars = setOf(SideBar(SideBarSide.TOP, 0), SideBar(SideBarSide.BOTTOM, 0)),
    )
    assertOll(
      id = "oll-u",
      expectedNameRes = R.string.algorithms_case_oll_u,
      expectedChunks = listOf("R2 D R' U2", "R D' R' U2 R'"),
      expectedTop = cross + setOf(StickerCell(0, 0), StickerCell(0, 2)),
      expectedBars = setOf(SideBar(SideBarSide.BOTTOM, 0), SideBar(SideBarSide.BOTTOM, 2)),
    )
  }

  @Test
  fun pllCasesMatchExactNotationAndArrowOrder() {
    fun assertPll(
      id: String,
      expectedNameRes: Int,
      expectedChunks: List<String>,
      expectedArrows: List<DiagramArrow>,
    ) {
      val entry = AlgorithmsCatalog.allCases.first { it.id == id }
      entry.nameRes shouldBe expectedNameRes
      entry.chunks shouldContainExactly expectedChunks
      val diagram = entry.diagram.shouldBeInstanceOf<AlgorithmDiagram.Pll>()
      diagram.arrows shouldContainExactly expectedArrows
    }

    assertPll(
      id = "pll-t",
      expectedNameRes = R.string.algorithms_case_pll_t,
      expectedChunks = listOf("R U R' U'", "R' F R2 U' R' U'", "R U R' F'"),
      expectedArrows = listOf(DiagramArrow(58f, 22f, 58f, 58f, bidirectional = true)),
    )
    assertPll(
      id = "pll-y",
      expectedNameRes = R.string.algorithms_case_pll_y,
      expectedChunks = listOf("F R U' R' U'", "R U R' F'", "R U R' U'", "R' F R F'"),
      expectedArrows = listOf(DiagramArrow(22f, 22f, 58f, 58f, bidirectional = true)),
    )
    assertPll(
      id = "pll-ua",
      expectedNameRes = R.string.algorithms_case_pll_ua,
      expectedChunks = listOf("R2 U R U", "R' U' R' U'", "R' U R'"),
      expectedArrows =
        listOf(
          DiagramArrow(25f, 40f, 55f, 40f, bidirectional = false),
          DiagramArrow(58f, 43f, 43f, 58f, bidirectional = false),
          DiagramArrow(37f, 58f, 22f, 43f, bidirectional = false),
        ),
    )
    assertPll(
      id = "pll-ub",
      expectedNameRes = R.string.algorithms_case_pll_ub,
      expectedChunks = listOf("R U' R U", "R U R U'", "R' U' R2"),
      expectedArrows =
        listOf(
          DiagramArrow(55f, 40f, 25f, 40f, bidirectional = false),
          DiagramArrow(22f, 43f, 37f, 58f, bidirectional = false),
          DiagramArrow(43f, 58f, 58f, 43f, bidirectional = false),
        ),
    )
    assertPll(
      id = "pll-h",
      expectedNameRes = R.string.algorithms_case_pll_h,
      expectedChunks = listOf("M2 U M2", "U2 M2 U M2"),
      expectedArrows =
        listOf(
          DiagramArrow(22f, 40f, 58f, 40f, bidirectional = true),
          DiagramArrow(40f, 22f, 40f, 58f, bidirectional = true),
        ),
    )
    assertPll(
      id = "pll-z",
      expectedNameRes = R.string.algorithms_case_pll_z,
      expectedChunks = listOf("M' U M2 U", "M2 U M'", "U2 M2"),
      expectedArrows =
        listOf(
          DiagramArrow(40f, 22f, 58f, 40f, bidirectional = true),
          DiagramArrow(22f, 40f, 40f, 58f, bidirectional = true),
        ),
    )
  }

  @Test
  fun arrowPolygonMatchesSvgNotchedChevronDimensions() {
    val single = computeArrowPolygon(DiagramArrow(25f, 40f, 55f, 40f, bidirectional = false))
    single.size shouldBe 14
    // Tip at 55 + 3.375 = 58.375, wings at 55 - 7.875 = 47.125 and y = 40 ± 6.0.
    single[6].shouldBeWithinPercentageOf(58.375f, 0.01)
    single[7].shouldBeWithinPercentageOf(40f, 0.01)
    single[4].shouldBeWithinPercentageOf(47.125f, 0.01)
    single[5].shouldBeWithinPercentageOf(34f, 0.01)
    single[8].shouldBeWithinPercentageOf(47.125f, 0.01)
    single[9].shouldBeWithinPercentageOf(46f, 0.01)
    // Shaft-to-chevron junction at 55 - 6.1875 = 48.8125, y = 40 ± 1.5.
    single[2].shouldBeWithinPercentageOf(48.8125f, 0.01)
    single[3].shouldBeWithinPercentageOf(38.5f, 0.01)

    val dbl = computeArrowPolygon(DiagramArrow(22f, 40f, 58f, 40f, bidirectional = true))
    dbl.size shouldBe 20
    dbl[6].shouldBeWithinPercentageOf(61.375f, 0.01)
    dbl[16].shouldBeWithinPercentageOf(18.625f, 0.01)

    val degenerate = computeArrowPolygon(DiagramArrow(40f, 40f, 40f, 40f, bidirectional = false))
    degenerate.size shouldBe 0
  }

  @Test
  fun diagonalArrowPolygonMatchesTipNotchAndSymmetricWings() {
    fun assertLocal(
      px: Float,
      py: Float,
      originX: Float,
      originY: Float,
      ux: Float,
      uy: Float,
      expectedU: Float,
      expectedN: Float,
    ) {
      val rx = px - originX
      val ry = py - originY
      val nx = -uy
      val ny = ux
      (rx * ux + ry * uy) shouldBe (expectedU plusOrMinus 1e-3f)
      (rx * nx + ry * ny) shouldBe (expectedN plusOrMinus 1e-3f)
    }

    // Bidirectional diagonal (Y-Perm: (22, 22) -> (58, 58)).
    val diagBi = DiagramArrow(22f, 22f, 58f, 58f, bidirectional = true)
    val biLen = hypot(diagBi.endX - diagBi.startX, diagBi.endY - diagBi.startY)
    val biUx = (diagBi.endX - diagBi.startX) / biLen
    val biUy = (diagBi.endY - diagBi.startY) / biLen
    val biPoly = computeArrowPolygon(diagBi)
    biPoly.size shouldBe 20
    assertLocal(biPoly[6], biPoly[7], diagBi.endX, diagBi.endY, biUx, biUy, 3.375f, 0f)
    assertLocal(biPoly[4], biPoly[5], diagBi.endX, diagBi.endY, biUx, biUy, -7.875f, -6.0f)
    assertLocal(biPoly[8], biPoly[9], diagBi.endX, diagBi.endY, biUx, biUy, -7.875f, 6.0f)
    assertLocal(biPoly[2], biPoly[3], diagBi.endX, diagBi.endY, biUx, biUy, -6.1875f, -1.5f)
    assertLocal(biPoly[10], biPoly[11], diagBi.endX, diagBi.endY, biUx, biUy, -6.1875f, 1.5f)
    assertLocal(biPoly[16], biPoly[17], diagBi.startX, diagBi.startY, biUx, biUy, -3.375f, 0f)
    assertLocal(biPoly[14], biPoly[15], diagBi.startX, diagBi.startY, biUx, biUy, 7.875f, 6.0f)
    assertLocal(biPoly[18], biPoly[19], diagBi.startX, diagBi.startY, biUx, biUy, 7.875f, -6.0f)
    assertLocal(biPoly[12], biPoly[13], diagBi.startX, diagBi.startY, biUx, biUy, 6.1875f, 1.5f)
    assertLocal(biPoly[0], biPoly[1], diagBi.startX, diagBi.startY, biUx, biUy, 6.1875f, -1.5f)

    // Unidirectional diagonal (Ua-Perm: (58, 43) -> (43, 58)).
    val diagUni = DiagramArrow(58f, 43f, 43f, 58f, bidirectional = false)
    val uniLen = hypot(diagUni.endX - diagUni.startX, diagUni.endY - diagUni.startY)
    val uniUx = (diagUni.endX - diagUni.startX) / uniLen
    val uniUy = (diagUni.endY - diagUni.startY) / uniLen
    val uniPoly = computeArrowPolygon(diagUni)
    uniPoly.size shouldBe 14
    assertLocal(uniPoly[6], uniPoly[7], diagUni.endX, diagUni.endY, uniUx, uniUy, 3.375f, 0f)
    assertLocal(uniPoly[4], uniPoly[5], diagUni.endX, diagUni.endY, uniUx, uniUy, -7.875f, -6.0f)
    assertLocal(uniPoly[8], uniPoly[9], diagUni.endX, diagUni.endY, uniUx, uniUy, -7.875f, 6.0f)
    assertLocal(uniPoly[2], uniPoly[3], diagUni.endX, diagUni.endY, uniUx, uniUy, -6.1875f, -1.5f)
    assertLocal(uniPoly[10], uniPoly[11], diagUni.endX, diagUni.endY, uniUx, uniUy, -6.1875f, 1.5f)
    assertLocal(uniPoly[0], uniPoly[1], diagUni.startX, diagUni.startY, uniUx, uniUy, 0f, -1.5f)
    assertLocal(uniPoly[12], uniPoly[13], diagUni.startX, diagUni.startY, uniUx, uniUy, 0f, 1.5f)
  }

  @Test
  fun algorithmDiagramSizeClampsToSupportedScaleRange() {
    algorithmDiagramSize(0) shouldBe 30.dp
    algorithmDiagramSize(49) shouldBe 30.dp
    algorithmDiagramSize(50) shouldBe 30.dp
    algorithmDiagramSize(100) shouldBe 60.dp
    algorithmDiagramSize(200) shouldBe 120.dp
    algorithmDiagramSize(201) shouldBe 120.dp
    algorithmDiagramSize(500) shouldBe 120.dp
  }

  @Test
  fun modelPreconditionsRejectInvalidInputs() {
    shouldThrow<IllegalArgumentException> { StickerCell(-1, 0) }
    shouldThrow<IllegalArgumentException> { StickerCell(0, 3) }
    shouldThrow<IllegalArgumentException> { SideBar(SideBarSide.TOP, 3) }
    val validDiagram = AlgorithmDiagram.Pll(arrows = emptyList())
    shouldThrow<IllegalArgumentException> {
      AlgorithmCase("", R.string.algorithms_case_pll_t, listOf("R U"), validDiagram)
    }
    shouldThrow<IllegalArgumentException> {
      AlgorithmCase("   ", R.string.algorithms_case_pll_t, listOf("R U"), validDiagram)
    }
    shouldThrow<IllegalArgumentException> {
      AlgorithmCase("pll-test", R.string.algorithms_case_pll_t, emptyList(), validDiagram)
    }
    shouldThrow<IllegalArgumentException> {
      AlgorithmCase("pll-test", R.string.algorithms_case_pll_t, listOf("R U", "   "), validDiagram)
    }
  }
}
