package com.example.ui.office

import android.graphics.Paint as NativePaint
import android.graphics.LinearGradient as NativeLinearGradient
import android.graphics.RadialGradient as NativeRadialGradient
import android.graphics.Shader as NativeShader
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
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

internal fun DrawScope.drawDitheredLinearRect(
    colors: List<Color>,
    positions: FloatArray? = null,
    startY: Float,
    endY: Float,
    top: Float = 0f,
    bottom: Float = size.height,
) {
    val w = size.width
    val safeEndY = if (abs(endY - startY) < 1f) startY + 1f else endY
    val intColors = IntArray(colors.size) { colors[it].toArgb() }
    val paint = NativePaint(NativePaint.ANTI_ALIAS_FLAG or NativePaint.DITHER_FLAG).apply {
        isDither = true
        shader = NativeLinearGradient(
            0f, startY, 0f, safeEndY,
            intColors, positions,
            NativeShader.TileMode.CLAMP,
        )
    }
    drawIntoCanvas { canvas ->
        canvas.nativeCanvas.drawRect(0f, top, w, bottom, paint)
    }
}

internal fun DrawScope.drawDitheredRadialOval(
    center: Offset,
    rx: Float,
    ry: Float,
    colors: List<Color>,
    positions: FloatArray? = null,
) {
    if (rx <= 1f || ry <= 1f) return
    val intColors = IntArray(colors.size) { colors[it].toArgb() }
    val paint = NativePaint(NativePaint.ANTI_ALIAS_FLAG or NativePaint.DITHER_FLAG).apply {
        isDither = true
        shader = NativeRadialGradient(
            0f, 0f, 1f,
            intColors, positions,
            NativeShader.TileMode.CLAMP,
        )
    }
    drawIntoCanvas { canvas ->
        val nc = canvas.nativeCanvas
        nc.save()
        nc.translate(center.x, center.y)
        nc.scale(rx, ry)
        nc.drawCircle(0f, 0f, 1f, paint)
        nc.restore()
    }
}

internal fun DrawScope.drawDitheredRadialRect(
    center: Offset,
    radius: Float,
    colors: List<Color>,
    positions: FloatArray? = null,
) {
    if (radius <= 1f) return
    val intColors = IntArray(colors.size) { colors[it].toArgb() }
    val paint = NativePaint(NativePaint.ANTI_ALIAS_FLAG or NativePaint.DITHER_FLAG).apply {
        isDither = true
        shader = NativeRadialGradient(
            center.x, center.y, radius,
            intColors, positions,
            NativeShader.TileMode.CLAMP,
        )
    }
    drawIntoCanvas { canvas ->
        canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint)
    }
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
 * Returns instantaneous realistic lightning flash intensity (0..1) with natural double-flicker bursts
 * and irregular intervals across thunderstorms.
 */
