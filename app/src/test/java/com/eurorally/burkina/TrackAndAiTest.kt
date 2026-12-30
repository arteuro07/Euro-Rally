package com.eurorally.burkina

import com.eurorally.burkina.data.GameCatalog
import com.eurorally.burkina.engine.PropKind
import com.eurorally.burkina.engine.TrackData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class TrackAndAiTest {

    @Test
    fun allSixTracksGenerateValidGeometryCurvatureAndBurkinabeProps() {
        assertEquals(6, GameCatalog.TRACKS.size)
        val newPropsSeen = mutableSetOf<PropKind>()

        GameCatalog.TRACKS.forEach { config ->
            val track = TrackData(config)
            assertTrue("${config.id} should have samples", track.samples.size >= 200)
            assertTrue("${config.id} should have positive length", track.totalLength > 100f)
            assertTrue("${config.id} should have props", track.props.isNotEmpty())

            track.props.forEach { newPropsSeen.add(it.kind) }

            if (config.isStraightDrag) {
                assertTrue("Drag strip must have zero curvature", track.samples.all { abs(it.curvature) < 0.001f })
                assertTrue("Drag strip should be ~460m", track.totalLength in 400f..520f)
            } else {
                val maxCurvature = track.samples.maxOf { abs(it.curvature) }
                assertTrue("${config.id} should have corners with non-zero curvature ($maxCurvature)", maxCurvature > 0.005f)
                if (config.id != "drift") {
                    assertTrue("${config.id} should include jump ramps", track.ramps.isNotEmpty())
                } else {
                    assertTrue("drift dock stays clear of jump ramps for clean combos", track.ramps.isEmpty())
                }
            }

            // findClosest round-trip check
            val mid = track.sampleAt(0.5f)
            val closest = track.findClosest(mid.x, mid.z, 0.5f)
            assertTrue("Closest distance should be near road centerline", abs(closest.third) < 2.0f)
        }

        // Confirm enriched Burkinabè scenery props are actually spawned across tracks
        assertTrue(newPropsSeen.contains(PropKind.MOSQUE_TOWER))
        assertTrue(newPropsSeen.contains(PropKind.MARKET_STALL))
        assertTrue(newPropsSeen.contains(PropKind.STREET_LAMP))
        assertTrue(newPropsSeen.contains(PropKind.SAVANNAH_PALM))
        assertTrue(newPropsSeen.contains(PropKind.GRASS_TUFT))
        assertTrue(newPropsSeen.contains(PropKind.GRANDSTAND))
    }
}
