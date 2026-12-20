package com.example.ui.office

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.example.data.WeatherMode
import kotlin.math.sin

/**
 * Grounded real-world architectural campus terrain:
 * - Expansive continuous isometric grass meadow plane so the building sits solidly on Earth at all angles & zooms
 * - Paved perimeter sidewalk apron, asphalt access street with lane markings & zebra crosswalk to the lobby steps
 * - Solid dark-granite foundation plinth anchored flush into the soil (no floating drop-shadow gap!)
 * - Grounded park trees, manicured hedges, and warm dusk/night street bollards
 */
private data class TreePlacement(
    val x: Float,
    val y: Float,
    val z: Float,
    val scale: Float,
    val variant: Int,
)

private sealed interface FgProp {
    val depthKeyX: Float
    val depthKeyY: Float
}

private data class FgTree(
    val x: Float,
    val y: Float,
    val z: Float,
    val scale: Float,
    val variant: Int,
) : FgProp {
    override val depthKeyX: Float get() = x
    override val depthKeyY: Float get() = y
}

private data class FgBillboard(val x: Float, val y: Float) : FgProp {
    override val depthKeyX: Float get() = x
    override val depthKeyY: Float get() = y + 2.6f
}

private data class FgStreetLamp(
    val x: Float,
    val y: Float,
    val armDirX: Float,
) : FgProp {
    override val depthKeyX: Float get() = x
    override val depthKeyY: Float get() = y
}

