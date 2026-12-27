package com.zaiki.trippawl.ui.settings

import com.zaiki.trippawl.domain.model.FuelEfficiencyUnit
import com.zaiki.trippawl.domain.model.MaintenanceMarkupMode
import com.zaiki.trippawl.domain.model.PricingSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsUiStateTest {

    private val stored = PricingSettings()

    private fun stateOf(settings: PricingSettings = stored, change: SettingsEdits.() -> SettingsEdits = { this }) =
        SettingsUiState(stored = settings, edits = SettingsEdits.from(settings).change())

    @Test
    fun `nothing is unsaved until something is typed`() {
        SettingsSection.entries.forEach { assertFalse(it.name, stateOf().hasUnsavedEdits(it)) }
        assertFalse(stateOf { copy(fuelPrice = "1.990") }.hasUnsavedEdits(SettingsSection.CARS_AND_FUEL))
    }

    @Test
    fun `typing only marks its own sheet as unsaved`() {
        val state = stateOf { copy(fuelPrice = "2.05") }
        val unsaved = SettingsSection.entries.filter { state.hasUnsavedEdits(it) }
        assertEquals(listOf(SettingsSection.CARS_AND_FUEL), unsaved)
    }

    @Test
    fun `an empty number is unsaved and cannot be saved`() {
        val state = stateOf { copy(fuelPrice = "", wearFee = ".", startSpeed = "3") }
        assertTrue(state.hasUnsavedEdits(SettingsSection.CARS_AND_FUEL))
        assertNotNull(state.problemIn(SettingsSection.CARS_AND_FUEL))
        assertNotNull(state.problemIn(SettingsSection.WEAR_FEE))
        assertNotNull(state.problemIn(SettingsSection.AUTO_DRIVE))
        assertNull(state.problemIn(SettingsSection.SHORT_TRIPS))
    }

    @Test
    fun `saving one sheet leaves what is typed elsewhere alone`() {
        val edits = SettingsEdits.from(stored).copy(wearFee = "10", wearFeeMode = MaintenanceMarkupMode.PERCENTAGE, currency = "S$")
        val saved = stored.withEdits(SettingsSection.WEAR_FEE, edits)
        assertEquals(stored.copy(maintenanceMarkup = 10.0, maintenanceMarkupMode = MaintenanceMarkupMode.PERCENTAGE), saved)
    }

    @Test
    fun `renaming a car measured in litres does not change its mileage`() {
        val settings = stored.copy(vehicleMileageKmPerL = 12.34, fuelEfficiencyUnit = FuelEfficiencyUnit.LITERS_PER_100KM)
        val edits = SettingsEdits.from(settings).copy(carName = "Myvi")
        val saved = settings.withEdits(SettingsSection.CARS_AND_FUEL, edits)
        assertEquals("Myvi", saved.vehicleName)
        assertEquals(12.34, saved.vehicleMileageKmPerL, 0.0)
    }

    @Test
    fun `prices show two decimals without dropping any`() {
        val edits = SettingsEdits.from(stored.copy(fuelPricePerLiter = 2.4, maintenanceMarkup = 0.125))
        assertEquals("2.40", edits.fuelPrice)
        assertEquals("0.125", edits.wearFee)
        assertEquals("12", edits.fuelConsumption)
    }

    @Test
    fun `hidden fields never hold up closing a sheet`() {
        val settings = stored.copy(enableShortTripTier = false, autoDetectDriveBluetooth = false)
        val state = stateOf(settings) { copy(shortTripPrice = "", startSpeed = "") }
        assertFalse(state.hasUnsavedEdits(SettingsSection.SHORT_TRIPS))
        assertFalse(state.hasUnsavedEdits(SettingsSection.AUTO_DRIVE))
    }

    @Test
    fun `cars can be added and removed but never all of them`() {
        val two = stored.withNewVehicle("b")
        assertEquals(listOf("My Car", "Car 2"), two.savedVehicles.map { it.name })
        assertEquals("b", two.activeVehicleId)
        val one = two.withoutActiveVehicle()
        assertEquals("My Car", one.vehicleName)
        assertEquals(listOf("My Car"), one.savedVehicles.map { it.name })
        assertEquals(one, one.withoutActiveVehicle())
    }

    @Test
    fun `rows show the current value`() {
        val state = stateOf()
        assertEquals("My Car · RM 0.17/km", state.summaryOf(SettingsSection.CARS_AND_FUEL))
        assertEquals("RM 0.10 per km", state.summaryOf(SettingsSection.WEAR_FEE))
        assertEquals("RM 3.00 each, up to 10 km", state.summaryOf(SettingsSection.SHORT_TRIPS))
        assertEquals("With car Bluetooth, above 15 km/h", state.summaryOf(SettingsSection.AUTO_DRIVE))
        assertEquals("Every 7 days", state.summaryOf(SettingsSection.REMINDERS))
        assertEquals("No backups yet", state.summaryOf(SettingsSection.BACKUP))
        val off = stateOf(stored.copy(maintenanceMarkup = 0.0, unpaidReminderEnabled = false))
        assertEquals("None", off.summaryOf(SettingsSection.WEAR_FEE))
        assertEquals("Off", off.summaryOf(SettingsSection.REMINDERS))
        assertEquals("Notifications are off", state.copy(canNotify = false).summaryOf(SettingsSection.REMINDERS))
    }
}
