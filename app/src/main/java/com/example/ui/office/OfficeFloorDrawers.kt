package com.example.ui.office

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

/**
 * Single-floor modern architectural office blueprint (24.0 x 18.4):
 * - Perimeter mullioned glass curtain walls + outer slate planter trough
 * - Warm-ivory plaster interior partitions with blue & red accent doors
 * - Central vertical-slat walnut planter box overflowing with lush bushes
 * - Dedicated Ruangan Chill + Billiard + L-Sofa (front-west)
 * - Dedicated Ruangan Kopi + Marble Espresso Bar + Live Animated Barista (front-center)
 * - Outdoor west-terrace reflection lap pool for "Berenang"
 */
object OfficeFloorPlan {
    const val BASE_W = 24.0f
    const val BASE_D = 18.4f
    const val WORLD_X_MIN = -6.0f
    const val WORLD_X_MAX = BASE_W + 3.0f
    const val WORLD_Y_MIN = -3.0f
    const val WORLD_Y_MAX = BASE_D + 3.4f
    const val SLAB_H = 0.22f
    const val L1_Z = 0.0f
    const val L2_Z = 0.0f // single-floor architectural plan
    const val WALL_H = 1.48f

    // Ruangan Chill + Billiard + Sofa anchor (Front-West)
    const val BILLIARD_CENTER_X = 4.35f
    const val BILLIARD_CENTER_Y = 14.05f
    const val BILLIARD_TABLE_W = 2.65f
    const val BILLIARD_TABLE_D = 1.48f
    const val BILLIARD_EXCL_X_MIN = BILLIARD_CENTER_X - BILLIARD_TABLE_W * 0.5f - 0.34f
    const val BILLIARD_EXCL_X_MAX = BILLIARD_CENTER_X + BILLIARD_TABLE_W * 0.5f + 0.34f
    const val BILLIARD_EXCL_Y_MIN = BILLIARD_CENTER_Y - BILLIARD_TABLE_D * 0.5f - 0.34f
    const val BILLIARD_EXCL_Y_MAX = BILLIARD_CENTER_Y + BILLIARD_TABLE_D * 0.5f + 0.34f

    // Ruangan Kopi + Barista anchor (Front-Center)
    const val COFFEE_BAR_X = 11.90f
    const val COFFEE_BAR_Y = 13.30f
    const val BARISTA_X = 11.65f
    const val BARISTA_Y = 12.68f

    // Outdoor West Reflection Pool anchor
    const val POOL_CENTER_X = -3.12f
    const val POOL_CENTER_Y = 12.0f

    // 10 cozy rest daybeds tucked neatly into the quiet west nook (X=0.6..5.4, Y=6.2..11.2 & X=0.7..3.1, Y=0.8..5.0)
    val restRoomBedCoords: List<Pair<Float, Float>> = listOf(
        0.75f to 1.05f,
        1.85f to 1.05f,
        0.75f to 3.10f,
        1.85f to 3.10f,
        0.75f to 6.45f,
        1.85f to 6.45f,
        2.95f to 6.45f,
        0.75f to 8.95f,
        1.85f to 8.95f,
        2.95f to 8.95f,
    )

    fun boundsFor(zone: OfficeZone): ZoneBounds {
        val z = L1_Z + SLAB_H
        return when (zone) {
            OfficeZone.COMMAND -> ZoneBounds(15.2f, 22.8f, 6.4f, 11.2f, z)
            OfficeZone.KERJA -> ZoneBounds(10.2f, 22.8f, 1.2f, 5.2f, z)
            OfficeZone.SERVER -> ZoneBounds(3.8f, 6.0f, 1.8f, 5.0f, z)
            OfficeZone.TOILET -> ZoneBounds(6.8f, 9.0f, 2.2f, 5.0f, z)
            OfficeZone.KAFE -> ZoneBounds(9.0f, 15.2f, 14.3f, 17.5f, z)
            OfficeZone.LOBBY -> ZoneBounds(16.6f, 22.8f, 12.6f, 17.4f, z)
            OfficeZone.CHILL -> ZoneBounds(1.2f, 7.8f, 12.6f, 17.4f, z)
            OfficeZone.MUSIK -> ZoneBounds(4.0f, 5.9f, 6.6f, 11.0f, z)
            OfficeZone.GAME -> ZoneBounds(1.0f, 3.3f, 6.6f, 11.0f, z)
            OfficeZone.KOLAM -> ZoneBounds(-1.45f, -0.55f, 8.2f, 15.8f, z)
            OfficeZone.SEMUA -> ZoneBounds(11.4f, 19.6f, 8.2f, 16.0f, z)
        }
    }

    private data class NavNode(val id: Int, val x: Float, val y: Float)

    // Connected doorway & corridor waypoint graph (no straight edge crosses an interior ivory wall!)
    private val navNodes = listOf(
        NavNode(0, 1.85f, 4.65f),   // Rest nook center
        NavNode(1, 2.55f, 5.80f),   // Rest south doorway (Y=5.72)
        NavNode(2, 4.85f, 4.65f),   // Server room center
        NavNode(3, 5.05f, 5.80f),   // Server south doorway (Y=5.72)
        NavNode(4, 7.85f, 4.70f),   // Toilet sink zone
        NavNode(5, 7.85f, 5.82f),   // Toilet south doorway (Y=5.72)
        NavNode(6, 5.55f, 6.20f),   // West-north corridor corner
        NavNode(7, 5.80f, 10.65f),  // West mid hall (south of focus desk)
        NavNode(8, 2.50f, 10.65f),  // West quiet chill hall
        NavNode(9, 7.10f, 10.65f),  // Main mid hub west (below walnut planter)
        NavNode(10, 12.60f, 10.65f),// Central library corridor
        NavNode(11, 14.90f, 10.65f),// East hall junction (open between X=14.32..15.8)
        NavNode(12, 14.95f, 5.80f), // Workspace <-> East hall doorway (Y=5.72)
        NavNode(13, 15.20f, 4.65f), // Workspace south hall
        NavNode(14, 15.20f, 2.25f), // Workspace upper aisle
        NavNode(15, 19.80f, 4.65f), // Workspace east bench
        NavNode(16, 17.60f, 10.65f),// Command & meeting room aisle
        NavNode(17, 12.60f, 6.25f), // North planter bypass hall (east of walnut planter)
        NavNode(18, 7.05f, 11.80f), // Chill-Kafe doorway (Y=11.72, X=5.8..8.4)
        NavNode(19, 6.80f, 14.80f), // Chill room open east floor
        NavNode(20, 4.20f, 15.85f), // Chill front-south sofa walk
        NavNode(21, 14.90f, 11.80f),// Kafe-Lobby doorway (Y=11.72, X=14.0..15.8)
        NavNode(22, 14.90f, 14.90f),// Kafe east walk / Lobby archway
        NavNode(23, 11.65f, 15.10f),// Kafe barista front floor
        NavNode(24, 17.60f, 14.95f),// Lobby lounge center
        NavNode(25, 21.10f, 15.20f),// Lobby east lounge
    )

    private val navEdges: Map<Int, List<Int>> = mapOf(
        0 to listOf(1),
        1 to listOf(0, 6),
        2 to listOf(3),
        3 to listOf(2, 6),
        4 to listOf(5),
        5 to listOf(4, 6, 17),
        6 to listOf(1, 3, 5, 7),
        7 to listOf(6, 8, 9, 18),
        8 to listOf(7),
        9 to listOf(7, 10, 18),
        10 to listOf(9, 11, 17),
        11 to listOf(10, 12, 16, 17, 21),
        12 to listOf(11, 13, 17),
        13 to listOf(12, 14, 15),
        14 to listOf(13, 15),
        15 to listOf(13, 14),
        16 to listOf(11),
        17 to listOf(5, 10, 11, 12),
        18 to listOf(7, 9, 19, 23),
        19 to listOf(18, 20),
        20 to listOf(19),
        21 to listOf(11, 22),
        22 to listOf(21, 23, 24),
        23 to listOf(18, 22),
        24 to listOf(22, 25),
        25 to listOf(24),
    )

    private fun roomRegion(x: Float, y: Float): Int = when {
        x < 0f -> -1 // West pool terrace outside
        y < 5.72f -> when {
            x < 3.32f -> 0
            x < 6.32f -> 1
            x < 9.36f -> 2
            else -> 3
        }
        y < 11.72f -> when {
            x > 14.32f && y < 10.0f -> 5
            else -> 4
        }
        else -> when {
            x < 8.32f && y < 14.6f -> 6
            x > 15.72f && y < 14.4f -> 8
            x < 8.4f -> 6
            x > 15.75f -> 8
            else -> 7
        }
    }

    /**
     * Computes a corridor & doorway waypoint sequence from (fromX, fromY) to (toX, toY)
     * so characters walk naturally along hallways and doorways rather than cutting diagonally through walls.
     */
    fun findPath(fromX: Float, fromY: Float, toX: Float, toY: Float): List<Pair<Float, Float>> {
        if (fromX < 0f || toX < 0f) return listOf(toX to toY)
        val dx = toX - fromX
        val dy = toY - fromY
        if (dx * dx + dy * dy < 1.35f && roomRegion(fromX, fromY) == roomRegion(toX, toY)) {
            return listOf(toX to toY)
        }
        val startNode = navNodes.minByOrNull { (it.x - fromX) * (it.x - fromX) + (it.y - fromY) * (it.y - fromY) }
            ?: return listOf(toX to toY)
        val endNode = navNodes.minByOrNull { (it.x - toX) * (it.x - toX) + (it.y - toY) * (it.y - toY) }
            ?: return listOf(toX to toY)

        if (startNode.id == endNode.id) return listOf(toX to toY)

        // Shortest unweighted BFS path on doorway graph
        val visited = BooleanArray(navNodes.size)
        val parent = IntArray(navNodes.size) { -1 }
        val queue = ArrayDeque<Int>()
        visited[startNode.id] = true
        queue.addLast(startNode.id)
        var found = false
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            if (cur == endNode.id) {
                found = true
                break
            }
            for (nxt in navEdges[cur].orEmpty()) {
                if (!visited[nxt]) {
                    visited[nxt] = true
                    parent[nxt] = cur
                    queue.addLast(nxt)
                }
            }
        }
        if (!found) return listOf(toX to toY)

        val chain = mutableListOf<NavNode>()
        var c = endNode.id
        while (c != -1) {
            chain.add(navNodes[c])
            c = parent[c]
        }
        chain.reverse()

