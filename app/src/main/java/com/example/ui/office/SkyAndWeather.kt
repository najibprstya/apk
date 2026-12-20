package com.example.ui.office

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.data.ResolvedPhase
import com.example.data.WeatherMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private fun skyHash(seed: Int): Float {
    val x = sin(seed * 12.9898 + 78.233) * 43758.5453
    return (x - kotlin.math.floor(x)).toFloat()
}

/**
 * Full-bleed atmospheric sky backdrop reacting dynamically to both Jakarta WIB time phase
 * and WeatherMode (gradient, sun/moon orb, starfield, distant misty hills & city skyline,
 * layered drifting volumetric clouds, crepuscular rays, and soaring birds).
 */
fun DrawScope.drawSkyBackdrop(
    phase: ResolvedPhase,
    weather: WeatherMode,
    hourFloat: Float,
    timeSec: Float,
) {
    val w = size.width
    val h = size.height
    val isDark = phase.isDark
    val isStorm = weather == WeatherMode.BADAI
    val isRain = weather == WeatherMode.HUJAN || isStorm
    val isFog = weather == WeatherMode.BERKABUT

    // 1. Multi-stop realistic atmospheric sky gradient
    val baseStops: List<Color> = when (phase) {
        ResolvedPhase.PAGI -> listOf(
            Color(0xFF568ECA),
            Color(0xFF9AC5EB),
            Color(0xFFF6D4B8),
            Color(0xFFFCE8D5),
        )
        ResolvedPhase.SIANG -> listOf(
            Color(0xFFBBD9F2),
            Color(0xFFDDEBF7),
            Color(0xFFF1F3F5),
            Color(0xFFECEEEF),
        )
        ResolvedPhase.SORE -> listOf(
            Color(0xFF2C3566),
            Color(0xFF905581),
            Color(0xFFDF8762),
            Color(0xFFFCD5A4),
        )
        ResolvedPhase.MALAM -> listOf(
            Color(0xFF070D1D),
            Color(0xFF0E1A36),
            Color(0xFF17274C),
            Color(0xFF22335C),
        )
    }

    val stormTint = if (isDark) Color(0xFF0B1020) else Color(0xFF475569)
    val fogTint = if (isDark) Color(0xFF273247) else Color(0xFFDDE4EC)
    val gradedStops = baseStops.map { c ->
        when {
            isStorm -> c.mixWith(stormTint, 0.58f)
            isRain -> c.mixWith(Color(0xFF64748B), if (isDark) 0.35f else 0.48f)
            isFog -> c.mixWith(fogTint, 0.56f)
            weather == WeatherMode.BERAWAN -> c.mixWith(if (isDark) Color(0xFF1E293B) else Color(0xFFCBD5E1), 0.16f)
            else -> c
        }
    }

    drawRect(brush = Brush.verticalGradient(colors = gradedStops, startY = 0f, endY = h))

    // Brief dramatic lightning sky illumination flash during thunderstorms
    val lightningCycle = timeSec % 6.8f
    val flashStrength = if (isStorm && lightningCycle in 0.12f..0.44f) {
        val t = (lightningCycle - 0.12f) / 0.32f
        val pulse = if (t < 0.35f) 1f - t * 1.4f else if (t in 0.48f..0.72f) 0.65f else 0f
        pulse.coerceIn(0f, 1f)
    } else 0f

    if (flashStrength > 0.02f) {
        drawRect(color = Color(0xFFE0F2FE).copy(alpha = flashStrength * 0.24f))
    }

    // 2. Celestial bodies: Twinkling Starfield & Glowing Moon at Night, Radiant Sun & Rays by Day
    val sunProgress = ((hourFloat - 5.5f) / 13.0f).coerceIn(0f, 1f)
    if (isDark) {
        // Twinkling stars across upper 62% of sky (dimmed when overcast/rainy)
        val starVisibility = when {
            isStorm -> 0.14f
            isRain -> 0.28f
            isFog -> 0.22f
            weather == WeatherMode.BERAWAN -> 0.55f
            else -> 1.0f
        }
        // Soft Milky Way diagonal stardust band
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, Color(0x16C7D2FE), Color(0x20E0E7FF), Color.Transparent),
                start = Offset(w * 0.10f, h * 0.05f),
                end = Offset(w * 0.88f, h * 0.42f),
            ),
            start = Offset(w * 0.10f, h * 0.05f),
            end = Offset(w * 0.88f, h * 0.42f),
            strokeWidth = h * 0.20f,
            cap = StrokeCap.Round,
        )
        for (si in 0..48) {
            val sx = skyHash(si * 17 + 3) * w
            val sy = skyHash(si * 31 + 7) * h * 0.58f
            val twinkle = (sin((timeSec * (1.1f + (si % 5) * 0.35f) + si * 2.3f).toDouble()) * 0.5 + 0.5).toFloat()
            val starA = (0.28f + twinkle * 0.72f) * starVisibility
            val rad = 0.9f + skyHash(si * 13) * 1.9f
            drawCircle(Color(0xFFEEF2FF).copy(alpha = starA), radius = rad, center = Offset(sx, sy))
        }

        // Luminous Crescent/Full Moon with Atmospheric Halo
        val moonCenter = Offset(w * 0.82f, h * 0.17f)
        val moonR = (size.minDimension * 0.048f).coerceIn(18f, 36f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0x70E0E7FF).copy(alpha = 0.45f * starVisibility + 0.12f),
                    Color(0x22818CF8).copy(alpha = 0.22f * starVisibility + 0.05f),
                    Color.Transparent,
                ),
                center = moonCenter,
                radius = moonR * 4.2f,
            ),
            radius = moonR * 4.2f,
            center = moonCenter,
        )
        drawCircle(
            color = Color(0xFFF8FAFC).copy(alpha = 0.94f * (0.4f + 0.6f * starVisibility)),
            radius = moonR,
            center = moonCenter,
        )
        // Subtle lunar crater shading
        drawCircle(Color(0xFFCBD5E1).copy(alpha = 0.35f * starVisibility), radius = moonR * 0.26f, center = Offset(moonCenter.x - moonR * 0.25f, moonCenter.y - moonR * 0.18f))
        drawCircle(Color(0xFFCBD5E1).copy(alpha = 0.28f * starVisibility), radius = moonR * 0.18f, center = Offset(moonCenter.x + moonR * 0.28f, moonCenter.y + moonR * 0.20f))
    } else {
        // Radiant Sun moving naturally across the sky arc
        val sunX = w * (0.18f + sunProgress * 0.66f)
        val arcDrop = sin(sunProgress * PI).toFloat()
        val sunY = h * (0.28f - arcDrop * 0.16f)
        val sunCenter = Offset(sunX, sunY)
        val sunVisibility = when {
            isStorm -> 0.10f
            isRain -> 0.22f
            isFog -> 0.42f
            weather == WeatherMode.BERAWAN -> 0.72f
            else -> 1.0f
        }
        val sunHaloColor = when (phase) {
            ResolvedPhase.PAGI -> Color(0xFFFFF3C4)
            ResolvedPhase.SORE -> Color(0xFFFFB978)
            else -> Color(0xFFFFFAE0)
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    sunHaloColor.copy(alpha = 0.85f * sunVisibility),
                    sunHaloColor.copy(alpha = 0.32f * sunVisibility),
                    Color.Transparent,
                ),
                center = sunCenter,
                radius = size.minDimension * 0.42f,
            ),
            radius = size.minDimension * 0.42f,
            center = sunCenter,
        )
        if (!isRain) {
            val coreR = (size.minDimension * 0.044f).coerceIn(16f, 34f)
            drawCircle(
                color = Color(0xFFFFFEF2).copy(alpha = 0.94f * sunVisibility),
                radius = coreR,
                center = sunCenter,
            )
            // Soft diagonal crepuscular sunbeams when clear/partly cloudy
            if (weather == WeatherMode.CERAH) {
                for (ri in 0..3) {
                    val endX = sunX + (ri - 1.2f) * w * 0.18f
                    val beamPath = Path().apply {
                        moveTo(sunX - 18f, sunY)
                        lineTo(sunX + 18f, sunY)
                        lineTo(endX + w * 0.09f, h * 0.78f)
                        lineTo(endX - w * 0.06f, h * 0.78f)
                        close()
                    }
                    drawPath(
                        beamPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(sunHaloColor.copy(alpha = 0.13f), Color.Transparent),
                            startY = sunY,
                            endY = h * 0.78f,
                        ),
                    )
                }
            }
        }
    }

    // 3. Drifting Volumetric Multi-Lobe Clouds
    val cloudCount = when (weather) {
        WeatherMode.CERAH -> 5
        WeatherMode.BERAWAN -> 9
        WeatherMode.HUJAN, WeatherMode.BADAI -> 12
        WeatherMode.BERKABUT -> 8
    }
    for (ci in 0 until cloudCount) {
        val baseSpeed = 0.012f + (ci % 4) * 0.005f + (if (isStorm) 0.018f else 0f)
        val cx = ((skyHash(ci * 23 + 11) + timeSec * baseSpeed) % 1.32f - 0.16f) * w
        val cy = h * (0.08f + skyHash(ci * 19 + 5) * (if (isRain) 0.28f else 0.22f))
        val cScale = (0.72f + skyHash(ci * 37) * 0.75f) * (if (isRain) 1.35f else 1.0f)
        val rx = size.minDimension * 0.095f * cScale
        val ry = rx * 0.36f

        val topCol = when {
            isDark && isStorm -> Color(0xFF1F293B)
            isDark && isRain -> Color(0xFF283548)
            isDark -> Color(0xFF334155)
            isStorm -> Color(0xFF526074)
            isRain -> Color(0xFF7B8B9E)
            phase == ResolvedPhase.SORE -> Color(0xFFFED7AA)
            phase == ResolvedPhase.PAGI -> Color(0xFFFFF5EB)
            else -> Color(0xFFFFFFFF)
        }
        val shadeCol = when {
            isDark -> Color(0xFF111827)
            isStorm -> Color(0xFF2B3544)
            isRain -> Color(0xFF475569)
            phase == ResolvedPhase.SORE -> Color(0xFFC08497)
            else -> Color(0xFFCBD5E1)
        }
        val cloudAlpha = when {
            isStorm -> 0.88f
            isRain -> 0.82f
            isFog -> 0.65f
            weather == WeatherMode.BERAWAN -> 0.85f
            else -> 0.72f
        }

        // Shaded flat underside mass
        drawOval(shadeCol.copy(alpha = cloudAlpha * 0.85f), Offset(cx - rx, cy - ry * 0.35f), Size(rx * 2f, ry * 1.35f))
        // Lit volumetric upper lobes
        drawCircle(topCol.copy(alpha = cloudAlpha), radius = ry * 1.15f, center = Offset(cx - rx * 0.42f, cy - ry * 0.32f))
        drawCircle(topCol.copy(alpha = cloudAlpha), radius = ry * 1.48f, center = Offset(cx + rx * 0.02f, cy - ry * 0.62f))
        drawCircle(topCol.copy(alpha = cloudAlpha), radius = ry * 1.05f, center = Offset(cx + rx * 0.48f, cy - ry * 0.25f))
        // Subtle sunlit rim
        if (!isRain) {
            drawCircle(Color.White.copy(alpha = (if (isDark) 0.08f else 0.42f)), radius = ry * 0.90f, center = Offset(cx - rx * 0.08f, cy - ry * 0.85f))
        }
    }

    // 4. Tiny soaring birds drifting peacefully across clear/cloudy daytime sky
    if (!isDark && !isRain) {
        for (bi in 0..3) {
            val bx = ((bi * 0.29f + timeSec * (0.022f + bi * 0.004f)) % 1.18f - 0.09f) * w
            val by = h * (0.16f + (bi % 3) * 0.045f) + sin(timeSec * 2.2f + bi).toFloat() * 5f
            val flap = sin(timeSec * 7.5f + bi * 1.8f).toFloat() * 4.2f
            val birdCol = Color(0xFF1E293B).copy(alpha = 0.55f)
            val birdPath = Path().apply {
                moveTo(bx - 8f, by - flap)
                quadraticTo(bx - 3f, by - 4f, bx, by)
                quadraticTo(bx + 3f, by - 4f, bx + 8f, by - flap)
            }
            drawPath(birdPath, color = birdCol, style = Stroke(width = 1.6f, cap = StrokeCap.Round))
        }
    }

    // 5. Distant Layered Rolling Mountain / Hill Silhouettes for Cinematic Depth
    val horizonY = h * 0.60f
    val farHillCol = when (phase) {
        ResolvedPhase.PAGI -> Color(0xFFB5C7DF)
        ResolvedPhase.SIANG -> Color(0xFF9EC2DE)
        ResolvedPhase.SORE -> Color(0xFF8B6A88)
        ResolvedPhase.MALAM -> Color(0xFF141E38)
    }.mixWith(if (isRain) Color(0xFF475569) else if (isFog) fogTint else Color.Transparent, if (isRain || isFog) 0.42f else 0f)

    val farHills = Path().apply {
        moveTo(0f, h)
        lineTo(0f, horizonY - h * 0.04f)
        cubicTo(w * 0.16f, horizonY - h * 0.13f, w * 0.28f, horizonY - h * 0.02f, w * 0.44f, horizonY - h * 0.09f)
        cubicTo(w * 0.62f, horizonY - h * 0.17f, w * 0.78f, horizonY - h * 0.05f, w, horizonY - h * 0.11f)
        lineTo(w, h)
        close()
    }
    drawPath(farHills, color = farHillCol.copy(alpha = 0.62f))

    // Mid-distance lush hazy rolling hills framing the campus park
    val midHillCol = when (phase) {
        ResolvedPhase.PAGI -> Color(0xFF82AA94)
        ResolvedPhase.SIANG -> Color(0xFF6EA37B)
        ResolvedPhase.SORE -> Color(0xFF5D536B)
        ResolvedPhase.MALAM -> Color(0xFF102032)
    }.mixWith(if (isRain) Color(0xFF334155) else if (isFog) fogTint else Color.Transparent, if (isRain || isFog) 0.48f else 0f)

    val midHills = Path().apply {
        moveTo(0f, h)
        lineTo(0f, horizonY + h * 0.04f)
        cubicTo(w * 0.22f, horizonY - h * 0.04f, w * 0.36f, horizonY + h * 0.06f, w * 0.56f, horizonY - h * 0.01f)
        cubicTo(w * 0.76f, horizonY - h * 0.07f, w * 0.90f, horizonY + h * 0.03f, w, horizonY)
        lineTo(w, h)
        close()
    }
    drawPath(midHills, color = midHillCol.copy(alpha = 0.54f))

    // Subtle soft valley ground wash blending the bottom sky into the lush isometric park
    val groundWash = when (phase) {
        ResolvedPhase.PAGI -> Color(0xFFCDE0C2)
        ResolvedPhase.SIANG -> Color(0xFFC7DFC0)
        ResolvedPhase.SORE -> Color(0xFF8E8278)
        ResolvedPhase.MALAM -> Color(0xFF0B1426)
    }.mixWith(if (isFog) fogTint else Color.Transparent, if (isFog) 0.45f else 0f)
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, groundWash.copy(alpha = 0.65f)),
            startY = horizonY,
            endY = h,
        ),
    )

    // Forked lightning bolt high in the storm sky behind the building
    if (isStorm && flashStrength > 0.35f) {
        val lx = w * (0.28f + skyHash((timeSec / 6.8f).toInt() * 41) * 0.46f)
        val bolt = Path().apply {
            moveTo(lx, 0f)
            lineTo(lx - 18f, h * 0.14f)
            lineTo(lx + 10f, h * 0.24f)
            lineTo(lx - 14f, h * 0.39f)
            lineTo(lx + 6f, h * 0.50f)
        }
        drawPath(bolt, color = Color(0xFF7DD3FC).copy(alpha = flashStrength * 0.45f), style = Stroke(width = 7f, cap = StrokeCap.Round))
        drawPath(bolt, color = Color.White.copy(alpha = flashStrength * 0.95f), style = Stroke(width = 2.4f, cap = StrokeCap.Round))
    }
}

