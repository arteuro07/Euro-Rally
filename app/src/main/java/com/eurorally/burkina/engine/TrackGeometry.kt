package com.eurorally.burkina.engine

import com.eurorally.burkina.data.TrackConfig
import kotlin.math.*

data class Vec2(val x: Float, val z: Float)

data class TrackSample(
    val x: Float,
    val z: Float,
    val tx: Float, // unit tangent x
    val tz: Float, // unit tangent z
    val sx: Float, // unit side x (right)
    val sz: Float, // unit side z
    val t: Float
)

enum class PropKind {
    BAOBAB, ACACIA, ROCK, HUT, BUILDING, SPONSOR, FLAG, RIDGE, GRANDSTAND, PODIUM
}

data class SceneryProp(
    val kind: PropKind,
    val x: Float,
    val z: Float,
    val scale: Float,
    val height: Float,
    val width: Float = scale,
    val yaw: Float = 0f,
    val color: Long = 0xFF80583BL,
    val secondaryColor: Long = 0xFF657744L,
    val label: String = "",
    val subLabel: String = ""
)

data class ObstacleCollider(
    val x: Float,
    val z: Float,
    val radius: Float,
    val type: String
)

class TrackData(val config: TrackConfig) {
    val pointCount = 300
    val samples: List<TrackSample>
    val totalLength: Float
    val props: List<SceneryProp>
    val obstacles: List<ObstacleCollider>
    val finishPos: TrackSample