        val result = mutableListOf<Pair<Float, Float>>()
        for (i in chain.indices) {
            val node = chain[i]
            // Skip first node if character is already very close or already past it toward next node
            if (i == 0) {
                val distSq = (node.x - fromX) * (node.x - fromX) + (node.y - fromY) * (node.y - fromY)
                if (distSq < 0.35f) continue
            }
            result.add(node.x to node.y)
        }
        result.add(toX to toY)
        return result
    }

    fun pushOutsideBilliardTable(x: Float, y: Float): Pair<Float, Float> {
        if (x in BILLIARD_EXCL_X_MIN..BILLIARD_EXCL_X_MAX && y in BILLIARD_EXCL_Y_MIN..BILLIARD_EXCL_Y_MAX) {
            val dLeft = x - BILLIARD_EXCL_X_MIN
            val dRight = BILLIARD_EXCL_X_MAX - x
            val dTop = y - BILLIARD_EXCL_Y_MIN
            val dBot = BILLIARD_EXCL_Y_MAX - y
            return when (minOf(dLeft, dRight, dTop, dBot)) {
                dLeft -> BILLIARD_EXCL_X_MIN - 0.08f to y
                dRight -> BILLIARD_EXCL_X_MAX + 0.08f to y
                dTop -> x to BILLIARD_EXCL_Y_MIN - 0.08f
                else -> x to BILLIARD_EXCL_Y_MAX + 0.08f
            }
        }
        return x to y
    }

    private fun pushOutsideObstacles(x: Float, y: Float): Pair<Float, Float> {
        var cx = x
        var cy = y

        // Coffee counter solid block (X=9.25..14.25, Y=12.1..14.15)
        if (cx in 9.25f..14.25f && cy in 12.1f..14.15f) {
            cy = 14.32f
        }
        // Central walnut planter box (X=6.1..11.3, Y=6.2..9.45)
        if (cx in 6.0f..11.35f && cy in 6.15f..9.48f) {
            val dTop = cy - 6.15f
            val dBot = 9.48f - cy
            val dLeft = cx - 6.0f
            val dRight = 11.35f - cx
            when (minOf(dTop, dBot, dLeft, dRight)) {
                dTop -> cy = 6.02f
                dBot -> cy = 9.62f
                dLeft -> cx = 5.86f
                else -> cx = 11.50f
            }
        }
        // Command big conference table (X=16.5..21.5, Y=7.85..9.75)
        if (cx in 16.5f..21.5f && cy in 7.85f..9.75f) {
            val dTop = cy - 7.85f
            val dBot = 9.75f - cy
            if (dTop < dBot) cy = 7.72f else cy = 9.88f
        }
        // Horizontal wall segments at Y=5.72..5.90 (open doorways: 2.0..3.1, 4.6..5.6, 6.2..9.6, 14.4..16.2)
        if (cy in 5.54f..6.06f) {
            val inDoor = (cx in 2.05f..3.05f) || (cx in 4.55f..5.55f) || (cx in 6.35f..9.45f) || (cx in 14.45f..16.15f)
            if (!inDoor) {
                cy = if (cy < 5.80f) 5.50f else 6.10f
            }
        }
        // Horizontal wall segments at Y=11.72..11.90 (open doorways: 5.85..8.35, 14.05..15.75)
        if (cy in 11.54f..12.06f) {
            val inDoor = (cx in 5.90f..8.30f) || (cx in 14.10f..15.70f)
            if (!inDoor) {
                cy = if (cy < 11.80f) 11.50f else 12.10f
            }
        }
        // Vertical partition X=14.32 (Y=5.8..10.0)
        if (cx in 14.10f..14.62f && cy in 5.75f..10.05f) {
            cx = if (cx < 14.36f) 14.06f else 14.66f
        }
        // Vertical partition X=8.32 (Y=11.72..14.6)
        if (cx in 8.10f..8.62f && cy in 11.72f..14.62f) {
            cx = if (cx < 8.36f) 8.06f else 8.66f
        }
        // Vertical partition X=15.72 (Y=11.72..14.4)
        if (cx in 15.50f..16.02f && cy in 11.72f..14.42f) {
            cx = if (cx < 15.76f) 15.46f else 16.06f
        }
        // Keep safely inside glass building walls when indoors
        if (cx >= 0f) {
            cx = cx.coerceIn(0.45f, BASE_W - 0.55f)
            cy = cy.coerceIn(0.55f, BASE_D - 0.55f)
        }
        return cx to cy
    }

    fun keepInSafeWalkSpace(floor: Int, x: Float, y: Float): Pair<Float, Float> {
        val p1 = pushOutsideBilliardTable(x, y)
        return pushOutsideObstacles(p1.first, p1.second)
    }

    fun billiardSpotFor(slotIndex: Int): Pair<Float, Float> = when (slotIndex % 2) {
        0 -> (BILLIARD_CENTER_X - BILLIARD_TABLE_W * 0.5f - 0.42f) to BILLIARD_CENTER_Y
        else -> (BILLIARD_CENTER_X + BILLIARD_TABLE_W * 0.5f + 0.42f) to (BILLIARD_CENTER_Y + 0.14f)
    }

    fun coffeeSpotFor(slotIndex: Int): Pair<Float, Float> = when (slotIndex % 4) {
        0 -> 10.35f to 14.58f
        1 -> 11.65f to 14.62f
        2 -> 12.95f to 14.58f
        else -> 11.20f to 16.05f
    }

    fun waypointsFor(zone: OfficeZone): List<Pair<Float, Float>> = when (zone) {
        OfficeZone.COMMAND -> listOf(
            15.6f to 6.8f,
            22.2f to 6.8f,
            22.2f to 10.6f,
            15.6f to 10.6f,
        )
        OfficeZone.KERJA -> listOf(
            10.8f to 2.2f,
            15.8f to 2.2f,
            21.6f to 2.2f,
            21.6f to 4.9f,
            15.8f to 4.9f,
            10.8f to 4.9f,
        )
        OfficeZone.SERVER -> listOf(
            4.2f to 2.5f,
            5.6f to 2.5f,
            5.6f to 4.8f,
            4.2f to 4.8f,
        )
        OfficeZone.TOILET -> listOf(
            7.1f to 3.2f,
            8.7f to 3.2f,
            8.7f to 4.8f,
            7.1f to 4.8f,
        )
        OfficeZone.KAFE -> listOf(
            10.1f to 14.6f,
            12.8f to 14.6f,
            14.2f to 16.4f,
            10.2f to 16.4f,
        )
        OfficeZone.LOBBY -> listOf(
            17.2f to 13.0f,
            21.8f to 13.0f,
            21.8f to 16.6f,
            17.2f to 16.6f,
        )
        OfficeZone.CHILL -> listOf(
            1.6f to 13.1f,
            6.8f to 13.1f,
            6.8f to 16.4f,
            4.2f to 16.4f,
        )
        OfficeZone.MUSIK -> listOf(
            4.3f to 7.2f,
            5.6f to 7.2f,
            5.6f to 10.6f,
            4.3f to 10.6f,
        )
        OfficeZone.GAME -> listOf(
            1.2f to 8.0f,
            3.3f to 8.0f,
            3.3f to 10.8f,
            1.2f to 10.8f,
        )
        OfficeZone.KOLAM -> listOf(
            -1.2f to 8.5f,
            -1.2f to 12.0f,
            -1.2f to 15.2f,
        )
        OfficeZone.SEMUA -> listOf(
            12.6f to 10.6f,
            16.6f to 10.6f,
            18.0f to 14.8f,
            11.8f to 15.4f,
        )
    }

    fun swimLaneHeading(slotIndex: Int, timeSec: Float): Float =
        if (cos((timeSec * 0.56f + slotIndex * 2.1f).toDouble()) >= 0.0) 1f else -1f

    fun swimSpotFor(slotIndex: Int, timeSec: Float): Pair<Float, Float> {
        val laneX = when (slotIndex % 3) {
            0 -> -3.72f
            1 -> -3.12f
            else -> -2.52f
        }
        val t = sin((timeSec * 0.56f + slotIndex * 2.1f).toDouble()).toFloat()
        return laneX to (POOL_CENTER_Y + t * 3.1f)
    }

    fun toiletStallSpotFor(stallIndex: Int): Pair<Float, Float> = when (stallIndex % 2) {
        0 -> 7.18f to 1.65f
        else -> 8.62f to 1.65f
    }

    fun toiletSinkSpotFor(stallIndex: Int): Pair<Float, Float> = when (stallIndex % 2) {
        0 -> 7.20f to 4.55f
        else -> 8.60f to 4.55f
    }

    data class ChatSpot(val x: Float, val y: Float, val floor: Int, val partnerX: Float, val partnerY: Float)

    fun chatPairSpotFor(pairIndex: Int, isSecond: Boolean): ChatSpot {
        val pairs = listOf(
            // Kafe & Barista lounge chat
            (10.6f to 15.6f) to (11.7f to 15.9f),
            // Ruangan Chill & Billiard sofa chat
            (4.8f to 16.3f) to (5.9f to 16.5f),
            // Lobby Reception chat
            (17.8f to 14.6f) to (18.9f to 14.8f),
            // Command & Meeting corridor chat
            (16.4f to 10.6f) to (17.5f to 10.6f),
            // Central Library corridor chat
            (12.2f to 10.4f) to (13.3f to 10.5f),
        )
        val chosen = pairs[pairIndex % pairs.size]
        val a = chosen.first
        val b = chosen.second
        return if (!isSecond) {
            ChatSpot(a.first, a.second, 1, b.first, b.second)
        } else {
            ChatSpot(b.first, b.second, 1, a.first, a.second)
        }
    }

    fun restRoomBedFor(slotId: Int): SleepSpot {
        val idx = ((slotId - 1).coerceAtLeast(0)) % restRoomBedCoords.size
        val (bx, by) = restRoomBedCoords[idx]
        return SleepSpot(
            x = bx + 0.30f,
            y = by + 0.56f,
            z = L1_Z + SLAB_H + 0.20f,
            alongY = true,
        )
    }
}

/**
 * Shared synchronized billiard shot timeline (0..1 loop).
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
 * Realistic modern cutaway floor rendering entry point (kept named drawFloor1 for clean compatibility).
 * Matches the reference architectural isometric render:
 * - Warm-ivory plaster interior partitions with blue & red accent doors
 * - Perimeter dark-slate mullioned glass curtain walls
 * - Mixed concrete micro-cement & honey-oak plank hardwood floors
 * - Signature central vertical-slat walnut planter hub overflowing with lush bushes
 * - Ruangan Chill (Billiard + Plush L-Sofa + Rug + Coffee Table + Lamp)
 * - Ruangan Kopi (Oak/Marble Espresso Bar + Menu Board + Pastry Case + Live Animated Barista!)
 */
