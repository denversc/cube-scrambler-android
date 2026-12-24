package com.cubescrambler.app.ui.algorithms

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabIndicatorScope
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cubescrambler.app.R
import com.cubescrambler.app.data.AppSettings
import kotlin.math.abs
import kotlinx.coroutines.launch

/** Test tags exposed by the Algorithms screen and its subcomponents. */
object AlgorithmsTestTags {
  const val TAB_OLL: String = "algorithms_tab_oll"
  const val TAB_PLL: String = "algorithms_tab_pll"
  const val PAGER: String = "algorithms_pager"

  fun tabTag(tab: AlgorithmTab): String =
    when (tab) {
      AlgorithmTab.OLL -> TAB_OLL
      AlgorithmTab.PLL -> TAB_PLL
    }

  fun sectionHeaderTag(sectionId: AlgorithmSectionId): String =
    "algorithms_section_header_${sectionId.key}"

  fun sectionContentTag(sectionId: AlgorithmSectionId): String =
    "algorithms_section_content_${sectionId.key}"

  fun caseRowTag(caseId: String): String = "algorithms_case_row_$caseId"

  fun caseDiagramTag(caseId: String): String = "algorithms_case_diagram_$caseId"
}

private val MAX_PAGE_WIDTH = 640.dp
private val PAGE_HORIZONTAL_PADDING = 16.dp
private val PAGE_VERTICAL_PADDING = 12.dp
private val CARD_SHAPE = RoundedCornerShape(16.dp)
private val ROW_HORIZONTAL_PADDING = 16.dp
private val ROW_VERTICAL_PADDING = 12.dp
private val ROW_DIAGRAM_GAP = 16.dp
private val STACKED_DIAGRAM_GAP = 10.dp
private const val TEXT_MEASURER_CACHE_SIZE = 32
private const val BASE_NOTATION_FONT_SIZE_SP = 15f

/** Stateful Algorithms destination wired to [AlgorithmsViewModel]. */
@Composable
fun AlgorithmsScreen(
  viewModel: AlgorithmsViewModel,
  isDarkTheme: Boolean,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  AlgorithmsScreenContent(
    uiState = uiState,
    isDarkTheme = isDarkTheme,
    onToggleSection = viewModel::toggleSection,
    modifier = modifier,
  )
}

/** Stateless Algorithms screen with swipeable 2-Look OLL and PLL tabs. */
@Composable
fun AlgorithmsScreenContent(
  uiState: AlgorithmsUiState,
  isDarkTheme: Boolean,
  onToggleSection: (AlgorithmSectionId) -> Unit,
  modifier: Modifier = Modifier,
) {
  val pagerState =
    rememberPagerState(
      initialPage = 0,
      pageCount = { AlgorithmTab.entries.size },
    )

  if (!uiState.isLoaded) {
    Box(modifier = modifier.fillMaxSize())
    return
  }

  val coroutineScope = rememberCoroutineScope()

  Column(modifier = modifier.fillMaxSize()) {
    PrimaryTabRow(
      selectedTabIndex = pagerState.currentPage,
      indicator = {
        TabRowDefaults.PrimaryIndicator(
          modifier = Modifier.pagerTabIndicatorOffset(this, pagerState),
          width = Dp.Unspecified,
        )
      },
    ) {
      AlgorithmTab.entries.forEachIndexed { index, tab ->
        val selected = pagerState.currentPage == index
        Tab(
          selected = selected,
          onClick = {
            coroutineScope.launch { pagerState.animateScrollToPage(index) }
          },
          text = { Text(text = stringResource(tab.labelRes)) },
          modifier = Modifier.testTag(AlgorithmsTestTags.tabTag(tab)),
        )
      }
    }

    HorizontalPager(
      state = pagerState,
      modifier = Modifier.weight(1f).fillMaxWidth().testTag(AlgorithmsTestTags.PAGER),
      verticalAlignment = Alignment.Top,
    ) { pageIndex ->
      val tab = AlgorithmTab.entries[pageIndex]
      val sections = remember(tab) { AlgorithmsCatalog.sectionsFor(tab) }
      AlgorithmsTabPage(
        sections = sections,
        uiState = uiState,
        isDarkTheme = isDarkTheme,
        onToggleSection = onToggleSection,
      )
    }
  }
}

