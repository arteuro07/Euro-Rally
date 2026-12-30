package com.eurorally.burkina.data

object GameCatalog {
    val UPGRADE_COSTS = listOf(450, 750, 1200, 1800, 2600)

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

    const val SHOWROOM_GLB_ASSET = "showroom/warehouse_lowpoly_garage_carport.glb"

    val CAR_SPECS: List<CarSpec> = listOf(
        // Class E
        CarSpec(
            "bmw_e34", "BMW E34 Stance", "Street", CarClass.E, 46f, 27f, 37f, 2.05f, 15.5f, 1510f, 0.98f, 95f, 1.38f, "RWD", 0, 0,
            BodySilhouette.CLASSIC, SpoilerStyle.NONE, defaultColor = "#20242A",
            glbAssetPath = "cars/bmw_e34_stance_style.meshopt.glb", modelLengthMeters = 4.72f
        ),
        CarSpec(
            "mustang", "Fastback 1968", "Muscle", CarClass.E, 47f, 27f, 36f, 1.85f, 14.5f, 1680f, 1.08f, 100f, 1.50f, "RWD", 0, 0,
            BodySilhouette.MUSCLE, SpoilerStyle.SPORT, defaultColor = "#E33D32",
            glbAssetPath = "cars/mustang-fastback-1968.meshopt.glb", modelLengthMeters = 4.66f
        ),
        // Class D
        CarSpec(
            "rally", "Sahel Rally X", "Rally", CarClass.D, 49f, 30f, 39f, 2.35f, 17f, 1390f, 0.35f, 115f, 1.38f, "AWD", 2200, 0,
            BodySilhouette.RALLY, SpoilerStyle.RALLY, hasRoofRack = true, defaultColor = "#168C76",
            glbAssetPath = "cars/nissan-skyline-v38.meshopt.glb", modelLengthMeters = 4.55f, isSharedChassis = true
        ),
        CarSpec(
            "porsche_911", "Porsche 911 Turbo", "Classic Sport", CarClass.D, 51f, 31f, 41f, 2.35f, 17f, 1190f, 1.05f, 95f, 1.44f, "RWD", 4200, 0,
            BodySilhouette.CLASSIC, SpoilerStyle.GT, defaultColor = "#EEEEEE",
            glbAssetPath = "cars/bmw_m4_widebody__www.vecarz.com.meshopt.glb", modelLengthMeters = 4.52f, isSharedChassis = true
        ),
        // Class C
        CarSpec(
            "skyline", "Skyline V38", "Sport", CarClass.C, 53f, 32f, 43f, 2.65f, 19f, 1480f, 0.72f, 100f, 1.42f, "AWD", 0, 0,
            BodySilhouette.SPORT, SpoilerStyle.GT, defaultColor = "#D9A83F",
            glbAssetPath = "cars/nissan-skyline-v38.meshopt.glb", modelLengthMeters = 4.60f
        ),
        CarSpec(
            "gt", "Desert GT", "Grand Tourer", CarClass.C, 55f, 29f, 40f, 2.15f, 16f, 1540f, 0.92f, 95f, 1.58f, "RWD", 3600, 0,
            BodySilhouette.GT, SpoilerStyle.SPORT, defaultColor = "#2874C7",
            glbAssetPath = "cars/bmw_m8.meshopt.glb", modelLengthMeters = 4.82f, isSharedChassis = true
        ),
        CarSpec(
            "challenger", "Challenger SRT", "Muscle", CarClass.C, 54f, 33f, 39f, 2.05f, 15f, 1915f, 1.12f, 110f, 1.55f, "RWD", 5600, 0,
            BodySilhouette.MUSCLE, SpoilerStyle.SPORT, defaultColor = "#8B4AB4",
            glbAssetPath = "cars/free__dodge_challenger_srt.meshopt.glb", modelLengthMeters = 4.95f
        ),
        CarSpec(
            "bmw_f22", "BMW F22 Eurofighter", "Sport", CarClass.C, 54f, 33f, 43f, 2.55f, 18f, 1490f, 1.02f, 100f, 1.50f, "RWD", 6500, 0,
            BodySilhouette.SPORT, SpoilerStyle.GT, defaultColor = "#FF7B26",
            glbAssetPath = "cars/bmw_f22_eurofighter_free.meshopt.glb", modelLengthMeters = 4.48f
        ),
        // Class B
        CarSpec(
            "bmw_m4_wide", "BMW M4 Widebody", "Track", CarClass.B, 56f, 34f, 46f, 2.90f, 19f, 1560f, 1.10f, 105f, 1.54f, "RWD", 8500, 25,
            BodySilhouette.TRACK, SpoilerStyle.GT, defaultColor = "#168C76",
            glbAssetPath = "cars/bmw_m4_widebody__www.vecarz.com.meshopt.glb", modelLengthMeters = 4.78f
        ),
        CarSpec(
            "bmw_m8", "BMW M8", "Track", CarClass.B, 57f, 35f, 47f, 2.95f, 19f, 1625f, 1.12f, 105f, 1.56f, "RWD", 9400, 35,
            BodySilhouette.TRACK, SpoilerStyle.SPORT, defaultColor = "#2874C7",
            glbAssetPath = "cars/bmw_m8.meshopt.glb", modelLengthMeters = 4.86f
        ),
        CarSpec(
            "audi_r8", "Audi R8 V10", "Supercar", CarClass.B, 58f, 36f, 46f, 2.85f, 19f, 1595f, 1.08f, 105f, 1.60f, "AWD", 10200, 40,
            BodySilhouette.SUPERCAR, SpoilerStyle.SPORT, defaultColor = "#E33D32",
            glbAssetPath = "cars/lamborghini_aventador_roadster.meshopt.glb", modelLengthMeters = 4.44f, isSharedChassis = true
        ),
        // Class A
        CarSpec(
            "venevo", "Lamborghini Veneno", "Hypercar", CarClass.A, 59f, 38f, 47f, 3.00f, 19.5f, 1450f, 1.12f, 108f, 1.68f, "AWD", 12500, 60,
            BodySilhouette.HYPERCAR, SpoilerStyle.GT, defaultColor = "#E33D32",
            glbAssetPath = "cars/lamborghini_venevo.meshopt.glb", modelLengthMeters = 5.02f
        ),
        CarSpec(
            "aventador_roadster", "Aventador Roadster", "Supercar", CarClass.A, 59f, 38f, 47f, 3.00f, 19.5f, 1625f, 1.14f, 108f, 1.66f, "AWD", 13200, 70,
            BodySilhouette.SUPERCAR, SpoilerStyle.SPORT, defaultColor = "#D9A83F",
            glbAssetPath = "cars/lamborghini_aventador_roadster.meshopt.glb", modelLengthMeters = 4.78f
        ),
        CarSpec(
            "revuelto", "Lamborghini Revuelto", "Hypercar", CarClass.A, 60f, 39f, 48f, 3.10f, 20f, 1772f, 1.15f, 110f, 1.70f, "AWD", 14200, 80,
            BodySilhouette.HYPERCAR, SpoilerStyle.NONE, defaultColor = "#FF7B26",
            glbAssetPath = "cars/free_lamborghini_revuelto.meshopt.glb", modelLengthMeters = 4.94f
        ),
        CarSpec(
            "tourbillon", "Bugatti Tourbillon", "Hypercar", CarClass.A, 61f, 39f, 49f, 3.15f, 20.5f, 1895f, 1.14f, 115f, 1.70f, "AWD", 15800, 95,
            BodySilhouette.HYPERCAR, SpoilerStyle.GT, defaultColor = "#EEEEEE",
            glbAssetPath = "cars/2026_bugatti_tourbillon.meshopt.glb", modelLengthMeters = 4.67f
        ),
        CarSpec(
            "bolide", "Bugatti Bolide", "Hypercar", CarClass.A, 63f, 40f, 49f, 3.12f, 20.5f, 1240f, 1.16f, 112f, 1.75f, "AWD", 17500, 120,
            BodySilhouette.HYPERCAR, SpoilerStyle.GT, defaultColor = "#2874C7",
            glbAssetPath = "cars/2020_bugatti_bolide_concept.meshopt.glb", modelLengthMeters = 4.76f
        )
    )