fun DrawScope.drawFloor1(
    cam: IsoCamera,
    selectedZone: OfficeZone,
    timeSec: Float,
    weather: WeatherMode,
    characters: List<SimCharacter>,
    renderCharacter: (SimCharacter) -> Unit,
) {
    val bw = OfficeFloorPlan.BASE_W
    val bd = OfficeFloorPlan.BASE_D
    val z = OfficeFloorPlan.L1_Z
    val top = z + OfficeFloorPlan.SLAB_H
    val h = OfficeFloorPlan.WALL_H

    val viewingFromBack = cos(cam.yawRad.toDouble()) < 0.0

    // 1. Main crisp architectural floor slab (warm ivory concrete edge)
    drawIsoBeveledSlab(
        cam = cam,
        x = 0f, y = 0f, z = z,
        dx = bw, dy = bd, dz = OfficeFloorPlan.SLAB_H,
        topColor = Color(0xFFF3F1EC),
        leftColor = Color(0xFFDCD8CE),
        rightColor = Color(0xFFC8C3B8),
        drawOverhangAo = false,
    )

    // 2. Mixed realistic interior floor finishes matching the reference architectural render
    // Mottled cool-grey micro-cement concrete: Open Workspace, Command/Meeting, Lobby, Server
    drawRealisticConcreteSlab(cam, 9.4f, 0.2f, top, 14.4f, 5.6f, seedBase = 11)
    drawRealisticConcreteSlab(cam, 14.4f, 5.8f, top, 9.4f, 6.0f, seedBase = 23)
    drawRealisticConcreteSlab(cam, 15.8f, 11.8f, top, 8.0f, 6.4f, seedBase = 37)
    drawRealisticConcreteSlab(cam, 3.4f, 0.2f, top, 3.0f, 5.6f, seedBase = 49)

    // Multi-tone natural honey-oak hardwood planks: Chill, Kafe, Central Library Corridor, West Studio
    drawRealisticOakPlankFloor(cam, 0.2f, 11.8f, top, 8.2f, 6.4f, seedBase = 71)
    drawRealisticOakPlankFloor(cam, 8.4f, 11.8f, top, 7.4f, 6.4f, seedBase = 83)
    drawRealisticOakPlankFloor(cam, 0.2f, 5.8f, top, 14.2f, 6.0f, seedBase = 97)

    // Pale terrazzo ceramic tiles: Toilet & Quiet Rest Nook
    drawTileFloor(cam, 6.4f, 0.2f, top, 3.0f, 5.6f, Color(0xFFE5E7EB)) // TOILET
    drawTileFloor(cam, 0.2f, 0.2f, top, 3.2f, 5.6f, Color(0xFFECEAE4)) // Rest nook

    // Volumetric architectural daylight shafts falling across interior floors
    val bShiftX = (cam.sunShiftX * 3.8f).coerceIn(-1.6f, 2.2f)
    val bShiftY = (cam.sunShiftY * 4.5f).coerceIn(1.2f, 3.4f)
    drawSunlightFloorBeam(cam, 10.6f, 0.4f, 4.2f, 0.1f, top + 0.017f, bShiftX, bShiftY, intensity = 0.14f)
    drawSunlightFloorBeam(cam, 16.8f, 0.4f, 4.6f, 0.1f, top + 0.017f, bShiftX, bShiftY, intensity = 0.13f)
    drawSunlightFloorBeam(cam, 16.2f, 6.2f, 5.2f, 0.1f, top + 0.017f, bShiftX, bShiftY, intensity = 0.11f)
    drawSunlightFloorBeam(cam, 1.4f, 12.6f, 5.2f, 0.1f, top + 0.017f, bShiftX * 0.7f, bShiftY * 0.75f, intensity = 0.12f)
    drawSunlightFloorBeam(cam, 16.8f, 12.4f, 4.8f, 0.1f, top + 0.017f, bShiftX * 0.7f, bShiftY * 0.8f, intensity = 0.12f)

    // Subtle zone focus highlight glow when selected from HUD
    if (selectedZone != OfficeZone.SEMUA) {
        val b = OfficeFloorPlan.boundsFor(selectedZone)
        if (selectedZone != OfficeZone.KOLAM) {
            drawIsoBox(
                cam, b.xMin - 0.3f, b.yMin - 0.3f, top + 0.012f,
                (b.xMax - b.xMin) + 0.6f, (b.yMax - b.yMin) + 0.6f, 0.012f,
                selectedZone.badgeColor.copy(alpha = 0.14f),
                drawLeft = false, drawRight = false,
            )
        }
    }

    // 3. Back Perimeter Anodized Curtain Glass Walls (rich blue-grey tint & chunky aluminum mullions!)
    if (!viewingFromBack) {
        drawArchitecturalCurtainWallX(cam, 0f, bw, 0f, top, h)
        drawArchitecturalCurtainWallY(cam, 0f, bd, 0f, top, h)
        // Far-right exterior dark charcoal architectural cladding wing matching reference
        drawMetalCladdingCorner(cam, bw - 0.16f, 0f, top, 0.22f, 2.35f, h)
    }

    // 4. Crisp Warm-Ivory Plaster Interior Partition Walls + Bold Accent Doors (with clear doorway openings!)
    val wallT = 0.18f
    // Divider line along Y = 5.72 separating back rooms from mid zone (doorway gaps: 2.05..3.05, 4.55..5.55, 6.2..9.6, 14.4..16.2)
    drawIvoryWallX(cam, 0.2f, 2.0f, 5.72f, top, h, wallT)
    drawAccentDoorX(cam, 2.05f, 5.72f, top, 0.90f, h * 0.85f, Color(0xFF2563EB)) // Cobalt blue doorframe accent
    drawIvoryWallX(cam, 3.1f, 4.5f, 5.72f, top, h, wallT)
    drawAccentDoorX(cam, 4.55f, 5.72f, top, 0.90f, h * 0.85f, Color(0xFFDC2626)) // Crimson red doorframe accent
    drawIvoryWallX(cam, 5.6f, 6.2f, 5.72f, top, h, wallT)
    drawIvoryWallX(cam, 9.6f, 14.35f, 5.72f, top, h, wallT, hasGlassStrip = true)
    // Open doorway at X=14.35..16.25 between Workspace and Command/Library corridor!
    drawIvoryWallX(cam, 16.25f, 23.6f, 5.72f, top, h, wallT, hasGlassStrip = true)

    // Back-wing vertical room dividers (Rest | Server | Toilet | Workspace)
    drawIvoryWallY(cam, 0.2f, 5.72f, 3.32f, top, h, wallT)
    drawIvoryWallY(cam, 0.2f, 5.72f, 6.32f, top, h, wallT)
    drawIvoryWallY(cam, 0.2f, 5.72f, 9.36f, top, h, wallT, hasGlassStrip = true)

    // Mid-wing divider separating Central Hub from Command/Meeting
    drawIvoryWallY(cam, 5.8f, 10.0f, 14.32f, top, h, wallT, hasGlassStrip = true)

    // Front divider along Y = 11.72 separating mid from Chill / Kafe / Lobby (open wide doorways!)
    drawIvoryWallX(cam, 0.2f, 5.8f, 11.72f, top, h, wallT)
    drawIvoryWallX(cam, 8.4f, 14.0f, 11.72f, top, h, wallT)
    drawIvoryWallX(cam, 15.8f, 23.6f, 11.72f, top, h, wallT, hasGlassStrip = true)
    drawAccentDoorX(cam, 21.8f, 11.72f, top, 0.92f, h * 0.85f, Color(0xFFDC2626)) // Red accent door!

    // Front vertical dividers: Chill | Kafe & Barista | Lobby
    drawIvoryWallY(cam, 11.72f, 14.6f, 8.32f, top, h, wallT)
    drawIvoryWallY(cam, 11.72f, 14.4f, 15.72f, top, h, wallT)

    // 5. Room Interiors & Architectural Furniture
    // --- A. Rest Nook (10 neat single daybeds along west quiet zone) ---
    OfficeFloorPlan.restRoomBedCoords.forEachIndexed { idx, (bx, by) ->
        drawIsoDaybed(
            cam = cam,
            x = bx, y = by, z = top + 0.01f,
            accentColor = if (idx % 2 == 0) Color(0xFF64748B) else Color(0xFF94A3B8),
            alongY = true,
        )
    }
    // Signature far-west interior lush green courtyard alcove next to the cobalt blue door
    drawIsoBox(cam, 0.30f, 4.68f, top + 0.01f, 1.32f, 0.92f, 0.42f, Color(0xFF475569), Color(0xFF334155), Color(0xFF1E293B))
    drawIsoBox(cam, 0.38f, 4.76f, top + 0.41f, 1.16f, 0.76f, 0.04f, Color(0xFF3A2E24))
    drawLushBushCluster(cam, 0.72f, 5.12f, top + 0.45f, 0.54f, timeSec + 0.4f)
    drawLushBushCluster(cam, 1.24f, 5.14f, top + 0.45f, 0.48f, timeSec + 1.2f)
    // Acoustic vertical oak slats on West Focus wall
    drawIsoAcousticSlats(cam, 0.26f, 6.2f, top + 0.02f, 4.9f, 1.15f, isLeftWall = false, slatColor = Color(0xFF9C7552))
    drawPcWorkstation(cam, 4.95f, 7.6f, top + 0.01f, facingRight = false, screenColor = Color(0xFF38BDF8))
    drawTallPalmPlanter(cam, 5.55f, 10.65f, top + 0.01f, scale = 0.88f, timeSec = timeSec + 2.0f)

    // --- B. Server & Tech Lab ---
    drawIsoServerRack(cam, 3.85f, 0.70f, top + 0.01f, timeSec, 0)
    drawIsoServerRack(cam, 4.85f, 0.70f, top + 0.01f, timeSec, 1)
    drawIsoServerRack(cam, 3.85f, 2.05f, top + 0.01f, timeSec, 2)
    drawCeramicPlanter(cam, 5.65f, 4.85f, top + 0.01f, 0.36f, 0.78f)

    // --- C. Toilet / Kamar Mandi ---
    drawModernRestroom(cam, 6.45f, 0.35f, top + 0.01f)

    // --- D. Open Workspace (KERJA) ---
    drawPresentationMonitor(cam, 12.2f, 0.26f, top + 0.56f, 2.15f, 0.72f, timeSec)
    drawPresentationMonitor(cam, 15.6f, 0.26f, top + 0.56f, 2.15f, 0.72f, timeSec + 1.4f)
    drawBlueprintBoard(cam, 19.2f, 0.26f, top + 0.48f, 2.4f, 0.80f, isLeftWall = true)
    // Back bench row of 4 crisp dual-monitor PC workstations with ergonomic swivel chairs
    for (i in 0..3) {
        drawPcWorkstation(cam, 10.4f + i * 2.8f, 1.25f, top + 0.01f, facingRight = false, screenColor = Color(0xFF38BDF8))
    }
    // Lower collaborative island bench
    for (i in 0..3) {
        drawPcWorkstation(cam, 10.4f + i * 2.8f, 3.55f, top + 0.01f, facingRight = false, deskColor = Color(0xFFF5F4F0), screenColor = Color(0xFF60A5FA))
    }
    drawTallPalmPlanter(cam, 22.85f, 1.25f, top + 0.01f, scale = 1.05f, timeSec = timeSec)

    // --- E. Signature Central L-Shaped Vertical-Slat Walnut Planter & Built-in Bench Hub! ---
    drawSignatureWalnutPlanterHub(cam, 6.2f, 6.30f, top + 0.01f, 5.0f, 3.05f, timeSec)

    // --- F. Central Library Chrome/White Open Shelving Rack & Collaborative Table ---
    drawChromeLibraryRack(cam, 11.45f, 6.10f, top + 0.01f, 2.60f, isAlongX = true)
    drawDetailedConferenceTable(cam, 12.1f, 10.3f, top + 0.01f, 2.6f, 0.92f, chairsPerSide = 2)

    // --- G. Command & Meeting Room ---
    drawBlueprintBoard(cam, 16.5f, 5.92f, top + 0.48f, 3.2f, 0.78f, isLeftWall = true)
    drawPresentationMonitor(cam, 20.6f, 5.92f, top + 0.50f, 2.0f, 0.74f, timeSec + 0.6f)
    drawDetailedConferenceTable(cam, 19.0f, 8.8f, top + 0.01f, 4.6f, 1.55f, chairsPerSide = 3)
    drawTallPalmPlanter(cam, 15.2f, 6.6f, top + 0.01f, scale = 1.12f, timeSec = timeSec + 0.7f)
    drawCeramicPlanter(cam, 22.8f, 6.6f, top + 0.01f, 0.44f, 1.02f)

    // --- H. Lobby & Executive Media Lounge ---
    drawIsoAreaRug(cam, 16.8f, 13.0f, top + 0.012f, 4.2f, 3.6f, Color(0xFFDCD8CE), Color(0xFFB8B2A6))
    drawIsoSofa(cam, 17.0f, 14.5f, top + 0.01f, 2.05f, 0.80f, Color(0xFF3F4650), backSide = "NORTH")
    drawIsoBox(cam, 17.35f, 15.65f, top + 0.01f, 1.35f, 0.72f, 0.28f, Color(0xFFF3EFE8), Color(0xFFE0DACF), Color(0xFFCFC8BC), Color(0x200F172A))
    drawLobbyTvConsole(cam, 21.45f, 13.8f, top + 0.01f)
    drawTallPalmPlanter(cam, 16.45f, 12.65f, top + 0.01f, scale = 1.08f, timeSec = timeSec + 1.4f)
    drawCeramicPlanter(cam, 22.75f, 17.25f, top + 0.01f, 0.46f, 1.06f)
    // Far-right vertical crimson red architectural accent door matching reference!
    drawIsoBox(cam, 23.62f, 14.9f, top, 0.14f, 0.92f, h * 0.88f, Color(0xFFDC2626), Color(0xFFC82820), Color(0xFF991B1B), Color(0x300F172A))

    // --- I. Ruangan Kopi + Espresso Bar + Menu Board + Live Animated Barista! (KAFE) ---
    drawCoffeeShopInterior(cam, top + 0.01f, timeSec)

    // --- J. Ruangan Chill + Billiard + Plush L-Sofa (CHILL) ---
    drawIsoAreaRug(cam, 1.05f, 12.35f, top + 0.012f, 6.65f, 5.25f, Color(0xFFE5DFD3), Color(0xFF64748B))
    drawChillSofaCorner(cam, 1.0f, 15.6f, top + 0.01f)
    drawCeramicPlanter(cam, 0.95f, 12.55f, top + 0.01f, 0.46f, 1.15f)
    drawCeramicPlanter(cam, 7.60f, 17.35f, top + 0.01f, 0.42f, 0.98f)
    // Standing warm floor lamp next to the chill sofa
    drawWarmFloorLamp(cam, 3.65f, 16.95f, top + 0.01f)

    // 6. Depth-sorted characters + Billiard Table + Barista NPC (solid occlusion!)
    val billiardDepth = cam.depthOf(OfficeFloorPlan.BILLIARD_CENTER_X, OfficeFloorPlan.BILLIARD_CENTER_Y)
    val baristaDepth = cam.depthOf(OfficeFloorPlan.BARISTA_X, OfficeFloorPlan.BARISTA_Y)
    val barCounterDepth = cam.depthOf(11.7f, 13.45f)

    val sortedChars = characters.sortedBy { cam.depthOf(it.x, it.y) }
    var drewBilliard = false
    var drewBarista = false
    var drewCounter = false

    for (sc in sortedChars) {
        val cd = cam.depthOf(sc.x, sc.y)
        if (!drewBarista && baristaDepth <= cd) {
            drawBaristaNpc(cam, OfficeFloorPlan.BARISTA_X, OfficeFloorPlan.BARISTA_Y, top + 0.01f, timeSec)
            drewBarista = true
        }
        if (!drewCounter && barCounterDepth <= cd) {
            drawCoffeeBarCounter(cam, top + 0.01f, timeSec)
            drewCounter = true
        }
        if (!drewBilliard && billiardDepth <= cd) {
            drawBilliardTable(cam, OfficeFloorPlan.BILLIARD_CENTER_X, OfficeFloorPlan.BILLIARD_CENTER_Y, top + 0.01f, timeSec)
            drewBilliard = true
        }
        renderCharacter(sc)
    }
    if (!drewBarista) drawBaristaNpc(cam, OfficeFloorPlan.BARISTA_X, OfficeFloorPlan.BARISTA_Y, top + 0.01f, timeSec)
    if (!drewCounter) drawCoffeeBarCounter(cam, top + 0.01f, timeSec)
    if (!drewBilliard) drawBilliardTable(cam, OfficeFloorPlan.BILLIARD_CENTER_X, OfficeFloorPlan.BILLIARD_CENTER_Y, top + 0.01f, timeSec)

    // Overhead sleek billiard pendant light bar (subtle floating accent line)
    drawBilliardLampBar(cam, OfficeFloorPlan.BILLIARD_CENTER_X, OfficeFloorPlan.BILLIARD_CENTER_Y, top + 1.48f)

    // 7. Front Perimeter Curtain Glass Walls + Stepped White Pillar Window Gallery (reference hero!)
    if (viewingFromBack) {
        drawArchitecturalCurtainWallX(cam, 0f, bw, 0f, top, h)
        drawArchitecturalCurtainWallY(cam, 0f, bd, 0f, top, h)
    } else {
        // Front-left signature white stucco wall with 7 vertical glass bays behind the 5-bush slate planter!
        drawArchitecturalCurtainWallX(cam, 0f, 1.4f, bd, top, h * 0.86f, isFront = true)
        drawWhitePillarWindowFacadeX(cam, 1.4f, 13.4f, bd - 0.12f, top, h * 0.86f, bayCount = 7)
        // Front-right glass curtain wall with warm oak base skirting strip matching reference!
        drawArchitecturalCurtainWallX(cam, 13.4f, bw, bd, top, h * 0.88f, isFront = true, oakBaseTrim = true)
        drawArchitecturalCurtainWallY(cam, 0f, bd, bw, top, h * 0.88f, isFront = true, oakBaseTrim = true)
    }

    // Rain shimmer on front glass sill during storm/rain
    if (weather == WeatherMode.HUJAN || weather == WeatherMode.BADAI) {
        drawLine(
            Color(0xFFBAE6FD).copy(alpha = 0.35f * cam.alpha),
            cam.project(0f, bd, top + h * 0.88f),
            cam.project(bw, bd, top + h * 0.88f),
            strokeWidth = 2.0f,
        )
    }
}

