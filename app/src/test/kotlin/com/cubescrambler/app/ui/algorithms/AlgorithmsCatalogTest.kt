package com.cubescrambler.app.ui.algorithms

import androidx.compose.ui.unit.dp
import com.cubescrambler.app.R
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldBeUnique
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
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
    AlgorithmsCatalog.allCases.map { it.drawableRes }.shouldBeUnique()
  }

  @Test
  fun casesMapToExpectedDrawableResources() {
    val byId = AlgorithmsCatalog.allCases.associateBy { it.id }
    byId.getValue("oll-dot").drawableRes shouldBe R.drawable.alg_oll_dot
    byId.getValue("oll-sune").drawableRes shouldBe R.drawable.alg_oll_sune
    byId.getValue("pll-ua").drawableRes shouldBe R.drawable.alg_pll_ua
    byId.getValue("pll-ub").drawableRes shouldBe R.drawable.alg_pll_ub
    byId.getValue("pll-t").drawableRes shouldBe R.drawable.alg_pll_t
    byId.getValue("pll-z").drawableRes shouldBe R.drawable.alg_pll_z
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
    shouldThrow<IllegalArgumentException> {
      AlgorithmCase("", R.string.algorithms_case_pll_t, listOf("R U"), R.drawable.alg_pll_t)
    }
    shouldThrow<IllegalArgumentException> {
      AlgorithmCase("   ", R.string.algorithms_case_pll_t, listOf("R U"), R.drawable.alg_pll_t)
    }
    shouldThrow<IllegalArgumentException> {
      AlgorithmCase("pll-test", R.string.algorithms_case_pll_t, emptyList(), R.drawable.alg_pll_t)
    }
    shouldThrow<IllegalArgumentException> {
      AlgorithmCase(
        "pll-test",
        R.string.algorithms_case_pll_t,
        listOf("R U", "   "),
        R.drawable.alg_pll_t,
      )
    }
  }
}
