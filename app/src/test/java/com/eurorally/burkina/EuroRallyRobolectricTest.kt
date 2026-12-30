package com.eurorally.burkina

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.eurorally.burkina.data.CarPaint
import com.eurorally.burkina.data.GameCatalog
import com.eurorally.burkina.data.GameStorage
import com.eurorally.burkina.engine.ModelNormalization
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EuroRallyRobolectricTest {

    @Test
    fun appNameMatchesEuroRallyProBranding() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = context.getString(R.string.app_name)
        assertEquals("Euro Rally Pro", name)
    }

    @Test
    fun bundledShowroomAndAllCarGlbsHaveValidGlbV2Headers() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val assets = context.assets

        val showroomHeader = assets.open(GameCatalog.SHOWROOM_GLB_ASSET).use { stream ->
            ByteArray(24).also { stream.read(it) }
        }
        assertTrue("Showroom GLB must be valid GLB v2", ModelNormalization.isValidGlbHeader(showroomHeader))

        val testedPaths = mutableSetOf<String>()
        GameCatalog.CAR_SPECS.forEach { car ->
            if (testedPaths.add(car.glbAssetPath)) {
                val header = assets.open(car.glbAssetPath).use { stream ->
                    ByteArray(24).also { stream.read(it) }
                }
                assertTrue("Car GLB ${car.glbAssetPath} must be valid GLB v2", ModelNormalization.isValidGlbHeader(header))
            }
        }
        assertEquals(12, testedPaths.size)
    }

    @Test
    fun storageRoundTripsEconomyUpgradesPaintsAndAirTimes() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = GameStorage(context)
        storage.resetAll()

        val initial = storage.loadGarage()
        assertEquals(6000, initial.cash)
        assertEquals(40, initial.gold)

        val updated = initial.copy(
            cash = 14500,
            gold = 125,
            unlockedSpoilers = initial.unlockedSpoilers + "gt",
            unlockedWraps = initial.unlockedWraps + "sahel",
            selected = "bolide",
            levels = mapOf("skyline" to mapOf("chassis" to 3, "engine" to 2)),
            paints = mapOf("skyline" to CarPaint(color = "#E33D32", finish = "matte", wrapId = "sahel", spoilerId = "gt"))
        )
        storage.saveGarage(updated)

        val reloaded = storage.loadGarage()
        assertEquals(14500, reloaded.cash)
        assertEquals(125, reloaded.gold)
        assertTrue(reloaded.unlockedSpoilers.contains("gt"))
        assertTrue(reloaded.unlockedWraps.contains("sahel"))
        assertEquals(3, reloaded.levels["skyline"]?.get("chassis"))
        assertEquals("matte", reloaded.paints["skyline"]?.finish)

        val career = storage.loadCareer().copy(bestAirTimes = mapOf("desert" to 4.8))
        storage.saveCareer(career)
        assertEquals(4.8, storage.loadCareer().bestAirTimes["desert"] ?: 0.0, 0.001)

        storage.resetAll()
        assertEquals(6000, storage.loadGarage().cash)
    }
}
