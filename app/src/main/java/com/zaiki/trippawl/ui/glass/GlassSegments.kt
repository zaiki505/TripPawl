package com.zaiki.trippawl.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.zaiki.trippawl.ui.theme.ZaikiThemeTokens

private val SegmentsHeight = 44.dp
private val SegmentsMaxWidth = 340.dp
private val SegmentsInset = 3.dp
private val LensGrowth = 12.dp

/**
 * Picks one of a few options. Tap one, or drag the capsule along: it lifts into a clear lens, follows
 * the finger, and settles on the nearest option when released.
 */
@Composable
fun ZaikiGlassSegments(
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    maxWidth: Dp = SegmentsMaxWidth
) {
    val colors = ZaikiThemeTokens.colors
    BoxWithConstraints(
        modifier = modifier
            .widthIn(max = maxWidth)
            .fillMaxWidth()
            .height(SegmentsHeight)
    ) {
        val segment = DpSize(
            width = (this.maxWidth - SegmentsInset * 2) / options.size,
            height = SegmentsHeight - SegmentsInset * 2
        )
        val state = rememberGlassTabsState(selectedIndex, options.size, segment.width)
        val source = rememberGlassSource()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassSource(source)
                .glassTabsDrag(state, SegmentsInset, isInsideList = true, onChoose = onSelected)
                .clip(CircleShape)
                .background(colors.surfaceChip)
                .glassEdge(CircleShape)
                .padding(SegmentsInset)
        ) {
            Row(modifier = Modifier.fillMaxSize().selectableGroup()) {
                options.forEachIndexed { index, option ->
                    SegmentLabel(
                        text = option,
                        color = colors.textMuted,
                        weight = FontWeight.Medium,
                        modifier = Modifier.selectable(
                            selected = index == selectedIndex,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab
                        ) {
                            state.choose(index)
                            onSelected(index)
                        }
                    )
                }
            }
            // A second, white set of labels that only shows inside the capsule. Each letter changes
            // colour exactly where the edge passes, so none is ever white on the pale track.
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .clearAndSetSemantics {}
                    .graphicsLayer { alpha = 1f - state.lift.coerceIn(0f, 1f) }
                    .capsuleWindow(state, colors.highlightFill)
            ) {
                options.forEach { SegmentLabel(text = it, color = Color.White, weight = FontWeight.Bold) }
            }
        }
        GlassTabsLens(
            state = state,
            backdrop = LocalAuroraBackdrop.current + source,
            inset = SegmentsInset,
            rest = segment,
            lifted = DpSize(segment.width + LensGrowth, segment.height + LensGrowth)
        )
    }
}

@Composable
private fun RowScope.SegmentLabel(
    text: String,
    color: Color,
    weight: FontWeight,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.weight(1f).fillMaxHeight(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            fontWeight = weight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Fills the capsule with [fill] and hides everything of this element that lies outside it. */
private fun Modifier.capsuleWindow(state: GlassTabsState, fill: Color): Modifier {
    val path = Path()
    return drawWithContent {
        val capsule = state.capsuleIn(size)
        path.rewind()
        path.addRoundRect(RoundRect(capsule, CornerRadius(capsule.height / 2f)))
        clipPath(path) {
            drawRect(fill)
            this@drawWithContent.drawContent()
        }
    }
}
