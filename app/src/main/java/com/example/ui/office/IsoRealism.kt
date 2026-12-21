package com.example.ui.office

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private fun pseudoRand(seed: Int): Float {
    val x = sin(seed * 12.9898 + 78.233) * 43758.5453
    return (x - kotlin.math.floor(x)).toFloat()
}

/**
 * Casts an angled directional architectural shadow oval along +X/+Y sunlight direction.
 */
fun DrawScope.drawDirectionalShadow(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    rx: Float,
    ry: Float,
    alpha: Float = 0.16f,
    shiftScale: Float = 1.0f,
) {
    val c = cam.project(x + cam.sunShiftX * shiftScale, y + cam.sunShiftY * shiftScale, z)
    val w = rx * cam.unit * 1.55f
    val h = ry * cam.unit * 0.72f
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF0B1324).copy(alpha = alpha * cam.alpha * (if (cam.isNight) 1.35f else 1f)),
                Color(0xFF0B1324).copy(alpha = alpha * 0.45f * cam.alpha),
                Color.Transparent,
            ),
            center = c,
            radius = (w * 0.56f).coerceAtLeast(1f),
        ),
        topLeft = Offset(c.x - w * 0.5f, c.y - h * 0.5f),
        size = Size(w, h),
    )
}

/**
 * Photorealistic 3D architectural-viz botanical tree (4 distinct species via variant % 4):
 * - Dappled directional canopy ground shadow + root collar ambient occlusion
 * - Buttress roots + curved tapered trunk with 3D cylindrical bark gradient & fissure texture
 * - Multi-tier primary/secondary wood branches visible beneath & inside canopy gaps
 * - Volumetric radial-gradient foliage masses (subsurface scattering + deep underside AO)
 *   layered with crisp organic leaf-sprig silhouettes & natural wind sway!
 */
