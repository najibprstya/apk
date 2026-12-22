package com.example.ui.office

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

private fun refRand(seed: Int): Float {
    val v = sin(seed * 12.9898 + 78.233) * 43758.5453
    return (v - floor(v)).toFloat()
}

// =========================================================================
// Photorealistic Architectural Surfaces (Concrete Micro-Cement & Honey Oak)
// =========================================================================

internal fun DrawScope.drawRealisticConcreteSlab(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    dx: Float,
    dy: Float,
    tileSize: Float = 2.0f,
    seedBase: Int = 11,
) {
    val base = if (cam.isNight) Color(0xFF3E4552) else Color(0xFFB5B8BC)
    drawIsoBox(cam, x, y, z, dx, dy, 0.014f, base, drawLeft = false, drawRight = false, useGradient = false)

    // Mottled architectural trowel concrete variation across tile grid
    val cols = (dx / tileSize).toInt().coerceAtLeast(1)
    val rows = (dy / tileSize).toInt().coerceAtLeast(1)
    val stepX = dx / cols
    val stepY = dy / rows
    for (ix in 0 until cols) {
        for (iy in 0 until rows) {
            val r = refRand(seedBase + ix * 37 + iy * 101)
            val shadeF = 0.94f + r * 0.12f
            val tx = x + ix * stepX
            val ty = y + iy * stepY
            val tileCol = base.shade(shadeF).applyMood(cam)
            drawIsoQuad(
                cam.project(tx, ty, z + 0.015f),
                cam.project(tx + stepX, ty, z + 0.015f),
                cam.project(tx + stepX, ty + stepY, z + 0.015f),
                cam.project(tx, ty + stepY, z + 0.015f),
                fill = tileCol,
            )
        }
    }

    // Crisp subtle expansion joint grout lines
    val seam = (if (cam.isNight) Color(0xFF566070) else Color(0xFF8F949B)).copy(alpha = 0.34f * cam.alpha)
    for (ix in 1 until cols) {
        val gx = x + ix * stepX
        drawLine(seam, cam.project(gx, y, z + 0.016f), cam.project(gx, y + dy, z + 0.016f), strokeWidth = 0.7f)
    }
    for (iy in 1 until rows) {
        val gy = y + iy * stepY
        drawLine(seam, cam.project(x, gy, z + 0.016f), cam.project(x + dx, gy, z + 0.016f), strokeWidth = 0.7f)
    }
}

internal fun DrawScope.drawRealisticOakPlankFloor(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    dx: Float,
    dy: Float,
    plankWidth: Float = 0.56f,
    seedBase: Int = 71,
) {
    val base = if (cam.isNight) Color(0xFF6B533B) else Color(0xFFC8A57B)
    drawIsoBox(cam, x, y, z, dx, dy, 0.014f, base, drawLeft = false, drawRight = false, useGradient = false)

    val plankCount = (dy / plankWidth).toInt().coerceAtLeast(1)
    val pw = dy / plankCount
    val seam = (if (cam.isNight) Color(0xFF423120) else Color(0xFF9C764D)).copy(alpha = 0.42f * cam.alpha)
    val endJoint = (if (cam.isNight) Color(0xFF4A3826) else Color(0xFFA98359)).copy(alpha = 0.28f * cam.alpha)
    val palettes = listOf(0.93f, 0.98f, 1.03f, 1.07f, 0.96f, 1.01f)

    for (row in 0 until plankCount) {
        val ry = y + row * pw
        val r = refRand(seedBase + row * 19)
        val segCount = 3
        val offsetX = (r * 0.65f)
        var curX = x
        for (seg in 0..segCount) {
            val endX = if (seg == segCount) x + dx else (x + (seg + 0.65f) * (dx / segCount) + offsetX).coerceIn(curX + 0.4f, x + dx)
            if (endX <= curX + 0.05f) continue
            val tone = palettes[(row + seg * 2) % palettes.size]
            val pCol = base.shade(tone).applyMood(cam)
            drawIsoQuad(
                cam.project(curX, ry, z + 0.015f),
                cam.project(endX, ry, z + 0.015f),
                cam.project(endX, ry + pw, z + 0.015f),
                cam.project(curX, ry + pw, z + 0.015f),
                fill = pCol,
            )
            if (seg < segCount && endX < x + dx - 0.1f) {
                drawLine(endJoint, cam.project(endX, ry, z + 0.016f), cam.project(endX, ry + pw, z + 0.016f), strokeWidth = 0.55f)
            }
            curX = endX
            if (curX >= x + dx - 0.05f) break
        }
        drawLine(seam, cam.project(x, ry, z + 0.016f), cam.project(x + dx, ry, z + 0.016f), strokeWidth = 0.65f)
    }

    // Subtle soft daylight wood sheen streak
    if (!cam.isNight) {
        val s0 = cam.project(x + dx * 0.18f, y + dy * 0.1f, z + 0.017f)
        val s1 = cam.project(x + dx * 0.85f, y + dy * 0.9f, z + 0.017f)
        drawIsoQuad(
            cam.project(x + dx * 0.10f, y, z + 0.017f),
            cam.project(x + dx * 0.52f, y, z + 0.017f),
            cam.project(x + dx * 0.95f, y + dy, z + 0.017f),
            cam.project(x + dx * 0.48f, y + dy, z + 0.017f),
            fill = Color.Transparent,
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.09f * cam.alpha), Color.Transparent),
                start = s0,
                end = s1,
            ),
        )
    }
}

