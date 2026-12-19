package com.example.ui.office

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.example.data.OfficeZone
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

object OfficeFloorPlan {
    // Ground floor footprint: X=0..10.8, Y=0..10.0
    const val BASE_W = 10.8f
    const val BASE_D = 10.0f
    const val L1_Z = 0.0f
    const val L2_Z = 2.35f
    const val L3_Z = 4.65f
    const val WALL_H = 1.85f

    // Tight, obstacle-free walkable aisles inside each room (zero clipping into desks/beds/pool!)
    fun boundsFor(zone: OfficeZone): RoomBounds = when (zone) {
        // Kafe open aisle between espresso bar (y<=1.08), daybed (x>=3.90), and cafe tables (y>=2.55)
        OfficeZone.KAFE -> RoomBounds(1.50f, 3.60f, 1.38f, 2.02f, L1_Z + 0.16f)
        // Lobby open entrance corridor between conference table (y<=7.05), east daybeds (x>=4.75), and reception
        OfficeZone.LOBBY -> RoomBounds(2.68f, 4.46f, 7.62f, 8.78f, L1_Z + 0.16f)
        // Kolam open deck strip alongside the pool (pool x=6.55..9.60, y=2.80..7.15)
        OfficeZone.KOLAM -> RoomBounds(5.94f, 6.32f, 3.15f, 6.85f, L1_Z + 0.16f)
        // Command center central aisle between shifted desk rows
        OfficeZone.COMMAND -> RoomBounds(0.95f, 4.15f, 1.66f, 2.04f, L2_Z + 0.16f)
        // Ruang kerja central corridor between shifted desk rows
        OfficeZone.KERJA -> RoomBounds(0.95f, 4.15f, 5.98f, 6.34f, L2_Z + 0.16f)
        // Server lab open aisle between server racks (y<=0.90), cot (x>=7.62), and workbench (y>=2.02)
        OfficeZone.SERVER -> RoomBounds(5.68f, 7.36f, 1.32f, 1.80f, L2_Z + 0.16f)
        // Studio musik open floor between console (y<=1.56), daybed (x>=3.72), and producer sofa (y>=3.12)
        OfficeZone.MUSIK -> RoomBounds(0.95f, 3.44f, 2.02f, 2.68f, L3_Z + 0.16f)
        // Game & cinema open right-hand lounge corridor
        OfficeZone.GAME -> RoomBounds(3.85f, 4.28f, 5.40f, 7.60f, L3_Z + 0.16f)
        OfficeZone.SEMUA -> RoomBounds(2.68f, 4.46f, 7.62f, 8.78f, L1_Z + 0.16f)
    }

    /**
     * Exact architectural sleeping coordinates anchored directly on dedicated beds, daybeds,
     * capsule pods, sofas, or teak pool loungers — ZERO random floor sleeping!
     */
    fun sleepSpotFor(zone: OfficeZone, indexInZone: Int): SleepSpot {
        val idx = indexInZone.coerceAtLeast(0)
        return when (zone) {
            OfficeZone.KAFE -> {
                val base = L1_Z + 0.18f
                when (idx % 2) {
                    0 -> SleepSpot(x = 4.49f, y = 0.89f, z = base + 0.20f, alongY = false, needsMattress = false) // NE reading daybed
                    else -> SleepSpot(x = 0.76f, y = 3.22f, z = base + 0.26f, alongY = true, needsMattress = false) // West amber lounge sofa
                }
            }
            OfficeZone.LOBBY -> {
                val base = L1_Z + 0.18f
                when (idx % 2) {
                    0 -> SleepSpot(x = 5.07f, y = 6.18f, z = base + 0.20f, alongY = true, needsMattress = false) // East daybed #1
                    else -> SleepSpot(x = 5.07f, y = 7.98f, z = base + 0.20f, alongY = true, needsMattress = false) // East daybed #2
                }
            }
            OfficeZone.KOLAM -> {
                val base = L1_Z + 0.18f
                when (idx % 2) {
                    0 -> SleepSpot(x = 6.73f, y = 1.61f, z = base + 0.17f, alongY = true, needsMattress = false) // Left pool lounger
                    else -> SleepSpot(x = 8.14f, y = 1.61f, z = base + 0.17f, alongY = true, needsMattress = false) // Right pool lounger
                }
            }
            OfficeZone.COMMAND -> {
                val base = L2_Z + 0.18f
                when (idx % 2) {
                    0 -> SleepSpot(x = 1.63f, y = 3.96f, z = base + 0.20f, alongY = false, needsMattress = false) // Capsule nap pod #1
                    else -> SleepSpot(x = 3.19f, y = 3.96f, z = base + 0.20f, alongY = false, needsMattress = false) // Capsule nap pod #2
                }
            }
            OfficeZone.KERJA -> {
                val base = L2_Z + 0.18f
                when (idx % 2) {
                    0 -> SleepSpot(x = 1.63f, y = 8.26f, z = base + 0.20f, alongY = false, needsMattress = false) // Quiet oak daybed #1
                    else -> SleepSpot(x = 3.19f, y = 8.26f, z = base + 0.20f, alongY = false, needsMattress = false) // Quiet oak daybed #2
                }
            }
            OfficeZone.SERVER -> {
                val base = L2_Z + 0.18f
                when (idx % 2) {
                    0 -> SleepSpot(x = 6.85f, y = 3.88f, z = base + 0.20f, alongY = false, needsMattress = false) // Engineer recovery cot
                    else -> SleepSpot(x = 7.96f, y = 2.04f, z = base + 0.20f, alongY = true, needsMattress = false) // Spare side cot
                }
            }
            OfficeZone.MUSIK -> {
                val base = L3_Z + 0.18f
                when (idx % 2) {
                    0 -> SleepSpot(x = 2.24f, y = 3.44f, z = base + 0.26f, alongY = false, needsMattress = false) // Producer sofa-bed
                    else -> SleepSpot(x = 4.03f, y = 2.64f, z = base + 0.20f, alongY = true, needsMattress = false) // Acoustic lounge daybed
                }
            }
            OfficeZone.GAME -> {
                val base = L3_Z + 0.18f
                when (idx % 2) {
                    0 -> SleepSpot(x = 1.92f, y = 6.55f, z = base + 0.26f, alongY = true, needsMattress = false) // Front cinema sofa
                    else -> SleepSpot(x = 3.16f, y = 6.55f, z = base + 0.26f, alongY = true, needsMattress = false) // Rear cinema sofa
                }
            }
            OfficeZone.SEMUA -> SleepSpot(x = 5.07f, y = 6.18f, z = L1_Z + 0.38f, alongY = true, needsMattress = false)
        }
    }
}

