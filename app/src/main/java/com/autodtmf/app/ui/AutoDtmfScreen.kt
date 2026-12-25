package com.autodtmf.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.autodtmf.app.data.AutoDtmfConfig
import com.autodtmf.app.data.CallLogEntry
import com.autodtmf.app.data.LogLevel
import com.autodtmf.app.util.BondedDeviceInfo
import kotlinx.coroutines.launch
import java.util.Locale

data class SystemStatusUiState(
    val associatedDevices: List<String> = emptyList(),
    val bondedDevices: List<BondedDeviceInfo> = emptyList(),
    val hasManageOngoingCalls: Boolean = false,
    val ignoringBatteryOptimizations: Boolean = false,
    val hasNotificationPermission: Boolean = true,
    val isScanningWatch: Boolean = false
)

private data class SemanticColors(
    val success: Color,
    val warning: Color,
    val error: Color
)

@Composable
private fun rememberSemanticColors(): SemanticColors {
    val isDark = isSystemInDarkTheme()
    return remember(isDark) {
        if (isDark) {
            SemanticColors(
                success = Color(0xFF81C784),
                warning = Color(0xFFFFB74D),
                error = Color(0xFFE57373)
            )
        } else {
            SemanticColors(
                success = Color(0xFF2E7D32),
                warning = Color(0xFFE65100),
                error = Color(0xFFC62828)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoDtmfScreen(
    config: AutoDtmfConfig,
    status: SystemStatusUiState,
    logs: List<CallLogEntry>,
    onToggleEnabled: (Boolean) -> Unit,
    onSaveConfig: (AutoDtmfConfig) -> Unit,
    onAssociateBondedWatch: (BondedDeviceInfo) -> Unit,
    onRequestBondedDevices: () -> Unit,
    onDisassociateWatch: () -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onClearLogs: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val semanticColors = rememberSemanticColors()

    var prefixesText by remember { mutableStateOf(config.numberPrefixes) }
    var answerDelayText by remember { mutableStateOf(config.answerDelayMs.toString()) }
    var dtmfDelayText by remember { mutableStateOf(config.dtmfDelayMs.toString()) }
    var digitsText by remember { mutableStateOf(config.dtmfDigits) }
    var toneDurationText by remember { mutableStateOf(config.toneDurationMs.toString()) }
    var interDigitPauseText by remember { mutableStateOf(config.interDigitPauseMs.toString()) }
    var autoHangup by remember { mutableStateOf(config.autoHangup) }
    var hangupDelayText by remember { mutableStateOf(config.hangupDelayMs.toString()) }
    var showNotification by remember { mutableStateOf(config.showNotification) }

    // Only sync form fields when rule values change (toggling config.enabled won't wipe unsaved edits)
    LaunchedEffect(
        config.numberPrefixes,
        config.answerDelayMs,
        config.dtmfDelayMs,
        config.dtmfDigits,
        config.toneDurationMs,
        config.interDigitPauseMs,
        config.autoHangup,
        config.hangupDelayMs,
        config.showNotification
    ) {
        prefixesText = config.numberPrefixes
        answerDelayText = config.answerDelayMs.toString()
        dtmfDelayText = config.dtmfDelayMs.toString()
        digitsText = config.dtmfDigits
        toneDurationText = config.toneDurationMs.toString()
        interDigitPauseText = config.interDigitPauseMs.toString()
        autoHangup = config.autoHangup
        hangupDelayText = config.hangupDelayMs.toString()
        showNotification = config.showNotification
    }

    val draftConfig = AutoDtmfConfig(
        enabled = config.enabled,
        numberPrefixes = prefixesText.trim(),
        answerDelayMs = answerDelayText.toLongOrNull() ?: 1000L,
        dtmfDelayMs = dtmfDelayText.toLongOrNull() ?: 3500L,
        dtmfDigits = digitsText.ifBlank { "1" },
        toneDurationMs = (toneDurationText.toLongOrNull() ?: 400L).coerceIn(100L, 2000L),
        interDigitPauseMs = interDigitPauseText.toLongOrNull() ?: 1500L,
        autoHangup = autoHangup,
        hangupDelayMs = hangupDelayText.toLongOrNull() ?: 3000L,
        showNotification = showNotification
    )
    val hasUnsavedChanges = draftConfig != config

    val allPermissionsReady = status.associatedDevices.isNotEmpty() &&
        status.hasManageOngoingCalls &&
        status.ignoringBatteryOptimizations &&
        (!config.showNotification || status.hasNotificationPermission)

    var statusExpanded by remember(allPermissionsReady) { mutableStateOf(!allPermissionsReady) }
    var advancedTimingExpanded by remember { mutableStateOf(false) }
    var logsExpanded by remember { mutableStateOf(false) }
    var showDisassociateDialog by remember { mutableStateOf(false) }
    var showClearLogsDialog by remember { mutableStateOf(false) }

    if (showDisassociateDialog) {
        AlertDialog(
            onDismissRequest = { showDisassociateDialog = false },
            title = { Text("解除伴侣设备关联？") },
            text = { Text("解除后将失去后台通话控制权限，自动接听与发键会停止生效，需要重新配对关联才能恢复。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDisassociateDialog = false
                        onDisassociateWatch()
                    }
                ) {
                    Text("确认解除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisassociateDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    if (showClearLogsDialog) {
        AlertDialog(
            onDismissRequest = { showClearLogsDialog = false },
            title = { Text("清空执行日志？") },
            text = { Text("将清除全部 ${logs.size} 条历史记录，操作不可恢复。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearLogsDialog = false
                        onClearLogs()
                        logsExpanded = false
                    }
                ) {
                    Text("确认清空", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearLogsDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("AutoDTMF", fontWeight = FontWeight.Bold)
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 0. Master Toggle Card (permission-aware)
            val isEnabledButNotReady = config.enabled && !status.hasManageOngoingCalls
            val masterContainerColor = when {
                isEnabledButNotReady -> MaterialTheme.colorScheme.errorContainer
                config.enabled -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
            val masterContentColor = when {
                isEnabledButNotReady -> MaterialTheme.colorScheme.onErrorContainer
                config.enabled -> MaterialTheme.colorScheme.onPrimaryContainer
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = masterContainerColor)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                isEnabledButNotReady -> "自动应答已开启（待授权）"
                                config.enabled -> "自动应答已开启"
                                else -> "自动应答已暂停"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = masterContentColor
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = when {
                                isEnabledButNotReady -> "尚未完成伴侣设备关联，来电暂时无法自动接管"
                                config.enabled -> "来电命中规则后将在后台自动接听并发键"
                                else -> "开启后将自动接管命中规则的来电"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = masterContentColor.copy(alpha = 0.85f)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = config.enabled,
                        onCheckedChange = onToggleEnabled
                    )
                }
            }

            // 1. Companion Watch & Permission Status Card (auto-collapses when all ready)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { statusExpanded = !statusExpanded }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (allPermissionsReady) Icons.Default.CheckCircle else Icons.Default.Warning,
                                contentDescription = null,
                                tint = if (allPermissionsReady) semanticColors.success else semanticColors.warning,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = if (allPermissionsReady) "系统权限与设备均已就绪" else "伴侣设备与权限状态",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (allPermissionsReady && !statusExpanded) {
                                    Text(
                                        text = "已关联：${status.associatedDevices.joinToString(", ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        Icon(
                            imageVector = if (statusExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (statusExpanded) "收起" else "展开",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(
                        visible = statusExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            StatusRow(
                                label = "伴侣设备关联",
                                ok = status.associatedDevices.isNotEmpty(),
                                detail = if (status.associatedDevices.isNotEmpty()) {
                                    status.associatedDevices.joinToString(", ")
                                } else {
                                    "未关联（需关联已配对蓝牙设备以保留系统原生电话）"
                                },
                                semanticColors = semanticColors
                            )

                            StatusRow(
                                label = "通话控制权限 (MANAGE_ONGOING_CALLS)",
                                ok = status.hasManageOngoingCalls,
                                detail = if (status.hasManageOngoingCalls) {
                                    "已授权，后台 InCallService 就绪"
                                } else {
                                    "未授权，请先完成伴侣设备关联"
                                },
                                semanticColors = semanticColors
                            )

                            StatusRow(
                                label = "电池优化策略",
                                ok = status.ignoringBatteryOptimizations,
                                detail = if (status.ignoringBatteryOptimizations) {
                                    "不受限制（推荐）"
                                } else {
                                    "受限，建议设为不受限制防止后台休眠"
                                },
                                semanticColors = semanticColors
                            )

                            StatusRow(
                                label = "状态栏通知权限",
                                ok = status.hasNotificationPermission || !config.showNotification,
                                detail = when {
                                    status.hasNotificationPermission -> "已授权，来电处理时将在状态栏实时更新进度"
                                    !config.showNotification -> "未开启阶段通知（可选）"
                                    else -> "未授权，授予后可在状态栏实时查看接听与发键进度"
                                },
                                semanticColors = semanticColors
                            )

                            if (status.associatedDevices.isEmpty()) {
                                if (status.bondedDevices.isNotEmpty()) {
                                    Text(
                                        text = if (status.isScanningWatch) {
                                            "正在唤起系统配对弹窗…"
                                        } else {
                                            "选择已配对的蓝牙设备进行关联："
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        status.bondedDevices.take(6).forEach { device ->
                                            OutlinedButton(
                                                onClick = { onAssociateBondedWatch(device) },
                                                enabled = !status.isScanningWatch,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                if (status.isScanningWatch) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(16.dp),
                                                        strokeWidth = 2.dp
                                                    )
                                                } else {
                                                    Icon(
                                                        Icons.Default.Watch,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = "${device.name} (${device.address})",
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Button(
                                        onClick = onRequestBondedDevices,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Default.Watch, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("读取已配对的蓝牙设备")
                                    }
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { showDisassociateDialog = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("解除设备关联")
                                }
                            }

                            if (!status.ignoringBatteryOptimizations) {
                                OutlinedButton(
                                    onClick = onRequestBatteryUnrestricted,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("设为电池「不受限制」")
                                }
                            }

                            if (config.showNotification && !status.hasNotificationPermission) {
                                OutlinedButton(
                                    onClick = onRequestNotificationPermission,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("授予通知权限")
                                }
                            }
                        }
                    }
                }
            }

            // 2. Auto-Answer & DTMF Rule Card
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "自动接听与 DTMF 规则",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (hasUnsavedChanges) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = "未保存",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = prefixesText,
                        onValueChange = { prefixesText = it },
                        label = { Text("来电号码前缀（逗号分隔）") },
                        supportingText = { Text("自动兼容 +86 / 0 前缀与横杠空格，如 0213834") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = answerDelayText,
                            onValueChange = { answerDelayText = it.filter(Char::isDigit) },
                            label = { Text("接听延迟") },
                            suffix = { Text("ms") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = dtmfDelayText,
                            onValueChange = { dtmfDelayText = it.filter(Char::isDigit) },
                            label = { Text("发键延迟") },
                            suffix = { Text("ms") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = digitsText,
                        onValueChange = { input ->
                            digitsText = input.uppercase().filter {
                                it in '0'..'9' || it == '*' || it == '#' || it in 'A'..'D'
                            }
                        },
                        label = { Text("发送按键") },
                        supportingText = { Text("支持 0-9、*、#、A-D，单键如 1，多键如 11") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("发完按键后自动挂断", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "按键发送完成并等待指定时间后挂断通话",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = autoHangup,
                            onCheckedChange = { autoHangup = it }
                        )
                    }

                    AnimatedVisibility(visible = autoHangup) {
                        OutlinedTextField(
                            value = hangupDelayText,
                            onValueChange = { hangupDelayText = it.filter(Char::isDigit) },
                            label = { Text("挂断延迟") },
                            suffix = { Text("ms") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("状态栏阶段通知", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "接听、发键与挂断阶段实时更新同一条通知",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = showNotification,
                            onCheckedChange = { checked ->
                                showNotification = checked
                                if (checked && !status.hasNotificationPermission) {
                                    onRequestNotificationPermission()
                                }
                            }
                        )
                    }

                    // Collapsible Advanced Timing Section
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { advancedTimingExpanded = !advancedTimingExpanded }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Tune,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "高级时序设置",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!advancedTimingExpanded) {
                                        Text(
                                            text = "· ${draftConfig.toneDurationMs}ms / ${draftConfig.interDigitPauseMs}ms",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.outline
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = if (advancedTimingExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            AnimatedVisibility(visible = advancedTimingExpanded) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedTextField(
                                        value = toneDurationText,
                                        onValueChange = { toneDurationText = it.filter(Char::isDigit) },
                                        label = { Text("按键时长") },
                                        suffix = { Text("ms") },
                                        supportingText = { Text("建议 300~500") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = interDigitPauseText,
                                        onValueChange = { interDigitPauseText = it.filter(Char::isDigit) },
                                        label = { Text("多键间隔") },
                                        suffix = { Text("ms") },
                                        supportingText = { Text("多键时生效") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // Live Rule Flow Preview
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "执行流程预览",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f)
                            )
                            Text(
                                text = buildRuleSummary(draftConfig),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }

                    Button(
                        onClick = {
                            onSaveConfig(draftConfig)
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("规则已保存")
                            }
                        },
                        enabled = hasUnsavedChanges,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (hasUnsavedChanges) "保存规则" else "当前规则已保存")
                    }
                }
            }

            // 3. Execution Logs Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "执行日志 (${logs.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        IconButton(
                            onClick = { showClearLogsDialog = true },
                            enabled = logs.isNotEmpty()
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "清空日志")
                        }
                    }

                    if (logs.isEmpty()) {
                        Text(
                            text = "暂无记录。来电命中或被忽略时都会在此显示。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val defaultCount = 5
                        val visibleLogs = if (logsExpanded) logs else logs.take(defaultCount)
                        visibleLogs.forEachIndexed { index, entry ->
                            if (index > 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 2.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                )
                            }
                            LogEntryRow(entry, semanticColors)
                        }

                        if (logs.size > defaultCount) {
                            TextButton(
                                onClick = { logsExpanded = !logsExpanded },
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text(
                                    if (logsExpanded) "收起日志" else "展开全部 ${logs.size} 条日志"
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

private fun formatSeconds(ms: Long): String {
    return if (ms % 1000L == 0L) {
        "${ms / 1000L}s"
    } else {
        String.format(Locale.getDefault(), "%.1fs", ms / 1000.0)
    }
}

private fun buildRuleSummary(config: AutoDtmfConfig): String {
    val prefixPart = config.numberPrefixes.ifBlank { "（未设置前缀）" }
    val hangupPart = if (config.autoHangup) {
        "等待 ${formatSeconds(config.hangupDelayMs)} 自动挂断"
    } else {
        "不自动挂断"
    }
    return "匹配 $prefixPart → ${formatSeconds(config.answerDelayMs)} 后接听 → ${formatSeconds(config.dtmfDelayMs)} 后按「${config.dtmfDigits}」→ $hangupPart"
}

@Composable
private fun StatusRow(
    label: String,
    ok: Boolean,
    detail: String,
    semanticColors: SemanticColors
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.Warning,
            contentDescription = null,
            tint = if (ok) semanticColors.success else semanticColors.warning,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Column {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LogEntryRow(
    entry: CallLogEntry,
    semanticColors: SemanticColors
) {
    val (badgeColor, levelLabel) = when (entry.level) {
        LogLevel.SUCCESS -> semanticColors.success to "成功"
        LogLevel.WARN -> semanticColors.warning to "警告"
        LogLevel.ERROR -> semanticColors.error to "错误"
        LogLevel.INFO -> MaterialTheme.colorScheme.primary to "信息"
    }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(badgeColor)
            )
            Text(
                text = levelLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = badgeColor
            )
            Text(
                text = entry.timestamp,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = entry.message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