// =========================================================================
// Architectural Curtain Glass & Stepped White Window Gallery (Reference!)
// =========================================================================

internal fun DrawScope.drawArchitecturalCurtainWallX(
    cam: IsoCamera,
    x0: Float,
    x1: Float,
    y: Float,
    z: Float,
    h: Float,
    isFront: Boolean = false,
    oakBaseTrim: Boolean = false,
    mullionStep: Float = 1.65f,
) {
    val frame = (if (cam.isNight) Color(0xFF475569) else Color(0xFF56606B)).applyMood(cam)
    val frameDark = (if (cam.isNight) Color(0xFF334155) else Color(0xFF3F4750)).applyMood(cam)
    val glassBot = (if (cam.isNight) Color(0xFF1E3A5F) else Color(0xFF7B8E9C)).copy(alpha = (if (isFront) 0.28f else 0.44f) * cam.alpha)
    val glassTop = (if (cam.isNight) Color(0xFF0F2540) else Color(0xFFBACAD6)).copy(alpha = (if (isFront) 0.22f else 0.36f) * cam.alpha)

    // Perimeter base sill (warm oak skirting on south-east facade just like reference!)
    if (oakBaseTrim) {
        drawIsoBox(cam, x0, y - 0.07f, z, x1 - x0, 0.14f, 0.13f, Color(0xFFA97B4F), Color(0xFF91663E), Color(0xFF76512E))
    } else {
        drawIsoBox(cam, x0, y - 0.06f, z, x1 - x0, 0.12f, 0.12f, Color(0xFFC5CCD3), Color(0xFF8C96A2), Color(0xFF64707C))
    }

    // Reflective tinted blue-grey glazing gradient
    val p0 = cam.project(x0, y, z + 0.12f)
    val p1 = cam.project(x1, y, z + 0.12f)
    val p2 = cam.project(x1, y, z + h)
    val p3 = cam.project(x0, y, z + h)
    drawIsoQuad(
        p0, p1, p2, p3,
        fill = glassBot,
        brush = Brush.linearGradient(colors = listOf(glassTop, glassBot, glassTop.copy(alpha = glassBot.alpha * 0.85f)), start = p3, end = p1),
    )

    // Crisp subtle diagonal sky reflection panes
    val shineCol = Color.White.copy(alpha = (if (cam.isNight) 0.07f else 0.18f) * cam.alpha)
    var sx = x0 + 0.6f
    while (sx + 1.1f < x1) {
        drawIsoQuad(
            cam.project(sx, y, z + h * 0.90f),
            cam.project(sx + 0.52f, y, z + h * 0.90f),
            cam.project(sx + 1.05f, y, z + 0.18f),
            cam.project(sx + 0.55f, y, z + 0.18f),
            fill = shineCol,
        )
        sx += 3.8f
    }

    // Mid-height architectural horizontal transom rail
    val midZ = z + h * 0.72f
    drawLine(frame.copy(alpha = 0.75f * cam.alpha), cam.project(x0, y, midZ), cam.project(x1, y, midZ), strokeWidth = (cam.unit * 0.055f).coerceIn(1.1f, 2.2f))

    // Thick dark anodized vertical aluminum mullions
    val mullW = (cam.unit * 0.088f).coerceIn(1.8f, 3.6f)
    var gx = x0
    while (gx <= x1 + 0.02f) {
        val cx = gx.coerceAtMost(x1)
        drawLine(frameDark, cam.project(cx, y, z), cam.project(cx, y, z + h), strokeWidth = mullW)
        drawLine(Color(0xFF94A3B8).copy(alpha = 0.35f * cam.alpha), cam.project(cx, y, z + 0.12f), cam.project(cx, y, z + h), strokeWidth = mullW * 0.25f)
        gx += mullionStep
    }

    // Chunky top anodized aluminum coping rail
    drawIsoBox(cam, x0 - 0.03f, y - 0.06f, z + h - 0.04f, (x1 - x0) + 0.06f, 0.12f, 0.08f, Color(0xFF7B8794), frame, frameDark)
}

