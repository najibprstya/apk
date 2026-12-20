package com.example.ui.office

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.example.data.WeatherMode
import kotlin.math.sin

/**
 * Razor-sharp architectural campus perimeter lawn matching the reference photo:
 * - Slim crisp white walkway apron framing the elongated roofless building
 * - Narrow emerald-green manicured lawn planter beds lining back, left, right, and front edges
 *   (front neatly split by the wide white entrance staircase!)
 * - Petite trimmed trees & boxwood shrubs kept strictly along outer borders so Floor 1 stays 100% open.
 */
fun DrawScope.drawParkBackgroundGrounds(
    cam: IsoCamera,
    timeSec: Float,
    weather: WeatherMode,
) {
    val isRain = weather == WeatherMode.HUJAN || weather == WeatherMode.BADAI
    val bw = OfficeFloorPlan.BASE_W
    val bd = OfficeFloorPlan.BASE_D

    // Soft subtle studio drop shadow beneath the elongated campus plinth
    drawIsoQuad(
        cam.project(-0.82f, -0.78f, -0.02f),
        cam.project(bw + 1.25f, -0.78f, -0.02f),
        cam.project(bw + 1.25f, bd + 1.15f, -0.02f),
        cam.project(-0.82f, bd + 1.15f, -0.02f),
        fill = Color(0xFF0B1220).copy(alpha = (if (cam.isNight) 0.42f else 0.09f) * cam.alpha),
    )

    // Crisp white concrete campus border apron
    drawIsoBeveledSlab(
        cam = cam,
        x = -0.64f, y = -0.64f, z = -0.20f,
        dx = bw + 1.28f, dy = bd + 1.28f, dz = 0.22f,
        topColor = if (isRain) Color(0xFFDDE2E8) else Color(0xFFF6F6F4),
        leftColor = Color(0xFFDEDCD6),
        rightColor = Color(0xFFC8C5BC),
        drawOverhangAo = false,
    )

    val lawnTop = if (isRain) Color(0xFF3E6F2D) else Color(0xFF4D8A38)
    val lawnLeft = Color(0xFF3B6E2B)
    val lawnRight = Color(0xFF2F5B22)

    // Slim rear lawn planter strip right behind the open-topped back wall (X = -0.62 .. 0.0)
    drawIsoBox(cam, -0.62f, -0.62f, 0.02f, 0.62f, bd + 1.24f, 0.05f, lawnTop, lawnLeft, lawnRight)
    // Left lawn strip running full elongated depth (Y = bd .. bd + 0.62)
    drawIsoBox(cam, 0.0f, bd, 0.02f, bw + 0.62f, 0.62f, 0.05f, lawnTop, lawnLeft, lawnRight)
    // Right lawn strip (Y = -0.62 .. 0.0)
    drawIsoBox(cam, 0.0f, -0.62f, 0.02f, bw + 0.62f, 0.62f, 0.05f, lawnTop, lawnLeft, lawnRight)

    // Distant lush park trees behind & beside campus (great view when rotating camera behind!)
    drawRealisticTree(cam, -1.85f, 2.2f, -0.18f, scale = 0.78f, variant = 0, timeSec = timeSec)
    drawRealisticTree(cam, -1.95f, 6.4f, -0.18f, scale = 0.86f, variant = 2, timeSec = timeSec)
    drawRealisticTree(cam, -1.80f, 10.6f, -0.18f, scale = 0.82f, variant = 1, timeSec = timeSec)
    drawRealisticTree(cam, -1.85f, 14.2f, -0.18f, scale = 0.72f, variant = 0, timeSec = timeSec)

    drawRealisticTree(cam, 3.8f, -1.85f, -0.18f, scale = 0.68f, variant = 1, timeSec = timeSec)
    drawRealisticTree(cam, 7.6f, -1.95f, -0.18f, scale = 0.76f, variant = 0, timeSec = timeSec)
    drawRealisticTree(cam, 11.4f, -1.80f, -0.18f, scale = 0.66f, variant = 2, timeSec = timeSec)
    drawRealisticTree(cam, 1.8f, bd + 1.85f, -0.18f, scale = 0.64f, variant = 2, timeSec = timeSec)
    drawRealisticTree(cam, 6.8f, bd + 1.95f, -0.18f, scale = 0.72f, variant = 1, timeSec = timeSec)
    drawRealisticTree(cam, 10.8f, bd + 1.85f, -0.18f, scale = 0.68f, variant = 0, timeSec = timeSec)

    // Neat low boxwood hedge rows & compact trees hugging back edge (low enough to NEVER look like a roof!)
    drawRealisticHedgeRow(cam, -0.52f, 0.15f, 0.07f, 0.44f, bd - 0.30f, 0.24f)
    val backTreeYs = listOf(1.6f, 4.4f, 7.6f, 10.8f, 13.8f)
    backTreeYs.forEachIndexed { i, ty ->
        drawRealisticTree(cam, -0.32f, ty, 0.08f, scale = 0.48f + (i % 2) * 0.08f, variant = i % 3, timeSec = timeSec)
    }

    drawRealisticHedgeRow(cam, 0.25f, -0.50f, 0.07f, bw - 0.50f, 0.42f, 0.24f)
    drawRealisticHedgeRow(cam, 0.25f, bd + 0.08f, 0.07f, bw - 0.50f, 0.42f, 0.24f)
    val sideTreeXs = listOf(2.0f, 5.2f, 8.6f, 11.8f)
    sideTreeXs.forEachIndexed { i, tx ->
        drawRealisticTree(cam, tx, -0.30f, 0.08f, scale = 0.50f + (i % 2) * 0.08f, variant = (i + 1) % 3, timeSec = timeSec)
    }
}

