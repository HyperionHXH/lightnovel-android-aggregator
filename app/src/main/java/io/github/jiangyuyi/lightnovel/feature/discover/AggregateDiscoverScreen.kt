package io.github.jiangyuyi.lightnovel.feature.discover

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.jiangyuyi.lightnovel.core.source.DiscoverFeed
import io.github.jiangyuyi.lightnovel.core.source.NovelKey
import io.github.jiangyuyi.lightnovel.core.source.SourceErrorKind
import io.github.jiangyuyi.lightnovel.core.ui.EmptyPane
import io.github.jiangyuyi.lightnovel.core.ui.RefreshableLazyColumn
import io.github.jiangyuyi.lightnovel.core.ui.SourceNovelCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AggregateDiscoverScreen(
    viewModel: AggregateDiscoverViewModel,
    onBook: (NovelKey) -> Unit,
    onAccounts: () -> Unit,
    onSearch: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val activeSource = state.sources.singleOrNull()
    val results = activeSource?.items.orEmpty()
    val allLoaded = state.sources.isNotEmpty() && state.sources.all { it.loaded }

    RefreshableLazyColumn(
        isRefreshing = state.sources.any { it.loading || it.refreshing },
        onRefresh = viewModel::refresh,
        onLoadMore = viewModel::loadMore,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TopAppBar(
                    title = { Text("发现") },
                    actions = {
                        IconButton(onClick = onSearch) {
                            Icon(Icons.Filled.Search, contentDescription = "搜索")
                        }
                    },
                )
                if (state.sourceOptions.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                state.sourceOptions.forEach { source ->
                                    val selected = state.selectedSourceId == source.descriptor.id
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { viewModel.selectSource(source.descriptor.id) },
                                        color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0f),
                                        shadowElevation = if (selected) 1.dp else 0.dp,
                                        shape = RoundedCornerShape(8.dp),
                                    ) {
                                        Text(
                                            text = source.descriptor.displayName,
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                        if (results.isNotEmpty()) {
                            Text(
                                "${results.size} 本",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (state.feeds.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(state.feeds, key = { it.name }) { feed ->
                            FilterChip(
                                selected = state.selectedFeed == feed,
                                onClick = { viewModel.selectFeed(feed) },
                                label = { Text(feed.label) },
                            )
                        }
                    }
                }
            }
        }

        state.sources.forEach { source ->
            if (source.errorMessage != null) {
                item(key = "error-${source.descriptor.id}") {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                source.errorMessage,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                            if (source.errorKind == SourceErrorKind.AUTHENTICATION) {
                                TextButton(onClick = onAccounts) { Text("前往登录") }
                            }
                        }
                    }
                }
            }
        }

        when {
            state.sourceOptions.isEmpty() -> item { EmptyPane("没有可用的在线来源") }
            state.selectedFeed == null -> item { EmptyPane("当前来源没有可用榜单") }
            allLoaded && results.isEmpty() && state.sources.none { it.errorMessage != null } -> {
                item { EmptyPane("此榜单暂时没有可显示的作品") }
            }
            else -> items(
                items = results,
                key = { novel -> "${novel.key.sourceId}:${novel.key.remoteId}" },
            ) { novel ->
                SourceNovelCard(
                    novel = novel,
                    sourceName = activeSource?.descriptor?.displayName.orEmpty(),
                    onClick = { onBook(novel.key) },
                    modifier = Modifier.padding(horizontal = 14.dp),
                    metadataLoading = novel.key in activeSource?.pendingMetadata.orEmpty(),
                )
            }
        }

        activeSource?.takeIf { it.hasMore || it.loadingMore }?.let { source ->
            item(key = "load-more-${source.descriptor.id}") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (source.loadingMore) {
                        CircularProgressIndicator(modifier = Modifier.padding(end = 8.dp).size(18.dp), strokeWidth = 2.dp)
                        Text("正在加载更多", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        TextButton(onClick = viewModel::loadMore) { Text("加载更多") }
                    }
                }
            }
        }
        activeSource?.takeIf { it.loaded && !it.hasMore && !it.loading && it.items.isNotEmpty() }?.let { source ->
            item(key = "end-${source.descriptor.id}") {
                val fixedSnapshot = state.selectedFeed in setOf(
                    DiscoverFeed.DAILY_RANK,
                    DiscoverFeed.WEEKLY_RANK,
                    DiscoverFeed.NEWEST,
                )
                Text(
                    if (fixedSnapshot) "官网固定榜单已全部加载，共 ${source.items.size} 本"
                    else "已加载完官网内容，共 ${source.items.size} 本",
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
