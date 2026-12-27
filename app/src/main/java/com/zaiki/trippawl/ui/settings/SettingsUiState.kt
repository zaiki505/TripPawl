package com.zaiki.trippawl.ui.settings

import com.zaiki.trippawl.data.backup.BackupConfigState
import com.zaiki.trippawl.data.backup.LocalBackupFileUi
import com.zaiki.trippawl.data.backup.RestoreMode
import com.zaiki.trippawl.data.update.AppUpdateInfo
import com.zaiki.trippawl.domain.model.FuelEfficiencyUnit
import com.zaiki.trippawl.domain.model.MaintenanceMarkupMode
import com.zaiki.trippawl.domain.model.PricingSettings
import java.util.Locale

/** Lowest speed that can start a drive, so walking to the car never does. */
internal const val MIN_START_SPEED_KMH = 5.0

data class PairedBluetoothDeviceUi(
    val name: String,
    val address: String,
    val isAudioCar: Boolean
)

data class SettingsUiState(
    /** What is saved. Switches and choices change this at once. */
    val stored: PricingSettings = PricingSettings(),
    /** What is typed in the open sheet. It only reaches [stored] through that sheet's Save button. */
    val edits: SettingsEdits = SettingsEdits.from(PricingSettings()),
    val isLoaded: Boolean = false,
    val pairedBluetoothDevices: List<PairedBluetoothDeviceUi> = emptyList(),
    val bluetoothScanStatus: String? = null,
    val canNotify: Boolean = true,
    val statusMessage: String? = null,
    val isError: Boolean = false,
    // Backup & Restore (Local + Optional Google Drive)
    val restoreMode: RestoreMode = RestoreMode.MERGE,
    val backup: BackupConfigState = BackupConfigState(),
    val localBackupFiles: List<LocalBackupFileUi> = emptyList(),
    val isBackupBusy: Boolean = false,
    val backupStatusMessage: String? = null,
    val isBackupStatusError: Boolean = false,
    // GitHub App Updates
    val updateInfo: AppUpdateInfo? = null,
    val isCheckingForUpdate: Boolean = false,
    val updateCheckMessage: String? = null,
    val isUpdateCheckError: Boolean = false
) {
    /** Mileage as typed, in km/L, or 0 while it is not a usable number. */
    val editedKmPerLiter: Double
        get() = kmPerLiter(edits.fuelConsumption, stored.fuelEfficiencyUnit) ?: 0.0

    /** Fuel cost per km for what is typed so far. */
    val editedRatePerKm: Double
        get() {
            val price = edits.fuelPrice.toDoubleOrNull() ?: 0.0
            return if (editedKmPerLiter > 0.0) price / editedKmPerLiter else 0.0
        }

    fun withFreshEdits(): SettingsUiState =
        copy(edits = SettingsEdits.from(stored), statusMessage = null, isError = false)

    /** Whether the sheet shows anything to type right now. Some only do once their switch is on. */
    fun hasTypedFields(section: SettingsSection): Boolean = when (section) {
        SettingsSection.CARS_AND_FUEL,
        SettingsSection.WEAR_FEE,
        SettingsSection.CURRENCY -> true
        SettingsSection.SHORT_TRIPS -> stored.enableShortTripTier
        SettingsSection.AUTO_DRIVE -> stored.autoDetectDriveBluetooth
        SettingsSection.REMINDERS,
        SettingsSection.APPEARANCE,
        SettingsSection.BACKUP,
        SettingsSection.VERSION -> false
    }

    fun hasUnsavedEdits(section: SettingsSection): Boolean {
        if (!hasTypedFields(section)) return false
        val saved = SettingsEdits.from(stored)
        return when (section) {
            SettingsSection.CARS_AND_FUEL -> edits.carName.trim() != saved.carName ||
                differs(edits.fuelPrice, saved.fuelPrice) ||
                differs(edits.fuelConsumption, saved.fuelConsumption)
            SettingsSection.WEAR_FEE -> edits.wearFeeMode != saved.wearFeeMode ||
                differs(edits.wearFee, saved.wearFee)
            SettingsSection.SHORT_TRIPS -> differs(edits.shortTripLimit, saved.shortTripLimit) ||
                differs(edits.shortTripPrice, saved.shortTripPrice)
            SettingsSection.CURRENCY -> edits.currency.trim() != saved.currency
            SettingsSection.AUTO_DRIVE -> differs(edits.startSpeed, saved.startSpeed)
            SettingsSection.REMINDERS,
            SettingsSection.APPEARANCE,
            SettingsSection.BACKUP,
            SettingsSection.VERSION -> false
        }
    }

    /** Why the open sheet cannot be saved yet, or null when it can. */
    fun problemIn(section: SettingsSection): String? = when (section) {
        SettingsSection.CARS_AND_FUEL -> when {
            edits.fuelPrice.toDoubleOrNull() == null -> "Enter a fuel price."
            editedKmPerLiter <= 0.0 -> "Enter a fuel consumption above 0."
            else -> null
        }
        SettingsSection.WEAR_FEE ->
            if (edits.wearFee.toDoubleOrNull() == null) "Enter a wear fee, or 0 for none." else null
        SettingsSection.SHORT_TRIPS -> when {
            edits.shortTripLimit.toDoubleOrNull() == null -> "Enter how far a short trip goes."
            edits.shortTripPrice.toDoubleOrNull() == null -> "Enter what each passenger pays."
            else -> null
        }
        SettingsSection.AUTO_DRIVE -> {
            val speed = edits.startSpeed.toDoubleOrNull()
            if (speed == null || speed < MIN_START_SPEED_KMH) {
                "Enter a speed of at least ${plainNumber(MIN_START_SPEED_KMH)} km/h."
            } else {
                null
            }
        }
        else -> null
    }
}

