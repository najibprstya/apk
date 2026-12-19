package com.example.ui.office

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.example.data.AccountSlot
import com.example.data.OfficeZone
import com.example.data.ResolvedPhase
import com.example.ui.OfficeUiState
import com.example.ui.theme.StudioBgAfternoon
import com.example.ui.theme.StudioBgDay
import com.example.ui.theme.StudioBgMorning
import com.example.ui.theme.StudioBgNight
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

private class WalkerState(
    val slotId: Int,
    var x: Float,
    var y: Float,
    var targetX: Float,
    var targetY: Float,
    var waitSec: Float,
    var walkPhase: Float,
    var isWalking: Boolean,
    var wasSleeping: Boolean = false,
    var lastZone: OfficeZone,
)

@Composable
fun Office3DCanvas(
    state: OfficeUiState,
    onTapSlot: (AccountSlot) -> Unit,
    onLongPressSlot: (AccountSlot) -> Unit,
    modifier: Modifier = Modifier,
) {
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var timeSec by remember { mutableFloatStateOf(0f) }

    // Camera state (pan in dp/px relative to default centered position, plus zoom multiplier)
    var userPan by remember { mutableStateOf(Offset.Zero) }
    var userZoom by remember { mutableFloatStateOf(1f) }
    var targetPan by remember { mutableStateOf(Offset.Zero) }
    var targetZoom by remember { mutableFloatStateOf(1f) }
    var animatingCamera by remember { mutableStateOf(false) }

    // Smooth floor opacity transitions for cutaway inspection
    val floor2Alpha by animateFloatAsState(
        targetValue = when (state.selectedFloor) {
            1 -> 0.10f
            else -> 1f
        },
        animationSpec = spring(stiffness = 260f),
        label = "f2Alpha",
    )
    val floor3Alpha by animateFloatAsState(
        targetValue = when (state.selectedFloor) {
            1, 2 -> 0.08f
            else -> 1f
        },
        animationSpec = spring(stiffness = 260f),
        label = "f3Alpha",
    )

    // Handle discrete camera commands from zone sidebar, floor switcher, zoom +/-, compass reset
    LaunchedEffect(state.cameraCommand?.seq, viewport) {
        val cmd = state.cameraCommand ?: return@LaunchedEffect
        if (viewport.width == 0 || viewport.height == 0) return@LaunchedEffect
        val baseUnit = min(viewport.width / 19.5f, viewport.height / 14.2f)
        when {
            cmd.zoomDelta != 0f -> {
                targetZoom = (userZoom + cmd.zoomDelta).coerceIn(0.72f, 2.25f)
                targetPan = userPan
                animatingCamera = true
            }
            cmd.reset -> {
                targetZoom = 1.0f
                targetPan = Offset.Zero
                animatingCamera = true
            }
            cmd.centerX == 0f && cmd.centerY == 0f -> {
                targetZoom = cmd.zoom.coerceIn(0.72f, 2.25f)
                targetPan = Offset.Zero
                animatingCamera = true
            }
            else -> {
                val z = cmd.zoom.coerceIn(0.8f, 2.0f)
                val centerRef = Offset(
                    (cmd.centerX - cmd.centerY) * 0.866f * baseUnit * z,
                    (cmd.centerX + cmd.centerY) * 0.46f * baseUnit * z,
                )
                val buildingCenter = Offset(
                    (4.8f - 4.8f) * 0.866f * baseUnit * z,
                    (4.8f + 4.8f) * 0.46f * baseUnit * z,
                )
                targetZoom = z
                targetPan = Offset(
                    x = (buildingCenter.x - centerRef.x) * 0.72f,
                    y = (buildingCenter.y - centerRef.y) * 0.52f,
                )
                animatingCamera = true
            }
        }
    }

    // Persistent animated walkers for all 10 account slots
    val walkers = remember {
        mutableMapOf<Int, WalkerState>()
    }

    // Deterministic slot index inside each zone so multiple accounts use side-by-side beds!
    val zoneIndexMap = remember(state.slots) {
        buildMap<Int, Int> {
            state.slots.groupBy { it.zone }.forEach { (_, list) ->
                list.sortedBy { it.id }.forEachIndexed { idx, slot ->
                    put(slot.id, idx)
                }
            }
        }
    }

    // Seed & keep walkers synced with slot zone assignments (and immediately tuck initial night sleepers onto beds!)
    val latestSlots = state.slots
    remember(latestSlots) {
        latestSlots.forEach { slot ->
            val b = OfficeFloorPlan.boundsFor(slot.zone)
            val existing = walkers[slot.id]
            val sleepsNow = state.isSlotSleeping(slot.id)
            val idxInZone = zoneIndexMap[slot.id] ?: 0
            val spot = OfficeFloorPlan.sleepSpotFor(slot.zone, idxInZone)
            if (existing == null || existing.lastZone != slot.zone) {
                val seedX = if (sleepsNow) spot.x else b.xMin + ((slot.id * 37) % 100) / 100f * (b.xMax - b.xMin)
                val seedY = if (sleepsNow) spot.y else b.yMin + ((slot.id * 53) % 100) / 100f * (b.yMax - b.yMin)
                walkers[slot.id] = WalkerState(
                    slotId = slot.id,
                    x = seedX,
                    y = seedY,
                    targetX = seedX,
                    targetY = seedY,
                    waitSec = (slot.id % 4) * 0.9f,
                    walkPhase = slot.id * 1.4f,
                    isWalking = false,
                    wasSleeping = sleepsNow,
                    lastZone = slot.zone,
                )
            }
        }
        walkers.size
    }

    val latestState by rememberUpdatedState(state)

    // Continuous smooth animation loop (walks, elevator, water ripples, server LEDs, camera lerp)
    LaunchedEffect(Unit) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                val dt = if (lastNs == 0L) 0.016f else ((ns - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNs = ns
                timeSec += dt

                // Camera spring easing
                if (animatingCamera) {
                    val lerpT = (dt * 7.5f).coerceIn(0f, 1f)
                    userPan = Offset(
                        userPan.x + (targetPan.x - userPan.x) * lerpT,
                        userPan.y + (targetPan.y - userPan.y) * lerpT,
                    )
                    userZoom += (targetZoom - userZoom) * lerpT
                    if (hypot(targetPan.x - userPan.x, targetPan.y - userPan.y) < 1f &&
                        kotlin.math.abs(targetZoom - userZoom) < 0.005f
                    ) {
                        userPan = targetPan
                        userZoom = targetZoom
                        animatingCamera = false
                    }
                }

                // Update character walkers gently within their rooms; sleepers glide onto dedicated beds/sofas/loungers!
                val dynamicZoneIdx = buildMap<Int, Int> {
                    latestState.slots.groupBy { it.zone }.forEach { (_, list) ->
                        list.sortedBy { it.id }.forEachIndexed { idx, slot -> put(slot.id, idx) }
                    }
                }
                latestState.slots.forEach { slot ->
                    val w = walkers[slot.id] ?: return@forEach
                    val b = OfficeFloorPlan.boundsFor(slot.zone)
                    val sleeping = latestState.isSlotSleeping(slot.id)
                    if (sleeping) {
                        val spot = OfficeFloorPlan.sleepSpotFor(slot.zone, dynamicZoneIdx[slot.id] ?: 0)
                        val lerpT = (dt * 6.0f).coerceIn(0f, 1f)
                        val dx = spot.x - w.x
                        val dy = spot.y - w.y
                        if (hypot(dx, dy) < 0.03f) {
                            w.x = spot.x
                            w.y = spot.y
                        } else {
                            w.x += dx * lerpT
                            w.y += dy * lerpT
                        }
                        w.isWalking = false
                        w.wasSleeping = true
                        return@forEach
                    }

                    // Stepping out of bed back into walkable aisle smoothly when woken!
                    if (w.wasSleeping) {
                        val wakeX = b.xMin + ((slot.id * 37) % 100) / 100f * (b.xMax - b.xMin)
                        val wakeY = b.yMin + ((slot.id * 53) % 100) / 100f * (b.yMax - b.yMin)
                        w.x = wakeX
                        w.y = wakeY
                        w.targetX = wakeX
                        w.targetY = wakeY
                        w.waitSec = 0.5f
                        w.wasSleeping = false
                    }

                    if (w.waitSec > 0f) {
                        w.waitSec -= dt
                        w.isWalking = false
                        w.walkPhase += dt * 1.6f
                    } else {
                        val dx = w.targetX - w.x
                        val dy = w.targetY - w.y
                        val dist = hypot(dx, dy)
                        if (dist < 0.08f) {
                            val hash = sin((timeSec * 11.7f + slot.id * 31.3f).toDouble()).toFloat() * 0.5f + 0.5f
                            val hash2 = sin((timeSec * 7.3f + slot.id * 19.1f).toDouble()).toFloat() * 0.5f + 0.5f
                            w.targetX = b.xMin + hash * (b.xMax - b.xMin)
                            w.targetY = b.yMin + hash2 * (b.yMax - b.yMin)
                            w.waitSec = 1.6f + hash * 2.4f
                            w.isWalking = false
                        } else {
                            val speed = 0.52f
                            w.x += (dx / dist) * speed * dt
                            w.y += (dy / dist) * speed * dt
                            w.walkPhase += dt * 7.5f
                            w.isWalking = true
                        }
                    }
                }
            }
        }
    }

    val phase = state.effectivePhase
    val bgTop = when (phase) {
        ResolvedPhase.PAGI -> StudioBgMorning
        ResolvedPhase.SIANG -> StudioBgDay
        ResolvedPhase.SORE -> StudioBgAfternoon
        ResolvedPhase.MALAM -> StudioBgNight
    }
    val bgBottom = when (phase) {
        ResolvedPhase.PAGI -> Color(0xFFE7E2DC)
        ResolvedPhase.SIANG -> Color(0xFFE4E7EE)
        ResolvedPhase.SORE -> Color(0xFFE8D8C8)
        ResolvedPhase.MALAM -> Color(0xFF0A0F1F)
    }

    fun computeCamera(size: IntSize, alpha: Float = 1f): IsoCamera {
        val baseUnit = min(size.width / 19.5f, size.height / 14.0f)
        val unit = baseUnit * userZoom
        // Center building nicely to the right of the slim left sidebar (like reference photo!)
        val sidebarOffset = if (size.width > 900) size.width * 0.065f else 0f
        val originX = size.width * 0.50f + sidebarOffset + userPan.x
        val originY = size.height * 0.34f + userPan.y

        // Continuous WIB sun/moon vector based on real Jakarta hour (0..24)
        val hf = state.effectiveHourFloat
        val sunProgress = ((hf - 5.5f) / 13.0f).coerceIn(0f, 1f) // 0=sunrise, 0.5=noon, 1=sunset
        val sunShiftX = if (phase.isDark) 0.14f else (0.58f - sunProgress * 1.02f)
        val sunShiftY = if (phase.isDark) 0.18f else (0.12f + kotlin.math.abs(sunProgress - 0.5f) * 0.28f)
        val warmTint = when {
            phase == ResolvedPhase.PAGI -> ((10f - hf) / 4.5f).coerceIn(0.25f, 0.85f)
            phase == ResolvedPhase.SORE -> ((hf - 15.0f) / 3.5f).coerceIn(0.35f, 1.0f)
            else -> 0f
        }
        val coolTint = when {
            phase.isDark -> 0.55f
            phase == ResolvedPhase.PAGI && hf < 7f -> 0.28f
            else -> 0f
        }
        return IsoCamera(
            originX = originX,
            originY = originY,
            unit = unit,
            alpha = alpha,
            isNight = phase.isDark,
            warmTint = warmTint,
            coolTint = coolTint,
            sunShiftX = sunShiftX,
            sunShiftY = sunShiftY,
        )
    }

    fun findHitSlot(tapPos: Offset): AccountSlot? {
        if (viewport.width == 0 || viewport.height == 0) return null
        val cam = computeCamera(viewport)
        val hitRadius = (cam.unit * 0.95f).coerceIn(32f, 68f)
        var best: AccountSlot? = null
        var bestDist = hitRadius
        // Check visible floors first (preferring selected floor)
        for (slot in state.slots) {
            if (state.selectedFloor != 0 && slot.zone.floor > state.selectedFloor) continue
            val w = walkers[slot.id] ?: continue
            val sleeping = state.isSlotSleeping(slot.id)
            val idxInZone = zoneIndexMap[slot.id] ?: 0
            val spot = OfficeFloorPlan.sleepSpotFor(slot.zone, idxInZone)
            val px = if (sleeping) spot.x else w.x
            val py = if (sleeping) spot.y else w.y
            val pz = if (sleeping) spot.z + 0.16f else OfficeFloorPlan.boundsFor(slot.zone).z + 0.45f
            val p = cam.project(px, py, pz)
            val d = hypot(tapPos.x - p.x, tapPos.y - p.y)
            if (d < bestDist) {
                bestDist = d
                best = slot
            }
        }
        return best
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
            .onSizeChanged { viewport = it }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    animatingCamera = false
                    userZoom = (userZoom * zoom).coerceIn(0.72f, 2.25f)
                    val maxPanX = size.width * 0.48f * userZoom
                    val maxPanY = size.height * 0.45f * userZoom
                    userPan = Offset(
                        (userPan.x + pan.x).coerceIn(-maxPanX, maxPanX),
                        (userPan.y + pan.y).coerceIn(-maxPanY, maxPanY),
                    )
                }
            }
            .pointerInput(state.slots, state.selectedFloor, userZoom, userPan) {
                detectTapGestures(
                    onTap = { offset ->
                        val hit = findHitSlot(offset)
                        if (hit != null) onTapSlot(hit)
                    },
                    onLongPress = { offset ->
                        val hit = findHitSlot(offset)
                        if (hit != null) onLongPressSlot(hit)
                    },
                    onDoubleTap = {
                        targetZoom = 1f
                        targetPan = Offset.Zero
                        animatingCamera = true
                    },
                )
            },
    ) {
        if (viewport.width == 0 || viewport.height == 0) return@Canvas
        val cam1 = computeCamera(viewport, alpha = 1f)
        val cam2 = computeCamera(viewport, alpha = floor2Alpha)
        val cam3 = computeCamera(viewport, alpha = floor3Alpha)

        // Atmospheric sky backdrop: twinkling stars at night, soft golden diagonal rays in morning/sunset
        if (phase.isDark) {
            for (si in 0..24) {
                val sx = ((si * 137) % 100) / 100f * size.width
                val sy = ((si * 53) % 62) / 100f * size.height
                val twinkle = (sin((timeSec * (1.2f + (si % 4) * 0.45f) + si * 2.1f).toDouble()) * 0.5 + 0.5).toFloat()
                drawCircle(
                    color = Color(0xFFE0E7FF).copy(alpha = 0.25f + twinkle * 0.65f),
                    radius = (1.1f + (si % 3) * 0.7f),
                    center = Offset(sx, sy),
                )
            }
            // Subtle soft moonlight glow orb in upper-right sky
            val moonPos = Offset(size.width * 0.84f, size.height * 0.16f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x66C7D2FE), Color(0x186366F1), Color.Transparent),
                    center = moonPos,
                    radius = size.minDimension * 0.28f,
                ),
                radius = size.minDimension * 0.28f,
                center = moonPos,
            )
        } else if (phase == ResolvedPhase.PAGI || phase == ResolvedPhase.SORE) {
            val rayColor = if (phase == ResolvedPhase.SORE) Color(0x28FB923C) else Color(0x22FEF08A)
            val sunAnchor = if (phase == ResolvedPhase.PAGI) {
                Offset(size.width * 0.16f, size.height * 0.08f)
            } else {
                Offset(size.width * 0.88f, size.height * 0.12f)
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(rayColor, Color.Transparent),
                    center = sunAnchor,
                    radius = size.minDimension * 0.78f,
                ),
                radius = size.minDimension * 0.78f,
                center = sunAnchor,
            )
        }

        // Subtle studio radial highlight behind the building for crisp architectural contrast
        drawCircle(
            color = if (phase.isDark) Color(0xFF312E81).copy(alpha = 0.24f) else Color.White.copy(alpha = 0.55f),
            radius = size.minDimension * 0.72f,
            center = Offset(cam1.originX, cam1.originY + size.height * 0.14f),
        )

        val simCharsByFloor = state.slots.groupBy { it.zone.floor }.mapValues { (_, list) ->
            list.mapNotNull { slot ->
                val w = walkers[slot.id] ?: return@mapNotNull null
                val sleeping = state.isSlotSleeping(slot.id)
                val idxInZone = zoneIndexMap[slot.id] ?: 0
                val spot = OfficeFloorPlan.sleepSpotFor(slot.zone, idxInZone)
                SimCharacter(
                    slotId = slot.id,
                    x = if (sleeping) spot.x else w.x,
                    y = if (sleeping) spot.y else w.y,
                    z = if (sleeping) spot.z else OfficeFloorPlan.boundsFor(slot.zone).z,
                    walkPhase = w.walkPhase,
                    isWalking = w.isWalking && !sleeping,
                    isSleeping = sleeping,
                    sleepAlongY = spot.alongY,
                    sleepNeedsMattress = spot.needsMattress,
                )
            }.sortedBy { it.x + it.y } // Painter's algorithm depth sort
        }

        val slotMap = state.slots.associateBy { it.id }
        val showAllLabels = userZoom >= 1.28f || state.searchQuery.isNotBlank() || state.favoritesOnly || state.selectedZone != OfficeZone.SEMUA

        fun renderCharOn(floorCam: IsoCamera, sc: SimCharacter) {
            val slot = slotMap[sc.slotId] ?: return
            val matches = state.matchesFilter(slot)
            val isFocused = state.selectedSlotId == slot.id || (state.searchQuery.isNotBlank() && matches) || (state.favoritesOnly && slot.isFavorite)
            if (sc.isSleeping) {
                drawSleepingCharacter(
                    cam = floorCam,
                    slotId = slot.id,
                    x = sc.x,
                    y = sc.y,
                    z = sc.z,
                    shirtColor = Color(slot.shirtColorHex),
                    hairColor = Color(slot.hairColorHex),
                    skinColor = Color(slot.skinToneHex),
                    timeSec = timeSec,
                    isHighlighted = isFocused,
                    isDimmed = !matches,
                    label = if (showAllLabels || isFocused || userZoom >= 1.05f) slot.name else null,
                    alongY = sc.sleepAlongY,
                    drawBaseBed = sc.sleepNeedsMattress,
                )
            } else {
                drawRealisticCharacter(
                    cam = floorCam,
                    slotId = slot.id,
                    x = sc.x,
                    y = sc.y,
                    z = sc.z,
                    shirtColor = Color(slot.shirtColorHex),
                    hairColor = Color(slot.hairColorHex),
                    skinColor = Color(slot.skinToneHex),
                    walkPhase = sc.walkPhase,
                    isWalking = sc.isWalking,
                    isHighlighted = isFocused,
                    isFavorite = slot.isFavorite,
                    isDimmed = !matches,
                    label = slot.name,
                    showLabel = showAllLabels && matches,
                )
            }
        }

        // Layer 0: Ground courtyard plinth & back hedges/trees
        drawGroundAndLandscaping(cam1, timeSec)

        // Layer 1: Floor 1 (Kafe, Lobby Utama, Kolam & Taman)
        drawFloor1(
            cam = cam1,
            selectedZone = state.selectedZone,
            timeSec = timeSec,
            chars = simCharsByFloor[1].orEmpty(),
            renderChar = { renderCharOn(cam1, it) },
        )

        // Layer 2: Floor 2 (Command Center, Ruang Kerja, Server Lab)
        if (floor2Alpha > 0.04f) {
            drawFloor2(
                cam = cam2,
                selectedZone = state.selectedZone,
                timeSec = timeSec,
                chars = simCharsByFloor[2].orEmpty(),
                renderChar = { renderCharOn(cam2, it) },
            )
        }

        // Layer 3: Floor 3 (Studio Musik, Game & Bioskop, Rooftop Garden)
        if (floor3Alpha > 0.04f) {
            drawFloor3(
                cam = cam3,
                selectedZone = state.selectedZone,
                timeSec = timeSec,
                chars = simCharsByFloor[3].orEmpty(),
                renderChar = { renderCharOn(cam3, it) },
            )
        }

        // Signature transparent Glass Elevator Shaft spanning active floors
        val elevTop = when (state.selectedFloor) {
            1 -> OfficeFloorPlan.L1_Z + 0.35f
            2 -> OfficeFloorPlan.L2_Z + 0.35f
            else -> OfficeFloorPlan.L3_Z + 0.25f
        }
        drawGlassElevatorShaft(cam1, timeSec, maxFloorZ = elevTop)

        // Layer 4: Front entrance stairs, hedges, foreground trees, strolling pedestrian
        drawFrontForegroundLandscaping(cam1, timeSec)

        // Layer 5: Live Indonesian RSS Speech Bubble floating above the active chatting character
        val headline = state.currentHeadline
        val bubbleId = state.activeBubbleSlotId
        if (headline != null && bubbleId != null) {
            val bubbleSlot = slotMap[bubbleId]
            val bubbleWalker = walkers[bubbleId]
            if (bubbleSlot != null && bubbleWalker != null &&
                (state.selectedFloor == 0 || bubbleSlot.zone.floor <= state.selectedFloor)
            ) {
                val bZ = OfficeFloorPlan.boundsFor(bubbleSlot.zone).z
                drawIsoSpeechBubble(
                    cam = cam1,
                    x = bubbleWalker.x,
                    y = bubbleWalker.y,
                    z = bZ,
                    headline = headline.title,
                    source = headline.source,
                )
            }
        }
    }
}
