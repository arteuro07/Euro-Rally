package com.eurorally.burkina.engine

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.Fill
import com.eurorally.burkina.data.BodySilhouette
import com.eurorally.burkina.data.CarPaint
import com.eurorally.burkina.data.CarSpec
import kotlin.math.*

data class DustParticle(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var life: Float,
    var maxLife: Float,
    var size: Float,
    var color: Long
)

private data class Vec3(val x: Float, val y: Float, val z: Float)

private data class Projected(val sx: Float, val sy: Float, val depth: Float)

private data class Face3D(
    val p0: Vec3,
    val p1: Vec3,
    val p2: Vec3,
    val p3: Vec3,
    val color: Color,
    val avgDepth: Float,
    val outline: Color? = null
)

object Renderer3D {

    private class Camera(
        val x: Float,
        val y: Float,
        val z: Float,
        val yaw: Float,
        val pitch: Float,
        val fovPx: Float,
        val cx: Float,
        val cy: Float
    ) {
        private val cosY = cos(yaw)
        private val sinY = sin(yaw)
        private val cosP = cos(pitch)
        private val sinP = sin(pitch)

        fun toCam(wx: Float, wy: Float, wz: Float): Vec3 {
            val dx = wx - x
            val dy = wy - y
            val dz = wz - z
            // Rotate by -yaw around Y so forward is -Z
            val rx = dx * cosY - dz * sinY
            val rz = dx * sinY + dz * cosY
            // Rotate by -pitch around X
            val py = dy * cosP - rz * sinP
            val pz = dy * sinP + rz * cosP
            return Vec3(rx, py, -pz) // depth > 0 is in front of camera
        }

        fun project(wx: Float, wy: Float, wz: Float, near: Float = 0.45f): Projected? {
            val c = toCam(wx, wy, wz)
            if (c.z < near) return null
            val scale = fovPx / c.z
            return Projected(cx + c.x * scale, cy - c.y * scale, c.z)
        }

        fun projectClipped(c: Vec3, near: Float = 0.45f): Projected? {
            if (c.z < near) return null
            val scale = fovPx / c.z
            return Projected(cx + c.x * scale, cy - c.y * scale, c.z)
        }
    }

    private fun parseHexColor(hex: String, fallback: Long = 0xFFD9A83FL): Color {
        return runCatching {
            val clean = hex.trim().removePrefix("#")
            val parsed = when (clean.length) {
                6 -> 0xFF000000L or clean.toLong(16)
                8 -> clean.toLong(16)
                else -> fallback
            }
            Color(parsed)
        }.getOrElse { Color(fallback) }
    }

    private fun shadeColor(base: Color, factor: Float): Color {
        val f = factor.coerceIn(0.25f, 1.38f)
        return Color(
            red = (base.red * f).coerceIn(0f, 1f),
            green = (base.green * f).coerceIn(0f, 1f),
            blue = (base.blue * f).coerceIn(0f, 1f),
            alpha = base.alpha
        )
    }

    private fun DrawScope.drawQuad(
        a: Projected,
        b: Projected,
        c: Projected,
        d: Projected,
        color: Color,
        outline: Color? = null
    ) {
        val path = Path().apply {
            moveTo(a.sx, a.sy)
            lineTo(b.sx, b.sy)
            lineTo(c.sx, c.sy)
            lineTo(d.sx, d.sy)
            close()
        }
        drawPath(path, color = color, style = Fill)
        if (outline != null) {
            drawPath(path, color = outline, style = Stroke(width = 1f))
        }
    }

    private fun DrawScope.drawWorldQuad(
        cam: Camera,
        p0: Vec3,
        p1: Vec3,
        p2: Vec3,
        p3: Vec3,
        color: Color,
        near: Float = 0.45f
    ) {
        val c0 = cam.toCam(p0.x, p0.y, p0.z)
        val c1 = cam.toCam(p1.x, p1.y, p1.z)
        val c2 = cam.toCam(p2.x, p2.y, p2.z)
        val c3 = cam.toCam(p3.x, p3.y, p3.z)
        if (c0.z < near && c1.z < near && c2.z < near && c3.z < near) return
        // Clip edge against near plane if partially behind camera
        val clipped = clipPolyNear(listOf(c0, c1, c2, c3), near)
        if (clipped.size < 3) return
        val path = Path()
        var first = true
        for (v in clipped) {
            val scale = cam.fovPx / v.z
            val sx = cam.cx + v.x * scale
            val sy = cam.cy - v.y * scale
            if (first) {
                path.moveTo(sx, sy)
                first = false
            } else {
                path.lineTo(sx, sy)
            }
        }
        path.close()
        drawPath(path, color = color, style = Fill)
    }

