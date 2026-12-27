package com.zaiki.trippawl.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.zaiki.trippawl.BuildConfig
import com.zaiki.trippawl.data.backup.AutoBackupFrequency
import com.zaiki.trippawl.data.backup.RestoreMode
import com.zaiki.trippawl.domain.model.FuelEfficiencyUnit
import com.zaiki.trippawl.domain.model.MaintenanceMarkupMode
import com.zaiki.trippawl.domain.model.UnpaidReminderInterval
import com.zaiki.trippawl.ui.components.ZaikiConfirmDialog
import com.zaiki.trippawl.ui.components.ZaikiDetailPanel
import com.zaiki.trippawl.ui.components.ZaikiFilterChip
import com.zaiki.trippawl.ui.components.ZaikiFormField
import com.zaiki.trippawl.ui.components.ZaikiFormStatusBanner
import com.zaiki.trippawl.ui.components.ZaikiHairlineDivider
import com.zaiki.trippawl.ui.components.ZaikiPrimaryButton
import com.zaiki.trippawl.ui.components.ZaikiSecondaryButton
import com.zaiki.trippawl.ui.components.ZaikiSheetCloseButton
import com.zaiki.trippawl.domain.model.formatMoney
import com.zaiki.trippawl.ui.glass.KeepFocusOffScrollEdges
import com.zaiki.trippawl.ui.glass.LocalGlassAppearance
import com.zaiki.trippawl.ui.glass.ZaikiGlassSegments
import com.zaiki.trippawl.ui.glass.ZaikiGlassSheet
import com.zaiki.trippawl.ui.glass.ZaikiGlassSlider
import com.zaiki.trippawl.ui.glass.ZaikiGlassSwitch
import com.zaiki.trippawl.ui.glass.blurredScrollEdges
import com.zaiki.trippawl.ui.theme.ZaikiDimens
import com.zaiki.trippawl.ui.theme.ZaikiRadii
import com.zaiki.trippawl.ui.theme.ZaikiThemeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

private val FuelTypes = listOf("RON 95", "RON 97", "Diesel", "Hybrid / EV")

private const val MaxReleaseNotes = 200

/** The keyboard resizes the sheet on every frame, so wait until it stops. */
private const val ViewportSettleMillis = 60L

/** Scroll position of the open sheet, for fields that have to stay in view. */
private val LocalSheetScroll = compositionLocalOf<ScrollState?> { null }

/** Something that needs a yes first. */
private data class PendingConfirmation(
    val title: String,
    val message: String,
    val confirmLabel: String,
    val dismissLabel: String = "Cancel",
    val onConfirm: () -> Unit
)