fun DrawScope.drawGroundAndLandscaping(cam: IsoCamera, timeSec: Float = 0f) {
    // Deep studio ambient contact shadow beneath the architectural diorama plinth
    val s0 = cam.project(-0.95f, -0.72f, -0.02f)
    val s1 = cam.project(OfficeFloorPlan.BASE_W + 1.48f, -0.72f, -0.02f)
    val s2 = cam.project(OfficeFloorPlan.BASE_W + 1.48f, OfficeFloorPlan.BASE_D + 1.38f, -0.02f)
    val s3 = cam.project(-0.95f, OfficeFloorPlan.BASE_D + 1.38f, -0.02f)
    drawIsoQuad(
        s0, s1, s2, s3,
        fill = Color(0xFF0A1020).copy(alpha = (if (cam.isNight) 0.48f else 0.12f) * cam.alpha),
    )

    // Wide crisp travertine architectural ground plinth
    drawIsoBeveledSlab(
        cam = cam,
        x = -0.68f, y = -0.68f, z = -0.34f,
        dx = OfficeFloorPlan.BASE_W + 1.36f,
        dy = OfficeFloorPlan.BASE_D + 1.36f,
        dz = 0.36f,
        topColor = Color(0xFFF6F5F1),
        leftColor = Color(0xFFE3E1DA),
        rightColor = Color(0xFFCCC9C0),
        drawOverhangAo = false,
    )

    // Subtle limestone courtyard paving lines along front walkway
    for (i in 0..8) {
        val px = 0.2f + i * 1.2f
        val a = cam.project(px, OfficeFloorPlan.BASE_D + 0.58f, 0.025f)
        val b = cam.project(px, OfficeFloorPlan.BASE_D + 0.68f, 0.025f)
        drawLine(Color(0x160F172A).copy(alpha = 0.08f * cam.alpha), a, b, strokeWidth = 0.8f)
    }
    // Stone stepping pavers leading right to front lobby steps
    for (pi in 0..2) {
        drawIsoBox(
            cam,
            x = 3.56f + pi * 0.44f,
            y = OfficeFloorPlan.BASE_D + 0.66f,
            z = 0.02f,
            dx = 0.34f,
            dy = 0.24f,
            dz = 0.025f,
            topColor = Color(0xFFE7E5E4),
            leftColor = Color(0xFFD6D3D1),
            rightColor = Color(0xFFBFB9B4),
        )
    }

    // Outer landscaped grass lawn beds (leaving clear stone apron for front stairs)
    drawIsoBox(cam, -0.58f, -0.58f, 0.02f, OfficeFloorPlan.BASE_W + 1.16f, 0.56f, 0.055f, Color(0xFF639A48), Color(0xFF4F8039), Color(0xFF416B2F))
    drawIsoBox(cam, -0.58f, -0.02f, 0.02f, 0.56f, OfficeFloorPlan.BASE_D + 0.6f, 0.055f, Color(0xFF5A9042), Color(0xFF4B7A36), Color(0xFF3E652D))
    drawIsoBox(cam, OfficeFloorPlan.BASE_W + 0.02f, -0.02f, 0.02f, 0.56f, OfficeFloorPlan.BASE_D + 0.6f, 0.055f, Color(0xFF52863B), Color(0xFF437030), Color(0xFF375C27))
    drawIsoBox(cam, -0.02f, OfficeFloorPlan.BASE_D + 0.02f, 0.02f, 3.16f, 0.56f, 0.055f, Color(0xFF5B9142), Color(0xFF4B7936), Color(0xFF3E652D))
    drawIsoBox(cam, 5.20f, OfficeFloorPlan.BASE_D + 0.02f, 0.02f, 5.40f, 0.56f, 0.055f, Color(0xFF5B9142), Color(0xFF4B7936), Color(0xFF3E652D))

    // Back trimmed boxwood hedges along outer rear walls
    drawRealisticHedgeRow(cam, -0.5f, -0.5f, 0.07f, 11.1f, 0.42f, 0.36f)
    drawRealisticHedgeRow(cam, -0.5f, -0.1f, 0.07f, 0.42f, 10.3f, 0.36f)

    // Tall architectural corner trees behind the building
    drawRealisticTree(cam, -0.25f, 1.5f, 0.08f, scale = 0.96f, variant = 0, timeSec = timeSec)
    drawRealisticTree(cam, -0.25f, 4.9f, 0.08f, scale = 0.88f, variant = 1, timeSec = timeSec)
    drawRealisticTree(cam, 2.2f, -0.3f, 0.08f, scale = 0.90f, variant = 2, timeSec = timeSec)
    drawRealisticTree(cam, 6.2f, -0.3f, 0.08f, scale = 0.98f, variant = 0, timeSec = timeSec)
    drawRealisticTree(cam, 10.2f, -0.25f, 0.08f, scale = 0.90f, variant = 1, timeSec = timeSec)
}

fun DrawScope.drawFrontForegroundLandscaping(cam: IsoCamera, timeSec: Float) {
    // Grand front travertine entrance stairs descending OUTWARD from Lobby double glass doors
    drawIsoStaircase(
        cam = cam,
        x = 3.24f,
        y = OfficeFloorPlan.BASE_D - 0.02f,
        zBottom = 0.02f,
        zTop = 0.19f,
        width = 1.88f,
        length = 0.66f,
        steps = 4,
        alongX = false,
        reverse = true,
    )

    // Front neatly trimmed hedges flanking the entrance cleanly
    drawRealisticHedgeRow(cam, 0.1f, OfficeFloorPlan.BASE_D + 0.08f, 0.07f, 2.94f, 0.42f, 0.32f)
    drawRealisticHedgeRow(cam, 5.34f, OfficeFloorPlan.BASE_D + 0.08f, 0.07f, 5.05f, 0.42f, 0.32f)
    drawRealisticHedgeRow(cam, OfficeFloorPlan.BASE_W + 0.08f, 0.4f, 0.07f, 0.42f, 9.6f, 0.32f)

    // Side & front realistic trees planted in grass beds
    drawRealisticTree(cam, 0.9f, OfficeFloorPlan.BASE_D + 0.30f, 0.08f, scale = 0.90f, variant = 1, timeSec = timeSec)
    drawRealisticTree(cam, 6.2f, OfficeFloorPlan.BASE_D + 0.30f, 0.08f, scale = 0.96f, variant = 0, timeSec = timeSec)
    drawRealisticTree(cam, 9.6f, OfficeFloorPlan.BASE_D + 0.30f, 0.08f, scale = 0.84f, variant = 2, timeSec = timeSec)
    drawRealisticTree(cam, OfficeFloorPlan.BASE_W + 0.32f, 2.3f, 0.08f, scale = 0.98f, variant = 2, timeSec = timeSec)
    drawRealisticTree(cam, OfficeFloorPlan.BASE_W + 0.32f, 6.5f, 0.08f, scale = 0.92f, variant = 0, timeSec = timeSec)

    // Two realistic exterior pedestrians strolling along front sidewalk
    val pWalk = (timeSec * 0.24f) % 1.0f
    val px = 1.4f + pWalk * 7.6f
    val py = OfficeFloorPlan.BASE_D + 1.02f
    drawRealisticCharacter(
        cam = cam,
        slotId = 11,
        x = px, y = py, z = 0.02f,
        shirtColor = Color(0xFF334155),
        hairColor = Color(0xFF0F172A),
        skinColor = Color(0xFFE0AC69),
        walkPhase = timeSec * 6.2f,
        isWalking = true,
        isHighlighted = false,
        isFavorite = false,
        isDimmed = false,
        label = null,
        showLabel = false,
    )
    val pWalk2 = ((timeSec * 0.19f) + 0.55f) % 1.0f
    val px2 = 9.4f - pWalk2 * 7.8f
    drawRealisticCharacter(
        cam = cam,
        slotId = 12,
        x = px2, y = OfficeFloorPlan.BASE_D + 0.82f, z = 0.02f,
        shirtColor = Color(0xFF475569),
        hairColor = Color(0xFF2B1B17),
        skinColor = Color(0xFFF1C27D),
        walkPhase = timeSec * 5.8f + 1.4f,
        isWalking = true,
        isHighlighted = false,
        isFavorite = false,
        isDimmed = false,
        label = null,
        showLabel = false,
    )

    // Sleek architectural garden bollard posts (visible during day, glowing warmly at night)
    val lamps = listOf(
        1.45f to OfficeFloorPlan.BASE_D + 0.58f,
        3.10f to OfficeFloorPlan.BASE_D + 0.58f,
        5.26f to OfficeFloorPlan.BASE_D + 0.58f,
        7.45f to OfficeFloorPlan.BASE_D + 0.58f,
    )
    lamps.forEach { (lx, ly) ->
        val lampBase = cam.project(lx, ly, 0.06f)
        val lampTop = cam.project(lx, ly, 0.44f)
        drawLine(Color(0xFF334155).applyMood(cam), lampBase, lampTop, strokeWidth = (cam.unit * 0.068f).coerceAtLeast(1.8f))
        if (cam.isNight) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFEF08A).copy(alpha = 0.85f * cam.alpha),
                        Color(0xFFF59E0B).copy(alpha = 0.28f * cam.alpha),
                        Color.Transparent,
                    ),
                    center = lampTop,
                    radius = (cam.unit * 0.78f).coerceAtLeast(12f),
                ),
                radius = (cam.unit * 0.78f).coerceAtLeast(12f),
                center = lampTop,
            )
            drawCircle(Color(0xFFFFFBEB).copy(alpha = cam.alpha), radius = (cam.unit * 0.068f).coerceAtLeast(2f), center = lampTop)
        } else {
            drawCircle(Color(0xFFE2E8F0).applyMood(cam), radius = (cam.unit * 0.056f).coerceAtLeast(1.6f), center = lampTop)
        }
    }
}

