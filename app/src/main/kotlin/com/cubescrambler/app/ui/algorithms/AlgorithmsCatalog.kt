package com.cubescrambler.app.ui.algorithms

import androidx.annotation.StringRes
import com.cubescrambler.app.R

/** Top-level tab on the Algorithms screen. */
enum class AlgorithmTab(
  @param:StringRes val labelRes: Int,
) {
  OLL(R.string.algorithms_tab_oll),
  PLL(R.string.algorithms_tab_pll),
}

/** Identifier for each collapsible step section on the Algorithms screen. */
enum class AlgorithmSectionId(
  val tab: AlgorithmTab,
  @param:StringRes val titleRes: Int,
  val key: String,
) {
  OLL_EDGES(AlgorithmTab.OLL, R.string.algorithms_section_oll_edges, "oll_edges"),
  OLL_CORNERS(AlgorithmTab.OLL, R.string.algorithms_section_oll_corners, "oll_corners"),
  PLL_CORNERS(AlgorithmTab.PLL, R.string.algorithms_section_pll_corners, "pll_corners"),
  PLL_EDGES(AlgorithmTab.PLL, R.string.algorithms_section_pll_edges, "pll_edges"),
}

/** Zero-indexed `(row, col)` position on the 3x3 top (U) face. */
data class StickerCell(
  val row: Int,
  val col: Int,
) {
  init {
    require(row in 0..2) { "StickerCell row must be in 0..2, was $row" }
    require(col in 0..2) { "StickerCell col must be in 0..2, was $col" }
  }
}

/** Outer edge side along which an OLL side-sticker bar is rendered. */
enum class SideBarSide {
  TOP,
  BOTTOM,
  LEFT,
  RIGHT,
}

/** Yellow sticker indicator bar on one side of an OLL top-down diagram. */
data class SideBar(
  val side: SideBarSide,
  val index: Int,
) {
  init {
    require(index in 0..2) { "SideBar index must be in 0..2, was $index" }
  }
}

/** Permutation arrow defined in `0..80` diagram viewBox coordinates. */
data class DiagramArrow(
  val startX: Float,
  val startY: Float,
  val endX: Float,
  val endY: Float,
  val bidirectional: Boolean,
)

/** Visual diagram specification for a single 2-Look OLL or PLL case. */
sealed interface AlgorithmDiagram {
  /** Top-down OLL diagram specifying oriented yellow top stickers and outer side bars. */
  data class Oll(
    val topYellow: Set<StickerCell>,
    val sideBars: Set<SideBar>,
  ) : AlgorithmDiagram

  /** Top-down PLL diagram (all 9 top stickers yellow) with permutation arrows drawn in order. */
  data class Pll(
    val arrows: List<DiagramArrow>,
  ) : AlgorithmDiagram
}

/** Single 2-Look OLL or PLL algorithm entry. */
data class AlgorithmCase(
  val id: String,
  @param:StringRes val nameRes: Int,
  val chunks: List<String>,
  val diagram: AlgorithmDiagram,
) {
  init {
    require(id.isNotBlank()) { "AlgorithmCase id must not be blank" }
    require(chunks.isNotEmpty()) { "AlgorithmCase $id must define at least one chunk" }
    require(chunks.all(String::isNotBlank)) { "AlgorithmCase $id contains a blank chunk" }
  }

  /** Full space-joined algorithm notation. */
  val notation: String
    get() = chunks.joinToString(" ")
}

/** Collapsible section grouping related [AlgorithmCase] entries. */
data class AlgorithmSection(
  val id: AlgorithmSectionId,
  val cases: List<AlgorithmCase>,
)

/** Static catalog of the 16 2-Look OLL (10) and 2-Look PLL (6) algorithms. */
object AlgorithmsCatalog {
  val sections: List<AlgorithmSection> = GeneratedAlgorithmSections

  val allCases: List<AlgorithmCase> = sections.flatMap(AlgorithmSection::cases)

  fun sectionsFor(tab: AlgorithmTab): List<AlgorithmSection> = sections.filter { it.id.tab == tab }
}
