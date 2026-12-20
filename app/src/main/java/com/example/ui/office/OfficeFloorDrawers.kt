package com.example.ui.office

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.data.OfficeZone
import com.example.data.WeatherMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class SimCharacter(
    val slotId: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val walkPhase: Float,
    val isWalking: Boolean,
    val isSleeping: Boolean = false,
    val sleepAlongY: Boolean = false,
    val sleepNeedsMattress: Boolean = false,
)

data class RoomBounds(
    val xMin: Float,
    val xMax: Float,
    val yMin: Float,
    val yMax: Float,
    val z: Float,
)

data class SleepSpot(
    val x: Float,
    val y: Float,
    val z: Float,
    val alongY: Boolean = false,
    val needsMattress: Boolean = false,
)

/**
 * Stepped 3-tier cutaway campus layout inspired directly by the reference architectural model:
 * - X axis runs down-right from rear terrace (0.0) to front street entrance (11.4).
 * - Y axis runs down-left from right side (0.0) to left side (10.6).
 * - Every terrace is 100% OPEN to view simultaneously in "All" mode (no upper roof hides lower floors!).
 *   * L3 (Back Terrace):   X = 0.0 .. 3.8, Z = 3.30f (includes the ONLY Ruang Istirahat with beds!)
 *   * L2 (Middle Terrace): X = 3.8 .. 7.6, Z = 1.65f (Command Center, Atrium + Elevator, Kerja, Server)
 *   * L1 (Front Terrace):  X = 7.6 .. 11.4, Z = 0.00f (Kafe, Lobby + Conference + Front Stairs, Kolam)
 */
object OfficeFloorPlan {
    const val BASE_W = 11.4f // Total X span (0..11.4)
    const val BASE_D = 10.6f // Total Y span (0..10.6)

    const val L1_X0 = 7.6f
    const val L1_X1 = 11.4f
    const val L2_X0 = 3.8f
    const val L2_X1 = 7.6f
    const val L3_X0 = 0.0f
    const val L3_X1 = 3.8f

    const val L1_Z = 0.0f
    const val L2_Z = 1.65f
    const val L3_Z = 3.30f
    const val WALL_H = 1.56f

    // Shared Ruang Istirahat bounds (L3 mint-green room — THE ONLY room containing beds!)
    const val REST_Y0 = 2.40f
    const val REST_Y1 = 5.45f

    // Obstacle-free walkable aisles inside each room
    fun boundsFor(zone: OfficeZone): RoomBounds = when (zone) {
        // L1 — Kafe Lounge (left front)
        OfficeZone.KAFE -> RoomBounds(8.65f, 10.70f, 7.20f, 9.95f, L1_Z + 0.18f)
        // L1 — Lobby Utama / Meeting (center front behind main stairs)
        OfficeZone.LOBBY -> RoomBounds(8.65f, 10.75f, 4.10f, 6.50f, L1_Z + 0.18f)
        // L1 — Kolam & Patio (right front)
        OfficeZone.KOLAM -> RoomBounds(8.45f, 10.55f, 2.15f, 3.45f, L1_Z + 0.18f)
        // L2 — Command Center (deep navy wall, left middle)
        OfficeZone.COMMAND -> RoomBounds(4.85f, 6.85f, 7.20f, 10.05f, L2_Z + 0.18f)
        // L2 — Ruang Kerja (ice-blue wall, right-center middle)
        OfficeZone.KERJA -> RoomBounds(4.85f, 6.85f, 2.25f, 4.35f, L2_Z + 0.18f)
        // L2 — Server & Lab (mint wall, far right middle)
        OfficeZone.SERVER -> RoomBounds(4.85f, 6.75f, 0.45f, 1.85f, L2_Z + 0.18f)
        // L3 — Studio Musik (white + warm peach bays, back left)
        OfficeZone.MUSIK -> RoomBounds(1.15f, 3.05f, 5.95f, 9.90f, L3_Z + 0.18f)
        // L3 — Game & Bioskop (lavender bay, back right)
        OfficeZone.GAME -> RoomBounds(1.15f, 3.05f, 0.45f, 2.10f, L3_Z + 0.18f)
        OfficeZone.SEMUA -> RoomBounds(8.65f, 10.75f, 4.10f, 6.50f, L1_Z + 0.18f)
    }

    /**
     * Exact bed positions INSIDE RUANG ISTIRAHAT (L3, Y=2.40..5.45) ONLY.
     * ZERO beds exist anywhere else in the building!
     * All 10 accounts each have their own dedicated single bed arranged in 2 tidy facing rows of 5.
     */
    fun restRoomBedFor(slotId: Int): SleepSpot {
        val idx = (slotId - 1).coerceIn(0, 9)
        val row = idx / 5 // 0 = back row near mint wall, 1 = front row toward glass rail
        val col = idx % 5
        val bedY = 2.75f + col * 0.59f
        val bedX = if (row == 0) 0.96f else 2.66f
        return SleepSpot(
            x = bedX,
            y = bedY,
            z = L3_Z + 0.37f, // rests directly on top of the drawn mattress
            alongY = false,
            needsMattress = false,
        )
    }
}

/**
 * Circular white collaborative desk cluster pod with glowing monitors and tucked ergonomic chairs,
 * matching the iconic modern office aesthetic of the reference photo.
 */
private fun DrawScope.drawRoundDeskPod(
    cam: IsoCamera,
    cx: Float,
    cy: Float,
    z: Float,
    radius: Float = 0.46f,
    screenColor: Color = Color(0xFF38BDF8),
    chairColor: Color = Color(0xFF1E293B),
    withMonitors: Boolean = true,
) {
    drawIsoShadowOval(cam, cx + 0.04f, cy + 0.04f, z + 0.01f, radius * 1.18f, radius * 0.92f, 0.14f)

    // 3 tucked dark ergonomic chairs spaced around the circular table
    val angles = listOf(0.5f, 2.55f, 4.6f)
    for (ang in angles) {
        val chX = cx + cos(ang) * (radius + 0.16f)
        val chY = cy + sin(ang) * (radius + 0.16f)
        drawIsoBox(cam, chX - 0.11f, chY - 0.11f, z, 0.22f, 0.22f, 0.18f, chairColor, chairColor.shade(0.84f), chairColor.shade(0.72f))
        drawIsoBox(cam, chX - 0.09f, chY - 0.09f, z + 0.18f, 0.18f, 0.07f, 0.18f, chairColor.shade(1.12f))
    }

    // Center pedestal column
    drawIsoBox(cam, cx - 0.06f, cy - 0.06f, z, 0.12f, 0.12f, 0.31f, Color(0xFF94A3B8), Color(0xFF64748B), Color(0xFF475569))

    // Circular tabletop surface & crisp bevel edge
    val topCenter = cam.project(cx, cy, z + 0.33f)
    val botCenter = cam.project(cx, cy, z + 0.29f)
    val rx = radius * 1.48f * cam.unit
    val ry = radius * 0.78f * cam.unit

    drawOval(
        color = Color(0xFFCBD5E1).applyMood(cam),
        topLeft = Offset(botCenter.x - rx, botCenter.y - ry),
        size = Size(rx * 2f, ry * 2f),
    )
    drawOval(
        color = Color(0xFFFFFFFF).applyMood(cam),
        topLeft = Offset(topCenter.x - rx, topCenter.y - ry),
        size = Size(rx * 2f, ry * 2f),
    )
    drawOval(
        color = Color(0x200F172A).copy(alpha = 0.16f * cam.alpha),
        topLeft = Offset(topCenter.x - rx, topCenter.y - ry),
        size = Size(rx * 2f, ry * 2f),
        style = Stroke(width = 0.9f),
    )

    if (withMonitors) {
        for (i in 0..1) {
            val ang = i * PI.toFloat() + 0.65f
            val mx = cx + cos(ang) * radius * 0.42f
            val my = cy + sin(ang) * radius * 0.42f
            drawIsoBox(cam, mx - 0.10f, my - 0.04f, z + 0.34f, 0.20f, 0.05f, 0.16f, Color(0xFF1E293B), screenColor, Color(0xFF0F172A))
        }
        if (cam.isNight) {
            drawCircle(screenColor.copy(alpha = 0.22f * cam.alpha), radius = cam.unit * 0.55f, center = topCenter)
        }
    } else {
        // Tiny ceramic coffee cup accent for cafe tables
        drawIsoBox(cam, cx - 0.04f, cy - 0.04f, z + 0.33f, 0.08f, 0.08f, 0.06f, Color(0xFF92400E), Color(0xFFF8FAFC), Color(0xFFE2E8F0))
    }
}

