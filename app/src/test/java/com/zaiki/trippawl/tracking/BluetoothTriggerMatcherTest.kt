package com.zaiki.trippawl.tracking

import android.bluetooth.BluetoothClass
import com.zaiki.trippawl.domain.model.PricingSettings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BluetoothTriggerMatcherTest {

    private val audio = BluetoothClass.Device.Major.AUDIO_VIDEO
    private val carAddress = "AA:BB:CC:DD:EE:FF"

    @Test
    fun `without a picked device only audio devices match`() {
        val settings = PricingSettings()
        assertTrue(settings.isDriveTriggerDevice(carAddress, "Myvi BT", audio))
        assertFalse(settings.isDriveTriggerDevice(carAddress, "Watch", BluetoothClass.Device.Major.WEARABLE))
    }

    @Test
    fun `unknown device type never matches without a picked device`() {
        assertFalse(PricingSettings().isDriveTriggerDevice(carAddress, null, null))
    }

    @Test
    fun `picked address matches even when name and type cannot be read`() {
        val settings = PricingSettings(triggerBluetoothAddresses = setOf(carAddress))
        assertTrue(settings.isDriveTriggerDevice(carAddress.lowercase(), null, null))
        assertFalse(settings.isDriveTriggerDevice("11:22:33:44:55:66", "Earphones", audio))
    }

    @Test
    fun `picked name matches in any letter case`() {
        val settings = PricingSettings(triggerBluetoothNames = setOf("Myvi BT"))
        assertTrue(settings.isDriveTriggerDevice(null, "MYVI bt", null))
        assertFalse(settings.isDriveTriggerDevice(null, "", null))
    }
}
