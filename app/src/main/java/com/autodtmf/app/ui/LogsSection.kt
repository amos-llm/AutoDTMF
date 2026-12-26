package com.autodtmf.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.autodtmf.app.data.CallLogEntry
import com.autodtmf.app.data.LogLevel

private enum class LogFilter(val label: String, val level: LogLevel?) {
    ALL("全部", null),
    SUCCESS("成功", LogLevel.SUCCESS),
    WARN("警告", LogLevel.WARN),
    ERROR("错误", LogLevel.ERROR),
    INFO("信息", LogLevel.INFO)
}

@Composable
internal fun LogsTabContent(
    logs: List<CallLogEntry>,
    semanticColors: SemanticColors,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf(LogFilter.ALL) }

    val counts = remember(logs) {
        mapOf(
            LogFilter.ALL to logs.size,
            LogFilter.SUCCESS to logs.count { it.level == LogLevel.SUCCESS },
            LogFilter.WARN to logs.count { it.level == LogLevel.WARN },
            LogFilter.ERROR to logs.count { it.level == LogLevel.ERROR },
            LogFilter.INFO to logs.count { it.level == LogLevel.INFO }
        )
    }

    val filteredLogs = remember(logs, selectedFilter) {
        val targetLevel = selectedFilter.level
        if (targetLevel == null) logs else logs.filter { it.level == targetLevel }
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (logs.isNotEmpty()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(LogFilter.entries) { filter ->
                    val count = counts[filter] ?: 0
                    val label = if (filter == LogFilter.ALL || count > 0) {
                        "${filter.label} ($count)"
                    } else {
                        filter.label
                    }
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (filteredLogs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                        contentDescription = null,
                        modifier = Modifier.size(44.dp),
                        tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                    )
                    Text(
                        text = if (logs.isEmpty()) "暂无执行日志" else "当前筛选条件下无记录",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (logs.isEmpty()) {
                            "来电命中规则、自动发键或被忽略时都会在此实时记录。"
                        } else {
                            "可切换上方级别标签查看其他日志。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(
                    items = filteredLogs,
                    key = { index, entry -> "${entry.id}_$index" }
                ) { _, entry ->
                    LogEntryCard(entry = entry, semanticColors = semanticColors)
                }
                item(key = "logs_bottom_spacer") {
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}

@Composable
private fun LogEntryCard(
    entry: CallLogEntry,
    semanticColors: SemanticColors
) {
    val (accentColor, badgeContainer, levelLabel) = when (entry.level) {
        LogLevel.SUCCESS -> Triple(semanticColors.success, semanticColors.successContainer, "成功")
        LogLevel.WARN -> Triple(semanticColors.warning, semanticColors.warningContainer, "警告")
        LogLevel.ERROR -> Triple(semanticColors.error, semanticColors.errorContainer, "错误")
        LogLevel.INFO -> Triple(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            "信息"
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                        Text(
                            text = levelLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor
                        )
                    }
                }

                Text(
                    text = entry.timestamp,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = entry.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
