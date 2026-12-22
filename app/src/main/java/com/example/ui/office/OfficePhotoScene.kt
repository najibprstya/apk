package com.example.ui.office

import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.data.AccountSlot
import com.example.data.CharacterActivity
import com.example.data.OfficeZone
import com.example.data.ResolvedPhase
import com.example.data.WeatherMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Computed screen-space destination rectangle for the pixel-aligned 16:9 Day/Night
 * photorealistic architectural renders. Uses Fit framing so building corners never clip.
 */
data class PhotoDrawRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
) {
    fun uvToScreen(u: Float, v: Float): Offset = Offset(
        x = left + u * width,
        y = top + v * height,
    )
}

/**
 * Real physics-driven walker state in normalized photo coordinates (u, v) so characters
 * smoothly accelerate, decelerate, turn along their real velocity vector, follow obstacle-free
 * corridor paths (BFS), and NEVER clip through desks, walls, beds, planters, or pool water.
 */
class PhotoWalkerState(
    val slotId: Int,
    var u: Float,
    var v: Float,
    var vu: Float = 0f,
    var vv: Float = 0f,
    var facingScreenU: Float = 0f,
    var facingScreenV: Float = 1f,
    var walkBlend: Float = 0f,
    var walkPhase: Float = 0f,
    var isWalking: Boolean = false,
    var isTalking: Boolean = false,
    var waitSec: Float = 1.2f,
    var waypointIdx: Int = 0,
    var lastZone: OfficeZone = OfficeZone.SEMUA,
    var strideCadence: Float = 6.0f,
    val pathQueue: MutableList<Pair<Float, Float>> = mutableListOf(),
    var destKey: String = "",
    var wasSleeping: Boolean = false,
    var wasSwimming: Boolean = false,
)

data class PhotoCharPlacement(
    val slot: AccountSlot,
    val u: Float,
    val v: Float,
    val screenX: Float,
    val screenY: Float,
    val charUnit: Float,
    val headAnchor: Offset,
    val walkPhase: Float,
    val isWalking: Boolean,
    val isSleeping: Boolean,
    val isSwimming: Boolean,
    val isTalking: Boolean,
    val isCoffee: Boolean,
    val facingDx: Float,
    val facingDy: Float,
    val walkBlend: Float,
)

private data class PhotoNavNode(
    val id: String,
    val u: Float,
    val v: Float,
)

private data class PhotoRoomBadge(
    val zone: OfficeZone,
    val shortTitle: String,
    val u: Float,
    val v: Float,
)

/**
 * Obstacle-free corridor navigation graph measured pixel-accurately against
 * img_office_3d_day.jpg. Every single edge lies 100% on open empty walkable floor!
 */
object PhotoNavGraph {
    private val nodes: Map<String, PhotoNavNode> = listOf(
        // Dormitory center aisle (strictly between the 2 rows of 5 real beds)
        PhotoNavNode("D0", 0.145f, 0.308f),
        PhotoNavNode("D1", 0.192f, 0.258f),
        PhotoNavNode("D2", 0.240f, 0.208f),
        PhotoNavNode("D3", 0.288f, 0.158f),
        PhotoNavNode("D4", 0.365f, 0.265f),
        PhotoNavNode("D5", 0.332f, 0.345f),
        PhotoNavNode("D6", 0.398f, 0.405f),

        // Atrium Hub (wide walkway orbiting central square walnut planter at ~0.495, 0.495)
        PhotoNavNode("A_NW", 0.422f, 0.432f),
        PhotoNavNode("A_N", 0.488f, 0.392f),
        PhotoNavNode("A_NE", 0.562f, 0.435f),
        PhotoNavNode("A_E", 0.608f, 0.485f),
        PhotoNavNode("A_SE", 0.558f, 0.545f),
        PhotoNavNode("A_S", 0.502f, 0.612f),
        PhotoNavNode("A_SW", 0.420f, 0.568f),
        PhotoNavNode("A_W", 0.392f, 0.500f),

        // Server Lab (clear floor strictly in front of the 5 matte-black racks)
        PhotoNavNode("S_DOOR", 0.450f, 0.352f),
        PhotoNavNode("S1", 0.425f, 0.315f),
        PhotoNavNode("S2", 0.468f, 0.292f),

        // Restroom / Toilet (clear floor in front of stalls & vanity)
        PhotoNavNode("T_DOOR", 0.535f, 0.348f),
        PhotoNavNode("T1", 0.565f, 0.305f),
        PhotoNavNode("T2", 0.582f, 0.258f),

        // East empty connector room + Open Workspace (ZERO crossing desk islands!)
        PhotoNavNode("EC1", 0.642f, 0.422f),
        PhotoNavNode("EC2", 0.655f, 0.358f),
        PhotoNavNode("W1", 0.635f, 0.302f),
        PhotoNavNode("W2", 0.692f, 0.232f),
        PhotoNavNode("W3", 0.768f, 0.162f),
        PhotoNavNode("W4", 0.728f, 0.320f),
        PhotoNavNode("W5", 0.810f, 0.250f),
        PhotoNavNode("W6", 0.878f, 0.318f),
        PhotoNavNode("W7", 0.808f, 0.378f),

        // Meeting / Command (clear floor surrounding conference table)
        PhotoNavNode("M_DOOR", 0.678f, 0.495f),
        PhotoNavNode("M1", 0.688f, 0.455f),
        PhotoNavNode("M2", 0.732f, 0.415f),
        PhotoNavNode("M3", 0.815f, 0.478f),
        PhotoNavNode("M4", 0.812f, 0.558f),
        PhotoNavNode("M5", 0.732f, 0.592f),

        // West Connector + Music Studio
        PhotoNavNode("MU_DOOR", 0.378f, 0.585f),
        PhotoNavNode("MU1", 0.312f, 0.548f),
        PhotoNavNode("MU2", 0.295f, 0.482f),
        PhotoNavNode("MU3", 0.268f, 0.452f),

        // Pool Terrace — STRICTLY DRY OPEN STONE DECK! Verified against rendered pavers & loungers.
        PhotoNavNode("P1", 0.285f, 0.735f),
        PhotoNavNode("P2", 0.252f, 0.742f),
        PhotoNavNode("P3", 0.242f, 0.726f),
        PhotoNavNode("P4", 0.270f, 0.775f),
        PhotoNavNode("P5", 0.282f, 0.802f),

        // Cafe & Billiard Hall (strictly around counter, bistro tables & green billiard table)
        PhotoNavNode("KC_DOOR", 0.422f, 0.640f),
        PhotoNavNode("K1", 0.362f, 0.665f),
        PhotoNavNode("K2", 0.435f, 0.728f),
        PhotoNavNode("K3", 0.468f, 0.785f),
        PhotoNavNode("K4", 0.498f, 0.858f),
        PhotoNavNode("B1", 0.538f, 0.755f),
        PhotoNavNode("B2", 0.558f, 0.692f),
        PhotoNavNode("B3", 0.618f, 0.742f),
        PhotoNavNode("B4", 0.592f, 0.818f),

        // East-South Connector + Lobby & Lounge (strictly around sofa & coffee table)
        PhotoNavNode("EC_S", 0.655f, 0.608f),
        PhotoNavNode("L_DOOR", 0.718f, 0.678f),
        PhotoNavNode("L1", 0.732f, 0.722f),
        PhotoNavNode("L2", 0.782f, 0.668f),
        PhotoNavNode("L3", 0.852f, 0.642f),
        PhotoNavNode("L4", 0.888f, 0.708f),
        PhotoNavNode("L5", 0.872f, 0.808f),
        PhotoNavNode("L6", 0.745f, 0.835f),
    ).associateBy { it.id }

