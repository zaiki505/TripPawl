package com.zaiki.trippawl.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zaiki.trippawl.BuildConfig
import com.zaiki.trippawl.data.backup.AutoBackupFrequency
import com.zaiki.trippawl.data.backup.LocalBackupFileUi
import com.zaiki.trippawl.data.backup.RestoreMode
import com.zaiki.trippawl.domain.model.FuelEfficiencyUnit
import com.zaiki.trippawl.domain.model.MaintenanceMarkupMode
import com.zaiki.trippawl.domain.model.UnpaidReminderInterval
import com.zaiki.trippawl.ui.components.ZaikiBackToTopButton
import com.zaiki.trippawl.ui.components.ZaikiBentoCard
import com.zaiki.trippawl.ui.components.ZaikiConfirmDialog
import com.zaiki.trippawl.ui.components.ZaikiDetailPanel
import com.zaiki.trippawl.ui.components.ZaikiFilterChip
import com.zaiki.trippawl.ui.components.ZaikiFormField
import com.zaiki.trippawl.ui.components.ZaikiFormStatusBanner
import com.zaiki.trippawl.ui.components.ZaikiHairlineDivider
import com.zaiki.trippawl.ui.components.ZaikiPrimaryButton
import com.zaiki.trippawl.ui.components.ZaikiSecondaryButton
import com.zaiki.trippawl.ui.components.ZaikiSectionHeader
import com.zaiki.trippawl.ui.components.ZaikiStatusToast
import com.zaiki.trippawl.ui.components.StatusMessage
import com.zaiki.trippawl.ui.components.ZaikiTagCategory
import com.zaiki.trippawl.ui.components.ZaikiTagPill
import com.zaiki.trippawl.ui.components.ZaikiThemeToggleButton
import com.zaiki.trippawl.ui.components.zaikiSquishClickable
import com.zaiki.trippawl.ui.dashboard.formatDecimal
import com.zaiki.trippawl.ui.dashboard.formatMoney
import com.zaiki.trippawl.ui.glass.GlassContent
import com.zaiki.trippawl.ui.glass.LocalAuroraBackdrop
import com.zaiki.trippawl.ui.glass.LocalGlassAppearance
import com.zaiki.trippawl.ui.glass.LocalScreenBackdrop
import com.zaiki.trippawl.ui.glass.ZaikiGlassSlider
import com.zaiki.trippawl.ui.glass.ZaikiGlassSwitch
import com.zaiki.trippawl.ui.glass.glassDialogSurface
import com.zaiki.trippawl.ui.glass.glassSource
import com.zaiki.trippawl.ui.glass.plus
import com.zaiki.trippawl.ui.glass.rememberGlassSource
import com.zaiki.trippawl.ui.theme.ZaikiDimens
import com.zaiki.trippawl.ui.theme.ZaikiRadii
import com.zaiki.trippawl.ui.theme.ZaikiThemeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Settings / Configuration Screen
 * 1. Vehicle & Fuel Telemetry Config (supports multiple car profiles):
 *    - Vehicle Name / Profile, Preferred Fuel Type (`RON 95`, `RON 97`, `Diesel`, `EV / Hybrid`)
 *    - Fuel Consumption Rate (`km/L` or `L/100km`), Current Fuel Price per Liter
 *    - Live Cost per KM formula preview (`Fuel Price / Fuel Efficiency in km/L`)
 *    - Optional Maintenance & Wear Fee per km
 * 2. Wear & Tear Fee + Short-Trip Tier:
 *    - Every passenger pays flat `RM XX` for 1 short trip (`distance <= cutoff`)
 * 3. Auto-Drive Detection & Background Telemetry:
 *    - Car Bluetooth connection auto-trigger with a scrollable Pop-up Picker for paired & custom Bluetooth devices
 *    - Speed threshold detection
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = ZaikiThemeTokens.colors
    val context = LocalContext.current
    val currency = uiState.currencySymbol.ifBlank { "RM" }
    val fuelTypes = listOf("RON 95", "RON 97", "Diesel", "Hybrid / EV")

    var isBluetoothPopupOpen by remember { mutableStateOf(false) }
    var isLocalVaultPopupOpen by remember { mutableStateOf(false) }
    var pendingConfirmation by remember { mutableStateOf<SettingsConfirmation?>(null) }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val showBackToTop by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 260
        }
    }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.US) }
    val fileStampFormat = remember { SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US) }

    // Replacing everything is the one restore that loses data, so only that mode asks first.
    val confirmRestore: (String, () -> Unit) -> Unit = { source, restore ->
        if (uiState.restoreMode == RestoreMode.REPLACE_ALL) {
            pendingConfirmation = SettingsConfirmation(
                title = "Replace everything?",
                message = "All riders, trips and settings on this phone will be deleted and replaced with $source. " +
                    "This cannot be undone.",
                confirmLabel = "Replace all",
                onConfirm = restore
            )
        } else {
            restore()
        }
    }

    // 1. Local Device File Export Launcher (.json)
    val exportLocalDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupToDocumentUri(uri, isGoogleDriveTarget = false)
        }
    }

    // 2. Local Device File Restore Launcher (.json)
    val importLocalDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            confirmRestore("the file you chose") {
                viewModel.restoreBackupFromDocumentUri(uri, sourceLabel = "Device File")
            }
        }
    }

    // 3. Google Drive Document Export Launcher (.json)
    val exportGoogleDriveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupToDocumentUri(uri, isGoogleDriveTarget = true)
        }
    }

    // 4. Google Drive Document Restore Launcher (.json)
    val importGoogleDriveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            confirmRestore("the Google Drive file you chose") {
                viewModel.restoreBackupFromDocumentUri(uri, sourceLabel = "Google Drive")
            }
        }
    }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.refreshPairedBluetoothDevices()
    }

    val scanPairedBluetoothDevices: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                viewModel.refreshPairedBluetoothDevices()
            } else {
                bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
            }
        } else {
            viewModel.refreshPairedBluetoothDevices()
        }
    }

    LaunchedEffect(Unit) {
        val hasBtPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        if (hasBtPermission) {
            viewModel.refreshPairedBluetoothDevices()
        }
    }

    // The floating buttons sit above the list, so they bend it along with the aurora.
    val listSource = rememberGlassSource()
    val floatingBackdrop = LocalAuroraBackdrop.current + listSource

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .glassSource(listSource)
                .imePadding(),
            contentPadding = ZaikiDimens.screenPadding(
                bottom = ZaikiDimens.NavPillClearance + ZaikiDimens.FabClearance
            ),
            verticalArrangement = Arrangement.spacedBy(ZaikiDimens.SectionGap)
        ) {
            // 1. Header
            item {
                ZaikiSectionHeader(
                    kicker = "CAR, PRICING AND BACKUP",
                    title = "Settings",
                    trailingContent = {
                        ZaikiThemeToggleButton(
                            isDark = uiState.isDarkTheme,
                            onToggle = { viewModel.onThemeToggle(!uiState.isDarkTheme) }
                        )
                    }
                )
            }

            // 1.5 Liquid Glass look, applied live while the slider moves
            item {
                GlassAppearanceCard(onFrostChangeFinished = viewModel::onGlassFrostChange)
            }

            // 2. Vehicle & Fuel Telemetry Config (with Multi-Car Profile support)
            item {
                ZaikiBentoCard(isMainAccent = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "1. CARS AND FUEL",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.highlightText
                            )
                            Text(
                                text = "Trips use the car you select here",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                        ZaikiTagPill(
                            text = "${uiState.savedVehicles.size} CAR${if (uiState.savedVehicles.size > 1) "S" else ""}",
                            category = ZaikiTagCategory.PERSONAL
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Car Profile Selector Chips + Add / Remove Car actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Your cars",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (uiState.savedVehicles.size > 1) {
                                ZaikiSecondaryButton(
                                    text = "Remove",
                                    isDestructive = true,
                                    onClick = {
                                        pendingConfirmation = SettingsConfirmation(
                                            title = "Remove ${uiState.vehicleNameInput.ifBlank { "this car" }}?",
                                            message = "Its fuel and wear settings will be deleted. Trips you already logged stay.",
                                            confirmLabel = "Remove car",
                                            onConfirm = viewModel::deleteActiveVehicleProfile
                                        )
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)
                                )
                            }
                            ZaikiSecondaryButton(
                                text = "+ Add Car",
                                isAccentTinted = true,
                                onClick = viewModel::addNewVehicleProfile,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.savedVehicles.forEach { profile ->
                            val isSelected = profile.id == uiState.activeVehicleId
                            val labelText = if (isSelected) {
                                uiState.vehicleNameInput.ifBlank { profile.name }
                            } else {
                                profile.name
                            }
                            ZaikiFilterChip(
                                label = labelText,
                                selected = isSelected,
                                onClick = { viewModel.selectVehicleProfile(profile.id) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    ZaikiHairlineDivider()
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ZaikiFormField(
                            label = "Car name",
                            value = uiState.vehicleNameInput,
                            onValueChange = viewModel::onVehicleNameChange,
                            placeholder = "My Car",
                            modifier = Modifier.weight(1.4f)
                        )
                        ZaikiFormField(
                            label = "Currency",
                            value = uiState.currencySymbol,
                            onValueChange = viewModel::onCurrencyChange,
                            placeholder = "RM",
                            modifier = Modifier.weight(0.8f)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Preferred Fuel Type",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        fuelTypes.forEach { fuelType ->
                            ZaikiFilterChip(
                                label = fuelType,
                                selected = uiState.preferredFuelType.equals(fuelType, ignoreCase = true),
                                onClick = { viewModel.onPreferredFuelTypeChange(fuelType) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Fuel Consumption Unit",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FuelEfficiencyUnit.entries.forEach { unit ->
                            ZaikiFilterChip(
                                label = unit.label,
                                selected = uiState.fuelEfficiencyUnit == unit,
                                onClick = { viewModel.onFuelEfficiencyUnitChange(unit) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ZaikiFormField(
                            label = "Fuel Price / Liter",
                            value = uiState.fuelPriceInput,
                            onValueChange = viewModel::onFuelPriceChange,
                            placeholder = "1.99",
                            suffix = "$currency/L",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        ZaikiFormField(
                            label = "Fuel Consumption",
                            value = uiState.vehicleMileageInput,
                            onValueChange = viewModel::onVehicleMileageChange,
                            placeholder = "12.0",
                            suffix = uiState.fuelEfficiencyUnit.suffix,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    ZaikiDetailPanel {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "FUEL COST",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.highlightText
                                )
                                Text(
                                    text = "At ${formatDecimal(uiState.effectiveMileageKmPerL)} km/L",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textMuted
                                )
                            }
                            Spacer(modifier = Modifier.padding(start = 12.dp))
                            Text(
                                text = "${formatMoney(currency, uiState.previewRatePerKm)}/km",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.highlightText,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }

            // 3. Maintenance & Wear Fee + Short-Trip Tier
            item {
                ZaikiBentoCard {
                    Text(
                        text = "2. WEAR FEE AND SHORT TRIPS",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.highlightText
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "How to charge for wear (${uiState.vehicleNameInput.ifBlank { "current car" }})",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MaintenanceMarkupMode.entries.forEach { mode ->
                            ZaikiFilterChip(
                                label = mode.displayName,
                                selected = uiState.maintenanceMarkupMode == mode,
                                onClick = { viewModel.onMaintenanceModeChange(mode) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    ZaikiFormField(
                        label = "Wear fee (0 for none)",
                        value = uiState.maintenanceMarkupInput,
                        onValueChange = viewModel::onMaintenanceMarkupChange,
                        placeholder = "0.10",
                        suffix = when (uiState.maintenanceMarkupMode) {
                            MaintenanceMarkupMode.PER_KM -> "$currency/km"
                            MaintenanceMarkupMode.FLAT_PER_TRIP -> "$currency/trip"
                            MaintenanceMarkupMode.PERCENTAGE -> "%"
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    ZaikiHairlineDivider()
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Flat price for short trips",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (uiState.enableShortTripTier) {
                                    "Up to ${uiState.shortTripCutoffInput.ifBlank { "0" }} km, each passenger pays $currency\u00A0${uiState.shortTripFlatRateInput.ifBlank { "0" }}"
                                } else {
                                    "Every trip is priced by distance"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                        Spacer(modifier = Modifier.padding(start = 8.dp))
                        ZaikiGlassSwitch(
                            checked = uiState.enableShortTripTier,
                            onCheckedChange = viewModel::onEnableShortTripTierChange
                        )
                    }

                    if (uiState.enableShortTripTier) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ZaikiFormField(
                                label = "Up to",
                                value = uiState.shortTripCutoffInput,
                                onValueChange = viewModel::onCutoffChange,
                                placeholder = "10.0",
                                suffix = "km",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            ZaikiFormField(
                                label = "Each pays",
                                value = uiState.shortTripFlatRateInput,
                                onValueChange = viewModel::onFlatRateChange,
                                placeholder = "3.00",
                                suffix = "$currency/pax",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 4. Auto-Drive Detection & Background GPS Triggers
            item {
                ZaikiBentoCard {
                    Text(
                        text = "3. AUTO DRIVE",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.highlightText
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Records a drive by itself, so you do not have to open the app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Start with car Bluetooth",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Starts once your car is connected and you pass the speed below",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                        Spacer(modifier = Modifier.padding(start = 8.dp))
                        ZaikiGlassSwitch(
                            checked = uiState.autoDetectDriveBluetooth,
                            onCheckedChange = viewModel::onAutoDetectBluetoothChange
                        )
                    }

                    if (uiState.autoDetectDriveBluetooth) {
                        Spacer(modifier = Modifier.height(12.dp))

                        val hasSelectedDevices = uiState.triggerBluetoothAddresses.isNotEmpty() ||
                            uiState.triggerBluetoothNames.isNotEmpty()
                        val selectedCount = maxOf(
                            uiState.triggerBluetoothAddresses.size,
                            uiState.triggerBluetoothNames.size
                        )
                        val selectedNamesPreview = uiState.triggerBluetoothNames
                            .ifEmpty { uiState.triggerBluetoothAddresses }
                            .joinToString(", ")

                        ZaikiDetailPanel {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "YOUR CAR'S BLUETOOTH",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.highlightText
                                    )
                                    Text(
                                        text = if (hasSelectedDevices) {
                                            "Selected: $selectedNamesPreview"
                                        } else {
                                            "Any audio device. Choose your car so earphones do not start a drive."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textBody,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.padding(start = 8.dp))
                                ZaikiTagPill(
                                    text = if (hasSelectedDevices) "$selectedCount CHOSEN" else "ANY AUDIO",
                                    category = if (hasSelectedDevices) ZaikiTagCategory.PERSONAL else ZaikiTagCategory.SYSTEM
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            ZaikiSecondaryButton(
                                text = "Choose devices",
                                isAccentTinted = true,
                                onClick = {
                                    scanPairedBluetoothDevices()
                                    isBluetoothPopupOpen = true
                                },
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    ZaikiFormField(
                        label = "Start above this speed",
                        value = uiState.speedThresholdInput,
                        onValueChange = viewModel::onSpeedThresholdChange,
                        placeholder = "15.0",
                        suffix = "km/h",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }
            }

            // 5. Unpaid Trip Notification Alerts
            item {
                ZaikiBentoCard(isMainAccent = false) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "4. PAYMENT REMINDERS",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.highlightText
                            )
                            Text(
                                text = "For fares you have not collected yet",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                        ZaikiTagPill(
                            text = if (uiState.unpaidReminderEnabled) uiState.unpaidReminderInterval.label.uppercase() else "OFF",
                            category = if (uiState.unpaidReminderEnabled) ZaikiTagCategory.PERSONAL else ZaikiTagCategory.CREATIVE
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Remind me about unpaid trips",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "The reminder goes to you, not to your riders",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                        Spacer(modifier = Modifier.padding(start = 8.dp))
                        ZaikiGlassSwitch(
                            checked = uiState.unpaidReminderEnabled,
                            onCheckedChange = viewModel::onUnpaidReminderEnabledChange
                        )
                    }

                    if (uiState.unpaidReminderEnabled) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "How often",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            UnpaidReminderInterval.entries.forEach { interval ->
                                ZaikiFilterChip(
                                    label = interval.label,
                                    selected = uiState.unpaidReminderInterval == interval,
                                    onClick = { viewModel.onUnpaidReminderIntervalChange(interval) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        ZaikiSecondaryButton(
                            text = "Send a test reminder",
                            isAccentTinted = true,
                            onClick = viewModel::onTestUnpaidReminderAlert,
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            // 6. Simplified Data Backup & Restore (Auto Backup + Local + Google Drive)
            item {
                ZaikiBentoCard(isMainAccent = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "5. BACKUP AND RESTORE",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.highlightText
                            )
                            Text(
                                text = if (uiState.lastLocalBackupMillis > 0L) {
                                    "Last backup: ${dateFormat.format(Date(uiState.lastLocalBackupMillis))}"
                                } else {
                                    "Keep your riders, trips & settings safely backed up"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                        ZaikiTagPill(
                            text = "${uiState.localBackupFiles.size} SAVED",
                            category = ZaikiTagCategory.PERSONAL
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // 1. Auto Backup Toggle & Schedule
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto Backup",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Saves a copy on this phone in the background",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                        Spacer(modifier = Modifier.padding(start = 8.dp))
                        ZaikiGlassSwitch(
                            checked = uiState.autoLocalBackupEnabled,
                            onCheckedChange = viewModel::onToggleAutoLocalBackup
                        )
                    }

                    if (uiState.autoLocalBackupEnabled) {
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AutoBackupFrequency.entries.forEach { freq ->
                                ZaikiFilterChip(
                                    label = freq.label,
                                    selected = uiState.autoBackupFrequency == freq,
                                    onClick = { viewModel.onAutoBackupFrequencyChange(freq) }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    ZaikiHairlineDivider()
                    Spacer(modifier = Modifier.height(12.dp))

                    // 2. Local Backup & Restore (Compact 2-button row)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ZaikiPrimaryButton(
                            text = if (uiState.isBackupBusy) "Saving..." else "Backup Now",
                            enabled = !uiState.isBackupBusy,
                            onClick = viewModel::createLocalSnapshotNow,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        )
                        ZaikiSecondaryButton(
                            text = "Restore (${uiState.localBackupFiles.size})",
                            isAccentTinted = true,
                            onClick = {
                                viewModel.refreshLocalBackups()
                                isLocalVaultPopupOpen = true
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    ZaikiHairlineDivider()
                    Spacer(modifier = Modifier.height(12.dp))

                    // 3. Optional Google Drive Cloud Backup
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Google Drive Backup",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (uiState.lastGoogleDriveBackupMillis > 0L) {
                                    "Last Drive sync: ${dateFormat.format(Date(uiState.lastGoogleDriveBackupMillis))}"
                                } else {
                                    "Optional cloud backup to your Google Drive"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                        Spacer(modifier = Modifier.padding(start = 8.dp))
                        ZaikiGlassSwitch(
                            checked = uiState.googleDriveEnabled,
                            onCheckedChange = viewModel::onToggleGoogleDriveBackup
                        )
                    }

                    if (uiState.googleDriveEnabled) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ZaikiPrimaryButton(
                                text = "Save to Drive",
                                enabled = !uiState.isBackupBusy,
                                onClick = {
                                    val driveFileName = "trippawl_gdrive_backup_${fileStampFormat.format(Date())}.json"
                                    exportGoogleDriveDocumentLauncher.launch(driveFileName)
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                            )
                            ZaikiSecondaryButton(
                                text = "Restore Drive",
                                enabled = !uiState.isBackupBusy,
                                isAccentTinted = true,
                                onClick = {
                                    importGoogleDriveDocumentLauncher.launch(arrayOf("application/json", "*/*"))
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                            )
                        }
                    }

                    ZaikiFormStatusBanner(
                        message = uiState.backupStatusMessage,
                        isError = uiState.isBackupStatusError
                    )
                }
            }

            // 7. GitHub Updates & App Version
            item {
                ZaikiBentoCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "6. APP VERSION",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.highlightText
                            )
                            Text(
                                text = "TripPawl v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "New versions are published on GitHub.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                        Spacer(modifier = Modifier.padding(start = 8.dp))
                        ZaikiSecondaryButton(
                            text = if (uiState.isCheckingForUpdate) "Checking..." else "Check",
                            onClick = viewModel::checkForUpdates,
                            isAccentTinted = true,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }

                    if (uiState.updateCheckMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        ZaikiFormStatusBanner(
                            message = uiState.updateCheckMessage,
                            isError = uiState.isUpdateCheckError
                        )
                    }

                    val update = uiState.updateInfo
                    if (update != null && update.isUpdateAvailable) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ZaikiRadii.InputField)
                                .background(colors.available.copy(alpha = 0.12f))
                                .border(BorderStroke(1.dp, colors.available.copy(alpha = 0.4f)), ZaikiRadii.InputField)
                                .padding(12.dp)
                        ) {
                            Text(
                                text = "New version: ${update.releaseTitle}",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.available,
                                fontWeight = FontWeight.Bold
                            )
                            if (update.releaseNotes.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = update.releaseNotes.take(200) + if (update.releaseNotes.length > 200) "..." else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textBody
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ZaikiPrimaryButton(
                                    text = "Install APK",
                                    onClick = viewModel::downloadOrInstallUpdate,
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                )
                                ZaikiSecondaryButton(
                                    text = "View on GitHub",
                                    onClick = viewModel::openGitHubReleasesPage,
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 8. Reset. Saving has its own bar that appears whenever something was changed.
            item {
                ZaikiSecondaryButton(
                    text = "Reset to defaults",
                    isDestructive = true,
                    onClick = {
                        pendingConfirmation = SettingsConfirmation(
                            title = "Reset all settings?",
                            message = "Your cars, prices, Bluetooth devices and reminders go back to their defaults. " +
                                "Trips and riders are not touched.",
                            confirmLabel = "Reset",
                            onConfirm = viewModel::resetDefaults
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Back-to-Top Arrow Button when scrolled down
        ZaikiBackToTopButton(
            visible = showBackToTop && !uiState.hasUnsavedChanges,
            onClick = {
                coroutineScope.launch {
                    listState.animateScrollToItem(0)
                }
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 24.dp, bottom = 84.dp),
            backdrop = floatingBackdrop
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = ZaikiDimens.ScreenHorizontal)
                .padding(bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ZaikiStatusToast(
                message = uiState.statusMessage?.takeIf { it.isNotBlank() }?.let { StatusMessage(it) },
                onTimeout = viewModel::clearStatusMessage,
                isError = uiState.isError
            )
            UnsavedChangesBar(
                visible = uiState.hasUnsavedChanges,
                onSave = viewModel::saveSettings
            )
        }
    }

    pendingConfirmation?.let { confirmation ->
        ZaikiConfirmDialog(
            title = confirmation.title,
            message = confirmation.message,
            confirmLabel = confirmation.confirmLabel,
            onConfirm = {
                pendingConfirmation = null
                confirmation.onConfirm()
            },
            onDismiss = { pendingConfirmation = null }
        )
    }

    // Scrollable Pop-Up Dialog for Selecting Bluetooth Trigger Devices
    if (isBluetoothPopupOpen) {
        GlassContent(screen = LocalScreenBackdrop.current) {
            BluetoothDevicesPickerPopup(
                uiState = uiState,
                onScanPaired = scanPairedBluetoothDevices,
                onToggleDevice = viewModel::toggleBluetoothDevice,
                onAddCustomName = viewModel::addCustomBluetoothDeviceName,
                onRemoveCustomName = viewModel::removeCustomBluetoothDeviceName,
                onClearSelection = viewModel::clearSelectedBluetoothDevices,
                onDismiss = { isBluetoothPopupOpen = false }
            )
        }
    }

    // Scrollable Pop-Up Dialog for Local Backup Snapshots Vault
    if (isLocalVaultPopupOpen) {
        GlassContent(screen = LocalScreenBackdrop.current) {
            LocalBackupVaultPopup(
                uiState = uiState,
                onRestoreModeChange = viewModel::onRestoreModeChange,
                onCreateSnapshot = viewModel::createLocalSnapshotNow,
                onExportJsonFile = {
                    val defaultName = "trippawl_backup_${fileStampFormat.format(Date())}.json"
                    exportLocalDocumentLauncher.launch(defaultName)
                },
                onImportJsonFile = {
                    importLocalDocumentLauncher.launch(arrayOf("application/json", "*/*"))
                    isLocalVaultPopupOpen = false
                },
                onRestoreSnapshot = { file ->
                    isLocalVaultPopupOpen = false
                    confirmRestore("the backup from ${dateFormat.format(Date(file.createdAtMillis))}") {
                        viewModel.restoreFromLocalSnapshot(file)
                    }
                },
                onDeleteSnapshot = { file ->
                    isLocalVaultPopupOpen = false
                    pendingConfirmation = SettingsConfirmation(
                        title = "Delete this backup?",
                        message = "The backup from ${dateFormat.format(Date(file.createdAtMillis))} will be gone for good.",
                        confirmLabel = "Delete backup",
                        onConfirm = { viewModel.deleteLocalSnapshot(file) }
                    )
                },
                onDismiss = { isLocalVaultPopupOpen = false }
            )
        }
    }
}

private data class SettingsConfirmation(
    val title: String,
    val message: String,
    val confirmLabel: String,
    val onConfirm: () -> Unit
)

/** Stays on screen while the form differs from what is stored, wherever the list is scrolled. */
@Composable
private fun UnsavedChangesBar(visible: Boolean, onSave: () -> Unit) {
    val colors = ZaikiThemeTokens.colors
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(elevation = 12.dp, shape = ZaikiRadii.Pill)
                .clip(ZaikiRadii.Pill)
                .background(colors.sheetBg)
                .border(BorderStroke(1.dp, colors.borderAccent), ZaikiRadii.Pill)
                .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Unsaved changes",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.padding(start = 8.dp))
            ZaikiPrimaryButton(
                text = "Save",
                onClick = onSave,
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun GlassAppearanceCard(onFrostChangeFinished: (Float) -> Unit) {
    val colors = ZaikiThemeTokens.colors
    val appearance = LocalGlassAppearance.current
    val percent = (appearance.frost * 100).roundToInt()

    ZaikiBentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "LIQUID GLASS",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.highlightText
                )
                Text(
                    text = "Choose how much shows through bars, cards and sheets",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted
                )
            }
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )
        }
        ZaikiGlassSlider(
            value = appearance.frost,
            onValueChange = { appearance.frost = it },
            onValueChangeFinished = { onFrostChangeFinished(appearance.frost) },
            label = "Glass frosting",
            valueDescription = "$percent percent frosted"
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Clear",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted
            )
            Text(
                text = "Frosted",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocalBackupVaultPopup(
    uiState: SettingsFormUiState,
    onRestoreModeChange: (RestoreMode) -> Unit,
    onCreateSnapshot: () -> Unit,
    onExportJsonFile: () -> Unit,
    onImportJsonFile: () -> Unit,
    onRestoreSnapshot: (LocalBackupFileUi) -> Unit,
    onDeleteSnapshot: (LocalBackupFileUi) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ZaikiThemeTokens.colors
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy · HH:mm:ss", Locale.US) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = 28.dp,
                        shape = ZaikiRadii.Card,
                        ambientColor = Color.Black,
                        spotColor = Color.Black
                    )
                    .glassDialogSurface(ZaikiRadii.Card, accent = colors.highlight)
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "BACKUPS",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.highlightText
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Restore or export",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    ZaikiSecondaryButton(
                        text = "Close",
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Restore Mode Selector inside Vault Popup
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RestoreMode.entries.forEach { mode ->
                        ZaikiFilterChip(
                            label = mode.label,
                            selected = uiState.restoreMode == mode,
                            onClick = { onRestoreModeChange(mode) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = uiState.restoreMode.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (uiState.restoreMode == RestoreMode.REPLACE_ALL) colors.unavailable else colors.textMuted
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Export / Import .JSON file actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ZaikiSecondaryButton(
                        text = "Export file",
                        onClick = onExportJsonFile,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    )
                    ZaikiSecondaryButton(
                        text = "Import file",
                        isAccentTinted = true,
                        onClick = onImportJsonFile,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 320.dp)
                        .clip(ZaikiRadii.Panel)
                        .background(colors.bgPage)
                        .border(BorderStroke(1.dp, colors.borderChip), ZaikiRadii.Panel)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (uiState.localBackupFiles.isEmpty()) {
                        item {
                            Text(
                                text = "No backups yet. Tap 'New backup' to make one.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    } else {
                        items(
                            items = uiState.localBackupFiles,
                            key = { it.filePath }
                        ) { file ->
                            val kb = (file.sizeBytes / 1024.0).coerceAtLeast(0.1)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ZaikiRadii.Panel)
                                    .background(colors.surfaceChip)
                                    .border(BorderStroke(1.dp, colors.borderChip), ZaikiRadii.Panel)
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (file.isAutoBackup) "Automatic backup" else "Manual backup",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    ZaikiTagPill(
                                        text = "${String.format(Locale.US, "%.1f", kb)} KB",
                                        category = ZaikiTagCategory.SYSTEM
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "${dateFormat.format(Date(file.createdAtMillis))} · ${file.ridersCount} riders · ${file.tripsCount} trips",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textMuted
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ZaikiPrimaryButton(
                                        text = "Restore",
                                        onClick = { onRestoreSnapshot(file) },
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                    ZaikiSecondaryButton(
                                        text = "Delete",
                                        isDestructive = true,
                                        onClick = { onDeleteSnapshot(file) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ZaikiSecondaryButton(
                        text = "New backup",
                        isAccentTinted = true,
                        onClick = onCreateSnapshot,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp)
                    )
                    ZaikiPrimaryButton(
                        text = "Done",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BluetoothDevicesPickerPopup(
    uiState: SettingsFormUiState,
    onScanPaired: () -> Unit,
    onToggleDevice: (PairedBluetoothDeviceUi) -> Unit,
    onAddCustomName: (String) -> Unit,
    onRemoveCustomName: (String) -> Unit,
    onClearSelection: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ZaikiThemeTokens.colors
    var customBtDeviceInput by remember { mutableStateOf("") }

    val hasSelectedDevices = uiState.triggerBluetoothAddresses.isNotEmpty() ||
        uiState.triggerBluetoothNames.isNotEmpty()
    val pairedNamesLower = uiState.pairedBluetoothDevices
        .map { it.name.lowercase() }
        .toSet()
    val customNames = uiState.triggerBluetoothNames
        .filter { it.lowercase() !in pairedNamesLower }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = 28.dp,
                        shape = ZaikiRadii.Card,
                        ambientColor = Color.Black,
                        spotColor = Color.Black
                    )
                    .glassDialogSurface(ZaikiRadii.Card, accent = colors.highlight)
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AUTO DRIVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.highlightText
                        )
                        Text(
                            text = "Your car's Bluetooth",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    ZaikiSecondaryButton(
                        text = "Close",
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (hasSelectedDevices) {
                        "Only the devices you tick can start a drive."
                    } else {
                        "Nothing is ticked, so any audio device can start a drive."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Action Bar: Scan Paired Devices + Reset to Any Car Audio
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ZaikiSecondaryButton(
                        text = "Scan paired devices",
                        isAccentTinted = true,
                        onClick = onScanPaired,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)
                    )
                    if (hasSelectedDevices) {
                        ZaikiSecondaryButton(
                            text = "Clear",
                            onClick = onClearSelection,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)
                        )
                    }
                }

                if (!uiState.bluetoothScanStatus.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = uiState.bluetoothScanStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                ZaikiHairlineDivider()
                Spacer(modifier = Modifier.height(10.dp))

                // Scrollable List of Paired & Custom Bluetooth Devices
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (uiState.pairedBluetoothDevices.isEmpty() && customNames.isEmpty()) {
                        item {
                            ZaikiDetailPanel {
                                Text(
                                    text = "No devices listed. Tap 'Scan paired devices', or add your car by name below.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textMuted
                                )
                            }
                        }
                    }

                    items(
                        items = uiState.pairedBluetoothDevices,
                        key = { "paired_${it.address}" }
                    ) { device ->
                        val isSelected = device.address in uiState.triggerBluetoothAddresses ||
                            uiState.triggerBluetoothNames.any { it.equals(device.name, ignoreCase = true) }
                        BluetoothDeviceCheckboxRow(
                            device = device,
                            selected = isSelected,
                            onToggle = { onToggleDevice(device) }
                        )
                    }

                    items(
                        items = customNames,
                        key = { "custom_$it" }
                    ) { customName ->
                        BluetoothDeviceCheckboxRow(
                            device = PairedBluetoothDeviceUi(
                                name = customName,
                                address = "Added by name",
                                isAudioCar = true
                            ),
                            selected = true,
                            onToggle = { onRemoveCustomName(customName) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                ZaikiHairlineDivider()
                Spacer(modifier = Modifier.height(10.dp))

                // Manual Device Name Input inside Pop-up
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ZaikiFormField(
                        label = "",
                        value = customBtDeviceInput,
                        onValueChange = { customBtDeviceInput = it },
                        placeholder = "Add by name, e.g. Myvi BT",
                        modifier = Modifier.weight(1f)
                    )
                    ZaikiSecondaryButton(
                        text = "Add",
                        enabled = customBtDeviceInput.trim().isNotEmpty(),
                        isAccentTinted = true,
                        onClick = {
                            onAddCustomName(customBtDeviceInput)
                            customBtDeviceInput = ""
                        },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                ZaikiPrimaryButton(
                    text = "Done",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun BluetoothDeviceCheckboxRow(
    device: PairedBluetoothDeviceUi,
    selected: Boolean,
    onToggle: () -> Unit
) {
    val colors = ZaikiThemeTokens.colors
    val borderColor = if (selected) colors.highlight else colors.borderChip
    val bgColor = if (selected) colors.accentWash else colors.surfaceChip

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .zaikiSquishClickable(role = Role.Checkbox, onClick = onToggle)
            .semantics { toggleableState = ToggleableState(selected) }
            .clip(ZaikiRadii.Panel)
            .background(bgColor)
            .border(BorderStroke(1.dp, borderColor), ZaikiRadii.Panel)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (device.isAudioCar) {
                    ZaikiTagPill(
                        text = "AUDIO",
                        category = ZaikiTagCategory.PERSONAL
                    )
                }
            }
            Text(
                text = device.address,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted
            )
        }

        Spacer(modifier = Modifier.padding(start = 8.dp))

        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(ZaikiRadii.Button)
                .background(if (selected) colors.highlightFill else Color.Transparent)
                .border(
                    BorderStroke(1.5.dp, if (selected) colors.highlightFill else colors.textMuted),
                    ZaikiRadii.Button
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Text(
                    text = "✓",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}
