package com.example.ui.office

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.example.data.WeatherMode
import kotlin.math.cos
import kotlin.math.sin

/**
 * Seamless, grounded architectural campus landscape:
 * - Zero raised plinth slab or floating drop-shadow underneath the land plot!
 * - Outer park lawn feathers softly in alpha directly into the continuous horizon meadow
 *   so the building NEVER looks floating even when fully zoomed out or orbited 360°.
 * - Asphalt avenues extend gently beyond the courtyard and dissolve smoothly into ambient haze.
 * - Clean stone courtyard terrace, reflection lap pool, slate planter trough, trees, hedges & lamps.
 */
fun DrawScope.drawParkBackgroundGrounds(
    cam: IsoCamera,
    timeSec: Float,
    weather: WeatherMode,
) {
    val bw = OfficeFloorPlan.BASE_W
    val bd = OfficeFloorPlan.BASE_D
    val groundZ = -0.02f
    val isRain = weather == WeatherMode.HUJAN || weather == WeatherMode.BADAI
    val isStorm = weather == WeatherMode.BADAI
    val isFog = weather == WeatherMode.BERKABUT

    val wx0 = OfficeFloorPlan.WORLD_X_MIN
    val wx1 = OfficeFloorPlan.WORLD_X_MAX
    val wy0 = OfficeFloorPlan.WORLD_Y_MIN
    val wy1 = OfficeFloorPlan.WORLD_Y_MAX

    val centerX = (wx0 + wx1) * 0.5f
    val centerY = (wy0 + wy1) * 0.5f
    val centerScreen = cam.project(centerX, centerY, groundZ)

    // 1. Feathered continuous campus lawn halo (blends seamlessly into horizon meadow — NO floating edge!)
    val turfCore = when {
        cam.isNight -> Color(0xFF193026)
        isStorm -> Color(0xFF3E613D)
        isRain -> Color(0xFF4B7349)
        else -> Color(0xFF6BA25B)
    }.applyMood(cam)
    val turfMid = when {
        cam.isNight -> Color(0xFF12231B)
        isStorm -> Color(0xFF304B30)
        isRain -> Color(0xFF3D613C)
        else -> Color(0xFF568A49)
    }.applyMood(cam)
    val haloRadius = (cam.unit * 26.5f).coerceAtLeast(180f)
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to turfCore.copy(alpha = 0.85f * cam.alpha),
            0.55f to turfMid.copy(alpha = 0.50f * cam.alpha),
            0.85f to turfMid.copy(alpha = 0.14f * cam.alpha),
            1.0f to Color.Transparent,
            center = centerScreen,
            radius = haloRadius,
        ),
        radius = haloRadius,
        center = centerScreen,
    )

    // Soft sunlit / moonlit ground bounce behind building to anchor aerial depth
    val bounceCol = when {
        cam.stormFlash > 0.04f -> Color(0xFFBAE6FD).copy(alpha = 0.20f * cam.stormFlash * cam.alpha)
        cam.isNight -> Color(0xFF334155).copy(alpha = 0.12f * cam.alpha)
        cam.warmTint > 0.2f -> Color(0xFFFFD8A8).copy(alpha = 0.14f * cam.warmTint * cam.alpha)
        isFog -> Color(0xFFE2E8F0).copy(alpha = 0.18f * cam.alpha)
        else -> Color(0xFFFEF9C3).copy(alpha = 0.08f * cam.alpha)
    }
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(bounceCol, Color.Transparent),
            center = centerScreen,
            radius = haloRadius * 0.72f,
        ),
        radius = haloRadius * 0.72f,
        center = centerScreen,
    )

    // 2. Crisp Flush Architectural L-Shaped Avenue framing the South & East campus terrace
    // ALL markings use mathematically flat drawPaintedStrip quads under true orthographic isometric projection
    // so every line stays 100% straight, parallel, evenly spaced, and flush inside the asphalt!
    fun drawPaintedStrip(x0: Float, y0: Float, x1: Float, y1: Float, z: Float, color: Color) {
        if (color.alpha < 0.01f) return
        drawIsoQuad(
            cam.project(x0, y0, z),
            cam.project(x1, y0, z),
            cam.project(x1, y1, z),
            cam.project(x0, y1, z),
            fill = color,
        )
    }

    val roadWidth = 3.20f
    val roadSouthY0 = wy1                   // 21.80f
    val roadSouthY1 = wy1 + roadWidth       // 25.00f
    val roadEastX0 = wx1                    // 27.00f
    val roadEastX1 = wx1 + roadWidth        // 30.20f
    val curbLip = 0.20f

    val asphaltBase = (if (cam.isNight) Color(0xFF1E2634) else if (isRain) Color(0xFF2B3544) else Color(0xFF3B4556)).applyMood(cam)
    val asphaltEdge = (if (cam.isNight) Color(0xFF141A24) else Color(0xFF2C3442)).applyMood(cam)
    val curbTop = (if (cam.isNight) Color(0xFF334155) else Color(0xFFD5DBE3)).applyMood(cam)
    val curbSide = (if (cam.isNight) Color(0xFF1E293B) else Color(0xFFAAB3BF)).applyMood(cam)

    // Continuous non-overlapping outer concrete curbs framing South & East avenues
    drawIsoBox(
        cam = cam,
        x = wx0 - curbLip, y = roadSouthY1, z = groundZ,
        dx = (roadEastX1 + curbLip) - (wx0 - curbLip), dy = curbLip, dz = 0.036f,
        topColor = curbTop, leftColor = curbSide, rightColor = curbSide.shade(0.85f),
        strokeColor = Color(0x1E0F172A), strokeWidth = 0.6f,
    )
    drawIsoBox(
        cam = cam,
        x = roadEastX1, y = wy0 - curbLip, z = groundZ,
        dx = curbLip, dy = roadSouthY1 - (wy0 - curbLip), dz = 0.036f,
        topColor = curbTop, leftColor = curbSide, rightColor = curbSide.shade(0.85f),
        strokeColor = Color(0x1E0F172A), strokeWidth = 0.6f,
    )
    // Clean capped stone end-curbs (flush, zero overlap)
    drawIsoBox(
        cam = cam,
        x = wx0 - curbLip, y = roadSouthY0, z = groundZ,
        dx = curbLip, dy = roadWidth, dz = 0.036f,
        topColor = curbTop, leftColor = curbSide, rightColor = curbSide.shade(0.85f),
        strokeColor = Color(0x1E0F172A), strokeWidth = 0.6f,
    )
    drawIsoBox(
        cam = cam,
        x = roadEastX0, y = wy0 - curbLip, z = groundZ,
        dx = roadWidth, dy = curbLip, dz = 0.036f,
        topColor = curbTop, leftColor = curbSide, rightColor = curbSide.shade(0.85f),
        strokeColor = Color(0x1E0F172A), strokeWidth = 0.6f,
    )

    // South Avenue asphalt (includes intersection square — drawn exactly once!)
    drawIsoQuad(
        cam.project(wx0, roadSouthY0, groundZ + 0.004f),
        cam.project(roadEastX1, roadSouthY0, groundZ + 0.004f),
        cam.project(roadEastX1, roadSouthY1, groundZ + 0.004f),
        cam.project(wx0, roadSouthY1, groundZ + 0.004f),
        fill = asphaltBase,
        stroke = asphaltEdge.copy(alpha = 0.45f * cam.alpha),
        strokeWidth = 0.7f,
    )

    // East Avenue asphalt (stops strictly at roadSouthY0 so corner asphalt NEVER double-draws!)
    drawIsoQuad(
        cam.project(roadEastX0, wy0, groundZ + 0.004f),
        cam.project(roadEastX1, wy0, groundZ + 0.004f),
        cam.project(roadEastX1, roadSouthY0, groundZ + 0.004f),
        cam.project(roadEastX0, roadSouthY0, groundZ + 0.004f),
        fill = asphaltBase,
        stroke = asphaltEdge.copy(alpha = 0.45f * cam.alpha),
        strokeWidth = 0.7f,
    )

    // Crisp shoulder edge lines as flat painted ribbons strictly inside asphalt with clean mitered L-corners
    val edgeInset = 0.18f
    val edgeW = 0.085f
    val markZ = groundZ + 0.009f
    val curbLineCol = (if (cam.isNight) Color(0xFF94A3B8) else Color(0xFFF1F5F9)).copy(alpha = (if (cam.isNight) 0.40f else 0.56f) * cam.alpha)
    val dashCol = (if (cam.isNight) Color(0xFFE2E8F0) else Color(0xFFF8FAFC)).copy(alpha = (if (cam.isNight) 0.58f else 0.86f) * cam.alpha)

    // Inner continuous L-corner edge line
    drawPaintedStrip(wx0 + edgeInset, roadSouthY0 + edgeInset, roadEastX0 + edgeInset + edgeW, roadSouthY0 + edgeInset + edgeW, markZ, curbLineCol)
    drawPaintedStrip(roadEastX0 + edgeInset, wy0 + edgeInset, roadEastX0 + edgeInset + edgeW, roadSouthY0 + edgeInset + edgeW, markZ, curbLineCol)
    // Outer continuous L-corner edge line
    drawPaintedStrip(wx0 + edgeInset, roadSouthY1 - edgeInset - edgeW, roadEastX1 - edgeInset, roadSouthY1 - edgeInset, markZ, curbLineCol)
    drawPaintedStrip(roadEastX1 - edgeInset - edgeW, wy0 + edgeInset, roadEastX1 - edgeInset, roadSouthY1 - edgeInset, markZ, curbLineCol)

    // Helper: mathematically symmetric dashed centerline along X or Y (every dash & gap identical!)
    fun drawEvenDashedX(xStart: Float, xEnd: Float, yCenter: Float, thickness: Float, dashCount: Int) {
        val total = xEnd - xStart
        if (dashCount <= 0 || total <= 0.2f) return
        val unitSpan = total / (dashCount + (dashCount - 1) * 0.85f)
        val gap = unitSpan * 0.85f
        for (i in 0 until dashCount) {
            val sx = xStart + i * (unitSpan + gap)
            drawPaintedStrip(sx, yCenter - thickness * 0.5f, sx + unitSpan, yCenter + thickness * 0.5f, markZ, dashCol)
        }
    }

    fun drawEvenDashedY(yStart: Float, yEnd: Float, xCenter: Float, thickness: Float, dashCount: Int) {
        val total = yEnd - yStart
        if (dashCount <= 0 || total <= 0.2f) return
        val unitSpan = total / (dashCount + (dashCount - 1) * 0.85f)
        val gap = unitSpan * 0.85f
        for (i in 0 until dashCount) {
            val sy = yStart + i * (unitSpan + gap)
            drawPaintedStrip(xCenter - thickness * 0.5f, sy, xCenter + thickness * 0.5f, sy + unitSpan, markZ, dashCol)
        }
    }

    val southMidY = (roadSouthY0 + roadSouthY1) * 0.5f
    val eastMidX = (roadEastX0 + roadEastX1) * 0.5f
    val dashW = 0.11f

    // Perfectly even dashed centerlines on both arms (intersection box stays completely clean!)
    drawEvenDashedX(wx0 + 0.90f, 16.35f, southMidY, dashW, dashCount = 9)
    drawEvenDashedX(22.45f, 25.85f, southMidY, dashW, dashCount = 2)
    drawEvenDashedY(wy0 + 0.90f, 20.55f, eastMidX, dashW, dashCount = 9)

    // Pedestrian Zebra Crosswalk centered cleanly in front of the Lobby entrance
    val xwalkStart = 17.67f
    val xwalkEnd = 21.13f
    val stopBarW = 0.18f
    // Flanking perpendicular stop bars strictly inside asphalt
    drawPaintedStrip(xwalkStart - 0.62f, roadSouthY0 + 0.28f, xwalkStart - 0.62f + stopBarW, roadSouthY1 - 0.28f, markZ, dashCol)
    drawPaintedStrip(xwalkEnd + 0.44f, roadSouthY0 + 0.28f, xwalkEnd + 0.44f + stopBarW, roadSouthY1 - 0.28f, markZ, dashCol)
    // Corner intersection stop bars framing the East/South junction cleanly
    drawPaintedStrip(roadEastX0 - 0.52f, roadSouthY0 + 0.28f, roadEastX0 - 0.52f + stopBarW, roadSouthY1 - 0.28f, markZ, dashCol)
    drawPaintedStrip(roadEastX0 + 0.28f, roadSouthY0 - 0.52f, roadEastX1 - 0.28f, roadSouthY0 - 0.52f + stopBarW, markZ, dashCol)

    // 5 exact symmetric zebra stripes strictly inside asphalt
    val stripeW = 0.42f
    val stripeStep = 0.76f
    for (ci in 0..4) {
        val sx = xwalkStart + ci * stripeStep
        drawPaintedStrip(sx, roadSouthY0 + 0.36f, sx + stripeW, roadSouthY1 - 0.36f, groundZ + 0.010f, dashCol)
    }

    // 3. Flush Architectural Mottled Concrete Tile Courtyard Plaza (matches reference!)
    val plazaTop = if (cam.isNight) Color(0xFF232C3D) else Color(0xFFDCE0E5)
    val plazaLeft = if (cam.isNight) Color(0xFF171E2B) else Color(0xFFBDC4CC)
    val plazaRight = if (cam.isNight) Color(0xFF121722) else Color(0xFFA9B1BA)
    drawIsoBox(
        cam = cam,
        x = wx0, y = wy0, z = groundZ,
        dx = wx1 - wx0, dy = wy1 - wy0, dz = 0.032f,
        topColor = plazaTop,
        leftColor = plazaLeft,
        rightColor = plazaRight,
        strokeColor = Color(0x220F172A),
        strokeWidth = 0.7f,
        useGradient = false,
    )

    // Subtle per-tile mottled concrete variation across courtyard pavers
    val tileW = 2.0f
    var tx = wx0
    var tix = 0
    while (tx < wx1 - 0.1f) {
        val nextTx = (tx + tileW).coerceAtMost(wx1)
        var ty = wy0
        var tiy = 0
        while (ty < wy1 - 0.1f) {
            val nextTy = (ty + tileW).coerceAtMost(wy1)
            val hash = kotlin.math.sin((tix * 31 + tiy * 73 + 7).toDouble()).toFloat()
            if (kotlin.math.abs(hash) > 0.22f) {
                val shadeF = 0.96f + hash * 0.045f
                drawIsoQuad(
                    cam.project(tx, ty, groundZ + 0.033f),
                    cam.project(nextTx, ty, groundZ + 0.033f),
                    cam.project(nextTx, nextTy, groundZ + 0.033f),
                    cam.project(tx, nextTy, groundZ + 0.033f),
                    fill = plazaTop.shade(shadeF).applyMood(cam),
                )
            }
            ty = nextTy
            tiy++
        }
        tx = nextTx
        tix++
    }

    // Crisp concrete paver grout lines across the courtyard terrace
    val groutColor = if (cam.isNight) {
        Color(0xFF475569).copy(alpha = 0.26f * cam.alpha)
    } else {
        Color(0xFF94A3B8).copy(alpha = 0.28f * cam.alpha)
    }
    var gx = wx0 + 2f
    while (gx < wx1) {
        drawLine(groutColor, cam.project(gx, wy0, groundZ + 0.035f), cam.project(gx, wy1, groundZ + 0.035f), strokeWidth = 0.75f)
        gx += 2.0f
    }
    var gy = wy0 + 2f
    while (gy < wy1) {
        drawLine(groutColor, cam.project(wx0, gy, groundZ + 0.035f), cam.project(wx1, gy, groundZ + 0.035f), strokeWidth = 0.75f)
        gy += 2.0f
    }

    // 4. Natural meadow tufts & surrounding park trees (strictly culled below horizon so zero trees float in sky!)
    val minGroundTreeY = size.height * 0.31f
    fun drawGroundedTree(tx: Float, ty: Float, tz: Float, scale: Float, variant: Int) {
        val base = cam.project(tx, ty, tz)
        if (base.y >= minGroundTreeY) {
            drawRealisticTree(cam, tx, ty, tz, scale = scale, variant = variant, timeSec = timeSec)
        }
    }

    drawRealisticGrassPatch(
        cam = cam,
        xMin = -10.5f, xMax = roadEastX0 - 0.6f,
        yMin = -5.5f, yMax = wy0 - 0.35f,
        z = groundZ + 0.004f,
        tuftCount = 20,
        timeSec = timeSec,
        isRain = isRain,
        seedOffset = 101,
    )
    drawRealisticGrassPatch(
        cam = cam,
        xMin = -10.5f, xMax = wx0 - 0.4f,
        yMin = wy0, yMax = roadSouthY0 - 0.45f,
        z = groundZ + 0.004f,
        tuftCount = 16,
        timeSec = timeSec,
        isRain = isRain,
        seedOffset = 202,
    )

    val viewingFromBack = cos(cam.yawRad.toDouble()) < 0.0
    if (!viewingFromBack) {
        // Inner manicured park backdrop trees anchored firmly inside the meadow
        drawGroundedTree(-5.2f, -2.2f, groundZ + 0.006f, scale = 0.95f, variant = 0)
        drawGroundedTree(4.0f, -2.3f, groundZ + 0.006f, scale = 0.92f, variant = 2)
        drawGroundedTree(14.5f, -2.2f, groundZ + 0.006f, scale = 0.96f, variant = 3)
        drawGroundedTree(23.2f, -2.1f, groundZ + 0.006f, scale = 0.90f, variant = 1)
        drawGroundedTree(-7.6f, 4.2f, groundZ + 0.006f, scale = 0.88f, variant = 3)
        drawGroundedTree(-8.6f, 12.6f, groundZ + 0.006f, scale = 0.94f, variant = 0)
    }

    // Back architectural hedges lining the north campus courtyard
    drawRealisticHedgeRow(cam, 0.4f, wy0 - 0.55f, groundZ + 0.006f, 9.4f, 0.52f, height = 0.32f)
    drawRealisticHedgeRow(cam, 12.2f, wy0 - 0.55f, groundZ + 0.006f, 10.6f, 0.52f, height = 0.32f)

    // 5. Building cast sun shadow + ground contact AO (locks the structure firmly onto the plaza!)
    drawCastWallShadow(cam, 0f, 0f, groundZ + 0.032f, bw, bd, OfficeFloorPlan.SLAB_H + OfficeFloorPlan.WALL_H * 0.95f, strength = if (cam.isNight) 0.30f else 0.24f)
    drawIsoAoSeam(cam, -0.32f, -0.32f, groundZ + 0.034f, bw + 0.88f, bd + 0.88f, strength = if (cam.isNight) 0.42f else 0.19f)

    // 6. Calm outdoor reflection lap pool on the west terrace with 3D water depth & shimmer
    val px = -4.35f
    val py = 7.4f
    val pw = 2.45f
    val pd = 9.2f
    drawCastWallShadow(cam, px - 0.18f, py - 0.18f, groundZ + 0.03f, pw + 0.36f, pd + 0.36f, 0.14f, strength = 0.18f)
    drawIsoBox(cam, px - 0.18f, py - 0.18f, groundZ + 0.022f, pw + 0.36f, pd + 0.36f, 0.12f, Color(0xFFDDE2E8), Color(0xFFC0C6CE), Color(0xFFABB2BC), Color(0x200F172A))
    val waterShallow = (if (cam.isNight) Color(0xFF0E7490) else Color(0xFF38BDF8)).applyMood(cam)
    val waterDeep = (if (cam.isNight) Color(0xFF083344) else Color(0xFF0284C7)).applyMood(cam)
    val wp0 = cam.project(px, py, groundZ + 0.146f)
    val wp1 = cam.project(px + pw, py, groundZ + 0.146f)
    val wp2 = cam.project(px + pw, py + pd, groundZ + 0.146f)
    val wp3 = cam.project(px, py + pd, groundZ + 0.146f)
    drawIsoQuad(
        wp0, wp1, wp2, wp3,
        fill = waterDeep,
        brush = Brush.linearGradient(colors = listOf(waterDeep, waterShallow, waterDeep.shade(0.88f)), start = wp0, end = wp2),
    )
    drawLine(Color(0xFF0C4A6E).copy(alpha = 0.42f * cam.alpha), wp0, wp1, strokeWidth = 2.0f)
    drawLine(Color(0xFF0C4A6E).copy(alpha = 0.35f * cam.alpha), wp0, wp3, strokeWidth = 2.0f)

    val shimmerCol = Color.White.copy(alpha = (if (cam.isNight) 0.16f else 0.36f) * cam.alpha)
    for (i in 0..4) {
        val wave = sin((timeSec * 0.9f + i * 1.2f).toDouble()).toFloat()
        val ry = py + 1.0f + i * 1.75f + wave * 0.18f
        val r0 = cam.project(px + 0.24f + wave * 0.06f, ry, groundZ + 0.156f)
        val r1 = cam.project(px + pw - 0.24f - wave * 0.06f, ry, groundZ + 0.156f)
        drawLine(shimmerCol, r0, r1, strokeWidth = 1.6f)
    }

    // Rain puddles shimmer on plaza & avenue during rain/storm
    if (isRain) {
        val puddleCol = Color(0xFF93C5FD).copy(alpha = 0.24f * cam.alpha)
        listOf(
            Offset(4.5f, bd + 2.0f),
            Offset(14.0f, bd + 1.85f),
            Offset(bw + 1.85f, 10.5f),
            Offset(8.0f, roadSouthY0 + 1.55f),
        ).forEach { pt ->
            drawIsoShadowOval(cam, pt.x, pt.y, groundZ + 0.032f, 1.25f, 0.68f, 0.16f)
            val p = cam.project(pt.x, pt.y, groundZ + 0.036f)
            drawCircle(puddleCol, radius = (cam.unit * 0.50f).coerceAtLeast(7f), center = p)
        }
    }

    // Decorative corner bushes behind the glass building
    drawLushBushCluster(cam, -0.75f, 2.2f, groundZ + 0.026f, 0.72f, timeSec)
    drawLushBushCluster(cam, bw + 0.85f, 3.6f, groundZ + 0.026f, 0.65f, timeSec + 1.1f)
    if (viewingFromBack) {
        drawSlatePlanterTrough(cam, timeSec)
    }
}

