package com.eurorally.burkina.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eurorally.burkina.R
import com.eurorally.burkina.data.*
import com.eurorally.burkina.engine.Renderer3D
import com.eurorally.burkina.ui.AppUiState
import com.eurorally.burkina.ui.GameViewModel
import com.eurorally.burkina.ui.theme.BarlowCondensed
import com.eurorally.burkina.ui.theme.RallyColors

@Composable
fun GarageScreen(
    state: AppUiState,
    viewModel: GameViewModel
) {
    // 60fps turntable rotation loop
    LaunchedEffect(Unit) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                val dt = if (lastNs == 0L) 0.016f else ((ns - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNs = ns
                viewModel.stepGarageFrame(dt)
            }
        }
    }

    val spec = GameCatalog.CAR_BY_ID[state.previewCarId] ?: GameCatalog.CAR_SPECS.first()
    val stats = remember(state.previewCarId, state.garage) {
        GameCatalog.computeStats(state.previewCarId, state.garage)
    }
    val paint = state.garage.paints[state.previewCarId] ?: CarPaint(color = spec.defaultColor)
    val owned = state.garage.owned.contains(spec.id)
    val frameTick = state.let { viewModel.renderFrameTick }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RallyColors.Void)
    ) {
        // Fullscreen interactive 3D Turntable Showroom
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { viewModel.onGarageDragStart() },
                        onDragEnd = { viewModel.onGarageDragEnd() },
                        onDragCancel = { viewModel.onGarageDragEnd() },
                        onHorizontalDrag = { _, dragAmount -> viewModel.onGarageDragDelta(dragAmount) }
                    )
                }
        ) {
            // Read frameTick so Compose redraws smoothly each frame
            @Suppress("UNUSED_EXPRESSION") frameTick
            Renderer3D.drawGarageShowroom(
                scope = this,
                spec = spec,
                paint = paint,
                azimuth = viewModel.garageAzimuth,
                turntableRotation = viewModel.turntableRotation
            )
        }

        // Foreground HUD respecting safe insets
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            // TOP BAR: Brand + Global Actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.widthIn(max = 210.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Filled.Garage, contentDescription = null, tint = RallyColors.Gold, modifier = Modifier.size(18.dp))
                        Text(
                            text = "EURO RALLY",
                            fontFamily = BarlowCondensed,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            letterSpacing = 1.sp,
                            color = RallyColors.TextMain,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = stringResource(R.string.brand_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 8.sp,
                        color = RallyColors.TextMuted,
                        maxLines = 1
                    )
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlobalNavChip(
                        icon = Icons.Filled.Settings,
                        label = stringResource(R.string.nav_settings),
                        tag = "nav_settings_button",
                        onClick = { viewModel.openModal(ActiveModal.Settings) }
                    )
                    GlobalNavChip(
                        icon = Icons.Filled.Map,
                        label = stringResource(R.string.nav_tracks),
                        tag = "nav_tracks_button",
                        onClick = { viewModel.openModal(ActiveModal.TrackSelect) }
                    )
                    GlobalNavChip(
                        icon = Icons.Filled.Payments,
                        label = "${state.garage.cash} CR",
                        tint = RallyColors.Cash,
                        tag = "nav_cash_button",
                        onClick = { viewModel.openModal(ActiveModal.ShopCash) }
                    )
                    GlobalNavChip(
                        icon = Icons.Filled.EmojiEvents,
                        label = stringResource(R.string.nav_career),
                        tint = RallyColors.PrimaryOrange,
                        tag = "nav_career_button",
                        onClick = { viewModel.openModal(ActiveModal.Career) }
                    )
                }
            }

            // LEFT VEHICLE INFO & STAT CARD
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(top = 48.dp, bottom = 10.dp)
                    .width(228.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(RallyColors.Panel)
                    .border(1.dp, RallyColors.BorderSubtle, RoundedCornerShape(12.dp))
                    .padding(10.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${spec.kind.uppercase()} · ${stats.drive}",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 8.sp,
                        color = RallyColors.Gold
                    )
                    if (!owned) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = "Verrouillée", tint = RallyColors.PrimaryOrange, modifier = Modifier.size(12.dp))
                            Text(
                                text = "LOCK",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 8.sp,
                                color = RallyColors.PrimaryOrange
                            )
                        }
                    }
                }

                Text(
                    text = spec.name,
                    fontFamily = BarlowCondensed,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    lineHeight = 20.sp,
                    color = RallyColors.TextMain,
                    maxLines = 2
                )

                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "PR ${stats.prRating}",
                        fontFamily = BarlowCondensed,
                        fontWeight = FontWeight.Bold,
                        fontSize = 21.sp,
                        color = RallyColors.Gold
                    )
                    Text(
                        text = "/ 1000",
                        style = MaterialTheme.typography.labelSmall,
                        color = RallyColors.TextMuted,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }

                StatBar("ACCÉL.", stats.acceleration, 45f)
                StatBar("VIT. MAX", stats.maxSpeed, 70f)
                StatBar("ADHÉR.", stats.grip, 3.6f)
                StatBar("HORS-P.", (2.2f - stats.offroadDrag).coerceAtLeast(0f), 2.2f)
                StatBar("NITRO", stats.nitroPower, 2.1f)

                Spacer(Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { viewModel.cycleCar(-1) },
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(RallyColors.SurfaceElevated)
                            .testTag("garage_prev_car_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voiture précédente", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = { viewModel.cycleCar(1) },
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(RallyColors.SurfaceElevated)
                            .testTag("garage_next_car_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Voiture suivante", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    if (!owned) {
                        Button(
                            onClick = { viewModel.buyPreviewCar() },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = RallyColors.Gold, contentColor = Color(0xFF15130B)),
                            contentPadding = PaddingValues(horizontal = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("garage_buy_button")
                        ) {
                            Text(
                                text = "${spec.price} CR",
                                fontFamily = BarlowCondensed,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // BOTTOM CUSTOMIZATION PANEL
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .fillMaxWidth()
                    .padding(start = 238.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(RallyColors.Panel)
                        .border(1.dp, RallyColors.BorderSubtle, RoundedCornerShape(12.dp))
                        .padding(7.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Tabs
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        GarageTabButton(
                            label = stringResource(R.string.garage_tab_style),
                            icon = Icons.Filled.Palette,
                            active = state.garageTab == "style",
                            tag = "garage_tab_style",
                            modifier = Modifier.weight(1f)
                        ) { viewModel.setGarageTab("style") }

                        GarageTabButton(
                            label = stringResource(R.string.garage_tab_upgrades),
                            icon = Icons.Filled.Build,
                            active = state.garageTab == "upgrades",
                            tag = "garage_tab_upgrades",
                            modifier = Modifier.weight(1f)
                        ) { viewModel.setGarageTab("upgrades") }

                        GarageTabButton(
                            label = stringResource(R.string.garage_tab_modes),
                            icon = Icons.Filled.Flag,
                            active = state.garageTab == "modes",
                            tag = "garage_tab_modes",
                            modifier = Modifier.weight(1f)
                        ) { viewModel.setGarageTab("modes") }
                    }

                    // Active Tab Content
                    when (state.garageTab) {
                        "style" -> StyleTabContent(paint = paint, viewModel = viewModel)
                        "upgrades" -> UpgradesTabContent(
                            carId = spec.id,
                            owned = owned,
                            save = state.garage,
                            viewModel = viewModel
                        )
                        else -> ModesTabContent(
                            selectedMode = state.selectedMode,
                            trackLabel = GameCatalog.getTrack(state.selectedTrackId).label,
                            viewModel = viewModel
                        )
                    }
                }

                // PLAY / BUY CTA
                Button(
                    onClick = { viewModel.launchFromGarage() },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (owned) RallyColors.Gold else RallyColors.PrimaryOrange,
                        contentColor = if (owned) Color(0xFF15130B) else Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .widthIn(min = 146.dp)
                        .heightIn(min = 56.dp)
                        .testTag("garage_play_button")
                ) {
                    Text(
                        text = if (owned) stringResource(R.string.garage_play) else "ACHETER\n${spec.price} CR",
                        fontFamily = BarlowCondensed,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        lineHeight = 16.sp,
                        maxLines = 2
                    )
                }
            }
        }
    }
}

@Composable
private fun GlobalNavChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = RallyColors.Gold,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = RallyColors.Panel,
        border = androidx.compose.foundation.BorderStroke(1.dp, RallyColors.BorderSubtle),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(16.dp))
            Text(
                text = label,
                fontFamily = BarlowCondensed,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = RallyColors.TextMain,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StatBar(label: String, value: Float, maxValue: Float) {
    val pct = (value / maxValue).coerceIn(0f, 1f)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 8.sp,
            color = RallyColors.TextMuted,
            modifier = Modifier.width(46.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0x28FFFFFF))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(pct)
                    .background(Brush.horizontalGradient(listOf(RallyColors.Nitro, RallyColors.Gold)))
            )
        }
        Text(
            text = "%.1f".format(value),
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp,
            color = RallyColors.TextMain,
            modifier = Modifier.width(30.dp)
        )
    }
}

