package com.lagradost.cloudstream4.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lagradost.cloudstream4.playback.DesktopPlayer

/*
 * Player chrome: the transport cluster and the bottom control bar.
 *
 * Everything here is drawn from the ShiopaIcon set and the app's own tokens —
 * no emoji, no icon font — so the bar keeps one stroke weight and one optical
 * size at every window size, and every control is a real 32-40dp target with a
 * hover state. Behaviour lives in PlayerScreen; these composables only render
 * and report intent.
 */

/**
 * Seek bar with tap-to-seek and drag-to-scrub.
 *
 * The whole track is the hit target (18dp tall). Progress is a 0..1 fraction so
 * live streams without a duration can still scrub by percentage.
 */
@Composable
fun PlayerSeekBar(
    progress: Float,
    accent: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    trackHeight: Dp = 4.dp,
    thumbRadius: Dp = 5.5.dp,
    onScrub: (Float) -> Unit = {},
    onCommit: (Float) -> Unit
) {
    var trackWidthPx by remember { mutableStateOf(0) }
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    var dragging by remember { mutableStateOf(false) }

    val thumbPx = with(LocalDensity.current) { thumbRadius.toPx() }
    fun fractionAt(x: Float): Float {
        val usable = trackWidthPx - thumbPx * 2f
        if (usable <= 0f) return 0f
        return ((x - thumbPx) / usable).coerceIn(0f, 1f)
    }

    val clamped = progress.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(18.dp)
            .onSizeChanged { trackWidthPx = it.width }
            .hoverable(interactionSource, enabled = enabled)
            // One gesture loop for tap and drag. Two competing detectors used
            // to fight over the same press: the drag detector reported a
            // cancel on a plain click and committed the value it captured when
            // the bar was laid out (the start of the stream), so clicking the
            // rail restarted playback from 0:00 instead of seeking.
            .pointerInput(trackWidthPx, enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    dragging = true
                    // The press itself places the playhead, so a click seeks and
                    // a drag continues from the same point.
                    var lastFraction = fractionAt(down.position.x)
                    onScrub(lastFraction)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.changedToUpIgnoreConsumed()) break
                        lastFraction = fractionAt(change.position.x)
                        onScrub(lastFraction)
                        change.consume()
                    }
                    dragging = false
                    onCommit(lastFraction)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val trackPx = trackHeight
        Canvas(modifier = Modifier.fillMaxSize()) {
            val bar = trackPx.toPx()
            val thumb = thumbRadius.toPx()
            val centerY = size.height / 2f
            val left = thumb
            val width = (size.width - thumb * 2f).coerceAtLeast(1f)

            drawRoundRect(
                color = Color.White.copy(alpha = 0.20f),
                topLeft = Offset(left, centerY - bar / 2f),
                size = Size(width, bar),
                cornerRadius = CornerRadius(bar / 2f)
            )

            val filled = width * clamped
            if (filled > 0.5f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(accent, Color(0xFF6F8BFF), Color(0xFFA06BFF)),
                        startX = left,
                        endX = (left + width).coerceAtLeast(left + 1f)
                    ),
                    topLeft = Offset(left, centerY - bar / 2f),
                    size = Size(filled, bar),
                    cornerRadius = CornerRadius(bar / 2f)
                )
            }

            val radius = when {
                dragging -> thumb * 1.5f
                hovered -> thumb * 1.25f
                else -> thumb
            }
            // A soft accent halo keeps the playhead easy to grab over bright
            // video frames without a heavy outline.
            if (enabled) {
                drawCircle(
                    color = accent.copy(alpha = if (dragging) 0.35f else 0.22f),
                    radius = radius * 1.9f,
                    center = Offset(left + filled, centerY)
                )
            }
            drawCircle(
                color = Color.White.copy(alpha = if (enabled) 0.95f else 0.35f),
                radius = radius,
                center = Offset(left + filled, centerY)
            )
        }
    }
}

/** Compact circular icon button with a hover halo; used on the transport bar. */
@Composable
fun PlayerIconButton(
    icon: ShiopaIcon,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp,
    iconSize: Dp = 18.dp,
    tint: Color = Color.White,
    active: Boolean = false,
    accent: Color = Color.White
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val resolvedTint = if (active) accent else tint
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (hovered) 0.14f else 0f))
            .hoverable(interactionSource)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        ShiopaIcon(icon = icon, size = iconSize, tint = resolvedTint)
    }
}