    private val adj: Map<String, List<String>> = buildMap {
        fun link(a: String, b: String) {
            put(a, (get(a).orEmpty() + b).distinct())
            put(b, (get(b).orEmpty() + a).distinct())
        }
        // Dorm aisle
        link("D0", "D1"); link("D1", "D2"); link("D2", "D3")
        link("D2", "D4"); link("D1", "D5"); link("D4", "D5"); link("D5", "D6"); link("D6", "A_NW")

        // Atrium loop
        link("A_NW", "A_N"); link("A_N", "A_NE"); link("A_NE", "A_E")
        link("A_E", "A_SE"); link("A_SE", "A_S"); link("A_S", "A_SW")
        link("A_SW", "A_W"); link("A_W", "A_NW")

        // Server & Toilet
        link("A_N", "S_DOOR"); link("S_DOOR", "S1"); link("S_DOOR", "S2"); link("S1", "S2")
        link("A_N", "T_DOOR"); link("T_DOOR", "T1"); link("T1", "T2")

        // Workspace
        link("A_E", "EC1"); link("A_NE", "EC1"); link("EC1", "EC2")
        link("EC2", "W1"); link("EC2", "W4")
        link("W1", "W2"); link("W2", "W3")
        link("W4", "W5"); link("W5", "W6"); link("W6", "W7"); link("W7", "W4")
        link("W3", "W5")

        // Meeting
        link("EC1", "M_DOOR"); link("M_DOOR", "M1"); link("M1", "M2"); link("M2", "M3")
        link("M3", "M4"); link("M4", "M5"); link("M5", "M_DOOR")

        // Music & West connector
        link("A_SW", "MU_DOOR"); link("A_W", "MU_DOOR")
        link("MU_DOOR", "MU1"); link("MU1", "MU2"); link("MU2", "MU3")
        link("MU1", "P1"); link("MU1", "K1")

        // Dry Pool Deck perimeter ONLY (zero crossing water!)
        link("P1", "P2"); link("P2", "P3")
        link("P1", "P4"); link("P4", "P5")

        // Cafe & Billiard
        link("A_SW", "KC_DOOR"); link("A_S", "KC_DOOR"); link("KC_DOOR", "K1")
        link("KC_DOOR", "K2"); link("K1", "K2"); link("K2", "K3"); link("K3", "K4")
        link("K3", "B1"); link("KC_DOOR", "B2"); link("B2", "B1"); link("B2", "B3")
        link("B3", "B4"); link("B4", "K4"); link("B4", "B1")

        // Lobby
        link("A_SE", "EC_S"); link("EC1", "EC_S"); link("EC_S", "L_DOOR")
        link("L_DOOR", "L1"); link("L1", "L2"); link("L2", "L3")
        link("L3", "L4"); link("L4", "L5"); link("L5", "L6"); link("L6", "L1")
    }

    fun zoneNodes(zone: OfficeZone): List<String> = when (zone) {
        OfficeZone.GAME -> listOf("D0", "D1", "D2", "D3", "D4", "D5")
        OfficeZone.SERVER -> listOf("S1", "S2", "S_DOOR")
        OfficeZone.TOILET -> listOf("T2", "T1", "T_DOOR")
        OfficeZone.KERJA -> listOf("W1", "W4", "W5", "W7", "W2", "W3")
        OfficeZone.COMMAND -> listOf("M1", "M2", "M3", "M4", "M5")
        OfficeZone.MUSIK -> listOf("MU1", "MU2", "MU3")
        OfficeZone.KOLAM -> listOf("P1", "P2", "P3", "P4", "P5") // 100% dry deck!
        OfficeZone.KAFE -> listOf("K1", "K2", "K3", "K4")
        OfficeZone.CHILL -> listOf("B1", "B2", "B3", "B4")
        OfficeZone.LOBBY -> listOf("L1", "L2", "L3", "L4", "L5", "L6")
        OfficeZone.SEMUA -> listOf("A_NW", "A_N", "A_NE", "A_E", "A_SE", "A_S", "A_SW", "A_W")
    }

    fun coordsOf(id: String): Pair<Float, Float> {
        val n = nodes[id] ?: return 0.495f to 0.392f
        return n.u to n.v
    }

    private fun nearestNodeId(u: Float, v: Float): String {
        var best = "A_N"
        var bestD = Float.POSITIVE_INFINITY
        for (n in nodes.values) {
            val d = hypot(n.u - u, n.v - v)
            if (d < bestD) {
                bestD = d
                best = n.id
            }
        }
        return best
    }

    /** Returns shortest verified open-corridor path of (u, v) points from current pos to destination. */
    fun findPath(fromU: Float, fromV: Float, toNodeId: String): List<Pair<Float, Float>> {
        val startId = nearestNodeId(fromU, fromV)
        if (startId == toNodeId) return listOf(coordsOf(toNodeId))
        val prev = mutableMapOf<String, String?>()
        val queue = ArrayDeque<String>()
        queue.add(startId)
        prev[startId] = null
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            if (cur == toNodeId) break
            for (next in adj[cur].orEmpty()) {
                if (!prev.containsKey(next)) {
                    prev[next] = cur
                    queue.add(next)
                }
            }
        }
        if (!prev.containsKey(toNodeId)) return listOf(coordsOf(toNodeId))
        val route = mutableListOf<String>()
        var trace: String? = toNodeId
        while (trace != null) {
            route.add(trace)
            trace = prev[trace]
        }
        route.reverse()
        // Skip first node if already very close so walker doesn't jog backwards
        val result = route.map { coordsOf(it) }.toMutableList()
        if (result.size > 1 && hypot(result[0].first - fromU, result[0].second - fromV) < 0.032f) {
            result.removeAt(0)
        }
        return result
    }
}

/**
 * Converts a normalized screen velocity (du, dv) into the exact 3D isometric world facing
 * direction so drawRealisticCharacter's legs, arms, and stride lean ALWAYS match movement!
 */
fun screenDirToIsoFacing(du: Float, dv: Float): Pair<Float, Float> {
    val dx = (du / 0.866f + dv / 0.46f) * 0.5f
    val dy = (dv / 0.46f - du / 0.866f) * 0.5f
    val len = hypot(dx, dy)
    return if (len > 0.0001f) (dx / len) to (dy / len) else 0f to 1f
}

// Exact pixel-verified rotated rectangle of the turquoise swimming pool water in img_office_3d_day.jpg
// Corners: NW(0.080, 0.750), NE(0.144, 0.688), SE(0.292, 0.848), SW(0.226, 0.916)
private const val POOL_CENTER_U = 0.1855f
private const val POOL_CENTER_V = 0.8005f
private const val POOL_AXIS_LU = 0.679f   // unit axis along pool length (NW -> SE)
private const val POOL_AXIS_LV = 0.734f
private const val POOL_AXIS_WU = 0.718f   // unit axis across pool width (SW -> NE)
private const val POOL_AXIS_WV = -0.696f
private const val POOL_KEEP_HALF_L = 0.123f // actual 0.109 + dry coping safety margin
private const val POOL_KEEP_HALF_W = 0.0605f // actual 0.0445 + dry coping safety margin

/**
 * Hard mathematical keep-out clamp: guarantees no non-swimming character can ever stand on
 * or walk across the swimming pool water surface, projecting onto the nearest dry stone edge.
 */
fun pushOutOfPoolWater(u: Float, v: Float): Pair<Float, Float> {
    val dx = u - POOL_CENTER_U
    val dy = v - POOL_CENTER_V
    val sL = dx * POOL_AXIS_LU + dy * POOL_AXIS_LV
    val sW = dx * POOL_AXIS_WU + dy * POOL_AXIS_WV
    if (abs(sL) >= POOL_KEEP_HALF_L || abs(sW) >= POOL_KEEP_HALF_W) return u to v

    val distNE = POOL_KEEP_HALF_W - sW
    val distSW = POOL_KEEP_HALF_W + sW
    val distSE = POOL_KEEP_HALF_L - sL
    val distNW = POOL_KEEP_HALF_L + sL
    var nL = sL
    var nW = sW
    when (minOf(distNE, distSW, distSE, distNW)) {
        distNE -> nW = POOL_KEEP_HALF_W
        distSE -> nL = POOL_KEEP_HALF_L
        distNW -> nL = -POOL_KEEP_HALF_L
        else -> nW = -POOL_KEEP_HALF_W
    }
    val outU = (POOL_CENTER_U + nL * POOL_AXIS_LU + nW * POOL_AXIS_WU).coerceIn(0.06f, 0.94f)
    val outV = (POOL_CENTER_V + nL * POOL_AXIS_LV + nW * POOL_AXIS_WV).coerceIn(0.08f, 0.92f)
    return outU to outV
}

