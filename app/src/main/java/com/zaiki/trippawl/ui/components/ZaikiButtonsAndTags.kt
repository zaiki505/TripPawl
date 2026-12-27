package com.zaiki.trippawl.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zaiki.trippawl.domain.model.PaymentStatus
import com.zaiki.trippawl.ui.glass.FloatingControls
import com.zaiki.trippawl.ui.glass.GlassBackdrop
import com.zaiki.trippawl.ui.glass.GlassMaterial
import com.zaiki.trippawl.ui.glass.GlassMaterials
import com.zaiki.trippawl.ui.glass.LocalGlassAppearance
import com.zaiki.trippawl.ui.glass.ZaikiGlassDropdownMenu
import com.zaiki.trippawl.ui.glass.glassEdge
import com.zaiki.trippawl.ui.glass.glassMenuSource
import com.zaiki.trippawl.ui.glass.glassSurface
import com.zaiki.trippawl.ui.glass.liquidGlass
import com.zaiki.trippawl.ui.glass.outerShadow
import com.zaiki.trippawl.ui.glass.rememberGlassMenuSource
import com.zaiki.trippawl.ui.glass.rememberGlassSurface
import com.zaiki.trippawl.ui.glass.rememberOutlinedSurface
import com.zaiki.trippawl.ui.glass.sheenAlpha
import com.zaiki.trippawl.ui.theme.ZaikiPalette
import com.zaiki.trippawl.ui.theme.ZaikiRadii
import com.zaiki.trippawl.ui.theme.ZaikiThemeTokens

/**
 * Zaiki Primary Pill CTA Button (`.cta-primary`)
 * - Background: `#a754ff` (`--highlight`) with subtle top sheen
 * - Purple glow shadow (`--shadow-accent`)
 * - Pill radius (`999px`)
 * - Swells under the finger and bounces back on release
 */
