package com.lagradost.cloudstream4.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lagradost.cloudstream4.ui.theme.ShiopaSpacing
import com.lagradost.cloudstream4.ui.theme.ShiopaStyle
import com.lagradost.cloudstream4.ui.theme.ShiopaType
import kotlinx.coroutines.launch

/** One page of cards, roughly three posters plus their gaps. */
private val RailPageStep = 552.dp

/**
 * One Home section: aligned heading, optional "View all" action, and a
 * horizontally scrolling row of media cards. On a desktop the row also gets
 * two quiet arrow buttons and edge fades, so a mouse alone can move it; a
 * trackpad or Shift+wheel keeps working as before.
 */
@Composable
fun ContentRail(
    title: String,
    subtitle: String? = null,
    onSeeAllClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = ShiopaSpacing.PageInset,
    content: @Composable () -> Unit
) {
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val railInteraction = remember { MutableInteractionSource() }
    val railHovered by railInteraction.collectIsHoveredAsState()
    val canScrollBack by remember { derivedStateOf { scrollState.value > 0 } }
    val canScrollForward by remember {
        derivedStateOf { scrollState.value < scrollState.maxValue }
    }
    val arrowAlpha by animateFloatAsState(
        targetValue = if (railHovered) 1f else 0.55f,
        animationSpec = tween(140),
        label = "rail-arrow-alpha"
    )
    val pxPerDp = androidx.compose.ui.platform.LocalDensity.current.density
    fun scrollPage(direction: Int) {
        val target = (scrollState.value + (RailPageStep.value * pxPerDp).toInt() * direction)
            .coerceIn(0, scrollState.maxValue)
        scope.launch { scrollState.animateScrollTo(target) }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = ShiopaSpacing.Xl, bottom = ShiopaSpacing.Xs)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = ShiopaType.Title,
                    color = ShiopaStyle.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = ShiopaType.Caption,
                        color = ShiopaStyle.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (onSeeAllClick != null) {
                ShiopaTextAction(
                    label = "View all",
                    onClick = onSeeAllClick
                )
            }
        }

        Spacer(modifier = Modifier.height(ShiopaSpacing.Md))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .hoverable(railInteraction)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState)
                    .padding(horizontal = horizontalPadding, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(ShiopaSpacing.Lg)
            ) {
                content()
            }

            // Edge fades sit under the arrows so the row never ends in a
            // hard cut against the page background.
            if (canScrollBack) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(horizontalPadding)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xF20A0B0F), Color(0x000A0B0F))
                            )
                        )
                )
            }
            if (canScrollForward) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(horizontalPadding)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0x000A0B0F), Color(0xF20A0B0F))
                            )
                        )
                )
            }

            if (railHovered && canScrollBack) {
                RailArrow(
                    icon = ShiopaIcon.ChevronLeft,
                    label = "Scroll back",
                    alpha = arrowAlpha,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 8.dp),
                    onClick = { scrollPage(-1) }
                )
            }
            if (railHovered && canScrollForward) {
                RailArrow(
                    icon = ShiopaIcon.ChevronRight,
                    label = "Scroll forward",
                    alpha = arrowAlpha,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 8.dp),
                    onClick = { scrollPage(1) }
                )
            }
        }
    }
}

@Composable
private fun RailArrow(
    icon: ShiopaIcon,
    label: String,
    alpha: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val background by animateFloatAsState(
        targetValue = if (hovered) 1f else 0f,
        animationSpec = tween(120),
        label = "rail-arrow-background"
    )
    Box(
        modifier = modifier
            .alpha(alpha)
            .size(36.dp)
            .clip(CircleShape)
            .background(
                lerp(Color(0xF20E1016), ShiopaStyle.SurfaceHover, background)
            )
            .border(1.dp, ShiopaStyle.GlassBorderHover, CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand),
        contentAlignment = Alignment.Center
    ) {
        ShiopaIcon(
            icon = icon,
            size = 16.dp,
            tint = if (hovered) ShiopaStyle.TextPrimary else ShiopaStyle.TextSecondary,
            strokeWidth = 1.8.dp
        )
    }
}
