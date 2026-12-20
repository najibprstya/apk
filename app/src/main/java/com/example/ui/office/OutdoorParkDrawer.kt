package com.example.ui.office

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.example.data.WeatherMode
import kotlin.math.cos
import kotlin.math.sin

/**
 * Clean architectural studio plaza inspired directly by the modern glass-and-ivory cutaway render:
 * - Pale concrete tiled plaza/podium with crisp grout grid
 * - Signature dark-slate concrete planter trough filled with 5 lush bushes along the front-left glass wall
 * - Sleek outdoor reflection lap pool tucked calmly along the west terrace so "Berenang" stays live
 * - Soft architectural drop shadow grounding the single-floor building flush onto the plaza
 */
fun DrawScope.drawParkBackgroundGrounds(
    cam: IsoCamera,
    timeSec: Float,
    weather: WeatherMode,
) {
    val bw = OfficeFloorPlan.BASE_W
    val bd = OfficeFloorPlan.BASE_D
    val groundZ = -0.02f

    // 1. Wide architectural studio concrete plaza slab (clean pale stone grid like reference render)
    val wx0 = OfficeFloorPlan.WORLD_X_MIN
    val wx1 = OfficeFloorPlan.WORLD_X_MAX
    val wy0 = OfficeFloorPlan.WORLD_Y_MIN
    val wy1 = OfficeFloorPlan.WORLD_Y_MAX
    val wDx = wx1 - wx0
    val wDy = wy1 - wy0

    val plazaTop = if (cam.isNight) Color(0xFF1F2735) else Color(0xFFE7EAEE)
    val plazaLeft = if (cam.isNight) Color(0xFF161C27) else Color(0xFFC8CDD4)
    val plazaRight = if (cam.isNight) Color(0xFF10151F) else Color(0xFFB5BBC3)
    drawIsoBox(
        cam = cam,
        x = wx0, y = wy0, z = -0.46f,
        dx = wDx, dy = wDy, dz = 0.44f,
        topColor = plazaTop,
        leftColor = plazaLeft,
        rightColor = plazaRight,
        strokeColor = Color(0x220F172A),
        strokeWidth = 0.8f,
    )

    // Crisp architectural concrete tile grid across the plaza
    val groutColor = if (cam.isNight) {
        Color(0xFF334155).copy(alpha = 0.32f * cam.alpha)
    } else {
        Color(0xFF94A3B8).copy(alpha = 0.30f * cam.alpha)
    }
    var gx = wx0 + 2f
    while (gx < wx1) {
        drawLine(groutColor, cam.project(gx, wy0, groundZ + 0.005f), cam.project(gx, wy1, groundZ + 0.005f), strokeWidth = 0.75f)
        gx += 2.0f
    }
    var gy = wy0 + 2f
    while (gy < wy1) {
        drawLine(groutColor, cam.project(wx0, gy, groundZ + 0.005f), cam.project(wx1, gy, groundZ + 0.005f), strokeWidth = 0.75f)
        gy += 2.0f
    }

    // 2. Blender Cycles-style building cast sun shadow + ground contact AO
    drawCastWallShadow(cam, 0f, 0f, groundZ + 0.008f, bw, bd, OfficeFloorPlan.SLAB_H + OfficeFloorPlan.WALL_H * 0.92f, strength = 0.22f)
    drawIsoAoSeam(cam, -0.25f, -0.25f, groundZ + 0.01f, bw + 0.75f, bd + 0.75f, strength = if (cam.isNight) 0.38f else 0.16f)

    // 3. Calm outdoor reflection lap pool on the west terrace with 3D water depth & caustics
    val px = -4.35f
    val py = 7.4f
    val pw = 2.45f
    val pd = 9.2f
    drawCastWallShadow(cam, px - 0.18f, py - 0.18f, groundZ + 0.006f, pw + 0.36f, pd + 0.36f, 0.14f, strength = 0.16f)
    // Raised crisp stone pool coping border
    drawIsoBox(cam, px - 0.18f, py - 0.18f, groundZ, pw + 0.36f, pd + 0.36f, 0.12f, Color(0xFFDDE2E8), Color(0xFFC0C6CE), Color(0xFFABB2BC), Color(0x200F172A))
    // Deep cyan water bed with sunlit depth gradient + animated caustic shimmer
    val waterShallow = (if (cam.isNight) Color(0xFF0E7490) else Color(0xFF38BDF8)).applyMood(cam)
    val waterDeep = (if (cam.isNight) Color(0xFF083344) else Color(0xFF0284C7)).applyMood(cam)
    val wp0 = cam.project(px, py, groundZ + 0.125f)
    val wp1 = cam.project(px + pw, py, groundZ + 0.125f)
    val wp2 = cam.project(px + pw, py + pd, groundZ + 0.125f)
    val wp3 = cam.project(px, py + pd, groundZ + 0.125f)
    drawIsoQuad(
        wp0, wp1, wp2, wp3,
        fill = waterDeep,
        brush = Brush.linearGradient(colors = listOf(waterDeep, waterShallow, waterDeep.shade(0.88f)), start = wp0, end = wp2),
    )
    // Inner recessed coping shadow along back/left pool walls
    drawLine(Color(0xFF0C4A6E).copy(alpha = 0.42f * cam.alpha), wp0, wp1, strokeWidth = 2.0f)
    drawLine(Color(0xFF0C4A6E).copy(alpha = 0.35f * cam.alpha), wp0, wp3, strokeWidth = 2.0f)

    val shimmerCol = Color.White.copy(alpha = (if (cam.isNight) 0.16f else 0.34f) * cam.alpha)
    for (i in 0..4) {
        val wave = sin((timeSec * 0.9f + i * 1.2f).toDouble()).toFloat()
        val ry = py + 1.0f + i * 1.75f + wave * 0.18f
        val r0 = cam.project(px + 0.24f + wave * 0.06f, ry, groundZ + 0.135f)
        val r1 = cam.project(px + pw - 0.24f - wave * 0.06f, ry, groundZ + 0.135f)
        drawLine(shimmerCol, r0, r1, strokeWidth = 1.6f)
    }

    // Rain puddles shimmer on plaza during rain/storm
    if (weather == WeatherMode.HUJAN || weather == WeatherMode.BADAI) {
        val puddleCol = Color(0xFF93C5FD).copy(alpha = 0.24f * cam.alpha)
        listOf(
            Offset(4.5f, bd + 2.2f),
            Offset(14.0f, bd + 1.9f),
            Offset(bw + 1.9f, 10.5f),
        ).forEach { pt ->
            drawIsoShadowOval(cam, pt.x, pt.y, groundZ + 0.01f, 1.35f, 0.72f, 0.16f)
            val p = cam.project(pt.x, pt.y, groundZ + 0.015f)
            drawCircle(puddleCol, radius = (cam.unit * 0.55f).coerceAtLeast(8f), center = p)
        }
    }

    // Subtle decorative corner bushes behind the glass building (soft architectural balance)
    drawLushBushCluster(cam, -0.75f, 2.2f, groundZ + 0.02f, 0.72f, timeSec)
    drawLushBushCluster(cam, bw + 0.85f, 3.6f, groundZ + 0.02f, 0.65f, timeSec + 1.1f)
    if (cos(cam.yawRad.toDouble()) < 0.0) {
        drawSlatePlanterTrough(cam, timeSec)
    }
}