/**
 * Draws a sleek glowing black server rack cabinet facing +X (down-right) along a terrace back wall.
 */
private fun DrawScope.drawWallServerRack(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    blinkTick: Float,
    seed: Int,
) {
    drawIsoShadowOval(cam, x + 0.28f, y + 0.28f, z + 0.01f, 0.34f, 0.32f, 0.20f)
    drawIsoBox(
        cam = cam,
        x = x, y = y, z = z,
        dx = 0.42f, dy = 0.50f, dz = 1.02f,
        topColor = Color(0xFF334155),
        leftColor = Color(0xFF0F172A),
        rightColor = Color(0xFF1E293B),
        strokeColor = Color(0x4438BDF8),
    )
    for (row in 0..4) {
        val lz = z + 0.18f + row * 0.165f
        val barA = cam.project(x + 0.43f, y + 0.08f, lz)
        val barB = cam.project(x + 0.43f, y + 0.42f, lz)
        drawLine(Color(0xFF334155).copy(alpha = 0.72f * cam.alpha), barA, barB, strokeWidth = 1.0f)
        val on = sin((blinkTick * 3.0f + row * 1.4f + seed).toDouble()) > -0.25
        val led = when {
            !on -> Color(0xFF334155)
            (row + seed) % 3 == 0 -> Color(0xFF10B981)
            (row + seed) % 3 == 1 -> Color(0xFF38BDF8)
            else -> Color(0xFFF59E0B)
        }.copy(alpha = cam.alpha)
        drawCircle(led, radius = (cam.unit * 0.04f).coerceAtLeast(1.3f), center = cam.project(x + 0.43f, y + 0.14f, lz))
        drawCircle(led.copy(alpha = led.alpha * 0.75f), radius = (cam.unit * 0.032f).coerceAtLeast(1.1f), center = cam.project(x + 0.43f, y + 0.28f, lz))
    }
    if (cam.isNight) {
        drawCircle(Color(0xFF38BDF8).copy(alpha = 0.16f * cam.alpha), radius = cam.unit * 0.58f, center = cam.project(x + 0.46f, y + 0.25f, z + 0.52f))
    }
}

/**
 * Draws a sleek single bed / kasur used EXCLUSIVELY inside Ruang Istirahat (L3).
 */
private fun DrawScope.drawRestRoomBed(
    cam: IsoCamera,
    cx: Float,
    cy: Float,
    z: Float,
    blanketColor: Color,
) {
    val dx = 0.94f
    val dy = 0.44f
    val x = cx - dx * 0.5f
    val y = cy - dy * 0.5f
    drawIsoShadowOval(cam, cx + 0.03f, cy + 0.03f, z + 0.01f, dx * 0.55f, dy * 0.62f, 0.16f)
    // Natural oak frame
    drawIsoBox(cam, x, y, z, dx, dy, 0.11f, Color(0xFFB58A5E), Color(0xFF9A6F46), Color(0xFF7D5836), Color(0x200F172A))
    // Crisp low headboard at -X end
    drawIsoBox(cam, x, y, z + 0.11f, 0.08f, dy, 0.24f, Color(0xFF9A6F46), Color(0xFF7D5836), Color(0xFF634428))
    // Plush white mattress
    drawIsoBox(cam, x + 0.08f, y + 0.025f, z + 0.11f, dx - 0.10f, dy - 0.05f, 0.09f, Color(0xFFFFFFFF), Color(0xFFE5E7EB), Color(0xFFD1D5DB))
    // Crisp white pillow
    drawIsoBox(cam, x + 0.12f, y + 0.06f, z + 0.20f, 0.18f, dy - 0.12f, 0.06f, Color(0xFFFFFFFF), Color(0xFFE2E8F0), Color(0xFFCBD5E1))
    // Neatly folded blanket foot throw
    drawIsoBox(cam, x + 0.46f, y + 0.025f, z + 0.20f, 0.44f, dy - 0.05f, 0.045f, blanketColor.mixWith(Color.White, 0.30f), blanketColor, blanketColor.shade(0.80f))
}

/**
 * FLOOR 3 — Upper Back Terrace (X = 0.0 .. 3.8, Y = 0.0 .. 10.6, Z = 3.30f)
 * Mirrors the exact top-left-to-top-right pastel room rhythm of the reference photo:
 *   1. Left (Y=7.8..10.4):  Crisp White  — STUDIO MUSIK (bookshelf + desks + console, NO beds)
 *   2. Mid-L (Y=5.45..7.8): Warm Peach   — STUDIO KREATIF (NO beds)
 *   3. Mid-R (Y=2.40..5.45): Soft Mint   — RUANG ISTIRAHAT (THE ONLY 10 BEDS IN THE BUILDING!)
 *   4. Right (Y=0.0..2.40): Soft Lavender — GAME & CINEMA (purple screen + round desk pods, NO beds)
 */
