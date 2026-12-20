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

    // Smooth floor opacity transitions for stepped cutaway inspection
    val floor1Alpha by animateFloatAsState(
        targetValue = if (state.selectedFloor == 0 || state.selectedFloor == 1) 1f else 0.24f,
        animationSpec = spring(stiffness = 260f),
        label = "f1Alpha",
    )
    val floor2Alpha by animateFloatAsState(
        targetValue = if (state.selectedFloor == 0 || state.selectedFloor == 2) 1f else 0.22f,
        animationSpec = spring(stiffness = 260f),
        label = "f2Alpha",
    )
    val floor3Alpha by animateFloatAsState(
        targetValue = if (state.selectedFloor == 0 || state.selectedFloor == 3) 1f else 0.22f,
        animationSpec = spring(stiffness = 260f),
        label = "f3Alpha",
    )

    // Handle discrete camera commands from zone sidebar, floor switcher, zoom +/-, compass reset
    LaunchedEffect(state.cameraCommand?.seq, viewport) {
        val cmd = state.cameraCommand ?: return@LaunchedEffect
        if (viewport.width == 0 || viewport.height == 0) return@LaunchedEffect
        val baseUnit = min(viewport.width / 24.5f, viewport.height / 19.2f)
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
                    (5.7f - 5.3f) * 0.866f * baseUnit * z,
                    (5.7f + 5.3f) * 0.46f * baseUnit * z,
                )
                targetZoom = z
                targetPan = Offset(
                    x = (buildingCenter.x - centerRef.x) * 0.72f,
                    y = (buildingCenter.y - centerRef.y) * 0.56f,
                )
                animatingCamera = true
            }
        }
    }

    // Persistent animated walkers for all 10 account slots
    val walkers = remember {
        mutableMapOf<Int, WalkerState>()
    }

    // Seed & keep walkers synced with slot zone assignments (night sleepers tuck onto Ruang Istirahat beds!)
    val latestSlots = state.slots
    remember(latestSlots) {
        latestSlots.forEach { slot ->
            val b = OfficeFloorPlan.boundsFor(slot.zone)
            val existing = walkers[slot.id]
            val sleepsNow = state.isSlotSleeping(slot.id)
            val spot = OfficeFloorPlan.restRoomBedFor(slot.id)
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

                // Update character walkers gently within their rooms; sleepers glide onto Ruang Istirahat beds (L3)!
                latestState.slots.forEach { slot ->
                    val w = walkers[slot.id] ?: return@forEach
                    val b = OfficeFloorPlan.boundsFor(slot.zone)
                    val sleeping = latestState.isSlotSleeping(slot.id)
                    if (sleeping) {
                        val spot = OfficeFloorPlan.restRoomBedFor(slot.id)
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
    val weather = state.weatherMode
    val bgFallback = when (phase) {
        ResolvedPhase.PAGI -> StudioBgMorning
        ResolvedPhase.SIANG -> StudioBgDay
        ResolvedPhase.SORE -> StudioBgAfternoon
        ResolvedPhase.MALAM -> StudioBgNight
    }

    fun computeCamera(size: IntSize, alpha: Float = 1f): IsoCamera {
        val baseUnit = min(size.width / 24.5f, size.height / 19.2f)
        val unit = baseUnit * userZoom
        // Frame the ENTIRE stepped 3-tier building + rooftop trees + front stairs cleanly in view
        val sidebarOffset = if (size.width > 900) size.width * 0.056f else 0f
        val originX = size.width * 0.50f + sidebarOffset + userPan.x
        val originY = size.height * 0.535f - 2.50f * unit + userPan.y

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
        val isWeatherDark = phase.isDark || weather.isOvercast
        val coolTint = when {
            phase.isDark -> 0.58f
            weather == com.example.data.WeatherMode.HUJAN || weather == com.example.data.WeatherMode.BADAI -> 0.42f
            phase == ResolvedPhase.PAGI && hf < 7f -> 0.28f
            else -> 0f
        }
        return IsoCamera(
            originX = originX,
            originY = originY,
            unit = unit,
            alpha = alpha,
            isNight = phase.isDark,
            warmTint = if (isWeatherDark && !phase.isDark) warmTint * 0.3f else warmTint,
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
        // Check visible floors (sleeping characters always live on Floor 3 inside Ruang Istirahat!)
        for (slot in state.slots) {
            val sleeping = state.isSlotSleeping(slot.id)
            val effectiveFloor = if (sleeping) 3 else slot.zone.floor
            if (state.selectedFloor != 0 && effectiveFloor != state.selectedFloor) continue
            val w = walkers[slot.id] ?: continue
            val spot = OfficeFloorPlan.restRoomBedFor(slot.id)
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
            .background(bgFallback)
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

        // Layer -1: Full-screen atmospheric living sky, celestial orb, distant hills, clouds & birds
        drawSkyBackdrop(
            phase = phase,
            weather = weather,
            hourFloat = state.effectiveHourFloat,
            timeSec = timeSec,
        )

        val simCharsByFloor = state.slots.groupBy { slot ->
            if (state.isSlotSleeping(slot.id)) 3 else slot.zone.floor
        }.mapValues { (_, list) ->
            list.mapNotNull { slot ->
                val w = walkers[slot.id] ?: return@mapNotNull null
                val sleeping = state.isSlotSleeping(slot.id)
                val spot = OfficeFloorPlan.restRoomBedFor(slot.id)
                SimCharacter(
                    slotId = slot.id,
                    x = if (sleeping) spot.x else w.x,
                    y = if (sleeping) spot.y else w.y,
                    z = if (sleeping) spot.z else OfficeFloorPlan.boundsFor(slot.zone).z,
                    walkPhase = w.walkPhase,
                    isWalking = w.isWalking && !sleeping,
                    isSleeping = sleeping,
                    sleepAlongY = spot.alongY,
                    sleepNeedsMattress = false,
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
                    label = if (showAllLabels || isFocused || userZoom >= 1.15f) slot.name else null,
                    alongY = sc.sleepAlongY,
                    drawBaseBed = false,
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

        val cam1Eff = computeCamera(viewport, alpha = floor1Alpha)
        val cam2Eff = computeCamera(viewport, alpha = floor2Alpha)
        val cam3Eff = computeCamera(viewport, alpha = floor3Alpha)

        // Layer 0: Clean perimeter plinth & white-curbed green lawn borders
        drawParkBackgroundGrounds(cam1, timeSec, weather)

        // Back-to-front stepped terrace painter order: L3 (Back/Top) -> L2 (Mid) -> L1 (Front/Ground)!
        // Layer 1: Floor 3 (Studio Musik, Kreatif, RUANG ISTIRAHAT [only room with beds!], Game & Cinema)
        drawFloor3(
            cam = cam3Eff,
            selectedZone = state.selectedZone,
            timeSec = timeSec,
            chars = simCharsByFloor[3].orEmpty(),
            renderChar = { renderCharOn(cam3Eff, it) },
        )

        // Layer 2: Floor 2 (Command Center, Atrium + Elevator, Ruang Kerja, Server Lab)
        drawFloor2(
            cam = cam2Eff,
            selectedZone = state.selectedZone,
            timeSec = timeSec,
            chars = simCharsByFloor[2].orEmpty(),
            renderChar = { renderCharOn(cam2Eff, it) },
        )

        // Layer 3: Floor 1 (Kafe Lounge, Lobby Utama + Conference + Front Stairs, Kolam & Systems)
        drawFloor1(
            cam = cam1Eff,
            selectedZone = state.selectedZone,
            timeSec = timeSec,
            weather = weather,
            chars = simCharsByFloor[1].orEmpty(),
            renderChar = { renderCharOn(cam1Eff, it) },
        )

        // Signature crystal-clear center Glass Elevator Shaft
        val elevTop = when (state.selectedFloor) {
            1 -> OfficeFloorPlan.L1_Z + 1.85f
            2 -> OfficeFloorPlan.L2_Z + 1.85f
            else -> OfficeFloorPlan.L3_Z + 1.85f
        }
        drawGlassElevatorShaft(cam1, timeSec, maxFloorZ = elevTop)

        // Layer 4: Clean front perimeter green strips, grand white entrance stairs & strolling visitors
        drawParkForeground(cam1, timeSec, weather)

        // Layer 4.5: Foreground live weather overlay (rain streaks, mist, sunlit motes)
        drawWeatherForeground(phase = phase, weather = weather, timeSec = timeSec)

        // Layer 5: Multi-character live speech & Indonesian viral news gossip bubbles
        val nowMs = System.currentTimeMillis()
        val placedBubbles = mutableListOf<Offset>()
        state.activeBubbles.values.sortedBy { it.shownAtMs }.forEach { bubble ->
            val bSlot = slotMap[bubble.slotId] ?: return@forEach
            val bWalker = walkers[bubble.slotId] ?: return@forEach
            if (state.isSlotSleeping(bSlot.id)) return@forEach
            if (state.selectedFloor != 0 && bSlot.zone.floor != state.selectedFloor) return@forEach
            val elapsed = (nowMs - bubble.shownAtMs).coerceAtLeast(0L)
            val progress = (elapsed.toFloat() / bubble.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
            if (progress >= 1f) return@forEach

            val bZ = OfficeFloorPlan.boundsFor(bSlot.zone).z
            val proj = cam1.project(bWalker.x, bWalker.y, bZ + 1.32f)
            var nudgeY = 0f
            for (prev in placedBubbles) {
                if (kotlin.math.abs(proj.x - prev.x) < 190f && kotlin.math.abs((proj.y - nudgeY) - prev.y) < 58f) {
                    nudgeY += 60f
                }
            }
            val drawnTop = drawIsoSpeechBubble(
                cam = cam1,
                x = bWalker.x,
                y = bWalker.y,
                z = bZ,
                headline = bubble.text,
                source = bubble.tag,
                kind = bubble.kind,
                speakerName = bSlot.name,
                lifeProgress = progress,
                yOffsetPx = nudgeY,
            )
            placedBubbles += Offset(proj.x, drawnTop)
        }
    }
}
