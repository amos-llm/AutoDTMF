package com.autodtmf.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.autodtmf.app.data.AutoDtmfConfig
import com.autodtmf.app.util.BondedDeviceInfo

@Composable
internal fun MasterToggleCard(
    config: AutoDtmfConfig,
    hasManageOngoingCalls: Boolean,
    onToggleEnabled: (Boolean) -> Unit
) {
    val isEnabledButNotReady = config.enabled && !hasManageOngoingCalls
    val containerColor = when {
        isEnabledButNotReady -> MaterialTheme.colorScheme.errorContainer
        config.enabled -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = when {
        isEnabledButNotReady -> MaterialTheme.colorScheme.onErrorContainer
        config.enabled -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusIcon = when {
        isEnabledButNotReady -> Icons.Default.Warning
        config.enabled -> Icons.Default.PhoneInTalk
        else -> Icons.Default.PauseCircleOutline
    }

    Card(
        onClick = { onToggleEnabled(!config.enabled) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = statusIcon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        isEnabledButNotReady -> "待授权"
                        config.enabled -> "自动应答已开启"
                        else -> "自动应答已暂停"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor
                )
                if (isEnabledButNotReady) {
                    Text(
                        text = "需先关联设备",
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Switch(
                checked = config.enabled,
                onCheckedChange = onToggleEnabled
            )
        }
    }
}

@Composable
internal fun PermissionStatusCard(
    status: SystemStatusUiState,
    semanticColors: SemanticColors,
    onAssociateBondedWatch: (BondedDeviceInfo) -> Unit,
    onRequestBondedDevices: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onRequestDisassociate: () -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
    onRequestNotificationPermission: () -> Unit
) {
    val missingCount = listOf(
        status.associatedDevices.isNotEmpty(),
        status.hasManageOngoingCalls,
        status.ignoringBatteryOptimizations,
        status.hasNotificationPermission
    ).count { !it }
    val allPermissionsReady = missingCount == 0

    var expanded by remember(allPermissionsReady) { mutableStateOf(!allPermissionsReady) }
    var showAllBondedDevices by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (allPermissionsReady) {
                MaterialTheme.colorScheme.surfaceContainerLow
            } else {
                semanticColors.warningContainer.copy(alpha = 0.55f)
            }
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = if (allPermissionsReady && !expanded) 12.dp else 14.dp),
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
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = if (allPermissionsReady) "权限就绪" else "$missingCount 项待授权",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        val collapsedHint = if (allPermissionsReady && !expanded) {
                            status.associatedDevices.joinToString(", ")
                        } else {
                            null
                        }
                        if (collapsedHint != null) {
                            Text(
                                text = collapsedHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "收起" else "展开",
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    // 1. Companion Device Association
                    StatusActionRow(
                        label = "伴侣设备",
                        ok = status.associatedDevices.isNotEmpty(),
                        detail = status.associatedDevices.joinToString(", ").ifEmpty { "未关联" },
                        semanticColors = semanticColors,
                        action = if (status.associatedDevices.isNotEmpty()) {
                            {
                                TextButton(
                                    onClick = onRequestDisassociate,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "解除",
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        } else {
                            null
                        }
                    )

                    // Inline Bluetooth Device Picker when not associated
                    if (status.associatedDevices.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                when {
                                    !status.hasBluetoothPermission -> {
                                        Button(
                                            onClick = onRequestBondedDevices,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(
                                                Icons.Default.Watch,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("读取蓝牙设备")
                                        }
                                    }

                                    status.bondedDevices.isEmpty() -> {
                                        Text(
                                            text = "无已配对设备",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        OutlinedButton(
                                            onClick = onOpenBluetoothSettings,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(
                                                Icons.Default.Bluetooth,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("蓝牙设置")
                                        }
                                    }

                                    else -> {
                                        val defaultDeviceCount = 4
                                        val visibleDevices = if (showAllBondedDevices) {
                                            status.bondedDevices
                                        } else {
                                            status.bondedDevices.take(defaultDeviceCount)
                                        }

                                        Text(
                                            text = if (status.isScanningWatch) {
                                                "配对中…"
                                            } else {
                                                "已配对设备 (${status.bondedDevices.size})"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )

                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            visibleDevices.forEach { device ->
                                                Surface(
                                                    onClick = { onAssociateBondedWatch(device) },
                                                    enabled = !status.isScanningWatch,
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = MaterialTheme.colorScheme.surface
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                                                                modifier = Modifier.size(18.dp),
                                                                tint = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = device.name,
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                fontWeight = FontWeight.Medium,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            Text(
                                                                text = device.address,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                        Text(
                                                            text = "关联",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                    }
                                                }
                                            }

                                            if (status.bondedDevices.size > defaultDeviceCount) {
                                                TextButton(
                                                    onClick = { showAllBondedDevices = !showAllBondedDevices },
                                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                                ) {
                                                    Text(
                                                        if (showAllBondedDevices) {
                                                            "收起"
                                                        } else {
                                                            "全部 (${status.bondedDevices.size})"
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2. Call Control Permission
                    StatusActionRow(
                        label = "通话控制",
                        ok = status.hasManageOngoingCalls,
                        detail = if (status.hasManageOngoingCalls) "已授权" else "待关联设备",
                        semanticColors = semanticColors
                    )

                    // 3. Battery Optimization
                    StatusActionRow(
                        label = "电池优化",
                        ok = status.ignoringBatteryOptimizations,
                        detail = if (status.ignoringBatteryOptimizations) "不受限制" else "受限",
                        semanticColors = semanticColors,
                        action = if (!status.ignoringBatteryOptimizations) {
                            {
                                FilledTonalButton(
                                    onClick = onRequestBatteryUnrestricted,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Text("设置", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        } else {
                            null
                        }
                    )

                    // 4. Notification Permission
                    StatusActionRow(
                        label = "通知权限",
                        ok = status.hasNotificationPermission,
                        detail = if (status.hasNotificationPermission) "已授权" else "未授权",
                        semanticColors = semanticColors,
                        action = if (!status.hasNotificationPermission) {
                            {
                                FilledTonalButton(
                                    onClick = onRequestNotificationPermission,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Text("授权", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        } else {
                            null
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusActionRow(
    label: String,
    ok: Boolean,
    detail: String,
    semanticColors: SemanticColors,
    action: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.Warning,
            contentDescription = null,
            tint = if (ok) semanticColors.success else semanticColors.warning,
            modifier = Modifier.size(18.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (action != null) {
            action()
        }
    }
}