    private fun clipPolyNear(pts: List<Vec3>, near: Float): List<Vec3> {
        val out = ArrayList<Vec3>(pts.size + 1)
        for (i in pts.indices) {
            val a = pts[i]
            val b = pts[(i + 1) % pts.size]
            val aIn = a.z >= near
            val bIn = b.z >= near
            if (aIn) out.add(a)
            if (aIn != bIn) {
                val t = (near - a.z) / (b.z - a.z)
                out.add(
                    Vec3(
                        a.x + (b.x - a.x) * t,
                        a.y + (b.y - a.y) * t,
                        near
                    )
                )
            }
        }
        return out
    }

    // Builds local 3D oriented faces for a sculpted vehicle
    private fun collectBoxFaces(
        out: MutableList<Face3D>,
        cam: Camera,
        cx: Float, cy: Float, cz: Float,
        carYaw: Float, carPitch: Float, carRoll: Float,
        lx: Float, ly: Float, lz: Float,
        hx: Float, hy: Float, hz: Float,
        baseColor: Color,
        finish: String = "metal",
        outlineColor: Color? = null
    ) {
        val cornersLocal = arrayOf(
            Vec3(lx - hx, ly - hy, lz - hz),
            Vec3(lx + hx, ly - hy, lz - hz),
            Vec3(lx + hx, ly + hy, lz - hz),
            Vec3(lx - hx, ly + hy, lz - hz),
            Vec3(lx - hx, ly - hy, lz + hz),
            Vec3(lx + hx, ly - hy, lz + hz),
            Vec3(lx + hx, ly + hy, lz + hz),
            Vec3(lx - hx, ly + hy, lz + hz)
        )
        val cY = cos(carYaw); val sY = sin(carYaw)
        val cR = cos(carRoll); val sR = sin(carRoll)
        val cP = cos(carPitch); val sP = sin(carPitch)

        val camPts = Array(8) { i ->
            val p = cornersLocal[i]
            // roll around Z
            val rx = p.x * cR - p.y * sR
            val ry = p.x * sR + p.y * cR
            // pitch around X
            val py = ry * cP - p.z * sP
            val pz = ry * sP + p.z * cP
            // yaw around Y
            val wx = cx + (rx * cY + pz * sY)
            val wy = cy + py
            val wz = cz + (-rx * sY + pz * cY)
            cam.toCam(wx, wy, wz)
        }

        val shine = when (finish) {
            "matte" -> 0.86f
            "vivid" -> 1.12f
            else -> 1.0f
        }

        val defs = arrayOf(
            Triple(intArrayOf(3, 2, 6, 7), 1.18f * shine, 0), // top
            Triple(intArrayOf(0, 1, 2, 3), 0.94f * shine, 1), // front (-Z)
            Triple(intArrayOf(5, 4, 7, 6), 0.78f * shine, 2), // rear (+Z)
            Triple(intArrayOf(4, 0, 3, 7), 0.88f * shine, 3), // left (-X)
            Triple(intArrayOf(1, 5, 6, 2), 1.02f * shine, 4)  // right (+X)
        )

        for ((idx, factor, _) in defs) {
            val a = camPts[idx[0]]
            val b = camPts[idx[1]]
            val c = camPts[idx[2]]
            val d = camPts[idx[3]]
            if (a.z < 0.4f && b.z < 0.4f && c.z < 0.4f && d.z < 0.4f) continue
            val avg = (a.z + b.z + c.z + d.z) * 0.25f
            out.add(Face3D(a, b, c, d, shadeColor(baseColor, factor), avg, outlineColor))
        }
    }

