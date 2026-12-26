package com.zaiki.trippawl.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.zaiki.trippawl.ui.theme.ZaikiRadii
import com.zaiki.trippawl.ui.theme.ZaikiThemeTokens

private val SheetShape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)

/**
 * Matches the sheet window's status and navigation bar icons to the app theme.
 *
 * [ModalBottomSheet] opens its own window and follows the system theme there, which leaves dark icons
 * on a dark sheet when the app's theme toggle differs from the phone's.
 */
@Composable
private fun SheetSystemBars(isDark: Boolean) {
    val view = LocalView.current
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !isDark
            isAppearanceLightNavigationBars = !isDark
        }
    }
}

/**
 * Bottom sheet made of glass over the current screen.
 *
 * The glass is drawn on the content, not passed to [ModalBottomSheet], because the sheet's own
 * modifier does not move with it while it slides.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZaikiGlassSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = ZaikiThemeTokens.colors
    val screen = LocalScreenBackdrop.current
    val sheetSource = rememberGlassSource()

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = SheetShape,
        containerColor = Color.Transparent,
        contentColor = colors.textPrimary,
        tonalElevation = 0.dp,
        scrimColor = colors.scrim,
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
    ) {
        SheetSystemBars(isDark = colors.isDark)
        GlassContent(screen = screen + sheetSource) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassSource(sheetSource)
                    .liquidGlass(
                        backdrop = screen,
                        shape = SheetShape,
                        material = GlassMaterials.Sheet,
                        tint = colors.sheetBg
                    )
                    .windowInsetsPadding(BottomSheetDefaults.windowInsets)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .semantics {
                            contentDescription = "Drag handle"
                            dismiss {
                                onDismissRequest()
                                true
                            }
                        }
                        .padding(vertical = 14.dp)
                        .size(width = 36.dp, height = 5.dp)
                        .background(colors.textFaint, CircleShape)
                )
                content()
            }
        }
    }
}

@Composable
fun ZaikiGlassAlertDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null
) {
    val colors = ZaikiThemeTokens.colors
    val screen = LocalScreenBackdrop.current

    GlassContent(screen = screen) {
        AlertDialog(
            onDismissRequest = onDismissRequest,
            modifier = Modifier.glassDialogSurface(ZaikiRadii.Banner),
            shape = ZaikiRadii.Banner,
            containerColor = Color.Transparent,
            tonalElevation = 0.dp,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textBody,
            title = title,
            text = text,
            confirmButton = confirmButton,
            dismissButton = dismissButton
        )
    }
}

/** Glass for a panel that opens in its own window above the screen. */
@Composable
fun Modifier.glassDialogSurface(shape: Shape, accent: Color = Color.Unspecified): Modifier =
    liquidGlass(
        backdrop = LocalScreenBackdrop.current,
        shape = shape,
        material = GlassMaterials.Sheet,
        tint = ZaikiThemeTokens.colors.sheetBg,
        accent = accent
    ).clip(shape)

@Composable
fun ZaikiGlassDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = Modifier.glassDialogSurface(ZaikiRadii.Card),
        shape = ZaikiRadii.Card,
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        content = content
    )
}

/**
 * Cards inside a sheet or dialog already sit on glass, so they lose their own backdrop and fall
 * back to a plain tint.
 */
@Composable
fun GlassContent(screen: GlassBackdrop?, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalAuroraBackdrop provides null,
        LocalScreenBackdrop provides screen,
        content = content
    )
}