internal fun DrawScope.drawArchitecturalCurtainWallY(
    cam: IsoCamera,
    y0: Float,
    y1: Float,
    x: Float,
    z: Float,
    h: Float,
    isFront: Boolean = false,
    oakBaseTrim: Boolean = false,
    mullionStep: Float = 1.65f,
) {
    val frame = (if (cam.isNight) Color(0xFF475569) else Color(0xFF56606B)).applyMood(cam)
    val frameDark = (if (cam.isNight) Color(0xFF334155) else Color(0xFF3F4750)).applyMood(cam)
    val glassBot = (if (cam.isNight) Color(0xFF1E3A5F) else Color(0xFF738796)).copy(alpha = (if (isFront) 0.26f else 0.42f) * cam.alpha)
    val glassTop = (if (cam.isNight) Color(0xFF0F2540) else Color(0xFFB3C3D0)).copy(alpha = (if (isFront) 0.20f else 0.34f) * cam.alpha)

    if (oakBaseTrim) {
        drawIsoBox(cam, x - 0.07f, y0, z, 0.14f, y1 - y0, 0.13f, Color(0xFFA97B4F), Color(0xFF91663E), Color(0xFF76512E))
    } else {
        drawIsoBox(cam, x - 0.06f, y0, z, 0.12f, y1 - y0, 0.12f, Color(0xFFC5CCD3), Color(0xFF8C96A2), Color(0xFF64707C))
    }

    val p0 = cam.project(x, y0, z + 0.12f)
    val p1 = cam.project(x, y1, z + 0.12f)
    val p2 = cam.project(x, y1, z + h)
    val p3 = cam.project(x, y0, z + h)
    drawIsoQuad(
        p0, p1, p2, p3,
        fill = glassBot,
        brush = Brush.linearGradient(colors = listOf(glassTop, glassBot, glassTop.copy(alpha = glassBot.alpha * 0.85f)), start = p3, end = p1),
    )

    val shineCol = Color.White.copy(alpha = (if (cam.isNight) 0.06f else 0.16f) * cam.alpha)
    var sy = y0 + 0.6f
    while (sy + 1.1f < y1) {
        drawIsoQuad(
            cam.project(x, sy, z + h * 0.90f),
            cam.project(x, sy + 0.50f, z + h * 0.90f),
            cam.project(x, sy + 1.00f, z + 0.18f),
            cam.project(x, sy + 0.52f, z + 0.18f),
            fill = shineCol,
        )
        sy += 3.8f
    }

    val midZ = z + h * 0.72f
    drawLine(frame.copy(alpha = 0.75f * cam.alpha), cam.project(x, y0, midZ), cam.project(x, y1, midZ), strokeWidth = (cam.unit * 0.055f).coerceIn(1.1f, 2.2f))

    val mullW = (cam.unit * 0.088f).coerceIn(1.8f, 3.6f)
    var gy = y0
    while (gy <= y1 + 0.02f) {
        val cy = gy.coerceAtMost(y1)
        drawLine(frameDark, cam.project(x, cy, z), cam.project(x, cy, z + h), strokeWidth = mullW)
        drawLine(Color(0xFF94A3B8).copy(alpha = 0.35f * cam.alpha), cam.project(x, cy, z + 0.12f), cam.project(x, cy, z + h), strokeWidth = mullW * 0.25f)
        gy += mullionStep
    }

    drawIsoBox(cam, x - 0.06f, y0 - 0.03f, z + h - 0.04f, 0.12f, (y1 - y0) + 0.06f, 0.08f, Color(0xFF7B8794), frame, frameDark)
}

/**
 * The iconic stepped-out white plaster gallery wall with recessed tall vertical glass bays
 * right behind the dark slate 5-bush planter trough (front-left of reference image!).
 */