fun DrawScope.drawParkForeground(
    cam: IsoCamera,
    timeSec: Float,
    weather: WeatherMode,
) {
    val bw = OfficeFloorPlan.BASE_W
    val bd = OfficeFloorPlan.BASE_D
    val groundZ = -0.02f
    val isRain = weather == WeatherMode.HUJAN || weather == WeatherMode.BADAI
    val minGroundTreeY = size.height * 0.31f

    if (cos(cam.yawRad.toDouble()) >= 0.0) {
        // Signature dark-slate outer planter trough along the front-left sidewalk
        drawSlatePlanterTrough(cam, timeSec)

        // Small sleek courtyard potted shrubs flanking the front-right glass facade entrance
        drawCeramicPlanter(cam, 16.0f, bd + 0.78f, 0.0f, 0.42f, 0.95f)
        drawCeramicPlanter(cam, 22.8f, bd + 0.78f, 0.0f, 0.42f, 0.92f)
        drawCeramicPlanter(cam, bw + 0.82f, 11.6f, 0.0f, 0.38f, 0.88f)
        drawCeramicPlanter(cam, bw + 0.82f, 17.0f, 0.0f, 0.38f, 0.85f)

        // Boulevard cobra-head streetlamps & LED monument anchored cleanly on terrace sidewalk
        drawRealisticStreetLamp(cam, 1.5f, bd + 2.55f, groundZ + 0.010f, armDirX = 0.25f, poleHeight = 2.95f, timeSec = timeSec, isRain = isRain)
        drawRealisticStreetLamp(cam, 14.2f, bd + 2.55f, groundZ + 0.010f, armDirX = 0.25f, poleHeight = 2.95f, timeSec = timeSec, isRain = isRain)
        drawRealisticStreetLamp(cam, bw + 2.35f, 12.2f, groundZ + 0.010f, armDirX = 1f, poleHeight = 2.95f, timeSec = timeSec, isRain = isRain)
        drawAnimatedRoadBillboard(cam, bw + 1.85f, 4.4f, groundZ + 0.010f, timeSec = timeSec, isRain = isRain)
        // Outer lawn trees seated outside the outer road curb (never inside asphalt!)
        listOf(
            Triple(-5.8f, OfficeFloorPlan.WORLD_Y_MAX + 4.5f, 2),
            Triple(10.8f, OfficeFloorPlan.WORLD_Y_MAX + 4.8f, 0),
        ).forEach { (tx, ty, variant) ->
            if (cam.project(tx, ty, groundZ + 0.006f).y >= minGroundTreeY) {
                drawRealisticTree(cam, tx, ty, groundZ + 0.006f, scale = 0.88f, variant = variant, timeSec = timeSec)
            }
        }
    } else {
        listOf(
            Triple(-5.2f, -2.2f, 0),
            Triple(4.0f, -2.3f, 2),
            Triple(14.5f, -2.2f, 3),
        ).forEach { (tx, ty, variant) ->
            if (cam.project(tx, ty, groundZ + 0.006f).y >= minGroundTreeY) {
                drawRealisticTree(cam, tx, ty, groundZ + 0.006f, scale = 0.94f, variant = variant, timeSec = timeSec)
            }
        }
    }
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
    val z = 0.005f

    drawCastWallShadow(cam, tx, ty, z + 0.006f, tw, td, 0.44f, strength = 0.22f)
    drawIsoAoSeam(cam, tx + 0.08f, ty + 0.14f, z + 0.008f, tw, td, strength = if (cam.isNight) 0.36f else 0.18f)
    drawIsoBox(cam, tx, ty, z, tw, td, 0.44f, Color(0xFF6B7280), Color(0xFF555D68), Color(0xFF424A54), Color(0x300F172A))
    drawIsoBox(cam, tx + 0.10f, ty + 0.10f, z + 0.42f, tw - 0.20f, td - 0.20f, 0.04f, Color(0xFF3E352D))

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
