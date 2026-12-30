package com.eurorally.burkina.engine

import com.eurorally.burkina.data.TrackConfig
import kotlin.math.*

data class Vec2(val x: Float, val z: Float)

data class TrackSample(
    val x: Float,
    val z: Float,
    val tx: Float,
    val tz: Float,
    val sx: Float,
    val sz: Float,
    val t: Float,
    val curvature: Float = 0f
)

enum class PropKind {
    BAOBAB, ACACIA, ROCK, HUT, BUILDING, SPONSOR, FLAG, RIDGE, GRANDSTAND, PODIUM, GANTRY,
    MOSQUE_TOWER, MARKET_STALL, STREET_LAMP, SAVANNAH_PALM, GRASS_TUFT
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

data class JumpRamp(
    val x: Float,
    val z: Float,
    val tx: Float,
    val tz: Float,
    val sx: Float,
    val sz: Float,
    val width: Float = 5.4f,
    val length: Float = 8.5f,
    val height: Float = 1.6f,
    val t: Float = 0f
)

class TrackData(val config: TrackConfig) {
    val pointCount = 300
    val samples: List<TrackSample>
    val totalLength: Float
    val props: List<SceneryProp>
    val obstacles: List<ObstacleCollider>
    val ramps: List<JumpRamp>
    val finishPos: TrackSample
    val isStraightDrag: Boolean = config.isStraightDrag