/**
 * Icon-over-label control for the bottom bar (Speed, Size, Audio, …).
 *
 * With [iconOnly] the caption is dropped and the target becomes a square, so a
 * narrow window can keep every action on screen instead of clipping the row.
 */
@Composable
private fun PlayerBarButton(
    icon: ShiopaIcon,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    accent: Color = Color.White,
    enabled: Boolean = true,
    iconOnly: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val iconTint = when {
        !enabled -> Color.White.copy(alpha = 0.35f)
        active -> accent
        else -> Color.White
    }
    val labelTint = when {
        !enabled -> Color.White.copy(alpha = 0.3f)
        active -> accent.copy(alpha = 0.95f)
        else -> Color.White.copy(alpha = 0.62f)
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(Color.White.copy(alpha = if (hovered && enabled) 0.10f else 0f))
            .hoverable(interactionSource)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = if (iconOnly) 8.dp else 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        ShiopaIcon(icon = icon, size = 19.dp, tint = iconTint)
        if (!iconOnly) {
            Text(
                text = label,
                color = labelTint,
                fontSize = 9.5.sp,
                lineHeight = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Centre transport cluster: rewind, play/pause, forward inside one frosted
 * pill. The skip buttons carry their step size as a caption so the 10s step
 * never has to be guessed.
 */
@Composable
fun PlayerTransportCluster(
    accent: Color,
    isPlaying: Boolean,
    seekSeconds: Int,
    onPlayPause: () -> Unit,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    modifier: Modifier = Modifier
) {
    // No outline: the pill is a soft shadow only, so the transport reads as
    // floating glass instead of a button with a visible rim.
    Surface(
        color = Color.Black.copy(alpha = 0.55f),
        shape = RoundedCornerShape(40.dp),
        shadowElevation = 16.dp,
        modifier = modifier
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            PlayerSkipButton(ShiopaIcon.SeekBack, seekSeconds, onSeekBack)
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .shadow(14.dp, CircleShape)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(accent, accent.copy(alpha = 0.72f))
                        )
                    )
                    .clickable(onClick = onPlayPause),
                contentAlignment = Alignment.Center
            ) {
                ShiopaIcon(
                    icon = if (isPlaying) ShiopaIcon.Pause else ShiopaIcon.Play,
                    size = 26.dp,
                    tint = Color.White,
                    strokeWidth = 0.dp
                )
            }
            PlayerSkipButton(ShiopaIcon.SeekForward, seekSeconds, onSeekForward)
        }
    }
}