@Composable
fun ZaikiPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isDestructive: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
) {
    val colors = ZaikiThemeTokens.colors
    val fillAlpha = if (enabled) 1f else 0.38f
    val gradient = if (isDestructive) {
        listOf(colors.destructiveFill, colors.destructiveFill)
    } else {
        listOf(colors.highlightFill, ZaikiPalette.PrimaryButtonEnd)
    }
    val surface = rememberGlassSurface(
        shape = ZaikiRadii.Pill,
        fill = gradient.map { it.copy(alpha = fillAlpha) },
        accent = Color.White,
        hasRim = enabled
    )
    val glow = if (isDestructive) colors.destructiveFill else colors.highlight
    val disabledTextColor = if (colors.isDark) Color.White.copy(alpha = 0.55f) else colors.textBody

    Box(
        modifier = modifier
            .zaikiSquishClickable(
                enabled = enabled,
                lightShape = ZaikiRadii.Pill,
                surfaceColor = gradient.first(),
                surface = surface,
                onClick = onClick
            )
            .shadow(
                elevation = if (enabled) 12.dp else 0.dp,
                shape = ZaikiRadii.Pill,
                ambientColor = glow,
                spotColor = glow
            )
            .glassSurface(surface, sheenAlpha = if (enabled) sheenAlpha(colors.isDark, Color.White) else 0f)
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                leadingIcon()
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) Color.White else disabledTextColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Zaiki Secondary Pill Button (`.cta-secondary` / `.contact-pill`)
 */
@Composable
fun ZaikiSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isAccentTinted: Boolean = false,
    isDestructive: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
) {
    val colors = ZaikiThemeTokens.colors
    val bg = when {
        isDestructive -> colors.unavailable.copy(alpha = 0.10f)
        isAccentTinted -> colors.accentWash
        else -> colors.surfaceChip
    }
    val rimAccent = when {
        isDestructive -> colors.unavailable
        isAccentTinted -> colors.highlight
        else -> Color.Unspecified
    }
    val textColor = when {
        isDestructive -> colors.unavailable
        isAccentTinted -> colors.highlightText
        else -> colors.textPrimary
    }
    val surface = rememberGlassSurface(ZaikiRadii.Pill, fill = listOf(bg), accent = rimAccent)

    Box(
        modifier = modifier
            .zaikiSquishClickable(
                enabled = enabled,
                lightShape = ZaikiRadii.Pill,
                surface = surface,
                onClick = onClick
            )
            .glassSurface(surface, sheenAlpha(colors.isDark, rimAccent))
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                leadingIcon()
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) textColor else textColor.copy(alpha = 0.45f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Zaiki Compact Theme Toggle Button (`.themebutton` with Dark / Light theme)
 */
@Composable
fun ZaikiThemeToggleButton(
    isDark: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (isDark) Color(0xFFE4E4E4) else Color(0xFF4A4949)
    val fg = if (isDark) Color(0xFF2E2E2E) else Color.White

    Box(
        modifier = modifier
            .zaikiSquishClickable(
                onClickLabel = if (isDark) "Switch to light theme" else "Switch to dark theme",
                hasRoom = true,
                lightShape = ZaikiRadii.Panel,
                surfaceColor = bg,
                onClick = onToggle
            )
            .semantics { contentDescription = if (isDark) "Dark theme" else "Light theme" }
            .shadow(elevation = 4.dp, shape = ZaikiRadii.Panel)
            .clip(ZaikiRadii.Panel)
            .background(bg)
            .glassEdge(ZaikiRadii.Panel)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (isDark) "Dark" else "Light",
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

/**
 * Zaiki Category Tag Hues (`.tag-web`, `.tag-system`, `.tag-creative`, `.tag-personal`)
 */
enum class ZaikiTagCategory {
    WEB,      // Blue: Short Trip tags
    SYSTEM,   // Purple: Long Trip tags
    CREATIVE, // Orange: Tolls / Unpaid badges
    PERSONAL  // Green: Settled / Multi-passenger split badges
}

@Composable
fun ZaikiTagPill(
    text: String,
    category: ZaikiTagCategory = ZaikiTagCategory.SYSTEM,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val colors = ZaikiThemeTokens.colors
    val (bg, border, fg) = when (category) {
        ZaikiTagCategory.WEB -> Triple(
            ZaikiPalette.TagWebBg,
            ZaikiPalette.TagWebBorder,
            colors.tagWebText
        )
        ZaikiTagCategory.SYSTEM -> Triple(
            ZaikiPalette.TagSystemBg,
            ZaikiPalette.TagSystemBorder,
            colors.tagSystemText
        )
        ZaikiTagCategory.CREATIVE -> Triple(
            ZaikiPalette.TagCreativeBg,
            ZaikiPalette.TagCreativeBorder,
            colors.tagCreativeText
        )
        ZaikiTagCategory.PERSONAL -> Triple(
            ZaikiPalette.TagPersonalBg,
            ZaikiPalette.TagPersonalBorder,
            colors.tagPersonalText
        )
    }

    val clickMod = if (onClick != null) {
        Modifier.zaikiSquishClickable(lightShape = ZaikiRadii.Pill, onClick = onClick)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(clickMod)
            .clip(ZaikiRadii.Pill)
            .background(bg)
            .border(BorderStroke(1.dp, border), ZaikiRadii.Pill)
            .padding(horizontal = 9.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Payment status that opens a menu with every status when tapped, so all of them can be found from
 * the chip itself. [text] replaces the status word, for example with a rider's name.
 */
@Composable
fun ZaikiPaymentStatusChip(
    status: PaymentStatus,
    onStatusSelected: (PaymentStatus) -> Unit,
    modifier: Modifier = Modifier,
    text: String = status.label.uppercase()
) {
    val statusColor = paymentStatusColor(status)
    var isMenuOpen by remember { mutableStateOf(false) }
    val surface = rememberOutlinedSurface(
        shape = ZaikiRadii.Pill,
        fill = statusColor.copy(alpha = 0.14f),
        border = statusColor.copy(alpha = 0.42f)
    )
    val menuSource = rememberGlassMenuSource(surface)

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .glassMenuSource(menuSource)
                .zaikiSquishClickable(
                    role = Role.DropdownList,
                    onClickLabel = "Change payment status",
                    lightShape = ZaikiRadii.Pill,
                    surface = surface
                ) { isMenuOpen = true }
                .glassSurface(surface)
                .padding(start = 10.dp, end = 5.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(statusColor)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = statusColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(16.dp)
            )
        }

        ZaikiGlassDropdownMenu(
            expanded = isMenuOpen,
            source = menuSource,
            onDismissRequest = { isMenuOpen = false }
        ) {
            PaymentStatus.entries.forEach { option ->
                PaymentStatusMenuItem(
                    option = option,
                    isSelected = option == status,
                    onClick = {
                        isMenuOpen = false
                        if (option != status) onStatusSelected(option)
                    }
                )
            }
        }
    }
}

@Composable
private fun PaymentStatusMenuItem(option: PaymentStatus, isSelected: Boolean, onClick: () -> Unit) {
    val colors = ZaikiThemeTokens.colors
    DropdownMenuItem(
        text = {
            Text(
                text = option.label,
                color = colors.textPrimary,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
            )
        },
        leadingIcon = {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(paymentStatusColor(option))
            )
        },
        trailingIcon = {
            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = colors.highlightText,
                    modifier = Modifier.size(18.dp)
                )
            }
        },
        onClick = onClick,
        modifier = Modifier.semantics { selected = isSelected }
    )
}

@Composable
private fun paymentStatusColor(status: PaymentStatus): Color {
    val colors = ZaikiThemeTokens.colors
    return when (status) {
        PaymentStatus.UNPAID -> colors.unavailable
        PaymentStatus.PAID -> colors.available
        PaymentStatus.WAIVED -> colors.highlightText
    }
}

/**
 * Zaiki Filter / Skill Chip (`.skill-chip`) with squishy selection state.
 */
@Composable
fun ZaikiFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeCount: Int? = null
) {
    val colors = ZaikiThemeTokens.colors
    val bg = if (selected) colors.accentWash else colors.surfaceChip
    val rimAccent = if (selected) colors.highlight else Color.Unspecified
    val textColor = if (selected) colors.highlightText else colors.textBody
    val surface = rememberGlassSurface(ZaikiRadii.Pill, fill = listOf(bg), accent = rimAccent)

    Row(
        modifier = modifier
            .zaikiSquishClickable(lightShape = ZaikiRadii.Pill, surface = surface, onClick = onClick)
            .semantics { this.selected = selected }
            .glassSurface(surface, sheenAlpha(colors.isDark, rimAccent))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (badgeCount != null) {
            Box(
                modifier = Modifier
                    .clip(ZaikiRadii.Pill)
                    .background(if (selected) colors.highlightFill else colors.borderChip)
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            ) {
                Text(
                    text = badgeCount.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) Color.White else colors.textMuted
                )
            }
        }
    }
}

