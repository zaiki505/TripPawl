package com.zaiki.trippawl.ui.settings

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zaiki.trippawl.data.backup.LocalBackupFileUi
import com.zaiki.trippawl.data.backup.RestoreMode
import com.zaiki.trippawl.ui.components.ZaikiDetailPanel
import com.zaiki.trippawl.ui.components.ZaikiFilterChip
import com.zaiki.trippawl.ui.components.ZaikiFormField
import com.zaiki.trippawl.ui.components.ZaikiHairlineDivider
import com.zaiki.trippawl.ui.components.ZaikiPrimaryButton
import com.zaiki.trippawl.ui.components.ZaikiSecondaryButton
import com.zaiki.trippawl.ui.components.ZaikiTagCategory
import com.zaiki.trippawl.ui.components.ZaikiTagPill
import com.zaiki.trippawl.ui.components.zaikiSquishClickable
import com.zaiki.trippawl.ui.glass.KeepFocusOffScrollEdges
import com.zaiki.trippawl.ui.glass.blurredScrollEdges
import com.zaiki.trippawl.ui.glass.glassDialogSurface
import com.zaiki.trippawl.ui.theme.ZaikiRadii
import com.zaiki.trippawl.ui.theme.ZaikiThemeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LocalBackupVaultPopup(
    uiState: SettingsUiState,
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
            val scrollState = rememberScrollState()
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
                    .blurredScrollEdges(scrollState)
                    .verticalScroll(scrollState)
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

                val backupListState = rememberLazyListState()
                LazyColumn(
                    state = backupListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 320.dp)
                        .clip(ZaikiRadii.Panel)
                        .background(colors.bgPage)
                        .border(BorderStroke(1.dp, colors.borderChip), ZaikiRadii.Panel)
                        .padding(10.dp)
                        .blurredScrollEdges(backupListState),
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
internal fun BluetoothDevicesPickerPopup(
    uiState: SettingsUiState,
    onScanPaired: () -> Unit,
    onToggleDevice: (PairedBluetoothDeviceUi) -> Unit,
    onAddCustomName: (String) -> Unit,
    onRemoveCustomName: (String) -> Unit,
    onClearSelection: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ZaikiThemeTokens.colors
    var customBtDeviceInput by remember { mutableStateOf("") }

    val hasSelectedDevices = uiState.stored.triggerBluetoothAddresses.isNotEmpty() ||
        uiState.stored.triggerBluetoothNames.isNotEmpty()
    val pairedNamesLower = uiState.pairedBluetoothDevices
        .map { it.name.lowercase() }
        .toSet()
    val customNames = uiState.stored.triggerBluetoothNames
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
            KeepFocusOffScrollEdges {
                val scrollState = rememberScrollState()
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
                        .blurredScrollEdges(scrollState)
                        .verticalScroll(scrollState)
                        .padding(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 24.dp)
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
                    val deviceListState = rememberLazyListState()
                    LazyColumn(
                        state = deviceListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 280.dp)
                            .blurredScrollEdges(deviceListState),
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
                            val isSelected = device.address in uiState.stored.triggerBluetoothAddresses ||
                                uiState.stored.triggerBluetoothNames.any { it.equals(device.name, ignoreCase = true) }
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
            .zaikiSquishClickable(role = Role.Checkbox, lightShape = ZaikiRadii.Panel, onClick = onToggle)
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
