package com.example.ui.office

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.example.data.OfficeZone
import com.example.data.WeatherMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class ZoneBounds(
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
    val alongY: Boolean,
)

data class SimCharacter(
    val slotId: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val walkPhase: Float,
    val isWalking: Boolean,
    val isSleeping: Boolean,
    val isSwimming: Boolean = false,
    val isBilliard: Boolean = false,
    val isCoffee: Boolean = false,
    val isTalking: Boolean = false,
    val isToiletPose: Boolean = false,
    val isWashingHands: Boolean = false,
    val facingDx: Float = 0f,
    val facingDy: Float = 1f,
    val walkBlend: Float = if (isWalking) 1f else 0f,
    val billiardSlotIndex: Int = 0,
    val sleepAlongY: Boolean = true,
    val sleepNeedsMattress: Boolean = false,
)

object OfficeFloorPlan {
    // Expansive 3x-scale, spacious, completely roofless 2-floor campus with wide corridors between rooms!
    const val BASE_W = 21.6f
    const val BASE_D = 25.6f
    const val WORLD_X_MIN = -5.6f
    const val WORLD_X_MAX = BASE_W + 8.6f // right at the outer edge of the road + boulevard strip
    const val WORLD_Y_MIN = -3.8f
    const val WORLD_Y_MAX = BASE_D + 3.8f
    const val SLAB_H = 0.18f
    const val L1_Z = 0.0f
    const val L2_Z = 2.65f
    const val WALL_H = 1.58f

    // Key interactive anchor spots inside spacious rooms
    const val BILLIARD_CENTER_X = 4.55f
    const val BILLIARD_CENTER_Y = 15.70f
    const val BILLIARD_TABLE_W = 2.60f
    const val BILLIARD_TABLE_D = 1.48f

    // Strict billiard keep-out footprint so characters NEVER walk on top of the billiard table!
    const val BILLIARD_EXCL_X_MIN = BILLIARD_CENTER_X - BILLIARD_TABLE_W * 0.5f - 0.36f
    const val BILLIARD_EXCL_X_MAX = BILLIARD_CENTER_X + BILLIARD_TABLE_W * 0.5f + 0.36f
    const val BILLIARD_EXCL_Y_MIN = BILLIARD_CENTER_Y - BILLIARD_TABLE_D * 0.5f - 0.36f
    const val BILLIARD_EXCL_Y_MAX = BILLIARD_CENTER_Y + BILLIARD_TABLE_D * 0.5f + 0.36f

    const val COFFEE_BAR_X = 18.25f
    const val COFFEE_BAR_Y = 23.00f
    const val POOL_CENTER_X = 18.50f
    const val POOL_CENTER_Y = 3.72f

    // Dedicated single beds placed STRICTLY inside RUANG ISTIRAHAT (Floor 2 mint room, Y = 6.1..11.7)
    val restRoomBedCoords: List<Pair<Float, Float>> = listOf(
        // Row 1 (5 spaciously spaced single beds)
        1.25f to 6.75f,
        2.45f to 6.75f,
        3.65f to 6.75f,
        4.85f to 6.75f,
        6.05f to 6.75f,
        // Row 2 (5 spaciously spaced single beds with wide 1.56u center walkway)
        1.25f to 9.45f,
        2.45f to 9.45f,
        3.65f to 9.45f,
        4.85f to 9.45f,
        6.05f to 9.45f,
    )

    fun boundsFor(zone: OfficeZone): ZoneBounds = when (zone) {
        // Floor 2 (Back elevated deep wing X=0..9.6, rooms X=0.2..7.4, wide skywalk X=7.4..9.5)
        OfficeZone.MUSIK -> ZoneBounds(1.4f, 6.8f, 22.0f, 24.6f, L2_Z + SLAB_H)
        // Spacious lounge aisle cleanly west of billiard table keep-out
        OfficeZone.CHILL -> ZoneBounds(1.75f, 2.75f, 13.70f, 17.65f, L2_Z + SLAB_H)
        OfficeZone.GAME -> ZoneBounds(1.5f, 6.8f, 1.8f, 4.2f, L2_Z + SLAB_H)
        // Floor 1 (Back Band X=9.85..14.4, Central Atrium Boulevard X=14.5..16.3, Front Band X=16.3..21.4)
        OfficeZone.COMMAND -> ZoneBounds(11.6f, 13.9f, 18.6f, 24.4f, L1_Z + SLAB_H)
        OfficeZone.KERJA -> ZoneBounds(11.6f, 13.9f, 6.5f, 10.1f, L1_Z + SLAB_H)
        OfficeZone.SERVER -> ZoneBounds(11.5f, 13.9f, 1.1f, 4.2f, L1_Z + SLAB_H)
        OfficeZone.KAFE -> ZoneBounds(17.9f, 20.6f, 18.6f, 24.4f, L1_Z + SLAB_H)
        OfficeZone.LOBBY -> ZoneBounds(17.2f, 20.6f, 10.7f, 15.8f, L1_Z + SLAB_H)
        OfficeZone.TOILET -> ZoneBounds(11.55f, 14.05f, 14.25f, 15.35f, L1_Z + SLAB_H)
        // Wide dry poolside terrace deck (Y=7.0..8.5) so non-swimmers NEVER walk into the water
        OfficeZone.KOLAM -> ZoneBounds(16.7f, 20.1f, 7.05f, 8.45f, L1_Z + SLAB_H)
        OfficeZone.SEMUA -> ZoneBounds(15.0f, 18.8f, 11.2f, 15.8f, L1_Z + SLAB_H)
    }

    /**
     * Clamps any free-walking character cleanly outside the billiard table solid footprint.
     */
    fun pushOutsideBilliardTable(x: Float, y: Float): Pair<Float, Float> {
        if (x in BILLIARD_EXCL_X_MIN..BILLIARD_EXCL_X_MAX && y in BILLIARD_EXCL_Y_MIN..BILLIARD_EXCL_Y_MAX) {
            val dLeft = x - BILLIARD_EXCL_X_MIN
            val dRight = BILLIARD_EXCL_X_MAX - x
            val dTop = y - BILLIARD_EXCL_Y_MIN
            val dBot = BILLIARD_EXCL_Y_MAX - y
            return when (minOf(dLeft, dRight, dTop, dBot)) {
                dLeft -> BILLIARD_EXCL_X_MIN - 0.06f to y
                dRight -> BILLIARD_EXCL_X_MAX + 0.06f to y
                dTop -> x to BILLIARD_EXCL_Y_MIN - 0.06f
                else -> x to BILLIARD_EXCL_Y_MAX + 0.06f
            }
        }
        return x to y
    }

    /**
     * Billiard players stand cleanly OUTSIDE the short ends of the table on the rug!
     */
    fun billiardSpotFor(slotIndex: Int): Pair<Float, Float> {
        return when (slotIndex % 2) {
            // Active shooter standing cleanly past the west short rail (-X), aiming straight along +X
            0 -> (BILLIARD_CENTER_X - BILLIARD_TABLE_W * 0.5f - 0.42f) to BILLIARD_CENTER_Y
            // Opponent standing cleanly past the east short rail (+X), watching with cue resting upright
            else -> (BILLIARD_CENTER_X + BILLIARD_TABLE_W * 0.5f + 0.42f) to (BILLIARD_CENTER_Y + 0.18f)
        }
    }

    fun coffeeSpotFor(slotIndex: Int): Pair<Float, Float> {
        return (COFFEE_BAR_X - 0.20f + (slotIndex % 2) * 0.65f) to (COFFEE_BAR_Y - 1.15f + (slotIndex % 3) * 0.48f)
    }

    fun pushOutsidePoolWater(x: Float, y: Float): Pair<Float, Float> {
        val xMin = 16.45f
        val xMax = 20.55f
        val yMin = 0.65f
        val yMax = 6.80f
        if (x in xMin..xMax && y in yMin..yMax) {
            return x.coerceIn(16.7f, 20.1f) to (yMax + 0.08f)
        }
        return x to y
    }

    fun keepInSafeWalkSpace(floor: Int, x: Float, y: Float): Pair<Float, Float> =
        if (floor == 2) pushOutsideBilliardTable(x, y) else pushOutsidePoolWater(x, y)

    /**
     * Structured, orderly room patrol loops so characters walk purposefully along aisles
     * instead of wandering chaotically in random directions.
     */
    fun waypointsFor(zone: OfficeZone): List<Pair<Float, Float>> = when (zone) {
        OfficeZone.COMMAND -> listOf(
            12.2f to 19.2f,
            13.6f to 19.2f,
            13.6f to 21.8f,
            13.6f to 24.0f,
            12.2f to 24.0f,
            12.2f to 21.8f,
        )
        OfficeZone.KERJA -> listOf(
            12.1f to 6.9f,
            13.5f to 6.9f,
            13.5f to 9.6f,
            12.1f to 9.6f,
        )
        OfficeZone.SERVER -> listOf(
            12.0f to 1.5f,
            13.6f to 1.5f,
            13.6f to 3.9f,
            12.0f to 3.9f,
        )
        OfficeZone.KAFE -> listOf(
            18.2f to 19.0f,
            20.1f to 19.0f,
            20.1f to 21.6f,
            18.4f to 22.0f,
            18.2f to 24.0f,
        )
        OfficeZone.LOBBY -> listOf(
            17.5f to 11.2f,
            20.1f to 11.2f,
            20.1f to 13.6f,
            19.9f to 15.4f,
            17.5f to 15.4f,
            17.5f to 13.4f,
        )
        OfficeZone.TOILET -> listOf(
            11.8f to 14.5f,
            13.8f to 14.5f,
            13.8f to 15.2f,
            11.8f to 15.2f,
        )
        OfficeZone.KOLAM -> listOf(
            17.0f to 7.25f,
            19.9f to 7.25f,
            19.9f to 8.30f,
            17.0f to 8.30f,
        )
        OfficeZone.MUSIK -> listOf(
            2.0f to 22.4f,
            4.2f to 22.4f,
            6.3f to 22.4f,
            6.3f to 24.2f,
            2.0f to 24.2f,
        )
        OfficeZone.CHILL -> listOf(
            1.95f to 13.9f,
            2.55f to 13.9f,
            2.55f to 17.4f,
            1.95f to 17.4f,
        )
        OfficeZone.GAME -> listOf(
            2.0f to 2.0f,
            4.2f to 2.0f,
            6.4f to 2.0f,
            6.4f to 3.9f,
            2.0f to 3.9f,
        )
        OfficeZone.SEMUA -> listOf(
            15.2f to 11.8f,
            18.2f to 11.8f,
            18.2f to 15.2f,
            15.2f to 15.2f,
        )
    }