/**
 * Compatibility no-op so any lingering callers stay safe (campus is now a single crisp realistic floor).
 */
fun DrawScope.drawFloor2(
    cam: IsoCamera,
    selectedZone: OfficeZone,
    timeSec: Float,
    characters: List<SimCharacter>,
    renderCharacter: (SimCharacter) -> Unit,
) {
    // Single-floor architectural plan — everything renders in drawFloor1!
}

// =========================================================================
// Architectural Floor & Wall Helpers (Reference Glass-and-Ivory Style)
// =========================================================================

private fun DrawScope.drawConcreteFloor(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    dx: Float,
    dy: Float,
) {
    val base = if (cam.isNight) Color(0xFF3E4552) else Color(0xFFC5C9CE)
    drawIsoBox(cam, x, y, z, dx, dy, 0.012f, base, drawLeft = false, drawRight = false)
    val seam = (if (cam.isNight) Color(0xFF525C6C) else Color(0xFFAAB0B7)).copy(alpha = 0.35f * cam.alpha)
    var gx = x + 2f
    while (gx < x + dx) {
        drawLine(seam, cam.project(gx, y, z + 0.015f), cam.project(gx, y + dy, z + 0.015f), strokeWidth = 0.7f)
        gx += 2f
    }
    var gy = y + 2f
    while (gy < y + dy) {
        drawLine(seam, cam.project(x, gy, z + 0.015f), cam.project(x + dx, gy, z + 0.015f), strokeWidth = 0.7f)
        gy += 2f
    }
}

private fun DrawScope.drawOakPlankFloor(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    dx: Float,
    dy: Float,
) {
    val base = if (cam.isNight) Color(0xFF6B533B) else Color(0xFFCFA97D)
    drawIsoBox(cam, x, y, z, dx, dy, 0.012f, base, drawLeft = false, drawRight = false)
    val seam = (if (cam.isNight) Color(0xFF4A3826) else Color(0xFFB38B5E)).copy(alpha = 0.42f * cam.alpha)
    var gy = y + 0.75f
    while (gy < y + dy) {
        drawLine(seam, cam.project(x, gy, z + 0.015f), cam.project(x + dx, gy, z + 0.015f), strokeWidth = 0.65f)
        gy += 0.75f
    }
}

private fun DrawScope.drawTileFloor(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    dx: Float,
    dy: Float,
    color: Color,
) {
    val base = if (cam.isNight) color.shade(0.45f) else color
    drawIsoBox(cam, x, y, z, dx, dy, 0.012f, base, drawLeft = false, drawRight = false)
    val seam = Color(0xFF94A3B8).copy(alpha = 0.30f * cam.alpha)
    var gx = x + 1.0f
    while (gx < x + dx) {
        drawLine(seam, cam.project(gx, y, z + 0.015f), cam.project(gx, y + dy, z + 0.015f), strokeWidth = 0.6f)
        gx += 1.0f
    }
}

private fun DrawScope.drawCurtainGlassWallX(
    cam: IsoCamera,
    x0: Float,
    x1: Float,
    y: Float,
    z: Float,
    h: Float,
    isFront: Boolean = false,
) {
    val mullion = Color(0xFF475569).applyMood(cam)
    val topRail = Color(0xFF334155).applyMood(cam)
    val glassAlpha = (if (isFront) 0.16f else 0.25f) * cam.alpha
    val glass = (if (cam.isNight) Color(0xFF38BDF8) else Color(0xFF94A3B8)).copy(alpha = glassAlpha)

    // Low concrete/wood perimeter sill
    drawIsoBox(cam, x0, y - 0.05f, z, x1 - x0, 0.10f, 0.12f, Color(0xFFCBD5E1), Color(0xFF94A3B8), Color(0xFF64748B))
    // Translucent glass ribbon
    drawIsoQuad(
        cam.project(x0, y, z + 0.12f),
        cam.project(x1, y, z + 0.12f),
        cam.project(x1, y, z + h),
        cam.project(x0, y, z + h),
        fill = glass,
    )
    // Slim dark charcoal vertical mullions
    val step = 2.0f
    var gx = x0
    while (gx <= x1 + 0.01f) {
        drawLine(mullion, cam.project(gx.coerceAtMost(x1), y, z), cam.project(gx.coerceAtMost(x1), y, z + h), strokeWidth = 1.6f)
        gx += step
    }
    // Crisp dark top aluminum transom rail + subtle glazing glint
    drawLine(topRail, cam.project(x0, y, z + h), cam.project(x1, y, z + h), strokeWidth = 2.6f)
    drawLine(Color.White.copy(alpha = 0.22f * cam.alpha), cam.project(x0 + 0.4f, y, z + h * 0.72f), cam.project(x0 + 1.8f, y, z + h * 0.26f), strokeWidth = 1.4f)
}

private fun DrawScope.drawCurtainGlassWallY(
    cam: IsoCamera,
    y0: Float,
    y1: Float,
    x: Float,
    z: Float,
    h: Float,
    isFront: Boolean = false,
) {
    val mullion = Color(0xFF475569).applyMood(cam)
    val topRail = Color(0xFF334155).applyMood(cam)
    val glassAlpha = (if (isFront) 0.15f else 0.23f) * cam.alpha
    val glass = (if (cam.isNight) Color(0xFF38BDF8) else Color(0xFF94A3B8)).copy(alpha = glassAlpha)

    drawIsoBox(cam, x - 0.05f, y0, z, 0.10f, y1 - y0, 0.12f, Color(0xFFCBD5E1), Color(0xFF94A3B8), Color(0xFF64748B))
    drawIsoQuad(
        cam.project(x, y0, z + 0.12f),
        cam.project(x, y1, z + 0.12f),
        cam.project(x, y1, z + h),
        cam.project(x, y0, z + h),
        fill = glass,
    )
    val step = 2.0f
    var gy = y0
    while (gy <= y1 + 0.01f) {
        drawLine(mullion, cam.project(x, gy.coerceAtMost(y1), z), cam.project(x, gy.coerceAtMost(y1), z + h), strokeWidth = 1.6f)
        gy += step
    }
    drawLine(topRail, cam.project(x, y0, z + h), cam.project(x, y1, z + h), strokeWidth = 2.6f)
}

