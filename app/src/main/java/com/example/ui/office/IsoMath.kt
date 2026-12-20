package com.example.ui.office

import android.graphics.Paint
import android.graphics.Typeface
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

data class IsoCamera(
    val originX: Float,
    val originY: Float,
    val unit: Float,
    val alpha: Float = 1f,
    val isNight: Boolean = false,
    val warmTint: Float = 0f, // 0 = day, >0 = golden hour/sunrise warm wash
    val coolTint: Float = 0f, // >0 = dawn/moonlight cool hue
    val stormFlash: Float = 0f, // 0..1 crisp electric flash illumination during thunderstorms
    val sunShiftX: Float = 0.24f,
    val sunShiftY: Float = 0.16f,
    val yawRad: Float = 0f,
    val pivotX: Float = 6.6f,
    val pivotY: Float = 7.8f,
) {
    private fun rotated(x: Float, y: Float): Pair<Float, Float> {
        if (yawRad == 0f) return x to y
        val dx = x - pivotX
        val dy = y - pivotY
        val c = cos(yawRad.toDouble()).toFloat()
        val s = sin(yawRad.toDouble()).toFloat()
        return (dx * c - dy * s + pivotX) to (dx * s + dy * c + pivotY)
    }

    // True 3D architectural 55mm telephoto perspective projection with full 360° yaw orbit
    fun project(x: Float, y: Float, z: Float): Offset {
        val (rx, ry) = rotated(x, y)
        val dx = rx - pivotX
        val dy = ry - pivotY
        val camDepth = dx + dy
        // Gentle architectural perspective foreshortening so back recedes and front steps forward
        val persp = (1f / (1f - camDepth * 0.0115f)).coerceIn(0.78f, 1.30f)
        val pivotScreenX = originX + (pivotX - pivotY) * 0.866f * unit
        val pivotScreenY = originY + (pivotX + pivotY) * 0.46f * unit
        val sx = pivotScreenX + (dx - dy) * 0.866f * unit * persp
        val sy = pivotScreenY + camDepth * 0.46f * unit * persp - z * 0.98f * unit * persp
        return Offset(sx, sy)
    }

    fun depthOf(x: Float, y: Float): Float {
        val (rx, ry) = rotated(x, y)
        return rx + ry
    }
}

fun Color.shade(factor: Float): Color = Color(
    red = (red * factor).coerceIn(0f, 1f),
    green = (green * factor).coerceIn(0f, 1f),
    blue = (blue * factor).coerceIn(0f, 1f),
    alpha = alpha,
)

fun Color.mixWith(other: Color, ratio: Float): Color {
    val t = ratio.coerceIn(0f, 1f)
    return Color(
        red = red + (other.red - red) * t,
        green = green + (other.green - green) * t,
        blue = blue + (other.blue - blue) * t,
        alpha = alpha + (other.alpha - alpha) * t,
    )
}

fun Color.applyMood(cam: IsoCamera): Color {
    var c = this
    if (cam.warmTint > 0f) {
        c = c.mixWith(Color(0xFFFFC890), cam.warmTint * 0.24f)
    }
    if (cam.coolTint > 0f) {
        c = c.mixWith(Color(0xFF93C5FD), cam.coolTint * 0.16f)
    }
    if (cam.isNight) {
        c = c.mixWith(Color(0xFF141E36), 0.42f)
    }
    if (cam.stormFlash > 0.02f) {
        c = c.mixWith(Color(0xFFE0F2FE), cam.stormFlash * 0.44f)
    }
    return c.copy(alpha = (c.alpha * cam.alpha).coerceIn(0f, 1f))
}

private val reusableQuadPath = Path()

fun DrawScope.drawIsoQuad(
    p0: Offset,
    p1: Offset,
    p2: Offset,
    p3: Offset,
    fill: Color,
    stroke: Color? = null,
    strokeWidth: Float = 1f,
    brush: Brush? = null,
) {
    reusableQuadPath.reset()
    reusableQuadPath.moveTo(p0.x, p0.y)
    reusableQuadPath.lineTo(p1.x, p1.y)
    reusableQuadPath.lineTo(p2.x, p2.y)
    reusableQuadPath.lineTo(p3.x, p3.y)
    reusableQuadPath.close()
    if (brush != null) {
        drawPath(reusableQuadPath, brush = brush)
    } else {
        drawPath(reusableQuadPath, color = fill)
    }
    if (stroke != null && stroke.alpha > 0.01f) {
        drawPath(reusableQuadPath, color = stroke, style = Stroke(width = strokeWidth))
    }
}

fun DrawScope.drawIsoBox(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    dx: Float,
    dy: Float,
    dz: Float,
    topColor: Color,
    leftColor: Color = topColor.shade(0.86f),
    rightColor: Color = topColor.shade(0.75f),
    strokeColor: Color? = null,
    strokeWidth: Float = 0.8f,
    drawTop: Boolean = true,
    drawLeft: Boolean = true,
    drawRight: Boolean = true,
    useGradient: Boolean = true,
) {
    val p001 = cam.project(x, y, z + dz)
    val p101 = cam.project(x + dx, y, z + dz)
    val p111 = cam.project(x + dx, y + dy, z + dz)
    val p011 = cam.project(x, y + dy, z + dz)

    val p000 = cam.project(x, y, z)
    val p100 = cam.project(x + dx, y, z)
    val p110 = cam.project(x + dx, y + dy, z)
    val p010 = cam.project(x, y + dy, z)

    val stroke = strokeColor?.copy(alpha = (strokeColor.alpha * cam.alpha).coerceIn(0f, 1f))

    // Hour-aware solar directional shading bias + lightning specular boost
    val dirBias = (cam.sunShiftX * 0.11f).coerceIn(-0.08f, 0.08f)
    val flashLift = cam.stormFlash * 0.16f
    val effLeft = leftColor.shade((1f + dirBias + flashLift).coerceIn(0.82f, 1.18f))
    val effRight = rightColor.shade((1f - dirBias * 1.15f + flashLift * 0.5f).coerceIn(0.74f, 1.12f))
    val effTop = topColor.shade((1f + flashLift * 0.9f).coerceIn(0.92f, 1.18f))

    // Skip expensive gradient allocation on tiny micro-geometry to preserve locked 30/60 FPS
    val maxDim = max(dx, max(dy, dz))
    val shaded = useGradient && maxDim >= 0.18f && (maxDim * cam.unit) >= 7f

    fun drawLitVerticalFace(a: Offset, b: Offset, c: Offset, d: Offset, base: Color, isShadowSide: Boolean) {
        val mid = base.applyMood(cam)
        if (!shaded || mid.alpha < 0.94f) {
            drawIsoQuad(a, b, c, d, mid, stroke, strokeWidth)
            return
        }
        val topLit = base.mixWith(
            if (isShadowSide) Color(0xFFE0F2FE) else Color.White,
            if (cam.isNight) 0.04f else if (isShadowSide) 0.06f else 0.11f,
        ).applyMood(cam)
        val botAo = base.shade(if (isShadowSide) 0.80f else 0.84f).applyMood(cam)
        val start = Offset((a.x + b.x) * 0.5f, (a.y + b.y) * 0.5f)
        val end = Offset((c.x + d.x) * 0.5f, (c.y + d.y) * 0.5f)
        val brush = if ((end.y - start.y) > 1.5f || (start.y - end.y) > 1.5f) {
            Brush.linearGradient(colors = listOf(topLit, mid, botAo), start = start, end = end)
        } else null
        drawIsoQuad(a, b, c, d, mid, stroke, strokeWidth, brush = brush)
    }

    if (drawLeft || drawRight) {
        if (cam.yawRad == 0f) {
            if (drawLeft) drawLitVerticalFace(p011, p111, p110, p010, effLeft, isShadowSide = false)
            if (drawRight) drawLitVerticalFace(p111, p101, p100, p110, effRight, isShadowSide = true)
        } else {
            data class BoxFace(
                val a: Offset,
                val b: Offset,
                val c: Offset,
                val d: Offset,
                val color: Color,
                val depth: Float,
                val show: Boolean,
                val shadow: Boolean,
            )
            val faces = listOf(
                BoxFace(p011, p111, p110, p010, effLeft, (p010.y + p110.y) * 0.5f, drawLeft, false),
                BoxFace(p111, p101, p100, p110, effRight, (p110.y + p100.y) * 0.5f, drawRight, true),
                BoxFace(p101, p001, p000, p100, effLeft.shade(0.90f), (p100.y + p000.y) * 0.5f, drawLeft, false),
                BoxFace(p001, p011, p010, p000, effRight.shade(0.90f), (p000.y + p010.y) * 0.5f, drawRight, true),
            ).sortedBy { it.depth }.takeLast(2)
            for (f in faces) {
                if (f.show) drawLitVerticalFace(f.a, f.b, f.c, f.d, f.color, isShadowSide = f.shadow)
            }
        }
    }
    // Top face (+Z) with soft Blender directional key-light gradient + front edge specular highlight
    if (drawTop) {
        val topMid = effTop.applyMood(cam)
        val topBrush = if (shaded && topMid.alpha >= 0.94f && kotlin.math.hypot(p111.x - p001.x, p111.y - p001.y) > 4f) {
            val topHi = effTop.mixWith(Color.White, if (cam.isNight) 0.04f else 0.11f).applyMood(cam)
            val topLo = effTop.shade(if (cam.isNight) 0.90f else 0.93f).applyMood(cam)
            Brush.linearGradient(colors = listOf(topLo, topMid, topHi), start = p001, end = p011)
        } else null
        drawIsoQuad(p001, p101, p111, p011, topMid, stroke, strokeWidth, brush = topBrush)

        // Crisp subtle Cycles edge bevel along sunlit top ridge for substantial 3D solids
        if (shaded && dz >= 0.14f && (dx >= 0.36f || dy >= 0.36f) && cam.yawRad == 0f && topMid.alpha >= 0.92f) {
            val ridgeAlpha = (if (cam.isNight) 0.12f else 0.32f) * cam.alpha
            drawLine(Color.White.copy(alpha = ridgeAlpha), p011, p111, strokeWidth = (cam.unit * 0.028f).coerceIn(0.7f, 1.5f))
            drawLine(Color.White.copy(alpha = ridgeAlpha * 0.55f), p111, p101, strokeWidth = (cam.unit * 0.024f).coerceIn(0.6f, 1.2f))
        }
    }
}