fun DrawScope.drawFloor3(
    cam: IsoCamera,
    selectedZone: OfficeZone,
    timeSec: Float,
    chars: List<SimCharacter>,
    renderChar: (SimCharacter) -> Unit,
) {
    val z = OfficeFloorPlan.L3_Z
    val baseZ = z + 0.16f

    // Full structural slab beneath L3 terrace (solid side risers connecting cleanly down to L2!)
    drawIsoBeveledSlab(
        cam = cam,
        x = OfficeFloorPlan.L3_X0, y = 0f, z = z,
        dx = OfficeFloorPlan.L3_X1, dy = OfficeFloorPlan.BASE_D, dz = 0.16f,
        topColor = Color(0xFFFAF9F7),
        leftColor = Color(0xFFE3E0D8),
        rightColor = Color(0xFFCEC9BF),
        drawOverhangAo = false,
    )

    // Back structural cutaway wall along X = 0 (running diagonally top-center to middle-left)
    drawIsoWallBackRight(cam, 0f, 0f, baseZ, dy = OfficeFloorPlan.BASE_D, dz = OfficeFloorPlan.WALL_H, color = Color(0xFFF6F4F0))
    // Outer left side low cutaway wall (Y = 10.6) & right side cutaway wall (Y = 0.0)
    drawIsoWallBackLeft(cam, 0f, 0f, baseZ, dx = OfficeFloorPlan.L3_X1, dz = OfficeFloorPlan.WALL_H, color = Color(0xFFEEECE7))

    // Room floor finishes (4 pastel bays matching the reference photo!)
    val musDim = selectedZone != OfficeZone.SEMUA && selectedZone != OfficeZone.MUSIK
    val gamDim = selectedZone != OfficeZone.SEMUA && selectedZone != OfficeZone.GAME

    // Bay 1: STUDIO MUSIK (crisp pure white/silver floor, Y=7.8..10.45)
    drawIsoBox(cam, 0.16f, 7.80f, baseZ, 3.52f, 2.66f, 0.02f, topColor = if (musDim) Color(0xFFEAECEF) else Color(0xFFFAFBFD), drawLeft = false, drawRight = false)
    // Bay 2: STUDIO KREATIF (warm cream wood tint, Y=5.45..7.80)
    drawIsoBox(cam, 0.16f, 5.45f, baseZ, 3.52f, 2.35f, 0.02f, topColor = if (musDim) Color(0xFFEDE8E3) else Color(0xFFFDF3EA), drawLeft = false, drawRight = false)
    // Bay 3: RUANG ISTIRAHAT (soft serene mint floor, Y=2.40..5.45)
    drawIsoBox(cam, 0.16f, OfficeFloorPlan.REST_Y0, baseZ, 3.52f, OfficeFloorPlan.REST_Y1 - OfficeFloorPlan.REST_Y0, 0.02f, topColor = Color(0xFFEDFAF3), drawLeft = false, drawRight = false)
    // Bay 4: GAME & CINEMA (soft cool lavender tint, Y=0.16..2.40)
    drawIsoBox(cam, 0.16f, 0.16f, baseZ, 3.52f, 2.24f, 0.02f, topColor = if (gamDim) Color(0xFFEAE8F0) else Color(0xFFF4F0FE), drawLeft = false, drawRight = false)

    // Subtle floor AO seam along back wall
    drawIsoAoSeam(cam, 0.16f, 0.16f, baseZ + 0.022f, dx = 0.24f, dy = 10.28f, strength = 0.10f)

    // --- PASTEL BACK WALL PANELS & SIGNAGE ---
    // Bay 1: STUDIO MUSIK (Crisp white/cool wall + bookshelf + soft pink frame)
    drawIsoWallBackRight(cam, 0.14f, 7.82f, baseZ + 0.02f, dy = 2.66f, dz = 1.48f, color = Color(0xFFF4F5F7), thickness = 0.08f)
    drawIsoWallPlaque(cam, 0.24f, 9.15f, baseZ + 1.24f, width = 1.95f, height = 0.28f, text = "STUDIO MUSIK", bgColor = Color(0xFFEA580C), textColor = Color.White, isLeftWall = false, sizeFactor = 0.155f)
    drawIsoBookshelf(cam, 0.24f, 9.96f, baseZ + 0.02f, length = 0.92f, depth = 0.26f, height = 1.05f, isAlongX = true)
    // Mixing console & speaker pods (NO beds!)
    drawIsoBox(cam, 0.28f, 8.20f, baseZ + 0.34f, 0.06f, 0.95f, 0.62f, Color(0xFF1E293B), Color(0xFFF472B6), Color(0xFF0F172A))
    drawIsoDeskPod(cam, 1.35f, 8.55f, baseZ + 0.02f, w = 1.15f, d = 0.50f, screenColor = Color(0xFFFB923C))
    drawRoundDeskPod(cam, 2.55f, 9.35f, baseZ + 0.02f, radius = 0.42f, screenColor = Color(0xFFEA580C))

    // Bay 2: STUDIO KREATIF (Warm peach/apricot wall matching AVELIS WEAR in reference!)
    drawIsoWallBackRight(cam, 0.14f, 5.47f, baseZ + 0.02f, dy = 2.33f, dz = 1.48f, color = Color(0xFFF9DEC9), thickness = 0.08f)
    drawIsoWallPlaque(cam, 0.24f, 6.62f, baseZ + 1.24f, width = 1.85f, height = 0.28f, text = "KREATIF & POD", bgColor = Color(0xFFC2410C), textColor = Color(0xFFFFEDD5), isLeftWall = false, sizeFactor = 0.145f)
    // Accent wardrobe/acoustic rack + round desk cluster (NO beds!)
    drawIsoBox(cam, 0.26f, 5.82f, baseZ + 0.02f, 0.24f, 1.25f, 0.92f, Color(0xFF78350F), Color(0xFFD97706), Color(0xFFB45309))
    drawRoundDeskPod(cam, 1.72f, 6.62f, baseZ + 0.02f, radius = 0.46f, screenColor = Color(0xFFF59E0B))
    drawRoundDeskPod(cam, 2.86f, 6.45f, baseZ + 0.02f, radius = 0.40f, screenColor = Color(0xFFFB923C), withMonitors = false)

    // Bay 3: RUANG ISTIRAHAT (Soft mint-green wall matching AVELIS MINE in reference!)
    // *** THIS IS THE ONLY ROOM IN THE ENTIRE BUILDING WITH BEDS / KASUR ***
    drawIsoWallBackRight(cam, 0.14f, OfficeFloorPlan.REST_Y0 + 0.02f, baseZ + 0.02f, dy = OfficeFloorPlan.REST_Y1 - OfficeFloorPlan.REST_Y0 - 0.04f, dz = 1.48f, color = Color(0xFFD1F4E2), thickness = 0.08f)
    drawIsoWallPlaque(cam, 0.24f, 3.92f, baseZ + 1.26f, width = 2.25f, height = 0.30f, text = "RUANG ISTIRAHAT", bgColor = Color(0xFF0F766E), textColor = Color.White, isLeftWall = false, sizeFactor = 0.148f)
    // Dark teal framed ambient board on mint wall
    drawIsoBox(cam, 0.24f, 3.20f, baseZ + 0.56f, 0.05f, 1.40f, 0.52f, Color(0xFF0F766E), Color(0xFF0D9488), Color(0xFF115E59))
    drawIsoCoveLedStrip(cam, 0.24f, 2.55f, baseZ + 1.46f, dx = 0f, dy = 2.75f, color = Color(0xFF5EEAD4))

    // Draw all 10 neat cozy single beds in 2 tidy rows of 5 inside RUANG ISTIRAHAT!
    val bedBlankets = listOf(
        Color(0xFF4F46E5), Color(0xFFEC4899), Color(0xFF0EA5E9), Color(0xFF10B981), Color(0xFFF59E0B),
        Color(0xFF8B5CF6), Color(0xFFEF4444), Color(0xFF14B8A6), Color(0xFFEA580C), Color(0xFF475569),
    )
    for (slotId in 1..10) {
        val sp = OfficeFloorPlan.restRoomBedFor(slotId)
        drawRestRoomBed(
            cam = cam,
            cx = sp.x,
            cy = sp.y,
            z = baseZ + 0.02f,
            blanketColor = bedBlankets[(slotId - 1) % bedBlankets.size],
        )
    }
    // Soft night glow across Ruang Istirahat when dark
    if (cam.isNight) {
        drawCircle(Color(0xFF5EEAD4).copy(alpha = 0.16f * cam.alpha), radius = cam.unit * 2.1f, center = cam.project(1.85f, 3.92f, baseZ + 0.4f))
    }

    // Bay 4: GAME & CINEMA (Soft lavender/lilac wall matching MEDIA TYPES in reference!)
    drawIsoWallBackRight(cam, 0.14f, 0.18f, baseZ + 0.02f, dy = 2.20f, dz = 1.48f, color = Color(0xFFECE4FD), thickness = 0.08f)
    drawIsoWallPlaque(cam, 0.24f, 1.30f, baseZ + 1.24f, width = 1.85f, height = 0.28f, text = "GAME & CINEMA", bgColor = Color(0xFF6D28D9), textColor = Color.White, isLeftWall = false, sizeFactor = 0.148f)
    // Large vibrant purple display screen on wall
    drawIsoBox(cam, 0.24f, 0.56f, baseZ + 0.36f, 0.06f, 1.35f, 0.68f, Color(0xFF1E1B4B), Color(0xFF7C3AED), Color(0xFF312E81), Color(0x55C4B5FD))
    drawIsoCoveLedStrip(cam, 0.24f, 0.28f, baseZ + 1.46f, dx = 0f, dy = 2.02f, color = Color(0xFFA78BFA))
    // Crisp round gaming/media desk pods (NO beds!)
    drawRoundDeskPod(cam, 1.56f, 1.28f, baseZ + 0.02f, radius = 0.44f, screenColor = Color(0xFF8B5CF6))
    drawRoundDeskPod(cam, 2.74f, 1.28f, baseZ + 0.02f, radius = 0.42f, screenColor = Color(0xFFA78BFA))

    // Small tasteful indoor plants inside L3 corners
    drawIndoorPlant(cam, 0.56f, 10.18f, baseZ + 0.02f, scale = 0.72f)
    drawIndoorPlant(cam, 3.35f, 7.50f, baseZ + 0.02f, scale = 0.68f)
    drawIndoorPlant(cam, 3.35f, 2.60f, baseZ + 0.02f, scale = 0.66f)
    drawIndoorPlant(cam, 3.35f, 0.46f, baseZ + 0.02f, scale = 0.72f, potColor = Color(0xFFDDD6FE))

    // Subtle glass room dividers between the 4 L3 rooms
    drawIsoGlassPartition(cam, 0.22f, 7.80f, baseZ + 0.02f, dx = 3.52f, dy = 0f, dz = 0.85f, isAlongX = true)
    drawIsoGlassPartition(cam, 0.22f, 5.45f, baseZ + 0.02f, dx = 3.52f, dy = 0f, dz = 0.85f, isAlongX = true)
    drawIsoGlassPartition(cam, 0.22f, OfficeFloorPlan.REST_Y0, baseZ + 0.02f, dx = 3.52f, dy = 0f, dz = 0.85f, isAlongX = true)

    // Render all L3 characters (including ALL sleeping characters tucked inside Ruang Istirahat!)
    chars.forEach(renderChar)

    // Crisp transparent glass safety railing along the entire front edge of L3 (X = 3.8)
    drawIsoGlassPartition(cam, OfficeFloorPlan.L3_X1 - 0.04f, 0.16f, baseZ + 0.02f, dx = 0f, dy = OfficeFloorPlan.BASE_D - 0.30f, dz = 0.56f, isAlongX = false, tint = Color(0x36BAE6FD))
    drawIsoGlassPartition(cam, 0.22f, OfficeFloorPlan.BASE_D - 0.04f, baseZ + 0.02f, dx = OfficeFloorPlan.L3_X1 - 0.26f, dy = 0f, dz = 0.56f, isAlongX = true, tint = Color(0x36BAE6FD))
    drawIsoGlassPartition(cam, 0.22f, 0.04f, baseZ + 0.02f, dx = OfficeFloorPlan.L3_X1 - 0.26f, dy = 0f, dz = 0.56f, isAlongX = true, tint = Color(0x36BAE6FD))

    // Signature rooftop white parapet crown lined with lush green boxwood planters & small trees (matches reference!)
    val roofZ = baseZ + OfficeFloorPlan.WALL_H
    drawIsoBeveledSlab(cam, -0.06f, -0.06f, roofZ, 0.58f, OfficeFloorPlan.BASE_D + 0.12f, 0.18f, Color(0xFFFFFFFF), Color(0xFFE2E0DA), Color(0xFFCBC8BF), drawOverhangAo = false)
    drawIsoBeveledSlab(cam, -0.06f, -0.06f, roofZ, OfficeFloorPlan.L3_X1 + 0.10f, 0.52f, 0.18f, Color(0xFFFFFFFF), Color(0xFFE2E0DA), Color(0xFFCBC8BF), drawOverhangAo = false)
    drawRealisticHedgeRow(cam, 0.06f, 0.12f, roofZ + 0.16f, 0.34f, OfficeFloorPlan.BASE_D - 0.24f, 0.22f)
    drawRealisticHedgeRow(cam, 0.32f, 0.06f, roofZ + 0.16f, OfficeFloorPlan.L3_X1 - 0.42f, 0.34f, 0.22f)

    // Row of small crisp manicured rooftop trees along top edge just like the reference photo!
    val roofTreeYs = listOf(1.1f, 3.0f, 5.1f, 7.2f, 9.3f)
    roofTreeYs.forEachIndexed { i, ry ->
        drawRealisticTree(cam, 0.22f, ry, roofZ + 0.18f, scale = if (i % 2 == 0) 0.54f else 0.46f, variant = i % 3, timeSec = timeSec)
    }
    drawRealisticTree(cam, 1.85f, 0.22f, roofZ + 0.18f, scale = 0.48f, variant = 1, timeSec = timeSec)
    drawRealisticTree(cam, 3.25f, 0.22f, roofZ + 0.18f, scale = 0.44f, variant = 2, timeSec = timeSec)
}