fun DrawScope.drawRealisticTree(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    scale: Float = 1.0f,
    variant: Int = 0,
    timeSec: Float = 0f,
) {
    val s = scale
    val species = ((variant % 4) + 4) % 4
    val windTime = timeSec * 1.15f + x * 0.55f + y * 0.42f
    val sway = sin(windTime.toDouble()).toFloat() * 0.026f * s
    val microGust = cos((windTime * 1.7f + variant).toDouble()).toFloat() * 0.012f * s

    val crownSpreadX = when (species) {
        0 -> 1.30f // Grand Rain Tree (Trembesi) wide umbrella
        1 -> 0.72f // Tall Cypress / Conifer spire
        2 -> 1.12f // Royal Banyan / Oak dome
        else -> 1.18f // Layered Ketapang pagoda
    }
    val heightMul = when (species) {
        1 -> 1.38f
        0 -> 1.06f
        else -> 1.12f
    }

    // 1. Dappled directional cast canopy shadow + deep root collar occlusion
    drawDirectionalShadow(
        cam, x, y, z + 0.012f,
        rx = 1.18f * s * crownSpreadX,
        ry = 0.88f * s * crownSpreadX * 0.85f,
        alpha = 0.22f,
        shiftScale = 1.30f * s,
    )
    drawIsoShadowOval(cam, x, y, z + 0.016f, rx = 0.34f * s, ry = 0.26f * s, alpha = 0.30f)

    // 2. Sculpted 3D trunk with buttress roots, cylindrical bark shading & bark grain fissures
    val barkDark = Color(0xFF332116).applyMood(cam)
    val barkMid = Color(0xFF5A3F2B).applyMood(cam)
    val barkLit = Color(0xFF846042).applyMood(cam)

    val base = cam.project(x, y, z)
    val midTrunk = cam.project(x + sway * 0.18f, y, z + 0.48f * s * heightMul)
    val fork = cam.project(x + sway * 0.36f, y, z + 0.92f * s * heightMul)

    val trunkW = (cam.unit * 0.155f * s).coerceAtLeast(3.0f)
    val flareW = trunkW * 1.85f

    // Root buttress flares gripping earth
    val rootL = cam.project(x - 0.18f * s, y + 0.12f * s, z + 0.01f)
    val rootR = cam.project(x + 0.18f * s, y - 0.10f * s, z + 0.01f)
    drawLine(barkDark, Offset(midTrunk.x - trunkW * 0.35f, midTrunk.y), rootL, strokeWidth = (trunkW * 0.46f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
    drawLine(barkDark, Offset(midTrunk.x + trunkW * 0.35f, midTrunk.y), rootR, strokeWidth = (trunkW * 0.42f).coerceAtLeast(1.8f), cap = StrokeCap.Round)

    // Main curved trunk silhouette filled with 3D cylindrical bark gradient
    val trunkPath = Path().apply {
        moveTo(base.x - flareW * 0.46f, base.y + 1.5f)
        quadraticTo(midTrunk.x - trunkW * 0.46f, midTrunk.y, fork.x - trunkW * 0.30f, fork.y)
        lineTo(fork.x + trunkW * 0.30f, fork.y)
        quadraticTo(midTrunk.x + trunkW * 0.48f, midTrunk.y, base.x + flareW * 0.46f, base.y + 1.5f)
        close()
    }
    drawPath(
        path = trunkPath,
        brush = Brush.horizontalGradient(
            colors = listOf(barkLit, barkMid, barkDark),
            startX = base.x - flareW * 0.5f,
            endX = base.x + flareW * 0.5f,
        ),
    )

    // Subtle organic bark fissures along trunk
    for (fi in -1..1) {
        val fxOff = fi * trunkW * 0.20f
        drawLine(
            color = barkDark.copy(alpha = 0.55f * cam.alpha),
            start = Offset(base.x + fxOff * 1.3f, base.y - trunkW * 0.2f),
            end = Offset(fork.x + fxOff * 0.7f, fork.y + trunkW * 0.3f),
            strokeWidth = (trunkW * 0.11f).coerceAtLeast(0.8f),
            cap = StrokeCap.Round,
        )
    }

    // Multi-tier primary & secondary limbs spreading into canopy
    val limbSpread = crownSpreadX * 0.46f * s
    val limbTargets = listOf(
        Triple(-0.62f * limbSpread, 0.24f * s, 1.32f * s * heightMul),
        Triple(0.58f * limbSpread, -0.22f * s, 1.36f * s * heightMul),
        Triple(-0.18f * limbSpread, -0.34f * s, 1.48f * s * heightMul),
        Triple(0.24f * limbSpread, 0.32f * s, 1.42f * s * heightMul),
    )
    val brW = (trunkW * 0.42f).coerceAtLeast(1.4f)
    limbTargets.forEachIndexed { li, (lx, ly, lz) ->
        val pEnd = cam.project(x + lx + sway * 0.75f, y + ly, z + lz)
        val pCtrl = Offset((fork.x + pEnd.x) * 0.5f, (fork.y + pEnd.y) * 0.5f + cam.unit * 0.08f * s)
        val bPath = Path().apply {
            moveTo(fork.x, fork.y + 1f)
            quadraticTo(pCtrl.x, pCtrl.y, pEnd.x, pEnd.y)
        }
        drawPath(bPath, color = if (li % 2 == 0) barkDark else barkMid, style = Stroke(width = brW * (1f - li * 0.08f), cap = StrokeCap.Round))
        // Sub-twig fork
        val twig = cam.project(x + lx * 1.32f + sway, y + ly * 1.15f, z + lz + 0.18f * s)
        drawLine(barkDark, pEnd, twig, strokeWidth = (brW * 0.52f).coerceAtLeast(1.0f), cap = StrokeCap.Round)
    }

    // 3. Botanical 5-stop volumetric leaf palettes per species (deep shadow AO -> vibrant subsurface sunlit tips)
    val palettes = listOf(
        // 0: Tropical Rain Tree (rich deep forest to sunlit lime-emerald)
        listOf(Color(0xFF0E2914), Color(0xFF1A431E), Color(0xFF2D692C), Color(0xFF4F933D), Color(0xFF83C254)),
        // 1: Tall Cypress / Pine (cool deep evergreen to crisp sage-pine highlight)
        listOf(Color(0xFF0B241A), Color(0xFF153B2B), Color(0xFF235B3F), Color(0xFF3A7E54), Color(0xFF64A974)),
        // 2: Royal Oak / Banyan (warm golden-olive lush woodland foliage)
        listOf(Color(0xFF172E11), Color(0xFF264D1A), Color(0xFF3E7226), Color(0xFF659B38), Color(0xFF9AC754)),
        // 3: Architectural Ketapang (vibrant jade-emerald layered canopy)
        listOf(Color(0xFF0E2A1A), Color(0xFF1A472A), Color(0xFF2B6F3E), Color(0xFF489752), Color(0xFF79C46B)),
    )
    val pal = palettes[species].map { it.applyMood(cam) }

    val crownCenter = cam.project(x + sway, y, z + 1.46f * s * heightMul)
    val crownR = cam.unit * 0.72f * s

    // Helper: soft volumetric gradient foliage cluster + crisp protruding leaf-sprig teeth
    fun drawVolumetricFoliageMass(
        cx: Float,
        cy: Float,
        r: Float,
        coreColor: Color,
        rimColor: Color,
        deepColor: Color,
        seed: Int,
        drawLeafTeeth: Boolean,
    ) {
        val jx = (pseudoRand(seed + 1) - 0.5f) * r * 0.25f
        val jy = (pseudoRand(seed + 2) - 0.5f) * r * 0.20f
        val center = Offset(cx + jx, cy + jy)

        // Volumetric subsurface radial shading (brighter top-left core fading softly to deeper edge)
        val gradCenter = Offset(center.x - r * 0.26f, center.y - r * 0.28f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(rimColor, coreColor, deepColor.copy(alpha = 0.88f * cam.alpha), Color.Transparent),
                center = gradCenter,
                radius = r * 1.18f,
            ),
            radius = r * 1.18f,
            center = center,
        )

        // Organic pointed leaf-sprig silhouettes breaking circularity along canopy edge!
        if (drawLeafTeeth && r > 3.5f) {
            val teeth = 4
            for (ti in 0 until teeth) {
                val ang = pseudoRand(seed + ti * 11) * (2.0 * PI).toFloat()
                val tipDist = r * (0.98f + pseudoRand(seed + ti * 13) * 0.34f)
                val lx = center.x + cos(ang) * tipDist
                val ly = center.y + sin(ang) * tipDist * 0.85f
                val perpX = -sin(ang) * r * 0.28f
                val perpY = cos(ang) * r * 0.24f
                val baseX = center.x + cos(ang) * r * 0.42f
                val baseY = center.y + sin(ang) * r * 0.36f
                val leafPath = Path().apply {
                    moveTo(baseX - perpX, baseY - perpY)
                    lineTo(lx, ly)
                    lineTo(baseX + perpX, baseY + perpY)
                    close()
                }
                drawPath(leafPath, color = (if (sin(ang) < 0f) rimColor else coreColor).copy(alpha = 0.86f * cam.alpha))
            }
        }
    }

    // 4. Generate 56 deterministic 3D foliage clusters shaped accurately to each botanical species
    val seedBase = species * 137 + variant * 59 + (x * 19f + y * 31f).toInt()
    val clusterCount = 56
    val clusters = (0 until clusterCount).map { i ->
        val u = pseudoRand(seedBase + i * 7)
        val v = pseudoRand(seedBase + i * 7 + 1)
        val w = pseudoRand(seedBase + i * 7 + 2)
        val angle = u * (2.0 * PI).toFloat()

        val (ox, oy, hOffset, rFactor) = when (species) {
            1 -> {
                // Tall tapered Cypress / Pine boughs (narrower at top, wider skirt lower down)
                val tier = i.toFloat() / clusterCount
                val coneWidth = (1f - tier * 0.72f) * 0.95f + 0.14f
                val spr = (0.18f + v * 0.82f) * coneWidth
                val px = cos(angle) * spr * crownR * crownSpreadX
                val py = sin(angle) * spr * crownR * 0.62f + (0.48f - tier * 1.38f) * crownR
                val sz = (0.20f + (1f - tier * 0.4f) * 0.14f)
                listOf(px, py, 0f, sz)
            }
            3 -> {
                // Sculpted 3-tier Ketapang / Pagoda umbrella layers
                val tierIdx = i % 3
                val tierSpread = when (tierIdx) {
                    0 -> 1.12f
                    1 -> 0.86f
                    else -> 0.56f
                }
                val tierZOff = when (tierIdx) {
                    0 -> 0.24f * crownR
                    1 -> -0.14f * crownR
                    else -> -0.48f * crownR
                }
                val spr = (0.25f + v * 0.75f) * tierSpread
                val px = cos(angle) * spr * crownR * crownSpreadX
                val py = sin(angle) * spr * crownR * 0.54f + tierZOff + (w - 0.5f) * crownR * 0.12f
                listOf(px, py, 0f, 0.21f + pseudoRand(seedBase + i * 11) * 0.11f)
            }
            else -> {
                // Broad sculptural dome / Rain-tree umbrella crown
                val spr = 0.20f + v * 0.80f
                val px = cos(angle) * spr * crownR * crownSpreadX
                val py = sin(angle) * spr * crownR * 0.68f - (1f - spr * 0.62f) * crownR * 0.46f + (w - 0.5f) * crownR * 0.34f
                listOf(px, py, 0f, 0.20f + pseudoRand(seedBase + i * 9) * 0.15f)
            }
        }

        val gustBias = ((-oy / crownR).coerceIn(0f, 1.5f)) * microGust * cam.unit * 0.5f
        val px = crownCenter.x + ox + gustBias
        val py = crownCenter.y + oy + hOffset
        val lightScore = ((-ox / (crownR * crownSpreadX)) * 0.46f + (-oy / crownR) * 0.66f + 0.52f).coerceIn(0f, 1f)
        val sizeR = crownR * rFactor
        Triple(Offset(px, py), sizeR, lightScore) to i
    }.sortedBy { it.first.first.y }

    // Pass A: Deep underside canopy shadow occlusion (gives rich 3D volume!)
    clusters.forEach { (data, idx) ->
        val (pos, r, light) = data
        if (light < 0.48f) {
            drawVolumetricFoliageMass(
                cx = pos.x + r * 0.10f,
                cy = pos.y + r * 0.20f,
                r = r * 1.08f,
                coreColor = pal[0],
                rimColor = pal[1],
                deepColor = pal[0],
                seed = seedBase + idx,
                drawLeafTeeth = false,
            )
        }
    }

    // Pass B: Core volumetric foliage clusters with directional sun lighting & leafy edges
    clusters.forEach { (data, idx) ->
        val (pos, r, light) = data
        val (core, rim, deep) = when {
            light < 0.28f -> Triple(pal[1], pal[2], pal[0])
            light < 0.55f -> Triple(pal[2], pal[3], pal[1])
            light < 0.80f -> Triple(pal[3], pal[4], pal[2])
            else -> Triple(pal[4], pal[4].mixWith(Color(0xFFFEF08A), 0.18f), pal[3])
        }
        drawVolumetricFoliageMass(
            cx = pos.x,
            cy = pos.y,
            r = r,
            coreColor = core,
            rimColor = rim,
            deepColor = deep,
            seed = seedBase + idx * 3,
            drawLeafTeeth = (idx % 2 == 0) || light > 0.62f,
        )
    }

    // Pass C: Subtle hanging Banyan aerial roots on variant 2 for tropical authenticity
    if (species == 2) {
        val rootCol = barkDark.copy(alpha = 0.52f * cam.alpha)
        listOf(-0.42f, 0.36f).forEach { rx ->
            val rTop = cam.project(x + rx * s * 0.8f + sway * 0.6f, y + 0.12f * s, z + 1.10f * s)
            val rBot = cam.project(x + rx * s * 0.85f + sway * 0.3f, y + 0.14f * s, z + 0.28f * s)
            drawLine(rootCol, rTop, rBot, strokeWidth = (cam.unit * 0.025f).coerceAtLeast(1.0f), cap = StrokeCap.Round)
        }
    }
}

/**
 * Sculpted architectural boxwood hedge inside crisp concrete curb planter
 * with rich micro-leaf texture covering top & visible front faces.
 */
fun DrawScope.drawRealisticHedgeRow(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    dx: Float,
    dy: Float,
    height: Float = 0.36f,
) {
    // Low crisp concrete architectural curb planter
    drawIsoBox(
        cam = cam,
        x = x, y = y, z = z,
        dx = dx, dy = dy, dz = 0.13f,
        topColor = Color(0xFFECEAE6),
        leftColor = Color(0xFFD6D3CD),
        rightColor = Color(0xFFBFBBB3),
        strokeColor = Color(0x160F172A),
    )
    // Dark garden soil strip visible inside curb rim
    drawIsoBox(
        cam = cam,
        x = x + 0.03f, y = y + 0.03f, z = z + 0.125f,
        dx = (dx - 0.06f).coerceAtLeast(0.08f),
        dy = (dy - 0.06f).coerceAtLeast(0.08f),
        dz = 0.025f,
        topColor = Color(0xFF3E2D20),
        drawLeft = false, drawRight = false,
    )
    // Structured trimmed core mass
    drawIsoBox(
        cam = cam,
        x = x + 0.055f, y = y + 0.055f, z = z + 0.13f,
        dx = (dx - 0.11f).coerceAtLeast(0.08f),
        dy = (dy - 0.11f).coerceAtLeast(0.08f),
        dz = height * 0.78f,
        topColor = Color(0xFF336F2E),
        leftColor = Color(0xFF235224),
        rightColor = Color(0xFF1A3E1C),
    )

    // Dense organic micro-leaf texture across the whole boxwood strip
    val isAlongX = dx >= dy
    val len = if (isAlongX) dx else dy
    val steps = (len / 0.28f).toInt().coerceAtLeast(3)
    val cDark = Color(0xFF1D4620).applyMood(cam)
    val cMid = Color(0xFF316E2E).applyMood(cam)
    val cLit = Color(0xFF53963F).applyMood(cam)
    val cTip = Color(0xFF83C054).applyMood(cam)

    for (i in 0..steps) {
        val f = (i.toFloat() / steps).coerceIn(0.03f, 0.97f)
        val jitter = (pseudoRand(i * 19 + (x * 7).toInt()) - 0.5f) * 0.08f
        val hx = if (isAlongX) x + dx * f else x + dx * 0.5f + jitter
        val hy = if (isAlongX) y + dy * 0.5f + jitter else y + dy * f
        val rBase = (cam.unit * (0.12f + pseudoRand(i * 13) * 0.05f)).coerceAtLeast(1.8f)

        // Side occlusion tuft
        val pSide = cam.project(hx + (if (isAlongX) 0f else 0.10f), hy + (if (isAlongX) 0.10f else 0f), z + 0.13f + height * 0.42f)
        drawCircle(cDark, radius = rBase * 1.05f, center = pSide)
        drawCircle(cMid, radius = rBase * 0.85f, center = Offset(pSide.x - rBase * 0.12f, pSide.y - rBase * 0.24f))

        // Upper sunlit canopy tuft
        val pTop = cam.project(hx, hy, z + 0.13f + height * (0.78f + pseudoRand(i * 23) * 0.14f))
        drawCircle(cMid, radius = rBase * 0.98f, center = pTop)
        drawCircle(cLit, radius = rBase * 0.72f, center = Offset(pTop.x - rBase * 0.16f, pTop.y - rBase * 0.18f))
        if (i % 2 == 0) {
            drawCircle(cTip, radius = rBase * 0.36f, center = Offset(pTop.x - rBase * 0.28f, pTop.y - rBase * 0.26f))
        }
    }
}

/**
 * Naturalistic swaying 3D isometric grass turf with mossy soil variations, multi-blade swaying tufts,
 * sunlit blade tips, and occasional tiny meadow wildflowers.
 */
fun DrawScope.drawRealisticGrassPatch(
    cam: IsoCamera,
    xMin: Float,
    xMax: Float,
    yMin: Float,
    yMax: Float,
    z: Float,
    tuftCount: Int,
    timeSec: Float,
    isRain: Boolean = false,
    bladeHeightScale: Float = 1.0f,
    includeFlowers: Boolean = true,
    seedOffset: Int = 0,
    skipRegion: ((Float, Float) -> Boolean)? = null,
) {
    val spanX = (xMax - xMin).coerceAtLeast(0.1f)
    val spanY = (yMax - yMin).coerceAtLeast(0.1f)

    val soilShade = (if (isRain) Color(0xFF284722) else Color(0xFF356328)).applyMood(cam)
    val mossMid = (if (isRain) Color(0xFF355F2C) else Color(0xFF4B8435)).applyMood(cam)
    val bladeBase = (if (isRain) Color(0xFF2E5826) else Color(0xFF3D752D)).applyMood(cam)
    val bladeMid = (if (isRain) Color(0xFF457B3A) else Color(0xFF5CA242)).applyMood(cam)
    val bladeTip = (if (isRain) Color(0xFF5F9A4E) else Color(0xFF88C858)).applyMood(cam)

    val windAmp = if (isRain) 0.10f else 0.055f
    val windSpeed = if (isRain) 3.8f else 2.2f
    val bladeStroke = (cam.unit * 0.036f * bladeHeightScale).coerceIn(0.9f, 2.6f)

    // Pass 1: Soft organic moss & clover variation patches across ground plane
    val patchCount = (tuftCount / 3).coerceAtLeast(4)
    for (pi in 0 until patchCount) {
        val s = seedOffset + pi * 29 + 7
        val gx = xMin + pseudoRand(s) * spanX
        val gy = yMin + pseudoRand(s + 1) * spanY
        if (skipRegion != null && skipRegion(gx, gy)) continue
        val p = cam.project(gx, gy, z + 0.002f)
        val r = (cam.unit * (0.28f + pseudoRand(s + 2) * 0.42f) * bladeHeightScale).coerceAtLeast(3.5f)
        val col = if (pi % 2 == 0) soilShade else mossMid
        drawOval(
            color = col.copy(alpha = 0.34f * cam.alpha),
            topLeft = Offset(p.x - r * 1.25f, p.y - r * 0.56f),
            size = Size(r * 2.5f, r * 1.12f),
        )
    }

    // Pass 2: Individual wind-swaying grass blade tufts (3 layered blades per clump)
    val flowerColors = listOf(Color(0xFFFFFBEB), Color(0xFFFDE047), Color(0xFFE9D5FF))
    for (ti in 0 until tuftCount) {
        val s = seedOffset + ti * 37 + 19
        val gx = xMin + pseudoRand(s) * spanX
        val gy = yMin + pseudoRand(s + 1) * spanY
        if (skipRegion != null && skipRegion(gx, gy)) continue

        val hScale = (0.75f + pseudoRand(s + 2) * 0.58f) * bladeHeightScale
        val gust = sin((timeSec * windSpeed + gx * 0.42f + gy * 0.31f + ti * 0.17f).toDouble()).toFloat() * windAmp

        // 3 blades fanning outward from root clump
        for (bi in -1..1) {
            val spreadX = bi * 0.065f + (pseudoRand(s + 5 + bi) - 0.5f) * 0.03f
            val spreadY = (bi * 0.045f) + (pseudoRand(s + 9 + bi) - 0.5f) * 0.03f
            val bh = (0.14f + (1 - kotlin.math.abs(bi)) * 0.06f) * hScale
            val root = cam.project(gx + bi * 0.018f, gy, z + 0.004f)
            val tip = cam.project(gx + spreadX + gust * (0.8f + bi * 0.15f), gy + spreadY + gust * 0.35f, z + bh)
            val mid = Offset((root.x + tip.x) * 0.5f, (root.y + tip.y) * 0.5f)
            val colLower = if (bi == 0) bladeMid else bladeBase
            val colUpper = if (bi == 0) bladeTip else bladeMid
            drawLine(colLower, root, mid, strokeWidth = bladeStroke, cap = StrokeCap.Round)
            drawLine(colUpper, mid, tip, strokeWidth = (bladeStroke * 0.78f).coerceAtLeast(0.8f), cap = StrokeCap.Round)
        }

        // Occasional delicate meadow wildflowers nestled inside tufts
        if (includeFlowers && ti % 7 == 0) {
            val fp = cam.project(gx + gust * 0.5f, gy, z + 0.16f * hScale)
            val fr = (cam.unit * 0.042f * bladeHeightScale).coerceIn(1.2f, 2.8f)
            drawCircle(flowerColors[ti % flowerColors.size].applyMood(cam), radius = fr, center = fp)
        }
    }
}

/**
 * Animated moving architectural roadside digital LED billboard monument:
 * - Anchored onto a concrete curb plinth beside the asphalt avenue
 * - Motorized spinning/pulsing rooftop neon crest & 3 gooseneck floodlights
 * - Chasing LED border dots & smooth 3D-skewed animated marquee text ("Museng Clone" / "By Griez")
 * - Automatically faces the viewer from any 0..360° camera orbit angle!
 */
fun DrawScope.drawAnimatedRoadBillboard(
    cam: IsoCamera,
    x: Float,
    y: Float,
    groundZ: Float,
    timeSec: Float,
    isRain: Boolean = false,
) {
    val dx = 0.42f
    val dy = 5.40f
    val pillarBotZ = groundZ
    val screenBotZ = groundZ + 1.48f
    val screenH = 2.55f
    val screenTopZ = screenBotZ + screenH

    // 1. Ground concrete curb plinth + cast ground ambient shadow
    drawIsoShadowOval(cam, x + dx * 0.5f + 0.25f, y + dy * 0.5f + 0.20f, groundZ + 0.006f, 0.95f, dy * 0.56f, 0.24f)
    drawIsoBox(
        cam = cam,
        x = x - 0.24f, y = y + 0.20f, z = pillarBotZ,
        dx = dx + 0.48f, dy = dy - 0.40f, dz = 0.22f,
        topColor = Color(0xFFE2E8F0), leftColor = Color(0xFFCBD5E1), rightColor = Color(0xFF94A3B8),
        strokeColor = Color(0x280F172A),
    )

    // 2. Dual heavy-duty steel support columns + structural horizontal truss
    val pillarCol = Color(0xFF475569)
    listOf(y + 0.95f, y + dy - 1.25f).forEach { py ->
        drawIsoBox(cam, x + 0.06f, py, pillarBotZ + 0.22f, 0.30f, 0.30f, 1.32f, pillarCol.shade(1.1f), pillarCol, pillarCol.shade(0.75f))
    }
    drawIsoBox(cam, x + 0.12f, y + 0.95f, screenBotZ - 0.24f, 0.18f, dy - 1.90f, 0.14f, Color(0xFF334155))

    // 3. Sleek dark metallic LED billboard cabinet frame
    drawIsoBox(
        cam = cam,
        x = x, y = y, z = screenBotZ,
        dx = dx, dy = dy, dz = screenH,
        topColor = Color(0xFF1E293B),
        leftColor = Color(0xFF0F172A),
        rightColor = Color(0xFF172554),
        strokeColor = Color(0xAA38BDF8),
        strokeWidth = 1.4f,
    )

    // 4. Motorized rotating kinetic neon crest rotating continuously on top of the billboard!
    val crestSpin = timeSec * 1.45f
    val crestCx = x + dx * 0.5f
    val crestCy = y + dy * 0.5f
    val crestBaseZ = screenTopZ
    drawIsoBox(cam, crestCx - 0.10f, crestCy - 0.10f, crestBaseZ, 0.20f, 0.20f, 0.28f, Color(0xFF64748B))
    val crestR = 0.68f
    val cOffX = cos(crestSpin.toDouble()).toFloat() * crestR * 0.45f
    val cOffY = sin(crestSpin.toDouble()).toFloat() * crestR
    val cP0 = cam.project(crestCx - cOffX, crestCy - cOffY, crestBaseZ + 0.32f)
    val cP1 = cam.project(crestCx + cOffX, crestCy + cOffY, crestBaseZ + 0.32f)
    val cTop = cam.project(crestCx, crestCy, crestBaseZ + 0.68f)
    val pulseHue = (sin((timeSec * 3.0f).toDouble()).toFloat() * 0.5f + 0.5f)
    val crestCol = Color(0xFF38BDF8).mixWith(Color(0xFFA855F7), pulseHue).copy(alpha = 0.92f * cam.alpha)
    drawLine(crestCol, cP0, cTop, strokeWidth = 2.6f, cap = StrokeCap.Round)
    drawLine(crestCol, cP1, cTop, strokeWidth = 2.6f, cap = StrokeCap.Round)
    drawLine(Color(0xFFFBBF24).copy(alpha = 0.95f * cam.alpha), cP0, cP1, strokeWidth = 2.8f, cap = StrokeCap.Round)
    drawCircle(Color.White.copy(alpha = 0.92f * cam.alpha), radius = (cam.unit * 0.065f).coerceAtLeast(2.0f), center = cTop)

    // 5. Overhead gooseneck LED floodlight brackets illuminating billboard
    listOf(y + 1.0f, y + dy * 0.5f, y + dy - 1.0f).forEach { ly ->
        val armRoot = cam.project(x + dx, ly, screenTopZ + 0.02f)
        val armTip = cam.project(x + dx + 0.48f, ly, screenTopZ + 0.24f)
        drawLine(Color(0xFF94A3B8).applyMood(cam), armRoot, armTip, strokeWidth = 1.8f, cap = StrokeCap.Round)
        drawCircle(
            color = (if (cam.isNight || isRain) Color(0xFFFEF08A) else Color(0xFFE2E8F0)).copy(alpha = cam.alpha),
            radius = (cam.unit * 0.06f).coerceAtLeast(1.8f),
            center = armTip,
        )
    }

    // 6. Pick whichever wide face (+X or -X) faces closer to camera so 360° orbit ALWAYS keeps text facing viewer!
    val depthPosX = cam.depthOf(x + dx, y + dy * 0.5f)
    val depthNegX = cam.depthOf(x, y + dy * 0.5f)
    val faceX = if (depthPosX >= depthNegX) x + dx + 0.015f else x - 0.015f

    val insetY = 0.22f
    val insetZ = 0.20f
    val pA_top = cam.project(faceX, y + insetY, screenTopZ - insetZ)
    val pB_top = cam.project(faceX, y + dy - insetY, screenTopZ - insetZ)
    val pA_bot = cam.project(faceX, y + insetY, screenBotZ + insetZ)
    val pB_bot = cam.project(faceX, y + dy - insetY, screenBotZ + insetZ)

    val (pTL, pTR, pBL, pBR) = if (pA_top.x <= pB_top.x) {
        listOf(pA_top, pB_top, pA_bot, pB_bot)
    } else {
        listOf(pB_top, pA_top, pB_bot, pA_bot)
    }

    val screenW = pTR.x - pTL.x
    val screenH_px = (pBL.y - pTL.y).coerceAtLeast(4f)
    if (screenW <= 6f) return

    // Illuminated night/rain digital billboard reflection onto asphalt & turf below
    if (cam.isNight || isRain) {
        val groundGlow = cam.project(faceX + (if (depthPosX >= depthNegX) 0.55f else -0.55f), y + dy * 0.5f, groundZ + 0.04f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF38BDF8).copy(alpha = 0.28f * cam.alpha), Color(0xFF6366F1).copy(alpha = 0.12f * cam.alpha), Color.Transparent),
                center = groundGlow,
                radius = (cam.unit * 2.4f).coerceAtLeast(24f),
            ),
            radius = (cam.unit * 2.4f).coerceAtLeast(24f),
            center = groundGlow,
        )
    }

    // Glowing dark obsidian LED screen surface
    val screenPath = Path().apply {
        moveTo(pTL.x, pTL.y)
        lineTo(pTR.x, pTR.y)
        lineTo(pBR.x, pBR.y)
        lineTo(pBL.x, pBL.y)
        close()
    }
    drawPath(
        path = screenPath,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF070B1E), Color(0xFF171E47), Color(0xFF0C1532)),
            start = pTL,
            end = pBR,
        ),
        alpha = cam.alpha,
    )
    drawPath(screenPath, color = Color(0xFF38BDF8).copy(alpha = 0.72f * cam.alpha), style = Stroke(width = 1.6f))

    // Animated chasing LED perimeter bulbs along top & bottom edges of screen
    val chasePhase = timeSec * 5.2f
    for (ci in 0..11) {
        val t = ci / 11f
        val bulbGlow = (sin((chasePhase - ci * 0.65f).toDouble()).toFloat() * 0.5f + 0.5f)
        val col = if (ci % 2 == 0) Color(0xFF38BDF8) else Color(0xFFFBBF24)
        val topDot = Offset(pTL.x + (pTR.x - pTL.x) * t, pTL.y + (pTR.y - pTL.y) * t)
        val botDot = Offset(pBL.x + (pBR.x - pBL.x) * t, pBL.y + (pBR.y - pBL.y) * t)
        drawCircle(col.copy(alpha = (0.35f + bulbGlow * 0.65f) * cam.alpha), radius = (cam.unit * 0.036f).coerceIn(1.2f, 2.5f), center = topDot)
        drawCircle(col.copy(alpha = (0.35f + (1f - bulbGlow) * 0.65f) * cam.alpha), radius = (cam.unit * 0.036f).coerceIn(1.2f, 2.5f), center = botDot)
    }

    // Clipped 3D-skewed animated LED screen interior ("Museng Clone" + "By Griez")
    val slope = ((pTR.y - pTL.y) / screenW).coerceIn(-0.92f, 0.92f)
    drawIntoCanvas { canvas ->
        val clipPath = android.graphics.Path().apply {
            moveTo(pTL.x, pTL.y)
            lineTo(pTR.x, pTR.y)
            lineTo(pBR.x, pBR.y)
            lineTo(pBL.x, pBL.y)
            close()
        }
        canvas.nativeCanvas.save()
        canvas.nativeCanvas.clipPath(clipPath)
        canvas.nativeCanvas.translate(pTL.x, pTL.y)
        canvas.nativeCanvas.skew(0f, slope)

        // Animated sweeping cyan-purple aurora ribbon inside LED display
        val sweepPos = ((timeSec * 0.42f) % 1.4f - 0.2f) * screenW
        val wavePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.LinearGradient(
                sweepPos - screenW * 0.30f, 0f,
                sweepPos + screenW * 0.30f, screenH_px,
                intArrayOf(0x0038BDF8, 0x4438BDF8, 0x55A855F7, 0x00A855F7),
                null,
                android.graphics.Shader.TileMode.CLAMP,
            )
        }
        canvas.nativeCanvas.drawRect(0f, 0f, screenW, screenH_px, wavePaint)

        // Subtle horizontal animated spectrum equalizer bars along bottom edge
        val barPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x5538BDF8
        }
        val barCount = 18
        val barGap = screenW / barCount.toFloat()
        for (bi in 0 until barCount) {
            val bh = screenH_px * (0.06f + 0.10f * (sin((timeSec * 4.5f + bi * 0.7f).toDouble()).toFloat() * 0.5f + 0.5f))
            canvas.nativeCanvas.drawRect(
                bi * barGap + barGap * 0.2f,
                screenH_px - bh,
                (bi + 1) * barGap - barGap * 0.2f,
                screenH_px,
                barPaint,
            )
        }

        // Smooth continuous animated marquee text ("Museng Clone" + "By Griez")
        val titleSize = (screenH_px * 0.27f).coerceIn(8f, 34f)
        val subSize = (screenH_px * 0.19f).coerceIn(6.5f, 24f)

        val titlePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = titleSize
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            textAlign = android.graphics.Paint.Align.CENTER
            alpha = (cam.alpha * 255).toInt()
            setShadowLayer(4f, 0f, 0f, 0xFF38BDF8.toInt())
        }
        val subPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFBBF24.toInt()
            textSize = subSize
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            textAlign = android.graphics.Paint.Align.CENTER
            alpha = (cam.alpha * 255).toInt()
            setShadowLayer(3f, 0f, 0f, 0xFFF59E0B.toInt())
        }

        val titleStr = "Museng Clone"
        val subStr = "By Griez"
        val titleW = titlePaint.measureText(titleStr)
        val cycleW = maxOf(screenW * 1.15f, titleW + screenW * 0.45f)
        val scrollOff = (timeSec * (screenW * 0.34f)) % cycleW
        val bobY = sin((timeSec * 2.6f).toDouble()).toFloat() * (screenH_px * 0.032f)

        // Draw seamless looping marquee copies so text is ALWAYS cleanly visible while gliding smoothly!
        for (copy in 0..1) {
            val cx = screenW * 0.5f - scrollOff + copy * cycleW
            if (cx + titleW * 0.6f >= -20f && cx - titleW * 0.6f <= screenW + 20f) {
                val yTitle = screenH_px * 0.42f + bobY
                val ySub = screenH_px * 0.72f + bobY * 0.7f
                canvas.nativeCanvas.drawText(titleStr, cx, yTitle, titlePaint)
                canvas.nativeCanvas.drawText(subStr, cx, ySub, subPaint)
            }
        }

        canvas.nativeCanvas.restore()
    }
}

