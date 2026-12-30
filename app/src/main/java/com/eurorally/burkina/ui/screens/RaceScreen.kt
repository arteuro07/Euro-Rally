package com.eurorally.burkina.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eurorally.burkina.data.AppScreen
import com.eurorally.burkina.data.CarPaint
import com.eurorally.burkina.engine.Renderer3D
import com.eurorally.burkina.ui.AppUiState
import com.eurorally.burkina.ui.GameViewModel
import com.eurorally.burkina.ui.theme.BarlowCondensed
import com.eurorally.burkina.ui.theme.RallyColors
import kotlin.math.roundToInt

@Composable
fun RaceScreen(
    state: AppUiState,
    viewModel: GameViewModel
) {
    LaunchedEffect(state.screen) {
        if (state.screen == AppScreen.RACE || state.screen == AppScreen.COUNTDOWN) {
            var lastNs = 0L
            while (true) {
                withFrameNanos { ns ->
                    val dt = if (lastNs == 0L) 0.016f else ((ns - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    lastNs = ns
                    viewModel.stepRaceFrame(dt)
                }
            }
        }
    }

    val hud = state.hud
    val mode = state.selectedMode
    val isDrag = mode == "drag"
    val isDrift = mode == "drift"
    val isAirTime = mode == "airtime"
    val isSpeedTrap = mode == "speedtrap"
    val spec = viewModel.physics.stats.base
    val paint = state.garage.paints[spec.id] ?: CarPaint(color = spec.defaultColor)
    val frameTick = viewModel.renderFrameTick

    var leftPressed by remember { mutableStateOf(false) }
    var rightPressed by remember { mutableStateOf(false) }
    var brakePressed by remember { mutableStateOf(false) }
    var handPressed by remember { mutableStateOf(false) }
    var gasPressed by remember { mutableStateOf(false) }
    var nitroPressed by remember { mutableStateOf(false) }
    var shiftPressed by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(RallyColors.Void)) {
        // Real-time 3D perspective Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            @Suppress("UNUSED_EXPRESSION") frameTick
            Renderer3D.drawRaceScene(
                scope = this,
                track = viewModel.trackData,
                playerSpec = spec,
                playerPaint = paint,
                physics = viewModel.physics,
                rivals = viewModel.rivals,
                rivalSpecs = viewModel.rivalSpecs,
                particles = viewModel.particles,
                cameraModeIndex = state.cameraMode.ordinal,
                highQuality = state.settings.quality != "low",
                elapsed = hud.elapsed,
                countdownValue = state.countdownValue,
                launchZoneActive = hud.launchZoneActive
            )
        }

        // Atmospheric vignette
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0x66080A08),
                        0.22f to Color.Transparent,
                        0.76f to Color.Transparent,
                        1.0f to Color(0x66080A08)
                    )
                )
        )

        // Collision impact flash
        if (state.impactFlash > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFFF4D00).copy(alpha = state.impactFlash * 0.35f))
            )
        }

        // Speed Trap radar white flash
        if (state.radarFlash > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = state.radarFlash * 0.52f))
            )
        }

        // HUD Overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            // TOP HUD ROW
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HudMetricBox(
                        label = when {
                            isDrift -> "SCORE DRIFT"
                            isAirTime -> "AIR TIME"
                            isSpeedTrap -> "MAX KM/H"
                            else -> "POSITION"
                        },
                        value = when {
                            isDrift -> "${hud.driftScore}"
                            isAirTime -> "%.1f S".format(hud.airTimeTotal)
                            isSpeedTrap -> "${hud.radarSpeed.roundToInt()}"
                            else -> "${hud.rank}/${hud.totalCars}"
                        },
                        valueColor = if (isAirTime && hud.isAirborne) RallyColors.Nitro else RallyColors.TextMain
                    )
                    if (!isDrag && !isDrift && !isAirTime && !isSpeedTrap) {
                        HudMetricBox(label = "TOUR", value = "${hud.lap}/${hud.totalLaps}")
                    }
                    HudMetricBox(
                        label = if (isDrift || isAirTime) "RESTANT" else "TEMPS",
                        value = hud.timeText
                    )
                    HudMetricBox(
                        label = "ÉTAT",
                        value = "${hud.damagePercent}%",
                        valueColor = if (hud.damagePercent < 45) RallyColors.Danger else RallyColors.TextMain
                    )
                }

                // Center leader gap pill + Circuit/Drag progress bar
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = RallyColors.Panel,
                        border = BorderStroke(1.dp, RallyColors.BorderSubtle)
                    ) {
                        Text(
                            text = when {
                                isDrag -> "400 M · ${hud.dragDistance.toInt().coerceAtMost(400)} M"
                                hud.targetText.isNotEmpty() -> hud.targetText
                                hud.rank == 1 -> "EN TÊTE · +0.0 S"
                                else -> "ÉCART 1ER · +%.1f S".format(hud.gapToLeader)
                            },
                            fontFamily = BarlowCondensed,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = RallyColors.Gold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    // Circuit / Drag progress bar
                    Box(
                        modifier = Modifier
                            .width(156.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0x55121822))
                            .border(0.5.dp, Color(0x44FFFFFF), RoundedCornerShape(4.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth((hud.progressPercent / 100f).coerceIn(0f, 1f))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(RallyColors.FlagGreen, RallyColors.Gold, RallyColors.PrimaryOrange)
                                    )
                                )
                        )
                    }
                    Text(
                        text = "EURO RALLY PRO · ${hud.modeLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 8.sp,
                        color = RallyColors.TextMain.copy(alpha = 0.85f)
                    )
                }

                // Camera & Pause buttons
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        onClick = { viewModel.cycleCamera() },
                        shape = RoundedCornerShape(10.dp),
                        color = RallyColors.Panel,
                        border = BorderStroke(1.dp, RallyColors.BorderSubtle),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("hud_camera_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.Videocam, contentDescription = "Changer de caméra", tint = RallyColors.Gold, modifier = Modifier.size(18.dp))
                            Text(state.cameraMode.shortLabel, fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                        }
                    }

                    IconButton(
                        onClick = { viewModel.pauseRace() },
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(RallyColors.Panel)
                            .border(1.dp, RallyColors.BorderSubtle, RoundedCornerShape(10.dp))
                            .testTag("hud_pause_button")
                    ) {
                        Icon(Icons.Filled.Pause, contentDescription = "Pause", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            }

            // Drift combo badge
            if (isDrift && hud.isDrifting) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = RallyColors.PrimaryOrange.copy(alpha = 0.9f),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 64.dp)
                ) {
                    Text(
                        text = "DRIFT · COMBO ×%.1f".format(hud.driftCombo),
                        fontFamily = BarlowCondensed,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            // Live airborne jump badge
            if (hud.isAirborne) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = RallyColors.Nitro.copy(alpha = 0.88f),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 64.dp)
                ) {
                    Text(
                        text = "AIR TIME %.1f S !".format(hud.currentAirTime),
                        fontFamily = BarlowCondensed,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = Color(0xFF0A0F14),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )
                }
            }

            // Drag launch / shift feedback text
            if (isDrag && hud.dragTiming.isNotEmpty()) {
                val col = when {
                    hud.dragTiming.contains("PERFECT") -> RallyColors.Success
                    hud.dragTiming.contains("GOOD") -> RallyColors.Cash
                    else -> RallyColors.Danger
                }
                Text(
                    text = hud.dragTiming,
                    fontFamily = BarlowCondensed,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    color = col,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 68.dp)
                )
            }

            // Countdown center banner + Drag green launch zone meter
            if (state.screen == AppScreen.COUNTDOWN) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (state.countdownValue > 0) "${state.countdownValue}" else "GO!",
                        fontFamily = BarlowCondensed,
                        fontWeight = FontWeight.Bold,
                        fontSize = 98.sp,
                        color = if (isDrag && hud.launchZoneActive) Color(0xFF22C55E) else RallyColors.Gold
                    )
                    if (isDrag) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (hud.launchZoneActive) Color(0xDD168348) else RallyColors.Panel,
                            border = BorderStroke(1.5.dp, if (hud.launchZoneActive) Color(0xFF4ADE80) else RallyColors.Gold)
                        ) {
                            Text(
                                text = if (hud.launchZoneActive) "ZONE VERTE · MAINTIENS GAZ !" else "PRÉPARE-TOI AU DÉPART…",
                                fontFamily = BarlowCondensed,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // BOTTOM CENTER: Drag Curved RPM Arc Gauge OR Standard Speedometer
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (isDrag) {
                    DragRpmArcGauge(rpm = hud.rpm, gear = hud.gear, speedKmh = hud.speedKmh)
                } else {
                    // Nitro horizontal bar
                    Box(
                        modifier = Modifier
                            .width(126.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0x44FFFFFF))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth((hud.nitroPercent / 100f).coerceIn(0f, 1f))
                                .background(Brush.horizontalGradient(listOf(RallyColors.Nitro, Color(0xFF7BEBFF))))
                        )
                    }

                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(RallyColors.Panel)
                            .border(1.dp, if (hud.nitroActive) RallyColors.Nitro else RallyColors.BorderGold, RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "${hud.speedKmh.roundToInt()}",
                                fontFamily = BarlowCondensed,
                                fontWeight = FontWeight.Bold,
                                fontSize = 34.sp,
                                lineHeight = 32.sp,
                                color = RallyColors.TextMain
                            )
                            Text(
                                text = "KM/H",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 8.sp,
                                color = RallyColors.Gold,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                        Text(
                            text = "${hud.gear} · ${hud.rpm.roundToInt()} RPM",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            color = if (hud.rpm > 6300f) RallyColors.PrimaryOrange else RallyColors.TextMuted
                        )
                        Box(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .width(86.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color(0x33FFFFFF))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(((hud.rpm - 800f) / 6700f).coerceIn(0.05f, 1f))
                                    .background(if (hud.rpm > 6200f) RallyColors.PrimaryOrange else RallyColors.Gold)
                            )
                        }
                    }
                }
            }

            // BOTTOM LEFT: Steering buttons or Virtual Joystick
            if (!isDrag) {
                if (state.settings.controls == "joystick") {
                    VirtualJoystick(
                        sensitivity = state.settings.sensitivity,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(bottom = 6.dp),
                        onUpdate = { left, right, gas, brake ->
                            viewModel.inputLeft = left
                            viewModel.inputRight = right
                            viewModel.inputGas = gas
                            viewModel.inputBrake = brake
                        }
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HoldControlCircle(
                            size = 68.dp,
                            bgColor = Color(0xAA11161F),
                            borderColor = Color(0x88FFFFFF),
                            pressed = leftPressed,
                            tag = "control_left_button",
                            onPressChange = { p -> leftPressed = p; viewModel.inputLeft = p }
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Gauche", tint = Color.White, modifier = Modifier.size(38.dp))
                        }
                        HoldControlCircle(
                            size = 68.dp,
                            bgColor = Color(0xAA11161F),
                            borderColor = Color(0x88FFFFFF),
                            pressed = rightPressed,
                            tag = "control_right_button",
                            onPressChange = { p -> rightPressed = p; viewModel.inputRight = p }
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Droite", tint = Color.White, modifier = Modifier.size(38.dp))
                        }
                    }
                }
            } else {
                // In Drag mode, place big green/cyan Shift button on left thumb for rapid reflexes
                val inPerfectShift = hud.rpm in 5750f..6450f
                HoldControlCircle(
                    size = 84.dp,
                    bgColor = if (inPerfectShift) Color(0xEE16A34A) else Color(0xCC254566),
                    borderColor = if (inPerfectShift) Color(0xFF86EFAC) else RallyColors.Nitro,
                    pressed = shiftPressed,
                    tag = "control_shift_button",
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 10.dp, bottom = 8.dp),
                    onPressChange = { p -> shiftPressed = p; viewModel.inputShift = p }
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("SHIFT", fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Color.White)
                        Text("V${hud.gear}", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = Color(0xFFE0F2FE))
                    }
                }
            }

            // BOTTOM RIGHT: Pedals + Nitro ring
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                if (!isDrag) {
                    HoldControlCircle(
                        size = 58.dp,
                        bgColor = Color(0xCCA23C2D),
                        borderColor = Color(0x99FFFFFF),
                        pressed = brakePressed,
                        tag = "control_brake_button",
                        onPressChange = { p -> brakePressed = p; viewModel.inputBrake = p }
                    ) {
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Freiner", tint = Color.White, modifier = Modifier.size(32.dp))
                    }

                    HoldControlCircle(
                        size = 54.dp,
                        bgColor = Color(0xCC51452F),
                        borderColor = Color(0x88E8B94E),
                        pressed = handPressed,
                        tag = "control_handbrake_button",
                        onPressChange = { p -> handPressed = p; viewModel.inputHand = p }
                    ) {
                        Text(if (isDrift) "DRIFT" else "HB", fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                    }
                }

                HoldControlCircle(
                    size = 72.dp,
                    bgColor = Color(0xE0D5A83C),
                    borderColor = Color(0xAAFFF1B8),
                    pressed = gasPressed,
                    tag = "control_gas_button",
                    onPressChange = { p -> gasPressed = p; viewModel.inputGas = p }
                ) {
                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Accélérer", tint = Color(0xFF17140B), modifier = Modifier.size(40.dp))
                }

                Box(contentAlignment = Alignment.Center) {
                    HoldControlCircle(
                        size = 62.dp,
                        bgColor = Color(0xCC1E6F9A),
                        borderColor = Color(0x6677D6FF),
                        pressed = nitroPressed,
                        tag = "control_nitro_button",
                        onPressChange = { p -> nitroPressed = p; viewModel.inputNitro = p }
                    ) {
                        Icon(Icons.Filled.Bolt, contentDescription = "Nitro", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    Canvas(modifier = Modifier.size(64.dp)) {
                        val sweep = 360f * (hud.nitroPercent / 100f).coerceIn(0f, 1f)
                        drawArc(
                            color = RallyColors.Nitro,
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                            topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
                            size = Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DragRpmArcGauge(rpm: Float, gear: Int, speedKmh: Float) {
    val pct = ((rpm - 1000f) / 6500f).coerceIn(0f, 1f)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = 166.dp, height = 104.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(RallyColors.Panel)
            .border(1.dp, RallyColors.BorderSubtle, RoundedCornerShape(14.dp))
            .padding(6.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 11.dp.toPx()
            val arcSize = Size(size.width - stroke * 1.4f, size.width - stroke * 1.4f)
            val topLeft = Offset((size.width - arcSize.width) * 0.5f, 6.dp.toPx())
            // Track background
            drawArc(Color(0x33FFFFFF), 160f, 220f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            // Green sweet spot (PERFECT SHIFT zone ~5750-6450 RPM)
            drawArc(Color(0xAA22C55E), 160f + 220f * 0.73f, 220f * 0.14f, false, topLeft, arcSize, style = Stroke(stroke))
            // Redline zone
            drawArc(Color(0xAAEF4444), 160f + 220f * 0.87f, 220f * 0.13f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            // Active RPM sweep
            val col = when {
                rpm > 6600f -> Color(0xFFEF4444)
                rpm in 5750f..6450f -> Color(0xFF22C55E)
                else -> RallyColors.Gold
            }
            drawArc(col, 160f, 220f * pct, false, topLeft, arcSize, style = Stroke(stroke * 0.72f, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 26.dp)) {
            Text(
                text = "${speedKmh.roundToInt()} KM/H",
                fontFamily = BarlowCondensed,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                lineHeight = 22.sp,
                color = RallyColors.TextMain
            )
            Text(
                text = "V$gear · ${rpm.roundToInt()} RPM",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                color = if (rpm in 5750f..6450f) Color(0xFF4ADE80) else RallyColors.TextMuted
            )
        }
    }
}

@Composable
private fun HudMetricBox(
    label: String,
    value: String,
    valueColor: Color = RallyColors.TextMain
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(RallyColors.Panel)
            .border(1.dp, RallyColors.BorderSubtle, RoundedCornerShape(9.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, fontSize = 8.sp, color = RallyColors.TextMuted)
        Text(value, fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 19.sp, color = valueColor)
    }
}

@Composable
private fun HoldControlCircle(
    size: Dp,
    bgColor: Color,
    borderColor: Color,
    pressed: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
    onPressChange: (Boolean) -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (pressed) bgColor.copy(alpha = 0.72f) else bgColor)
            .border(if (pressed) 2.5.dp else 1.5.dp, if (pressed) Color.White else borderColor, CircleShape)
            .pointerInput(tag) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onPressChange(true)
                    waitForUpOrCancellation()
                    onPressChange(false)
                }
            }
            .testTag(tag)
    ) {
        content()
    }
}

@Composable
private fun VirtualJoystick(
    sensitivity: Float,
    modifier: Modifier = Modifier,
    onUpdate: (left: Boolean, right: Boolean, gas: Boolean, brake: Boolean) -> Unit
) {
    var knobX by remember { mutableFloatStateOf(0f) }
    var knobY by remember { mutableFloatStateOf(0f) }
    val radiusPx = 110f

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(124.dp)
            .clip(CircleShape)
            .background(Color(0x88101622))
            .border(2.dp, RallyColors.BorderSubtle, CircleShape)
            .pointerInput(sensitivity) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    fun dispatch(px: Float, py: Float) {
                        val dx = ((px - cx) / radiusPx).coerceIn(-1f, 1f)
                        val dy = ((py - cy) / radiusPx).coerceIn(-1f, 1f)
                        knobX = dx * 38f
                        knobY = dy * 38f
                        val thresh = 0.18f / sensitivity.coerceIn(0.5f, 2f)
                        onUpdate(dx < -thresh, dx > thresh, dy < -thresh, dy > 0.55f)
                    }
                    dispatch(down.position.x, down.position.y)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) break
                        dispatch(change.position.x, change.position.y)
                        change.consume()
                    }
                    knobX = 0f
                    knobY = 0f
                    onUpdate(false, false, false, false)
                }
            }
            .testTag("virtual_joystick")
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knobX.roundToInt(), knobY.roundToInt()) }
                .size(48.dp)
                .clip(CircleShape)
                .background(RallyColors.Gold.copy(alpha = 0.85f))
                .border(2.dp, Color.White, CircleShape)
        )
    }
}
