package com.zaiki.trippawl.ui.logtrip

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.annotation.StyleRes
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zaiki.trippawl.domain.model.FuelEfficiencyUnit
import com.zaiki.trippawl.R
import com.zaiki.trippawl.domain.model.RecurrenceUnit
import com.zaiki.trippawl.domain.model.computeNextOccurrenceMillis
import com.zaiki.trippawl.ui.components.ZaikiBentoCard
import com.zaiki.trippawl.ui.components.ZaikiConfirmDialog
import com.zaiki.trippawl.ui.components.ZaikiDetailPanel
import com.zaiki.trippawl.ui.components.ZaikiFilterChip
import com.zaiki.trippawl.ui.components.ZaikiFormField
import com.zaiki.trippawl.ui.components.ZaikiFormStatusBanner
import com.zaiki.trippawl.ui.components.ZaikiHairlineDivider
import com.zaiki.trippawl.ui.components.ZaikiIconButton
import com.zaiki.trippawl.ui.components.ZaikiPrimaryButton
import com.zaiki.trippawl.ui.components.ZaikiSecondaryButton
import com.zaiki.trippawl.ui.components.ZaikiSheetCloseButton
import com.zaiki.trippawl.ui.components.zaikiSquishClickable
import com.zaiki.trippawl.ui.dashboard.formatDecimal
import com.zaiki.trippawl.domain.model.formatMoney
import com.zaiki.trippawl.ui.glass.KeepFocusOffScrollEdges
import com.zaiki.trippawl.ui.glass.ZaikiGlassDropdownMenu
import com.zaiki.trippawl.ui.glass.ZaikiGlassSheet
import com.zaiki.trippawl.ui.glass.blurredScrollEdges
import com.zaiki.trippawl.ui.glass.glassMenuSource
import com.zaiki.trippawl.ui.glass.glassSurface
import com.zaiki.trippawl.ui.glass.rememberGlassMenuSource
import com.zaiki.trippawl.ui.glass.rememberOutlinedSurface
import com.zaiki.trippawl.ui.theme.ZaikiDimens
import com.zaiki.trippawl.ui.theme.ZaikiRadii
import com.zaiki.trippawl.ui.theme.ZaikiThemeTokens
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

private enum class LogTripMilestoneStep(val stepNumber: Int, val label: String) {
    DETAILS(1, "DETAILS"),
    FUEL(2, "FUEL"),
    SPLIT(3, "SPLIT"),
    REVIEW(4, "REVIEW")
}

/**
 * Slide-up Modal Bottom Sheet for Logging a New Trip or Editing an Existing Grouped Trip.
 * Uses a 4-step Milestone Stepper (`DETAILS` -> `FUEL` -> `SPLIT` -> `REVIEW`) and a
 * swipeable [HorizontalPager] gated by each step's mandatory data.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogTripBottomSheet(
    tripId: Long?,
    requestKey: Long,
    viewModel: LogTripViewModel,
    onDismiss: () -> Unit
) {
    var showDiscardDialog by remember { mutableStateOf(false) }
    val requestClose = {
        if (viewModel.hasUnsavedChanges()) showDiscardDialog = true else onDismiss()
    }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target ->
            val mayMove = target != SheetValue.Hidden || !viewModel.hasUnsavedChanges()
            if (!mayMove) showDiscardDialog = true
            mayMove
        }
    )

    LaunchedEffect(tripId, requestKey) {
        viewModel.prepareSheet(tripId, requestKey)
    }

    ZaikiGlassSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        BackHandler(onBack = requestClose)
        LogTripFormContent(
            viewModel = viewModel,
            onClose = requestClose,
            onFinished = onDismiss,
            isBottomSheet = true
        )
    }

    if (showDiscardDialog) {
        ZaikiConfirmDialog(
            title = if (tripId == null) "Discard this trip?" else "Discard your changes?",
            message = "What you entered has not been saved.",
            confirmLabel = "Discard",
            dismissLabel = "Keep editing",
            onConfirm = {
                showDiscardDialog = false
                onDismiss()
            },
            onDismiss = { showDiscardDialog = false }
        )
    }
}

/**
 * Standalone Log Trip Screen (retained for direct route navigation if needed).
 */
