package com.eurorally.burkina.engine

import com.eurorally.burkina.data.ComputedCarStats
import kotlin.math.*

data class RaceInput(
    val throttle: Float = 0f,
    val brake: Float = 0f,
    val steer: Float = 0f,
    val handbrake: Boolean = false,
    val nitro: Boolean = false,
    val shiftPressed: Boolean = false
)

data class RivalVehicle(
    val index: Int,
    val name: String,
    val carId: String,
    val color: Long,
    var progress: Float,
    var lateralOffset: Float,
    var targetOffset: Float,
    var x: Float = 0f,
    var z: Float = 0f,
    var yaw: Float = 0f,
    var speed: Float = 0f,
    var forwardSpeed: Float = 0f,
    var lateralSpeed: Float = 0f,
    val mass: Float = 1450f,
    var paceFactor: Float = 1f,
    var laneTimer: Float = 0f,
    var lap: Int = 1
)

class VehiclePhysics(val stats: ComputedCarStats) {
    var x = 0f
    var z = 0f
    var yaw = 0f
    var forwardSpeed = 0f
    var lateralSpeed = 0f
    var gear = 1
    var rpm = 1000f
    var nitro = stats.nitroCapacity
    var nitroActive = false
    var isDrifting = false
    var driftAngle = 0f
    var driftScore = 0f
    var driftCombo = 1f
    var comboHold = 0f
    var driftHold = 0f
    var lastOvertake = 0f
    var previousRank = 4
    var impactForce = 0f
    var dragTiming = ""
    var visualRoll = 0f
    var visualPitch = 0f
    var wheelRotation = 0f
    var steeringVisual = 0f
    var offroad = false
    var damage = 0f
    private var shiftHeld = false
    private var recoveryTime = 0f
    private var stuckTime = 0f
    private var lastCheckX = 0f
    private var lastCheckZ = 0f
    private var hasLastCheck = false
    private var accumulator = 0f

    private val ratios = floatArrayOf(0f, 3.15f, 2.15f, 1.55f, 1.18f, 0.94f, 0.78f)
    private val torqueCurve = floatArrayOf(0f, 1.38f, 1.18f, 1.0f, 0.88f, 0.78f, 0.70f)
    private val redline = 7500f

    fun reset(startX: Float, startZ: Float, startYaw: Float) {
        x = startX
        z = startZ
        yaw = startYaw
        forwardSpeed = 0f
        lateralSpeed = 0f
        gear = 1
        rpm = 1000f
        nitro = stats.nitroCapacity
        nitroActive = false
        isDrifting = false
        driftAngle = 0f
        driftScore = 0f
        driftCombo = 1f
        comboHold = 0f
        driftHold = 0f
        lastOvertake = 0f
        previousRank = 4
        impactForce = 0f
        dragTiming = ""
        visualRoll = 0f
        visualPitch = 0f
        wheelRotation = 0f
        steeringVisual = 0f
        offroad = false
        damage = 0f
        shiftHeld = false
        recoveryTime = 0f
        stuckTime = 0f
        hasLastCheck = false
        accumulator = 0f
    }

    fun step(
        input: RaceInput,
        dt: Float,
        isOffroad: Boolean,
        rank: Int,
        isDragMode: Boolean,
        obstacles: List<ObstacleCollider>,
        rivals: List<RivalVehicle>
    ): Float {
        accumulator += dt.coerceIn(0f, 0.05f)
        var maxImpact = 0f
        var count = 0
        while (accumulator >= FIXED_DT && count < 4) {
            val hit = tick(input, FIXED_DT, isOffroad, rank, isDragMode, obstacles, rivals)
            if (hit > maxImpact) maxImpact = hit
            accumulator -= FIXED_DT
            count++
        }
        if (count == 4 && accumulator > FIXED_DT * 4f) accumulator = 0f
        impactForce = maxImpact
        return maxImpact
    }