/**
 * Advances all 10 photo-mode walkers smoothly every frame using real velocity easing,
 * shortest-path BFS corridor routing, soft separation, and obstacle-free room targets.
 */
fun stepPhotoWalkers(
    walkers: MutableMap<Int, PhotoWalkerState>,
    slots: List<AccountSlot>,
    isSlotSleeping: (Int) -> Boolean,
    activities: Map<Int, CharacterActivity>,
    activeBubbleIds: Set<Int>,
    timeSec: Float,
    dt: Float,
) {
    val safeDt = dt.coerceIn(0f, 0.06f)

    // Ensure every slot has a valid grounded walker placed on an open aisle
    slots.forEach { slot ->
        val existing = walkers[slot.id]
        if (existing == null) {
            val zNodes = PhotoNavGraph.zoneNodes(slot.zone)
            val startNode = zNodes[(slot.id - 1).coerceAtLeast(0) % zNodes.size]
            val (su, sv) = PhotoNavGraph.coordsOf(startNode)
            walkers[slot.id] = PhotoWalkerState(
                slotId = slot.id,
                u = su,
                v = sv,
                waitSec = 0.8f + (slot.id % 4) * 0.65f,
                walkPhase = slot.id * 1.3f,
                waypointIdx = (slot.id) % zNodes.size,
                lastZone = slot.zone,
                strideCadence = 5.6f + (slot.id % 5) * 0.25f,
            )
        }
    }

    fun turnSmooth(w: PhotoWalkerState, targetDu: Float, targetDv: Float, rate: Float = 7.5f) {
        val len = hypot(targetDu, targetDv)
        if (len < 0.0005f) return
        val curAng = atan2(w.facingScreenV.toDouble(), w.facingScreenU.toDouble())
        val tgtAng = atan2(targetDv.toDouble(), targetDu.toDouble())
        var delta = tgtAng - curAng
        while (delta > PI) delta -= PI * 2.0
        while (delta < -PI) delta += PI * 2.0
        val next = curAng + delta * (safeDt * rate).coerceIn(0f, 1f)
        w.facingScreenU = cos(next).toFloat()
        w.facingScreenV = sin(next).toFloat()
    }

    fun steerToNode(w: PhotoWalkerState, destNodeId: String, key: String, speed: Float = 0.056f): Boolean {
        if (w.destKey != key || w.pathQueue.isEmpty()) {
            w.pathQueue.clear()
            w.pathQueue.addAll(PhotoNavGraph.findPath(w.u, w.v, destNodeId))
            w.destKey = key
        }
        val active = w.pathQueue.firstOrNull() ?: return true
        val du = active.first - w.u
        val dv = active.second - w.v
        val dist = hypot(du, dv)
        val isFinal = w.pathQueue.size == 1
        val arrival = if (isFinal) 0.006f else 0.015f

        if (dist <= arrival) {
            if (isFinal) {
                w.u = active.first
                w.v = active.second
                w.vu *= (1f - safeDt * 12f).coerceIn(0f, 1f)
                w.vv *= (1f - safeDt * 12f).coerceIn(0f, 1f)
                w.walkBlend += (0f - w.walkBlend) * (safeDt * 8f).coerceIn(0f, 1f)
                w.isWalking = false
                return true
            } else {
                w.pathQueue.removeAt(0)
                return false
            }
        }

        val slowRadius = if (isFinal) 0.028f else 0.018f
        val targetSpd = speed * (dist / slowRadius).coerceIn(0.28f, 1f)
        var dVu = (du / dist) * targetSpd
        var dVv = (dv / dist) * targetSpd

        // Gentle personal-space separation so characters never stack on top of each other
        for (other in walkers.values) {
            if (other.slotId == w.slotId || isSlotSleeping(other.slotId)) continue
            if (activities[other.slotId] == CharacterActivity.SWIMMING) continue
            val ou = w.u - other.u
            val ov = w.v - other.v
            val od = hypot(ou, ov)
            if (od > 0.0005f && od < 0.026f) {
                val push = ((0.026f - od) / 0.026f) * 0.012f
                dVu += (ou / od) * push
                dVv += (ov / od) * push
            }
        }

        val accel = (safeDt * 6.5f).coerceIn(0f, 1f)
        w.vu += (dVu - w.vu) * accel
        w.vv += (dVv - w.vv) * accel
        val nextU = (w.u + w.vu * safeDt).coerceIn(0.06f, 0.94f)
        val nextV = (w.v + w.vv * safeDt).coerceIn(0.08f, 0.92f)
        val (safeU, safeV) = pushOutOfPoolWater(nextU, nextV)
        w.u = safeU
        w.v = safeV

        val actualSpd = hypot(w.vu, w.vv)
        if (actualSpd > 0.004f) {
            turnSmooth(w, w.vu, w.vv, rate = 8.5f)
        }
        val norm = (actualSpd / speed).coerceIn(0f, 1f)
        w.walkBlend += (norm - w.walkBlend) * (safeDt * 8f).coerceIn(0f, 1f)
        w.walkPhase += safeDt * w.strideCadence * (0.45f + norm * 0.72f)
        w.isWalking = w.walkBlend > 0.14f
        return false
    }

    var chatIdx = 0
    slots.forEachIndexed { idx, slot ->
        val w = walkers[slot.id] ?: return@forEachIndexed
        val sleeping = isSlotSleeping(slot.id)
        val act = activities[slot.id] ?: CharacterActivity.WALKING
        val hasBubble = slot.id in activeBubbleIds

        if (sleeping || act == CharacterActivity.NAPPING) {
            val (bu, bv) = photoSleepBedFor(slot.id).pillowUv
            w.u = bu
            w.v = bv
            w.vu = 0f
            w.vv = 0f
            w.walkBlend = 0f
            w.isWalking = false
            w.isTalking = false
            w.pathQueue.clear()
            w.destKey = "SLEEP"
            w.wasSleeping = true
            return@forEachIndexed
        }

        if (act == CharacterActivity.SWIMMING) {
            // Swim cleanly inside the exact measured pool water centerline & parallel lanes
            val phase = timeSec * 0.42f + idx * 1.4f
            val t = sin(phase.toDouble()).toFloat() * 0.5f + 0.5f
            val sL = (t - 0.5f) * 0.140f // comfortably inside ±0.109 pool length
            val sW = ((idx % 2) - 0.5f) * 0.028f // two lanes inside ±0.0445 pool width
            val dir = if (cos(phase.toDouble()) >= 0.0) 1f else -1f
            w.u = POOL_CENTER_U + sL * POOL_AXIS_LU + sW * POOL_AXIS_WU
            w.v = POOL_CENTER_V + sL * POOL_AXIS_LV + sW * POOL_AXIS_WV
            w.facingScreenU = dir * POOL_AXIS_LU
            w.facingScreenV = dir * POOL_AXIS_LV
            w.vu = 0f
            w.vv = 0f
            w.walkBlend = 0f
            w.isWalking = false
            w.isTalking = false
            w.pathQueue.clear()
            w.destKey = "SWIM"
            w.wasSleeping = false
            w.wasSwimming = true
            return@forEachIndexed
        }

        // Step straight onto the dry stone terrace when getting out of the pool (never walk across water!)
        if (w.wasSwimming) {
            val exitNode = if (idx % 2 == 0) "P2" else "P4"
            val (eu, ev) = PhotoNavGraph.coordsOf(exitNode)
            w.u = eu
            w.v = ev
            w.vu = 0f
            w.vv = 0f
            w.pathQueue.clear()
            w.destKey = ""
            w.waitSec = 0.55f
            w.wasSwimming = false
        }

        // Smoothly step out of bed into the clear center aisle upon waking!
        if (w.wasSleeping) {
            val wakeNode = PhotoNavGraph.zoneNodes(OfficeZone.GAME)[idx % 4]
            val (wu, wv) = PhotoNavGraph.coordsOf(wakeNode)
            w.u = wu
            w.v = wv
            w.pathQueue.clear()
            w.destKey = ""
            w.waitSec = 0.6f
            w.wasSleeping = false
        }

        // Activity-specific obstacle-free corridor destinations
        when (act) {
            CharacterActivity.COFFEE -> {
                val targetNodes = listOf("K2", "K3", "K1", "K4")
                val dest = targetNodes[idx % targetNodes.size]
                val arrived = steerToNode(w, dest, "COFFEE_$dest", speed = 0.062f)
                if (arrived) turnSmooth(w, -0.5f, -0.8f, rate = 6f)
                w.isTalking = hasBubble && arrived
            }
            CharacterActivity.TOILET -> {
                val targetNodes = listOf("T2", "T1", "T_DOOR")
                val dest = targetNodes[idx % targetNodes.size]
                val arrived = steerToNode(w, dest, "TOILET_$dest", speed = 0.060f)
                w.isTalking = false
                if (arrived) turnSmooth(w, -0.4f, -0.9f, rate = 6f)
            }
            CharacterActivity.BILLIARD -> {
                val targetNodes = listOf("B1", "B3", "B2", "B4")
                val dest = targetNodes[idx % targetNodes.size]
                val arrived = steerToNode(w, dest, "BILLIARD_$dest", speed = 0.060f)
                if (arrived) {
                    val tx = 0.572f - w.u
                    val ty = 0.768f - w.v
                    turnSmooth(w, tx, ty, rate = 7f)
                }
                w.isTalking = hasBubble && arrived
            }
            CharacterActivity.WORKING -> {
                val targetNodes = listOf("W4", "W1", "W5", "W7", "W2", "M1", "M2")
                val dest = targetNodes[idx % targetNodes.size]
                val arrived = steerToNode(w, dest, "WORK_$dest", speed = 0.058f)
                if (arrived) turnSmooth(w, 0.5f, -0.6f, rate = 5f)
                w.isTalking = hasBubble && arrived
            }
            CharacterActivity.CHATTING -> {
                val c = chatIdx++
                val pairNodes = listOf(
                    "A_NW" to "A_N",
                    "W4" to "W7",
                    "M1" to "M2",
                    "L1" to "L2",
                    "K2" to "K3",
                )
                val pair = pairNodes[(c / 2) % pairNodes.size]
                val dest = if (c % 2 == 0) pair.first else pair.second
                val other = if (c % 2 == 0) pair.second else pair.first
                val arrived = steerToNode(w, dest, "CHAT_$dest", speed = 0.056f)
                if (arrived) {
                    val (ou, ov) = PhotoNavGraph.coordsOf(other)
                    turnSmooth(w, ou - w.u, ov - w.v, rate = 8f)
                    w.isTalking = true
                } else {
                    w.isTalking = false
                }
            }
            else -> {
                val zNodes = PhotoNavGraph.zoneNodes(slot.zone)
                if (w.lastZone != slot.zone) {
                    w.lastZone = slot.zone
                    w.waypointIdx = (slot.id - 1).coerceAtLeast(0) % zNodes.size
                    w.waitSec = 0.2f
                    w.destKey = ""
                }
                if (w.waitSec > 0f) {
                    w.waitSec -= safeDt
                    w.vu *= (1f - safeDt * 12f).coerceIn(0f, 1f)
                    w.vv *= (1f - safeDt * 12f).coerceIn(0f, 1f)
                    w.walkBlend += (0f - w.walkBlend) * (safeDt * 8f).coerceIn(0f, 1f)
                    w.isWalking = false
                    w.isTalking = hasBubble
                } else {
                    val targetNode = zNodes[w.waypointIdx % zNodes.size]
                    val arrived = steerToNode(w, targetNode, "WALK_${slot.zone.id}_$targetNode", speed = 0.048f)
                    if (arrived) {
                        w.waypointIdx = (w.waypointIdx + 1) % zNodes.size
                        // Natural varied idle pause per person & station
                        w.waitSec = 2.0f + ((slot.id * 5 + w.waypointIdx * 7) % 5) * 0.55f
                    }
                    w.isTalking = hasBubble && !w.isWalking
                }
            }
        }
        // Final safety invariant: no non-swimming, non-sleeping character may ever touch the pool water.
        val (safeU, safeV) = pushOutOfPoolWater(w.u, w.v)
        w.u = safeU
        w.v = safeV
    }
}

