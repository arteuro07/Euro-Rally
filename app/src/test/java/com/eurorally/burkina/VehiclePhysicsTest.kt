package com.eurorally.burkina

import com.eurorally.burkina.data.GameCatalog
import com.eurorally.burkina.data.GarageSave
import com.eurorally.burkina.engine.JumpRamp
import com.eurorally.burkina.engine.ObstacleCollider
import com.eurorally.burkina.engine.RaceInput
import com.eurorally.burkina.engine.RivalVehicle
import com.eurorally.burkina.engine.VehiclePhysics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VehiclePhysicsTest {

    private fun newPhysics(carId: String = "skyline"): VehiclePhysics {
        val stats = GameCatalog.computeStats(carId, GarageSave())
        return VehiclePhysics(stats).apply { reset(0f, 0f, 0f) }
    }

    @Test
    fun longitudinalWeightTransferShiftsRearwardOnThrottleAndForwardOnBrake() {
        val physics = newPhysics()

        repeat(90) {
            physics.step(
                input = RaceInput(throttle = 1f),
                dt = VehiclePhysics.FIXED_DT,
                isOffroad = false,
                rank = 1,
                isDragMode = false,
                isDriftMode = false,
                obstacles = emptyList(),
                rivals = emptyList(),
                ramps = emptyList()
            )
        }
        assertTrue("Car should accelerate forward", physics.forwardSpeed > 15f)
        val throttleFrontRatio = physics.frontWeightRatio
        assertTrue("Weight should shift rearward under throttle ($throttleFrontRatio)", throttleFrontRatio < 0.50f)

        repeat(35) {
            physics.step(
                input = RaceInput(brake = 1f),
                dt = VehiclePhysics.FIXED_DT,
                isOffroad = false,
                rank = 1,
                isDragMode = false,
                isDriftMode = false,
                obstacles = emptyList(),
                rivals = emptyList(),
                ramps = emptyList()
            )
        }
        assertTrue("Weight should shift forward under braking (${physics.frontWeightRatio} vs $throttleFrontRatio)", physics.frontWeightRatio > throttleFrontRatio)
    }

    @Test
    fun driftModeProducesSkidMarksLateralLoadAndComboScore() {
        val physics = newPhysics()
        physics.forwardSpeed = 28f

        repeat(60) {
            physics.step(
                input = RaceInput(throttle = 1f, steer = 1f, handbrake = it < 20),
                dt = VehiclePhysics.FIXED_DT,
                isOffroad = false,
                rank = 1,
                isDragMode = false,
                isDriftMode = true,
                obstacles = emptyList(),
                rivals = emptyList(),
                ramps = emptyList()
            )
        }

        assertTrue("Drift should accumulate score", physics.driftScore > 0f)
        assertTrue("Drift should leave skid marks", physics.skidMarks.isNotEmpty())
        assertTrue("Cornering should build lateral load transfer", kotlin.math.abs(physics.lateralLoadTransfer) > 0.05f)
    }

    @Test
    fun jumpRampLaunchesCarTracksAirTimeAndCompressesSuspensionOnLanding() {
        val physics = newPhysics()
        physics.reset(0f, 12f, 0f)
        physics.forwardSpeed = 38f
        val ramp = JumpRamp(
            x = 0f, z = 0f, tx = 0f, tz = -1f, sx = 1f, sz = 0f,
            width = 8f, length = 10f, height = 2.0f, t = 0.25f
        )

        var launched = false
        var landed = false
        var minLandingVel = 0f

        repeat(240) {
            physics.step(
                input = RaceInput(throttle = 1f),
                dt = VehiclePhysics.FIXED_DT,
                isOffroad = false,
                rank = 1,
                isDragMode = false,
                isDriftMode = false,
                obstacles = emptyList(),
                rivals = emptyList(),
                ramps = listOf(ramp)
            )
            if (physics.justLaunchedJump) launched = true
            if (physics.justLanded) {
                landed = true
                minLandingVel = physics.suspensionVel
            }
        }

        assertTrue("Ramp should launch the car", launched)
        assertTrue("Car should land back on ground", landed)
        assertTrue("Air time should be tracked", physics.airTimeTotal > 0.3f)
        assertTrue("Landing should compress suspension downward ($minLandingVel)", minLandingVel < -0.2f)
    }

    @Test
    fun dragLaunchBoostAndCollisionsStayNumericallyStable() {
        val physics = newPhysics("bolide")
        physics.applyLaunchBoost("PERFECT LAUNCH")
        assertTrue("Perfect launch should give immediate speed", physics.forwardSpeed > 12f)
        assertEquals("PERFECT LAUNCH!", physics.dragTiming)

        val obstacle = ObstacleCollider(x = 0f, z = -2f, radius = 1.0f, type = "rock")
        val rival = RivalVehicle(
            index = 0, name = "Rival", carId = "bmw_m8", color = 0xFF2874C7L,
            progress = 0.1f, lateralOffset = 0f, targetOffset = 0f,
            x = 0.4f, z = -1.5f, yaw = 0f, speed = 15f, forwardSpeed = 15f
        )

        repeat(90) {
            physics.step(
                input = RaceInput(throttle = 1f, nitro = true),
                dt = VehiclePhysics.FIXED_DT,
                isOffroad = true,
                rank = 2,
                isDragMode = false,
                isDriftMode = false,
                obstacles = listOf(obstacle),
                rivals = listOf(rival),
                ramps = emptyList()
            )
            assertTrue("X must be finite", physics.x.isFinite())
            assertTrue("Z must be finite", physics.z.isFinite())
            assertTrue("Y must be finite", physics.y.isFinite())
            assertTrue("Speed must be finite", physics.forwardSpeed.isFinite())
            assertTrue("Yaw must be finite", physics.yaw.isFinite())
            assertTrue("Heave must stay bounded", physics.suspensionHeave in -0.25f..0.25f)
        }
    }
}