    init {
        val rawPts = Array(pointCount) { i ->
            val a = i.toFloat() / pointCount * (PI.toFloat() * 2f)
            val (x, z) = when (config.id) {
                "sahel" -> Pair(
                    sin(a) * 72f + sin(2f * a) * 7f,
                    cos(a) * 48f + sin(3f * a) * 5f
                )
                "asphalt" -> Pair(
                    sin(a) * 96f + sin(3f * a) * 13f + sin(5f * a) * 4f,
                    cos(a) * 61f + sin(2f * a) * 9f
                )
                "drift" -> Pair(
                    sin(a) * 49f + sin(3f * a) * 12f + sin(5f * a) * 5f,
                    cos(a) * 35f + sin(2f * a) * 10f + sin(4f * a) * 4f
                )
                "long" -> Pair(
                    sin(a) * 137f + sin(2f * a) * 19f + sin(5f * a) * 8f,
                    cos(a) * 82f + sin(3f * a) * 16f + sin(6f * a) * 6f
                )
                else -> Pair( // desert
                    sin(a) * 112f + sin(2f * a) * 24f + sin(4f * a) * 9f,
                    cos(a) * 69f + sin(3f * a) * 19f + sin(5f * a) * 7f
                )
            }
            Vec2(x, z)
        }

        val builtSamples = ArrayList<TrackSample>(pointCount)
        var lengthAcc = 0f
        for (i in 0 until pointCount) {
            val prev = rawPts[(i - 1 + pointCount) % pointCount]
            val curr = rawPts[i]
            val next = rawPts[(i + 1) % pointCount]
            val dx = next.x - prev.x
            val dz = next.z - prev.z
            val d = hypot(dx, dz).coerceAtLeast(0.0001f)
            val tx = dx / d
            val tz = dz / d
            val sx = tz
            val sz = -tx
            builtSamples.add(TrackSample(curr.x, curr.z, tx, tz, sx, sz, i.toFloat() / pointCount))
            lengthAcc += hypot(next.x - curr.x, next.z - curr.z)
        }
        samples = builtSamples
        totalLength = lengthAcc
        finishPos = sampleAt(0.005f)

        val propList = mutableListOf<SceneryProp>()
        val obsList = mutableListOf<ObstacleCollider>()

        var seed = config.id.fold(0x53414845L) { acc, ch -> (acc * 31L + ch.code) and 0xFFFFFFFFL }
        fun rand(): Float {
            seed = (seed * 1664525L + 1013904223L) and 0xFFFFFFFFL
            return seed.toFloat() / 4294967296f
        }

        fun sideAt(t: Float, side: Float, offset: Float): Vec2 {
            val s = sampleAt(t)
            return Vec2(s.x + s.sx * side * offset, s.z + s.sz * side * offset)
        }

        // Urban / Sahelian buildings
        val urban = config.isAsphalt
        val cityCount = if (urban) 8 else 6
        val facadeColors = if (urban) {
            listOf(0xFFC5B9A1L, 0xFFB7AA91L, 0xFFD2C7B2L, 0xFF9F9B91L)
        } else {
            listOf(0xFFB98251L, 0xFFC99865L, 0xFFA97046L, 0xFFD0A477L)
        }
        for (i in 0 until cityCount) {
            val t = (0.075f + i.toFloat() / cityCount * 0.83f + rand() * 0.025f) % 1f
            val side = if (i % 2 == 1) 1f else -1f
            val p = sideAt(t, side, 34f + rand() * 18f)
            val w = if (urban) 8f + rand() * 5f else 7f + rand() * 4f
            val h = if (urban) 7f + rand() * 6f else 4.2f + rand() * 2.4f
            propList.add(
                SceneryProp(
                    kind = PropKind.BUILDING,
                    x = p.x,
                    z = p.z,
                    scale = 1f,
                    height = h,
                    width = w,
                    color = facadeColors[i % facadeColors.size],
                    secondaryColor = if (urban) 0xFF456477L else 0xFF8E7358L
                )
            )
        }

        // Stylized baobabs
        val trunkColors = listOf(0xFF725039L, 0xFF80583BL, 0xFF62452FL)
        val crownColors = listOf(0xFF657744L, 0xFF78864BL, 0xFF8B8A4BL)
        for (i in 0 until 20) {
            val t = (i / 20f + rand() * 0.03f) % 1f
            val side = if (i % 2 == 1) 1f else -1f
            val p = sideAt(t, side, 20f + rand() * 20f)
            val s = 0.85f + rand() * 0.55f
            propList.add(
                SceneryProp(
                    kind = PropKind.BAOBAB,
                    x = p.x,
                    z = p.z,
                    scale = s,
                    height = 5.6f * s,
                    width = 3.2f * s,
                    color = trunkColors[i % trunkColors.size],
                    secondaryColor = crownColors[i % crownColors.size]
                )
            )
            obsList.add(ObstacleCollider(p.x, p.z, 1.05f * s, "arbre"))
        }

        // Acacia trees & rocks
        for (i in 0 until 32) {
            val t = (rand() + i * 0.031f) % 1f
            val side = if (rand() < 0.5f) -1f else 1f
            val dist = 15f + rand() * 24f
            val p = sideAt(t, side, dist)
            if (rand() < 0.6f) {
                val s = 0.65f + rand() * 0.7f
                propList.add(
                    SceneryProp(
                        kind = PropKind.ACACIA,
                        x = p.x,
                        z = p.z,
                        scale = s,
                        height = 3.6f * s,
                        width = 3.8f * s,
                        color = 0xFF55402AL,
                        secondaryColor = 0xFF3C5831L
                    )
                )
                obsList.add(ObstacleCollider(p.x, p.z, 0.9f * s, "arbre"))
            } else {
                val s = 0.8f + rand() * 1.4f
                propList.add(
                    SceneryProp(
                        kind = PropKind.ROCK,
                        x = p.x,
                        z = p.z,
                        scale = s,
                        height = 0.9f * s,
                        width = 1.6f * s,
                        color = 0xFF9A7957L
                    )
                )
                obsList.add(ObstacleCollider(p.x, p.z, 0.7f * s, "rocher"))
            }
        }

        // Sahelian huts (small villages)
        for (i in 0 until 7) {
            val t = (0.12f + i * 0.11f) % 1f
            val side = if (i % 2 == 0) 1f else -1f
            for (j in 0 until 2) {
                val p = sideAt(t, side, 25f + j * 6.5f)
                val h = 2.6f + rand() * 1.1f
                propList.add(
                    SceneryProp(
                        kind = PropKind.HUT,
                        x = p.x,
                        z = p.z,
                        scale = 1f,
                        height = h,
                        width = 3.8f,
                        color = 0xFFC49A68L,
                        secondaryColor = 0xFF60442EL
                    )
                )
                obsList.add(ObstacleCollider(p.x, p.z, 2.0f, "habitation"))
            }
        }

        // Sponsor boards
        val sponsors = listOf(
            Triple("EURO RALLY", "BURKINA MOTORSPORT", 0xFFD9A93EL),
            Triple("SAHEL ENERGY", "POWER YOUR RACE", 0xFFDF6B35L),
            Triple("OUAGA RACING", "SPEED & PASSION", 0xFF3188BDL),
            Triple("EURO GARAGE", "BUILD YOUR LEGEND", 0xFF39A66DL),
            Triple("BURKINA GP", "RACE WEEKEND", 0xFFB54B45L)
        )
        for (i in 0 until 14) {
            val t = (0.035f + i * 0.068f) % 1f
            val side = if (i % 2 == 1) 1f else -1f
            val p = sideAt(t, side, 10.8f)
            val s = sampleAt(t)
            val sp = sponsors[i % sponsors.size]
            propList.add(
                SceneryProp(
                    kind = PropKind.SPONSOR,
                    x = p.x,
                    z = p.z,
                    scale = 1f,
                    height = 3.2f,
                    width = 6.2f,
                    yaw = atan2(-s.tx, -s.tz),
                    color = sp.third,
                    label = sp.first,
                    subLabel = sp.second
                )
            )
        }

        // Flags
        for (i in 0 until 16) {
            val t = (0.02f + i * 0.061f) % 1f
            val side = if (i % 2 == 1) 1f else -1f
            val p = sideAt(t, side, 8.9f)
            propList.add(
                SceneryProp(
                    kind = PropKind.FLAG,
                    x = p.x,
                    z = p.z,
                    scale = 1f,
                    height = 4.8f,
                    width = 1.6f,
                    color = if (i % 3 == 0) 0xFF168348L else if (i % 3 == 1) 0xFFEDC341L else 0xFFD43B32L
                )
            )
        }

        // Podium & grandstand near finish
        val pod = sideAt(0.018f, 1f, 17f)
        propList.add(SceneryProp(PropKind.PODIUM, pod.x, pod.z, 1f, 3.0f, 6.4f, color = 0xFFE3B343L))
        val stand = sideAt(0.032f, -1f, 17f)
        propList.add(SceneryProp(PropKind.GRANDSTAND, stand.x, stand.z, 1f, 3.8f, 11f, color = 0xFF315B83L, secondaryColor = 0xFF9B3E36L))

        // Distant ridges
        val ridgeColors = listOf(0xFF916B4AL, 0xFFA47B55L, 0xFF806447L, 0xFFB18A60L)
        for (i in 0 until 18) {
            val a = i / 18f * PI.toFloat() * 2f
            val rad = if (config.id == "long") 210f else 175f
            val x = sin(a) * rad
            val z = cos(a) * rad * 0.8f
            val h = 14f + rand() * 18f
            val w = 22f + rand() * 20f
            propList.add(
                SceneryProp(
                    kind = PropKind.RIDGE,
                    x = x,
                    z = z,
                    scale = 1f,
                    height = h,
                    width = w,
                    color = ridgeColors[i % ridgeColors.size]
                )
            )
        }

        props = propList
        obstacles = obsList
    }

