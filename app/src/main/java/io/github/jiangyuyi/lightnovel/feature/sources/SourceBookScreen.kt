package io.github.jiangyuyi.lightnovel.feature.sources

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.jiangyuyi.lightnovel.core.source.ChapterKey
import io.github.jiangyuyi.lightnovel.core.source.ChapterSummary
import io.github.jiangyuyi.lightnovel.core.source.CommentSort
import io.github.jiangyuyi.lightnovel.core.source.NovelKey
import io.github.jiangyuyi.lightnovel.core.offline.OfflineDownloadStatus
import io.github.jiangyuyi.lightnovel.core.offline.OfflineBookRecord
import io.github.jiangyuyi.lightnovel.core.offline.OfflineChapterStatus
import io.github.jiangyuyi.lightnovel.core.ui.EmptyPane
import io.github.jiangyuyi.lightnovel.core.ui.ErrorPane
import io.github.jiangyuyi.lightnovel.core.ui.LoadingPane
import io.github.jiangyuyi.lightnovel.core.ui.NovelCover
import io.github.jiangyuyi.lightnovel.core.ui.RefreshableLazyColumn

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SourceBookScreen(
    viewModel: SourceBookViewModel,
    onBack: () -> Unit,
    onBook: (NovelKey) -> Unit,
    onRead: (ChapterKey) -> Unit,
    onAccounts: () -> Unit,
    onTag: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var unlockTarget by remember { mutableStateOf<ChapterSummary?>(null) }
    var selectedTab by remember { mutableStateOf(0) }
    var draft by remember { mutableStateOf("") }
    var ratingStars by remember { mutableStateOf(0) }
    var mentionUids by remember { mutableStateOf(emptyList<Long>()) }
    var replyTo by remember { mutableStateOf<io.github.jiangyuyi.lightnovel.core.source.SourceComment?>(null) }
    LaunchedEffect(Unit) { viewModel.loadCommentEmojis() }

    RefreshableLazyColumn(
        isRefreshing = state.refreshing,
        onRefresh = { viewModel.load(true) },
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        onLoadMore = { if (selectedTab == 1) viewModel.loadMoreComments() },
    ) {
        item {
            TopAppBar(
                title = {
                    Text(
                        state.detail?.novel?.title ?: "书籍详情",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        }
        if (state.refreshing) {
            item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        }

        when {
            state.loading -> item { LoadingPane() }
            state.error != null && state.detail == null -> item {
                ErrorPane(state.error!!, onRetry = { viewModel.load(true) })
            }
            state.detail == null -> item { EmptyPane("书籍不存在或暂不可见") }
            else -> {
                val detail = checkNotNull(state.detail)
                val novel = detail.novel
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            NovelCover(
                                url = novel.coverUrl,
                                title = novel.title,
                                modifier = Modifier.size(width = 104.dp, height = 146.dp),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                state.source?.displayName?.let { sourceName ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        shape = RoundedCornerShape(6.dp),
                                    ) {
                                        Text(
                                            sourceName,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                Text(
                                    novel.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    novel.authors.joinToString(" / ").ifBlank { "作者未知" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val counts = listOfNotNull(
                                    novel.volumeCount.takeIf { it > 0 }?.let { "$it 卷" },
                                    novel.chapterCount.takeIf { it > 0 }?.let { "$it 章" },
                                ).joinToString(" · ")
                                if (counts.isNotBlank()) {
                                    Text(
                                        counts,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = { viewModel.startReading(onRead) },
                            enabled = (state.readingProgress != null || state.volumes.isNotEmpty()) &&
                                !state.startingReader,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            if (state.startingReader) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Text(
                                    if (state.readingProgress == null) "开始阅读" else "继续阅读",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        val offline = state.offlineRecord
                        val downloadActive = offline?.status == OfflineDownloadStatus.QUEUED ||
                            offline?.status == OfflineDownloadStatus.DOWNLOADING
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (state.shelfSupported) {
                                OutlinedButton(
                                    onClick = { viewModel.toggleShelf(onAccounts) },
                                    enabled = !state.shelfLoading,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                ) {
                                    if (state.shelfLoading) {
                                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text(
                                            if (state.inRemoteShelf == true) "移出书架" else "加入书架",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = viewModel::downloadBook,
                                enabled = !downloadActive && !state.bookDownloaded,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    when {
                                        state.bookDownloaded -> "全书已下载"
                                        offline?.status == OfflineDownloadStatus.QUEUED ->
                                            if (offline?.error != null) "等待重试" else "等待下载"
                                        offline?.status == OfflineDownloadStatus.DOWNLOADING ->
                                            "下载中 ${offline.completedChapters}/${offline.totalChapters}"
                                        offline?.status == OfflineDownloadStatus.FAILED -> "重试下载"
                                        offline != null -> "继续下载全书"
                                        else -> "下载全书"
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        if (downloadActive && offline != null && offline.totalChapters > 0) {
                            LinearProgressIndicator(
                                progress = {
                                    offline.completedChapters.toFloat() / offline.totalChapters
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        state.shelfError?.let { message ->
                            Text(
                                message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        offline?.error?.let { message ->
                            Text(
                                message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
                item(key = "detail-tabs") {
                    TabRow(selectedTabIndex = selectedTab, modifier = Modifier.padding(horizontal = 12.dp)) {
                        listOf("简介", "评论", "章节").forEachIndexed { index, label ->
                            Tab(selected = selectedTab == index, onClick = { selectedTab = index }, text = { Text(label) })
                        }
                    }
                }
                if (selectedTab == 0) {
                if (novel.tags.isNotEmpty()) {
                    item {
                        FlowRow(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            novel.tags.forEach { tag ->
                                AssistChip(onClick = { onTag(tag) }, label = { Text(tag) })
                            }
                        }
                    }
                }
                item {
                    SourceSection("简介") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(novel.synopsis.ifBlank { "暂无简介" })
                            WorkScore(score = novel.score)
                        }
                    }
                }
                if (detail.alternateVersions.isNotEmpty()) {
                    item {
                        SourceSection("同书其他版本") {
                            detail.alternateVersions.forEach { version ->
                                Text(
                                    version.title,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxWidth().clickable { onBook(version.key) }.padding(vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
                } else if (selectedTab == 1 && state.commentsSupported) {
                    item(key = "comments-header") {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("作品评论", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                CommentSort.entries.forEach { sort ->
                                    FilterChip(selected = state.commentSort == sort, onClick = { viewModel.selectCommentSort(sort) }, label = { Text(sort.label) })
                                }
                            }
                            if (replyTo == null) {
                                CommentComposer(
                                    viewModel = viewModel,
                                    state = state,
                                    draft = draft,
                                    onDraftChange = { draft = it },
                                    mentionUids = mentionUids,
                                    onMentionUidsChange = { mentionUids = it },
                                    replyTo = null,
                                    onCancelReply = { replyTo = null },
                                    onLoginRequired = onAccounts,
                                    onPublished = {
                                        draft = ""
                                        mentionUids = emptyList()
                                    },
                                )
                            }
                            RatingCommitRow(
                                value = ratingStars,
                                onValueChange = { ratingStars = it },
                                enabled = !state.publishingComment,
                                onConfirm = {
                                    viewModel.rateNovel(
                                        ratingStars,
                                        onLoginRequired = onAccounts,
                                        onRated = { ratingStars = 0 },
                                    )
                                },
                            )
                            when {
                                state.commentsLoading && state.comments.isEmpty() -> Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                                }
                                state.commentError != null -> {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text(state.commentError!!, Modifier.weight(1f), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                        TextButton(onClick = viewModel::loadCommentsForScreen) { Text("重试") }
                                    }
                                }
                                state.comments.isEmpty() -> Text("暂时没有评论", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                else -> {
                                    state.comments.forEach { comment ->
                                        SourceCommentCard(
                                            comment = comment,
                                            emojis = state.commentEmojis,
                                            onLike = { viewModel.toggleCommentLike(comment, onAccounts) },
                                            onReply = { replyTo = comment },
                                        )
                                        if (replyTo?.id == comment.id) {
                                            CommentComposer(
                                                viewModel = viewModel,
                                                state = state,
                                                draft = draft,
                                                onDraftChange = { draft = it },
                                                mentionUids = mentionUids,
                                                onMentionUidsChange = { mentionUids = it },
                                                replyTo = replyTo,
                                                onCancelReply = { replyTo = null },
                                                onLoginRequired = onAccounts,
                                                onPublished = {
                                                    draft = ""
                                                    mentionUids = emptyList()
                                                    replyTo = null
                                                },
                                            )
                                        }
                                    }
                                    if (state.commentsHasMore || state.commentsLoadingMore) {
                                        TextButton(onClick = viewModel::loadMoreComments, enabled = !state.commentsLoadingMore, modifier = Modifier.fillMaxWidth()) {
                                            if (state.commentsLoadingMore) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text("加载更多评论")
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else if (selectedTab == 1) {
                    item { EmptyPane("该来源暂不支持评论") }
                } else if (selectedTab == 2) {
                item {
                    Text(
                        "分卷与章节",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                state.directoryError?.let { message ->
                    item { ErrorPane(message, onRetry = { viewModel.load(true) }) }
                }
                if (state.visibleVolumes.isEmpty() && state.directoryError == null) {
                    item { EmptyPane("暂无目录") }
                } else {
                    items(state.visibleVolumes, key = { "${it.key.sourceId}:${it.key.remoteId}" }) { volume ->
                        SourceVolumeCard(
                            title = volume.title,
                            chapterCount = volume.chapterCount,
                            expanded = state.expandedVolumeKey == volume.key,
                            chapters = state.visibleChapters(volume.key),
                            onToggle = { viewModel.toggleVolume(volume.key) },
                            onDownload = { viewModel.downloadVolume(volume.key) },
                            downloadEnabled = state.offlineRecord?.status != OfflineDownloadStatus.QUEUED &&
                                state.offlineRecord?.status != OfflineDownloadStatus.DOWNLOADING &&
                                !state.volumeDownloaded(volume),
                            downloaded = state.volumeDownloaded(volume),
                            offlineRecord = state.offlineRecord,
                            onLoadMore = { viewModel.loadMoreChapters(volume.key) },
                            onRead = onRead,
                            onUnlock = { chapter -> unlockTarget = chapter },
                        )
                    }
                }
                }
            }
        }
    }

    unlockTarget?.let { chapter ->
        val price = chapter.coinPrice?.let { "$it 轻币" } ?: "以站点显示为准"
        AlertDialog(
            onDismissRequest = { if (state.unlockingChapterKey == null) unlockTarget = null },
            title = { Text("解锁章节") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(chapter.title, fontWeight = FontWeight.SemiBold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Text("官方价格：$price", modifier = Modifier.padding(start = 6.dp))
                    }
                    state.unlockError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Text(
                        if (state.unlockSupported) "将使用轻之国度账户的轻币完成购买，扣费由站点处理。请确认价格后再继续。"
                        else "当前来源未提供官方解锁接口，请前往来源站点完成购买。",
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = state.unlockSupported && state.unlockingChapterKey == null,
                    onClick = {
                        viewModel.unlockChapter(
                            chapter = chapter,
                            onLoginRequired = onAccounts,
                            onUnlocked = {
                                unlockTarget = null
                                onRead(chapter.key)
                            },
                        )
                    },
                ) {
                    if (state.unlockingChapterKey != null) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Text("确认支付并解锁")
                }
            },
            dismissButton = {
                TextButton(enabled = state.unlockingChapterKey == null, onClick = { unlockTarget = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun SourceVolumeCard(
    title: String,
    chapterCount: Int,
    expanded: Boolean,
    chapters: VolumeChaptersState?,
    onToggle: () -> Unit,
    onDownload: () -> Unit,
    downloadEnabled: Boolean,
    downloaded: Boolean,
    offlineRecord: OfflineBookRecord?,
    onLoadMore: () -> Unit,
    onRead: (ChapterKey) -> Unit,
    onUnlock: (ChapterSummary) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        ),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Filled.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = if (expanded) "收起" else "展开",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "$chapterCount 章",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = onDownload,
                    enabled = downloadEnabled,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        if (downloaded) "本卷已下载" else "下载本卷",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
            if (expanded) {
                chapters?.items.orEmpty().forEach { chapter ->
                    val status = offlineRecord?.chapterStatus(chapter) ?: OfflineChapterStatus.NOT_DOWNLOADED
                    val locallyAvailable = status == OfflineChapterStatus.DOWNLOADED
                    val requiresUnlock = chapter.locked && !locallyAvailable &&
                        chapter.key.remoteId !in offlineRecord?.unlockedChapterIds.orEmpty()
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clickable { if (requiresUnlock) onUnlock(chapter) else onRead(chapter.key) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (requiresUnlock) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "已锁定",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                        Text(
                            chapter.title,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (requiresUnlock) {
                            Text(
                                chapter.coinPrice?.let { "$it 轻币" } ?: "锁定",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        } else {
                            Text(
                                status.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (locallyAvailable) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                },
                            )
                        }
                    }
                }
                if (chapters?.loading == true) {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    }
                }
                chapters?.error?.let { message ->
                    Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        IconButton(onClick = onLoadMore) {
                            Icon(Icons.Filled.Refresh, contentDescription = "重试")
                        }
                    }
                }
                if (chapters?.hasMore == true && !chapters.loading) {
                    TextButton(onClick = onLoadMore, modifier = Modifier.fillMaxWidth()) { Text("加载更多") }
                }
                if (chapters != null && chapters.items.isEmpty() && !chapters.loading && chapters.error == null) {
                    EmptyPane("本卷暂无章节")
                }
            }
        }
    }
}

@Composable
private fun SourceSection(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        content()
    }
}