private fun DrawScope.drawIvoryWallX(
    cam: IsoCamera,
    x0: Float,
    x1: Float,
    y: Float,
    z: Float,
    h: Float,
    t: Float,
    hasGlassStrip: Boolean = false,
) {
    drawCastWallShadow(cam, x0, y, z + 0.014f, x1 - x0, t, h * 0.62f, strength = 0.14f)
    drawIsoAoSeam(cam, x0, y - 0.06f, z + 0.016f, x1 - x0, t + 0.20f, strength = 0.12f)
    drawIsoBox(
        cam = cam,
        x = x0, y = y, z = z,
        dx = x1 - x0, dy = t, dz = h,
        topColor = Color(0xFFF9F8F4),
        leftColor = Color(0xFFEDEAE2),
        rightColor = Color(0xFFDAD5C9),
        strokeColor = Color(0x1C0F172A),
    )
    if (hasGlassStrip && (x1 - x0) > 2.4f) {
        val wx = x0 + 0.7f
        val ww = (x1 - x0) - 1.4f
        val p0 = cam.project(wx, y + t + 0.01f, z + 0.36f)
        val p1 = cam.project(wx + ww, y + t + 0.01f, z + 0.36f)
        val p2 = cam.project(wx + ww, y + t + 0.01f, z + h - 0.22f)
        val p3 = cam.project(wx, y + t + 0.01f, z + h - 0.22f)
        val gBase = (if (cam.isNight) Color(0xFF38BDF8) else Color(0xFFBBD0E0)).copy(alpha = 0.46f * cam.alpha)
        val gHi = Color.White.copy(alpha = (if (cam.isNight) 0.16f else 0.52f) * cam.alpha)
        val frameCol = Color(0xFFCBD5E1).copy(alpha = 0.90f * cam.alpha)
        drawIsoQuad(
            p0, p1, p2, p3,
            fill = gBase,
            stroke = frameCol,
            strokeWidth = 1.4f,
            brush = Brush.linearGradient(colors = listOf(gBase, gHi, gBase), start = p0, end = p2),
        )
        // White architectural glass muntin bars dividing the window cleanly
        val mullions = (ww / 1.3f).toInt().coerceIn(1, 5)
        for (mi in 1..mullions) {
            val mx = wx + mi * (ww / (mullions + 1))
            drawLine(frameCol, cam.project(mx, y + t + 0.015f, z + 0.36f), cam.project(mx, y + t + 0.015f, z + h - 0.22f), strokeWidth = 1.25f)
        }
        drawLine(frameCol, cam.project(wx, y + t + 0.015f, z + h * 0.56f), cam.project(wx + ww, y + t + 0.015f, z + h * 0.56f), strokeWidth = 1.1f)
        // Sleek small black wall-mounted architectural spotlights above window header
        val spotCol = Color(0xFF1F2937).applyMood(cam)
        drawIsoBox(cam, wx + ww * 0.28f, y + t * 0.35f, z + h, 0.22f, 0.18f, 0.12f, spotCol, spotCol, spotCol, useGradient = false)
        drawIsoBox(cam, wx + ww * 0.72f, y + t * 0.35f, z + h, 0.22f, 0.18f, 0.12f, spotCol, spotCol, spotCol, useGradient = false)
    }
}

private fun DrawScope.drawIvoryWallY(
    cam: IsoCamera,
    y0: Float,
    y1: Float,
    x: Float,
    z: Float,
    h: Float,
    t: Float,
    hasGlassStrip: Boolean = false,
) {
    drawCastWallShadow(cam, x, y0, z + 0.014f, t, y1 - y0, h * 0.62f, strength = 0.14f)
    drawIsoAoSeam(cam, x - 0.06f, y0, z + 0.016f, t + 0.20f, y1 - y0, strength = 0.12f)
    drawIsoBox(
        cam = cam,
        x = x, y = y0, z = z,
        dx = t, dy = y1 - y0, dz = h,
        topColor = Color(0xFFF9F8F4),
        leftColor = Color(0xFFEDEAE2),
        rightColor = Color(0xFFDAD5C9),
        strokeColor = Color(0x1C0F172A),
    )
    if (hasGlassStrip && (y1 - y0) > 2.2f) {
        val wy = y0 + 0.65f
        val wd = (y1 - y0) - 1.3f
        drawIsoQuad(
            cam.project(x + t + 0.01f, wy, z + 0.42f),
            cam.project(x + t + 0.01f, wy + wd, z + 0.42f),
            cam.project(x + t + 0.01f, wy + wd, z + h - 0.26f),
            cam.project(x + t + 0.01f, wy, z + h - 0.26f),
            fill = (if (cam.isNight) Color(0xFF38BDF8) else Color(0xFFBBD0E0)).copy(alpha = 0.42f * cam.alpha),
            stroke = Color(0xFF94A3B8).copy(alpha = 0.7f * cam.alpha),
            strokeWidth = 1.1f,
        )
    }
}

private fun DrawScope.drawAccentDoorX(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    w: Float,
    h: Float,
    doorColor: Color,
) {
    drawIsoBox(
        cam = cam,
        x = x, y = y + 0.185f, z = z,
        dx = w, dy = 0.045f, dz = h,
        topColor = doorColor,
        leftColor = doorColor,
        rightColor = doorColor.shade(0.82f),
        strokeColor = Color(0x280F172A),
    )
}

// =========================================================================
// Centerpiece Walnut Vertical-Slat Planter Hub (Hero Reference Feature!)
// =========================================================================

private fun DrawScope.drawCentralWalnutPlanterHub(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    w: Float,
    d: Float,
    timeSec: Float,
) {
    drawCastWallShadow(cam, x, y, z + 0.004f, w, d, 0.92f, strength = 0.21f)
    drawIsoAoSeam(cam, x + 0.1f, y + 0.14f, z + 0.006f, w, d, strength = 0.18f)
    val oak = Color(0xFF9A6F47)
    val oakDark = Color(0xFF7D5634)
    val oakShade = Color(0xFF634328)
    // Solid warm walnut timber box
    drawIsoBox(cam, x, y, z, w, d, 0.92f, oak, oakDark, oakShade, Color(0x260F172A))
    // Crisp vertical timber slats along front (+Y) & right (+X) sides
    val slatCol = Color(0xFF52361F).copy(alpha = 0.48f * cam.alpha)
    var sx = x + 0.25f
    while (sx < x + w) {
        drawLine(slatCol, cam.project(sx, y + d + 0.01f, z + 0.02f), cam.project(sx, y + d + 0.01f, z + 0.90f), strokeWidth = 1.0f)
        sx += 0.26f
    }
    var sy = y + 0.25f
    while (sy < y + d) {
        drawLine(slatCol, cam.project(x + w + 0.01f, sy, z + 0.02f), cam.project(x + w + 0.01f, sy, z + 0.90f), strokeWidth = 1.0f)
        sy += 0.26f
    }
    // Rich soil bed inside top
    drawIsoBox(cam, x + 0.16f, y + 0.16f, z + 0.89f, w - 0.32f, d - 0.32f, 0.05f, Color(0xFF3E3228))
    // Dense overflowing multi-layered dark emerald foliage
    for (gx in 0..4) {
        for (gy in 0..2) {
            val bx = x + 0.65f + gx * 0.92f
            val by = y + 0.65f + gy * 0.94f
            drawLushBushCluster(cam, bx, by, z + 0.90f, 0.68f + ((gx + gy) % 2) * 0.10f, timeSec + gx * 0.4f + gy * 0.6f)
        }
    }
}

// =========================================================================
// Ruangan Kopi + Marble Espresso Bar + Menu Board + Live Animated Barista!
// =========================================================================

private fun DrawScope.drawCoffeeShopInterior(
    cam: IsoCamera,
    z: Float,
    timeSec: Float,
) {
    // Menu chalkboard mounted on back partition wall
    drawIsoBox(cam, 10.1f, 11.90f, z + 0.62f, 3.2f, 0.05f, 0.64f, Color(0xFF1F2937), Color(0xFF111827), Color(0xFF0F172A), Color(0xFF9C7552))
    drawIsoWallBannerText(cam, 11.7f, 11.98f, z + 0.94f, "KOPI MUSENG", Color(0xFFFDE68A), isLeftWall = true, sizeFactor = 0.24f)

    // Back wooden coffee cabinet + shelves behind barista
    drawIsoBox(cam, 9.5f, 11.96f, z, 4.3f, 0.48f, 0.48f, Color(0xFFFAF7F2), Color(0xFF9C7552), Color(0xFF7A5636), Color(0x200F172A))
    // Stacked ceramic mugs & coffee bean jars
    drawIsoBox(cam, 10.1f, 12.08f, z + 0.48f, 0.22f, 0.22f, 0.18f, Color.White)
    drawIsoBox(cam, 10.42f, 12.08f, z + 0.48f, 0.20f, 0.20f, 0.22f, Color(0xFF78350F))
    drawIsoBox(cam, 12.8f, 12.08f, z + 0.48f, 0.24f, 0.22f, 0.20f, Color(0xFFD6B98C))

    // Cozy café seating tables with wooden chairs (front-south of counter)
    drawIsoCafeTable(cam, 10.2f, 16.45f, z)
    drawIsoCafeTable(cam, 13.3f, 16.45f, z)
    drawCeramicPlanter(cam, 14.95f, 12.55f, z, 0.42f, 0.96f)
    drawCeramicPlanter(cam, 8.95f, 17.35f, z, 0.40f, 0.88f)
    if (timeSec < 0f) Unit
}

private fun DrawScope.drawCoffeeBarCounter(
    cam: IsoCamera,
    z: Float,
    timeSec: Float,
) {
    val bx = 9.4f
    val by = 13.1f
    val bw = 4.6f
    val bd = 0.86f
    // Warm oak slat base + crisp white marble countertop + directional floor cast shadow
    drawCastWallShadow(cam, bx, by, z + 0.004f, bw, bd, 0.64f, strength = 0.18f)
    drawIsoAoSeam(cam, bx + 0.06f, by + 0.10f, z + 0.006f, bw, bd, strength = 0.18f)
    drawIsoBox(cam, bx, by, z, bw, bd, 0.56f, Color(0xFF8E633D), Color(0xFF9C7552), Color(0xFF6B472B), Color(0x260F172A))
    drawIsoBox(cam, bx - 0.06f, by - 0.05f, z + 0.56f, bw + 0.12f, bd + 0.12f, 0.07f, Color(0xFFFDFCFA), Color(0xFFE7E5E0), Color(0xFFD6D3CD), Color(0x200F172A))

    // Vertical oak slats on front of espresso bar
    val slatCol = Color(0xFF52361F).copy(alpha = 0.45f * cam.alpha)
    var sx = bx + 0.25f
    while (sx < bx + bw) {
        drawLine(slatCol, cam.project(sx, by + bd + 0.01f, z + 0.03f), cam.project(sx, by + bd + 0.01f, z + 0.54f), strokeWidth = 0.95f)
        sx += 0.28f
    }

    // Chrome & matte-black commercial espresso machine + grinder
    drawIsoBox(cam, 10.65f, by + 0.14f, z + 0.63f, 0.78f, 0.50f, 0.36f, Color(0xFFD1D5DB), Color(0xFF1F2937), Color(0xFF9CA3AF), Color(0x300F172A))
    drawIsoBox(cam, 11.62f, by + 0.22f, z + 0.63f, 0.26f, 0.28f, 0.34f, Color(0xFF1E293B), Color(0xFF0F172A), Color(0xFF334155))
    // Freshly brewed ceramic espresso cups + rising animated steam wisps!
    drawIsoBox(cam, 12.15f, by + 0.36f, z + 0.63f, 0.14f, 0.14f, 0.11f, Color.White)
    drawCoffeeSteam(cam, 11.05f, by + 0.35f, z + 0.99f, timeSec)
    drawCoffeeSteam(cam, 12.22f, by + 0.42f, z + 0.78f, timeSec + 0.4f)

    // Glass pastry display case (croissants & muffins)
    drawIsoBox(cam, 12.75f, by + 0.12f, z + 0.63f, 0.96f, 0.56f, 0.34f, Color(0x55E0F2FE), Color(0x66CBD5E1), Color(0x4494A3B8), Color(0x88FFFFFF))
    drawIsoBox(cam, 12.92f, by + 0.26f, z + 0.66f, 0.24f, 0.20f, 0.10f, Color(0xFFD97706))
    drawIsoBox(cam, 13.28f, by + 0.26f, z + 0.66f, 0.24f, 0.20f, 0.10f, Color(0xFFB45309))

    // 3 sleek wooden bar stools tucked along front edge
    listOf(10.2f, 11.6f, 13.0f).forEach { stoolX ->
        drawIsoBox(cam, stoolX, by + bd + 0.22f, z, 0.30f, 0.30f, 0.36f, Color(0xFF78512E), Color(0xFF334155), Color(0xFF1E293B))
    }

    // Subtle warm pendant lights hovering above coffee counter + soft bounce glow
    listOf(10.4f, 11.8f, 13.2f).forEach { lx ->
        val pTop = cam.project(lx, by + 0.42f, z + 1.55f)
        val pBulb = cam.project(lx, by + 0.42f, z + 1.32f)
        drawLine(Color(0xFF1E293B).copy(alpha = 0.75f * cam.alpha), pTop, pBulb, strokeWidth = 1.2f)
        val glowR = (cam.unit * (if (cam.isNight) 1.05f else 0.58f)).coerceAtLeast(10f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFDE68A).copy(alpha = (if (cam.isNight) 0.28f else 0.14f) * cam.alpha), Color.Transparent),
                center = pBulb,
                radius = glowR,
            ),
            radius = glowR,
            center = pBulb,
        )
        drawCircle(Color(0xFFFDE68A).copy(alpha = (if (cam.isNight) 0.95f else 0.80f) * cam.alpha), radius = (cam.unit * 0.088f).coerceAtLeast(2.8f), center = pBulb)
    }
}