@Composable
private fun PlayerSkipButton(icon: ShiopaIcon, seekSeconds: Int, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    // Bare glyph: no disc, no ring — only a hover halo, so the icon itself is
    // the button and the cluster stays one clean piece of glass.
    Column(
        modifier = Modifier
            .size(width = 56.dp, height = 60.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (hovered) 0.10f else 0f))
            .hoverable(interactionSource)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        ShiopaIcon(icon = icon, size = 27.dp, tint = Color.White, strokeWidth = 1.7.dp)
        Text(
            text = "${seekSeconds}s",
            color = Color.White.copy(alpha = 0.55f),
            fontSize = 9.sp,
            lineHeight = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

/**
 * Bottom control bar: seek rail on top, transport and volume on the left,
 * track/size/source/fullscreen actions on the right. Both dropdown menus it
 * owns (speed, resize) are anchored to their own button.
 */
@Composable
fun PlayerControlBar(
    accent: Color,
    isPlaying: Boolean,
    positionFraction: Float,
    currentLabel: String,
    durationLabel: String,
    volumeFraction: Float,
    muted: Boolean,
    speedLabel: String,
    sizeLabel: String,
    audioLabel: String,
    subtitlesActive: Boolean,
    showSourceButton: Boolean,
    isFullscreen: Boolean,
    onTogglePlay: () -> Unit,
    onScrub: (Float) -> Unit,
    onSeekCommit: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onSelectResize: (DesktopPlayer.VideoResizeMode) -> Unit,
    onAudio: () -> Unit,
    onSubtitles: () -> Unit,
    onSource: () -> Unit,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
    seekEnabled: Boolean = true,
    showEpisodes: Boolean = false,
    episodesActive: Boolean = false,
    onEpisodes: () -> Unit = {},
    onMenuExpandedChange: (Boolean) -> Unit = {}
) {
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showResizeMenu by remember { mutableStateOf(false) }

    val menuExpanded = showSpeedMenu || showResizeMenu
    LaunchedEffect(menuExpanded) { onMenuExpandedChange(menuExpanded) }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // The bar degrades instead of clipping as the window narrows: under
        // 720dp the volume rail is dropped, under 640dp the action captions
        // become icon-only. Those are the widths where the time readout, the
        // volume rail and the six right-hand actions stop fitting side by side.
        val compact = maxWidth < 720.dp
        val iconOnly = maxWidth < 640.dp

        Surface(
            color = Color.Black.copy(alpha = 0.62f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                PlayerSeekBar(
                    progress = positionFraction,
                    accent = accent,
                    enabled = seekEnabled,
                    onScrub = onScrub,
                    onCommit = onSeekCommit
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Weighted: the time readout gives way first, so the action
                    // row keeps its full size and never runs past the edge.
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlayerIconButton(
                            icon = if (isPlaying) ShiopaIcon.Pause else ShiopaIcon.Play,
                            onClick = onTogglePlay,
                            accent = accent
                        )
                        PlayerIconButton(
                            icon = if (muted) ShiopaIcon.VolumeMute else ShiopaIcon.Volume,
                            onClick = onToggleMute,
                            accent = accent
                        )
                        if (!compact) {
                            PlayerSeekBar(
                                progress = if (muted) 0f else volumeFraction,
                                accent = accent,
                                trackHeight = 3.dp,
                                thumbRadius = 4.5.dp,
                                onCommit = onVolumeChange,
                                modifier = Modifier.width(84.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(if (compact) 8.dp else 12.dp))
                        Text(
                            text = if (compact) currentLabel else "$currentLabel / $durationLabel",
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Box {
                            PlayerBarButton(
                                icon = ShiopaIcon.Speed,
                                label = speedLabel,
                                onClick = { showSpeedMenu = true },
                                iconOnly = iconOnly
                            )
                            DropdownMenu(
                                expanded = showSpeedMenu,
                                onDismissRequest = { showSpeedMenu = false }
                            ) {
                                for (spd in listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)) {
                                    DropdownMenuItem(
                                        text = { Text("${spd}x") },
                                        onClick = {
                                            onSelectSpeed(spd)
                                            showSpeedMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        Box {
                            PlayerBarButton(
                                icon = ShiopaIcon.AspectRatio,
                                label = sizeLabel,
                                onClick = { showResizeMenu = true },
                                iconOnly = iconOnly
                            )
                            DropdownMenu(
                                expanded = showResizeMenu,
                                onDismissRequest = { showResizeMenu = false }
                            ) {
                                for (mode in DesktopPlayer.VideoResizeMode.entries) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = mode.label,
                                                fontWeight = if (mode == DesktopPlayer.resizeMode) {
                                                    FontWeight.Bold
                                                } else FontWeight.Normal
                                            )
                                        },
                                        trailingIcon = if (mode == DesktopPlayer.resizeMode) {
                                            {
                                                ShiopaIcon(
                                                    icon = ShiopaIcon.Check,
                                                    size = 14.dp,
                                                    tint = accent
                                                )
                                            }
                                        } else null,
                                        onClick = {
                                            onSelectResize(mode)
                                            showResizeMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        PlayerBarButton(
                            icon = ShiopaIcon.AudioTrack,
                            label = audioLabel,
                            onClick = onAudio,
                            iconOnly = iconOnly
                        )
                        PlayerBarButton(
                            icon = ShiopaIcon.Subtitles,
                            label = "Subtitles",
                            onClick = onSubtitles,
                            active = subtitlesActive,
                            accent = accent,
                            iconOnly = iconOnly
                        )
                        if (showEpisodes) {
                            PlayerBarButton(
                                icon = ShiopaIcon.EpisodeList,
                                label = "Episodes",
                                onClick = onEpisodes,
                                active = episodesActive,
                                accent = accent,
                                iconOnly = iconOnly
                            )
                        }
                        if (showSourceButton) {
                            PlayerBarButton(
                                icon = ShiopaIcon.Playlist,
                                label = "Source",
                                onClick = onSource,
                                iconOnly = iconOnly
                            )
                        }
                        PlayerBarButton(
                            icon = if (isFullscreen) ShiopaIcon.FullscreenExit else ShiopaIcon.Fullscreen,
                            label = if (isFullscreen) "Windowed" else "Fullscreen",
                            onClick = onToggleFullscreen,
                            iconOnly = iconOnly
                        )
                    }
                }
            }
        }
    }
}