    val CAR_BY_ID: Map<String, CarSpec> = CAR_SPECS.associateBy { it.id }

    val TRACKS: List<TrackConfig> = listOf(
        TrackConfig("sahel", "SAHEL RALLY", "TERRE", "MOYEN", "MOYEN", 0xFF80502FL, 0xFFD49B58L, 0xFF9E542DL, 0xFF4A6B8AL, 0xFFD49257L, 1050, 8, false),
        TrackConfig("asphalt", "BURKINA GP", "GOUDRON", "LONG", "DIFFICILE", 0xFF30343AL, 0xFFAAAEB2L, 0xFF8D7242L, 0xFF1F3857L, 0xFFC78D59L, 1250, 10, true),
        TrackConfig("drift", "DRIFT DOCK", "GOUDRON", "COURT", "TECHNIQUE", 0xFF34383DL, 0xFFE5E5E5L, 0xFF3B434DL, 0xFF101C2EL, 0xFF5D6A7BL, 950, 8, true),
        TrackConfig("drag_strip", "OUAGA 400M STRIP", "GOUDRON", "400 M", "RÉFLEXE", 0xFF282C32L, 0xFFE8B94EL, 0xFF8C5530L, 0xFF182A44L, 0xFFDD8A4AL, 1100, 10, true, isStraightDrag = true),
        TrackConfig("long", "SAHEL ENDURANCE", "TERRE", "TRÈS LONG", "EXPERT", 0xFF80502FL, 0xFFC18B55L, 0xFF8F522BL, 0xFF2B3B59L, 0xFFE08C45L, 1600, 15, false),
        TrackConfig("desert", "PISTE DES DUNES", "SABLE", "LONG", "MOYEN", 0xFF9B6338L, 0xFFE0B46DL, 0xFFC28A4CL, 0xFF3A6FA8L, 0xFFE8BF7BL, 1150, 10, false)
    )