/**
 * Blender Cycles-style directional cast sun shadow projected across floor surfaces from walls,
 * furniture, and building volumes along the solar shadow vector.
 */
fun DrawScope.drawCastWallShadow(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    dx: Float,
    dy: Float,
    height: Float,
    strength: Float = 0.20f,
) {
    val effAlpha = (if (cam.isNight) strength * 0.48f else strength) * cam.alpha
    if (effAlpha < 0.02f) return
    val sx = (cam.sunShiftX * height * 1.15f).coerceIn(-2.2f, 2.2f)
    val sy = (cam.sunShiftY * height * 1.15f).coerceIn(0.18f, 1.65f)
    val base = Color(0xFF0B1324)

    // Cast shadow from South (+Y) face if sun pushes southward (+Y)
    val s0 = cam.project(x, y + dy, z)
    val s1 = cam.project(x + dx, y + dy, z)
    val s2 = cam.project(x + dx + sx, y + dy + sy, z)
    val s3 = cam.project(x + sx, y + dy + sy, z)
    drawIsoQuad(
        s0, s1, s2, s3,
        fill = base.copy(alpha = effAlpha),
        brush = Brush.linearGradient(
            colors = listOf(base.copy(alpha = effAlpha), base.copy(alpha = effAlpha * 0.45f), Color.Transparent),
            start = Offset((s0.x + s1.x) * 0.5f, (s0.y + s1.y) * 0.5f),
            end = Offset((s2.x + s3.x) * 0.5f, (s2.y + s3.y) * 0.5f),
        ),
    )

    // Cast shadow from East (+X) face when shadow falls rightward or leftward
    if (sx >= 0.04f) {
        val e0 = cam.project(x + dx, y, z)
        val e1 = cam.project(x + dx + sx, y + sy, z)
        val e2 = cam.project(x + dx + sx, y + dy + sy, z)
        val e3 = cam.project(x + dx, y + dy, z)
        drawIsoQuad(
            e0, e1, e2, e3,
            fill = base.copy(alpha = effAlpha * 0.85f),
            brush = Brush.linearGradient(
                colors = listOf(base.copy(alpha = effAlpha * 0.88f), base.copy(alpha = effAlpha * 0.35f), Color.Transparent),
                start = Offset((e0.x + e3.x) * 0.5f, (e0.y + e3.y) * 0.5f),
                end = Offset((e1.x + e2.x) * 0.5f, (e1.y + e2.y) * 0.5f),
            ),
        )
    } else if (sx <= -0.04f) {
        val w0 = cam.project(x, y, z)
        val w1 = cam.project(x + sx, y + sy, z)
        val w2 = cam.project(x + sx, y + dy + sy, z)
        val w3 = cam.project(x, y + dy, z)
        drawIsoQuad(
            w0, w1, w2, w3,
            fill = base.copy(alpha = effAlpha * 0.85f),
            brush = Brush.linearGradient(
                colors = listOf(base.copy(alpha = effAlpha * 0.88f), base.copy(alpha = effAlpha * 0.35f), Color.Transparent),
                start = Offset((w0.x + w3.x) * 0.5f, (w0.y + w3.y) * 0.5f),
                end = Offset((w1.x + w2.x) * 0.5f, (w1.y + w2.y) * 0.5f),
            ),
        )
    }
}

/**
 * Volumetric architectural sunlight shaft spilling across interior concrete & oak floors
 * through perimeter glass curtain walls.
 */
fun DrawScope.drawSunlightFloorBeam(
    cam: IsoCamera,
    x0: Float,
    y0: Float,
    dx: Float,
    dy: Float,
    z: Float,
    beamLengthX: Float,
    beamLengthY: Float,
    intensity: Float = 0.14f,
) {
    if (cam.isNight) return
    val beamTint = if (cam.warmTint > 0.15f) Color(0xFFFFEDD5) else Color(0xFFFFFBEB)
    val a = (intensity * (1f - cam.coolTint * 0.45f) * cam.alpha).coerceIn(0f, 0.25f)
    if (a < 0.02f) return
    val p0 = cam.project(x0, y0, z)
    val p1 = cam.project(x0 + dx, y0 + dy, z)
    val p2 = cam.project(x0 + dx + beamLengthX, y0 + dy + beamLengthY, z)
    val p3 = cam.project(x0 + beamLengthX, y0 + beamLengthY, z)
    drawIsoQuad(
        p0, p1, p2, p3,
        fill = beamTint.copy(alpha = a),
        brush = Brush.linearGradient(
            colors = listOf(beamTint.copy(alpha = a), beamTint.copy(alpha = a * 0.42f), Color.Transparent),
            start = Offset((p0.x + p1.x) * 0.5f, (p0.y + p1.y) * 0.5f),
            end = Offset((p2.x + p3.x) * 0.5f, (p2.y + p3.y) * 0.5f),
        ),
    )
}

/**
 * Semi-realistic architectural beveled floor slab with soft underside overhang ambient occlusion,
 * vertical edge shading gradient, and a crisp sunlit top lip highlight.
 */
fun DrawScope.drawIsoBeveledSlab(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    dx: Float,
    dy: Float,
    dz: Float,
    topColor: Color = Color(0xFFFAF9F6),
    leftColor: Color = Color(0xFFE7E4DC),
    rightColor: Color = Color(0xFFCFCCC2),
    drawOverhangAo: Boolean = true,
) {
    if (drawOverhangAo) {
        val aoOffset = 0.20f
        val a0 = cam.project(x + 0.06f, y + dy - 0.02f, z - aoOffset * 0.45f)
        val a1 = cam.project(x + dx + 0.06f, y + dy - 0.02f, z - aoOffset * 0.45f)
        val a2 = cam.project(x + dx + 0.06f, y + dy + aoOffset, z - aoOffset * 0.45f)
        val a3 = cam.project(x + 0.06f, y + dy + aoOffset, z - aoOffset * 0.45f)
        drawIsoQuad(a0, a1, a2, a3, Color(0xFF0B1120).copy(alpha = (if (cam.isNight) 0.34f else 0.14f) * cam.alpha))

        val r0 = cam.project(x + dx - 0.02f, y + 0.06f, z - aoOffset * 0.45f)
        val r1 = cam.project(x + dx + aoOffset, y + 0.06f, z - aoOffset * 0.45f)
        val r2 = cam.project(x + dx + aoOffset, y + dy + 0.06f, z - aoOffset * 0.45f)
        val r3 = cam.project(x + dx - 0.02f, y + dy + 0.06f, z - aoOffset * 0.45f)
        drawIsoQuad(r0, r1, r2, r3, Color(0xFF0B1120).copy(alpha = (if (cam.isNight) 0.30f else 0.12f) * cam.alpha))
    }

    drawIsoBox(
        cam = cam,
        x = x, y = y, z = z,
        dx = dx, dy = dy, dz = dz,
        topColor = topColor,
        leftColor = leftColor,
        rightColor = rightColor,
        strokeColor = Color(0x1E0F172A),
        strokeWidth = 0.85f,
    )
    // Bright thin architectural bevel coping line along front visible top edges
    val p011 = cam.project(x, y + dy, z + dz)
    val p111 = cam.project(x + dx, y + dy, z + dz)
    val p101 = cam.project(x + dx, y, z + dz)
    val bevelColor = Color.White.copy(alpha = (if (cam.isNight) 0.18f else 0.72f) * cam.alpha)
    drawLine(bevelColor, p011, p111, strokeWidth = (cam.unit * 0.045f).coerceIn(1f, 2.2f))
    drawLine(bevelColor.copy(alpha = bevelColor.alpha * 0.75f), p111, p101, strokeWidth = (cam.unit * 0.04f).coerceIn(0.8f, 1.8f))
    // Crisp dark soffit shadow line along underside edge
    val p010 = cam.project(x, y + dy, z)
    val p110 = cam.project(x + dx, y + dy, z)
    val p100 = cam.project(x + dx, y, z)
    val soffitCol = Color(0xFF0F172A).copy(alpha = (if (cam.isNight) 0.42f else 0.18f) * cam.alpha)
    drawLine(soffitCol, p010, p110, strokeWidth = 1.2f)
    drawLine(soffitCol, p110, p100, strokeWidth = 1.2f)
}

/**
 * Subtle ambient occlusion seam where vertical back walls meet floor slabs.
 */
fun DrawScope.drawIsoAoSeam(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    dx: Float,
    dy: Float,
    strength: Float = 0.14f,
) {
    val p0 = cam.project(x, y, z)
    val p1 = cam.project(x + dx, y, z)
    val p2 = cam.project(x + dx, y + dy, z)
    val p3 = cam.project(x, y + dy, z)
    drawIsoQuad(p0, p1, p2, p3, Color(0xFF0B1120).copy(alpha = strength * (if (cam.isNight) 1.35f else 1f) * cam.alpha))
}

/**
 * Thin decorative woven area rug sitting cleanly under sofas/tables.
 */
