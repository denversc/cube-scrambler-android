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
            drawableRes = R.drawable.alg_oll_dot,
          ),
          AlgorithmCase(
            id = "oll-line",
            nameRes = R.string.algorithms_case_oll_line,
            chunks = listOf("F R U R' U' F'"),
            drawableRes = R.drawable.alg_oll_line,
          ),
          AlgorithmCase(
            id = "oll-l-shape",
            nameRes = R.string.algorithms_case_oll_l_shape,
            chunks = listOf("f R U R' U' f'"),
            drawableRes = R.drawable.alg_oll_l_shape,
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
            drawableRes = R.drawable.alg_oll_sune,
          ),
          AlgorithmCase(
            id = "oll-antisune",
            nameRes = R.string.algorithms_case_oll_antisune,
            chunks = listOf("R U2 R' U'", "R U' R'"),
            drawableRes = R.drawable.alg_oll_antisune,
          ),
          AlgorithmCase(
            id = "oll-h",
            nameRes = R.string.algorithms_case_oll_h,
            chunks = listOf("R U R' U", "R U' R' U", "R U2 R'"),
            drawableRes = R.drawable.alg_oll_h,
          ),
          AlgorithmCase(
            id = "oll-pi",
            nameRes = R.string.algorithms_case_oll_pi,
            chunks = listOf("R U2 R2 U'", "R2 U' R2 U2 R"),
            drawableRes = R.drawable.alg_oll_pi,
          ),
          AlgorithmCase(
            id = "oll-l",
            nameRes = R.string.algorithms_case_oll_l,
            chunks = listOf("F R' F'", "r U R U' r'"),
            drawableRes = R.drawable.alg_oll_l,
          ),
          AlgorithmCase(
            id = "oll-t",
            nameRes = R.string.algorithms_case_oll_t,
            chunks = listOf("r U R' U' r'", "F R F'"),
            drawableRes = R.drawable.alg_oll_t,
          ),
          AlgorithmCase(
            id = "oll-u",
            nameRes = R.string.algorithms_case_oll_u,
            chunks = listOf("R2 D R' U2", "R D' R' U2 R'"),
            drawableRes = R.drawable.alg_oll_u,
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
            drawableRes = R.drawable.alg_pll_t,
          ),
          AlgorithmCase(
            id = "pll-y",
            nameRes = R.string.algorithms_case_pll_y,
            chunks = listOf("F R U' R' U'", "R U R' F'", "R U R' U'", "R' F R F'"),
            drawableRes = R.drawable.alg_pll_y,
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
            drawableRes = R.drawable.alg_pll_ua,
          ),
          AlgorithmCase(
            id = "pll-ub",
            nameRes = R.string.algorithms_case_pll_ub,
            chunks = listOf("R U' R U", "R U R U'", "R' U' R2"),
            drawableRes = R.drawable.alg_pll_ub,
          ),
          AlgorithmCase(
            id = "pll-h",
            nameRes = R.string.algorithms_case_pll_h,
            chunks = listOf("M2 U M2", "U2 M2 U M2"),
            drawableRes = R.drawable.alg_pll_h,
          ),
          AlgorithmCase(
            id = "pll-z",
            nameRes = R.string.algorithms_case_pll_z,
            chunks = listOf("M' U M2 U", "M2 U M'", "U2 M2"),
            drawableRes = R.drawable.alg_pll_z,
          ),
        ),
    ),
  )
