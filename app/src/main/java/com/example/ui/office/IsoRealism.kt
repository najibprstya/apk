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
 * Hyper-detailed architectural scale-model tree:
 * - Multi-layer directional cast shadow
 * - Tapered organic trunk with subtle bark lighting + visible V-fork primary branches
 * - 30+ micro-leaf foliage clusters sorted bottom-to-top with 4-tier sunlight AO shading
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
    val sway = sin((timeSec * 0.9f + x * 0.7f + y * 0.5f).toDouble()).toFloat() * 0.018f * s

    // 1. Ground contact occlusion + soft angled canopy shadow
    drawDirectionalShadow(cam, x, y, z + 0.01f, rx = 0.96f * s, ry = 0.76f * s, alpha = 0.18f, shiftScale = 1.15f * s)
    drawIsoShadowOval(cam, x, y, z + 0.015f, rx = 0.24f * s, ry = 0.20f * s, alpha = 0.26f)

    // 2. Sculpted tapered trunk + root flare + branching forks
    val barkDark = Color(0xFF3E2B1E).applyMood(cam)
    val barkMid = Color(0xFF5E432F).applyMood(cam)
    val barkLit = Color(0xFF7B593E).applyMood(cam)

    val base = cam.project(x, y, z)
    val fork = cam.project(x + sway * 0.3f, y, z + 0.56f * s)
    val bLeft = cam.project(x - 0.18f * s + sway * 0.55f, y + 0.08f * s, z + 0.86f * s)
    val bRight = cam.project(x + 0.16f * s + sway * 0.6f, y - 0.10f * s, z + 0.90f * s)
    val bMid = cam.project(x + 0.02f * s + sway * 0.65f, y + 0.02f * s, z + 1.02f * s)

    val trunkW = (cam.unit * 0.135f * s).coerceAtLeast(2.6f)
    val flareW = trunkW * 1.55f

    // Root flare polygon
    val trunkPath = Path().apply {
        moveTo(base.x - flareW * 0.52f, base.y + 1f)
        lineTo(base.x + flareW * 0.52f, base.y + 1f)
        lineTo(fork.x + trunkW * 0.34f, fork.y)
        lineTo(fork.x - trunkW * 0.34f, fork.y)
        close()
    }
    drawPath(trunkPath, color = barkMid)
    // Right shaded side of trunk
    val trunkShade = Path().apply {
        moveTo(base.x + 0.5f, base.y + 1f)
        lineTo(base.x + flareW * 0.52f, base.y + 1f)
        lineTo(fork.x + trunkW * 0.34f, fork.y)
        lineTo(fork.x + 0.5f, fork.y)
        close()
    }
    drawPath(trunkShade, color = barkDark)
    // Sunlit left bark highlight
    drawLine(
        color = barkLit,
        start = Offset(base.x - flareW * 0.25f, base.y),
        end = Offset(fork.x - trunkW * 0.18f, fork.y),
        strokeWidth = (trunkW * 0.24f).coerceAtLeast(1f),
        cap = StrokeCap.Round,
    )

    // Primary organic branches tucked beneath crown
    val brW = (trunkW * 0.42f).coerceAtLeast(1.3f)
    drawLine(barkDark, fork, bLeft, strokeWidth = brW, cap = StrokeCap.Round)
    drawLine(barkDark, fork, bRight, strokeWidth = brW * 0.92f, cap = StrokeCap.Round)
    drawLine(barkMid, fork, bMid, strokeWidth = brW * 0.78f, cap = StrokeCap.Round)

    // 3. Realistic 4-palette botanical foliage cluster system
    val palettes = listOf(
        // Deep architectural ficus/oak
        listOf(Color(0xFF17361B), Color(0xFF235224), Color(0xFF397631), Color(0xFF5D9E42), Color(0xFF8CC45B)),
        // Warm olive/cypress green
        listOf(Color(0xFF213D19), Color(0xFF315A23), Color(0xFF4A7E2E), Color(0xFF6FA13F), Color(0xFF9CCB58)),
        // Rich emerald park tree
        listOf(Color(0xFF13331F), Color(0xFF1E4E2D), Color(0xFF2E723C), Color(0xFF4D994E), Color(0xFF7DC063)),
    )
    val pal = palettes[variant % palettes.size].map { it.applyMood(cam) }

    val crownCenter = cam.project(x + sway, y, z + 1.12f * s)
    val crownR = cam.unit * 0.56f * s

    // Helper draws an organic irregular leaf cluster (3 slightly offset lobes)
    fun drawLeafTuft(cx: Float, cy: Float, r: Float, color: Color, seed: Int) {
        val jx = (pseudoRand(seed + 1) - 0.5f) * r * 0.35f
        val jy = (pseudoRand(seed + 2) - 0.5f) * r * 0.28f
        drawCircle(color, radius = r, center = Offset(cx, cy))
        drawCircle(color, radius = r * 0.78f, center = Offset(cx + jx + r * 0.36f, cy + jy + r * 0.14f))
        drawCircle(color, radius = r * 0.72f, center = Offset(cx - jx - r * 0.32f, cy - jy + r * 0.12f))
    }

    // Build 32 deterministic spherical clusters distributed across crown volume
    val seedBase = variant * 113 + (x * 17f + y * 29f).toInt()
    val tufts = (0 until 32).map { i ->
        val u = pseudoRand(seedBase + i * 7)
        val v = pseudoRand(seedBase + i * 7 + 1)
        val w = pseudoRand(seedBase + i * 7 + 2)
        val angle = u * (2.0 * PI).toFloat()
        val spread = 0.26f + v * 0.72f
        val ox = cos(angle) * spread * crownR * (if (variant == 1) 0.92f else 1.06f)
        val oy = sin(angle) * spread * crownR * 0.68f - (0.36f - v * 0.28f) * crownR * 0.45f
        // Elevation bias for natural asymmetric dome silhouette
        val heightBias = (1f - spread * 0.65f) * (-0.34f * crownR) + (w - 0.5f) * crownR * 0.36f
        val px = crownCenter.x + ox
        val py = crownCenter.y + oy + heightBias
        // Sun comes from top-left (-x, -y)
        val lightScore = ((-ox / crownR) * 0.48f + (-(oy + heightBias) / crownR) * 0.68f + 0.50f).coerceIn(0f, 1f)
        val sizeR = crownR * (0.19f + pseudoRand(seedBase + i * 7 + 3) * 0.14f)
        Triple(Offset(px, py), sizeR, lightScore) to i
    }.sortedBy { it.first.first.y } // draw upper/back deeper tufts smoothly layered

    // Pass A: Deep underside occlusion rim
    tufts.forEach { (data, idx) ->
        val (pos, r, light) = data
        if (light < 0.46f) {
            drawLeafTuft(pos.x + r * 0.1f, pos.y + r * 0.22f, r * 1.12f, pal[0], seedBase + idx)
        }
    }
    // Pass B: Core foliage mass with 4-tier directional lighting
    tufts.forEach { (data, idx) ->
        val (pos, r, light) = data
        val colorIdx = when {
            light < 0.24f -> 0
            light < 0.45f -> 1
            light < 0.67f -> 2
            light < 0.85f -> 3
            else -> 4
        }
        drawLeafTuft(pos.x, pos.y, r, pal[colorIdx], seedBase + idx * 3)
    }
    // Pass C: Subtle top-left sunlit leaf specks for crisp diorama realism
    tufts.takeLast(11).forEach { (data, idx) ->
        val (pos, r, light) = data
        if (light > 0.58f) {
            drawCircle(
                color = pal[4].copy(alpha = (0.76f * cam.alpha).coerceIn(0f, 1f)),
                radius = r * 0.44f,
                center = Offset(pos.x - r * 0.24f, pos.y - r * 0.28f),
            )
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
) {
    val alpha = (if (isDimmed) 0.26f else 1f) * cam.alpha
    val cCam = cam.copy(alpha = alpha)

    // Subtle walk bounce or calm standing breath
    val swing = if (isWalking) sin(walkPhase.toDouble()).toFloat() else 0f
    val bob = if (isWalking) kotlin.math.abs(sin(walkPhase.toDouble()).toFloat()) * 0.026f else sin(walkPhase * 0.5).toFloat() * 0.008f

    val footBase = cam.project(x, y, z)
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

    // Refined anatomical heights (total ~1.04 iso units -> tall, elegant architectural silhouette!)
    val pelvis = cam.project(x, y, z + 0.46f + bob)
    val waist = cam.project(x, y, z + 0.54f + bob)
    val chest = cam.project(x, y, z + 0.72f + bob)
    val shoulderY = z + 0.76f + bob
    val shoulder = cam.project(x, y, shoulderY)
    val neck = cam.project(x, y, z + 0.84f + bob)
    val headCenter = cam.project(x, y, z + 0.93f + bob)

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

    // Back arm (behind torso)
    val backShoulder = Offset(shoulder.x - shoulderHalfW * 0.88f, shoulder.y + 1f)
    val backElbow = Offset(backShoulder.x - shoulderHalfW * 0.35f - swing * cam.unit * 0.05f, chest.y + cam.unit * 0.10f)
    val backHand = Offset(backElbow.x - swing * cam.unit * 0.08f, pelvis.y + cam.unit * 0.04f)
    drawLine(shirtShade, backShoulder, backElbow, strokeWidth = armStroke, cap = StrokeCap.Round)
    drawLine(shirtShade, backElbow, backHand, strokeWidth = armStroke * 0.88f, cap = StrokeCap.Round)
    drawCircle(skinShade, radius = armStroke * 0.48f, center = backHand)

    // Articulated back & front legs with knees and shoes
    val strideA = swing * 0.12f
    val liftA = if (swing > 0) swing * 0.04f else 0f
    val strideB = -swing * 0.12f
    val liftB = if (swing < 0) -swing * 0.04f else 0f

    val backHip = Offset(pelvis.x - hipHalfW * 0.55f, pelvis.y)
    val backKnee = cam.project(x - 0.03f + strideB * 0.55f, y - 0.02f, z + 0.24f + liftB * 0.5f)
    val backFoot = cam.project(x - 0.04f + strideB, y - 0.02f, z + 0.025f + liftB)
    drawLine(pantsBack, backHip, backKnee, strokeWidth = legStroke, cap = StrokeCap.Round)
    drawLine(pantsBack, backKnee, backFoot, strokeWidth = legStroke * 0.86f, cap = StrokeCap.Round)
    drawRoundRect(
        color = shoeColor,
        topLeft = Offset(backFoot.x - legStroke * 0.6f, backFoot.y - legStroke * 0.3f),
        size = Size(legStroke * 1.45f, legStroke * 0.62f),
        cornerRadius = CornerRadius(legStroke * 0.3f, legStroke * 0.3f),
    )

    val frontHip = Offset(pelvis.x + hipHalfW * 0.55f, pelvis.y)
    val frontKnee = cam.project(x + 0.03f + strideA * 0.55f, y + 0.02f, z + 0.24f + liftA * 0.5f)
    val frontFoot = cam.project(x + 0.04f + strideA, y + 0.02f, z + 0.025f + liftA)
    drawLine(pantsFront, frontHip, frontKnee, strokeWidth = legStroke, cap = StrokeCap.Round)
    drawLine(pantsFront, frontKnee, frontFoot, strokeWidth = legStroke * 0.86f, cap = StrokeCap.Round)
    drawRoundRect(
        color = shoeColor,
        topLeft = Offset(frontFoot.x - legStroke * 0.55f, frontFoot.y - legStroke * 0.3f),
        size = Size(legStroke * 1.48f, legStroke * 0.62f),
        cornerRadius = CornerRadius(legStroke * 0.3f, legStroke * 0.3f),
    )

    // Tailored torso silhouette (slightly wider at shoulders, tapered at waist)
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
            colors = listOf(shirtLit, shirt, shirtShade),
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

    // Front swinging arm + hand
    val frontShoulder = Offset(shoulder.x + shoulderHalfW * 0.85f, shoulder.y + 1.2f)
    val frontElbow = Offset(frontShoulder.x + shoulderHalfW * 0.28f + swing * cam.unit * 0.05f, chest.y + cam.unit * 0.11f)
    val frontHand = Offset(frontElbow.x + swing * cam.unit * 0.08f, pelvis.y + cam.unit * 0.05f)
    drawLine(shirt, frontShoulder, frontElbow, strokeWidth = armStroke, cap = StrokeCap.Round)
    drawLine(shirtLit, frontElbow, frontHand, strokeWidth = armStroke * 0.88f, cap = StrokeCap.Round)
    drawCircle(skin, radius = armStroke * 0.48f, center = frontHand)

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
                topLeft = Offset(headCenter.x - headRx * 0.72f, headCenter.y - headRy * 0.32f),
                size = Size(headRx * 1.44f, headRy * 1.25f),
            )
        }
        2 -> {
            // Ponytail / bun silhouette
            drawArc(
                color = hair,
                startAngle = 175f,
                sweepAngle = 190f,
                useCenter = true,
                topLeft = Offset(headCenter.x - headRx * 1.06f, headCenter.y - headRy * 1.10f),
                size = Size(headRx * 2.12f, headRy * 1.42f),
            )
            drawCircle(hair.shade(0.85f), radius = headRx * 0.56f, center = Offset(headCenter.x - headRx * 1.0f, headCenter.y - headRy * 0.35f))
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

    // Peaceful sleeping head resting on pillow with hair cap + closed eye arc
    val headRx = (cam.unit * 0.102f).coerceAtLeast(2.7f)
    val headRy = headRx * 0.96f
    drawOval(
        color = skinColor.applyMood(cCam),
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