    fun swimLaneHeading(slotIndex: Int, timeSec: Float): Float {
        return if (cos((timeSec * 0.56f + slotIndex * 2.1f).toDouble()) >= 0.0) 1f else -1f
    }

    fun swimSpotFor(slotIndex: Int, timeSec: Float): Pair<Float, Float> {
        val laneX = when (slotIndex % 3) {
            0 -> 17.50f
            1 -> 18.50f
            else -> 19.50f
        }
        val t = sin((timeSec * 0.56f + slotIndex * 2.1f).toDouble()).toFloat()
        val sy = POOL_CENTER_Y + t * 2.02f
        return laneX to sy
    }

    fun toiletStallSpotFor(stallIndex: Int): Pair<Float, Float> {
        return when (stallIndex % 2) {
            0 -> 12.00f to 13.00f
            else -> 13.60f to 13.00f
        }
    }

    fun toiletSinkSpotFor(stallIndex: Int): Pair<Float, Float> {
        return when (stallIndex % 2) {
            0 -> 12.05f to 15.22f
            else -> 13.55f to 15.22f
        }
    }

    data class ChatSpot(val x: Float, val y: Float, val floor: Int, val partnerX: Float, val partnerY: Float)

    fun chatPairSpotFor(pairIndex: Int, isSecond: Boolean): ChatSpot {
        val pairs = listOf(
            // Floor 1 Grand Lobby Lounge
            (17.55f to 14.35f) to (18.65f to 14.65f) to 1,
            // Floor 1 Central Atrium Boulevard
            (15.05f to 12.60f) to (15.85f to 13.20f) to 1,
            // Floor 2 Chill Lounge (west of billiard table keep-out)
            (1.90f to 14.80f) to (2.55f to 15.80f) to 2,
            // Floor 1 Poolside Sun Terrace
            (17.40f to 7.55f) to (18.45f to 7.65f) to 1,
            // Floor 2 Skywalk Corridor Lounge
            (8.05f to 21.80f) to (8.85f to 22.30f) to 2,
        )
        val chosen = pairs[pairIndex % pairs.size]
        val posA = chosen.first.first
        val posB = chosen.first.second
        val floor = chosen.second
        return if (!isSecond) {
            ChatSpot(posA.first, posA.second, floor, posB.first, posB.second)
        } else {
            ChatSpot(posB.first, posB.second, floor, posA.first, posA.second)
        }
    }

    fun restRoomBedFor(slotId: Int): SleepSpot {
        val idx = ((slotId - 1).coerceAtLeast(0)) % restRoomBedCoords.size
        val (bx, by) = restRoomBedCoords[idx]
        return SleepSpot(
            x = bx + 0.29f,
            y = by + 0.57f,
            z = L2_Z + SLAB_H + 0.20f,
            alongY = true,
        )
    }
}

/**
 * Full modern office PC workstation:
 * - Rectangular desk with steel frame legs & modesty panel
 * - Dual glowing monitors on stand (code/dashboard look)
 * - Mechanical keyboard mat + mouse
 * - Black mid-tower PC case with subtle glowing accent strip
 * - Ergonomic office chair tucked neatly at the front side
 */
private fun DrawScope.drawPcWorkstation(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    facingRight: Boolean = true, // true = chair on +X side looking at monitors toward -X back wall
    deskColor: Color = Color(0xFFF8FAFC),
    screenColor: Color = Color(0xFF38BDF8),
    accentRgb: Color = Color(0xFF10B981),
) {
    val w = if (facingRight) 0.62f else 1.14f
    val d = if (facingRight) 1.14f else 0.62f

    // Ground contact shadow
    drawIsoShadowOval(cam, x + w * 0.5f + 0.04f, y + d * 0.5f + 0.04f, z + 0.01f, w * 0.58f, d * 0.58f, 0.16f)

    // Slim dark steel legs
    val legCol = Color(0xFF475569)
    drawIsoBox(cam, x + 0.04f, y + 0.04f, z, 0.055f, 0.055f, 0.36f, legCol)
    drawIsoBox(cam, x + w - 0.095f, y + 0.04f, z, 0.055f, 0.055f, 0.36f, legCol)
    drawIsoBox(cam, x + 0.04f, y + d - 0.095f, z, 0.055f, 0.055f, 0.36f, legCol)
    drawIsoBox(cam, x + w - 0.095f, y + d - 0.095f, z, 0.055f, 0.055f, 0.36f, legCol)

    // Crisp beveled rectangular tabletop
    drawIsoBox(cam, x, y, z + 0.36f, w, d, 0.05f, deskColor, deskColor.shade(0.90f), deskColor.shade(0.80f), Color(0x240F172A))

    if (facingRight) {
        // Desk oriented along Y: monitors sit near -X edge facing +X; chair sits on +X side!
        // PC Tower on right end (-Y) of desk
        drawIsoBox(cam, x + 0.10f, y + 0.07f, z + 0.41f, 0.38f, 0.18f, 0.34f, Color(0xFF1E293B), Color(0xFF0F172A), Color(0xFF334155), Color(0x4438BDF8))
        drawIsoBox(cam, x + 0.47f, y + 0.10f, z + 0.44f, 0.025f, 0.04f, 0.24f, accentRgb)
        // Dual monitors facing +X
        drawIsoBox(cam, x + 0.10f, y + 0.34f, z + 0.41f, 0.06f, 0.38f, 0.06f, Color(0xFF475569))
        drawIsoBox(cam, x + 0.10f, y + 0.30f, z + 0.47f, 0.045f, 0.32f, 0.25f, Color(0xFF0F172A), Color(0xFF1E293B), screenColor)
        drawIsoBox(cam, x + 0.10f, y + 0.68f, z + 0.47f, 0.045f, 0.32f, 0.25f, Color(0xFF0F172A), Color(0xFF1E293B), screenColor.mixWith(Color(0xFF818CF8), 0.35f))
        // Keyboard + mouse pad
        drawIsoBox(cam, x + 0.30f, y + 0.36f, z + 0.41f, 0.18f, 0.42f, 0.015f, Color(0xFF334155))
        drawIsoBox(cam, x + 0.34f, y + 0.84f, z + 0.41f, 0.08f, 0.06f, 0.02f, Color(0xFF94A3B8))
        // Ergonomic office chair on +X side
        drawIsoBox(cam, x + w + 0.18f, y + d * 0.44f, z, 0.08f, 0.08f, 0.18f, Color(0xFF475569))
        drawIsoBox(cam, x + w + 0.08f, y + d * 0.34f, z + 0.17f, 0.28f, 0.30f, 0.06f, Color(0xFF1E293B))
        drawIsoBox(cam, x + w + 0.29f, y + d * 0.34f, z + 0.23f, 0.07f, 0.28f, 0.30f, Color(0xFF334155))
        if (cam.isNight) {
            val glow = cam.project(x + 0.26f, y + 0.60f, z + 0.56f)
            drawCircle(screenColor.copy(alpha = 0.28f * cam.alpha), radius = cam.unit * 0.52f, center = glow)
        }
    } else {
        // Desk oriented along X: monitors sit near -Y edge facing +Y; chair sits on +Y side!
        // PC Tower on left (+X) side of desk
        drawIsoBox(cam, x + 0.07f, y + 0.10f, z + 0.41f, 0.18f, 0.38f, 0.34f, Color(0xFF1E293B), Color(0xFF334155), Color(0xFF0F172A), Color(0x4438BDF8))
        drawIsoBox(cam, x + 0.10f, y + 0.47f, z + 0.44f, 0.04f, 0.025f, 0.24f, accentRgb)
        // Dual monitors facing +Y
        drawIsoBox(cam, x + 0.34f, y + 0.10f, z + 0.41f, 0.38f, 0.06f, 0.06f, Color(0xFF475569))
        drawIsoBox(cam, x + 0.30f, y + 0.10f, z + 0.47f, 0.32f, 0.045f, 0.25f, Color(0xFF0F172A), screenColor, Color(0xFF1E293B))
        drawIsoBox(cam, x + 0.68f, y + 0.10f, z + 0.47f, 0.32f, 0.045f, 0.25f, Color(0xFF0F172A), screenColor.mixWith(Color(0xFF818CF8), 0.35f), Color(0xFF1E293B))
        // Keyboard + mouse
        drawIsoBox(cam, x + 0.36f, y + 0.30f, z + 0.41f, 0.42f, 0.18f, 0.015f, Color(0xFF334155))
        drawIsoBox(cam, x + 0.84f, y + 0.34f, z + 0.41f, 0.06f, 0.08f, 0.02f, Color(0xFF94A3B8))
        // Ergonomic office chair on +Y side
        drawIsoBox(cam, x + w * 0.48f, y + d + 0.18f, z, 0.08f, 0.08f, 0.18f, Color(0xFF475569))
        drawIsoBox(cam, x + w * 0.38f, y + d + 0.08f, z + 0.17f, 0.30f, 0.28f, 0.06f, Color(0xFF1E293B))
        drawIsoBox(cam, x + w * 0.38f, y + d + 0.29f, z + 0.23f, 0.28f, 0.07f, 0.30f, Color(0xFF334155))
        if (cam.isNight) {
            val glow = cam.project(x + 0.60f, y + 0.26f, z + 0.56f)
            drawCircle(screenColor.copy(alpha = 0.28f * cam.alpha), radius = cam.unit * 0.52f, center = glow)
        }
    }
}