internal fun DrawScope.drawWhitePillarWindowFacadeX(
    cam: IsoCamera,
    x0: Float,
    x1: Float,
    y: Float,
    z: Float,
    h: Float,
    bayCount: Int = 7,
) {
    val whiteTop = Color(0xFFFAF8F3)
    val whiteFront = Color(0xFFEBE7DF)
    val whiteSide = Color(0xFFD5CFC4)
    val sillH = 0.18f
    val headerH = 0.20f
    val wallT = 0.24f

    // Continuous top header lintel & bottom sill beam
    drawIsoBox(cam, x0, y, z, x1 - x0, wallT, sillH, whiteTop, whiteFront, whiteSide, Color(0x1C0F172A))
    drawIsoBox(cam, x0, y, z + h - headerH, x1 - x0, wallT, headerH, whiteTop, whiteFront, whiteSide, Color(0x1C0F172A))

    // Recessed tinted vertical glass ribbon
    val gTop = (if (cam.isNight) Color(0xFF1E3A5F) else Color(0xFF9FB2C0)).copy(alpha = 0.38f * cam.alpha)
    val gBot = (if (cam.isNight) Color(0xFF0F2540) else Color(0xFF5D6E7B)).copy(alpha = 0.32f * cam.alpha)
    val gp0 = cam.project(x0 + 0.25f, y + wallT * 0.55f, z + sillH)
    val gp1 = cam.project(x1 - 0.25f, y + wallT * 0.55f, z + sillH)
    val gp2 = cam.project(x1 - 0.25f, y + wallT * 0.55f, z + h - headerH)
    val gp3 = cam.project(x0 + 0.25f, y + wallT * 0.55f, z + h - headerH)
    drawIsoQuad(gp0, gp1, gp2, gp3, fill = gBot, brush = Brush.linearGradient(colors = listOf(gTop, gBot), start = gp3, end = gp1))

    // Thick sculpted white architectural pillars dividing the glass bays
    val span = (x1 - x0) / bayCount.coerceAtLeast(1)
    val pillarW = 0.34f
    for (i in 0..bayCount) {
        val px = (x0 + i * span - (if (i == bayCount) pillarW else 0f)).coerceIn(x0, x1 - pillarW)
        drawIsoBox(cam, px, y, z + sillH, pillarW, wallT, h - sillH - headerH, whiteTop, whiteFront, whiteSide, Color(0x180F172A))
        // Subtle dark slim window frame inside each bay
        if (i < bayCount) {
            val midX = px + pillarW + (span - pillarW) * 0.5f
            if (midX < x1 - 0.2f) {
                drawLine(Color(0xFF475569).copy(alpha = 0.48f * cam.alpha), cam.project(px + pillarW, y + wallT * 0.55f, z + h * 0.52f), cam.project((px + span).coerceAtMost(x1), y + wallT * 0.55f, z + h * 0.52f), strokeWidth = 1.1f)
            }
        }
    }
}

// =========================================================================
// Centerpiece U/L-Shaped Vertical-Slat Walnut Planter & Built-In Seating Nook
// =========================================================================