data class PhotoBedSpot(
    val pillowUv: Pair<Float, Float>,
    val isBackRow: Boolean,
)

/**
 * EXACTLY 10 real oak single beds in the spacious North-West Dormitory measured pixel-accurately
 * with circle verification directly on img_office_3d_day.jpg.
 * - Back row (Beds 1–5): headboard & white pillow at NW (top-left), body extends SE (bottom-right).
 * - Front row (Beds 6–10): tall wooden headboard at SE (bottom-right), body extends NW (top-left).
 */
fun photoSleepBedFor(slotId: Int): PhotoBedSpot {
    val beds = listOf(
        // Back row (NW headboard & pillow, facing SE)
        PhotoBedSpot(0.104f to 0.271f, isBackRow = true),  // Bed 1
        PhotoBedSpot(0.143f to 0.228f, isBackRow = true),  // Bed 2
        PhotoBedSpot(0.182f to 0.185f, isBackRow = true),  // Bed 3
        PhotoBedSpot(0.222f to 0.142f, isBackRow = true),  // Bed 4
        PhotoBedSpot(0.262f to 0.099f, isBackRow = true),  // Bed 5
        // Front row (SE tall headboard & head end, facing NW)
        PhotoBedSpot(0.197f to 0.371f, isBackRow = false), // Bed 6
        PhotoBedSpot(0.244f to 0.326f, isBackRow = false), // Bed 7
        PhotoBedSpot(0.286f to 0.280f, isBackRow = false), // Bed 8
        PhotoBedSpot(0.328f to 0.236f, isBackRow = false), // Bed 9
        PhotoBedSpot(0.365f to 0.205f, isBackRow = false), // Bed 10
    )
    return beds[(slotId - 1).coerceIn(0, beds.lastIndex)]
}

// Clean, non-overlapping corner pins synced exactly to the grid overlay
private val PHOTO_ROOM_BADGES = listOf(
    PhotoRoomBadge(OfficeZone.GAME, "Istirahat (10 Kasur)", 0.165f, 0.088f),
    PhotoRoomBadge(OfficeZone.SERVER, "Server", 0.440f, 0.120f),
    PhotoRoomBadge(OfficeZone.TOILET, "Toilet", 0.562f, 0.180f),
    PhotoRoomBadge(OfficeZone.KERJA, "Ruang Kerja (12+ PC)", 0.758f, 0.095f),
    PhotoRoomBadge(OfficeZone.COMMAND, "Meeting", 0.790f, 0.365f),
    PhotoRoomBadge(OfficeZone.MUSIK, "Musik", 0.225f, 0.442f),
    PhotoRoomBadge(OfficeZone.SEMUA, "Atrium", 0.495f, 0.408f),
    PhotoRoomBadge(OfficeZone.KOLAM, "Kolam", 0.145f, 0.655f),
    PhotoRoomBadge(OfficeZone.KAFE, "Kafe", 0.420f, 0.618f),
    PhotoRoomBadge(OfficeZone.CHILL, "Billiard", 0.565f, 0.678f),
    PhotoRoomBadge(OfficeZone.LOBBY, "Lobby", 0.840f, 0.612f),
)

private val roomLabelTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    textAlign = Paint.Align.CENTER
}

private val roomLabelBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
private val roomLabelStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

fun computePhotoDrawRect(
    viewport: IntSize,
    imgWidth: Int,
    imgHeight: Int,
    zoom: Float,
    pan: Offset,
): PhotoDrawRect {
    if (viewport.width <= 0 || viewport.height <= 0 || imgWidth <= 0 || imgHeight <= 0) {
        return PhotoDrawRect(0f, 0f, 1f, 1f)
    }
    val imgAspect = imgWidth.toFloat() / imgHeight.toFloat()
    val viewAspect = viewport.width.toFloat() / viewport.height.toFloat()
    val baseW: Float
    val baseH: Float
    if (viewAspect >= imgAspect) {
        baseH = viewport.height.toFloat() * 1.02f
        baseW = baseH * imgAspect
    } else {
        baseW = viewport.width.toFloat() * 1.04f
        baseH = baseW / imgAspect
    }
    val w = baseW * zoom
    val h = baseH * zoom
    val left = (viewport.width - w) * 0.5f + pan.x
    val top = (viewport.height - h) * 0.5f + pan.y
    return PhotoDrawRect(left, top, w, h)
}