fun DrawScope.drawFloor1(
    cam: IsoCamera,
    selectedZone: OfficeZone,
    timeSec: Float,
    chars: List<SimCharacter>,
    renderChar: (SimCharacter) -> Unit,
) {
    val z = OfficeFloorPlan.L1_Z
    val baseZ = z + 0.16f

    // Crisp beveled travertine L1 floor slab
    drawIsoBeveledSlab(
        cam = cam,
        x = 0f, y = 0f, z = z,
        dx = OfficeFloorPlan.BASE_W,
        dy = OfficeFloorPlan.BASE_D,
        dz = 0.16f,
        topColor = Color(0xFFFAF9F6),
        leftColor = Color(0xFFE7E4DC),
        rightColor = Color(0xFFCECBC2),
        drawOverhangAo = false,
    )

    // 1. Kafe & Lounge floor (warm European oak planks)
    val cafeDim = selectedZone != OfficeZone.SEMUA && selectedZone != OfficeZone.KAFE
    drawIsoBox(
        cam, 0.16f, 0.16f, baseZ, 5.48f, 4.84f, 0.02f,
        topColor = if (cafeDim) Color(0xFFE8E2D8) else Color(0xFFEBCCB0),
        drawLeft = false, drawRight = false,
    )
    for (py in 1..9) {
        val yy = 0.16f + py * 0.48f
        drawLine(
            Color(0xFF9A6E44).copy(alpha = 0.14f * cam.alpha),
            cam.project(0.16f, yy, baseZ + 0.024f),
            cam.project(5.62f, yy, baseZ + 0.024f),
            strokeWidth = 0.65f,
        )
    }

    // 2. Lobby Utama floor (Calacatta ivory marble tile grid + soft sunlight sheen)
    val lobbyDim = selectedZone != OfficeZone.SEMUA && selectedZone != OfficeZone.LOBBY
    drawIsoBox(
        cam, 0.16f, 5.00f, baseZ, 5.48f, 4.84f, 0.02f,
        topColor = if (lobbyDim) Color(0xFFEBECF0) else Color(0xFFFDF8F5),
        drawLeft = false, drawRight = false,
    )
    for (gx in 1..5) {
        drawLine(
            Color(0x180F172A).copy(alpha = 0.09f * cam.alpha),
            cam.project(gx.toFloat(), 5.00f, baseZ + 0.024f),
            cam.project(gx.toFloat(), 9.84f, baseZ + 0.024f),
            strokeWidth = 0.65f,
        )
    }
    for (gy in 1..4) {
        val yy = 5.00f + gy * 0.96f
        drawLine(
            Color(0x180F172A).copy(alpha = 0.07f * cam.alpha),
            cam.project(0.16f, yy, baseZ + 0.024f),
            cam.project(5.62f, yy, baseZ + 0.024f),
            strokeWidth = 0.65f,
        )
    }

    // 3. Kolam & Taman floor (warm staggered resort teak decking)
    drawIsoBox(
        cam, 5.64f, 0.16f, baseZ, 5.00f, 9.68f, 0.02f,
        topColor = Color(0xFFE3C8A1),
        drawLeft = false, drawRight = false,
    )
    for (py in 1..18) {
        val yy = 0.16f + py * 0.50f
        drawLine(
            Color(0xFF7D5D38).copy(alpha = 0.16f * cam.alpha),
            cam.project(5.64f, yy, baseZ + 0.024f),
            cam.project(10.62f, yy, baseZ + 0.024f),
            strokeWidth = 0.65f,
        )
    }

    // Subtle wall-to-floor AO seam strips
    drawIsoAoSeam(cam, 0.16f, 0.16f, baseZ + 0.022f, dx = 10.46f, dy = 0.28f, strength = 0.12f)
    drawIsoAoSeam(cam, 0.16f, 0.16f, baseZ + 0.022f, dx = 0.28f, dy = 9.66f, strength = 0.12f)

    // Back structural cutaway walls
    drawIsoWallBackRight(cam, 0f, 0f, baseZ, dy = OfficeFloorPlan.BASE_D, dz = OfficeFloorPlan.WALL_H, color = Color(0xFFF4F1EC))
    drawIsoWallBackLeft(cam, 0f, 0f, baseZ, dx = OfficeFloorPlan.BASE_W, dz = OfficeFloorPlan.WALL_H, color = Color(0xFFEEE9E1))

    // Accent wall panels + slatted oak + recessed glass windows + raised 3D signage plaques
    drawIsoWallBackLeft(cam, 0.18f, 0.16f, baseZ + 0.02f, dx = 5.42f, dz = 1.62f, color = Color(0xFFFBE6CE), thickness = 0.08f)
    drawIsoAcousticSlats(cam, 0.55f, 0.25f, baseZ + 0.68f, length = 2.40f, height = 0.90f, isLeftWall = true, slatColor = Color(0xFFC28E58), spacing = 0.18f)
    drawIsoWallPlaque(cam, 2.90f, 0.26f, baseZ + 1.32f, width = 2.35f, height = 0.36f, text = "KAFE LOUNGE", bgColor = Color(0xFF92400E), textColor = Color(0xFFFEF3C7), isLeftWall = true, sizeFactor = 0.18f)
    drawIsoCoveLedStrip(cam, 0.25f, 0.25f, baseZ + 1.66f, dx = 5.25f, dy = 0f, color = Color(0xFFFDE68A))

    drawIsoWallBackRight(cam, 0.16f, 5.00f, baseZ + 0.02f, dy = 4.65f, dz = 1.62f, color = Color(0xFFFCE7F3), thickness = 0.08f)
    drawIsoRecessedWindow(cam, 0.25f, 5.45f, baseZ + 0.42f, length = 1.25f, height = 0.85f, isLeftWall = false)
    drawIsoWallPlaque(cam, 0.26f, 7.65f, baseZ + 1.32f, width = 2.45f, height = 0.36f, text = "LOBBY MUSENG", bgColor = Color(0xFFBE185D), textColor = Color.White, isLeftWall = false, sizeFactor = 0.175f)
    drawIsoCoveLedStrip(cam, 0.25f, 5.10f, baseZ + 1.66f, dx = 0f, dy = 4.45f, color = Color(0xFFFBCFE8))

    drawIsoWallBackLeft(cam, 5.65f, 0.16f, baseZ + 0.02f, dx = 4.82f, dz = 1.62f, color = Color(0xFFDFF2FE), thickness = 0.08f)
    drawIsoWallPlaque(cam, 8.10f, 0.26f, baseZ + 1.32f, width = 2.55f, height = 0.36f, text = "KOLAM & TAMAN", bgColor = Color(0xFF0369A1), textColor = Color(0xFFE0F2FE), isLeftWall = true, sizeFactor = 0.175f)
    drawIsoCoveLedStrip(cam, 5.75f, 0.25f, baseZ + 1.66f, dx = 4.62f, dy = 0f, color = Color(0xFF7DD3FC))

    // --- ZONE 1A: KOLAM & TAMAN (sunken tiled infinity basin + chrome ladder + dual caustics) ---
    drawIsoBox(cam, 6.55f, 2.80f, baseZ + 0.02f, 3.05f, 4.35f, 0.09f, Color(0xFFF8FAFC), Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0x1C0F172A))
    // Inner submerged tiled pool wall faces for realistic sunken depth
    val innerTileN = if (cam.isNight) Color(0xFF075985) else Color(0xFF0284C7)
    val innerTileW = if (cam.isNight) Color(0xFF0C4A6E) else Color(0xFF0369A1)
    drawIsoQuad(
        cam.project(6.75f, 3.00f, baseZ + 0.105f),
        cam.project(9.40f, 3.00f, baseZ + 0.105f),
        cam.project(9.40f, 3.00f, baseZ + 0.025f),
        cam.project(6.75f, 3.00f, baseZ + 0.025f),
        innerTileN.copy(alpha = cam.alpha),
    )
    drawIsoQuad(
        cam.project(6.75f, 3.00f, baseZ + 0.105f),
        cam.project(6.75f, 6.95f, baseZ + 0.105f),
        cam.project(6.75f, 6.95f, baseZ + 0.025f),
        cam.project(6.75f, 3.00f, baseZ + 0.025f),
        innerTileW.copy(alpha = cam.alpha),
    )
    // Shimmering translucent water surface
    val waterBase = if (cam.isNight) Color(0xFF0EA5E9) else Color(0xFF22D3EE)
    val waterDeep = if (cam.isNight) Color(0xFF0369A1) else Color(0xFF0891B2)
    val p0 = cam.project(6.75f, 3.00f, baseZ + 0.088f)
    val p1 = cam.project(9.40f, 3.00f, baseZ + 0.088f)
    val p2 = cam.project(9.40f, 6.95f, baseZ + 0.088f)
    val p3 = cam.project(6.75f, 6.95f, baseZ + 0.088f)
    drawPath(
        path = Path().apply { moveTo(p0.x, p0.y); lineTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); close() },
        brush = Brush.linearGradient(
            colors = listOf(waterBase.copy(alpha = 0.88f * cam.alpha), waterDeep.copy(alpha = 0.94f * cam.alpha)),
            start = p0, end = p2,
        ),
    )
    // Subtle underwater ceramic pool grid lines
    for (ti in 1..4) {
        val ty = 3.00f + ti * 0.78f
        drawLine(Color.White.copy(alpha = 0.16f * cam.alpha), cam.project(6.80f, ty, baseZ + 0.090f), cam.project(9.35f, ty, baseZ + 0.090f), strokeWidth = 0.7f)
    }
    // Dual-layer animated sunlight caustics / ripples
    for (i in 0..4) {
        val ry = 3.30f + i * 0.76f + sin((timeSec * 1.6f + i * 0.9f).toDouble()).toFloat() * 0.11f
        val xShift = sin((timeSec * 1.1f + i * 1.5f).toDouble()).toFloat() * 0.18f
        drawLine(
            Color.White.copy(alpha = (if (cam.isNight) 0.42f else 0.62f) * cam.alpha),
            cam.project(7.05f + xShift, ry, baseZ + 0.094f),
            cam.project(8.90f + xShift * 0.4f, ry + 0.08f, baseZ + 0.094f),
            strokeWidth = 1.6f, cap = StrokeCap.Round,
        )
    }
    // Sleek stainless steel corner pool ladder (north-east edge)
    val railCol = Color(0xFFE2E8F0).applyMood(cam)
    drawLine(railCol, cam.project(9.10f, 3.02f, baseZ + 0.06f), cam.project(9.10f, 3.02f, baseZ + 0.34f), strokeWidth = 1.8f, cap = StrokeCap.Round)
    drawLine(railCol, cam.project(9.28f, 3.02f, baseZ + 0.06f), cam.project(9.28f, 3.02f, baseZ + 0.34f), strokeWidth = 1.8f, cap = StrokeCap.Round)
    drawLine(railCol, cam.project(9.10f, 3.02f, baseZ + 0.34f), cam.project(9.28f, 3.02f, baseZ + 0.34f), strokeWidth = 1.8f, cap = StrokeCap.Round)

    if (cam.isNight) {
        val poolGlow = cam.project(8.08f, 4.98f, baseZ + 0.1f)
        drawCircle(Color(0xFF38BDF8).copy(alpha = 0.28f * cam.alpha), radius = cam.unit * 2.4f, center = poolGlow)
    }

    // North pool deck: 2 teak sun loungers (sleep anchors #0 & #1!) + side table + umbrella
    drawIsoLounger(cam, 6.45f, 1.05f, baseZ + 0.02f, Color(0xFF06B6D4))
    drawIsoBox(cam, 7.22f, 1.42f, baseZ + 0.02f, 0.40f, 0.40f, 0.26f, Color(0xFFF8FAFC), Color(0xFFE2E8F0), Color(0xFFCBD5E1))
    drawIsoLounger(cam, 7.86f, 1.05f, baseZ + 0.02f, Color(0xFF0EA5E9))
    drawIsoUmbrella(cam, 7.42f, 1.24f, baseZ + 0.02f, Color(0xFF06B6D4))

    // South pool patio: cafe table seated under striped coral umbrella
    drawIsoCafeTable(cam, 8.25f, 8.35f, baseZ + 0.02f, chairColor = Color(0xFFF43F5E))
    drawIsoUmbrella(cam, 8.25f, 8.35f, baseZ + 0.02f, Color(0xFFF43F5E))

    // --- ZONE 1B: KAFE & LOUNGE (espresso bar + dedicated NE reading daybed + sofa + cafe tables) ---
    drawIsoBox(cam, 0.55f, 0.42f, baseZ + 0.02f, 2.40f, 0.62f, 0.56f, Color(0xFF92400E), Color(0xFF78350F), Color(0xFF451A03))
    drawIsoBox(cam, 0.52f, 0.40f, baseZ + 0.58f, 2.46f, 0.68f, 0.06f, Color(0xFFFAF5F0), Color(0xFFE7E5E4), Color(0xFFD6D3D1))
    drawIsoBox(cam, 0.92f, 0.56f, baseZ + 0.64f, 0.46f, 0.34f, 0.30f, Color(0xFF334155), Color(0xFF1E293B), Color(0xFF0F172A)) // espresso machine
    drawIsoBox(cam, 1.95f, 0.60f, baseZ + 0.64f, 0.52f, 0.30f, 0.22f, Color(0xFFE0F2FE), Color(0xFFBAE6FD), Color(0xFF7DD3FC)) // pastry display

    // Dedicated NE Cafe reading daybed (sleep anchor #0!)
    drawIsoDaybed(cam, x = 3.92f, y = 0.60f, z = baseZ + 0.02f, alongY = false, frameColor = Color(0xFF9A683D), accentColor = Color(0xFFD97706))

    // Woven jute rug + cozy amber lounge sofa flush along WEST wall (sleep anchor #1!) + coffee table
    drawIsoAreaRug(cam, 0.36f, 2.15f, baseZ + 0.02f, dx = 1.95f, dy = 2.20f, color = Color(0xFFF3E5D0), borderColor = Color(0xFFD6B98C))
    drawIsoSofa(cam, 0.40f, 2.25f, baseZ + 0.02f, dx = 0.72f, dy = 1.95f, color = Color(0xFFD97706), backSide = "WEST")
    drawIsoBox(cam, 1.38f, 2.75f, baseZ + 0.02f, 0.56f, 0.95f, 0.26f, Color(0xFFFAF5F0), Color(0xFFE5E7EB), Color(0xFFD1D5DB))

    drawIsoCafeTable(cam, 3.35f, 2.55f, baseZ + 0.02f, chairColor = Color(0xFFB45309))
    drawIsoCafeTable(cam, 3.95f, 3.90f, baseZ + 0.02f, chairColor = Color(0xFFB45309))

    // --- ZONE 1C: LOBBY UTAMA (conference rug + table + unified reception + 2 plush east daybeds) ---
    drawIsoAreaRug(cam, 1.62f, 5.42f, baseZ + 0.02f, dx = 2.86f, dy = 2.10f, color = Color(0xFFFCE7F3), borderColor = Color(0xFFF472B6))
    drawIsoBox(cam, 1.92f, 5.95f, baseZ + 0.02f, 2.30f, 1.05f, 0.40f, Color(0xFFFFFFFF), Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0x200F172A))
    for (ci in 0..2) {
        drawIsoBox(cam, 2.12f + ci * 0.72f, 5.56f, baseZ + 0.02f, 0.34f, 0.28f, 0.26f, Color(0xFF1E293B))
        drawIsoBox(cam, 2.12f + ci * 0.72f, 7.12f, baseZ + 0.02f, 0.34f, 0.28f, 0.26f, Color(0xFF1E293B))
    }

    // Unified reception desk with fluted front accent + monitor on top
    drawIsoBox(cam, 0.62f, 8.55f, baseZ + 0.02f, 1.85f, 0.58f, 0.50f, Color(0xFFFFFFFF), Color(0xFFF9A8D4), Color(0xFFEC4899), Color(0x1E0F172A))
    drawIsoBox(cam, 1.32f, 8.70f, baseZ + 0.52f, 0.44f, 0.08f, 0.28f, Color(0xFF1E293B), Color(0xFFEC4899), Color(0xFF0F172A))
    drawIsoBox(cam, 1.38f, 8.12f, baseZ + 0.02f, 0.32f, 0.30f, 0.26f, Color(0xFF334155))

    // Dedicated Lobby Lounge Daybeds tucked neatly along east glass wall (sleep anchors #0 & #1!)
    drawIsoDaybed(cam, x = 4.78f, y = 5.61f, z = baseZ + 0.02f, alongY = true, frameColor = Color(0xFF9F7A6D), accentColor = Color(0xFFEC4899))
    drawIsoDaybed(cam, x = 4.78f, y = 7.41f, z = baseZ + 0.02f, alongY = true, frameColor = Color(0xFF9F7A6D), accentColor = Color(0xFFF472B6))

    // Indoor corner potted plants
    drawIndoorPlant(cam, 5.28f, 0.72f, baseZ + 0.02f, scale = 0.88f)
    drawIndoorPlant(cam, 0.65f, 5.50f, baseZ + 0.02f, scale = 1.02f, potColor = Color(0xFFE7E5E4))
    drawIndoorPlant(cam, 5.28f, 9.25f, baseZ + 0.02f, scale = 0.86f)
    drawIndoorPlant(cam, 9.95f, 1.05f, baseZ + 0.02f, scale = 1.12f, potColor = Color(0xFFD6D3D1))
    drawIndoorPlant(cam, 6.18f, 9.10f, baseZ + 0.02f, scale = 0.96f)

    // Warm night interior glow pools on L1
    if (cam.isNight) {
        drawCircle(Color(0xFFFFD8A8).copy(alpha = 0.22f * cam.alpha), radius = cam.unit * 2.5f, center = cam.project(2.5f, 2.6f, baseZ + 0.3f))
        drawCircle(Color(0xFFFBCFE8).copy(alpha = 0.18f * cam.alpha), radius = cam.unit * 2.4f, center = cam.project(2.8f, 7.1f, baseZ + 0.3f))
    }

    // Characters on L1
    chars.forEach(renderChar)

    // Glass partitions & sleek aluminum double entrance doorway frame
    drawIsoGlassPartition(cam, 0.22f, 5.00f, baseZ + 0.02f, dx = 5.42f, dy = 0f, dz = 1.15f, isAlongX = true)
    drawIsoGlassPartition(cam, 5.64f, 0.24f, baseZ + 0.02f, dx = 0f, dy = 9.52f, dz = 1.0f, isAlongX = false, tint = Color(0x38BAE6FD))
    // Double glass lobby entrance doorway frame above stairs
    drawIsoGlassPartition(cam, 3.24f, 9.80f, baseZ + 0.02f, dx = 1.88f, dy = 0f, dz = 1.18f, isAlongX = true, tint = Color(0x45E0F2FE))
    // Glass safety railings around pool deck
    drawIsoGlassPartition(cam, 5.64f, 9.78f, baseZ + 0.02f, dx = 4.94f, dy = 0f, dz = 0.62f, isAlongX = true, tint = Color(0x30CBE5F7))
    drawIsoGlassPartition(cam, 10.58f, 0.24f, baseZ + 0.02f, dx = 0f, dy = 9.54f, dz = 0.62f, isAlongX = false, tint = Color(0x30CBE5F7))
}

