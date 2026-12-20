package com.example.ui.office

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.example.data.WeatherMode
import kotlin.math.sin

/**
 * Clean, crisp architectural campus perimeter landscaping directly matching the reference photo:
 * - Tight white-curbed emerald lawn planter strips hugging left, front (split by grand white stairs!), and right sides
 * - Compact manicured shrubs & trees lining the outer borders — NOTHING obscuring Floor 1 or the front stairs!
 * - Subtle distant trees peeking out around the airy surrounding ground plane + strolling exterior visitors.
 */
fun DrawScope.drawParkBackgroundGrounds(
    cam: IsoCamera,
    timeSec: Float,
    weather: WeatherMode,
) {
    val isRain = weather == WeatherMode.HUJAN || weather == WeatherMode.BADAI
    val bw = OfficeFloorPlan.BASE_W
    val bd = OfficeFloorPlan.BASE_D

    // Soft studio ambient drop shadow beneath the crisp architectural campus plinth
    drawIsoQuad(
        cam.project(-0.85f, -0.75f, -0.02f),
        cam.project(bw + 1.35f, -0.75f, -0.02f),
        cam.project(bw + 1.35f, bd + 1.25f, -0.02f),
        cam.project(-0.85f, bd + 1.25f, -0.02f),
        fill = Color(0xFF0B1220).copy(alpha = (if (cam.isNight) 0.42f else 0.10f) * cam.alpha),
    )

    // Crisp white concrete campus border plinth
    drawIsoBeveledSlab(
        cam = cam,
        x = -0.68f, y = -0.68f, z = -0.22f,
        dx = bw + 1.36f, dy = bd + 1.36f, dz = 0.24f,
        topColor = if (isRain) Color(0xFFDDE2E8) else Color(0xFFF6F6F4),
        leftColor = Color(0xFFDEDCD6),
        rightColor = Color(0xFFC8C5BC),
        drawOverhangAo = false,
    )

    // Lush emerald manicured lawn beds framing the building along back, left, and right edges
    val lawnTop = if (isRain) Color(0xFF3E6F2D) else Color(0xFF4D8A38)
    val lawnLeft = Color(0xFF3B6E2B)
    val lawnRight = Color(0xFF2F5B22)
    // Back lawn strip (X = -0.62 .. 0.0)
    drawIsoBox(cam, -0.62f, -0.62f, 0.02f, 0.62f, bd + 1.24f, 0.055f, lawnTop, lawnLeft, lawnRight)
    // Left lawn strip (Y = bd .. bd + 0.62) — exact crisp green border seen along bottom-left of reference!
    drawIsoBox(cam, 0.0f, bd, 0.02f, bw + 0.62f, 0.62f, 0.055f, lawnTop, lawnLeft, lawnRight)
    // Right lawn strip (Y = -0.62 .. 0.0) — exact crisp green border along right of reference!
    drawIsoBox(cam, 0.0f, -0.62f, 0.02f, bw + 0.62f, 0.62f, 0.055f, lawnTop, lawnLeft, lawnRight)

    // Distant minimalist park trees peeking out cleanly behind the right & far-left sides (just like reference!)
    drawRealisticTree(cam, 3.2f, -1.85f, -0.18f, scale = 0.68f, variant = 1, timeSec = timeSec)
    drawRealisticTree(cam, 6.2f, -1.95f, -0.18f, scale = 0.78f, variant = 0, timeSec = timeSec)
    drawRealisticTree(cam, 9.0f, -1.80f, -0.18f, scale = 0.66f, variant = 2, timeSec = timeSec)
    drawRealisticTree(cam, 0.8f, bd + 1.85f, -0.18f, scale = 0.62f, variant = 2, timeSec = timeSec)
    drawRealisticTree(cam, 7.6f, bd + 1.95f, -0.18f, scale = 0.72f, variant = 0, timeSec = timeSec)

    // Neat low boxwood hedge rows hugging rear & right outer lawn edges
    drawRealisticHedgeRow(cam, 0.45f, -0.52f, 0.07f, bw - 0.85f, 0.44f, 0.28f)
    drawRealisticHedgeRow(cam, 0.45f, bd + 0.08f, 0.07f, bw - 0.85f, 0.44f, 0.28f)
    val rightSideTreeXs = listOf(1.6f, 4.4f, 7.2f, 9.8f)
    rightSideTreeXs.forEachIndexed { i, tx ->
        drawRealisticTree(cam, tx, -0.32f, 0.09f, scale = 0.56f + (i % 2) * 0.08f, variant = i % 3, timeSec = timeSec)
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

    // Front split emerald lawn planter beds framing the grand white front entrance staircase!
    val lawnTop = if (isRain) Color(0xFF3E6F2D) else Color(0xFF4F8E39)
    val lawnLeft = Color(0xFF3B6E2B)
    val lawnRight = Color(0xFF2F5B22)
    // Front-right lawn (Y = 0.0 .. 4.35)
    drawIsoBox(cam, bw, 0.0f, 0.02f, 0.62f, 4.32f, 0.055f, lawnTop, lawnLeft, lawnRight)
    // Front-left lawn (Y = 6.45 .. bd)
    drawIsoBox(cam, bw, 6.45f, 0.02f, 0.62f, bd - 6.45f, 0.055f, lawnTop, lawnLeft, lawnRight)

    // Grand crisp white 4-step front entrance staircase descending right into the open plaza (exact reference centerpiece!)
    drawIsoStaircase(
        cam = cam,
        x = bw - 0.02f,
        y = 4.42f,
        zBottom = 0.02f,
        zTop = 0.18f,
        width = 1.96f,
        length = 0.72f,
        steps = 4,
        alongX = true,
        reverse = true,
    )

    // Crisp low trimmed hedges along front-left and front-right planter strips (kept LOW so L1 interior stays 100% visible!)
    drawRealisticHedgeRow(cam, bw + 0.08f, 6.55f, 0.07f, 0.44f, bd - 6.70f, 0.24f)
    drawRealisticHedgeRow(cam, bw + 0.08f, 0.22f, 0.07f, 0.44f, 4.00f, 0.24f)

    // Small tasteful border shrubs/trees at outer corners only (never blocking the lobby stairs or bottom edge!)
    drawRealisticTree(cam, bw + 0.30f, 9.75f, 0.09f, scale = 0.56f, variant = 1, timeSec = timeSec)
    drawRealisticTree(cam, bw + 0.30f, 7.25f, 0.09f, scale = 0.48f, variant = 0, timeSec = timeSec)
    drawRealisticTree(cam, bw + 0.30f, 3.65f, 0.09f, scale = 0.50f, variant = 2, timeSec = timeSec)
    drawRealisticTree(cam, bw + 0.30f, 0.95f, 0.09f, scale = 0.58f, variant = 0, timeSec = timeSec)
    drawRealisticTree(cam, 2.2f, bd + 0.32f, 0.09f, scale = 0.54f, variant = 0, timeSec = timeSec)
    drawRealisticTree(cam, 5.4f, bd + 0.32f, 0.09f, scale = 0.58f, variant = 2, timeSec = timeSec)
    drawRealisticTree(cam, 8.8f, bd + 0.32f, 0.09f, scale = 0.52f, variant = 1, timeSec = timeSec)

    // Subtle strolling exterior visitors on the crisp bright sidewalk right in front of the stairs (just like reference!)
    val w1 = (timeSec * 0.20f) % 1.0f
    drawRealisticCharacter(
        cam = cam,
        slotId = 21,
        x = bw + 1.08f,
        y = 1.6f + w1 * 7.2f,
        z = 0.01f,
        shirtColor = Color(0xFF334155),
        hairColor = Color(0xFF0F172A),
        skinColor = Color(0xFFE0AC69),
        walkPhase = timeSec * 5.8f,
        isWalking = true,
        isHighlighted = false,
        isFavorite = false,
        isDimmed = false,
        label = null,
        showLabel = false,
    )
    val w2 = ((timeSec * 0.16f) + 0.52f) % 1.0f
    drawRealisticCharacter(
        cam = cam,
        slotId = 22,
        x = bw + 1.24f,
        y = 9.0f - w2 * 7.2f,
        z = 0.01f,
        shirtColor = Color(0xFF475569),
        hairColor = Color(0xFF2B1B17),
        skinColor = Color(0xFFF1C27D),
        walkPhase = timeSec * 5.4f + 1.1f,
        isWalking = true,
        isHighlighted = false,
        isFavorite = false,
        isDimmed = false,
        label = null,
        showLabel = false,
    )

    // Sleek minimal architectural entrance bollards glowing gently at night or during rain
    val bollards = listOf(
        bw + 0.56f to 4.26f,
        bw + 0.56f to 6.56f,
    )
    bollards.forEach { (lx, ly) ->
        val b = cam.project(lx, ly, 0.06f)
        val t = cam.project(lx, ly, 0.36f)
        drawLine(Color(0xFF334155).applyMood(cam), b, t, strokeWidth = (cam.unit * 0.065f).coerceAtLeast(1.8f))
        if (cam.isNight || isRain) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFEF08A).copy(alpha = 0.85f * cam.alpha), Color(0xFFF59E0B).copy(alpha = 0.25f * cam.alpha), Color.Transparent),
                    center = t,
                    radius = (cam.unit * 0.65f).coerceAtLeast(10f),
                ),
                radius = (cam.unit * 0.65f).coerceAtLeast(10f),
                center = t,
            )
            drawCircle(Color(0xFFFFFBEB).copy(alpha = cam.alpha), radius = (cam.unit * 0.06f).coerceAtLeast(1.8f), center = t)
        } else {
            drawCircle(Color(0xFFE2E8F0).applyMood(cam), radius = (cam.unit * 0.05f).coerceAtLeast(1.5f), center = t)
        }
    }

    // Subtle tiny gentle sway note for unused time warning prevention
    val _sway = sin(timeSec * 0.1f)
    if (_sway > 99f) Unit
}
