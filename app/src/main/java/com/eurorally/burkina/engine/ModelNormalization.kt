package com.eurorally.burkina.engine

import kotlin.math.abs
import kotlin.math.max

enum class MaterialRole {
    BODY_PAINT,
    RIM,
    GLASS,
    PRESERVE
}

data class NormalizedTransform(
    val scale: Float,
    val translateX: Float,
    val translateY: Float,
    val translateZ: Float,
    val autoAlignYawDeg: Float
)

/**
 * Pure Kotlin helper for normalizing arbitrary glTF/GLB bounding boxes
 * and classifying vehicle materials for live paint/rim/tint customization.
 */
object ModelNormalization {

    fun computeCarTransform(
        centerX: Float,
        centerY: Float,
        centerZ: Float,
        halfExtentX: Float,
        halfExtentY: Float,
        halfExtentZ: Float,
        targetLengthMeters: Float,
        extraYawOffsetDeg: Float = 0f
    ): NormalizedTransform {
        val sizeX = max(0.001f, halfExtentX * 2f)
        val sizeY = max(0.001f, halfExtentY * 2f)
        val sizeZ = max(0.001f, halfExtentZ * 2f)
        val longest = max(sizeX, sizeZ)
        val scale = (targetLengthMeters / longest).coerceIn(0.0001f, 1000f)

        // Most exported car GLBs face along Z; rotate 90 deg only when X is the longest axis
        val autoAlign = if (sizeX > sizeZ * 1.15f) 90f else 0f
        val yawDeg = autoAlign + extraYawOffsetDeg

        val minY = centerY - halfExtentY
        return NormalizedTransform(
            scale = scale,
            translateX = -centerX * scale,
            translateY = -minY * scale,
            translateZ = -centerZ * scale,
            autoAlignYawDeg = yawDeg
        )
    }

    fun computeShowroomTransform(
        centerX: Float,
        centerY: Float,
        centerZ: Float,
        halfExtentX: Float,
        halfExtentY: Float,
        halfExtentZ: Float,
        targetSpanMeters: Float = 26f
    ): NormalizedTransform {
        val sizeX = max(0.001f, halfExtentX * 2f)
        val sizeZ = max(0.001f, halfExtentZ * 2f)
        val span = max(sizeX, sizeZ)
        val scale = (targetSpanMeters / span).coerceIn(0.0001f, 100f)
        val minY = centerY - halfExtentY
        return NormalizedTransform(
            scale = scale,
            translateX = -centerX * scale,
            translateY = -minY * scale - 0.06f,
            translateZ = -centerZ * scale,
            autoAlignYawDeg = 0f
        )
    }

    fun classifyMaterial(rawName: String?): MaterialRole {
        val name = rawName?.trim()?.lowercase().orEmpty()
        if (name.isEmpty()) return MaterialRole.PRESERVE

        // Never tint tires, brakes, lights, chrome, carbon, interior, badges
        if (name.contains("tire") || name.contains("sidewall") || name.contains("brake") ||
            name.contains("disc") || name.contains("caliper") || name.contains("calliper") ||
            name.contains("logo") || name.contains("badge") || name.contains("emblem") ||
            name.contains("steering") || name.contains("engine") || name.contains("interior") ||
            name.contains("headlight") || name.contains("taillight") || name.contains("turn") ||
            name.contains("light") || name.contains("lamp") || name.contains("carbon") ||
            name.contains("grille") || name.contains("hangar") || name.contains("plastic") ||
            name.contains("chrome") || name.contains("chrom") || name.contains("mirror") ||
            name.contains("miror") || name.contains("exhaust") || name.contains("focus") ||
            name.contains("print") || name.contains("plate")
        ) {
            return MaterialRole.PRESERVE
        }

        // Rims / Wheels (check before generic 'black'/'metal' exclusions so disk_paint_black & RIMS_BLACK work)
        if (name.contains("disk_paint") || name.contains("rim") || name.contains("wheel")) {
            return MaterialRole.RIM
        }

        if (name.contains("black") || name.contains("alium") || name.contains("steel") || name.contains("metal")) {
            return MaterialRole.PRESERVE
        }

        // Glass / Windows
        if (name.contains("window") || name.contains("windshiled") || name.contains("glace") ||
            (name.contains("glass") && !name.contains("red_glass") && !name.contains("tail_glass"))
        ) {
            return MaterialRole.GLASS
        }

        // Body paint
        if (name.contains("paint") || name.contains("carosserie") ||
            name == "body" || name.startsWith("body_") || name.contains("coloured") ||
            name.contains("colors__") || name.contains("remap__prim")
        ) {
            return MaterialRole.BODY_PAINT
        }

        return MaterialRole.PRESERVE
    }

    /** Parses a #RRGGBB hex string into linear RGB floats in 0..1 */
    fun hexToRgb(hex: String, fallback: Int = 0xD9A83F): FloatArray {
        val rgb = runCatching {
            val clean = hex.trim().removePrefix("#")
            clean.take(6).toInt(16)
        }.getOrDefault(fallback)
        return floatArrayOf(
            ((rgb shr 16) and 0xFF) / 255f,
            ((rgb shr 8) and 0xFF) / 255f,
            (rgb and 0xFF) / 255f
        )
    }

    fun isValidGlbHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 20) return false
        val magic = (bytes[0].toInt() and 0xFF) or
            ((bytes[1].toInt() and 0xFF) shl 8) or
            ((bytes[2].toInt() and 0xFF) shl 16) or
            ((bytes[3].toInt() and 0xFF) shl 24)
        val version = (bytes[4].toInt() and 0xFF) or
            ((bytes[5].toInt() and 0xFF) shl 8) or
            ((bytes[6].toInt() and 0xFF) shl 16) or
            ((bytes[7].toInt() and 0xFF) shl 24)
        // ASCII "glTF" == 0x46546C67, version == 2
        return magic == 0x46546C67 && version == 2 && abs(bytes.size) > 20
    }
}
