package com.eurorally.burkina

import com.eurorally.burkina.data.CarClass
import com.eurorally.burkina.data.GameCatalog
import com.eurorally.burkina.data.GarageSave
import com.eurorally.burkina.engine.MaterialRole
import com.eurorally.burkina.engine.ModelNormalization
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AssetCatalogTest {

    @Test
    fun allSixteenVehiclesHaveUniqueIdsAndOptimizedGlbPaths() {
        val cars = GameCatalog.CAR_SPECS
        assertEquals(16, cars.size)
        assertEquals(16, cars.map { it.id }.distinct().size)

        val classesPresent = cars.map { it.carClass }.toSet()
        assertEquals(CarClass.entries.toSet(), classesPresent)

        cars.forEach { car ->
            assertTrue("Car ${car.id} missing GLB path", car.glbAssetPath.endsWith(".meshopt.glb"))
            assertTrue("Car ${car.id} invalid length", car.modelLengthMeters in 4.0f..5.5f)
        }

        val uniqueGlbs = cars.map { it.glbAssetPath }.distinct()
        assertEquals(12, uniqueGlbs.size)
        val sharedCount = cars.count { it.isSharedChassis }
        assertEquals(4, sharedCount)
    }

    @Test
    fun modelNormalizationCentersAndGroundsVehicles() {
        // Long Z-axis vehicle in cm units (470 cm -> 4.70 m)
        val zCar = ModelNormalization.computeCarTransform(
            centerX = 10f, centerY = 75f, centerZ = -20f,
            halfExtentX = 95f, halfExtentY = 75f, halfExtentZ = 235f,
            targetLengthMeters = 4.7f
        )
        assertEquals(0.01f, zCar.scale, 0.0001f)
        assertEquals(0f, zCar.translateY, 0.001f)
        assertEquals(0f, zCar.autoAlignYawDeg, 0.001f)

        // Wide X-axis vehicle should auto-rotate 90 degrees
        val xCar = ModelNormalization.computeCarTransform(
            centerX = 0f, centerY = 0.65f, centerZ = 0f,
            halfExtentX = 2.4f, halfExtentY = 0.65f, halfExtentZ = 1.0f,
            targetLengthMeters = 4.8f
        )
        assertEquals(1.0f, xCar.scale, 0.001f)
        assertEquals(90f, xCar.autoAlignYawDeg, 0.001f)

        // Showroom normalization scales large garage coordinates to ~26m
        val showroom = ModelNormalization.computeShowroomTransform(
            centerX = 0f, centerY = 1600f, centerZ = 0f,
            halfExtentX = 4150f, halfExtentY = 1680f, halfExtentZ = 6287f,
            targetSpanMeters = 26f
        )
        assertTrue(showroom.scale in 0.001f..0.005f)
    }

    @Test
    fun materialClassificationProtectsTiresAndBadgesWhileAllowingPaint() {
        assertEquals(MaterialRole.BODY_PAINT, ModelNormalization.classifyMaterial("Bugatti_X16_2024Paint_Material"))
        assertEquals(MaterialRole.BODY_PAINT, ModelNormalization.classifyMaterial("body_paint"))
        assertEquals(MaterialRole.BODY_PAINT, ModelNormalization.classifyMaterial("Carosserie"))
        assertEquals(MaterialRole.RIM, ModelNormalization.classifyMaterial("disk_paint_black"))
        assertEquals(MaterialRole.RIM, ModelNormalization.classifyMaterial("Wheels"))
        assertEquals(MaterialRole.GLASS, ModelNormalization.classifyMaterial("glasswindshiled"))
        assertEquals(MaterialRole.GLASS, ModelNormalization.classifyMaterial("Window"))
        assertEquals(MaterialRole.PRESERVE, ModelNormalization.classifyMaterial("tire_sidewall"))
        assertEquals(MaterialRole.PRESERVE, ModelNormalization.classifyMaterial("carbon_interior"))
        assertEquals(MaterialRole.PRESERVE, ModelNormalization.classifyMaterial("headlight_glass"))
        assertEquals(MaterialRole.PRESERVE, ModelNormalization.classifyMaterial("brake_caliper"))
    }

    @Test
    fun glbHeaderValidationAndHexParsingWorkCorrectly() {
        val rgb = ModelNormalization.hexToRgb("#FF8000")
        assertEquals(1f, rgb[0], 0.01f)
        assertEquals(0.5f, rgb[1], 0.01f)
        assertEquals(0f, rgb[2], 0.01f)

        val validHeader = ByteArray(24).apply {
            this[0] = 'g'.code.toByte()
            this[1] = 'l'.code.toByte()
            this[2] = 'T'.code.toByte()
            this[3] = 'F'.code.toByte()
            this[4] = 2
        }
        assertTrue(ModelNormalization.isValidGlbHeader(validHeader))
        assertFalse(ModelNormalization.isValidGlbHeader(ByteArray(8)))
    }

    @Test
    fun chassisAndTuningUpgradesChangeRealStatsAndRewardsScale() {
        val stockSave = GarageSave(levels = emptyMap())
        val tunedSave = GarageSave(
            levels = mapOf(
                "skyline" to mapOf(
                    "engine" to 5,
                    "turbo" to 5,
                    "gearbox" to 5,
                    "tires" to 5,
                    "chassis" to 5,
                    "nitro" to 5
                )
            )
        )
        val stock = GameCatalog.computeStats("skyline", stockSave)
        val tuned = GameCatalog.computeStats("skyline", tunedSave)

        assertTrue(tuned.maxSpeed > stock.maxSpeed * 1.2f)
        assertTrue(tuned.acceleration > stock.acceleration * 1.3f)
        assertTrue(tuned.grip > stock.grip * 1.35f)
        assertTrue(tuned.mass < stock.mass)
        assertTrue(tuned.steering > stock.steering)
        assertTrue(tuned.offroadDrag < stock.offroadDrag)
        assertTrue(tuned.damageResistance < stock.damageResistance)
        assertTrue(tuned.nitroCapacity > stock.nitroCapacity * 1.5f)
        assertTrue(tuned.prRating > stock.prRating)

        assertTrue(GameCatalog.raceRewardCash(1, "street") > GameCatalog.raceRewardCash(4, "street"))
        assertEquals(10, GameCatalog.raceRewardGold(1, "street", true))
        assertEquals(2, GameCatalog.raceRewardGold(4, "street", false))
    }
}
