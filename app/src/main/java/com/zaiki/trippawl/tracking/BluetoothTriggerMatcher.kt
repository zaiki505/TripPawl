package com.zaiki.trippawl.tracking

import android.bluetooth.BluetoothClass
import com.zaiki.trippawl.domain.model.PricingSettings

/**
 * Whether a Bluetooth device may start or stop drive tracking.
 *
 * With devices picked in Settings, only those match. Otherwise any audio device does. An unknown
 * [majorClass] never matches: treating it as a car let any gadget, such as a watch, control a drive.
 */
internal fun PricingSettings.isDriveTriggerDevice(
    address: String?,
    name: String?,
    majorClass: Int?
): Boolean {
    val hasPickedDevices = triggerBluetoothAddresses.isNotEmpty() || triggerBluetoothNames.isNotEmpty()
    if (!hasPickedDevices) return majorClass == BluetoothClass.Device.Major.AUDIO_VIDEO

    val matchesAddress = !address.isNullOrBlank() &&
        triggerBluetoothAddresses.any { it.equals(address, ignoreCase = true) }
    val matchesName = !name.isNullOrBlank() &&
        triggerBluetoothNames.any { it.equals(name, ignoreCase = true) }
    return matchesAddress || matchesName
}