/**
 * FLOOR 2 — Middle Terrace (X = 3.8 .. 7.6, Y = 0.0 .. 10.6, Z = 1.65f)
 * Completely uncovered & open to the sky!
 *   1. Left (Y=6.9..10.4):  DEEP NAVY  — COMMAND CENTER (iconic white bold text + telemetry screens!)
 *   2. Center (Y=4.6..6.9): Warm Cream — MUSENG HQ Atrium + Glass Elevator Shaft + Glass Staircase
 *   3. Mid-R (Y=2.0..4.6):  Ice Blue   — RUANG KERJA
 *   4. Right (Y=0.0..2.0):  Mint Green — SERVER LAB
 */
fun DrawScope.drawFloor2(
    cam: IsoCamera,
    selectedZone: OfficeZone,
    timeSec: Float,
    chars: List<SimCharacter>,
    renderChar: (SimCharacter) -> Unit,
) {
    val z = OfficeFloorPlan.L2_Z
    val baseZ = z + 0.16f

    // Solid stepped floor deck spanning X=3.8..7.6, Y=0..10.6
    drawIsoBeveledSlab(
        cam = cam,
        x = OfficeFloorPlan.L2_X0, y = 0f, z = z,
        dx = OfficeFloorPlan.L2_X1 - OfficeFloorPlan.L2_X0, dy = OfficeFloorPlan.BASE_D, dz = 0.16f,
        topColor = Color(0xFFFAF9F7),
        leftColor = Color(0xFFE5E2DA),
        rightColor = Color(0xFFD0CCC2),
        drawOverhangAo = false,
    )

    // Floor interior surface zones
    val cmdDim = selectedZone != OfficeZone.SEMUA && selectedZone != OfficeZone.COMMAND
    val workDim = selectedZone != OfficeZone.SEMUA && selectedZone != OfficeZone.KERJA
    val srvDim = selectedZone != OfficeZone.SEMUA && selectedZone != OfficeZone.SERVER

    drawIsoBox(cam, 3.88f, 6.90f, baseZ, 3.60f, 3.56f, 0.02f, topColor = if (cmdDim) Color(0xFFEAECEF) else Color(0xFFEFF4FF), drawLeft = false, drawRight = false)
    drawIsoBox(cam, 3.88f, 4.60f, baseZ, 3.60f, 2.30f, 0.02f, topColor = Color(0xFFFAF7F2), drawLeft = false, drawRight = false)
    drawIsoBox(cam, 3.88f, 2.00f, baseZ, 3.60f, 2.60f, 0.02f, topColor = if (workDim) Color(0xFFEAECEF) else Color(0xFFEEF4FF), drawLeft = false, drawRight = false)
    drawIsoBox(cam, 3.88f, 0.16f, baseZ, 3.60f, 1.84f, 0.02f, topColor = if (srvDim) Color(0xFFEAECEF) else Color(0xFFECFAF2), drawLeft = false, drawRight = false)

    // Vertical riser back wall connecting cleanly from L2 floor UP to L3 slab (X = 3.80)
    drawIsoWallBackRight(cam, OfficeFloorPlan.L2_X0, 0f, baseZ, dy = OfficeFloorPlan.BASE_D, dz = OfficeFloorPlan.L3_Z - baseZ + 0.02f, color = Color(0xFFF3F0EB), thickness = 0.10f)
    drawIsoAoSeam(cam, 3.92f, 0.16f, baseZ + 0.022f, dx = 0.24f, dy = 10.28f, strength = 0.10f)

    // --- BAY 1: COMMAND CENTER (Iconic bold deep navy wall just like reference photo!) ---
    drawIsoWallBackRight(cam, 3.88f, 6.92f, baseZ + 0.02f, dy = 3.54f, dz = 1.48f, color = Color(0xFF1E2274), thickness = 0.10f)
    drawIsoWallBannerText(
        cam = cam,
        x = 4.02f, y = 8.68f, z = baseZ + 1.18f,
        text = "COMMAND CENTER",
        textColor = Color.White,
        isLeftWall = false,
        sizeFactor = 0.185f,
    )
    drawIsoCoveLedStrip(cam, 3.98f, 7.05f, baseZ + 1.48f, dx = 0f, dy = 3.30f, color = Color(0xFF60A5FA))
    // Live animated telemetry display panels inside dark navy command wall
    for (mi in 0..2) {
        val my = 7.25f + mi * 1.02f
        val barCol = when (mi) {
            0 -> Color(0xFF38BDF8)
            1 -> Color(0xFF818CF8)
            else -> Color(0xFF34D399)
        }
        drawIsoBox(cam, 3.96f, my, baseZ + 0.34f, 0.05f, 0.84f, 0.56f, Color(0xFF0F172A), Color(0xFF172554), Color(0xFF1E293B), Color(0x4493C5FD))
        for (bi in 0..3) {
            val amp = 0.12f + 0.30f * (0.5f + 0.5f * sin((timeSec * (1.8f + bi * 0.4f) + mi * 2.1f).toDouble()).toFloat())
            drawIsoBox(cam, 4.01f, my + 0.10f + bi * 0.17f, baseZ + 0.38f, 0.025f, 0.09f, amp, barCol, barCol, barCol)
        }
    }
    // 2×2 white round desk pods with glowing cyan/indigo monitors (NO beds!)
    drawRoundDeskPod(cam, 5.15f, 9.55f, baseZ + 0.02f, radius = 0.44f, screenColor = Color(0xFF38BDF8))
    drawRoundDeskPod(cam, 6.42f, 9.35f, baseZ + 0.02f, radius = 0.42f, screenColor = Color(0xFF818CF8))
    drawRoundDeskPod(cam, 5.25f, 7.82f, baseZ + 0.02f, radius = 0.44f, screenColor = Color(0xFF60A5FA))
    drawRoundDeskPod(cam, 6.55f, 7.75f, baseZ + 0.02f, radius = 0.40f, screenColor = Color(0xFF34D399))

    // --- BAY 2: ATRIUM / MUSENG HQ (Warm cream wall + coral lettering + magenta screen!) ---
    drawIsoWallBackRight(cam, 3.88f, 4.62f, baseZ + 0.02f, dy = 2.28f, dz = 1.48f, color = Color(0xFFF6EFE6), thickness = 0.10f)
    drawIsoWallBannerText(
        cam = cam,
        x = 4.02f, y = 5.76f, z = baseZ + 1.18f,
        text = "MUSENG HQ",
        textColor = Color(0xFFE11D48),
        isLeftWall = false,
        sizeFactor = 0.175f,
    )
    // Sleek dark rose accent display matching reference photo's middle wall panel
    drawIsoBox(cam, 3.96f, 5.25f, baseZ + 0.36f, 0.05f, 0.96f, 0.54f, Color(0xFF1F2937), Color(0xFFDB2777), Color(0xFF111827))
    // Glass atrium staircase ascending from L2 up to L3 beside the elevator!
    drawIsoStaircase(
        cam = cam,
        x = 3.84f,
        y = 3.98f,
        zBottom = baseZ,
        zTop = OfficeFloorPlan.L3_Z + 0.16f,
        width = 0.58f,
        length = 1.56f,
        steps = 6,
        alongX = true,
        reverse = true,
    )

    // --- BAY 3: RUANG KERJA (Soft periwinkle/ice-blue wall matching SIP CORP in reference!) ---
    drawIsoWallBackRight(cam, 3.88f, 2.02f, baseZ + 0.02f, dy = 2.58f, dz = 1.48f, color = Color(0xFFDDE7FF), thickness = 0.10f)
    drawIsoWallBannerText(
        cam = cam,
        x = 4.02f, y = 3.25f, z = baseZ + 1.18f,
        text = "RUANG KERJA",
        textColor = Color(0xFF2563EB),
        isLeftWall = false,
        sizeFactor = 0.165f,
    )
    drawIsoBookshelf(cam, 3.98f, 2.15f, baseZ + 0.02f, length = 0.85f, depth = 0.24f, height = 1.05f, isAlongX = false)
    drawRoundDeskPod(cam, 5.75f, 3.30f, baseZ + 0.02f, radius = 0.44f, screenColor = Color(0xFF14B8A6))
    drawRoundDeskPod(cam, 6.72f, 2.75f, baseZ + 0.02f, radius = 0.40f, screenColor = Color(0xFF0EA5E9))

    // --- BAY 4: SERVER LAB (Soft mint-green wall matching IN in reference!) ---
    drawIsoWallBackRight(cam, 3.88f, 0.18f, baseZ + 0.02f, dy = 1.82f, dz = 1.48f, color = Color(0xFFD5F3E4), thickness = 0.10f)
    drawIsoWallBannerText(
        cam = cam,
        x = 4.02f, y = 1.08f, z = baseZ + 1.18f,
        text = "SERVER LAB",
        textColor = Color(0xFF0F766E),
        isLeftWall = false,
        sizeFactor = 0.155f,
    )
    drawIsoBox(cam, 3.96f, 0.56f, baseZ + 0.42f, 0.05f, 1.04f, 0.52f, Color(0xFF0F172A), Color(0xFF10B981), Color(0xFF1E293B))
    drawIsoDeskPod(cam, 5.05f, 0.65f, baseZ + 0.02f, w = 1.05f, d = 0.48f, screenColor = Color(0xFF10B981))
    drawRoundDeskPod(cam, 6.45f, 1.12f, baseZ + 0.02f, radius = 0.38f, screenColor = Color(0xFF38BDF8))

    if (cam.isNight) {
        drawCircle(Color(0xFF60A5FA).copy(alpha = 0.20f * cam.alpha), radius = cam.unit * 2.4f, center = cam.project(5.7f, 8.6f, baseZ + 0.35f))
        drawCircle(Color(0xFF2DD4BF).copy(alpha = 0.16f * cam.alpha), radius = cam.unit * 2.0f, center = cam.project(5.7f, 3.2f, baseZ + 0.35f))
    }

    // Subtle glass room dividers & plants
    drawIsoGlassPartition(cam, 3.95f, 6.90f, baseZ + 0.02f, dx = 3.55f, dy = 0f, dz = 0.85f, isAlongX = true)
    drawIsoGlassPartition(cam, 3.95f, 4.60f, baseZ + 0.02f, dx = 3.55f, dy = 0f, dz = 0.85f, isAlongX = true)
    drawIsoGlassPartition(cam, 3.95f, 2.00f, baseZ + 0.02f, dx = 3.55f, dy = 0f, dz = 0.85f, isAlongX = true)
    drawIndoorPlant(cam, 7.15f, 10.12f, baseZ + 0.02f, scale = 0.72f)
    drawIndoorPlant(cam, 7.15f, 4.25f, baseZ + 0.02f, scale = 0.68f)
    drawIndoorPlant(cam, 7.15f, 0.45f, baseZ + 0.02f, scale = 0.72f, potColor = Color(0xFFCBD5E1))

    chars.forEach(renderChar)

    // Crisp transparent front glass safety railing along X = 7.6
    drawIsoGlassPartition(cam, OfficeFloorPlan.L2_X1 - 0.04f, 0.16f, baseZ + 0.02f, dx = 0f, dy = OfficeFloorPlan.BASE_D - 0.30f, dz = 0.54f, isAlongX = false, tint = Color(0x36BAE6FD))
    drawIsoGlassPartition(cam, 3.88f, OfficeFloorPlan.BASE_D - 0.04f, baseZ + 0.02f, dx = 3.68f, dy = 0f, dz = 0.54f, isAlongX = true, tint = Color(0x36BAE6FD))
    drawIsoGlassPartition(cam, 3.88f, 0.04f, baseZ + 0.02f, dx = 3.68f, dy = 0f, dz = 0.54f, isAlongX = true, tint = Color(0x36BAE6FD))
}