/**
 * Live animated Blender-shaded 3D NPC Barista wearing a dark espresso apron behind the coffee counter!
 */
private fun DrawScope.drawBaristaNpc(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    timeSec: Float,
) {
    val swayX = sin((timeSec * 0.8f).toDouble()).toFloat() * 0.32f
    val bx = x + swayX
    val breath = sin((timeSec * 2.4f).toDouble()).toFloat() * 0.012f
    val armWave = sin((timeSec * 3.8f).toDouble()).toFloat() * 0.09f

    val pelvis = cam.project(bx, y, z + 0.44f)
    val waist = cam.project(bx, y, z + 0.55f + breath * 0.5f)
    val shoulder = cam.project(bx, y, z + 0.76f + breath)
    val neck = cam.project(bx, y, z + 0.84f + breath)
    val head = cam.project(bx, y, z + 0.94f + breath)
    val lHand = cam.project(bx - 0.15f, y + 0.24f, z + 0.64f + armWave)
    val rHand = cam.project(bx + 0.15f, y + 0.22f, z + 0.64f - armWave)

    val shirtCol = Color(0xFFF8FAFC).applyMood(cam)
    val shirtLit = Color.White.applyMood(cam)
    val shirtShade = Color(0xFFCBD5E1).applyMood(cam)
    val apronCol = Color(0xFF4E342E).applyMood(cam)
    val apronShade = Color(0xFF2B1B17).applyMood(cam)
    val skin = Color(0xFFF1C27D).applyMood(cam)
    val skinShade = skin.shade(0.82f)
    val hair = Color(0xFF1F2937).applyMood(cam)
    val legCol = Color(0xFF1E293B).applyMood(cam)

    val shHalfW = (cam.unit * 0.110f).coerceAtLeast(2.6f)
    val hipHalfW = (cam.unit * 0.078f).coerceAtLeast(2.0f)

    // Shadow & 3D capsule legs
    drawDirectionalShadow(cam, bx, y, z + 0.01f, 0.36f, 0.22f, alpha = 0.20f, shiftScale = 0.6f)
    val legW = (cam.unit * 0.072f).coerceAtLeast(2.0f)
    drawLine(legCol.shade(0.75f), pelvis, cam.project(bx - 0.08f, y, z + 0.02f), strokeWidth = legW, cap = StrokeCap.Round)
    drawLine(legCol, pelvis, cam.project(bx + 0.08f, y, z + 0.02f), strokeWidth = legW, cap = StrokeCap.Round)

    // Sculpted 3D shirt torso + dark espresso apron polygon with horizontal cylindrical shading
    val torsoPath = Path().apply {
        moveTo(shoulder.x - shHalfW, shoulder.y + 1f)
        lineTo(shoulder.x + shHalfW, shoulder.y + 1f)
        lineTo(waist.x + hipHalfW * 0.96f, waist.y + 1f)
        lineTo(pelvis.x + hipHalfW * 1.05f, pelvis.y + 2f)
        lineTo(pelvis.x - hipHalfW * 1.05f, pelvis.y + 2f)
        lineTo(waist.x - hipHalfW * 0.96f, waist.y + 1f)
        close()
    }
    drawPath(
        torsoPath,
        brush = Brush.horizontalGradient(
            colors = listOf(shirtLit, shirtCol, shirtShade),
            startX = shoulder.x - shHalfW,
            endX = shoulder.x + shHalfW,
        ),
    )
    val apronTopY = shoulder.y + (pelvis.y - shoulder.y) * 0.25f
    val apronBotY = pelvis.y + legW * 0.7f
    val apronPath = Path().apply {
        moveTo(shoulder.x - shHalfW * 0.62f, apronTopY)
        lineTo(shoulder.x + shHalfW * 0.62f, apronTopY)
        lineTo(pelvis.x + hipHalfW * 1.02f, apronBotY)
        lineTo(pelvis.x - hipHalfW * 1.02f, apronBotY)
        close()
    }
    drawPath(
        apronPath,
        brush = Brush.horizontalGradient(
            colors = listOf(apronCol.mixWith(Color.White, 0.10f), apronCol, apronShade),
            startX = shoulder.x - shHalfW * 0.8f,
            endX = shoulder.x + shHalfW * 0.8f,
        ),
    )

    // Active brewing 3D shaded arms & hands
    val armW = (cam.unit * 0.052f).coerceAtLeast(1.6f)
    val lSh = Offset(shoulder.x - shHalfW * 0.88f, shoulder.y + 2f)
    val rSh = Offset(shoulder.x + shHalfW * 0.88f, shoulder.y + 2f)
    drawLine(shirtShade, lSh, lHand, strokeWidth = armW, cap = StrokeCap.Round)
    drawLine(shirtLit, lSh, lHand, strokeWidth = armW * 0.56f, cap = StrokeCap.Round)
    drawLine(shirtCol, rSh, rHand, strokeWidth = armW, cap = StrokeCap.Round)
    drawLine(shirtLit, rSh, rHand, strokeWidth = armW * 0.56f, cap = StrokeCap.Round)
    drawCircle(skin, radius = armW * 0.50f, center = lHand)
    drawCircle(skin, radius = armW * 0.50f, center = rHand)

    // Neck + Radial-shaded 3D spherical head + eyes + green cafe cap visor
    drawLine(skinShade, Offset(neck.x, shoulder.y + 1f), head, strokeWidth = (cam.unit * 0.054f).coerceAtLeast(1.4f), cap = StrokeCap.Round)
    val hr = (cam.unit * 0.088f).coerceAtLeast(2.8f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(skin.mixWith(Color.White, 0.18f), skin, skinShade),
            center = Offset(head.x - hr * 0.28f, head.y - hr * 0.28f),
            radius = hr * 1.25f,
        ),
        radius = hr,
        center = head,
    )
    drawCircle(Color(0xFF0F172A).copy(alpha = 0.78f * cam.alpha), radius = (hr * 0.14f).coerceAtLeast(0.8f), center = Offset(head.x - hr * 0.24f, head.y + hr * 0.02f))
    drawCircle(Color(0xFF0F172A).copy(alpha = 0.78f * cam.alpha), radius = (hr * 0.14f).coerceAtLeast(0.8f), center = Offset(head.x + hr * 0.24f, head.y + hr * 0.02f))
    drawArc(hair, startAngle = 180f, sweepAngle = 180f, useCenter = true, topLeft = Offset(head.x - hr * 1.04f, head.y - hr * 1.04f), size = Size(hr * 2.08f, hr * 1.45f))
    val capCol = Color(0xFF15803D).applyMood(cam)
    drawArc(capCol, startAngle = 185f, sweepAngle = 170f, useCenter = true, topLeft = Offset(head.x - hr * 1.06f, head.y - hr * 1.12f), size = Size(hr * 2.12f, hr * 1.15f))
    drawLine(capCol.mixWith(Color.White, 0.22f), Offset(head.x - hr * 0.9f, head.y - hr * 0.42f), Offset(head.x + hr * 1.18f, head.y - hr * 0.36f), strokeWidth = (hr * 0.34f).coerceAtLeast(2.0f), cap = StrokeCap.Round)

    // Minimal "Barista" micro badge
    drawIntoCanvas { canvas ->
        val tSize = (cam.unit * 0.22f).coerceIn(8.5f, 11.5f)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textSize = tSize
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            textAlign = android.graphics.Paint.Align.CENTER
            color = 0xFFFFFFFF.toInt()
        }
        val tw = paint.measureText("Barista")
        val bg = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xD978350F.toInt()
        }
        val ly = head.y - hr * 2.2f
        val bh = tSize + 6f
        canvas.nativeCanvas.drawRoundRect(
            android.graphics.RectF(head.x - tw * 0.5f - 6f, ly - bh * 0.5f, head.x + tw * 0.5f + 6f, ly + bh * 0.5f),
            bh * 0.5f, bh * 0.5f, bg,
        )
        canvas.nativeCanvas.drawText("Barista", head.x, ly + tSize * 0.34f, paint)
    }
}

// =========================================================================
// Ruangan Chill: Plush L-Shaped Sofa + Walnut Coffee Table + Floor Lamp
// =========================================================================

private fun DrawScope.drawChillSofaCorner(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
) {
    // Cast sun shadows beneath L-sofa & coffee table
    drawCastWallShadow(cam, x, y + 0.8f, z + 0.006f, 2.35f, 0.82f, 0.42f, strength = 0.16f)
    drawCastWallShadow(cam, x, y - 0.55f, z + 0.006f, 0.82f, 1.45f, 0.42f, strength = 0.16f)
    // Charcoal & caramel L-shaped lounge sofa
    drawIsoSofa(cam, x, y + 0.8f, z, 2.35f, 0.82f, Color(0xFF374151), backSide = "SOUTH")
    drawIsoSofa(cam, x, y - 0.55f, z, 0.82f, 1.45f, Color(0xFFB45309), backSide = "WEST")
    // Low walnut coffee table with coffee mugs
    drawCastWallShadow(cam, x + 1.15f, y - 0.20f, z + 0.006f, 1.12f, 0.72f, 0.26f, strength = 0.14f)
    drawIsoBox(cam, x + 1.15f, y - 0.20f, z, 1.12f, 0.72f, 0.26f, Color(0xFF8C5E35), Color(0xFF6E4725), Color(0xFF53351C), Color(0x220F172A))
    drawIsoBox(cam, x + 1.40f, y + 0.05f, z + 0.26f, 0.14f, 0.14f, 0.10f, Color.White)
    drawIsoBox(cam, x + 1.85f, y + 0.15f, z + 0.26f, 0.26f, 0.20f, 0.03f, Color(0xFFFDE68A))
}

private fun DrawScope.drawWarmFloorLamp(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
) {
    drawDirectionalShadow(cam, x, y, z + 0.01f, 0.24f, 0.18f, alpha = 0.16f, shiftScale = 0.5f)
    val base = cam.project(x, y, z)
    val shade = cam.project(x, y, z + 1.12f)
    drawLine(Color(0xFF334155).applyMood(cam), base, shade, strokeWidth = 2.0f)
    val glowR = (cam.unit * (if (cam.isNight) 1.25f else 0.55f)).coerceAtLeast(10f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFDE68A).copy(alpha = (if (cam.isNight) 0.30f else 0.14f) * cam.alpha), Color.Transparent),
            center = shade,
            radius = glowR,
        ),
        radius = glowR,
        center = shade,
    )
    drawCircle(Color(0xFFFEF3C7).applyMood(cam), radius = (cam.unit * 0.16f).coerceAtLeast(4.5f), center = shade)
}

private fun DrawScope.drawBilliardLampBar(
    cam: IsoCamera,
    cx: Float,
    cy: Float,
    z: Float,
) {
    val p0 = cam.project(cx - 0.9f, cy, z)
    val p1 = cam.project(cx + 0.9f, cy, z)
    drawLine(Color(0xFF1F2937).copy(alpha = 0.78f * cam.alpha), p0, p1, strokeWidth = 3.6f, cap = StrokeCap.Round)
    drawLine(Color(0xFFFEF08A).copy(alpha = 0.85f * cam.alpha), p0, p1, strokeWidth = 1.6f, cap = StrokeCap.Round)
}

// =========================================================================
// Meeting Table, Displays, Pinboards, Restroom & Lobby Console
// =========================================================================