    init {
        val builtSamples = ArrayList<TrackSample>(pointCount)
        var lengthAcc = 0f

        if (isStraightDrag) {
            // Dedicated 460m straight Drag Strip along -Z axis
            val stripLen = 460f
            for (i in 0 until pointCount) {
                val t = i.toFloat() / (pointCount - 1)
                val z = -t * stripLen
                builtSamples.add(TrackSample(0f, z, 0f, -1f, 1f, 0f, t))
            }
            lengthAcc = stripLen
        } else {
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
            for (i in 0 until pointCount) {
                val prev = rawPts[(i - 1 + pointCount) % pointCount]
                val curr = rawPts[i]
                val next = rawPts[(i + 1) % pointCount]
                val dx = next.x - prev.x
                val dz = next.z - prev.z
                val d = hypot(dx, dz).coerceAtLeast(0.0001f)
                val tx = dx / d
                val tz = dz / d

                // Approximate curvature using angle delta between prev->curr and curr->next
                val v1x = curr.x - prev.x
                val v1z = curr.z - prev.z
                val v2x = next.x - curr.x
                val v2z = next.z - curr.z
                val cross = v1x * v2z - v1z * v2x
                val dot = (v1x * v2x + v1z * v2z).coerceAtLeast(0.0001f)
                val segLen = max(0.25f, hypot(v2x, v2z))
                val curv = (atan2(cross, dot) / segLen).coerceIn(-0.4f, 0.4f)

                builtSamples.add(TrackSample(curr.x, curr.z, tx, tz, tz, -tx, i.toFloat() / pointCount, curv))
                lengthAcc += hypot(next.x - curr.x, next.z - curr.z)
            }
        }

        samples = builtSamples
        totalLength = lengthAcc
        finishPos = if (isStraightDrag) {
            TrackSample(0f, -400f, 0f, -1f, 1f, 0f, 400f / 460f)
        } else {
            sampleAt(0.005f)
        }

        val propList = mutableListOf<SceneryProp>()
        val obsList = mutableListOf<ObstacleCollider>()
        val rampList = mutableListOf<JumpRamp>()

        var seed = config.id.fold(0x53414845L) { acc, ch -> (acc * 31L + ch.code) and 0xFFFFFFFFL }
        fun rand(): Float {
            seed = (seed * 1664525L + 1013904223L) and 0xFFFFFFFFL
            return seed.toFloat() / 4294967296f
        }

        fun sideAt(t: Float, side: Float, offset: Float): Vec2 {
            val s = sampleAt(t)
            return Vec2(s.x + s.sx * side * offset, s.z + s.sz * side * offset)
        }

        if (isStraightDrag) {
            // Distance gantries at 100m, 200m, 300m
            for (dist in listOf(100f, 200f, 300f)) {
                propList.add(SceneryProp(PropKind.GANTRY, 0f, -dist, 1f, 6.2f, 16f, color = 0xFFE8B94EL, label = "${dist.toInt()} M"))
            }
            // Grandstands & baobabs & flags flanking the straight strip
            for (i in 0..18) {
                val z = -i * 24f - 10f
                val side = if (i % 2 == 0) 1f else -1f
                if (i % 3 == 0) {
                    propList.add(SceneryProp(PropKind.GRANDSTAND, side * 16.5f, z, 1f, 4.2f, 12f, color = 0xFF315B83L, secondaryColor = 0xFF9B3E36L))
                } else {
                    propList.add(SceneryProp(PropKind.BAOBAB, side * 20f, z, 1.0f, 6.0f, 3.4f, color = 0xFF725039L, secondaryColor = 0xFF657744L))
                }
                propList.add(SceneryProp(PropKind.FLAG, side * 9.5f, z, 1f, 5.0f, 1.6f, color = if (i % 3 == 0) 0xFF168348L else if (i % 3 == 1) 0xFFEDC341L else 0xFFD43B32L))
                // Overhead avenue street lamps flanking the 400m drag strip
                propList.add(SceneryProp(PropKind.STREET_LAMP, side * 11.2f, z + 6f, 1f, 6.4f, 1.2f, color = 0xFFFFE59AL))
            }
            // Iconic Sudano-Sahelian backdrop towers near start/finish
            propList.add(SceneryProp(PropKind.MOSQUE_TOWER, -24f, -415f, 1.1f, 11.5f, 6.8f, color = 0xFFC79B68L, secondaryColor = 0xFF5A3F2AL))
            propList.add(SceneryProp(PropKind.MOSQUE_TOWER, 26f, -385f, 1.0f, 9.8f, 6.2f, color = 0xFFB88856L, secondaryColor = 0xFF523824L))
            // Horizon ridges behind finish
            for (i in -5..5) {
                propList.add(SceneryProp(PropKind.RIDGE, i * 42f, -520f, 1f, 22f + rand() * 14f, 38f, color = 0xFF916B4AL))
            }
        } else {
            // Jump Ramps placed on circuits (extra on desert / sahel / long for Air Time challenge)
            val rampTs = when (config.id) {
                "desert" -> listOf(0.11f, 0.27f, 0.44f, 0.62f, 0.80f)
                "sahel" -> listOf(0.16f, 0.48f, 0.78f)
                "long" -> listOf(0.12f, 0.34f, 0.58f, 0.82f)
                "asphalt" -> listOf(0.24f, 0.68f)
                else -> emptyList()
            }
            for (rt in rampTs) {
                val rs = sampleAt(rt)
                rampList.add(JumpRamp(rs.x, rs.z, rs.tx, rs.tz, rs.sx, rs.sz, width = 5.8f, length = 9.0f, height = 1.8f, t = rt))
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
                propList.add(SceneryProp(PropKind.BUILDING, p.x, p.z, 1f, h, w, color = facadeColors[i % facadeColors.size], secondaryColor = if (urban) 0xFF456477L else 0xFF8E7358L))
            }

            // Baobabs
            val trunkColors = listOf(0xFF725039L, 0xFF80583BL, 0xFF62452FL)
            val crownColors = listOf(0xFF657744L, 0xFF78864BL, 0xFF8B8A4BL)
            for (i in 0 until 20) {
                val t = (i / 20f + rand() * 0.03f) % 1f
                val side = if (i % 2 == 1) 1f else -1f
                val p = sideAt(t, side, 20f + rand() * 20f)
                val s = 0.85f + rand() * 0.55f
                propList.add(SceneryProp(PropKind.BAOBAB, p.x, p.z, s, 5.6f * s, 3.2f * s, color = trunkColors[i % trunkColors.size], secondaryColor = crownColors[i % crownColors.size]))
                obsList.add(ObstacleCollider(p.x, p.z, 1.05f * s, "arbre"))
            }

            // Acacias & rocks
            for (i in 0 until 32) {
                val t = (rand() + i * 0.031f) % 1f
                val side = if (rand() < 0.5f) -1f else 1f
                val p = sideAt(t, side, 15f + rand() * 24f)
                if (rand() < 0.6f) {
                    val s = 0.65f + rand() * 0.7f
                    propList.add(SceneryProp(PropKind.ACACIA, p.x, p.z, s, 3.6f * s, 3.8f * s, color = 0xFF55402AL, secondaryColor = 0xFF3C5831L))
                    obsList.add(ObstacleCollider(p.x, p.z, 0.9f * s, "arbre"))
                } else {
                    val s = 0.8f + rand() * 1.4f
                    propList.add(SceneryProp(PropKind.ROCK, p.x, p.z, s, 0.9f * s, 1.6f * s, color = 0xFF9A7957L))
                    obsList.add(ObstacleCollider(p.x, p.z, 0.7f * s, "rocher"))
                }
            }

            // Sahelian huts
            for (i in 0 until 7) {
                val t = (0.12f + i * 0.11f) % 1f
                val side = if (i % 2 == 0) 1f else -1f
                for (j in 0 until 2) {
                    val p = sideAt(t, side, 25f + j * 6.5f)
                    val h = 2.6f + rand() * 1.1f
                    propList.add(SceneryProp(PropKind.HUT, p.x, p.z, 1f, h, 3.8f, color = 0xFFC49A68L, secondaryColor = 0xFF60442EL))
                    obsList.add(ObstacleCollider(p.x, p.z, 2.0f, "habitation"))
                }
            }

            // Sponsor boards
            val sponsors = listOf(
                Triple("EURO RALLY PRO", "BURKINA MOTORSPORT", 0xFFD9A93EL),
                Triple("SAHEL ENERGY", "POWER YOUR RACE", 0xFFDF6B35L),
                Triple("OUAGA RACING", "SPEED & PASSION", 0xFF3188BDL),
                Triple("EURO GARAGE", "TUNING & WRAPS", 0xFF39A66DL),
                Triple("BURKINA GP", "RACE WEEKEND", 0xFFB54B45L)
            )
            for (i in 0 until 14) {
                val t = (0.035f + i * 0.068f) % 1f
                val side = if (i % 2 == 1) 1f else -1f
                val p = sideAt(t, side, 10.8f)
                val s = sampleAt(t)
                val sp = sponsors[i % sponsors.size]
                propList.add(SceneryProp(PropKind.SPONSOR, p.x, p.z, 1f, 3.2f, 6.2f, atan2(-s.tx, -s.tz), sp.third, label = sp.first, subLabel = sp.second))
            }

            // Flags
            for (i in 0 until 16) {
                val t = (0.02f + i * 0.061f) % 1f
                val side = if (i % 2 == 1) 1f else -1f
                val p = sideAt(t, side, 8.9f)
                propList.add(SceneryProp(PropKind.FLAG, p.x, p.z, 1f, 4.8f, 1.6f, color = if (i % 3 == 0) 0xFF168348L else if (i % 3 == 1) 0xFFEDC341L else 0xFFD43B32L))
            }

            // Podium & grandstand
            val pod = sideAt(0.018f, 1f, 17f)
            propList.add(SceneryProp(PropKind.PODIUM, pod.x, pod.z, 1f, 3.0f, 6.4f, color = 0xFFE3B343L))
            val stand = sideAt(0.032f, -1f, 17f)
            propList.add(SceneryProp(PropKind.GRANDSTAND, stand.x, stand.z, 1f, 4.2f, 12f, color = 0xFF315B83L, secondaryColor = 0xFF9B3E36L))
            val stand2 = sideAt(0.51f, 1f, 16f)
            propList.add(SceneryProp(PropKind.GRANDSTAND, stand2.x, stand2.z, 1f, 4.0f, 11f, color = 0xFF168348L, secondaryColor = 0xFFE3B343L))

            // Iconic Sudano-Sahelian banco towers (inspired by Bobo-Dioulasso architecture)
            for (mt in listOf(0.19f, 0.67f)) {
                val mp = sideAt(mt, 1f, 36f)
                propList.add(SceneryProp(PropKind.MOSQUE_TOWER, mp.x, mp.z, 1f, 10.5f, 6.2f, color = 0xFFC59663L, secondaryColor = 0xFF563B26L))
            }

            // Colorful Burkinabe market stalls along village edges
            val stallColors = listOf(0xFF168348L, 0xFFEDC341L, 0xFFD43B32L, 0xFF2874C7L)
            for (i in 0 until 8) {
                val t = (0.09f + i * 0.115f) % 1f
                val side = if (i % 2 == 0) -1f else 1f
                val sp = sideAt(t, side, 16.5f)
                propList.add(SceneryProp(PropKind.MARKET_STALL, sp.x, sp.z, 1f, 2.7f, 4.2f, color = stallColors[i % stallColors.size], secondaryColor = 0xFF8C5B35L))
            }

            // Street lamps along asphalt circuits
            if (urban) {
                for (i in 0 until 18) {
                    val t = (i / 18f) % 1f
                    val side = if (i % 2 == 0) 1f else -1f
                    val lp = sideAt(t, side, 9.6f)
                    propList.add(SceneryProp(PropKind.STREET_LAMP, lp.x, lp.z, 1f, 6.2f, 1.1f, color = 0xFFFFE59AL))
                }
            }

            // Savannah palms & golden grass tufts bordering the road
            for (i in 0 until 16) {
                val t = (i / 16f + rand() * 0.04f) % 1f
                val side = if (i % 2 == 0) -1f else 1f
                val pp = sideAt(t, side, 18f + rand() * 14f)
                val s = 0.85f + rand() * 0.45f
                propList.add(SceneryProp(PropKind.SAVANNAH_PALM, pp.x, pp.z, s, 6.8f * s, 3.6f * s, color = 0xFF6B4C32L, secondaryColor = 0xFF3F6A34L))
            }
            for (i in 0 until 36) {
                val t = (i / 36f + rand() * 0.02f) % 1f
                val side = if (rand() < 0.5f) -1f else 1f
                val gp = sideAt(t, side, 8.6f + rand() * 7f)
                propList.add(SceneryProp(PropKind.GRASS_TUFT, gp.x, gp.z, 1f, 0.8f + rand() * 0.5f, 1.6f + rand() * 0.9f, color = if (i % 2 == 0) 0xFF9E8A3CL else 0xFF6E7F39L))
            }

            // Distant ridges
            val ridgeColors = listOf(0xFF916B4AL, 0xFFA47B55L, 0xFF806447L, 0xFFB18A60L)
            for (i in 0 until 18) {
                val a = i / 18f * PI.toFloat() * 2f
                val rad = if (config.id == "long") 210f else 175f
                propList.add(SceneryProp(PropKind.RIDGE, sin(a) * rad, cos(a) * rad * 0.8f, 1f, 14f + rand() * 18f, 22f + rand() * 20f, color = ridgeColors[i % ridgeColors.size]))
            }
        }

        props = propList
        obstacles = obsList
        ramps = rampList
    }

    fun sampleAt(t: Float): TrackSample {
        if (isStraightDrag) {
            val clamped = t.coerceIn(0f, 1f)
            return TrackSample(0f, -clamped * 460f, 0f, -1f, 1f, 0f, clamped)
        }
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

    fun findClosest(x: Float, z: Float, hintT: Float = -1f): Triple<Int, Float, Float> {
        if (isStraightDrag) {
            val prog = (-z / 460f).coerceIn(0f, 1f)
            val idx = (prog * (pointCount - 1)).toInt()
            return Triple(idx, abs(x), x)
        }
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