fun DrawScope.drawParkForeground(
    cam: IsoCamera,
    timeSec: Float,
    weather: WeatherMode,
) {
    val isRain = weather == WeatherMode.HUJAN || weather == WeatherMode.BADAI
    val bw = OfficeFloorPlan.BASE_W
    val bd = OfficeFloorPlan.BASE_D

    val lawnTop = if (isRain) Color(0xFF3E6F2D) else Color(0xFF4F8E39)
    val lawnLeft = Color(0xFF3B6E2B)
    val lawnRight = Color(0xFF2F5B22)

    // Front split emerald lawn beds framing the grand wide white entrance staircase (Y=6.4..8.6)!
    drawIsoBox(cam, bw, 0.0f, 0.02f, 0.62f, 6.28f, 0.05f, lawnTop, lawnLeft, lawnRight)
    drawIsoBox(cam, bw, 8.72f, 0.02f, 0.62f, bd - 8.72f, 0.05f, lawnTop, lawnLeft, lawnRight)

    // Grand crisp white 5-step front entrance staircase (exact centerpiece of reference photo!)
    drawIsoStaircase(
        cam = cam,
        x = bw - 0.02f,
        y = 6.38f,
        zBottom = 0.02f,
        zTop = 0.16f,
        width = 2.24f,
        length = 0.72f,
        steps = 5,
        alongX = true,
        reverse = true,
    )

    // Low neatly trimmed hedges along front-left and front-right planter beds
    drawRealisticHedgeRow(cam, bw + 0.08f, 8.84f, 0.07f, 0.44f, bd - 9.02f, 0.22f)
    drawRealisticHedgeRow(cam, bw + 0.08f, 0.20f, 0.07f, 0.44f, 5.92f, 0.22f)

    // Compact decorative border shrubs/trees positioned cleanly away from the stairs & rooms
    drawRealisticTree(cam, bw + 0.30f, 14.2f, 0.08f, scale = 0.48f, variant = 1, timeSec = timeSec)
    drawRealisticTree(cam, bw + 0.30f, 10.6f, 0.08f, scale = 0.44f, variant = 0, timeSec = timeSec)
    drawRealisticTree(cam, bw + 0.30f, 5.2f, 0.08f, scale = 0.44f, variant = 2, timeSec = timeSec)
    drawRealisticTree(cam, bw + 0.30f, 1.4f, 0.08f, scale = 0.50f, variant = 0, timeSec = timeSec)
    drawRealisticTree(cam, 2.6f, bd + 0.30f, 0.08f, scale = 0.48f, variant = 0, timeSec = timeSec)
    drawRealisticTree(cam, 6.8f, bd + 0.30f, 0.08f, scale = 0.52f, variant = 2, timeSec = timeSec)
    drawRealisticTree(cam, 10.8f, bd + 0.30f, 0.08f, scale = 0.46f, variant = 1, timeSec = timeSec)

    // Minimal entrance bollard lights flanking the wide white stairs
    val bollards = listOf(bw + 0.58f to 6.22f, bw + 0.58f to 8.78f)
    bollards.forEach { (lx, ly) ->
        val b = cam.project(lx, ly, 0.06f)
        val t = cam.project(lx, ly, 0.34f)
        drawLine(Color(0xFF334155).applyMood(cam), b, t, strokeWidth = (cam.unit * 0.06f).coerceAtLeast(1.6f))
        if (cam.isNight || isRain) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFEF08A).copy(alpha = 0.85f * cam.alpha), Color(0xFFF59E0B).copy(alpha = 0.25f * cam.alpha), Color.Transparent),
                    center = t, radius = (cam.unit * 0.62f).coerceAtLeast(10f),
                ),
                radius = (cam.unit * 0.62f).coerceAtLeast(10f), center = t,
            )
            drawCircle(Color(0xFFFFFBEB).copy(alpha = cam.alpha), radius = (cam.unit * 0.055f).coerceAtLeast(1.7f), center = t)
        } else {
            drawCircle(Color(0xFFE2E8F0).applyMood(cam), radius = (cam.unit * 0.048f).coerceAtLeast(1.4f), center = t)
        }
    }

    if (sin(timeSec * 0.1f) > 99f) Unit
}