@Composable
fun LogTripScreen(
    viewModel: LogTripViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    LogTripFormContent(
        viewModel = viewModel,
        onClose = onNavigateBack,
        onFinished = onNavigateBack,
        isBottomSheet = false,
        modifier = modifier
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LogTripFormContent(
    viewModel: LogTripViewModel,
    onClose: () -> Unit,
    onFinished: () -> Unit,
    isBottomSheet: Boolean,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = ZaikiThemeTokens.colors
    val currency = uiState.settings.currencySymbol
    val isEditing = uiState.form.editingTripId != null
    val coroutineScope = rememberCoroutineScope()

    // Mandatory data checks for gating forward swipes / Next button:
    // Step 1 (DETAILS): Date is always valid (> 0L).
    // Step 2 (FUEL): Requires distance > 0 km.
    // Step 3 (SPLIT): Requires at least 1 selected rider or new rider name entered.
    val isStep1FuelValid = (uiState.form.distanceInput.toDoubleOrNull() ?: 0.0) > 0.0
    val isStep2SplitValid = uiState.hasAnyRider

    val maxAllowedPageIndex = when {
        !isStep1FuelValid -> 1
        !isStep2SplitValid -> 2
        else -> 3
    }

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { maxAllowedPageIndex + 1 }
    )
    val currentStepIndex = pagerState.currentPage

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (!isBottomSheet) Modifier.fillMaxSize() else Modifier)
            .imePadding()
    ) {
        // 1. Sheet Header Row: Title on Left + Rounded Square 'X' Close Button on Right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = ZaikiDimens.ScreenHorizontal,
                    end = ZaikiDimens.ScreenHorizontal,
                    top = if (isBottomSheet) 2.dp else ZaikiDimens.ScreenTop,
                    bottom = 12.dp
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isEditing) "Edit trip" else "Log a trip",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
                fontWeight = FontWeight.ExtraBold
            )
            ZaikiSheetCloseButton(onClick = onClose)
        }

        // 2. "YOU'LL COLLECT" Live Banner Strip
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.accentWash.copy(alpha = 0.42f))
                .border(BorderStroke(0.5.dp, colors.borderHairline))
                .padding(horizontal = ZaikiDimens.ScreenHorizontal, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (uiState.isFreeForEveryone) "WAIVED TRIP (FREE)" else "YOU'LL COLLECT",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (uiState.isFreeForEveryone) colors.highlightText else colors.textMuted,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = formatMoney(currency, uiState.totalYouWillCollect),
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (uiState.isFreeForEveryone) colors.highlightText else colors.available,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 3. 4-Step Milestone Progress Bar (1 DETAILS — 2 FUEL — 3 SPLIT — 4 REVIEW)
        MilestoneStepperBar(
            currentStepIndex = currentStepIndex,
            maxAllowedStepIndex = maxAllowedPageIndex,
            onStepClick = { targetIndex ->
                if (targetIndex <= maxAllowedPageIndex) {
                    coroutineScope.launch {
                        pagerState.animateScrollToPage(targetIndex)
                    }
                } else if (targetIndex == 2 && !isStep1FuelValid) {
                    viewModel.setValidationHint("Enter the trip distance in step 2 first.")
                } else if (targetIndex == 3 && !isStep2SplitValid) {
                    viewModel.setValidationHint("Choose at least one rider in step 3 first.")
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ZaikiDimens.ScreenHorizontal)
        )

        Spacer(modifier = Modifier.height(12.dp))

        // 4. Swipeable Card Pager (1 Page per Milestone Step, Gated by Mandatory Data)
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .heightIn(min = 320.dp, max = 470.dp),
            verticalAlignment = Alignment.Top
        ) { pageIndex ->
            KeepFocusOffScrollEdges {
                val stepScroll = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .blurredScrollEdges(stepScroll)
                        .verticalScroll(stepScroll)
                        .padding(horizontal = ZaikiDimens.ScreenHorizontal)
                        .padding(top = 4.dp, bottom = 24.dp)
                ) {
                    when (pageIndex) {
                        0 -> Step1DetailsCard(uiState = uiState, viewModel = viewModel)
                        1 -> Step2FuelCard(uiState = uiState, viewModel = viewModel, currency = currency)
                        2 -> Step3SplitCard(uiState = uiState, viewModel = viewModel, currency = currency)
                        3 -> Step4ReviewCard(
                            uiState = uiState,
                            viewModel = viewModel,
                            currency = currency,
                            isEditing = isEditing,
                            onDeleted = onFinished
                        )
                    }
                }
            }
        }

        // Validation / Status Banner
        if (!uiState.form.statusMessage.isNullOrBlank()) {
            Box(modifier = Modifier.padding(horizontal = ZaikiDimens.ScreenHorizontal)) {
                ZaikiFormStatusBanner(
                    message = uiState.form.statusMessage,
                    isError = uiState.form.isError
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        ZaikiHairlineDivider()

        // 5. Fixed Bottom Navigation Bar: [Cancel / Back] + [Next / Save trip]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = ZaikiDimens.ScreenHorizontal,
                    end = ZaikiDimens.ScreenHorizontal,
                    top = 12.dp,
                    bottom = 20.dp
                ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ZaikiSecondaryButton(
                text = if (currentStepIndex == 0) "Cancel" else "Back",
                onClick = {
                    if (currentStepIndex == 0) {
                        onClose()
                    } else {
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(currentStepIndex - 1)
                        }
                    }
                },
                modifier = Modifier.weight(0.36f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
            )

            val isLastStep = currentStepIndex == 3
            ZaikiPrimaryButton(
                text = when {
                    isLastStep && isEditing -> "Update trip"
                    isLastStep -> "Save trip"
                    else -> "Next"
                },
                onClick = {
                    when (currentStepIndex) {
                        0 -> {
                            coroutineScope.launch { pagerState.animateScrollToPage(1) }
                        }
                        1 -> {
                            if (isStep1FuelValid) {
                                coroutineScope.launch { pagerState.animateScrollToPage(2) }
                            } else {
                                viewModel.setValidationHint("Please enter a distance greater than 0 km to continue.")
                            }
                        }
                        2 -> {
                            if (isStep2SplitValid) {
                                coroutineScope.launch { pagerState.animateScrollToPage(3) }
                            } else {
                                viewModel.setValidationHint("Please select at least 1 passenger to continue.")
                            }
                        }
                        3 -> {
                            viewModel.saveTrip(onSuccess = onFinished)
                        }
                    }
                },
                modifier = Modifier.weight(0.64f),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)
            )
        }
    }
}

