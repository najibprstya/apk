package com.example.ui.office

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.example.data.ResolvedPhase
import com.example.data.WeatherMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private fun skyHash(seed: Int): Float {
    val x = sin(seed * 12.9898 + 78.233) * 43758.5453
    return (x - kotlin.math.floor(x)).toFloat()
}

private data class SkyKeyframe(
    val hour: Float,
    val zenith: Color,
    val upper: Color,
    val lower: Color,
    val horizon: Color,
)

private val WIB_SKY_KEYFRAMES = listOf(
    SkyKeyframe(0.0f, Color(0xFF040814), Color(0xFF0A1430), Color(0xFF13254D), Color(0xFF1C315E)),
    SkyKeyframe(4.5f, Color(0xFF050B1C), Color(0xFF0E1B3E), Color(0xFF1A2E5C), Color(0xFF283A68)),
    SkyKeyframe(5.5f, Color(0xFF1C2957), Color(0xFF664B7F), Color(0xFFDE8B74), Color(0xFFFFDCB9)),
    SkyKeyframe(6.6f, Color(0xFF266DC4), Color(0xFF5FA6E9), Color(0xFFBCE0FA), Color(0xFFFFF0D9)),
    SkyKeyframe(9.0f, Color(0xFF1A65BE), Color(0xFF4799E8), Color(0xFF9AD0FA), Color(0xFFE7F5FF)),
    SkyKeyframe(12.5f, Color(0xFF125BB3), Color(0xFF398FE4), Color(0xFF8BC7FA), Color(0xFFE0F2FF)),
    SkyKeyframe(15.3f, Color(0xFF286EB9), Color(0xFF66A4DF), Color(0xFFCFCEE1), Color(0xFFFFDFB5)),
    SkyKeyframe(17.1f, Color(0xFF283068), Color(0xFF9B4F7A), Color(0xFFEA804F), Color(0xFFFFD38C)),
    SkyKeyframe(18.2f, Color(0xFF1B2352), Color(0xFF6A3D73), Color(0xFFCF6665), Color(0xFFF6A77A)),
    SkyKeyframe(19.2f, Color(0xFF0B1430), Color(0xFF222B56), Color(0xFF493C66), Color(0xFF6D5878)),
    SkyKeyframe(20.5f, Color(0xFF050B1C), Color(0xFF0C1838), Color(0xFF152852), Color(0xFF1F3562)),
    SkyKeyframe(24.0f, Color(0xFF040814), Color(0xFF0A1430), Color(0xFF13254D), Color(0xFF1C315E)),
)

private fun interpolateSkyStops(hourFloat: Float): List<Color> {
    val h = ((hourFloat % 24f) + 24f) % 24f
    var prev = WIB_SKY_KEYFRAMES.first()
    var next = WIB_SKY_KEYFRAMES.last()
    for (i in 0 until WIB_SKY_KEYFRAMES.size - 1) {
        val a = WIB_SKY_KEYFRAMES[i]
        val b = WIB_SKY_KEYFRAMES[i + 1]
        if (h >= a.hour && h <= b.hour) {
            prev = a
            next = b
            break
        }
    }
    val span = (next.hour - prev.hour).coerceAtLeast(0.001f)
    val t = ((h - prev.hour) / span).coerceIn(0f, 1f)
    // Smoothstep easing for natural twilight transitions
    val s = t * t * (3f - 2f * t)
    return listOf(
        lerp(prev.zenith, next.zenith, s),
        lerp(prev.upper, next.upper, s),
        lerp(prev.lower, next.lower, s),
        lerp(prev.horizon, next.horizon, s),
    )
}

private fun wrapParallax(norm: Float): Float {
    val r = (norm % 1.38f + 1.38f) % 1.38f
    return r - 0.19f
}

/**
 * Realistic 3D-parallax atmospheric sky dome synchronized continuously to exact Jakarta WIB hour
 * (0.0..24.0f), WeatherMode, and cameraYawDeg rotation.
 */