internal fun DrawScope.drawSignatureWalnutPlanterHub(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    w: Float,
    d: Float,
    timeSec: Float,
) {
    val oakTop = Color(0xFFA97B4D)
    val oakLeft = Color(0xFF8E633A)
    val oakRight = Color(0xFF704C2B)
    val slatGroove = Color(0xFF4A3018).copy(alpha = 0.52f * cam.alpha)

    // Cast ground shadows & ambient occlusion
    drawCastWallShadow(cam, x, y, z + 0.005f, w, d, 1.05f, strength = 0.22f)
    drawIsoAoSeam(cam, x + 0.08f, y + 0.12f, z + 0.007f, w, d, strength = 0.20f)

    // 1. Rear-north & left-west tall vertical-slat walnut planter walls (L-shape!)
    val wallH = 1.02f
    val backD = 1.08f
    drawIsoBox(cam, x, y, z, w, backD, wallH, oakTop, oakLeft, oakRight, Color(0x280F172A))
    // Left vertical acoustic wing wrapping toward south
    val wingW = 1.25f
    drawIsoBox(cam, x, y + backD, z, wingW, d - backD, wallH, oakTop, oakLeft, oakRight, Color(0x280F172A))
    // Front-left small planter accent pillar (distinct notch matching reference!)
    drawIsoBox(cam, x + wingW, y + d - 0.88f, z, 0.88f, 0.88f, 0.86f, oakTop, oakLeft, oakRight, Color(0x260F172A))
    drawIsoBox(cam, x + wingW + 0.10f, y + d - 0.78f, z + 0.84f, 0.68f, 0.68f, 0.04f, Color(0xFF3A2E24))
    drawLushBushCluster(cam, x + wingW + 0.44f, y + d - 0.44f, z + 0.88f, 0.44f, timeSec + 2.3f)

    // Crisp vertical timber slats along ALL visible exterior walnut faces
    var sx = x + 0.18f
    while (sx < x + w) {
        drawLine(slatGroove, cam.project(sx, y + backD + 0.01f, z + 0.02f), cam.project(sx, y + backD + 0.01f, z + wallH - 0.02f), strokeWidth = 0.95f)
        sx += 0.20f
    }
    var sxF = x + 0.18f
    while (sxF < x + wingW + 0.86f) {
        drawLine(slatGroove, cam.project(sxF, y + d + 0.01f, z + 0.02f), cam.project(sxF, y + d + 0.01f, z + (if (sxF < x + wingW) wallH else 0.86f) - 0.02f), strokeWidth = 0.95f)
        sxF += 0.20f
    }
    var syR = y + 0.18f
    while (syR < y + backD) {
        drawLine(slatGroove, cam.project(x + w + 0.01f, syR, z + 0.02f), cam.project(x + w + 0.01f, syR, z + wallH - 0.02f), strokeWidth = 0.95f)
        syR += 0.20f
    }

    // 2. Built-in warm recessed wood bench seating alcove tucked inside the L-corner!
    val benchX = x + wingW
    val benchY = y + backD
    val benchW = w - wingW - 0.14f
    drawIsoBox(cam, benchX, benchY, z, benchW, 0.72f, 0.36f, Color(0xFFB88C60), Color(0xFF8C623B), Color(0xFF704C2B), Color(0x220F172A))
    drawIsoBox(cam, benchX, benchY + 0.02f, z + 0.36f, benchW, 0.14f, 0.38f, Color(0xFFC79D72), Color(0xFF9C724A), Color(0xFF7D5836))
    // Cushions
    drawIsoBox(cam, benchX + 0.18f, benchY + 0.18f, z + 0.36f, 0.88f, 0.48f, 0.08f, Color(0xFF94A3B8), Color(0xFF64748B), Color(0xFF475569))
    drawIsoBox(cam, benchX + 1.24f, benchY + 0.18f, z + 0.36f, 0.88f, 0.48f, 0.08f, Color(0xFFE5DFD3), Color(0xFFCBD5E1), Color(0xFF94A3B8))

    // 3. Soil trough & dense overflowing lush emerald foliage along the upper L-planter!
    drawIsoBox(cam, x + 0.12f, y + 0.12f, z + wallH - 0.03f, w - 0.24f, backD - 0.24f, 0.05f, Color(0xFF3E3228))
    drawIsoBox(cam, x + 0.12f, y + backD - 0.10f, z + wallH - 0.03f, wingW - 0.24f, d - backD - 0.04f, 0.05f, Color(0xFF3E3228))

    for (i in 0..5) {
        drawLushBushCluster(cam, x + 0.56f + i * 0.78f, y + 0.52f, z + wallH + 0.01f, 0.60f + (i % 2) * 0.10f, timeSec + i * 0.4f)
    }
    for (j in 0..1) {
        drawLushBushCluster(cam, x + 0.62f, y + backD + 0.58f + j * 0.74f, z + wallH + 0.01f, 0.56f + (j % 2) * 0.08f, timeSec + 1.8f + j * 0.5f)
    }
}

// =========================================================================
// Detailed Architectural Interior Furniture (Chairs, Shelving, Plants, Boards)
// =========================================================================

/**
 * Realistic ergonomic dark mesh swivel office chair (5-star base, cylinder, seat, curved backrest).
 */
internal fun DrawScope.drawErgonomicOfficeChair(
    cam: IsoCamera,
    cx: Float,
    cy: Float,
    z: Float,
    facingY: Float = -1f, // -1 faces north (-Y), +1 faces south (+Y)
) {
    val frame = Color(0xFF1E293B).applyMood(cam)
    val seat = Color(0xFF334155).applyMood(cam)
    val back = Color(0xFF27303F).applyMood(cam)

    // Soft contact AO shadow
    drawIsoShadowOval(cam, cx, cy, z + 0.01f, 0.24f, 0.24f, alpha = 0.22f)
    // 5-star caster legs
    val hub = cam.project(cx, cy, z + 0.05f)
    for (i in 0..4) {
        val a = i * (Math.PI.toFloat() * 2f / 5f)
        drawLine(frame, hub, cam.project(cx + cos(a) * 0.19f, cy + sin(a) * 0.19f, z + 0.02f), strokeWidth = 1.4f, cap = StrokeCap.Round)
    }
    // Center pneumatic post + padded cushion seat
    drawLine(frame, hub, cam.project(cx, cy, z + 0.24f), strokeWidth = 2.0f)
    drawIsoBox(cam, cx - 0.19f, cy - 0.18f, z + 0.22f, 0.38f, 0.36f, 0.06f, seat, seat.shade(0.86f), seat.shade(0.75f), Color(0x300F172A))
    // Curved mesh backrest opposite facing direction
    val by = if (facingY < 0f) cy + 0.14f else cy - 0.20f
    drawIsoBox(cam, cx - 0.17f, by, z + 0.28f, 0.34f, 0.06f, 0.32f, back.mixWith(Color.White, 0.1f), back, back.shade(0.75f), Color(0x350F172A))
}