    val TRACK_BY_ID: Map<String, TrackConfig> = TRACKS.associateBy { it.id }

    val CAREER_CHAPTERS: List<CareerChapter> = listOf(
        CareerChapter("chapter1", "CHAPITRE 1 · RUES DE OUAGA", "KOBRA DE OUAGA", CarClass.E, 580, 1200, 20, listOf("street_01", "drift_01", "boss_01")),
        CareerChapter("chapter2", "CHAPITRE 2 · REINE DU DRIFT", "AMINA DRIFT", CarClass.D, 660, 2000, 35, listOf("drift_02", "air_01", "boss_02")),
        CareerChapter("chapter3", "CHAPITRE 3 · ROI DU 400 M", "VIPÈRE TURBO", CarClass.C, 730, 3000, 50, listOf("drag_01", "drag_02", "boss_03")),
        CareerChapter("chapter4", "CHAPITRE 4 · L'ULTIME DÉFI", "LÉGENDE DU SAHEL", CarClass.A, 820, 5000, 90, listOf("drift_04", "drag_03", "boss_04"))
    )

    val CAREER_EVENTS: List<CareerEvent> = listOf(
        CareerEvent("street_01", "chapter1", "Premier virage", "street", "sahel", EventTarget(position = 3, laps = 2), 450, 5, 250, listOf(1f, 2f, 3f), 0.78f),
        CareerEvent("drift_01", "chapter1", "Initiation à la glisse", "drift", "drift", EventTarget(score = 900), 500, 6, 300, listOf(1600f, 1200f, 900f), 0.80f),
        CareerEvent("boss_01", "chapter1", "BOSS · Kobra de Ouaga", "street", "asphalt", EventTarget(position = 1, laps = 2), 950, 18, 500, listOf(1f, 2f, 3f), 0.88f, isBoss = true),

        CareerEvent("drift_02", "chapter2", "Couronne de fumée", "drift", "drift", EventTarget(score = 2200), 700, 8, 400, listOf(3400f, 2700f, 2200f), 0.88f),
        CareerEvent("air_01", "chapter2", "Sauts des dunes", "airtime", "desert", EventTarget(airTime = 3.5f), 750, 10, 400, listOf(5.5f, 4.5f, 3.5f), 0.90f),
        CareerEvent("boss_02", "chapter2", "BOSS · Amina Drift", "drift", "drift", EventTarget(score = 3800), 1300, 28, 650, listOf(5200f, 4400f, 3800f), 0.98f, isBoss = true),

        CareerEvent("drag_01", "chapter3", "Feux de départ", "drag", "drag_strip", EventTarget(time = 13.5f, reaction = 0.45f), 800, 10, 450, listOf(11.6f, 12.5f, 13.5f), 0.90f),
        CareerEvent("drag_02", "chapter3", "Plein régime 400 m", "drag", "drag_strip", EventTarget(time = 12.0f, reaction = 0.35f), 950, 12, 500, listOf(10.6f, 11.3f, 12.0f), 0.98f),
        CareerEvent("boss_03", "chapter3", "BOSS · Vipère Turbo", "drag", "drag_strip", EventTarget(time = 11.2f, reaction = 0.30f), 1650, 38, 800, listOf(9.8f, 10.5f, 11.2f), 1.06f, isBoss = true),

        CareerEvent("drift_04", "chapter4", "Dernière danse", "drift", "drift", EventTarget(score = 5200), 1250, 15, 700, listOf(7200f, 6100f, 5200f), 1.08f),
        CareerEvent("drag_03", "chapter4", "Départ parfait", "drag", "drag_strip", EventTarget(time = 10.4f, reaction = 0.25f), 1400, 18, 800, listOf(9.2f, 9.8f, 10.4f), 1.12f),
        CareerEvent("boss_04", "chapter4", "BOSS · Légende du Sahel", "street", "long", EventTarget(position = 1, laps = 3), 2400, 75, 1400, listOf(1f, 2f, 3f), 1.16f, isBoss = true)
    )

