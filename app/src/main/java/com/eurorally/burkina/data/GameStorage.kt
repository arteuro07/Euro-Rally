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
            val owned = decoded.owned.ifEmpty { listOf("skyline", "mustang") }.distinct()
            val selected = if (owned.contains(decoded.selected)) decoded.selected else owned.first()
            decoded.copy(
                owned = owned,
                selected = selected,
                selectedMode = if (decoded.selectedMode in listOf("street", "drift", "drag")) decoded.selectedMode else "street",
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
            it.id to CarPaint(color = it.defaultColor)
        }
        return GarageSave(
            cash = 5000,
            owned = listOf("skyline", "mustang"),
            selected = "skyline",
            selectedMode = "street",
            selectedTrack = "sahel",
            levels = emptyMap(),
            paints = defaultPaints
        )
    }

    companion object {
        private const val KEY_GARAGE = "euroRallyGarage_v1"
        private const val KEY_CAREER = "euroRallyCareer_v1"
        private const val KEY_SETTINGS = "euro-ui-settings"
    }
}