/**
 * 4-Step Milestone Progress Bar (`1 DETAILS` — `2 FUEL` — `3 SPLIT` — `4 REVIEW`).
 */
@Composable
private fun MilestoneStepperBar(
    currentStepIndex: Int,
    maxAllowedStepIndex: Int,
    onStepClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZaikiThemeTokens.colors
    val steps = LogTripMilestoneStep.entries

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            steps.forEachIndexed { index, step ->
                val isCompleted = index < currentStepIndex
                val isCurrent = index == currentStepIndex
                val isUnlocked = index <= maxAllowedStepIndex

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .zaikiSquishClickable(role = Role.Tab, onClick = { onStepClick(index) })
                        .semantics {
                            selected = isCurrent
                            if (isCompleted) stateDescription = "Completed"
                        }
                        .padding(horizontal = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isCompleted -> colors.highlightFill
                                    isCurrent -> colors.accentWash
                                    else -> colors.surfaceChip
                                }
                            )
                            .border(
                                BorderStroke(
                                    width = if (isCurrent) 1.5.dp else 1.dp,
                                    color = when {
                                        isCompleted || isCurrent -> colors.highlight
                                        isUnlocked -> colors.borderAccent
                                        else -> colors.borderChip
                                    }
                                ),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = step.stepNumber.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = when {
                                isCompleted -> Color.White
                                isCurrent -> colors.highlightText
                                else -> colors.textMuted
                            },
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = step.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isCurrent || isCompleted) colors.highlightText else colors.textMuted,
                        fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.Medium
                    )
                }

                if (index < steps.lastIndex) {
                    val lineActive = index < currentStepIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = 16.dp)
                            .height(2.dp)
                            .background(
                                if (lineActive) colors.highlight else colors.borderChip
                            )
                    )
                }
            }
        }
    }
}