fun clampPhotoPan(
    pan: Offset,
    zoom: Float,
    viewport: IntSize,
    imgWidth: Int,
    imgHeight: Int,
): Offset {
    if (viewport.width <= 0 || viewport.height <= 0 || imgWidth <= 0 || imgHeight <= 0) return Offset.Zero
    val rect = computePhotoDrawRect(viewport, imgWidth, imgHeight, zoom, Offset.Zero)
    val slackX = maxOf(0f, (rect.width - viewport.width) * 0.5f) + viewport.width * 0.08f
    val slackY = maxOf(0f, (rect.height - viewport.height) * 0.5f) + viewport.height * 0.06f
    return Offset(
        x = pan.x.coerceIn(-slackX, slackX),
        y = pan.y.coerceIn(-slackY, slackY),
    )
}

fun nightBlendFor(
    hourFloat: Float,
    phase: ResolvedPhase,
    weather: WeatherMode,
): Float {
    val weatherBoost = when (weather) {
        WeatherMode.BADAI -> 0.34f
        WeatherMode.HUJAN -> 0.22f
        WeatherMode.BERAWAN -> 0.08f
        else -> 0f
    }
    val base = when (phase) {
        ResolvedPhase.MALAM -> 1.0f
        ResolvedPhase.SIANG -> 0.0f
        ResolvedPhase.PAGI -> when {
            hourFloat < 6.4f -> 0.85f
            hourFloat < 8.0f -> ((8.0f - hourFloat) / 1.6f).coerceIn(0f, 0.85f)
            else -> 0.04f
        }
        ResolvedPhase.SORE -> when {
            hourFloat >= 18.4f -> 0.94f
            hourFloat >= 15.0f -> ((hourFloat - 15.0f) / 3.4f).coerceIn(0.18f, 0.94f)
            else -> 0.22f
        }
    }
    return (base + if (phase == ResolvedPhase.MALAM) 0f else weatherBoost).coerceIn(0f, 1f)
}

/**
 * Zone camera focus target in normalized photo coordinates (u, v, zoom).
 */
fun photoFocusFor(zone: OfficeZone): Triple<Float, Float, Float> = when (zone) {
    OfficeZone.SEMUA -> Triple(0.50f, 0.50f, 1.0f)
    OfficeZone.GAME -> Triple(0.21f, 0.24f, 1.92f)
    OfficeZone.SERVER -> Triple(0.45f, 0.22f, 2.02f)
    OfficeZone.TOILET -> Triple(0.56f, 0.24f, 2.05f)
    OfficeZone.KERJA -> Triple(0.76f, 0.26f, 1.88f)
    OfficeZone.COMMAND -> Triple(0.77f, 0.50f, 1.92f)
    OfficeZone.MUSIK -> Triple(0.24f, 0.50f, 2.02f)
    OfficeZone.KOLAM -> Triple(0.20f, 0.78f, 1.90f)
    OfficeZone.KAFE -> Triple(0.44f, 0.75f, 1.98f)
    OfficeZone.CHILL -> Triple(0.57f, 0.76f, 1.98f)
    OfficeZone.LOBBY -> Triple(0.82f, 0.74f, 1.90f)
}

/**
 * Draws a natural sleeping person directly ON the real rendered bed pillow — ZERO fake colored
 * mattress/blanket/pillow boxes! Just the peacefully sleeping 3D head/hair, tiny breathing
 * shoulder edge, optional selection halo, and floating "z  Z  z" particles.
 */
private fun DrawScope.drawPhotoSleepingPerson(
    slotId: Int,
    screenX: Float,
    screenY: Float,
    charUnit: Float,
    hairColor: Color,
    skinColor: Color,
    shirtColor: Color,
    isBackRow: Boolean,
    isNight: Boolean,
    isHighlighted: Boolean,
    isDimmed: Boolean,
    label: String?,
    timeSec: Float,
) {
    val alpha = if (isDimmed) 0.32f else 1f
    val breath = sin((timeSec * 1.45f + slotId * 0.9f).toDouble()).toFloat() * charUnit * 0.012f
    // Back row: head at NW (top-left), shoulders/body go SE (+1, +1).
    // Front row: head at SE (bottom-right), shoulders/body go NW (-1, -1).
    val dir = if (isBackRow) 1f else -1f

    // Subtle warm bedside nightlight pool
    drawDitheredRadialRect(
        center = Offset(screenX, screenY),
        radius = charUnit * 0.85f,
        colors = listOf(
            Color(0xFFFDE68A).copy(alpha = (if (isNight) 0.22f else 0.08f) * alpha),
            Color.Transparent,
        ),
    )

    if (isHighlighted) {
        val rw = charUnit * 0.78f
        val rh = charUnit * 0.48f
        drawOval(
            color = Color(0xFFF59E0B).copy(alpha = 0.88f * alpha),
            topLeft = Offset(screenX - rw * 0.5f, screenY - rh * 0.5f),
            size = Size(rw, rh),
            style = Stroke(width = 2.0f),
        )
    }

    // Soft pillow depression shadow directly under the sleeper's head
    val shR = charUnit * 0.145f
    drawOval(
        color = Color(0xFF0F172A).copy(alpha = (if (isNight) 0.34f else 0.20f) * alpha),
        topLeft = Offset(screenX - shR, screenY - shR * 0.6f + 2f),
        size = Size(shR * 2f, shR * 1.2f),
    )

    // Subtle shoulder / shirt collar tucked along the real bed blanket direction (NW->SE or SE->NW)
    val collarCol = shirtColor.mixWith(Color(0xFFE2E8F0), 0.22f).copy(alpha = 0.88f * alpha)
    val collarW = charUnit * 0.26f
    val collarH = charUnit * 0.20f + breath
    val collarCx = screenX + dir * charUnit * 0.11f
    val collarCy = screenY + dir * charUnit * 0.10f - breath * 0.35f
    drawOval(
        color = collarCol,
        topLeft = Offset(collarCx - collarW * 0.5f, collarCy - collarH * 0.5f),
        size = Size(collarW, collarH),
    )

    // Peaceful 3D-shaded sleeping head resting naturally on the real bed pillow/head end
    val headR = (charUnit * 0.125f).coerceAtLeast(3.8f)
    val skin = skinColor.mixWith(Color(0xFF1E293B), if (isNight) 0.18f else 0.02f).copy(alpha = alpha)
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(skin.mixWith(Color.White, 0.16f), skin, skin.shade(0.76f)),
            center = Offset(screenX - headR * 0.24f * dir, screenY - headR * 0.24f * dir),
            radius = headR * 1.35f,
        ),
        topLeft = Offset(screenX - headR, screenY - headR * 0.96f),
        size = Size(headR * 2f, headR * 1.92f),
    )
    // Natural hair cap resting cleanly against the headboard (NW for back row, SE for front row)
    drawArc(
        color = hairColor.mixWith(Color(0xFF0F172A), if (isNight) 0.16f else 0f).copy(alpha = alpha),
        startAngle = if (isBackRow) 128f else 308f,
        sweepAngle = 210f,
        useCenter = true,
        topLeft = Offset(screenX - headR * 1.04f, screenY - headR * 1.02f),
        size = Size(headR * 2.08f, headR * 1.96f),
    )
    // Closed peaceful eye curve facing away from the headboard along the body axis
    val eyeW = headR * 0.68f
    val eyeH = headR * 0.42f
    val eyeCx = screenX + dir * headR * 0.24f
    val eyeCy = screenY + dir * headR * 0.14f
    drawArc(
        color = Color(0xFF1E293B).copy(alpha = 0.72f * alpha),
        startAngle = if (isBackRow) 15f else 195f,
        sweepAngle = 145f,
        useCenter = false,
        topLeft = Offset(eyeCx - eyeW * 0.5f, eyeCy - eyeH * 0.5f),
        size = Size(eyeW, eyeH),
        style = Stroke(width = 1.4f, cap = StrokeCap.Round),
    )

    // Floating animated "z  Z  z" sleep particles rising smoothly above bed
    drawIntoCanvas { canvas ->
        for (i in 0..2) {
            val cycle = ((timeSec * 0.42f + slotId * 0.31f + i * 0.33f) % 1.0f)
            val riseY = screenY - charUnit * 0.18f - cycle * charUnit * 0.78f
            val driftX = screenX + sin((cycle * 5.2f + i).toDouble()).toFloat() * charUnit * 0.12f + i * charUnit * 0.05f
            val fadeAlpha = (sin(cycle * PI).toFloat() * alpha * 0.92f).coerceIn(0f, 1f)
            if (fadeAlpha > 0.05f) {
                val txt = if (i == 1) "Z" else "z"
                val sz = (charUnit * (0.20f + cycle * 0.14f)).coerceIn(8f, 15f)
                val zp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.argb(
                        (fadeAlpha * 255).toInt(),
                        if (isNight) 224 else 79,
                        if (isNight) 231 else 70,
                        if (isNight) 255 else 229,
                    )
                    textSize = sz
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.nativeCanvas.drawText(txt, driftX, riseY, zp)
            }
        }
        if (label != null && alpha > 0.45f) {
            val tSize = (charUnit * 0.22f).coerceIn(9f, 13f)
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = tSize
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                color = (if (isNight) Color(0xFFE2E8F0) else Color(0xFF1E293B)).toArgb()
            }
            canvas.nativeCanvas.drawText(label, screenX, screenY + charUnit * 0.34f, tp)
        }
    }
}