fun DrawScope.drawParkBackgroundGrounds(
    cam: IsoCamera,
    timeSec: Float,
    weather: WeatherMode,
) {
    val isRain = weather == WeatherMode.HUJAN || weather == WeatherMode.BADAI
    val bw = OfficeFloorPlan.BASE_W
    val bd = OfficeFloorPlan.BASE_D
    val groundZ = -0.22f

    val wx0 = OfficeFloorPlan.WORLD_X_MIN
    val wx1 = OfficeFloorPlan.WORLD_X_MAX
    val wy0 = OfficeFloorPlan.WORLD_Y_MIN
    val wy1 = OfficeFloorPlan.WORLD_Y_MAX

    // 1. Finite manicured grass diorama island ending cleanly right past the road edge (NO endless void!)
    val meadowBase = (if (isRain) Color(0xFF3E6837) else Color(0xFF538E45)).applyMood(cam)
    val meadowStripe = (if (isRain) Color(0xFF385E31) else Color(0xFF4B843E)).applyMood(cam)
    drawIsoBeveledSlab(
        cam = cam,
        x = wx0,
        y = wy0,
        z = groundZ - 0.56f,
        dx = wx1 - wx0,
        dy = wy1 - wy0,
        dz = 0.56f,
        topColor = meadowBase,
        leftColor = Color(0xFF6B5340),
        rightColor = Color(0xFF503D2E),
        drawOverhangAo = false,
    )

    // Subtle mowed lawn strips strictly within the finite campus ground
    var si = 0
    var sy0 = wy0 + 0.6f
    while (sy0 < wy1 - 0.8f) {
        val sy1 = (sy0 + 1.9f).coerceAtMost(wy1 - 0.3f)
        if (si % 2 == 0) {
            drawIsoQuad(
                cam.project(wx0 + 0.08f, sy0, groundZ + 0.002f),
                cam.project(wx1 - 0.08f, sy0, groundZ + 0.002f),
                cam.project(wx1 - 0.08f, sy1, groundZ + 0.002f),
                cam.project(wx0 + 0.08f, sy1, groundZ + 0.002f),
                fill = meadowStripe,
            )
        }
        sy0 += 2.1f
        si++
    }

    // 2. Paved entrance avenue & asphalt access street running strictly to the ends of the diorama!
    val asphaltCol = (if (isRain) Color(0xFF2B3442) else Color(0xFF374151)).applyMood(cam)
    val curbCol = (if (isRain) Color(0xFF94A3B8) else Color(0xFFCBD5E1)).applyMood(cam)
    val roadX0 = bw + 3.2f
    val roadX1 = bw + 6.8f
    drawIsoQuad(
        cam.project(roadX0 - 0.18f, wy0 + 0.02f, groundZ + 0.005f),
        cam.project(roadX1 + 0.18f, wy0 + 0.02f, groundZ + 0.005f),
        cam.project(roadX1 + 0.18f, wy1 - 0.02f, groundZ + 0.005f),
        cam.project(roadX0 - 0.18f, wy1 - 0.02f, groundZ + 0.005f),
        fill = curbCol,
    )
    drawIsoQuad(
        cam.project(roadX0, wy0 + 0.06f, groundZ + 0.008f),
        cam.project(roadX1, wy0 + 0.06f, groundZ + 0.008f),
        cam.project(roadX1, wy1 - 0.06f, groundZ + 0.008f),
        cam.project(roadX0, wy1 - 0.06f, groundZ + 0.008f),
        fill = asphaltCol,
    )
    // Dashed center lane markings strictly along the finite road length
    val laneCol = Color(0xFFFDE047).copy(alpha = 0.78f * cam.alpha).applyMood(cam)
    var ly0 = wy0 + 0.8f
    while (ly0 < wy1 - 1.2f) {
        val ly1 = (ly0 + 1.25f).coerceAtMost(wy1 - 0.5f)
        val cx = (roadX0 + roadX1) * 0.5f
        drawIsoQuad(
            cam.project(cx - 0.07f, ly0, groundZ + 0.011f),
            cam.project(cx + 0.07f, ly0, groundZ + 0.011f),
            cam.project(cx + 0.07f, ly1, groundZ + 0.011f),
            cam.project(cx - 0.07f, ly1, groundZ + 0.011f),
            fill = laneCol,
        )
        ly0 += 2.6f
    }

    // Crisp zebra pedestrian crossing & tiled arrival plaza directly connecting road -> Lobby stairs!
    val walkCol = (if (isRain) Color(0xFFB8C2CE) else Color(0xFFE7E5DF)).applyMood(cam)
    drawIsoQuad(
        cam.project(bw + 0.6f, 11.4f, groundZ + 0.010f),
        cam.project(roadX0, 11.4f, groundZ + 0.010f),
        cam.project(roadX0, 15.6f, groundZ + 0.010f),
        cam.project(bw + 0.6f, 15.6f, groundZ + 0.010f),
        fill = walkCol,
    )
    val zebraCol = Color.White.copy(alpha = 0.86f * cam.alpha).applyMood(cam)
    for (zi in 0..4) {
        val zy0 = 11.8f + zi * 0.72f
        drawIsoQuad(
            cam.project(roadX0 + 0.45f, zy0, groundZ + 0.012f),
            cam.project(roadX1 - 0.45f, zy0, groundZ + 0.012f),
            cam.project(roadX1 - 0.45f, zy0 + 0.36f, groundZ + 0.012f),
            cam.project(roadX0 + 0.45f, zy0 + 0.36f, groundZ + 0.012f),
            fill = zebraCol,
        )
    }

    // 3. Flush ground-contact ambient occlusion seam where building plinth meets Earth (NO floating gap!)
    drawIsoQuad(
        cam.project(-1.05f, -1.05f, groundZ + 0.008f),
        cam.project(bw + 1.25f, -1.05f, groundZ + 0.008f),
        cam.project(bw + 1.25f, bd + 1.25f, groundZ + 0.008f),
        cam.project(-1.05f, bd + 1.25f, groundZ + 0.008f),
        fill = Color(0xFF0B1220).copy(alpha = (if (cam.isNight) 0.45f else 0.22f) * cam.alpha),
    )

    // 4. Solid concrete/granite architectural campus foundation plinth sitting firmly ON z = groundZ!
    drawIsoBeveledSlab(
        cam = cam,
        x = -0.95f, y = -0.95f, z = groundZ,
        dx = bw + 1.90f, dy = bd + 1.90f, dz = 0.24f,
        topColor = if (isRain) Color(0xFFD6DCE4) else Color(0xFFF3F2EE),
        leftColor = Color(0xFFC9C7BE),
        rightColor = Color(0xFFAEACA2),
        drawOverhangAo = false,
    )

    val lawnTop = if (isRain) Color(0xFF3E6F2D) else Color(0xFF4D8A38)
    val lawnLeft = Color(0xFF3B6E2B)
    val lawnRight = Color(0xFF2F5B22)

    // 4.5. Realistic wind-swaying meadow grass tufts, clover patches & wildflowers within finite diorama
    drawRealisticGrassPatch(
        cam = cam,
        xMin = wx0 + 0.35f, xMax = wx1 - 0.35f,
        yMin = wy0 + 0.35f, yMax = wy1 - 0.35f,
        z = groundZ,
        tuftCount = 135,
        timeSec = timeSec,
        isRain = isRain,
        bladeHeightScale = 1.15f,
        includeFlowers = true,
        seedOffset = 101,
        skipRegion = { gx, gy ->
            (gx in -1.15f..(bw + 1.15f) && gy in -1.15f..(bd + 1.15f)) ||
                (gx in (roadX0 - 0.35f)..(roadX1 + 0.35f)) ||
                (gx in (bw + 0.5f)..roadX0 && gy in 11.2f..15.8f)
        },
    )

    // 5. Elevated garden planter borders framing rear, north, and south edges of campus slab
    drawIsoBox(cam, -0.88f, -0.88f, 0.02f, 0.88f, bd + 1.76f, 0.06f, lawnTop, lawnLeft, lawnRight)
    drawIsoBox(cam, 0.0f, bd, 0.02f, bw + 0.88f, 0.88f, 0.06f, lawnTop, lawnLeft, lawnRight)
    drawIsoBox(cam, 0.0f, -0.88f, 0.02f, bw + 0.88f, 0.88f, 0.06f, lawnTop, lawnLeft, lawnRight)

    // Realistic trimmed grass blades & flowers inside elevated planter borders
    drawRealisticGrassPatch(cam, -0.82f, -0.06f, -0.75f, bd + 0.75f, 0.08f, tuftCount = 52, timeSec = timeSec, isRain = isRain, bladeHeightScale = 0.82f, seedOffset = 307)
    drawRealisticGrassPatch(cam, 0.1f, bw + 0.75f, bd + 0.06f, bd + 0.82f, 0.08f, tuftCount = 42, timeSec = timeSec, isRain = isRain, bladeHeightScale = 0.82f, seedOffset = 509)
    drawRealisticGrassPatch(cam, 0.1f, bw + 0.75f, -0.82f, -0.06f, 0.08f, tuftCount = 42, timeSec = timeSec, isRain = isRain, bladeHeightScale = 0.82f, seedOffset = 701)

    // 6. Towering realistic multi-species park grove trees rooted firmly on the meadow terrain (depth-sorted!)
    val bgTrees = buildList {
        // Rear woodland grove tightly framing the 2-story campus inside the finite ground
        add(TreePlacement(-3.4f, 1.8f, groundZ + 0.01f, 2.00f, 0))
        add(TreePlacement(-4.2f, 7.6f, groundZ + 0.01f, 2.35f, 1))
        add(TreePlacement(-3.6f, 13.4f, groundZ + 0.01f, 2.22f, 2))
        add(TreePlacement(-4.2f, 19.4f, groundZ + 0.01f, 2.42f, 3))
        add(TreePlacement(-3.5f, 24.4f, groundZ + 0.01f, 2.05f, 0))

        // North & South outer park avenue giants inside finite bounds
        listOf(
            3.2f to 2.00f,
            9.8f to 2.30f,
            16.8f to 2.15f,
            22.4f to 2.36f,
        ).forEachIndexed { idx, (tx, sc) ->
            add(TreePlacement(tx, -2.5f, groundZ + 0.01f, sc, (idx + 1) % 4))
            add(TreePlacement(tx + 0.4f, bd + 2.5f, groundZ + 0.01f, sc * 0.96f, (idx + 2) % 4))
        }

        // Elevated planter border ornamental & shade trees around rear, north, and south edges
        listOf(2.4f, 7.6f, 13.0f, 18.6f, 23.6f).forEachIndexed { i, ty ->
            add(TreePlacement(-0.48f, ty, 0.09f, 1.12f + (i % 2) * 0.22f, i % 4))
        }
        listOf(3.0f, 8.8f, 14.8f, 20.2f).forEachIndexed { i, tx ->
            add(TreePlacement(tx, -0.46f, 0.09f, 1.08f + (i % 2) * 0.20f, (i + 2) % 4))
        }
    }

    bgTrees.sortedBy { cam.depthOf(it.x, it.y) }.forEach { t ->
        drawRealisticTree(cam, t.x, t.y, t.z, scale = t.scale, variant = t.variant, timeSec = timeSec)
    }

    // Neat perimeter hedges along the raised campus apron planter beds
    drawRealisticHedgeRow(cam, -0.76f, 0.25f, 0.08f, 0.62f, bd - 0.50f, 0.30f)
    drawRealisticHedgeRow(cam, 0.35f, -0.74f, 0.08f, bw - 0.70f, 0.58f, 0.30f)
    drawRealisticHedgeRow(cam, 0.35f, bd + 0.16f, 0.08f, bw - 0.70f, 0.58f, 0.30f)
}