private fun DrawScope.drawWallDisplay(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    width: Float,
    height: Float,
    bgColor: Color,
    accentColor: Color,
    timeSec: Float,
    isLeftWall: Boolean = false,
) {
    if (isLeftWall) {
        drawIsoBox(cam, x, y, z, width, 0.06f, height, Color(0xFF1E293B), bgColor, Color(0xFF0F172A), Color(0x55FFFFFF))
        val p0 = cam.project(x + width * 0.12f, y + 0.07f, z + height * 0.35f)
        val p1 = cam.project(x + width * 0.45f, y + 0.07f, z + height * (0.58f + sin(timeSec * 1.4).toFloat() * 0.08f))
        val p2 = cam.project(x + width * 0.86f, y + 0.07f, z + height * 0.72f)
        drawLine(accentColor.copy(alpha = cam.alpha), p0, p1, strokeWidth = 2.0f, cap = StrokeCap.Round)
        drawLine(accentColor.copy(alpha = cam.alpha), p1, p2, strokeWidth = 2.0f, cap = StrokeCap.Round)
    } else {
        drawIsoBox(cam, x, y, z, 0.06f, width, height, Color(0xFF1E293B), Color(0xFF0F172A), bgColor, Color(0x55FFFFFF))
        val p0 = cam.project(x + 0.07f, y + width * 0.12f, z + height * 0.32f)
        val p1 = cam.project(x + 0.07f, y + width * 0.50f, z + height * (0.62f + sin(timeSec * 1.2).toFloat() * 0.09f))
        val p2 = cam.project(x + 0.07f, y + width * 0.88f, z + height * 0.50f)
        drawLine(accentColor.copy(alpha = cam.alpha), p0, p1, strokeWidth = 2.0f, cap = StrokeCap.Round)
        drawLine(accentColor.copy(alpha = cam.alpha), p1, p2, strokeWidth = 2.0f, cap = StrokeCap.Round)
    }
    if (cam.isNight) {
        val c = cam.project(x + 0.08f, y + width * 0.5f, z + height * 0.5f)
        drawCircle(accentColor.copy(alpha = 0.24f * cam.alpha), radius = cam.unit * 0.90f, center = c)
    }
}

/**
 * Shared synchronized billiard shot timeline (0..1 loop):
 * - 0.00..0.48: Shooter aims smoothly behind the white cue ball, rack stays neat.
 * - 0.48..0.56: Crisp forward stroke hits the cue ball!
 * - 0.56..0.92: Cue ball rockets across the emerald felt & scatters colored balls inside the rails!
 */
private fun billiardShotPhase(timeSec: Float): Float = (timeSec * 0.36f) % 1.0f

private fun billiardCueBallX(phase: Float): Float {
    val startX = OfficeFloorPlan.BILLIARD_CENTER_X - 0.62f
    val hitX = OfficeFloorPlan.BILLIARD_CENTER_X + 0.34f
    return when {
        phase < 0.52f -> startX
        phase < 0.72f -> {
            val t = (phase - 0.52f) / 0.20f
            startX + (hitX - startX) * (1f - (1f - t) * (1f - t))
        }
        phase < 0.92f -> {
            val t = (phase - 0.72f) / 0.20f
            hitX - t * 0.22f
        }
        else -> startX
    }
}

/**
 * Realistic emerald-felt Billiard Table inside CHILL & BILLIARD (no floating detached cue stick!).
 */
private fun DrawScope.drawBilliardTable(
    cam: IsoCamera,
    cx: Float,
    cy: Float,
    z: Float,
    timeSec: Float,
) {
    val w = OfficeFloorPlan.BILLIARD_TABLE_W
    val d = OfficeFloorPlan.BILLIARD_TABLE_D
    val x = cx - w * 0.5f
    val y = cy - d * 0.5f

    // Ground shadow + 4 chunky oak legs
    drawIsoShadowOval(cam, cx + 0.06f, cy + 0.06f, z + 0.01f, w * 0.58f, d * 0.64f, 0.22f)
    val legCol = Color(0xFF5C3A21)
    drawIsoBox(cam, x + 0.12f, y + 0.10f, z, 0.16f, 0.16f, 0.42f, legCol)
    drawIsoBox(cam, x + w - 0.28f, y + 0.10f, z, 0.16f, 0.16f, 0.42f, legCol)
    drawIsoBox(cam, x + 0.12f, y + d - 0.26f, z, 0.16f, 0.16f, 0.42f, legCol)
    drawIsoBox(cam, x + w - 0.28f, y + d - 0.26f, z, 0.16f, 0.16f, 0.42f, legCol)

    // Walnut outer cabinet apron + rich emerald felt playing bed
    drawIsoBox(cam, x, y, z + 0.36f, w, d, 0.15f, Color(0xFF7A4B2A), Color(0xFF633B1F), Color(0xFF4A2B16), Color(0x300F172A))
    drawIsoBox(cam, x + 0.11f, y + 0.11f, z + 0.50f, w - 0.22f, d - 0.22f, 0.025f, Color(0xFF0E9F6E), Color(0xFF057A55), Color(0xFF046C4E))

    // Raised wooden rails framing the green cloth
    val rail = Color(0xFF8C5A34)
    drawIsoBox(cam, x, y, z + 0.51f, w, 0.10f, 0.065f, rail)
    drawIsoBox(cam, x, y + d - 0.10f, z + 0.51f, w, 0.10f, 0.065f, rail)
    drawIsoBox(cam, x, y, z + 0.51f, 0.10f, d, 0.065f, rail)
    drawIsoBox(cam, x + w - 0.10f, y, z + 0.51f, 0.10f, d, 0.065f, rail)

    // 6 dark pockets
    val pocketOffsets = listOf(
        0.10f to 0.10f, w * 0.5f to 0.09f, w - 0.10f to 0.10f,
        0.10f to d - 0.10f, w * 0.5f to d - 0.09f, w - 0.10f to d - 0.10f,
    )
    pocketOffsets.forEach { (px, py) ->
        val p = cam.project(x + px, y + py, z + 0.55f)
        drawCircle(Color(0xFF0F172A).copy(alpha = cam.alpha), radius = (cam.unit * 0.058f).coerceAtLeast(2.0f), center = p)
    }

    // Crisp baulk white break line
    val lineA = cam.project(cx - 0.62f, y + 0.13f, z + 0.54f)
    val lineB = cam.project(cx - 0.62f, y + d - 0.13f, z + 0.54f)
    drawLine(Color.White.copy(alpha = 0.25f * cam.alpha), lineA, lineB, strokeWidth = 1.0f)

    // Synchronized cue ball + neat triangle rack scattering cleanly inside the inner rails!
    val phase = billiardShotPhase(timeSec)
    val scatter = if (phase in 0.72f..0.92f) ((phase - 0.72f) / 0.20f) else 0f
    val br = (cam.unit * 0.050f).coerceAtLeast(1.9f)

    val cueP = cam.project(billiardCueBallX(phase), cy, z + 0.56f)
    drawCircle(Color.White.copy(alpha = cam.alpha), radius = br, center = cueP)
    drawCircle(Color(0x330F172A), radius = br, center = cueP, style = Stroke(width = 0.8f))

    val rack = listOf(
        Triple(Color(0xFFFACC15), 0.36f to 0.00f, 0.26f to -0.14f),
        Triple(Color(0xFFEF4444), 0.46f to -0.07f, 0.22f to -0.32f),
        Triple(Color(0xFF3B82F6), 0.46f to 0.07f, 0.30f to 0.26f),
        Triple(Color(0xFF0F172A), 0.56f to 0.00f, 0.20f to 0.04f),
        Triple(Color(0xFFF97316), 0.56f to -0.14f, 0.16f to -0.26f),
        Triple(Color(0xFF8B5CF6), 0.56f to 0.14f, 0.18f to 0.26f),
    )
    rack.forEach { (col, baseOff, vel) ->
        val bx = (cx + baseOff.first + vel.first * scatter).coerceIn(x + 0.18f, x + w - 0.18f)
        val by = (cy + baseOff.second + vel.second * scatter).coerceIn(y + 0.18f, y + d - 0.18f)
        val bp = cam.project(bx, by, z + 0.56f)
        drawCircle(col.copy(alpha = cam.alpha), radius = br, center = bp)
        drawCircle(Color.White.copy(alpha = 0.55f * cam.alpha), radius = br * 0.32f, center = Offset(bp.x - br * 0.28f, bp.y - br * 0.28f))
    }

    if (cam.isNight) {
        val lamp = cam.project(cx, cy, z + 1.0f)
        drawCircle(Color(0xFFFDE68A).copy(alpha = 0.26f * cam.alpha), radius = cam.unit * 1.45f, center = lamp)
    }
}

/**
 * Realistic character standing beside the billiard table actively playing or waiting!
 * - Shooter (index % 2 == 0): Leans slightly forward holding the cue stick straight from rear hand
 *   across bridge hand toward the white cue ball, with smooth aiming stroke!
 * - Opponent (index % 2 == 1): Stands relaxed holding their cue stick vertically beside their hip!
 */