/**
 * Tall sleek white wall-mounted chrome/metal open shelving rack filled with neat binders & boxes
 * (matches the signature central studio corridor rack in the reference image!).
 */
internal fun DrawScope.drawChromeLibraryRack(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    length: Float,
    isAlongX: Boolean = true,
) {
    val shelfTop = Color(0xFFF8FAFC)
    val shelfSide = Color(0xFFDDE3EA)
    val chrome = Color(0xFF94A3B8).applyMood(cam)
    val depth = 0.38f
    val totalH = 1.18f

    drawCastWallShadow(cam, x, y, z + 0.004f, if (isAlongX) length else depth, if (isAlongX) depth else length, totalH * 0.5f, strength = 0.12f)

    // 4 vertical slim chrome uprights
    val postCount = 4
    for (i in 0 until postCount) {
        val off = i * (length / (postCount - 1))
        val px = if (isAlongX) x + off else x
        val py = if (isAlongX) y else y + off
        drawLine(chrome, cam.project(px, py + (if (isAlongX) depth else 0f), z), cam.project(px, py + (if (isAlongX) depth else 0f), z + totalH), strokeWidth = 1.6f)
        drawLine(chrome, cam.project(px + (if (isAlongX) 0f else depth), py, z), cam.project(px + (if (isAlongX) 0f else depth), py, z + totalH), strokeWidth = 1.6f)
    }

    // 3 horizontal gleaming white shelves with neat architectural binders & archive boxes
    val binderCols = listOf(Color(0xFFCBD5E1), Color(0xFF64748B), Color(0xFF94A3B8), Color(0xFFE2E8F0), Color(0xFF475569), Color(0xFFD6CFC3))
    listOf(0.28f, 0.64f, 1.00f).forEachIndexed { si, sh ->
        if (isAlongX) {
            drawIsoBox(cam, x, y, z + sh, length, depth, 0.035f, shelfTop, shelfSide, shelfSide.shade(0.86f), Color(0x280F172A))
            for (bi in 0..5) {
                val bx = x + 0.16f + bi * ((length - 0.38f) / 6f)
                val bh = 0.14f + ((bi + si) % 3) * 0.04f
                drawIsoBox(cam, bx, y + 0.08f, z + sh + 0.035f, 0.22f, 0.20f, bh, binderCols[(bi + si) % binderCols.size])
            }
        } else {
            drawIsoBox(cam, x, y, z + sh, depth, length, 0.035f, shelfTop, shelfSide, shelfSide.shade(0.86f), Color(0x280F172A))
            for (bi in 0..5) {
                val by = y + 0.16f + bi * ((length - 0.38f) / 6f)
                val bh = 0.14f + ((bi + si) % 3) * 0.04f
                drawIsoBox(cam, x + 0.08f, by, z + sh + 0.035f, 0.20f, 0.22f, bh, binderCols[(bi + si) % binderCols.size])
            }
        }
    }
}

/**
 * Tall lush architectural indoor dracaena/palm in a matte white ceramic floor pot
 * (matches the signature tall corner palms flanking the TV console & conference wall!).
 */
internal fun DrawScope.drawTallPalmPlanter(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    scale: Float = 1.0f,
    timeSec: Float = 0f,
) {
    drawDirectionalShadow(cam, x, y, z + 0.01f, 0.44f * scale, 0.34f * scale, alpha = 0.20f, shiftScale = 0.55f)
    val potR = 0.22f * scale
    // Rounded matte white architectural pot
    drawIsoBox(cam, x - potR, y - potR, z, potR * 2f, potR * 2f, 0.38f * scale, Color(0xFFF3F4F6), Color(0xFFE5E7EB), Color(0xFFCBD5E1), Color(0x220F172A))
    drawIsoBox(cam, x - potR * 0.78f, y - potR * 0.78f, z + 0.36f * scale, potR * 1.56f, potR * 1.56f, 0.04f, Color(0xFF3F3328), useGradient = false)

    val sway = sin((timeSec * 0.9f + x * 0.8f).toDouble()).toFloat() * 0.025f * scale
    val stemBase = cam.project(x, y, z + 0.38f * scale)
    val leafCols = listOf(Color(0xFF234D2A), Color(0xFF346B37), Color(0xFF4F8E47), Color(0xFF72B15B))

    // Graceful arching palm fronds radiating outward
    for (i in 0..8) {
        val ang = i * (Math.PI.toFloat() * 2f / 9f) + 0.2f
        val tierH = if (i % 2 == 0) 0.88f else 1.18f
        val reach = (if (i % 2 == 0) 0.54f else 0.42f) * scale
        val lx = x + cos(ang) * reach + sway
        val ly = y + sin(ang) * reach
        val lz = z + tierH * scale
        val ctrl = cam.project(x + cos(ang) * reach * 0.45f, y + sin(ang) * reach * 0.45f, z + (tierH + 0.18f) * scale)
        val tip = cam.project(lx, ly, lz)
        val frondPath = Path().apply {
            moveTo(stemBase.x, stemBase.y)
            quadraticTo(ctrl.x, ctrl.y, tip.x, tip.y)
        }
        val col = leafCols[i % leafCols.size].applyMood(cam)
        drawPath(frondPath, color = col, style = Stroke(width = (cam.unit * 0.09f * scale).coerceIn(2.0f, 4.6f), cap = StrokeCap.Round))
        drawLine(col.mixWith(Color.White, 0.20f), ctrl, tip, strokeWidth = (cam.unit * 0.032f * scale).coerceIn(0.9f, 1.8f), cap = StrokeCap.Round)
    }
}