@Composable
private fun GarageTabButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (active) RallyColors.Gold else RallyColors.SurfaceElevated,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (active) Color(0xFF15130B) else RallyColors.TextMuted,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                fontFamily = BarlowCondensed,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = if (active) Color(0xFF15130B) else RallyColors.TextMain,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StyleTabContent(paint: CarPaint, viewModel: GameViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("PEINTURE", style = MaterialTheme.typography.labelSmall, fontSize = 8.sp, color = RallyColors.TextMuted, modifier = Modifier.width(54.dp))
            GameCatalog.PAINT_PALETTE.forEach { hex ->
                val c = Color(0xFF000000L or hex.removePrefix("#").toLong(16))
                val selected = paint.color.equals(hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(c)
                        .border(if (selected) 2.5.dp else 1.dp, if (selected) RallyColors.Gold else Color(0x77FFFFFF), CircleShape)
                        .clickable { viewModel.updatePaint(color = hex) }
                        .testTag("paint_swatch_${hex.removePrefix("#").lowercase()}")
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("FINITION", style = MaterialTheme.typography.labelSmall, fontSize = 8.sp, color = RallyColors.TextMuted, modifier = Modifier.width(54.dp))
            PaintFinish.entries.forEach { fin ->
                val active = paint.finish == fin.id
                Surface(
                    onClick = { viewModel.updatePaint(finish = fin.id) },
                    shape = RoundedCornerShape(6.dp),
                    color = if (active) RallyColors.Nitro.copy(alpha = 0.22f) else RallyColors.SurfaceElevated,
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (active) RallyColors.Nitro else RallyColors.BorderSubtle),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Box(Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                        Text(fin.label, style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = RallyColors.TextMain)
                    }
                }
            }
            Spacer(Modifier.width(4.dp))
            Text("JANTES", style = MaterialTheme.typography.labelSmall, fontSize = 8.sp, color = RallyColors.TextMuted)
            GameCatalog.RIM_PALETTE.take(4).forEach { hex ->
                val c = Color(0xFF000000L or hex.removePrefix("#").toLong(16))
                val selected = paint.rimColor.equals(hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(c)
                        .border(if (selected) 2.dp else 1.dp, if (selected) RallyColors.Gold else Color.White.copy(0.4f), CircleShape)
                        .clickable { viewModel.updatePaint(rimColor = hex) }
                )
            }
        }
    }
}

