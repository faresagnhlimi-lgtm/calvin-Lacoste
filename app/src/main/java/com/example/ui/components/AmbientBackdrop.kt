package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ThemeMode
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.OrchidMagenta
import com.example.ui.theme.VioletBright
import com.example.ui.theme.VioletCore
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Continuous monotonic clock (in seconds) seeded with a random start offset so every
 * session begins in a unique visual state and never snaps back to a short loop.
 * Read its value inside draw/graphicsLayer blocks to stay completely off the composition thread.
 */
@Composable
private fun rememberContinuousTimeSec(
    speed: Double = 1.0,
    isActive: Boolean = true
): State<Double> {
    val timeState = remember { mutableDoubleStateOf(Random.nextDouble(0.0, 240.0)) }
    LaunchedEffect(isActive, speed) {
        if (!isActive) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000.0).coerceIn(0.0, 0.08)
                    timeState.doubleValue += dt * speed
                }
                lastNanos = frameNanos
            }
        }
    }
    return timeState
}

/**
 * Smoothly blends across a ring of harmonious colors using continuous time so the
 * atmosphere evolves organically without repeating hard cuts.
 */
private fun sampleEvolvingColor(colors: List<Color>, phase: Double): Color {
    if (colors.isEmpty()) return Color.Transparent
    val count = colors.size
    val wrapped = ((phase % count) + count) % count
    val index = wrapped.toInt() % count
    val next = (index + 1) % count
    val frac = (wrapped - wrapped.toInt()).toFloat()
    val smooth = frac * frac * (3f - 2f * frac)
    return lerp(colors[index], colors[next], smooth)
}

/**
 * Atmospheric Spotyme ambient gradient canvas adapting dynamically to the active ThemePack
 * with non-repeating irrational Lissajous orb drift when [animateOrbs] is enabled.
 */
@Composable
fun SpotymeAmbientBackdrop(
    themeMode: ThemeMode,
    animateOrbs: Boolean = true,
    intensity: Float = 1f,
    modifier: Modifier = Modifier
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val baseColor = MaterialTheme.colorScheme.background
    val color1 = MaterialTheme.colorScheme.primary
    val color2 = MaterialTheme.colorScheme.secondary
    val color3 = MaterialTheme.colorScheme.tertiary

    val orbAlpha1 = (if (isDark) 0.34f else 0.14f) * intensity
    val orbAlpha2 = (if (isDark) 0.26f else 0.11f) * intensity
    val orbAlpha3 = (if (isDark) 0.22f else 0.09f) * intensity

    val timeSec = rememberContinuousTimeSec(speed = 1.0, isActive = animateOrbs)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseColor)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val minDim = size.minDimension
            if (w <= 1f || h <= 1f || minDim <= 1f) return@Canvas
            val t = if (animateOrbs) timeSec.value else 12.7

            // Incommensurate frequencies keep the ambient drift organically unique forever
            val c1 = Offset(
                x = w * (0.30f + 0.22f * sin(t * 0.23 + 0.4).toFloat() + 0.08f * cos(t * 0.41).toFloat()),
                y = h * (0.16f + 0.11f * cos(t * 0.19).toFloat() + 0.05f * sin(t * 0.37).toFloat())
            )
            val r1 = (minDim * (0.94f + 0.10f * sin(t * 0.29).toFloat())).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color1.copy(alpha = orbAlpha1), Color.Transparent),
                    center = c1,
                    radius = r1
                ),
                center = c1,
                radius = minDim * 1.04f
            )

            val c2 = Offset(
                x = w * (0.76f + 0.18f * cos(t * 0.27 + 1.2).toFloat() + 0.07f * sin(t * 0.47).toFloat()),
                y = h * (0.30f + 0.14f * sin(t * 0.21 + 0.8).toFloat() + 0.06f * cos(t * 0.33).toFloat())
            )
            val r2 = (minDim * (0.86f + 0.09f * cos(t * 0.31).toFloat())).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color2.copy(alpha = orbAlpha2), Color.Transparent),
                    center = c2,
                    radius = r2
                ),
                center = c2,
                radius = minDim * 0.96f
            )

            val c3 = Offset(
                x = w * (0.48f + 0.24f * sin(t * 0.17 + 2.3).toFloat() + 0.08f * cos(t * 0.39).toFloat()),
                y = h * (0.78f + 0.11f * cos(t * 0.24 + 0.5).toFloat() + 0.05f * sin(t * 0.43).toFloat())
            )
            val r3 = (minDim * (0.92f + 0.08f * sin(t * 0.22 + 1.1).toFloat())).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color3.copy(alpha = orbAlpha3), Color.Transparent),
                    center = c3,
                    radius = r3
                ),
                center = c3,
                radius = minDim * 1.02f
            )
        }
    }
}