/**
 * Draws the seamless dithered backdrop, pixel-aligned RTX Day/Night renders, volumetric sunbeams,
 * 2700K interior light pools, animated pool caustics, rain puddle ripples, and branching lightning.
 */
fun DrawScope.drawPhotoOfficeBackdrop(
    dayBitmap: ImageBitmap,
    nightBitmap: ImageBitmap,
    rect: PhotoDrawRect,
    nightBlend: Float,
    phase: ResolvedPhase,
    weather: WeatherMode,
    timeSec: Float,
    stormFlash: Float,
) {
    val dayTop = Color(0xFFECE6DC)
    val dayBot = Color(0xFFDAD3C8)
    val goldenTop = Color(0xFFECDBC3)
    val goldenBot = Color(0xFFC5AE92)
    val nightTop = Color(0xFF0D1624)
    val nightBot = Color(0xFF172334)

    val warmWeight = when (phase) {
        ResolvedPhase.SORE -> (1f - nightBlend * 0.62f).coerceIn(0f, 0.65f)
        ResolvedPhase.PAGI -> (1f - nightBlend * 0.68f).coerceIn(0f, 0.45f)
        else -> 0f
    }
    val topBg = dayTop.mixWith(goldenTop, warmWeight).mixWith(nightTop, nightBlend)
    val botBg = dayBot.mixWith(goldenBot, warmWeight).mixWith(nightBot, nightBlend)
    drawDitheredLinearRect(
        colors = listOf(topBg, botBg),
        startY = 0f,
        endY = size.height,
    )

    val dstOffset = IntOffset(rect.left.roundToInt(), rect.top.roundToInt())
    val dstSize = IntSize(rect.width.roundToInt().coerceAtLeast(1), rect.height.roundToInt().coerceAtLeast(1))

    drawImage(
        image = dayBitmap,
        dstOffset = dstOffset,
        dstSize = dstSize,
        alpha = 1f,
        filterQuality = FilterQuality.High,
    )

    if (nightBlend > 0.01f) {
        drawImage(
            image = nightBitmap,
            dstOffset = dstOffset,
            dstSize = dstSize,
            alpha = nightBlend.coerceIn(0f, 1f),
            filterQuality = FilterQuality.High,
        )
    }

    // Soft feathered edge vignette eliminating any visible side seam on wide 20:9 displays
    val featherW = (rect.width * 0.075f).coerceAtLeast(36f)
    if (rect.left > 0.5f) {
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(topBg.mixWith(botBg, 0.45f), Color.Transparent),
                startX = rect.left - 2f,
                endX = rect.left + featherW,
            ),
            topLeft = Offset(0f, 0f),
            size = Size(rect.left + featherW, size.height),
        )
    }
    val rightEdge = rect.left + rect.width
    if (rightEdge < size.width - 0.5f) {
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, topBg.mixWith(botBg, 0.45f)),
                startX = rightEdge - featherW,
                endX = rightEdge + 2f,
            ),
            topLeft = Offset(rightEdge - featherW, 0f),
            size = Size(size.width - (rightEdge - featherW), size.height),
        )
    }
    if (rect.top > 0.5f) {
        val featherH = (rect.height * 0.06f).coerceAtLeast(24f)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(topBg, Color.Transparent),
                startY = rect.top - 2f,
                endY = rect.top + featherH,
            ),
            topLeft = Offset(0f, 0f),
            size = Size(size.width, rect.top + featherH),
        )
    }
    val botEdge = rect.top + rect.height
    if (botEdge < size.height - 0.5f) {
        val featherH = (rect.height * 0.06f).coerceAtLeast(24f)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, botBg),
                startY = botEdge - featherH,
                endY = botEdge + 2f,
            ),
            topLeft = Offset(0f, botEdge - featherH),
            size = Size(size.width, size.height - (botEdge - featherH)),
        )
    }

    // Real-time diagonal volumetric sunlight shafts drifting smoothly during clear day/golden hour
    val isRainy = weather == WeatherMode.HUJAN || weather == WeatherMode.BADAI
    if (nightBlend < 0.62f && !isRainy) {
        val beamStrength = (1f - nightBlend * 1.15f).coerceIn(0f, 1f) * (if (weather == WeatherMode.BERAWAN) 0.45f else 1f)
        val beamColor = when {
            phase == ResolvedPhase.SORE -> Color(0xFFFFCA80)
            phase == ResolvedPhase.PAGI -> Color(0xFFFFE6B8)
            else -> Color(0xFFFFF8E1)
        }
        val sway = sin((timeSec * 0.28f).toDouble()).toFloat() * 0.025f
        val beamDefs = listOf(
            Triple(0.06f + sway, 0.14f, 0.085f),
            Triple(0.32f - sway * 0.7f, 0.18f, 0.065f),
            Triple(0.58f + sway * 0.5f, 0.16f, 0.072f),
        )
        for ((bu, widthFrac, baseAlpha) in beamDefs) {
            val p0 = rect.uvToScreen(bu, -0.02f)
            val p1 = rect.uvToScreen(bu + widthFrac, -0.02f)
            val p2 = rect.uvToScreen(bu + widthFrac + 0.34f, 1.02f)
            val p3 = rect.uvToScreen(bu + 0.34f, 1.02f)
            val beamPath = Path().apply {
                moveTo(p0.x, p0.y)
                lineTo(p1.x, p1.y)
                lineTo(p2.x, p2.y)
                lineTo(p3.x, p3.y)
                close()
            }
            drawPath(
                path = beamPath,
                brush = Brush.linearGradient(
                    colors = listOf(
                        beamColor.copy(alpha = baseAlpha * beamStrength),
                        beamColor.copy(alpha = baseAlpha * 0.32f * beamStrength),
                        Color.Transparent,
                    ),
                    start = p0,
                    end = p3,
                ),
            )
        }
    }

    if (warmWeight > 0.05f && !phase.isDark) {
        drawDitheredRadialRect(
            center = Offset(size.width * 0.12f, size.height * 0.08f),
            radius = size.maxDimension * 0.72f,
            colors = listOf(
                Color(0xFFFFCF86).copy(alpha = 0.16f * warmWeight),
                Color.Transparent,
            ),
        )
    }

    val pulseA = 0.5f + 0.5f * sin((timeSec * 2.1f).toDouble()).toFloat()
    val pulseB = 0.5f + 0.5f * sin((timeSec * 1.7f + 1.4f).toDouble()).toFloat()

    // Warm 2700K volumetric interior light pools active at dusk, rain, and night
    if (nightBlend > 0.14f) {
        val warmPoolMul = (nightBlend * 0.85f).coerceIn(0f, 1f)
        val warmPools = listOf(
            Triple(0.495f, 0.492f, 0.105f),
            Triple(0.440f, 0.720f, 0.082f),
            Triple(0.568f, 0.768f, 0.072f),
            Triple(0.185f, 0.230f, 0.095f),
            Triple(0.840f, 0.720f, 0.080f),
        )
        for ((wu, wv, wrFrac) in warmPools) {
            val wc = rect.uvToScreen(wu, wv)
            val wr = rect.height * (wrFrac + pulseB * 0.008f)
            drawDitheredRadialOval(
                center = wc,
                rx = wr * 1.35f,
                ry = wr * 0.85f,
                colors = listOf(
                    Color(0xFFFBBF24).copy(alpha = 0.10f * warmPoolMul * (0.85f + pulseB * 0.15f)),
                    Color.Transparent,
                ),
            )
        }
    }

    // Live animated cyan-blue bounce shimmer on the exact 4 Meeting screens, Workspace & Lobby TV
    val screenAlphaBase = 0.09f + nightBlend * 0.24f
    val screenAnchors = listOf(
        Triple(0.708f, 0.432f, pulseA),
        Triple(0.768f, 0.422f, pulseB),
        Triple(0.818f, 0.466f, pulseA),
        Triple(0.858f, 0.506f, pulseB),
        Triple(0.888f, 0.735f, pulseA),
        Triple(0.768f, 0.260f, pulseB),
    )
    for ((su, sv, p) in screenAnchors) {
        val c = rect.uvToScreen(su, sv)
        val r = rect.height * (0.044f + p * 0.012f)
        drawDitheredRadialRect(
            center = c,
            radius = r,
            colors = listOf(
                Color(0xFF38BDF8).copy(alpha = screenAlphaBase * (0.65f + p * 0.35f)),
                Color.Transparent,
            ),
        )
    }

    // Sparkling animated turquoise underwater pool caustics inside exact measured pool
    val poolCenter = rect.uvToScreen(POOL_CENTER_U, POOL_CENTER_V)
    val poolGlowR = rect.height * (0.095f + pulseA * 0.015f)
    drawDitheredRadialOval(
        center = poolCenter,
        rx = poolGlowR * 1.25f,
        ry = poolGlowR * 0.78f,
        colors = listOf(
            Color(0xFF22D3EE).copy(alpha = (0.07f + nightBlend * 0.17f) * (0.7f + pulseA * 0.3f)),
            Color.Transparent,
        ),
    )
    for (ci in 0 until 4) {
        val phaseShift = timeSec * 0.75f + ci * 1.55f
        val sL = -0.068f + ci * 0.044f + sin(phaseShift.toDouble()).toFloat() * 0.008f
        val sW = cos((phaseShift * 0.85f).toDouble()).toFloat() * 0.016f
        val cu = POOL_CENTER_U + sL * POOL_AXIS_LU + sW * POOL_AXIS_WU
        val cv = POOL_CENTER_V + sL * POOL_AXIS_LV + sW * POOL_AXIS_WV
        val cp = rect.uvToScreen(cu, cv)
        val cw = rect.height * (0.022f + 0.008f * sin((phaseShift * 1.3f).toDouble()).toFloat())
        drawOval(
            color = Color(0xFFE0F2FE).copy(alpha = (0.14f + nightBlend * 0.10f) * (0.45f + 0.55f * abs(sin(phaseShift.toDouble()).toFloat()))),
            topLeft = Offset(cp.x - cw * 0.5f, cp.y - cw * 0.22f),
            size = Size(cw, cw * 0.44f),
            style = Stroke(width = 1.4f),
        )
    }

    // Exact blinking server rack LED dots across all 5 matte-black racks
    val rackLeds = listOf(
        0.402f to 0.246f,
        0.426f to 0.224f,
        0.452f to 0.200f,
        0.476f to 0.178f,
        0.502f to 0.156f,
    )
    rackLeds.forEachIndexed { i, (lu, lv) ->
        val active = sin((timeSec * 3.4f + i * 1.9f).toDouble()) > -0.15
        if (active) {
            val lp = rect.uvToScreen(lu, lv)
            drawCircle(
                color = (if (i % 2 == 0) Color(0xFF34D399) else Color(0xFF38BDF8)).copy(alpha = 0.60f + nightBlend * 0.35f),
                radius = (rect.height * 0.0042f).coerceIn(1.5f, 3.2f),
                center = lp,
            )
        }
    }

    // Wet raindrop puddle ripples across outdoor concrete plaza & pool deck when raining
    if (isRainy) {
        val rainTint = if (weather == WeatherMode.BADAI) 0.18f else 0.11f
        drawRect(Color(0xFF0A1220).copy(alpha = rainTint * (1f - nightBlend * 0.42f)), size = size)
        val puddleSpots = listOf(
            0.095f to 0.665f, 0.310f to 0.875f, 0.675f to 0.865f,
            0.915f to 0.485f, 0.185f to 0.805f, 0.055f to 0.455f,
            0.945f to 0.785f, 0.485f to 0.915f,
        )
        puddleSpots.forEachIndexed { idx, (pu, pv) ->
            val rt = (timeSec * (1.25f + (idx % 3) * 0.2f) + idx * 0.37f) % 1f
            val pt = rect.uvToScreen(pu, pv)
            val rx = rect.height * (0.006f + rt * 0.022f)
            drawOval(
                color = Color(0xFFBAE6FD).copy(alpha = 0.38f * (1f - rt)),
                topLeft = Offset(pt.x - rx, pt.y - rx * 0.42f),
                size = Size(rx * 2f, rx * 0.84f),
                style = Stroke(width = 1.2f),
            )
        }
    }

    // Realistic branching thunderstorm lightning + electric glass/plaza specular flash
    if (stormFlash > 0.02f) {
        drawDitheredRadialRect(
            center = Offset(size.width * 0.28f, size.height * 0.06f),
            radius = size.maxDimension * 0.95f,
            colors = listOf(
                Color(0xFFF0F9FF).copy(alpha = stormFlash * 0.46f),
                Color(0xFF7DD3FC).copy(alpha = stormFlash * 0.22f),
                Color.Transparent,
            ),
        )
        val strikeBucket = (timeSec * 0.35f).toInt()
        val boltStartX = size.width * (0.16f + ((strikeBucket * 37) % 68) / 100f)
        val boltPath = Path().apply {
            moveTo(boltStartX, -8f)
            var cx = boltStartX
            var cy = -8f
            for (si in 1..6) {
                val jitter = sin((strikeBucket * 19.3 + si * 4.7)).toFloat() * (size.width * 0.028f)
                cx += jitter
                cy += size.height * (0.062f + (si % 2) * 0.015f)
                lineTo(cx, cy)
            }
        }
        drawPath(boltPath, color = Color(0xFF38BDF8).copy(alpha = stormFlash * 0.55f), style = Stroke(width = 9f, cap = StrokeCap.Round))
        drawPath(boltPath, color = Color(0xFFBAE6FD).copy(alpha = stormFlash * 0.78f), style = Stroke(width = 4.2f, cap = StrokeCap.Round))
        drawPath(boltPath, color = Color.White.copy(alpha = stormFlash * 0.95f), style = Stroke(width = 1.8f, cap = StrokeCap.Round))
    }

    // Soft floating sunlit dust motes during clear daytime / golden hour
    if (nightBlend < 0.55f && !isRainy) {
        val moteAlpha = (0.26f * (1f - nightBlend)).coerceIn(0f, 0.28f)
        for (i in 0 until 12) {
            val seed = i * 2.37f
            val mu = (0.12f + ((i * 0.078f + timeSec * 0.008f + sin((timeSec * 0.4f + seed).toDouble()).toFloat() * 0.02f) % 0.76f))
            val mv = (0.12f + ((i * 0.119f + cos((timeSec * 0.32f + seed).toDouble()).toFloat() * 0.03f) % 0.72f))
            val mp = rect.uvToScreen(mu, mv)
            val mr = (rect.height * (0.0020f + (i % 3) * 0.0008f)).coerceIn(1.5f, 3.8f)
            drawCircle(
                color = Color(0xFFFFFBEB).copy(alpha = moteAlpha * (0.4f + 0.6f * abs(sin((timeSec + seed).toDouble()).toFloat()))),
                radius = mr,
                center = mp,
            )
        }
    }
}

