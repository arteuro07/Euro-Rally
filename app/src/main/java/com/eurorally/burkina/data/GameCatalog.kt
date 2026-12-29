package com.eurorally.burkina.data

object GameCatalog {
    val UPGRADE_COSTS = listOf(450, 750, 1150, 1650, 2250)

    val PAINT_PALETTE = listOf(
        "#D9A83F",
        "#E33D32",
        "#168C76",
        "#2874C7",
        "#EEEEEE",
        "#20242A",
        "#8B4AB4",
        "#FF7B26"
    )

    val RIM_PALETTE = listOf(
        "#B8BDC4",
        "#E8B94E",
        "#1A1E24",
        "#E5E7EB",
        "#C84B3D",
        "#38BDF8"
    )

    val TINT_PALETTE = listOf(
        "#263744",
        "#0E1318",
        "#1C3A47",
        "#3A2C1B",
        "#4B5563"
    )

    val CAR_SPECS: List<CarSpec> = listOf(
        CarSpec("skyline", "Skyline V38", "Sport", 52f, 31f, 43f, 2.65f, 19f, 1480f, 0.72f, 100f, 1.42f, "AWD", 0, BodySilhouette.SPORT, hasBigWing = true, defaultColor = "#D9A83F"),
        CarSpec("mustang", "Fastback 1968", "Muscle", 47f, 27f, 36f, 1.85f, 14.5f, 1680f, 1.08f, 100f, 1.50f, "RWD", 0, BodySilhouette.MUSCLE, defaultColor = "#E33D32"),
        CarSpec("rally", "Sahel Rally X", "Rally", 48f, 29f, 39f, 2.35f, 17f, 1390f, 0.38f, 115f, 1.35f, "AWD", 2200, BodySilhouette.RALLY, hasBigWing = true, hasRoofRack = true, defaultColor = "#168C76"),
        CarSpec("gt", "Desert GT", "Grand Tourer", 55f, 28f, 40f, 2.15f, 16f, 1540f, 0.92f, 95f, 1.58f, "RWD", 3200, BodySilhouette.GT, defaultColor = "#2874C7"),
        CarSpec("bolide", "Bugatti Bolide Concept", "Hypercar", 62f, 39f, 48f, 3.05f, 20f, 1240f, 1.20f, 110f, 1.72f, "AWD", 12500, BodySilhouette.HYPERCAR, hasBigWing = true, defaultColor = "#2874C7"),
        CarSpec("tourbillon", "Bugatti Tourbillon 2026", "Hypercar", 61f, 38f, 49f, 3.15f, 20.5f, 1995f, 1.18f, 115f, 1.68f, "AWD", 14500, BodySilhouette.HYPERCAR, hasBigWing = true, defaultColor = "#EEEEEE"),
        CarSpec("audi_r8", "Audi R8", "Supercar", 57f, 35f, 46f, 2.85f, 19f, 1595f, 1.12f, 105f, 1.58f, "AWD", 9200, BodySilhouette.SUPERCAR, defaultColor = "#E33D32"),
        CarSpec("bmw_e34", "BMW E34 Stance", "Street", 46f, 27f, 37f, 2.05f, 15.5f, 1510f, 0.98f, 95f, 1.38f, "RWD", 4800, BodySilhouette.CLASSIC, defaultColor = "#20242A"),
        CarSpec("bmw_f22", "BMW F22 Eurofighter", "Sport", 54f, 33f, 43f, 2.55f, 18f, 1490f, 1.02f, 100f, 1.50f, "RWD", 7200, BodySilhouette.SPORT, hasBigWing = true, defaultColor = "#FF7B26"),
        CarSpec("bmw_m4_wide", "BMW M4 Widebody", "Track", 56f, 34f, 46f, 2.90f, 19f, 1560f, 1.14f, 105f, 1.52f, "RWD", 8500, BodySilhouette.TRACK, hasBigWing = true, defaultColor = "#168C76"),
        CarSpec("porsche_911", "Porsche 911 Turbo 930", "Classic Sport", 51f, 31f, 41f, 2.35f, 17f, 1190f, 1.05f, 95f, 1.44f, "RWD", 6900, BodySilhouette.CLASSIC, hasBigWing = true, defaultColor = "#EEEEEE"),
        CarSpec("challenger", "Dodge Challenger SRT", "Muscle", 53f, 33f, 39f, 2.00f, 15f, 1915f, 1.12f, 110f, 1.55f, "RWD", 7600, BodySilhouette.MUSCLE, defaultColor = "#8B4AB4"),
        CarSpec("revuelto", "Lamborghini Revuelto", "Hypercar", 60f, 39f, 48f, 3.10f, 20f, 1772f, 1.18f, 110f, 1.70f, "AWD", 13200, BodySilhouette.HYPERCAR, hasBigWing = false, defaultColor = "#FF7B26"),
        CarSpec("bmw_m8", "BMW M8", "Track", 57f, 35f, 47f, 2.95f, 19f, 1625f, 1.16f, 105f, 1.55f, "RWD", 9800, BodySilhouette.TRACK, defaultColor = "#2874C7"),
        CarSpec("aventador_roadster", "Lamborghini Aventador", "Supercar", 59f, 38f, 47f, 3.00f, 19.5f, 1625f, 1.16f, 108f, 1.66f, "AWD", 12800, BodySilhouette.SUPERCAR, defaultColor = "#D9A83F"),
        CarSpec("venevo", "Lamborghini Veneno", "Hypercar", 59f, 38f, 47f, 3.00f, 19.5f, 1450f, 1.16f, 108f, 1.68f, "AWD", 11800, BodySilhouette.HYPERCAR, hasBigWing = true, defaultColor = "#E33D32")
    )