/**
 * FLOOR 1 — Front Ground Terrace (X = 7.6 .. 11.4, Y = 0.0 .. 10.6, Z = 0.00f)
 * 100% OPEN & CLEARLY VISIBLE at the front of the campus!
 *   1. Left (Y=6.8..10.4):   Warm Peach  — KAFE LOUNGE (espresso bar + round cafe pods, NO beds)
 *   2. Center (Y=3.8..6.8):  Honey Oak   — LOBBY UTAMA (conference table + glass box + wide white front stairs!)
 *   3. Right (Y=0.0..3.8):   Stone/Teak  — SYSTEMS black server racks + crisp turquoise swimming pool (NO beds!)
 */
fun DrawScope.drawFloor1(
    cam: IsoCamera,
    selectedZone: OfficeZone,
    timeSec: Float,
    weather: WeatherMode,
    chars: List<SimCharacter>,
    renderChar: (SimCharacter) -> Unit,
) {
    val z = OfficeFloorPlan.L1_Z
    val baseZ = z + 0.16f
    val isRain = weather == WeatherMode.HUJAN || weather == WeatherMode.BADAI

    // Ground floor slab sitting cleanly on the white campus plinth
    drawIsoBeveledSlab(
        cam = cam,
        x = OfficeFloorPlan.L1_X0, y = 0f, z = z,
        dx = OfficeFloorPlan.L1_X1 - OfficeFloorPlan.L1_X0, dy = OfficeFloorPlan.BASE_D, dz = 0.16f,
        topColor = Color(0xFFFAF9F6),
        leftColor = Color(0xFFE2DFD8),
        rightColor = Color(0xFFCBC8BE),
        drawOverhangAo = false,
    )

    // Interior floor zones
    val cafeDim = selectedZone != OfficeZone.SEMUA && selectedZone != OfficeZone.KAFE
    val lobbyDim = selectedZone != OfficeZone.SEMUA && selectedZone != OfficeZone.LOBBY
    drawIsoBox(cam, 7.68f, 6.80f, baseZ, 3.60f, 3.66f, 0.02f, topColor = if (cafeDim) Color(0xFFECEAE6) else Color(0xFFF9EFE4), drawLeft = false, drawRight = false)
    drawIsoBox(cam, 7.68f, 3.80f, baseZ, 3.60f, 3.00f, 0.02f, topColor = if (lobbyDim) Color(0xFFECEAE6) else Color(0xFFF6EDE0), drawLeft = false, drawRight = false)
    drawIsoBox(cam, 7.68f, 0.16f, baseZ, 3.60f, 3.64f, 0.02f, topColor = Color(0xFFF5F3EE), drawLeft = false, drawRight = false)

    // Vertical riser wall connecting cleanly from L1 floor UP to L2 slab (X = 7.60)
    drawIsoWallBackRight(cam, OfficeFloorPlan.L1_X0, 0f, baseZ, dy = OfficeFloorPlan.BASE_D, dz = OfficeFloorPlan.L2_Z - baseZ + 0.02f, color = Color(0xFFF3EFE8), thickness = 0.10f)
    drawIsoAoSeam(cam, 7.72f, 0.16f, baseZ + 0.022f, dx = 0.24f, dy = 10.28f, strength = 0.10f)

    // --- BAY 1: KAFE LOUNGE (Warm peach back wall matching SINYAL in reference photo!) ---
    drawIsoWallBackRight(cam, 7.68f, 6.82f, baseZ + 0.02f, dy = 3.64f, dz = 1.48f, color = Color(0xFFF9DBC4), thickness = 0.10f)
    drawIsoWallBannerText(
        cam = cam,
        x = 7.82f, y = 8.65f, z = baseZ + 1.18f,
        text = "KAFE LOUNGE",
        textColor = Color(0xFFC2410C),
        isLeftWall = false,
        sizeFactor = 0.175f,
    )
    // Sleek espresso bar counter against wall + coffee machine
    drawIsoBox(cam, 7.82f, 7.45f, baseZ + 0.02f, 0.48f, 1.85f, 0.46f, Color(0xFF92400E), Color(0xFF78350F), Color(0xFF5C280B))
    drawIsoBox(cam, 7.80f, 7.42f, baseZ + 0.48f, 0.52f, 1.90f, 0.05f, Color(0xFFFAF5F0), Color(0xFFE5E2DC), Color(0xFFD6D3CD))
    drawIsoBox(cam, 7.90f, 7.85f, baseZ + 0.53f, 0.28f, 0.36f, 0.24f, Color(0xFF334155), Color(0xFF1E293B), Color(0xFF0F172A))
    // 4 crisp round white cafe/work tables matching reference lower-left room! (NO beds!)
    drawRoundDeskPod(cam, 9.05f, 9.45f, baseZ + 0.02f, radius = 0.40f, screenColor = Color(0xFFD97706), withMonitors = false)
    drawRoundDeskPod(cam, 10.22f, 9.35f, baseZ + 0.02f, radius = 0.40f, screenColor = Color(0xFFF59E0B), withMonitors = true)
    drawRoundDeskPod(cam, 9.15f, 7.85f, baseZ + 0.02f, radius = 0.40f, screenColor = Color(0xFFB45309), withMonitors = true)
    drawRoundDeskPod(cam, 10.32f, 7.75f, baseZ + 0.02f, radius = 0.40f, screenColor = Color(0xFFD97706), withMonitors = false)

    // --- BAY 2: LOBBY UTAMA (Warm honey-oak wood slats matching CAPITAL in reference photo!) ---
    drawIsoWallBackRight(cam, 7.68f, 3.82f, baseZ + 0.02f, dy = 2.98f, dz = 1.48f, color = Color(0xFFF1D4AE), thickness = 0.10f)
    drawIsoAcousticSlats(cam, 7.78f, 3.96f, baseZ + 0.06f, length = 2.68f, height = 1.38f, isLeftWall = false, slatColor = Color(0xFFC9975E), spacing = 0.18f)
    drawIsoWallPlaque(cam, 7.82f, 5.32f, baseZ + 1.22f, width = 2.05f, height = 0.28f, text = "LOBBY UTAMA", bgColor = Color(0xFF78350F), textColor = Color(0xFFFEF3C7), isLeftWall = false, sizeFactor = 0.155f)

    // Signature glass-enclosed conference room with long sleek white table & 6 dark chairs!
    drawIsoAreaRug(cam, 8.62f, 4.18f, baseZ + 0.02f, dx = 1.95f, dy = 2.15f, color = Color(0xFFEFE6D9), borderColor = Color(0xFFD2B48C))
    drawIsoBox(cam, 9.05f, 4.55f, baseZ + 0.02f, 1.05f, 1.45f, 0.36f, Color(0xFFFFFFFF), Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0x200F172A))
    for (ci in 0..2) {
        drawIsoBox(cam, 8.70f, 4.70f + ci * 0.45f, baseZ + 0.02f, 0.24f, 0.26f, 0.24f, Color(0xFF1E293B))
        drawIsoBox(cam, 10.22f, 4.70f + ci * 0.45f, baseZ + 0.02f, 0.24f, 0.26f, 0.24f, Color(0xFF1E293B))
    }
    // Compact front reception counter tucked just beside the main entrance door
    drawIsoBox(cam, 10.82f, 6.08f, baseZ + 0.02f, 0.38f, 0.56f, 0.42f, Color(0xFFFFFFFF), Color(0xFFF9A8D4), Color(0xFFEC4899))

    // --- BAY 3: KOLAM & SYSTEMS PATIO (Black server rack bank + desk + turquoise pool, NO beds!) ---
    drawIsoWallBackRight(cam, 7.68f, 0.18f, baseZ + 0.02f, dy = 3.62f, dz = 1.48f, color = Color(0xFFECEAE6), thickness = 0.10f)
    drawIsoWallPlaque(cam, 7.82f, 2.02f, baseZ + 1.22f, width = 2.15f, height = 0.28f, text = "KOLAM & SYSTEMS", bgColor = Color(0xFF0369A1), textColor = Color(0xFFE0F2FE), isLeftWall = false, sizeFactor = 0.145f)

    // Iconic sleek row of 4 glowing black server racks against the back wall (matches reference right side!)
    for (ri in 0..2) {
        drawWallServerRack(cam, 7.82f, 2.08f + ri * 0.56f, baseZ + 0.02f, blinkTick = timeSec, seed = ri)
    }
    // Crisp white round desk cluster beside server racks
    drawRoundDeskPod(cam, 9.75f, 2.95f, baseZ + 0.02f, radius = 0.40f, screenColor = Color(0xFF06B6D4))

    // Shimmering turquoise resort swimming pool nestled cleanly in the sunlit right corner
    drawIsoBox(cam, 8.38f, 0.40f, baseZ + 0.02f, 2.65f, 1.56f, 0.08f, Color(0xFFF8FAFC), Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0x180F172A))
    val p0 = cam.project(8.52f, 0.54f, baseZ + 0.088f)
    val p1 = cam.project(10.89f, 0.54f, baseZ + 0.088f)
    val p2 = cam.project(10.89f, 1.82f, baseZ + 0.088f)
    val p3 = cam.project(8.52f, 1.82f, baseZ + 0.088f)
    val wTop = if (cam.isNight) Color(0xFF0EA5E9) else Color(0xFF22D3EE)
    val wBot = if (cam.isNight) Color(0xFF0369A1) else Color(0xFF0891B2)
    drawPath(
        path = Path().apply { moveTo(p0.x, p0.y); lineTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); close() },
        brush = Brush.linearGradient(listOf(wTop.copy(alpha = 0.90f * cam.alpha), wBot.copy(alpha = 0.94f * cam.alpha)), start = p0, end = p2),
    )
    // Water caustics + animated rain rings
    for (i in 0..3) {
        val rx = 8.75f + i * 0.56f + sin((timeSec * 1.4f + i).toDouble()).toFloat() * 0.08f
        drawLine(
            Color.White.copy(alpha = (if (cam.isNight) 0.40f else 0.62f) * cam.alpha),
            cam.project(rx, 0.72f, baseZ + 0.094f),
            cam.project(rx + 0.14f, 1.62f, baseZ + 0.094f),
            strokeWidth = 1.5f, cap = StrokeCap.Round,
        )
    }
    if (isRain) {
        for (ri in 0..3) {
            val prog = (timeSec * 1.5f + ri * 0.34f) % 1.0f
            val rc = cam.project(8.85f + ri * 0.54f, 0.90f + (ri % 2) * 0.52f, baseZ + 0.096f)
            val rr = (0.06f + prog * 0.24f) * cam.unit
            drawOval(Color.White.copy(alpha = (1f - prog) * 0.6f * cam.alpha), Offset(rc.x - rr, rc.y - rr * 0.45f), Size(rr * 2f, rr * 0.9f), style = Stroke(1.1f))
        }
    }
    if (cam.isNight) {
        drawCircle(Color(0xFF38BDF8).copy(alpha = 0.26f * cam.alpha), radius = cam.unit * 1.85f, center = cam.project(9.7f, 1.18f, baseZ + 0.12f))
    }

    // Small tasteful indoor plants (zero clutter!)
    drawIndoorPlant(cam, 10.95f, 10.08f, baseZ + 0.02f, scale = 0.74f)
    drawIndoorPlant(cam, 10.95f, 7.05f, baseZ + 0.02f, scale = 0.70f)
    drawIndoorPlant(cam, 10.95f, 3.60f, baseZ + 0.02f, scale = 0.70f)
    drawIndoorPlant(cam, 8.05f, 0.46f, baseZ + 0.02f, scale = 0.68f, potColor = Color(0xFFD6D3D1))

    // Connecting glass staircase L1 -> L2 alongside elevator bay
    drawIsoStaircase(
        cam = cam,
        x = 7.64f,
        y = 3.74f,
        zBottom = baseZ,
        zTop = OfficeFloorPlan.L2_Z + 0.16f,
        width = 0.54f,
        length = 1.48f,
        steps = 6,
        alongX = true,
        reverse = true,
    )

    if (cam.isNight) {
        drawCircle(Color(0xFFFFD8A8).copy(alpha = 0.20f * cam.alpha), radius = cam.unit * 2.4f, center = cam.project(9.5f, 8.6f, baseZ + 0.35f))
        drawCircle(Color(0xFFFDE68A).copy(alpha = 0.16f * cam.alpha), radius = cam.unit * 2.2f, center = cam.project(9.5f, 5.2f, baseZ + 0.35f))
    }

    // Glass dividers enclosing the conference room and separating zones
    drawIsoGlassPartition(cam, 7.75f, 6.80f, baseZ + 0.02f, dx = 3.55f, dy = 0f, dz = 0.85f, isAlongX = true)
    drawIsoGlassPartition(cam, 7.75f, 3.80f, baseZ + 0.02f, dx = 3.55f, dy = 0f, dz = 0.85f, isAlongX = true)

    chars.forEach(renderChar)

    // Front glass perimeter safety fence leaving an open doorway aligned with the wide white front stairs!
    drawIsoGlassPartition(cam, OfficeFloorPlan.L1_X1 - 0.04f, 6.45f, baseZ + 0.02f, dx = 0f, dy = 4.02f, dz = 0.54f, isAlongX = false, tint = Color(0x36BAE6FD))
    drawIsoGlassPartition(cam, OfficeFloorPlan.L1_X1 - 0.04f, 0.16f, baseZ + 0.02f, dx = 0f, dy = 4.20f, dz = 0.54f, isAlongX = false, tint = Color(0x36BAE6FD))
    drawIsoGlassPartition(cam, 7.68f, OfficeFloorPlan.BASE_D - 0.04f, baseZ + 0.02f, dx = 3.68f, dy = 0f, dz = 0.54f, isAlongX = true, tint = Color(0x36BAE6FD))
    drawIsoGlassPartition(cam, 7.68f, 0.04f, baseZ + 0.02f, dx = 3.68f, dy = 0f, dz = 0.54f, isAlongX = true, tint = Color(0x36BAE6FD))
}

