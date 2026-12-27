package com.zaiki.trippawl.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zaiki.trippawl.domain.usecase.PaymentChange
import com.zaiki.trippawl.ui.glass.ZaikiGlassAlertDialog
import com.zaiki.trippawl.ui.glass.blurredScrollEdges
import com.zaiki.trippawl.ui.theme.ZaikiRadii
import com.zaiki.trippawl.ui.theme.ZaikiThemeTokens
import kotlinx.coroutines.delay

private const val STATUS_TOAST_MILLIS = 5_000L
private const val UNDO_TOAST_MILLIS = 8_000L

/** Result of an action. When [undo] is set, the toast offers to take the action back. */
data class StatusMessage(val text: String, val undo: PaymentChange? = null)

/** Asks before something that cannot be undone. [message] should say exactly what will be lost. */
@Composable
fun ZaikiConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    isDestructive: Boolean = true,
    dismissLabel: String = "Cancel"
) {
    val colors = ZaikiThemeTokens.colors
    ZaikiGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary
            )
        },
        text = {
            val scrollState = rememberScrollState()
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textBody,
                modifier = Modifier.blurredScrollEdges(scrollState).verticalScroll(scrollState)
            )
        },
        confirmButton = {
            ZaikiPrimaryButton(
                text = confirmLabel,
                onClick = onConfirm,
                isDestructive = isDestructive,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
            )
        },
        dismissButton = {
            ZaikiSecondaryButton(
                text = dismissLabel,
                onClick = onDismiss,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            )
        }
    )
}

/**
 * Short-lived message that floats over the screen, so the result of an action is visible wherever
 * the list happens to be scrolled. TalkBack reads it out when it appears.
 */
@Composable
fun ZaikiStatusToast(
    message: StatusMessage?,
    onTimeout: () -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    onUndo: (PaymentChange) -> Unit = {}
) {
    val colors = ZaikiThemeTokens.colors
    val currentOnTimeout by rememberUpdatedState(onTimeout)

    // Holds the text while the toast fades out, after the message itself has been cleared.
    var shownMessage by remember { mutableStateOf(StatusMessage("")) }
    LaunchedEffect(message) {
        if (message != null) {
            shownMessage = message
            delay(if (message.undo != null) UNDO_TOAST_MILLIS else STATUS_TOAST_MILLIS)
            currentOnTimeout()
        }
    }

    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        val accent = if (isError) colors.unavailable else colors.available
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(elevation = 12.dp, shape = ZaikiRadii.Panel)
                .clip(ZaikiRadii.Panel)
                .background(colors.sheetBg)
                .background(accent.copy(alpha = 0.10f))
                .border(BorderStroke(1.dp, accent.copy(alpha = 0.45f)), ZaikiRadii.Panel)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = shownMessage.text,
                style = MaterialTheme.typography.bodySmall,
                color = accent,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            shownMessage.undo?.let { change ->
                ZaikiSecondaryButton(
                    text = "Undo",
                    onClick = { onUndo(change) },
                    isAccentTinted = true,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}