fun DrawScope.drawFloor2(
    cam: IsoCamera,
    selectedZone: OfficeZone,
    timeSec: Float,
    chars: List<SimCharacter>,
    renderChar: (SimCharacter) -> Unit,
) {
    val z = OfficeFloorPlan.L2_Z
    val baseZ = z + 0.16f

    // Stepped L2 beveled architectural slabs with crisp overhang AO shadow on L1
    drawIsoBeveledSlab(
        cam = cam,
        x = 0f, y = 0f, z = z,
        dx = 8.45f, dy = 4.55f, dz = 0.16f,
        topColor = Color(0xFFFAF9F6),
        leftColor = Color(0xFFE5E4DE),
        rightColor = Color(0xFFCECBC2),
    )
    drawIsoBeveledSlab(
        cam = cam,
        x = 0f, y = 4.55f, z = z,
        dx = 4.72f, dy = 4.55f, dz = 0.16f,
        topColor = Color(0xFFFAF9F6),
        leftColor = Color(0xFFE5E4DE),
        rightColor = Color(0xFFCECBC2),
    )

    // Back cutaway walls on L2
    drawIsoWallBackLeft(cam, 0f, 0f, baseZ, dx = 8.45f, dz = OfficeFloorPlan.WALL_H, color = Color(0xFFF4F1EC))
    drawIsoWallBackRight(cam, 0f, 0f, baseZ, dy = 9.10f, dz = OfficeFloorPlan.WALL_H, color = Color(0xFFEEE9E1))
    drawIsoAoSeam(cam, 0.16f, 0.16f, baseZ + 0.022f, dx = 8.20f, dy = 0.25f, strength = 0.12f)
    drawIsoAoSeam(cam, 0.16f, 0.16f, baseZ + 0.022f, dx = 0.25f, dy = 8.85f, strength = 0.12f)

    // --- ZONE 2A: COMMAND CENTER (animated telemetry wall + shifted desks + 2 capsule nap pods!) ---
    val cmdDim = selectedZone != OfficeZone.SEMUA && selectedZone != OfficeZone.COMMAND
    drawIsoBox(
        cam, 0.16f, 0.16f, baseZ, 4.48f, 4.38f, 0.02f,
        topColor = if (cmdDim) Color(0xFFE5E7EB) else Color(0xFFEBF0FF),
        drawLeft = false, drawRight = false,
    )
    for (gx in 1..4) {
        drawLine(Color(0xFF6366F1).copy(alpha = 0.08f * cam.alpha), cam.project(0.16f + gx * 0.90f, 0.16f, baseZ + 0.024f), cam.project(0.16f + gx * 0.90f, 4.54f, baseZ + 0.024f), strokeWidth = 0.65f)
    }
    drawIsoWallBackRight(cam, 0.14f, 0.18f, baseZ + 0.02f, dy = 4.28f, dz = 1.65f, color = Color(0xFF1E1B4B), thickness = 0.10f)
    drawIsoWallPlaque(cam, 0.26f, 2.32f, baseZ + 1.38f, width = 2.75f, height = 0.34f, text = "COMMAND CENTER", bgColor = Color(0xFF312E81), textColor = Color(0xFF93C5FD), isLeftWall = false, sizeFactor = 0.165f)
    drawIsoCoveLedStrip(cam, 0.25f, 0.28f, baseZ + 1.66f, dx = 0f, dy = 4.08f, color = Color(0xFF818CF8))
    // Live animated telemetry display panels on west command wall
    for (mi in 0..2) {
        val my = 0.62f + mi * 1.22f
        val barCol = when (mi) {
            0 -> Color(0xFF38BDF8)
            1 -> Color(0xFF818CF8)
            else -> Color(0xFF34D399)
        }
        drawIsoBox(cam, 0.24f, my, baseZ + 0.38f, 0.06f, 0.98f, 0.66f, Color(0xFF0F172A), Color(0xFF111827), Color(0xFF1E293B), Color(0x5593C5FD))
        for (bi in 0..3) {
            val amp = 0.14f + 0.36f * (0.5f + 0.5f * sin((timeSec * (1.8f + bi * 0.4f) + mi * 2.1f).toDouble()).toFloat())
            drawIsoBox(cam, 0.29f, my + 0.14f + bi * 0.20f, baseZ + 0.44f, 0.025f, 0.11f, amp, barCol, barCol, barCol)
        }
    }
    // Symmetric 2x2 Command desk pods shifted slightly north to open the dedicated nap bay!
    drawIsoDeskPod(cam, 1.18f, 0.68f, baseZ + 0.02f, w = 1.18f, d = 0.52f, screenColor = Color(0xFF38BDF8))
    drawIsoDeskPod(cam, 2.86f, 0.68f, baseZ + 0.02f, w = 1.18f, d = 0.52f, screenColor = Color(0xFF818CF8))
    drawIsoDeskPod(cam, 1.18f, 2.22f, baseZ + 0.02f, w = 1.18f, d = 0.52f, screenColor = Color(0xFFF472B6))
    drawIsoDeskPod(cam, 2.86f, 2.22f, baseZ + 0.02f, w = 1.18f, d = 0.52f, screenColor = Color(0xFF34D399))

    // Dedicated Capsule Nap Pods along south edge (sleep anchors #0 & #1!)
    drawIsoDaybed(cam, x = 1.06f, y = 3.67f, z = baseZ + 0.02f, alongY = false, frameColor = Color(0xFF475569), accentColor = Color(0xFF6366F1), isCapsulePod = true)
    drawIsoDaybed(cam, x = 2.62f, y = 3.67f, z = baseZ + 0.02f, alongY = false, frameColor = Color(0xFF475569), accentColor = Color(0xFF38BDF8), isCapsulePod = true)

    // --- ZONE 2B: RUANG KERJA (Nordic birch planks + bookshelf + shifted desks + 2 oak daybeds!) ---
    val workDim = selectedZone != OfficeZone.SEMUA && selectedZone != OfficeZone.KERJA
    drawIsoBox(
        cam, 0.16f, 4.55f, baseZ, 4.48f, 4.44f, 0.02f,
        topColor = if (workDim) Color(0xFFE5E7EB) else Color(0xFFEDFBF7),
        drawLeft = false, drawRight = false,
    )
    for (wy in 1..8) {
        val yy = 4.55f + wy * 0.49f
        drawLine(Color(0xFF0F766E).copy(alpha = 0.07f * cam.alpha), cam.project(0.16f, yy, baseZ + 0.024f), cam.project(4.62f, yy, baseZ + 0.024f), strokeWidth = 0.65f)
    }
    drawIsoWallBackRight(cam, 0.14f, 4.60f, baseZ + 0.02f, dy = 4.35f, dz = 1.65f, color = Color(0xFFCCFBF1), thickness = 0.10f)
    drawIsoWallPlaque(cam, 0.26f, 6.85f, baseZ + 1.36f, width = 2.35f, height = 0.34f, text = "RUANG KERJA", bgColor = Color(0xFF0F766E), textColor = Color.White, isLeftWall = false, sizeFactor = 0.175f)
    drawIsoBookshelf(cam, 0.28f, 4.78f, baseZ + 0.02f, length = 1.38f, depth = 0.28f, height = 1.24f, isAlongX = false)
    drawIsoCoveLedStrip(cam, 0.25f, 4.70f, baseZ + 1.66f, dx = 0f, dy = 4.15f, color = Color(0xFF5EEAD4))

    drawIsoDeskPod(cam, 1.18f, 4.96f, baseZ + 0.02f, w = 1.18f, d = 0.52f, screenColor = Color(0xFF14B8A6))
    drawIsoDeskPod(cam, 2.86f, 4.96f, baseZ + 0.02f, w = 1.18f, d = 0.52f, screenColor = Color(0xFF0EA5E9))
    drawIsoDeskPod(cam, 1.18f, 6.52f, baseZ + 0.02f, w = 1.18f, d = 0.52f, screenColor = Color(0xFF10B981))
    drawIsoDeskPod(cam, 2.86f, 6.52f, baseZ + 0.02f, w = 1.18f, d = 0.52f, screenColor = Color(0xFF6366F1))

    // Dedicated Quiet Nap Bay (2 Scandinavian oak daybeds, sleep anchors #0 & #1!)
    drawIsoDaybed(cam, x = 1.06f, y = 7.97f, z = baseZ + 0.02f, alongY = false, frameColor = Color(0xFFB58A5E), accentColor = Color(0xFF14B8A6))
    drawIsoDaybed(cam, x = 2.62f, y = 7.97f, z = baseZ + 0.02f, alongY = false, frameColor = Color(0xFFB58A5E), accentColor = Color(0xFF0EA5E9))

    // --- ZONE 2C: SERVER & LAB (perforated data-center grid + racks + workbench + 2 recovery cots!) ---
    val srvDim = selectedZone != OfficeZone.SEMUA && selectedZone != OfficeZone.SERVER
    drawIsoBox(
        cam, 4.68f, 0.16f, baseZ, 3.68f, 4.30f, 0.02f,
        topColor = if (srvDim) Color(0xFFE5E7EB) else Color(0xFFDFE6F0),
        drawLeft = false, drawRight = false,
    )
    for (sx in 1..6) {
        val xx = 4.68f + sx * 0.52f
        drawLine(Color(0xFF334155).copy(alpha = 0.10f * cam.alpha), cam.project(xx, 0.16f, baseZ + 0.024f), cam.project(xx, 4.46f, baseZ + 0.024f), strokeWidth = 0.65f)
    }
    for (sy in 1..6) {
        val yy = 0.16f + sy * 0.60f
        drawLine(Color(0xFF334155).copy(alpha = 0.10f * cam.alpha), cam.project(4.68f, yy, baseZ + 0.024f), cam.project(8.34f, yy, baseZ + 0.024f), strokeWidth = 0.65f)
    }
    drawIsoWallBackLeft(cam, 4.68f, 0.16f, baseZ + 0.02f, dx = 3.68f, dz = 1.65f, color = Color(0xFFD6E5F8), thickness = 0.10f)
    drawIsoWallPlaque(cam, 6.60f, 0.26f, baseZ + 1.36f, width = 2.15f, height = 0.34f, text = "SERVER LAB", bgColor = Color(0xFF334155), textColor = Color(0xFF7DD3FC), isLeftWall = true, sizeFactor = 0.175f)
    drawIsoCoveLedStrip(cam, 4.82f, 0.25f, baseZ + 1.66f, dx = 3.40f, dy = 0f, color = Color(0xFF38BDF8))

    for (ri in 0..3) {
        drawIsoServerRack(cam, 5.68f + ri * 0.62f, 0.46f, baseZ + 0.02f, blinkTick = timeSec, seed = ri)
    }
    drawIsoDeskPod(cam, 6.08f, 2.04f, baseZ + 0.02f, w = 1.40f, d = 0.52f, screenColor = Color(0xFF10B981))

    // Dedicated Engineer Recovery Cots (sleep anchors #0 & #1!)
    drawIsoDaybed(cam, x = 6.28f, y = 3.59f, z = baseZ + 0.02f, alongY = false, frameColor = Color(0xFF475569), accentColor = Color(0xFF10B981))
    drawIsoDaybed(cam, x = 7.67f, y = 1.47f, z = baseZ + 0.02f, alongY = true, frameColor = Color(0xFF475569), accentColor = Color(0xFF38BDF8))

    // L2 -> L3 Staircase running flush along inner wall
    drawIsoStaircase(
        cam = cam,
        x = 4.82f,
        y = 1.65f,
        zBottom = baseZ,
        zTop = OfficeFloorPlan.L3_Z + 0.08f,
        width = 0.56f,
        length = 2.05f,
        steps = 7,
        alongX = false,
        reverse = true,
    )

    // Indoor corner plants neatly clear of beds & aisles
    drawIndoorPlant(cam, 0.56f, 4.02f, baseZ + 0.02f, scale = 0.80f)
    drawIndoorPlant(cam, 4.18f, 8.62f, baseZ + 0.02f, scale = 0.84f)
    drawIndoorPlant(cam, 7.98f, 3.92f, baseZ + 0.02f, scale = 0.86f, potColor = Color(0xFFCBD5E1))

    if (cam.isNight) {
        drawCircle(Color(0xFF60A5FA).copy(alpha = 0.24f * cam.alpha), radius = cam.unit * 2.5f, center = cam.project(2.1f, 2.3f, baseZ + 0.4f))
        drawCircle(Color(0xFF2DD4BF).copy(alpha = 0.18f * cam.alpha), radius = cam.unit * 2.2f, center = cam.project(2.4f, 6.8f, baseZ + 0.4f))
    }

    chars.forEach(renderChar)

    // Glass dividers & railings cleanly snapped flush to slab edges
    drawIsoGlassPartition(cam, 0.24f, 4.55f, baseZ + 0.02f, dx = 4.44f, dy = 0f, dz = 1.0f, isAlongX = true)
    drawIsoGlassPartition(cam, 4.68f, 0.24f, baseZ + 0.02f, dx = 0f, dy = 1.32f, dz = 1.0f, isAlongX = false)
    drawIsoGlassPartition(cam, 4.72f, 4.52f, baseZ + 0.02f, dx = 3.68f, dy = 0f, dz = 0.62f, isAlongX = true, tint = Color(0x32BAE6FD))
    drawIsoGlassPartition(cam, 8.40f, 0.24f, baseZ + 0.02f, dx = 0f, dy = 4.28f, dz = 0.62f, isAlongX = false, tint = Color(0x32BAE6FD))
    drawIsoGlassPartition(cam, 4.68f, 5.54f, baseZ + 0.02f, dx = 0f, dy = 3.52f, dz = 0.62f, isAlongX = false, tint = Color(0x32BAE6FD))
    drawIsoGlassPartition(cam, 0.24f, 9.06f, baseZ + 0.02f, dx = 4.44f, dy = 0f, dz = 0.62f, isAlongX = true, tint = Color(0x32BAE6FD))
}