private enum class NoteGlyph { SINGLE_EIGHTH, DOUBLE_EIGHTH, QUARTER }

private class LiveNoteParticle(
    var xBase: Float,
    var life: Float,
    var lifetimeSec: Float,
    var swayAmp: Float,
    var swayFreq: Float,
    var swayPhase: Float,
    var sizeFraction: Float,
    var baseTilt: Float,
    var tiltSpeed: Float,
    var glyph: NoteGlyph,
    var colorSlot: Int,
    var driftSlope: Float
) {
    fun randomize(random: Random, initialLife: Float = 0f) {
        xBase = random.nextFloat() * 0.88f + 0.06f
        life = initialLife
        lifetimeSec = 5.4f + random.nextFloat() * 5.8f
        swayAmp = 0.025f + random.nextFloat() * 0.055f
        swayFreq = 1.1f + random.nextFloat() * 2.1f
        swayPhase = random.nextFloat() * (PI * 2.0).toFloat()
        sizeFraction = 0.042f + random.nextFloat() * 0.042f
        baseTilt = (random.nextFloat() - 0.5f) * 34f
        tiltSpeed = (random.nextFloat() - 0.5f) * 26f
        glyph = NoteGlyph.entries[random.nextInt(NoteGlyph.entries.size)]
        colorSlot = random.nextInt(5)
        driftSlope = (random.nextFloat() - 0.5f) * 0.18f
    }
}

/**
 * Vector-drawn generative musical notes (♪, ♫, ♩) with violet/orchid glow halos.
 * Every note continuously respawns with fresh randomized trajectories, glyphs, speeds,
 * sizes, and hues so the visual stream never loops a fixed pattern.
 */
