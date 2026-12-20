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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.AccountSlot
import com.example.data.CharacterActivity
import com.example.data.OfficeZone
import com.example.data.ResolvedPhase
import com.example.data.WeatherMode
import com.example.ui.OfficeUiState
import com.example.ui.theme.StudioBgAfternoon
import com.example.ui.theme.StudioBgDay
import com.example.ui.theme.StudioBgMorning
import com.example.ui.theme.StudioBgNight
import kotlin.math.abs
import kotlin.math.cos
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
    var facingDx: Float = 0f,
    var facingDy: Float = 1f,
    var toiletStageSec: Float = 0f,
    var isToiletPose: Boolean = false,
    var isWashingHands: Boolean = false,
    var isTalking: Boolean = false,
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

    // Camera state (pan relative to dead-center pivot, zoom multiplier, smooth 360° yaw orbit)
    var userPan by remember { mutableStateOf(Offset.Zero) }
    var userZoom by remember { mutableFloatStateOf(1f) }
    var targetPan by remember { mutableStateOf(Offset.Zero) }
    var targetZoom by remember { mutableFloatStateOf(1f) }
    var animatingCamera by remember { mutableStateOf(false) }

    val animatedYawDeg by animateFloatAsState(
        targetValue = state.cameraYawDeg,
        animationSpec = spring(stiffness = 180f, dampingRatio = 0.85f),
        label = "cameraYaw",
    )
    val yawRad = Math.toRadians(animatedYawDeg.toDouble()).toFloat()

    // Smooth 2-floor cutaway opacity transitions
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

    val pivotX = 10.8f
    val pivotY = 12.8f

    fun baseUnitFor(size: IntSize): Float = min(size.width / 24.5f, size.height / 17.5f)

    fun clampPanToWorld(pan: Offset, zoom: Float, size: IntSize, yaw: Float): Offset {
        if (size.width == 0 || size.height == 0) return Offset.Zero
        val unit = baseUnitFor(size) * zoom
        val c = cos(yaw.toDouble()).toFloat()
        val s = sin(yaw.toDouble()).toFloat()
        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        val xs = floatArrayOf(OfficeFloorPlan.WORLD_X_MIN, OfficeFloorPlan.WORLD_X_MAX)
        val ys = floatArrayOf(OfficeFloorPlan.WORLD_Y_MIN, OfficeFloorPlan.WORLD_Y_MAX)
        for (wx in xs) {
            for (wy in ys) {
                val dx = wx - pivotX
                val dy = wy - pivotY
                val rx = dx * c - dy * s
                val ry = dx * s + dy * c
                val sx = (rx - ry) * 0.866f * unit
                val sy = (rx + ry) * 0.46f * unit
                if (sx < minX) minX = sx
                if (sx > maxX) maxX = sx
                if (sy < minY) minY = sy
                if (sy > maxY) maxY = sy
            }
        }
        val maxPanX = maxOf(0f, (maxX - minX) * 0.5f - size.width * 0.34f).coerceAtMost(size.width * 0.68f * zoom)
        val maxPanY = maxOf(0f, (maxY - minY) * 0.5f - size.height * 0.34f).coerceAtMost(size.height * 0.58f * zoom)
        return Offset(
            pan.x.coerceIn(-maxPanX, maxPanX),
            pan.y.coerceIn(-maxPanY, maxPanY),
        )
    }

    // Handle discrete camera commands from zone sidebar, floor switcher, activity buttons, zoom +/-, compass reset
    LaunchedEffect(state.cameraCommand?.seq, viewport) {
        val cmd = state.cameraCommand ?: return@LaunchedEffect
        if (viewport.width == 0 || viewport.height == 0) return@LaunchedEffect
        val baseUnit = baseUnitFor(viewport)
        when {
            cmd.zoomDelta != 0f -> {
                val z = (userZoom + cmd.zoomDelta).coerceIn(0.62f, 2.75f)
                targetZoom = z
                targetPan = clampPanToWorld(userPan, z, viewport, yawRad)
                animatingCamera = true
            }
            cmd.reset -> {
                targetZoom = 1.0f
                targetPan = Offset.Zero
                animatingCamera = true
            }
            cmd.centerX == 0f && cmd.centerY == 0f -> {
                targetZoom = cmd.zoom.coerceIn(0.62f, 2.75f)
                targetPan = Offset.Zero
                animatingCamera = true
            }
            else -> {
                val z = cmd.zoom.coerceIn(0.65f, 2.55f)
                val dx = cmd.centerX - pivotX
                val dy = cmd.centerY - pivotY
                val c = cos(yawRad.toDouble()).toFloat()
                val s = sin(yawRad.toDouble()).toFloat()
                val rx = dx * c - dy * s
                val ry = dx * s + dy * c
                val screenOffX = (rx - ry) * 0.866f * baseUnit * z
                val screenOffY = (rx + ry) * 0.46f * baseUnit * z
                targetZoom = z
                targetPan = clampPanToWorld(Offset(-screenOffX * 0.82f, -screenOffY * 0.76f), z, viewport, yawRad)
                animatingCamera = true
            }
        }
    }

    val walkers = remember { mutableMapOf<Int, WalkerState>() }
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
                    waitSec = (slot.id % 4) * 0.8f,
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

    fun chatSpotForSlot(slot: AccountSlot): OfficeFloorPlan.ChatSpot {
        val chatters = latestState.slots.filter {
            !latestState.isSlotSleeping(it.id) && latestState.characterActivities[it.id] == CharacterActivity.CHATTING
        }
        val idx = chatters.indexOfFirst { it.id == slot.id }.coerceAtLeast(0)
        return OfficeFloorPlan.chatPairSpotFor(idx / 2, (idx % 2) == 1)
    }

    fun effectiveFloorFor(slot: AccountSlot): Int {
        if (latestState.isSlotSleeping(slot.id)) return 2 // Ruang Istirahat is strictly on L2!
        return when (latestState.characterActivities[slot.id]) {
            CharacterActivity.BILLIARD, CharacterActivity.NAPPING -> 2 // Chill & Restroom on L2
            CharacterActivity.COFFEE, CharacterActivity.SWIMMING, CharacterActivity.TOILET -> 1 // L1
            CharacterActivity.CHATTING -> chatSpotForSlot(slot).floor
            else -> slot.zone.floor
        }
    }

    // Continuous smooth animation loop (walks, activities, billiard balls, pool swimmers, elevator, camera lerp)
    LaunchedEffect(Unit) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                val dt = if (lastNs == 0L) 0.016f else ((ns - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNs = ns
                timeSec += dt

                if (animatingCamera) {
                    val lerpT = (dt * 7.5f).coerceIn(0f, 1f)
                    val nextZoom = userZoom + (targetZoom - userZoom) * lerpT
                    val nextPan = Offset(
                        userPan.x + (targetPan.x - userPan.x) * lerpT,
                        userPan.y + (targetPan.y - userPan.y) * lerpT,
                    )
                    userZoom = nextZoom
                    userPan = clampPanToWorld(nextPan, nextZoom, viewport, yawRad)
                    if (hypot(targetPan.x - userPan.x, targetPan.y - userPan.y) < 1f &&
                        abs(targetZoom - userZoom) < 0.005f
                    ) {
                        userZoom = targetZoom
                        userPan = clampPanToWorld(targetPan, targetZoom, viewport, yawRad)
                        animatingCamera = false
                    }
                } else if (viewport.width > 0 && viewport.height > 0) {
                    userPan = clampPanToWorld(userPan, userZoom, viewport, yawRad)
                }

                var billiardWalkIdx = 0
                var swimWalkIdx = 0
                var toiletWalkIdx = 0
                var chatWalkIdx = 0
                latestState.slots.forEachIndexed { idx, slot ->
                    val w = walkers[slot.id] ?: return@forEachIndexed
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
                        w.isToiletPose = false
                        w.isWashingHands = false
                        w.isTalking = false
                        w.toiletStageSec = 0f
                        w.wasSleeping = true
                        return@forEachIndexed
                    }

                    val activity = latestState.characterActivities[slot.id] ?: CharacterActivity.WALKING
                    if (activity != CharacterActivity.TOILET) {
                        w.toiletStageSec = 0f
                        w.isToiletPose = false
                        w.isWashingHands = false
                    }
                    val hasActiveBubble = latestState.activeBubbles.containsKey(slot.id)
                    val lerpT = (dt * 3.8f).coerceIn(0f, 1f)

                    when (activity) {
                        CharacterActivity.BILLIARD -> {
                            val bSlot = billiardWalkIdx++
                            val (bx, by) = OfficeFloorPlan.billiardSpotFor(bSlot)
                            val dx = bx - w.x
                            val dy = by - w.y
                            val dist = hypot(dx, dy)
                            if (dist < 0.06f) {
                                w.x = bx
                                w.y = by
                                w.isWalking = false
                                w.facingDx = if (bSlot % 2 == 0) 1f else -1f
                                w.facingDy = 0f
                            } else {
                                val nx = w.x + dx * lerpT
                                val ny = w.y + dy * lerpT
                                val (safeX, safeY) = OfficeFloorPlan.pushOutsideBilliardTable(nx, ny)
                                w.x = safeX
                                w.y = safeY
                                w.isWalking = true
                                w.facingDx = dx
                                w.facingDy = dy
                            }
                            w.isTalking = hasActiveBubble
                            w.walkPhase += dt * (if (w.isWalking) 7.0f else 2.0f)
                            w.wasSleeping = false
                            return@forEachIndexed
                        }
                        CharacterActivity.COFFEE -> {
                            val (cx, cy) = OfficeFloorPlan.coffeeSpotFor(idx)
                            val dx = cx - w.x
                            val dy = cy - w.y
                            w.x += dx * lerpT
                            w.y += dy * lerpT
                            w.isWalking = hypot(dx, dy) > 0.14f
                            if (w.isWalking) {
                                w.facingDx = dx
                                w.facingDy = dy
                            } else {
                                w.facingDx = -1f
                                w.facingDy = 0.2f
                            }
                            w.isTalking = hasActiveBubble
                            w.walkPhase += dt * (if (w.isWalking) 7.0f else 1.8f)
                            w.wasSleeping = false
                            return@forEachIndexed
                        }
                        CharacterActivity.SWIMMING -> {
                            val sSlot = swimWalkIdx++
                            val (sx, sy) = OfficeFloorPlan.swimSpotFor(sSlot, timeSec)
                            w.x = sx
                            w.y = sy
                            w.isWalking = false
                            w.isTalking = false
                            w.walkPhase += dt * 4.5f
                            w.wasSleeping = false
                            return@forEachIndexed
                        }
                        CharacterActivity.TOILET -> {
                            val tSlot = toiletWalkIdx++
                            w.toiletStageSec += dt
                            val washingPhase = w.toiletStageSec >= 7.5f
                            val (tx, ty) = if (washingPhase) {
                                OfficeFloorPlan.toiletSinkSpotFor(tSlot)
                            } else {
                                OfficeFloorPlan.toiletStallSpotFor(tSlot)
                            }
                            val dx = tx - w.x
                            val dy = ty - w.y
                            val dist = hypot(dx, dy)
                            if (dist < 0.08f) {
                                w.x = tx
                                w.y = ty
                                w.isWalking = false
                                w.isToiletPose = !washingPhase
                                w.isWashingHands = washingPhase
                                w.facingDx = 0f
                                w.facingDy = 1f
                            } else {
                                w.x += dx * lerpT
                                w.y += dy * lerpT
                                w.isWalking = true
                                w.isToiletPose = false
                                w.isWashingHands = false
                                w.facingDx = dx
                                w.facingDy = dy
                            }
                            w.isTalking = !w.isToiletPose && hasActiveBubble
                            w.walkPhase += dt * (if (w.isWalking) 7.2f else 1.8f)
                            w.wasSleeping = false
                            return@forEachIndexed
                        }
                        CharacterActivity.CHATTING -> {
                            val cSlot = chatWalkIdx++
                            val spot = OfficeFloorPlan.chatPairSpotFor(cSlot / 2, (cSlot % 2) == 1)
                            val dx = spot.x - w.x
                            val dy = spot.y - w.y
                            val dist = hypot(dx, dy)
                            if (dist < 0.10f) {
                                w.x = spot.x
                                w.y = spot.y
                                w.isWalking = false
                                w.isTalking = true
                                w.facingDx = spot.partnerX - w.x
                                w.facingDy = spot.partnerY - w.y
                            } else {
                                val nx = w.x + dx * lerpT
                                val ny = w.y + dy * lerpT
                                val (safeX, safeY) = if (spot.floor == 2) {
                                    OfficeFloorPlan.pushOutsideBilliardTable(nx, ny)
                                } else {
                                    OfficeFloorPlan.pushOutsidePoolWater(nx, ny)
                                }
                                w.x = safeX
                                w.y = safeY
                                w.isWalking = true
                                w.isTalking = false
                                w.facingDx = dx
                                w.facingDy = dy
                            }
                            w.walkPhase += dt * (if (w.isWalking) 7.0f else 2.2f)
                            w.wasSleeping = false
                            return@forEachIndexed
                        }
                        else -> Unit
                    }

                    val b = OfficeFloorPlan.boundsFor(slot.zone)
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

                    w.isTalking = hasActiveBubble && !w.isWalking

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
                            val rawTX = b.xMin + hash * (b.xMax - b.xMin)
                            val rawTY = b.yMin + hash2 * (b.yMax - b.yMin)
                            val (safeTX, safeTY) = when (slot.zone.floor) {
                                2 -> OfficeFloorPlan.pushOutsideBilliardTable(rawTX, rawTY)
                                else -> OfficeFloorPlan.pushOutsidePoolWater(rawTX, rawTY)
                            }
                            w.targetX = safeTX
                            w.targetY = safeTY
                            w.waitSec = 1.6f + hash * 2.4f
                            w.isWalking = false
                        } else {
                            val speed = 0.55f
                            val nextX = w.x + (dx / dist) * speed * dt
                            val nextY = w.y + (dy / dist) * speed * dt
                            val (safeX, safeY) = when (slot.zone.floor) {
                                2 -> OfficeFloorPlan.pushOutsideBilliardTable(nextX, nextY)
                                else -> OfficeFloorPlan.pushOutsidePoolWater(nextX, nextY)
                            }
                            w.x = safeX
                            w.y = safeY
                            w.facingDx = dx
                            w.facingDy = dy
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

    fun computeCamera(size: IntSize, alpha: Float = 1f, stormFlash: Float = 0f): IsoCamera {
        val baseUnit = baseUnitFor(size)
        val unit = baseUnit * userZoom
        // Dead-center the massive elongated campus pivot so rotating 360° never drifts off-screen!
        val sidebarOffset = if (size.width > 900) size.width * 0.048f else 0f
        val originX = size.width * 0.50f + sidebarOffset - (pivotX - pivotY) * 0.866f * unit + userPan.x
        val originY = size.height * 0.54f - (pivotX + pivotY) * 0.46f * unit + 1.15f * 0.94f * unit + userPan.y

        val hf = state.effectiveHourFloat
        val sunProgress = ((hf - 5.5f) / 13.0f).coerceIn(0f, 1f)
        val sunShiftX = if (phase.isDark) 0.14f else (0.58f - sunProgress * 1.02f)
        val sunShiftY = if (phase.isDark) 0.18f else (0.12f + abs(sunProgress - 0.5f) * 0.28f)
        val warmTint = when {
            phase == ResolvedPhase.PAGI -> ((10f - hf) / 4.5f).coerceIn(0.25f, 0.85f)
            phase == ResolvedPhase.SORE -> ((hf - 15.0f) / 3.5f).coerceIn(0.35f, 1.0f)
            else -> 0f
        }
        val isWeatherDark = phase.isDark || weather.isOvercast
        val coolTint = when {
            phase.isDark -> 0.58f
            weather == WeatherMode.HUJAN || weather == WeatherMode.BADAI -> 0.42f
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
            stormFlash = stormFlash,
            sunShiftX = sunShiftX,
            sunShiftY = sunShiftY,
            yawRad = yawRad,
            pivotX = pivotX,
            pivotY = pivotY,
        )
    }

    fun findHitSlot(tapPos: Offset): AccountSlot? {
        if (viewport.width == 0 || viewport.height == 0) return null
        val cam = computeCamera(viewport)
        val hitRadius = (cam.unit * 1.02f).coerceIn(34f, 72f)
        var best: AccountSlot? = null
        var bestDist = hitRadius
        for (slot in state.slots) {
            val sleeping = state.isSlotSleeping(slot.id)
            val effFloor = effectiveFloorFor(slot)
            if (state.selectedFloor != 0 && effFloor != state.selectedFloor) continue
            val w = walkers[slot.id] ?: continue
            val spot = OfficeFloorPlan.restRoomBedFor(slot.id)
            val px = if (sleeping) spot.x else w.x
            val py = if (sleeping) spot.y else w.y
            val pz = when {
                sleeping -> spot.z + 0.16f
                effFloor == 2 -> OfficeFloorPlan.L2_Z + OfficeFloorPlan.SLAB_H + 0.40f
                else -> OfficeFloorPlan.L1_Z + OfficeFloorPlan.SLAB_H + 0.40f
            }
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
                    val nextZoom = (userZoom * zoom).coerceIn(0.62f, 2.75f)
                    userZoom = nextZoom
                    userPan = clampPanToWorld(userPan + pan, nextZoom, size, yawRad)
                }
            }
            .pointerInput(state.slots, state.selectedFloor, userZoom, userPan, animatedYawDeg) {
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
        val stormFlash = stormLightningFlash(weather, timeSec)
        val cam1 = computeCamera(viewport, alpha = 1f, stormFlash = stormFlash)
        val cam1Eff = computeCamera(viewport, alpha = floor1Alpha, stormFlash = stormFlash)
        val cam2Eff = computeCamera(viewport, alpha = floor2Alpha, stormFlash = stormFlash)

        // Layer -1: Realistic 3D-parallax atmospheric sky dome synced to exact WIB hour
        drawSkyBackdrop(
            phase = phase,
            weather = weather,
            hourFloat = state.effectiveHourFloat,
            timeSec = timeSec,
            cameraYawDeg = animatedYawDeg,
            stormFlash = stormFlash,
        )

        val simCharsByFloor = state.slots.groupBy { effectiveFloorFor(it) }.mapValues { (floorNum, list) ->
            var billiardOrder = 0
            var swimOrder = 0
            list.mapNotNull { slot ->
                val w = walkers[slot.id] ?: return@mapNotNull null
                val sleeping = state.isSlotSleeping(slot.id)
                val activity = state.characterActivities[slot.id] ?: CharacterActivity.WALKING
                val isBilliardNow = !sleeping && activity == CharacterActivity.BILLIARD
                val isSwimNow = !sleeping && activity == CharacterActivity.SWIMMING
                val bIdx = if (isBilliardNow) billiardOrder++ else 0
                val sIdx = if (isSwimNow) swimOrder++ else 0
                val spot = OfficeFloorPlan.restRoomBedFor(slot.id)
                val zBase = if (floorNum == 2) OfficeFloorPlan.L2_Z + OfficeFloorPlan.SLAB_H else OfficeFloorPlan.L1_Z + OfficeFloorPlan.SLAB_H
                SimCharacter(
                    slotId = slot.id,
                    x = if (sleeping) spot.x else w.x,
                    y = if (sleeping) spot.y else w.y,
                    z = if (sleeping) spot.z else zBase,
                    walkPhase = w.walkPhase,
                    isWalking = w.isWalking && !sleeping && !isSwimNow,
                    isSleeping = sleeping,
                    isSwimming = isSwimNow,
                    isBilliard = isBilliardNow,
                    isCoffee = !sleeping && activity == CharacterActivity.COFFEE,
                    isTalking = !sleeping && w.isTalking,
                    isToiletPose = !sleeping && w.isToiletPose,
                    isWashingHands = !sleeping && w.isWashingHands,
                    facingDx = w.facingDx,
                    facingDy = w.facingDy,
                    billiardSlotIndex = if (isSwimNow) sIdx else bIdx,
                    sleepAlongY = spot.alongY,
                    sleepNeedsMattress = false,
                )
            }.sortedBy { cam1.depthOf(it.x, it.y) }
        }

        val slotMap = state.slots.associateBy { it.id }
        val showAllLabels = userZoom >= 1.12f || state.searchQuery.isNotBlank() || state.favoritesOnly || state.selectedZone != OfficeZone.SEMUA
        val simCharById = simCharsByFloor.values.flatten().associateBy { it.slotId }
        val activeBubbleSlotIds = state.activeBubbles.keys

        fun renderCharOn(floorCam: IsoCamera, sc: SimCharacter) {
            val slot = slotMap[sc.slotId] ?: return
            val matches = state.matchesFilter(slot)
            val isFocused = state.selectedSlotId == slot.id || (state.searchQuery.isNotBlank() && matches) || (state.favoritesOnly && slot.isFavorite)
            val suppressLabelForBubble = sc.slotId in activeBubbleSlotIds && !sc.isSleeping
            when {
                sc.isSleeping -> {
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
                }
                sc.isSwimming -> {
                    drawSwimmingCharacter(
                        cam = floorCam,
                        slotId = slot.id,
                        x = sc.x,
                        y = sc.y,
                        z = sc.z,
                        shirtColor = Color(slot.shirtColorHex),
                        hairColor = Color(slot.hairColorHex),
                        skinColor = Color(slot.skinToneHex),
                        timeSec = timeSec,
                        headingY = OfficeFloorPlan.swimLaneHeading(sc.billiardSlotIndex, timeSec),
                        isHighlighted = isFocused,
                        label = slot.name,
                        showLabel = showAllLabels && matches && !suppressLabelForBubble,
                    )
                }
                sc.isBilliard && !sc.isWalking -> {
                    drawBilliardCharacter(
                        cam = floorCam,
                        slotId = slot.id,
                        billiardSlotIndex = sc.billiardSlotIndex,
                        x = sc.x,
                        y = sc.y,
                        z = sc.z,
                        shirtColor = Color(slot.shirtColorHex),
                        hairColor = Color(slot.hairColorHex),
                        skinColor = Color(slot.skinToneHex),
                        timeSec = timeSec,
                        isHighlighted = isFocused,
                        isDimmed = !matches,
                        label = slot.name,
                        showLabel = showAllLabels && matches && !suppressLabelForBubble,
                    )
                }
                else -> {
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
                        showLabel = showAllLabels && matches && !suppressLabelForBubble,
                        timeSec = timeSec,
                        isTalking = sc.isTalking,
                        isToiletPose = sc.isToiletPose,
                        isWashingHands = sc.isWashingHands,
                        facingDx = sc.facingDx,
                        facingDy = sc.facingDy,
                    )
                }
            }
        }

        // Layer 0: Clean perimeter plinth, rear park trees & white-curbed lawns
        val viewingFromBack = cos(yawRad.toDouble()) < 0.0
        drawParkBackgroundGrounds(cam1, timeSec, weather)

        // Yaw-aware 2-floor depth sort so orbiting 180° behind the campus stays 100% solid!
        if (viewingFromBack) {
            drawParkForeground(cam1, timeSec, weather)
            drawFloor1(cam1Eff, state.selectedZone, timeSec, weather, simCharsByFloor[1].orEmpty()) { renderCharOn(cam1Eff, it) }
            drawFloor2(cam2Eff, state.selectedZone, timeSec, simCharsByFloor[2].orEmpty()) { renderCharOn(cam2Eff, it) }
        } else {
            drawFloor2(cam2Eff, state.selectedZone, timeSec, simCharsByFloor[2].orEmpty()) { renderCharOn(cam2Eff, it) }
            drawFloor1(cam1Eff, state.selectedZone, timeSec, weather, simCharsByFloor[1].orEmpty()) { renderCharOn(cam1Eff, it) }
            drawParkForeground(cam1, timeSec, weather)
        }

        // Layer 4.5: Foreground live weather overlay (rain streaks, mist, sunlit motes)
        drawWeatherForeground(phase = phase, weather = weather, timeSec = timeSec)

        // Layer 5: Live speech bubbles locked strictly to each speaking SimCharacter's exact head crown
        val nowMs = System.currentTimeMillis()
        val placedRects = mutableListOf<android.graphics.RectF>()
        state.activeBubbles.values.sortedBy { it.shownAtMs }.forEach { bubble ->
            val bSlot = slotMap[bubble.slotId] ?: return@forEach
            val sc = simCharById[bubble.slotId] ?: return@forEach
            if (sc.isSleeping || state.isSlotSleeping(bSlot.id)) return@forEach
            val effFloor = effectiveFloorFor(bSlot)
            if (state.selectedFloor != 0 && effFloor != state.selectedFloor) return@forEach
            val floorCam = if (effFloor == 2) cam2Eff else cam1Eff
            if (floorCam.alpha < 0.35f) return@forEach

            val elapsed = (nowMs - bubble.shownAtMs).coerceAtLeast(0L)
            val progress = (elapsed.toFloat() / bubble.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
            if (progress >= 1f) return@forEach

            val headAnchor = when {
                sc.isSwimming -> {
                    val dir = if (OfficeFloorPlan.swimLaneHeading(sc.billiardSlotIndex, timeSec) >= 0f) 1f else -1f
                    floorCam.project(sc.x, sc.y + dir * 0.34f, sc.z + 0.13f + 0.12f)
                }
                sc.isBilliard && !sc.isWalking -> {
                    val isShooter = (sc.billiardSlotIndex % 2 == 0)
                    val lean = if (isShooter) 0.14f else 0f
                    val headZ = sc.z + if (isShooter) 0.84f else 0.93f
                    floorCam.project(sc.x + lean * 1.25f, sc.y, headZ + 0.12f)
                }
                sc.isToiletPose -> {
                    val sitHeadZ = sc.z + 0.93f - 0.17f * 0.78f
                    floorCam.project(sc.x, sc.y, sitHeadZ + 0.12f)
                }
                else -> {
                    val talkWave = if (sc.isTalking) sin((timeSec * 7.8f + sc.slotId * 1.3f).toDouble()).toFloat() else 0f
                    val bob = when {
                        sc.isWalking -> abs(sin(sc.walkPhase.toDouble()).toFloat()) * 0.026f
                        sc.isTalking -> abs(talkWave) * 0.012f
                        else -> sin(sc.walkPhase * 0.5).toFloat() * 0.008f
                    }
                    floorCam.project(sc.x, sc.y, sc.z + 0.93f + bob + 0.12f)
                }
            }

            val drawnRect = drawIsoSpeechBubble(
                headAnchor = headAnchor,
                isNight = floorCam.isNight,
                alpha = floorCam.alpha,
                unit = floorCam.unit,
                headline = bubble.text,
                source = bubble.tag,
                kind = bubble.kind,
                speakerName = bSlot.name,
                lifeProgress = progress,
                placedRects = placedRects,
            )
            if (drawnRect != null) placedRects += drawnRect
        }
    }
}
