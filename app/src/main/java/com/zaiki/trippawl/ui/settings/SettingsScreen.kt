package com.zaiki.trippawl.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zaiki.trippawl.ui.components.StatusMessage
import com.zaiki.trippawl.ui.components.ZaikiBentoCard
import com.zaiki.trippawl.ui.components.ZaikiConfirmDialog
import com.zaiki.trippawl.ui.components.ZaikiHairlineDivider
import com.zaiki.trippawl.ui.components.ZaikiSectionHeader
import com.zaiki.trippawl.ui.components.ZaikiStatusToast
import com.zaiki.trippawl.ui.components.zaikiSquishClickable
import com.zaiki.trippawl.ui.components.zaikiSquishCombinedClickable
import com.zaiki.trippawl.ui.theme.ZaikiDimens
import com.zaiki.trippawl.ui.theme.ZaikiThemeTokens

/**
 * Settings as a short list. Each row shows its current value and opens a sheet to change it.
 *
 * Switches and choices apply at once. Typed values wait for the Save button of their sheet.
 */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var openSection by rememberSaveable { mutableStateOf<SettingsSection?>(null) }
    var isResetDialogOpen by remember { mutableStateOf(false) }

    LifecycleResumeEffect(viewModel) {
        viewModel.refreshNotificationAccess()
        onPauseOrDispose {}
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = ZaikiDimens.screenPadding(),
            verticalArrangement = Arrangement.spacedBy(ZaikiDimens.SectionGap)
        ) {
            item { ZaikiSectionHeader(kicker = "Prices, drives and backup", title = "Settings") }

            items(SettingsGroup.entries) { group ->
                SettingsGroupCard(
                    group = group,
                    uiState = uiState,
                    onOpen = { section ->
                        viewModel.startEditing()
                        openSection = section
                    }
                )
            }

            item { ResetButton(onClick = { isResetDialogOpen = true }) }
        }

        // An open sheet shows messages itself, because it would cover this one.
        ZaikiStatusToast(
            message = uiState.statusMessage?.takeIf { openSection == null }?.let { StatusMessage(it) },
            onTimeout = viewModel::clearStatusMessage,
            isError = uiState.isError,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = ZaikiDimens.ScreenHorizontal)
                .padding(bottom = 84.dp)
        )
    }

    openSection?.let { section ->
        SettingsSheet(
            section = section,
            uiState = uiState,
            viewModel = viewModel,
            onClosed = {
                viewModel.startEditing()
                openSection = null
            }
        )
    }

    if (isResetDialogOpen) {
        ZaikiConfirmDialog(
            title = "Reset all settings?",
            message = "Your cars, prices, Bluetooth devices and reminders go back to their defaults. " +
                "Trips and riders are not touched.",
            confirmLabel = "Reset",
            onConfirm = {
                isResetDialogOpen = false
                viewModel.resetDefaults()
            },
            onDismiss = { isResetDialogOpen = false }
        )
    }
}

@Composable
private fun SettingsGroupCard(
    group: SettingsGroup,
    uiState: SettingsUiState,
    onOpen: (SettingsSection) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = group.title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = ZaikiThemeTokens.colors.highlightText,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .padding(horizontal = ZaikiDimens.CardPadding)
                .semantics { heading() }
        )
        ZaikiBentoCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            group.sections.forEachIndexed { index, section ->
                if (index > 0) ZaikiHairlineDivider(Modifier.padding(horizontal = ZaikiDimens.CardPadding))
                SettingsRow(
                    title = section.title,
                    value = uiState.summaryOf(section),
                    onClick = { onOpen(section) }
                )
            }
        }
    }
}

@Composable
private fun SettingsRow(title: String, value: String, onClick: () -> Unit) {
    val colors = ZaikiThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .zaikiSquishCombinedClickable(onClick = onClick)
            .padding(horizontal = ZaikiDimens.CardPadding, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.textMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}

/** Kept small and last, away from the rows people tap every day. */
@Composable
private fun ResetButton(onClick: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .zaikiSquishClickable(onClick = onClick)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Reset to defaults",
                style = MaterialTheme.typography.labelLarge,
                color = ZaikiThemeTokens.colors.unavailable
            )
        }
    }
}