/**
 * Detailed sleek architectural whiteboard / blueprint planning chart mounted on a wall.
 */
internal fun DrawScope.drawBlueprintBoard(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    w: Float,
    h: Float,
    isLeftWall: Boolean = true,
) {
    val frameCol = Color(0xFF94A3B8)
    val boardCol = Color(0xFFFDFCFA)
    val dx = if (isLeftWall) w else 0.05f
    val dy = if (isLeftWall) 0.05f else w
    drawIsoBox(cam, x, y, z, dx, dy, h, Color(0xFFE2E8F0), boardCol, Color(0xFFCBD5E1), frameCol.copy(alpha = 0.65f))

    // Tiny crisp schematic boxes & diagram lines representing floorplan charts & post-its
    val ink = Color(0xFF64748B).copy(alpha = 0.55f * cam.alpha)
    val accents = listOf(Color(0xFF93C5FD), Color(0xFFFDE68A), Color(0xFF86EFAC), Color(0xFFFCA5A5))
    for (i in 0..3) {
        val off = 0.16f + i * ((w - 0.34f) / 4f)
        val bx = if (isLeftWall) x + off else x + 0.055f
        val by = if (isLeftWall) y + 0.055f else y + off
        drawIsoBox(cam, bx, by, z + h * 0.44f + (i % 2) * 0.10f, if (isLeftWall) (w * 0.17f) else 0.015f, if (isLeftWall) 0.015f else (w * 0.17f), h * 0.32f, accents[i], accents[i], accents[i], useGradient = false)
        val lx0 = if (isLeftWall) x + off else x + 0.06f
        val ly0 = if (isLeftWall) y + 0.06f else y + off
        val lx1 = if (isLeftWall) x + off + w * 0.16f else x + 0.06f
        val ly1 = if (isLeftWall) y + 0.06f else y + off + w * 0.16f
        drawLine(ink, cam.project(lx0, ly0, z + h * 0.24f), cam.project(lx1, ly1, z + h * 0.24f), strokeWidth = 0.9f)
        drawLine(ink, cam.project(lx0, ly0, z + h * 0.14f), cam.project(lx1, ly1, z + h * 0.14f), strokeWidth = 0.7f)
    }
}

/**
 * Glowing modern conference presentation TV monitor with subtle chart UI lines on screen.
 */
internal fun DrawScope.drawPresentationMonitor(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    w: Float,
    h: Float,
    timeSec: Float,
) {
    val glow = (0.86f + sin(timeSec.toDouble()).toFloat() * 0.08f).coerceIn(0.76f, 0.98f)
    drawIsoBox(cam, x, y, z, w, 0.06f, h, Color(0xFF1E293B), Color(0xFF2563EB).copy(alpha = glow), Color(0xFF1E3A8A), Color(0xFF0F172A))
    // Crisp soft blue screen light face with white chart bars
    val screenFace = Brush.linearGradient(
        colors = listOf(Color(0xFF60A5FA).copy(alpha = glow * cam.alpha), Color(0xFF2563EB).copy(alpha = glow * cam.alpha)),
        start = cam.project(x + 0.1f, y + 0.07f, z + h - 0.08f),
        end = cam.project(x + w - 0.1f, y + 0.07f, z + 0.08f),
    )
    drawIsoQuad(
        cam.project(x + 0.08f, y + 0.065f, z + 0.08f),
        cam.project(x + w - 0.08f, y + 0.065f, z + 0.08f),
        cam.project(x + w - 0.08f, y + 0.065f, z + h - 0.08f),
        cam.project(x + 0.08f, y + 0.065f, z + h - 0.08f),
        fill = Color(0xFF3B82F6),
        brush = screenFace,
    )
    val uiWhite = Color.White.copy(alpha = 0.72f * cam.alpha)
    drawLine(uiWhite, cam.project(x + 0.24f, y + 0.072f, z + h * 0.65f), cam.project(x + w * 0.68f, y + 0.072f, z + h * 0.65f), strokeWidth = 1.4f)
    drawLine(uiWhite.copy(alpha = 0.45f * cam.alpha), cam.project(x + 0.24f, y + 0.072f, z + h * 0.44f), cam.project(x + w * 0.82f, y + 0.072f, z + h * 0.44f), strokeWidth = 1.0f)
    drawLine(uiWhite.copy(alpha = 0.45f * cam.alpha), cam.project(x + 0.24f, y + 0.072f, z + h * 0.28f), cam.project(x + w * 0.52f, y + 0.072f, z + h * 0.28f), strokeWidth = 1.0f)
}