fun DrawScope.drawBilliardCharacter(
    cam: IsoCamera,
    slotId: Int,
    billiardSlotIndex: Int,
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
    showLabel: Boolean,
) {
    val isShooter = (billiardSlotIndex % 2 == 0)
    val alpha = (if (isDimmed) 0.28f else 1f) * cam.alpha
    val cCam = cam.copy(alpha = alpha)

    val foot = cam.project(x, y, z)
    drawDirectionalShadow(cCam, x, y, z + 0.01f, rx = 0.44f, ry = 0.26f, alpha = 0.22f, shiftScale = 0.65f)
    if (isHighlighted) {
        val rw = cam.unit * 0.62f
        drawOval(Color(0xFF6366F1).copy(alpha = 0.9f * alpha), topLeft = Offset(foot.x - rw * 0.5f, foot.y - rw * 0.24f), size = Size(rw, rw * 0.48f), style = Stroke(width = 2.0f))
    }

    val lean = if (isShooter) 0.14f else 0f
    val pelvis = cam.project(x, y, z + 0.44f)
    val shoulder = cam.project(x + lean, y, z + (if (isShooter) 0.68f else 0.76f))
    val head = cam.project(x + lean * 1.25f, y, z + (if (isShooter) 0.84f else 0.93f))

    val legCol = Color(0xFF1E293B).applyMood(cCam)
    val legW = (cam.unit * 0.068f).coerceAtLeast(1.8f)
    val armW = (cam.unit * 0.050f).coerceAtLeast(1.4f)
    val skin = skinColor.applyMood(cCam)
    val shirt = shirtColor.applyMood(cCam)
    val hair = hairColor.applyMood(cCam)

    // Wide stable stance on the rug outside the billiard table
    val lFoot = cam.project(x - 0.10f, y - 0.12f, z + 0.02f)
    val rFoot = cam.project(x + 0.10f, y + 0.12f, z + 0.02f)
    drawLine(legCol, pelvis, lFoot, strokeWidth = legW, cap = StrokeCap.Round)
    drawLine(legCol, pelvis, rFoot, strokeWidth = legW, cap = StrokeCap.Round)

    // Torso
    val bodyW = (cam.unit * 0.21f).coerceAtLeast(4.5f)
    drawLine(shirt, pelvis, shoulder, strokeWidth = bodyW, cap = StrokeCap.Round)

    // Head + hair
    val hr = (cam.unit * 0.085f).coerceAtLeast(2.4f)
    drawCircle(skin, radius = hr, center = head)
    drawArc(hair, startAngle = 180f, sweepAngle = 180f, useCenter = true, topLeft = Offset(head.x - hr, head.y - hr), size = Size(hr * 2f, hr * 1.5f))

    if (isShooter) {
        // Compute synchronized cue pullback/follow-through
        val phase = billiardShotPhase(timeSec)
        val strokeOffset = when {
            phase < 0.48f -> sin(phase * 18.0).toFloat() * 0.10f - 0.08f // gentle aiming back-and-forth
            phase < 0.54f -> -0.18f + ((phase - 0.48f) / 0.06f) * 0.34f  // snappy forward strike!
            else -> 0.05f
        }
        val rearHand = cam.project(x - 0.08f + strokeOffset, y + 0.06f, z + 0.60f)
        val bridgeHand = cam.project(OfficeFloorPlan.BILLIARD_CENTER_X - OfficeFloorPlan.BILLIARD_TABLE_W * 0.5f + 0.16f, OfficeFloorPlan.BILLIARD_CENTER_Y, z + 0.58f)
        val cueTip = cam.project(OfficeFloorPlan.BILLIARD_CENTER_X - 0.72f + strokeOffset, OfficeFloorPlan.BILLIARD_CENTER_Y, z + 0.56f)
        val cueButt = cam.project(x - 0.34f + strokeOffset, y + 0.08f, z + 0.62f)

        // Reaching arms gripping & bridging the cue
        drawLine(shirt.shade(0.86f), shoulder, bridgeHand, strokeWidth = armW, cap = StrokeCap.Round)
        drawCircle(skin, radius = armW * 0.48f, center = bridgeHand)
        drawLine(shirt, shoulder, rearHand, strokeWidth = armW, cap = StrokeCap.Round)
        drawCircle(skin, radius = armW * 0.48f, center = rearHand)

        // Held wooden billiard cue stick + blue chalk tip
        drawLine(Color(0xFFE5C494).applyMood(cCam), cueButt, cueTip, strokeWidth = (cam.unit * 0.040f).coerceAtLeast(1.5f), cap = StrokeCap.Round)
        drawLine(Color(0xFF38BDF8).copy(alpha = alpha), cueTip, Offset(cueTip.x * 0.90f + cueButt.x * 0.10f, cueTip.y * 0.90f + cueButt.y * 0.10f), strokeWidth = 1.8f)
    } else {
        // Opponent holding cue stick vertically upright beside right hand on the floor
        val hand = cam.project(x + 0.12f, y + 0.18f, z + 0.52f)
        val cueBot = cam.project(x + 0.16f, y + 0.22f, z + 0.03f)
        val cueTop = cam.project(x + 0.08f, y + 0.14f, z + 1.15f)
        drawLine(shirt, shoulder, hand, strokeWidth = armW, cap = StrokeCap.Round)
        drawCircle(skin, radius = armW * 0.48f, center = hand)
        drawLine(Color(0xFFD6B98C).applyMood(cCam), cueBot, cueTop, strokeWidth = (cam.unit * 0.038f).coerceAtLeast(1.4f), cap = StrokeCap.Round)
        drawLine(Color(0xFF38BDF8).copy(alpha = alpha), cueTop, Offset(cueTop.x, cueTop.y + 3f), strokeWidth = 1.8f)
    }

    if (showLabel && label != null && alpha > 0.45f) {
        drawIntoCanvas { canvas ->
            val tSize = (cam.unit * 0.26f).coerceIn(9f, 13f)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                textSize = tSize
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                textAlign = android.graphics.Paint.Align.CENTER
                color = if (cam.isNight) android.graphics.Color.WHITE else 0xFF0F172A.toInt()
            }
            val caption = "$label • billiard"
            val tw = paint.measureText(caption)
            val bg = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = if (cam.isNight) 0xDC1E293B.toInt() else 0xECFFFFFF.toInt()
            }
            val ly = head.y - hr * 2.3f
            val h = tSize + 7f
            val rect = android.graphics.RectF(head.x - tw * 0.5f - 7f, ly - h * 0.5f, head.x + tw * 0.5f + 7f, ly + h * 0.5f)
            canvas.nativeCanvas.drawRoundRect(rect, h * 0.5f, h * 0.5f, bg)
            canvas.nativeCanvas.drawText(caption, head.x, ly + tSize * 0.34f, paint)
        }
    }
}

/**
 * Rising animated steam wisps above the espresso bar / freshly brewed coffee!
 */
private fun DrawScope.drawCoffeeSteam(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    timeSec: Float,
) {
    for (i in 0..3) {
        val t = (timeSec * 0.65f + i * 0.25f) % 1.0f
        val sx = x + sin((t * 5.0f + i * 1.7f).toDouble()).toFloat() * 0.07f
        val sy = y + cos((t * 4.0f + i).toDouble()).toFloat() * 0.05f
        val p = cam.project(sx, sy, z + t * 0.52f)
        val a = (sin(t * PI).toFloat() * 0.55f * cam.alpha).coerceIn(0f, 1f)
        drawCircle(Color.White.copy(alpha = a), radius = (cam.unit * (0.04f + t * 0.055f)).coerceAtLeast(1.6f), center = p)
    }
}

/**
 * Realistic horizontal freestyle lap swimmer floating IN the pool water (not standing!):
 * - Horizontal submerged body tinted with turquoise water
 * - Alternating flutter-kick legs + white kick splash trail behind
 * - Alternating front-crawl arms arcing forward along the swim lane
 * - Raised head with hair/goggles & V-shaped wake ripples
 */