fun DrawScope.drawSkyBackdrop(
    phase: ResolvedPhase,
    weather: WeatherMode,
    hourFloat: Float,
    timeSec: Float,
    cameraYawDeg: Float = 0f,
) {
    val w = size.width
    val h = size.height
    val wibH = ((hourFloat % 24f) + 24f) % 24f
    val isDark = wibH < 5.3f || wibH >= 18.7f || phase.isDark
    val isTwilight = wibH in 5.0f..6.8f || wibH in 16.5f..19.2f
    val isStorm = weather == WeatherMode.BADAI
    val isRain = weather == WeatherMode.HUJAN || isStorm
    val isFog = weather == WeatherMode.BERKABUT

    // Normalized yaw offset for subtle 3D parallax dome shifting as the user orbits 360°
    val yawNorm = (cameraYawDeg / 360f)

    // 1. Continuous hour-by-hour tropical Jakarta sky gradient
    val baseStops = interpolateSkyStops(wibH)
    val stormTint = if (isDark) Color(0xFF0A0F1D) else Color(0xFF3E4C5E)
    val fogTint = if (isDark) Color(0xFF232F44) else Color(0xFFD9E2EC)
    val gradedStops = baseStops.map { c ->
        when {
            isStorm -> c.mixWith(stormTint, 0.56f)
            isRain -> c.mixWith(Color(0xFF5B6B7F), if (isDark) 0.34f else 0.44f)
            isFog -> c.mixWith(fogTint, 0.52f)
            weather == WeatherMode.BERAWAN -> c.mixWith(if (isDark) Color(0xFF1E293B) else Color(0xFFC5D2E0), 0.14f)
            else -> c
        }
    }
    drawRect(brush = Brush.verticalGradient(colors = gradedStops, startY = 0f, endY = h))

    // Subtle Rayleigh horizon haze band
    val horizonY = h * 0.58f
    val horizonGlowCol = when {
        isStorm -> Color(0xFF475569).copy(alpha = 0.18f)
        isDark -> Color(0xFF3B5A9A).copy(alpha = 0.18f)
        isTwilight -> Color(0xFFFFB27A).copy(alpha = 0.34f)
        else -> Color(0xFFFFFFFF).copy(alpha = 0.28f)
    }
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, horizonGlowCol, Color.Transparent),
            startY = horizonY - h * 0.22f,
            endY = horizonY + h * 0.14f,
        ),
    )

    // Dramatic lightning flash illumination during thunderstorms
    val lightningCycle = timeSec % 6.8f
    val flashStrength = if (isStorm && lightningCycle in 0.12f..0.44f) {
        val t = (lightningCycle - 0.12f) / 0.32f
        val pulse = if (t < 0.35f) 1f - t * 1.4f else if (t in 0.48f..0.72f) 0.65f else 0f
        pulse.coerceIn(0f, 1f)
    } else 0f
    if (flashStrength > 0.02f) {
        drawRect(color = Color(0xFFE0F2FE).copy(alpha = flashStrength * 0.25f))
    }

    // 2. Stars & Crescent Moon with Earthshine (visible at night and fading softly through twilight)
    val nightAlpha = when {
        wibH in 5.2f..6.5f -> (1f - (wibH - 5.2f) / 1.3f).coerceIn(0f, 1f)
        wibH in 17.6f..19.1f -> ((wibH - 17.6f) / 1.5f).coerceIn(0f, 1f)
        wibH >= 19.1f || wibH <= 5.2f -> 1f
        else -> 0f
    }
    if (nightAlpha > 0.04f) {
        val weatherVis = when {
            isStorm -> 0.14f
            isRain -> 0.28f
            isFog -> 0.24f
            weather == WeatherMode.BERAWAN -> 0.56f
            else -> 1.0f
        }
        val starVis = nightAlpha * weatherVis

        // Parallax Milky Way stardust band
        val mwShift = ((yawNorm * -0.45f) % 1f) * w * 0.4f
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, Color(0x1AC7D2FE), Color(0x28E0E7FF), Color.Transparent),
                start = Offset(w * 0.06f + mwShift, h * 0.04f),
                end = Offset(w * 0.90f + mwShift, h * 0.42f),
            ),
            start = Offset(w * 0.06f + mwShift, h * 0.04f),
            end = Offset(w * 0.90f + mwShift, h * 0.42f),
            strokeWidth = h * 0.22f,
            cap = StrokeCap.Round,
        )

        // Two-depth twinkling starfield with camera-yaw parallax
        for (si in 0..72) {
            val depth = if (si % 3 == 0) 0.30f else 0.16f
            val sx = wrapParallax(skyHash(si * 17 + 3) - yawNorm * depth * 1.4f) * w
            val sy = skyHash(si * 31 + 7) * h * 0.56f
            val twinkle = (sin((timeSec * (1.0f + (si % 6) * 0.32f) + si * 2.1f).toDouble()) * 0.5 + 0.5).toFloat()
            val starA = (0.25f + twinkle * 0.75f) * starVis
            val rad = 0.8f + skyHash(si * 13) * (if (si % 11 == 0) 2.5f else 1.5f)
            val tint = if (si % 5 == 0) Color(0xFFBFDBFE) else if (si % 7 == 0) Color(0xFFFEF3C7) else Color(0xFFEEF2FF)
            drawCircle(tint.copy(alpha = starA), radius = rad, center = Offset(sx, sy))
        }

        // Occasional subtle shooting star on clear deep nights
        if (weather == WeatherMode.CERAH && nightAlpha > 0.75f) {
            val meteorCycle = timeSec % 9.5f
            if (meteorCycle < 0.75f) {
                val mp = meteorCycle / 0.75f
                val mx = w * (0.22f + mp * 0.42f)
                val my = h * (0.09f + mp * 0.18f)
                val ma = sin(mp * PI).toFloat() * 0.78f
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, Color.White.copy(alpha = ma)),
                        start = Offset(mx - 62f, my - 26f),
                        end = Offset(mx, my),
                    ),
                    start = Offset(mx - 62f, my - 26f),
                    end = Offset(mx, my),
                    strokeWidth = 2.0f,
                    cap = StrokeCap.Round,
                )
            }
        }

        // Realistic crescent moon traveling smoothly along night arc
        val nightProgress = if (wibH >= 18.0f) (wibH - 18.0f) / 11.5f else (wibH + 6.0f) / 11.5f
        val moonProg = nightProgress.coerceIn(0f, 1f)
        val moonX = w * (0.14f + moonProg * 0.72f) - (sin(yawNorm * 2 * PI).toFloat() * w * 0.08f)
        val moonY = h * (0.31f - sin(moonProg * PI).toFloat() * 0.19f)
        val moonCenter = Offset(moonX, moonY)
        val moonR = (size.minDimension * 0.050f).coerceIn(19f, 38f)

        // Outer moon atmospheric corona
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0x88DBEAFE).copy(alpha = 0.46f * starVis + 0.10f * nightAlpha),
                    Color(0x28818CF8).copy(alpha = 0.24f * starVis + 0.05f * nightAlpha),
                    Color.Transparent,
                ),
                center = moonCenter,
                radius = moonR * 4.8f,
            ),
            radius = moonR * 4.8f,
            center = moonCenter,
        )
        // Lit lunar disc
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFFFFF), Color(0xFFE2E8F0)),
                center = Offset(moonCenter.x - moonR * 0.22f, moonCenter.y - moonR * 0.22f),
                radius = moonR * 1.15f,
            ),
            radius = moonR,
            center = moonCenter,
            alpha = nightAlpha * (0.45f + 0.55f * weatherVis),
        )
        // Subtle crater maria
        drawCircle(Color(0xFFB6C2D4).copy(alpha = 0.30f * starVis), radius = moonR * 0.24f, center = Offset(moonCenter.x - moonR * 0.28f, moonCenter.y - moonR * 0.10f))
        drawCircle(Color(0xFFB6C2D4).copy(alpha = 0.24f * starVis), radius = moonR * 0.18f, center = Offset(moonCenter.x + moonR * 0.18f, moonCenter.y + moonR * 0.25f))
        // Earthshine crescent shadow mask
        val shadowOffset = Offset(moonCenter.x + moonR * 0.36f, moonCenter.y - moonR * 0.18f)
        drawCircle(
            color = gradedStops.first().mixWith(Color(0xFF1E2B4E), 0.38f).copy(alpha = 0.88f * nightAlpha),
            radius = moonR * 0.90f,
            center = shadowOffset,
        )
    }

    // 3. Daylight Sun 3D Arc + Atmospheric Optical Flare & Crepuscular Rays
    val dayAlpha = when {
        wibH in 5.2f..6.4f -> ((wibH - 5.2f) / 1.2f).coerceIn(0f, 1f)
        wibH in 17.5f..18.8f -> (1f - (wibH - 17.5f) / 1.3f).coerceIn(0f, 1f)
        wibH in 6.4f..17.5f -> 1f
        else -> 0f
    }
    if (dayAlpha > 0.04f) {
        val sunProgress = ((wibH - 5.5f) / 13.0f).coerceIn(0f, 1f)
        val sunX = w * (0.14f + sunProgress * 0.72f) - (sin(yawNorm * 2 * PI).toFloat() * w * 0.08f)
        val arcDrop = sin(sunProgress * PI).toFloat()
        val sunY = h * (0.37f - arcDrop * 0.26f)
        val sunCenter = Offset(sunX, sunY)
        val sunVis = dayAlpha * when {
            isStorm -> 0.10f
            isRain -> 0.24f
            isFog -> 0.44f
            weather == WeatherMode.BERAWAN -> 0.74f
            else -> 1.0f
        }
        val sunHaloColor = when {
            wibH < 7.2f -> Color(0xFFFFD8A8)
            wibH > 16.5f -> Color(0xFFFFA96B)
            else -> Color(0xFFFFF8D6)
        }
        // Wide Rayleigh solar scattering dome
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFFEF5).copy(alpha = 0.88f * sunVis),
                    sunHaloColor.copy(alpha = 0.48f * sunVis),
                    sunHaloColor.copy(alpha = 0.14f * sunVis),
                    Color.Transparent,
                ),
                center = sunCenter,
                radius = size.minDimension * 0.48f,
            ),
            radius = size.minDimension * 0.48f,
            center = sunCenter,
        )

        if (!isRain) {
            val coreR = (size.minDimension * 0.042f).coerceIn(16f, 32f)
            // Crisp sun core
            drawCircle(
                color = Color(0xFFFFFFF7).copy(alpha = 0.96f * sunVis),
                radius = coreR,
                center = sunCenter,
            )
            // Soft optical concentric lens halo ring
            drawCircle(
                color = sunHaloColor.copy(alpha = 0.22f * sunVis),
                radius = coreR * 2.8f,
                center = sunCenter,
                style = Stroke(width = 3.2f),
            )
            // Crepuscular volumetric shafts fanning downward
            if (weather == WeatherMode.CERAH || weather == WeatherMode.BERAWAN) {
                val beamAlpha = if (weather == WeatherMode.CERAH) 0.14f else 0.07f
                for (ri in 0..4) {
                    val spread = (ri - 2.0f) * w * 0.15f
                    val sway = sin(timeSec * 0.22f + ri).toFloat() * 14f
                    val endX = sunX + spread + sway
                    val beamPath = Path().apply {
                        moveTo(sunX - coreR * 0.45f, sunY)
                        lineTo(sunX + coreR * 0.45f, sunY)
                        lineTo(endX + w * 0.085f, h * 0.78f)
                        lineTo(endX - w * 0.065f, h * 0.78f)
                        close()
                    }
                    drawPath(
                        beamPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(sunHaloColor.copy(alpha = beamAlpha * sunVis), Color.Transparent),
                            startY = sunY,
                            endY = h * 0.78f,
                        ),
                    )
                }
            }
        }
    }

    // 4. Three-layer 3D parallax drifting volumetric clouds (wisps, cumulus, horizon bank)
    val baseCloudTop = when {
        isDark && isStorm -> Color(0xFF1D273A)
        isDark && isRain -> Color(0xFF28364C)
        isDark -> Color(0xFF2D3F5F)
        isStorm -> Color(0xFF4D5D73)
        isRain -> Color(0xFF7B8CA1)
        wibH in 5.2f..7.0f -> Color(0xFFFFEFE3)
        wibH in 16.5f..18.7f -> Color(0xFFFFCFA8)
        else -> Color(0xFFFFFFFF)
    }
    val baseCloudShade = when {
        isDark -> Color(0xFF10192D)
        isStorm -> Color(0xFF283447)
        isRain -> Color(0xFF475569)
        wibH in 5.2f..7.0f -> Color(0xFFD6A8B8)
        wibH in 16.5f..18.7f -> Color(0xFFB8748D)
        else -> Color(0xFFBDD0E3)
    }
    val cloudCount = when (weather) {
        WeatherMode.CERAH -> 7
        WeatherMode.BERAWAN -> 11
        WeatherMode.HUJAN, WeatherMode.BADAI -> 14
        WeatherMode.BERKABUT -> 10
    }
    val cloudAlphaBase = when {
        isStorm -> 0.90f
        isRain -> 0.84f
        isFog -> 0.68f
        weather == WeatherMode.BERAWAN -> 0.86f
        else -> 0.76f
    }

    // Layer A: High wispy cirrus streaks (slower parallax)
    for (wi in 0..3) {
        val wx = wrapParallax(skyHash(wi * 41 + 9) + timeSec * 0.006f - yawNorm * 0.28f) * w
        val wy = h * (0.07f + wi * 0.036f)
        val wrx = w * 0.14f
        val wry = h * 0.015f
        drawOval(
            color = baseCloudTop.copy(alpha = if (isDark) 0.14f else 0.34f),
            topLeft = Offset(wx - wrx, wy - wry),
            size = Size(wrx * 2f, wry * 2f),
        )
    }

    // Layer B: Mid/Near volumetric cumulus puffs with sunlit rim & shaded underside
    for (ci in 0 until cloudCount) {
        val isNear = ci % 3 == 0
        val parallaxFactor = if (isNear) 0.62f else 0.38f
        val speed = (if (isNear) 0.015f else 0.009f) + (ci % 4) * 0.003f + (if (isStorm) 0.018f else 0f)
        val cx = wrapParallax(skyHash(ci * 23 + 11) + timeSec * speed - yawNorm * parallaxFactor) * w
        val cy = h * (0.11f + skyHash(ci * 19 + 5) * (if (isRain) 0.30f else 0.23f))
        val cScale = (if (isNear) 1.08f else 0.78f) * (0.78f + skyHash(ci * 37) * 0.56f) * (if (isRain) 1.32f else 1.0f)
        val rx = size.minDimension * 0.098f * cScale
        val ry = rx * 0.37f
        val ca = cloudAlphaBase * (if (isNear) 1f else 0.78f)

        // Flat shaded base cloud shadow
        drawOval(
            color = baseCloudShade.copy(alpha = ca * 0.88f),
            topLeft = Offset(cx - rx, cy - ry * 0.32f),
            size = Size(rx * 2f, ry * 1.32f),
        )
        // Rounded volumetric lobes
        drawCircle(baseCloudTop.copy(alpha = ca), radius = ry * 1.15f, center = Offset(cx - rx * 0.44f, cy - ry * 0.34f))
        drawCircle(baseCloudTop.copy(alpha = ca), radius = ry * 1.52f, center = Offset(cx + rx * 0.02f, cy - ry * 0.66f))
        drawCircle(baseCloudTop.copy(alpha = ca), radius = ry * 1.08f, center = Offset(cx + rx * 0.48f, cy - ry * 0.26f))
        // Crisp sunlit upper specular edge
        if (!isRain) {
            drawCircle(
                color = Color.White.copy(alpha = if (isDark) 0.09f else if (isTwilight) 0.38f else 0.48f),
                radius = ry * 0.92f,
                center = Offset(cx - rx * 0.08f, cy - ry * 0.88f),
            )
        }
    }

    // 5. Soaring birds across clear/partly cloudy daytime sky
    if (!isDark && !isRain) {
        for (bi in 0..3) {
            val bx = wrapParallax(bi * 0.31f + timeSec * (0.020f + bi * 0.004f) - yawNorm * 0.55f) * w
            val by = h * (0.16f + (bi % 3) * 0.048f) + sin(timeSec * 2.2f + bi).toFloat() * 5f
            val flap = sin(timeSec * 7.5f + bi * 1.8f).toFloat() * 4.2f
            val birdCol = Color(0xFF1E293B).copy(alpha = 0.50f)
            val birdPath = Path().apply {
                moveTo(bx - 8f, by - flap)
                quadraticTo(bx - 3f, by - 4f, bx, by)
                quadraticTo(bx + 3f, by - 4f, bx + 8f, by - flap)
            }
            drawPath(birdPath, color = birdCol, style = Stroke(width = 1.6f, cap = StrokeCap.Round))
        }
    }

    // 6. Distant 3D-parallax layered mountain ridge, subtle Jakarta city skyline & rolling park hills
    val farShift = -((yawNorm * 24f) % w)
    val farHillCol = baseStops[2].mixWith(
        if (isDark) Color(0xFF121C35) else if (isTwilight) Color(0xFF7B5C80) else Color(0xFF7CA7CF),
        0.58f,
    ).mixWith(if (isRain) Color(0xFF3E4C5E) else if (isFog) fogTint else Color.Transparent, if (isRain || isFog) 0.44f else 0f)

    val farHills = Path().apply {
        moveTo(-w, h)
        for (k in -1..2) {
            val ox = k * w + farShift
            lineTo(ox, horizonY - h * 0.05f)
            cubicTo(ox + w * 0.16f, horizonY - h * 0.14f, ox + w * 0.30f, horizonY - h * 0.02f, ox + w * 0.48f, horizonY - h * 0.10f)
            cubicTo(ox + w * 0.66f, horizonY - h * 0.17f, ox + w * 0.82f, horizonY - h * 0.06f, ox + w, horizonY - h * 0.05f)
        }
        lineTo(w * 2f, h)
        close()
    }
    drawPath(farHills, color = farHillCol.copy(alpha = 0.62f))

    // Subtle distant city skyline silhouette with warm glowing windows at night/dusk
    val cityShift = sin(yawNorm * 2 * PI).toFloat() * (-w * 0.09f)
    val skylineCol = if (isDark) Color(0xFF0E182D) else if (isTwilight) Color(0xFF534565) else Color(0xFF8AA8C7)
    val bldCount = 26
    val slotW = w / (bldCount - 4).toFloat()
    for (bi in -2..bldCount + 1) {
        val bx = bi * slotW + cityShift
        val bh = h * (0.045f + skyHash(bi * 13 + 7) * 0.115f)
        val bw = slotW * (0.68f + skyHash(bi * 17) * 0.38f)
        val by = horizonY + h * 0.02f - bh
        drawRect(
            color = skylineCol.copy(alpha = if (isDark) 0.72f else 0.32f),
            topLeft = Offset(bx, by),
            size = Size(bw, bh + h * 0.08f),
        )
        // Warm distant office window dots at night/twilight
        if (nightAlpha > 0.35f && bi % 2 == 0) {
            for (wy in 0..3) {
                if (skyHash(bi * 29 + wy * 11) > 0.42f) {
                    drawRect(
                        color = Color(0xFFFDE68A).copy(alpha = 0.42f * nightAlpha),
                        topLeft = Offset(bx + bw * 0.22f, by + 6f + wy * 8f),
                        size = Size(2.5f, 2.5f),
                    )
                }
            }
        }
    }

    // Mid-distance lush hazy hills framing the isometric campus park
    val midShift = -((yawNorm * 48f) % w)
    val midHillCol = when {
        isDark -> Color(0xFF0F2032)
        isTwilight -> Color(0xFF544B63)
        else -> Color(0xFF66A078)
    }.mixWith(if (isRain) Color(0xFF334155) else if (isFog) fogTint else Color.Transparent, if (isRain || isFog) 0.48f else 0f)

    val midHills = Path().apply {
        moveTo(-w, h)
        for (k in -1..2) {
            val ox = k * w + midShift
            lineTo(ox, horizonY + h * 0.04f)
            cubicTo(ox + w * 0.22f, horizonY - h * 0.04f, ox + w * 0.38f, horizonY + h * 0.06f, ox + w * 0.56f, horizonY - h * 0.01f)
            cubicTo(ox + w * 0.76f, horizonY - h * 0.06f, ox + w * 0.90f, horizonY + h * 0.03f, ox + w, horizonY + h * 0.04f)
        }
        lineTo(w * 2f, h)
        close()
    }
    drawPath(midHills, color = midHillCol.copy(alpha = 0.56f))

    // Valley ground wash blending horizon smoothly into the isometric campus grounds
    val groundWash = when {
        isDark -> Color(0xFF0A1426)
        isTwilight -> Color(0xFF8C7A72)
        wibH < 9f -> Color(0xFFCDE0C2)
        else -> Color(0xFFBEDBB8)
    }.mixWith(if (isFog) fogTint else Color.Transparent, if (isFog) 0.46f else 0f)
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, groundWash.copy(alpha = 0.72f)),
            startY = horizonY,
            endY = h,
        ),
    )

    // Forked lightning bolt high in storm sky behind building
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
 * parallax falling rain streaks, drifting mist bands, or sunlit floating pollen motes.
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