private fun Modifier.pagerTabIndicatorOffset(
  tabIndicatorScope: TabIndicatorScope,
  pagerState: PagerState,
): Modifier =
  with(tabIndicatorScope) {
    tabIndicatorLayout { measurable, constraints, tabPositions ->
      if (tabPositions.isEmpty()) {
        layout(0, 0) {}
      } else {
        val currentIndex = pagerState.currentPage.coerceIn(0, tabPositions.lastIndex)
        val offsetFraction = pagerState.currentPageOffsetFraction
        val targetIndex =
          when {
            offsetFraction > 0f -> (currentIndex + 1).coerceAtMost(tabPositions.lastIndex)
            offsetFraction < 0f -> (currentIndex - 1).coerceAtLeast(0)
            else -> currentIndex
          }
        val fraction = abs(offsetFraction).coerceIn(0f, 1f)
        val currentTab = tabPositions[currentIndex]
        val targetTab = tabPositions[targetIndex]
        val indicatorWidth = lerp(currentTab.contentWidth, targetTab.contentWidth, fraction)
        val currentOffset = currentTab.left + (currentTab.width - currentTab.contentWidth) / 2
        val targetOffset = targetTab.left + (targetTab.width - targetTab.contentWidth) / 2
        val indicatorOffset = lerp(currentOffset, targetOffset, fraction)
        val widthPx = indicatorWidth.roundToPx().coerceAtLeast(0)
        val placeable =
          measurable.measure(
            constraints.copy(
              minWidth = widthPx,
              maxWidth = widthPx,
            ),
          )
        layout(constraints.maxWidth, constraints.maxHeight) {
          placeable.placeRelative(
            x = indicatorOffset.roundToPx(),
            y = constraints.maxHeight - placeable.height,
          )
        }
      }
    }
  }

@Composable
private fun AlgorithmsTabPage(
  sections: List<AlgorithmSection>,
  uiState: AlgorithmsUiState,
  isDarkTheme: Boolean,
  onToggleSection: (AlgorithmSectionId) -> Unit,
) {
  val density = LocalDensity.current
  val textMeasurer = rememberTextMeasurer(cacheSize = TEXT_MEASURER_CACHE_SIZE)

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val rowInnerWidthPx =
      with(density) {
        val pageWidthPx = constraints.maxWidth.coerceAtMost(MAX_PAGE_WIDTH.roundToPx())
        // OutlinedCard's border paints over the card bounds without shrinking child constraints.
        val horizontalInsetPx =
          (PAGE_HORIZONTAL_PADDING.roundToPx() + ROW_HORIZONTAL_PADDING.roundToPx()) * 2
        (pageWidthPx - horizontalInsetPx).coerceAtLeast(0)
      }

    Box(
      modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier.widthIn(max = MAX_PAGE_WIDTH)
            .fillMaxWidth()
            .padding(horizontal = PAGE_HORIZONTAL_PADDING, vertical = PAGE_VERTICAL_PADDING),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        for (section in sections) {
          AlgorithmSectionCard(
            section = section,
            isCollapsed = uiState.isCollapsed(section.id),
            cubeScale = uiState.cubeScale,
            textScale = uiState.textScale,
            isDarkTheme = isDarkTheme,
            rowInnerWidthPx = rowInnerWidthPx,
            textMeasurer = textMeasurer,
            onToggle = { onToggleSection(section.id) },
          )
        }
      }
    }
  }
}

