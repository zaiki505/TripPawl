package com.zaiki.trippawl.domain.repository

import com.zaiki.trippawl.domain.model.PricingSettings
import kotlinx.coroutines.flow.Flow

/**
 * Repository contract for reading and updating pricing rules and theme preferences.
 */
interface SettingsRepository {
    val settingsFlow: Flow<PricingSettings>

    /** Applies [change] to the stored settings in one step and returns the result. */
    suspend fun updateSettings(change: (PricingSettings) -> PricingSettings): PricingSettings
    suspend fun toggleDarkTheme(isDark: Boolean)
    suspend fun setGlassFrost(frost: Float)
    suspend fun resetToDefaults()
    suspend fun setLastUnpaidReminderTimestamp(timestamp: Long)
}