/**
 * Photorealistic 3D architectural cobra-head streetlamp:
 * - Ground contact AO & sun-angled directional pole/luminaire cast shadow
 * - Concrete anchor pedestal + bolted cast-iron collar & inspection hatch
 * - Tapered 3D cylindrical gunmetal steel mast with brushed specular rim & stepped ring collars
 * - Curved gooseneck cantilever arm with structural diagonal brace & die-cast cobra-head LED luminaire
 * - Volumetric atmospheric light cone, warm amber LED bloom & wet-asphalt specular pool at night/dusk/rain
 */
fun DrawScope.drawRealisticStreetLamp(
    cam: IsoCamera,
    x: Float,
    y: Float,
    groundZ: Float,
    armDirX: Float = 1f,
    poleHeight: Float = 3.22f,
    timeSec: Float = 0f,
    isRain: Boolean = false,
) {
    val lightIntensity = when {
        cam.isNight -> 1.0f
        isRain -> 0.78f
        cam.warmTint > 0.22f || cam.coolTint > 0.22f -> 0.52f
        else -> 0f
    }

    val armReach = 1.08f
    val lampX = x + armDirX * armReach
    val headZ = groundZ + poleHeight + 0.18f

    // 1. Ground contact AO + daytime angled cast shadow on pavement/asphalt
    drawIsoShadowOval(cam, x, y, groundZ + 0.011f, rx = 0.34f, ry = 0.26f, alpha = 0.26f)
    if (!cam.isNight && !isRain) {
        val shBase = cam.project(x, y, groundZ + 0.013f)
        val shTipX = x + cam.sunShiftX * 2.45f
        val shTipY = y + cam.sunShiftY * 2.45f
        val shTip = cam.project(shTipX, shTipY, groundZ + 0.013f)
        val shArm = cam.project(shTipX + armDirX * 0.72f, shTipY + 0.12f, groundZ + 0.013f)
        val shadowCol = Color(0xFF0F172A).copy(alpha = 0.17f * cam.alpha)
        drawLine(shadowCol, shBase, shTip, strokeWidth = (cam.unit * 0.08f).coerceAtLeast(2.0f), cap = StrokeCap.Round)
        drawLine(shadowCol, shTip, shArm, strokeWidth = (cam.unit * 0.055f).coerceAtLeast(1.5f), cap = StrokeCap.Round)
        drawIsoShadowOval(cam, shTipX + armDirX * 0.78f, shTipY + 0.12f, groundZ + 0.013f, rx = 0.24f, ry = 0.14f, alpha = 0.14f)
    }

    // 2. Volumetric asphalt light pool & wet-street rain reflection BEFORE drawing pole over it
    val groundSpot = cam.project(lampX, y, groundZ + 0.016f)
    val lensCenter = cam.project(lampX, y, headZ - 0.06f)
    if (lightIntensity > 0f) {
        val outerR = (cam.unit * 2.65f).coerceAtLeast(28f)
        val innerR = (cam.unit * 1.15f).coerceAtLeast(13f)
        // Wide warm amber illumination pool on asphalt road
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFDE68A).copy(alpha = 0.28f * lightIntensity * cam.alpha),
                    Color(0xFFF59E0B).copy(alpha = 0.12f * lightIntensity * cam.alpha),
                    Color.Transparent,
                ),
                center = groundSpot,
                radius = outerR,
            ),
            topLeft = Offset(groundSpot.x - outerR, groundSpot.y - outerR * 0.56f),
            size = Size(outerR * 2f, outerR * 1.12f),
        )
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFFBEB).copy(alpha = 0.34f * lightIntensity * cam.alpha),
                    Color(0xFFFBBF24).copy(alpha = 0.14f * lightIntensity * cam.alpha),
                    Color.Transparent,
                ),
                center = groundSpot,
                radius = innerR,
            ),
            topLeft = Offset(groundSpot.x - innerR, groundSpot.y - innerR * 0.56f),
            size = Size(innerR * 2f, innerR * 1.12f),
        )

        // Wet asphalt shimmer streaks when raining
        if (isRain) {
            for (ri in -2..2) {
                val shimmer = 0.45f + 0.55f * (sin((timeSec * 3.1f + y + ri * 1.3f).toDouble()).toFloat() * 0.5f + 0.5f)
                val sx = groundSpot.x + ri * innerR * 0.26f
                val sy0 = groundSpot.y - innerR * 0.16f
                val sy1 = groundSpot.y + innerR * 0.34f
                drawLine(
                    color = Color(0xFFFEF08A).copy(alpha = 0.22f * shimmer * cam.alpha),
                    start = Offset(sx, sy0),
                    end = Offset(sx, sy1),
                    strokeWidth = (cam.unit * 0.032f).coerceAtLeast(1.2f),
                    cap = StrokeCap.Round,
                )
            }
        }

        // Translucent volumetric atmospheric light cone descending from luminaire lens
        val coneTopHalf = (cam.unit * 0.11f).coerceAtLeast(2.5f)
        val coneBotHalf = (cam.unit * 1.35f).coerceAtLeast(16f)
        val conePath = Path().apply {
            moveTo(lensCenter.x - coneTopHalf, lensCenter.y)
            lineTo(lensCenter.x + coneTopHalf, lensCenter.y)
            lineTo(groundSpot.x + coneBotHalf, groundSpot.y)
            lineTo(groundSpot.x - coneBotHalf, groundSpot.y)
            close()
        }
        drawPath(
            path = conePath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFFEF08A).copy(alpha = 0.22f * lightIntensity * cam.alpha),
                    Color(0xFFFDE68A).copy(alpha = 0.08f * lightIntensity * cam.alpha),
                    Color.Transparent,
                ),
                startY = lensCenter.y,
                endY = groundSpot.y,
            ),
        )
    }

    // 3. Fluted concrete base pedestal & bolted steel anchor flange
    drawIsoBox(
        cam = cam,
        x = x - 0.15f, y = y - 0.15f, z = groundZ,
        dx = 0.30f, dy = 0.30f, dz = 0.16f,
        topColor = Color(0xFFE2E8F0),
        leftColor = Color(0xFFCBD5E1),
        rightColor = Color(0xFF94A3B8),
        strokeColor = Color(0x280F172A),
    )
    drawIsoBox(
        cam = cam,
        x = x - 0.10f, y = y - 0.10f, z = groundZ + 0.16f,
        dx = 0.20f, dy = 0.20f, dz = 0.08f,
        topColor = Color(0xFF475569),
        leftColor = Color(0xFF334155),
        rightColor = Color(0xFF1E293B),
    )

    // 4. Tapered 3D cylindrical gunmetal steel pole with specular highlight & decorative collars
    val pBase = cam.project(x, y, groundZ + 0.23f)
    val pCollar = cam.project(x, y, groundZ + 0.88f)
    val pTop = cam.project(x, y, groundZ + poleHeight)

    val sleeveW = (cam.unit * 0.115f).coerceAtLeast(3.0f)
    val midW = (cam.unit * 0.082f).coerceAtLeast(2.2f)
    val topW = (cam.unit * 0.058f).coerceAtLeast(1.6f)

    // Lower fluted pedestal shaft
    val lowerPath = Path().apply {
        moveTo(pBase.x - sleeveW * 0.52f, pBase.y)
        lineTo(pBase.x + sleeveW * 0.52f, pBase.y)
        lineTo(pCollar.x + midW * 0.52f, pCollar.y)
        lineTo(pCollar.x - midW * 0.52f, pCollar.y)
        close()
    }
    drawPath(
        path = lowerPath,
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color(0xFF1E293B).applyMood(cam),
                Color(0xFF64748B).applyMood(cam),
                Color(0xFF94A3B8).applyMood(cam),
                Color(0xFF334155).applyMood(cam),
            ),
            startX = pBase.x - sleeveW * 0.52f,
            endX = pBase.x + sleeveW * 0.52f,
        ),
    )

    // Tapered upper mast shaft
    val upperPath = Path().apply {
        moveTo(pCollar.x - midW * 0.46f, pCollar.y)
        lineTo(pCollar.x + midW * 0.46f, pCollar.y)
        lineTo(pTop.x + topW * 0.46f, pTop.y)
        lineTo(pTop.x - topW * 0.46f, pTop.y)
        close()
    }
    drawPath(
        path = upperPath,
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color(0xFF273449).applyMood(cam),
                Color(0xFF75859B).applyMood(cam),
                Color(0xFFCBD5E1).applyMood(cam),
                Color(0xFF334155).applyMood(cam),
            ),
            startX = pCollar.x - midW * 0.5f,
            endX = pCollar.x + midW * 0.5f,
        ),
    )

    // Decorative cast-iron ring collars + small inspection hatch plate
    val collarCol = Color(0xFF1E293B).applyMood(cam)
    val ringRim = Color(0xFF94A3B8).applyMood(cam)
    drawLine(collarCol, Offset(pCollar.x - midW * 0.72f, pCollar.y), Offset(pCollar.x + midW * 0.72f, pCollar.y), strokeWidth = (cam.unit * 0.055f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
    drawLine(ringRim, Offset(pCollar.x - midW * 0.55f, pCollar.y - 1f), Offset(pCollar.x + midW * 0.35f, pCollar.y - 1f), strokeWidth = 1.0f, cap = StrokeCap.Round)
    drawLine(collarCol, Offset(pTop.x - topW * 0.75f, pTop.y + 1f), Offset(pTop.x + topW * 0.75f, pTop.y + 1f), strokeWidth = (cam.unit * 0.045f).coerceAtLeast(1.5f), cap = StrokeCap.Round)

    // 5. Curved gooseneck cantilever mast arm & diagonal support strut
    val armRoot = cam.project(x, y, groundZ + poleHeight - 0.14f)
    val armCtrl = cam.project(x + armDirX * 0.42f, y, groundZ + poleHeight + 0.34f)
    val armNeck = cam.project(x + armDirX * 0.84f, y, headZ + 0.02f)
    val braceRoot = cam.project(x, y, groundZ + poleHeight - 0.52f)
    val braceTip = cam.project(x + armDirX * 0.42f, y, groundZ + poleHeight + 0.14f)

    val armStroke = (cam.unit * 0.052f).coerceAtLeast(1.8f)
    drawLine(Color(0xFF334155).applyMood(cam), braceRoot, braceTip, strokeWidth = (armStroke * 0.65f).coerceAtLeast(1.2f), cap = StrokeCap.Round)

    val armPath = Path().apply {
        moveTo(armRoot.x, armRoot.y)
        quadraticTo(armCtrl.x, armCtrl.y, armNeck.x, armNeck.y)
    }
    drawPath(armPath, color = Color(0xFF334155).applyMood(cam), style = Stroke(width = armStroke, cap = StrokeCap.Round))
    drawPath(armPath, color = Color(0xFF94A3B8).copy(alpha = 0.65f * cam.alpha), style = Stroke(width = (armStroke * 0.35f).coerceAtLeast(0.8f), cap = StrokeCap.Round))

    // 6. Die-cast aluminum cobra-head LED luminaire housing + recessed glass diffuser
    val headBackTop = cam.project(x + armDirX * 0.80f, y, headZ + 0.10f)
    val headFrontTop = cam.project(x + armDirX * 1.24f, y, headZ + 0.06f)
    val headFrontBot = cam.project(x + armDirX * 1.22f, y, headZ - 0.04f)
    val headBackBot = cam.project(x + armDirX * 0.82f, y, headZ - 0.03f)
    val halfThickY = (cam.unit * 0.068f).coerceAtLeast(2.0f)

    val hoodPath = Path().apply {
        moveTo(headBackTop.x, headBackTop.y - halfThickY * 0.45f)
        lineTo(headFrontTop.x, headFrontTop.y - halfThickY * 0.55f)
        lineTo(headFrontBot.x, headFrontBot.y + halfThickY * 0.35f)
        lineTo(headBackBot.x, headBackBot.y + halfThickY * 0.30f)
        close()
    }
    drawPath(
        path = hoodPath,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF64748B).applyMood(cam), Color(0xFF1E293B).applyMood(cam)),
            startY = minOf(headBackTop.y, headFrontTop.y) - halfThickY,
            endY = maxOf(headBackBot.y, headFrontBot.y) + halfThickY,
        ),
    )
    // Specular cooling-fin spine along top of cobra-head housing
    drawLine(
        color = Color(0xFFCBD5E1).copy(alpha = 0.72f * cam.alpha),
        start = Offset(headBackTop.x, headBackTop.y - halfThickY * 0.32f),
        end = Offset(headFrontTop.x, headFrontTop.y - halfThickY * 0.38f),
        strokeWidth = 1.2f,
        cap = StrokeCap.Round,
    )

    // Glowing LED glass diffuser plate + warm night/rain bloom halo
    if (lightIntensity > 0f) {
        val bloomR = (cam.unit * 0.92f).coerceAtLeast(13f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFFBEB).copy(alpha = 0.85f * lightIntensity * cam.alpha),
                    Color(0xFFFDE047).copy(alpha = 0.36f * lightIntensity * cam.alpha),
                    Color.Transparent,
                ),
                center = lensCenter,
                radius = bloomR,
            ),
            radius = bloomR,
            center = lensCenter,
        )
        // Bright recessed LED panel line + hotspot bulb
        drawLine(
            color = Color(0xFFFFFBEB).copy(alpha = (0.75f + 0.25f * lightIntensity) * cam.alpha),
            start = Offset((headBackBot.x + lensCenter.x) * 0.5f, (headBackBot.y + lensCenter.y) * 0.5f + 0.5f),
            end = Offset((headFrontBot.x + lensCenter.x) * 0.5f, (headFrontBot.y + lensCenter.y) * 0.5f + 0.5f),
            strokeWidth = (cam.unit * 0.085f).coerceAtLeast(2.4f),
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.95f * cam.alpha),
            radius = (cam.unit * 0.072f).coerceAtLeast(2.2f),
            center = lensCenter,
        )
    } else {
        // Crisp frosted daytime LED lens glass
        drawLine(
            color = Color(0xFFE2E8F0).applyMood(cam),
            start = Offset((headBackBot.x + lensCenter.x) * 0.5f, (headBackBot.y + lensCenter.y) * 0.5f + 0.5f),
            end = Offset((headFrontBot.x + lensCenter.x) * 0.5f, (headFrontBot.y + lensCenter.y) * 0.5f + 0.5f),
            strokeWidth = (cam.unit * 0.068f).coerceAtLeast(1.8f),
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Refined indoor architectural potted plant (monstera/fiddle leaf/palm) for lobbies, cafes, offices.
 */
fun DrawScope.drawIndoorPlant(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    scale: Float = 1.0f,
    potColor: Color = Color(0xFFF5F5F4),
) {
    drawIsoShadowOval(cam, x + 0.08f * scale, y + 0.08f * scale, z + 0.01f, 0.28f * scale, 0.22f * scale, 0.16f)
    // Sleek tapered ceramic pot
    drawIsoBox(
        cam,
        x - 0.14f * scale, y - 0.14f * scale, z,
        0.28f * scale, 0.28f * scale, 0.30f * scale,
        topColor = Color(0xFF423022), // soil
        leftColor = potColor.shade(0.95f),
        rightColor = potColor.shade(0.80f),
        strokeColor = Color(0x160F172A),
    )
    // Arching sculpted tropical leaves
    val stemBase = cam.project(x, y, z + 0.28f * scale)
    val leafDark = Color(0xFF1F5428).applyMood(cam)
    val leafMid = Color(0xFF347C3B).applyMood(cam)
    val leafLit = Color(0xFF5EAA4C).applyMood(cam)
    val leafAngles = listOf(-145f, -110f, -72f, -35f, -165f, -15f)
    leafAngles.forEachIndexed { idx, deg ->
        val rad = deg * (PI / 180.0).toFloat()
        val len = cam.unit * (0.34f + (idx % 3) * 0.08f) * scale
        val tipX = stemBase.x + cos(rad) * len
        val tipY = stemBase.y + sin(rad) * len * 0.92f
        val ctrlX = stemBase.x + cos(rad) * len * 0.55f
        val ctrlY = stemBase.y + sin(rad) * len * 0.55f - len * 0.25f

        val col = when (idx % 3) {
            0 -> leafDark
            1 -> leafMid
            else -> leafLit
        }
        val leafPath = Path().apply {
            moveTo(stemBase.x, stemBase.y)
            quadraticTo(ctrlX - len * 0.18f, ctrlY, tipX, tipY)
            quadraticTo(ctrlX + len * 0.18f, ctrlY + len * 0.06f, stemBase.x, stemBase.y)
            close()
        }
        drawPath(leafPath, color = col)
    }
}

/**
 * Refined architectural scale-model human figure (entourage):
 * - Slim realistic 1:6.5 human proportions (no cartoon lollipop head!)
 * - Angled directional shadow + ground contact occlusion
 * - Articulated walking legs with separate feet/shoes & trousers shading
 * - Tailored torso/blazer silhouette with collar detail & swinging arms + hands
 * - Sculpted oval head with side shading + varied natural hairstyles per slotId
 * - Tasteful subtle floating status halo & clean minimal badge when highlighted/zoomed
 */
fun DrawScope.drawRealisticCharacter(
    cam: IsoCamera,
    slotId: Int,
    x: Float,
    y: Float,
    z: Float,
    shirtColor: Color,
    hairColor: Color,
    skinColor: Color,
    walkPhase: Float,
    isWalking: Boolean,
    isHighlighted: Boolean,
    isFavorite: Boolean,
    isDimmed: Boolean,
    label: String?,
    showLabel: Boolean,
    timeSec: Float = 0f,
    isTalking: Boolean = false,
    isToiletPose: Boolean = false,
    isWashingHands: Boolean = false,
    isCoffee: Boolean = false,
    facingDx: Float = 0f,
    facingDy: Float = 1f,
    walkBlend: Float = if (isWalking) 1f else 0f,
) {
    val alpha = (if (isDimmed) 0.26f else 1f) * cam.alpha
    val cCam = cam.copy(alpha = alpha)

    // Normalize 3D facing ground basis so legs & arms ALWAYS move along actual travel direction!
    val rawFaceLen = kotlin.math.hypot(facingDx, facingDy)
    val fwdX = if (rawFaceLen > 0.001f) facingDx / rawFaceLen else 0f
    val fwdY = if (rawFaceLen > 0.001f) facingDy / rawFaceLen else 1f
    val sideX = -fwdY
    val sideY = fwdX

    // Smooth blended gait amplitude (0f = calm idle, 1f = fluid full stride)
    val wb = if (isToiletPose || isWashingHands) 0f else walkBlend.coerceIn(0f, 1f)
    val strideWave = sin(walkPhase.toDouble()).toFloat()
    val liftWaveA = kotlin.math.max(0f, cos(walkPhase.toDouble()).toFloat())
    val liftWaveB = kotlin.math.max(0f, -cos(walkPhase.toDouble()).toFloat())
    val idleBreath = sin((timeSec * 2.1f + slotId * 0.9f).toDouble()).toFloat()
    val idleShift = sin((timeSec * 0.95f + slotId * 1.7f).toDouble()).toFloat() * (1f - wb)
    val talkWave = if (isTalking) sin((timeSec * 7.2f + slotId * 1.3f).toDouble()).toFloat() else 0f
    val talkWaveAlt = if (isTalking) cos((timeSec * 4.4f + slotId * 0.8f).toDouble()).toFloat() else 0f
    val bob = when {
        isToiletPose -> 0f
        wb > 0.02f -> kotlin.math.abs(strideWave) * 0.028f * wb + idleBreath * 0.004f * (1f - wb)
        isTalking -> kotlin.math.abs(talkWave) * 0.011f + idleBreath * 0.005f
        else -> idleBreath * 0.008f
    }
    // Natural forward lean proportional to walking speed + slight hip/weight sway even when standing
    val forwardLean = 0.044f * wb + if (isTalking) 0.012f else 0f
    val lateralSway = strideWave * 0.016f * wb + idleShift * 0.011f
    val upperX = x + fwdX * forwardLean + sideX * lateralSway
    val upperY = y + fwdY * forwardLean + sideY * lateralSway

    val footBase = cam.project(x, y, z)
    val lookTarget = cam.project(x + fwdX, y + fwdY, z)
    val rawLookDx = lookTarget.x - footBase.x
    val lookSign = when {
        rawLookDx > 0.6f -> 1f
        rawLookDx < -0.6f -> -1f
        else -> if (slotId % 2 == 0) 0.55f else -0.55f
    }

    // Crisp contact occlusion + soft angled architectural figure shadow
    drawDirectionalShadow(cCam, x, y, z + 0.01f, rx = 0.42f, ry = 0.26f, alpha = 0.20f, shiftScale = 0.68f)
    drawIsoShadowOval(cCam, x, y, z + 0.012f, rx = 0.20f, ry = 0.14f, alpha = 0.28f)

    // Selection/Match beacon ring
    if (isHighlighted) {
        val ringW = cam.unit * 0.62f
        val ringH = cam.unit * 0.30f
        drawOval(
            color = Color(0xFF4F46E5).copy(alpha = 0.22f * alpha),
            topLeft = Offset(footBase.x - ringW * 0.5f, footBase.y - ringH * 0.5f),
            size = Size(ringW, ringH),
        )
        drawOval(
            color = Color(0xFF6366F1).copy(alpha = 0.95f * alpha),
            topLeft = Offset(footBase.x - ringW * 0.5f, footBase.y - ringH * 0.5f),
            size = Size(ringW, ringH),
            style = Stroke(width = 2.0f),
        )
    }

    // Refined anatomical heights with gentle torso lean while walking & subtle idle head nod/glance
    val sitDrop = if (isToiletPose) 0.17f else 0f
    val headGlance = if (!isWalking && !isToiletPose && !isTalking) {
        sin((timeSec * 0.72f + slotId * 2.1f).toDouble()).toFloat() * 0.018f
    } else 0f
    val pelvis = cam.project(x + sideX * lateralSway * 0.8f, y + sideY * lateralSway * 0.8f, z + 0.46f - sitDrop + bob)
    val waist = cam.project(x + fwdX * forwardLean * 0.45f + sideX * lateralSway, y + fwdY * forwardLean * 0.45f + sideY * lateralSway, z + 0.54f - sitDrop * 0.92f + bob)
    val chest = cam.project(upperX, upperY, z + 0.72f - sitDrop * 0.85f + bob)
    val shoulderY = z + 0.76f - sitDrop * 0.82f + bob
    val shoulder = cam.project(upperX, upperY, shoulderY)
    val neck = cam.project(upperX + fwdX * forwardLean * 0.22f, upperY + fwdY * forwardLean * 0.22f, z + 0.84f - sitDrop * 0.80f + bob)
    val headCenter = cam.project(
        upperX + fwdX * forwardLean * 0.35f + sideX * headGlance,
        upperY + fwdY * forwardLean * 0.35f + sideY * headGlance,
        z + 0.93f - sitDrop * 0.78f + bob + if (isTalking) talkWave * 0.008f else 0f,
    )

    val legStroke = (cam.unit * 0.068f).coerceAtLeast(1.8f)
    val armStroke = (cam.unit * 0.050f).coerceAtLeast(1.4f)
    val shoulderHalfW = (cam.unit * 0.105f).coerceAtLeast(2.4f)
    val hipHalfW = (cam.unit * 0.072f).coerceAtLeast(1.8f)

    val trouserPalette = listOf(
        Color(0xFF1E293B),
        Color(0xFF334155),
        Color(0xFF27272A),
        Color(0xFF1F2937),
        Color(0xFF3B3026),
    )
    val pantsFront = trouserPalette[slotId % trouserPalette.size].applyMood(cCam)
    val pantsBack = pantsFront.shade(0.76f)
    val shoeColor = Color(0xFF0F172A).applyMood(cCam)
    val skin = skinColor.applyMood(cCam)
    val skinShade = skinColor.shade(0.84f).applyMood(cCam)
    val shirt = shirtColor.applyMood(cCam)
    val shirtShade = shirtColor.shade(0.78f).applyMood(cCam)
    val shirtLit = shirtColor.mixWith(Color.White, 0.18f).applyMood(cCam)
    val hair = hairColor.applyMood(cCam)

    // True 3D hip & shoulder offsets aligned with character facing + natural counter-twist during walk
    val twist = strideWave * 0.022f * wb + talkWaveAlt * 0.008f
    val backShoulderWorldX = upperX - sideX * 0.092f - fwdX * twist
    val backShoulderWorldY = upperY - sideY * 0.092f - fwdY * twist
    val frontShoulderWorldX = upperX + sideX * 0.092f + fwdX * twist
    val frontShoulderWorldY = upperY + sideY * 0.092f + fwdY * twist

    val backShoulder = cam.project(backShoulderWorldX, backShoulderWorldY, shoulderY - 0.01f)
    val backElbow: Offset
    val backHand: Offset
    when {
        isWashingHands -> {
            val washRub = sin((timeSec * 13f + slotId).toDouble()).toFloat() * 0.035f
            backElbow = Offset(backShoulder.x + lookSign * cam.unit * 0.06f, chest.y + cam.unit * 0.08f)
            backHand = cam.project(x + fwdX * 0.20f + washRub, y + fwdY * 0.20f, z + 0.50f)
        }
        isTalking -> {
            val gestB = talkWaveAlt * 0.06f
            backElbow = cam.project(backShoulderWorldX + fwdX * 0.05f, backShoulderWorldY + fwdY * 0.05f, z + 0.59f + bob)
            backHand = cam.project(backShoulderWorldX + fwdX * (0.14f + gestB), backShoulderWorldY + fwdY * (0.14f + gestB), z + 0.57f + bob + talkWave * 0.04f)
        }
        isToiletPose -> {
            backElbow = Offset(backShoulder.x - shoulderHalfW * 0.22f, chest.y + cam.unit * 0.07f)
            backHand = cam.project(x + fwdX * 0.09f, y + fwdY * 0.09f, z + 0.34f)
        }
        else -> {
            // Back arm swings OPPOSITE the back leg (+strideWave along fwd vector!)
            val armSwingB = strideWave * 0.135f * wb + (1f - wb) * idleShift * 0.012f
            val armLiftB = kotlin.math.abs(armSwingB) * 0.30f
            backElbow = cam.project(
                backShoulderWorldX - sideX * 0.018f + fwdX * armSwingB * 0.48f,
                backShoulderWorldY - sideY * 0.018f + fwdY * armSwingB * 0.48f,
                z + 0.58f + bob + armLiftB * 0.35f,
            )
            backHand = cam.project(
                backShoulderWorldX - sideX * 0.012f + fwdX * (armSwingB + 0.035f * wb),
                backShoulderWorldY - sideY * 0.012f + fwdY * (armSwingB + 0.035f * wb),
                z + 0.43f + bob + armLiftB,
            )
        }
    }
    drawLine(shirtShade, backShoulder, backElbow, strokeWidth = armStroke, cap = StrokeCap.Round)
    drawCircle(shirtShade, radius = armStroke * 0.45f, center = backElbow)
    drawLine(shirtShade, backElbow, backHand, strokeWidth = armStroke * 0.88f, cap = StrokeCap.Round)
    drawLine(shirt, backShoulder, backElbow, strokeWidth = armStroke * 0.40f, cap = StrokeCap.Round)
    drawCircle(skinShade, radius = armStroke * 0.48f, center = backHand)

    // True 3D articulated legs with smooth knee joint caps & directional shoe orientation
    val strideA = strideWave * 0.15f * wb
    val liftA = liftWaveA * 0.068f * wb
    val strideB = -strideWave * 0.15f * wb
    val liftB = liftWaveB * 0.068f * wb

    val backHip = cam.project(x - sideX * 0.052f, y - sideY * 0.052f, z + 0.46f - sitDrop + bob)
    val backKnee = if (isToiletPose) {
        cam.project(x - sideX * 0.052f + fwdX * 0.15f, y - sideY * 0.052f + fwdY * 0.15f, z + 0.27f)
    } else {
        val kneeFwdB = strideB * 0.54f + liftWaveB * 0.082f * wb
        cam.project(x - sideX * 0.052f + fwdX * kneeFwdB, y - sideY * 0.052f + fwdY * kneeFwdB, z + 0.245f + liftB * 0.65f)
    }
    val backFoot = if (isToiletPose) {
        cam.project(x - sideX * 0.052f + fwdX * 0.16f, y - sideY * 0.052f + fwdY * 0.16f, z + 0.025f)
    } else {
        cam.project(x - sideX * 0.052f + fwdX * strideB, y - sideY * 0.052f + fwdY * strideB, z + 0.025f + liftB)
    }
    val backToe = cam.project(
        (if (isToiletPose) x + fwdX * 0.16f else x + fwdX * strideB) - sideX * 0.052f + fwdX * 0.075f,
        (if (isToiletPose) y + fwdY * 0.16f else y + fwdY * strideB) - sideY * 0.052f + fwdY * 0.075f,
        z + 0.022f + (if (isToiletPose) 0f else liftB * 0.55f),
    )
    val pantsBackHi = pantsBack.mixWith(Color.White, 0.10f)
    drawLine(pantsBack, backHip, backKnee, strokeWidth = legStroke, cap = StrokeCap.Round)
    drawLine(pantsBackHi, backHip, backKnee, strokeWidth = legStroke * 0.40f, cap = StrokeCap.Round)
    drawCircle(pantsBack, radius = legStroke * 0.45f, center = backKnee)
    drawLine(pantsBack, backKnee, backFoot, strokeWidth = legStroke * 0.88f, cap = StrokeCap.Round)
    drawLine(shoeColor, backFoot, backToe, strokeWidth = legStroke * 0.72f, cap = StrokeCap.Round)

    val frontHip = cam.project(x + sideX * 0.052f, y + sideY * 0.052f, z + 0.46f - sitDrop + bob)
    val frontKnee = if (isToiletPose) {
        cam.project(x + sideX * 0.052f + fwdX * 0.15f, y + sideY * 0.052f + fwdY * 0.15f, z + 0.27f)
    } else {
        val kneeFwdA = strideA * 0.54f + liftWaveA * 0.082f * wb
        cam.project(x + sideX * 0.052f + fwdX * kneeFwdA, y + sideY * 0.052f + fwdY * kneeFwdA, z + 0.245f + liftA * 0.65f)
    }
    val frontFoot = if (isToiletPose) {
        cam.project(x + sideX * 0.052f + fwdX * 0.16f, y + sideY * 0.052f + fwdY * 0.16f, z + 0.025f)
    } else {
        cam.project(x + sideX * 0.052f + fwdX * strideA, y + sideY * 0.052f + fwdY * strideA, z + 0.025f + liftA)
    }
    val frontToe = cam.project(
        (if (isToiletPose) x + fwdX * 0.16f else x + fwdX * strideA) + sideX * 0.052f + fwdX * 0.075f,
        (if (isToiletPose) y + fwdY * 0.16f else y + fwdY * strideA) + sideY * 0.052f + fwdY * 0.075f,
        z + 0.022f + (if (isToiletPose) 0f else liftA * 0.55f),
    )
    val pantsFrontHi = pantsFront.mixWith(Color.White, 0.16f)
    drawLine(pantsFront, frontHip, frontKnee, strokeWidth = legStroke, cap = StrokeCap.Round)
    drawLine(pantsFrontHi, frontHip, frontKnee, strokeWidth = legStroke * 0.42f, cap = StrokeCap.Round)
    drawCircle(pantsFront, radius = legStroke * 0.45f, center = frontKnee)
    drawLine(pantsFront, frontKnee, frontFoot, strokeWidth = legStroke * 0.88f, cap = StrokeCap.Round)
    drawLine(pantsFrontHi, frontKnee, frontFoot, strokeWidth = legStroke * 0.36f, cap = StrokeCap.Round)
    drawLine(shoeColor, frontFoot, frontToe, strokeWidth = legStroke * 0.74f, cap = StrokeCap.Round)

    // Tailored 3D sculpted torso silhouette with rim + cylindrical GI gradient
    val torsoPath = Path().apply {
        moveTo(shoulder.x - shoulderHalfW, shoulder.y + 1f)
        lineTo(shoulder.x + shoulderHalfW, shoulder.y + 1f)
        lineTo(waist.x + hipHalfW * 0.96f, waist.y + 2f)
        lineTo(pelvis.x + hipHalfW * 1.04f, pelvis.y + 2f)
        lineTo(pelvis.x - hipHalfW * 1.04f, pelvis.y + 2f)
        lineTo(waist.x - hipHalfW * 0.96f, waist.y + 2f)
        close()
    }
    drawPath(
        path = torsoPath,
        brush = Brush.horizontalGradient(
            colors = listOf(shirtLit, shirt, shirtShade, shirtShade.shade(0.86f)),
            startX = shoulder.x - shoulderHalfW,
            endX = shoulder.x + shoulderHalfW,
        ),
    )

    // Crisp shirt collar / lapel detail
    val collarR = (shoulderHalfW * 0.44f).coerceAtLeast(1.4f)
    val collarPath = Path().apply {
        moveTo(neck.x - collarR, shoulder.y)
        lineTo(neck.x, shoulder.y + collarR * 1.15f)
        lineTo(neck.x + collarR, shoulder.y)
        close()
    }
    drawPath(collarPath, color = Color.White.copy(alpha = 0.82f * alpha))

    // Front swinging / gesturing / sipping coffee / handwashing arm + hand
    val frontShoulder = cam.project(frontShoulderWorldX, frontShoulderWorldY, shoulderY - 0.01f)
    val frontElbow: Offset
    val frontHand: Offset
    when {
        isWashingHands -> {
            val washRub = cos((timeSec * 13f + slotId).toDouble()).toFloat() * 0.035f
            frontElbow = Offset(frontShoulder.x + lookSign * cam.unit * 0.08f, chest.y + cam.unit * 0.09f)
            frontHand = cam.project(x + fwdX * 0.22f - washRub, y + fwdY * 0.22f, z + 0.50f)
        }
        isCoffee && wb < 0.2f -> {
            val sipWave = (sin((timeSec * 1.4f + slotId).toDouble()).toFloat() * 0.5f + 0.5f) * 0.09f
            frontElbow = cam.project(frontShoulderWorldX + fwdX * 0.07f, frontShoulderWorldY + fwdY * 0.07f, z + 0.57f + bob)
            frontHand = cam.project(frontShoulderWorldX + fwdX * 0.16f - sideX * 0.04f, frontShoulderWorldY + fwdY * 0.16f - sideY * 0.04f, z + 0.61f + bob + sipWave)
        }
        isTalking -> {
            val gestA = sin((timeSec * 5.2f + slotId * 1.9f).toDouble()).toFloat() * 0.07f
            frontElbow = cam.project(frontShoulderWorldX + fwdX * 0.07f, frontShoulderWorldY + fwdY * 0.07f, z + 0.59f + bob)
            frontHand = cam.project(frontShoulderWorldX + fwdX * 0.18f - sideX * 0.03f, frontShoulderWorldY + fwdY * 0.18f - sideY * 0.03f, z + 0.62f + bob + gestA)
        }
        isToiletPose -> {
            frontElbow = Offset(frontShoulder.x + shoulderHalfW * 0.18f, chest.y + cam.unit * 0.08f)
            frontHand = cam.project(x + fwdX * 0.10f, y + fwdY * 0.10f, z + 0.34f)
        }
        else -> {
            // Front arm swings OPPOSITE the front leg (-strideWave along fwd vector!)
            val armSwingA = -strideWave * 0.135f * wb - (1f - wb) * idleShift * 0.012f
            val armLiftA = kotlin.math.abs(armSwingA) * 0.30f
            frontElbow = cam.project(
                frontShoulderWorldX + sideX * 0.018f + fwdX * armSwingA * 0.48f,
                frontShoulderWorldY + sideY * 0.018f + fwdY * armSwingA * 0.48f,
                z + 0.58f + bob + armLiftA * 0.35f,
            )
            frontHand = cam.project(
                frontShoulderWorldX + sideX * 0.012f + fwdX * (armSwingA + 0.035f * wb),
                frontShoulderWorldY + sideY * 0.012f + fwdY * (armSwingA + 0.035f * wb),
                z + 0.43f + bob + armLiftA,
            )
        }
    }
    drawLine(shirt, frontShoulder, frontElbow, strokeWidth = armStroke, cap = StrokeCap.Round)
    drawLine(shirtLit, frontShoulder, frontElbow, strokeWidth = armStroke * 0.42f, cap = StrokeCap.Round)
    drawCircle(shirt, radius = armStroke * 0.45f, center = frontElbow)
    drawLine(shirt, frontElbow, frontHand, strokeWidth = armStroke * 0.88f, cap = StrokeCap.Round)
    drawLine(shirtLit, frontElbow, frontHand, strokeWidth = armStroke * 0.40f, cap = StrokeCap.Round)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(skin.mixWith(Color.White, 0.16f), skin, skinShade),
            center = Offset(frontHand.x - armStroke * 0.15f, frontHand.y - armStroke * 0.15f),
            radius = armStroke * 0.65f,
        ),
        radius = armStroke * 0.48f,
        center = frontHand,
    )

    // Warm takeaway coffee cup + tiny steam when chilling at Kopi Museng!
    if (isCoffee && wb < 0.2f) {
        val cupW = (cam.unit * 0.075f).coerceAtLeast(2.6f)
        val cupH = cupW * 1.32f
        drawRect(
            color = Color(0xFFFFFBEB).copy(alpha = alpha),
            topLeft = Offset(frontHand.x - cupW * 0.5f, frontHand.y - cupH * 0.72f),
            size = Size(cupW, cupH),
        )
        drawRect(
            color = Color(0xFF92400E).copy(alpha = alpha),
            topLeft = Offset(frontHand.x - cupW * 0.52f, frontHand.y - cupH * 0.40f),
            size = Size(cupW * 1.04f, cupH * 0.32f),
        )
        val steamPhase = (timeSec * 1.5f + slotId * 0.4f) % 1f
        drawCircle(
            color = Color.White.copy(alpha = (1f - steamPhase) * 0.48f * alpha),
            radius = (cupW * 0.32f).coerceAtLeast(1.2f),
            center = Offset(frontHand.x + sin((timeSec * 4f).toDouble()).toFloat() * 1.5f, frontHand.y - cupH * 0.9f - steamPhase * cupH * 0.9f),
        )
    }

    // Sparkling water droplets while washing hands!
    if (isWashingHands) {
        for (wi in 0..2) {
            val wp = (timeSec * 2.8f + wi * 0.33f) % 1f
            val dropPos = Offset(
                (frontHand.x + backHand.x) * 0.5f + sin((wi * 2.2f + timeSec * 9f).toDouble()).toFloat() * 4f,
                frontHand.y + wp * cam.unit * 0.18f,
            )
            drawCircle(
                color = Color(0xFF7DD3FC).copy(alpha = (1f - wp) * 0.85f * alpha),
                radius = (cam.unit * 0.036f).coerceAtLeast(1.4f),
                center = dropPos,
            )
        }
    }

    // Subtle neck connector
    val neckW = (cam.unit * 0.055f).coerceAtLeast(1.4f)
    drawLine(skinShade, Offset(neck.x, shoulder.y + 1f), headCenter, strokeWidth = neckW, cap = StrokeCap.Round)

    // Refined oval sculpted head with side lighting
    val headRx = (cam.unit * 0.082f).coerceAtLeast(2.2f)
    val headRy = headRx * 1.18f
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(skin.mixWith(Color.White, 0.12f), skin, skinShade),
            center = Offset(headCenter.x - headRx * 0.3f, headCenter.y - headRy * 0.25f),
            radius = headRy * 1.4f,
        ),
        topLeft = Offset(headCenter.x - headRx, headCenter.y - headRy),
        size = Size(headRx * 2f, headRy * 2f),
    )

    // Subtle directional eyes with natural blinking & lively mouth when talking
    val gazeShiftX = lookSign * headRx * 0.26f
    val eyeR = (headRx * 0.13f).coerceAtLeast(0.8f)
    val blinkCycle = (timeSec + slotId * 1.13f) % 3.9f
    val isBlinking = blinkCycle > 3.74f
    val eyeCol = Color(0xFF0F172A).copy(alpha = 0.78f * alpha)
    val lEyePos = Offset(headCenter.x + gazeShiftX - headRx * 0.22f, headCenter.y - headRy * 0.04f)
    val rEyePos = Offset(headCenter.x + gazeShiftX + headRx * 0.22f, headCenter.y - headRy * 0.04f)
    if (isBlinking) {
        drawLine(eyeCol, Offset(lEyePos.x - eyeR, lEyePos.y), Offset(lEyePos.x + eyeR, lEyePos.y), strokeWidth = 1.0f, cap = StrokeCap.Round)
        drawLine(eyeCol, Offset(rEyePos.x - eyeR, rEyePos.y), Offset(rEyePos.x + eyeR, rEyePos.y), strokeWidth = 1.0f, cap = StrokeCap.Round)
    } else {
        drawCircle(color = eyeCol, radius = eyeR, center = lEyePos)
        drawCircle(color = eyeCol, radius = eyeR, center = rEyePos)
    }
    if (isTalking) {
        val mouthOpen = (kotlin.math.abs(talkWave) * 0.55f + 0.35f) * headRy * 0.26f
        drawOval(
            color = Color(0xFF9F1239).copy(alpha = 0.85f * alpha),
            topLeft = Offset(headCenter.x + gazeShiftX - headRx * 0.22f, headCenter.y + headRy * 0.24f),
            size = Size(headRx * 0.44f, mouthOpen.coerceAtLeast(1.2f)),
        )
    }

    // Varied natural hairstyles per slot ID (short crop, bob, side-part, bun/ponytail)
    when (slotId % 4) {
        0 -> {
            // Sleek short crop
            drawArc(
                color = hair,
                startAngle = 185f,
                sweepAngle = 175f,
                useCenter = true,
                topLeft = Offset(headCenter.x - headRx * 1.04f, headCenter.y - headRy * 1.08f),
                size = Size(headRx * 2.08f, headRy * 1.38f),
            )
        }
        1 -> {
            // Natural bob framing sides
            drawOval(
                color = hair,
                topLeft = Offset(headCenter.x - headRx * 1.14f, headCenter.y - headRy * 1.10f),
                size = Size(headRx * 2.28f, headRy * 1.55f),
            )
            // Keep lower face visible
            drawOval(
                color = skin,
                topLeft = Offset(headCenter.x - headRx * 0.72f + gazeShiftX * 0.35f, headCenter.y - headRy * 0.32f),
                size = Size(headRx * 1.44f, headRy * 1.25f),
            )
            drawCircle(Color(0xFF0F172A).copy(alpha = 0.75f * alpha), radius = eyeR, center = Offset(headCenter.x + gazeShiftX - headRx * 0.20f, headCenter.y - headRy * 0.04f))
            drawCircle(Color(0xFF0F172A).copy(alpha = 0.75f * alpha), radius = eyeR, center = Offset(headCenter.x + gazeShiftX + headRx * 0.20f, headCenter.y - headRy * 0.04f))
        }
        2 -> {
            // Ponytail / bun silhouette (points opposite facing direction!)
            drawArc(
                color = hair,
                startAngle = 175f,
                sweepAngle = 190f,
                useCenter = true,
                topLeft = Offset(headCenter.x - headRx * 1.06f, headCenter.y - headRy * 1.10f),
                size = Size(headRx * 2.12f, headRy * 1.42f),
            )
            drawCircle(hair.shade(0.85f), radius = headRx * 0.56f, center = Offset(headCenter.x - lookSign * headRx * 0.96f, headCenter.y - headRy * 0.35f))
        }
        else -> {
            // Crisp side-parted volume
            drawArc(
                color = hair,
                startAngle = 170f,
                sweepAngle = 195f,
                useCenter = true,
                topLeft = Offset(headCenter.x - headRx * 1.08f, headCenter.y - headRy * 1.12f),
                size = Size(headRx * 2.16f, headRy * 1.28f),
            )
        }
    }

    // Minimal crisp online/favorite status dot (clean & refined, tucked beside shoulder)
    val dotR = (cam.unit * 0.048f).coerceAtLeast(1.8f)
    val dotCenter = Offset(headCenter.x + headRx * 1.45f, headCenter.y - headRy * 0.85f)
    drawCircle(Color.White.copy(alpha = alpha), radius = dotR * 1.38f, center = dotCenter)
    drawCircle(
        color = (if (isFavorite) Color(0xFFF59E0B) else Color(0xFF10B981)).copy(alpha = alpha),
        radius = dotR,
        center = dotCenter,
    )

    // Floating minimal pill label only when zoomed, searched, filtered, or highlighted
    if (showLabel && label != null && alpha > 0.45f) {
        val labelPos = Offset(headCenter.x, headCenter.y - headRy * 2.15f)
        drawIntoCanvas { canvas ->
            val textSize = (cam.unit * 0.28f).coerceIn(9.5f, 14f)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                this.textSize = textSize
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                textAlign = android.graphics.Paint.Align.CENTER
                color = if (cam.isNight) android.graphics.Color.WHITE else 0xFF0F172A.toInt()
            }
            val tw = paint.measureText(label)
            val padX = 8f
            val h = textSize + 8f
            val bgPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isHighlighted) 0xF04F46E5.toInt()
                else if (cam.isNight) 0xDC1E293B.toInt()
                else 0xECFFFFFF.toInt()
            }
            if (isHighlighted) paint.color = android.graphics.Color.WHITE
            val rect = android.graphics.RectF(
                labelPos.x - tw * 0.5f - padX,
                labelPos.y - h * 0.5f,
                labelPos.x + tw * 0.5f + padX,
                labelPos.y + h * 0.5f,
            )
            canvas.nativeCanvas.drawRoundRect(rect, h * 0.5f, h * 0.5f, bgPaint)
            canvas.nativeCanvas.drawText(label, labelPos.x, labelPos.y + textSize * 0.34f, paint)
        }
    }
}

