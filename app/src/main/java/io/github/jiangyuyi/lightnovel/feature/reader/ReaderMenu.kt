package io.github.jiangyuyi.lightnovel.feature.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.jiangyuyi.lightnovel.core.model.ReaderMode

/** Shared actions for both online reader implementations. */
@Composable
internal fun ReaderMenuSheet(
    bookTitle: String,
    chapterTitle: String,
    mode: ReaderMode,
    progressText: String,
    showProgressBar: Boolean,
    background: Color,
    contentColor: Color,
    onDismiss: () -> Unit,
    onCatalog: (() -> Unit)? = null,
    onSettings: () -> Unit,
    onTextSettings: (() -> Unit)? = null,
    onRetry: (() -> Unit)?,
    onToggleProgressBar: () -> Unit,
) {
    val panelColor = readerControlPanelColor(background)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("reader-menu-scrim")
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .safeDrawingPadding()
                    .padding(horizontal = 20.dp, vertical = 20.dp)
                    .fillMaxWidth()
                    .widthIn(max = 380.dp)
                    .heightIn(max = 600.dp)
                    .testTag("reader-menu-panel")
                    .clickable(onClick = {}),
                shape = RoundedCornerShape(22.dp),
                color = panelColor,
                contentColor = contentColor,
                tonalElevation = 6.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 10.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = bookTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "$chapterTitle · $progressText",
                            style = MaterialTheme.typography.bodySmall,
                            color = contentColor.copy(alpha = 0.7f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = contentColor.copy(alpha = 0.1f),
                    )
                    if (onCatalog != null) {
                        ReaderMenuItem(
                            headline = "打开章节目录",
                            supporting = "选择其他章节",
                            icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                            panelColor = panelColor,
                            contentColor = contentColor,
                            onClick = { onDismiss(); onCatalog() },
                        )
                    }
                    if (onTextSettings != null) {
                        ReaderMenuItem(
                            headline = "文字样式",
                            supporting = "字体、字号、行距和页边距",
                            icon = { Icon(Icons.Filled.FormatSize, contentDescription = null) },
                            panelColor = panelColor,
                            contentColor = contentColor,
                            onClick = { onDismiss(); onTextSettings() },
                        )
                    }
                    ReaderMenuItem(
                        headline = "阅读设置",
                        supporting = "翻页方式、点击区域和背景",
                        icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                        panelColor = panelColor,
                        contentColor = contentColor,
                        onClick = { onDismiss(); onSettings() },
                    )
                    ReaderMenuItem(
                        headline = if (showProgressBar) "隐藏进度条" else "显示进度条",
                        supporting = mode.label,
                        icon = {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                            )
                        },
                        panelColor = panelColor,
                        contentColor = contentColor,
                        onClick = onToggleProgressBar,
                    )
                    if (onRetry != null) {
                        ReaderMenuItem(
                            headline = "重新加载",
                            supporting = "重新请求当前章节内容",
                            icon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                            panelColor = panelColor,
                            contentColor = contentColor,
                            onClick = { onDismiss(); onRetry() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderMenuItem(
    headline: String,
    supporting: String,
    icon: @Composable () -> Unit,
    panelColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
) {
    androidx.compose.material3.ListItem(
        headlineContent = { Text(headline, style = MaterialTheme.typography.bodyLarge) },
        supportingContent = { Text(supporting, style = MaterialTheme.typography.bodySmall) },
        leadingContent = icon,
        colors = ListItemDefaults.colors(
            containerColor = panelColor,
            headlineColor = contentColor,
            supportingColor = contentColor.copy(alpha = 0.68f),
            leadingIconColor = contentColor.copy(alpha = 0.85f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    )
}

@Composable
internal fun ReaderBottomBar(
    showProgressBar: Boolean,
    progressLabel: String,
    progressValue: Float,
    onProgressChange: (Float) -> Unit,
    onProgressChangeFinished: () -> Unit,
    hasPreviousChapter: Boolean,
    hasNextChapter: Boolean,
    onPreviousChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onCatalog: () -> Unit,
    onTextSettings: () -> Unit,
    background: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(readerControlPanelColor(background).copy(alpha = 0.97f))
            .navigationBarsPadding(),
    ) {
        HorizontalDivider(color = contentColor.copy(alpha = 0.1f))
        if (showProgressBar) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 6.dp),
            ) {
                Text(
                    text = progressLabel,
                    color = contentColor.copy(alpha = 0.76f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Slider(
                    value = progressValue.coerceIn(0f, 1f),
                    onValueChange = onProgressChange,
                    onValueChangeFinished = onProgressChangeFinished,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = contentColor,
                        activeTrackColor = contentColor,
                        inactiveTrackColor = contentColor.copy(alpha = 0.22f),
                    ),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ReaderDockAction(
                label = "上一章",
                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                enabled = hasPreviousChapter,
                contentColor = contentColor,
                onClick = onPreviousChapter,
                modifier = Modifier.weight(1f),
            )
            ReaderDockAction(
                label = "目录",
                icon = Icons.AutoMirrored.Filled.List,
                enabled = true,
                contentColor = contentColor,
                onClick = onCatalog,
                modifier = Modifier.weight(1f),
            )
            ReaderDockAction(
                label = "文字样式",
                icon = Icons.Filled.FormatSize,
                enabled = true,
                contentColor = contentColor,
                onClick = onTextSettings,
                modifier = Modifier.weight(1f),
            )
            ReaderDockAction(
                label = "下一章",
                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                enabled = hasNextChapter,
                contentColor = contentColor,
                onClick = onNextChapter,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ReaderDockAction(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val alpha = if (enabled) 0.9f else 0.34f
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor.copy(alpha = alpha),
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor.copy(alpha = alpha),
            maxLines = 1,
        )
    }
}

@Composable
internal fun ReaderProgressBar(
    label: String,
    value: Float,
    background: Color,
    contentColor: Color,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .background(readerControlPanelColor(background).copy(alpha = 0.98f))
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Text(
            text = label,
            color = contentColor.copy(alpha = 0.78f),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = contentColor,
                activeTrackColor = contentColor,
                inactiveTrackColor = contentColor.copy(alpha = 0.22f),
            ),
        )
    }
}

/** A subtle but stable contrast layer for reader controls over the page. */
internal fun readerControlPanelColor(background: Color): Color {
    val luminance = background.red * 0.2126f + background.green * 0.7152f + background.blue * 0.0722f
    val factor = if (luminance > 0.5f) 0.92f else 1.12f
    return Color(
        red = (background.red * factor).coerceIn(0f, 1f),
        green = (background.green * factor).coerceIn(0f, 1f),
        blue = (background.blue * factor).coerceIn(0f, 1f),
        alpha = background.alpha,
    )
}