    fun sampleAt(t: Float): TrackSample {
        val norm = ((t % 1f) + 1f) % 1f
        val fIdx = norm * pointCount
        val i0 = fIdx.toInt() % pointCount
        val i1 = (i0 + 1) % pointCount
        val frac = fIdx - fIdx.toInt()
        val a = samples[i0]
        val b = samples[i1]
        return TrackSample(
            x = a.x + (b.x - a.x) * frac,
            z = a.z + (b.z - a.z) * frac,
            tx = a.tx + (b.tx - a.tx) * frac,
            tz = a.tz + (b.tz - a.tz) * frac,
            sx = a.sx + (b.sx - a.sx) * frac,
            sz = a.sz + (b.sz - a.sz) * frac,
            t = norm
        )
    }

    /** Finds the closest track sample index & signed lateral distance from centerline. */
    fun findClosest(x: Float, z: Float, hintT: Float = -1f): Triple<Int, Float, Float> {
        var bestIdx = 0
        var bestDistSq = Float.MAX_VALUE
        val searchRange = if (hintT >= 0f) {
            val center = ((((hintT % 1f) + 1f) % 1f) * pointCount).toInt()
            (center - 28..center + 28)
        } else {
            0 until pointCount
        }
        for (rawI in searchRange) {
            val i = ((rawI % pointCount) + pointCount) % pointCount
            val s = samples[i]
            val dx = x - s.x
            val dz = z - s.z
            val d2 = dx * dx + dz * dz
            if (d2 < bestDistSq) {
                bestDistSq = d2
                bestIdx = i
            }
        }
        val best = samples[bestIdx]
        val lat = (x - best.x) * best.sx + (z - best.z) * best.sz
        return Triple(bestIdx, sqrt(bestDistSq), lat)
    }
}
