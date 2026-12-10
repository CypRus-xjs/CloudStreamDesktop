package com.lagradost.cloudstream4.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.translate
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
/**
 * How often the drift may repaint the backdrop. The blooms travel a few pixels
 * per second through very soft gradients, so four steps a second still read as
 * continuous motion. Redrawing a full window of radial blooms at the display
 * refresh rate burned about 13% of a core just sitting on Home, and that CPU is
 * what made every click feel late.
 */
private const val DRIFT_STEP_MS = 100L
private const val DRIFT_SWEEP_SECONDS = 24f

/** A radial bloom whose shader is built once per window size, not per frame. */
private class CachedBloom(val brush: Brush, val radius: Float)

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
    val drifting = glow && animate && AnimeEffects.animationsEnabled
    val drift by produceState(initialValue = 0.5f, drifting) {
        if (!drifting) {
            value = 0.5f
            return@produceState
        }
        val startNanos = System.nanoTime()
        while (true) {
            // A plain delay, not withFrameNanos: waiting on the frame clock
            // forces Skiko to redraw the whole window every vsync even when
            // nothing changed, which is exactly the cost this avoids.
            kotlinx.coroutines.delay(DRIFT_STEP_MS)
            val seconds = (System.nanoTime() - startNanos) / 1_000_000_000f
            // Triangle sweep: 0 → 1 → 0, matching the old reverse tween.
            val phase = (seconds / DRIFT_SWEEP_SECONDS) % 2f
            value = if (phase <= 1f) phase else 2f - phase
        }
    }

    // Gradients are built once per window size and moved with a canvas
    // translate, so a drift step only moves shaders that already exist.
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val reach = maxOf(w, h)
                val base = Brush.verticalGradient(
                    listOf(AnimeEffects.AuraTop, AnimeEffects.AuraMid, AnimeEffects.AuraBottom)
                )
                fun bloom(color: Color, radius: Float) = CachedBloom(
                    Brush.radialGradient(
                        colors = listOf(
                            color.copy(alpha = BloomPeak),
                            color.copy(alpha = BloomMid),
                            Color.Transparent
                        ),
                        center = Offset.Zero,
                        radius = radius
                    ),
                    radius
                )
                val sakura = bloom(AnimeEffects.Sakura, reach * 0.55f)
                val aurora = bloom(AnimeEffects.Aurora, reach * 0.48f)
                val twilight = bloom(AnimeEffects.Twilight, reach * 0.60f)
                onDrawBehind {
                    drawRect(base)
                    if (!glow) return@onDrawBehind
                    // Sakura above the rail/top-bar seam, drifting a few dozen pixels.
                    translate(left = w * 0.12f, top = h * (0.06f + 0.05f * drift)) {
                        drawCircle(sakura.brush, radius = sakura.radius)
                    }
                    // Aurora cyan on the far edge, counter-drifting.
                    translate(left = w * (0.94f - 0.05f * drift), top = h * 0.34f) {
                        drawCircle(aurora.brush, radius = aurora.radius)
                    }
                    // Twilight low bloom gives the page a lit floor rather than void.
                    translate(left = w * (0.45f + 0.06f * drift), top = h * 1.02f) {
                        drawCircle(twilight.brush, radius = twilight.radius)
                    }
                }
            }
    ) {}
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
