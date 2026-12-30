package com.eurorally.burkina.engine

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.eurorally.burkina.data.BodySilhouette
import com.eurorally.burkina.data.CarPaint
import com.eurorally.burkina.data.CarSpec
import com.eurorally.burkina.data.GameCatalog
import com.eurorally.burkina.data.SpoilerStyle
import com.eurorally.burkina.data.WrapStyle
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
            val rx = dx * cosY - dz * sinY
            val rz = dx * sinY + dz * cosY
            val py = dy * cosP - rz * sinP
            val pz = dy * sinP + rz * cosP
            return Vec3(rx, py, -pz)
        }

        fun project(wx: Float, wy: Float, wz: Float, near: Float = 0.45f): Projected? {
            val c = toCam(wx, wy, wz)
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
            val rx = p.x * cR - p.y * sR
            val ry = p.x * sR + p.y * cR
            val py = ry * cP - p.z * sP
            val pz = ry * sP + p.z * cP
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
            Triple(intArrayOf(3, 2, 6, 7), 1.18f * shine, 0),
            Triple(intArrayOf(0, 1, 2, 3), 0.94f * shine, 1),
            Triple(intArrayOf(5, 4, 7, 6), 0.78f * shine, 2),
            Triple(intArrayOf(4, 0, 3, 7), 0.88f * shine, 3),
            Triple(intArrayOf(1, 5, 6, 2), 1.02f * shine, 4)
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
        val spoiler = GameCatalog.resolveSpoiler(spec.id, paint)
        val wrap = GameCatalog.resolveWrap(paint)
        val finish = paint.finish
        val darkTrim = Color(0xFF15181E)
        val tireColor = Color(0xFF0E1014)
        val headlightColor = Color(0xFFFFF4C2)
        val tailLightColor = Color(0xFFFF3B2F)

        // Dynamic ground contact shadow (shrinks & fades smoothly when airborne)
        val airScale = (1f - wy * 0.08f).coerceIn(0.45f, 1f)
        val shadowAlpha = (0.42f - wy * 0.055f).coerceIn(0.12f, 0.42f)
        val sw = 1.35f * airScale
        val sl = 2.35f * airScale
        drawWorldQuad(
            cam,
            Vec3(wx - sw, 0.05f, wz - sl),
            Vec3(wx + sw, 0.05f, wz - sl),
            Vec3(wx + sw, 0.05f, wz + sl),
            Vec3(wx - sw, 0.05f, wz + sl),
            Color.Black.copy(alpha = shadowAlpha)
        )

        val faces = ArrayList<Face3D>(84)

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

        // Wheels
        for (sx in floatArrayOf(-bodyW + 0.06f, bodyW - 0.06f)) {
            for (sz in floatArrayOf(-1.32f, 1.32f)) {
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, sx, 0.38f, sz, 0.18f, 0.38f, 0.38f, tireColor, "matte")
                val hubOut = if (sx < 0) sx - 0.06f else sx + 0.06f
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, hubOut, 0.38f, sz, 0.14f, 0.22f, 0.22f, rimColor, "metal")
            }
        }

        // Main chassis
        val hoodY = 0.62f + bodyH * 1.42f
        collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0f, 0.62f + bodyH * 0.4f, 0f, bodyW, bodyH, bodyLen, bodyColor, finish, Color(0x28000000))
        collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0f, 0.40f, -bodyLen + 0.04f, bodyW * 0.98f, 0.10f, 0.16f, darkTrim, "matte")
        collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0f, 0.40f, bodyLen - 0.04f, bodyW * 0.96f, 0.11f, 0.14f, darkTrim, "matte")

        // Cabin greenhouse + roof
        val cabY = 0.62f + bodyH * 1.4f + cabH * 0.72f
        val roofY = cabY + cabH + 0.04f
        collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0f, cabY, cabZ, bodyW * 0.74f, cabH, cabLen, glassColor, "vivid")
        collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0f, roofY, cabZ + 0.04f, bodyW * 0.72f, 0.06f, cabLen * 0.88f, bodyColor, finish)

        // Livery / Wrap graphics
        when (wrap) {
            WrapStyle.CLEAN -> { /* solid paint */ }
            WrapStyle.STRIPES -> {
                val stripeCol = Color(0xFFE8B94E)
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, -0.18f, hoodY, -bodyLen * 0.35f, 0.09f, 0.025f, bodyLen * 0.62f, stripeCol, "vivid")
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0.18f, hoodY, -bodyLen * 0.35f, 0.09f, 0.025f, bodyLen * 0.62f, stripeCol, "vivid")
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, -0.18f, roofY + 0.045f, cabZ + 0.04f, 0.08f, 0.02f, cabLen * 0.86f, stripeCol, "vivid")
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0.18f, roofY + 0.045f, cabZ + 0.04f, 0.08f, 0.02f, cabLen * 0.86f, stripeCol, "vivid")
            }
            WrapStyle.SAHEL -> {
                val g = Color(0xFF168348)
                val y = Color(0xFFEDC341)
                val r = Color(0xFFD43B32)
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, -0.26f, hoodY, -bodyLen * 0.35f, 0.10f, 0.026f, bodyLen * 0.62f, g, "vivid")
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0f, hoodY, -bodyLen * 0.35f, 0.10f, 0.026f, bodyLen * 0.62f, y, "vivid")
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0.26f, hoodY, -bodyLen * 0.35f, 0.10f, 0.026f, bodyLen * 0.62f, r, "vivid")
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, -0.24f, roofY + 0.045f, cabZ + 0.04f, 0.10f, 0.02f, cabLen * 0.86f, g, "vivid")
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0f, roofY + 0.045f, cabZ + 0.04f, 0.10f, 0.02f, cabLen * 0.86f, y, "vivid")
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0.24f, roofY + 0.045f, cabZ + 0.04f, 0.10f, 0.02f, cabLen * 0.86f, r, "vivid")
            }
            WrapStyle.FLAMES -> {
                val flameA = Color(0xFFFF6A00)
                val flameB = Color(0xFFFFD036)
                for (side in floatArrayOf(-1f, 1f)) {
                    val sx = side * (bodyW + 0.01f)
                    collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, sx, 0.76f, -bodyLen * 0.32f, 0.025f, 0.16f, 0.68f, flameA, "vivid")
                    collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, sx, 0.72f, 0.12f, 0.025f, 0.11f, 0.55f, flameB, "vivid")
                }
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0f, hoodY, -bodyLen * 0.45f, 0.42f, 0.025f, 0.55f, flameA, "vivid")
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0f, hoodY + 0.01f, -bodyLen * 0.55f, 0.22f, 0.025f, 0.35f, flameB, "vivid")
            }
            WrapStyle.RACE_NUM -> {
                val plate = Color(0xFFF3F4F6)
                val numAccent = Color(0xFFE33D32)
                for (side in floatArrayOf(-1f, 1f)) {
                    collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, side * (bodyW + 0.015f), 0.76f, 0.05f, 0.025f, 0.22f, 0.44f, plate, "vivid")
                    collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, side * (bodyW + 0.025f), 0.76f, 0.05f, 0.02f, 0.13f, 0.10f, numAccent, "vivid")
                }
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0f, roofY + 0.048f, cabZ + 0.04f, 0.38f, 0.02f, 0.42f, plate, "vivid")
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0f, roofY + 0.06f, cabZ + 0.04f, 0.16f, 0.015f, 0.22f, numAccent, "vivid")
            }
        }

        // Lights
        for (lx in floatArrayOf(-bodyW * 0.66f, bodyW * 0.66f)) {
            collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, lx, 0.72f, -bodyLen - 0.02f, 0.24f, 0.09f, 0.05f, headlightColor, "vivid")
            collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, lx, 0.78f, bodyLen + 0.02f, 0.26f, 0.09f, 0.05f, tailLightColor, "vivid")
        }

        // Distinct Spoiler / Wing geometry
        when (spoiler) {
            SpoilerStyle.NONE -> { /* sleek decklid */ }
            SpoilerStyle.SPORT -> {
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0f, hoodY + 0.10f, bodyLen - 0.14f, bodyW * 0.86f, 0.05f, 0.16f, darkTrim, "vivid")
            }
            SpoilerStyle.GT -> {
                val wingY = cabY + cabH * 0.44f
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, -0.58f, wingY - 0.19f, bodyLen - 0.22f, 0.055f, 0.21f, 0.10f, darkTrim, "matte")
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0.58f, wingY - 0.19f, bodyLen - 0.22f, 0.055f, 0.21f, 0.10f, darkTrim, "matte")
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0f, wingY, bodyLen - 0.18f, bodyW * 0.98f, 0.05f, 0.23f, darkTrim, "vivid")
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, -bodyW * 0.98f, wingY, bodyLen - 0.18f, 0.03f, 0.14f, 0.26f, bodyColor, "vivid")
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, bodyW * 0.98f, wingY, bodyLen - 0.18f, 0.03f, 0.14f, 0.26f, bodyColor, "vivid")
            }
            SpoilerStyle.RALLY -> {
                val wingY = cabY + cabH * 0.62f
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, -bodyW * 0.72f, wingY - 0.24f, bodyLen - 0.18f, 0.06f, 0.28f, 0.24f, bodyColor, finish)
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, bodyW * 0.72f, wingY - 0.24f, bodyLen - 0.18f, 0.06f, 0.28f, 0.24f, bodyColor, finish)
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0f, wingY, bodyLen - 0.18f, bodyW * 0.76f, 0.07f, 0.26f, bodyColor, finish)
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0f, wingY - 0.16f, bodyLen - 0.18f, bodyW * 0.72f, 0.04f, 0.18f, darkTrim, "matte")
            }
        }

        // Rally roof light bar
        if (spec.hasRoofRack) {
            val rackY = roofY + 0.11f
            collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, 0f, rackY, cabZ - 0.15f, 0.65f, 0.06f, 0.20f, darkTrim, "matte")
            for (lx in floatArrayOf(-0.42f, 0f, 0.42f)) {
                collectBoxFaces(faces, cam, wx, wy, wz, yaw, pitch, roll, lx, rackY + 0.04f, cabZ - 0.28f, 0.10f, 0.08f, 0.06f, headlightColor, "vivid")
            }
        }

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

        // Nitro exhaust flames
        if (nitroActive) {
            val backFx = sin(yaw)
            val backFz = cos(yaw)
            val rx = cos(yaw)
            val rz = -sin(yaw)
            val flameLen = 1.3f + flamePulse * 0.72f
            for (side in floatArrayOf(-0.52f, 0.52f)) {
                val ex = wx + backFx * (bodyLen + 0.1f) + rx * side
                val ez = wz + backFz * (bodyLen + 0.1f) + rz * side
                val baseP = cam.project(ex, wy + 0.52f, ez)
                val tipP = cam.project(ex + backFx * flameLen, wy + 0.50f, ez + backFz * flameLen)
                if (baseP != null && tipP != null) {
                    val rOuter = (cam.fovPx * 0.25f / baseP.depth).coerceIn(4f, 34f)
                    val rInner = rOuter * 0.55f
                    drawCircle(Color(0xAA00E5FF), rOuter, Offset(baseP.sx, baseP.sy))
                    drawLine(Color(0xCC00E5FF), Offset(baseP.sx, baseP.sy), Offset(tipP.sx, tipP.sy), strokeWidth = rOuter * 1.15f)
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
        val classCol = Color(spec.carClass.colorHex)

        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF223042), Color(0xFF101722), Color(0xFF070A10)),
                center = Offset(cx, cy * 0.85f),
                radius = max(w, h) * 0.78f
            )
        )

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

        val gridColor = Color(0x285A6D7E)
        for (i in -8..8 step 2) {
            val a = cam.project(i.toFloat(), 0f, -8f)
            val b = cam.project(i.toFloat(), 0f, 8f)
            if (a != null && b != null) drawLine(gridColor, Offset(a.sx, a.sy), Offset(b.sx, b.sy), strokeWidth = 1f)
            val c = cam.project(-8f, 0f, i.toFloat())
            val d = cam.project(8f, 0f, i.toFloat())
            if (c != null && d != null) drawLine(gridColor, Offset(c.sx, c.sy), Offset(d.sx, d.sy), strokeWidth = 1f)
        }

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
            drawPath(ringPath, classCol.copy(alpha = 0.85f), style = Stroke(width = 3.5f))
            drawPath(ringPath, classCol.copy(alpha = 0.25f), style = Stroke(width = 11f))
        }

        drawCar3D(
            cam = cam,
            spec = spec,
            paint = paint,
            wx = 0f,
            wy = 0.14f,
            wz = 0f,
            yaw = turntableRotation
        )
    }

    /** Renders the live 3D perspective race world with skid marks, jump ramps, drag Christmas tree, and nitro speed lines. */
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
        elapsed: Float,
        countdownValue: Int = 0,
        launchZoneActive: Boolean = false
    ) = with(scope) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.44f

        val cfg = track.config
        val skyTop = Color(cfg.skyTop)
        val skyHorizon = Color(cfg.skyHorizon)
        val groundColor = Color(cfg.groundColor)

        val speedRatio = (abs(physics.forwardSpeed) / 62f).coerceIn(0f, 1.25f)
        val speedPullBack = speedRatio * 1.1f + if (physics.nitroActive) 1.35f else 0f

        val camYaw = physics.yaw + if (cameraModeIndex == 2) physics.visualRoll * 0.4f else 0f
        val fx = -sin(camYaw)
        val fz = -cos(camYaw)
        val heaveCam = physics.suspensionHeave * 0.45f
        val (distBack, camHeight, camPitch) = when (cameraModeIndex) {
            1 -> Triple(-0.35f, 1.55f + physics.y * 0.85f + heaveCam, -0.04f - physics.visualPitch * 0.25f)
            2 -> Triple(9.0f + speedPullBack, 3.35f + physics.y * 0.55f + heaveCam * 0.6f, -0.17f)
            else -> Triple(8.4f + speedPullBack * 0.7f, 3.65f + physics.y * 0.55f + heaveCam * 0.5f, -0.22f)
        }
        val camX = physics.x - fx * distBack
        val camZ = physics.z - fz * distBack
        val fovKick = if (physics.nitroActive) 0.88f else (1.05f - speedRatio * 0.08f)
        val fov = min(w, h) * fovKick
        val cam = Camera(camX, camHeight, camZ, camYaw, camPitch, fov, cx, cy)

        // Sky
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

        // Golden-hour Sahel cloud bands drifting gently with camera yaw
        val cloudTint = lerp(skyHorizon, Color(0xFFFFE6B8), 0.42f)
        for (ci in 0 until 5) {
            val baseX = ((ci * 0.26f - camYaw * 0.14f + 4f) % 1.3f) - 0.15f
            val cxCloud = baseX * w
            val cyCloud = horizonY * (0.24f + (ci % 3) * 0.19f)
            val cw = w * (0.18f + (ci % 2) * 0.11f)
            val ch = horizonY * (0.075f + (ci % 2) * 0.035f)
            drawOval(
                color = cloudTint.copy(alpha = 0.22f),
                topLeft = Offset(cxCloud, cyCloud),
                size = Size(cw, ch)
            )
            drawOval(
                color = Color(0xFFFFF0C8).copy(alpha = 0.14f),
                topLeft = Offset(cxCloud + cw * 0.16f, cyCloud + ch * 0.18f),
                size = Size(cw * 0.68f, ch * 0.56f)
            )
        }

        // Ground
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(skyHorizon.copy(alpha = 0.85f), groundColor, shadeColor(groundColor, 0.72f)),
                startY = horizonY - 4f,
                endY = h
            ),
            topLeft = Offset(0f, horizonY - 4f),
            size = Size(w, h - horizonY + 8f)
        )

        // Warm atmospheric horizon haze band blending sky and laterite ground
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, skyHorizon.copy(alpha = 0.38f), Color.Transparent),
                startY = horizonY - h * 0.06f,
                endY = horizonY + h * 0.08f
            ),
            topLeft = Offset(0f, horizonY - h * 0.06f),
            size = Size(w, h * 0.14f)
        )

        // Road ribbon segments
        val drawDist = if (highQuality) 155f else 110f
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
            if (track.isStraightDrag && i + stride >= n) continue
            val s = track.samples[i]
            val dx = s.x - camX
            val dz = s.z - camZ
            if (dx * dx + dz * dz > drawDistSq) continue
            val depth = cam.toCam(s.x, 0f, s.z).z
            if (depth > -6f) visibleSegs.add(SegDraw(i, depth))
        }
        visibleSegs.sortByDescending { it.depth }

        val halfRoad = if (track.isStraightDrag) 7.4f else 6.0f
        val halfShoulder = halfRoad + 2.0f

        for (seg in visibleSegs) {
            val a = track.samples[seg.i]
            val nextIdx = if (track.isStraightDrag) (seg.i + stride).coerceAtMost(n - 1) else (seg.i + stride) % n
            val b = track.samples[nextIdx]
            val fogAlpha = (1f - (seg.depth / drawDist).coerceIn(0f, 1f) * 0.52f)

            drawWorldQuad(
                cam,
                Vec3(a.x + a.sx * halfShoulder, 0.01f, a.z + a.sz * halfShoulder),
                Vec3(a.x - a.sx * halfShoulder, 0.01f, a.z - a.sz * halfShoulder),
                Vec3(b.x - b.sx * halfShoulder, 0.01f, b.z - b.sz * halfShoulder),
                Vec3(b.x + b.sx * halfShoulder, 0.01f, b.z + b.sz * halfShoulder),
                edgeCol.copy(alpha = fogAlpha)
            )
            drawWorldQuad(
                cam,
                Vec3(a.x + a.sx * halfRoad, 0.03f, a.z + a.sz * halfRoad),
                Vec3(a.x - a.sx * halfRoad, 0.03f, a.z - a.sz * halfRoad),
                Vec3(b.x - b.sx * halfRoad, 0.03f, b.z - b.sz * halfRoad),
                Vec3(b.x + b.sx * halfRoad, 0.03f, b.z + b.sz * halfRoad),
                roadCol.copy(alpha = fogAlpha)
            )

            if (track.isStraightDrag) {
                // Solid center divider & outer lane stripes
                drawWorldQuad(
                    cam,
                    Vec3(a.x + 0.14f, 0.05f, a.z),
                    Vec3(a.x - 0.14f, 0.05f, a.z),
                    Vec3(b.x - 0.14f, 0.05f, b.z),
                    Vec3(b.x + 0.14f, 0.05f, b.z),
                    Color(0xFFE8B94E).copy(alpha = fogAlpha)
                )
            } else if ((seg.i / 2) % 2 == 0) {
                drawWorldQuad(
                    cam,
                    Vec3(a.x + a.sx * 0.16f, 0.05f, a.z + a.sz * 0.16f),
                    Vec3(a.x - a.sx * 0.16f, 0.05f, a.z - a.sz * 0.16f),
                    Vec3(b.x - b.sx * 0.16f, 0.05f, b.z - b.sz * 0.16f),
                    Vec3(b.x + b.sx * 0.16f, 0.05f, b.z + b.sz * 0.16f),
                    dashCol.copy(alpha = fogAlpha)
                )
            }

            if (cfg.isAsphalt) {
                val cCol = if ((seg.i / 3) % 2 == 0) curbRed else curbWhite
                for (side in floatArrayOf(-1f, 1f)) {
                    val inner = halfRoad * side
                    val outer = (halfRoad + 0.55f) * side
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

        // Persistent Drift skid marks rendered directly onto the road
        for (sm in physics.skidMarks) {
            val d = cam.toCam(sm.x0, 0.06f, sm.z0).z
            if (d < 0.8f || d > drawDist) continue
            val p0 = cam.project(sm.x0, 0.06f, sm.z0) ?: continue
            val p1 = cam.project(sm.x1, 0.06f, sm.z1) ?: continue
            val sw = (cam.fovPx * 0.24f / d).coerceIn(2f, 14f)
            drawLine(
                color = Color(0xFF0B0D10).copy(alpha = sm.alpha.coerceIn(0f, 0.72f)),
                start = Offset(p0.sx, p0.sy),
                end = Offset(p1.sx, p1.sy),
                strokeWidth = sw
            )
        }

        // 3D Jump Ramps (striped yellow/black wedge)
        for (ramp in track.ramps) {
            val d = cam.toCam(ramp.x, 0.4f, ramp.z).z
            if (d < 0.8f || d > drawDist) continue
            val hw = ramp.width * 0.5f
            val hl = ramp.length * 0.5f
            val p0 = Vec3(ramp.x - ramp.tx * hl - ramp.sx * hw, 0.06f, ramp.z - ramp.tz * hl - ramp.sz * hw)
            val p1 = Vec3(ramp.x - ramp.tx * hl + ramp.sx * hw, 0.06f, ramp.z - ramp.tz * hl + ramp.sz * hw)
            val p2 = Vec3(ramp.x + ramp.tx * hl + ramp.sx * hw, ramp.height, ramp.z + ramp.tz * hl + ramp.sz * hw)
            val p3 = Vec3(ramp.x + ramp.tx * hl - ramp.sx * hw, ramp.height, ramp.z + ramp.tz * hl - ramp.sz * hw)
            drawWorldQuad(cam, p0, p1, p2, p3, Color(0xFF1A1E24))
            // Safety yellow chevron deck edge
            val m0 = Vec3((p0.x + p3.x) * 0.5f, ramp.height * 0.5f, (p0.z + p3.z) * 0.5f)
            val m1 = Vec3((p1.x + p2.x) * 0.5f, ramp.height * 0.5f, (p1.z + p2.z) * 0.5f)
            drawWorldQuad(cam, m0, m1, p2, p3, Color(0xFFE8B94E))
        }

        data class DrawItem(val depth: Float, val draw: DrawScope.() -> Unit)
        val drawables = ArrayList<DrawItem>(140)

        // Start / finish checkered arch
        val fp = track.finishPos
        val archDepth = cam.toCam(fp.x, 3f, fp.z).z
        if (archDepth in 1.2f..drawDist) {
            drawables.add(DrawItem(archDepth) {
                val span = if (track.isStraightDrag) 8.4f else 7.2f
                val leftFoot = Vec3(fp.x - fp.sx * span, 0f, fp.z - fp.sz * span)
                val rightFoot = Vec3(fp.x + fp.sx * span, 0f, fp.z + fp.sz * span)
                val lf = cam.project(leftFoot.x, 0f, leftFoot.z)
                val lt = cam.project(leftFoot.x, 6.2f, leftFoot.z)
                val rf = cam.project(rightFoot.x, 0f, rightFoot.z)
                val rt = cam.project(rightFoot.x, 6.2f, rightFoot.z)
                if (lf != null && lt != null && rf != null && rt != null) {
                    val pillarW = (cam.fovPx * 0.45f / archDepth).coerceIn(3f, 22f)
                    drawLine(Color(0xFF252A30), Offset(lf.sx, lf.sy), Offset(lt.sx, lt.sy), strokeWidth = pillarW)
                    drawLine(Color(0xFF252A30), Offset(rf.sx, rf.sy), Offset(rt.sx, rt.sy), strokeWidth = pillarW)
                    drawLine(Color(0xFFE3B343), Offset(lt.sx, lt.sy), Offset(rt.sx, rt.sy), strokeWidth = pillarW * 1.45f)
                    val checks = 10
                    for (ci in 0 until checks) {
                        val t0 = ci.toFloat() / checks
                        val t1 = (ci + 1f) / checks
                        drawLine(
                            if (ci % 2 == 0) Color(0xFFF2F2ED) else Color(0xFF17191B),
                            Offset(lt.sx + (rt.sx - lt.sx) * t0, lt.sy + (rt.sy - lt.sy) * t0 + pillarW * 0.5f),
                            Offset(lt.sx + (rt.sx - lt.sx) * t1, lt.sy + (rt.sy - lt.sy) * t1 + pillarW * 0.5f),
                            strokeWidth = pillarW * 0.7f
                        )
                    }
                }
            })
        }

        // Drag Christmas Tree start gantry at z = -14m
        if (track.isStraightDrag) {
            val treeDepth = cam.toCam(0f, 2.5f, -14f).z
            if (treeDepth in 1.2f..drawDist) {
                drawables.add(DrawItem(treeDepth) {
                    val base = cam.project(0f, 0f, -14f) ?: return@DrawItem
                    val top = cam.project(0f, 4.4f, -14f) ?: return@DrawItem
                    val s = cam.fovPx / treeDepth
                    val postW = (s * 0.35f).coerceIn(3f, 20f)
                    drawLine(Color(0xFF1D232A), Offset(base.sx, base.sy), Offset(top.sx, top.sy), strokeWidth = postW)
                    val boxW = (s * 1.2f).coerceIn(10f, 64f)
                    val boxH = (base.sy - top.sy) * 0.72f
                    drawRect(Color(0xFF11161C), Offset(top.sx - boxW * 0.5f, top.sy), Size(boxW, boxH))
                    val lights = listOf(
                        Color(0xFFEF4444) to (countdownValue >= 3),
                        Color(0xFFF59E0B) to (countdownValue == 2 || countdownValue == 1),
                        Color(0xFF22C55E) to (countdownValue == 0 || launchZoneActive)
                    )
                    lights.forEachIndexed { idx, (col, lit) ->
                        val ly = top.sy + boxH * (0.22f + idx * 0.28f)
                        val r = (boxW * 0.24f).coerceIn(3f, 16f)
                        drawCircle(if (lit) col else col.copy(alpha = 0.22f), r, Offset(top.sx, ly))
                        if (lit) drawCircle(col.copy(alpha = 0.32f), r * 1.7f, Offset(top.sx, ly))
                    }
                })
            }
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
                    PropKind.GANTRY -> {
                        val halfSpan = prop.width * 0.5f
                        val lf = cam.project(prop.x - halfSpan, 0f, prop.z)
                        val lt = cam.project(prop.x - halfSpan, prop.height, prop.z)
                        val rf = cam.project(prop.x + halfSpan, 0f, prop.z)
                        val rt = cam.project(prop.x + halfSpan, prop.height, prop.z)
                        if (lf != null && lt != null && rf != null && rt != null) {
                            val pw = (s * 0.42f).coerceIn(3f, 20f)
                            drawLine(Color(0xFF282D34), Offset(lf.sx, lf.sy), Offset(lt.sx, lt.sy), strokeWidth = pw)
                            drawLine(Color(0xFF282D34), Offset(rf.sx, rf.sy), Offset(rt.sx, rt.sy), strokeWidth = pw)
                            drawLine(Color(prop.color), Offset(lt.sx, lt.sy), Offset(rt.sx, rt.sy), strokeWidth = pw * 1.4f)
                        }
                    }
                    PropKind.BAOBAB -> {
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
                        val winW = pxW * 0.16f
                        val winH = pxH * 0.16f
                        for (r in 0..1) {
                            for (c in 0..2) {
                                drawRect(
                                    Color(prop.secondaryColor),
                                    Offset(base.sx - pxW * 0.36f + c * pxW * 0.28f, top.sy + pxH * 0.22f + r * pxH * 0.30f),
                                    Size(winW, winH)
                                )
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
                        val roofH = pxH * 0.14f
                        // Support pillars & shaded canopy awning
                        val pillarW = (pxW * 0.04f).coerceAtLeast(1.5f)
                        drawLine(Color(0xFF232830), Offset(base.sx - pxW * 0.48f, base.sy), Offset(base.sx - pxW * 0.48f, top.sy), strokeWidth = pillarW)
                        drawLine(Color(0xFF232830), Offset(base.sx + pxW * 0.48f, base.sy), Offset(base.sx + pxW * 0.48f, top.sy), strokeWidth = pillarW)
                        drawRect(Color(0xFF1E242D), Offset(base.sx - pxW * 0.54f, top.sy), Size(pxW * 1.08f, roofH))
                        drawRect(Color(0xFFE8B94E), Offset(base.sx - pxW * 0.54f, top.sy + roofH * 0.72f), Size(pxW * 1.08f, roofH * 0.28f))
                        // Stepped seating tiers + colorful spectator dots
                        val crowdColors = listOf(Color(0xFFE33D32), Color(0xFFF3C653), Color(0xFF168C76), Color(0xFFF1ECE1), Color(0xFF38BDF8))
                        for (r in 0..3) {
                            val rowY = base.sy - pxH * (0.20f + r * 0.16f)
                            val rowH = pxH * 0.14f
                            drawRect(
                                Color(if (r % 2 == 0) prop.color else prop.secondaryColor),
                                Offset(base.sx - pxW * 0.5f, rowY),
                                Size(pxW, rowH)
                            )
                            if (pxW > 18f) {
                                val dotR = (rowH * 0.34f).coerceIn(1.2f, 4.5f)
                                val cols = (pxW / (dotR * 3.1f)).toInt().coerceIn(3, 12)
                                for (c in 0 until cols) {
                                    val dxDot = base.sx - pxW * 0.44f + (c.toFloat() / max(1, cols - 1)) * pxW * 0.88f
                                    drawCircle(crowdColors[(r * 3 + c) % crowdColors.size], dotR, Offset(dxDot, rowY + rowH * 0.45f))
                                }
                            }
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
                    PropKind.MOSQUE_TOWER -> {
                        // Sudano-Sahelian tapered banco tower with projecting toron timber beams & pinnacle
                        val tower = Path().apply {
                            moveTo(base.sx - pxW * 0.48f, base.sy)
                            lineTo(base.sx - pxW * 0.30f, top.sy + pxH * 0.18f)
                            lineTo(base.sx + pxW * 0.30f, top.sy + pxH * 0.18f)
                            lineTo(base.sx + pxW * 0.48f, base.sy)
                            close()
                        }
                        drawPath(tower, Color(prop.color))
                        // Sunlit side bevel
                        val bevel = Path().apply {
                            moveTo(base.sx, base.sy)
                            lineTo(base.sx, top.sy + pxH * 0.18f)
                            lineTo(base.sx + pxW * 0.30f, top.sy + pxH * 0.18f)
                            lineTo(base.sx + pxW * 0.48f, base.sy)
                            close()
                        }
                        drawPath(bevel, shadeColor(Color(prop.color), 0.80f))
                        // Conical cap + finial
                        val cap = Path().apply {
                            moveTo(base.sx - pxW * 0.32f, top.sy + pxH * 0.18f)
                            lineTo(base.sx, top.sy)
                            lineTo(base.sx + pxW * 0.32f, top.sy + pxH * 0.18f)
                            close()
                        }
                        drawPath(cap, shadeColor(Color(prop.color), 1.12f))
                        drawCircle(Color(0xFFE8B94E), (pxW * 0.08f).coerceIn(1.5f, 6f), Offset(base.sx, top.sy))
                        // Projecting wooden toron sticks
                        val beamColor = Color(prop.secondaryColor)
                        val beamStroke = (pxW * 0.045f).coerceIn(1.2f, 4f)
                        for (row in 0..3) {
                            val by = base.sy - pxH * (0.24f + row * 0.16f)
                            val halfW = pxW * (0.44f - row * 0.04f)
                            drawLine(beamColor, Offset(base.sx - halfW * 1.18f, by), Offset(base.sx + halfW * 1.18f, by), strokeWidth = beamStroke)
                        }
                        // Dark arched entrance doorway
                        drawRect(Color(0xFF2B1C12), Offset(base.sx - pxW * 0.11f, base.sy - pxH * 0.22f), Size(pxW * 0.22f, pxH * 0.22f))
                    }
                    PropKind.MARKET_STALL -> {
                        val postW = (pxW * 0.05f).coerceIn(1.2f, 4.5f)
                        val awningTop = top.sy + pxH * 0.12f
                        val awningH = pxH * 0.28f
                        drawLine(Color(0xFF4A3624), Offset(base.sx - pxW * 0.44f, base.sy), Offset(base.sx - pxW * 0.44f, awningTop), strokeWidth = postW)
                        drawLine(Color(0xFF4A3624), Offset(base.sx + pxW * 0.44f, base.sy), Offset(base.sx + pxW * 0.44f, awningTop), strokeWidth = postW)
                        // Shaded goods counter
                        drawRect(Color(0xFF6B4D30), Offset(base.sx - pxW * 0.42f, base.sy - pxH * 0.34f), Size(pxW * 0.84f, pxH * 0.34f))
                        drawRect(Color(0xFF9C7245), Offset(base.sx - pxW * 0.45f, base.sy - pxH * 0.38f), Size(pxW * 0.90f, pxH * 0.08f))
                        // Striped colorful canopy awning
                        val stripes = 4
                        val sw = (pxW * 1.08f) / stripes
                        for (si in 0 until stripes) {
                            drawRect(
                                Color(if (si % 2 == 0) prop.color else prop.secondaryColor),
                                Offset(base.sx - pxW * 0.54f + si * sw, awningTop),
                                Size(sw + 0.5f, awningH)
                            )
                        }
                    }
                    PropKind.STREET_LAMP -> {
                        val poleW = (s * 0.14f).coerceIn(1.4f, 6f)
                        val armLen = (pxW * 0.85f).coerceAtLeast(4f)
                        val lampX = top.sx + armLen * (if (prop.x < 0f) 0.5f else -0.5f)
                        val lampY = top.sy + pxH * 0.06f
                        drawLine(Color(0xFF282D34), Offset(base.sx, base.sy), Offset(top.sx, top.sy), strokeWidth = poleW)
                        drawLine(Color(0xFF3A414B), Offset(top.sx, top.sy + pxH * 0.04f), Offset(lampX, lampY), strokeWidth = poleW * 0.8f)
                        val glowR = (s * 0.9f).coerceIn(4f, 26f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xCCFFE9A8), Color(0x44FFB74D), Color.Transparent),
                                center = Offset(lampX, lampY),
                                radius = glowR
                            ),
                            radius = glowR,
                            center = Offset(lampX, lampY)
                        )
                        drawCircle(Color(0xFFFFF5CC), (s * 0.22f).coerceIn(2f, 7f), Offset(lampX, lampY))
                    }
                    PropKind.SAVANNAH_PALM -> {
                        val sway = sin(elapsed * 1.8f + prop.x * 0.2f) * pxW * 0.06f
                        val crownX = top.sx + pxW * 0.14f + sway
                        val trunkPath = Path().apply {
                            moveTo(base.sx, base.sy)
                            quadraticTo(base.sx - pxW * 0.10f, base.sy - pxH * 0.55f, crownX, top.sy + pxH * 0.12f)
                        }
                        drawPath(trunkPath, Color(prop.color), style = Stroke(width = (pxW * 0.16f).coerceIn(2f, 12f)))
                        // Star frond crown
                        val frondCol = Color(prop.secondaryColor)
                        val frondAngles = floatArrayOf(-2.5f, -1.7f, -0.9f, -0.2f, 0.5f, 1.3f, 2.2f)
                        val frondLen = pxW * 0.72f
                        val cyCrown = top.sy + pxH * 0.12f
                        for (ang in frondAngles) {
                            val fxEnd = crownX + cos(ang) * frondLen
                            val fyEnd = cyCrown + sin(ang) * frondLen * 0.42f + abs(cos(ang)) * frondLen * 0.18f
                            drawLine(frondCol, Offset(crownX, cyCrown), Offset(fxEnd, fyEnd), strokeWidth = (pxW * 0.09f).coerceIn(1.5f, 7f))
                        }
                        drawCircle(shadeColor(frondCol, 0.75f), (pxW * 0.11f).coerceIn(1.8f, 6f), Offset(crownX, cyCrown))
                    }
                    PropKind.GRASS_TUFT -> {
                        val sway = sin(elapsed * 2.4f + prop.z * 0.3f) * pxW * 0.08f
                        val bladeW = (pxW * 0.07f).coerceIn(1.0f, 4f)
                        val offsets = floatArrayOf(-0.42f, -0.18f, 0.05f, 0.24f, 0.44f)
                        for ((idx, off) in offsets.withIndex()) {
                            val col = if (idx % 2 == 0) Color(prop.color) else Color(prop.secondaryColor)
                            val tipX = base.sx + pxW * off * 1.15f + sway
                            val tipY = top.sy + pxH * (if (idx == 2) 0f else 0.18f)
                            drawLine(col, Offset(base.sx + pxW * off * 0.35f, base.sy), Offset(tipX, tipY), strokeWidth = bladeW)
                        }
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
                    tint = "#1F2E3B",
                    wrapId = if (rival.index % 2 == 0) "stripes" else "clean"
                )
                drawables.add(DrawItem(d) {
                    drawCar3D(cam, rSpec, rPaint, rival.x, 0f, rival.z, rival.yaw)
                })
            }
        }

        // Player car (elevated to physics.y + suspension heave!)
        if (cameraModeIndex != 1) {
            val playerWy = max(0f, physics.y) + physics.suspensionHeave * 0.65f
            val pd = cam.toCam(physics.x, playerWy + 0.8f, physics.z).z
            drawables.add(DrawItem(pd) {
                drawCar3D(
                    cam = cam,
                    spec = playerSpec,
                    paint = playerPaint,
                    wx = physics.x,
                    wy = playerWy,
                    wz = physics.z,
                    yaw = physics.yaw,
                    pitch = physics.visualPitch,
                    roll = physics.visualRoll,
                    nitroActive = physics.nitroActive,
                    flamePulse = abs(sin(elapsed * 26f))
                )
            })
        }

        // Particles (dust, tire smoke, drift sparks)
        for (pt in particles) {
            val d = cam.toCam(pt.x, pt.y, pt.z).z
            if (d in 0.5f..drawDist) {
                drawables.add(DrawItem(d) {
                    val p = cam.project(pt.x, pt.y, pt.z) ?: return@DrawItem
                    val alpha = (pt.life / pt.maxLife).coerceIn(0f, 1f) * 0.78f
                    val r = (cam.fovPx * pt.size / d).coerceIn(2f, 28f)
                    drawCircle(Color(pt.color).copy(alpha = alpha), r, Offset(p.sx, p.sy))
                })
            }
        }

        drawables.sortByDescending { it.depth }
        for (item in drawables) {
            item.draw(this)
        }

        // Arcade radial speed lines during Nitro or high velocity (>185 km/h)
        val kmh = abs(physics.forwardSpeed) * 3.6f
        val lineStrength = when {
            physics.nitroActive -> 0.55f
            kmh > 185f -> ((kmh - 185f) / 70f).coerceIn(0f, 0.35f)
            else -> 0f
        }
        if (lineStrength > 0.02f) {
            val count = 18
            val maxR = hypot(w, h) * 0.58f
            val lineCol = if (physics.nitroActive) Color(0xFF4AD5FF) else Color(0xFFFFF4D6)
            for (i in 0 until count) {
                val angle = i * (PI.toFloat() * 2f / count) + sin(elapsed * 14f + i) * 0.06f
                val phase = ((elapsed * 5.2f + i * 0.37f) % 1f)
                val r0 = maxR * (0.48f + phase * 0.25f)
                val r1 = maxR * (0.68f + phase * 0.32f)
                drawLine(
                    color = lineCol.copy(alpha = lineStrength * (1f - phase * 0.45f)),
                    start = Offset(cx + cos(angle) * r0, h * 0.5f + sin(angle) * r0),
                    end = Offset(cx + cos(angle) * r1, h * 0.5f + sin(angle) * r1),
                    strokeWidth = if (physics.nitroActive) 3.2f else 2.0f
                )
            }
        }
    }
}