/**
 * Foreground weather overlay drawn on top of the building and park:
 * parallax falling rain streaks, storm flashes, drifting mist bands, or sunlit floating pollen motes.
 */
fun DrawScope.drawWeatherForeground(
    phase: ResolvedPhase,
    weather: WeatherMode,
    timeSec: Float,
) {
    val w = size.width
    val h = size.height
    val isDark = phase.isDark

    when (weather) {
        WeatherMode.HUJAN, WeatherMode.BADAI -> {
            val isStorm = weather == WeatherMode.BADAI
            val dropCount = if (isStorm) 130 else 85
            val speed = if (isStorm) 1.55f else 1.15f
            val slantX = if (isStorm) -0.22f else -0.11f
            val rainColor = if (isDark) Color(0xFFBAE6FD) else Color(0xFFE0F2FE)

            for (i in 0 until dropCount) {
                val depth = if (i % 3 == 0) 1.0f else 0.62f
                val progress = ((skyHash(i * 19 + 5) + timeSec * speed * depth) % 1.0f)
                val rx = ((skyHash(i * 37 + 13) + progress * slantX * 1.4f + 2f) % 1.15f - 0.05f) * w
                val ry = progress * (h + 60f) - 30f
                val len = (if (isStorm) 36f else 24f) * depth
                drawLine(
                    color = rainColor.copy(alpha = (if (isDark) 0.40f else 0.52f) * depth),
                    start = Offset(rx, ry),
                    end = Offset(rx + len * slantX, ry + len),
                    strokeWidth = if (depth > 0.8f) 1.6f else 1.0f,
                    cap = StrokeCap.Round,
                )
            }

            // Soft low atmospheric rain haze tint
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, (if (isDark) Color(0x280F172A) else Color(0x2294A3B8))),
                    startY = h * 0.55f,
                    endY = h,
                ),
            )
        }
        WeatherMode.BERKABUT -> {
            val mistColor = if (isDark) Color(0xFF94A3B8) else Color(0xFFF8FAFC)
            for (mi in 0..3) {
                val drift = sin((timeSec * (0.28f + mi * 0.08f) + mi * 1.7f).toDouble()).toFloat() * w * 0.08f
                val my = h * (0.48f + mi * 0.13f)
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(mistColor.copy(alpha = if (isDark) 0.20f else 0.34f), Color.Transparent),
                        center = Offset(w * (0.25f + mi * 0.18f) + drift, my),
                        radius = w * 0.42f,
                    ),
                    topLeft = Offset(w * (0.25f + mi * 0.18f) + drift - w * 0.42f, my - h * 0.18f),
                    size = Size(w * 0.84f, h * 0.36f),
                )
            }
        }
        WeatherMode.CERAH -> {
            if (!isDark) {
                // Delicate sunlit floating pollen/dust motes for crisp lively atmosphere
                for (di in 0..18) {
                    val mx = ((skyHash(di * 41) + timeSec * 0.015f) % 1.0f) * w
                    val my = (skyHash(di * 29) * 0.85f + sin(timeSec * 0.7f + di).toFloat() * 0.025f) * h
                    val twinkle = (sin(timeSec * 1.8f + di * 2.1f).toFloat() * 0.5f + 0.5f)
                    drawCircle(
                        color = Color(0xFFFFFBEB).copy(alpha = 0.22f + twinkle * 0.32f),
                        radius = 1.6f + (di % 3) * 0.7f,
                        center = Offset(mx, my),
                    )
                }
            }
        }
        WeatherMode.BERAWAN -> Unit
    }
}