/**
 * STEP 1: DETAILS
 * - Date & Time selector + quick date presets (`Now`, `Yesterday`)
 * - Title (optional) + last 3 used trip names suggestion strip
 * - Repeats schedule selector (`One-off` vs `Repeats Schedule`)
 * - Which car / carpool? selector across all configured car profiles in Settings
 * - Trip Notes (optional) input field
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Step1DetailsCard(
    uiState: LogTripUiState,
    viewModel: LogTripViewModel
) {
    val colors = ZaikiThemeTokens.colors
    val context = LocalContext.current
    val pickerTheme = pickerThemeRes()
    val dateFormat = remember { SimpleDateFormat("dd-MM-yyyy", Locale.US) }
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.US) }
    val currentTripDate = Date(uiState.form.tripDateMillis)
    val recentTripNames = uiState.recentTripNames
    val currency = uiState.settings.currencySymbol.ifBlank { "RM" }
    val availableVehicles = uiState.settings.effectiveVehicles

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Row 1: Date + Title (optional) side-by-side
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(0.95f)) {
                Text(
                    text = "Date",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zaikiSquishClickable(lightShape = ZaikiRadii.InputField) {
                            val cal = Calendar.getInstance().apply {
                                timeInMillis = uiState.form.tripDateMillis
                            }
                            DatePickerDialog(
                                context,
                                pickerTheme,
                                { _, year, month, dayOfMonth ->
                                    viewModel.onTripDateSelected(year, month, dayOfMonth)
                                },
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH),
                                cal.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        }
                        .clip(ZaikiRadii.InputField)
                        .background(colors.surfaceChip)
                        .border(BorderStroke(1.dp, colors.borderChip), ZaikiRadii.InputField)
                        .padding(horizontal = 12.dp, vertical = 13.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dateFormat.format(currentTripDate),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = "Change date",
                            tint = colors.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1.05f)) {
                ZaikiFormField(
                    label = "Title (optional)",
                    value = uiState.form.tripNameInput,
                    onValueChange = viewModel::onTripNameChange,
                    placeholder = "e.g. Trip to KL",
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                )
            }
        }

        // Quick Time + Date Strip
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ZaikiFilterChip(
                label = "Time ${timeFormat.format(currentTripDate)}",
                selected = true,
                onClick = {
                    val cal = Calendar.getInstance().apply {
                        timeInMillis = uiState.form.tripDateMillis
                    }
                    TimePickerDialog(
                        context,
                        pickerTheme,
                        { _, hourOfDay, minute ->
                            viewModel.onTripTimeSelected(hourOfDay, minute)
                        },
                        cal.get(Calendar.HOUR_OF_DAY),
                        cal.get(Calendar.MINUTE),
                        true
                    ).show()
                }
            )
            ZaikiFilterChip(
                label = "Now",
                selected = false,
                onClick = { viewModel.onSetTripDatePreset(System.currentTimeMillis()) }
            )
            ZaikiFilterChip(
                label = "Yesterday",
                selected = false,
                onClick = {
                    viewModel.onSetTripDatePreset(System.currentTimeMillis() - 24L * 60L * 60L * 1000L)
                }
            )
        }

        if (recentTripNames.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Recent Trip Names",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    recentTripNames.take(3).forEach { recentName ->
                        ZaikiFilterChip(
                            label = recentName,
                            selected = uiState.form.tripNameInput.equals(recentName, ignoreCase = true),
                            onClick = { viewModel.onTripNameChange(recentName) }
                        )
                    }
                }
            }
        }

        // Repeats Section: One-off vs Customizable Recurring Schedule
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Schedule",
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )

            val isRecurring = uiState.form.isRecurring

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ZaikiFilterChip(
                    label = "One-off",
                    selected = !isRecurring,
                    onClick = { viewModel.onToggleRecurring(false) }
                )
                ZaikiFilterChip(
                    label = "Repeats",
                    selected = isRecurring,
                    onClick = { viewModel.onToggleRecurring(true) }
                )
            }

            if (isRecurring) {
                Spacer(modifier = Modifier.height(4.dp))
                CustomRepeatScheduleCard(
                    intervalInput = uiState.form.recurrenceIntervalInput,
                    unit = uiState.form.recurrenceUnit,
                    tripDateMillis = uiState.form.tripDateMillis,
                    endDateMillis = uiState.form.recurrenceEndDate,
                    onIntervalChange = viewModel::onRecurrenceIntervalChange,
                    onStepInterval = viewModel::onStepRecurrenceInterval,
                    onUnitChange = viewModel::onRecurrenceUnitChange,
                    onEndDateChange = viewModel::onRecurrenceEndDateChange
                )
            } else {
                Text(
                    text = "Choose \"Repeats\" to log this trip again automatically on a schedule.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted
                )
            }
        }

        // Which car / carpool? (Supports choosing from all configured car profiles in Settings)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Which car / carpool?",
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                availableVehicles.forEach { profile ->
                    val isSelected = profile.id == uiState.selectedVehicleProfile.id
                    ZaikiFilterChip(
                        label = "${profile.name.uppercase()} (${profile.preferredFuelType} · ${formatMoney(currency, profile.ratePerKm)}/km)",
                        selected = isSelected,
                        onClick = { viewModel.onSelectVehicleProfile(profile) }
                    )
                }
            }
            if (availableVehicles.size == 1) {
                Text(
                    text = "Add more cars in Settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted
                )
            }
        }

        // Trip Notes (optional)
        ZaikiFormField(
            label = "Trip Notes (optional)",
            value = uiState.form.tripNotesInput,
            onValueChange = viewModel::onTripNotesChange,
            placeholder = "e.g. Picked up at the LRT",
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
        )
    }
}

/**
 * STEP 2: FUEL & DISTANCE
 * - Fuel price (`RM/L`) field
 * - 2x2 Interactive Box (`COST`, `LITERS`, `DISTANCE`, `FUEL EFFICIENCY`)
 * - Quick Distance Strip Suggestion (Max 5 chips: `5 km`, `10 km`, `15 km`, `25 km`, `40 km`)
 * - Collapsible Toll & Parking Override section
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Step2FuelCard(
    uiState: LogTripUiState,
    viewModel: LogTripViewModel,
    currency: String
) {
    val colors = ZaikiThemeTokens.colors
    val focusManager = LocalFocusManager.current
    val calc = uiState.liveFareResult
    val activeCar = uiState.selectedVehicleProfile
    var showTollParkingOverrides by remember {
        mutableStateOf(uiState.form.tollInput.isNotBlank() || uiState.form.parkingInput.isNotBlank())
    }

    val defaultFuelPriceDisplay = formatDecimal(activeCar.fuelPricePerLiter)
    val defaultMileageDisplay = when (activeCar.fuelEfficiencyUnit) {
        FuelEfficiencyUnit.KM_PER_LITER -> formatDecimal(activeCar.vehicleMileageKmPerL)
        FuelEfficiencyUnit.LITERS_PER_100KM -> formatDecimal(activeCar.litersPer100Km)
    }

    val fuelCostText = if ((uiState.form.distanceInput.toDoubleOrNull() ?: 0.0) > 0.0) {
        formatDecimal(calc.actualFuelCost)
    } else {
        ""
    }
    val litersText = if (uiState.estimatedFuelLiters > 0.0) {
        formatDecimal(uiState.estimatedFuelLiters)
    } else {
        ""
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ZaikiFormField(
            label = "Fuel price ($currency/L) · ${activeCar.name}",
            value = uiState.form.customFuelPriceInput,
            onValueChange = viewModel::onCustomFuelPriceChange,
            placeholder = defaultFuelPriceDisplay,
            suffix = "$currency/L",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )

        // 2x2 Interactive Telemetry Card (COST, LITERS, DISTANCE, FUEL EFFICIENCY)
        ZaikiDetailPanel(
            borderColor = colors.borderAccent,
            contentPadding = PaddingValues(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ZaikiFormField(
                    label = "COST",
                    value = fuelCostText,
                    onValueChange = viewModel::onFuelCostFigureChange,
                    keepsDraftWhileFocused = true,
                    placeholder = "0",
                    suffix = currency,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                ZaikiFormField(
                    label = "LITERS",
                    value = litersText,
                    onValueChange = viewModel::onFuelLitersFigureChange,
                    keepsDraftWhileFocused = true,
                    placeholder = "0",
                    suffix = "L",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ZaikiFormField(
                    label = "DISTANCE *",
                    value = uiState.form.distanceInput,
                    onValueChange = viewModel::onDistanceChange,
                    placeholder = "0",
                    suffix = "km",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                ZaikiFormField(
                    label = "FUEL EFFICIENCY",
                    value = uiState.form.customFuelConsumptionInput,
                    onValueChange = viewModel::onCustomFuelConsumptionChange,
                    placeholder = defaultMileageDisplay,
                    suffix = activeCar.fuelEfficiencyUnit.suffix,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Text(
            text = "Tap any figure to edit it — the others update automatically.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textMuted
        )

        // Quick Distance Suggestion Strip (Max 5 options)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("5", "10", "15", "25", "40").forEach { presetKm ->
                ZaikiFilterChip(
                    label = "$presetKm km",
                    selected = uiState.form.distanceInput == presetKm,
                    onClick = {
                        focusManager.clearFocus()
                        viewModel.onDistanceChange(presetKm)
                    }
                )
            }
        }

        // Expandable Toll & Parking Overrides Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .zaikiSquishClickable(lightShape = ZaikiRadii.InputField) {
                    showTollParkingOverrides = !showTollParkingOverrides
                }
                .semantics { stateDescription = if (showTollParkingOverrides) "Expanded" else "Collapsed" }
                .clip(ZaikiRadii.InputField)
                .background(colors.surfaceChip)
                .border(BorderStroke(1.dp, colors.borderChip), ZaikiRadii.InputField)
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Toll and parking (optional)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textBody,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (showTollParkingOverrides) "Hide" else "Show",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.highlightText,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (showTollParkingOverrides) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ZaikiFormField(
                    label = "Toll Fees",
                    value = uiState.form.tollInput,
                    onValueChange = viewModel::onTollChange,
                    placeholder = "0.00",
                    suffix = currency,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                ZaikiFormField(
                    label = "Parking Fees",
                    value = uiState.form.parkingInput,
                    onValueChange = viewModel::onParkingChange,
                    placeholder = "0.00",
                    suffix = currency,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * STEP 3: SPLIT & PASSENGERS
 * - Select riders for this trip (full riders list + inline `+ New Rider`)
 * - Auto Split vs Custom Rider Payment Value Override
 * - Quick payment override chips (`RM 2`, `RM 3`, `RM 5`, `RM 8`, `RM 10`)
 * - Per-rider custom payment override fields when Custom Override is active
 * - 3-way Payment Status Toggle (`Unpaid` | `Paid` | `Waived`)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Step3SplitCard(
    uiState: LogTripUiState,
    viewModel: LogTripViewModel,
    currency: String
) {
    val colors = ZaikiThemeTokens.colors
    val focusManager = LocalFocusManager.current
    val calc = uiState.liveFareResult
    val selectedRiders = uiState.savedRiders.filter { it.id in uiState.form.selectedRiderIds }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Who is riding on this trip? *",
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
            fontWeight = FontWeight.Bold
        )

        if (uiState.savedRiders.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                uiState.savedRiders.forEach { rider ->
                    val isSelected = rider.id in uiState.form.selectedRiderIds
                    ZaikiFilterChip(
                        label = rider.name,
                        selected = isSelected,
                        onClick = { viewModel.selectExistingRider(rider) }
                    )
                }
                ZaikiFilterChip(
                    label = "+ New Rider",
                    selected = uiState.form.isCreatingNewRider,
                    onClick = { viewModel.setCreatingNewRider(!uiState.form.isCreatingNewRider) }
                )
            }
        }

        if (uiState.form.isCreatingNewRider || uiState.savedRiders.isEmpty()) {
            ZaikiDetailPanel(contentPadding = PaddingValues(12.dp)) {
                ZaikiFormField(
                    label = "New Passenger Name *",
                    value = uiState.form.riderNameInput,
                    onValueChange = viewModel::onRiderNameChange,
                    placeholder = "e.g., Aiman",
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    ZaikiFormField(
                        label = "Phone (optional)",
                        value = uiState.form.riderPhoneInput,
                        onValueChange = viewModel::onRiderPhoneChange,
                        placeholder = "e.g., +60123456789",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.weight(1f)
                    )
                    if (uiState.savedRiders.isNotEmpty()) {
                        ZaikiSecondaryButton(
                            text = "+ Add",
                            enabled = uiState.form.riderNameInput.trim().isNotEmpty(),
                            isAccentTinted = true,
                            onClick = viewModel::addInlineNewRiderToSelection,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }

        ZaikiHairlineDivider()

        // Split Mode & Custom Payment Value Override
        Text(
            text = "Rider Payment Calculation",
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
            fontWeight = FontWeight.Bold
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ZaikiFilterChip(
                label = "Auto split",
                selected = !uiState.form.isCustomSplitOverride,
                onClick = { viewModel.onToggleCustomSplitOverride(false) }
            )
            ZaikiFilterChip(
                label = "Custom amount",
                selected = uiState.form.isCustomSplitOverride,
                onClick = { viewModel.onToggleCustomSplitOverride(true) }
            )
        }

        if (!uiState.form.isCustomSplitOverride) {
            ZaikiDetailPanel(contentPadding = PaddingValues(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (calc.isShortTrip) {
                                "Short-Trip Flat Tier"
                            } else {
                                "Fair Occupant Split (${calc.passengerCount} Pax + 1 Driver)"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (calc.isShortTrip) {
                                "Every selected passenger pays flat ${formatMoney(currency, uiState.effectiveSettings.shortTripFlatRate)}"
                            } else {
                                "Total trip cost ${formatMoney(currency, calc.totalTripFare)} divided by ${calc.totalOccupants} occupants"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "${formatMoney(currency, calc.riderShare)}/pax",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.highlightText,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        } else {
            // Custom Rider Payment Override Section
            ZaikiDetailPanel(
                borderColor = colors.borderAccent,
                contentPadding = PaddingValues(12.dp)
            ) {
                ZaikiFormField(
                    label = "Each rider pays",
                    value = uiState.form.customFarePerRiderInput,
                    onValueChange = viewModel::onCustomFarePerRiderChange,
                    placeholder = formatDecimal(calc.riderShare),
                    suffix = "$currency/pax",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Quick Custom Payment Suggestion Strip (Max 5 options)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("2", "3", "5", "8", "10").forEach { presetRm ->
                        ZaikiFilterChip(
                            label = "$currency $presetRm",
                            selected = uiState.form.customFarePerRiderInput == presetRm,
                            onClick = {
                                focusManager.clearFocus()
                                viewModel.onCustomFarePerRiderChange(presetRm)
                            }
                        )
                    }
                }

                // Individual Per-Rider Payment Override Inputs when multiple riders are selected
                if (selectedRiders.size > 1) {
                    Spacer(modifier = Modifier.height(10.dp))
                    ZaikiHairlineDivider()
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Or set each rider separately",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.highlightText
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        selectedRiders.forEach { rider ->
                            val individualValue = uiState.form.customRiderFareMap[rider.id]
                                ?: uiState.form.customFarePerRiderInput
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = rider.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                ZaikiFormField(
                                    label = "",
                                    value = individualValue,
                                    onValueChange = {
                                        viewModel.onCustomFareForSpecificRiderChange(rider.id, it)
                                    },
                                    keepsDraftWhileFocused = true,
                                    placeholder = formatDecimal(calc.riderShare),
                                    suffix = currency,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3-Way Payment Status Toggle (Unpaid vs Paid vs Waived)
        Text(
            text = "Payment Status",
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PaymentToggleOption(
                label = "Unpaid",
                selected = !uiState.form.isPaid && !uiState.form.isWaived,
                activeColor = colors.unavailable,
                onClick = { viewModel.onPaymentStatusSelect(isPaid = false, isWaived = false) },
                modifier = Modifier.weight(1f)
            )
            PaymentToggleOption(
                label = "Paid",
                selected = uiState.form.isPaid && !uiState.form.isWaived,
                activeColor = colors.available,
                onClick = { viewModel.onPaymentStatusSelect(isPaid = true, isWaived = false) },
                modifier = Modifier.weight(1f)
            )
            PaymentToggleOption(
                label = "Waived",
                selected = uiState.form.isWaived,
                activeColor = colors.highlightText,
                onClick = { viewModel.onPaymentStatusSelect(isPaid = true, isWaived = true) },
                modifier = Modifier.weight(1f)
            )
        }
        uiState.mixedStatusHint?.let { hint ->
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted
            )
        }
    }
}

/**
 * STEP 4: REVIEW
 * - Clean summary card with Vehicle, Title, Notes, Date, Repeats, 2x2 Grid (COST, DISTANCE, FUEL, PRICE), Split & Riders
 * - Highlighted `YOU'LL COLLECT` box at the bottom
 */