fun DrawScope.drawSwimmingCharacter(
    cam: IsoCamera,
    slotId: Int,
    x: Float,
    y: Float,
    z: Float,
    shirtColor: Color,
    hairColor: Color,
    skinColor: Color,
    timeSec: Float,
    headingY: Float = 1f,
    isHighlighted: Boolean,
    label: String?,
    showLabel: Boolean,
) {
    val waterZ = z + 0.075f
    val dir = if (headingY >= 0f) 1f else -1f
    val strokePhase = timeSec * 5.8f + slotId * 1.7f
    val kick = sin((strokePhase * 2.0f).toDouble()).toFloat()
    val armSwing = sin(strokePhase.toDouble()).toFloat()

    // Key horizontal body points lying flat along the Y lane
    val headPos3d = Triple(x, y + dir * 0.34f, waterZ + 0.055f)
    val shoulder3d = Triple(x, y + dir * 0.16f, waterZ + 0.02f)
    val hip3d = Triple(x, y - dir * 0.16f, waterZ + 0.01f)
    val lFoot3d = Triple(x - 0.09f, y - dir * 0.44f, waterZ + 0.02f + kick * 0.025f)
    val rFoot3d = Triple(x + 0.09f, y - dir * 0.44f, waterZ + 0.02f - kick * 0.025f)

    val head = cam.project(headPos3d.first, headPos3d.second, headPos3d.third)
    val shoulder = cam.project(shoulder3d.first, shoulder3d.second, shoulder3d.third)
    val hip = cam.project(hip3d.first, hip3d.second, hip3d.third)
    val lFoot = cam.project(lFoot3d.first, lFoot3d.second, lFoot3d.third)
    val rFoot = cam.project(rFoot3d.first, rFoot3d.second, rFoot3d.third)

    // 1. V-shaped trailing surface wake lines behind the swimmer
    val wakeLeft = cam.project(x - 0.36f, y - dir * 0.68f, waterZ + 0.01f)
    val wakeRight = cam.project(x + 0.36f, y - dir * 0.68f, waterZ + 0.01f)
    drawLine(Color.White.copy(alpha = 0.42f * cam.alpha), shoulder, wakeLeft, strokeWidth = 1.6f, cap = StrokeCap.Round)
    drawLine(Color.White.copy(alpha = 0.42f * cam.alpha), shoulder, wakeRight, strokeWidth = 1.6f, cap = StrokeCap.Round)

    // White splash foam bubbles from flutter kicking feet!
    for (i in 0..3) {
        val f = (timeSec * 2.2f + i * 0.25f + slotId * 0.1f) % 1.0f
        val sp = cam.project(x + sin((i * 2.3f + strokePhase).toDouble()).toFloat() * 0.12f, y - dir * (0.40f + f * 0.28f), waterZ + 0.025f)
        drawCircle(Color.White.copy(alpha = (1f - f) * 0.68f * cam.alpha), radius = (cam.unit * (0.045f + f * 0.03f)).coerceAtLeast(1.5f), center = sp)
    }

    if (isHighlighted) {
        val c = cam.project(x, y, waterZ + 0.02f)
        val rw = cam.unit * 0.56f
        drawOval(Color(0xFF4F46E5).copy(alpha = 0.88f * cam.alpha), topLeft = Offset(c.x - rw, c.y - rw * 0.52f), size = Size(rw * 2f, rw * 1.04f), style = Stroke(width = 2.0f))
    }

    val skin = skinColor.applyMood(cam)
    val skinWet = skinColor.mixWith(Color(0xFF06B6D4), 0.35f).applyMood(cam)
    val torsoWet = shirtColor.mixWith(Color(0xFF0891B2), 0.42f).applyMood(cam)
    val legW = (cam.unit * 0.056f).coerceAtLeast(1.8f)
    val armW = (cam.unit * 0.052f).coerceAtLeast(1.7f)

    // 2. Submerged fluttering legs & horizontal torso floating IN the water
    drawLine(skinWet, hip, lFoot, strokeWidth = legW, cap = StrokeCap.Round)
    drawLine(skinWet, hip, rFoot, strokeWidth = legW, cap = StrokeCap.Round)
    drawLine(torsoWet.copy(alpha = 0.85f * cam.alpha), hip, shoulder, strokeWidth = (cam.unit * 0.19f).coerceAtLeast(4.5f), cap = StrokeCap.Round)

    // 3. Alternating freestyle front-crawl arms reaching out above water & pulling back!
    val lArmAbove = armSwing > 0f
    val rArmAbove = !lArmAbove
    val lHand = cam.project(x - 0.17f, y + dir * (0.16f + armSwing * 0.28f), waterZ + if (lArmAbove) 0.10f else 0.01f)
    val rHand = cam.project(x + 0.17f, y + dir * (0.16f - armSwing * 0.28f), waterZ + if (rArmAbove) 0.10f else 0.01f)
    drawLine(if (lArmAbove) skin else skinWet, shoulder, lHand, strokeWidth = armW, cap = StrokeCap.Round)
    drawLine(if (rArmAbove) skin else skinWet, shoulder, rHand, strokeWidth = armW, cap = StrokeCap.Round)
    // Splash dot where pulling hand enters water
    drawCircle(Color.White.copy(alpha = 0.55f * cam.alpha), radius = (cam.unit * 0.055f).coerceAtLeast(1.8f), center = if (lArmAbove) lHand else rHand)

    // 4. Gently breathing swimmer head + hair + cyan swimming goggles
    val hr = (cam.unit * 0.088f).coerceAtLeast(2.6f)
    drawCircle(skin, radius = hr, center = head)
    drawArc(hairColor.applyMood(cam), startAngle = 180f, sweepAngle = 180f, useCenter = true, topLeft = Offset(head.x - hr, head.y - hr), size = Size(hr * 2f, hr * 1.55f))
    // Goggles glint
    val gog = Offset(head.x + (if (dir > 0) hr * 0.2f else -hr * 0.2f), head.y + hr * 0.12f)
    drawLine(Color(0xFF0F172A).copy(alpha = 0.85f * cam.alpha), Offset(gog.x - hr * 0.45f, gog.y), Offset(gog.x + hr * 0.45f, gog.y), strokeWidth = 2.0f, cap = StrokeCap.Round)

    // 5. Compact minimal floating label pill (never a giant blocking bubble!)
    if (showLabel && label != null && cam.alpha > 0.45f) {
        drawIntoCanvas { canvas ->
            val tSize = (cam.unit * 0.25f).coerceIn(9f, 12.5f)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                textSize = tSize
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                textAlign = android.graphics.Paint.Align.CENTER
                color = if (cam.isNight) android.graphics.Color.WHITE else 0xFF0F172A.toInt()
            }
            val caption = "$label • berenang"
            val tw = paint.measureText(caption)
            val bg = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = if (cam.isNight) 0xDC1E293B.toInt() else 0xECFFFFFF.toInt()
            }
            val ly = head.y - hr * 2.4f
            val h = tSize + 7f
            val rect = android.graphics.RectF(head.x - tw * 0.5f - 7f, ly - h * 0.5f, head.x + tw * 0.5f + 7f, ly + h * 0.5f)
            canvas.nativeCanvas.drawRoundRect(rect, h * 0.5f, h * 0.5f, bg)
            canvas.nativeCanvas.drawText(caption, head.x, ly + tSize * 0.34f, paint)
        }
    }
}

/**
 * FLOOR 2 (Back Elevated Spacious Wing, X = 0.0..9.6, Y = 0.0..25.6, NO ROOF!)
 * Every room is generously separated by 1.3u open hallways + an airy 2.0u Skywalk balcony along X=7.4..9.6!
 */
