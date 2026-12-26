package com.autodtmf.app.util

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanFilter
import android.companion.AssociationInfo
import android.companion.AssociationRequest
import android.companion.BluetoothDeviceFilter
import android.companion.BluetoothLeDeviceFilter
import android.companion.CompanionDeviceManager
import android.content.Context
import android.content.IntentSender
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat
import java.util.regex.Pattern

data class BondedDeviceInfo(
    val name: String,
    val address: String
)

object WatchCompanionHelper {

    fun getAssociatedDevices(context: Context): List<String> {
        val cdm = context.getSystemService(Context.COMPANION_DEVICE_SERVICE) as? CompanionDeviceManager
            ?: return emptyList()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            cdm.myAssociations.map { info ->
                val name = info.displayName?.toString().orEmpty()
                val mac = info.deviceMacAddress?.toString().orEmpty()
                when {
                    name.isNotBlank() && mac.isNotBlank() -> "$name ($mac)"
                    name.isNotBlank() -> name
                    mac.isNotBlank() -> mac
                    else -> "设备 #${info.id}"
                }
            }
        } else {
            @Suppress("DEPRECATION")
            cdm.associations
        }
    }

    fun hasBluetoothConnectPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun getBondedBluetoothDevices(context: Context): List<BondedDeviceInfo> {
        if (!hasBluetoothConnectPermission(context)) return emptyList()

        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            ?: return emptyList()
        val bonded = btManager.adapter?.bondedDevices ?: return emptyList()
        return bonded
            .map { device ->
                BondedDeviceInfo(
                    name = device.name?.takeIf { it.isNotBlank() } ?: "未知蓝牙设备",
                    address = device.address.uppercase()
                )
            }
            .sortedWith(
                compareByDescending<BondedDeviceInfo> {
                    it.name.contains("watch", ignoreCase = true) ||
                        it.name.contains("galaxy", ignoreCase = true)
                }.thenBy { it.name }
            )
    }

    fun hasManageOngoingCallsPermission(context: Context): Boolean {
        val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            ?: return false
        return telecomManager.hasManageOngoingCallsPermission()
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            ?: return false
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun requestWatchAssociation(
        context: Context,
        macAddress: String? = null,
        nameFilter: String = "",
        onIntentSenderReady: (IntentSender) -> Unit,
        onFailure: (String) -> Unit
    ) {
        val cdm = context.getSystemService(Context.COMPANION_DEVICE_SERVICE) as? CompanionDeviceManager
        if (cdm == null) {
            onFailure("系统不支持 CompanionDeviceManager")
            return
        }

        val requestBuilder = AssociationRequest.Builder()
            .setDeviceProfile(AssociationRequest.DEVICE_PROFILE_WATCH)

        if (!macAddress.isNullOrBlank()) {
            val normalizedMac = macAddress.trim().uppercase()
            requestBuilder
                .addDeviceFilter(
                    BluetoothDeviceFilter.Builder()
                        .setAddress(normalizedMac)
                        .build()
                )
                .addDeviceFilter(
                    BluetoothLeDeviceFilter.Builder()
                        .setScanFilter(
                            ScanFilter.Builder()
                                .setDeviceAddress(normalizedMac)
                                .build()
                        )
                        .build()
                )
                .setSingleDevice(true)
        } else {
            val filterBuilder = BluetoothDeviceFilter.Builder()
            val leFilterBuilder = BluetoothLeDeviceFilter.Builder()
            val trimmed = nameFilter.trim()
            if (trimmed.isNotEmpty()) {
                val safePattern = runCatching {
                    Pattern.compile(".*${Pattern.quote(trimmed)}.*", Pattern.CASE_INSENSITIVE)
                }.getOrNull()
                if (safePattern != null) {
                    filterBuilder.setNamePattern(safePattern)
                    leFilterBuilder.setNamePattern(safePattern)
                }
            }
            requestBuilder
                .addDeviceFilter(filterBuilder.build())
                .addDeviceFilter(leFilterBuilder.build())
        }

        val request = requestBuilder.build()

        val callback = object : CompanionDeviceManager.Callback() {
            @Deprecated("Deprecated in Android 13")
            override fun onDeviceFound(chooserLauncher: IntentSender) {
                onIntentSenderReady(chooserLauncher)
            }

            override fun onAssociationPending(intentSender: IntentSender) {
                onIntentSenderReady(intentSender)
            }

            override fun onAssociationCreated(associationInfo: AssociationInfo) {
                // Handled after launcher returns in MainActivity
            }

            override fun onFailure(error: CharSequence?) {
                onFailure(error?.toString() ?: "未找到匹配的蓝牙设备或关联被取消")
            }
        }

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                cdm.associate(request, context.mainExecutor, callback)
            } else {
                cdm.associate(request, callback, null)
            }
        }.onFailure { err ->
            onFailure(err.message ?: "启动设备关联失败")
        }
    }

    @SuppressLint("MissingPermission")
    fun disassociateAll(context: Context) {
        val cdm = context.getSystemService(Context.COMPANION_DEVICE_SERVICE) as? CompanionDeviceManager
            ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            cdm.myAssociations.forEach { info ->
                runCatching { cdm.disassociate(info.id) }
            }
        } else {
            @Suppress("DEPRECATION")
            cdm.associations.forEach { mac ->
                runCatching { cdm.disassociate(mac) }
            }
        }
    }
}
