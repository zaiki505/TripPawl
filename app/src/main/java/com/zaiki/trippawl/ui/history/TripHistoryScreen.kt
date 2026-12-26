package com.zaiki.trippawl.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zaiki.trippawl.domain.model.GroupedTrip
import com.zaiki.trippawl.domain.model.countLabel
import com.zaiki.trippawl.domain.model.PaymentStatus
import com.zaiki.trippawl.domain.model.Trip
import com.zaiki.trippawl.domain.model.TripFilter
import com.zaiki.trippawl.domain.model.paymentStatus
import com.zaiki.trippawl.ui.components.ZaikiBackToTopButton
import com.zaiki.trippawl.ui.components.ZaikiBentoCard
import com.zaiki.trippawl.ui.components.ZaikiCircularAddFab
import com.zaiki.trippawl.ui.components.ZaikiConfirmDialog
import com.zaiki.trippawl.ui.components.ZaikiFilterChip
import com.zaiki.trippawl.ui.components.ZaikiFormField
import com.zaiki.trippawl.ui.components.ZaikiHairlineDivider
import com.zaiki.trippawl.ui.components.ZaikiPaymentStatusChip
import com.zaiki.trippawl.ui.components.ZaikiPrimaryButton
import com.zaiki.trippawl.ui.components.ZaikiSecondaryButton
import com.zaiki.trippawl.ui.components.ZaikiSectionHeader
import com.zaiki.trippawl.ui.components.ZaikiStatusToast
import com.zaiki.trippawl.ui.components.ZaikiTagCategory
import com.zaiki.trippawl.ui.components.ZaikiTagPill
import com.zaiki.trippawl.ui.dashboard.DashboardTimeFilterPill
import com.zaiki.trippawl.ui.dashboard.GroupedTripTags
import com.zaiki.trippawl.ui.dashboard.RiderPaymentChips
import com.zaiki.trippawl.ui.dashboard.formatDecimal
import com.zaiki.trippawl.ui.dashboard.formatMoney
import com.zaiki.trippawl.ui.dashboard.totalColor
import com.zaiki.trippawl.ui.dashboard.totalDecoration
import com.zaiki.trippawl.ui.glass.LocalAuroraBackdrop
import com.zaiki.trippawl.ui.glass.ZaikiGlassAlertDialog
import com.zaiki.trippawl.ui.glass.glassSource
import com.zaiki.trippawl.ui.glass.plus
import com.zaiki.trippawl.ui.glass.rememberGlassSource
import com.zaiki.trippawl.ui.logtrip.tripDeletionWarning
import com.zaiki.trippawl.ui.theme.ZaikiDimens
import com.zaiki.trippawl.ui.theme.ZaikiRadii
import com.zaiki.trippawl.ui.theme.ZaikiThemeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Trip History & Ledger Screen
 * - Time Grouping Pill (`Week | Month | All Time`) to group trips into Weekly, Monthly, or All Time sections.
 * - Each section displays 3 status total tags: Paid Total, Unpaid Total, and Waived Total.
 * - Search bar filters by trip name, passenger name, or notes.
 * - Tap individual passenger chips or group badge to toggle payment status; tap card to manage/edit.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TripHistoryScreen(
    viewModel: TripHistoryViewModel,
    onEditTrip: (Long) -> Unit,
    onLogNewTripClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = ZaikiThemeTokens.colors
    val currency = uiState.settings.currencySymbol
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val showBackToTop by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 260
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
                .glassSource(listSource),
            contentPadding = ZaikiDimens.screenPadding(
                bottom = ZaikiDimens.NavPillClearance + ZaikiDimens.FabClearance
            ),
            verticalArrangement = Arrangement.spacedBy(ZaikiDimens.SectionGap)
        ) {
            // 1. Header
            item {
                ZaikiSectionHeader(
                    kicker = "TRIP HISTORY",
                    title = "All Trips",
                    trailingContent = {
                        ZaikiPrimaryButton(
                            text = "+ Log Trip",
                            onClick = onLogNewTripClick,
                            contentPadding = PaddingValues(horizontal = 15.dp, vertical = 9.dp)
                        )
                    }
                )
            }

            // 1.5 Time Grouping Option Pill (Week | Month | All Time)
            item {
                DashboardTimeFilterPill(
                    selectedFilter = uiState.timeFilter,
                    onFilterSelected = viewModel::onTimeFilterSelected,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }

            // 2. Search Bar & Filter Chips (one per TripFilter, plus "Remind me")
            item {
                ZaikiBentoCard(contentPadding = PaddingValues(ZaikiDimens.CardPaddingCompact)) {
                    ZaikiFormField(
                        label = "",
                        value = uiState.searchQuery,
                        onValueChange = viewModel::onSearchQueryChange,
                        placeholder = "Search trips or riders",
                        trailingContent = if (uiState.searchQuery.isEmpty()) {
                            null
                        } else {
                            {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear search",
                                    tint = colors.textMuted,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { viewModel.onSearchQueryChange("") }
                                        .padding(4.dp)
                                        .size(18.dp)
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TripFilter.entries.forEach { filter ->
                            ZaikiFilterChip(
                                label = filter.label,
                                selected = uiState.activeFilter == filter,
                                badgeCount = uiState.filterCounts[filter] ?: 0,
                                onClick = { viewModel.onFilterChange(filter) }
                            )
                        }
                        if ((uiState.filterCounts[TripFilter.UNPAID_ONLY] ?: 0) > 0) {
                            ZaikiFilterChip(
                                label = "Remind me",
                                selected = false,
                                onClick = viewModel::sendUnpaidAlertForAll
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Tap a trip to manage it. Tap a status to mark it paid or waived.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                }
            }

            // 3. Filtered & Time-Grouped Trips List (Week / Month / All Time sections)
            if (uiState.groupedSections.isEmpty()) {
                item {
                    val hasNoTripsAtAll = (uiState.filterCounts[TripFilter.ALL] ?: 0) == 0 && uiState.searchQuery.isBlank()
                    ZaikiBentoCard {
                        Text(
                            text = if (hasNoTripsAtAll) "No trips yet" else "No matching trips",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = when {
                                hasNoTripsAtAll -> "Log your first trip and it will show up here."
                                uiState.searchQuery.isNotBlank() -> "Nothing matches \"${uiState.searchQuery.trim()}\"."
                                else -> "There are no trips under \"${uiState.activeFilter.label}\"."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        if (hasNoTripsAtAll) {
                            ZaikiPrimaryButton(text = "+ Log Trip", onClick = onLogNewTripClick)
                        } else {
                            ZaikiSecondaryButton(
                                text = "Show all trips",
                                isAccentTinted = true,
                                onClick = {
                                    viewModel.onSearchQueryChange("")
                                    viewModel.onFilterChange(TripFilter.ALL)
                                }
                            )
                        }
                    }
                }
            } else {
                uiState.groupedSections.forEach { section ->
                    item(key = "header_${section.key}") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = section.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.highlightText,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = section.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SectionStatusTotalTag(
                                    label = "Paid ${formatMoney(currency, section.paidTotal)}",
                                    tint = colors.available
                                )
                                SectionStatusTotalTag(
                                    label = "Unpaid ${formatMoney(currency, section.unpaidTotal)}",
                                    tint = colors.unavailable
                                )
                                SectionStatusTotalTag(
                                    label = "Waived ${formatMoney(currency, section.waivedTotal)}",
                                    tint = colors.highlightText
                                )
                            }
                        }
                    }

                    items(
                        items = section.groups,
                        key = { "${section.key}_${it.groupKey}" }
                    ) { group ->
                        GroupedTripLedgerDetailCard(
                            group = group,
                            currencySymbol = currency,
                            onStatusSelected = { viewModel.setGroupPaymentStatus(group, it) },
                            onRiderStatusSelected = viewModel::setSharePaymentStatus,
                            onOpenActions = { viewModel.openGroupActionsDialog(group) }
                        )
                    }
                }
            }
        }

        // Back-to-Top Arrow Button when scrolled down
        ZaikiBackToTopButton(
            visible = showBackToTop,
            onClick = {
                coroutineScope.launch {
                    listState.animateScrollToItem(0)
                }
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 27.dp, bottom = 148.dp),
            backdrop = floatingBackdrop
        )

        // Circular '+' FAB above the floating navigation bar
        ZaikiCircularAddFab(
            onClick = onLogNewTripClick,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 22.dp, bottom = 82.dp),
            backdrop = floatingBackdrop
        )

        ZaikiStatusToast(
            message = uiState.statusBannerMessage,
            onTimeout = viewModel::clearStatusBanner,
            onUndo = viewModel::undoPaymentChange,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = ZaikiDimens.ScreenHorizontal, end = 88.dp, bottom = 84.dp)
        )
    }

    // Tap / Long-press Edit or Delete Modal Dialog
    val selectedGroup = uiState.selectedGroupForAction
    var groupToDelete by remember { mutableStateOf<GroupedTrip?>(null) }
    groupToDelete?.let { group ->
        ZaikiConfirmDialog(
            title = "Delete this trip?",
            message = tripDeletionWarning(group.passengerNames),
            confirmLabel = "Delete trip",
            onConfirm = {
                groupToDelete = null
                viewModel.deleteGroup(group)
            },
            onDismiss = { groupToDelete = null }
        )
    }
    if (selectedGroup != null && groupToDelete == null) {
        ZaikiGlassAlertDialog(
            onDismissRequest = viewModel::dismissGroupActionsDialog,
            title = {
                Column {
                    Text(
                        text = "MANAGE TRIP",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.highlightText
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${selectedGroup.displayTitle} · ${selectedGroup.passengerCount} Pax",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = (if (selectedGroup.tripName.isNotBlank()) "Riders: ${selectedGroup.passengerNamesSummary}\n" else "") +
                            "Total: ${formatMoney(currency, selectedGroup.totalPassengersFare)} " +
                            "(${formatMoney(currency, selectedGroup.sharePerPerson)} / pax)" +
                            (if (selectedGroup.vehicleName.isNotBlank()) "\nCar: ${selectedGroup.vehicleName}" else "") +
                            (if (selectedGroup.tripNotes.isNotBlank()) "\nNotes: ${selectedGroup.tripNotes}" else "") +
                            (if (selectedGroup.waivedCount > 0) "\nWaived: ${countLabel(selectedGroup.waivedCount, "share")} (${formatMoney(currency, selectedGroup.waivedTotalFare)})" else "") +
                            (selectedGroup.recurrenceSummaryLabel?.let { "\nRepeats: $it" } ?: ""),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textBody
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    ZaikiPrimaryButton(
                        text = "Edit trip",
                        onClick = {
                            val id = selectedGroup.primaryTripId
                            viewModel.dismissGroupActionsDialog()
                            onEditTrip(id)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!selectedGroup.isAllPaid) {
                        ZaikiSecondaryButton(
                            text = "Remind me to collect",
                            onClick = { viewModel.sendUnpaidAlertForGroup(selectedGroup) },
                            isAccentTinted = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    val setTripStatus = { status: PaymentStatus ->
                        viewModel.setGroupPaymentStatus(selectedGroup, status)
                        viewModel.dismissGroupActionsDialog()
                    }
                    if (selectedGroup.paymentStatus == PaymentStatus.UNPAID) {
                        val isPartlySettled = selectedGroup.paidCount > 0
                        ZaikiSecondaryButton(
                            text = if (isPartlySettled) "Mark the rest paid" else "Mark as paid",
                            onClick = { setTripStatus(PaymentStatus.PAID) },
                            isAccentTinted = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        ZaikiSecondaryButton(
                            text = if (isPartlySettled) "Waive the rest" else "Waive (free ride)",
                            onClick = { setTripStatus(PaymentStatus.WAIVED) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        ZaikiSecondaryButton(
                            text = "Mark as unpaid",
                            onClick = { setTripStatus(PaymentStatus.UNPAID) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (selectedGroup.passengerShares.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "EACH PASSENGER",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.highlightText
                        )
                        selectedGroup.passengerShares.forEach { share ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ZaikiRadii.InputField)
                                    .background(colors.surfaceChip)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = share.riderName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = formatMoney(currency, share.calculatedFare),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textMuted
                                    )
                                }
                                ZaikiPaymentStatusChip(
                                    status = share.paymentStatus,
                                    onStatusSelected = { viewModel.setSharePaymentStatus(share, it) }
                                )
                            }
                        }
                    }
                    ZaikiSecondaryButton(
                        text = "Delete trip",
                        isDestructive = true,
                        onClick = { groupToDelete = selectedGroup },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                ZaikiSecondaryButton(
                    text = "Close",
                    onClick = viewModel::dismissGroupActionsDialog,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        )
    }
}

@Composable
private fun SectionStatusTotalTag(
    label: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(ZaikiRadii.Pill)
            .background(tint.copy(alpha = 0.14f))
            .border(BorderStroke(1.dp, tint.copy(alpha = 0.45f)), ZaikiRadii.Pill)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = FontWeight.Bold
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GroupedTripLedgerDetailCard(
    group: GroupedTrip,
    currencySymbol: String,
    onStatusSelected: (PaymentStatus) -> Unit,
    onRiderStatusSelected: (Trip, PaymentStatus) -> Unit,
    onOpenActions: (() -> Unit)? = null
) {
    val colors = ZaikiThemeTokens.colors
    val dateFormat = SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.US)

    // Solid opaque backing (`colors.bgPage`) behind the glass card prevents the SwipeToDismissBox
    // green/red action track from ever bleeding through the card during a swipe gesture.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ZaikiRadii.Card)
            .background(colors.bgPage)
    ) {
        ZaikiBentoCard(
            contentPadding = PaddingValues(16.dp),
            onLongClick = onOpenActions,
            onClick = onOpenActions
        ) {
            // Top Row: Trip Name (e.g. "Monday Class") + Passenger Count Badge + Tier Tag + Payment Status Chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.displayTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    GroupedTripTags(group)
                    Spacer(modifier = Modifier.height(4.dp))
                    // Without a trip name the title already lists the riders.
                    val paxSubtitle = listOfNotNull(
                        group.passengerNamesSummary.takeIf { group.tripName.isNotBlank() },
                        group.vehicleName.takeIf { it.isNotBlank() }
                    ).joinToString(" · ")
                    if (paxSubtitle.isNotEmpty()) {
                        Text(
                            text = paxSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textBody,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                    Text(
                        text = dateFormat.format(Date(group.tripDate)) +
                            if (group.customFuelMileageKmPerL != null) {
                                " · ${formatDecimal(group.customFuelMileageKmPerL)} km/L"
                            } else {
                                ""
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                    if (group.tripNotes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Note: ${group.tripNotes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.highlightText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.padding(start = 8.dp))

                ZaikiPaymentStatusChip(
                    status = group.paymentStatus,
                    onStatusSelected = onStatusSelected
                )
            }

            // Passenger Payment Pills rendered consistently for both 1-pax and multi-pax trips
            if (group.passengerShares.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                RiderPaymentChips(
                    shares = group.passengerShares,
                    currencySymbol = currencySymbol,
                    onStatusSelected = onRiderStatusSelected
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            ZaikiHairlineDivider()
            Spacer(modifier = Modifier.height(10.dp))

            // Breakdown Grid: Distance, Toll/Park, Share/Pax, Total Passengers RM
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                LedgerMetricColumn(
                    label = "DISTANCE",
                    value = "${formatDecimal(group.distanceKm)} km",
                    modifier = Modifier.weight(1f)
                )
                LedgerMetricColumn(
                    label = if (group.parkingAmount > 0.0) "TOLL/PARK" else "TOLL",
                    value = formatMoney(currencySymbol, group.tollAmount + group.parkingAmount),
                    modifier = Modifier.weight(1f)
                )
                LedgerMetricColumn(
                    label = "PER PAX",
                    value = formatMoney(currencySymbol, group.sharePerPerson),
                    modifier = Modifier.weight(1f)
                )
                LedgerMetricColumn(
                    label = "TOTAL",
                    value = formatMoney(currencySymbol, group.totalPassengersFare),
                    modifier = Modifier.weight(1f),
                    alignEnd = true,
                    valueColor = group.totalColor(),
                    valueDecoration = group.totalDecoration
                )
            }
            if (group.isSettledWithWaivedShares) {
                Text(
                    text = "Received ${formatMoney(currencySymbol, group.receivedTotalFare)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.available,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

@Composable
internal fun TripLedgerDetailCard(
    trip: Trip,
    currencySymbol: String,
    onStatusSelected: (PaymentStatus) -> Unit,
    onLongPress: (() -> Unit)? = null
) {
    val colors = ZaikiThemeTokens.colors
    val dateFormat = SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.US)
    val cardTitle = trip.tripName.trim().ifEmpty { trip.riderName }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ZaikiRadii.Card)
            .background(colors.bgPage)
    ) {
        ZaikiBentoCard(
            contentPadding = PaddingValues(16.dp),
            onLongClick = onLongPress,
            onClick = onLongPress
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = cardTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ZaikiTagPill(
                            text = "${trip.passengerCount.coerceAtLeast(1)} Pax",
                            category = ZaikiTagCategory.PERSONAL
                        )
                        ZaikiTagPill(
                            text = if (trip.isAutoTracked) "GPS" else if (trip.isShortTrip) "Short" else "Long",
                            category = if (trip.isAutoTracked) {
                                ZaikiTagCategory.PERSONAL
                            } else if (trip.isShortTrip) {
                                ZaikiTagCategory.WEB
                            } else {
                                ZaikiTagCategory.SYSTEM
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = buildString {
                            if (trip.tripName.isNotBlank()) append("${trip.riderName} · ")
                            append(dateFormat.format(Date(trip.tripDate)))
                            if (trip.vehicleName.isNotBlank()) {
                                append(" · ${trip.vehicleName}")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                    if (trip.tripNotes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Note: ${trip.tripNotes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.highlightText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.padding(start = 8.dp))

                ZaikiPaymentStatusChip(
                    status = trip.paymentStatus,
                    onStatusSelected = onStatusSelected
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            ZaikiHairlineDivider()
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                LedgerMetricColumn(
                    label = "DISTANCE",
                    value = "${formatDecimal(trip.distanceKm)} km",
                    modifier = Modifier.weight(1f)
                )
                LedgerMetricColumn(
                    label = if (trip.parkingAmount > 0.0) "TOLL/PARK" else "TOLL",
                    value = formatMoney(currencySymbol, trip.tollAmount + trip.parkingAmount),
                    modifier = Modifier.weight(1f)
                )
                LedgerMetricColumn(
                    label = "TOTAL",
                    value = formatMoney(currencySymbol, trip.totalTripCost),
                    modifier = Modifier.weight(1f)
                )
                LedgerMetricColumn(
                    label = "SHARE",
                    value = formatMoney(currencySymbol, trip.calculatedFare),
                    modifier = Modifier.weight(1f),
                    alignEnd = true
                )
            }
        }
    }
}

@Composable
private fun LedgerMetricColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    alignEnd: Boolean = false,
    valueColor: Color = ZaikiThemeTokens.colors.textPrimary,
    valueDecoration: TextDecoration? = null
) {
    val colors = ZaikiThemeTokens.colors
    Column(
        modifier = modifier,
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textFaint,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = valueColor,
            textDecoration = valueDecoration,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