fun DrawScope.drawFloor2(
    cam: IsoCamera,
    selectedZone: OfficeZone,
    timeSec: Float,
    chars: List<SimCharacter>,
    renderChar: (SimCharacter) -> Unit,
) {
    val z = OfficeFloorPlan.L2_Z
    val top = z + OfficeFloorPlan.SLAB_H
    val h = OfficeFloorPlan.WALL_H

    // Floor 2 elevated slab + open skywalk glass railings along X = 9.56f (open doorway gap at Y=16.65..17.85 for stairs!)
    drawIsoBeveledSlab(cam, 0f, 0f, z, 9.6f, OfficeFloorPlan.BASE_D, OfficeFloorPlan.SLAB_H, Color(0xFFFAF9F7), Color(0xFFE5E4DE), Color(0xFFCCCBC4), drawOverhangAo = true)
    listOf(0.2f to 5.4f, 5.8f to 6.0f, 12.2f to 4.4f, 18.0f to 7.4f).forEach { (ry, rlen) ->
        drawIsoGlassPartition(cam, 9.56f, ry, top, 0f, rlen, 0.64f, isAlongX = false, tint = Color(0x36CBE5F7))
    }

    // Open Skywalk & Cross-Corridor warm stone walkway floor accents separating every room!
    drawIsoBox(cam, 7.5f, 0.15f, top, 1.95f, OfficeFloorPlan.BASE_D - 0.30f, 0.015f, Color(0xFFF3EFE8), drawLeft = false, drawRight = false)
    listOf(4.95f, 11.85f, 18.55f).forEach { cy ->
        drawIsoBox(cam, 0.2f, cy, top, 7.35f, 1.05f, 0.016f, Color(0xFFF1ECE3), drawLeft = false, drawRight = false)
        drawIndoorPlant(cam, 8.55f, cy + 0.50f, top + 0.02f, scale = 0.85f)
    }

    // Distinct well-spaced Room Floor Pads (X = 0.20..7.40) with clear 1.3u corridor gaps between rooms!
    drawIsoBox(cam, 0.20f, 19.70f, top, 7.20f, 5.70f, 0.022f, if (selectedZone == OfficeZone.MUSIK) Color(0xFFFFF4EB) else Color(0xFFFCFCFD), drawLeft = false, drawRight = false)
    drawIsoBox(cam, 0.20f, 13.00f, top, 7.20f, 5.40f, 0.022f, if (selectedZone == OfficeZone.CHILL) Color(0xFFECFDF5) else Color(0xFFF6EFE6), drawLeft = false, drawRight = false)
    drawIsoBox(cam, 0.20f, 6.10f, top, 7.20f, 5.60f, 0.022f, Color(0xFFECFDF5), drawLeft = false, drawRight = false)
    drawIsoBox(cam, 0.20f, 0.20f, top, 7.20f, 4.60f, 0.022f, if (selectedZone == OfficeZone.GAME) Color(0xFFF3EFFE) else Color(0xFFF6F4FD), drawLeft = false, drawRight = false)

    // Back wall segments (gapped cleanly at corridors so rooms breathe!)
    drawIsoWallBackRight(cam, 0f, 19.6f, top, 6.0f, h, Color(0xFFF7F7F8)) // STUDIO MUSIK
    drawIsoWallBackRight(cam, 0f, 12.9f, top, 5.6f, h, Color(0xFFFBD8C3)) // CHILL & BILLIARD
    drawIsoWallBackRight(cam, 0f, 6.0f, top, 5.8f, h, Color(0xFFCBF2DC))  // RUANG ISTIRAHAT
    drawIsoWallBackRight(cam, 0f, 0.0f, top, 4.9f, h, Color(0xFFE8DFFD))  // GAME & CINEMA

    // Low corridor-side partial partition walls with wide doorways on X = 5.6..7.4
    drawIsoWallBackLeft(cam, 0.20f, 19.66f, top, 5.40f, h * 0.62f, Color(0xFFEBE8E4), thickness = 0.09f)
    drawIsoWallBackLeft(cam, 0.20f, 12.96f, top, 5.40f, h * 0.62f, Color(0xFFE7EDE8), thickness = 0.09f)
    drawIsoWallBackLeft(cam, 0.20f, 6.06f, top, 5.40f, h * 0.62f, Color(0xFFE8E2F4), thickness = 0.09f)

    drawIsoWallBannerText(cam, 0.24f, 22.6f, top + 1.12f, "STUDIO MUSIK", Color(0xFFEA580C), isLeftWall = false, sizeFactor = 0.22f)
    drawIsoWallBannerText(cam, 0.24f, 15.7f, top + 1.12f, "CHILL & BILLIARD", Color(0xFF059669), isLeftWall = false, sizeFactor = 0.21f)
    drawIsoWallBannerText(cam, 0.24f, 8.9f, top + 1.12f, "RUANG ISTIRAHAT", Color(0xFF0F766E), isLeftWall = false, sizeFactor = 0.21f)
    drawIsoWallBannerText(cam, 0.24f, 2.5f, top + 1.12f, "GAME & CINEMA", Color(0xFF6D28D9), isLeftWall = false, sizeFactor = 0.21f)

    // --- 1. STUDIO MUSIK (Y = 19.7..25.4) ---
    drawIsoBookshelf(cam, 0.24f, 20.1f, top + 0.02f, length = 2.6f, height = 1.15f, isAlongX = false)
    drawWallDisplay(cam, 0.22f, 23.0f, top + 0.46f, width = 1.8f, height = 0.62f, bgColor = Color(0xFF1E293B), accentColor = Color(0xFFF97316), timeSec = timeSec)
    drawPcWorkstation(cam, 1.80f, 20.45f, top + 0.02f, facingRight = false, screenColor = Color(0xFFFB923C), accentRgb = Color(0xFFEA580C))
    drawPcWorkstation(cam, 4.15f, 20.45f, top + 0.02f, facingRight = false, screenColor = Color(0xFF38BDF8), accentRgb = Color(0xFFF97316))
    drawIsoSofa(cam, 4.85f, 23.85f, top + 0.02f, 2.15f, 0.78f, Color(0xFFEA580C), backSide = "SOUTH")
    drawIndoorPlant(cam, 7.65f, 24.7f, top + 0.02f, scale = 0.92f)

    // --- 2. CHILL & BILLIARD (Y = 13.0..18.4) ---
    drawIsoAreaRug(cam, 2.35f, 13.65f, top + 0.02f, 4.45f, 4.05f, Color(0xFFE7DFD3), Color(0xFFD0C4B2))
    drawIsoSofa(cam, 0.62f, 14.25f, top + 0.02f, 0.82f, 2.85f, Color(0xFF334155), backSide = "WEST")
    drawIsoBox(cam, 6.05f, 13.35f, top + 0.02f, 1.15f, 0.46f, 0.72f, Color(0xFF64748B), Color(0xFF475569), Color(0xFF334155))
    drawCircle(Color(0xFFEF4444).copy(alpha = cam.alpha), radius = (cam.unit * 0.24f).coerceAtLeast(5f), center = cam.project(0.28f, 17.5f, top + 0.85f))
    drawCircle(Color.White.copy(alpha = cam.alpha), radius = (cam.unit * 0.15f).coerceAtLeast(3.5f), center = cam.project(0.28f, 17.5f, top + 0.85f))
    drawCircle(Color(0xFF0F172A).copy(alpha = cam.alpha), radius = (cam.unit * 0.07f).coerceAtLeast(1.8f), center = cam.project(0.28f, 17.5f, top + 0.85f))
    drawIndoorPlant(cam, 7.65f, 17.8f, top + 0.02f, scale = 0.92f)

    // --- 3. RUANG ISTIRAHAT (Y = 6.1..11.7, ONLY 10 BEDS IN THE ENTIRE BUILDING!) ---
    drawWallDisplay(cam, 0.22f, 8.0f, top + 0.48f, width = 2.0f, height = 0.64f, bgColor = Color(0xFF0F766E), accentColor = Color(0xFF5EEAD4), timeSec = timeSec)
    val blanketPalette = listOf(Color(0xFF6366F1), Color(0xFF0D9488), Color(0xFFEC4899), Color(0xFF0EA5E9), Color(0xFFF59E0B))
    OfficeFloorPlan.restRoomBedCoords.forEachIndexed { idx, (bx, by) ->
        drawIsoDaybed(
            cam = cam, x = bx, y = by, z = top + 0.02f, alongY = true,
            frameColor = Color(0xFF8C6340), accentColor = blanketPalette[idx % blanketPalette.size], isCapsulePod = idx < 5,
        )
    }
    drawIndoorPlant(cam, 7.65f, 6.75f, top + 0.02f, scale = 0.88f)

    // --- 4. GAME & CINEMA (Y = 0.2..4.8) ---
    drawWallDisplay(cam, 0.22f, 1.3f, top + 0.42f, width = 2.4f, height = 0.88f, bgColor = Color(0xFF3B0764), accentColor = Color(0xFFC084FC), timeSec = timeSec)
    drawPcWorkstation(cam, 1.45f, 0.55f, top + 0.02f, facingRight = false, deskColor = Color(0xFF1E293B), screenColor = Color(0xFFA855F7), accentRgb = Color(0xFFC084FC))
    drawPcWorkstation(cam, 3.55f, 0.55f, top + 0.02f, facingRight = false, deskColor = Color(0xFF1E293B), screenColor = Color(0xFF38BDF8), accentRgb = Color(0xFFA855F7))
    drawPcWorkstation(cam, 5.65f, 0.55f, top + 0.02f, facingRight = false, deskColor = Color(0xFF1E293B), screenColor = Color(0xFFEC4899), accentRgb = Color(0xFF38BDF8))
    drawIsoSofa(cam, 2.75f, 3.45f, top + 0.02f, 2.85f, 0.78f, Color(0xFF6D28D9), backSide = "SOUTH")
    drawIndoorPlant(cam, 7.65f, 4.15f, top + 0.02f, scale = 0.88f)

    // True painter's algorithm depth sort between Floor 2 characters AND the Billiard Table!
    val tableDepth = cam.depthOf(OfficeFloorPlan.BILLIARD_CENTER_X, OfficeFloorPlan.BILLIARD_CENTER_Y)
    val sortedChars = chars.sortedBy { cam.depthOf(it.x, it.y) }
    val behindTable = sortedChars.filter { cam.depthOf(it.x, it.y) < tableDepth }
    val inFrontTable = sortedChars.filter { cam.depthOf(it.x, it.y) >= tableDepth }

    behindTable.forEach { renderChar(it) }
    drawBilliardTable(cam, OfficeFloorPlan.BILLIARD_CENTER_X, OfficeFloorPlan.BILLIARD_CENTER_Y, top + 0.02f, timeSec)
    inFrontTable.forEach { renderChar(it) }
}

