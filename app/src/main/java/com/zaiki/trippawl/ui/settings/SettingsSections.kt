package com.zaiki.trippawl.ui.settings

import com.zaiki.trippawl.BuildConfig
import com.zaiki.trippawl.domain.model.MaintenanceMarkupMode
import com.zaiki.trippawl.domain.model.formatMoney
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** One row of the Settings list, and the sheet it opens. */
enum class SettingsSection(val title: String) {
    CARS_AND_FUEL("Cars and fuel"),
    WEAR_FEE("Wear fee"),
    SHORT_TRIPS("Short trips"),
    CURRENCY("Currency"),
    AUTO_DRIVE("Auto drive"),
    REMINDERS("Payment reminders"),
    APPEARANCE("Appearance"),
    BACKUP("Backup and restore"),
    VERSION("Version")
}

internal enum class SettingsGroup(val title: String, val sections: List<SettingsSection>) {
    PRICING(
        "Pricing",
        listOf(
            SettingsSection.CARS_AND_FUEL,
            SettingsSection.WEAR_FEE,
            SettingsSection.SHORT_TRIPS,
            SettingsSection.CURRENCY
        )
    ),
    AUTOMATION("Automation", listOf(SettingsSection.AUTO_DRIVE, SettingsSection.REMINDERS)),
    APP("App", listOf(SettingsSection.APPEARANCE, SettingsSection.BACKUP, SettingsSection.VERSION))
}

/** The current value of [section], shown under its title so most visits need no tap. */
internal fun SettingsUiState.summaryOf(section: SettingsSection): String = with(stored) {
    when (section) {
        SettingsSection.CARS_AND_FUEL -> "$vehicleName · ${formatMoney(currencySymbol, ratePerKm)}/km"
        SettingsSection.WEAR_FEE -> when {
            maintenanceMarkup <= 0.0 -> "None"
            maintenanceMarkupMode == MaintenanceMarkupMode.PER_KM ->
                "${formatMoney(currencySymbol, maintenanceMarkup)} per km"
            maintenanceMarkupMode == MaintenanceMarkupMode.FLAT_PER_TRIP ->
                "${formatMoney(currencySymbol, maintenanceMarkup)} per trip"
            else -> "${plainNumber(maintenanceMarkup)}% of fuel"
        }
        SettingsSection.SHORT_TRIPS -> if (enableShortTripTier) {
            "${formatMoney(currencySymbol, shortTripFlatRate)} each, up to ${plainNumber(shortTripCutoffKm)} km"
        } else {
            "Priced by distance"
        }
        SettingsSection.CURRENCY -> currencySymbol
        SettingsSection.AUTO_DRIVE -> if (autoDetectDriveBluetooth) {
            "With car Bluetooth, above ${plainNumber(autoDetectSpeedThresholdKmh)} km/h"
        } else {
            "Off"
        }
        SettingsSection.REMINDERS ->
            when {
                !unpaidReminderEnabled -> "Off"
                !canNotify -> "Notifications are off"
                else -> "Every ${unpaidReminderInterval.label.lowercase()}"
            }
        SettingsSection.APPEARANCE ->
            "${if (isDarkTheme) "Dark" else "Light"} · ${(glassFrost * 100).roundToInt()}% frosted glass"
        SettingsSection.BACKUP -> when {
            localBackupFiles.isEmpty() -> "No backups yet"
            else -> "${localBackupFiles.size} saved · last ${shortDate(localBackupFiles.maxOf { it.createdAtMillis })}"
        }
        SettingsSection.VERSION -> {
            val update = updateInfo?.takeIf { it.isUpdateAvailable }
            if (update != null) "${update.latestVersion} is available" else BuildConfig.VERSION_NAME
        }
    }
}

private fun shortDate(millis: Long): String = SimpleDateFormat("d MMM, HH:mm", Locale.US).format(Date(millis))