/** The sheet behind one row of the Settings list. Closing it with something unsaved asks first. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsSheet(
    section: SettingsSection,
    uiState: SettingsUiState,
    viewModel: SettingsViewModel,
    onClosed: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var confirmation by remember { mutableStateOf<PendingConfirmation?>(null) }
    var isDiscardDialogOpen by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target ->
            val mayMove = target != SheetValue.Hidden || !viewModel.hasUnsavedEdits(section)
            if (!mayMove) isDiscardDialogOpen = true
            mayMove
        }
    )
    val slideAway: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onClosed() }
    }
    val requestClose: () -> Unit = {
        if (viewModel.hasUnsavedEdits(section)) isDiscardDialogOpen = true else slideAway()
    }

    ZaikiGlassSheet(onDismissRequest = onClosed, sheetState = sheetState) {
        BackHandler(onBack = requestClose)
        Column(modifier = Modifier.fillMaxWidth().imePadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ZaikiDimens.ScreenHorizontal)
                    .padding(top = 2.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = section.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = ZaikiThemeTokens.colors.textPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
                ZaikiSheetCloseButton(onClick = requestClose)
            }

            KeepFocusOffScrollEdges {
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .blurredScrollEdges(scrollState)
                        .verticalScroll(scrollState)
                        .padding(horizontal = ZaikiDimens.ScreenHorizontal)
                        .padding(top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CompositionLocalProvider(LocalSheetScroll provides scrollState) {
                        when (section) {
                            SettingsSection.CARS_AND_FUEL ->
                                CarsAndFuelContent(uiState, viewModel, onConfirmFirst = { confirmation = it })
                            SettingsSection.WEAR_FEE -> WearFeeContent(uiState, viewModel)
                            SettingsSection.SHORT_TRIPS -> ShortTripsContent(uiState, viewModel)
                            SettingsSection.CURRENCY -> CurrencyContent(uiState, viewModel)
                            SettingsSection.AUTO_DRIVE -> AutoDriveContent(uiState, viewModel)
                            SettingsSection.REMINDERS -> RemindersContent(uiState, viewModel)
                            SettingsSection.APPEARANCE -> AppearanceContent(uiState, viewModel)
                            SettingsSection.BACKUP ->
                                BackupContent(uiState, viewModel, onConfirmFirst = { confirmation = it })
                            SettingsSection.VERSION -> VersionContent(uiState, viewModel)
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .padding(horizontal = ZaikiDimens.ScreenHorizontal)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ZaikiFormStatusBanner(message = uiState.statusMessage, isError = uiState.isError)
                if (uiState.hasTypedFields(section)) {
                    ZaikiPrimaryButton(
                        text = "Save",
                        enabled = uiState.hasUnsavedEdits(section),
                        onClick = { if (viewModel.save(section)) slideAway() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        confirmation?.let { pending ->
            ZaikiConfirmDialog(
                title = pending.title,
                message = pending.message,
                confirmLabel = pending.confirmLabel,
                dismissLabel = pending.dismissLabel,
                onConfirm = {
                    confirmation = null
                    pending.onConfirm()
                },
                onDismiss = { confirmation = null }
            )
        }
        if (isDiscardDialogOpen) {
            ZaikiConfirmDialog(
                title = "Discard your changes?",
                message = "Your changes have not been saved.",
                confirmLabel = "Discard",
                dismissLabel = "Keep editing",
                onConfirm = {
                    isDiscardDialogOpen = false
                    viewModel.startEditing()
                    slideAway()
                },
                onDismiss = { isDiscardDialogOpen = false }
            )
        }
    }
}

@Composable
private fun CarsAndFuelContent(
    uiState: SettingsUiState,
    viewModel: SettingsViewModel,
    onConfirmFirst: (PendingConfirmation) -> Unit
) {
    val colors = ZaikiThemeTokens.colors
    val stored = uiState.stored
    val vehicles = stored.effectiveVehicles

    // The fields below belong to one car, so moving to another would lose what was typed.
    val leaveCar: (() -> Unit) -> Unit = { action ->
        if (viewModel.hasUnsavedEdits(SettingsSection.CARS_AND_FUEL)) {
            onConfirmFirst(
                PendingConfirmation(
                    title = "Discard your changes?",
                    message = "Your changes to ${stored.vehicleName} have not been saved.",
                    confirmLabel = "Discard",
                    dismissLabel = "Keep editing",
                    onConfirm = action
                )
            )
        } else {
            action()
        }
    }

    ChoiceChips(
        label = "Your cars",
        hint = "Trips use the car you select here",
        options = vehicles,
        labelOf = { it.name },
        isSelected = { it.id == stored.activeVehicleId },
        onSelect = { if (it.id != stored.activeVehicleId) leaveCar { viewModel.selectVehicle(it.id) } }
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ZaikiSecondaryButton(
            text = "Add car",
            isAccentTinted = true,
            onClick = { leaveCar(viewModel::addVehicle) }
        )
        if (vehicles.size > 1) {
            ZaikiSecondaryButton(
                text = "Remove ${stored.vehicleName}",
                isDestructive = true,
                onClick = {
                    onConfirmFirst(
                        PendingConfirmation(
                            title = "Remove ${stored.vehicleName}?",
                            message = "Its fuel and wear settings will be deleted. Trips you already logged stay.",
                            confirmLabel = "Remove car",
                            onConfirm = viewModel::removeActiveVehicle
                        )
                    )
                }
            )
        }
    }
    ZaikiHairlineDivider()
    ZaikiFormField(
        label = "Car name",
        value = uiState.edits.carName,
        onValueChange = viewModel::onVehicleNameChange,
        placeholder = "My Car",
        modifier = Modifier.keepInViewWhileFocused()
    )
    ChoiceChips(
        label = "Fuel type",
        options = FuelTypes,
        labelOf = { it },
        isSelected = { it.equals(stored.preferredFuelType, ignoreCase = true) },
        onSelect = viewModel::onFuelTypeChange
    )
    ChoiceChips(
        label = "Measure consumption in",
        options = FuelEfficiencyUnit.entries,
        labelOf = { it.label },
        isSelected = { it == stored.fuelEfficiencyUnit },
        onSelect = viewModel::onFuelEfficiencyUnitChange
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        NumberField(
            label = "Fuel price",
            value = uiState.edits.fuelPrice,
            onValueChange = viewModel::onFuelPriceChange,
            suffix = "${stored.currencySymbol}/L",
            modifier = Modifier.weight(1f)
        )
        NumberField(
            label = "Consumption",
            value = uiState.edits.fuelConsumption,
            onValueChange = viewModel::onFuelConsumptionChange,
            suffix = stored.fuelEfficiencyUnit.suffix,
            modifier = Modifier.weight(1f)
        )
    }
    ZaikiDetailPanel {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Fuel cost",
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary
            )
            Text(
                text = "${formatMoney(stored.currencySymbol, uiState.editedRatePerKm)}/km",
                style = MaterialTheme.typography.titleMedium,
                color = colors.highlightText,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun WearFeeContent(uiState: SettingsUiState, viewModel: SettingsViewModel) {
    val currency = uiState.stored.currencySymbol
    ChoiceChips(
        label = "How to charge",
        hint = "Covers tyres, servicing and other wear on ${uiState.stored.vehicleName}",
        options = MaintenanceMarkupMode.entries,
        labelOf = { it.displayName },
        isSelected = { it == uiState.edits.wearFeeMode },
        onSelect = viewModel::onWearFeeModeChange
    )
    NumberField(
        label = "Wear fee (0 for none)",
        value = uiState.edits.wearFee,
        onValueChange = viewModel::onWearFeeChange,
        suffix = when (uiState.edits.wearFeeMode) {
            MaintenanceMarkupMode.PER_KM -> "$currency/km"
            MaintenanceMarkupMode.FLAT_PER_TRIP -> "$currency/trip"
            MaintenanceMarkupMode.PERCENTAGE -> "% of fuel"
        }
    )
}

@Composable
private fun ShortTripsContent(uiState: SettingsUiState, viewModel: SettingsViewModel) {
    val isEnabled = uiState.stored.enableShortTripTier
    SwitchRow(
        title = "Flat price for short trips",
        description = if (isEnabled) {
            "Every passenger pays the same up to this distance"
        } else {
            "Every trip is priced by distance"
        },
        checked = isEnabled,
        onCheckedChange = viewModel::onShortTripsEnabledChange
    )
    if (isEnabled) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NumberField(
                label = "Up to",
                value = uiState.edits.shortTripLimit,
                onValueChange = viewModel::onShortTripLimitChange,
                suffix = "km",
                modifier = Modifier.weight(1f)
            )
            NumberField(
                label = "Each pays",
                value = uiState.edits.shortTripPrice,
                onValueChange = viewModel::onShortTripPriceChange,
                suffix = uiState.stored.currencySymbol,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CurrencyContent(uiState: SettingsUiState, viewModel: SettingsViewModel) {
    ZaikiFormField(
        label = "Currency symbol",
        value = uiState.edits.currency,
        onValueChange = viewModel::onCurrencyChange,
        placeholder = "RM",
        modifier = Modifier.keepInViewWhileFocused(),
        helperText = "Shown next to every price. Amounts are not converted."
    )
}

@Composable
private fun AutoDriveContent(uiState: SettingsUiState, viewModel: SettingsViewModel) {
    val colors = ZaikiThemeTokens.colors
    val context = LocalContext.current
    val stored = uiState.stored
    var isPickerOpen by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshPairedBluetoothDevices() }
    val hasBluetoothPermission = {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED
    }
    val scanPairedDevices: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !hasBluetoothPermission()) {
            permissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            viewModel.refreshPairedBluetoothDevices()
        }
    }
    LaunchedEffect(Unit) {
        if (hasBluetoothPermission()) viewModel.refreshPairedBluetoothDevices()
    }

    SwitchRow(
        title = "Start with car Bluetooth",
        description = "Records a drive by itself once your car is connected and moving",
        checked = stored.autoDetectDriveBluetooth,
        onCheckedChange = viewModel::onAutoDriveChange
    )
    if (stored.autoDetectDriveBluetooth) {
        val chosen = stored.triggerBluetoothNames.ifEmpty { stored.triggerBluetoothAddresses }
        ZaikiDetailPanel {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingLabel(
                    title = "Your car's Bluetooth",
                    description = if (chosen.isEmpty()) {
                        "Any audio device. Choose your car so earphones do not start a drive."
                    } else {
                        chosen.joinToString(", ")
                    }
                )
                ZaikiSecondaryButton(
                    text = "Choose devices",
                    isAccentTinted = true,
                    onClick = {
                        scanPairedDevices()
                        isPickerOpen = true
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        NumberField(
            label = "Start above this speed",
            value = uiState.edits.startSpeed,
            onValueChange = viewModel::onStartSpeedChange,
            suffix = "km/h"
        )
    } else {
        Text(
            text = "You can still start a drive yourself from Home.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textMuted
        )
    }

    if (isPickerOpen) {
        BluetoothDevicesPickerPopup(
            uiState = uiState,
            onScanPaired = scanPairedDevices,
            onToggleDevice = viewModel::toggleBluetoothDevice,
            onAddCustomName = viewModel::addCustomBluetoothDeviceName,
            onRemoveCustomName = viewModel::removeCustomBluetoothDeviceName,
            onClearSelection = viewModel::clearSelectedBluetoothDevices,
            onDismiss = { isPickerOpen = false }
        )
    }
}

@Composable
private fun RemindersContent(uiState: SettingsUiState, viewModel: SettingsViewModel) {
    val stored = uiState.stored
    SwitchRow(
        title = "Remind me about unpaid trips",
        description = "Around 10 in the morning, even when TripPawl is closed. Your riders get nothing.",
        checked = stored.unpaidReminderEnabled,
        onCheckedChange = viewModel::onRemindersEnabledChange
    )
    if (stored.unpaidReminderEnabled && !uiState.canNotify) {
        val context = LocalContext.current
        ZaikiDetailPanel {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingLabel(
                    title = "Notifications are off",
                    description = "Reminders cannot reach you until Android lets TripPawl send notifications."
                )
                ZaikiSecondaryButton(
                    text = "Open notification settings",
                    isAccentTinted = true,
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
    if (stored.unpaidReminderEnabled) {
        ChoiceChips(
            label = "How often",
            options = UnpaidReminderInterval.entries,
            labelOf = { it.label },
            isSelected = { it == stored.unpaidReminderInterval },
            onSelect = viewModel::onReminderIntervalChange
        )
        ZaikiSecondaryButton(
            text = "Send a test reminder",
            isAccentTinted = true,
            onClick = viewModel::sendTestReminder,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun AppearanceContent(uiState: SettingsUiState, viewModel: SettingsViewModel) {
    val colors = ZaikiThemeTokens.colors
    val appearance = LocalGlassAppearance.current
    val percent = (appearance.frost * 100).roundToInt()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingLabel(title = "Theme")
        ZaikiGlassSegments(
            options = listOf("Light", "Dark"),
            selectedIndex = if (uiState.stored.isDarkTheme) 1 else 0,
            onSelected = { viewModel.onThemeChange(isDark = it == 1) },
            maxWidth = Dp.Unspecified
        )
    }
    Column {
        SettingLabel(
            title = "Liquid glass, $percent% frosted",
            description = "How much shows through bars, cards and sheets like this one"
        )
        ZaikiGlassSlider(
            value = appearance.frost,
            onValueChange = { appearance.frost = it },
            onValueChangeFinished = { viewModel.onGlassFrostChange(appearance.frost) },
            label = "Glass frosting",
            valueDescription = "$percent percent frosted"
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("Clear", "Frosted").forEach {
                Text(text = it, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
            }
        }
    }
}

@Composable
private fun BackupContent(
    uiState: SettingsUiState,
    viewModel: SettingsViewModel,
    onConfirmFirst: (PendingConfirmation) -> Unit
) {
    var isVaultOpen by remember { mutableStateOf(false) }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.US) }
    val fileStampFormat = remember { SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US) }
    val restorableTypes = arrayOf("application/json", "*/*")

    // Replacing everything is the one restore that loses data, so only that mode asks first.
    val confirmRestore: (String, () -> Unit) -> Unit = { source, restore ->
        if (uiState.restoreMode == RestoreMode.REPLACE_ALL) {
            onConfirmFirst(
                PendingConfirmation(
                    title = "Replace everything?",
                    message = "All riders, trips and settings on this phone will be deleted and replaced with " +
                        "$source. This cannot be undone.",
                    confirmLabel = "Replace all",
                    onConfirm = restore
                )
            )
        } else {
            restore()
        }
    }

    val exportFile = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { viewModel.exportBackupToDocumentUri(it, isGoogleDriveTarget = false) } }
    val importFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            confirmRestore("the file you chose") {
                viewModel.restoreBackupFromDocumentUri(uri, sourceLabel = "your file")
            }
        }
    }
    val exportToDrive = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { viewModel.exportBackupToDocumentUri(it, isGoogleDriveTarget = true) } }
    val importFromDrive = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            confirmRestore("the Google Drive file you chose") {
                viewModel.restoreBackupFromDocumentUri(uri, sourceLabel = "Google Drive")
            }
        }
    }

    ButtonPair(
        primaryText = if (uiState.isBackupBusy) "Working..." else "Back up now",
        onPrimary = viewModel::createLocalSnapshotNow,
        secondaryText = "Restore (${uiState.localBackupFiles.size})",
        onSecondary = {
            viewModel.refreshLocalBackups()
            isVaultOpen = true
        },
        enabled = !uiState.isBackupBusy
    )
    ZaikiFormStatusBanner(message = uiState.backupStatusMessage, isError = uiState.isBackupStatusError)
    ZaikiHairlineDivider()
    SwitchRow(
        title = "Auto backup",
        description = "Saves a copy on this phone in the background",
        checked = uiState.backup.autoLocalBackupEnabled,
        onCheckedChange = viewModel::onAutoBackupChange
    )
    if (uiState.backup.autoLocalBackupEnabled) {
        ChoiceChips(
            label = "How often",
            options = AutoBackupFrequency.entries,
            labelOf = { it.label },
            isSelected = { it == uiState.backup.autoBackupFrequency },
            onSelect = viewModel::onAutoBackupFrequencyChange
        )
    }
    ZaikiHairlineDivider()
    SwitchRow(
        title = "Google Drive",
        description = uiState.backup.lastGoogleDriveBackupMillis.let { last ->
            if (last > 0L) "Last saved ${dateFormat.format(Date(last))}" else "Keep a copy outside this phone"
        },
        checked = uiState.backup.googleDriveEnabled,
        onCheckedChange = viewModel::onGoogleDriveChange
    )
    if (uiState.backup.googleDriveEnabled) {
        ButtonPair(
            primaryText = "Save to Drive",
            onPrimary = { exportToDrive.launch("trippawl_gdrive_backup_${fileStampFormat.format(Date())}.json") },
            secondaryText = "Restore",
            onSecondary = { importFromDrive.launch(restorableTypes) },
            enabled = !uiState.isBackupBusy
        )
    }

    if (isVaultOpen) {
        LocalBackupVaultPopup(
            uiState = uiState,
            onRestoreModeChange = viewModel::onRestoreModeChange,
            onCreateSnapshot = viewModel::createLocalSnapshotNow,
            onExportJsonFile = {
                exportFile.launch("trippawl_backup_${fileStampFormat.format(Date())}.json")
            },
            onImportJsonFile = {
                importFile.launch(restorableTypes)
                isVaultOpen = false
            },
            onRestoreSnapshot = { file ->
                isVaultOpen = false
                confirmRestore("the backup from ${dateFormat.format(Date(file.createdAtMillis))}") {
                    viewModel.restoreFromLocalSnapshot(file)
                }
            },
            onDeleteSnapshot = { file ->
                isVaultOpen = false
                onConfirmFirst(
                    PendingConfirmation(
                        title = "Delete this backup?",
                        message = "The backup from ${dateFormat.format(Date(file.createdAtMillis))} will be gone for good.",
                        confirmLabel = "Delete backup",
                        onConfirm = { viewModel.deleteLocalSnapshot(file) }
                    )
                )
            },
            onDismiss = { isVaultOpen = false }
        )
    }
}

