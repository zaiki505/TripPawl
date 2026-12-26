package com.zaiki.trippawl.tracking

import android.Manifest
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.zaiki.trippawl.domain.repository.SettingsRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * BroadcastReceiver that monitors Car Bluetooth connection state for automated drive tracking:
 * - On Connect: marks the target Bluetooth device as connected and arms the speed monitor.
 *   Auto-drive starts ONLY when BOTH conditions are met: connected to the set Bluetooth device
 *   AND vehicle speed exceeds the configured speed threshold.
 * - On Disconnect: clears Bluetooth connection state and stops active drive recording.
 */
@AndroidEntryPoint
class CarBluetoothReceiver : BroadcastReceiver() {

    @Inject
    lateinit var driveTrackingManager: DriveTrackingManager

    @Inject
    lateinit var settingsRepository: SettingsRepository

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val settings = settingsRepository.settingsFlow.first()
                if (!settings.autoDetectDriveBluetooth) return@launch

                @Suppress("DEPRECATION")
                val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                val deviceAddress = device?.address

                // Android 12+ guards a device's name and type behind BLUETOOTH_CONNECT. Without it the
                // address is all there is, so only a device the user picked can be recognised.
                val deviceName: String?
                val majorClass: Int?
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                    PackageManager.PERMISSION_GRANTED
                ) {
                    deviceName = device?.name
                    majorClass = device?.bluetoothClass?.majorDeviceClass
                } else {
                    deviceName = null
                    majorClass = null
                }

                if (!settings.isDriveTriggerDevice(deviceAddress, deviceName, majorClass)) return@launch

                val label = deviceName?.takeIf { it.isNotBlank() } ?: deviceAddress ?: "Car Bluetooth"

                when (action) {
                    BluetoothDevice.ACTION_ACL_CONNECTED -> {
                        driveTrackingManager.onCarBluetoothConnected(
                            deviceLabel = label,
                            deviceAddress = deviceAddress,
                            deviceName = deviceName
                        )
                    }
                    BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                        driveTrackingManager.onCarBluetoothDisconnected()
                    }
                    BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED,
                    BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED -> {
                        val state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1)
                        if (state == BluetoothProfile.STATE_CONNECTED) {
                            driveTrackingManager.onCarBluetoothConnected(
                                deviceLabel = label,
                                deviceAddress = deviceAddress,
                                deviceName = deviceName
                            )
                        } else if (state == BluetoothProfile.STATE_DISCONNECTED) {
                            driveTrackingManager.onCarBluetoothDisconnected()
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