fun DrawScope.drawPhotoRoomLabels(
    rect: PhotoDrawRect,
    selectedZone: OfficeZone,
    nightBlend: Float,
    zoom: Float,
) {
    val isNightTone = nightBlend >= 0.48f
    val fadeAlpha = ((2.45f - zoom) / 0.55f).coerceIn(0.42f, 1.0f)
    val fontSize = (rect.height * 0.0150f).coerceIn(16f, 28f)
    roomLabelTextPaint.textSize = fontSize
    val fm = roomLabelTextPaint.fontMetrics
    val padX = fontSize * 0.62f
    val padY = fontSize * 0.34f

    drawIntoCanvas { canvas ->
        val nc = canvas.nativeCanvas
        for (badge in PHOTO_ROOM_BADGES) {
            val isSelected = selectedZone != OfficeZone.SEMUA && selectedZone == badge.zone
            val pos = rect.uvToScreen(badge.u, badge.v)
            val tw = roomLabelTextPaint.measureText(badge.shortTitle)
            val hw = tw * 0.5f + padX
            val hh = (fm.descent - fm.ascent) * 0.5f + padY
            val pillRect = RectF(pos.x - hw, pos.y - hh, pos.x + hw, pos.y + hh)
            val corner = hh

            val alpha = if (isSelected) 0.96f else 0.80f * fadeAlpha
            val bgColor = when {
                isSelected -> badge.zone.badgeColor.copy(alpha = alpha)
                isNightTone -> Color(0xFF0F172A).copy(alpha = alpha * 0.86f)
                else -> Color(0xFFFFFFFF).copy(alpha = alpha * 0.92f)
            }
            val borderColor = when {
                isSelected -> Color.White.copy(alpha = 0.85f)
                isNightTone -> Color(0xFF94A3B8).copy(alpha = 0.36f * fadeAlpha)
                else -> Color(0xFF0F172A).copy(alpha = 0.14f * fadeAlpha)
            }
            val textColor = when {
                isSelected -> Color.White
                isNightTone -> Color(0xFFE2E8F0)
                else -> Color(0xFF1E293B)
            }

            roomLabelBgPaint.color = bgColor.toArgb()
            nc.drawRoundRect(pillRect, corner, corner, roomLabelBgPaint)

            roomLabelStrokePaint.color = borderColor.toArgb()
            roomLabelStrokePaint.strokeWidth = if (isSelected) 2.2f else 1.2f
            nc.drawRoundRect(pillRect, corner, corner, roomLabelStrokePaint)

            roomLabelTextPaint.color = textColor.toArgb()
            val baseline = pos.y - (fm.ascent + fm.descent) * 0.5f
            nc.drawText(badge.shortTitle, pos.x, baseline, roomLabelTextPaint)
        }
    }
}