    val CAR_BY_ID: Map<String, CarSpec> = CAR_SPECS.associateBy { it.id }

    val TRACKS: List<TrackConfig> = listOf(
        TrackConfig(
            id = "sahel",
            label = "SAHEL RALLY",
            surface = "TERRE",
            lengthLabel = "MOYEN",
            difficulty = "MOYEN",
            roadColor = 0xFF80502FL,
            edgeColor = 0xFFD49B58L,
            groundColor = 0xFF9E542DL,
            skyTop = 0xFF4A6B8AL,
            skyHorizon = 0xFFD49257L,
            reward = 1050,
            isAsphalt = false
        ),
        TrackConfig(
            id = "asphalt",
            label = "BURKINA GP",
            surface = "GOUDRON",
            lengthLabel = "LONG",
            difficulty = "DIFFICILE",
            roadColor = 0xFF30343AL,
            edgeColor = 0xFFAAAEB2L,
            groundColor = 0xFF8D7242L,
            skyTop = 0xFF1F3857L,
            skyHorizon = 0xFFC78D59L,
            reward = 1250,
            isAsphalt = true
        ),
        TrackConfig(
            id = "drift",
            label = "DRIFT DOCK",
            surface = "GOUDRON",
            lengthLabel = "COURT",
            difficulty = "TECHNIQUE",
            roadColor = 0xFF34383DL,
            edgeColor = 0xFFE5E5E5L,
            groundColor = 0xFF3B434DL,
            skyTop = 0xFF101C2EL,
            skyHorizon = 0xFF5D6A7BL,
            reward = 850,
            isAsphalt = true
        ),
        TrackConfig(
            id = "long",
            label = "SAHEL ENDURANCE",
            surface = "TERRE",
            lengthLabel = "TRÈS LONG",
            difficulty = "EXPERT",
            roadColor = 0xFF80502FL,
            edgeColor = 0xFFC18B55L,
            groundColor = 0xFF8F522BL,
            skyTop = 0xFF2B3B59L,
            skyHorizon = 0xFFE08C45L,
            reward = 1600,
            isAsphalt = false
        ),
        TrackConfig(
            id = "desert",
            label = "PISTE DES DUNES",
            surface = "SABLE",
            lengthLabel = "LONG",
            difficulty = "MOYEN",
            roadColor = 0xFF9B6338L,
            edgeColor = 0xFFE0B46DL,
            groundColor = 0xFFC28A4CL,
            skyTop = 0xFF3A6FA8L,
            skyHorizon = 0xFFE8BF7BL,
            reward = 1150,
            isAsphalt = false
        )
    )

    val TRACK_BY_ID: Map<String, TrackConfig> = TRACKS.associateBy { it.id }

    val CAREER_CHAPTERS: List<CareerChapter> = listOf(
        CareerChapter("chapter1", "LES RUES DE OUAGA", "Rival de quartier", 650, 900, listOf("street_01", "street_02", "drift_01")),
        CareerChapter("chapter2", "LA REINE DU DRIFT", "Reine du Drift", 720, 1500, listOf("drift_02", "street_03", "drift_03")),
        CareerChapter("chapter3", "ROI DU 400 M", "Roi du 400 m", 790, 2200, listOf("drag_01", "drag_02", "street_04")),
        CareerChapter("chapter4", "L'ULTIME DÉFI", "Boss Final", 860, 4000, listOf("drift_04", "drag_03", "street_05"))
    )

