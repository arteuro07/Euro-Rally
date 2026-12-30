package com.eurorally.burkina.data

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class GameStorage(context: Context) {
    private val prefs = context.getSharedPreferences("euro_rally_burkina_prefs", Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun loadGarage(): GarageSave {
        val raw = prefs.getString(KEY_GARAGE, null) ?: return defaultGarage()
        return runCatching {
            val decoded = json.decodeFromString<GarageSave>(raw)
            val owned = (decoded.owned + listOf("bmw_e34", "mustang", "skyline"))
                .filter { GameCatalog.CAR_BY_ID.containsKey(it) }
                .distinct()
            val selected = if (owned.contains(decoded.selected)) decoded.selected else owned.first()
            val spoilers = (decoded.unlockedSpoilers + listOf("none", "sport")).distinct()
            val wraps = (decoded.unlockedWraps + listOf("clean", "stripes")).distinct()
            decoded.copy(
                owned = owned,
                unlockedSpoilers = spoilers,
                unlockedWraps = wraps,
                selected = selected,
                selectedMode = if (decoded.selectedMode in listOf("street", "drift", "drag", "time", "speedtrap", "airtime", "free")) decoded.selectedMode else "street",
                selectedTrack = if (GameCatalog.TRACK_BY_ID.containsKey(decoded.selectedTrack)) decoded.selectedTrack else "sahel"
            )
        }.getOrElse { defaultGarage() }
    }

    fun saveGarage(save: GarageSave) {
        prefs.edit().putString(KEY_GARAGE, json.encodeToString(save)).apply()
    }

    fun loadCareer(): CareerProgress {
        val raw = prefs.getString(KEY_CAREER, null) ?: return CareerProgress()
        return runCatching { json.decodeFromString<CareerProgress>(raw) }
            .getOrElse { CareerProgress() }
    }

    fun saveCareer(progress: CareerProgress) {
        prefs.edit().putString(KEY_CAREER, json.encodeToString(progress)).apply()
    }

    fun loadSettings(): UiSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return UiSettings()
        return runCatching { json.decodeFromString<UiSettings>(raw) }
            .getOrElse { UiSettings() }
    }

    fun saveSettings(settings: UiSettings) {
        prefs.edit().putString(KEY_SETTINGS, json.encodeToString(settings)).apply()
    }

    fun resetAll() {
        prefs.edit()
            .remove(KEY_GARAGE)
            .remove(KEY_CAREER)
            .apply()
    }

    private fun defaultGarage(): GarageSave {
        val defaultPaints = GameCatalog.CAR_SPECS.associate {
            it.id to CarPaint(color = it.defaultColor, wrapId = if (it.carClass == CarClass.A) "stripes" else "clean")
        }
        return GarageSave(
            cash = 6000,
            gold = 40,
            owned = listOf("bmw_e34", "mustang", "skyline"),
            unlockedSpoilers = listOf("none", "sport"),
            unlockedWraps = listOf("clean", "stripes"),
            selected = "skyline",
            selectedMode = "street",
            selectedTrack = "sahel",
            levels = emptyMap(),
            paints = defaultPaints
        )
    }

    companion object {
        private const val KEY_GARAGE = "euroRallyProGarage_v2"
        private const val KEY_CAREER = "euroRallyProCareer_v2"
        private const val KEY_SETTINGS = "euro-ui-settings"
    }
}
