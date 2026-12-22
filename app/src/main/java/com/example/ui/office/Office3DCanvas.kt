package com.example.ui.office

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import com.example.data.AccountSlot
import com.example.data.CharacterActivity
import com.example.data.OfficeZone
import com.example.data.ResolvedPhase
import com.example.data.WeatherMode
import com.example.ui.CharacterPresence
import com.example.ui.OfficeDialogueBank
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
    var vx: Float = 0f,
    var vy: Float = 0f,
    var walkBlend: Float = 0f,
    var waypointIdx: Int = 0,
    var strideCadence: Float = 6.2f,
    var toiletStageSec: Float = 0f,
    var isToiletPose: Boolean = false,
    var isWashingHands: Boolean = false,
    var isTalking: Boolean = false,
    val pathQueue: MutableList<Pair<Float, Float>> = mutableListOf(),
    var pathDestKey: String = "",
)

@Composable
fun Office3DCanvas(
    state: OfficeUiState,
    onTapSlot: (AccountSlot) -> Unit,
    onLongPressSlot: (AccountSlot) -> Unit,
    onPresenceUpdate: (Map<Int, CharacterPresence>) -> Unit = {},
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
    val usePhotoMode = abs(sin(yawRad.toDouble())) < 0.06

    // Load pixel-aligned photorealistic 3D Day & Night architectural renders once
    val dayOfficeBitmap = ImageBitmap.imageResource(id = R.drawable.img_office_3d_day)
    val nightOfficeBitmap = ImageBitmap.imageResource(id = R.drawable.img_office_3d_night)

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

    val pivotX = 11.4f
    val pivotY = 9.4f

    fun baseUnitFor(size: IntSize): Float = min(size.width / 43.0f, size.height / 24.8f)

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

    fun clampActivePan(pan: Offset, zoom: Float, size: IntSize, yaw: Float): Offset =
        if (abs(sin(yaw.toDouble())) < 0.06) {
            clampPhotoPan(pan, zoom, size, dayOfficeBitmap.width, dayOfficeBitmap.height)
        } else {
            clampPanToWorld(pan, zoom, size, yaw)
        }

    // Handle discrete camera commands from zone sidebar, floor switcher, activity buttons, zoom +/-, compass reset
    LaunchedEffect(state.cameraCommand?.seq, viewport) {
        val cmd = state.cameraCommand ?: return@LaunchedEffect
        if (viewport.width == 0 || viewport.height == 0) return@LaunchedEffect
        if (usePhotoMode) {
            when {
                cmd.zoomDelta != 0f -> {
                    val z = (userZoom + cmd.zoomDelta).coerceIn(0.95f, 3.0f)
                    targetZoom = z
                    targetPan = clampPhotoPan(userPan, z, viewport, dayOfficeBitmap.width, dayOfficeBitmap.height)
                    animatingCamera = true
                }
                cmd.reset || (cmd.centerX == 0f && cmd.centerY == 0f) -> {
                    val z = if (cmd.reset) 1.0f else cmd.zoom.coerceIn(0.95f, 3.0f)
                    targetZoom = z
                    targetPan = Offset.Zero
                    animatingCamera = true
                }
                else -> {
                    val (fu, fv, fz) = photoFocusFor(state.selectedZone)
                    val z = fz.coerceIn(1.0f, 3.0f)
                    val baseRect = computePhotoDrawRect(viewport, dayOfficeBitmap.width, dayOfficeBitmap.height, z, Offset.Zero)
                    val targetPt = baseRect.uvToScreen(fu, fv)
                    val desiredPan = Offset(viewport.width * 0.5f - targetPt.x, viewport.height * 0.5f - targetPt.y)
                    targetZoom = z
                    targetPan = clampPhotoPan(desiredPan, z, viewport, dayOfficeBitmap.width, dayOfficeBitmap.height)
                    animatingCamera = true
                }
            }
            return@LaunchedEffect
        }
        val baseUnit = baseUnitFor(viewport)
        when {
            cmd.zoomDelta != 0f -> {
                val z = (userZoom + cmd.zoomDelta).coerceIn(0.78f, 2.75f)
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
                targetZoom = cmd.zoom.coerceIn(0.78f, 2.75f)
                targetPan = Offset.Zero
                animatingCamera = true
            }
            else -> {
                val z = cmd.zoom.coerceIn(0.78f, 2.55f)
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
    val photoWalkers = remember { mutableMapOf<Int, PhotoWalkerState>() }
    val latestSlots = state.slots
    remember(latestSlots) {
        latestSlots.forEach { slot ->
            val wps = OfficeFloorPlan.waypointsFor(slot.zone)
            val existing = walkers[slot.id]
            val sleepsNow = state.isSlotSleeping(slot.id)
            val spot = OfficeFloorPlan.restRoomBedFor(slot.id)
            if (existing == null || existing.lastZone != slot.zone) {
                val startIdx = (slot.id - 1).coerceAtLeast(0) % wps.size
                val nextIdx = (startIdx + 1) % wps.size
                val (wpX, wpY) = wps[startIdx]
                val (nextX, nextY) = wps[nextIdx]
                val seedX = if (sleepsNow) spot.x else wpX
                val seedY = if (sleepsNow) spot.y else wpY
                walkers[slot.id] = WalkerState(
                    slotId = slot.id,
                    x = seedX,
                    y = seedY,
                    targetX = if (sleepsNow) spot.x else nextX,
                    targetY = if (sleepsNow) spot.y else nextY,
                    waitSec = 0.6f + (slot.id % 4) * 0.7f,
                    walkPhase = slot.id * 1.4f,
                    isWalking = false,
                    wasSleeping = sleepsNow,
                    lastZone = slot.zone,
                    waypointIdx = nextIdx,
                    strideCadence = 5.7f + (slot.id % 5) * 0.28f,
                )
            }
        }
        walkers.size
    }

    val latestState by rememberUpdatedState(state)
    val latestOnPresenceUpdate by rememberUpdatedState(onPresenceUpdate)

    fun chatSpotForSlot(slot: AccountSlot): OfficeFloorPlan.ChatSpot {
        val chatters = latestState.slots.filter {
            !latestState.isSlotSleeping(it.id) && latestState.characterActivities[it.id] == CharacterActivity.CHATTING
        }
        val idx = chatters.indexOfFirst { it.id == slot.id }.coerceAtLeast(0)
        return OfficeFloorPlan.chatPairSpotFor(idx / 2, (idx % 2) == 1)
    }

    fun effectiveFloorFor(slot: AccountSlot): Int = 1

    // Pause the 3D render loop completely while the translucent Muse AI chat overlay is on top!
    val lifecycleOwner = LocalLifecycleOwner.current
    var isLifecycleActive by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isLifecycleActive = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isLifecycleActive = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Continuous smooth animation loop (automatically sleeps on ON_PAUSE for zero chat lag!)
    // Strictly paced to targetFps (30 FPS hemat baterai / 60 FPS mulus) so skipped frames never redraw Canvas.
    LaunchedEffect(isLifecycleActive, state.targetFps) {
        if (!isLifecycleActive) {
            delay(200L)
            return@LaunchedEffect
        }
        val targetFps = if (state.targetFps >= 60) 60 else 30
        val minFrameIntervalNs = if (targetFps <= 30) 32_500_000L else 15_500_000L
        var lastNs = 0L
        var lastPresenceReportNs = 0L
        while (isLifecycleActive) {
            withFrameNanos { ns ->
                if (lastNs != 0L && (ns - lastNs) < minFrameIntervalNs) {
                    return@withFrameNanos
                }
                val dt = if (lastNs == 0L) {
                    1f / targetFps.toFloat()
                } else {
                    ((ns - lastNs) / 1_000_000_000f).coerceIn(0f, 0.06f)
                }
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
                    userPan = clampActivePan(nextPan, nextZoom, viewport, yawRad)
                    if (hypot(targetPan.x - userPan.x, targetPan.y - userPan.y) < 1f &&
                        abs(targetZoom - userZoom) < 0.005f
                    ) {
                        userZoom = targetZoom
                        userPan = clampActivePan(targetPan, targetZoom, viewport, yawRad)
                        animatingCamera = false
                    }
                } else if (viewport.width > 0 && viewport.height > 0) {
                    userPan = clampActivePan(userPan, userZoom, viewport, yawRad)
                }

                fun turnToward(w: WalkerState, dirX: Float, dirY: Float, dt: Float, rate: Float = 7.2f) {
                    val len = hypot(dirX, dirY)
                    if (len < 0.001f) return
                    val curAng = kotlin.math.atan2(w.facingDy.toDouble(), w.facingDx.toDouble())
                    val tgtAng = kotlin.math.atan2(dirY.toDouble(), dirX.toDouble())
                    var delta = tgtAng - curAng
                    while (delta > Math.PI) delta -= Math.PI * 2.0
                    while (delta < -Math.PI) delta += Math.PI * 2.0
                    val nextAng = curAng + delta * (dt * rate).coerceIn(0f, 1f)
                    w.facingDx = cos(nextAng).toFloat()
                    w.facingDy = sin(nextAng).toFloat()
                }

                // Pre-compute active floor map so nearby awake characters gently avoid overlapping
                val activeFloors = latestState.slots
                    .filter { !latestState.isSlotSleeping(it.id) }
                    .associate { it.id to effectiveFloorFor(it) }

                fun steerToward(
                    w: WalkerState,
                    tx: Float,
                    ty: Float,
                    floor: Int,
                    maxSpeed: Float,
                    arrivalDist: Float,
                    dt: Float,
                    applySeparation: Boolean = true,
                ): Boolean {
                    val dx = tx - w.x
                    val dy = ty - w.y
                    val dist = hypot(dx, dy)
                    if (dist <= arrivalDist) {
                        val damp = (1f - dt * 10f).coerceIn(0f, 1f)
                        w.vx *= damp
                        w.vy *= damp
                        if (hypot(w.vx, w.vy) < 0.02f) {
                            w.vx = 0f
                            w.vy = 0f
                        }
                        w.x = tx
                        w.y = ty
                        w.isWalking = false
                        w.walkBlend += (0f - w.walkBlend) * (dt * 7.5f).coerceIn(0f, 1f)
                        return true
                    }

                    val slowRadius = 0.52f
                    val targetSpeed = maxSpeed * (dist / slowRadius).coerceIn(0.18f, 1f)
                    var desiredVx = (dx / dist) * targetSpeed
                    var desiredVy = (dy / dist) * targetSpeed

                    // Soft separation push keeps characters neatly spaced instead of stacking
                    if (applySeparation) {
                        var sepX = 0f
                        var sepY = 0f
                        walkers.values.forEach { other ->
                            if (other.slotId != w.slotId && activeFloors[other.slotId] == floor) {
                                val ox = w.x - other.x
                                val oy = w.y - other.y
                                val od = hypot(ox, oy)
                                if (od > 0.001f && od < 0.62f) {
                                    val push = ((0.62f - od) / 0.62f) * 0.34f
                                    sepX += (ox / od) * push
                                    sepY += (oy / od) * push
                                }
                            }
                        }
                        desiredVx += sepX
                        desiredVy += sepY
                    }

                    val accel = (dt * 5.2f).coerceIn(0f, 1f)
                    w.vx += (desiredVx - w.vx) * accel
                    w.vy += (desiredVy - w.vy) * accel

                    val speed = hypot(w.vx, w.vy)
                    if (speed > maxSpeed * 1.15f) {
                        val s = (maxSpeed * 1.15f) / speed
                        w.vx *= s
                        w.vy *= s
                    }

                    val (safeX, safeY) = OfficeFloorPlan.keepInSafeWalkSpace(
                        floor,
                        w.x + w.vx * dt,
                        w.y + w.vy * dt,
                    )
                    w.x = safeX
                    w.y = safeY

                    val actualSpeed = hypot(w.vx, w.vy)
                    if (actualSpeed > 0.04f) {
                        turnToward(w, w.vx, w.vy, dt, rate = 7.8f)
                    }
                    val speedNorm = (actualSpeed / maxSpeed).coerceIn(0f, 1f)
                    w.walkBlend += (speedNorm - w.walkBlend) * (dt * 7.5f).coerceIn(0f, 1f)
                    w.walkPhase += dt * (w.strideCadence * (0.35f + speedNorm * 0.85f))
                    w.isWalking = w.walkBlend > 0.14f
                    return false
                }

                fun navigateTo(
                    w: WalkerState,
                    destX: Float,
                    destY: Float,
                    destKey: String,
                    floor: Int,
                    maxSpeed: Float,
                    arrivalDist: Float,
                    dt: Float,
                    applySeparation: Boolean = true,
                ): Boolean {
                    val lastPt = w.pathQueue.lastOrNull()
                    if (w.pathDestKey != destKey || lastPt == null || hypot(lastPt.first - destX, lastPt.second - destY) > 0.45f) {
                        w.pathQueue.clear()
                        w.pathQueue.addAll(OfficeFloorPlan.findPath(w.x, w.y, destX, destY))
                        w.pathDestKey = destKey
                    }
                    while (w.pathQueue.size > 1) {
                        val nextWp = w.pathQueue.first()
                        if (hypot(nextWp.first - w.x, nextWp.second - w.y) <= 0.34f) {
                            w.pathQueue.removeAt(0)
                        } else {
                            break
                        }
                    }
                    val activeWp = w.pathQueue.firstOrNull() ?: (destX to destY)
                    val isFinal = w.pathQueue.size <= 1
                    val stepArrival = if (isFinal) arrivalDist else 0.30f
                    val stepSpeed = if (isFinal) maxSpeed else maxSpeed * 1.12f
                    val arrivedStep = steerToward(
                        w = w,
                        tx = activeWp.first,
                        ty = activeWp.second,
                        floor = floor,
                        maxSpeed = stepSpeed,
                        arrivalDist = stepArrival,
                        dt = dt,
                        applySeparation = applySeparation,
                    )
                    if (arrivedStep && !isFinal) {
                        w.pathQueue.removeAt(0)
                        return false
                    }
                    return arrivedStep && isFinal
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
                        w.vx = 0f
                        w.vy = 0f
                        w.walkBlend = 0f
                        w.isWalking = false
                        w.isToiletPose = false
                        w.isWashingHands = false
                        w.isTalking = false
                        w.toiletStageSec = 0f
                        w.pathQueue.clear()
                        w.pathDestKey = "SLEEP"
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

                    when (activity) {
                        CharacterActivity.BILLIARD -> {
                            val bSlot = billiardWalkIdx++
                            val (bx, by) = OfficeFloorPlan.billiardSpotFor(bSlot)
                            val arrived = navigateTo(w, bx, by, "BILLIARD_$bSlot", floor = 2, maxSpeed = 1.08f, arrivalDist = 0.08f, dt = dt, applySeparation = false)
                            if (arrived) {
                                turnToward(w, if (bSlot % 2 == 0) 1f else -1f, 0f, dt, rate = 8.5f)
                            }
                            w.isTalking = hasActiveBubble
                            w.wasSleeping = false
                            return@forEachIndexed
                        }
                        CharacterActivity.COFFEE -> {
                            val (cx, cy) = OfficeFloorPlan.coffeeSpotFor(idx)
                            val arrived = navigateTo(w, cx, cy, "COFFEE_$idx", floor = 1, maxSpeed = 1.05f, arrivalDist = 0.09f, dt = dt)
                            if (arrived) {
                                turnToward(w, 0f, -1f, dt, rate = 6.5f)
                            }
                            w.isTalking = hasActiveBubble
                            w.wasSleeping = false
                            return@forEachIndexed
                        }
                        CharacterActivity.SWIMMING -> {
                            val sSlot = swimWalkIdx++
                            val (sx, sy) = OfficeFloorPlan.swimSpotFor(sSlot, timeSec)
                            w.x = sx
                            w.y = sy
                            w.vx = 0f
                            w.vy = 0f
                            w.walkBlend = 0f
                            w.isWalking = false
                            w.isTalking = false
                            w.walkPhase += dt * 4.5f
                            w.pathQueue.clear()
                            w.pathDestKey = "SWIM"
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
                            val arrived = navigateTo(
                                w, tx, ty,
                                destKey = if (washingPhase) "SINK_$tSlot" else "STALL_$tSlot",
                                floor = 1, maxSpeed = 1.12f, arrivalDist = 0.07f, dt = dt, applySeparation = false,
                            )
                            if (arrived) {
                                w.isToiletPose = !washingPhase
                                w.isWashingHands = washingPhase
                                turnToward(w, 0f, 1f, dt, rate = 8.0f)
                            } else {
                                w.isToiletPose = false
                                w.isWashingHands = false
                            }
                            w.isTalking = !w.isToiletPose && hasActiveBubble
                            w.wasSleeping = false
                            return@forEachIndexed
                        }
                        CharacterActivity.CHATTING -> {
                            val cSlot = chatWalkIdx++
                            val spot = OfficeFloorPlan.chatPairSpotFor(cSlot / 2, (cSlot % 2) == 1)
                            val arrived = navigateTo(w, spot.x, spot.y, "CHAT_$cSlot", floor = spot.floor, maxSpeed = 1.06f, arrivalDist = 0.08f, dt = dt, applySeparation = false)
                            if (arrived) {
                                w.isTalking = true
                                turnToward(w, spot.partnerX - w.x, spot.partnerY - w.y, dt, rate = 8.2f)
                            } else {
                                w.isTalking = false
                            }
                            w.wasSleeping = false
                            return@forEachIndexed
                        }
                        else -> Unit
                    }

                    val wps = OfficeFloorPlan.waypointsFor(slot.zone)
                    if (w.wasSleeping) {
                        val wakeIdx = (slot.id - 1).coerceAtLeast(0) % wps.size
                        val nextIdx = (wakeIdx + 1) % wps.size
                        val (wx, wy) = wps[wakeIdx]
                        val (nx, ny) = wps[nextIdx]
                        w.x = wx
                        w.y = wy
                        w.vx = 0f
                        w.vy = 0f
                        w.walkBlend = 0f
                        w.waypointIdx = nextIdx
                        w.targetX = nx
                        w.targetY = ny
                        w.pathQueue.clear()
                        w.pathDestKey = ""
                        w.waitSec = 0.9f
                        w.wasSleeping = false
                    }

                    w.isTalking = hasActiveBubble && !w.isWalking

                    if (w.waitSec > 0f) {
                        w.waitSec -= dt
                        w.vx *= (1f - dt * 10f).coerceIn(0f, 1f)
                        w.vy *= (1f - dt * 10f).coerceIn(0f, 1f)
                        w.walkBlend += (0f - w.walkBlend) * (dt * 7.5f).coerceIn(0f, 1f)
                        w.isWalking = false
                        // Gently glance ahead toward next waypoint while pausing
                        if (w.waitSec < 0.7f) {
                            turnToward(w, w.targetX - w.x, w.targetY - w.y, dt, rate = 3.2f)
                        }
                    } else {
                        val arrived = navigateTo(
                            w = w,
                            destX = w.targetX,
                            destY = w.targetY,
                            destKey = "ZONE_${slot.zone.id}_${w.waypointIdx}",
                            floor = slot.zone.floor,
                            maxSpeed = 0.80f,
                            arrivalDist = 0.12f,
                            dt = dt,
                            applySeparation = true,
                        )
                        if (arrived) {
                            w.waypointIdx = (w.waypointIdx + 1) % wps.size
                            val (nextX, nextY) = wps[w.waypointIdx]
                            w.targetX = nextX
                            w.targetY = nextY
                            // Natural varied pause length at each room station
                            w.waitSec = 1.6f + ((slot.id * 7 + w.waypointIdx * 3) % 5) * 0.45f
                        }
                    }
                    // If actively chatting with another nearby speaking coworker, gently turn to face them!
                    if (hasActiveBubble && !w.isWalking && !w.isToiletPose) {
                        val otherSpeaker = latestState.activeBubbles.keys
                            .filter { it != slot.id }
                            .mapNotNull { walkers[it] }
                            .minByOrNull { hypot(it.x - w.x, it.y - w.y) }
                        if (otherSpeaker != null && hypot(otherSpeaker.x - w.x, otherSpeaker.y - w.y) <= 5.2f) {
                            turnToward(w, otherSpeaker.x - w.x, otherSpeaker.y - w.y, dt, rate = 6.5f)
                        }
                    }
                }

                // Advance photorealistic 3D corridor walkers smoothly along obstacle-free aisles
                stepPhotoWalkers(
                    walkers = photoWalkers,
                    slots = latestState.slots,
                    isSlotSleeping = { latestState.isSlotSleeping(it) },
                    activities = latestState.characterActivities,
                    activeBubbleIds = latestState.activeBubbles.keys,
                    timeSec = timeSec,
                    dt = dt,
                )

                // Report live positions every ~550ms for strict proximity-based conversations
                if (ns - lastPresenceReportNs >= 550_000_000L || lastPresenceReportNs == 0L) {
                    lastPresenceReportNs = ns
                    val snapshot = mutableMapOf<Int, CharacterPresence>()
                    val inPhotoMode = abs(sin(yawRad.toDouble())) < 0.06
                    latestState.slots.forEach { slot ->
                        val act = latestState.characterActivities[slot.id] ?: CharacterActivity.WALKING
                        if (inPhotoMode) {
                            val pw = photoWalkers[slot.id] ?: return@forEach
                            snapshot[slot.id] = CharacterPresence(
                                slotId = slot.id,
                                x = pw.u * 24f,
                                y = pw.v * 18.4f,
                                zone = slot.zone,
                                activity = act,
                                isToiletPose = false,
                            )
                        } else {
                            val w = walkers[slot.id] ?: return@forEach
                            snapshot[slot.id] = CharacterPresence(
                                slotId = slot.id,
                                x = w.x,
                                y = w.y,
                                zone = OfficeDialogueBank.inferZoneFromPosition(w.x, w.y),
                                activity = act,
                                isToiletPose = w.isToiletPose,
                            )
                        }
                    }
                    latestOnPresenceUpdate(snapshot)
                }
            }
        }
    }

    val phase = state.effectivePhase
    val weather = state.weatherMode
    val bgFallback = when (phase) {
        ResolvedPhase.PAGI -> Color(0xFFEDEBE6)
        ResolvedPhase.SIANG -> Color(0xFFECEEF1)
        ResolvedPhase.SORE -> Color(0xFFEAE2D8)
        ResolvedPhase.MALAM -> StudioBgNight
    }

    fun computeCamera(size: IntSize, alpha: Float = 1f, stormFlash: Float = 0f): IsoCamera {
        val baseUnit = baseUnitFor(size)
        val unit = baseUnit * userZoom
        // Dead-center the single-floor architectural cutaway (no permanent sidebar offset!)
        val originX = size.width * 0.50f - (pivotX - pivotY) * 0.866f * unit + userPan.x
        val originY = size.height * 0.52f - (pivotX + pivotY) * 0.46f * unit + 0.55f * 0.94f * unit + userPan.y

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

    fun buildPhotoPlacements(rect: PhotoDrawRect): List<PhotoCharPlacement> {
        return state.slots.mapIndexed { idx, slot ->
            val sleeping = state.isSlotSleeping(slot.id)
            val act = state.characterActivities[slot.id] ?: CharacterActivity.WALKING
            val pw = photoWalkers[slot.id]
            val isSwimmingNow = !sleeping && act == CharacterActivity.SWIMMING
            val isSleepingNow = sleeping || act == CharacterActivity.NAPPING

            val (u, v) = when {
                isSleepingNow -> photoSleepBedFor(slot.id).pillowUv
                pw != null -> pw.u to pw.v
                else -> {
                    val zNodes = PhotoNavGraph.zoneNodes(slot.zone)
                    PhotoNavGraph.coordsOf(zNodes[idx % zNodes.size])
                }
            }
            val pt = rect.uvToScreen(u, v)
            val depthScale = 0.78f + v * 0.34f
            val charUnit = rect.height * 0.084f * depthScale

            val (isoFaceDx, isoFaceDy) = if (pw != null) {
                screenDirToIsoFacing(pw.facingScreenU, pw.facingScreenV)
            } else {
                0f to 1f
            }
            val isWalkingNow = !isSleepingNow && !isSwimmingNow && (pw?.isWalking == true)
            val hasBubble = state.activeBubbles.containsKey(slot.id)
            val isTalkingNow = !isSleepingNow && !isSwimmingNow && ((pw?.isTalking == true) || (hasBubble && !isWalkingNow))
            val headAnchor = Offset(
                x = pt.x,
                y = pt.y - charUnit * (if (isSleepingNow) 0.24f else if (isSwimmingNow) 0.42f else 1.04f),
            )
            PhotoCharPlacement(
                slot = slot,
                u = u,
                v = v,
                screenX = pt.x,
                screenY = pt.y,
                charUnit = charUnit,
                headAnchor = headAnchor,
                walkPhase = pw?.walkPhase ?: 0f,
                isWalking = isWalkingNow,
                isSleeping = isSleepingNow,
                isSwimming = isSwimmingNow,
                isTalking = isTalkingNow,
                isCoffee = !isSleepingNow && act == CharacterActivity.COFFEE,
                facingDx = isoFaceDx,
                facingDy = isoFaceDy,
                walkBlend = if (isWalkingNow) (pw?.walkBlend ?: 0f) else 0f,
            )
        }
    }

    fun findHitSlot(tapPos: Offset): AccountSlot? {
        if (viewport.width == 0 || viewport.height == 0) return null
        if (usePhotoMode) {
            val rect = computePhotoDrawRect(viewport, dayOfficeBitmap.width, dayOfficeBitmap.height, userZoom, userPan)
            val placements = buildPhotoPlacements(rect)
            var best: AccountSlot? = null
            var bestDist = (rect.height * 0.085f).coerceIn(36f, 84f)
            for (p in placements) {
                val centerY = p.screenY - p.charUnit * 0.45f
                val d = hypot(tapPos.x - p.screenX, tapPos.y - centerY)
                if (d < bestDist) {
                    bestDist = d
                    best = p.slot
                }
            }
            return best
        }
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
            .graphicsLayer { }
            .background(bgFallback)
            .onSizeChanged { viewport = it }
            .pointerInput(usePhotoMode) {
                detectTransformGestures { _, pan, zoom, _ ->
                    animatingCamera = false
                    val minZ = if (usePhotoMode) 0.95f else 0.78f
                    val maxZ = if (usePhotoMode) 3.0f else 2.75f
                    val nextZoom = (userZoom * zoom).coerceIn(minZ, maxZ)
                    userZoom = nextZoom
                    userPan = clampActivePan(userPan + pan, nextZoom, size, yawRad)
                }
            }
            .pointerInput(state.slots, state.selectedFloor, userZoom, userPan, animatedYawDeg, usePhotoMode) {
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
        val slotMap = state.slots.associateBy { it.id }
        val activeBubbleSlotIds = state.activeBubbles.keys

        if (usePhotoMode) {
            val rect = computePhotoDrawRect(viewport, dayOfficeBitmap.width, dayOfficeBitmap.height, userZoom, userPan)
            val nightBlend = nightBlendFor(state.effectiveHourFloat, phase, weather)
            val warmTint = when {
                phase == ResolvedPhase.PAGI -> ((10f - state.effectiveHourFloat) / 4.5f).coerceIn(0.18f, 0.65f)
                phase == ResolvedPhase.SORE -> ((state.effectiveHourFloat - 15.0f) / 3.5f).coerceIn(0.28f, 0.85f)
                else -> 0f
            }
            val coolTint = when {
                nightBlend > 0.6f -> 0.42f
                weather == WeatherMode.HUJAN || weather == WeatherMode.BADAI -> 0.28f
                else -> 0f
            }

            drawPhotoOfficeBackdrop(
                dayBitmap = dayOfficeBitmap,
                nightBitmap = nightOfficeBitmap,
                rect = rect,
                nightBlend = nightBlend,
                phase = phase,
                weather = weather,
                timeSec = timeSec,
                stormFlash = stormFlash,
            )

            val placements = buildPhotoPlacements(rect)
            val showAllLabels = userZoom >= 1.24f || state.searchQuery.isNotBlank() || state.favoritesOnly || state.selectedZone != OfficeZone.SEMUA
            drawPhotoCharacters(
                placements = placements,
                nightBlend = nightBlend,
                warmTint = warmTint,
                coolTint = coolTint,
                stormFlash = stormFlash,
                selectedSlotId = state.selectedSlotId,
                activeBubbleSlotIds = activeBubbleSlotIds,
                showAllLabels = showAllLabels,
                timeSec = timeSec,
                matchesFilter = { state.matchesFilter(it) },
            )

            drawPhotoRoomLabels(
                rect = rect,
                selectedZone = state.selectedZone,
                nightBlend = nightBlend,
                zoom = userZoom,
            )

            drawWeatherForeground(phase = phase, weather = weather, timeSec = timeSec)

            val nowMs = System.currentTimeMillis()
            val placedRects = mutableListOf<android.graphics.RectF>()
            val placementById = placements.associateBy { it.slot.id }
            state.activeBubbles.values.sortedBy { it.shownAtMs }.forEach { bubble ->
                val bSlot = slotMap[bubble.slotId] ?: return@forEach
                val p = placementById[bubble.slotId] ?: return@forEach
                if (p.isSleeping || state.isSlotSleeping(bSlot.id)) return@forEach
                val elapsed = (nowMs - bubble.shownAtMs).coerceAtLeast(0L)
                val progress = (elapsed.toFloat() / bubble.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
                if (progress >= 1f) return@forEach

                val drawnRect = drawIsoSpeechBubble(
                    headAnchor = p.headAnchor,
                    isNight = nightBlend >= 0.48f,
                    alpha = 1f,
                    unit = p.charUnit * 0.85f,
                    headline = bubble.text,
                    source = bubble.tag,
                    kind = bubble.kind,
                    speakerName = bSlot.name,
                    lifeProgress = progress,
                    placedRects = placedRects,
                )
                if (drawnRect != null) placedRects += drawnRect
            }
            return@Canvas
        }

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
                    walkBlend = w.walkBlend,
                    billiardSlotIndex = if (isSwimNow) sIdx else bIdx,
                    sleepAlongY = spot.alongY,
                    sleepNeedsMattress = false,
                )
            }.sortedBy { cam1.depthOf(it.x, it.y) }
        }

        val showAllLabels = userZoom >= 1.12f || state.searchQuery.isNotBlank() || state.favoritesOnly || state.selectedZone != OfficeZone.SEMUA
        val simCharById = simCharsByFloor.values.flatten().associateBy { it.slotId }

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
                        isCoffee = sc.isCoffee,
                        facingDx = sc.facingDx,
                        facingDy = sc.facingDy,
                        walkBlend = sc.walkBlend,
                    )
                }
            }
        }

        // Layer 0: Clean architectural tiled concrete plaza, reflection pool & slate planter trough
        drawParkBackgroundGrounds(cam1, timeSec, weather)
        drawFloor1(cam1, state.selectedZone, timeSec, weather, simCharsByFloor[1].orEmpty()) { renderCharOn(cam1, it) }
        drawParkForeground(cam1, timeSec, weather)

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
                    val fLen = hypot(sc.facingDx, sc.facingDy)
                    val fwdX = if (fLen > 0.001f) sc.facingDx / fLen else 0f
                    val fwdY = if (fLen > 0.001f) sc.facingDy / fLen else 1f
                    val wb = if (sc.isToiletPose || sc.isWashingHands) 0f else sc.walkBlend.coerceIn(0f, 1f)
                    val strideWave = sin(sc.walkPhase.toDouble()).toFloat()
                    val idleBreath = sin((timeSec * 2.1f + sc.slotId * 0.9f).toDouble()).toFloat()
                    val talkWave = if (sc.isTalking) sin((timeSec * 7.8f + sc.slotId * 1.3f).toDouble()).toFloat() else 0f
                    val bob = when {
                        wb > 0.02f -> abs(strideWave) * 0.028f * wb + idleBreath * 0.004f * (1f - wb)
                        sc.isTalking -> abs(talkWave) * 0.012f
                        else -> idleBreath * 0.007f
                    }
                    val forwardLean = 0.042f * wb * 1.35f
                    val lateralSway = strideWave * 0.014f * wb
                    floorCam.project(
                        sc.x + fwdX * forwardLean - fwdY * lateralSway,
                        sc.y + fwdY * forwardLean + fwdX * lateralSway,
                        sc.z + 0.93f + bob + 0.12f,
                    )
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