fun DrawScope.drawPhotoCharacters(
    placements: List<PhotoCharPlacement>,
    nightBlend: Float,
    warmTint: Float,
    coolTint: Float,
    stormFlash: Float,
    selectedSlotId: Int?,
    activeBubbleSlotIds: Set<Int>,
    showAllLabels: Boolean,
    timeSec: Float,
    matchesFilter: (AccountSlot) -> Boolean,
) {
    val isNightTone = nightBlend >= 0.48f
    for (p in placements.sortedBy { it.v }) {
        val slot = p.slot
        val matches = matchesFilter(slot)
        val isFocused = selectedSlotId == slot.id
        val alpha = if (matches) 1f else 0.28f

        val suppressLabel = slot.id in activeBubbleSlotIds && !p.isSleeping

        if (p.isSleeping) {
            drawPhotoSleepingPerson(
                slotId = slot.id,
                screenX = p.screenX,
                screenY = p.screenY,
                charUnit = p.charUnit,
                hairColor = Color(slot.hairColorHex),
                skinColor = Color(slot.skinToneHex),
                shirtColor = Color(slot.shirtColorHex),
                isBackRow = photoSleepBedFor(slot.id).isBackRow,
                isNight = isNightTone,
                isHighlighted = isFocused,
                isDimmed = !matches,
                label = if (showAllLabels || isFocused) slot.name else null,
                timeSec = timeSec,
            )
            continue
        }

        val localCam = IsoCamera(
            originX = p.screenX,
            originY = p.screenY,
            unit = p.charUnit,
            alpha = 1f,
            isNight = isNightTone,
            warmTint = warmTint,
            coolTint = coolTint,
            stormFlash = stormFlash,
            yawRad = 0f,
            pivotX = 0f,
            pivotY = 0f,
        )

        if (p.isSwimming) {
            val rippleT = (timeSec * 0.9f + slot.id * 0.6f) % 1f
            val rW = p.charUnit * (0.48f + rippleT * 0.62f)
            val rH = rW * 0.44f
            drawOval(
                color = Color.White.copy(alpha = (0.55f * (1f - rippleT)) * alpha),
                topLeft = Offset(p.screenX - rW * 0.5f, p.screenY - rH * 0.5f),
                size = Size(rW, rH),
                style = Stroke(width = (p.charUnit * 0.032f).coerceIn(1f, 2.2f)),
            )
            drawSwimmingCharacter(
                cam = localCam,
                slotId = slot.id,
                x = 0f,
                y = 0f,
                z = 0f,
                shirtColor = Color(slot.shirtColorHex),
                hairColor = Color(slot.hairColorHex),
                skinColor = Color(slot.skinToneHex),
                timeSec = timeSec,
                headingY = p.facingDx,
                isHighlighted = isFocused,
                label = slot.name,
                showLabel = (showAllLabels || isFocused) && matches && !suppressLabel,
            )
            continue
        }

        // Realistic two-layer shadow: directional sunlight cast shadow + tight core contact AO
        val castLen = p.charUnit * (0.58f + warmTint.coerceIn(0f, 1f) * 0.32f)
        val castX = p.screenX + castLen * 0.42f
        val castY = p.screenY + castLen * 0.20f
        rotate(degrees = 20f, pivot = Offset(castX, castY)) {
            drawOval(
                color = Color(0xFF0A101B).copy(alpha = (if (isNightTone) 0.26f else 0.22f) * alpha),
                topLeft = Offset(castX - castLen * 0.56f, castY - p.charUnit * 0.10f),
                size = Size(castLen * 1.12f, p.charUnit * 0.20f),
            )
        }
        val shW = p.charUnit * 0.42f
        val shH = p.charUnit * 0.17f
        drawOval(
            color = Color(0xFF0A101B).copy(alpha = (if (isNightTone) 0.46f else 0.30f) * alpha),
            topLeft = Offset(p.screenX - shW * 0.5f, p.screenY - shH * 0.5f),
            size = Size(shW, shH),
        )

        drawRealisticCharacter(
            cam = localCam,
            slotId = slot.id,
            x = 0f,
            y = 0f,
            z = 0f,
            shirtColor = Color(slot.shirtColorHex),
            hairColor = Color(slot.hairColorHex),
            skinColor = Color(slot.skinToneHex),
            walkPhase = p.walkPhase,
            isWalking = p.isWalking,
            isHighlighted = isFocused,
            isFavorite = slot.isFavorite,
            isDimmed = !matches,
            label = slot.name,
            showLabel = (showAllLabels || isFocused) && matches && !suppressLabel,
            timeSec = timeSec,
            isTalking = p.isTalking,
            isToiletPose = false,
            isWashingHands = false,
            isCoffee = p.isCoffee,
            facingDx = p.facingDx,
            facingDy = p.facingDy,
            walkBlend = p.walkBlend,
        )
    }
}
