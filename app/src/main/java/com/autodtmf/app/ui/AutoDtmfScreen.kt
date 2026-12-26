package com.autodtmf.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.autodtmf.app.data.AutoDtmfConfig
import com.autodtmf.app.data.CallLogEntry
import com.autodtmf.app.util.BondedDeviceInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

data class SystemStatusUiState(
    val associatedDevices: List<String> = emptyList(),
    val bondedDevices: List<BondedDeviceInfo> = emptyList(),
    val hasBluetoothPermission: Boolean = false,
    val hasManageOngoingCalls: Boolean = false,
    val ignoringBatteryOptimizations: Boolean = false,
    val hasNotificationPermission: Boolean = true,
    val isScanningWatch: Boolean = false
)

private enum class AutoDtmfTab(val label: String) {
    CONFIG("规则配置"),
    LOGS("执行日志")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoDtmfScreen(
    config: AutoDtmfConfig,
    status: SystemStatusUiState,
    logs: List<CallLogEntry>,
    unreadLogCount: Int = 0,
    snackbarMessages: Flow<String> = emptyFlow(),
    onToggleEnabled: (Boolean) -> Unit,
    onSaveConfig: (AutoDtmfConfig) -> Unit,
    onAssociateBondedWatch: (BondedDeviceInfo) -> Unit,
    onRequestBondedDevices: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onDisassociateWatch: () -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onMarkLogsRead: () -> Unit = {},
    onClearLogs: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val semanticColors = rememberSemanticColors()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var selectedTab by rememberSaveable { mutableStateOf(AutoDtmfTab.CONFIG) }
    var showDisassociateDialog by remember { mutableStateOf(false) }
    var showClearLogsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(snackbarMessages) {
        snackbarMessages.collect { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(selectedTab, unreadLogCount) {
        if (selectedTab == AutoDtmfTab.LOGS && unreadLogCount > 0) {
            onMarkLogsRead()
        }
    }

    var formValues by remember {
        mutableStateOf(
            RuleFormValues(
                prefixesText = config.numberPrefixes,
                answerDelayText = config.answerDelayMs.toString(),
                muteOnAnswer = config.muteOnAnswer,
                dtmfDelayText = config.dtmfDelayMs.toString(),
                digitsText = config.dtmfDigits,
                toneDurationText = config.toneDurationMs.toString(),
                interDigitPauseText = config.interDigitPauseMs.toString(),
                autoHangup = config.autoHangup,
                hangupDelayText = config.hangupDelayMs.toString()
            )
        )
    }

    fun resetForm() {
        formValues = RuleFormValues(
            prefixesText = config.numberPrefixes,
            answerDelayText = config.answerDelayMs.toString(),
            muteOnAnswer = config.muteOnAnswer,
            dtmfDelayText = config.dtmfDelayMs.toString(),
            digitsText = config.dtmfDigits,
            toneDurationText = config.toneDurationMs.toString(),
            interDigitPauseText = config.interDigitPauseMs.toString(),
            autoHangup = config.autoHangup,
            hangupDelayText = config.hangupDelayMs.toString()
        )
        focusManager.clearFocus()
    }

    // Only sync form fields when rule values change (toggling config.enabled won't wipe unsaved edits)
    LaunchedEffect(
        config.numberPrefixes,
        config.answerDelayMs,
        config.muteOnAnswer,
        config.dtmfDelayMs,
        config.dtmfDigits,
        config.toneDurationMs,
        config.interDigitPauseMs,
        config.autoHangup,
        config.hangupDelayMs
    ) {
        formValues = RuleFormValues(
            prefixesText = config.numberPrefixes,
            answerDelayText = config.answerDelayMs.toString(),
            muteOnAnswer = config.muteOnAnswer,
            dtmfDelayText = config.dtmfDelayMs.toString(),
            digitsText = config.dtmfDigits,
            toneDurationText = config.toneDurationMs.toString(),
            interDigitPauseText = config.interDigitPauseMs.toString(),
            autoHangup = config.autoHangup,
            hangupDelayText = config.hangupDelayMs.toString()
        )
    }

    val validation = validateRuleForm(config = config, values = formValues)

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
        modifier = Modifier
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .imePadding(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (selectedTab == AutoDtmfTab.CONFIG) "AutoDTMF" else "执行日志",
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    if (selectedTab == AutoDtmfTab.LOGS && logs.isNotEmpty()) {
                        IconButton(onClick = { showClearLogsDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "清空日志"
                            )
                        }
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Column {
                AnimatedVisibility(
                    visible = selectedTab == AutoDtmfTab.CONFIG && validation.hasUnsavedChanges,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 2.dp
                    ) {
                        Column {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            )
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    modifier = Modifier
                                        .widthIn(max = 640.dp)
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = { resetForm() }) {
                                        Text("放弃")
                                    }
                                    Button(
                                        onClick = {
                                            focusManager.clearFocus()
                                            onSaveConfig(validation.draftConfig)
                                            coroutineScope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                snackbarHostState.showSnackbar("规则已保存")
                                            }
                                        },
                                        enabled = !validation.hasFormError,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(if (validation.hasFormError) "请先修正输入项" else "保存规则")
                                    }
                                }
                            }
                        }
                    }
                }

                NavigationBar {
                    NavigationBarItem(
                        selected = selectedTab == AutoDtmfTab.CONFIG,
                        onClick = { selectedTab = AutoDtmfTab.CONFIG },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (validation.hasUnsavedChanges) {
                                        Badge()
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = null)
                            }
                        },
                        label = { Text(AutoDtmfTab.CONFIG.label) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == AutoDtmfTab.LOGS,
                        onClick = {
                            focusManager.clearFocus()
                            selectedTab = AutoDtmfTab.LOGS
                            if (unreadLogCount > 0) {
                                onMarkLogsRead()
                            }
                        },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (selectedTab != AutoDtmfTab.LOGS && unreadLogCount > 0) {
                                        Badge {
                                            Text(if (unreadLogCount > 99) "99+" else unreadLogCount.toString())
                                        }
                                    }
                                }
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null)
                            }
                        },
                        label = { Text(AutoDtmfTab.LOGS.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when (selectedTab) {
                AutoDtmfTab.CONFIG -> {
                    LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item(key = "master_toggle") {
                            MasterToggleCard(
                                config = config,
                                hasManageOngoingCalls = status.hasManageOngoingCalls,
                                onToggleEnabled = onToggleEnabled
                            )
                        }

                        item(key = "status_card") {
                            PermissionStatusCard(
                                status = status,
                                semanticColors = semanticColors,
                                onAssociateBondedWatch = onAssociateBondedWatch,
                                onRequestBondedDevices = onRequestBondedDevices,
                                onOpenBluetoothSettings = onOpenBluetoothSettings,
                                onRequestDisassociate = { showDisassociateDialog = true },
                                onRequestBatteryUnrestricted = onRequestBatteryUnrestricted,
                                onRequestNotificationPermission = onRequestNotificationPermission
                            )
                        }

                        item(key = "rule_card") {
                            RuleConfigCard(
                                values = formValues,
                                validation = validation,
                                onValuesChange = { formValues = it }
                            )
                        }

                        item(key = "config_bottom_spacer") {
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }

                AutoDtmfTab.LOGS -> {
                    LogsTabContent(
                        logs = logs,
                        semanticColors = semanticColors,
                        modifier = Modifier.widthIn(max = 640.dp)
                    )
                }
            }
        }
    }
}
