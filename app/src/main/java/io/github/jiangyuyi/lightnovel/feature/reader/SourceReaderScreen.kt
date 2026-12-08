package io.github.jiangyuyi.lightnovel.feature.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.SubcomposeAsyncImage
import io.github.jiangyuyi.lightnovel.core.model.ReaderFont
import io.github.jiangyuyi.lightnovel.core.model.ReaderImageScale
import io.github.jiangyuyi.lightnovel.core.model.ReaderPreferences
import io.github.jiangyuyi.lightnovel.core.model.ReaderTheme
import io.github.jiangyuyi.lightnovel.core.reader.UserFontRepository
import io.github.jiangyuyi.lightnovel.core.reader.fontLabel
import io.github.jiangyuyi.lightnovel.core.reader.fontFamily
import io.github.jiangyuyi.lightnovel.core.ui.EmptyPane
import io.github.jiangyuyi.lightnovel.core.ui.ErrorPane
import io.github.jiangyuyi.lightnovel.core.ui.ReaderImagePreview
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourceReaderScreen(
    viewModel: SourceReaderViewModel,
    onBack: () -> Unit,
    onCatalog: () -> Unit,
    onFontPicker: () -> Unit = {},
    userFonts: UserFontRepository? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = state.preferences.sourceReaderColors()
    val safeTopPadding = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
    val chapter = state.chapter
    val installedUserFontIds by (userFonts?.installed ?: flowOf(emptySet()))
        .collectAsStateWithLifecycle(initialValue = emptySet())
    var customFontFamily by remember(state.preferences.customFontId) { mutableStateOf<FontFamily?>(null) }
    LaunchedEffect(state.preferences.customFontId, installedUserFontIds) {
        customFontFamily = if (state.preferences.customFontId in installedUserFontIds) {
            userFonts?.load(state.preferences.customFontId)
        } else {
            null
        }
    }
    val blocks = remember(chapter) {
        chapter?.let {
            buildList {
                add(ReaderBlock.Heading(it.chapter.title))
                addAll(ReaderContentParser.parse(it.bodyHtml, it.bodyText))
            }
        }.orEmpty()
    }
    val listState = rememberLazyListState()
    val scrollBoundaryOffset = if (chapter?.previousChapterKey != null) 1 else 0
    val progressBlockCount = (blocks.size - 1).coerceAtLeast(1)
    val listScope = rememberCoroutineScope()
    var menuVisible by remember { mutableStateOf(false) }
    var scrollScrubValue by remember(chapter?.chapter?.key) { mutableFloatStateOf(0f) }
    var scrollScrubbing by remember { mutableStateOf(false) }
    val menuProgress = remember(state.restoredBlock, progressBlockCount) {
        "已阅读 ${((state.restoredBlock.toFloat() / progressBlockCount) * 100).roundToInt().coerceIn(0, 100)}%"
    }
    val volumePagingEnabled = readerVolumePagingEnabled(
        preferenceEnabled = state.preferences.volumeKeys,
        menuVisible = menuVisible,
        settingsVisible = state.settingsVisible,
        textSettingsVisible = state.textSettingsVisible,
    )

    ImmersiveReaderEffect(
        darkBackground = state.preferences.theme == ReaderTheme.DARK,
        barColor = colors.background,
    )
    ReaderKeepScreenOnEffect(state.preferences.keepScreenOn)
    ReaderOrientationEffect(state.preferences.orientation)
    if (state.preferences.mode == io.github.jiangyuyi.lightnovel.core.model.ReaderMode.SCROLL) {
        ReaderVolumeKeyEffect(
            enabled = volumePagingEnabled,
            onPrevious = {
                listScope.launch {
                    val amount = (listState.layoutInfo.viewportEndOffset - listState.layoutInfo.viewportStartOffset)
                        .coerceAtLeast(1)
                    listState.animateScrollBy(-amount.toFloat())
                }
            },
            onNext = {
                listScope.launch {
                    val amount = (listState.layoutInfo.viewportEndOffset - listState.layoutInfo.viewportStartOffset)
                        .coerceAtLeast(1)
                    listState.animateScrollBy(amount.toFloat())
                }
            },
        )
    }

    LaunchedEffect(chapter?.chapter?.key, state.restoredBlock, blocks.size) {
        if (state.preferences.mode == io.github.jiangyuyi.lightnovel.core.model.ReaderMode.SCROLL && blocks.isNotEmpty()) {
            listState.scrollToItem((state.restoredBlock + scrollBoundaryOffset + 1).coerceIn(0, blocks.lastIndex + scrollBoundaryOffset))
        }
    }
    LaunchedEffect(chapter?.chapter?.key, blocks.size) {
        if (state.preferences.mode == io.github.jiangyuyi.lightnovel.core.model.ReaderMode.SCROLL && chapter != null && blocks.isNotEmpty()) {
            snapshotFlow { listState.firstVisibleItemIndex }
                .distinctUntilChanged()
                .collect { index ->
                    viewModel.saveProgress(
                        (index - scrollBoundaryOffset - 1).coerceAtLeast(0),
                        progressBlockCount,
                    )
                    if (!scrollScrubbing) {
                        val blockIndex = (index - scrollBoundaryOffset - 1).coerceIn(0, progressBlockCount)
                        scrollScrubValue = blockIndex.toFloat() / progressBlockCount.toFloat()
                    }
                }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize().background(colors.background),
    ) {
        when {
            state.error != null && chapter == null -> ErrorPane(state.error!!, onRetry = viewModel::retry)
            chapter == null && state.loading -> ReaderLoadingPane(
                background = colors.background,
                contentColor = colors.text,
            )
            chapter == null -> EmptyPane("章节不存在或暂不可见")
            else -> if (state.preferences.mode != io.github.jiangyuyi.lightnovel.core.model.ReaderMode.SCROLL) {
                SourcePagedReader(
                    blocks = blocks,
                    chapterTitle = chapter.chapter.title,
                    preferences = state.preferences,
                    colors = colors,
                    chapterFontFamily = state.chapterFontFamily,
                    customFontFamily = customFontFamily,
                    anchorBlock = state.restoredBlock + 1,
                    onPreviousChapter = viewModel::previous,
                    hasPreviousChapter = chapter.previousChapterKey != null,
                    hasNextChapter = chapter.nextChapterKey != null,
                    onNextChapter = viewModel::next,
                    onProgress = { index -> viewModel.saveProgress((index - 1).coerceAtLeast(0), progressBlockCount) },
                    onToggleControls = viewModel::toggleControls,
                    onCatalog = onCatalog,
                    onTextSettings = { viewModel.showTextSettings(true) },
                    controlsVisible = state.controlsVisible,
                    showProgressBar = state.preferences.showProgressBar,
                    volumePagingEnabled = volumePagingEnabled,
                    safeTopPadding = safeTopPadding,
                )
            } else LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = safeTopPadding)
                    .pointerInput(chapter.chapter.key) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = true)
                            val up = waitForUpOrCancellation()
                            if (up != null) {
                                val horizontal = down.position.x / size.width.toFloat().coerceAtLeast(1f)
                                val vertical = down.position.y / size.height.toFloat().coerceAtLeast(1f)
                                if (horizontal in 0.30f..0.70f && vertical in 0.25f..0.75f) {
                                    viewModel.toggleControls()
                                }
                            }
                        }
                    },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = state.preferences.horizontalPadding.dp,
                    end = state.preferences.horizontalPadding.dp,
                    top = 8.dp,
                    bottom = 18.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (chapter.previousChapterKey != null) {
                    item { SourceChapterBoundary("上一章", viewModel::previous, previous = true) }
                }
                itemsIndexed(blocks, key = { index, _ -> index }) { _, block ->
                    SourceReaderBlock(block, state.preferences, colors, state.chapterFontFamily, customFontFamily)
                }
                if (chapter.nextChapterKey != null) {
                    item { SourceChapterBoundary("下一章", viewModel::next, previous = false) }
                }
            }
        }

        if (state.loading && chapter != null) {
            LinearProgressIndicator(
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(top = safeTopPadding),
                color = colors.text,
                trackColor = colors.text.copy(alpha = 0.12f),
            )
        }

        if (state.error != null && chapter != null) {
            Text(
                text = state.error!!,
                color = colors.text,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .background(colors.background.copy(alpha = 0.96f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }

        if (state.controlsVisible && !state.loading && (state.error == null || chapter != null)) {
            Surface(
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                color = readerControlPanelColor(colors.background).copy(alpha = 0.97f),
                contentColor = colors.text,
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = colors.text)
                        }
                        Text(
                            chapter?.chapter?.title ?: "阅读",
                            modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        IconButton(onClick = { menuVisible = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "阅读菜单", tint = colors.text)
                        }
                    }
                    HorizontalDivider(color = colors.text.copy(alpha = 0.1f))
                }
            }
        }

        if (state.preferences.mode == io.github.jiangyuyi.lightnovel.core.model.ReaderMode.SCROLL &&
            state.controlsVisible && !state.loading && chapter != null
        ) {
            ReaderBottomBar(
                showProgressBar = state.preferences.showProgressBar,
                progressLabel = "${chapter.chapter.title} · 已读 ${(scrollScrubValue * 100).roundToInt().coerceIn(0, 100)}%",
                progressValue = scrollScrubValue,
                onProgressChange = {
                    scrollScrubbing = true
                    scrollScrubValue = it
                },
                onProgressChangeFinished = {
                    val targetBlock = (scrollScrubValue * progressBlockCount).roundToInt().coerceIn(0, progressBlockCount)
                    scrollScrubbing = false
                    listScope.launch {
                        val maxIndex = (blocks.lastIndex + scrollBoundaryOffset).coerceAtLeast(0)
                        listState.scrollToItem((targetBlock + scrollBoundaryOffset + 1).coerceIn(0, maxIndex))
                    }
                },
                hasPreviousChapter = chapter.previousChapterKey != null,
                hasNextChapter = chapter.nextChapterKey != null,
                onPreviousChapter = viewModel::previous,
                onNextChapter = viewModel::next,
                onCatalog = onCatalog,
                onTextSettings = { viewModel.showTextSettings(true) },
                background = colors.background,
                contentColor = colors.text,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    if (menuVisible) {
        ReaderMenuSheet(
            bookTitle = chapter?.novelTitle ?: "阅读",
            chapterTitle = chapter?.chapter?.title ?: "当前章节",
            mode = state.preferences.mode,
            progressText = menuProgress,
            showProgressBar = state.preferences.showProgressBar,
            background = colors.background,
            contentColor = colors.text,
            onDismiss = { menuVisible = false },
            onCatalog = null,
            onSettings = { viewModel.showSettings(true) },
            onTextSettings = null,
            onRetry = state.error?.let { viewModel::retry },
            onToggleProgressBar = {
                viewModel.updatePreferences { it.copy(showProgressBar = !it.showProgressBar) }
            },
        )
    }

    if (state.settingsVisible) {
        ReaderSettingsDialog(
            preferences = state.preferences,
            onChange = { updated -> viewModel.updatePreferences { updated } },
            onDismiss = { viewModel.showSettings(false) },
        )
    }

    if (state.textSettingsVisible) {
        ReaderTextSettingsDialog(
            preferences = state.preferences,
            currentFontLabel = state.preferences.fontLabel(),
            onChange = { updated -> viewModel.updatePreferences { updated } },
            onDismiss = { viewModel.showTextSettings(false) },
            sourceFontRequired = state.chapterFontFamily != null,
            onChooseFont = {
                viewModel.showTextSettings(false)
                onFontPicker()
            },
        )
    }
}

@Composable
internal fun SourcePagedReader(
    blocks: List<ReaderBlock>,
    chapterTitle: String,
    preferences: ReaderPreferences,
    colors: SourceReaderColors,
    chapterFontFamily: FontFamily?,
    customFontFamily: FontFamily?,
    anchorBlock: Int,
    onPreviousChapter: () -> Unit,
    hasPreviousChapter: Boolean,
    hasNextChapter: Boolean,
    onNextChapter: () -> Unit,
    onProgress: (Int) -> Unit,
    onToggleControls: () -> Unit,
    onCatalog: () -> Unit = {},
    onTextSettings: () -> Unit = {},
    controlsVisible: Boolean,
    showProgressBar: Boolean,
    volumePagingEnabled: Boolean,
    safeTopPadding: androidx.compose.ui.unit.Dp,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val textMeasurer = rememberTextMeasurer()
        val horizontalPadding = preferences.horizontalPadding.dp
        val pageWidth = with(density) { (maxWidth - horizontalPadding * 2).roundToPx().coerceAtLeast(1) }
        val pageHeight = with(density) {
            (
                maxHeight -
                    safeTopPadding -
                    28.dp
            ).roundToPx().coerceAtLeast(1)
        }
        val pages = remember(
            blocks,
            preferences.font,
            preferences.fontSize,
            preferences.lineHeight,
            preferences.horizontalPadding,
            chapterFontFamily,
            customFontFamily,
            pageWidth,
            pageHeight,
        ) {
            paginateReaderBlocks(
                blocks = blocks,
                textMeasurer = textMeasurer,
                paragraphStyle = preferences.sourceTextStyle(colors.text, chapterFontFamily, customFontFamily),
                headingStyle = preferences.sourceTextStyle(colors.text, chapterFontFamily, customFontFamily).copy(fontSize = (preferences.fontSize + 4).sp),
                density = density,
                pageWidthPx = pageWidth,
                pageHeightPx = pageHeight,
                spacingPx = with(density) { 14.dp.roundToPx() },
            )
        }
        val cardMode = preferences.mode == io.github.jiangyuyi.lightnovel.core.model.ReaderMode.CARD
        val pageOffset = if (!cardMode && hasPreviousChapter) 1 else 0
        val pageCount = pages.size.coerceAtLeast(1) + pageOffset + if (hasNextChapter) 1 else 0
        val pagerState = rememberPagerState(initialPage = pageOffset) { pageCount }
        val pagerScope = rememberCoroutineScope()
        var currentAnchor by remember(blocks) { mutableIntStateOf(anchorBlock) }
        var scrubValue by remember { mutableFloatStateOf(0f) }
        var scrubbing by remember { mutableStateOf(false) }
        var pagesRestored by remember(pages, pageOffset, cardMode) { mutableStateOf(false) }

        fun savePage(index: Int) {
            if (!scrubbing) {
                scrubValue = if (pages.size <= 1) 0f else index.coerceIn(0, pages.lastIndex).toFloat() / pages.lastIndex.toFloat()
            }
            pages.getOrNull(index)?.let {
                currentAnchor = it.firstBlockIndex
                onProgress(it.firstBlockIndex)
            }
        }

        LaunchedEffect(pages, pageOffset, cardMode) {
            val target = pages.indexOfFirst { currentAnchor in it.firstBlockIndex..it.lastBlockIndex }
                .takeIf { it >= 0 }
                ?: pages.indexOfLast { it.firstBlockIndex <= currentAnchor }.coerceAtLeast(0)
            val pagerTarget = target.coerceIn(0, pages.lastIndex.coerceAtLeast(0)) + pageOffset
            if (cardMode) pagerState.requestScrollToPage(pagerTarget)
            else pagerState.scrollToPage(pagerTarget)
            pagesRestored = true
        }
        if (cardMode) {
            LaunchedEffect(pagerState, pages) {
                snapshotFlow { pagerState.settledPage }.distinctUntilChanged().collect { savePage(it) }
            }
            LaunchedEffect(pagerState.currentPage, pages.size, hasNextChapter) {
                if (hasNextChapter && pagerState.currentPage == pages.size) onNextChapter()
            }
        } else if (pagesRestored) {
            ReaderPagerSettledEffect(pagerState, pages) { index ->
                when {
                    index < pageOffset && hasPreviousChapter -> onPreviousChapter()
                    index >= pageOffset + pages.size && hasNextChapter -> onNextChapter()
                    else -> savePage(index - pageOffset)
                }
            }
        }

        fun handleCardTap(x: Float, y: Float, width: Int, height: Int): ReaderTapAction {
            val action = readerTapAction(
                preferences.tapZone,
                x / width.toFloat().coerceAtLeast(1f),
                y / height.toFloat().coerceAtLeast(1f),
                preferences.tapInversion,
            )
            if (action == ReaderTapAction.CONTROLS) onToggleControls()
            return action
        }

        val pageContent: @Composable (Int) -> Unit = { pageIndex ->
            if (pageIndex < 0) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("正在进入上一章…", color = colors.text.copy(alpha = 0.72f))
                }
            } else if (pageIndex < pages.size) {
                Column(
                    Modifier.fillMaxSize().padding(horizontal = horizontalPadding),
                    verticalArrangement = if (pages[pageIndex].elements.size == 1 &&
                        pages[pageIndex].elements.firstOrNull() is ReaderPageElement.Illustration
                    ) Arrangement.Center else Arrangement.spacedBy(14.dp),
                ) {
                    pages[pageIndex].elements.forEach { element ->
                        when (element) {
                            is ReaderPageElement.Text -> Text(
                                element.text,
                                style = preferences.sourceTextStyle(colors.text, chapterFontFamily, customFontFamily).copy(
                                    fontSize = if (element.heading) (preferences.fontSize + 4).sp else preferences.fontSize.sp,
                                    fontWeight = if (element.heading) FontWeight.SemiBold else FontWeight.Normal,
                                    textIndent = TextIndent(firstLine = if (element.firstLineIndent) 2.em else 0.em),
                                ),
                            )
                            is ReaderPageElement.Illustration -> ReaderRemoteImage(
                                url = element.block.url,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp).height(with(density) { element.heightPx.toDp() }),
                                imageScale = preferences.imageScale,
                            )
                        }
                    }
                }
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("正在进入下一章…", color = colors.text.copy(alpha = 0.72f))
                }
            }
        }

        if (cardMode) {
            CardPageTurn(
                pagerState = pagerState,
                pageCount = pageCount,
                hasPreviousChapter = hasPreviousChapter,
                hasNextChapter = hasNextChapter,
                volumePagingEnabled = volumePagingEnabled,
                onPreviousChapter = onPreviousChapter,
                onNextChapter = onNextChapter,
                onTap = ::handleCardTap,
                pageContent = pageContent,
                pageBackground = colors.background,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = safeTopPadding + 8.dp, bottom = 12.dp),
            )
        } else {
            HorizontalPageTurn(
                pagerState = pagerState,
                tapZone = preferences.tapZone,
                tapInversion = preferences.tapInversion,
                volumePagingEnabled = volumePagingEnabled,
                onToggleControls = onToggleControls,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = safeTopPadding + 8.dp, bottom = 12.dp),
                pageContent = { pageIndex -> pageContent(pageIndex - pageOffset) },
            )
        }
        if (controlsVisible) {
            val visiblePage = (if (cardMode) pagerState.currentPage else pagerState.settledPage - pageOffset)
                .coerceIn(0, pages.lastIndex.coerceAtLeast(0))
            ReaderBottomBar(
                showProgressBar = showProgressBar,
                progressLabel = "$chapterTitle · 第 ${visiblePage + 1} / ${pages.size.coerceAtLeast(1)} 页",
                progressValue = scrubValue,
                onProgressChange = {
                    scrubbing = true
                    scrubValue = it
                },
                onProgressChangeFinished = {
                    val target = if (pages.size <= 1) 0 else (scrubValue * pages.lastIndex).roundToInt()
                    scrubbing = false
                    val pagerTarget = target.coerceIn(0, pages.lastIndex.coerceAtLeast(0)) + pageOffset
                    if (cardMode) pagerState.requestScrollToPage(pagerTarget)
                    else pagerScope.launch { pagerState.scrollToPage(pagerTarget) }
                },
                hasPreviousChapter = hasPreviousChapter,
                hasNextChapter = hasNextChapter,
                onPreviousChapter = onPreviousChapter,
                onNextChapter = onNextChapter,
                onCatalog = onCatalog,
                onTextSettings = onTextSettings,
                background = colors.background,
                contentColor = colors.text,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun SourceReaderBlock(
    block: ReaderBlock,
    preferences: ReaderPreferences,
    colors: SourceReaderColors,
    chapterFontFamily: FontFamily?,
    customFontFamily: FontFamily?,
) {
    when (block) {
        is ReaderBlock.Heading -> Text(
            block.text,
            color = colors.text,
            style = preferences.sourceTextStyle(colors.text, chapterFontFamily, customFontFamily).copy(
                fontSize = (preferences.fontSize + 4).sp,
                fontWeight = FontWeight.SemiBold,
            ),
        )

        is ReaderBlock.Paragraph -> Text(
            block.text,
            style = preferences.sourceTextStyle(colors.text, chapterFontFamily, customFontFamily).copy(
                textIndent = TextIndent(firstLine = if (block.firstLineIndent) 2.em else 0.em),
            ),
        )

        is ReaderBlock.Illustration -> {
            val ratio = block.width?.toFloat()?.div(block.height?.takeIf { it > 0 } ?: 1)
            var modifier = Modifier.fillMaxWidth()
            modifier = if (ratio != null && ratio.isFinite() && ratio > 0f) {
                modifier.aspectRatio(ratio)
            } else {
                modifier.heightIn(min = 180.dp, max = 520.dp)
            }
            ReaderRemoteImage(block.url, modifier, preferences.imageScale)
        }
    }
}

@Composable
private fun SourceChapterBoundary(label: String, onClick: () -> Unit, previous: Boolean) {
    androidx.compose.material3.TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
    ) {
        Text(if (previous) "‹  $label" else "$label  ›")
    }
}

@Composable
private fun ReaderRemoteImage(
    url: String,
    modifier: Modifier,
    imageScale: ReaderImageScale = ReaderImageScale.FIT,
) {
    ReaderImagePreview(url, modifier, imageScale, "插图", "图片加载失败")
}

internal data class SourceReaderColors(val background: Color, val text: Color)

private fun ReaderPreferences.sourceReaderColors(): SourceReaderColors = when (theme) {
    ReaderTheme.WHITE -> SourceReaderColors(Color(0xFFFFFBFF), Color(0xFF211A1C))
    ReaderTheme.SEPIA -> SourceReaderColors(Color(0xFFF7EED9), Color(0xFF3A3025))
    ReaderTheme.GREEN -> SourceReaderColors(Color(0xFFDDEBDD), Color(0xFF233128))
    ReaderTheme.DARK -> SourceReaderColors(Color(0xFF171416), Color(0xFFE8E0E2))
}

private fun ReaderPreferences.sourceTextStyle(
    color: Color,
    chapterFontFamily: FontFamily?,
    customFontFamily: FontFamily? = null,
) = TextStyle(
    color = color,
    fontFamily = chapterFontFamily ?: customFontFamily ?: font.fontFamily(),
    fontSize = fontSize.sp,
    lineHeight = (fontSize * lineHeight).sp,
)

private fun ReaderImageScale.contentScale(): ContentScale = when (this) {
    ReaderImageScale.FIT -> ContentScale.Fit
    ReaderImageScale.FILL -> ContentScale.FillBounds
    ReaderImageScale.FIT_WIDTH -> ContentScale.FillWidth
    ReaderImageScale.FIT_HEIGHT -> ContentScale.FillHeight
    ReaderImageScale.ORIGINAL -> ContentScale.Inside
    ReaderImageScale.SMART -> ContentScale.Crop
}