private fun DrawScope.drawWhiteConferenceTable(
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
    drawIsoShadowOval(cam, cx + 0.06f, cy + 0.08f, z + 0.01f, w * 0.56f, d * 0.62f, 0.18f)
    // Dark steel trestle legs
    drawIsoBox(cam, x + 0.35f, y + 0.2f, z, 0.14f, d - 0.4f, 0.38f, Color(0xFF475569))
    drawIsoBox(cam, x + w - 0.49f, y + 0.2f, z, 0.14f, d - 0.4f, 0.38f, Color(0xFF475569))
    // Crisp matte cream conference slab
    drawIsoBox(cam, x, y, z + 0.38f, w, d, 0.06f, Color(0xFFFAF7F2), Color(0xFFE7E2D8), Color(0xFFD6CFC3), Color(0x200F172A))
    // Laptops & notebooks on tabletop
    for (i in 0 until chairsPerSide) {
        val lx = x + 0.55f + i * ((w - 1.1f) / chairsPerSide.coerceAtLeast(1))
        drawIsoBox(cam, lx, y + 0.16f, z + 0.44f, 0.34f, 0.22f, 0.03f, Color(0xFF334155))
        drawIsoBox(cam, lx + 0.2f, y + d - 0.36f, z + 0.44f, 0.28f, 0.20f, 0.02f, Color(0xFFF59E0B))
        // Ergonomic dark chairs along north & south sides
        drawIsoBox(cam, lx, y - 0.44f, z, 0.36f, 0.36f, 0.42f, Color(0xFF1F2937), Color(0xFF334155), Color(0xFF111827))
        drawIsoBox(cam, lx, y + d + 0.10f, z, 0.36f, 0.36f, 0.42f, Color(0xFF1F2937), Color(0xFF334155), Color(0xFF111827))
    }
}

private fun DrawScope.drawWallPresentationScreen(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    w: Float,
    h: Float,
    timeSec: Float,
) {
    val glow = (0.78f + sin(timeSec.toDouble()).toFloat() * 0.12f).coerceIn(0.65f, 0.95f)
    drawIsoBox(
        cam = cam,
        x = x, y = y, z = z,
        dx = w, dy = 0.06f, dz = h,
        topColor = Color(0xFF1E293B),
        leftColor = Color(0xFF3B82F6).copy(alpha = glow),
        rightColor = Color(0xFF1E3A8A),
        strokeColor = Color(0xFF0F172A),
    )
}

private fun DrawScope.drawPinboardWall(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    w: Float,
    h: Float,
) {
    drawIsoBox(cam, x, y, z, w, 0.05f, h, Color(0xFFF8FAFC), Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0x330F172A))
    // Subtle note cards on pinboard
    val colors = listOf(Color(0xFFBFDBFE), Color(0xFFFEF08A), Color(0xFFBBF7D0), Color(0xFFFECDD3))
    for (i in 0..3) {
        drawIsoBox(cam, x + 0.22f + i * (w * 0.22f), y + 0.055f, z + 0.20f + (i % 2) * 0.16f, 0.36f, 0.02f, 0.26f, colors[i])
    }
}

private fun DrawScope.drawLobbyTvConsole(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
) {
    drawCastWallShadow(cam, x, y, z + 0.005f, 0.56f, 1.85f, 0.38f, strength = 0.16f)
    // Modern matte white TV media console with dark recessed cabinet seams
    drawIsoBox(cam, x, y, z, 0.58f, 1.88f, 0.38f, Color(0xFFFAF8F4), Color(0xFFE7E5E0), Color(0xFFD1D5DB), Color(0x280F172A))
    drawLine(Color(0xFF94A3B8).copy(alpha = 0.55f * cam.alpha), cam.project(x + 0.59f, y + 0.62f, z + 0.04f), cam.project(x + 0.59f, y + 0.62f, z + 0.34f), 0.9f)
    drawLine(Color(0xFF94A3B8).copy(alpha = 0.55f * cam.alpha), cam.project(x + 0.59f, y + 1.24f, z + 0.04f), cam.project(x + 0.59f, y + 1.24f, z + 0.34f), 0.9f)
    // Tiny white ceramic vase & dark soundbar
    drawIsoBox(cam, x + 0.16f, y + 0.08f, z + 0.38f, 0.16f, 0.16f, 0.22f, Color(0xFFF3F4F6), Color(0xFFE2E8F0), Color(0xFFCBD5E1))
    drawIsoBox(cam, x + 0.24f, y + 0.42f, z + 0.38f, 0.14f, 1.00f, 0.06f, Color(0xFF1F2937), Color(0xFF0F172A), Color(0xFF111827))
    // Sleek dark flat-screen TV monitor with glossy reflection
    drawIsoBox(cam, x + 0.16f, y + 0.24f, z + 0.45f, 0.09f, 1.38f, 0.72f, Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF0F172A), Color(0xFF334155))
    drawLine(Color.White.copy(alpha = 0.18f * cam.alpha), cam.project(x + 0.15f, y + 0.36f, z + 1.08f), cam.project(x + 0.15f, y + 0.88f, z + 0.56f), strokeWidth = 1.6f)
}

private fun DrawScope.drawModernRestroom(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
) {
    // 2 clean ceramic stalls along north wall
    drawIsoBox(cam, x + 1.42f, y, z, 0.10f, 2.2f, 1.25f, Color(0xFFE5E7EB), Color(0xFFF3F4F6), Color(0xFFD1D5DB))
    // Porcelain toilets
    listOf(x + 0.45f, x + 1.92f).forEach { tx ->
        drawIsoBox(cam, tx, y + 0.28f, z, 0.44f, 0.56f, 0.34f, Color.White, Color(0xFFF1F5F9), Color(0xFFE2E8F0), Color(0x220F172A))
    }
    // Vanity sink counter + mirror on west wall
    drawIsoBox(cam, x + 0.20f, y + 3.45f, z, 2.4f, 0.58f, 0.52f, Color(0xFFF3F4F6), Color(0xFFE5E7EB), Color(0xFFD1D5DB))
    drawIsoBox(cam, x + 0.55f, y + 3.60f, z + 0.52f, 0.52f, 0.34f, 0.04f, Color(0xFFBAE6FD))
    drawIsoBox(cam, x + 1.65f, y + 3.60f, z + 0.52f, 0.52f, 0.34f, 0.04f, Color(0xFFBAE6FD))
}

// =========================================================================
// Shared Detailed Props & Animated Characters (preserved crisp animations!)
// =========================================================================

