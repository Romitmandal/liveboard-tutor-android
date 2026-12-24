package com.romit.liveboardtutor.data

import android.content.Context

enum class ThemeMode(val displayName: String) {
    WARM_PAPER("Warm Paper"),
    MATTE_SLATE("Matte Slate");

    companion object {
        fun fromName(name: String?): ThemeMode = when (name?.trim()?.uppercase()) {
            "MATTE_SLATE", "DARK" -> MATTE_SLATE
            "WARM_PAPER", "LIGHT", "SYSTEM" -> WARM_PAPER
            else -> WARM_PAPER
        }
    }
}

class BridgePreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var bridgeEnabled: Boolean
        get() = prefs.getBoolean(KEY_BRIDGE_ENABLED, true)
        set(value) {
            prefs.edit().putBoolean(KEY_BRIDGE_ENABLED, value).apply()
        }

    var port: Int
        get() = prefs.getInt(KEY_PORT, DEFAULT_PORT).takeIf { it in MIN_PORT..MAX_PORT } ?: DEFAULT_PORT
        set(value) {
            prefs.edit().putInt(KEY_PORT, value.coerceIn(MIN_PORT, MAX_PORT)).apply()
        }

    var themeMode: ThemeMode
        get() = ThemeMode.fromName(prefs.getString(KEY_THEME_MODE, ThemeMode.WARM_PAPER.name))
        set(value) {
            prefs.edit().putString(KEY_THEME_MODE, value.name).apply()
        }

    var autoPlayOnDraw: Boolean
        get() = prefs.getBoolean(KEY_AUTO_PLAY, true)
        set(value) {
            prefs.edit().putBoolean(KEY_AUTO_PLAY, value).apply()
        }

    var lastLessonId: String?
        get() = prefs.getString(KEY_LAST_LESSON_ID, null)
        set(value) {
            prefs.edit().putString(KEY_LAST_LESSON_ID, value).apply()
        }

    var playbackSpeed: Float
        get() = prefs.getFloat(KEY_PLAYBACK_SPEED, 1.0f).coerceIn(0.5f, 2.0f)
        set(value) {
            prefs.edit().putFloat(KEY_PLAYBACK_SPEED, value.coerceIn(0.5f, 2.0f)).apply()
        }

    var diagramsFolderUri: String?
        get() = prefs.getString(KEY_DIAGRAMS_URI, null)?.takeIf { it.isNotBlank() }
        set(value) {
            prefs.edit().putString(KEY_DIAGRAMS_URI, value).apply()
        }

    var diagramsFolderLabel: String
        get() = prefs.getString(KEY_DIAGRAMS_LABEL, null)?.takeIf { it.isNotBlank() }
            ?: DEFAULT_DIAGRAMS_LABEL
        set(value) {
            prefs.edit().putString(KEY_DIAGRAMS_LABEL, value).apply()
        }

    companion object {
        private const val PREFS_NAME = "liveboard_tutor_prefs"
        private const val KEY_BRIDGE_ENABLED = "bridge_enabled"
        private const val KEY_PORT = "bridge_port"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_AUTO_PLAY = "auto_play_on_draw"
        private const val KEY_LAST_LESSON_ID = "last_lesson_id"
        private const val KEY_PLAYBACK_SPEED = "playback_speed"
        private const val KEY_DIAGRAMS_URI = "diagrams_folder_uri"
        private const val KEY_DIAGRAMS_LABEL = "diagrams_folder_label"

        const val DEFAULT_PORT = 8085
        const val MIN_PORT = 1024
        const val MAX_PORT = 65535
        const val DEFAULT_DIAGRAMS_LABEL = "filesDir/diagrams/"
    }
}