fun DrawScope.drawIsoAreaRug(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    dx: Float,
    dy: Float,
    color: Color,
    borderColor: Color = color.shade(0.82f),
) {
    drawIsoBox(
        cam = cam,
        x = x, y = y, z = z,
        dx = dx, dy = dy, dz = 0.015f,
        topColor = color,
        strokeColor = borderColor.copy(alpha = 0.55f),
        strokeWidth = 0.8f,
        drawLeft = false, drawRight = false,
    )
    // Inner woven border line
    val inset = 0.10f
    if (dx > inset * 2.5f && dy > inset * 2.5f) {
        val p0 = cam.project(x + inset, y + inset, z + 0.018f)
        val p1 = cam.project(x + dx - inset, y + inset, z + 0.018f)
        val p2 = cam.project(x + dx - inset, y + dy - inset, z + 0.018f)
        val p3 = cam.project(x + inset, y + dy - inset, z + 0.018f)
        val stroke = borderColor.applyMood(cam).copy(alpha = 0.35f * cam.alpha)
        drawLine(stroke, p0, p1, strokeWidth = 0.8f)
        drawLine(stroke, p1, p2, strokeWidth = 0.8f)
        drawLine(stroke, p2, p3, strokeWidth = 0.8f)
        drawLine(stroke, p3, p0, strokeWidth = 0.8f)
    }
}

/**
 * Vertical slatted acoustic wood accent panel mounted on back walls.
 */
fun DrawScope.drawIsoAcousticSlats(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    length: Float,
    height: Float,
    isLeftWall: Boolean,
    slatColor: Color = Color(0xFFB4814E),
    spacing: Float = 0.18f,
) {
    val count = (length / spacing).toInt().coerceAtLeast(3)
    for (i in 0..count) {
        val off = i * spacing
        if (off > length) break
        val sx = if (isLeftWall) x + off else x
        val sy = if (isLeftWall) y else y + off
        val a = cam.project(sx, sy, z)
        val b = cam.project(sx, sy, z + height)
        val col = (if (i % 2 == 0) slatColor else slatColor.shade(0.84f)).applyMood(cam)
        drawLine(col, a, b, strokeWidth = (cam.unit * 0.068f).coerceIn(1.2f, 3.2f))
    }
}

/**
 * Recessed architectural glazing window with warm/sky interior reflection.
 */
fun DrawScope.drawIsoRecessedWindow(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    length: Float,
    height: Float,
    isLeftWall: Boolean,
) {
    val frameCol = Color(0xFF64748B).applyMood(cam)
    val glassTop = if (cam.isNight) Color(0xFF1E293B) else Color(0xFFBAE6FD)
    val glassBot = if (cam.isNight) Color(0xFF0F172A) else Color(0xFFE0F2FE)
    val dx = if (isLeftWall) length else 0f
    val dy = if (isLeftWall) 0f else length
    val p0 = cam.project(x, y, z)
    val p1 = cam.project(x + dx, y + dy, z)
    val p2 = cam.project(x + dx, y + dy, z + height)
    val p3 = cam.project(x, y, z + height)
    drawIsoQuad(p0, p1, p2, p3, glassTop.mixWith(glassBot, 0.45f).copy(alpha = 0.85f * cam.alpha), frameCol, 1.3f)
    // Center mullion
    val mBot = cam.project(x + dx * 0.5f, y + dy * 0.5f, z)
    val mTop = cam.project(x + dx * 0.5f, y + dy * 0.5f, z + height)
    drawLine(frameCol, mBot, mTop, strokeWidth = 1.0f)
    // Diagonal sunlit reflection streak
    val g0 = cam.project(x + dx * 0.16f, y + dy * 0.16f, z + height * 0.18f)
    val g1 = cam.project(x + dx * 0.34f, y + dy * 0.34f, z + height * 0.86f)
    drawLine(
        Color.White.copy(alpha = (if (cam.isNight) 0.14f else 0.55f) * cam.alpha),
        g0, g1, strokeWidth = (cam.unit * 0.08f).coerceIn(1.2f, 3.0f), cap = StrokeCap.Round,
    )
}

/**
 * Raised 3D architectural signage plaque with crisp isometric text.
 */
fun DrawScope.drawIsoWallPlaque(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    width: Float,
    height: Float,
    text: String,
    bgColor: Color,
    textColor: Color,
    isLeftWall: Boolean = true,
    sizeFactor: Float = 0.21f,
) {
    if (isLeftWall) {
        drawIsoBox(cam, x - width * 0.5f, y - 0.02f, z - height * 0.5f, width, 0.055f, height, bgColor.shade(1.06f), bgColor, bgColor.shade(0.84f), Color(0x33FFFFFF))
    } else {
        drawIsoBox(cam, x - 0.02f, y - width * 0.5f, z - height * 0.5f, 0.055f, width, height, bgColor.shade(1.06f), bgColor.shade(0.84f), bgColor, Color(0x33FFFFFF))
    }
    if (cam.isNight) {
        val glowCenter = cam.project(x + if (isLeftWall) 0f else 0.05f, y + if (isLeftWall) 0.05f else 0f, z)
        drawCircle(bgColor.mixWith(textColor, 0.4f).copy(alpha = 0.18f * cam.alpha), radius = cam.unit * 1.15f, center = glowCenter)
    }
    drawIsoWallBannerText(
        cam = cam,
        x = x + if (isLeftWall) 0f else 0.06f,
        y = y + if (isLeftWall) 0.06f else 0f,
        z = z,
        text = text,
        textColor = textColor,
        isLeftWall = isLeftWall,
        sizeFactor = sizeFactor,
    )
}

/**
 * Soft glowing architectural ceiling/wall cove LED strip active especially at dusk/night.
 */
fun DrawScope.drawIsoCoveLedStrip(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    dx: Float,
    dy: Float,
    color: Color,
) {
    val a = cam.project(x, y, z)
    val b = cam.project(x + dx, y + dy, z)
    val alphaMul = if (cam.isNight) 0.85f else 0.25f
    drawLine(color.copy(alpha = alphaMul * 0.35f * cam.alpha), a, b, strokeWidth = (cam.unit * 0.18f).coerceIn(2.5f, 7f), cap = StrokeCap.Round)
    drawLine(color.mixWith(Color.White, 0.5f).copy(alpha = alphaMul * cam.alpha), a, b, strokeWidth = (cam.unit * 0.05f).coerceIn(1f, 2.2f), cap = StrokeCap.Round)
}

/**
 * Sleek built-in wooden architectural bookshelf populated with colorful vertical book spines.
 */
fun DrawScope.drawIsoBookshelf(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    length: Float,
    depth: Float = 0.28f,
    height: Float = 1.24f,
    isAlongX: Boolean = false,
) {
    val dx = if (isAlongX) length else depth
    val dy = if (isAlongX) depth else length
    // Outer walnut cabinet frame
    drawIsoBox(cam, x, y, z, dx, dy, height, Color(0xFF785135), Color(0xFF634129), Color(0xFF4D311E), Color(0x220F172A))
    // 3 shelves of recessed colored book blocks
    val bookColors = listOf(Color(0xFF3B82F6), Color(0xFFF59E0B), Color(0xFF10B981), Color(0xFFF43F5E), Color(0xFF8B5CF6), Color(0xFFE2E8F0))
    for (row in 0..2) {
        val sz = z + 0.16f + row * 0.35f
        val count = (length / 0.24f).toInt().coerceAtLeast(3)
        for (bi in 0 until count) {
            val col = bookColors[(bi + row * 2) % bookColors.size]
            if (isAlongX) {
                drawIsoBox(cam, x + 0.08f + bi * 0.22f, y + depth - 0.05f, sz, 0.16f, 0.08f, 0.22f, col, col.shade(0.9f), col.shade(0.75f))
            } else {
                drawIsoBox(cam, x + depth - 0.05f, y + 0.08f + bi * 0.22f, sz, 0.08f, 0.16f, 0.22f, col, col.shade(0.8f), col.shade(0.92f))
            }
        }
    }
}

/**
 * Dedicated permanent architectural daybed / capsule sleep pod with timber frame, headboard,
 * crisp white mattress, bolster pillow, folded throw blanket, and optional warm bedside sconce glow.
 */
