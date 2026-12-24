// GENERATED FILE — DO NOT EDIT DIRECTLY. Run "bun run codegen:algorithms" and then "./gradlew
// spotlessApply" to regenerate.

package com.cubescrambler.app.ui.algorithms

import com.cubescrambler.app.R

internal val GeneratedAlgorithmSections: List<AlgorithmSection> =
  listOf(
    AlgorithmSection(
      id = AlgorithmSectionId.OLL_EDGES,
      cases =
        listOf(
          AlgorithmCase(
            id = "oll-dot",
            nameRes = R.string.algorithms_case_oll_dot,
            chunks = listOf("F R U R' U' F'", "f R U R' U' f'"),
            diagram =
              AlgorithmDiagram.Oll(
                topYellow = setOf(StickerCell(1, 1)),
                sideBars =
                  setOf(
                    SideBar(SideBarSide.TOP, 1),
                    SideBar(SideBarSide.BOTTOM, 1),
                    SideBar(SideBarSide.LEFT, 1),
                    SideBar(SideBarSide.RIGHT, 1),
                  ),
              ),
          ),
          AlgorithmCase(
            id = "oll-line",
            nameRes = R.string.algorithms_case_oll_line,
            chunks = listOf("F R U R' U' F'"),
            diagram =
              AlgorithmDiagram.Oll(
                topYellow = setOf(StickerCell(1, 0), StickerCell(1, 1), StickerCell(1, 2)),
                sideBars = setOf(SideBar(SideBarSide.TOP, 1), SideBar(SideBarSide.BOTTOM, 1)),
              ),
          ),
          AlgorithmCase(
            id = "oll-l-shape",
            nameRes = R.string.algorithms_case_oll_l_shape,
            chunks = listOf("f R U R' U' f'"),
            diagram =
              AlgorithmDiagram.Oll(
                topYellow = setOf(StickerCell(1, 1), StickerCell(1, 2), StickerCell(2, 1)),
                sideBars = setOf(SideBar(SideBarSide.TOP, 1), SideBar(SideBarSide.LEFT, 1)),
              ),
          ),
        ),
    ),
    AlgorithmSection(
      id = AlgorithmSectionId.OLL_CORNERS,
      cases =
        listOf(
          AlgorithmCase(
            id = "oll-sune",
            nameRes = R.string.algorithms_case_oll_sune,
            chunks = listOf("R U R' U", "R U2 R'"),
            diagram =
              AlgorithmDiagram.Oll(
                topYellow =
                  setOf(
                    StickerCell(0, 1),
                    StickerCell(1, 0),
                    StickerCell(1, 1),
                    StickerCell(1, 2),
                    StickerCell(2, 0),
                    StickerCell(2, 1),
                  ),
                sideBars =
                  setOf(
                    SideBar(SideBarSide.TOP, 0),
                    SideBar(SideBarSide.BOTTOM, 2),
                    SideBar(SideBarSide.RIGHT, 0),
                  ),
              ),
          ),
          AlgorithmCase(
            id = "oll-antisune",
            nameRes = R.string.algorithms_case_oll_antisune,
            chunks = listOf("R U2 R' U'", "R U' R'"),
            diagram =
              AlgorithmDiagram.Oll(
                topYellow =
                  setOf(
                    StickerCell(0, 1),
                    StickerCell(0, 2),
                    StickerCell(1, 0),
                    StickerCell(1, 1),
                    StickerCell(1, 2),
                    StickerCell(2, 1),
                  ),
                sideBars =
                  setOf(
                    SideBar(SideBarSide.LEFT, 0),
                    SideBar(SideBarSide.BOTTOM, 0),
                    SideBar(SideBarSide.RIGHT, 2),
                  ),
              ),
          ),
          AlgorithmCase(
            id = "oll-h",
            nameRes = R.string.algorithms_case_oll_h,
            chunks = listOf("R U R' U", "R U' R' U", "R U2 R'"),
            diagram =
              AlgorithmDiagram.Oll(
                topYellow =
                  setOf(
                    StickerCell(0, 1),
                    StickerCell(1, 0),
                    StickerCell(1, 1),
                    StickerCell(1, 2),
                    StickerCell(2, 1),
                  ),
                sideBars =
                  setOf(
                    SideBar(SideBarSide.LEFT, 0),
                    SideBar(SideBarSide.LEFT, 2),
                    SideBar(SideBarSide.RIGHT, 0),
                    SideBar(SideBarSide.RIGHT, 2),
                  ),
              ),
          ),
          AlgorithmCase(
            id = "oll-pi",
            nameRes = R.string.algorithms_case_oll_pi,
            chunks = listOf("R U2 R2 U'", "R2 U' R2 U2 R"),
            diagram =
              AlgorithmDiagram.Oll(
                topYellow =
                  setOf(
                    StickerCell(0, 1),
                    StickerCell(1, 0),
                    StickerCell(1, 1),
                    StickerCell(1, 2),
                    StickerCell(2, 1),
                  ),
                sideBars =
                  setOf(
                    SideBar(SideBarSide.LEFT, 0),
                    SideBar(SideBarSide.LEFT, 2),
                    SideBar(SideBarSide.TOP, 2),
                    SideBar(SideBarSide.BOTTOM, 2),
                  ),
              ),
          ),
          AlgorithmCase(
            id = "oll-l",
            nameRes = R.string.algorithms_case_oll_l,
            chunks = listOf("F R' F'", "r U R U' r'"),
            diagram =
              AlgorithmDiagram.Oll(
                topYellow =
                  setOf(
                    StickerCell(0, 0),
                    StickerCell(0, 1),
                    StickerCell(1, 0),
                    StickerCell(1, 1),
                    StickerCell(1, 2),
                    StickerCell(2, 1),
                    StickerCell(2, 2),
                  ),
                sideBars = setOf(SideBar(SideBarSide.BOTTOM, 0), SideBar(SideBarSide.RIGHT, 0)),
              ),
          ),
          AlgorithmCase(
            id = "oll-t",
            nameRes = R.string.algorithms_case_oll_t,
            chunks = listOf("r U R' U' r'", "F R F'"),
            diagram =
              AlgorithmDiagram.Oll(
                topYellow =
                  setOf(
                    StickerCell(0, 1),
                    StickerCell(0, 2),
                    StickerCell(1, 0),
                    StickerCell(1, 1),
                    StickerCell(1, 2),
                    StickerCell(2, 1),
                    StickerCell(2, 2),
                  ),
                sideBars = setOf(SideBar(SideBarSide.TOP, 0), SideBar(SideBarSide.BOTTOM, 0)),
              ),
          ),
          AlgorithmCase(
            id = "oll-u",
            nameRes = R.string.algorithms_case_oll_u,
            chunks = listOf("R2 D R' U2", "R D' R' U2 R'"),
            diagram =
              AlgorithmDiagram.Oll(
                topYellow =
                  setOf(
                    StickerCell(0, 0),
                    StickerCell(0, 1),
                    StickerCell(0, 2),
                    StickerCell(1, 0),
                    StickerCell(1, 1),
                    StickerCell(1, 2),
                    StickerCell(2, 1),
                  ),
                sideBars = setOf(SideBar(SideBarSide.BOTTOM, 0), SideBar(SideBarSide.BOTTOM, 2)),
              ),
          ),
        ),
    ),
    AlgorithmSection(
      id = AlgorithmSectionId.PLL_CORNERS,
      cases =
        listOf(
          AlgorithmCase(
            id = "pll-t",
            nameRes = R.string.algorithms_case_pll_t,
            chunks = listOf("R U R' U'", "R' F R2 U' R' U'", "R U R' F'"),
            diagram =
              AlgorithmDiagram.Pll(
                arrows = listOf(DiagramArrow(58f, 22f, 58f, 58f, bidirectional = true)),
              ),
          ),
          AlgorithmCase(
            id = "pll-y",
            nameRes = R.string.algorithms_case_pll_y,
            chunks = listOf("F R U' R' U'", "R U R' F'", "R U R' U'", "R' F R F'"),
            diagram =
              AlgorithmDiagram.Pll(
                arrows = listOf(DiagramArrow(22f, 22f, 58f, 58f, bidirectional = true)),
              ),
          ),
        ),
    ),
    AlgorithmSection(
      id = AlgorithmSectionId.PLL_EDGES,
      cases =
        listOf(
          AlgorithmCase(
            id = "pll-ua",
            nameRes = R.string.algorithms_case_pll_ua,
            chunks = listOf("R2 U R U", "R' U' R' U'", "R' U R'"),
            diagram =
              AlgorithmDiagram.Pll(
                arrows =
                  listOf(
                    DiagramArrow(25f, 40f, 55f, 40f, bidirectional = false),
                    DiagramArrow(58f, 43f, 43f, 58f, bidirectional = false),
                    DiagramArrow(37f, 58f, 22f, 43f, bidirectional = false),
                  ),
              ),
          ),
          AlgorithmCase(
            id = "pll-ub",
            nameRes = R.string.algorithms_case_pll_ub,
            chunks = listOf("R U' R U", "R U R U'", "R' U' R2"),
            diagram =
              AlgorithmDiagram.Pll(
                arrows =
                  listOf(
                    DiagramArrow(55f, 40f, 25f, 40f, bidirectional = false),
                    DiagramArrow(22f, 43f, 37f, 58f, bidirectional = false),
                    DiagramArrow(43f, 58f, 58f, 43f, bidirectional = false),
                  ),
              ),
          ),
          AlgorithmCase(
            id = "pll-h",
            nameRes = R.string.algorithms_case_pll_h,
            chunks = listOf("M2 U M2", "U2 M2 U M2"),
            diagram =
              AlgorithmDiagram.Pll(
                arrows =
                  listOf(
                    DiagramArrow(22f, 40f, 58f, 40f, bidirectional = true),
                    DiagramArrow(40f, 22f, 40f, 58f, bidirectional = true),
                  ),
              ),
          ),
          AlgorithmCase(
            id = "pll-z",
            nameRes = R.string.algorithms_case_pll_z,
            chunks = listOf("M' U M2 U", "M2 U M'", "U2 M2"),
            diagram =
              AlgorithmDiagram.Pll(
                arrows =
                  listOf(
                    DiagramArrow(40f, 22f, 58f, 40f, bidirectional = true),
                    DiagramArrow(22f, 40f, 40f, 58f, bidirectional = true),
                  ),
              ),
          ),
        ),
    ),
  )