@Composable
fun FloatingMusicNotes(
    isActive: Boolean = true,
    noteCount: Int = 12,
    alphaScale: Float = 1f,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val palette = remember(primary, secondary, tertiary) {
        listOf(
            VioletBright,
            OrchidMagenta,
            Color(0xFFC084FC),
            Color(0xFF7DD3FC),
            primary
        )
    }

    val particles = remember(noteCount) {
        val rng = Random(System.nanoTime())
        List(noteCount) { i ->
            LiveNoteParticle(
                xBase = 0.5f,
                life = 0f,
                lifetimeSec = 7f,
                swayAmp = 0.04f,
                swayFreq = 1.5f,
                swayPhase = 0f,
                sizeFraction = 0.055f,
                baseTilt = 0f,
                tiltSpeed = 0f,
                glyph = NoteGlyph.SINGLE_EIGHTH,
                colorSlot = 0,
                driftSlope = 0f
            ).apply {
                randomize(rng, initialLife = (i.toFloat() / noteCount.coerceAtLeast(1)) % 1f)
            }
        }
    }

    val frameTick = remember { mutableDoubleStateOf(0.0) }
    LaunchedEffect(isActive, particles) {
        if (!isActive) return@LaunchedEffect
        val rng = Random(System.nanoTime() xor 0x5A3C91L)
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000.0)
                        .coerceIn(0.0, 0.08)
                    particles.forEach { p ->
                        p.life += (dt / p.lifetimeSec).toFloat()
                        if (p.life >= 1f) {
                            p.randomize(rng, initialLife = 0f)
                        }
                    }
                    frameTick.doubleValue += dt
                }
                lastNanos = frameNanos
            }
        }
    }

    Canvas(modifier = modifier) {
        // Read frameTick so Canvas redraws smoothly every frame without recomposing parents
        val elapsed = frameTick.doubleValue
        val w = size.width
        val h = size.height
        val minDim = size.minDimension
        if (w <= 1f || h <= 1f || minDim <= 1f) return@Canvas
        val effectiveAlpha = if (isActive) alphaScale else alphaScale * 0.55f

        particles.forEach { p ->
            val life = p.life.coerceIn(0f, 1f)
            val y = h * (1.08f - life * 1.18f)
            val sway = sin((life * p.swayFreq * 2f * PI + p.swayPhase + elapsed * 0.3).toDouble()).toFloat() * p.swayAmp * w
            val x = (w * (p.xBase + p.driftSlope * (life - 0.5f)) + sway)
                .coerceIn(w * 0.04f, w * 0.96f)

            val fadeIn = (life / 0.16f).coerceIn(0f, 1f)
            val fadeOut = ((1f - life) / 0.24f).coerceIn(0f, 1f)
            val twinkle = 0.85f + 0.15f * sin(elapsed * 2.1 + p.swayPhase).toFloat()
            val noteAlpha = fadeIn * fadeOut * 0.9f * effectiveAlpha * twinkle
            if (noteAlpha <= 0.02f) return@forEach

            val noteSize = minDim * p.sizeFraction * (0.88f + 0.24f * sin(life * PI).toFloat())
            if (noteSize <= 1f) return@forEach
            val noteColor = palette[p.colorSlot % palette.size]
            val tilt = p.baseTilt + sin((life * 2f * PI + p.swayPhase).toDouble()).toFloat() * 14f +
                (life - 0.5f) * p.tiltSpeed

            val haloRadius = (noteSize * 1.85f).coerceAtLeast(1f)
            // Soft glowing halo behind the note
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(noteColor.copy(alpha = noteAlpha * 0.52f), Color.Transparent),
                    center = Offset(x, y),
                    radius = haloRadius
                ),
                center = Offset(x, y),
                radius = haloRadius
            )

            withTransform({
                translate(left = x, top = y)
                rotate(degrees = tilt, pivot = Offset.Zero)
            }) {
                drawMusicNoteGlyph(
                    glyph = p.glyph,
                    sizePx = noteSize,
                    color = noteColor.copy(alpha = noteAlpha),
                    highlight = Color.White.copy(alpha = noteAlpha * 0.68f)
                )
            }
        }
    }
}