@Composable
private fun UpgradesTabContent(
    carId: String,
    owned: Boolean,
    save: GarageSave,
    viewModel: GameViewModel
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        UpgradeKey.entries.forEach { key ->
            val lv = (save.levels[carId]?.get(key.id) ?: 0).coerceIn(0, 5)
            val cost = if (lv < 5) GameCatalog.UPGRADE_COSTS[lv] else 0
            Surface(
                onClick = { viewModel.buyUpgrade(key) },
                enabled = owned && lv < 5,
                shape = RoundedCornerShape(8.dp),
                color = if (owned && lv < 5) RallyColors.SurfaceElevated else Color(0x441B2434),
                border = androidx.compose.foundation.BorderStroke(1.dp, if (lv >= 5) RallyColors.Gold else RallyColors.BorderSubtle),
                modifier = Modifier
                    .widthIn(min = 82.dp)
                    .heightIn(min = 60.dp)
                    .testTag("upgrade_${key.id}_button")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(key.label, fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = RallyColors.TextMain)
                    Text("NIV $lv/5", style = MaterialTheme.typography.labelSmall, fontSize = 8.sp, color = RallyColors.Gold)
                    Text(if (lv >= 5) "MAX" else "$cost CR", style = MaterialTheme.typography.labelSmall, fontSize = 8.sp, color = RallyColors.Cash)
                }
            }
        }
    }
}

@Composable
private fun ModesTabContent(
    selectedMode: String,
    trackLabel: String,
    viewModel: GameViewModel
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                Triple("street", "STREET · 3T", Icons.Filled.DirectionsCar),
                Triple("drift", "DRIFT · 120S", Icons.Filled.TireRepair),
                Triple("drag", "DRAG · 400M", Icons.Filled.Speed)
            ).forEach { (id, label, icon) ->
                val active = selectedMode == id
                Surface(
                    onClick = { viewModel.selectModeFromGarage(id) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (active) RallyColors.Gold else RallyColors.SurfaceElevated,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("mode_pick_${id}_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(icon, contentDescription = label, tint = if (active) Color(0xFF15130B) else RallyColors.TextMuted, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(label, fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (active) Color(0xFF15130B) else RallyColors.TextMain, maxLines = 1)
                    }
                }
            }
        }
        Text(
            text = "CIRCUIT ASSOCIÉ : $trackLabel",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp,
            color = RallyColors.TextMuted
        )
    }
}