/** Typed values that wait for a Save button, as text so half-finished numbers survive. */
data class SettingsEdits(
    val currency: String,
    val carName: String,
    val fuelPrice: String,
    val fuelConsumption: String,
    val wearFee: String,
    /** Waits with the number, because "0.10" means something else per km than as a percentage. */
    val wearFeeMode: MaintenanceMarkupMode,
    val shortTripLimit: String,
    val shortTripPrice: String,
    val startSpeed: String
) {
    companion object {
        fun from(settings: PricingSettings) = SettingsEdits(
            currency = settings.currencySymbol,
            carName = settings.vehicleName,
            fuelPrice = priceNumber(settings.fuelPricePerLiter),
            fuelConsumption = plainNumber(
                when (settings.fuelEfficiencyUnit) {
                    FuelEfficiencyUnit.KM_PER_LITER -> settings.vehicleMileageKmPerL
                    FuelEfficiencyUnit.LITERS_PER_100KM -> settings.litersPer100Km
                }
            ),
            wearFee = if (settings.maintenanceMarkupMode == MaintenanceMarkupMode.PERCENTAGE) {
                plainNumber(settings.maintenanceMarkup)
            } else {
                priceNumber(settings.maintenanceMarkup)
            },
            wearFeeMode = settings.maintenanceMarkupMode,
            shortTripLimit = plainNumber(settings.shortTripCutoffKm),
            shortTripPrice = priceNumber(settings.shortTripFlatRate),
            startSpeed = plainNumber(settings.autoDetectSpeedThresholdKmh)
        )
    }
}

/** Settings with the typed values of one [section] applied. Everything else stays as it is stored. */
internal fun PricingSettings.withEdits(section: SettingsSection, edits: SettingsEdits): PricingSettings =
    when (section) {
        SettingsSection.CARS_AND_FUEL -> copy(
            vehicleName = edits.carName.trim().ifEmpty { PricingSettings.DEFAULT_VEHICLE_NAME },
            fuelPricePerLiter = edits.fuelPrice.toDoubleOrNull() ?: fuelPricePerLiter,
            // L/100km is shown rounded, so converting an untouched value back would drift.
            vehicleMileageKmPerL = kmPerLiter(edits.fuelConsumption, fuelEfficiencyUnit)
                ?.takeIf { differs(edits.fuelConsumption, SettingsEdits.from(this).fuelConsumption) }
                ?: vehicleMileageKmPerL
        )
        SettingsSection.WEAR_FEE -> copy(
            maintenanceMarkup = edits.wearFee.toDoubleOrNull() ?: maintenanceMarkup,
            maintenanceMarkupMode = edits.wearFeeMode
        )
        SettingsSection.SHORT_TRIPS -> copy(
            shortTripCutoffKm = edits.shortTripLimit.toDoubleOrNull() ?: shortTripCutoffKm,
            shortTripFlatRate = edits.shortTripPrice.toDoubleOrNull() ?: shortTripFlatRate
        )
        SettingsSection.CURRENCY -> copy(
            currencySymbol = edits.currency.trim().ifEmpty { PricingSettings.DEFAULT_CURRENCY_SYMBOL }
        )
        SettingsSection.AUTO_DRIVE -> copy(
            autoDetectSpeedThresholdKmh = edits.startSpeed.toDoubleOrNull() ?: autoDetectSpeedThresholdKmh
        )
        SettingsSection.REMINDERS,
        SettingsSection.APPEARANCE,
        SettingsSection.BACKUP,
        SettingsSection.VERSION -> this
    }

private fun kmPerLiter(typed: String, unit: FuelEfficiencyUnit): Double? {
    val number = typed.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
    return when (unit) {
        FuelEfficiencyUnit.KM_PER_LITER -> number
        FuelEfficiencyUnit.LITERS_PER_100KM -> 100.0 / number
    }
}

private fun differs(typed: String, saved: String): Boolean =
    typed.toDoubleOrNull() != saved.toDoubleOrNull()

internal fun plainNumber(value: Double): String = value.toString().removeSuffix(".0")

/** Two decimals like any price, unless that would drop digits the user typed. */
private fun priceNumber(value: Double): String {
    val rounded = String.format(Locale.US, "%.2f", value)
    return if (rounded.toDouble() == value) rounded else plainNumber(value)
}