private fun DrawScope.drawMusicNoteGlyph(
    glyph: NoteGlyph,
    sizePx: Float,
    color: Color,
    highlight: Color
) {
    val strokeW = (sizePx * 0.13f).coerceAtLeast(1.8f)
    when (glyph) {
        NoteGlyph.QUARTER -> {
            drawOval(
                color = color,
                topLeft = Offset(-sizePx * 0.34f, sizePx * 0.05f),
                size = Size(sizePx * 0.56f, sizePx * 0.40f)
            )
            drawOval(
                color = highlight,
                topLeft = Offset(-sizePx * 0.24f, sizePx * 0.11f),
                size = Size(sizePx * 0.22f, sizePx * 0.12f)
            )
            drawLine(
                color = color,
                start = Offset(sizePx * 0.16f, sizePx * 0.20f),
                end = Offset(sizePx * 0.16f, -sizePx * 0.62f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }

        NoteGlyph.SINGLE_EIGHTH -> {
            drawOval(
                color = color,
                topLeft = Offset(-sizePx * 0.38f, sizePx * 0.08f),
                size = Size(sizePx * 0.56f, sizePx * 0.40f)
            )
            drawOval(
                color = highlight,
                topLeft = Offset(-sizePx * 0.28f, sizePx * 0.14f),
                size = Size(sizePx * 0.22f, sizePx * 0.12f)
            )
            drawLine(
                color = color,
                start = Offset(sizePx * 0.12f, sizePx * 0.22f),
                end = Offset(sizePx * 0.12f, -sizePx * 0.62f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            val flag = Path().apply {
                moveTo(sizePx * 0.12f, -sizePx * 0.62f)
                cubicTo(
                    sizePx * 0.58f, -sizePx * 0.46f,
                    sizePx * 0.62f, -sizePx * 0.12f,
                    sizePx * 0.36f, sizePx * 0.04f
                )
            }
            drawPath(
                path = flag,
                color = color,
                style = Stroke(width = strokeW * 1.15f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        NoteGlyph.DOUBLE_EIGHTH -> {
            drawOval(
                color = color,
                topLeft = Offset(-sizePx * 0.54f, sizePx * 0.14f),
                size = Size(sizePx * 0.44f, sizePx * 0.33f)
            )
            drawOval(
                color = color,
                topLeft = Offset(sizePx * 0.10f, sizePx * 0.02f),
                size = Size(sizePx * 0.44f, sizePx * 0.33f)
            )
            drawOval(
                color = highlight,
                topLeft = Offset(-sizePx * 0.44f, sizePx * 0.19f),
                size = Size(sizePx * 0.16f, sizePx * 0.09f)
            )
            drawOval(
                color = highlight,
                topLeft = Offset(sizePx * 0.20f, sizePx * 0.07f),
                size = Size(sizePx * 0.16f, sizePx * 0.09f)
            )
            drawLine(
                color = color,
                start = Offset(-sizePx * 0.14f, sizePx * 0.25f),
                end = Offset(-sizePx * 0.14f, -sizePx * 0.46f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            drawLine(
                color = color,
                start = Offset(sizePx * 0.50f, sizePx * 0.14f),
                end = Offset(sizePx * 0.50f, -sizePx * 0.60f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            val beam = Path().apply {
                moveTo(-sizePx * 0.16f, -sizePx * 0.44f)
                lineTo(sizePx * 0.52f, -sizePx * 0.60f)
                lineTo(sizePx * 0.52f, -sizePx * 0.40f)
                lineTo(-sizePx * 0.16f, -sizePx * 0.24f)
                close()
            }
            drawPath(path = beam, color = color)
        }
    }
}

private class AmbientSparkParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var radiusFraction: Float,
    var life: Float,
    var lifetimeSec: Float,
    var twinklePhase: Float,
    var colorIndex: Int
) {
    fun respawn(rng: Random, initialLife: Float = 0f) {
        x = rng.nextFloat()
        y = if (initialLife > 0f) rng.nextFloat() else 0.85f + rng.nextFloat() * 0.25f
        vx = (rng.nextFloat() - 0.5f) * 0.08f
        vy = -(0.07f + rng.nextFloat() * 0.14f)
        radiusFraction = 0.006f + rng.nextFloat() * 0.015f
        life = initialLife
        lifetimeSec = 4.2f + rng.nextFloat() * 6.5f
        twinklePhase = rng.nextFloat() * (PI * 2.0).toFloat()
        colorIndex = rng.nextInt(4)
    }
}

/**
 * Continuously evolving, non-repeating animated headphones stage:
 * - Driven by a monotonic random-seeded frame clock with incommensurate frequencies
 *   so the composition, colors, waves, sparks, and notes stay perpetually fresh.
 * - Evolving cosmic violet/orchid/indigo/cyan-violet aurora clouds and sweeping light curtains.
 * - Organic 3D-feeling floating headphones drift (X, Y, tilt, rotation, breathing scale).
 * - Generative randomized musical notes and twinkling luminous bokeh embers.
 */
@Composable
fun AnimatedHeadphonesStage(
    isPlaying: Boolean = true,
    modifier: Modifier = Modifier
) {
    val speed = if (isPlaying) 1.0 else 0.42
    val timeSec = remember { mutableDoubleStateOf(Random.nextDouble(0.0, 240.0)) }

    val moodPaletteA = remember {
        listOf(
            VioletBright,
            OrchidMagenta,
            Color(0xFF6366F1), // Electric Indigo
            Color(0xFFE879F9), // Radiant Orchid
            Color(0xFF8B5CF6)  // Deep Amethyst
        )
    }
    val moodPaletteB = remember {
        listOf(
            OrchidMagenta,
            Color(0xFF38BDF8), // Cosmic Cyan highlight
            VioletCore,
            Color(0xFFF472B6), // Rose Nebula
            IndigoDeep
        )
    }

    val sparks = remember {
        val rng = Random(System.nanoTime() xor 0x3D9F21L)
        List(14) { i ->
            AmbientSparkParticle(0.5f, 0.5f, 0f, -0.1f, 0.01f, 0f, 5f, 0f, 0).apply {
                respawn(rng, initialLife = i / 14f)
            }
        }
    }

    // Single unified frame loop drives both evolving clock and spark physics
    LaunchedEffect(speed, sparks) {
        val rng = Random(System.nanoTime() xor 0x71B2C3L)
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000.0)
                        .coerceIn(0.0, 0.08) * speed
                    val nextTime = timeSec.doubleValue + dt
                    timeSec.doubleValue = nextTime
                    val dtF = dt.toFloat()
                    sparks.forEach { s ->
                        s.life += dtF / s.lifetimeSec
                        val curl = sin(nextTime * 0.8 + s.twinklePhase + s.y * 5.0).toFloat() * 0.045f
                        s.x += (s.vx + curl) * dtF
                        s.y += s.vy * dtF
                        if (s.life >= 1f || s.y < -0.1f || s.x < -0.12f || s.x > 1.12f) {
                            s.respawn(rng, initialLife = 0f)
                        }
                    }
                }
                lastNanos = frameNanos
            }
        }
    }

    val shape = RoundedCornerShape(22.dp)
    val borderBrush = remember {
        Brush.linearGradient(
            listOf(
                VioletBright.copy(alpha = 0.72f),
                OrchidMagenta.copy(alpha = 0.52f),
                IndigoDeep.copy(alpha = 0.72f)
            )
        )
    }
    Surface(
        shape = shape,
        color = Color(0xFF0E081B),
        border = BorderStroke(1.3.dp, borderBrush),
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(4f / 3f)
            .clip(shape)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
                // Layer 1: Continuously evolving aurora clouds, sweeping curtains, and morphing soundwaves
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val t = timeSec.value
                    val w = size.width
                    val h = size.height
                    val minDim = size.minDimension
                    if (w <= 1f || h <= 1f || minDim <= 1f) return@Canvas

                    val colA = sampleEvolvingColor(moodPaletteA, t * 0.08)
                    val colB = sampleEvolvingColor(moodPaletteB, t * 0.065 + 1.2)
                    val colC = sampleEvolvingColor(moodPaletteA, t * 0.055 + 2.7)
                    val colD = sampleEvolvingColor(moodPaletteB, t * 0.095 + 3.5)

                    // Shifting dark cosmic backdrop
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                lerp(Color(0xFF130926), colC.copy(alpha = 1f), 0.18f),
                                lerp(Color(0xFF1E0E3B), colA.copy(alpha = 1f), 0.14f),
                                Color(0xFF0B0516)
                            ),
                            start = Offset(w * (0.5f + 0.4f * sin(t * 0.13).toFloat()), 0f),
                            end = Offset(w * (0.5f + 0.4f * cos(t * 0.15).toFloat()), h)
                        )
                    )

                    // 4 Lissajous-drifting nebula clouds with non-commensurate frequencies
                    val p1 = Offset(
                        w * (0.28f + 0.25f * sin(t * 0.29 + 0.5).toFloat() + 0.09f * cos(t * 0.53).toFloat()),
                        h * (0.34f + 0.22f * cos(t * 0.23).toFloat() + 0.07f * sin(t * 0.47).toFloat())
                    )
                    val p2 = Offset(
                        w * (0.74f + 0.22f * cos(t * 0.31 + 1.1).toFloat() + 0.08f * sin(t * 0.61).toFloat()),
                        h * (0.58f + 0.24f * sin(t * 0.27 + 0.6).toFloat())
                    )
                    val p3 = Offset(
                        w * (0.52f + 0.29f * cos(t * 0.19 + 2.1).toFloat()),
                        h * (0.24f + 0.20f * sin(t * 0.37 + 1.4).toFloat())
                    )
                    val p4 = Offset(
                        w * (0.45f + 0.30f * sin(t * 0.17 + 3.0).toFloat()),
                        h * (0.78f + 0.16f * cos(t * 0.29 + 2.2).toFloat())
                    )

                    drawCircle(
                        brush = Brush.radialGradient(listOf(colA.copy(alpha = 0.68f), Color.Transparent), p1, minDim * 0.95f),
                        center = p1,
                        radius = minDim * (0.85f + 0.14f * sin(t * 0.31).toFloat())
                    )
                    drawCircle(
                        brush = Brush.radialGradient(listOf(colB.copy(alpha = 0.54f), Color.Transparent), p2, minDim * 0.88f),
                        center = p2,
                        radius = minDim * (0.80f + 0.14f * cos(t * 0.26).toFloat())
                    )
                    drawCircle(
                        brush = Brush.radialGradient(listOf(colC.copy(alpha = 0.50f), Color.Transparent), p3, minDim * 0.80f),
                        center = p3,
                        radius = minDim * (0.72f + 0.12f * sin(t * 0.39).toFloat())
                    )
                    drawCircle(
                        brush = Brush.radialGradient(listOf(colD.copy(alpha = 0.44f), Color.Transparent), p4, minDim * 0.76f),
                        center = p4,
                        radius = minDim * (0.70f + 0.12f * cos(t * 0.33).toFloat())
                    )

                    // Sweeping rotating aurora beam curtains
                    drawAuroraCurtains(t = t, color1 = colA, color2 = colB)

                    // Morphing soundwave ribbons behind headphones
                    drawEvolvingSoundwaveRibbons(
                        t = t,
                        colorA = colA,
                        colorB = colB,
                        colorC = colC,
                        alphaScale = 0.72f
                    )
                }

                // Layer 2: Organic 3D-feeling floating headphones centerpiece (no expensive offscreen copy)
                Image(
                    painter = painterResource(R.drawable.img_empty_library_1797848745420),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val t = timeSec.value
                            cameraDistance = 18f * density
                            translationX = (sin(t * 0.37) * 9.0 + cos(t * 0.71) * 4.5).toFloat()
                            translationY = (cos(t * 0.43) * 10.0 + sin(t * 0.83) * 4.0).toFloat()
                            rotationZ = (sin(t * 0.29) * 2.1 + cos(t * 0.59) * 0.9).toFloat()
                            rotationY = (sin(t * 0.23 + 0.7) * 4.5).toFloat()
                            val breathe = 1.09f +
                                (sin(t * 0.41) * 0.022 + cos(t * 0.67) * 0.011).toFloat()
                            scaleX = breathe
                            scaleY = breathe
                            alpha = 0.84f
                        }
                )

                // Layer 3: Lightweight alpha-blended highlights, sonic arcs, ribbons & sparks
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val t = timeSec.value
                    val w = size.width
                    val h = size.height
                    val minDim = size.minDimension
                    if (w <= 1f || h <= 1f || minDim <= 1f) return@Canvas

                    val glowCol1 = sampleEvolvingColor(moodPaletteB, t * 0.095 + 0.7)
                    val glowCol2 = sampleEvolvingColor(moodPaletteA, t * 0.075 + 2.3)
                    val glowCol3 = sampleEvolvingColor(moodPaletteB, t * 0.11 + 4.1)

                    // Drifting translucent colored highlights weaving across the headphones
                    val glow1 = Offset(
                        w * (0.24f + 0.24f * sin(t * 0.34 + 0.4).toFloat()),
                        h * (0.46f + 0.22f * cos(t * 0.27).toFloat())
                    )
                    val glow2 = Offset(
                        w * (0.76f + 0.22f * cos(t * 0.29 + 1.6).toFloat()),
                        h * (0.44f + 0.22f * sin(t * 0.33 + 0.9).toFloat())
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(glowCol1.copy(alpha = 0.28f), Color.Transparent),
                            center = glow1,
                            radius = minDim * 0.68f
                        ),
                        center = glow1,
                        radius = minDim * 0.68f
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(glowCol2.copy(alpha = 0.30f), Color.Transparent),
                            center = glow2,
                            radius = minDim * 0.72f
                        ),
                        center = glow2,
                        radius = minDim * 0.72f
                    )

                    // Rotating orbital sonic arcs framing the headphones
                    drawSonicOrbitalArcs(t = t, c1 = glowCol1, c2 = glowCol2, c3 = glowCol3)

                    // Secondary counter-flowing morphing ribbons
                    drawEvolvingSoundwaveRibbons(
                        t = -t * 1.18 + 7.5,
                        colorA = glowCol2,
                        colorB = glowCol1,
                        colorC = glowCol3,
                        alphaScale = 0.48f
                    )

                    // Twinkling bokeh embers (plain soft circles avoid 14 per-frame shader allocations)
                    val sparkPalette = listOf(Color.White, glowCol1, glowCol2, glowCol3)
                    sparks.forEach { s ->
                        val fadeIn = (s.life / 0.18f).coerceIn(0f, 1f)
                        val fadeOut = ((1f - s.life) / 0.25f).coerceIn(0f, 1f)
                        val twinkle = 0.45f + 0.55f * sin(t * 3.1 + s.twinklePhase).toFloat()
                        val alpha = fadeIn * fadeOut * twinkle * 0.72f
                        if (alpha > 0.04f) {
                            val center = Offset(s.x * w, s.y * h)
                            val radius = minDim * s.radiusFraction
                            val c = sparkPalette[s.colorIndex % sparkPalette.size]
                            drawCircle(
                                color = c.copy(alpha = alpha * 0.32f),
                                radius = radius * 1.9f,
                                center = center
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = alpha * 0.9f),
                                radius = radius * 0.55f,
                                center = center
                            )
                        }
                    }
                }

                // Layer 4: Single crisp foreground randomized musical notes stream
                FloatingMusicNotes(
                    isActive = isPlaying,
                    noteCount = 8,
                    alphaScale = 0.98f,
                    modifier = Modifier.fillMaxSize()
                )
        }
    }
}

