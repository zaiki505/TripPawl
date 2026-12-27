package com.zaiki.trippawl.data.repository

import com.zaiki.trippawl.data.datastore.SettingsDataStore
import com.zaiki.trippawl.domain.model.PricingSettings
import com.zaiki.trippawl.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Concrete implementation of [SettingsRepository] backed by [SettingsDataStore].
 */
@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val settingsDataStore: SettingsDataStore
) : SettingsRepository {

    override val settingsFlow: Flow<PricingSettings> = settingsDataStore.settingsFlow

    override suspend fun updateSettings(change: (PricingSettings) -> PricingSettings): PricingSettings =
        settingsDataStore.updateSettings(change)

    override suspend fun toggleDarkTheme(isDark: Boolean) {
        settingsDataStore.setDarkTheme(isDark)
    }

    override suspend fun setGlassFrost(frost: Float) {
        settingsDataStore.setGlassFrost(frost)
    }

    override suspend fun resetToDefaults() {
        settingsDataStore.resetToDefaults()
    }

    override suspend fun setLastUnpaidReminderTimestamp(timestamp: Long) {
        settingsDataStore.setLastUnpaidReminderTimestamp(timestamp)
    }
}
