package com.eurorally.burkina.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.eurorally.burkina.audio.EngineAudio
import com.eurorally.burkina.data.*
import com.eurorally.burkina.engine.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.*
import kotlin.random.Random

data class AppUiState(
    val screen: AppScreen = AppScreen.BOOT,
    val bootProgress: Int = 0,
    val bootLabel: String = "INITIALISATION DU MOTEUR 3D",
    val garage: GarageSave = GarageSave(),
    val career: CareerProgress = CareerProgress(),
    val settings: UiSettings = UiSettings(),
    val previewCarId: String = "skyline",
    val selectedClassFilter: String = "ALL",
    val garageTab: String = "style", // style, upgrades, modes
    val selectedMode: String = "street", // street, drift, drag, time, free, speedtrap, airtime
    val selectedTrackId: String = "sahel",
    val activeCareerEventId: String? = null,
    val activeModal: ActiveModal = ActiveModal.None,
    val cameraMode: CameraMode = CameraMode.EXT,
    val countdownValue: Int = 3,
    val hud: HudSnapshot = HudSnapshot(),
    val finishResult: FinishResult? = null,
    val toast: ToastMessage? = null,
    val impactFlash: Float = 0f,
    val radarFlash: Float = 0f,
    val draftTrackId: String = "sahel",
    val draftMode: String = "street"
)

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = GameStorage(application)
    val audio = EngineAudio()

    private val _uiState = MutableStateFlow(AppUiState())
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    var trackData: TrackData = TrackData(GameCatalog.getTrack("sahel"))
        private set
    var physics: VehiclePhysics = VehiclePhysics(GameCatalog.computeStats("skyline", storage.loadGarage()))
        private set
    val rivals: MutableList<RivalVehicle> = mutableListOf()
    val rivalSpecs: Map<String, CarSpec> = mapOf(
        "skyline" to (GameCatalog.CAR_BY_ID["skyline"] ?: GameCatalog.CAR_SPECS.first()),
        "mustang" to (GameCatalog.CAR_BY_ID["mustang"] ?: GameCatalog.CAR_SPECS.first()),
        "bmw_m4_wide" to (GameCatalog.CAR_BY_ID["bmw_m4_wide"] ?: GameCatalog.CAR_SPECS.first())
    )
    val particles: MutableList<DustParticle> = mutableListOf()

    var renderFrameTick by mutableIntStateOf(0)
        private set
    var garageAzimuth by mutableFloatStateOf(0.64f)
    var turntableRotation by mutableFloatStateOf(0.35f)
    private var garageAngularVel = 0f
    private var garageAutoResume = 0f
    private var isDraggingGarage = false

    @Volatile var inputLeft = false
    @Volatile var inputRight = false
    @Volatile var inputGas = false
    @Volatile var inputBrake = false
    @Volatile var inputHand = false
    @Volatile var inputNitro = false
    @Volatile var inputShift = false

    private var elapsed = 0f
    private var countdownTimer = 0f
    private var lastCountdownBeep = 4
    private var playerTrackT = 0f
    private var playerLastTrackT = 0f
    private var playerLap = 1
    private var totalLaps = 3
    private var totalCars = 4
    private var dragDistance = 0f
    private var dragReactionTime: Float? = null
    private var dragLaunchState = ""
    private var dragLaunchEvalDone = false
    private var radarTriggered = false
    private var maxSpeedKmh = 0f
    private var impactCooldown = 0f
    private var aiDifficulty = 0.85f
    private var hudAccum = 0f
    private var dustAccum = 0f
    private var activeTarget = EventTarget()
    private var toastSeq = 0L

    init {
        val garage = storage.loadGarage()
        val career = storage.loadCareer()
        val settings = storage.loadSettings()
        val track = GameCatalog.getTrack(garage.selectedTrack)
        trackData = TrackData(track)
        physics = VehiclePhysics(GameCatalog.computeStats(garage.selected, garage))
        applyAudioSettings(settings)
        audio.start()

        _uiState.update {
            it.copy(
                garage = garage,
                career = career,
                settings = settings,
                previewCarId = garage.selected,
                selectedMode = garage.selectedMode,
                selectedTrackId = garage.selectedTrack,
                draftTrackId = garage.selectedTrack,
                draftMode = garage.selectedMode
            )
        }

        viewModelScope.launch {
            val steps = listOf(
                22 to "CHARGEMENT DU SALON AUTOMOBILE",
                48 to "PRÉPARATION DES 16 VÉHICULES · CLASSES E–A",
                76 to "GÉNÉRATION DES 6 PISTES & RAMPS",
                100 to "EURO RALLY PRO PRÊT"
            )
            for ((pct, label) in steps) {
                delay(240)
                _uiState.update { it.copy(bootProgress = pct, bootLabel = label) }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        audio.stop()
    }

    private fun applyAudioSettings(s: UiSettings) {
        audio.muted = !s.soundEnabled
        audio.engineVolume = s.engineVolume / 100f
        audio.sfxVolume = s.effectsVolume / 100f
    }

    fun showToast(text: String, type: String = "info") {
        val id = ++toastSeq
        _uiState.update { it.copy(toast = ToastMessage(text, type, id)) }
        viewModelScope.launch {
            delay(2100)
            if (_uiState.value.toast?.id == id) {
                _uiState.update { it.copy(toast = null) }
            }
        }
    }

    fun enterGarageFromBoot() {
        audio.beep(660f, 0.08f)
        _uiState.update { it.copy(screen = AppScreen.GARAGE, activeModal = ActiveModal.None) }
        showToast("GARAGE PRÊT", "success")
    }

    fun returnToGarage() {
        clearInputs()
        audio.activeEngine = false
        val g = _uiState.value.garage
        _uiState.update {
            it.copy(
                screen = AppScreen.GARAGE,
                activeModal = ActiveModal.None,
                previewCarId = g.selected,
                activeCareerEventId = null,
                finishResult = null,
                impactFlash = 0f,
                radarFlash = 0f
            )
        }
    }

    fun onGarageDragStart() {
        isDraggingGarage = true
        garageAutoResume = 0f
    }

    fun onGarageDragDelta(dx: Float) {
        garageAngularVel = (garageAngularVel + dx * 0.008f).coerceIn(-2.2f, 2.2f)
        garageAzimuth += dx * 0.006f
        garageAutoResume = 0f
    }

    fun onGarageDragEnd() {
        isDraggingGarage = false
        garageAutoResume = 2.6f
    }

    fun stepGarageFrame(dt: Float) {
        val step = dt.coerceIn(0f, 0.05f)
        if (!isDraggingGarage) {
            if (garageAutoResume > 0f) {
                garageAutoResume -= step
                garageAngularVel = VehiclePhysics.damp(garageAngularVel, 0f, 3.2f, step)
            } else {
                garageAngularVel = VehiclePhysics.damp(garageAngularVel, 0.24f, 2.0f, step)
            }
            garageAzimuth += garageAngularVel * step
        }
        turntableRotation += step * 0.08f
        renderFrameTick++
    }

    fun setClassFilter(cls: String) {
        val filtered = if (cls == "ALL") GameCatalog.CAR_SPECS else GameCatalog.CAR_SPECS.filter { it.carClass.label == cls }
        if (filtered.isEmpty()) return
        val st = _uiState.value
        val nextPreview = if (filtered.any { it.id == st.previewCarId }) st.previewCarId else filtered.first().id
        val nextGarage = if (st.garage.owned.contains(nextPreview)) {
            st.garage.copy(selected = nextPreview).also { storage.saveGarage(it) }
        } else st.garage
        audio.beep(520f, 0.04f)
        _uiState.update { it.copy(selectedClassFilter = cls, previewCarId = nextPreview, garage = nextGarage) }
    }

    fun cycleCar(delta: Int) {
        val filter = _uiState.value.selectedClassFilter
        val pool = if (filter == "ALL") GameCatalog.CAR_SPECS else GameCatalog.CAR_SPECS.filter { it.carClass.label == filter }
        if (pool.isEmpty()) return
        val ids = pool.map { it.id }
        val cur = _uiState.value.previewCarId
        val idx = ids.indexOf(cur).coerceAtLeast(0)
        val nextId = ids[(idx + delta + ids.size) % ids.size]
        val garage = _uiState.value.garage
        val updatedGarage = if (garage.owned.contains(nextId)) {
            garage.copy(selected = nextId).also { storage.saveGarage(it) }
        } else garage
        audio.beep(480f, 0.04f)
        _uiState.update { it.copy(previewCarId = nextId, garage = updatedGarage) }
    }

    fun setGarageTab(tab: String) {
        _uiState.update { it.copy(garageTab = tab) }
    }

    fun updatePaint(
        color: String? = null,
        finish: String? = null,
        rimColor: String? = null,
        tint: String? = null,
        spoilerId: String? = null,
        wrapId: String? = null
    ) {
        val st = _uiState.value
        val carId = st.previewCarId
        val curPaint = st.garage.paints[carId] ?: CarPaint(color = GameCatalog.CAR_BY_ID[carId]?.defaultColor ?: "#D9A83F")
        val nextPaint = curPaint.copy(
            color = color ?: curPaint.color,
            finish = finish ?: curPaint.finish,
            rimColor = rimColor ?: curPaint.rimColor,
            tint = tint ?: curPaint.tint,
            spoilerId = spoilerId ?: curPaint.spoilerId,
            wrapId = wrapId ?: curPaint.wrapId
        )
        val nextGarage = st.garage.copy(paints = st.garage.paints + (carId to nextPaint))
        storage.saveGarage(nextGarage)
        _uiState.update { it.copy(garage = nextGarage) }
    }

    fun selectOrBuySpoiler(style: SpoilerStyle) {
        val st = _uiState.value
        if (st.garage.unlockedSpoilers.contains(style.id)) {
            updatePaint(spoilerId = style.id)
            audio.beep(520f, 0.04f)
            return
        }
        if (st.garage.gold < style.goldCost) {
            showToast("OR INSUFFISANT · ${style.goldCost} OR REQUIS", "error")
            audio.beep(220f, 0.1f)
            return
        }
        val carId = st.previewCarId
        val curPaint = st.garage.paints[carId] ?: CarPaint(color = GameCatalog.CAR_BY_ID[carId]?.defaultColor ?: "#D9A83F")
        val nextPaint = curPaint.copy(spoilerId = style.id)
        val nextGarage = st.garage.copy(
            gold = st.garage.gold - style.goldCost,
            unlockedSpoilers = st.garage.unlockedSpoilers + style.id,
            paints = st.garage.paints + (carId to nextPaint)
        )
        storage.saveGarage(nextGarage)
        audio.beep(840f, 0.1f)
        _uiState.update { it.copy(garage = nextGarage) }
        showToast("AILERON ${style.label} DÉBLOQUÉ !", "success")
    }

    fun selectOrBuyWrap(wrap: WrapStyle) {
        val st = _uiState.value
        if (st.garage.unlockedWraps.contains(wrap.id)) {
            updatePaint(wrapId = wrap.id)
            audio.beep(520f, 0.04f)
            return
        }
        if (st.garage.gold < wrap.goldCost) {
            showToast("OR INSUFFISANT · ${wrap.goldCost} OR REQUIS", "error")
            audio.beep(220f, 0.1f)
            return
        }
        val carId = st.previewCarId
        val curPaint = st.garage.paints[carId] ?: CarPaint(color = GameCatalog.CAR_BY_ID[carId]?.defaultColor ?: "#D9A83F")
        val nextPaint = curPaint.copy(wrapId = wrap.id)
        val nextGarage = st.garage.copy(
            gold = st.garage.gold - wrap.goldCost,
            unlockedWraps = st.garage.unlockedWraps + wrap.id,
            paints = st.garage.paints + (carId to nextPaint)
        )
        storage.saveGarage(nextGarage)
        audio.beep(840f, 0.1f)
        _uiState.update { it.copy(garage = nextGarage) }
        showToast("WRAP ${wrap.label} DÉBLOQUÉ !", "success")
    }

    fun buyPreviewCar() {
        val st = _uiState.value
        val spec = GameCatalog.CAR_BY_ID[st.previewCarId] ?: return
        if (st.garage.owned.contains(spec.id)) return
        if (st.garage.cash < spec.price) {
            showToast("CRÉDITS INSUFFISANTS · MANQUE ${spec.price - st.garage.cash} CR", "error")
            audio.beep(220f, 0.12f)
            return
        }
        if (st.garage.gold < spec.goldPrice) {
            showToast("OR INSUFFISANT · MANQUE ${spec.goldPrice - st.garage.gold} OR", "error")
            audio.beep(220f, 0.12f)
            return
        }
        val nextGarage = st.garage.copy(
            cash = st.garage.cash - spec.price,
            gold = st.garage.gold - spec.goldPrice,
            owned = st.garage.owned + spec.id,
            selected = spec.id
        )
        storage.saveGarage(nextGarage)
        audio.beep(880f, 0.12f)
        _uiState.update { it.copy(garage = nextGarage) }
        showToast("ACHAT CONFIRMÉ · ${spec.name.uppercase()}", "success")
    }

    fun buyUpgrade(upgrade: UpgradeKey) {
        val st = _uiState.value
        val carId = st.previewCarId
        if (!st.garage.owned.contains(carId)) {
            showToast("ACHÈTE D'ABORD CE VÉHICULE", "error")
            return
        }
        val carLevels = st.garage.levels[carId].orEmpty().toMutableMap()
        val curLv = (carLevels[upgrade.id] ?: 0).coerceIn(0, 5)
        if (curLv >= 5) return
        val cost = GameCatalog.UPGRADE_COSTS[curLv]
        if (st.garage.cash < cost) {
            showToast("CRÉDITS INSUFFISANTS", "error")
            audio.beep(220f, 0.12f)
            return
        }
        carLevels[upgrade.id] = curLv + 1
        val nextLevels = st.garage.levels + (carId to carLevels)
        val nextGarage = st.garage.copy(cash = st.garage.cash - cost, levels = nextLevels)
        storage.saveGarage(nextGarage)
        audio.beep(780f, 0.09f)
        _uiState.update { it.copy(garage = nextGarage) }
        showToast("TUNING ${upgrade.label} NIV ${curLv + 1}", "success")
    }

    fun selectModeFromGarage(mode: String) {
        val track = when (mode) {
            "drift" -> "drift"
            "drag" -> "drag_strip"
            else -> "sahel"
        }
        val nextGarage = _uiState.value.garage.copy(selectedMode = mode, selectedTrack = track)
        storage.saveGarage(nextGarage)
        _uiState.update {
            it.copy(
                garage = nextGarage,
                selectedMode = mode,
                selectedTrackId = track,
                draftMode = mode,
                draftTrackId = track
            )
        }
    }

    fun launchFromGarage() {
        val st = _uiState.value
        if (!st.garage.owned.contains(st.previewCarId)) {
            buyPreviewCar()
            return
        }
        startRace(
            mode = st.selectedMode,
            trackId = st.selectedTrackId,
            eventId = null,
            target = EventTarget(laps = if (st.selectedMode == "time") 1 else 3),
            difficulty = 0.90f
        )
    }

    fun launchCareerEvent(event: CareerEvent) {
        startRace(
            mode = event.mode,
            trackId = event.trackId,
            eventId = event.id,
            target = event.target,
            difficulty = event.aiDifficulty
        )
    }

    fun launchQuickMode(item: QuickModeItem) {
        startRace(
            mode = item.mode,
            trackId = item.trackId,
            eventId = null,
            target = item.target,
            difficulty = 0.96f
        )
    }

    fun startRace(
        mode: String,
        trackId: String,
        eventId: String?,
        target: EventTarget,
        difficulty: Float
    ) {
        val st = _uiState.value
        val carId = if (st.garage.owned.contains(st.garage.selected)) st.garage.selected else st.garage.owned.first()
        val stats = GameCatalog.computeStats(carId, st.garage)
        val effectiveTrackId = if (mode == "drag") "drag_strip" else trackId
        val trackCfg = GameCatalog.getTrack(effectiveTrackId)
        trackData = TrackData(trackCfg)
        physics = VehiclePhysics(stats)

        val startSample = trackData.sampleAt(0f)
        val startYaw = atan2(-startSample.tx, -startSample.tz)
        val playerStartX = if (mode == "drag") -2.6f else startSample.x
        physics.reset(playerStartX, startSample.z, startYaw)

        rivals.clear()
        val rivalCarIds = listOf("mustang", "skyline", "bmw_m4_wide")
        val rivalColors = listOf(0xFFE6E0D3L, 0xFF277C56L, 0xFFB33D30L)
        if (mode == "drag") {
            val bossEvent = GameCatalog.getCareerEvent(eventId)
            val rivalName = if (bossEvent?.isBoss == true) {
                GameCatalog.CAREER_CHAPTERS.firstOrNull { it.id == bossEvent.chapterId }?.bossName ?: "RIVAL DRAG"
            } else "AMADOU K."
            rivals.add(
                RivalVehicle(
                    index = 0,
                    name = rivalName,
                    carId = "bmw_m4_wide",
                    color = if (bossEvent?.isBoss == true) 0xFFE33D32L else 0xFF2874C7L,
                    progress = 0f,
                    lateralOffset = 2.6f,
                    targetOffset = 2.6f,
                    x = 2.6f,
                    z = 0f,
                    yaw = 0f,
                    paceFactor = 0.86f * difficulty
                )
            )
        } else if (mode != "free" && mode != "time" && mode != "drift" && mode != "speedtrap" && mode != "airtime") {
            val offsets = listOf(0.014f, 0.024f, 0.034f)
            for (i in 0 until 3) {
                val p = trackData.sampleAt(offsets[i])
                val lat = (i - 1) * 2.8f
                rivals.add(
                    RivalVehicle(
                        index = i,
                        name = GameCatalog.RIVAL_NAMES[i],
                        carId = rivalCarIds[i],
                        color = rivalColors[i],
                        progress = offsets[i],
                        lateralOffset = lat,
                        targetOffset = lat,
                        x = p.x + p.sx * lat,
                        z = p.z + p.sz * lat,
                        yaw = atan2(-p.tx, -p.tz),
                        paceFactor = (0.78f + i * 0.09f) * difficulty
                    )
                )
            }
        }
        totalCars = 1 + rivals.size
        particles.clear()
        clearInputs()

        elapsed = 0f
        countdownTimer = 3.1f
        lastCountdownBeep = 4
        playerTrackT = 0f
        playerLastTrackT = 0f
        playerLap = 1
        totalLaps = target.laps ?: if (mode == "time") 1 else 3
        dragDistance = 0f
        dragReactionTime = null
        dragLaunchState = ""
        dragLaunchEvalDone = false
        radarTriggered = false
        maxSpeedKmh = 0f
        impactCooldown = 0f
        aiDifficulty = difficulty
        activeTarget = target
        hudAccum = 0f
        dustAccum = 0f

        audio.activeEngine = true
        audio.targetRpm = 1400f
        audio.throttle = 0f

        val modeLabel = when (mode) {
            "drift" -> "DRIFT"
            "drag" -> "DRAG 400M"
            "free" -> "LIBRE"
            "time" -> "TIME TRIAL"
            "speedtrap" -> "RADAR"
            "airtime" -> "AIR TIME"
            else -> "STREET"
        }

        val targetText = when (mode) {
            "speedtrap" -> "OBJ. ${(target.speed ?: 210f).toInt()} KM/H"
            "airtime" -> "OBJ. %.1f S EN L'AIR".format(target.airTime ?: 4.0f)
            "drift" -> if (target.score != null) "OBJ. ${target.score} PTS" else "120 S MAX"
            "drag" -> if (target.time != null) "OBJ. %.1f S".format(target.time) else "400 M"
            else -> ""
        }

        _uiState.update {
            it.copy(
                screen = AppScreen.COUNTDOWN,
                selectedMode = mode,
                selectedTrackId = effectiveTrackId,
                activeCareerEventId = eventId,
                activeModal = ActiveModal.None,
                countdownValue = 3,
                finishResult = null,
                impactFlash = 0f,
                radarFlash = 0f,
                hud = HudSnapshot(
                    lap = 1,
                    totalLaps = totalLaps,
                    totalCars = totalCars,
                    rank = totalCars,
                    modeLabel = modeLabel,
                    nitroPercent = 100f,
                    countdownFloat = countdownTimer,
                    targetText = targetText
                )
            )
        }
    }

    fun restartRace() {
        val st = _uiState.value
        startRace(
            mode = st.selectedMode,
            trackId = st.selectedTrackId,
            eventId = st.activeCareerEventId,
            target = activeTarget,
            difficulty = aiDifficulty
        )
    }

    fun nextRace() {
        val st = _uiState.value
        val finish = st.finishResult
        if (finish?.unlockedNextEventId != null) {
            val nextEv = GameCatalog.getCareerEvent(finish.unlockedNextEventId)
            if (nextEv != null) {
                launchCareerEvent(nextEv)
                return
            }
        }
        if (st.activeCareerEventId != null && finish?.success == true) {
            returnToGarage()
            return
        }
        val ids = GameCatalog.TRACKS.map { it.id }
        val nextIdx = (ids.indexOf(st.selectedTrackId) + 1) % ids.size
        startRace(st.selectedMode, ids[nextIdx], null, EventTarget(laps = 3), 0.92f)
    }

    fun pauseRace() {
        if (_uiState.value.screen == AppScreen.RACE || _uiState.value.screen == AppScreen.COUNTDOWN) {
            clearInputs()
            audio.activeEngine = false
            _uiState.update { it.copy(screen = AppScreen.PAUSE, activeModal = ActiveModal.None) }
        }
    }

    fun resumeRace() {
        if (_uiState.value.screen == AppScreen.PAUSE) {
            audio.activeEngine = true
            _uiState.update {
                it.copy(
                    screen = if (countdownTimer > 0f) AppScreen.COUNTDOWN else AppScreen.RACE,
                    activeModal = ActiveModal.None
                )
            }
        }
    }

    fun cycleCamera() {
        val all = CameraMode.entries
        val next = all[(all.indexOf(_uiState.value.cameraMode) + 1) % all.size]
        _uiState.update { it.copy(cameraMode = next) }
    }

    fun openModal(modal: ActiveModal) {
        val st = _uiState.value
        if (modal is ActiveModal.TrackSelect) {
            _uiState.update { it.copy(activeModal = modal, draftTrackId = st.selectedTrackId, draftMode = st.selectedMode) }
        } else {
            _uiState.update { it.copy(activeModal = modal) }
        }
    }

    fun closeModal() {
        _uiState.update { it.copy(activeModal = ActiveModal.None) }
    }

    fun updateDraftTrack(trackId: String) {
        _uiState.update { it.copy(draftTrackId = trackId) }
    }

    fun updateDraftMode(mode: String) {
        _uiState.update { it.copy(draftMode = mode) }
    }

    fun applyTrackSelection() {
        val st = _uiState.value
        val nextTrack = if (st.draftMode == "drag") "drag_strip" else st.draftTrackId
        val nextGarage = st.garage.copy(selectedTrack = nextTrack, selectedMode = st.draftMode)
        storage.saveGarage(nextGarage)
        trackData = TrackData(GameCatalog.getTrack(nextTrack))
        _uiState.update {
            it.copy(
                garage = nextGarage,
                selectedTrackId = nextTrack,
                selectedMode = st.draftMode,
                activeModal = ActiveModal.None
            )
        }
        showToast("CIRCUIT : ${trackData.config.label}", "success")
    }

    fun updateSettings(transform: (UiSettings) -> UiSettings) {
        val next = transform(_uiState.value.settings)
        storage.saveSettings(next)
        applyAudioSettings(next)
        _uiState.update { it.copy(settings = next) }
    }

    fun resetSave() {
        storage.resetAll()
        val garage = storage.loadGarage()
        val career = storage.loadCareer()
        trackData = TrackData(GameCatalog.getTrack(garage.selectedTrack))
        physics = VehiclePhysics(GameCatalog.computeStats(garage.selected, garage))
        _uiState.update {
            it.copy(
                garage = garage,
                career = career,
                previewCarId = garage.selected,
                selectedClassFilter = "ALL",
                selectedMode = garage.selectedMode,
                selectedTrackId = garage.selectedTrack,
                activeModal = ActiveModal.None,
                screen = AppScreen.GARAGE
            )
        }
        showToast("SAUVEGARDE RÉINITIALISÉE", "info")
    }

    fun clearInputs() {
        inputLeft = false
        inputRight = false
        inputGas = false
        inputBrake = false
        inputHand = false
        inputNitro = false
        inputShift = false
    }

    fun stepRaceFrame(rawDt: Float) {
        val st = _uiState.value
        if (st.screen != AppScreen.COUNTDOWN && st.screen != AppScreen.RACE) return
        val dt = rawDt.coerceIn(0f, 0.05f)

        if (st.impactFlash > 0f || st.radarFlash > 0f) {
            _uiState.update {
                it.copy(
                    impactFlash = (it.impactFlash - dt * 2.5f).coerceAtLeast(0f),
                    radarFlash = (it.radarFlash - dt * 2.2f).coerceAtLeast(0f)
                )
            }
        }
        if (impactCooldown > 0f) impactCooldown -= dt

        // Particle update
        var pi = particles.size - 1
        while (pi >= 0) {
            val pt = particles[pi]
            pt.x += pt.vx * dt
            pt.y += pt.vy * dt
            pt.z += pt.vz * dt
            pt.life -= dt
            if (pt.life <= 0f) particles.removeAt(pi)
            pi--
        }

        val mode = st.selectedMode
        val isDrag = mode == "drag"

        if (st.screen == AppScreen.COUNTDOWN) {
            countdownTimer -= dt
            val disp = ceil(countdownTimer).toInt().coerceAtLeast(0)
            val greenZone = isDrag && countdownTimer in 0.05f..0.95f

            if (disp != lastCountdownBeep && disp in 1..3) {
                lastCountdownBeep = disp
                audio.beep(if (disp == 1 && isDrag) 620f else 480f, 0.11f)
                _uiState.update { it.copy(countdownValue = disp) }
            }

            if (countdownTimer <= 0f) {
                audio.beep(880f, 0.18f)
                if (isDrag && !dragLaunchEvalDone) {
                    dragLaunchEvalDone = true
                    dragLaunchState = if (inputGas) "PERFECT LAUNCH" else "LATE"
                    physics.applyLaunchBoost(dragLaunchState)
                    if (dragLaunchState == "PERFECT LAUNCH") {
                        dragReactionTime = 0.08f
                        showToast("DÉPART PARFAIT !", "success")
                    }
                } else {
                    showToast("GO ! BONNE COURSE", "success")
                }
                _uiState.update {
                    it.copy(
                        screen = AppScreen.RACE,
                        countdownValue = 0,
                        hud = it.hud.copy(launchZoneActive = false, launchState = dragLaunchState, countdownFloat = 0f)
                    )
                }
            } else {
                // Keep countdown HUD smooth for Drag green zone meter
                hudAccum += dt
                if (hudAccum >= 0.05f) {
                    hudAccum = 0f
                    _uiState.update {
                        it.copy(
                            hud = it.hud.copy(
                                launchZoneActive = greenZone,
                                countdownFloat = countdownTimer.coerceAtLeast(0f),
                                rpm = if (inputGas) (4800f + sin(countdownTimer * 18f) * 350f) else 1200f
                            )
                        )
                    }
                }
            }
            audio.targetRpm = if (inputGas) 4600f else 1300f
            audio.throttle = if (inputGas) 0.85f else 0f
            renderFrameTick++
            return
        }

        elapsed += dt
        if (isDrag && dragReactionTime == null && inputGas) {
            dragReactionTime = elapsed.coerceIn(0.05f, 3.0f)
            if (dragLaunchState == "LATE" && elapsed < 0.35f) {
                dragLaunchState = "GOOD LAUNCH"
                physics.applyLaunchBoost("GOOD LAUNCH")
            }
        }

        val (closestIdx, _, lat) = trackData.findClosest(physics.x, physics.z, playerTrackT)
        val isOffroad = !isDrag && abs(lat) > 7.8f
        val newTrackT = closestIdx.toFloat() / trackData.pointCount

        if (!isDrag && playerLastTrackT > 0.82f && newTrackT < 0.18f && physics.forwardSpeed > 2f) {
            playerLap++
            audio.beep(720f, 0.1f)
            if (mode == "street" || mode == "time") {
                showToast("TOUR $playerLap / $totalLaps", "info")
            }
        }
        playerLastTrackT = newTrackT
        playerTrackT = newTrackT

        // Update AI rivals (curvature-aware braking, lateral overtake avoidance, gentle rubber-banding)
        val playerScoreSoFar = if (isDrag) (-physics.z / 400f) else (playerLap - 1) + playerTrackT
        for (rv in rivals) {
            if (isDrag) {
                val targetSpeed = 34f + rv.paceFactor * 16f
                rv.speed = VehiclePhysics.damp(rv.speed, targetSpeed, 1.35f, dt)
                rv.forwardSpeed = rv.speed
                rv.z -= rv.speed * dt
                rv.x = rv.lateralOffset
                rv.yaw = 0f
                rv.progress = (-rv.z / 400f).coerceIn(0f, 1.2f)
            } else {
                rv.laneTimer -= dt
                if (rv.laneTimer <= 0f) {
                    rv.targetOffset = (Random.nextFloat() - 0.5f) * 6.8f
                    rv.laneTimer = 2.0f + Random.nextFloat() * 3.0f
                }

                // Avoid stacking on top of the player or other rivals directly ahead
                val avoidPlayerDist = hypot(rv.x - physics.x, rv.z - physics.z)
                if (avoidPlayerDist < 9.5f && abs(rv.lateralOffset) < 4.5f) {
                    val pushSide = if (rv.x >= physics.x) 1f else -1f
                    rv.targetOffset = (pushSide * 3.8f).coerceIn(-4.6f, 4.6f)
                } else {
                    for (other in rivals) {
                        if (other.index == rv.index) continue
                        val dProgress = (other.progress - rv.progress + 1f) % 1f
                        if (dProgress in 0.002f..0.045f && abs(other.lateralOffset - rv.lateralOffset) < 2.5f) {
                            rv.targetOffset = if (other.lateralOffset >= 0f) -3.4f else 3.4f
                            break
                        }
                    }
                }

                rv.lateralOffset = VehiclePhysics.damp(rv.lateralOffset, rv.targetOffset, 1.85f, dt)

                // Look ahead along the circuit for upcoming corners and brake proportionally
                val look1 = trackData.sampleAt((rv.progress + 0.025f) % 1f)
                val look2 = trackData.sampleAt((rv.progress + 0.055f) % 1f)
                val upcomingCurvature = max(abs(look1.curvature), abs(look2.curvature))
                val cornerFactor = (1f - upcomingCurvature * 14f).coerceIn(0.62f, 1.0f)

                // Gentle competitive rubber-banding (±8%) to keep duels exciting
                val rivalScore = (rv.lap - 1) + rv.progress
                val gap = playerScoreSoFar - rivalScore
                val rubberBand = (1f + gap * 0.25f).coerceIn(0.92f, 1.08f)

                val straightSpeed = (31f + rv.paceFactor * 15f) * rubberBand
                val targetSpeed = straightSpeed * cornerFactor
                val dampRate = if (targetSpeed < rv.speed) 2.9f else 1.45f
                rv.speed = VehiclePhysics.damp(rv.speed, targetSpeed, dampRate, dt)
                rv.forwardSpeed = rv.speed

                val prevP = rv.progress
                rv.progress = (rv.progress + (rv.speed / trackData.totalLength) * dt) % 1f
                if (prevP > 0.85f && rv.progress < 0.15f) rv.lap++
                val rs = trackData.sampleAt(rv.progress)
                rv.x = rs.x + rs.sx * rv.lateralOffset
                rv.z = rs.z + rs.sz * rv.lateralOffset
                rv.yaw = atan2(-rs.tx, -rs.tz)
            }
        }

        val playerScoreDist = if (isDrag) (-physics.z / 400f) else (playerLap - 1) + playerTrackT
        val rank = if (rivals.isEmpty()) 1 else {
            1 + rivals.count { (if (isDrag) it.progress else (it.lap - 1) + it.progress) > playerScoreDist }
        }
        val leaderDist = rivals.maxOfOrNull { if (isDrag) it.progress else (it.lap - 1) + it.progress } ?: playerScoreDist
        val gapSec = ((max(leaderDist, playerScoreDist) - playerScoreDist) * (if (isDrag) 400f else trackData.totalLength) / max(10f, abs(physics.forwardSpeed) + 18f))

        val steerVal = (if (inputRight) 1f else 0f) - (if (inputLeft) 1f else 0f)
        val input = RaceInput(
            throttle = if (inputGas) 1f else 0f,
            brake = if (inputBrake) 1f else 0f,
            steer = if (isDrag) steerVal * 0.25f else steerVal,
            handbrake = inputHand,
            nitro = inputNitro,
            shiftPressed = inputShift
        )
        val hit = physics.step(
            input = input,
            dt = dt,
            isOffroad = isOffroad,
            rank = rank,
            isDragMode = isDrag,
            isDriftMode = mode == "drift",
            obstacles = trackData.obstacles,
            rivals = rivals,
            ramps = trackData.ramps
        )

        if (physics.justLaunchedJump) {
            audio.beep(640f, 0.08f)
            showToast("SAUT !", "success")
        }
        if (physics.justLanded && physics.currentAirTime >= 0.4f) {
            audio.impact(10f)
            showToast("AIR TIME +%.1f S !".format(physics.currentAirTime), "success")
            spawnDustBurst(physics.x, physics.z, 0xFFE6BE7AL, 4)
        }

        if (hit > 6f && impactCooldown <= 0f) {
            impactCooldown = 0.42f
            audio.impact(hit)
            _uiState.update { it.copy(impactFlash = (hit / 40f).coerceIn(0.2f, 0.7f)) }
            spawnDustBurst(physics.x, physics.z, 0xFFFFA33AL, 5)
            showToast(if (physics.damage > 55f) "VÉHICULE ENDOMMAGÉ" else "CHOC !", "error")
        }

        val speedKmh = abs(physics.forwardSpeed) * 3.6f
        maxSpeedKmh = max(maxSpeedKmh, speedKmh)
        if (isDrag) {
            dragDistance = (-physics.z).coerceAtLeast(0f)
        }

        // Radar speedtrap flash
        val radarTarget = activeTarget.speed ?: 210f
        if (mode == "speedtrap" && !radarTriggered && speedKmh >= radarTarget) {
            radarTriggered = true
            audio.beep(980f, 0.16f)
            _uiState.update { it.copy(radarFlash = 1f) }
            showToast("FLASH RADAR ! ${speedKmh.toInt()} KM/H", "success")
        }

        // Dust, tire smoke & orange drift sparks
        val maxParticles = when (st.settings.quality) {
            "low" -> 20
            "medium" -> 38
            else -> 64
        }
        dustAccum += dt
        if ((physics.isDrifting || (isOffroad && speedKmh > 25f)) && dustAccum > 0.045f && particles.size < maxParticles) {
            dustAccum = 0f
            val dustCol = when {
                !isOffroad && trackData.config.isAsphalt -> 0xFFD9DCE0L
                trackData.config.id == "desert" -> 0xFFE6BE7AL
                else -> 0xFFCE8A54L
            }
            spawnDustBurst(physics.x, physics.z, dustCol, if (physics.isDrifting) 2 else 1)
            if (physics.isDrifting && physics.driftAngle > 16f && Random.nextFloat() < 0.55f) {
                spawnDustBurst(physics.x, physics.z, 0xFFFFA826L, 1, size = 0.18f)
            }
        }

        audio.targetRpm = physics.rpm
        audio.throttle = input.throttle
        audio.nitroActive = physics.nitroActive

        val progressPercent = when (mode) {
            "drag" -> (dragDistance / 400f * 100f).coerceIn(0f, 100f)
            "drift" -> (elapsed / 120f * 100f).coerceIn(0f, 100f)
            "airtime" -> ((physics.airTimeTotal / (activeTarget.airTime ?: 4.0f)) * 100f).coerceIn(0f, 100f)
            "speedtrap" -> ((maxSpeedKmh / radarTarget) * 100f).coerceIn(0f, 100f)
            else -> (((playerLap - 1) + playerTrackT) / totalLaps.coerceAtLeast(1) * 100f).coerceIn(0f, 100f)
        }

        val finished = when (mode) {
            "drift" -> elapsed >= 120f
            "drag" -> dragDistance >= 400f || elapsed >= 35f
            "street", "time" -> playerLap > totalLaps || elapsed >= 240f
            "speedtrap" -> (radarTriggered && elapsed > 2f) || elapsed >= 45f
            "airtime" -> physics.airTimeTotal >= (activeTarget.airTime ?: 4.0f) || elapsed >= 70f
            else -> false
        }

        if (finished) {
            finishRace(rank)
            return
        }

        hudAccum += dt
        if (hudAccum >= 0.05f) {
            hudAccum = 0f
            val displayTime = when (mode) {
                "drift" -> (120f - elapsed).coerceAtLeast(0f)
                "airtime" -> (70f - elapsed).coerceAtLeast(0f)
                else -> elapsed
            }
            _uiState.update {
                it.copy(
                    hud = HudSnapshot(
                        speedKmh = speedKmh,
                        gear = physics.gear,
                        rpm = physics.rpm,
                        nitroPercent = (physics.nitro / physics.stats.nitroCapacity * 100f).coerceIn(0f, 100f),
                        nitroActive = physics.nitroActive,
                        rank = rank,
                        totalCars = totalCars,
                        lap = playerLap.coerceAtMost(totalLaps),
                        totalLaps = totalLaps,
                        progressPercent = progressPercent,
                        gapToLeader = gapSec,
                        elapsed = elapsed,
                        timeText = formatTime(displayTime),
                        isDrifting = physics.isDrifting,
                        driftScore = physics.driftScore.toInt(),
                        driftCombo = physics.driftCombo,
                        dragDistance = dragDistance,
                        dragTiming = physics.dragTiming,
                        launchState = dragLaunchState,
                        launchZoneActive = false,
                        countdownFloat = 0f,
                        damagePercent = (100 - physics.damage.toInt()).coerceIn(0, 100),
                        offroad = isOffroad,
                        modeLabel = it.hud.modeLabel,
                        radarSpeed = maxSpeedKmh,
                        radarTriggered = radarTriggered,
                        airTimeTotal = physics.airTimeTotal,
                        currentAirTime = physics.currentAirTime,
                        isAirborne = physics.isAirborne,
                        targetText = it.hud.targetText
                    )
                )
            }
        }

        renderFrameTick++
    }

    private fun spawnDustBurst(x: Float, z: Float, color: Long, count: Int, size: Float = 0.42f) {
        val bx = sin(physics.yaw)
        val bz = cos(physics.yaw)
        repeat(count) {
            particles.add(
                DustParticle(
                    x = x + bx * 2.1f + (Random.nextFloat() - 0.5f) * 1.4f,
                    y = 0.25f + Random.nextFloat() * 0.35f,
                    z = z + bz * 2.1f + (Random.nextFloat() - 0.5f) * 1.4f,
                    vx = (Random.nextFloat() - 0.5f) * 2.6f,
                    vy = 0.8f + Random.nextFloat() * 1.7f,
                    vz = (Random.nextFloat() - 0.5f) * 2.6f,
                    life = 0.42f + Random.nextFloat() * 0.35f,
                    maxLife = 0.78f,
                    size = size + Random.nextFloat() * 0.35f,
                    color = color
                )
            )
        }
    }

    private fun finishRace(finalRank: Int) {
        clearInputs()
        audio.activeEngine = false
        audio.beep(880f, 0.22f)

        val st = _uiState.value
        val mode = st.selectedMode
        val trackId = st.selectedTrackId
        val event = GameCatalog.getCareerEvent(st.activeCareerEventId)
        val driftPts = physics.driftScore.toInt()
        val airSec = physics.airTimeTotal
        val timeText = formatTime(elapsed)
        val recordKey = "$trackId:$mode"

        var career = st.career
        var garage = st.garage
        var stars = 0
        var isRecord = false
        var isBossVictory = false
        var bonusLabel = ""
        var success = true
        var rewardCash: Int
        var rewardGold: Int
        var unlockedNext: String? = null

        if (event != null) {
            val firstClear = !career.completedEvents.contains(event.id)
            success = when (event.mode) {
                "drift" -> driftPts >= (event.target.score ?: 0)
                "airtime" -> airSec >= (event.target.airTime ?: 3.5f)
                "drag" -> elapsed <= (event.target.time ?: 999f)
                else -> finalRank <= (event.target.position ?: 1)
            }
            isBossVictory = event.isBoss && success
            if (success) {
                for (i in 0..2) {
                    val thresh = event.starsThresholds[i]
                    val met = when (event.mode) {
                        "drift" -> driftPts >= thresh
                        "airtime" -> airSec >= thresh
                        "drag" -> elapsed <= thresh
                        else -> finalRank <= thresh
                    }
                    if (met) stars = max(stars, 3 - i)
                }
                if (stars == 0) stars = 1
            }
            val prevStars = career.eventStars[event.id] ?: 0
            val nextStars = career.eventStars + (event.id to max(prevStars, stars))
            val nextCompleted = if (success && firstClear) career.completedEvents + event.id else career.completedEvents
            val idx = GameCatalog.CAREER_EVENTS.indexOfFirst { it.id == event.id }
            val nextEv = GameCatalog.CAREER_EVENTS.getOrNull(idx + 1)
            val nextUnlocked = if (success && nextEv != null && !career.unlockedEvents.contains(nextEv.id)) {
                unlockedNext = nextEv.id
                career.unlockedEvents + nextEv.id
            } else {
                if (success) unlockedNext = nextEv?.id
                career.unlockedEvents
            }

            val baseCash = if (success) event.rewardCash else (event.rewardCash * 0.25f).toInt()
            val firstBonus = if (success && firstClear) event.firstClearBonus else 0
            val starBonus = if (success) max(0, stars - prevStars) * 120 else 0
            val chapter = GameCatalog.CAREER_CHAPTERS.firstOrNull { it.id == event.chapterId }
            val isChapterLast = nextEv == null || nextEv.chapterId != event.chapterId
            val chCash = if (success && isChapterLast && !career.rivalDefeated.contains(event.chapterId)) chapter?.rewardCash ?: 0 else 0
            val chGold = if (success && isChapterLast && !career.rivalDefeated.contains(event.chapterId)) chapter?.rewardGold ?: 0 else 0
            val nextDefeated = if (chCash > 0) career.rivalDefeated + event.chapterId else career.rivalDefeated
            rewardCash = baseCash + firstBonus + starBonus + chCash
            rewardGold = (if (success) event.rewardGold else 2) + chGold
            if (isBossVictory) {
                bonusLabel = "BOSS VAINCU · ${chapter?.bossName ?: ""}"
            } else if (firstBonus > 0) {
                bonusLabel = "BONUS 1ÈRE VICTOIRE +$firstBonus CR"
            }

            career = career.copy(
                unlockedEvents = nextUnlocked,
                completedEvents = nextCompleted,
                eventStars = nextStars,
                currentChapter = event.chapterId,
                rivalDefeated = nextDefeated
            )
        } else {
            success = when (mode) {
                "speedtrap" -> maxSpeedKmh >= (activeTarget.speed ?: 210f)
                "time" -> elapsed <= (activeTarget.time ?: 80f)
                "airtime" -> airSec >= (activeTarget.airTime ?: 4.0f)
                else -> true
            }
            val scoreMetric = when (mode) {
                "drift" -> driftPts.toFloat()
                "airtime" -> airSec
                else -> 400f / max(1f, elapsed)
            }
            rewardCash = GameCatalog.raceRewardCash(finalRank, mode, scoreMetric)
            rewardGold = GameCatalog.raceRewardGold(finalRank, mode, success)
        }

        // Personal records
        career = when (mode) {
            "drift" -> {
                val old = career.bestDriftScores[recordKey] ?: 0.0
                isRecord = driftPts > old
                if (isRecord) career.copy(bestDriftScores = career.bestDriftScores + (recordKey to driftPts.toDouble())) else career
            }
            "drag" -> {
                val old = career.bestDragTimes[recordKey] ?: Double.MAX_VALUE
                isRecord = elapsed < old
                if (isRecord) career.copy(bestDragTimes = career.bestDragTimes + (recordKey to elapsed.toDouble())) else career
            }
            "speedtrap" -> {
                val old = career.bestSpeedtraps[recordKey] ?: 0.0
                isRecord = maxSpeedKmh > old
                if (isRecord) career.copy(bestSpeedtraps = career.bestSpeedtraps + (recordKey to maxSpeedKmh.toDouble())) else career
            }
            "airtime" -> {
                val old = career.bestAirTimes[recordKey] ?: 0.0
                isRecord = airSec > old
                if (isRecord) career.copy(bestAirTimes = career.bestAirTimes + (recordKey to airSec.toDouble())) else career
            }
            else -> {
                val old = career.bestTimes[recordKey] ?: Double.MAX_VALUE
                isRecord = elapsed < old
                if (isRecord) career.copy(bestTimes = career.bestTimes + (recordKey to elapsed.toDouble())) else career
            }
        }

        garage = garage.copy(cash = garage.cash + rewardCash, gold = garage.gold + rewardGold)
        storage.saveCareer(career)
        storage.saveGarage(garage)

        val rows = buildList {
            if (rivals.isEmpty()) {
                add(StandingRow(1, "PILOTE (${physics.stats.base.name})", timeText, isPlayer = true))
            } else {
                val allEntries = mutableListOf<Triple<Float, String, Boolean>>()
                val pDist = if (mode == "drag") (-physics.z / 400f) else (playerLap - 1) + playerTrackT
                allEntries.add(Triple(pDist, "PILOTE (${physics.stats.base.name})", true))
                rivals.forEach {
                    allEntries.add(Triple(if (mode == "drag") it.progress else (it.lap - 1) + it.progress, it.name, false))
                }
                allEntries.sortByDescending { it.first }
                allEntries.forEachIndexed { idx, entry ->
                    val label = if (entry.third) timeText else "+%.1f s".format(idx * 1.1f + 0.4f)
                    add(StandingRow(idx + 1, entry.second, label, entry.third))
                }
            }
        }

        val metricText = when (mode) {
            "drift" -> "$driftPts PTS"
            "drag" -> "%.2f s · 400 m".format(elapsed)
            "speedtrap" -> "${maxSpeedKmh.toInt()} KM/H"
            "airtime" -> "%.1f s EN L'AIR".format(airSec)
            else -> timeText
        }

        _uiState.update {
            it.copy(
                screen = AppScreen.FINISH,
                garage = garage,
                career = career,
                finishResult = FinishResult(
                    success = success,
                    position = finalRank,
                    rewardCash = rewardCash,
                    rewardGold = rewardGold,
                    stars = stars,
                    isRecord = isRecord,
                    isBossVictory = isBossVictory,
                    timeText = timeText,
                    metricText = metricText,
                    bonusLabel = bonusLabel,
                    rows = rows,
                    eventId = event?.id,
                    unlockedNextEventId = unlockedNext,
                    mode = mode
                )
            )
        }
    }

    private fun formatTime(sec: Float): String {
        val total = max(0, sec.toInt())
        val m = total / 60
        val s = total % 60
        return "%02d:%02d".format(m, s)
    }
}