private fun DrawScope.drawPcWorkstation(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    facingRight: Boolean = true,
    deskColor: Color = Color(0xFFF8FAFC),
    screenColor: Color = Color(0xFF38BDF8),
    accentRgb: Color = Color(0xFF10B981),
) {
    val w = if (facingRight) 0.62f else 1.24f
    val d = if (facingRight) 1.24f else 0.62f

    drawIsoShadowOval(cam, x + w * 0.5f + 0.04f, y + d * 0.5f + 0.04f, z + 0.01f, w * 0.56f, d * 0.56f, 0.14f)
    val legCol = Color(0xFF475569)
    drawIsoBox(cam, x + 0.05f, y + 0.05f, z, 0.05f, 0.05f, 0.36f, legCol)
    drawIsoBox(cam, x + w - 0.10f, y + 0.05f, z, 0.05f, 0.05f, 0.36f, legCol)
    drawIsoBox(cam, x + 0.05f, y + d - 0.10f, z, 0.05f, 0.05f, 0.36f, legCol)
    drawIsoBox(cam, x + w - 0.10f, y + d - 0.10f, z, 0.05f, 0.05f, 0.36f, legCol)
    drawIsoBox(cam, x, y, z + 0.36f, w, d, 0.05f, deskColor, deskColor.shade(0.90f), deskColor.shade(0.80f), Color(0x200F172A))

    if (facingRight) {
        drawIsoBox(cam, x + 0.10f, y + 0.32f, z + 0.41f, 0.05f, 0.34f, 0.28f, Color(0xFF0F172A), Color(0xFF1E293B), screenColor)
        drawIsoBox(cam, x + 0.10f, y + 0.72f, z + 0.41f, 0.05f, 0.34f, 0.28f, Color(0xFF0F172A), Color(0xFF1E293B), screenColor.mixWith(Color(0xFF818CF8), 0.35f))
        drawErgonomicOfficeChair(cam, x + w + 0.26f, y + d * 0.5f, z, facingY = -1f)
    } else {
        drawIsoBox(cam, x + 0.26f, y + 0.09f, z + 0.41f, 0.34f, 0.05f, 0.28f, Color(0xFF0F172A), screenColor, Color(0xFF1E293B))
        drawIsoBox(cam, x + 0.66f, y + 0.09f, z + 0.41f, 0.34f, 0.05f, 0.28f, Color(0xFF0F172A), screenColor.mixWith(Color(0xFF818CF8), 0.35f), Color(0xFF1E293B))
        drawIsoBox(cam, x + 0.10f, y + 0.12f, z + 0.41f, 0.12f, 0.28f, 0.28f, Color(0xFF1E293B))
        drawIsoBox(cam, x + 0.10f, y + 0.40f, z + 0.43f, 0.04f, 0.025f, 0.20f, accentRgb)
        drawErgonomicOfficeChair(cam, x + w * 0.5f, y + d + 0.28f, z, facingY = -1f)
    }
}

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

    drawCastWallShadow(cam, x, y, z + 0.005f, w, d, 0.56f, strength = 0.20f)
    drawIsoShadowOval(cam, cx + 0.06f, cy + 0.06f, z + 0.01f, w * 0.58f, d * 0.64f, 0.22f)
    val legCol = Color(0xFF5C3A21)
    drawIsoBox(cam, x + 0.12f, y + 0.10f, z, 0.16f, 0.16f, 0.42f, legCol)
    drawIsoBox(cam, x + w - 0.28f, y + 0.10f, z, 0.16f, 0.16f, 0.42f, legCol)
    drawIsoBox(cam, x + 0.12f, y + d - 0.26f, z, 0.16f, 0.16f, 0.42f, legCol)
    drawIsoBox(cam, x + w - 0.28f, y + d - 0.26f, z, 0.16f, 0.16f, 0.42f, legCol)

    drawIsoBox(cam, x, y, z + 0.36f, w, d, 0.15f, Color(0xFF7A4B2A), Color(0xFF633B1F), Color(0xFF4A2B16), Color(0x300F172A))
    drawIsoBox(cam, x + 0.11f, y + 0.11f, z + 0.50f, w - 0.22f, d - 0.22f, 0.025f, Color(0xFF0E9F6E), Color(0xFF057A55), Color(0xFF046C4E))

    val rail = Color(0xFF8C5A34)
    drawIsoBox(cam, x, y, z + 0.51f, w, 0.10f, 0.065f, rail)
    drawIsoBox(cam, x, y + d - 0.10f, z + 0.51f, w, 0.10f, 0.065f, rail)
    drawIsoBox(cam, x, y, z + 0.51f, 0.10f, d, 0.065f, rail)
    drawIsoBox(cam, x + w - 0.10f, y, z + 0.51f, 0.10f, d, 0.065f, rail)

    val pocketOffsets = listOf(
        0.10f to 0.10f, w * 0.5f to 0.09f, w - 0.10f to 0.10f,
        0.10f to d - 0.10f, w * 0.5f to d - 0.09f, w - 0.10f to d - 0.10f,
    )
    pocketOffsets.forEach { (px, py) ->
        val p = cam.project(x + px, y + py, z + 0.55f)
        drawCircle(Color(0xFF0F172A).copy(alpha = cam.alpha), radius = (cam.unit * 0.058f).coerceAtLeast(2.0f), center = p)
    }

    val lineA = cam.project(cx - 0.62f, y + 0.13f, z + 0.54f)
    val lineB = cam.project(cx - 0.62f, y + d - 0.13f, z + 0.54f)
    drawLine(Color.White.copy(alpha = 0.25f * cam.alpha), lineA, lineB, strokeWidth = 1.0f)

    val phase = billiardShotPhase(timeSec)
    val scatter = if (phase in 0.72f..0.92f) ((phase - 0.72f) / 0.20f) else 0f
    val br = (cam.unit * 0.050f).coerceAtLeast(1.9f)

    val cueP = cam.project(billiardCueBallX(phase), cy, z + 0.56f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, Color(0xFFE2E8F0)),
            center = Offset(cueP.x - br * 0.28f, cueP.y - br * 0.28f),
            radius = br * 1.1f,
        ),
        radius = br,
        center = cueP,
    )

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
        val bCol = col.copy(alpha = cam.alpha)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(bCol.mixWith(Color.White, 0.55f), bCol, bCol.shade(0.65f)),
                center = Offset(bp.x - br * 0.28f, bp.y - br * 0.28f),
                radius = br * 1.15f,
            ),
            radius = br,
            center = bp,
        )
    }

    // Overhead spotlight pool on billiard felt (subtle day, warm dramatic pool at night)
    val lamp = cam.project(cx, cy, z + 0.72f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFDE68A).copy(alpha = (if (cam.isNight) 0.28f else 0.09f) * cam.alpha), Color.Transparent),
            center = lamp,
            radius = (cam.unit * 1.45f).coerceAtLeast(16f),
        ),
        radius = (cam.unit * 1.45f).coerceAtLeast(16f),
        center = lamp,
    )
}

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
    val waist = cam.project(x + lean * 0.45f, y, z + 0.54f)
    val shoulder = cam.project(x + lean, y, z + (if (isShooter) 0.68f else 0.76f))
    val neck = cam.project(x + lean * 1.15f, y, z + (if (isShooter) 0.76f else 0.85f))
    val head = cam.project(x + lean * 1.25f, y, z + (if (isShooter) 0.84f else 0.93f))

    val legCol = Color(0xFF1E293B).applyMood(cCam)
    val legW = (cam.unit * 0.070f).coerceAtLeast(1.9f)
    val armW = (cam.unit * 0.052f).coerceAtLeast(1.5f)
    val skin = skinColor.applyMood(cCam)
    val skinShade = skinColor.shade(0.82f).applyMood(cCam)
    val shirt = shirtColor.applyMood(cCam)
    val shirtLit = shirtColor.mixWith(Color.White, 0.22f).applyMood(cCam)
    val shirtShade = shirtColor.shade(0.75f).applyMood(cCam)
    val hair = hairColor.applyMood(cCam)
    val shHalfW = (cam.unit * 0.105f).coerceAtLeast(2.4f)
    val hipHalfW = (cam.unit * 0.072f).coerceAtLeast(1.8f)

    // 3D cylindrical shaded legs
    val lFoot = cam.project(x - 0.10f, y - 0.12f, z + 0.02f)
    val rFoot = cam.project(x + 0.10f, y + 0.12f, z + 0.02f)
    drawLine(legCol.shade(0.74f), pelvis, lFoot, strokeWidth = legW, cap = StrokeCap.Round)
    drawLine(legCol, pelvis, rFoot, strokeWidth = legW, cap = StrokeCap.Round)
    drawLine(legCol.mixWith(Color.White, 0.16f), pelvis, rFoot, strokeWidth = legW * 0.44f, cap = StrokeCap.Round)

    // Sculpted 3D blazer/shirt torso
    val torsoPath = Path().apply {
        moveTo(shoulder.x - shHalfW, shoulder.y + 1f)
        lineTo(shoulder.x + shHalfW, shoulder.y + 1f)
        lineTo(waist.x + hipHalfW * 0.96f, waist.y + 1f)
        lineTo(pelvis.x + hipHalfW * 1.04f, pelvis.y + 2f)
        lineTo(pelvis.x - hipHalfW * 1.04f, pelvis.y + 2f)
        lineTo(waist.x - hipHalfW * 0.96f, waist.y + 1f)
        close()
    }
    drawPath(
        torsoPath,
        brush = Brush.horizontalGradient(
            colors = listOf(shirtLit, shirt, shirtShade),
            startX = shoulder.x - shHalfW,
            endX = shoulder.x + shHalfW,
        ),
    )

    // Neck + 3D radial-shaded head + hair
    drawLine(skinShade, Offset(neck.x, shoulder.y + 1f), head, strokeWidth = (cam.unit * 0.052f).coerceAtLeast(1.3f), cap = StrokeCap.Round)
    val hr = (cam.unit * 0.086f).coerceAtLeast(2.5f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(skin.mixWith(Color.White, 0.16f), skin, skinShade),
            center = Offset(head.x - hr * 0.28f, head.y - hr * 0.28f),
            radius = hr * 1.25f,
        ),
        radius = hr,
        center = head,
    )
    drawArc(hair, startAngle = 180f, sweepAngle = 180f, useCenter = true, topLeft = Offset(head.x - hr * 1.04f, head.y - hr * 1.04f), size = Size(hr * 2.08f, hr * 1.48f))

    if (isShooter) {
        val phase = billiardShotPhase(timeSec)
        val strokeOffset = when {
            phase < 0.48f -> sin(phase * 18.0).toFloat() * 0.10f - 0.08f
            phase < 0.54f -> -0.18f + ((phase - 0.48f) / 0.06f) * 0.34f
            else -> 0.05f
        }
        val rearHand = cam.project(x - 0.08f + strokeOffset, y + 0.06f, z + 0.60f)
        val bridgeHand = cam.project(OfficeFloorPlan.BILLIARD_CENTER_X - OfficeFloorPlan.BILLIARD_TABLE_W * 0.5f + 0.16f, OfficeFloorPlan.BILLIARD_CENTER_Y, z + 0.58f)
        val cueTip = cam.project(OfficeFloorPlan.BILLIARD_CENTER_X - 0.72f + strokeOffset, OfficeFloorPlan.BILLIARD_CENTER_Y, z + 0.56f)
        val cueButt = cam.project(x - 0.34f + strokeOffset, y + 0.08f, z + 0.62f)
        drawLine(shirtShade, shoulder, bridgeHand, strokeWidth = armW, cap = StrokeCap.Round)
        drawCircle(skinShade, radius = armW * 0.48f, center = bridgeHand)
        drawLine(shirt, shoulder, rearHand, strokeWidth = armW, cap = StrokeCap.Round)
        drawLine(shirtLit, shoulder, rearHand, strokeWidth = armW * 0.48f, cap = StrokeCap.Round)
        drawCircle(skin, radius = armW * 0.48f, center = rearHand)
        drawLine(Color(0xFFE5C494).applyMood(cCam), cueButt, cueTip, strokeWidth = (cam.unit * 0.042f).coerceAtLeast(1.6f), cap = StrokeCap.Round)
    } else {
        val hand = cam.project(x + 0.12f, y + 0.18f, z + 0.52f)
        val cueBot = cam.project(x + 0.16f, y + 0.22f, z + 0.03f)
        val cueTop = cam.project(x + 0.08f, y + 0.14f, z + 1.15f)
        drawLine(shirt, shoulder, hand, strokeWidth = armW, cap = StrokeCap.Round)
        drawLine(shirtLit, shoulder, hand, strokeWidth = armW * 0.48f, cap = StrokeCap.Round)
        drawCircle(skin, radius = armW * 0.48f, center = hand)
        drawLine(Color(0xFFD6B98C).applyMood(cCam), cueBot, cueTop, strokeWidth = (cam.unit * 0.040f).coerceAtLeast(1.5f), cap = StrokeCap.Round)
    }

    if (showLabel && label != null && alpha > 0.45f) {
        drawIntoCanvas { canvas ->
            val tSize = (cam.unit * 0.25f).coerceIn(9f, 12.5f)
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
            val bh = tSize + 7f
            canvas.nativeCanvas.drawRoundRect(android.graphics.RectF(head.x - tw * 0.5f - 7f, ly - bh * 0.5f, head.x + tw * 0.5f + 7f, ly + bh * 0.5f), bh * 0.5f, bh * 0.5f, bg)
            canvas.nativeCanvas.drawText(caption, head.x, ly + tSize * 0.34f, paint)
        }
    }
}

private fun DrawScope.drawCoffeeSteam(
    cam: IsoCamera,
    x: Float,
    y: Float,
    z: Float,
    timeSec: Float,
) {
    for (i in 0..3) {
        val t = (timeSec * 0.65f + i * 0.25f) % 1.0f
        val sx = x + sin((t * 5.0f + i * 1.7f).toDouble()).toFloat() * 0.06f
        val sy = y + cos((t * 4.0f + i).toDouble()).toFloat() * 0.04f
        val p = cam.project(sx, sy, z + t * 0.48f)
        val a = (sin(t * PI).toFloat() * 0.52f * cam.alpha).coerceIn(0f, 1f)
        drawCircle(Color.White.copy(alpha = a), radius = (cam.unit * (0.036f + t * 0.048f)).coerceAtLeast(1.4f), center = p)
    }
}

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
    val waterZ = z + 0.02f
    val dir = if (headingY >= 0f) 1f else -1f
    val strokePhase = timeSec * 5.8f + slotId * 1.7f
    val armSwing = sin(strokePhase.toDouble()).toFloat()

    val head = cam.project(x, y + dir * 0.34f, waterZ + 0.055f)
    val shoulder = cam.project(x, y + dir * 0.16f, waterZ + 0.02f)
    val hip = cam.project(x, y - dir * 0.16f, waterZ + 0.01f)
    val wakeLeft = cam.project(x - 0.32f, y - dir * 0.62f, waterZ + 0.01f)
    val wakeRight = cam.project(x + 0.32f, y - dir * 0.62f, waterZ + 0.01f)
    drawLine(Color.White.copy(alpha = 0.42f * cam.alpha), shoulder, wakeLeft, strokeWidth = 1.6f, cap = StrokeCap.Round)
    drawLine(Color.White.copy(alpha = 0.42f * cam.alpha), shoulder, wakeRight, strokeWidth = 1.6f, cap = StrokeCap.Round)

    val skin = skinColor.applyMood(cam)
    val torsoWet = shirtColor.mixWith(Color(0xFF0891B2), 0.42f).applyMood(cam)
    drawLine(torsoWet.copy(alpha = 0.85f * cam.alpha), hip, shoulder, strokeWidth = (cam.unit * 0.18f).coerceAtLeast(4.2f), cap = StrokeCap.Round)
    val lHand = cam.project(x - 0.16f, y + dir * (0.16f + armSwing * 0.25f), waterZ + 0.08f)
    val rHand = cam.project(x + 0.16f, y + dir * (0.16f - armSwing * 0.25f), waterZ + 0.08f)
    drawLine(skin, shoulder, lHand, strokeWidth = (cam.unit * 0.05f).coerceAtLeast(1.5f), cap = StrokeCap.Round)
    drawLine(skin, shoulder, rHand, strokeWidth = (cam.unit * 0.05f).coerceAtLeast(1.5f), cap = StrokeCap.Round)

    val hr = (cam.unit * 0.085f).coerceAtLeast(2.5f)
    drawCircle(skin, radius = hr, center = head)
    drawArc(hairColor.applyMood(cam), startAngle = 180f, sweepAngle = 180f, useCenter = true, topLeft = Offset(head.x - hr, head.y - hr), size = Size(hr * 2f, hr * 1.55f))

    if (showLabel && label != null && cam.alpha > 0.45f) {
        drawIntoCanvas { canvas ->
            val tSize = (cam.unit * 0.24f).coerceIn(9f, 12f)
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
            val bh = tSize + 7f
            canvas.nativeCanvas.drawRoundRect(android.graphics.RectF(head.x - tw * 0.5f - 7f, ly - bh * 0.5f, head.x + tw * 0.5f + 7f, ly + bh * 0.5f), bh * 0.5f, bh * 0.5f, bg)
            canvas.nativeCanvas.drawText(caption, head.x, ly + tSize * 0.34f, paint)
        }
    }
    if (isHighlighted) Unit
}