fun DrawScope.drawIsoDaybed(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    alongY: Boolean = false,
    frameColor: Color = Color(0xFF8D6540),
    accentColor: Color = Color(0xFF6366F1),
    isCapsulePod: Boolean = false,
) {
    val dx = if (alongY) 0.58f else 1.14f
    val dy = if (alongY) 1.14f else 0.58f

    drawIsoShadowOval(cam, x + dx * 0.5f + 0.05f, y + dy * 0.5f + 0.05f, z + 0.01f, dx * 0.56f, dy * 0.56f, 0.20f)

    // Timber / matte pod frame
    drawIsoBox(
        cam = cam,
        x = x, y = y, z = z,
        dx = dx, dy = dy, dz = 0.12f,
        topColor = frameColor,
        leftColor = frameColor.shade(0.84f),
        rightColor = frameColor.shade(0.72f),
        strokeColor = Color(0x200F172A),
    )
    // Optional sleek curved-style capsule pod back/side shell
    if (isCapsulePod) {
        drawIsoBox(
            cam = cam,
            x = x, y = y, z = z + 0.12f,
            dx = dx, dy = 0.10f, dz = 0.42f,
            topColor = Color(0xFFCBD5E1),
            leftColor = Color(0xFF94A3B8),
            rightColor = Color(0xFF64748B),
        )
        drawIsoBox(
            cam = cam,
            x = x, y = y, z = z + 0.12f,
            dx = 0.10f, dy = dy, dz = 0.34f,
            topColor = Color(0xFFCBD5E1),
            leftColor = Color(0xFF94A3B8),
            rightColor = Color(0xFF64748B),
        )
        if (cam.isNight) {
            val ledCenter = cam.project(x + dx * 0.5f, y + 0.18f, z + 0.44f)
            drawCircle(Color(0xFF93C5FD).copy(alpha = 0.24f * cam.alpha), radius = cam.unit * 0.48f, center = ledCenter)
        }
    } else {
        // Minimal raised headboard at -X or -Y
        if (alongY) {
            drawIsoBox(cam, x, y, z + 0.12f, dx, 0.09f, 0.30f, frameColor.shade(1.06f), frameColor.shade(0.88f), frameColor.shade(0.74f))
        } else {
            drawIsoBox(cam, x, y, z + 0.12f, 0.09f, dy, 0.30f, frameColor.shade(1.06f), frameColor.shade(0.88f), frameColor.shade(0.74f))
        }
    }

    // Crisp plush white mattress
    val mx = if (alongY) x + 0.04f else x + 0.09f
    val my = if (alongY) y + 0.09f else y + 0.04f
    val mdx = if (alongY) dx - 0.08f else dx - 0.13f
    val mdy = if (alongY) dy - 0.13f else dy - 0.08f
    drawIsoBox(cam, mx, my, z + 0.12f, mdx, mdy, 0.08f, Color(0xFFFDFDFD), Color(0xFFE5E7EB), Color(0xFFD1D5DB))

    // Fluffy pillow
    if (alongY) {
        drawIsoBox(cam, mx + 0.06f, my + 0.04f, z + 0.20f, mdx - 0.12f, 0.24f, 0.07f, Color(0xFFFFFFFF), Color(0xFFE2E8F0), Color(0xFFCBD5E1))
        // Neatly folded foot throw blanket
        drawIsoBox(cam, mx + 0.02f, my + mdy * 0.56f, z + 0.20f, mdx - 0.04f, mdy * 0.42f, 0.045f, accentColor.mixWith(Color.White, 0.25f), accentColor, accentColor.shade(0.78f))
    } else {
        drawIsoBox(cam, mx + 0.04f, my + 0.06f, z + 0.20f, 0.24f, mdy - 0.12f, 0.07f, Color(0xFFFFFFFF), Color(0xFFE2E8F0), Color(0xFFCBD5E1))
        // Neatly folded foot throw blanket
        drawIsoBox(cam, mx + mdx * 0.56f, my + 0.02f, z + 0.20f, mdx * 0.42f, mdy - 0.04f, 0.045f, accentColor.mixWith(Color.White, 0.25f), accentColor, accentColor.shade(0.78f))
    }

    // Subtle bedside warm reading glow at night
    if (cam.isNight) {
        val lampPos = cam.project(x + dx * 0.22f, y + dy * 0.22f, z + 0.34f)
        drawCircle(Color(0xFFFDE68A).copy(alpha = 0.20f * cam.alpha), radius = cam.unit * 0.72f, center = lampPos)
    }
}

fun DrawScope.drawIsoWallBackLeft(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    dx: Float,
    dz: Float,
    color: Color,
    thickness: Float = 0.16f,
    strokeColor: Color? = Color(0x220F172A),
) {
    // Ground ambient occlusion seam right in front of wall
    val ao0 = cam.project(x, y + thickness, z + 0.004f)
    val ao1 = cam.project(x + dx, y + thickness, z + 0.004f)
    drawLine(Color(0xFF0F172A).copy(alpha = 0.16f * cam.alpha), ao0, ao1, strokeWidth = (cam.unit * 0.14f).coerceIn(2f, 6f))

    drawIsoBox(
        cam = cam,
        x = x, y = y, z = z,
        dx = dx, dy = thickness, dz = dz,
        topColor = color.shade(1.06f),
        leftColor = color.shade(0.95f),
        rightColor = color.shade(0.84f),
        strokeColor = strokeColor,
        strokeWidth = 0.7f,
    )
    // Recessed dark architectural baseboard skirting
    val bbColor = color.shade(0.76f).applyMood(cam)
    val b0 = cam.project(x, y + thickness, z + 0.06f)
    val b1 = cam.project(x + dx, y + thickness, z + 0.06f)
    drawLine(bbColor, b0, b1, strokeWidth = (cam.unit * 0.09f).coerceIn(1.5f, 4.0f))

    // Crisp bright top coping bevel highlight
    val c0 = cam.project(x, y + thickness, z + dz)
    val c1 = cam.project(x + dx, y + thickness, z + dz)
    drawLine(Color.White.copy(alpha = (if (cam.isNight) 0.18f else 0.55f) * cam.alpha), c0, c1, strokeWidth = (cam.unit * 0.04f).coerceIn(0.8f, 2.0f))
}

fun DrawScope.drawIsoWallBackRight(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    dy: Float,
    dz: Float,
    color: Color,
    thickness: Float = 0.16f,
    strokeColor: Color? = Color(0x220F172A),
) {
    // Ground ambient occlusion seam right in front of wall
    val ao0 = cam.project(x + thickness, y, z + 0.004f)
    val ao1 = cam.project(x + thickness, y + dy, z + 0.004f)
    drawLine(Color(0xFF0F172A).copy(alpha = 0.16f * cam.alpha), ao0, ao1, strokeWidth = (cam.unit * 0.14f).coerceIn(2f, 6f))

    drawIsoBox(
        cam = cam,
        x = x, y = y, z = z,
        dx = thickness, dy = dy, dz = dz,
        topColor = color.shade(1.06f),
        leftColor = color.shade(0.86f),
        rightColor = color.shade(0.94f),
        strokeColor = strokeColor,
        strokeWidth = 0.7f,
    )
    // Recessed dark architectural baseboard skirting
    val bbColor = color.shade(0.76f).applyMood(cam)
    val b0 = cam.project(x + thickness, y, z + 0.06f)
    val b1 = cam.project(x + thickness, y + dy, z + 0.06f)
    drawLine(bbColor, b0, b1, strokeWidth = (cam.unit * 0.09f).coerceIn(1.5f, 4.0f))

    // Crisp bright top coping bevel highlight
    val c0 = cam.project(x + thickness, y, z + dz)
    val c1 = cam.project(x + thickness, y + dy, z + dz)
    drawLine(Color.White.copy(alpha = (if (cam.isNight) 0.18f else 0.55f) * cam.alpha), c0, c1, strokeWidth = (cam.unit * 0.04f).coerceIn(0.8f, 2.0f))
}

fun DrawScope.drawIsoGlassPartition(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    dx: Float,
    dy: Float,
    dz: Float,
    isAlongX: Boolean,
    tint: Color = Color(0x45CBE5F7),
) {
    val frame = Color(0xFF475569).applyMood(cam)
    val glass = (if (cam.isNight) Color(0x467DD3FC) else tint).copy(alpha = tint.alpha * cam.alpha)
    val glassHi = (if (cam.isNight) Color(0x58BAE6FD) else Color(0x70FFFFFF)).copy(alpha = (tint.alpha * 1.15f).coerceAtMost(0.55f) * cam.alpha)
    val p0 = cam.project(x, y, z)
    val p1 = cam.project(x + dx, y + dy, z)
    val p2 = cam.project(x + dx, y + dy, z + dz)
    val p3 = cam.project(x, y, z + dz)

    drawIsoQuad(
        p0, p1, p2, p3, glass, frame, 1.15f * (cam.unit / 24f).coerceIn(0.6f, 1.6f),
        brush = Brush.linearGradient(colors = listOf(glass, glassHi, glass.copy(alpha = glass.alpha * 0.72f)), start = p0, end = p2),
    )
    // Anodized dark base shoe channel & brushed top handrail cap
    drawLine(Color(0xFF334155).applyMood(cam), p0, p1, strokeWidth = (cam.unit * 0.075f).coerceIn(1.4f, 3.2f))
    drawLine(Color(0xFF64748B).applyMood(cam), p3, p2, strokeWidth = (cam.unit * 0.068f).coerceIn(1.3f, 2.8f))
    drawLine(Color.White.copy(alpha = (if (cam.isNight) 0.35f else 0.85f) * cam.alpha), p3, p2, strokeWidth = (cam.unit * 0.028f).coerceIn(0.8f, 1.5f))

    // Subtle vertical mullions
    val steps = if (isAlongX) (dx / 0.90f).toInt().coerceAtLeast(1) else (dy / 0.90f).toInt().coerceAtLeast(1)
    for (i in 1 until steps) {
        val t = i.toFloat() / steps
        val b = cam.project(x + dx * t, y + dy * t, z)
        val top = cam.project(x + dx * t, y + dy * t, z + dz)
        drawLine(frame.copy(alpha = frame.alpha * 0.60f), b, top, strokeWidth = 0.9f * (cam.unit / 26f).coerceIn(0.5f, 1.4f))
    }
    // Primary + secondary diagonal specular sunlight reflection streaks
    val sheenAlpha = (if (cam.isNight) 0.16f else 0.50f) * cam.alpha
    val g0 = cam.project(x + dx * 0.22f, y + dy * 0.22f, z + dz * 0.12f)
    val g1 = cam.project(x + dx * 0.38f, y + dy * 0.38f, z + dz * 0.90f)
    drawLine(Color.White.copy(alpha = sheenAlpha), g0, g1, strokeWidth = 2.4f * (cam.unit / 28f).coerceIn(0.6f, 1.5f), cap = StrokeCap.Round)

    val g2 = cam.project(x + dx * 0.64f, y + dy * 0.64f, z + dz * 0.20f)
    val g3 = cam.project(x + dx * 0.72f, y + dy * 0.72f, z + dz * 0.80f)
    drawLine(Color.White.copy(alpha = sheenAlpha * 0.55f), g2, g3, strokeWidth = 1.4f * (cam.unit / 28f).coerceIn(0.5f, 1.2f), cap = StrokeCap.Round)
}