@Composable
private fun AlgorithmSectionCard(
  section: AlgorithmSection,
  isCollapsed: Boolean,
  cubeScale: Int,
  textScale: Int,
  isDarkTheme: Boolean,
  rowInnerWidthPx: Int,
  textMeasurer: TextMeasurer,
  onToggle: () -> Unit,
) {
  val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  val collapsedRotation = if (isRtl) 90f else -90f
  val chevronRotation by
    animateFloatAsState(
      targetValue = if (isCollapsed) collapsedRotation else 0f,
      label = "algorithm_section_chevron",
    )
  val headerBackground =
    if (isDarkTheme) {
      MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
      MaterialTheme.colorScheme.surfaceContainer
    }
  val stateText =
    stringResource(
      if (isCollapsed) R.string.algorithms_state_collapsed else R.string.algorithms_state_expanded,
    )

  OutlinedCard(
    modifier = Modifier.fillMaxWidth(),
    shape = CARD_SHAPE,
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(headerBackground)
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics { stateDescription = stateText }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(AlgorithmsTestTags.sectionHeaderTag(section.id)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = stringResource(section.id.titleRes),
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        Icon(
          imageVector = Icons.Rounded.KeyboardArrowDown,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = chevronRotation },
        )
      }

      AnimatedVisibility(visible = !isCollapsed) {
        Column(
          modifier =
            Modifier.fillMaxWidth().testTag(AlgorithmsTestTags.sectionContentTag(section.id)),
        ) {
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          section.cases.forEachIndexed { index, algorithmCase ->
            val stripeBackground = if (index % 2 == 1) headerBackground else Color.Transparent
            AlgorithmCaseRow(
              algorithmCase = algorithmCase,
              cubeScale = cubeScale,
              textScale = textScale,
              isDarkTheme = isDarkTheme,
              backgroundColor = stripeBackground,
              rowInnerWidthPx = rowInnerWidthPx,
              textMeasurer = textMeasurer,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun AlgorithmCaseRow(
  algorithmCase: AlgorithmCase,
  cubeScale: Int,
  textScale: Int,
  isDarkTheme: Boolean,
  backgroundColor: Color,
  rowInnerWidthPx: Int,
  textMeasurer: TextMeasurer,
) {
  val textScaleFactor = textScale.coerceIn(AppSettings.MIN_SCALE, AppSettings.MAX_SCALE) / 100f
  val fontSize = (BASE_NOTATION_FONT_SIZE_SP * textScaleFactor).sp
  val chunkTextStyle =
    TextStyle(
      fontFamily = FontFamily.Monospace,
      fontWeight = FontWeight.SemiBold,
      fontSize = fontSize,
      lineHeight = fontSize * 1.3f,
      color = MaterialTheme.colorScheme.onSurface,
    )
  val chunkGap = (12.dp * textScaleFactor).coerceIn(8.dp, 20.dp)
  val cubeSize = algorithmDiagramSize(cubeScale)
  val diagramDescription = stringResource(algorithmCase.nameRes)

  val density = LocalDensity.current
  val widestChunkWidthPx =
    remember(algorithmCase.chunks, chunkTextStyle, textMeasurer, density) {
      algorithmCase.chunks.maxOfOrNull { chunk ->
        textMeasurer
          .measure(
            text = chunk,
            style = chunkTextStyle,
            maxLines = 1,
            softWrap = false,
            layoutDirection = LayoutDirection.Ltr,
          )
          .size
          .width
      } ?: 0
    }
  val sideBySideWidthPx =
    rowInnerWidthPx - with(density) { cubeSize.roundToPx() + ROW_DIAGRAM_GAP.roundToPx() }
  val shouldStack = widestChunkWidthPx > sideBySideWidthPx
  val rowModifier =
    Modifier.fillMaxWidth()
      .background(backgroundColor)
      .padding(horizontal = ROW_HORIZONTAL_PADDING, vertical = ROW_VERTICAL_PADDING)
      .testTag(AlgorithmsTestTags.caseRowTag(algorithmCase.id))

  if (shouldStack) {
    val maxDiagramSize = with(density) { rowInnerWidthPx.toDp() }
    Column(
      modifier = rowModifier,
      verticalArrangement = Arrangement.spacedBy(STACKED_DIAGRAM_GAP),
      horizontalAlignment = Alignment.Start,
    ) {
      Image(
        painter = painterResource(algorithmCase.drawableRes),
        contentDescription = diagramDescription,
        modifier =
          Modifier.size(cubeSize.coerceAtMost(maxDiagramSize))
            .testTag(AlgorithmsTestTags.caseDiagramTag(algorithmCase.id)),
      )
      TriggerChunksFlow(
        algorithmCase = algorithmCase,
        textStyle = chunkTextStyle,
        chunkGap = chunkGap,
        modifier = Modifier.fillMaxWidth(),
      )
    }
  } else {
    Row(
      modifier = rowModifier,
      horizontalArrangement = Arrangement.spacedBy(ROW_DIAGRAM_GAP),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Image(
        painter = painterResource(algorithmCase.drawableRes),
        contentDescription = diagramDescription,
        modifier =
          Modifier.size(cubeSize).testTag(AlgorithmsTestTags.caseDiagramTag(algorithmCase.id)),
      )
      TriggerChunksFlow(
        algorithmCase = algorithmCase,
        textStyle = chunkTextStyle,
        chunkGap = chunkGap,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

internal val BASE_DIAGRAM_SIZE: Dp = 60.dp

internal fun algorithmDiagramSize(cubeScale: Int): Dp =
  BASE_DIAGRAM_SIZE * (cubeScale.coerceIn(AppSettings.MIN_SCALE, AppSettings.MAX_SCALE) / 100f)

@Composable
private fun TriggerChunksFlow(
  algorithmCase: AlgorithmCase,
  textStyle: TextStyle,
  chunkGap: Dp,
  modifier: Modifier = Modifier,
) {
  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    FlowRow(
      modifier =
        modifier.clearAndSetSemantics {
          text = AnnotatedString(algorithmCase.notation)
        },
      horizontalArrangement = Arrangement.spacedBy(chunkGap),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      for (chunk in algorithmCase.chunks) {
        Text(
          text = chunk,
          style = textStyle,
        )
      }
    }
  }
}