    private fun DrawScope.drawCar3D(
        cam: Camera,
        spec: CarSpec,
        paint: CarPaint,
        wx: Float,
        wy: Float,
        wz: Float,
        yaw: Float,
        pitch: Float = 0f,
        roll: Float = 0f,
        nitroActive: Boolean = false,
        flamePulse: Float = 0f
    ) {
        val bodyColor = parseHexColor(paint.color, 0xFFD9A83FL)
        val glassColor = parseHexColor(paint.tint, 0xFF263744L)
        val rimColor = parseHexColor(paint.rimColor, 0xFFB8BDC4L)
        val finish = paint.finish
        val darkTrim = Color(0xFF15181E)
        val tireColor = Color(0xFF0E1014)
        val headlightColor = Color(0xFFFFF4C2)
        val tailLightColor = Color(0xFFFF3B2F)

        // Contact ground shadow
        drawWorldQuad(
            cam,
            Vec3(wx - 1.35f, 0.05f, wz - 2.35f),
            Vec3(wx + 1.35f, 0.05f, wz - 2.35f),
            Vec3(wx + 1.35f, 0.05f, wz + 2.35f),
            Vec3(wx - 1.35f, 0.05f, wz + 2.35f),
            Color(0x66000000)
        )

        val faces = ArrayList<Face3D>(64)

        val d = when (spec.silhouette) {
            BodySilhouette.HYPERCAR -> floatArrayOf(1.16f, 0.27f, 2.28f, 0.24f, 0.92f, 0.08f)
            BodySilhouette.SUPERCAR -> floatArrayOf(1.12f, 0.28f, 2.22f, 0.26f, 0.90f, 0.12f)
            BodySilhouette.RALLY -> floatArrayOf(1.12f, 0.34f, 2.15f, 0.38f, 1.00f, 0.10f)
            BodySilhouette.MUSCLE -> floatArrayOf(1.10f, 0.34f, 2.28f, 0.33f, 0.92f, 0.22f)
            BodySilhouette.GT -> floatArrayOf(1.08f, 0.30f, 2.26f, 0.30f, 0.85f, 0.25f)
            BodySilhouette.TRACK -> floatArrayOf(1.14f, 0.30f, 2.18f, 0.32f, 0.94f, 0.14f)
            BodySilhouette.CLASSIC -> floatArrayOf(1.04f, 0.32f, 2.10f, 0.33f, 0.86f, 0.16f)
            BodySilhouette.SPORT -> floatArrayOf(1.09f, 0.31f, 2.14f, 0.33f, 0.92f, 0.12f)
        }
        val bodyW = d[0]
        val bodyH = d[1]
        val bodyLen = d[2]
        val cabH = d[3]
        val cabLen = d[4]
        val cabZ = d[5]

        // Wheels (4 corners)
        for (sx in floatArrayOf(-bodyW + 0.06f, bodyW - 0.06f)) {
            for (sz in floatArrayOf(-1.32f, 1.32f)) {
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, sx, 0.38f, sz, 0.18f, 0.38f, 0.38f, tireColor, "matte")
                val hubOut = if (sx < 0) sx - 0.06f else sx + 0.06f
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, hubOut, 0.38f, sz, 0.14f, 0.22f, 0.22f, rimColor, "metal")
            }
        }

        // Lower chassis body
        collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0f, 0.62f + bodyH * 0.4f, 0f, bodyW, bodyH, bodyLen, bodyColor, finish, Color(0x28000000))

        // Front splitter / bumper
        collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0f, 0.40f, -bodyLen + 0.04f, bodyW * 0.98f, 0.10f, 0.16f, darkTrim, "matte")

        // Rear diffuser
        collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0f, 0.40f, bodyLen - 0.04f, bodyW * 0.96f, 0.11f, 0.14f, darkTrim, "matte")

        // Cabin greenhouse (glass + roof cap)
        val cabY = 0.62f + bodyH * 1.4f + cabH * 0.72f
        collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0f, cabY, cabZ, bodyW * 0.74f, cabH, cabLen, glassColor, "vivid")
        collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0f, cabY + cabH + 0.04f, cabZ + 0.04f, bodyW * 0.72f, 0.06f, cabLen * 0.88f, bodyColor, finish)

        // Racing center stripe
        collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0f, 0.62f + bodyH * 1.42f, -bodyLen * 0.35f, 0.12f, 0.03f, bodyLen * 0.62f, Color(0xFFE8B94E), "vivid")

        // Headlights (-Z)
        for (lx in floatArrayOf(-bodyW * 0.66f, bodyW * 0.66f)) {
            collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, lx, 0.72f, -bodyLen - 0.02f, 0.24f, 0.09f, 0.05f, headlightColor, "vivid")
        }
        // Taillights (+Z)
        for (lx in floatArrayOf(-bodyW * 0.66f, bodyW * 0.66f)) {
            collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, lx, 0.78f, bodyLen + 0.02f, 0.26f, 0.09f, 0.05f, tailLightColor, "vivid")
        }

        // Rear GT wing / spoiler
        if (spec.hasBigWing) {
            val wingY = cabY + cabH * 0.4f
            collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, -0.58f, wingY - 0.18f, bodyLen - 0.22f, 0.06f, 0.20f, 0.10f, darkTrim, "matte")
            collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0.58f, wingY - 0.18f, bodyLen - 0.22f, 0.06f, 0.20f, 0.10f, darkTrim, "matte")
            collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0f, wingY, bodyLen - 0.18f, bodyW * 0.94f, 0.05f, 0.22f, darkTrim, "vivid")
        }

        // Rally roof light bar
        if (spec.hasRoofRack) {
            val roofY = cabY + cabH + 0.14f
            collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0f, roofY, cabZ - 0.15f, 0.65f, 0.06f, 0.20f, darkTrim, "matte")
            for (lx in floatArrayOf(-0.42f, 0f, 0.42f)) {
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, lx, roofY + 0.04f, cabZ - 0.28f, 0.10f, 0.08f, 0.06f, headlightColor, "vivid")
            }
        }

        // Sort back to front
        faces.sortByDescending { it.avgDepth }
        for (f in faces) {
            val poly = clipPolyNear(listOf(f.p0, f.p1, f.p2, f.p3), 0.4f)
            if (poly.size < 3) continue
            val path = Path()
            for (i in poly.indices) {
                val scale = cam.fovPx / poly[i].z
                val sx = cam.cx + poly[i].x * scale
                val sy = cam.cy - poly[i].y * scale
                if (i == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
            }
            path.close()
            drawPath(path, f.color, style = Fill)
            if (f.outline != null) {
                drawPath(path, f.outline, style = Stroke(width = 0.8f))
            }
        }

        // Nitro exhaust flames when active
        if (nitroActive) {
            val backFx = sin(yaw)
            val backFz = cos(yaw)
            val rx = cos(yaw)
            val rz = -sin(yaw)
            val flameLen = 1.2f + flamePulse * 0.65f
            for (side in floatArrayOf(-0.52f, 0.52f)) {
                val ex = wx + backFx * (bodyLen + 0.1f) + rx * side
                val ez = wz + backFz * (bodyLen + 0.1f) + rz * side
                val baseP = cam.project(ex, 0.52f, ez)
                val tipP = cam.project(ex + backFx * flameLen, 0.50f, ez + backFz * flameLen)
                if (baseP != null && tipP != null) {
                    val rOuter = (cam.fovPx * 0.24f / baseP.depth).coerceIn(4f, 34f)
                    val rInner = rOuter * 0.55f
                    drawCircle(Color(0xAA00E5FF), rOuter, Offset(baseP.sx, baseP.sy))
                    drawLine(Color(0xCC00E5FF), Offset(baseP.sx, baseP.sy), Offset(tipP.sx, tipP.sy), strokeWidth = rOuter * 1.1f)
                    drawCircle(Color(0xEEFFA33A), rInner, Offset((baseP.sx + tipP.sx) * 0.5f, (baseP.sy + tipP.sy) * 0.5f))
                }
            }
        }
    }

    /** Renders the interactive 3D showroom garage turntable. */
    fun drawGarageShowroom(
        scope: DrawScope,
        spec: CarSpec,
        paint: CarPaint,
        azimuth: Float,
        turntableRotation: Float
    ) = with(scope) {
        val w = size.width
        val h = size.height
        val cx = w * 0.54f
        val cy = h * 0.50f

        // Moody warehouse backdrop
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF223042), Color(0xFF101722), Color(0xFF070A10)),
                center = Offset(cx, cy * 0.85f),
                radius = max(w, h) * 0.78f
            )
        )

        // Overhead studio light beams
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0x28FFD89E), Color.Transparent),
                startY = 0f,
                endY = h * 0.55f
            ),
            topLeft = Offset(cx - w * 0.28f, 0f),
            size = Size(w * 0.56f, h * 0.55f)
        )

        val camDist = 7.6f
        val camY = 2.65f
        val camX = sin(azimuth) * camDist
        val camZ = cos(azimuth) * camDist
        val cam = Camera(
            x = camX,
            y = camY,
            z = camZ,
            yaw = -azimuth,
            pitch = -0.25f,
            fovPx = min(w, h) * 1.08f,
            cx = cx,
            cy = cy + h * 0.03f
        )

        // Subtle perspective garage floor grid
        val gridColor = Color(0x285A6D7E)
        for (i in -8..8 step 2) {
            val a = cam.project(i.toFloat(), 0f, -8f)
            val b = cam.project(i.toFloat(), 0f, 8f)
            if (a != null && b != null) drawLine(gridColor, Offset(a.sx, a.sy), Offset(b.sx, b.sy), strokeWidth = 1f)
            val c = cam.project(-8f, 0f, i.toFloat())
            val d = cam.project(8f, 0f, i.toFloat())
            if (c != null && d != null) drawLine(gridColor, Offset(c.sx, c.sy), Offset(d.sx, d.sy), strokeWidth = 1f)
        }

        // Warehouse pillars in background
        val pillarColor = Color(0x451E2A36)
        for (px in floatArrayOf(-7.5f, 7.5f)) {
            for (pz in floatArrayOf(-6.5f, -2.5f)) {
                val pBot = cam.project(px, 0f, pz)
                val pTop = cam.project(px, 6.5f, pz)
                if (pBot != null && pTop != null) {
                    val pw = (cam.fovPx * 0.35f / pBot.depth).coerceIn(4f, 40f)
                    drawLine(pillarColor, Offset(pBot.sx, pBot.sy), Offset(pTop.sx, pTop.sy), strokeWidth = pw)
                }
            }
        }

        // Circular turntable pedestal with gold glow ring
        val ringSteps = 44
        val outerR = 3.25f
        val innerR = 3.05f
        val basePath = Path()
        val ringPath = Path()
        var started = false
        for (i in 0..ringSteps) {
            val a = i.toFloat() / ringSteps * PI.toFloat() * 2f
            val pOuter = cam.project(cos(a) * outerR, 0.02f, sin(a) * outerR) ?: continue
            val pInner = cam.project(cos(a) * innerR, 0.14f, sin(a) * innerR) ?: continue
            if (!started) {
                basePath.moveTo(pOuter.sx, pOuter.sy)
                ringPath.moveTo(pInner.sx, pInner.sy)
                started = true
            } else {
                basePath.lineTo(pOuter.sx, pOuter.sy)
                ringPath.lineTo(pInner.sx, pInner.sy)
            }
        }
        if (started) {
            basePath.close()
            ringPath.close()
            drawPath(basePath, Color(0xFF1F262E), style = Fill)
            drawPath(ringPath, Color(0xFF2B323A), style = Fill)
            drawPath(ringPath, Color(0xCCE8B94E), style = Stroke(width = 3.5f))
            drawPath(ringPath, Color(0x44E8B94E), style = Stroke(width = 10f))
        }

        // Draw vehicle centered on turntable
        drawCar3D(
            cam = cam,
            spec = spec,
            paint = paint,
            wx = 0f,
            wy = 0.14f,
            wz = 0f,
            yaw = turntableRotation,
            pitch = 0f,
            roll = 0f
        )
    }

    /** Renders the live 3D perspective race world. */
    fun drawRaceScene(
        scope: DrawScope,
        track: TrackData,
        playerSpec: CarSpec,
        playerPaint: CarPaint,
        physics: VehiclePhysics,
        rivals: List<RivalVehicle>,
        rivalSpecs: Map<String, CarSpec>,
        particles: List<DustParticle>,
        cameraModeIndex: Int,
        highQuality: Boolean,
        elapsed: Float
    ) = with(scope) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.44f

        val cfg = track.config
        val skyTop = Color(cfg.skyTop)
        val skyHorizon = Color(cfg.skyHorizon)
        val groundColor = Color(cfg.groundColor)

        // Camera setup (EXT, CAPOT, DYN)
        val camYaw = physics.yaw + if (cameraModeIndex == 2) physics.visualRoll * 0.4f else 0f
        val fx = -sin(camYaw)
        val fz = -cos(camYaw)
        val (distBack, camHeight, camPitch) = when (cameraModeIndex) {
            1 -> Triple(-0.35f, 1.55f, -0.04f) // CAPOT
            2 -> Triple(if (physics.nitroActive) 10.6f else 9.0f, 3.3f, -0.17f) // DYN
            else -> Triple(8.4f, 3.65f, -0.22f) // EXT
        }
        val camX = physics.x - fx * distBack
        val camZ = physics.z - fz * distBack
        val fov = min(w, h) * (if (cameraModeIndex == 2 && physics.nitroActive) 0.92f else 1.05f)
        val cam = Camera(camX, camHeight, camZ, camYaw, camPitch, fov, cx, cy)

        // Sky gradient
        val horizonY = (cy - sin(camPitch) * fov * 0.48f).coerceIn(h * 0.25f, h * 0.62f)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(skyTop, skyHorizon),
                startY = 0f,
                endY = horizonY + 18f
            ),
            size = Size(w, horizonY + 24f)
        )

        // Golden Sahel sun halo
        val sunScreenX = cx + ((sin(camYaw + 0.65f)) * w * 0.55f)
        val sunScreenY = horizonY * 0.58f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xEEFFF1B8), Color(0x66FFB74D), Color.Transparent),
                center = Offset(sunScreenX, sunScreenY),
                radius = min(w, h) * 0.22f
            ),
            radius = min(w, h) * 0.22f,
            center = Offset(sunScreenX, sunScreenY)
        )
        drawCircle(Color(0xFFFFF8D6), min(w, h) * 0.048f, Offset(sunScreenX, sunScreenY))

        // Ground plane below horizon
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(skyHorizon.copy(alpha = 0.85f), groundColor, shadeColor(groundColor, 0.72f)),
                startY = horizonY - 4f,
                endY = h
            ),
            topLeft = Offset(0f, horizonY - 4f),
            size = Size(w, h - horizonY + 8f)
        )

        // Draw track segments (sorted or filtered within draw distance)
        val drawDist = if (highQuality) 145f else 105f
        val drawDistSq = drawDist * drawDist
        val roadCol = Color(cfg.roadColor)
        val edgeCol = Color(cfg.edgeColor)
        val dashCol = if (cfg.isAsphalt) Color(0xFFE7E5D8) else Color(0xFFD8B17A)
        val curbRed = Color(0xFFC84B3D)
        val curbWhite = Color(0xFFE8E5D8)

        val n = track.pointCount
        val stride = if (highQuality) 1 else 2

        data class SegDraw(val i: Int, val depth: Float)
        val visibleSegs = ArrayList<SegDraw>(n)
        for (i in 0 until n step stride) {
            val s = track.samples[i]
            val dx = s.x - camX
            val dz = s.z - camZ
            val d2 = dx * dx + dz * dz
            if (d2 > drawDistSq) continue
            val depth = cam.toCam(s.x, 0f, s.z).z
            if (depth > -6f) {
                visibleSegs.add(SegDraw(i, depth))
            }
        }
        visibleSegs.sortByDescending { it.depth }

        for (seg in visibleSegs) {
            val a = track.samples[seg.i]
            val b = track.samples[(seg.i + stride) % n]
            val fogAlpha = (1f - (seg.depth / drawDist).coerceIn(0f, 1f) * 0.55f)

            // Shoulder ribbon (width 16)
            drawWorldQuad(
                cam,
                Vec3(a.x + a.sx * 8f, 0.01f, a.z + a.sz * 8f),
                Vec3(a.x - a.sx * 8f, 0.01f, a.z - a.sz * 8f),
                Vec3(b.x - b.sx * 8f, 0.01f, b.z - b.sz * 8f),
                Vec3(b.x + b.sx * 8f, 0.01f, b.z + b.sz * 8f),
                edgeCol.copy(alpha = fogAlpha)
            )

            // Main road ribbon (width 12)
            drawWorldQuad(
                cam,
                Vec3(a.x + a.sx * 6f, 0.03f, a.z + a.sz * 6f),
                Vec3(a.x - a.sx * 6f, 0.03f, a.z - a.sz * 6f),
                Vec3(b.x - b.sx * 6f, 0.03f, b.z - b.sz * 6f),
                Vec3(b.x + b.sx * 6f, 0.03f, b.z + b.sz * 6f),
                roadCol.copy(alpha = fogAlpha)
            )

            // Dashed center line
            if ((seg.i / 2) % 2 == 0) {
                drawWorldQuad(
                    cam,
                    Vec3(a.x + a.sx * 0.16f, 0.05f, a.z + a.sz * 0.16f),
                    Vec3(a.x - a.sx * 0.16f, 0.05f, a.z - a.sz * 0.16f),
                    Vec3(b.x - b.sx * 0.16f, 0.05f, b.z - b.sz * 0.16f),
                    Vec3(b.x + b.sx * 0.16f, 0.05f, b.z + b.sz * 0.16f),
                    dashCol.copy(alpha = fogAlpha)
                )
            }

            // Red/white curbs on asphalt circuits
            if (cfg.isAsphalt) {
                val cCol = if ((seg.i / 3) % 2 == 0) curbRed else curbWhite
                for (side in floatArrayOf(-1f, 1f)) {
                    val inner = 6.0f * side
                    val outer = 6.55f * side
                    drawWorldQuad(
                        cam,
                        Vec3(a.x + a.sx * inner, 0.06f, a.z + a.sz * inner),
                        Vec3(a.x + a.sx * outer, 0.06f, a.z + a.sz * outer),
                        Vec3(b.x + b.sx * outer, 0.06f, b.z + b.sz * outer),
                        Vec3(b.x + b.sx * inner, 0.06f, b.z + b.sz * inner),
                        cCol.copy(alpha = fogAlpha)
                    )
                }
            }
        }

        // Collect all drawable 3D world objects for painter's sort (props, arch, rivals, player, particles)
        data class DrawItem(val depth: Float, val draw: DrawScope.() -> Unit)
        val drawables = ArrayList<DrawItem>(120)

        // Start / finish checkered arch
        val fp = track.finishPos
        val archDepth = cam.toCam(fp.x, 3f, fp.z).z
        if (archDepth in 1.2f..drawDist) {
            drawables.add(DrawItem(archDepth) {
                val leftFoot = Vec3(fp.x - fp.sx * 7.2f, 0f, fp.z - fp.sz * 7.2f)
                val rightFoot = Vec3(fp.x + fp.sx * 7.2f, 0f, fp.z + fp.sz * 7.2f)
                val lf = cam.project(leftFoot.x, 0f, leftFoot.z)
                val lt = cam.project(leftFoot.x, 6.2f, leftFoot.z)
                val rf = cam.project(rightFoot.x, 0f, rightFoot.z)
                val rt = cam.project(rightFoot.x, 6.2f, rightFoot.z)
                if (lf != null && lt != null && rf != null && rt != null) {
                    val pillarW = (cam.fovPx * 0.45f / archDepth).coerceIn(3f, 22f)
                    drawLine(Color(0xFF252A30), Offset(lf.sx, lf.sy), Offset(lt.sx, lt.sy), strokeWidth = pillarW)
                    drawLine(Color(0xFF252A30), Offset(rf.sx, rf.sy), Offset(rt.sx, rt.sy), strokeWidth = pillarW)
                    drawLine(Color(0xFFE3B343), Offset(lt.sx, lt.sy), Offset(rt.sx, rt.sy), strokeWidth = pillarW * 1.45f)
                    // Checkered banner row
                    val checks = 10
                    for (ci in 0 until checks) {
                        val t0 = ci.toFloat() / checks
                        val t1 = (ci + 1f) / checks
                        val x0 = lt.sx + (rt.sx - lt.sx) * t0
                        val y0 = lt.sy + (rt.sy - lt.sy) * t0
                        val x1 = lt.sx + (rt.sx - lt.sx) * t1
                        val y1 = lt.sy + (rt.sy - lt.sy) * t1
                        drawLine(
                            if (ci % 2 == 0) Color(0xFFF2F2ED) else Color(0xFF17191B),
                            Offset(x0, y0 + pillarW * 0.5f),
                            Offset(x1, y1 + pillarW * 0.5f),
                            strokeWidth = pillarW * 0.7f
                        )
                    }
                }
            })
        }

        // Scenery props
        for (prop in track.props) {
            val maxD = if (prop.kind == PropKind.RIDGE) 290f else drawDist
            val dx = prop.x - camX
            val dz = prop.z - camZ
            if (dx * dx + dz * dz > maxD * maxD) continue
            val depth = cam.toCam(prop.x, 0f, prop.z).z
            if (depth < 1.2f) continue
            drawables.add(DrawItem(depth) {
                val base = cam.project(prop.x, 0f, prop.z) ?: return@DrawItem
                val top = cam.project(prop.x, prop.height, prop.z) ?: return@DrawItem
                val s = cam.fovPx / depth
                val pxH = (base.sy - top.sy).coerceAtLeast(2f)
                val pxW = (prop.width * s).coerceAtLeast(2f)

                when (prop.kind) {
                    PropKind.BAOBAB -> {
                        // Fat tapered trunk + wide flat crown
                        val trunkW = (pxW * 0.30f).coerceAtLeast(2f)
                        drawLine(Color(prop.color), Offset(base.sx, base.sy), Offset(top.sx, top.sy + pxH * 0.25f), strokeWidth = trunkW)
                        drawOval(Color(prop.secondaryColor), Offset(top.sx - pxW * 0.62f, top.sy - pxH * 0.10f), Size(pxW * 1.24f, pxH * 0.44f))
                        drawOval(shadeColor(Color(prop.secondaryColor), 1.15f), Offset(top.sx - pxW * 0.45f, top.sy - pxH * 0.16f), Size(pxW * 0.90f, pxH * 0.28f))
                    }
                    PropKind.ACACIA -> {
                        drawLine(Color(prop.color), Offset(base.sx, base.sy), Offset(top.sx, top.sy + pxH * 0.22f), strokeWidth = (pxW * 0.10f).coerceAtLeast(1.5f))
                        drawOval(Color(prop.secondaryColor), Offset(top.sx - pxW * 0.7f, top.sy), Size(pxW * 1.4f, pxH * 0.28f))
                    }
                    PropKind.ROCK -> {
                        val p = Path().apply {
                            moveTo(base.sx - pxW * 0.55f, base.sy)
                            lineTo(base.sx - pxW * 0.22f, top.sy)
                            lineTo(base.sx + pxW * 0.3f, top.sy + pxH * 0.2f)
                            lineTo(base.sx + pxW * 0.58f, base.sy)
                            close()
                        }
                        drawPath(p, Color(prop.color))
                    }
                    PropKind.HUT -> {
                        val wallH = pxH * 0.65f
                        drawRect(Color(prop.color), Offset(base.sx - pxW * 0.4f, base.sy - wallH), Size(pxW * 0.8f, wallH))
                        val roof = Path().apply {
                            moveTo(base.sx - pxW * 0.56f, base.sy - wallH)
                            lineTo(base.sx, top.sy)
                            lineTo(base.sx + pxW * 0.56f, base.sy - wallH)
                            close()
                        }
                        drawPath(roof, Color(prop.secondaryColor))
                    }
                    PropKind.BUILDING -> {
                        drawRect(Color(prop.color), Offset(base.sx - pxW * 0.5f, top.sy), Size(pxW, pxH))
                        drawRect(shadeColor(Color(prop.color), 0.72f), Offset(base.sx - pxW * 0.52f, top.sy), Size(pxW * 1.04f, pxH * 0.08f))
                        // Windows
                        val rows = 2
                        val cols = 3
                        val winW = pxW * 0.16f
                        val winH = pxH * 0.16f
                        for (r in 0 until rows) {
                            for (c in 0 until cols) {
                                val wx0 = base.sx - pxW * 0.36f + c * pxW * 0.28f
                                val wy0 = top.sy + pxH * 0.22f + r * pxH * 0.30f
                                drawRect(Color(prop.secondaryColor), Offset(wx0, wy0), Size(winW, winH))
                            }
                        }
                    }
                    PropKind.SPONSOR -> {
                        val postW = (pxW * 0.045f).coerceAtLeast(1.5f)
                        drawLine(Color(0xFF303238), Offset(base.sx - pxW * 0.38f, base.sy), Offset(base.sx - pxW * 0.38f, top.sy), strokeWidth = postW)
                        drawLine(Color(0xFF303238), Offset(base.sx + pxW * 0.38f, base.sy), Offset(base.sx + pxW * 0.38f, top.sy), strokeWidth = postW)
                        val bH = pxH * 0.52f
                        drawRect(Color(0xFF101820), Offset(base.sx - pxW * 0.5f, top.sy), Size(pxW, bH))
                        drawRect(Color(prop.color), Offset(base.sx - pxW * 0.5f, top.sy), Size(pxW * 0.08f, bH))
                        drawRect(Color(0xFFE8BD59), Offset(base.sx - pxW * 0.34f, top.sy + bH * 0.62f), Size(pxW * 0.62f, bH * 0.12f))
                    }
                    PropKind.FLAG -> {
                        drawLine(Color(0xFF1E2228), Offset(base.sx, base.sy), Offset(top.sx, top.sy), strokeWidth = (s * 0.12f).coerceAtLeast(1.2f))
                        val wave = sin(elapsed * 5f + prop.x) * 2.5f
                        val fp2 = Path().apply {
                            moveTo(top.sx, top.sy)
                            lineTo(top.sx + pxW * 1.1f, top.sy + pxH * 0.08f + wave)
                            lineTo(top.sx + pxW * 1.0f, top.sy + pxH * 0.25f + wave * 0.5f)
                            lineTo(top.sx, top.sy + pxH * 0.24f)
                            close()
                        }
                        drawPath(fp2, Color(prop.color))
                    }
                    PropKind.PODIUM -> {
                        drawRect(Color(0xFFE3B343), Offset(base.sx - pxW * 0.17f, base.sy - pxH * 0.7f), Size(pxW * 0.34f, pxH * 0.7f))
                        drawRect(Color(0xFFE9DFC9), Offset(base.sx - pxW * 0.5f, base.sy - pxH * 0.48f), Size(pxW * 0.32f, pxH * 0.48f))
                        drawRect(Color(0xFFB77A42), Offset(base.sx + pxW * 0.18f, base.sy - pxH * 0.38f), Size(pxW * 0.32f, pxH * 0.38f))
                    }
                    PropKind.GRANDSTAND -> {
                        for (r in 0..3) {
                            val sy = base.sy - pxH * (0.22f + r * 0.18f)
                            drawRect(Color(if (r % 2 == 0) prop.color else prop.secondaryColor), Offset(base.sx - pxW * 0.5f, sy), Size(pxW, pxH * 0.16f))
                        }
                    }
                    PropKind.RIDGE -> {
                        val p = Path().apply {
                            moveTo(base.sx - pxW * 0.7f, base.sy)
                            lineTo(base.sx - pxW * 0.15f, top.sy)
                            lineTo(base.sx + pxW * 0.22f, top.sy + pxH * 0.18f)
                            lineTo(base.sx + pxW * 0.7f, base.sy)
                            close()
                        }
                        drawPath(p, Color(prop.color).copy(alpha = 0.78f))
                    }
                }
            })
        }

        // Rival cars
        for (rival in rivals) {
            val d = cam.toCam(rival.x, 0.8f, rival.z).z
            if (d in 0.8f..drawDist) {
                val rSpec = rivalSpecs[rival.carId] ?: playerSpec
                val rPaint = CarPaint(
                    color = "#%06X".format(rival.color and 0xFFFFFFL),
                    finish = "metal",
                    rimColor = "#C9CFD6",
                    tint = "#1F2E3B"
                )
                drawables.add(DrawItem(d) {
                    drawCar3D(cam, rSpec, rPaint, rival.x, 0f, rival.z, rival.yaw)
                })
            }
        }

        // Player car (hide body in CAPOT hood camera mode)
        if (cameraModeIndex != 1) {
            val pd = cam.toCam(physics.x, 0.8f, physics.z).z
            drawables.add(DrawItem(pd) {
                drawCar3D(
                    cam = cam,
                    spec = playerSpec,
                    paint = playerPaint,
                    wx = physics.x,
                    wy = 0f,
                    wz = physics.z,
                    yaw = physics.yaw,
                    pitch = physics.visualPitch,
                    roll = physics.visualRoll,
                    nitroActive = physics.nitroActive,
                    flamePulse = abs(sin(elapsed * 26f))
                )
            })
        }

        // Dust & spark particles
        for (pt in particles) {
            val d = cam.toCam(pt.x, pt.y, pt.z).z
            if (d in 0.5f..drawDist) {
                drawables.add(DrawItem(d) {
                    val p = cam.project(pt.x, pt.y, pt.z) ?: return@DrawItem
                    val alpha = (pt.life / pt.maxLife).coerceIn(0f, 1f) * 0.75f
                    val r = (cam.fovPx * pt.size / d).coerceIn(2f, 26f)
                    drawCircle(Color(pt.color).copy(alpha = alpha), r, Offset(p.sx, p.sy))
                })
            }
        }

        drawables.sortByDescending { it.depth }
        for (item in drawables) {
            item.draw(this)
        }
    }
}
