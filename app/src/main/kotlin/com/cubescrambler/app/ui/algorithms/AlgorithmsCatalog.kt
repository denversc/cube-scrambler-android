package com.cubescrambler.app.ui.algorithms

import androidx.annotation.DrawableRes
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

/** Single 2-Look OLL or PLL algorithm entry. */
data class AlgorithmCase(
  val id: String,
  @param:StringRes val nameRes: Int,
  val chunks: List<String>,
  @param:DrawableRes val drawableRes: Int,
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