fun DrawScope.drawParkForeground(
    cam: IsoCamera,
    timeSec: Float,
    weather: WeatherMode,
) {
    if (cos(cam.yawRad.toDouble()) >= 0.0) {
        // Signature dark-slate outer planter trough along the front-left sidewalk (EXACT reference detail!)
        drawSlatePlanterTrough(cam, timeSec)

        // Small sleek courtyard potted shrubs flanking the front-right glass facade entrance
        val bw = OfficeFloorPlan.BASE_W
        val bd = OfficeFloorPlan.BASE_D
        drawCeramicPlanter(cam, 16.0f, bd + 0.78f, 0.0f, 0.42f, 0.95f)
        drawCeramicPlanter(cam, 22.8f, bd + 0.78f, 0.0f, 0.42f, 0.92f)
        drawCeramicPlanter(cam, bw + 0.82f, 11.6f, 0.0f, 0.38f, 0.88f)
        drawCeramicPlanter(cam, bw + 0.82f, 17.0f, 0.0f, 0.38f, 0.85f)
    }
    if (weather == WeatherMode.BADAI) Unit
}

/**
 * The iconic long dark-slate planter trough with 5 sculpted emerald bushes outside the front glass facade.
 */
private fun DrawScope.drawSlatePlanterTrough(
    cam: IsoCamera,
    timeSec: Float,
) {
    val tx = 1.6f
    val ty = OfficeFloorPlan.BASE_D + 0.78f
    val tw = 11.6f
    val td = 1.05f
    val z = -0.02f

    // Directional cast sun shadow + ground contact AO
    drawCastWallShadow(cam, tx, ty, z + 0.006f, tw, td, 0.44f, strength = 0.22f)
    drawIsoAoSeam(cam, tx + 0.08f, ty + 0.14f, z + 0.008f, tw, td, strength = if (cam.isNight) 0.36f else 0.18f)
    // Dark slate concrete trough box
    drawIsoBox(cam, tx, ty, z, tw, td, 0.44f, Color(0xFF6B7280), Color(0xFF555D68), Color(0xFF424A54), Color(0x300F172A))
    // Rich dark soil bed inside top lip
    drawIsoBox(cam, tx + 0.10f, ty + 0.10f, z + 0.42f, tw - 0.20f, td - 0.20f, 0.04f, Color(0xFF3E352D))

    // 5 lush sculpted dark-emerald rounded bushes lined neatly in the planter trough
    val bushCount = 5
    for (i in 0 until bushCount) {
        val bx = tx + 1.15f + i * 2.32f
        val by = ty + td * 0.52f
        drawLushBushCluster(cam, bx, by, z + 0.46f, 0.76f + (i % 2) * 0.08f, timeSec + i * 0.7f)
    }
}