/**
 * Zaiki Form Field (`.z-field`)
 * Source: zaiki-design-system/project/tokens/components.css
 * - Monospace bold label
 * - 10dp rounded input container
 * - Purple border & soft accent wash on focus
 *
 * @param keepsDraftWhileFocused for numbers that are recalculated from other fields. The field shows
 * what was typed until it loses focus, so a recalculated value never rewrites half-typed digits.
 */
@Composable
fun ZaikiFormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    suffix: String? = null,
    helperText: String? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    keepsDraftWhileFocused: Boolean = false,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    val colors = ZaikiThemeTokens.colors
    var isFocused by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf<String?>(null) }
    val shownValue = draft ?: value

    val borderColor = if (isFocused) colors.highlight.copy(alpha = 0.65f) else colors.borderChip
    val bgColor = if (isFocused) {
        colors.highlight.copy(alpha = 0.09f)
    } else {
        colors.inputFill
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
        }

        BasicTextField(
            value = shownValue,
            onValueChange = { typed ->
                if (keepsDraftWhileFocused) draft = typed.filter { it.isDigit() || it == '.' || it == ',' }
                onValueChange(typed)
            },
            enabled = enabled,
            singleLine = singleLine,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = if (enabled) colors.textPrimary else colors.textMuted
            ),
            cursorBrush = SolidColor(colors.highlight),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged {
                    isFocused = it.isFocused
                    if (!it.isFocused) draft = null
                }
                .semantics { if (label.isBlank() && placeholder.isNotBlank()) contentDescription = placeholder }
                .clip(ZaikiRadii.InputField)
                .background(bgColor)
                .border(
                    BorderStroke(if (isFocused) 1.5.dp else 1.dp, borderColor),
                    ZaikiRadii.InputField
                )
                .padding(horizontal = 13.dp, vertical = 11.dp),
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (shownValue.isEmpty() && placeholder.isNotEmpty()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textFaint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        innerTextField()
                    }
                    if (!suffix.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = suffix,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.highlightText,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    trailingContent?.invoke()
                }
            }
        )

        if (!helperText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = helperText,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted
            )
        }
    }
}

/**
 * Zaiki Form Status Banner (`.form-status[data-state="success"|"error"]`)
 */