fun DrawScope.drawIsoShadowOval(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    rx: Float,
    ry: Float,
    alpha: Float = 0.14f,
) {
    val c = cam.project(x, y, z)
    val w = rx * cam.unit * 1.45f
    val h = ry * cam.unit * 0.78f
    drawOval(
        color = Color(0xFF0F172A).copy(alpha = alpha * cam.alpha * (if (cam.isNight) 1.35f else 1f)),
        topLeft = Offset(c.x - w * 0.5f, c.y - h * 0.5f),
        size = Size(w, h),
    )
}

fun DrawScope.drawIsoTree(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    scale: Float = 1.0f,
    hueVariant: Int = 0,
) {
    drawIsoShadowOval(cam, x + 0.18f * scale, y + 0.14f * scale, z + 0.01f, 0.75f * scale, 0.65f * scale, 0.16f)
    // Trunk
    drawIsoBox(
        cam = cam,
        x = x - 0.07f * scale, y = y - 0.07f * scale, z = z,
        dx = 0.14f * scale, dy = 0.14f * scale, dz = 0.58f * scale,
        topColor = Color(0xFF78563A),
        leftColor = Color(0xFF6B4A31),
        rightColor = Color(0xFF533925),
    )
    // Lush layered foliage clusters
    val baseGreen = when (hueVariant % 3) {
        0 -> Color(0xFF2D6A35)
        1 -> Color(0xFF3E7B33)
        else -> Color(0xFF275C2E)
    }.applyMood(cam)
    val midGreen = when (hueVariant % 3) {
        0 -> Color(0xFF458C42)
        1 -> Color(0xFF5A9D43)
        else -> Color(0xFF397C3B)
    }.applyMood(cam)
    val hiGreen = Color(0xFF79BC5A).applyMood(cam)

    val center = cam.project(x, y, z + 0.88f * scale)
    val r = cam.unit * 0.36f * scale

    drawCircle(baseGreen, radius = r * 0.96f, center = Offset(center.x + r * 0.16f, center.y + r * 0.2f))
    drawCircle(baseGreen.shade(0.9f), radius = r * 0.86f, center = Offset(center.x - r * 0.42f, center.y + r * 0.12f))
    drawCircle(midGreen, radius = r * 0.95f, center = Offset(center.x, center.y - r * 0.08f))
    drawCircle(midGreen.shade(1.06f), radius = r * 0.68f, center = Offset(center.x + r * 0.36f, center.y - r * 0.18f))
    drawCircle(hiGreen, radius = r * 0.56f, center = Offset(center.x - r * 0.22f, center.y - r * 0.42f))
}

fun DrawScope.drawIsoBush(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    scale: Float = 1f,
    seed: Int = 0,
) {
    val c = cam.project(x, y, z + 0.22f * scale)
    val r = cam.unit * 0.22f * scale
    val dark = (if (seed % 2 == 0) Color(0xFF286030) else Color(0xFF356D2F)).applyMood(cam)
    val mid = (if (seed % 2 == 0) Color(0xFF428A3F) else Color(0xFF539B41)).applyMood(cam)
    val lit = Color(0xFF75B957).applyMood(cam)
    drawCircle(dark, radius = r, center = Offset(c.x + r * 0.15f, c.y + r * 0.15f))
    drawCircle(mid, radius = r * 0.88f, center = Offset(c.x - r * 0.12f, c.y - r * 0.05f))
    drawCircle(lit, radius = r * 0.52f, center = Offset(c.x - r * 0.22f, c.y - r * 0.28f))
}

fun DrawScope.drawIsoHedgeRow(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    dx: Float,
    dy: Float,
    height: Float = 0.38f,
) {
    drawIsoBox(
        cam = cam,
        x = x, y = y, z = z,
        dx = dx, dy = dy, dz = 0.14f,
        topColor = Color(0xFFE7E5E4),
        leftColor = Color(0xFFD6D3D1),
        rightColor = Color(0xFFBFB9B4),
    )
    drawIsoBox(
        cam = cam,
        x = x + 0.05f, y = y + 0.05f, z = z + 0.13f,
        dx = (dx - 0.1f).coerceAtLeast(0.1f),
        dy = (dy - 0.1f).coerceAtLeast(0.1f),
        dz = height,
        topColor = Color(0xFF4A9345),
        leftColor = Color(0xFF337333),
        rightColor = Color(0xFF285D2A),
    )
    val isAlongX = dx >= dy
    val len = if (isAlongX) dx else dy
    val count = (len / 0.55f).toInt().coerceAtLeast(2)
    for (i in 0 until count) {
        val f = (i + 0.5f) / count
        val bx = if (isAlongX) x + dx * f else x + dx * 0.5f
        val by = if (isAlongX) y + dy * 0.5f else y + dy * f
        drawIsoBush(cam, bx, by, z + 0.13f + height * 0.65f, scale = 0.85f, seed = i)
    }
}

fun DrawScope.drawIsoDeskPod(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    w: Float = 1.05f,
    d: Float = 0.56f,
    deskColor: Color = Color(0xFFF8FAFC),
    screenColor: Color = Color(0xFF38BDF8),
    hasChair: Boolean = true,
) {
    // Soft ambient contact shadow under desk
    drawIsoShadowOval(cam, x + w * 0.5f + 0.04f, y + d * 0.5f + 0.04f, z + 0.008f, w * 0.56f, d * 0.62f, 0.14f)
    // Slim dark steel legs
    val legCol = Color(0xFF64748B)
    drawIsoBox(cam, x + 0.04f, y + 0.04f, z, 0.06f, 0.06f, 0.35f, legCol)
    drawIsoBox(cam, x + w - 0.10f, y + 0.04f, z, 0.06f, 0.06f, 0.35f, legCol)
    drawIsoBox(cam, x + 0.04f, y + d - 0.10f, z, 0.06f, 0.06f, 0.35f, legCol)
    drawIsoBox(cam, x + w - 0.10f, y + d - 0.10f, z, 0.06f, 0.06f, 0.35f, legCol)
    // Crisp beveled tabletop + subtle front privacy apron
    drawIsoBox(cam, x + 0.06f, y + 0.06f, z + 0.18f, w - 0.12f, 0.04f, 0.17f, deskColor.shade(0.84f))
    drawIsoBox(cam, x, y, z + 0.35f, w, d, 0.055f, deskColor, deskColor.shade(0.90f), deskColor.shade(0.82f), Color(0x220F172A))
    // Tiny keyboard mat on desk
    drawIsoBox(cam, x + w * 0.28f, y + d * 0.50f, z + 0.405f, w * 0.44f, d * 0.26f, 0.01f, Color(0xFF334155))
    // Ultrawide curved-look monitor + slim stand
    drawIsoBox(cam, x + w * 0.46f, y + 0.10f, z + 0.405f, w * 0.08f, 0.06f, 0.07f, Color(0xFF475569))
    drawIsoBox(cam, x + w * 0.26f, y + 0.08f, z + 0.46f, w * 0.48f, 0.05f, 0.24f, Color(0xFF1E293B), screenColor, Color(0xFF0F172A))
    if (cam.isNight) {
        val mCenter = cam.project(x + w * 0.5f, y + 0.24f, z + 0.54f)
        drawCircle(screenColor.copy(alpha = 0.28f * cam.alpha), radius = cam.unit * 0.46f, center = mCenter)
    }
    if (hasChair) {
        drawIsoBox(cam, x + w * 0.38f, y + d + 0.18f, z, 0.08f, 0.08f, 0.18f, Color(0xFF475569))
        drawIsoBox(cam, x + w * 0.34f, y + d + 0.08f, z + 0.16f, 0.28f, 0.26f, 0.06f, Color(0xFF334155))
        drawIsoBox(cam, x + w * 0.35f, y + d + 0.26f, z + 0.22f, 0.26f, 0.07f, 0.26f, Color(0xFF475569))
    }
}

fun DrawScope.drawIsoSofa(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    dx: Float,
    dy: Float,
    color: Color,
    backSide: String = "NORTH", // NORTH=-Y, SOUTH=+Y, WEST=-X, EAST=+X
) {
    drawIsoShadowOval(cam, x + dx * 0.5f + 0.05f, y + dy * 0.5f + 0.05f, z + 0.01f, dx * 0.55f, dy * 0.55f, 0.18f)
    // Slim dark timber plinth legs
    drawIsoBox(cam, x + 0.04f, y + 0.04f, z, dx - 0.08f, dy - 0.08f, 0.06f, Color(0xFF3E2D20))
    // Plush seat cushion with subtle seam
    drawIsoBox(cam, x, y, z + 0.06f, dx, dy, 0.20f, color.mixWith(Color.White, 0.06f), color.shade(0.86f), color.shade(0.76f), Color(0x1E0F172A))
    // Correctly oriented backrest + plush accent cushions
    val backTop = color.shade(1.06f)
    val backLeft = color.shade(0.92f)
    val backRight = color.shade(0.80f)
    val pillowCol = color.mixWith(Color.White, 0.52f)
    when (backSide) {
        "SOUTH" -> {
            drawIsoBox(cam, x, y + dy - 0.16f, z + 0.26f, dx, 0.16f, 0.24f, backTop, backLeft, backRight)
            drawIsoBox(cam, x + 0.12f, y + dy - 0.30f, z + 0.26f, 0.24f, 0.14f, 0.15f, pillowCol)
        }
        "WEST" -> {
            drawIsoBox(cam, x, y, z + 0.26f, 0.16f, dy, 0.24f, backTop, backLeft, backRight)
            drawIsoBox(cam, x + 0.16f, y + 0.14f, z + 0.26f, 0.14f, 0.24f, 0.15f, pillowCol)
        }
        "EAST" -> {
            drawIsoBox(cam, x + dx - 0.16f, y, z + 0.26f, 0.16f, dy, 0.24f, backTop, backLeft, backRight)
            drawIsoBox(cam, x + dx - 0.30f, y + 0.14f, z + 0.26f, 0.14f, 0.24f, 0.15f, pillowCol)
        }
        else -> {
            drawIsoBox(cam, x, y, z + 0.26f, dx, 0.16f, 0.24f, backTop, backLeft, backRight)
            drawIsoBox(cam, x + 0.12f, y + 0.16f, z + 0.26f, 0.24f, 0.14f, 0.15f, pillowCol)
        }
    }
}