@Composable
private fun Step4ReviewCard(
    uiState: LogTripUiState,
    viewModel: LogTripViewModel,
    currency: String,
    isEditing: Boolean,
    onDeleted: () -> Unit
) {
    val colors = ZaikiThemeTokens.colors
    val calc = uiState.liveFareResult
    val dateFormat = remember { SimpleDateFormat("dd-MM-yyyy", Locale.US) }
    val selectedRiders = uiState.savedRiders.filter { it.id in uiState.form.selectedRiderIds }
    val riderNames = selectedRiders.map { it.name } + listOfNotNull(uiState.pendingNewRiderName)
    val ridersSummary = riderNames.joinToString(", ").ifBlank { "1 Passenger" }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val repeatsLabel = if (!uiState.form.isRecurring) {
        "One-off"
    } else {
        val interval = (uiState.form.recurrenceIntervalInput.toIntOrNull() ?: 1).coerceAtLeast(1)
        val unitWord = if (interval == 1) uiState.form.recurrenceUnit.singular else uiState.form.recurrenceUnit.plural
        val repeatText = "Every $interval $unitWord"
        if (uiState.form.recurrenceEndDate != null) {
            val endStr = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(uiState.form.recurrenceEndDate!!))
            "$repeatText until $endStr"
        } else {
            repeatText
        }
    }

    val splitSummaryLabel = if (uiState.form.isCustomSplitOverride) {
        val fares = selectedRiders.map { uiState.effectiveFareForRider(it.id) }.distinct()
        if (fares.size > 1) {
            "Custom (set per rider)"
        } else {
            "Custom (${formatMoney(currency, fares.firstOrNull() ?: uiState.effectiveFareForRider())}/pax)"
        }
    } else {
        "Auto (${formatMoney(currency, calc.riderShare)}/pax)"
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ZaikiBentoCard(contentPadding = PaddingValues(16.dp)) {
            ReviewKeyValueRow(
                label = "Vehicle",
                value = "${uiState.selectedVehicleProfile.name.uppercase()} (${uiState.selectedVehicleProfile.preferredFuelType})"
            )
            if (uiState.form.tripNameInput.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                ReviewKeyValueRow(
                    label = "Title",
                    value = uiState.form.tripNameInput.trim()
                )
            }
            if (uiState.form.tripNotesInput.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                ReviewKeyValueRow(
                    label = "Notes",
                    value = uiState.form.tripNotesInput.trim()
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            ReviewKeyValueRow(
                label = "Date",
                value = dateFormat.format(Date(uiState.form.tripDateMillis))
            )
            Spacer(modifier = Modifier.height(8.dp))
            ReviewKeyValueRow(
                label = "Repeats",
                value = repeatsLabel
            )

            Spacer(modifier = Modifier.height(12.dp))
            ZaikiHairlineDivider()
            Spacer(modifier = Modifier.height(12.dp))

            // 2x2 Telemetry Summary Grid (COST, DISTANCE, FUEL, PRICE)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "COST",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatMoney(currency, calc.totalTripFare),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "DISTANCE",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${formatDecimal(calc.distanceKm)} km",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "FUEL",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${String.format(Locale.US, "%.2f", uiState.estimatedFuelLiters)} L",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PRICE",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${formatMoney(currency, uiState.effectiveSettings.fuelPricePerLiter)}/L",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            ZaikiHairlineDivider()
            Spacer(modifier = Modifier.height(12.dp))

            ReviewKeyValueRow(
                label = "Riders (${calc.passengerCount})",
                value = ridersSummary
            )
            Spacer(modifier = Modifier.height(8.dp))
            ReviewKeyValueRow(
                label = "Split",
                value = splitSummaryLabel
            )
            Spacer(modifier = Modifier.height(8.dp))
            ReviewKeyValueRow(
                label = "Status",
                value = uiState.paymentSummaryLabel
            )
        }

        // Bottom Highlight Card: YOU'LL COLLECT / WAIVED
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ZaikiRadii.Card)
                .background(colors.accentWash)
                .border(BorderStroke(1.dp, colors.borderAccent), ZaikiRadii.Card)
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (uiState.isFreeForEveryone) "WAIVED TRIP (FREE)" else "YOU'LL COLLECT",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (uiState.isFreeForEveryone) colors.highlightText else colors.textMuted,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = formatMoney(currency, uiState.totalYouWillCollect),
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (uiState.isFreeForEveryone) colors.highlightText else colors.available,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        if (isEditing) {
            ZaikiSecondaryButton(
                text = "Delete trip",
                onClick = { showDeleteDialog = true },
                isDestructive = true,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp)
            )
        }
    }

    if (showDeleteDialog) {
        ZaikiConfirmDialog(
            title = "Delete this trip?",
            message = tripDeletionWarning(uiState.form.existingGroupTrips.map { it.riderName }),
            confirmLabel = "Delete trip",
            onConfirm = {
                showDeleteDialog = false
                viewModel.deleteEditingTrip(onDeleted = onDeleted)
            },
            onDismiss = { showDeleteDialog = false }
        )
    }
}