    private fun tick(
        input: RaceInput,
        dt: Float,
        isOffroad: Boolean,
        rank: Int,
        isDragMode: Boolean,
        obstacles: List<ObstacleCollider>,
        rivals: List<RivalVehicle>
    ): Float {
        val throttle = input.throttle.coerceIn(0f, 1f)
        val brake = input.brake.coerceIn(0f, 1f)
        val steer = input.steer.coerceIn(-1f, 1f)
        val hand = input.handbrake
        offroad = isOffroad
        steeringVisual = damp(steeringVisual, steer, 10f, dt)

        val speed = abs(forwardSpeed)
        val ratio = ratios[gear]
        val wheelRpm = speed * 60f / (2f * PI.toFloat() * 0.34f) * ratio * 3.45f
        val targetRpm = (1000f + wheelRpm).coerceIn(1000f, redline)
        rpm = damp(
            rpm,
            max(1000f, if (throttle > 0f) targetRpm else 1000f + speed * 95f),
            if (throttle > 0f) 7f else 3f,
            dt
        )

        if (isDragMode) {
            val justPressed = input.shiftPressed && !shiftHeld
            shiftHeld = input.shiftPressed
            if (justPressed) {
                dragTiming = when {
                    gear == 1 && rpm < 3000f -> "LAUNCH"
                    abs(rpm - 6100f) <= 280f -> {
                        if (gear < 6) {
                            gear++
                            rpm = max(1000f, rpm * 0.72f)
                        }
                        forwardSpeed += 2.2f
                        "PERFECT SHIFT"
                    }
                    abs(rpm - 6100f) <= 900f -> {
                        if (gear < 6) {
                            gear++
                            rpm = max(1000f, rpm * 0.74f)
                        }
                        forwardSpeed += 0.9f
                        "GOOD"
                    }
                    else -> {
                        if (gear < 6) {
                            gear++
                            rpm = max(1000f, rpm * 0.78f)
                        }
                        "MISSED"
                    }
                }
            }
        } else {
            shiftHeld = input.shiftPressed
            if (rpm > 6900f && gear < 6) {
                gear++
                rpm *= 0.69f
            }
            if (rpm < 1850f && gear > 1 && speed > 7f) {
                gear--
                rpm *= 1.22f
            }
        }

        val torque = torqueCurve[gear]
        val band = ((rpm - 1000f) / 6500f).coerceIn(0f, 1f)
        val curve = 0.72f + 0.38f * sin(PI.toFloat() * (0.12f + band * 0.72f))
        val offAccel = if (offroad) (1f - stats.offroadDrag * 0.24f).coerceIn(0.48f, 0.94f) else 1f
        val offTop = if (offroad) (1f - stats.offroadDrag * 0.18f).coerceIn(0.58f, 0.96f) else 1f

        // Drift & nitro step (from driftNitro.js)
        val slip = atan2(lateralSpeed, max(1f, speed))
        val slipAbs = abs(slip)
        val steeringIntent = abs(steer) > 0.08f && speed > 7f
        val handbrakeEntry = hand && steeringIntent
        val brakeEntry = brake > 0f && abs(steer) > 0.16f && speed > 10f
        val naturalEntry = speed > 16f && abs(steer) > 0.28f && slipAbs > 0.095f
        driftHold = if (handbrakeEntry || brakeEntry) 0.32f else max(0f, driftHold - dt)
        val continuing = isDrifting && (handbrakeEntry || brakeEntry || naturalEntry || slipAbs > 0.085f || (driftHold > 0f && slipAbs > 0.065f))
        isDrifting = speed > 8f && (handbrakeEntry || brakeEntry || naturalEntry || continuing)
        driftAngle = slipAbs * 180f / PI.toFloat()

        if (isDrifting) {
            val intensity = ((slipAbs - 0.055f) * 2.8f + abs(steer) * 0.3f).coerceIn(0.12f, 1f)
            driftCombo = min(5f, driftCombo + dt * 0.7f)
            driftScore += intensity * speed * dt * 5.4f * driftCombo
            comboHold = 1.05f
            nitro += dt * (5f + intensity * 4.5f)
        } else {
            comboHold = max(0f, comboHold - dt)
            if (comboHold == 0f) driftCombo = max(1f, driftCombo - dt * 1.8f)
        }

        if (speed > stats.maxSpeed * 0.68f && !offroad) {
            nitro += dt * 2.2f
        }
        if (rank < previousRank && lastOvertake <= 0f) {
            nitro += 8f
            lastOvertake = 0.8f
        }
        previousRank = rank
        lastOvertake = max(0f, lastOvertake - dt)
        nitro = nitro.coerceIn(0f, stats.nitroCapacity)
        nitroActive = input.nitro && nitro > 1f
        if (nitroActive) {
            nitro = max(0f, nitro - dt * 25f)
        }

        val accel = stats.acceleration * 0.42f * torque * curve * offAccel *
            (if (nitroActive) stats.nitroPower else 1f) * throttle
        val brakeForce = stats.braking * 0.55f * brake

        if (brake > 0f && forwardSpeed > 0.6f) {
            forwardSpeed = max(0f, forwardSpeed - brakeForce * dt)
        } else if (brake > 0f && forwardSpeed <= 0.6f) {
            forwardSpeed = max(-9f, forwardSpeed - stats.acceleration * 0.2f * dt)
        } else if (throttle > 0f) {
            forwardSpeed += accel * dt
        } else {
            forwardSpeed *= exp(-0.22f * dt)
        }

        val topLimit = stats.maxSpeed * offTop * (if (nitroActive) 1.2f else 1f)
        forwardSpeed = forwardSpeed.coerceIn(-9f, topLimit)

        val speedFactor = (speed / max(1f, stats.maxSpeed)).coerceIn(0f, 1.25f)
        val steerGain = (stats.steering * 0.04f * (0.62f + speedFactor * 1.05f) *
            (if (hand) 1.08f else 1f) * (if (isDrifting) 1.16f else 1f)).coerceIn(0.35f, 1.5f)
        yaw = wrapAngle(yaw - steerGain * steer * dt * (if (forwardSpeed < 0f) -0.65f else 1f))

        val grip = stats.grip * (if (offroad) 0.72f else 1f) * (if (isDrifting) 0.42f else 1f)
        val latTarget = steer * speed * (if (isDrifting) 0.24f else 0.14f)
        lateralSpeed = damp(lateralSpeed, latTarget, grip * (if (isDrifting) 2.4f else 5.2f), dt)
        lateralSpeed *= exp(-(if (offroad) 0.55f else if (isDrifting) 0.22f else 0.12f) * dt)

        val fx = -sin(yaw)
        val fz = -cos(yaw)
        val rx = cos(yaw)
        val rz = -sin(yaw)
        x += (fx * forwardSpeed + rx * lateralSpeed) * dt
        z += (fz * forwardSpeed + rz * lateralSpeed) * dt
        wheelRotation += forwardSpeed * dt * 2.2f

        visualRoll = damp(visualRoll, -steer * (if (isDrifting) 0.19f else 0.15f) - lateralSpeed * (if (isDrifting) 0.016f else 0.012f), if (isDrifting) 7f else 5f, dt)
        visualPitch = damp(visualPitch, brake * 0.06f - throttle * 0.035f, 6f, dt)

        var maxHit = 0f
        // Obstacle collisions
        for (o in obstacles) {
            val dx = x - o.x
            val dz = z - o.z
            val dist = hypot(dx, dz)
            val limit = max(0.3f, o.radius) + 1.25f
            if (dist < limit && dist > 1e-4f) {
                val nx = dx / dist
                val nz = dz / dist
                val pen = limit - dist
                x += nx * (pen + 0.035f)
                z += nz * (pen + 0.035f)
                val vx = fx * forwardSpeed + rx * lateralSpeed
                val vz = fz * forwardSpeed + rz * lateralSpeed
                val vn = vx * nx + vz * nz
                if (vn < 0f) {
                    val tx = -nz
                    val tz = nx
                    var tSpeed = vx * tx + vz * tz
                    val minSlide = abs(vn) * 0.42f
                    if (abs(tSpeed) < minSlide) {
                        val side = if (rx * tx + rz * tz >= 0f) 1f else -1f
                        tSpeed = side * minSlide
                    }
                    val outX = tx * tSpeed * 0.9f + nx * min(1.4f, -vn * 0.045f)
                    val outZ = tz * tSpeed * 0.9f + nz * min(1.4f, -vn * 0.045f)
                    forwardSpeed = outX * fx + outZ * fz
                    lateralSpeed = outX * rx + outZ * rz
                }
                val force = (abs(vn) * 0.52f + pen * 1.5f).coerceIn(0f, 65f)
                if (force > maxHit) maxHit = force
                recoveryTime = max(recoveryTime, 2.4f)
            }
        }

        // Vehicle-to-vehicle collisions
        for (v in rivals) {
            val dx = x - v.x
            val dz = z - v.z
            val dist = hypot(dx, dz)
            val limit = VEHICLE_RADIUS * 2f
            if (dist < limit && dist > 1e-4f) {
                val nx = dx / dist
                val nz = dz / dist
                val pen = limit - dist
                val ma = max(400f, stats.mass)
                val mb = max(400f, v.mass)
                val sum = ma + mb
                x += nx * pen * (mb / sum)
                z += nz * pen * (mb / sum)
                v.x -= nx * pen * (ma / sum)
                v.z -= nz * pen * (ma / sum)
                val afx = -sin(yaw); val afz = -cos(yaw)
                val arx = cos(yaw); val arz = -sin(yaw)
                val bfx = -sin(v.yaw); val bfz = -cos(v.yaw)
                val brx = cos(v.yaw); val brz = -sin(v.yaw)
                val avx = afx * forwardSpeed + arx * lateralSpeed
                val avz = afz * forwardSpeed + arz * lateralSpeed
                val bvx = bfx * v.forwardSpeed + brx * v.lateralSpeed
                val bvz = bfz * v.forwardSpeed + brz * v.lateralSpeed
                val rel = (avx - bvx) * nx + (avz - bvz) * nz
                if (rel < 0f) {
                    val j = -(1f + 0.08f) * rel * 0.38f / (1f / ma + 1f / mb)
                    val nax = avx + nx * j / ma
                    val naz = avz + nz * j / ma
                    forwardSpeed = nax * afx + naz * afz
                    lateralSpeed = nax * arx + naz * arz
                    val nbx = bvx - nx * j / mb
                    val nbz = bvz - nz * j / mb
                    v.forwardSpeed = nbx * bfx + nbz * bfz
                    v.lateralSpeed = nbx * brx + nbz * brz
                }
                val force = (abs(rel) * 0.55f + pen * 1.2f).coerceIn(0f, 65f)
                if (force > maxHit) maxHit = force
            }
        }

        if (maxHit > 4f) {
            damage = (damage + maxHit * 0.25f).coerceIn(0f, 100f)
        }

        if (recoveryTime > 0f) {
            val moved = if (hasLastCheck) hypot(x - lastCheckX, z - lastCheckZ) else 1f
            stuckTime = if (moved < 0.035f && abs(forwardSpeed) < 1f) stuckTime + dt else 0f
            lastCheckX = x
            lastCheckZ = z
            hasLastCheck = true
            if (stuckTime > 1.8f) {
                x += fx * 2.2f + rx * 0.9f
                z += fz * 2.2f + rz * 0.9f
                forwardSpeed = max(4.5f, abs(forwardSpeed) * 0.45f)
                lateralSpeed = 0f
                stuckTime = 0f
                hasLastCheck = false
            }
            recoveryTime = max(0f, recoveryTime - dt)
        } else {
            stuckTime = 0f
        }

        return maxHit
    }

    companion object {
        const val FIXED_DT = 1f / 60f
        const val VEHICLE_RADIUS = 1.225f

        fun damp(a: Float, b: Float, k: Float, dt: Float): Float =
            a + (b - a) * (1f - exp(-k * dt))

        fun wrapAngle(a: Float): Float = atan2(sin(a), cos(a))
    }
}
