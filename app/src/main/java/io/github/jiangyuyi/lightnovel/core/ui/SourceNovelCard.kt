package io.github.jiangyuyi.lightnovel.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.jiangyuyi.lightnovel.core.source.NovelSummary

@Composable
fun SourceNovelCard(
    novel: NovelSummary,
    sourceName: String,
    showUnreadChapterCount: Boolean = false,
    updateLabel: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    metadataLoading: Boolean = false,
) {
    Card(
        modifier = modifier.fillMaxWidth().heightIn(min = 132.dp)
            .then(
                if (metadataLoading) Modifier.semantics { contentDescription = "正在加载书籍信息" }
                else Modifier.clickable(onClick = onClick),
            ),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        ),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        if (metadataLoading) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MetadataPlaceholder(Modifier.size(width = 76.dp, height = 108.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetadataPlaceholder(Modifier.fillMaxWidth(0.85f).height(20.dp))
                    MetadataPlaceholder(Modifier.fillMaxWidth(0.52f).height(14.dp))
                    MetadataPlaceholder(Modifier.fillMaxWidth().height(13.dp))
                    MetadataPlaceholder(Modifier.fillMaxWidth(0.82f).height(13.dp))
                }
            }
            return@Card
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            NovelCover(
                url = novel.coverUrl,
                title = novel.title,
                modifier = Modifier.size(width = 76.dp, height = 108.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    novel.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOf(sourceName, novel.authors.joinToString(" / "))
                        .filter(String::isNotBlank)
                        .joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val unreadCount = if (showUnreadChapterCount) novel.unreadChapterCount?.takeIf { it > 0 } else null
                if (unreadCount != null || updateLabel != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        unreadCount?.let { count ->
                            CardBadge("未读 $count 章")
                        }
                        updateLabel?.let { label ->
                            CardBadge(label)
                        }
                    }
                }
                // Some source list endpoints omit introductions and expose them
                // only on the detail endpoint; avoid a misleading empty row.
                novel.synopsis.takeIf(String::isNotBlank)?.let { synopsis ->
                    Text(
                        synopsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CardBadge(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = RoundedCornerShape(6.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun MetadataPlaceholder(modifier: Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.12f)),
    )
}
