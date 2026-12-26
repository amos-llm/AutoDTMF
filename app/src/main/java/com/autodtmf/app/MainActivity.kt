package com.autodtmf.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import com.autodtmf.app.data.ConfigRepository
import com.autodtmf.app.data.LogLevel
import com.autodtmf.app.data.LogRepository
import com.autodtmf.app.ui.AutoDtmfScreen
import com.autodtmf.app.ui.SystemStatusUiState
import com.autodtmf.app.util.CallNotificationHelper
import com.autodtmf.app.util.WatchCompanionHelper
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

class MainActivity : ComponentActivity() {

    private val statusState = mutableStateOf(SystemStatusUiState())
    private val snackbarChannel = Channel<String>(Channel.BUFFERED)
    private var pendingWatchMac: String? = null

    private fun showMessage(message: String) {
        snackbarChannel.trySend(message)
    }

    private val companionLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        statusState.value = statusState.value.copy(isScanningWatch = false)
        if (result.resultCode == RESULT_OK) {
            LogRepository.append(this, LogLevel.SUCCESS, "伴侣设备关联成功")
            showMessage("设备关联成功")
        } else {
            LogRepository.append(this, LogLevel.WARN, "设备关联已取消或未完成")
            showMessage("设备关联已取消或未完成")
        }
        refreshSystemStatus()
    }

    private val bluetoothPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        refreshSystemStatus()
        if (granted) {
            pendingWatchMac?.let { mac ->
                pendingWatchMac = null
                startWatchAssociation(mac)
            }
        } else {
            showMessage("需要蓝牙连接权限以读取已配对的蓝牙设备")
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        refreshSystemStatus()
        if (granted) {
            CallNotificationHelper.ensureChannel(this)
            showMessage("通知权限已开启")
        } else {
            showMessage("未授予通知权限，可在系统通知设置中开启")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ConfigRepository.init(this)
        LogRepository.init(this)
        refreshSystemStatus()

        setContent {
            val darkTheme = isSystemInDarkTheme()
            val config by ConfigRepository.config.collectAsState()
            val logs by LogRepository.logs.collectAsState()
            val unreadLogCount by LogRepository.unreadCount.collectAsState()
            val status by statusState

            val colorScheme = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                    if (darkTheme) dynamicDarkColorScheme(this) else dynamicLightColorScheme(this)
                }
                darkTheme -> darkColorScheme()
                else -> lightColorScheme()
            }

            MaterialTheme(
                colorScheme = colorScheme
            ) {
                AutoDtmfScreen(
                    config = config,
                    status = status,
                    logs = logs,
                    unreadLogCount = unreadLogCount,
                    snackbarMessages = snackbarChannel.receiveAsFlow(),
                    onToggleEnabled = { enabled ->
                        ConfigRepository.save(this, config.copy(enabled = enabled))
                        LogRepository.append(
                            this,
                            LogLevel.INFO,
                            if (enabled) "已开启自动应答" else "已暂停自动应答"
                        )
                    },
                    onSaveConfig = { updated ->
                        ConfigRepository.save(this, updated)
                        LogRepository.append(
                            this,
                            LogLevel.INFO,
                            "更新规则: 前缀=[${updated.numberPrefixes}], 接听延迟=${updated.answerDelayMs}ms, 静音=${updated.muteOnAnswer}, 接通延迟=${updated.dtmfDelayMs}ms, 按键=${updated.dtmfDigits}, 挂断=${updated.autoHangup}"
                        )
                    },
                    onAssociateBondedWatch = { device ->
                        pendingWatchMac = device.address
                        ensureBluetoothAndAssociate(device.address)
                    },
                    onRequestBondedDevices = {
                        pendingWatchMac = null
                        bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                    },
                    onOpenBluetoothSettings = {
                        openBluetoothSettings()
                    },
                    onDisassociateWatch = {
                        WatchCompanionHelper.disassociateAll(this)
                        LogRepository.append(this, LogLevel.WARN, "已解除伴侣设备关联")
                        showMessage("已解除伴侣设备关联")
                        refreshSystemStatus()
                    },
                    onRequestBatteryUnrestricted = {
                        requestIgnoreBatteryOptimizations()
                    },
                    onRequestNotificationPermission = {
                        requestNotificationPermission()
                    },
                    onMarkLogsRead = {
                        LogRepository.markAllRead(this)
                    },
                    onClearLogs = {
                        LogRepository.clear(this)
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshSystemStatus()
    }

    private fun refreshSystemStatus() {
        statusState.value = statusState.value.copy(
            associatedDevices = WatchCompanionHelper.getAssociatedDevices(this),
            bondedDevices = WatchCompanionHelper.getBondedBluetoothDevices(this),
            hasBluetoothPermission = WatchCompanionHelper.hasBluetoothConnectPermission(this),
            hasManageOngoingCalls = WatchCompanionHelper.hasManageOngoingCallsPermission(this),
            ignoringBatteryOptimizations = WatchCompanionHelper.isIgnoringBatteryOptimizations(this),
            hasNotificationPermission = CallNotificationHelper.hasNotificationPermission(this)
        )
    }

    private fun openBluetoothSettings() {
        runCatching {
            startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        }.onFailure {
            showMessage("无法打开系统蓝牙设置")
        }
    }

    private fun ensureBluetoothAndAssociate(macAddress: String) {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED

        if (granted) {
            startWatchAssociation(macAddress)
        } else {
            bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        }
    }

    private fun startWatchAssociation(macAddress: String) {
        statusState.value = statusState.value.copy(isScanningWatch = true)
        WatchCompanionHelper.requestWatchAssociation(
            context = this,
            macAddress = macAddress,
            onIntentSenderReady = { intentSender ->
                runOnUiThread {
                    companionLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
                }
            },
            onFailure = { message ->
                runOnUiThread {
                    statusState.value = statusState.value.copy(isScanningWatch = false)
                    LogRepository.append(this, LogLevel.ERROR, "关联设备失败: $message")
                    showMessage("关联失败: $message")
                }
            }
        )
    }

    @SuppressLint("BatteryLife")
    private fun requestIgnoreBatteryOptimizations() {
        val intent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:$packageName")
        )
        runCatching { startActivity(intent) }.onFailure {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val runtimeGranted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!runtimeGranted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        }
        runCatching { startActivity(intent) }.onFailure {
            startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:$packageName")
                )
            )
        }
    }
}