/**
 * FLOOR 1 (Spacious Ground Floor, X = 9.6..21.6, Y = 0.0..25.6, NO ROOF!)
 * Divided into Back Wing (X=9.85..14.4), Wide Central Atrium Boulevard (X=14.5..16.3), and Front Wing (X=16.3..21.4)
 * with generous 1.3-1.4u open hallways between EVERY room!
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
    val top = z + OfficeFloorPlan.SLAB_H
    val h = OfficeFloorPlan.WALL_H

    drawIsoBeveledSlab(cam, 9.6f, 0f, z, 12.0f, OfficeFloorPlan.BASE_D, OfficeFloorPlan.SLAB_H, Color(0xFFFBFAF8), Color(0xFFE6E4DE), Color(0xFFCECCC4), drawOverhangAo = false)

    // Wide Central Atrium Boulevard & Cross-Corridors so rooms NEVER feel squished together
    drawIsoBox(cam, 14.55f, 0.15f, top, 1.65f, OfficeFloorPlan.BASE_D - 0.30f, 0.015f, Color(0xFFF3EFE6), drawLeft = false, drawRight = false)
    listOf(4.95f, 10.75f, 16.75f).forEach { cy ->
        drawIsoBox(cam, 9.85f, cy, top, 4.65f, 1.05f, 0.015f, Color(0xFFF0ECE3), drawLeft = false, drawRight = false)
    }
    listOf(8.95f, 16.75f).forEach { cy ->
        drawIsoBox(cam, 16.35f, cy, top, 5.05f, 1.15f, 0.015f, Color(0xFFF0ECE3), drawLeft = false, drawRight = false)
    }

    // Back Wing Distinct Room Floor Pads (X = 9.85..14.40)
    drawIsoBox(cam, 9.85f, 17.90f, top, 4.55f, 7.50f, 0.022f, if (selectedZone == OfficeZone.COMMAND) Color(0xFFE9EFFF) else Color(0xFFF6F8FC), drawLeft = false, drawRight = false)
    drawIsoBox(cam, 9.85f, 11.90f, top, 4.55f, 4.70f, 0.022f, if (selectedZone == OfficeZone.TOILET) Color(0xFFE0F2FE) else Color(0xFFFAF6F0), drawLeft = false, drawRight = false)
    drawIsoBox(cam, 9.85f, 6.10f, top, 4.55f, 4.50f, 0.022f, if (selectedZone == OfficeZone.KERJA) Color(0xFFECF4FF) else Color(0xFFF7FAFF), drawLeft = false, drawRight = false)
    drawIsoBox(cam, 9.85f, 0.20f, top, 4.55f, 4.60f, 0.022f, Color(0xFFF1FBF6), drawLeft = false, drawRight = false)

    // Front Wing Distinct Room Floor Pads (X = 16.35..21.40)
    drawIsoBox(cam, 16.35f, 18.00f, top, 5.05f, 7.40f, 0.022f, if (selectedZone == OfficeZone.KAFE) Color(0xFFFFF3E6) else Color(0xFFFAF3EA), drawLeft = false, drawRight = false)
    drawIsoBox(cam, 16.35f, 10.20f, top, 5.05f, 6.40f, 0.022f, if (selectedZone == OfficeZone.LOBBY) Color(0xFFFBF3E4) else Color(0xFFF4ECDD), drawLeft = false, drawRight = false)
    drawIsoBox(cam, 16.35f, 0.20f, top, 5.05f, 8.60f, 0.022f, Color(0xFFF2F6F8), drawLeft = false, drawRight = false)

    // Back Wing Rear Walls (gapped cleanly at open corridors!)
    drawIsoWallBackRight(cam, 9.58f, 17.8f, top, 7.8f, h, Color(0xFF161D70)) // COMMAND CENTER
    drawIsoWallBackRight(cam, 9.58f, 11.8f, top, 4.9f, h, Color(0xFFF7F0E8)) // MUSENG HQ / STAIRS
    drawIsoWallBackRight(cam, 9.58f, 6.0f, top, 4.7f, h, Color(0xFFDCE6FF))  // RUANG KERJA
    drawIsoWallBackRight(cam, 9.58f, 0.0f, top, 4.9f, h, Color(0xFFD1F4E2))  // SERVER LAB

    drawIsoWallBannerText(cam, 9.80f, 21.7f, top + 1.15f, "COMMAND CENTER", Color.White, isLeftWall = false, sizeFactor = 0.23f)
    drawIsoWallBannerText(cam, 9.80f, 14.2f, top + 1.15f, "MUSENG HQ", Color(0xFFDC2626), isLeftWall = false, sizeFactor = 0.22f)
    drawIsoWallBannerText(cam, 9.80f, 8.3f, top + 1.15f, "RUANG KERJA", Color(0xFF2563EB), isLeftWall = false, sizeFactor = 0.21f)
    drawIsoWallBannerText(cam, 9.80f, 2.5f, top + 1.15f, "SERVER LAB", Color(0xFF059669), isLeftWall = false, sizeFactor = 0.21f)

    drawWallDisplay(cam, 9.74f, 19.3f, top + 0.30f, width = 4.5f, height = 0.72f, bgColor = Color(0xFF0F1752), accentColor = Color(0xFF38BDF8), timeSec = timeSec)
    drawWallDisplay(cam, 9.74f, 13.1f, top + 0.42f, width = 2.0f, height = 0.66f, bgColor = Color(0xFF831843), accentColor = Color(0xFFF472B6), timeSec = timeSec)

    // Grand staircase ascending directly from Floor 1 Atrium (X=13.80) straight up-left to Floor 2 Skywalk doorway (X=9.60, Y=16.70..17.78)!
    drawIsoStaircase(
        cam = cam,
        x = 9.58f,
        y = 16.70f,
        zBottom = top,
        zTop = OfficeFloorPlan.L2_Z + OfficeFloorPlan.SLAB_H,
        width = 1.08f,
        length = 4.22f,
        steps = 11,
        alongX = true,
        reverse = true,
    )

    // --- KAMAR MANDI / TOILET (Spacious standalone restroom X=11.20..14.40, Y=11.95..16.55) ---
    drawToiletRoom(cam, top + 0.02f, selectedZone == OfficeZone.TOILET, timeSec)

    // --- COMMAND CENTER (Y = 17.9..25.4): 3 full dual-monitor PC workstations + Royal Navy Lounge Sofa! ---
    drawPcWorkstation(cam, 10.25f, 23.2f, top + 0.02f, facingRight = true, screenColor = Color(0xFF38BDF8), accentRgb = Color(0xFF6366F1))
    drawPcWorkstation(cam, 10.25f, 21.0f, top + 0.02f, facingRight = true, screenColor = Color(0xFF60A5FA), accentRgb = Color(0xFF38BDF8))
    drawPcWorkstation(cam, 10.25f, 18.8f, top + 0.02f, facingRight = true, screenColor = Color(0xFF818CF8), accentRgb = Color(0xFF10B981))
    drawIsoSofa(cam, 13.10f, 21.6f, top + 0.02f, 0.78f, 2.55f, Color(0xFF1E3A8A), backSide = "EAST")

    // --- RUANG KERJA (Y = 6.1..10.6): Bookshelf + 2 PC Workstations + Cozy Teal Sofa! ---
    drawIsoBookshelf(cam, 9.88f, 6.25f, top + 0.02f, length = 1.45f, height = 1.12f, isAlongX = false)
    drawPcWorkstation(cam, 10.25f, 8.95f, top + 0.02f, facingRight = true, screenColor = Color(0xFF14B8A6), accentRgb = Color(0xFF0EA5E9))
    drawPcWorkstation(cam, 10.25f, 7.20f, top + 0.02f, facingRight = true, screenColor = Color(0xFF38BDF8), accentRgb = Color(0xFF14B8A6))
    drawIsoSofa(cam, 13.10f, 7.35f, top + 0.02f, 0.78f, 2.25f, Color(0xFF0F766E), backSide = "EAST")

    // --- SERVER LAB (Y = 0.2..4.8): 4 black server racks + Sysadmin PC Workstation! ---
    for (r in 0..3) {
        drawIsoServerRack(cam, 10.05f, 0.65f + r * 0.96f, top + 0.02f, blinkTick = timeSec, seed = r)
    }
    drawPcWorkstation(cam, 12.15f, 1.85f, top + 0.02f, facingRight = true, deskColor = Color(0xFFE2E8F0), screenColor = Color(0xFF10B981), accentRgb = Color(0xFF10B981))

    // --- Low dividers framing ONLY the side bands along the Central Atrium (corridors remain wide open!) ---
    drawIsoWallBackRight(cam, 16.24f, 18.1f, top, 7.2f, h * 0.44f, Color(0xFFFAD3BA))
    drawIsoAcousticSlats(cam, 16.28f, 10.4f, top, length = 5.8f, height = h * 0.46f, isLeftWall = false, slatColor = Color(0xFFDDA96C), spacing = 0.28f)
    drawIndoorPlant(cam, 15.35f, 5.45f, top + 0.02f, scale = 0.92f)
    drawIndoorPlant(cam, 15.35f, 17.25f, top + 0.02f, scale = 0.92f)

    // --- KAFE LOUNGE (Y = 18.0..25.4): Steaming Espresso Bar + Caramel Lounge Sofa + Cafe Tables! ---
    drawIsoBox(cam, 16.85f, 21.85f, top + 0.02f, 0.90f, 2.50f, 0.56f, Color(0xFFE7D3B7), Color(0xFFB4814E), Color(0xFF8C5A34), Color(0x220F172A))
    drawIsoBox(cam, 17.05f, 22.35f, top + 0.58f, 0.48f, 0.62f, 0.40f, Color(0xFF334155), Color(0xFF1E293B), Color(0xFF0F172A))
    drawIsoBox(cam, 17.15f, 23.35f, top + 0.58f, 0.16f, 0.16f, 0.12f, Color(0xFFF8FAFC))
    drawCoffeeSteam(cam, 17.28f, 22.65f, top + 0.98f, timeSec)
    drawCoffeeSteam(cam, 17.22f, 23.42f, top + 0.74f, timeSec + 0.4f)
    drawIsoSofa(cam, 16.65f, 18.65f, top + 0.02f, 0.78f, 2.20f, Color(0xFFB45309), backSide = "WEST")
    drawIsoCafeTable(cam, 19.65f, 23.85f, top + 0.02f, Color(0xFF475569))
    drawIsoCafeTable(cam, 19.05f, 21.10f, top + 0.02f, Color(0xFF334155))
    drawIsoCafeTable(cam, 19.85f, 18.95f, top + 0.02f, Color(0xFF475569))
    drawIndoorPlant(cam, 20.85f, 24.75f, top + 0.02f, scale = 0.92f)

    // --- LOBBY UTAMA (Y = 10.2..16.6): Glass Conference Room + Reception Lounge Sofa! ---
    drawIsoGlassPartition(cam, 17.00f, 11.75f, top, 3.65f, 0f, 0.76f, isAlongX = true, tint = Color(0x30CBE5F7))
    drawIsoGlassPartition(cam, 17.00f, 15.55f, top, 3.65f, 0f, 0.76f, isAlongX = true, tint = Color(0x30CBE5F7))
    drawIsoGlassPartition(cam, 17.00f, 11.75f, top, 0f, 3.80f, 0.76f, isAlongX = false, tint = Color(0x30CBE5F7))
    drawIsoBox(cam, 18.00f, 12.60f, top + 0.02f, 1.65f, 2.10f, 0.40f, Color(0xFFFFFFFF), Color(0xFFE5E7EB), Color(0xFFD1D5DB), Color(0x220F172A))
    for (ci in 0..2) {
        drawIsoBox(cam, 17.55f, 12.85f + ci * 0.65f, top + 0.02f, 0.28f, 0.28f, 0.28f, Color(0xFF1E293B))
        drawIsoBox(cam, 19.82f, 12.85f + ci * 0.65f, top + 0.02f, 0.28f, 0.28f, 0.28f, Color(0xFF1E293B))
    }
    drawIsoSofa(cam, 16.95f, 10.45f, top + 0.02f, 2.40f, 0.72f, Color(0xFF64748B), backSide = "NORTH")
    drawIndoorPlant(cam, 20.85f, 15.95f, top + 0.02f, scale = 0.92f)

    // --- GRAND TURQUOISE SWIMMING POOL & SUN DECK (Y = 0.2..8.8) ---
    val isRain = weather == WeatherMode.HUJAN || weather == WeatherMode.BADAI
    val px = 16.65f
    val py = 0.85f
    val pdx = 3.70f
    val pdy = 5.75f
    drawIsoBox(cam, px - 0.18f, py - 0.18f, top, pdx + 0.36f, pdy + 0.36f, 0.07f, Color(0xFFF3F4F6), Color(0xFFE2E8F0), Color(0xFFCBD5E1))
    val waterTop = if (isRain) Color(0xFF0E7490) else Color(0xFF06B6D4)
    drawIsoBox(cam, px, py, top + 0.01f, pdx, pdy, 0.075f, waterTop.mixWith(Color(0xFF67E8F9), 0.30f), Color(0xFF0891B2), Color(0xFF0E7490))

    for (i in 0..5) {
        val wy = py + 0.55f + i * 0.94f
        val wave = sin((timeSec * 2.2f + i * 1.1f).toDouble()).toFloat() * 0.28f
        val a = cam.project(px + 0.40f + abs(wave), wy, top + 0.095f)
        val b = cam.project(px + pdx - 0.50f - abs(wave) * 0.5f, wy + 0.15f, top + 0.095f)
        drawLine(Color.White.copy(alpha = (if (cam.isNight) 0.16f else 0.36f) * cam.alpha), a, b, strokeWidth = 2.2f, cap = StrokeCap.Round)
    }
    if (isRain) {
        for (i in 0..3) {
            val rp = (timeSec * 1.4f + i * 0.27f) % 1.0f
            val rc = cam.project(px + 0.7f + i * 0.72f, py + 1.0f + i * 1.15f, top + 0.095f)
            val rx = cam.unit * (0.10f + rp * 0.36f)
            drawOval(Color.White.copy(alpha = (1f - rp) * 0.45f * cam.alpha), topLeft = Offset(rc.x - rx, rc.y - rx * 0.52f), size = Size(rx * 2f, rx * 1.04f), style = Stroke(width = 1.3f))
        }
    }
    val ladA = cam.project(px + pdx - 0.06f, py + 2.65f, top + 0.09f)
    val ladB = cam.project(px + pdx - 0.06f, py + 2.65f, top + 0.44f)
    drawLine(Color(0xFFE2E8F0).applyMood(cam), ladA, ladB, strokeWidth = 2.5f, cap = StrokeCap.Round)

    drawIsoLounger(cam, 20.62f, 1.35f, top + 0.02f, Color(0xFF06B6D4))
    drawIsoLounger(cam, 20.62f, 3.60f, top + 0.02f, Color(0xFF0284C7))
    drawIsoUmbrella(cam, 20.20f, 7.45f, top + 0.02f, Color(0xFF0284C7))

    chars.sortedBy { cam.depthOf(it.x, it.y) }.forEach { renderChar(it) }
}

/**
 * Spacious standalone Kamar Mandi / Toilet (X = 11.20..14.40, Y = 11.95..16.55) with breathing gap from stairs & Atrium:
 * - Pale aqua ceramic mosaic floor tiles
 * - Two roomy private stalls with porcelain toilets, tanks & translucent doors
 * - Double quartz vanity sink counter with chrome faucets & glowing mirror
 */
