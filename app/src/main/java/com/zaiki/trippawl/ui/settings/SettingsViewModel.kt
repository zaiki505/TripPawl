package com.zaiki.trippawl.ui.settings

import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothManager
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zaiki.trippawl.data.backup.AutoBackupFrequency
import com.zaiki.trippawl.data.backup.BackupRestoreManager
import com.zaiki.trippawl.data.backup.BackupRestoreSummary
import com.zaiki.trippawl.data.backup.LocalBackupFileUi
import com.zaiki.trippawl.data.backup.RestoreMode
import com.zaiki.trippawl.data.update.AppUpdateManager
import com.zaiki.trippawl.domain.model.FuelEfficiencyUnit
import com.zaiki.trippawl.domain.model.MaintenanceMarkupMode
import com.zaiki.trippawl.domain.model.PricingSettings
import com.zaiki.trippawl.domain.model.UnpaidReminderInterval
import com.zaiki.trippawl.domain.model.countLabel
import com.zaiki.trippawl.domain.repository.SettingsRepository
import com.zaiki.trippawl.reminder.ReminderResult
import com.zaiki.trippawl.reminder.UnpaidReminder
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val settingsRepository: SettingsRepository,
    private val backupRestoreManager: BackupRestoreManager,
    private val appUpdateManager: AppUpdateManager,
    private val unpaidReminder: UnpaidReminder
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        // Everything that loads only updates its own part of the state, so the order does not matter.
        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { stored ->
                _uiState.update { state ->
                    val next = state.copy(stored = stored, isLoaded = true)
                    if (state.isLoaded) next else next.withFreshEdits()
                }
            }
        }
        refreshLocalBackups()
    }

    /** Shows the change right away and stores it. For switches and choices, which have no Save button. */
    private fun applyNow(change: (PricingSettings) -> PricingSettings) {
        _uiState.update { it.copy(stored = change(it.stored), statusMessage = null, isError = false) }
        viewModelScope.launch { settingsRepository.updateSettings(change) }
    }

    private fun edit(change: SettingsEdits.() -> SettingsEdits) {
        _uiState.update { it.copy(edits = it.edits.change(), statusMessage = null, isError = false) }
    }

    /** Drops whatever was typed but not saved. */
    fun startEditing() {
        _uiState.update { it.withFreshEdits().copy(backupStatusMessage = null, isBackupStatusError = false) }
    }

    fun hasUnsavedEdits(section: SettingsSection): Boolean = _uiState.value.hasUnsavedEdits(section)

    /** Returns false, and says what is wrong, when something typed cannot be saved. */
    fun save(section: SettingsSection): Boolean {
        val state = _uiState.value
        val problem = state.problemIn(section)
        if (problem != null) {
            _uiState.update { it.copy(statusMessage = problem, isError = true) }
            return false
        }
        applyNow { it.withEdits(section, state.edits) }
        _uiState.update { it.withFreshEdits() }
        return true
    }

    // --- Cars and fuel ---

    fun selectVehicle(vehicleId: String) = changeVehicle { settings ->
        settings.effectiveVehicles.firstOrNull { it.id == vehicleId }
            ?.let(settings::withVehicleProfile)
            ?: settings
    }

    fun addVehicle() {
        val id = "car_${System.currentTimeMillis()}"
        changeVehicle { it.withNewVehicle(id) }
    }

    fun removeActiveVehicle() = changeVehicle { it.withoutActiveVehicle() }

    private fun changeVehicle(change: (PricingSettings) -> PricingSettings) {
        applyNow(change)
        _uiState.update { it.withFreshEdits() }
    }

    fun onVehicleNameChange(value: String) = edit { copy(carName = value) }

    fun onFuelTypeChange(fuelType: String) = applyNow { it.copy(preferredFuelType = fuelType) }

    fun onFuelEfficiencyUnitChange(unit: FuelEfficiencyUnit) {
        val before = _uiState.value
        if (before.stored.fuelEfficiencyUnit == unit) return
        val typed = before.edits.fuelConsumption
        val isUntouched = typed == SettingsEdits.from(before.stored).fuelConsumption
        applyNow { it.copy(fuelEfficiencyUnit = unit) }
        edit {
            val number = typed.toDoubleOrNull()?.takeIf { it > 0.0 }
            copy(
                fuelConsumption = when {
                    isUntouched -> SettingsEdits.from(_uiState.value.stored).fuelConsumption
                    number != null -> plainNumber(Math.round(100.0 / number * 100.0) / 100.0)
                    else -> typed
                }
            )
        }
    }

    fun onFuelPriceChange(value: String) = edit { copy(fuelPrice = filterDecimal(value)) }

    fun onFuelConsumptionChange(value: String) = edit { copy(fuelConsumption = filterDecimal(value)) }

    // --- Wear fee, short trips and currency ---

    fun onWearFeeChange(value: String) = edit { copy(wearFee = filterDecimal(value)) }

    fun onWearFeeModeChange(mode: MaintenanceMarkupMode) = edit { copy(wearFeeMode = mode) }

    fun onShortTripsEnabledChange(enabled: Boolean) = applyNow { it.copy(enableShortTripTier = enabled) }

    fun onShortTripLimitChange(value: String) = edit { copy(shortTripLimit = filterDecimal(value)) }

    fun onShortTripPriceChange(value: String) = edit { copy(shortTripPrice = filterDecimal(value)) }

    fun onCurrencyChange(value: String) = edit { copy(currency = value) }

    // --- Auto drive ---

    fun onAutoDriveChange(enabled: Boolean) = applyNow { it.copy(autoDetectDriveBluetooth = enabled) }

    fun onStartSpeedChange(value: String) = edit { copy(startSpeed = filterDecimal(value)) }

    fun refreshPairedBluetoothDevices() {
        val (devices, status) = loadBondedBluetoothDevices()
        _uiState.update { it.copy(pairedBluetoothDevices = devices, bluetoothScanStatus = status) }
    }

    fun toggleBluetoothDevice(device: PairedBluetoothDeviceUi) = applyNow { settings ->
        val isSelected = device.address in settings.triggerBluetoothAddresses ||
            settings.triggerBluetoothNames.any { it.equals(device.name, ignoreCase = true) }
        if (isSelected) {
            settings.copy(
                triggerBluetoothAddresses = settings.triggerBluetoothAddresses - device.address,
                triggerBluetoothNames = settings.triggerBluetoothNames.without(device.name)
            )
        } else {
            settings.copy(
                triggerBluetoothAddresses = settings.triggerBluetoothAddresses + device.address,
                triggerBluetoothNames = settings.triggerBluetoothNames +
                    setOf(device.name).filter { it.isNotBlank() }
            )
        }
    }

    fun addCustomBluetoothDeviceName(rawName: String) {
        val name = rawName.trim()
        if (name.isEmpty()) return
        applyNow { it.copy(triggerBluetoothNames = it.triggerBluetoothNames + name) }
    }

    fun removeCustomBluetoothDeviceName(name: String) {
        val addresses = _uiState.value.pairedBluetoothDevices
            .filter { it.name.equals(name, ignoreCase = true) }
            .map { it.address }
            .toSet()
        applyNow {
            it.copy(
                triggerBluetoothAddresses = it.triggerBluetoothAddresses - addresses,
                triggerBluetoothNames = it.triggerBluetoothNames.without(name)
            )
        }
    }

    fun clearSelectedBluetoothDevices() = applyNow {
        it.copy(triggerBluetoothAddresses = emptySet(), triggerBluetoothNames = emptySet())
    }

    private fun Set<String>.without(name: String): Set<String> =
        filterNotTo(mutableSetOf()) { it.equals(name, ignoreCase = true) }

    @SuppressLint("MissingPermission")
    private fun loadBondedBluetoothDevices(): Pair<List<PairedBluetoothDeviceUi>, String?> {
        return try {
            val btManager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = btManager?.adapter
            if (adapter == null) {
                emptyList<PairedBluetoothDeviceUi>() to "Bluetooth is not supported on this device."
            } else if (!adapter.isEnabled) {
                emptyList<PairedBluetoothDeviceUi>() to "Bluetooth is off. Turn it on, or add your car by name below."
            } else {
                val bonded = adapter.bondedDevices.orEmpty().map { device ->
                    val majorClass = runCatching { device.bluetoothClass?.majorDeviceClass }.getOrNull()
                    val isAudioCar = majorClass == BluetoothClass.Device.Major.AUDIO_VIDEO
                    val safeName = runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() }
                        ?: "Bluetooth (${device.address})"
                    PairedBluetoothDeviceUi(
                        name = safeName,
                        address = device.address,
                        isAudioCar = isAudioCar
                    )
                }.sortedWith(
                    compareByDescending<PairedBluetoothDeviceUi> { it.isAudioCar }
                        .thenBy { it.name.lowercase(Locale.US) }
                )
                val statusMsg = if (bonded.isEmpty()) {
                    "No paired devices found. Pair your car in Android settings first."
                } else {
                    if (bonded.size == 1) "Found 1 paired device." else "Found ${bonded.size} paired devices."
                }
                bonded to statusMsg
            }
        } catch (_: SecurityException) {
            emptyList<PairedBluetoothDeviceUi>() to "Bluetooth permission is off. Tap 'Scan paired devices' to allow it, or turn on Nearby devices for TripPawl in Android settings."
        } catch (e: Exception) {
            emptyList<PairedBluetoothDeviceUi>() to null
        }
    }

    // --- Payment reminders ---

    fun onRemindersEnabledChange(enabled: Boolean) = applyNow { it.copy(unpaidReminderEnabled = enabled) }

    fun onReminderIntervalChange(interval: UnpaidReminderInterval) =
        applyNow { it.copy(unpaidReminderInterval = interval) }

    fun sendTestReminder() {
        viewModelScope.launch {
            val result = unpaidReminder.send()
            _uiState.update {
                it.copy(
                    statusMessage = when (result) {
                        is ReminderResult.Sent -> "Test reminder sent for ${countLabel(result.unpaidTripCount, "unpaid trip")}."
                        ReminderResult.NothingUnpaid -> "Everyone has paid, so there is nothing to remind you about."
                        ReminderResult.NotificationsOff -> "Notifications are off, so the reminder could not be shown."
                    },
                    isError = result == ReminderResult.NotificationsOff
                )
            }
        }
    }

    /** Android can turn notifications off at any time without telling the app. */
    fun refreshNotificationAccess() {
        val canNotify = unpaidReminder.canNotify()
        // Coming back with a different answer makes a message about the old one wrong.
        _uiState.update {
            if (it.canNotify == canNotify) it else it.copy(canNotify = canNotify, statusMessage = null, isError = false)
        }
    }

    // --- Appearance ---

    fun onThemeChange(isDark: Boolean) {
        _uiState.update { it.copy(stored = it.stored.copy(isDarkTheme = isDark)) }
        viewModelScope.launch { settingsRepository.toggleDarkTheme(isDark) }
    }

    fun onGlassFrostChange(frost: Float) {
        viewModelScope.launch { settingsRepository.setGlassFrost(frost) }
    }

    // --- Backup and restore ---

    fun refreshLocalBackups() {
        viewModelScope.launch {
            val files = backupRestoreManager.listLocalBackups()
            _uiState.update {
                it.copy(localBackupFiles = files, backup = backupRestoreManager.getBackupConfig())
            }
        }
    }

    fun onRestoreModeChange(mode: RestoreMode) {
        _uiState.update { it.copy(restoreMode = mode, backupStatusMessage = null, isBackupStatusError = false) }
    }

    fun onAutoBackupFrequencyChange(frequency: AutoBackupFrequency) {
        val config = backupRestoreManager.updateBackupConfig(autoBackupFrequency = frequency)
        _uiState.update { it.copy(backup = config, backupStatusMessage = null, isBackupStatusError = false) }
    }

    fun onAutoBackupChange(enabled: Boolean) {
        val config = backupRestoreManager.updateBackupConfig(autoLocalBackupEnabled = enabled)
        _uiState.update { it.copy(backup = config, backupStatusMessage = null, isBackupStatusError = false) }
        if (enabled) {
            viewModelScope.launch {
                backupRestoreManager.createLocalSnapshotBackup(isAutoBackup = true)
                refreshLocalBackups()
            }
        }
    }

    fun onGoogleDriveChange(enabled: Boolean) {
        val config = backupRestoreManager.updateBackupConfig(googleDriveEnabled = enabled)
        _uiState.update { it.copy(backup = config, backupStatusMessage = null, isBackupStatusError = false) }
    }

    fun createLocalSnapshotNow() = runBackupTask("Could not save the backup") {
        backupRestoreManager.createLocalSnapshotBackup(isAutoBackup = false).map { created ->
            "Backup saved: ${countLabel(created.ridersCount, "rider")}, ${countLabel(created.tripsCount, "trip")}."
        }
    }

    fun restoreFromLocalSnapshot(file: LocalBackupFileUi) {
        val mode = _uiState.value.restoreMode
        runBackupTask("Could not restore the backup") {
            backupRestoreManager.restoreFromLocalFile(file.filePath, mode).map { "Restored ${it.contents()}." }
        }
    }

    fun deleteLocalSnapshot(file: LocalBackupFileUi) = runBackupTask("Could not delete the backup") {
        if (backupRestoreManager.deleteLocalBackupFile(file.filePath)) {
            Result.success("Backup deleted.")
        } else {
            Result.failure(IllegalStateException("the file could not be removed"))
        }
    }

    fun exportBackupToDocumentUri(uri: Uri, isGoogleDriveTarget: Boolean) =
        runBackupTask("Could not export the backup") {
            backupRestoreManager.exportBackupToUri(uri, isGoogleDriveTarget = isGoogleDriveTarget)
                .map { "Backed up ${it.contents()} to ${it.sourceLabel}." }
        }

    fun restoreBackupFromDocumentUri(uri: Uri, sourceLabel: String) {
        val mode = _uiState.value.restoreMode
        runBackupTask("Could not restore the backup") {
            backupRestoreManager.restoreBackupFromUri(uri, mode = mode, sourceLabel = sourceLabel)
                .map { "Restored ${it.contents()} from ${it.sourceLabel}." }
        }
    }

    private fun BackupRestoreSummary.contents(): String =
        "${countLabel(ridersCount, "rider")} and ${countLabel(tripsCount, "trip")}"

    /** Runs [task], then shows its message or why it failed, with the backup list as it is afterwards. */
    private fun runBackupTask(failure: String, task: suspend () -> Result<String>) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBackupBusy = true, backupStatusMessage = null, isBackupStatusError = false) }
            val result = task()
            val files = backupRestoreManager.listLocalBackups()
            _uiState.update {
                it.copy(
                    isBackupBusy = false,
                    backup = backupRestoreManager.getBackupConfig(),
                    localBackupFiles = files,
                    backupStatusMessage = result.getOrElse { error -> "$failure: ${error.message}" },
                    isBackupStatusError = result.isFailure
                )
            }
        }
    }

    // --- App version ---

    fun checkForUpdates() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingForUpdate = true, updateCheckMessage = "Checking for updates...", isUpdateCheckError = false) }
            appUpdateManager.checkForUpdates().fold(
                onSuccess = { info ->
                    val msg = if (info.isUpdateAvailable) {
                        "New version v${info.latestVersion} available!"
                    } else {
                        "You have the latest version (v${info.currentVersion})"
                    }
                    _uiState.update { it.copy(isCheckingForUpdate = false, updateInfo = info, updateCheckMessage = msg) }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isCheckingForUpdate = false,
                            updateCheckMessage = "Could not check for updates: ${err.localizedMessage ?: "network error"}",
                            isUpdateCheckError = true
                        )
                    }
                }
            )
        }
    }

    fun downloadOrInstallUpdate() {
        val info = _uiState.value.updateInfo ?: return
        val apk = info.apkDownloadUrl
        if (!apk.isNullOrBlank()) {
            runCatching {
                appUpdateManager.startDownloadViaManager(apk, info.latestVersion)
                _uiState.update { it.copy(updateCheckMessage = "Downloading APK to Downloads folder...") }
            }.onFailure {
                appUpdateManager.openReleaseOrDownloadInBrowser(apk)
            }
        } else {
            appUpdateManager.openReleaseOrDownloadInBrowser(info.releasePageUrl)
        }
    }

    fun openGitHubReleasesPage() {
        val url = _uiState.value.updateInfo?.releasePageUrl ?: AppUpdateManager.REPO_HTML_URL
        appUpdateManager.openReleaseOrDownloadInBrowser(url)
    }

    // --- Whole page ---

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null, isError = false) }
    }

    fun resetDefaults() {
        viewModelScope.launch {
            settingsRepository.resetToDefaults()
            _uiState.update { it.copy(statusMessage = "Settings are back to their defaults.", isError = false) }
        }
    }

    private fun filterDecimal(raw: String): String {
        // Some keyboards only offer a comma as the decimal key.
        val cleaned = raw.replace(',', '.').filter { it.isDigit() || it == '.' }
        val firstDot = cleaned.indexOf('.')
        return if (firstDot == -1) cleaned
        else cleaned.substring(0, firstDot + 1) + cleaned.substring(firstDot + 1).replace(".", "")
    }
}