fun DrawScope.drawIsoCafeTable(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    chairColor: Color = Color(0xFF475569),
) {
    drawIsoShadowOval(cam, x + 0.04f, y + 0.04f, z + 0.01f, 0.44f, 0.34f, 0.16f)
    // Two neatly tucked cafe chairs flanking table along X
    drawIsoBox(cam, x - 0.42f, y - 0.14f, z, 0.26f, 0.26f, 0.23f, chairColor, chairColor.shade(0.84f), chairColor.shade(0.74f))
    drawIsoBox(cam, x + 0.18f, y - 0.14f, z, 0.26f, 0.26f, 0.23f, chairColor, chairColor.shade(0.84f), chairColor.shade(0.74f))
    // Pedestal base & crisp tabletop with coffee cup accent
    drawIsoBox(cam, x - 0.12f, y - 0.12f, z, 0.24f, 0.24f, 0.03f, Color(0xFF475569))
    drawIsoBox(cam, x - 0.045f, y - 0.045f, z + 0.03f, 0.09f, 0.09f, 0.33f, Color(0xFF64748B))
    drawIsoBox(cam, x - 0.29f, y - 0.29f, z + 0.36f, 0.58f, 0.58f, 0.048f, Color(0xFFFFFFFF), Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0x1E0F172A))
    drawIsoBox(cam, x - 0.06f, y + 0.02f, z + 0.408f, 0.08f, 0.08f, 0.06f, Color(0xFF92400E), Color(0xFFF8FAFC), Color(0xFFE2E8F0))
}

fun DrawScope.drawIsoLounger(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    accentColor: Color = Color(0xFF06B6D4),
) {
    drawIsoShadowOval(cam, x + 0.32f, y + 0.60f, z + 0.01f, 0.38f, 0.62f, 0.18f)
    // Sleek teak frame + white mattress + raised headrest tilted toward -Y + rolled towel
    drawIsoBox(cam, x, y, z, 0.56f, 1.12f, 0.10f, Color(0xFFD6B98C), Color(0xFFB59467), Color(0xFF9A7B52))
    drawIsoBox(cam, x + 0.04f, y + 0.04f, z + 0.10f, 0.48f, 1.04f, 0.07f, Color(0xFFFFFFFF), Color(0xFFE2E8F0), Color(0xFFCBD5E1))
    // Raised headrest pillow
    drawIsoBox(cam, x + 0.05f, y + 0.05f, z + 0.17f, 0.46f, 0.30f, 0.11f, accentColor.mixWith(Color.White, 0.65f), accentColor.mixWith(Color.White, 0.45f), accentColor.mixWith(Color.White, 0.30f))
    // Accent foot towel strip
    drawIsoBox(cam, x + 0.05f, y + 0.72f, z + 0.17f, 0.46f, 0.30f, 0.025f, accentColor, accentColor.shade(0.86f), accentColor.shade(0.75f))
}

fun DrawScope.drawIsoServerRack(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    blinkTick: Float,
    seed: Int,
) {
    drawIsoShadowOval(cam, x + 0.28f, y + 0.26f, z + 0.01f, 0.34f, 0.28f, 0.22f)
    drawIsoBox(
        cam = cam,
        x = x, y = y, z = z,
        dx = 0.52f, dy = 0.44f, dz = 1.08f,
        topColor = Color(0xFF334155),
        leftColor = Color(0xFF1E293B),
        rightColor = Color(0xFF0F172A),
        strokeColor = Color(0x5538BDF8),
    )
    // Ventilation mesh lines & glowing LED strips
    for (row in 0..4) {
        val lz = z + 0.20f + row * 0.175f
        val barL = cam.project(x + 0.08f, y + 0.45f, lz)
        val barR = cam.project(x + 0.44f, y + 0.45f, lz)
        drawLine(Color(0xFF334155).copy(alpha = 0.7f * cam.alpha), barL, barR, strokeWidth = 1.1f)
        val active = sin((blinkTick * 3.1f + row * 1.3f + seed).toDouble()) > -0.2
        val ledColor = when {
            !active -> Color(0xFF334155)
            (row + seed) % 3 == 0 -> Color(0xFF10B981)
            (row + seed) % 3 == 1 -> Color(0xFF38BDF8)
            else -> Color(0xFFF59E0B)
        }.copy(alpha = cam.alpha)
        val p = cam.project(x + 0.14f, y + 0.45f, lz)
        drawCircle(ledColor, radius = (cam.unit * 0.044f).coerceAtLeast(1.4f), center = p)
        val p2 = cam.project(x + 0.27f, y + 0.45f, lz)
        drawCircle(ledColor.copy(alpha = ledColor.alpha * 0.75f), radius = (cam.unit * 0.032f).coerceAtLeast(1.1f), center = p2)
    }
    if (cam.isNight) {
        val g = cam.project(x + 0.26f, y + 0.48f, z + 0.56f)
        drawCircle(Color(0xFF38BDF8).copy(alpha = 0.16f * cam.alpha), radius = cam.unit * 0.65f, center = g)
    }
}

fun DrawScope.drawIsoStaircase(
    cam: IsoCamera,
    x: Float,
    y: Float,
    zBottom: Float,
    zTop: Float,
    width: Float,
    length: Float,
    steps: Int = 7,
    alongX: Boolean = true,
    reverse: Boolean = false,
) {
    val dz = (zTop - zBottom) / steps
    val stepIndices = (0 until steps).sortedBy { i ->
        val t = (i + 0.5f) / steps
        val cx = if (alongX) x + length * t else x + width * 0.5f
        val cy = if (alongX) y + width * 0.5f else y + length * t
        cam.depthOf(cx, cy)
    }
    stepIndices.forEach { i ->
        val t = i.toFloat() / steps
        val heightIdx = if (reverse) (steps - i) else (i + 1)
        val sx = if (alongX) x + length * t else x
        val sy = if (alongX) y else y + length * t
        val sdx = if (alongX) (length / steps) * 1.04f else width
        val sdy = if (alongX) width else (length / steps) * 1.04f
        drawIsoBox(
            cam = cam,
            x = sx, y = sy, z = zBottom,
            dx = sdx, dy = sdy, dz = dz * heightIdx,
            topColor = Color(0xFFF6F5F2),
            leftColor = Color(0xFFE5E4DE),
            rightColor = Color(0xFFD0CFC8),
            strokeColor = Color(0x220F172A),
            strokeWidth = 0.65f,
        )
    }

    // Grounded architectural steel handrail + vertical balusters (no floating detached lines!)
    val railColor = Color(0xFF475569).applyMood(cam)
    val postColor = Color(0xFF64748B).applyMood(cam)
    val railH = 0.42f
    val isTallStair = (zTop - zBottom) > 0.8f
    val railSides = if (isTallStair) listOf(0.05f, width - 0.05f) else listOf(width - 0.05f)

    for (sideOff in railSides) {
        val px0 = if (alongX) x + 0.06f else x + sideOff
        val py0 = if (alongX) y + sideOff else y + 0.06f
        val px1 = if (alongX) x + length - 0.06f else x + sideOff
        val py1 = if (alongX) y + sideOff else y + length - 0.06f
        val z0 = if (reverse) zTop else zBottom + dz
        val z1 = if (reverse) zBottom + dz else zTop

        val botStart = cam.project(px0, py0, z0)
        val topStart = cam.project(px0, py0, z0 + railH)
        val botEnd = cam.project(px1, py1, z1)
        val topEnd = cam.project(px1, py1, z1 + railH)

        // Subtle tempered glass balustrade panel between bottom & top handrail on tall stairs
        if (isTallStair) {
            drawIsoQuad(
                botStart, botEnd, topEnd, topStart,
                fill = Color(0x38CBE5F7).applyMood(cam),
                stroke = Color(0x5064748B).applyMood(cam),
                strokeWidth = 0.8f,
            )
        }

        // Grounded vertical balusters anchoring the rail firmly onto the treads
        val balusterCount = if (isTallStair) 4 else 2
        for (bi in 0..balusterCount) {
            val f = bi.toFloat() / balusterCount
            val bx = px0 + (px1 - px0) * f
            val by = py0 + (py1 - py0) * f
            val bz = z0 + (z1 - z0) * f
            drawLine(postColor, cam.project(bx, by, bz), cam.project(bx, by, bz + railH), strokeWidth = 1.35f, cap = StrokeCap.Round)
        }

        // Continuous sleek handrail capping the balusters
        drawLine(railColor, topStart, topEnd, strokeWidth = 2.0f, cap = StrokeCap.Round)
    }
}

