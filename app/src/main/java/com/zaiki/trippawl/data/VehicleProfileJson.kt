package com.zaiki.trippawl.data

import com.zaiki.trippawl.domain.model.FuelEfficiencyUnit
import com.zaiki.trippawl.domain.model.MaintenanceMarkupMode
import com.zaiki.trippawl.domain.model.PricingSettings
import com.zaiki.trippawl.domain.model.VehicleProfile
import org.json.JSONArray
import org.json.JSONObject

/** Cars as JSON, in the one format that both the stored settings and the backups use. */
internal fun List<VehicleProfile>.toJsonArray(): JSONArray = JSONArray().also { array ->
    forEach { car ->
        array.put(
            JSONObject().apply {
                put("id", car.id)
                put("name", car.name)
                put("preferredFuelType", car.preferredFuelType)
                put("fuelEfficiencyUnit", car.fuelEfficiencyUnit.name)
                put("fuelPricePerLiter", car.fuelPricePerLiter)
                put("vehicleMileageKmPerL", car.vehicleMileageKmPerL)
                put("maintenanceMarkup", car.maintenanceMarkup)
                put("maintenanceMarkupMode", car.maintenanceMarkupMode.name)
            }
        )
    }
}

internal fun JSONArray.toVehicleProfiles(): List<VehicleProfile> =
    (0 until length()).mapNotNull { index -> optJSONObject(index)?.toVehicleProfile(fallbackId = "car_$index") }

private fun JSONObject.toVehicleProfile(fallbackId: String): VehicleProfile = VehicleProfile(
    id = optString("id").ifBlank { fallbackId },
    name = optString("name").ifBlank { PricingSettings.DEFAULT_VEHICLE_NAME },
    preferredFuelType = optString("preferredFuelType").ifBlank { PricingSettings.DEFAULT_PREFERRED_FUEL_TYPE },
    fuelEfficiencyUnit = runCatching { FuelEfficiencyUnit.valueOf(optString("fuelEfficiencyUnit")) }
        .getOrDefault(FuelEfficiencyUnit.KM_PER_LITER),
    fuelPricePerLiter = optDouble("fuelPricePerLiter", PricingSettings.DEFAULT_FUEL_PRICE_PER_LITER)
        .coerceAtLeast(0.0),
    vehicleMileageKmPerL = optDouble("vehicleMileageKmPerL", PricingSettings.DEFAULT_VEHICLE_MILEAGE_KM_PER_L)
        .coerceAtLeast(0.1),
    maintenanceMarkup = optDouble("maintenanceMarkup", PricingSettings.DEFAULT_MAINTENANCE_MARKUP)
        .coerceAtLeast(0.0),
    maintenanceMarkupMode = runCatching { MaintenanceMarkupMode.valueOf(optString("maintenanceMarkupMode")) }
        .getOrDefault(MaintenanceMarkupMode.PER_KM)
)