fun DrawScope.drawParkForeground(
    cam: IsoCamera,
    timeSec: Float,
    weather: WeatherMode,
) {
    val isRain = weather == WeatherMode.HUJAN || weather == WeatherMode.BADAI
    val bw = OfficeFloorPlan.BASE_W
    val bd = OfficeFloorPlan.BASE_D
    val groundZ = -0.22f

    val lawnTop = if (isRain) Color(0xFF3E6F2D) else Color(0xFF4F8E39)
    val lawnLeft = Color(0xFF3B6E2B)
    val lawnRight = Color(0xFF2F5B22)

    // Front split emerald lawn beds framing the wide Lobby entrance stairs (Y = 11.6 .. 15.2)
    drawIsoBox(cam, bw, 0.0f, 0.02f, 0.88f, 11.45f, 0.06f, lawnTop, lawnLeft, lawnRight)
    drawIsoBox(cam, bw, 15.35f, 0.02f, 0.88f, bd - 15.35f, 0.06f, lawnTop, lawnLeft, lawnRight)
    drawRealisticGrassPatch(cam, bw + 0.06f, bw + 0.82f, 0.15f, 11.25f, 0.08f, tuftCount = 28, timeSec = timeSec, isRain = isRain, bladeHeightScale = 0.80f, seedOffset = 911)
    drawRealisticGrassPatch(cam, bw + 0.06f, bw + 0.82f, 15.55f, bd - 0.15f, 0.08f, tuftCount = 26, timeSec = timeSec, isRain = isRain, bladeHeightScale = 0.80f, seedOffset = 1093)

    // Grand crisp white 6-step front entrance staircase anchored from concrete plaza to Floor 1 slab
    drawIsoStaircase(
        cam = cam,
        x = bw - 0.02f,
        y = 11.65f,
        zBottom = 0.02f,
        zTop = OfficeFloorPlan.SLAB_H,
        width = 3.45f,
        length = 0.92f,
        steps = 6,
        alongX = true,
        reverse = true,
    )

    // Low neatly trimmed hedges along front-left and front-right planter beds
    drawRealisticHedgeRow(cam, bw + 0.14f, 15.55f, 0.08f, 0.58f, bd - 15.85f, 0.26f)
    drawRealisticHedgeRow(cam, bw + 0.14f, 0.30f, 0.08f, 0.58f, 10.95f, 0.26f)

    // Front courtyard trees + Tall mature boulevard trees + Animated Billboard ("Museng Clone / By Griez"), depth-sorted!
    val fgProps = buildList<FgProp> {
        // Front apron planter trees framing the grand Lobby stairs without blocking view inside rooms
        listOf(2.0f, 6.2f, 10.0f, 17.2f, 22.8f).forEachIndexed { idx, ty ->
            add(FgTree(bw + 0.48f, ty, 0.09f, 1.04f + (idx % 2) * 0.18f, idx % 4))
        }
        // South apron planter trees
        listOf(3.4f, 9.6f, 16.0f, 20.6f).forEachIndexed { idx, tx ->
            add(FgTree(tx, bd + 0.48f, 0.09f, 1.10f + (idx % 2) * 0.18f, (idx + 1) % 4))
        }
        // Mature towering boulevard trees neatly along the far curb edge (ending with the road!)
        add(FgTree(bw + 7.95f, 2.6f, groundZ + 0.01f, 1.98f, 0))
        add(FgTree(bw + 8.05f, 9.4f, groundZ + 0.01f, 2.18f, 2))
        add(FgTree(bw + 7.90f, 15.2f, groundZ + 0.01f, 1.88f, 1))
        add(FgTree(bw + 8.05f, 26.2f, groundZ + 0.01f, 2.22f, 3))

        // Animated Roadside LED Billboard ("Museng Clone / By Griez")
        add(FgBillboard(bw + 6.95f, 18.8f))

        // Realistic cobra-head streetlamps along both curbs of the campus avenue
        listOf(-2.4f, 3.8f, 10.2f, 17.2f, 24.4f).forEach { ly ->
            add(FgStreetLamp(bw + 2.86f, ly, armDirX = 1f))
        }
        listOf(-0.4f, 6.2f, 13.5f, 22.0f, 27.6f).forEach { ly ->
            add(FgStreetLamp(bw + 7.14f, ly, armDirX = -1f))
        }
    }

    fgProps.sortedBy { cam.depthOf(it.depthKeyX, it.depthKeyY) }.forEach { prop ->
        when (prop) {
            is FgTree -> drawRealisticTree(
                cam = cam,
                x = prop.x,
                y = prop.y,
                z = prop.z,
                scale = prop.scale,
                variant = prop.variant,
                timeSec = timeSec,
            )
            is FgBillboard -> drawAnimatedRoadBillboard(
                cam = cam,
                x = prop.x,
                y = prop.y,
                groundZ = groundZ,
                timeSec = timeSec,
                isRain = isRain,
            )
            is FgStreetLamp -> drawRealisticStreetLamp(
                cam = cam,
                x = prop.x,
                y = prop.y,
                groundZ = groundZ,
                armDirX = prop.armDirX,
                timeSec = timeSec,
                isRain = isRain,
            )
        }
    }

    val bollards = listOf(
        bw + 0.88f to 11.45f,
        bw + 0.88f to 15.35f,
        bw + 2.65f to 11.55f,
        bw + 2.65f to 15.25f,
    )
    bollards.forEach { (lx, ly) ->
        val bZ = if (lx > bw + 1.5f) groundZ + 0.01f else 0.06f
        val b = cam.project(lx, ly, bZ)
        val t = cam.project(lx, ly, bZ + 0.42f)
        drawLine(Color(0xFF334155).applyMood(cam), b, t, strokeWidth = (cam.unit * 0.07f).coerceAtLeast(1.8f))
        if (cam.isNight || isRain) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFEF08A).copy(alpha = 0.85f * cam.alpha), Color(0xFFF59E0B).copy(alpha = 0.25f * cam.alpha), Color.Transparent),
                    center = t, radius = (cam.unit * 0.72f).coerceAtLeast(11f),
                ),
                radius = (cam.unit * 0.72f).coerceAtLeast(11f), center = t,
            )
            drawCircle(Color(0xFFFFFBEB).copy(alpha = cam.alpha), radius = (cam.unit * 0.06f).coerceAtLeast(1.9f), center = t)
        } else {
            drawCircle(Color(0xFFE2E8F0).applyMood(cam), radius = (cam.unit * 0.052f).coerceAtLeast(1.5f), center = t)
        }
    }

    if (sin(timeSec * 0.1f) > 99f) Unit
}