@Composable
private fun VersionContent(uiState: SettingsUiState, viewModel: SettingsViewModel) {
    val colors = ZaikiThemeTokens.colors
    SettingLabel(
        title = "TripPawl ${BuildConfig.VERSION_NAME}",
        description = "New versions are published on GitHub."
    )
    ZaikiSecondaryButton(
        text = if (uiState.isCheckingForUpdate) "Checking..." else "Check for updates",
        enabled = !uiState.isCheckingForUpdate,
        isAccentTinted = true,
        onClick = viewModel::checkForUpdates,
        modifier = Modifier.fillMaxWidth()
    )
    ZaikiFormStatusBanner(message = uiState.updateCheckMessage, isError = uiState.isUpdateCheckError)

    val update = uiState.updateInfo?.takeIf { it.isUpdateAvailable } ?: return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ZaikiRadii.InputField)
            .background(colors.available.copy(alpha = 0.12f))
            .border(BorderStroke(1.dp, colors.available.copy(alpha = 0.4f)), ZaikiRadii.InputField)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "New version: ${update.releaseTitle}",
            style = MaterialTheme.typography.titleSmall,
            color = colors.available,
            fontWeight = FontWeight.Bold
        )
        if (update.releaseNotes.isNotBlank()) {
            Text(
                text = update.releaseNotes.take(MaxReleaseNotes) +
                    if (update.releaseNotes.length > MaxReleaseNotes) "..." else "",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textBody
            )
        }
        ButtonPair(
            primaryText = "Install APK",
            onPrimary = viewModel::downloadOrInstallUpdate,
            secondaryText = "View on GitHub",
            onSecondary = viewModel::openGitHubReleasesPage
        )
    }
}