/**
 * Signature crystal-clear vertical Glass Elevator Shaft anchored right at the center-seam of L2/L3,
 * mirroring the iconic centerpiece elevator in the reference photo!
 */
fun DrawScope.drawGlassElevatorShaft(
    cam: IsoCamera,
    timeSec: Float,
    maxFloorZ: Float,
) {
    val ex = 6.70f
    val ey = 4.66f
    val ew = 0.86f
    val ed = 0.86f
    val shaftTop = (maxFloorZ + 1.85f).coerceAtLeast(2.60f)

    val c00b = cam.project(ex, ey, OfficeFloorPlan.L2_Z + 0.16f)
    val c10b = cam.project(ex + ew, ey, OfficeFloorPlan.L2_Z + 0.16f)
    val c11b = cam.project(ex + ew, ey + ed, OfficeFloorPlan.L2_Z + 0.16f)
    val c01b = cam.project(ex, ey + ed, OfficeFloorPlan.L2_Z + 0.16f)

    val c00t = cam.project(ex, ey, shaftTop)
    val c10t = cam.project(ex + ew, ey, shaftTop)
    val c11t = cam.project(ex + ew, ey + ed, shaftTop)
    val c01t = cam.project(ex, ey + ed, shaftTop)

    // Back tinted structural glass
    drawIsoQuad(c00b, c10b, c10t, c00t, Color(0x2894A3B8).copy(alpha = 0.24f * cam.alpha))
    drawIsoQuad(c00b, c01b, c01t, c00t, Color(0x2494A3B8).copy(alpha = 0.22f * cam.alpha))

    // Brushed steel vertical guide rails
    val railCol = Color(0xFF475569).copy(alpha = 0.55f * cam.alpha)
    drawLine(railCol, cam.project(ex + 0.18f, ey + 0.08f, OfficeFloorPlan.L2_Z + 0.16f), cam.project(ex + 0.18f, ey + 0.08f, shaftTop), strokeWidth = 1.4f)
    drawLine(railCol, cam.project(ex + ew - 0.18f, ey + 0.08f, OfficeFloorPlan.L2_Z + 0.16f), cam.project(ex + ew - 0.18f, ey + 0.08f, shaftTop), strokeWidth = 1.4f)

    // Animated elevator cabin gliding smoothly up & down
    val cycle = (sin(timeSec * 0.55) * 0.5 + 0.5).toFloat()
    val minZ = OfficeFloorPlan.L2_Z + 0.20f
    val maxCabinZ = (maxFloorZ + 0.55f).coerceAtLeast(minZ + 0.35f)
    val cabinZ = minZ + cycle * (maxCabinZ - minZ)
    drawIsoBox(
        cam = cam,
        x = ex + 0.10f, y = ey + 0.10f, z = cabinZ,
        dx = ew - 0.20f, dy = ed - 0.20f, dz = 0.86f,
        topColor = if (cam.isNight) Color(0xFFFEF08A) else Color(0xFFE0E7FF),
        leftColor = if (cam.isNight) Color(0xFFFDE047) else Color(0xFFC7D2FE),
        rightColor = if (cam.isNight) Color(0xFFEAB308) else Color(0xFFA5B4FC),
        strokeColor = Color(0xFF4F46E5),
    )

    // Front transparent glass panes + crisp steel corner mullions
    drawIsoQuad(c01b, c11b, c11t, c01t, Color(0x22E0F2FE).copy(alpha = 0.26f * cam.alpha), Color(0xFF64748B).copy(alpha = 0.65f * cam.alpha), 1.1f)
    drawIsoQuad(c11b, c10b, c10t, c11t, Color(0x1ACBE5F7).copy(alpha = 0.24f * cam.alpha), Color(0xFF64748B).copy(alpha = 0.65f * cam.alpha), 1.1f)
    val frameCol = Color(0xFF475569).copy(alpha = 0.78f * cam.alpha)
    drawLine(frameCol, c00b, c00t, strokeWidth = 1.6f)
    drawLine(frameCol, c10b, c10t, strokeWidth = 1.6f)
    drawLine(frameCol, c11b, c11t, strokeWidth = 1.85f)
    drawLine(frameCol, c01b, c01t, strokeWidth = 1.6f)

    // Clean flat glass cap + glowing beacon at night
    drawIsoBeveledSlab(cam, ex - 0.04f, ey - 0.04f, shaftTop, ew + 0.08f, ed + 0.08f, 0.16f, Color(0xFFF8FAFC), Color(0xFFD6DAE2), Color(0xFFBCC2CD), drawOverhangAo = false)
    val beaconCol = if (cam.isNight) {
        val pulse = (sin(timeSec * 2.8) * 0.5 + 0.5).toFloat()
        Color(0xFFF43F5E).copy(alpha = (0.45f + pulse * 0.55f) * cam.alpha)
    } else Color(0xFF94A3B8).copy(alpha = 0.65f * cam.alpha)
    drawCircle(beaconCol, radius = (cam.unit * 0.055f).coerceAtLeast(1.8f), center = cam.project(ex + ew * 0.5f, ey + ed * 0.5f, shaftTop + 0.18f))
}