fun stormLightningFlash(weather: WeatherMode, timeSec: Float): Float {
    if (weather != WeatherMode.BADAI) return 0f
    val period = 5.4f
    val epoch = (timeSec / period).toInt()
    val local = timeSec - epoch * period
    val jitterDelay = 0.35f + skyHash(epoch * 37 + 13) * 1.45f
    val t = local - jitterDelay
    if (t !in 0f..0.52f) return 0f
    return when {
        t < 0.09f -> (t / 0.09f) * 1.0f
        t < 0.17f -> 1.0f - ((t - 0.09f) / 0.08f) * 0.72f
        t < 0.26f -> 0.28f + ((t - 0.17f) / 0.09f) * 0.56f
        t < 0.38f -> 0.84f * (1f - (t - 0.26f) / 0.12f)
        t < 0.45f -> 0.34f * sin(((t - 0.38f) / 0.07f) * PI).toFloat()
        else -> 0f
    }.coerceIn(0f, 1f)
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
    stormFlash: Float = stormLightningFlash(weather, timeSec),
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
    drawDitheredLinearRect(colors = gradedStops, startY = 0f, endY = h)

    // Subtle Rayleigh horizon haze band positioned high enough so even zoomed-out views stay firmly grounded on earth
    val horizonY = h * 0.28f
    val horizonGlowCol = when {
        isStorm -> Color(0xFF64748B).copy(alpha = 0.22f)
        isDark -> Color(0xFF3B5A9A).copy(alpha = 0.20f)
        isTwilight -> Color(0xFFFFB27A).copy(alpha = 0.40f)
        else -> Color(0xFFFFFFFF).copy(alpha = 0.34f)
    }
    drawDitheredLinearRect(
        colors = listOf(Color.Transparent, horizonGlowCol, Color.Transparent),
        startY = horizonY - h * 0.16f,
        endY = horizonY + h * 0.14f,
        top = (horizonY - h * 0.16f).coerceAtLeast(0f),
        bottom = horizonY + h * 0.14f,
    )

    // Dramatic cloud-scattered lightning sky flash during thunderstorms
    val flashStrength = stormFlash.coerceIn(0f, 1f)
    if (flashStrength > 0.02f) {
        drawDitheredLinearRect(
            colors = listOf(
                Color(0xFFE0F2FE).copy(alpha = flashStrength * 0.32f),
                Color(0xFFBAE6FD).copy(alpha = flashStrength * 0.20f),
                Color.Transparent,
            ),
            startY = 0f,
            endY = h * 0.82f,
            top = 0f,
            bottom = h * 0.82f,
        )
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

    // 4. Multi-layered realistic volumetric feathered clouds (cirrus wisps, cumulonimbus/cumulus puffs, horizon mist)
    val baseCloudTop = when {
        isDark && isStorm -> Color(0xFF202C42)
        isDark && isRain -> Color(0xFF2A3950)
        isDark -> Color(0xFF33476A)
        isStorm -> Color(0xFF47576E)
        isRain -> Color(0xFF7789A1)
        wibH in 5.2f..7.0f -> Color(0xFFFFEFE3)
        wibH in 16.5f..18.7f -> Color(0xFFFFD0AA)
        else -> Color(0xFFFFFFFF)
    }.mixWith(Color(0xFFD8F3FF), flashStrength * 0.38f)

    val baseCloudShade = when {
        isDark -> Color(0xFF10192D)
        isStorm -> Color(0xFF243146)
        isRain -> Color(0xFF46556B)
        wibH in 5.2f..7.0f -> Color(0xFFCDA2B6)
        wibH in 16.5f..18.7f -> Color(0xFFA96B88)
        else -> Color(0xFFB5CAE0)
    }.mixWith(Color(0xFF7DD3FC), flashStrength * 0.22f)

    val cloudRim = when {
        isDark -> Color(0xFF93C5FD).copy(alpha = 0.22f)
        isStorm -> Color(0xFFCBD5E1).copy(alpha = 0.30f)
        isTwilight -> Color(0xFFFFE4B8).copy(alpha = 0.72f)
        else -> Color(0xFFFFFFFF).copy(alpha = 0.85f)
    }

    val cloudCount = when (weather) {
        WeatherMode.CERAH -> 6
        WeatherMode.BERAWAN -> 10
        WeatherMode.HUJAN, WeatherMode.BADAI -> 13
        WeatherMode.BERKABUT -> 9
    }
    val cloudAlphaBase = when {
        isStorm -> 0.88f
        isRain -> 0.82f
        isFog -> 0.65f
        weather == WeatherMode.BERAWAN -> 0.84f
        else -> 0.74f
    }

    // Layer A: Silky feathered high-altitude cirrus streaks
    for (wi in 0..4) {
        val wx = wrapParallax(skyHash(wi * 41 + 9) + timeSec * 0.0055f - yawNorm * 0.26f) * w
        val wy = h * (0.06f + wi * 0.032f)
        val wrx = w * (0.14f + skyHash(wi * 17) * 0.08f)
        val wry = h * 0.022f
        val cPos = Offset(wx, wy)
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    baseCloudTop.copy(alpha = (if (isDark) 0.16f else 0.38f) * (1f - wi * 0.10f)),
                    baseCloudTop.copy(alpha = if (isDark) 0.05f else 0.14f),
                    Color.Transparent,
                ),
                center = cPos,
                radius = wrx,
            ),
            topLeft = Offset(wx - wrx, wy - wry),
            size = Size(wrx * 2f, wry * 2f),
        )
    }

    // Layer B: Soft volumetric cumulus banks built from feathered radial-gradient puffs (zero cartoon circles!)
    fun drawSoftPuff(center: Offset, rad: Float, color: Color, alpha: Float) {
        if (alpha <= 0.01f || rad <= 1f) return
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    color.copy(alpha = alpha),
                    color.copy(alpha = alpha * 0.68f),
                    color.copy(alpha = alpha * 0.20f),
                    Color.Transparent,
                ),
                center = center,
                radius = rad,
            ),
            radius = rad,
            center = center,
        )
    }

    val lightningStrikeSeed = (timeSec / 5.4f).toInt()
    val strikeAnchorX = w * (0.26f + skyHash(lightningStrikeSeed * 41) * 0.48f)

    for (ci in 0 until cloudCount) {
        val isNear = ci % 3 == 0
        val parallaxFactor = if (isNear) 0.62f else 0.36f
        val speed = (if (isNear) 0.013f else 0.008f) + (ci % 4) * 0.0025f + (if (isStorm) 0.016f else 0f)
        val cx = wrapParallax(skyHash(ci * 23 + 11) + timeSec * speed - yawNorm * parallaxFactor) * w
        val cy = h * (0.10f + skyHash(ci * 19 + 5) * (if (isRain) 0.28f else 0.21f))
        val cScale = (if (isNear) 1.15f else 0.82f) * (0.80f + skyHash(ci * 37) * 0.55f) * (if (isRain) 1.38f else 1.0f)
        val rx = size.minDimension * 0.115f * cScale
        val ry = rx * 0.44f
        val ca = cloudAlphaBase * (if (isNear) 0.96f else 0.72f)

        // Cool flat atmospheric shadow base (multi-puff feathered underbelly)
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    baseCloudShade.copy(alpha = ca * 0.86f),
                    baseCloudShade.copy(alpha = ca * 0.45f),
                    Color.Transparent,
                ),
                center = Offset(cx, cy + ry * 0.12f),
                radius = rx * 1.15f,
            ),
            topLeft = Offset(cx - rx * 1.18f, cy - ry * 0.42f),
            size = Size(rx * 2.36f, ry * 1.56f),
        )

        // Layered cumulus billowing puffs (back-to-front vertical volume)
        drawSoftPuff(Offset(cx - rx * 0.58f, cy - ry * 0.08f), ry * 1.25f, baseCloudShade.mixWith(baseCloudTop, 0.52f), ca * 0.85f)
        drawSoftPuff(Offset(cx + rx * 0.56f, cy - ry * 0.04f), ry * 1.18f, baseCloudShade.mixWith(baseCloudTop, 0.48f), ca * 0.85f)
        drawSoftPuff(Offset(cx - rx * 0.30f, cy - ry * 0.44f), ry * 1.48f, baseCloudTop, ca * 0.92f)
        drawSoftPuff(Offset(cx + rx * 0.24f, cy - ry * 0.38f), ry * 1.38f, baseCloudTop, ca * 0.90f)
        drawSoftPuff(Offset(cx - rx * 0.02f, cy - ry * 0.76f), ry * 1.62f, baseCloudTop, ca)

        // Sunlit warm/bright upper silver lining along cloud ridge
        if (!isRain) {
            drawSoftPuff(
                center = Offset(cx - rx * 0.06f, cy - ry * 0.96f),
                rad = ry * 1.12f,
                color = cloudRim,
                alpha = if (isDark) 0.16f else if (isTwilight) 0.52f else 0.62f,
            )
        }

        // Inner sheet-lightning scatter glowing INSIDE clouds nearest the strike!
        if (isStorm && flashStrength > 0.08f) {
            val distNorm = (1f - abs(cx - strikeAnchorX) / (w * 0.42f)).coerceIn(0.15f, 1f)
            drawSoftPuff(
                center = Offset(cx, cy - ry * 0.20f),
                rad = rx * 0.95f,
                color = Color(0xFFE0F2FE),
                alpha = flashStrength * 0.68f * distNorm,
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

    // Solid grounded earth & lush park meadow filling from horizon downward with subtle contour depth bands
    val groundNearHorizon = when {
        isDark -> Color(0xFF162721)
        isTwilight -> Color(0xFF5A7155)
        isStorm -> Color(0xFF39523E)
        isRain -> Color(0xFF48664C)
        wibH < 9f -> Color(0xFF729E66)
        else -> Color(0xFF66945B)
    }.mixWith(if (isFog) fogTint else Color.Transparent, if (isFog) 0.48f else 0f)
    val groundMid = when {
        isDark -> Color(0xFF11201A)
        isTwilight -> Color(0xFF455940)
        isStorm -> Color(0xFF2D4131)
        isRain -> Color(0xFF3A543E)
        else -> Color(0xFF528048)
    }.mixWith(if (isFog) fogTint else Color.Transparent, if (isFog) 0.42f else 0f)
    val groundForeground = when {
        isDark -> Color(0xFF0C1613)
        isTwilight -> Color(0xFF344531)
        isStorm -> Color(0xFF233326)
        isRain -> Color(0xFF2E4432)
        else -> Color(0xFF406939)
    }.mixWith(if (isFog) fogTint else Color.Transparent, if (isFog) 0.36f else 0f)
    // Softly feathered grounded earth & lush park meadow (NO sharp horizontal line across the horizon!)
    drawDitheredLinearRect(
        colors = listOf(
            groundNearHorizon.copy(alpha = 0f),
            groundNearHorizon.copy(alpha = 0.72f),
            groundNearHorizon,
            groundMid,
            groundForeground,
        ),
        positions = floatArrayOf(0f, 0.06f, 0.14f, 0.54f, 1f),
        startY = horizonY - h * 0.03f,
        endY = h,
        top = (horizonY - h * 0.03f).coerceAtLeast(0f),
        bottom = h,
    )

    // Subtle rolling meadow contour swells with dithering (zero flat bands!)
    val contourTint = if (isDark) Color(0xFF1F3B2F) else if (isTwilight) Color(0xFF6C7D5A) else Color(0xFF7DB06A)
    for (ci in 0..2) {
        val cy = horizonY + h * (0.14f + ci * 0.22f)
        val cx = w * (0.20f + ci * 0.30f) + sin(yawNorm * 2 * PI + ci).toFloat() * w * 0.06f
        val rw = w * (0.62f - ci * 0.08f)
        val rh = h * (0.18f + ci * 0.04f)
        drawDitheredRadialOval(
            center = Offset(cx, cy),
            rx = rw,
            ry = rh,
            colors = listOf(contourTint.copy(alpha = if (isDark) 0.11f else 0.13f), Color.Transparent),
        )
    }

    // Multi-layered soft horizon mist & drifting thin fog ribbons
    val seamMistCol = when {
        isStorm -> Color(0xFF94A3B8).copy(alpha = 0.24f + flashStrength * 0.16f)
        isDark -> Color(0xFF334155).copy(alpha = 0.24f)
        isTwilight -> Color(0xFFFDBA74).copy(alpha = 0.26f)
        isFog -> Color(0xFFF1F5F9).copy(alpha = 0.46f)
        else -> Color(0xFFE6F2EC).copy(alpha = 0.36f)
    }
    drawDitheredLinearRect(
        colors = listOf(Color.Transparent, seamMistCol, Color.Transparent),
        startY = horizonY - h * 0.09f,
        endY = horizonY + h * 0.16f,
        top = (horizonY - h * 0.09f).coerceAtLeast(0f),
        bottom = horizonY + h * 0.16f,
    )

    // Drifting thin atmospheric fog bands tucked behind the office along the park horizon
    val horizonFogBase = when {
        isStorm -> Color(0xFFCBD5E1)
        isDark -> Color(0xFF64748B)
        isTwilight -> Color(0xFFFFE4C4)
        else -> Color(0xFFF1F5F9)
    }
    for (fi in 0..2) {
        val drift = sin((timeSec * (0.14f + fi * 0.05f) + fi * 2.1f).toDouble()).toFloat() * w * 0.10f
        val fy = horizonY + h * (0.02f + fi * 0.045f)
        val fx = w * (0.22f + fi * 0.28f) + drift
        val fw = w * (0.48f + fi * 0.06f)
        val fh = h * 0.085f
        val fa = if (isFog) 0.22f else if (isRain) 0.14f else if (isDark) 0.09f else 0.12f
        drawDitheredRadialOval(
            center = Offset(fx, fy),
            rx = fw,
            ry = fh,
            colors = listOf(horizonFogBase.copy(alpha = fa + flashStrength * 0.12f), Color.Transparent),
        )
    }

    // Realistic multi-forked jagged lightning bolt descending from storm cloud base
    if (isStorm && flashStrength > 0.22f) {
        val strikeEpoch = (timeSec / 5.4f).toInt()
        val lx = w * (0.26f + skyHash(strikeEpoch * 41) * 0.48f) - (sin(yawNorm * 2 * PI).toFloat() * w * 0.06f)
        val cloudOriginY = h * 0.14f

        // Bright ionised cloud-core discharge bloom
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFFFFF).copy(alpha = flashStrength * 0.85f),
                    Color(0xFF7DD3FC).copy(alpha = flashStrength * 0.42f),
                    Color.Transparent,
                ),
                center = Offset(lx, cloudOriginY),
                radius = size.minDimension * 0.22f,
            ),
            radius = size.minDimension * 0.22f,
            center = Offset(lx, cloudOriginY),
        )

        val mainPts = mutableListOf(Offset(lx, cloudOriginY))
        var curX = lx
        var curY = cloudOriginY
        val segments = 8
        for (si in 1..segments) {
            val jitter = (skyHash(strikeEpoch * 97 + si * 19) - 0.5f) * (w * 0.065f)
            curX += jitter
            curY += (h * 0.41f) / segments
            mainPts += Offset(curX, curY)
        }

        val mainBolt = Path().apply {
            moveTo(mainPts.first().x, mainPts.first().y)
            for (i in 1 until mainPts.size) lineTo(mainPts[i].x, mainPts[i].y)
        }

        // Outer electric plasma corona + crisp blazing white core
        drawPath(mainBolt, color = Color(0xFF38BDF8).copy(alpha = flashStrength * 0.34f), style = Stroke(width = 11.5f, cap = StrokeCap.Round))
        drawPath(mainBolt, color = Color(0xFFBAE6FD).copy(alpha = flashStrength * 0.65f), style = Stroke(width = 5.4f, cap = StrokeCap.Round))
        drawPath(mainBolt, color = Color.White.copy(alpha = flashStrength * 0.98f), style = Stroke(width = 2.3f, cap = StrokeCap.Round))

        // Forked secondary branches snapping diagonally off bends
        listOf(2 to -1f, 4 to 1f, 5 to -0.8f).forEachIndexed { bi, (nodeIdx, side) ->
            val anchor = mainPts.getOrNull(nodeIdx) ?: return@forEachIndexed
            val bx1 = anchor.x + side * w * (0.028f + skyHash(strikeEpoch * 53 + bi) * 0.025f)
            val by1 = anchor.y + h * 0.055f
            val bx2 = bx1 + side * w * 0.032f + (skyHash(strikeEpoch * 71 + bi) - 0.5f) * 18f
            val by2 = by1 + h * 0.072f
            val branch = Path().apply {
                moveTo(anchor.x, anchor.y)
                lineTo(bx1, by1)
                lineTo(bx2, by2)
            }
            drawPath(branch, color = Color(0xFF7DD3FC).copy(alpha = flashStrength * 0.48f), style = Stroke(width = 3.2f, cap = StrokeCap.Round))
            drawPath(branch, color = Color.White.copy(alpha = flashStrength * 0.85f), style = Stroke(width = 1.25f, cap = StrokeCap.Round))
        }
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
    val isStorm = weather == WeatherMode.BADAI
    val flashStrength = stormLightningFlash(weather, timeSec)

    // Subtle universal thin atmospheric fog ("fog tipis") gliding gently low across the scene edges
    val ambientMistColor = when {
        isStorm -> Color(0xFFCBD5E1)
        isDark -> Color(0xFF94A3B8)
        phase == ResolvedPhase.PAGI -> Color(0xFFFFF7ED)
        phase == ResolvedPhase.SORE -> Color(0xFFFED7AA)
        else -> Color(0xFFF1F5F9)
    }
    val baseFogAlpha = when (weather) {
        WeatherMode.BERKABUT -> if (isDark) 0.22f else 0.34f
        WeatherMode.BADAI -> if (isDark) 0.14f else 0.18f
        WeatherMode.HUJAN -> if (isDark) 0.11f else 0.15f
        WeatherMode.BERAWAN -> if (isDark) 0.07f else 0.09f
        WeatherMode.CERAH -> if (isDark) 0.06f else 0.075f
    }
    val fogCount = if (weather == WeatherMode.BERKABUT) 4 else 3
    for (mi in 0 until fogCount) {
        val drift = sin((timeSec * (0.16f + mi * 0.06f) + mi * 1.9f).toDouble()).toFloat() * w * 0.10f
        val my = if (weather == WeatherMode.BERKABUT) h * (0.44f + mi * 0.14f) else h * (0.64f + mi * 0.13f)
        val rx = w * 0.48f
        val ry = h * (if (weather == WeatherMode.BERKABUT) 0.19f else 0.13f)
        drawDitheredRadialOval(
            center = Offset(w * (0.20f + mi * 0.28f) + drift, my),
            rx = rx,
            ry = ry,
            colors = listOf(
                ambientMistColor.copy(alpha = (baseFogAlpha + flashStrength * 0.10f).coerceAtMost(0.42f)),
                Color.Transparent,
            ),
        )
    }

    // Soft volumetric top-corner directional lighting bloom (warm sun / cool moon / lightning flash)
    val lightTint = when {
        flashStrength > 0.04f -> Color(0xFFE0F2FE).copy(alpha = flashStrength * 0.26f)
        phase == ResolvedPhase.PAGI -> Color(0xFFFFFBEB).copy(alpha = 0.18f)
        phase == ResolvedPhase.SORE -> Color(0xFFFDBA74).copy(alpha = 0.22f)
        isDark -> Color(0xFF60A5FA).copy(alpha = 0.09f)
        else -> Color(0xFFFFFBEB).copy(alpha = 0.11f)
    }
    drawDitheredRadialRect(
        center = Offset(if (phase == ResolvedPhase.PAGI) w * 0.12f else w * 0.86f, h * 0.06f),
        radius = size.maxDimension * 0.62f,
        colors = listOf(lightTint, Color.Transparent),
    )

    when (weather) {
        WeatherMode.HUJAN, WeatherMode.BADAI -> {
            val dropCount = if (isStorm) 138 else 90
            val speed = if (isStorm) 1.58f else 1.15f
            val slantX = if (isStorm) -0.22f else -0.11f
            val rainColor = if (isDark) Color(0xFFBAE6FD) else Color(0xFFE0F2FE)

            for (i in 0 until dropCount) {
                val depth = if (i % 3 == 0) 1.0f else 0.62f
                val progress = ((skyHash(i * 19 + 5) + timeSec * speed * depth) % 1.0f)
                val rx = ((skyHash(i * 37 + 13) + progress * slantX * 1.4f + 2f) % 1.15f - 0.05f) * w
                val ry = progress * (h + 60f) - 30f
                val len = (if (isStorm) 38f else 24f) * depth
                drawLine(
                    color = rainColor.copy(alpha = (if (isDark) 0.42f else 0.54f) * depth),
                    start = Offset(rx, ry),
                    end = Offset(rx + len * slantX, ry + len),
                    strokeWidth = if (depth > 0.8f) 1.6f else 1.0f,
                    cap = StrokeCap.Round,
                )
            }

            drawDitheredLinearRect(
                colors = listOf(Color.Transparent, if (isDark) Color(0x280F172A) else Color(0x1E94A3B8)),
                startY = h * 0.55f,
                endY = h,
                top = h * 0.55f,
                bottom = h,
            )
        }
        WeatherMode.CERAH -> {
            if (!isDark) {
                for (di in 0..20) {
                    val mx = ((skyHash(di * 41) + timeSec * 0.015f) % 1.0f) * w
                    val my = (skyHash(di * 29) * 0.85f + sin(timeSec * 0.7f + di).toFloat() * 0.025f) * h
                    val twinkle = (sin(timeSec * 1.8f + di * 2.1f).toFloat() * 0.5f + 0.5f)
                    drawCircle(
                        color = Color(0xFFFFFBEB).copy(alpha = 0.22f + twinkle * 0.34f),
                        radius = 1.6f + (di % 3) * 0.7f,
                        center = Offset(mx, my),
                    )
                }
            }
        }
        WeatherMode.BERKABUT, WeatherMode.BERAWAN -> Unit
    }

    // Ultra-subtle dithered cinematic edge vignette focusing attention cleanly on the office campus
    drawDitheredRadialRect(
        center = Offset(w * 0.5f, h * 0.52f),
        radius = size.maxDimension * 0.78f,
        colors = listOf(
            Color.Transparent,
            if (isDark) Color(0x36020617) else Color(0x160F172A),
        ),
        positions = floatArrayOf(0.56f, 1.0f),
    )
}
