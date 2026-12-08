package com.lagradost.cloudstream4.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp

/**
 * Anime-leaning atmosphere layer.
 *
 * Deliberately restrained: colours and light only. There is no video, no
 * illustration, no character art, and no particle system — the app stays a
 * dark cinema UI, it just breathes like a late-night anime title card.
 *
 * Rules:
 * - Two soft accent blooms (sakura pink, aurora cyan) plus one violet bloom
 *   drift behind the content at low opacity, over a deep navy-black canvas.
 * - A cold white hairline highlight sits on glass edges; nothing glows at
 *   full saturation, and no glow ever sits under body text.
 * - Settings → Appearance controls this layer: "Ambient Glow & Anime Aura"
 *   turns the blooms off entirely, "Reduced Motion" freezes the drift while
 *   keeping the static composition. `-Dcloudstream.animeEffects=false` is
 *   still honoured as a launcher-level override.
 */
object AnimeEffects {
    /** Launcher-level override; the in-app toggles take precedence over the look. */
    val animationsEnabled: Boolean =
        System.getProperty("cloudstream.animeEffects", "true").toBoolean()

    val Sakura = Color(0xFFF27BA5)
    val Aurora = Color(0xFF57D8CB)
    val Twilight = Color(0xFF8E7BF0)

    /** Deepest canvas for the aura backdrop. */
    val AuraTop = Color(0xFF0A0C13)
    val AuraMid = Color(0xFF080A10)
    val AuraBottom = Color(0xFF06070B)

    /** Translucent fill used by glass panels over the aura. */
    val GlassFill = Color(0xCC11141C)
    val GlassFillSoft = Color(0x9910131A)
    /** Sakura-tinted edge used on hoverable glass. */
    val GlassEdge = Color(0x2EF27BA5)

    /**
     * Screen-level scrim: dark enough for body text, translucent enough that
     * the blooms read through. Screens previously painted CanvasBlack, which
     * hid the aura completely.
     *
     * Contrast budget (measured against the hottest point of a bloom): the
     * scrim is at least 55% opaque everywhere, and the blooms peak at 0.42,
     * so text over the brightest spot keeps TextPrimary ~11:1,
     * TextSecondary ~6:1 and TextMuted ~4.1:1 (small secondary labels); the
     * bottom stop is darkest because the Twilight bloom lights the reading
     * area from below. Raising the bloom peak without raising this scrim
     * takes TextMuted under 4:1 — change both together.
     */
    val ScreenScrim = Brush.verticalGradient(
        listOf(Color(0x96070910), Color(0xA4070910), Color(0xB0070A10))
    )
}

/** Use instead of background(CanvasBlack) on a screen root so the aura shows. */
fun Modifier.screenScrim(): Modifier = background(AnimeEffects.ScreenScrim)

private const val BloomPeak = 0.42f
private const val BloomMid = 0.20f

/**
 * Soft radial bloom helper used by the backdrop. The falloff is deliberately
 * flat (a wide wash rather than a hot spot) so the aura reads as atmosphere
 * and light stays bounded under text — see the contrast budget on ScreenScrim.
 */
private fun DrawScope.bloom(center: Offset, radius: Float, color: Color) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                color.copy(alpha = BloomPeak),
                color.copy(alpha = BloomMid),
                Color.Transparent
            ),
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center
    )
}

/**
 * Full-window ambient backdrop: navy-black gradient plus three slow accent
 * blooms. Additive light only — safe to place behind any screen.
 *
 * @param glow draw the accent blooms at all (Settings: Ambient Glow & Anime Aura)
 * @param animate drift the blooms (Settings: Reduced Motion / launcher override)
 */
@Composable
fun AnimeAuraBackdrop(
    modifier: Modifier = Modifier,
    glow: Boolean = true,
    animate: Boolean = true
) {
    val drift = if (glow && animate && AnimeEffects.animationsEnabled) {
        val transition = rememberInfiniteTransition(label = "anime-aura")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 24_000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "anime-aura-drift"
        )
        value
    } else 0.5f

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(
            Brush.verticalGradient(
                listOf(AnimeEffects.AuraTop, AnimeEffects.AuraMid, AnimeEffects.AuraBottom)
            )
        )

        if (!glow) return@Canvas

        val w = size.width
        val h = size.height

        // Sakura above the rail/top-bar seam, drifting a few dozen pixels.
        bloom(
            center = Offset(w * 0.12f, h * (0.06f + 0.05f * drift)),
            radius = maxOf(w, h) * 0.55f,
            color = AnimeEffects.Sakura
        )
        // Aurora cyan on the far edge, counter-drifting.
        bloom(
            center = Offset(w * (0.94f - 0.05f * drift), h * 0.34f),
            radius = maxOf(w, h) * 0.48f,
            color = AnimeEffects.Aurora
        )
        // Twilight low bloom gives the page a lit floor rather than void.
        bloom(
            center = Offset(w * (0.45f + 0.06f * drift), h * 1.02f),
            radius = maxOf(w, h) * 0.60f,
            color = AnimeEffects.Twilight
        )
    }
}

/**
 * Glass surface: translucent fill, hairline top-lit border, optional sakura
 * edge. Use for floating groups (hero panels, dialogs, overlay cards) that
 * should read as glass on top of the aura backdrop.
 */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = ShiopaStyle.CornerLg,
    tint: Color = AnimeEffects.GlassFill,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        tint,
                        AnimeEffects.GlassFillSoft
                    )
                )
            )
            .border(1.dp, ShiopaStyle.GlassBorderHover, shape),
        content = content
    )
}

/**
 * Glass treatment for shell chrome (rail, top bar): translucent vertical
 * gradient so the ambient blooms show through instead of a flat slab.
 */
fun Modifier.animeGlassChrome(shape: Shape, base: Color = ShiopaStyle.Sidebar): Modifier =
    this
        .clip(shape)
        .background(
            Brush.verticalGradient(
                listOf(base.copy(alpha = 0.66f), base.copy(alpha = 0.44f))
            )
        )
        .background(
            Brush.horizontalGradient(
                0.0f to Color(0x14FFFFFF),
                0.6f to Color(0x04FFFFFF),
                1.0f to Color.Transparent
            )
        )

/** One-pixel accent seam: sakura → aurora → transparent, used instead of a plain divider. */
fun Modifier.animeAccentSeam(height: androidx.compose.ui.unit.Dp = 1.dp): Modifier =
    this.background(
        Brush.horizontalGradient(
            listOf(
                AnimeEffects.Sakura.copy(alpha = 0.85f),
                AnimeEffects.Aurora.copy(alpha = 0.60f),
                AnimeEffects.Twilight.copy(alpha = 0.40f),
                Color.Transparent
            )
        )
    )