private fun DrawScope.drawAuroraCurtains(
    t: Double,
    color1: Color,
    color2: Color
) {
    val w = size.width
    val h = size.height
    for (i in 0..1) {
        val dir = if (i == 0) 1.0 else -1.0
        val angleDeg = (sin(t * 0.16 * dir + i * 1.9) * 28.0 + t * 6.5 * dir).toFloat()
        val shiftY = h * (0.36f + 0.22f * cos(t * 0.22 + i * 2.4).toFloat())
        val c = if (i == 0) color1 else color2
        rotate(degrees = angleDeg, pivot = Offset(w * 0.5f, shiftY)) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        c.copy(alpha = 0.24f),
                        Color.Transparent
                    ),
                    startY = shiftY - h * 0.26f,
                    endY = shiftY + h * 0.26f
                ),
                topLeft = Offset(-w * 0.5f, shiftY - h * 0.26f),
                size = Size(w * 2f, h * 0.52f)
            )
        }
    }
}

private fun DrawScope.drawSonicOrbitalArcs(
    t: Double,
    c1: Color,
    c2: Color,
    c3: Color
) {
    val center = Offset(size.width * 0.5f, size.height * 0.5f)
    val baseR = size.minDimension * 0.36f
    val colors = listOf(c1, c2, c3)
    for (i in 0..2) {
        val radius = baseR + i * size.minDimension * 0.085f +
            sin(t * (0.45 + i * 0.17) + i).toFloat() * size.minDimension * 0.025f
        val startAngle = (t * (18.0 + i * 11.0) * (if (i % 2 == 0) 1 else -1) +
            sin(t * 0.31 + i) * 35.0).toFloat()
        val sweep = 58f + sin(t * (0.39 + i * 0.13) + i * 1.4).toFloat() * 34f
        drawArc(
            color = colors[i].copy(alpha = 0.34f - i * 0.06f),
            startAngle = startAngle,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = 3.2f, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawEvolvingSoundwaveRibbons(
    t: Double,
    colorA: Color,
    colorB: Color,
    colorC: Color,
    alphaScale: Float,
    blendMode: BlendMode = BlendMode.SrcOver
) {
    val w = size.width
    val h = size.height
    val steps = 28

    val configs = listOf(
        Triple(0.14f, 1.9, colorA),
        Triple(0.10f, 2.7, colorB),
        Triple(0.08f, 1.4, colorC)
    )

    configs.forEachIndexed { idx, (baseAmpFrac, baseFreq, color) ->
        val path = Path()
        val midY = h * (0.50f + 0.12f * sin(t * (0.21 + idx * 0.09) + idx * 1.7).toFloat())
        // Dynamic amplitude and frequency breathing so the ribbon shape constantly morphs
        val ampMod = baseAmpFrac * (0.65f + 0.55f * sin(t * (0.37 + idx * 0.11) + idx).toFloat())
        val freqMod = baseFreq + 0.85 * cos(t * (0.19 + idx * 0.07) + idx * 1.3)
        val phaseShift = t * (0.95 + idx * 0.37) + idx * 1.45

        for (i in 0..steps) {
            val u = i.toDouble() / steps
            val x = (u * w).toFloat()
            val envelope = sin(u * PI).toFloat()
            // Superposition of 3 irrational waves -> organically morphing wave profile
            val w1 = sin(u * freqMod * 2.0 * PI + phaseShift)
            val w2 = 0.45 * cos(u * (freqMod * 1.618) * 2.0 * PI - phaseShift * 0.73)
            val w3 = 0.28 * sin(u * 4.3 + t * 1.43 + idx * 2.1)
            val y = midY + ((w1 + w2 + w3) * 0.62).toFloat() * h * ampMod * (0.38f + 0.62f * envelope)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = color.copy(alpha = 0.22f * alphaScale),
            style = Stroke(width = 14f, cap = StrokeCap.Round),
            blendMode = blendMode
        )
        drawPath(
            path = path,
            color = color.copy(alpha = 0.68f * alphaScale),
            style = Stroke(width = 3.2f, cap = StrokeCap.Round),
            blendMode = blendMode
        )
    }
}

@Composable
fun PlayingPulseRings(
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val c1 = MaterialTheme.colorScheme.primary
    val c2 = MaterialTheme.colorScheme.secondary
    val transition = rememberInfiniteTransition(label = "playing_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_progress"
    )

    Canvas(modifier = modifier) {
        if (!isPlaying) return@Canvas
        val minDim = size.minDimension
        if (minDim <= 1f) return@Canvas
        val center = Offset(size.width / 2f, size.height / 2f)
        val baseRadius = minDim * 0.42f
        val maxExtra = minDim * 0.14f

        for (i in 0..1) {
            val offsetProgress = (pulse + i * 0.5f) % 1f
            val r = (baseRadius + maxExtra * offsetProgress).coerceAtLeast(1f)
            val alpha = (1f - offsetProgress) * 0.42f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        c1.copy(alpha = 0f),
                        c2.copy(alpha = alpha),
                        Color.Transparent
                    ),
                    center = center,
                    radius = r
                ),
                center = center,
                radius = r
            )
        }
    }
}