/**
 * Refined white collaborative conference table with metal frame legs, laptops, notebooks,
 * wood serving tray, mugs, and ergonomic swivel chairs on both sides.
 */
internal fun DrawScope.drawDetailedConferenceTable(
    cam: IsoCamera,
    cx: Float,
    cy: Float,
    z: Float,
    w: Float,
    d: Float,
    chairsPerSide: Int,
) {
    val x = cx - w * 0.5f
    val y = cy - d * 0.5f
    drawCastWallShadow(cam, x, y, z + 0.005f, w, d, 0.44f, strength = 0.16f)
    drawIsoShadowOval(cam, cx + 0.05f, cy + 0.06f, z + 0.01f, w * 0.56f, d * 0.62f, 0.18f)

    // Sleek recessed white/slate slab legs (matching reference table silhouette!)
    drawIsoBox(cam, x + 0.22f, y + 0.14f, z, 0.12f, d - 0.28f, 0.37f, Color(0xFFD6D3CD), Color(0xFF94A3B8), Color(0xFF64748B))
    drawIsoBox(cam, x + w - 0.34f, y + 0.14f, z, 0.12f, d - 0.28f, 0.37f, Color(0xFFD6D3CD), Color(0xFF94A3B8), Color(0xFF64748B))

    // Matte warm-white architectural tabletop
    drawIsoBox(cam, x, y, z + 0.37f, w, d, 0.065f, Color(0xFFFAF8F4), Color(0xFFE7E2D8), Color(0xFFD5CFC4), Color(0x220F172A))

    // Warm oak centerpiece tray & tiny decor
    drawIsoBox(cam, cx - 0.44f, cy - 0.20f, z + 0.435f, 0.88f, 0.40f, 0.025f, Color(0xFFC49A6C), Color(0xFF9C724A), Color(0xFF7D5836))
    drawIsoBox(cam, cx - 0.18f, cy - 0.08f, z + 0.46f, 0.14f, 0.14f, 0.10f, Color.White)
    drawIsoBox(cam, cx + 0.10f, cy - 0.06f, z + 0.46f, 0.16f, 0.12f, 0.09f, Color(0xFF334155))

    // Laptops, notebooks & ergonomic swivel chairs along north & south edges
    val step = (w - 0.9f) / chairsPerSide.coerceAtLeast(1)
    for (i in 0 until chairsPerSide) {
        val lx = x + 0.45f + (i + 0.5f) * step
        drawIsoBox(cam, lx - 0.18f, y + 0.16f, z + 0.435f, 0.34f, 0.22f, 0.025f, Color(0xFF334155))
        drawIsoBox(cam, lx - 0.16f, y + d - 0.36f, z + 0.435f, 0.28f, 0.18f, 0.02f, Color(0xFFFEF08A))
        drawErgonomicOfficeChair(cam, lx, y - 0.30f, z, facingY = 1f)
        drawErgonomicOfficeChair(cam, lx, y + d + 0.32f, z, facingY = -1f)
    }
}

/**
 * Sleek solid dark-charcoal metal exterior cladding corner accent (far-right wing in reference!).
 */
internal fun DrawScope.drawMetalCladdingCorner(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    dx: Float,
    dy: Float,
    h: Float,
) {
    drawIsoBox(
        cam = cam,
        x = x, y = y, z = z,
        dx = dx, dy = dy, dz = h,
        topColor = Color(0xFF6B7280),
        leftColor = Color(0xFF4B5563),
        rightColor = Color(0xFF374151),
        strokeColor = Color(0x330F172A),
    )
}