fun DrawScope.drawIsoUmbrella(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    topColor: Color,
) {
    drawIsoShadowOval(cam, x + 0.14f, y + 0.14f, z + 0.01f, 0.78f, 0.68f, 0.16f)
    val bot = cam.project(x, y, z)
    val top = cam.project(x, y, z + 0.94f)
    drawLine(Color(0xFF64748B).applyMood(cam), bot, top, strokeWidth = (cam.unit * 0.055f).coerceAtLeast(1.5f))
    val r = 0.64f
    val apex = cam.project(x, y, z + 1.14f)
    val p0 = cam.project(x - r, y - r * 0.2f, z + 0.86f)
    val p1 = cam.project(x + r * 0.2f, y - r, z + 0.86f)
    val p2 = cam.project(x + r, y + r * 0.2f, z + 0.86f)
    val p3 = cam.project(x - r * 0.2f, y + r, z + 0.86f)
    val col = topColor.applyMood(cam)
    val stripe = Color.White.mixWith(topColor, 0.18f).applyMood(cam)
    drawPath(Path().apply { moveTo(apex.x, apex.y); lineTo(p0.x, p0.y); lineTo(p1.x, p1.y); close() }, col.shade(1.06f))
    drawPath(Path().apply { moveTo(apex.x, apex.y); lineTo(p1.x, p1.y); lineTo(p2.x, p2.y); close() }, stripe.shade(0.96f))
    drawPath(Path().apply { moveTo(apex.x, apex.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); close() }, col.shade(0.84f))
    drawPath(Path().apply { moveTo(apex.x, apex.y); lineTo(p3.x, p3.y); lineTo(p0.x, p0.y); close() }, stripe.shade(0.90f))
}

fun DrawScope.drawIsoWallBannerText(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    text: String,
    textColor: Color,
    isLeftWall: Boolean = true,
    sizeFactor: Float = 0.24f,
) {
    if (cam.alpha < 0.25f) return
    val p = cam.project(x, y, z)
    val dirX = if (isLeftWall) 0.5f else 0f
    val dirY = if (isLeftWall) 0f else -0.5f
    val q = cam.project(x + dirX, y + dirY, z)
    val ddx = q.x - p.x
    val ddy = q.y - p.y
    if (ddx <= 0.6f) return
    val faceFade = (ddx / (cam.unit * 0.28f).coerceAtLeast(1f)).coerceIn(0f, 1f)
    val slope = (ddy / ddx).coerceIn(-0.85f, 0.85f)
    val pxSize = (cam.unit * sizeFactor).coerceIn(6.5f, 19f)
    drawIntoCanvas { canvas ->
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor.copy(alpha = (textColor.alpha * cam.alpha * faceFade).coerceIn(0f, 1f)).toArgb()
            textSize = pxSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        canvas.nativeCanvas.save()
        canvas.nativeCanvas.translate(p.x, p.y)
        canvas.nativeCanvas.skew(0f, slope)
        canvas.nativeCanvas.drawText(text, 0f, pxSize * 0.3f, paint)
        canvas.nativeCanvas.restore()
    }
}