    val QUICK_MODES: List<QuickModeItem> = listOf(
        QuickModeItem("quick_street", "STREET RACING", "3 tours · IA · Nitro", "street", "sahel", EventTarget(position = 1, laps = 3)),
        QuickModeItem("quick_drift", "DRIFT ARCADE", "120 s · Glisse & combo", "drift", "drift"),
        QuickModeItem("quick_drag", "DRAG 400 M", "Zone verte · Shift RPM", "drag", "drag_strip"),
        QuickModeItem("quick_free", "CONDUITE LIBRE", "Sahel sans limites", "free", "long")
    )

    val CHALLENGES: List<QuickModeItem> = listOf(
        QuickModeItem("time_trial", "CONTRE-LA-MONTRE", "1 tour en moins de 80 s", "time", "asphalt", EventTarget(laps = 1, time = 80f)),
        QuickModeItem("speedtrap", "RADAR DE VITESSE", "Atteindre 210 km/h", "speedtrap", "long", EventTarget(speed = 210f)),
        QuickModeItem("air_time", "DÉFI SAUTS (AIR TIME)", "Cumuler 4,0 s en l'air", "airtime", "desert", EventTarget(airTime = 4.0f))
    )

    val RIVAL_NAMES = listOf("AMADOU K.", "FATOU D.", "IBRAHIMA S.")

    fun resolveSpoiler(carId: String, paint: CarPaint): SpoilerStyle {
        if (paint.spoilerId == "default") {
            return CAR_BY_ID[carId]?.defaultSpoiler ?: SpoilerStyle.NONE
        }
        return SpoilerStyle.entries.firstOrNull { it.id == paint.spoilerId } ?: SpoilerStyle.NONE
    }

    fun resolveWrap(paint: CarPaint): WrapStyle {
        return WrapStyle.entries.firstOrNull { it.id == paint.wrapId } ?: WrapStyle.CLEAN
    }

    fun computeStats(carId: String, save: GarageSave): ComputedCarStats {
        val base = CAR_BY_ID[carId] ?: CAR_SPECS.first()
        val lv = save.levels[carId].orEmpty()
        val engine = (lv["engine"] ?: 0).coerceIn(0, 5)
        val turbo = (lv["turbo"] ?: 0).coerceIn(0, 5)
        val gearbox = (lv["gearbox"] ?: 0).coerceIn(0, 5)
        val tires = (lv["tires"] ?: 0).coerceIn(0, 5)
        val chassis = (lv["chassis"] ?: 0).coerceIn(0, 5)
        val nitro = (lv["nitro"] ?: 0).coerceIn(0, 5)
        return ComputedCarStats(
            base = base,
            maxSpeed = base.maxSpeed * (1f + engine * 0.04f + gearbox * 0.014f),
            acceleration = base.acceleration * (1f + turbo * 0.06f + gearbox * 0.02f),
            braking = base.braking * (1f + chassis * 0.04f),
            grip = base.grip * (1f + tires * 0.07f + chassis * 0.02f),
            steering = base.steering * (1f + chassis * 0.045f),
            mass = base.mass * (1f - chassis * 0.035f),
            offroadDrag = (base.offroadDrag * (1f - chassis * 0.07f)).coerceAtLeast(0.18f),
            nitroCapacity = base.nitroCapacity * (1f + nitro * 0.12f),
            nitroPower = base.nitroPower * (1f + nitro * 0.045f),
            shiftWindowBonus = gearbox * 65f,
            damageResistance = 1f - chassis * 0.09f,
            drive = base.drive
        )
    }

    fun raceRewardCash(position: Int, mode: String, score: Float = 0f): Int {
        val base = when (mode) {
            "drift" -> (score / 60f).toInt().coerceIn(180, 2200)
            "drag" -> (600f + score * 120f).toInt().coerceAtLeast(350)
            "airtime" -> (450f + score * 180f).toInt().coerceAtLeast(300)
            else -> (1200 - (position.coerceAtLeast(1) - 1) * 240).coerceAtLeast(300)
        }
        return base.coerceAtLeast(150)
    }

    fun raceRewardGold(position: Int, mode: String, success: Boolean): Int {
        if (!success) return 2
        return when {
            position == 1 && mode == "street" -> 10
            mode == "drift" || mode == "drag" || mode == "airtime" -> 7
            position == 2 -> 6
            else -> 4
        }
    }

    fun getCareerEvent(id: String?): CareerEvent? = CAREER_EVENTS.firstOrNull { it.id == id }
    fun getTrack(id: String?): TrackConfig = TRACK_BY_ID[id] ?: TRACKS.first()
}