fun DrawScope.drawFloor3(
    cam: IsoCamera,
    selectedZone: OfficeZone,
    timeSec: Float,
    chars: List<SimCharacter>,
    renderChar: (SimCharacter) -> Unit,
) {
    val z = OfficeFloorPlan.L3_Z
    val baseZ = z + 0.16f

    // Rooftop stepped L3 beveled slab with overhang AO shadow on L2
    drawIsoBeveledSlab(
        cam = cam,
        x = 0f, y = 0f, z = z,
        dx = 4.72f, dy = 8.85f, dz = 0.16f,
        topColor = Color(0xFFFAF9F6),
        leftColor = Color(0xFFE7E4DC),
        rightColor = Color(0xFFCECBC2),
    )

    // Back cutaway walls on L3
    drawIsoWallBackLeft(cam, 0f, 0f, baseZ, dx = 4.72f, dz = OfficeFloorPlan.WALL_H, color = Color(0xFFF4F1EC))
    drawIsoWallBackRight(cam, 0f, 0f, baseZ, dy = 8.85f, dz = OfficeFloorPlan.WALL_H, color = Color(0xFFEEE9E1))
    drawIsoAoSeam(cam, 0.16f, 0.16f, baseZ + 0.022f, dx = 4.48f, dy = 0.25f, strength = 0.12f)
    drawIsoAoSeam(cam, 0.16f, 0.16f, baseZ + 0.022f, dx = 0.25f, dy = 8.60f, strength = 0.12f)

    // --- ZONE 3A: STUDIO MUSIK (walnut parquet + acoustic wood slats + console + sofa-bed + daybed!) ---
    val musDim = selectedZone != OfficeZone.SEMUA && selectedZone != OfficeZone.MUSIK
    drawIsoBox(
        cam, 0.16f, 0.16f, baseZ, 4.40f, 4.25f, 0.02f,
        topColor = if (musDim) Color(0xFFE5E7EB) else Color(0xFFF5E6D3),
        drawLeft = false, drawRight = false,
    )
    for (my in 1..8) {
        val yy = 0.16f + my * 0.47f
        drawLine(Color(0xFF8A5A32).copy(alpha = 0.14f * cam.alpha), cam.project(0.16f, yy, baseZ + 0.024f), cam.project(4.54f, yy, baseZ + 0.024f), strokeWidth = 0.65f)
    }
    drawIsoWallBackRight(cam, 0.14f, 0.18f, baseZ + 0.02f, dy = 4.18f, dz = 1.62f, color = Color(0xFFFFE7CE), thickness = 0.10f)
    drawIsoAcousticSlats(cam, 0.25f, 0.42f, baseZ + 0.12f, length = 3.65f, height = 1.44f, isLeftWall = false, slatColor = Color(0xFFAD7442), spacing = 0.20f)
    drawIsoWallPlaque(cam, 0.28f, 2.25f, baseZ + 1.36f, width = 2.35f, height = 0.34f, text = "STUDIO MUSIK", bgColor = Color(0xFFC2410C), textColor = Color(0xFFFFEDD5), isLeftWall = false, sizeFactor = 0.175f)
    drawIsoCoveLedStrip(cam, 0.25f, 0.28f, baseZ + 1.66f, dx = 0f, dy = 3.98f, color = Color(0xFFFB923C))

    // Mixing console desk flanked by twin tower studio monitors with visible woofer cones
    drawIsoBox(cam, 0.72f, 0.96f, baseZ + 0.02f, 0.36f, 0.36f, 0.95f, Color(0xFF1C1917))
    drawCircle(Color(0xFF57534E).applyMood(cam), radius = (cam.unit * 0.08f).coerceAtLeast(1.8f), center = cam.project(0.90f, 1.33f, baseZ + 0.66f))
    drawCircle(Color(0xFF78716C).applyMood(cam), radius = (cam.unit * 0.11f).coerceAtLeast(2.2f), center = cam.project(0.90f, 1.33f, baseZ + 0.36f))
    drawIsoDeskPod(cam, 1.38f, 0.90f, baseZ + 0.02f, w = 1.72f, d = 0.62f, deskColor = Color(0xFF292524), screenColor = Color(0xFFFB923C))
    drawIsoBox(cam, 3.42f, 0.96f, baseZ + 0.02f, 0.36f, 0.36f, 0.95f, Color(0xFF1C1917))
    drawCircle(Color(0xFF57534E).applyMood(cam), radius = (cam.unit * 0.08f).coerceAtLeast(1.8f), center = cam.project(3.60f, 1.33f, baseZ + 0.66f))
    drawCircle(Color(0xFF78716C).applyMood(cam), radius = (cam.unit * 0.11f).coerceAtLeast(2.2f), center = cam.project(3.60f, 1.33f, baseZ + 0.36f))

    // Woven area rug + producer sofa-bed (sleep anchor #0!) + spare acoustic daybed (sleep anchor #1!)
    drawIsoAreaRug(cam, 1.15f, 2.75f, baseZ + 0.02f, dx = 2.18f, dy = 1.24f, color = Color(0xFFFDF2E9), borderColor = Color(0xFFEA580C))
    drawIsoSofa(cam, 1.38f, 3.12f, baseZ + 0.02f, dx = 1.72f, dy = 0.68f, color = Color(0xFFEA580C), backSide = "SOUTH")
    drawIsoDaybed(cam, x = 3.74f, y = 2.07f, z = baseZ + 0.02f, alongY = true, frameColor = Color(0xFF785135), accentColor = Color(0xFFEA580C))

    // --- ZONE 3B: GAME & CINEMA (plush theater rug + giant glowing screen + twin facing cinema sofas!) ---
    val gamDim = selectedZone != OfficeZone.SEMUA && selectedZone != OfficeZone.GAME
    drawIsoBox(
        cam, 0.16f, 4.45f, baseZ, 4.40f, 4.25f, 0.02f,
        topColor = if (gamDim) Color(0xFFE5E7EB) else Color(0xFFECE8FC),
        drawLeft = false, drawRight = false,
    )
    drawIsoAreaRug(cam, 0.72f, 5.25f, baseZ + 0.02f, dx = 3.12f, dy = 2.65f, color = Color(0xFFDDD6FE), borderColor = Color(0xFF7C3AED))
    drawIsoWallBackRight(cam, 0.14f, 4.50f, baseZ + 0.02f, dy = 4.18f, dz = 1.62f, color = Color(0xFFEDE9FE), thickness = 0.10f)
    drawIsoWallPlaque(cam, 0.28f, 6.55f, baseZ + 1.36f, width = 2.55f, height = 0.34f, text = "GAME & CINEMA", bgColor = Color(0xFF6D28D9), textColor = Color.White, isLeftWall = false, sizeFactor = 0.17f)
    drawIsoCoveLedStrip(cam, 0.25f, 4.60f, baseZ + 1.66f, dx = 0f, dy = 3.98f, color = Color(0xFFA78BFA))

    // Giant cinema screen with soft vibrant scene sheen
    drawIsoBox(cam, 0.24f, 5.25f, baseZ + 0.36f, 0.08f, 2.60f, 0.92f, Color(0xFF0F172A), Color(0xFF7C3AED), Color(0xFF1E1B4B), Color(0x66C4B5FD))
    drawIsoCoveLedStrip(cam, 0.32f, 5.35f, baseZ + 0.36f, dx = 0f, dy = 2.40f, color = Color(0xFFC4B5FD))
    // Sleek low media table
    drawIsoBox(cam, 0.92f, 6.08f, baseZ + 0.02f, 0.42f, 0.94f, 0.24f, Color(0xFFFFFFFF), Color(0xFFE2E8F0), Color(0xFFCBD5E1))
    // Two plush facing cinema sofas (sleep anchors #0 & #1!)
    drawIsoSofa(cam, 1.62f, 5.75f, baseZ + 0.02f, dx = 0.72f, dy = 1.60f, color = Color(0xFF7C3AED), backSide = "EAST")
    drawIsoSofa(cam, 2.86f, 5.75f, baseZ + 0.02f, dx = 0.72f, dy = 1.60f, color = Color(0xFF6366F1), backSide = "EAST")

    if (cam.isNight) {
        drawCircle(Color(0xFFFB923C).copy(alpha = 0.22f * cam.alpha), radius = cam.unit * 2.0f, center = cam.project(2.0f, 2.2f, baseZ + 0.4f))
        drawCircle(Color(0xFFA78BFA).copy(alpha = 0.28f * cam.alpha), radius = cam.unit * 2.2f, center = cam.project(2.0f, 6.5f, baseZ + 0.4f))
    }

    drawIndoorPlant(cam, 0.62f, 3.88f, baseZ + 0.02f, scale = 0.84f)
    drawIndoorPlant(cam, 0.72f, 8.15f, baseZ + 0.02f, scale = 0.85f, potColor = Color(0xFFDDD6FE))

    chars.forEach(renderChar)

    // Front glass balustrades snapped flush to L3 edge
    drawIsoGlassPartition(cam, 0.22f, 4.42f, baseZ + 0.02f, dx = 4.42f, dy = 0f, dz = 0.95f, isAlongX = true)
    drawIsoGlassPartition(cam, 4.66f, 0.24f, baseZ + 0.02f, dx = 0f, dy = 8.54f, dz = 0.62f, isAlongX = false, tint = Color(0x32C4B5FD))
    drawIsoGlassPartition(cam, 0.24f, 8.78f, baseZ + 0.02f, dx = 4.42f, dy = 0f, dz = 0.62f, isAlongX = true, tint = Color(0x32C4B5FD))

    // Rooftop crown parapet + realistic micro-foliage hedges + swaying trees + solar panels + HVAC
    val roofZ = baseZ + OfficeFloorPlan.WALL_H
    drawIsoBeveledSlab(cam, 0f, 0f, roofZ, 4.72f, 0.56f, 0.22f, Color(0xFFFFFFFF), Color(0xFFE5E7EB), Color(0xFFD1D5DB), drawOverhangAo = false)
    drawIsoBeveledSlab(cam, 0f, 0f, roofZ, 0.56f, 8.85f, 0.22f, Color(0xFFFFFFFF), Color(0xFFE5E7EB), Color(0xFFD1D5DB), drawOverhangAo = false)
    drawRealisticHedgeRow(cam, 0.12f, 0.10f, roofZ + 0.20f, 2.75f, 0.34f, 0.26f)
    drawRealisticHedgeRow(cam, 0.10f, 0.38f, roofZ + 0.20f, 0.34f, 8.32f, 0.26f)
    // Sleek architectural solar panels mounted cleanly on back-east parapet deck (keeps interior open!)
    drawIsoBox(cam, 3.05f, 0.10f, roofZ + 0.22f, 0.68f, 0.38f, 0.16f, Color(0xFF1E3A8A), Color(0xFF0F172A), Color(0xFF1E293B), Color(0x8893C5FD))
    drawIsoBox(cam, 3.84f, 0.10f, roofZ + 0.22f, 0.68f, 0.38f, 0.16f, Color(0xFF1E3A8A), Color(0xFF0F172A), Color(0xFF1E293B), Color(0x8893C5FD))
    drawRealisticTree(cam, 1.30f, 0.26f, roofZ + 0.22f, scale = 0.58f, variant = 0, timeSec = timeSec)
    drawRealisticTree(cam, 0.26f, 3.10f, roofZ + 0.22f, scale = 0.56f, variant = 2, timeSec = timeSec)
    drawRealisticTree(cam, 0.26f, 6.80f, roofZ + 0.22f, scale = 0.56f, variant = 0, timeSec = timeSec)
}