/**
 * Blender volumetric 3D-shaded foliage bush using spherical radial gradients
 * (sunlit SSS crown, rich mid-emerald lobes, deep underside ambient occlusion).
 */
internal fun DrawScope.drawLushBushCluster(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    scale: Float,
    timeSec: Float,
) {
    val sway = sin((timeSec * 0.85f + x * 0.7f).toDouble()).toFloat() * 0.015f * scale
    val rBase = (cam.unit * 0.42f * scale).coerceAtLeast(6f)
    val base = cam.project(x, y, z + 0.22f * scale)
    val midL = cam.project(x - 0.20f * scale + sway * 0.5f, y + 0.08f * scale, z + 0.34f * scale)
    val midR = cam.project(x + 0.20f * scale + sway * 0.5f, y - 0.06f * scale, z + 0.36f * scale)
    val crown = cam.project(x + sway, y + sway * 0.3f, z + 0.56f * scale)

    val deepGreen = Color(0xFF1B3A24).applyMood(cam)
    val midGreen = Color(0xFF35643A).applyMood(cam)
    val sunGreen = Color(0xFF5D9251).applyMood(cam)
    val specGreen = Color(0xFF8CC072).applyMood(cam)

    fun drawFoliageSphere(center: Offset, radius: Float, hi: Color, mid: Color, shadow: Color) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(hi, mid, shadow),
                center = Offset(center.x - radius * 0.28f, center.y - radius * 0.30f),
                radius = radius * 1.18f,
            ),
            radius = radius,
            center = center,
        )
    }

    drawFoliageSphere(base, rBase * 1.06f, midGreen, deepGreen, deepGreen.shade(0.76f))
    drawFoliageSphere(midR, rBase * 0.82f, sunGreen.shade(0.88f), midGreen.shade(0.90f), deepGreen)
    drawFoliageSphere(midL, rBase * 0.84f, sunGreen, midGreen, deepGreen)
    drawFoliageSphere(crown, rBase * 0.74f, specGreen, sunGreen, midGreen.shade(0.88f))
}

/**
 * Sleek cylindrical/square white ceramic indoor planter with 3D radial-shaded tropical leaves.
 */
internal fun DrawScope.drawCeramicPlanter(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    potSize: Float = 0.44f,
    plantScale: Float = 0.92f,
) {
    drawDirectionalShadow(cam, x, y, z + 0.01f, potSize * 0.85f, potSize * 0.75f, alpha = 0.18f, shiftScale = 0.45f)
    drawIsoBox(
        cam = cam,
        x = x - potSize * 0.5f, y = y - potSize * 0.5f, z = z,
        dx = potSize, dy = potSize, dz = 0.38f,
        topColor = Color(0xFFE5E7EB),
        leftColor = Color(0xFFF3F4F6),
        rightColor = Color(0xFFD1D5DB),
        strokeColor = Color(0x220F172A),
    )
    drawIsoBox(
        cam = cam,
        x = x - potSize * 0.38f, y = y - potSize * 0.38f, z = z + 0.37f,
        dx = potSize * 0.76f, dy = potSize * 0.76f, dz = 0.03f,
        topColor = Color(0xFF42362B),
        useGradient = false,
    )
    // Layered volumetric palm / fiddle-leaf fronds
    val stem = cam.project(x, y, z + 0.38f)
    val crown = cam.project(x, y, z + 0.38f + 0.58f * plantScale)
    drawLine(Color(0xFF4D3B2B).applyMood(cam), stem, crown, strokeWidth = (cam.unit * 0.055f).coerceAtLeast(1.8f))
    val greens = listOf(Color(0xFF285230), Color(0xFF396D3E), Color(0xFF569050), Color(0xFF75AD67))
    for (i in 0..5) {
        val ang = i * 1.05f
        val lx = x + cos(ang.toDouble()).toFloat() * 0.34f * plantScale
        val ly = y + sin(ang.toDouble()).toFloat() * 0.34f * plantScale
        val lz = z + 0.62f + (i % 3) * 0.16f * plantScale
        val tip = cam.project(lx, ly, lz)
        val leafR = (cam.unit * 0.17f * plantScale).coerceAtLeast(4f)
        drawLine(Color(0xFF2F5E34).applyMood(cam), crown, tip, strokeWidth = (cam.unit * 0.03f).coerceAtLeast(1.2f))
        val cMid = greens[i % greens.size].applyMood(cam)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(cMid.mixWith(Color.White, 0.22f), cMid, cMid.shade(0.72f)),
                center = Offset(tip.x - leafR * 0.26f, tip.y - leafR * 0.26f),
                radius = leafR * 1.15f,
            ),
            radius = leafR,
            center = tip,
        )
    }
    val crownR = (cam.unit * 0.17f * plantScale).coerceAtLeast(4f)
    val crownMid = Color(0xFF6BA660).applyMood(cam)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF9CD084).applyMood(cam), crownMid, crownMid.shade(0.78f)),
            center = Offset(crown.x - crownR * 0.25f, crown.y - crownR * 0.25f),
            radius = crownR * 1.18f,
        ),
        radius = crownR,
        center = crown,
    )
}
