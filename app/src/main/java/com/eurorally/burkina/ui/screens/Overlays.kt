package com.eurorally.burkina.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eurorally.burkina.R
import com.eurorally.burkina.data.*
import com.eurorally.burkina.ui.AppUiState
import com.eurorally.burkina.ui.GameViewModel
import com.eurorally.burkina.ui.theme.BarlowCondensed
import com.eurorally.burkina.ui.theme.RallyColors

@Composable
fun ModalCardScaffold(
    title: String,
    subtitle: String = "EURO RALLY BURKINA",
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC803060C))
            .clickable(onClick = onClose)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(RallyColors.PanelSolid)
                .border(1.dp, RallyColors.BorderSubtle, RoundedCornerShape(18.dp))
                .clickable(enabled = false) {}
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0E1420))
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, fontSize = 8.sp, color = RallyColors.Cash)
                    Text(title, fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 24.sp, color = RallyColors.TextMain)
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x18FFFFFF))
                        .testTag("modal_close_button")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Fermer", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content
            )
        }
    }
}

@Composable
fun PauseOverlay(viewModel: GameViewModel) {
    ModalCardScaffold(
        title = "COURSE EN PAUSE",
        onClose = { viewModel.resumeRace() },
        modifier = Modifier.widthIn(max = 420.dp)
    ) {
        Text("La simulation est suspendue.", color = RallyColors.TextMuted, style = MaterialTheme.typography.bodyMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { viewModel.resumeRace() },
                colors = ButtonDefaults.buttonColors(containerColor = RallyColors.PrimaryOrange),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("pause_resume_button")
            ) {
                Text(stringResource(R.string.action_resume), fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            OutlinedButton(
                onClick = { viewModel.restartRace() },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("pause_restart_button")
            ) {
                Text(stringResource(R.string.action_restart), fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
            }
        }
        Button(
            onClick = {
                viewModel.openModal(
                    ActiveModal.ConfirmDialog(
                        title = "QUITTER LA COURSE ?",
                        message = "La course en cours sera abandonnée. Retourner au garage ?",
                        actionId = "to_garage"
                    )
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4A1D25), contentColor = Color(0xFFFFD7DC)),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("pause_to_garage_button")
        ) {
            Text("RETOUR AU GARAGE", fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
    }
}

@Composable
fun FinishOverlay(result: FinishResult, viewModel: GameViewModel) {
    ModalCardScaffold(
        title = "RÉSULTATS DE COURSE",
        onClose = { viewModel.returnToGarage() },
        modifier = Modifier.widthIn(max = 500.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(RallyColors.Cash.copy(alpha = 0.12f))
                .border(1.dp, RallyColors.Cash.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (!result.success) {
                Text("DÉFI NON VALIDÉ", style = MaterialTheme.typography.labelSmall, color = RallyColors.Danger)
            } else if (result.stars > 0) {
                Text("★".repeat(result.stars) + "☆".repeat(3 - result.stars), fontSize = 22.sp, color = RallyColors.Cash)
            }
            if (result.isRecord) {
                Text("NOUVEAU RECORD !", style = MaterialTheme.typography.labelSmall, color = RallyColors.Nitro)
            }
            Text(
                text = "+${result.reward} CR",
                fontFamily = BarlowCondensed,
                fontWeight = FontWeight.Bold,
                fontSize = 38.sp,
                color = RallyColors.Cash
            )
            Text(result.metricText, style = MaterialTheme.typography.labelLarge, color = RallyColors.TextMain)
        }

        // Standings table
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF0B111D))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            result.rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("${row.rank}", fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = RallyColors.Gold)
                        Text(row.name, style = MaterialTheme.typography.bodyMedium, fontWeight = if (row.isPlayer) FontWeight.Bold else FontWeight.Normal, color = if (row.isPlayer) RallyColors.Nitro else RallyColors.TextMain)
                    }
                    Text(row.timeText, style = MaterialTheme.typography.labelLarge, color = RallyColors.TextMuted)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { viewModel.nextRace() },
                colors = ButtonDefaults.buttonColors(containerColor = RallyColors.PrimaryOrange),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1.2f).heightIn(min = 48.dp).testTag("finish_next_button")
            ) {
                Text(stringResource(R.string.action_next_race), fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            OutlinedButton(
                onClick = { viewModel.restartRace() },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("finish_replay_button")
            ) {
                Text(stringResource(R.string.action_replay), fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
            }
            OutlinedButton(
                onClick = { viewModel.returnToGarage() },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("finish_garage_button")
            ) {
                Text(stringResource(R.string.action_garage), fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = RallyColors.Gold)
            }
        }
    }
}

@Composable
fun SettingsModal(state: AppUiState, viewModel: GameViewModel) {
    val s = state.settings
    ModalCardScaffold(title = "PARAMÈTRES", onClose = { viewModel.closeModal() }) {
        VolumeSliderRow("Volume moteur", s.engineVolume) { v -> viewModel.updateSettings { it.copy(engineVolume = v) } }
        VolumeSliderRow("Volume effets", s.effectsVolume) { v -> viewModel.updateSettings { it.copy(effectsVolume = v) } }

        Text("QUALITÉ GRAPHIQUE", style = MaterialTheme.typography.labelSmall, color = RallyColors.Cash)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("low" to "BASSE", "medium" to "MOYENNE", "high" to "HAUTE").forEach { (id, label) ->
                ChoiceChipButton(label, s.quality == id, Modifier.weight(1f)) {
                    viewModel.updateSettings { it.copy(quality = id) }
                }
            }
        }

        Text("COMMANDES TACTILES", style = MaterialTheme.typography.labelSmall, color = RallyColors.Cash)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceChipButton("BOUTONS", s.controls == "buttons", Modifier.weight(1f)) {
                viewModel.updateSettings { it.copy(controls = "buttons") }
            }
            ChoiceChipButton("JOYSTICK", s.controls == "joystick", Modifier.weight(1f)) {
                viewModel.updateSettings { it.copy(controls = "joystick") }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Sensibilité", style = MaterialTheme.typography.bodyMedium, color = RallyColors.TextMain)
            Text("%.1f×".format(s.sensitivity), style = MaterialTheme.typography.labelLarge, color = RallyColors.Nitro)
        }
        Slider(
            value = s.sensitivity,
            onValueChange = { v -> viewModel.updateSettings { it.copy(sensitivity = v) } },
            valueRange = 0.5f..2.0f,
            colors = SliderDefaults.colors(thumbColor = RallyColors.PrimaryOrange, activeTrackColor = RallyColors.PrimaryOrange)
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { viewModel.updateSettings { it.copy(soundEnabled = !it.soundEnabled) } },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Icon(if (s.soundEnabled) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (s.soundEnabled) "SON : ON" else "SON : OFF", fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, color = Color.White)
            }
            Button(
                onClick = {
                    viewModel.openModal(
                        ActiveModal.ConfirmDialog(
                            title = "EFFACER LA SAUVEGARDE ?",
                            message = "Le Cash, les voitures achetées et les améliorations seront réinitialisés.",
                            actionId = "reset_save"
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4A1D25), contentColor = Color(0xFFFFD7DC)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Text("RÉINITIALISER", fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun VolumeSliderRow(label: String, value: Int, onChange: (Int) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = RallyColors.TextMain)
            Text("$value%", style = MaterialTheme.typography.labelLarge, color = RallyColors.Nitro)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toInt()) },
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(thumbColor = RallyColors.Gold, activeTrackColor = RallyColors.Gold)
        )
    }
}

@Composable
private fun ChoiceChipButton(label: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (active) RallyColors.Nitro.copy(alpha = 0.2f) else RallyColors.SurfaceElevated,
        border = androidx.compose.foundation.BorderStroke(1.dp, if (active) RallyColors.Nitro else RallyColors.BorderSubtle),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(label, fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
        }
    }
}

@Composable
fun TrackSelectModal(state: AppUiState, viewModel: GameViewModel) {
    ModalCardScaffold(title = "CIRCUITS & MODES", onClose = { viewModel.closeModal() }) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GameCatalog.TRACKS.chunked(2).forEach { rowTracks ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowTracks.forEach { t ->
                        val active = state.draftTrackId == t.id
                        val recKey = "${t.id}:${state.draftMode}"
                        val recLabel = when (state.draftMode) {
                            "drift" -> state.career.bestDriftScores[recKey]?.let { "${it.toInt()} PTS" } ?: "—"
                            "drag" -> state.career.bestDragTimes[recKey]?.let { "%.2f S".format(it) } ?: "—"
                            else -> state.career.bestTimes[recKey]?.let { "%.2f S".format(it) } ?: "—"
                        }
                        Surface(
                            onClick = { viewModel.updateDraftTrack(t.id) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) RallyColors.Nitro.copy(alpha = 0.16f) else Color(0xFF0B111D),
                            border = androidx.compose.foundation.BorderStroke(1.dp, if (active) RallyColors.Nitro else RallyColors.BorderSubtle),
                            modifier = Modifier.weight(1f).heightIn(min = 78.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(t.label, fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                                Text("${t.surface} · ${t.difficulty}", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = RallyColors.TextMuted)
                                Text("RECORD : $recLabel", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = RallyColors.TextMuted)
                                Text("+${t.reward} CR", style = MaterialTheme.typography.labelLarge, fontSize = 12.sp, color = RallyColors.Cash)
                            }
                        }
                    }
                    if (rowTracks.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("street" to "STREET", "drift" to "DRIFT", "drag" to "DRAG").forEach { (m, label) ->
                ChoiceChipButton(label, state.draftMode == m, Modifier.weight(1f)) {
                    viewModel.updateDraftMode(m)
                }
            }
        }

        Button(
            onClick = { viewModel.applyTrackSelection() },
            colors = ButtonDefaults.buttonColors(containerColor = RallyColors.PrimaryOrange),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("apply_track_button")
        ) {
            Text(stringResource(R.string.action_apply_track), fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
fun CareerModal(state: AppUiState, viewModel: GameViewModel) {
    var tab by remember { mutableStateOf("story") }
    val playerPR = remember(state.garage) {
        GameCatalog.computeStats(state.garage.selected, state.garage).prRating
    }

    ModalCardScaffold(
        title = "CARRIÈRE & MODES",
        subtitle = "EURO RALLY BURKINA · PILOTE (PR $playerPR)",
        onClose = { viewModel.closeModal() },
        modifier = Modifier.widthIn(max = 760.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceChipButton("HISTOIRE", tab == "story", Modifier.weight(1f)) { tab = "story" }
            ChoiceChipButton("MODES RAPIDES", tab == "quick", Modifier.weight(1f)) { tab = "quick" }
            ChoiceChipButton("DÉFIS", tab == "challenge", Modifier.weight(1f)) { tab = "challenge" }
        }

        if (tab == "story") {
            GameCatalog.CAREER_CHAPTERS.forEach { ch ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0B111D))
                        .border(1.dp, RallyColors.BorderSubtle, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(ch.name, fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = RallyColors.Gold)
                    Text("${ch.rival} · PR conseillé ${ch.recommendedPR} · +${ch.reward} CR", style = MaterialTheme.typography.labelSmall, color = RallyColors.TextMuted)
                    ch.eventIds.forEach { eid ->
                        val ev = GameCatalog.getCareerEvent(eid) ?: return@forEach
                        val unlocked = state.career.unlockedEvents.contains(ev.id) || state.career.completedEvents.contains(ev.id)
                        val done = state.career.completedEvents.contains(ev.id)
                        val stars = state.career.eventStars[ev.id] ?: 0
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(RallyColors.PanelSolid)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ev.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                                Text(
                                    "${ev.mode.uppercase()} · ${ev.trackId} · ${"★".repeat(stars)}${"☆".repeat(3 - stars)} · +${ev.rewardCash} CR",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.sp,
                                    color = if (playerPR < ch.recommendedPR) RallyColors.Cash else RallyColors.TextMuted
                                )
                            }
                            Button(
                                onClick = { viewModel.launchCareerEvent(ev) },
                                enabled = unlocked,
                                colors = ButtonDefaults.buttonColors(containerColor = RallyColors.PrimaryOrange),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(if (done) "REJOUER" else "LANCER", fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        } else {
            val list = if (tab == "quick") GameCatalog.QUICK_MODES else GameCatalog.CHALLENGES
            list.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0B111D))
                        .border(1.dp, RallyColors.BorderSubtle, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White)
                        Text("Circuit : ${GameCatalog.getTrack(item.trackId).label} · PR actuel : $playerPR", style = MaterialTheme.typography.labelSmall, color = RallyColors.TextMuted)
                    }
                    Button(
                        onClick = { viewModel.launchQuickMode(item) },
                        colors = ButtonDefaults.buttonColors(containerColor = RallyColors.PrimaryOrange),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("LANCER", fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun ShopCashModal(viewModel: GameViewModel) {
    ModalCardScaffold(title = "CRÉDITS CASH", onClose = { viewModel.closeModal() }, modifier = Modifier.widthIn(max = 420.dp)) {
        Text(
            "Les crédits se gagnent en terminant les courses, les événements de Carrière et les défis.",
            style = MaterialTheme.typography.bodyMedium,
            color = RallyColors.TextMuted
        )
        Button(
            onClick = { viewModel.closeModal() },
            colors = ButtonDefaults.buttonColors(containerColor = RallyColors.Gold, contentColor = Color(0xFF15130B)),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Text(stringResource(R.string.action_close), fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
    }
}

@Composable
fun ConfirmDialogModal(dialog: ActiveModal.ConfirmDialog, viewModel: GameViewModel) {
    ModalCardScaffold(title = dialog.title, onClose = { viewModel.closeModal() }, modifier = Modifier.widthIn(max = 420.dp)) {
        Text(dialog.message, style = MaterialTheme.typography.bodyMedium, color = RallyColors.TextMuted)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { viewModel.closeModal() },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.action_cancel), fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, color = Color.White)
            }
            Button(
                onClick = {
                    when (dialog.actionId) {
                        "to_garage" -> viewModel.returnToGarage()
                        "reset_save" -> viewModel.resetSave()
                        else -> viewModel.closeModal()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RallyColors.Danger),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.action_confirm), fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun ToastBanner(toast: ToastMessage?, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = toast != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        toast?.let {
            val borderCol = when (it.type) {
                "success" -> RallyColors.Success
                "error" -> RallyColors.Danger
                else -> RallyColors.BorderSubtle
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = RallyColors.PanelSolid,
                border = androidx.compose.foundation.BorderStroke(1.dp, borderCol)
            ) {
                Text(
                    text = it.text,
                    fontFamily = BarlowCondensed,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    letterSpacing = 1.sp,
                    color = RallyColors.TextMain,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
        }
    }
}