fun DrawScope.drawGlassElevatorShaft(
    cam: IsoCamera,
    timeSec: Float,
    maxFloorZ: Float,
) {
    // Docked cleanly flush beside L2/L3 wall junction
    val ex = 4.72f
    val ey = 4.58f
    val ew = 0.90f
    val ed = 0.90f
    val shaftTop = (maxFloorZ + 1.88f).coerceAtLeast(2.45f)

    val c00b = cam.project(ex, ey, 0.18f)
    val c10b = cam.project(ex + ew, ey, 0.18f)
    val c11b = cam.project(ex + ew, ey + ed, 0.18f)
    val c01b = cam.project(ex, ey + ed, 0.18f)

    val c00t = cam.project(ex, ey, shaftTop)
    val c10t = cam.project(ex + ew, ey, shaftTop)
    val c11t = cam.project(ex + ew, ey + ed, shaftTop)
    val c01t = cam.project(ex, ey + ed, shaftTop)

    // Back tinted structural glass
    drawIsoQuad(c00b, c10b, c10t, c00t, Color(0x2894A3B8).copy(alpha = 0.24f * cam.alpha))
    drawIsoQuad(c00b, c01b, c01t, c00t, Color(0x2494A3B8).copy(alpha = 0.22f * cam.alpha))

    // Brushed steel interior vertical guide rails
    val railCol = Color(0xFF475569).copy(alpha = 0.55f * cam.alpha)
    drawLine(railCol, cam.project(ex + 0.18f, ey + 0.08f, 0.18f), cam.project(ex + 0.18f, ey + 0.08f, shaftTop), strokeWidth = 1.4f)
    drawLine(railCol, cam.project(ex + ew - 0.18f, ey + 0.08f, 0.18f), cam.project(ex + ew - 0.18f, ey + 0.08f, shaftTop), strokeWidth = 1.4f)

    // Subtle horizontal landing steel frame collars per floor
    listOf(OfficeFloorPlan.L2_Z + 0.16f, OfficeFloorPlan.L3_Z + 0.16f).forEach { fz ->
        if (fz < shaftTop - 0.15f) {
            val f0 = cam.project(ex, ey + ed, fz)
            val f1 = cam.project(ex + ew, ey + ed, fz)
            val f2 = cam.project(ex + ew, ey, fz)
            drawLine(Color(0xFF64748B).copy(alpha = 0.62f * cam.alpha), f0, f1, strokeWidth = 1.6f)
            drawLine(Color(0xFF64748B).copy(alpha = 0.54f * cam.alpha), f1, f2, strokeWidth = 1.5f)
        }
    }

    // Animated moving elevator cabin gliding smoothly between active floors
    val cycle = (sin(timeSec * 0.55) * 0.5 + 0.5).toFloat()
    val maxCabinZ = (maxFloorZ - 0.15f).coerceAtLeast(0.22f)
    val cabinZ = 0.22f + cycle * maxCabinZ
    drawIsoBox(
        cam = cam,
        x = ex + 0.10f, y = ey + 0.10f, z = cabinZ,
        dx = ew - 0.20f, dy = ed - 0.20f, dz = 0.94f,
        topColor = if (cam.isNight) Color(0xFFFEF08A) else Color(0xFFE0E7FF),
        leftColor = if (cam.isNight) Color(0xFFFDE047) else Color(0xFFC7D2FE),
        rightColor = if (cam.isNight) Color(0xFFEAB308) else Color(0xFFA5B4FC),
        strokeColor = Color(0xFF4F46E5),
    )
    // Interior sliding door center seam
    drawLine(
        Color(0xFF4338CA).copy(alpha = 0.5f * cam.alpha),
        cam.project(ex + ew * 0.5f, ey + ed - 0.09f, cabinZ + 0.06f),
        cam.project(ex + ew * 0.5f, ey + ed - 0.09f, cabinZ + 0.86f),
        strokeWidth = 1.2f,
    )
    if (cam.isNight) {
        drawCircle(
            Color(0xFFFEF08A).copy(alpha = 0.28f * cam.alpha),
            radius = cam.unit * 1.15f,
            center = cam.project(ex + ew * 0.5f, ey + ed * 0.5f, cabinZ + 0.55f),
        )
    }

    // Front transparent glass panes + crisp aluminum mullions + glare highlight
    drawIsoQuad(c01b, c11b, c11t, c01t, Color(0x22E0F2FE).copy(alpha = 0.24f * cam.alpha), Color(0xFF64748B).copy(alpha = 0.62f * cam.alpha), 1.1f)
    drawIsoQuad(c11b, c10b, c10t, c11t, Color(0x1ACBE5F7).copy(alpha = 0.22f * cam.alpha), Color(0xFF64748B).copy(alpha = 0.62f * cam.alpha), 1.1f)
    val glStart = cam.project(ex + ew * 0.24f, ey + ed, 0.45f)
    val glEnd = cam.project(ex + ew * 0.46f, ey + ed, shaftTop - 0.35f)
    drawLine(Color.White.copy(alpha = (if (cam.isNight) 0.14f else 0.42f) * cam.alpha), glStart, glEnd, strokeWidth = 2.0f, cap = StrokeCap.Round)

    val frameCol = Color(0xFF475569).copy(alpha = 0.78f * cam.alpha)
    drawLine(frameCol, c00b, c00t, strokeWidth = 1.6f)
    drawLine(frameCol, c10b, c10t, strokeWidth = 1.6f)
    drawLine(frameCol, c11b, c11t, strokeWidth = 1.85f)
    drawLine(frameCol, c01b, c01t, strokeWidth = 1.6f)

    // Sleek rooftop elevator motor penthouse cap + compact HVAC unit + red aviation beacon
    drawIsoBeveledSlab(cam, ex - 0.04f, ey - 0.04f, shaftTop, ew + 0.08f, ed + 0.08f, 0.20f, Color(0xFFF1F5F9), Color(0xFFD6DAE2), Color(0xFFBCC2CD), drawOverhangAo = false)
    drawIsoBox(cam, ex + 0.18f, ey + 0.18f, shaftTop + 0.20f, 0.44f, 0.40f, 0.22f, Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0xFF94A3B8))
    // Tiny subtle blinking rooftop beacon light at night
    val beaconCol = if (cam.isNight) {
        val pulse = (sin(timeSec * 2.8) * 0.5 + 0.5).toFloat()
        Color(0xFFF43F5E).copy(alpha = (0.45f + pulse * 0.55f) * cam.alpha)
    } else Color(0xFF94A3B8).copy(alpha = 0.7f * cam.alpha)
    drawCircle(beaconCol, radius = (cam.unit * 0.055f).coerceAtLeast(1.8f), center = cam.project(ex + ew - 0.12f, ey + 0.12f, shaftTop + 0.30f))
}