@Composable
private fun ReviewKeyValueRow(
    label: String,
    value: String
) {
    val colors = ZaikiThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textMuted
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textPrimary,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.End,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun PaymentToggleOption(
    label: String,
    selected: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZaikiThemeTokens.colors
    val borderColor = if (selected) activeColor else colors.borderChip
    val bgColor = if (selected) activeColor.copy(alpha = 0.14f) else colors.surfaceChip
    val textColor = if (selected) activeColor else colors.textMuted
    val surface = rememberOutlinedSurface(ZaikiRadii.Button, fill = bgColor, border = borderColor)

    Box(
        modifier = modifier
            .zaikiSquishClickable(
                role = Role.RadioButton,
                lightShape = ZaikiRadii.Button,
                surface = surface,
                onClick = onClick
            )
            .semantics { this.selected = selected }
            .glassSurface(surface)
            .padding(vertical = 11.dp, horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = textColor,
            fontWeight = FontWeight.Bold
        )
    }
}

/** How often the trip repeats and when it stops, with the next date spelled out as a check. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomRepeatScheduleCard(
    intervalInput: String,
    unit: RecurrenceUnit,
    tripDateMillis: Long,
    endDateMillis: Long?,
    onIntervalChange: (String) -> Unit,
    onStepInterval: (Int) -> Unit,
    onUnitChange: (RecurrenceUnit) -> Unit,
    onEndDateChange: (Long?) -> Unit
) {
    val context = LocalContext.current
    val colors = ZaikiThemeTokens.colors
    val pickerTheme = pickerThemeRes()
    val endDateFormat = remember { SimpleDateFormat("d MMM yyyy", Locale.getDefault()) }
    val nextDateFormat = remember { SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()) }

    val interval = (intervalInput.toIntOrNull() ?: 1).coerceAtLeast(1)
    val nextTripMillis = computeNextOccurrenceMillis(tripDateMillis, interval, unit)
    val endsBeforeNextTrip = endDateMillis != null && nextTripMillis != null && nextTripMillis > endDateMillis

    val pickEndDate = {
        val shownDate = Calendar.getInstance().apply {
            timeInMillis = endDateMillis ?: nextTripMillis ?: tripDateMillis
        }
        DatePickerDialog(
            context,
            pickerTheme,
            { _, year, month, dayOfMonth ->
                val endOfDay = Calendar.getInstance().apply { set(year, month, dayOfMonth, 23, 59, 59) }
                onEndDateChange(endOfDay.timeInMillis)
            },
            shownDate.get(Calendar.YEAR),
            shownDate.get(Calendar.MONTH),
            shownDate.get(Calendar.DAY_OF_MONTH)
        ).apply { datePicker.minDate = tripDateMillis }.show()
    }

    ZaikiDetailPanel(contentPadding = PaddingValues(14.dp)) {
        RepeatFieldLabel("Repeat every")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IntervalStepper(
                input = intervalInput,
                interval = interval,
                onInputChange = onIntervalChange,
                onStep = onStepInterval
            )
            RecurrenceUnitPicker(
                unit = unit,
                isSingular = interval == 1,
                onUnitChange = onUnitChange,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        RepeatFieldLabel("Ends")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ZaikiFilterChip(
                label = "Never",
                selected = endDateMillis == null,
                onClick = { onEndDateChange(null) }
            )
            ZaikiFilterChip(
                label = if (endDateMillis == null) "On a date" else "On ${endDateFormat.format(Date(endDateMillis))}",
                selected = endDateMillis != null,
                onClick = pickEndDate
            )
        }

        if (nextTripMillis != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (endsBeforeNextTrip) {
                    "This will not repeat, because the next trip falls after the end date."
                } else {
                    "Next trip: ${nextDateFormat.format(Date(nextTripMillis))}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (endsBeforeNextTrip) colors.unavailable else colors.textMuted
            )
        }
    }
}

@Composable
private fun RepeatFieldLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = ZaikiThemeTokens.colors.textPrimary,
        fontWeight = FontWeight.Bold
    )
    Spacer(modifier = Modifier.height(8.dp))
}

private val RepeatControlHeight = 44.dp

/** Minus, a number that can also be typed, and plus. */
@Composable
private fun IntervalStepper(
    input: String,
    interval: Int,
    onInputChange: (String) -> Unit,
    onStep: (Int) -> Unit
) {
    val colors = ZaikiThemeTokens.colors
    Row(
        modifier = Modifier
            .height(RepeatControlHeight)
            .clip(ZaikiRadii.InputField)
            .background(colors.inputFill)
            .border(BorderStroke(1.dp, colors.borderChip), ZaikiRadii.InputField),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StepperButton(
            icon = Icons.Default.Remove,
            description = "Decrease",
            enabled = interval > 1,
            onClick = { onStep(-1) }
        )
        BasicTextField(
            value = input,
            onValueChange = onInputChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.titleMedium.copy(
                color = colors.highlightText,
                textAlign = TextAlign.Center
            ),
            cursorBrush = SolidColor(colors.highlight),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier
                .width(44.dp)
                .semantics { contentDescription = "Repeat interval" }
        )
        StepperButton(
            icon = Icons.Default.Add,
            description = "Increase",
            enabled = interval < MAX_RECURRENCE_INTERVAL,
            onClick = { onStep(1) }
        )
    }
}

@Composable
private fun StepperButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = ZaikiThemeTokens.colors
    ZaikiIconButton(
        icon = icon,
        description = description,
        tint = if (enabled) colors.textPrimary else colors.textFaint,
        onClick = onClick,
        touchSize = RepeatControlHeight,
        enabled = enabled
    )
}

