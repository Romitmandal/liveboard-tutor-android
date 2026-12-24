package com.romit.liveboardtutor

import android.app.Application
import com.romit.liveboardtutor.data.BridgePreferences
import com.romit.liveboardtutor.data.BridgeStatus
import com.romit.liveboardtutor.data.LessonRepository
import com.romit.liveboardtutor.data.ThemeMode
import com.romit.liveboardtutor.player.TutorController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class LiveBoardApp : Application() {
    lateinit var preferences: BridgePreferences
        private set

    lateinit var lessonRepository: LessonRepository
        private set

    lateinit var tutorController: TutorController
        private set

    private val _bridgeStatus = MutableStateFlow(BridgeStatus())
    val bridgeStatus: StateFlow<BridgeStatus> = _bridgeStatus.asStateFlow()

    private val _themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        preferences = BridgePreferences(this)
        lessonRepository = LessonRepository(this)
        tutorController = TutorController(this, lessonRepository, preferences)
        _themeMode.value = preferences.themeMode
        _bridgeStatus.value = BridgeStatus(port = preferences.port)
    }

    fun updateBridgeStatus(transform: (BridgeStatus) -> BridgeStatus) {
        _bridgeStatus.update(transform)
    }

    fun setThemeMode(mode: ThemeMode) {
        preferences.themeMode = mode
        _themeMode.value = mode
    }

    fun cycleThemeMode(): ThemeMode {
        val next = when (_themeMode.value) {
            ThemeMode.SYSTEM -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.SYSTEM
        }
        setThemeMode(next)
        return next
    }
}