@Composable
fun ZaikiFormStatusBanner(
    message: String?,
    isError: Boolean = false,
    modifier: Modifier = Modifier
) {
    val visible = !message.isNullOrBlank()
    val colors = ZaikiThemeTokens.colors
    val textColor = if (isError) colors.unavailable else colors.available

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Box(
            modifier = Modifier
                .padding(top = 8.dp)
                .fillMaxWidth()
                .clip(ZaikiRadii.InputField)
                .background(textColor.copy(alpha = 0.12f))
                .border(BorderStroke(1.dp, textColor.copy(alpha = 0.35f)), ZaikiRadii.InputField)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = message.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = textColor,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/** The "X" in the top corner of a sheet. */
@Composable
fun ZaikiSheetCloseButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ZaikiThemeTokens.colors
    Box(
        modifier = modifier
            .size(38.dp)
            .zaikiSquishClickable(hasRoom = true, lightShape = ZaikiRadii.Button, onClick = onClick)
            .clip(ZaikiRadii.Button)
            .background(colors.surfaceChip)
            .border(BorderStroke(1.dp, colors.borderChip), ZaikiRadii.Button),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Close,
            contentDescription = "Close",
            tint = colors.textPrimary,
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * Zaiki Circular `+` Floating Action Button made of purple glass.
 * - `52.dp` circle that bends the list in [backdrop] under a vibrant purple tint
 * - Lighter lavender rim (`#CA88FF`) and a crisp white `+` icon
 * - Swells under the finger while held and bounces back on release
 */
@Composable
fun ZaikiCircularAddFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: GlassBackdrop? = null
) {
    FloatingGlassCircle(
        diameter = 52.dp,
        elevation = 16.dp,
        glow = Color(0xFFA754FF),
        description = "Log a new trip",
        backdrop = backdrop,
        material = GlassMaterials.FloatingAction,
        tint = Color(0xFFA64FFA),
        accent = Color(0xFFDDB0FF),
        onClick = onClick,
        modifier = modifier
    ) {
        Canvas(modifier = Modifier.size(20.dp)) {
            val strokeWidth = size.width * 0.115f
            val center = size.width / 2f
            drawLine(
                color = Color.White,
                start = Offset(center, 0f),
                end = Offset(center, size.height),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White,
                start = Offset(0f, center),
                end = Offset(size.width, center),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }
    }
}

/** Bare icon with the same motion as every other button. */
@Composable
fun ZaikiIconButton(
    icon: ImageVector,
    description: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    touchSize: Dp = 48.dp,
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .size(touchSize)
            .zaikiSquishClickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

/** Round glass button that floats over a list. Its shadow stays outside, where glass cannot show it. */
@Composable
private fun FloatingGlassCircle(
    diameter: Dp,
    elevation: Dp,
    glow: Color,
    description: String,
    backdrop: GlassBackdrop?,
    material: GlassMaterial,
    tint: Color,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val appearance = LocalGlassAppearance.current
    val surface = rememberGlassSurface(
        shape = CircleShape,
        fill = { listOf(tint.copy(alpha = material.tintAlpha(appearance))) },
        accent = accent,
        group = FloatingControls
    )
    Box(
        modifier = modifier
            .size(diameter)
            .zaikiSquishClickable(
                hasRoom = true,
                lightShape = CircleShape,
                surfaceColor = tint,
                surface = surface,
                onClick = onClick
            )
            .semantics {
                role = Role.Button
                contentDescription = description
            }
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .outerShadow(elevation, CircleShape, ambientColor = Color.Black, spotColor = glow)
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .liquidGlass(backdrop, CircleShape, material, tint, accent, surface),
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}

/**
 * Floating "Back to Top" (`↑`) button that appears when the user scrolls down a list.
 */
@Composable
fun ZaikiBackToTopButton(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: GlassBackdrop? = null
) {
    val colors = ZaikiThemeTokens.colors

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(),
        exit = fadeOut() + scaleOut(),
        modifier = modifier
    ) {
        FloatingGlassCircle(
            diameter = 44.dp,
            elevation = 12.dp,
            glow = colors.highlight,
            description = "Back to top",
            backdrop = backdrop,
            material = GlassMaterials.FloatingControl,
            tint = colors.bgPage,
            accent = colors.highlight,
            onClick = onClick
        ) {
            Canvas(modifier = Modifier.size(18.dp)) {
                val stroke = size.width * 0.13f
                val cx = size.width / 2f
                val topY = size.height * 0.12f
                val bottomY = size.height * 0.88f
                val wingX = size.width * 0.34f
                val wingY = size.height * 0.44f

                // Vertical stem
                drawLine(
                    color = colors.highlight,
                    start = Offset(cx, bottomY),
                    end = Offset(cx, topY),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
                // Left arrowhead wing
                drawLine(
                    color = colors.highlight,
                    start = Offset(cx - wingX, wingY),
                    end = Offset(cx, topY),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
                // Right arrowhead wing
                drawLine(
                    color = colors.highlight,
                    start = Offset(cx + wingX, wingY),
                    end = Offset(cx, topY),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