@Composable
private fun SettingLabel(title: String, modifier: Modifier = Modifier, description: String? = null) {
    val colors = ZaikiThemeTokens.colors
    Column(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
            fontWeight = FontWeight.Bold
        )
        if (description != null) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingLabel(title = title, description = description, modifier = Modifier.weight(1f))
        ZaikiGlassSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChoiceChips(
    label: String,
    options: List<T>,
    labelOf: (T) -> String,
    isSelected: (T) -> Boolean,
    onSelect: (T) -> Unit,
    hint: String? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingLabel(title = label, description = hint)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { option ->
                ZaikiFilterChip(
                    label = labelOf(option),
                    selected = isSelected(option),
                    onClick = { onSelect(option) }
                )
            }
        }
    }
}

@Composable
private fun NumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    suffix: String,
    modifier: Modifier = Modifier
) {
    ZaikiFormField(
        label = label,
        value = value,
        onValueChange = onValueChange,
        placeholder = "0",
        suffix = suffix,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.keepInViewWhileFocused()
    )
}

@Composable
private fun ButtonPair(
    primaryText: String,
    onPrimary: () -> Unit,
    secondaryText: String,
    onSecondary: () -> Unit,
    enabled: Boolean = true
) {
    val padding = PaddingValues(horizontal = 10.dp, vertical = 11.dp)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ZaikiPrimaryButton(
            text = primaryText,
            enabled = enabled,
            onClick = onPrimary,
            modifier = Modifier.weight(1f),
            contentPadding = padding
        )
        ZaikiSecondaryButton(
            text = secondaryText,
            enabled = enabled,
            isAccentTinted = true,
            onClick = onSecondary,
            modifier = Modifier.weight(1f),
            contentPadding = padding
        )
    }
}

/**
 * Scrolls the whole field into view whenever the keyboard or an error leaves the sheet less room. On
 * its own, Compose only keeps the line of text visible, which cuts the field in half.
 */
@OptIn(ExperimentalFoundationApi::class, FlowPreview::class)
private fun Modifier.keepInViewWhileFocused(): Modifier = composed {
    val scroll = LocalSheetScroll.current
    val requester = remember { BringIntoViewRequester() }
    var isFocused by remember { mutableStateOf(false) }
    LaunchedEffect(isFocused, scroll) {
        if (isFocused && scroll != null) {
            snapshotFlow { scroll.viewportSize }
                .debounce(ViewportSettleMillis)
                .collect { requester.bringIntoView() }
        }
    }
    bringIntoViewRequester(requester).onFocusChanged { isFocused = it.hasFocus }
}