@Composable
private fun RecurrenceUnitPicker(
    unit: RecurrenceUnit,
    isSingular: Boolean,
    onUnitChange: (RecurrenceUnit) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZaikiThemeTokens.colors
    var isExpanded by remember { mutableStateOf(false) }
    val surface = rememberOutlinedSurface(ZaikiRadii.InputField, fill = colors.inputFill, border = colors.borderChip)
    val menuSource = rememberGlassMenuSource(surface)
    fun nameOf(option: RecurrenceUnit) = if (isSingular) option.singular else option.plural

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(RepeatControlHeight)
                .glassMenuSource(menuSource)
                .zaikiSquishClickable(role = Role.DropdownList, lightShape = ZaikiRadii.InputField) { isExpanded = true }
                .glassSurface(surface)
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = nameOf(unit),
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 1
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = null,
                tint = colors.textMuted
            )
        }
        ZaikiGlassDropdownMenu(
            expanded = isExpanded,
            source = menuSource,
            onDismissRequest = { isExpanded = false }
        ) {
            RecurrenceUnit.entries.filter { it != RecurrenceUnit.NONE }.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = nameOf(option),
                            color = if (option == unit) colors.highlightText else colors.textPrimary
                        )
                    },
                    onClick = {
                        onUnitChange(option)
                        isExpanded = false
                    }
                )
            }
        }
    }
}

/** Says who loses their record of the trip, because one trip is shared by everyone who rode on it. */
internal fun tripDeletionWarning(riderNames: List<String>): String {
    val names = riderNames.distinct()
    val scope = if (names.size > 1) " for ${names.dropLast(1).joinToString(", ")} and ${names.last()}" else ""
    return "This removes the trip and its payment record$scope. It cannot be undone."
}

@Composable
@StyleRes
private fun pickerThemeRes(): Int = if (ZaikiThemeTokens.colors.isDark) {
    R.style.ThemeOverlay_TripPawl_Picker_Dark
} else {
    R.style.ThemeOverlay_TripPawl_Picker_Light
}