/**
 * Sleeping character at night tucked naturally onto a dedicated bed, daybed, capsule pod,
 * sofa, or pool lounger (no duplicate mattress when drawBaseBed = false!).
 */
fun DrawScope.drawSleepingCharacter(
    cam: IsoCamera,
    slotId: Int,
    x: Float,
    y: Float,
    z: Float,
    shirtColor: Color,
    hairColor: Color,
    skinColor: Color,
    timeSec: Float,
    isHighlighted: Boolean,
    isDimmed: Boolean,
    label: String?,
    alongY: Boolean = false,
    drawBaseBed: Boolean = false,
) {
    val alpha = (if (isDimmed) 0.30f else 1f) * cam.alpha
    val cCam = cam.copy(alpha = alpha)
    val breath = sin((timeSec * 1.45f + slotId * 0.9f).toDouble()).toFloat() * 0.020f

    // Warm soft bedside nightlight pool around the sleeping spot
    val poolCenter = cam.project(x, y, z + 0.08f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFDE68A).copy(alpha = 0.24f * alpha),
                Color(0xFF818CF8).copy(alpha = 0.09f * alpha),
                Color.Transparent,
            ),
            center = poolCenter,
            radius = (cam.unit * 1.25f).coerceAtLeast(16f),
        ),
        radius = (cam.unit * 1.25f).coerceAtLeast(16f),
        center = poolCenter,
    )

    // Subtle selection/wake ring when focused
    if (isHighlighted) {
        val rw = cam.unit * (if (alongY) 0.92f else 1.26f)
        val rh = cam.unit * (if (alongY) 0.72f else 0.62f)
        drawOval(
            color = Color(0xFFF59E0B).copy(alpha = 0.88f * alpha),
            topLeft = Offset(poolCenter.x - rw * 0.5f, poolCenter.y - rh * 0.5f),
            size = Size(rw, rh),
            style = Stroke(width = 2.0f),
        )
    }

    val bedZ = if (drawBaseBed) {
        drawIsoShadowOval(cCam, x + 0.04f, y + 0.04f, z + 0.01f, if (alongY) 0.36f else 0.58f, if (alongY) 0.58f else 0.36f, 0.24f)
        if (alongY) {
            drawIsoBox(cCam, x - 0.26f, y - 0.50f, z, 0.52f, 1.00f, 0.12f, Color(0xFFE2E8F0), Color(0xFF94A3B8), Color(0xFF64748B), Color(0x280F172A))
        } else {
            drawIsoBox(cCam, x - 0.50f, y - 0.26f, z, 1.00f, 0.52f, 0.12f, Color(0xFFE2E8F0), Color(0xFF94A3B8), Color(0xFF64748B), Color(0x280F172A))
        }
        z + 0.12f
    } else {
        z
    }

    val blanket = shirtColor.mixWith(Color(0xFF1E293B), 0.14f)
    val headPos: Offset

    if (alongY) {
        // Fluffy white pillow tucked at north (-Y) end
        drawIsoBox(
            cam = cCam,
            x = x - 0.18f, y = y - 0.43f, z = bedZ,
            dx = 0.36f, dy = 0.24f, dz = 0.09f,
            topColor = Color(0xFFFFFFFF),
            leftColor = Color(0xFFE2E8F0),
            rightColor = Color(0xFFCBD5E1),
        )
        headPos = cam.project(x, y - 0.27f, bedZ + 0.12f)
        // Folded top sheet cuff
        drawIsoBox(
            cam = cCam,
            x = x - 0.21f, y = y - 0.14f, z = bedZ,
            dx = 0.42f, dy = 0.14f, dz = 0.13f + breath * 0.6f,
            topColor = Color(0xFFF8FAFC),
            leftColor = Color(0xFFE2E8F0),
            rightColor = Color(0xFFCBD5E1),
        )
        // Warm draped breathing blanket quilt
        drawIsoBox(
            cam = cCam,
            x = x - 0.22f, y = y - 0.02f, z = bedZ,
            dx = 0.44f, dy = 0.48f, dz = 0.14f + breath,
            topColor = blanket.shade(1.06f),
            leftColor = blanket.shade(0.88f),
            rightColor = blanket.shade(0.74f),
            strokeColor = Color(0x28FFFFFF),
        )
    } else {
        // Fluffy white pillow tucked at west (-X) end
        drawIsoBox(
            cam = cCam,
            x = x - 0.43f, y = y - 0.18f, z = bedZ,
            dx = 0.24f, dy = 0.36f, dz = 0.09f,
            topColor = Color(0xFFFFFFFF),
            leftColor = Color(0xFFE2E8F0),
            rightColor = Color(0xFFCBD5E1),
        )
        headPos = cam.project(x - 0.27f, y, bedZ + 0.12f)
        // Folded top sheet cuff
        drawIsoBox(
            cam = cCam,
            x = x - 0.14f, y = y - 0.21f, z = bedZ,
            dx = 0.14f, dy = 0.42f, dz = 0.13f + breath * 0.6f,
            topColor = Color(0xFFF8FAFC),
            leftColor = Color(0xFFE2E8F0),
            rightColor = Color(0xFFCBD5E1),
        )
        // Warm draped breathing blanket quilt
        drawIsoBox(
            cam = cCam,
            x = x - 0.02f, y = y - 0.22f, z = bedZ,
            dx = 0.48f, dy = 0.44f, dz = 0.14f + breath,
            topColor = blanket.shade(1.06f),
            leftColor = blanket.shade(0.88f),
            rightColor = blanket.shade(0.74f),
            strokeColor = Color(0x28FFFFFF),
        )
    }

    // Peaceful sleeping head resting on pillow with 3D spherical shading + hair cap + closed eye arc
    val headRx = (cam.unit * 0.102f).coerceAtLeast(2.7f)
    val headRy = headRx * 0.96f
    val sleepSkin = skinColor.applyMood(cCam)
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(sleepSkin.mixWith(Color.White, 0.14f), sleepSkin, sleepSkin.shade(0.80f)),
            center = Offset(headPos.x - headRx * 0.28f, headPos.y - headRy * 0.25f),
            radius = headRx * 1.35f,
        ),
        topLeft = Offset(headPos.x - headRx, headPos.y - headRy),
        size = Size(headRx * 2f, headRy * 2f),
    )
    drawArc(
        color = hairColor.applyMood(cCam),
        startAngle = 140f,
        sweepAngle = 210f,
        useCenter = true,
        topLeft = Offset(headPos.x - headRx * 1.04f, headPos.y - headRy * 1.04f),
        size = Size(headRx * 2.08f, headRy * 1.92f),
    )
    drawArc(
        color = Color(0xFF1E293B).copy(alpha = 0.72f * alpha),
        startAngle = 15f,
        sweepAngle = 150f,
        useCenter = false,
        topLeft = Offset(headPos.x - headRx * 0.1f, headPos.y - headRy * 0.15f),
        size = Size(headRx * 0.72f, headRy * 0.46f),
        style = Stroke(width = 1.4f, cap = StrokeCap.Round),
    )

    // Floating animated "z  Z  z" sleep particles rising smoothly above character
    val zBase = cam.project(
        x + if (alongY) 0f else -0.18f,
        y + if (alongY) -0.18f else 0f,
        bedZ + 0.42f,
    )
    drawIntoCanvas { canvas ->
        for (i in 0..2) {
            val cycle = ((timeSec * 0.45f + slotId * 0.31f + i * 0.33f) % 1.0f)
            val riseY = zBase.y - cycle * cam.unit * 0.92f
            val driftX = zBase.x + sin((cycle * 5.2f + i).toDouble()).toFloat() * cam.unit * 0.14f + i * cam.unit * 0.06f
            val fadeAlpha = (sin(cycle * PI).toFloat() * alpha * 0.95f).coerceIn(0f, 1f)
            if (fadeAlpha > 0.05f) {
                val txt = if (i == 1) "Z" else "z"
                val sz = (cam.unit * (0.24f + cycle * 0.15f)).coerceIn(8f, 15f)
                val zp = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.argb(
                        (fadeAlpha * 255).toInt(),
                        199, 210, 254,
                    )
                    textSize = sz
                    typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                    textAlign = android.graphics.Paint.Align.CENTER
                }
                canvas.nativeCanvas.drawText(txt, driftX, riseY, zp)
            }
        }

        // Tiny crisp moon sleep tag if label requested
        if (label != null && alpha > 0.45f) {
            val tagY = zBase.y + cam.unit * 0.18f
            val tSize = (cam.unit * 0.24f).coerceIn(9f, 12f)
            val tp = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                textSize = tSize
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                textAlign = android.graphics.Paint.Align.CENTER
                color = 0xFFE0E7FF.toInt()
            }
            val caption = "$label • tidur"
            val tw = tp.measureText(caption)
            val pad = 7f
            val h = tSize + 7f
            val bg = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xDA1E253D.toInt()
            }
            val border = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                style = android.graphics.Paint.Style.STROKE
                strokeWidth = 1.2f
                color = 0x996366F1.toInt()
            }
            val rect = android.graphics.RectF(headPos.x - tw * 0.5f - pad, tagY - h * 0.5f, headPos.x + tw * 0.5f + pad, tagY + h * 0.5f)
            canvas.nativeCanvas.drawRoundRect(rect, h * 0.5f, h * 0.5f, bg)
            canvas.nativeCanvas.drawRoundRect(rect, h * 0.5f, h * 0.5f, border)
            canvas.nativeCanvas.drawText(caption, headPos.x, tagY + tSize * 0.34f, tp)
        }
    }
}