private fun DrawScope.drawToiletRoom(
    cam: IsoCamera,
    z: Float,
    isHighlighted: Boolean,
    timeSec: Float,
) {
    val rx = 11.20f
    val ry = 11.95f
    val rw = 3.20f
    val rd = 4.60f

    // Clean ceramic floor pad with crisp aqua mosaic accents
    val tileLight = if (isHighlighted) Color(0xFFE0F7FA) else Color(0xFFF0FDFA)
    val tileAlt = if (isHighlighted) Color(0xFFBAE6FD) else Color(0xFFD5F3EF)
    drawIsoBox(cam, rx, ry, z, rw, rd, 0.018f, tileLight, drawLeft = false, drawRight = false)
    for (tx in 0..5) {
        for (ty in 0..7) {
            if ((tx + ty) % 2 == 0) {
                drawIsoBox(
                    cam = cam,
                    x = rx + tx * (rw / 6f),
                    y = ry + ty * (rd / 8f),
                    z = z + 0.012f,
                    dx = rw / 6f,
                    dy = rd / 8f,
                    dz = 0.008f,
                    topColor = tileAlt,
                    drawLeft = false,
                    drawRight = false,
                )
            }
        }
    }

    // Porcelain privacy divider separating staircase & Kamar Mandi + banner
    drawIsoBox(cam, rx - 0.06f, ry, z, 0.08f, rd, 0.88f, Color(0xFFE0F2FE), Color(0xFFBAE6FD), Color(0xFF7DD3FC), Color(0x220F172A))
    drawIsoWallBannerText(cam, rx + 0.16f, ry + rd * 0.5f, z + 0.68f, "KAMAR MANDI", Color(0xFF0369A1), isLeftWall = false, sizeFactor = 0.18f)

    // Back wall partition at north (-Y) edge behind toilet tanks
    drawIsoBox(cam, rx, ry, z, rw, 0.09f, 0.88f, Color(0xFFF8FAFC), Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0x220F172A))

    // Center stall divider & side translucent stall frame
    drawIsoGlassPartition(cam, rx + rw * 0.50f, ry + 0.09f, z, 0f, 1.56f, 0.86f, isAlongX = false, tint = Color(0x48BAE6FD))
    drawIsoGlassPartition(cam, rx + rw, ry + 0.09f, z, 0f, 1.56f, 0.86f, isAlongX = false, tint = Color(0x48BAE6FD))
    // Semi-open stall front door leaves leaving entrance clear
    drawIsoGlassPartition(cam, rx + 0.12f, ry + 1.65f, z, 0.54f, 0f, 0.78f, isAlongX = true, tint = Color(0x557DD3FC))
    drawIsoGlassPartition(cam, rx + rw * 0.52f, ry + 1.65f, z, 0.54f, 0f, 0.78f, isAlongX = true, tint = Color(0x557DD3FC))

    // Helper to draw realistic porcelain toilet bowl + flush tank
    fun drawPorcelainToilet(tx: Float, ty: Float) {
        drawIsoShadowOval(cam, tx + 0.05f, ty + 0.05f, z + 0.02f, 0.28f, 0.32f, 0.15f)
        // Rear water cistern tank
        drawIsoBox(cam, tx - 0.20f, ty - 0.24f, z + 0.02f, 0.40f, 0.16f, 0.54f, Color(0xFFFFFFFF), Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0x220F172A))
        // Chrome dual-flush button
        drawIsoBox(cam, tx - 0.05f, ty - 0.18f, z + 0.56f, 0.10f, 0.06f, 0.028f, Color(0xFF94A3B8))
        // Bowl pedestal & oval seat
        drawIsoBox(cam, tx - 0.16f, ty - 0.06f, z + 0.02f, 0.32f, 0.34f, 0.28f, Color(0xFFFFFFFF), Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0x220F172A))
        val bowlCenter = cam.project(tx, ty + 0.10f, z + 0.31f)
        val bw = (cam.unit * 0.24f).coerceAtLeast(3.8f)
        drawOval(
            color = Color(0xFFBAE6FD).copy(alpha = 0.85f * cam.alpha),
            topLeft = Offset(bowlCenter.x - bw * 0.5f, bowlCenter.y - bw * 0.34f),
            size = Size(bw, bw * 0.68f),
        )
    }

    drawPorcelainToilet(12.00f, 12.48f)
    drawPorcelainToilet(13.60f, 12.48f)

    // Double Vanity Sink Counter along south side (Y = 15.75..16.32)
    val vx = 11.55f
    val vy = 15.75f
    val vw = 2.50f
    val vd = 0.54f
    drawIsoShadowOval(cam, vx + vw * 0.5f + 0.05f, vy + vd * 0.5f + 0.05f, z + 0.02f, vw * 0.52f, vd * 0.6f, 0.16f)
    // Vanity oak base cabinet + marble quartz top
    drawIsoBox(cam, vx, vy, z + 0.02f, vw, vd, 0.44f, Color(0xFF64748B), Color(0xFF475569), Color(0xFF334155))
    drawIsoBox(cam, vx - 0.04f, vy - 0.02f, z + 0.46f, vw + 0.08f, vd + 0.04f, 0.07f, Color(0xFFFFFFFF), Color(0xFFF1F5F9), Color(0xFFE2E8F0), Color(0x240F172A))

    // Recessed wash basins, chrome faucets, soap dispenser & illuminated mirror panel
    listOf(12.05f, 13.55f).forEachIndexed { idx, sx ->
        val basin = cam.project(sx, vy + 0.22f, z + 0.54f)
        val br = (cam.unit * 0.16f).coerceAtLeast(2.8f)
        drawOval(
            color = Color(0xFF7DD3FC).copy(alpha = 0.72f * cam.alpha),
            topLeft = Offset(basin.x - br, basin.y - br * 0.54f),
            size = Size(br * 2f, br * 1.08f),
        )
        // Curved chrome faucet spout
        drawIsoBox(cam, sx - 0.04f, vy + 0.36f, z + 0.53f, 0.08f, 0.08f, 0.16f, Color(0xFFCBD5E1))
        // Cute animated water droplet shimmer on sink #1/#2
        val drip = (timeSec * 1.4f + idx * 0.45f) % 1f
        val dPos = cam.project(sx, vy + 0.26f, z + 0.64f - drip * 0.11f)
        drawCircle(Color(0xFF38BDF8).copy(alpha = (1f - drip) * 0.65f * cam.alpha), radius = 1.8f, center = dPos)
    }

    // Backlit vanity mirror strip on south edge
    drawIsoBox(cam, vx + 0.10f, vy + vd - 0.05f, z + 0.54f, vw - 0.20f, 0.05f, 0.48f, Color(0xFFBAE6FD), Color(0xFFE0F2FE), Color(0xFF7DD3FC), Color(0x55FFFFFF))
    if (cam.isNight || isHighlighted) {
        val glow = cam.project(vx + vw * 0.5f, ry + rd * 0.5f, z + 0.60f)
        drawCircle(Color(0xFFBAE6FD).copy(alpha = (if (cam.isNight) 0.24f else 0.14f) * cam.alpha), radius = cam.unit * 1.35f, center = glow)
    }
}