fun DrawScope.drawIsoCharacter(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    shirtColor: Color,
    hairColor: Color,
    skinColor: Color,
    walkPhase: Float,
    isHighlighted: Boolean,
    isFavorite: Boolean,
    isDimmed: Boolean,
    label: String?,
    showLabel: Boolean,
) {
    val bob = sin(walkPhase.toDouble()).toFloat() * 0.035f
    val charAlpha = (if (isDimmed) 0.28f else 1f) * cam.alpha
    val cCam = cam.copy(alpha = charAlpha)

    val foot = cam.project(x, y, z)
    drawIsoShadowOval(cCam, x, y, z + 0.01f, 0.34f, 0.28f, 0.22f)

    if (isHighlighted) {
        val ringW = cam.unit * 0.68f
        val ringH = cam.unit * 0.36f
        drawOval(
            color = Color(0xFF4F46E5).copy(alpha = 0.22f * charAlpha),
            topLeft = Offset(foot.x - ringW * 0.5f, foot.y - ringH * 0.5f),
            size = Size(ringW, ringH),
        )
        drawOval(
            color = Color(0xFF6366F1).copy(alpha = 0.92f * charAlpha),
            topLeft = Offset(foot.x - ringW * 0.5f, foot.y - ringH * 0.5f),
            size = Size(ringW, ringH),
            style = Stroke(width = 2.4f),
        )
    }

    val stride = cos(walkPhase.toDouble()).toFloat() * 0.05f
    val legCol = Color(0xFF1E293B).applyMood(cCam)
    val hip = cam.project(x, y, z + 0.30f + bob)
    val lFoot = cam.project(x - 0.05f + stride, y, z + 0.02f)
    val rFoot = cam.project(x + 0.05f - stride, y, z + 0.02f)
    val legW = (cam.unit * 0.095f).coerceAtLeast(2.2f)
    drawLine(legCol, hip, lFoot, strokeWidth = legW, cap = StrokeCap.Round)
    drawLine(legCol, hip, rFoot, strokeWidth = legW, cap = StrokeCap.Round)

    val bodyW = (cam.unit * 0.24f).coerceAtLeast(5f)
    val bodyH = (cam.unit * 0.31f).coerceAtLeast(7f)
    val shoulder = cam.project(x, y, z + 0.62f + bob)
    val shirt = shirtColor.applyMood(cCam)
    drawRoundRect(
        color = shirt,
        topLeft = Offset(shoulder.x - bodyW * 0.5f, shoulder.y),
        size = Size(bodyW, bodyH),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(bodyW * 0.38f, bodyW * 0.38f),
    )

    val headCenter = cam.project(x, y, z + 0.78f + bob)
    val headR = (cam.unit * 0.145f).coerceAtLeast(3.4f)
    drawCircle(skinColor.applyMood(cCam), radius = headR, center = headCenter)
    drawArc(
        color = hairColor.applyMood(cCam),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(headCenter.x - headR, headCenter.y - headR),
        size = Size(headR * 2f, headR * 1.9f),
    )

    val dotR = (cam.unit * 0.065f).coerceAtLeast(2.2f)
    val dotCenter = Offset(headCenter.x + headR * 0.95f, headCenter.y - headR * 0.7f)
    drawCircle(Color.White.copy(alpha = charAlpha), radius = dotR * 1.35f, center = dotCenter)
    drawCircle(
        color = (if (isFavorite) Color(0xFFF59E0B) else Color(0xFF10B981)).copy(alpha = charAlpha),
        radius = dotR,
        center = dotCenter,
    )

    if (showLabel && label != null && charAlpha > 0.45f) {
        val labelPos = Offset(headCenter.x, headCenter.y - headR * 2.2f)
        drawIntoCanvas { canvas ->
            val textSize = maxOf(9.sp.toPx(), cam.unit * 0.30f).coerceIn(9.sp.toPx(), 12.sp.toPx())
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.textSize = textSize
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                color = if (cam.isNight) android.graphics.Color.WHITE else 0xFF0F172A.toInt()
            }
            val tw = paint.measureText(label)
            val padX = 6.dp.toPx()
            val h = textSize + 6.dp.toPx()
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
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

fun DrawScope.drawIsoSpeechBubble(
    headAnchor: Offset,
    isNight: Boolean,
    alpha: Float,
    unit: Float,
    headline: String,
    source: String,
    kind: com.example.data.BubbleKind = com.example.data.BubbleKind.GOSSIP,
    speakerName: String? = null,
    lifeProgress: Float = 0.5f,
    placedRects: List<android.graphics.RectF> = emptyList(),
): android.graphics.RectF? {
    // Smooth pop-in (0..0.10) & gentle fade-out (0.86..1.0)
    val fadeIn = (lifeProgress / 0.10f).coerceIn(0f, 1f)
    val fadeOut = ((1f - lifeProgress) / 0.14f).coerceIn(0f, 1f)
    val visAlpha = (minOf(fadeIn, fadeOut) * alpha).coerceIn(0f, 1f)
    if (visAlpha < 0.04f) return null

    // Never pin orphan bubbles for characters that are scrolled off-screen
    val offMarginX = 24.dp.toPx()
    val offMarginY = 16.dp.toPx()
    if (headAnchor.x < -offMarginX || headAnchor.x > size.width + offMarginX ||
        headAnchor.y < -offMarginY || headAnchor.y > size.height + offMarginY
    ) {
        return null
    }

    val popRise = (1f - fadeIn) * 4.dp.toPx()
    val maxChars = if (kind == com.example.data.BubbleKind.GOSSIP) 60 else 42
    val trimmed = if (headline.length > maxChars) headline.take(maxChars - 1).trimEnd() + "…" else headline

    var outRect: android.graphics.RectF? = null
    drawIntoCanvas { canvas ->
        val txtSize = maxOf(10.sp.toPx(), unit * 0.29f).coerceIn(10.sp.toPx(), 12.5.sp.toPx())
        val tagTxtSize = (txtSize * 0.78f).coerceIn(8.sp.toPx(), 9.5.sp.toPx())
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = txtSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = when {
                isNight -> 0xFFF8FAFC.toInt()
                kind == com.example.data.BubbleKind.REPLY -> 0xFF881337.toInt()
                kind == com.example.data.BubbleKind.OFFICE -> 0xFF0C4A6E.toInt()
                else -> 0xFF0F172A.toInt()
            }
            this.alpha = (visAlpha * 255).toInt()
        }
        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = tagTxtSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = when (kind) {
                com.example.data.BubbleKind.GOSSIP -> 0xFF4F46E5.toInt()
                com.example.data.BubbleKind.REPLY -> 0xFFE11D48.toInt()
                com.example.data.BubbleKind.OFFICE -> 0xFF0284C7.toInt()
            }
            this.alpha = (visAlpha * 255).toInt()
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = tagTxtSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = if (isNight) 0xFFCBD5E1.toInt() else 0xFF64748B.toInt()
            this.alpha = (visAlpha * 235).toInt()
        }

        // Clean 2-line word wrap in density-scaled width
        val maxTextW = if (kind == com.example.data.BubbleKind.GOSSIP) 168.dp.toPx() else 142.dp.toPx()
        val words = trimmed.split(" ")
        val lines = mutableListOf<String>()
        var current = ""
        for (w in words) {
            val candidate = if (current.isEmpty()) w else "$current $w"
            if (bodyPaint.measureText(candidate) <= maxTextW || current.isEmpty()) {
                current = candidate
            } else {
                if (lines.size < 1) {
                    lines += current
                    current = w
                } else {
                    current = if (current.length > 2) "$current…" else current
                    break
                }
            }
        }
        if (current.isNotEmpty()) lines += current

        val padH = 8.dp.toPx()
        val padV = 4.5.dp.toPx()
        val tagText = source.uppercase()
        val tagW = tagPaint.measureText(tagText) + 9.dp.toPx()
        val nameW = if (!speakerName.isNullOrBlank()) namePaint.measureText(speakerName) + 6.dp.toPx() else 0f
        val headerW = tagW + nameW
        val maxLineW = lines.maxOfOrNull { bodyPaint.measureText(it) } ?: 44.dp.toPx()
        val contentW = maxOf(headerW, maxLineW)
        val boxW = (contentW + padH * 2f).coerceIn(92.dp.toPx(), 188.dp.toPx())
        val lineH = txtSize + 3.dp.toPx()
        val headerH = tagTxtSize + 5.dp.toPx()
        val boxH = headerH + lines.size * lineH + padV * 2f
        val cornerR = 10.dp.toPx()

        val marginX = 8.dp.toPx()
        val minTop = 44.dp.toPx()
        val maxBottom = (size.height - 60.dp.toPx()).coerceAtLeast(minTop + boxH)
        val tailGap = 10.dp.toPx()
        val maxLeft = (size.width - boxW - marginX).coerceAtLeast(marginX)

        // Default position: centered directly above the speaker's exact head
        val defaultLeft = (headAnchor.x - boxW * 0.5f).coerceIn(marginX, maxLeft)
        val placeAboveTop = headAnchor.y - tailGap - boxH - popRise
        val defaultTop = placeAboveTop.coerceIn(minTop, (maxBottom - boxH).coerceAtLeast(minTop))

        // Try compact nearby placements so bubbles stay physically anchored to their speaker
        val padSep = 4.dp.toPx()
        val candidates = listOf(
            Offset(defaultLeft, defaultTop),
            Offset((headAnchor.x - boxW * 0.90f).coerceIn(marginX, maxLeft), defaultTop),
            Offset((headAnchor.x - boxW * 0.10f).coerceIn(marginX, maxLeft), defaultTop),
            Offset(defaultLeft, (headAnchor.y + 18.dp.toPx()).coerceIn(minTop, (maxBottom - boxH).coerceAtLeast(minTop))),
            Offset(defaultLeft, (defaultTop - boxH * 0.55f).coerceAtLeast(minTop)),
        )
        fun overlaps(r: android.graphics.RectF): Boolean {
            val exp = android.graphics.RectF(r.left - padSep, r.top - padSep, r.right + padSep, r.bottom + padSep)
            return placedRects.any { android.graphics.RectF.intersects(exp, it) }
        }
        val chosen = candidates.firstOrNull { pos ->
            !overlaps(android.graphics.RectF(pos.x, pos.y, pos.x + boxW, pos.y + boxH))
        } ?: candidates.first()

        val clampedLeft = chosen.x
        val top = chosen.y
        val rect = android.graphics.RectF(clampedLeft, top, clampedLeft + boxW, top + boxH)
        outRect = rect

        val bgColorInt = when {
            isNight && kind == com.example.data.BubbleKind.REPLY -> 0xF03B1826.toInt()
            isNight && kind == com.example.data.BubbleKind.OFFICE -> 0xF0102A3A.toInt()
            isNight -> 0xF01E293B.toInt()
            kind == com.example.data.BubbleKind.REPLY -> 0xFAFFF1F2.toInt()
            kind == com.example.data.BubbleKind.OFFICE -> 0xFAF0F9FF.toInt()
            else -> 0xFAFFFFFF.toInt()
        }
        val borderColorInt = when (kind) {
            com.example.data.BubbleKind.GOSSIP -> if (isNight) 0xFF818CF8.toInt() else 0xFFC7D2FE.toInt()
            com.example.data.BubbleKind.REPLY -> if (isNight) 0xFFFB7185.toInt() else 0xFFFECDD3.toInt()
            com.example.data.BubbleKind.OFFICE -> if (isNight) 0xFF38BDF8.toInt() else 0xFFBAE6FD.toInt()
        }
        val tagBgColorInt = when (kind) {
            com.example.data.BubbleKind.GOSSIP -> if (isNight) 0xFF312E81.toInt() else 0xFFEEF2FF.toInt()
            com.example.data.BubbleKind.REPLY -> if (isNight) 0xFF881337.toInt() else 0xFFFFE4E6.toInt()
            com.example.data.BubbleKind.OFFICE -> if (isNight) 0xFF0C4A6E.toInt() else 0xFFE0F2FE.toInt()
        }
        val accentDotColor = when (kind) {
            com.example.data.BubbleKind.GOSSIP -> 0xFF6366F1.toInt()
            com.example.data.BubbleKind.REPLY -> 0xFFE11D48.toInt()
            com.example.data.BubbleKind.OFFICE -> 0xFF0284C7.toInt()
        }

        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb((visAlpha * 54).toInt(), 15, 23, 42)
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bgColorInt
            this.alpha = ((bgColorInt ushr 24) * visAlpha).toInt().coerceIn(0, 255)
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.2.dp.toPx()
            color = borderColorInt
            this.alpha = (visAlpha * 235).toInt()
        }

        // Angled pointer tail aiming directly at the exact speaker head coordinate
        val isBelowHead = top > headAnchor.y - 4.dp.toPx()
        val tailBaseX = headAnchor.x.coerceIn(clampedLeft + 14.dp.toPx(), clampedLeft + boxW - 14.dp.toPx())
        val tailBaseY = if (isBelowHead) top + 1f else top + boxH - 1f
        val tailHalfW = 5.dp.toPx()
        val rawTipX = headAnchor.x
        val rawTipY = if (isBelowHead) headAnchor.y + 4.dp.toPx() else headAnchor.y - 2.dp.toPx()
        val dx = rawTipX - tailBaseX
        val dy = rawTipY - tailBaseY
        val dist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
        val maxTailLen = 42.dp.toPx()
        val tipX: Float
        val tipY: Float
        if (dist > maxTailLen) {
            val scale = maxTailLen / dist
            tipX = tailBaseX + dx * scale
            tipY = tailBaseY + dy * scale
        } else {
            tipX = rawTipX
            tipY = rawTipY
        }

        val shadowOffY = 2.dp.toPx()
        canvas.nativeCanvas.drawRoundRect(
            android.graphics.RectF(clampedLeft, top + shadowOffY, clampedLeft + boxW, top + boxH + shadowOffY),
            cornerR, cornerR, shadowPaint,
        )
        canvas.nativeCanvas.drawRoundRect(rect, cornerR, cornerR, bgPaint)
        canvas.nativeCanvas.drawRoundRect(rect, cornerR, cornerR, borderPaint)

        val tailPath = android.graphics.Path().apply {
            moveTo(tailBaseX - tailHalfW, tailBaseY)
            lineTo(tipX, tipY)
            lineTo(tailBaseX + tailHalfW, tailBaseY)
            close()
        }
        canvas.nativeCanvas.drawPath(tailPath, bgPaint)
        val tailOutline = android.graphics.Path().apply {
            moveTo(tailBaseX - tailHalfW, tailBaseY)
            lineTo(tipX, tipY)
            lineTo(tailBaseX + tailHalfW, tailBaseY)
        }
        canvas.nativeCanvas.drawPath(tailOutline, borderPaint)

        // Subtle speaker pin dot on the exact head anchor for instant visual clarity
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            this.alpha = (visAlpha * 230).toInt()
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentDotColor
            this.alpha = (visAlpha * 255).toInt()
        }
        canvas.nativeCanvas.drawCircle(tipX, tipY, 3.2.dp.toPx(), haloPaint)
        canvas.nativeCanvas.drawCircle(tipX, tipY, 2.0.dp.toPx(), dotPaint)

        // Header tag pill + optional speaker name
        val tagRect = android.graphics.RectF(
            clampedLeft + padH * 0.8f,
            top + padV,
            clampedLeft + padH * 0.8f + tagW,
            top + padV + headerH - 2.dp.toPx(),
        )
        val tagBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tagBgColorInt
            this.alpha = (visAlpha * 255).toInt()
        }
        canvas.nativeCanvas.drawRoundRect(tagRect, 5.dp.toPx(), 5.dp.toPx(), tagBg)
        canvas.nativeCanvas.drawText(tagText, tagRect.left + 4.5.dp.toPx(), top + padV + (headerH - 2.dp.toPx()) * 0.74f, tagPaint)
        if (!speakerName.isNullOrBlank()) {
            canvas.nativeCanvas.drawText(speakerName, tagRect.right + 4.dp.toPx(), top + padV + (headerH - 2.dp.toPx()) * 0.74f, namePaint)
        }

        // Wrapped message lines
        lines.forEachIndexed { idx, lineText ->
            val ly = top + padV + headerH + idx * lineH + txtSize * 0.85f
            canvas.nativeCanvas.drawText(lineText, clampedLeft + padH, ly, bodyPaint)
        }
    }
    return outRect
}