    val CAREER_EVENTS: List<CareerEvent> = listOf(
        CareerEvent("street_01", "chapter1", "Premier virage", "street", "sahel", EventTarget(position = 3, laps = 2), 350, 250, listOf(1f, 2f, 3f), 0.78f),
        CareerEvent("street_02", "chapter1", "Poussière rouge", "street", "desert", EventTarget(position = 2, laps = 2), 450, 300, listOf(1f, 2f, 3f), 0.84f),
        CareerEvent("drift_01", "chapter1", "Initiation à la glisse", "drift", "drift", EventTarget(score = 900), 400, 300, listOf(1500f, 1200f, 900f), 0.80f),
        CareerEvent("drift_02", "chapter2", "Couronne de fumée", "drift", "drift", EventTarget(score = 2200), 600, 400, listOf(3200f, 2700f, 2200f), 0.88f),
        CareerEvent("street_03", "chapter2", "La reine du bitume", "street", "asphalt", EventTarget(position = 2, laps = 3), 650, 450, listOf(1f, 2f, 3f), 0.94f),
        CareerEvent("drift_03", "chapter2", "Duel en travers", "drift", "drift", EventTarget(score = 3600), 750, 500, listOf(5000f, 4200f, 3600f), 1.00f),
        CareerEvent("drag_01", "chapter3", "Feux de départ", "drag", "asphalt", EventTarget(time = 14.5f, reaction = 0.45f), 600, 400, listOf(12.8f, 13.6f, 14.5f), 0.90f),
        CareerEvent("drag_02", "chapter3", "La ligne droite", "drag", "long", EventTarget(time = 12.8f, reaction = 0.32f), 800, 500, listOf(11.8f, 12.3f, 12.8f), 0.98f),
        CareerEvent("street_04", "chapter3", "Le roi du 400 m", "street", "long", EventTarget(position = 1, laps = 3), 950, 650, listOf(1f, 2f, 3f), 1.04f),
        CareerEvent("drift_04", "chapter4", "Dernière danse", "drift", "drift", EventTarget(score = 5200), 1100, 700, listOf(7000f, 6000f, 5200f), 1.08f),
        CareerEvent("drag_03", "chapter4", "Départ parfait", "drag", "asphalt", EventTarget(time = 11.9f, reaction = 0.25f), 1200, 800, listOf(10.8f, 11.4f, 11.9f), 1.12f),
        CareerEvent("street_05", "chapter4", "Boss final", "street", "asphalt", EventTarget(position = 1, laps = 4), 1600, 1200, listOf(1f, 2f, 3f), 1.16f)
    )

    val QUICK_MODES: List<QuickModeItem> = listOf(
        QuickModeItem("quick_street", "STREET · COURSE", "street", "sahel", EventTarget(position = 1, laps = 3)),
        QuickModeItem("quick_drift", "DRIFT · 120 S", "drift", "drift"),
        QuickModeItem("quick_drag", "DRAG · 400 M", "drag", "asphalt"),
        QuickModeItem("quick_free", "CONDUITE LIBRE", "free", "long")
    )

    val CHALLENGES: List<QuickModeItem> = listOf(
        QuickModeItem("time_trial", "TIME TRIAL · MOINS DE 85 S", "time", "asphalt", EventTarget(laps = 1, time = 85f)),
        QuickModeItem("speedtrap", "SPEEDTRAP · RADAR 220 KM/H", "speedtrap", "long", EventTarget(speed = 220f))
    )

    val RIVAL_NAMES = listOf("AMADOU K.", "FATOU D.", "IBRAHIMA S.")

    fun computeStats(carId: String, save: GarageSave): ComputedCarStats {
        val base = CAR_BY_ID[carId] ?: CAR_SPECS.first()
        val lv = save.levels[carId].orEmpty()
        val engine = (lv["engine"] ?: 0).coerceIn(0, 5)
        val turbo = (lv["turbo"] ?: 0).coerceIn(0, 5)
        val tires = (lv["tires"] ?: 0).coerceIn(0, 5)
        val gearbox = (lv["gearbox"] ?: 0).coerceIn(0, 5)
        val nitro = (lv["nitro"] ?: 0).coerceIn(0, 5)
        return ComputedCarStats(
            base = base,
            maxSpeed = base.maxSpeed * (1f + engine * 0.035f + gearbox * 0.012f),
            acceleration = base.acceleration * (1f + turbo * 0.055f + gearbox * 0.018f),
            braking = base.braking,
            grip = base.grip * (1f + tires * 0.065f),
            steering = base.steering,
            mass = base.mass,
            offroadDrag = base.offroadDrag,
            nitroCapacity = base.nitroCapacity * (1f + nitro * 0.12f),
            nitroPower = base.nitroPower * (1f + nitro * 0.045f),
            drive = base.drive
        )
    }

    fun raceReward(position: Int, mode: String, score: Float = 0f): Int {
        val base = when (mode) {
            "drift" -> (score / 80f).toInt().coerceIn(100, 1800)
            "drag" -> (500f + score * 100f).toInt().coerceAtLeast(250)
            else -> (1050 - (position.coerceAtLeast(1) - 1) * 210).coerceAtLeast(250)
        }
        return base.coerceAtLeast(100)
    }

    fun getCareerEvent(id: String?): CareerEvent? = CAREER_EVENTS.firstOrNull { it.id == id }
    fun getTrack(id: String?): TrackConfig = TRACK_BY_ID[id] ?: TRACKS.first()
}
