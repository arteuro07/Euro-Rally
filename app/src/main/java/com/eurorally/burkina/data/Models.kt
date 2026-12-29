package com.eurorally.burkina.data

import kotlinx.serialization.Serializable

@Serializable
enum class BodySilhouette {
    SPORT, MUSCLE, RALLY, GT, HYPERCAR, SUPERCAR, CLASSIC, TRACK
}

data class CarSpec(
    val id: String,
    val name: String,
    val kind: String,
    val maxSpeed: Float,
    val acceleration: Float,
    val braking: Float,
    val grip: Float,
    val steering: Float,
    val mass: Float,
    val offroadDrag: Float,
    val nitroCapacity: Float,
    val nitroPower: Float,
    val drive: String,
    val price: Int = 0,
    val silhouette: BodySilhouette = BodySilhouette.SPORT,
    val hasBigWing: Boolean = false,
    val hasRoofRack: Boolean = false,
    val defaultColor: String = "#D9A83F"
)

data class ComputedCarStats(
    val base: CarSpec,
    val maxSpeed: Float,
    val acceleration: Float,
    val braking: Float,
    val grip: Float,
    val steering: Float,
    val mass: Float,
    val offroadDrag: Float,
    val nitroCapacity: Float,
    val nitroPower: Float,
    val drive: String
) {
    val prRating: Int
        get() {
            val ratios = listOf(
                (acceleration / 45f).coerceIn(0f, 1f),
                (maxSpeed / 70f).coerceIn(0f, 1f),
                (grip / 3.6f).coerceIn(0f, 1f),
                ((2.2f - offroadDrag).coerceAtLeast(0f) / 2.2f).coerceIn(0f, 1f),
                (nitroPower / 2.1f).coerceIn(0f, 1f)
            )
            return ((ratios.sum() / 5f) * 1000f).toInt()
        }
}

enum class UpgradeKey(val id: String, val label: String, val gainText: String) {
    ENGINE("engine", "MOTEUR", "+3,5% VIT."),
    TURBO("turbo", "TURBO", "+5,5% ACC."),
    TIRES("tires", "PNEUS", "+6,5% ADH."),
    GEARBOX("gearbox", "BOÎTE", "+1,2% V / +1,8% A"),
    NITRO("nitro", "NITRO", "+12% CAP. / +4,5% P")
}

enum class PaintFinish(val id: String, val label: String) {
    METAL("metal", "MÉTALLIQUE"),
    MATTE("matte", "MAT"),
    VIVID("vivid", "VIF")
}

@Serializable
data class CarPaint(
    val color: String = "#D9A83F",
    val finish: String = "metal",
    val rimColor: String = "#B8BDC4",
    val tint: String = "#263744"
)

@Serializable
data class GarageSave(
    val cash: Int = 5000,
    val owned: List<String> = listOf("skyline", "mustang"),
    val selected: String = "skyline",
    val selectedMode: String = "street",
    val selectedTrack: String = "sahel",
    val levels: Map<String, Map<String, Int>> = emptyMap(),
    val paints: Map<String, CarPaint> = emptyMap()
)

data class TrackConfig(
    val id: String,
    val label: String,
    val surface: String,
    val lengthLabel: String,
    val difficulty: String,
    val roadColor: Long,
    val edgeColor: Long,
    val groundColor: Long,
    val skyTop: Long,
    val skyHorizon: Long,
    val reward: Int,
    val isAsphalt: Boolean
)

data class EventTarget(
    val position: Int? = null,
    val laps: Int? = null,
    val score: Int? = null,
    val time: Float? = null,
    val reaction: Float? = null,
    val speed: Float? = null
)

data class CareerChapter(
    val id: String,
    val name: String,
    val rival: String,
    val recommendedPR: Int,
    val reward: Int,
    val eventIds: List<String>
)

data class CareerEvent(
    val id: String,
    val chapterId: String,
    val title: String,
    val mode: String, // street, drift, drag, time, speedtrap
    val trackId: String,
    val target: EventTarget,
    val rewardCash: Int,
    val firstClearBonus: Int,
    val starsThresholds: List<Float>,
    val aiDifficulty: Float
)

data class QuickModeItem(
    val id: String,
    val title: String,
    val mode: String,
    val trackId: String,
    val target: EventTarget = EventTarget()
)

@Serializable
data class CareerProgress(
    val unlockedEvents: List<String> = listOf("street_01"),
    val completedEvents: List<String> = emptyList(),
    val eventStars: Map<String, Int> = emptyMap(),
    val bestTimes: Map<String, Double> = emptyMap(),
    val bestDriftScores: Map<String, Double> = emptyMap(),
    val bestDragTimes: Map<String, Double> = emptyMap(),
    val bestSpeedtraps: Map<String, Double> = emptyMap(),
    val currentChapter: String = "chapter1",
    val rivalDefeated: List<String> = emptyList()
)

@Serializable
data class UiSettings(
    val engineVolume: Int = 70,
    val effectsVolume: Int = 70,
    val musicVolume: Int = 45,
    val quality: String = "high", // low, medium, high
    val controls: String = "buttons", // buttons, joystick
    val sensitivity: Float = 1.0f,
    val soundEnabled: Boolean = true
)

enum class AppScreen {
    BOOT, GARAGE, COUNTDOWN, RACE, PAUSE, FINISH
}

enum class CameraMode(val shortLabel: String) {
    EXT("EXT"), CAPOT("CAPOT"), DYN("DYN")
}

data class StandingRow(
    val rank: Int,
    val name: String,
    val timeText: String,
    val isPlayer: Boolean = false
)

data class FinishResult(
    val success: Boolean,
    val position: Int,
    val reward: Int,
    val stars: Int,
    val isRecord: Boolean,
    val timeText: String,
    val metricText: String,
    val rows: List<StandingRow>,
    val eventId: String? = null,
    val unlockedNextEventId: String? = null,
    val mode: String = "street"
)

sealed interface ActiveModal {
    data object None : ActiveModal
    data object Settings : ActiveModal
    data object TrackSelect : ActiveModal
    data object ShopCash : ActiveModal
    data object Career : ActiveModal
    data class ConfirmDialog(
        val title: String,
        val message: String,
        val actionId: String
    ) : ActiveModal
}

data class HudSnapshot(
    val speedKmh: Float = 0f,
    val gear: Int = 1,
    val rpm: Float = 1000f,
    val nitroPercent: Float = 100f,
    val nitroActive: Boolean = false,
    val rank: Int = 1,
    val totalCars: Int = 4,
    val lap: Int = 1,
    val totalLaps: Int = 3,
    val gapToLeader: Float = 0f,
    val elapsed: Float = 0f,
    val timeText: String = "00:00",
    val isDrifting: Boolean = false,
    val driftScore: Int = 0,
    val driftCombo: Float = 1f,
    val dragDistance: Float = 0f,
    val dragTiming: String = "",
    val damagePercent: Int = 100,
    val offroad: Boolean = false,
    val modeLabel: String = "STREET",
    val radarSpeed: Float = 0f,
    val reactionTime: Float? = null
)

data class ToastMessage(
    val text: String,
    val type: String = "info", // info, success, error
    val id: Long = 0L
)
