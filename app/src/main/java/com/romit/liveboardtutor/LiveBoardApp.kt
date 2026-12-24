package com.romit.liveboardtutor

import android.app.Application
import com.romit.liveboardtutor.data.BridgePreferences
import com.romit.liveboardtutor.data.BridgeStatus
import com.romit.liveboardtutor.data.DiagramAnchorStore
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

    lateinit var diagramAnchorStore: DiagramAnchorStore
        private set

    lateinit var tutorController: TutorController
        private set

    private val _bridgeStatus = MutableStateFlow(BridgeStatus())
    val bridgeStatus: StateFlow<BridgeStatus> = _bridgeStatus.asStateFlow()

    private val _bridgeEnabled = MutableStateFlow(true)
    val bridgeEnabled: StateFlow<Boolean> = _bridgeEnabled.asStateFlow()

    private val _diagramsFolderUri = MutableStateFlow<String?>(null)
    val diagramsFolderUri: StateFlow<String?> = _diagramsFolderUri.asStateFlow()

    private val _diagramsFolderLabel = MutableStateFlow(BridgePreferences.DEFAULT_DIAGRAMS_LABEL)
    val diagramsFolderLabel: StateFlow<String> = _diagramsFolderLabel.asStateFlow()

    private val _themeMode = MutableStateFlow(ThemeMode.WARM_PAPER)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        preferences = BridgePreferences(this)
        lessonRepository = LessonRepository(this)
        diagramAnchorStore = DiagramAnchorStore(this)
        tutorController = TutorController(this, lessonRepository, preferences)
        _themeMode.value = preferences.themeMode
        _bridgeEnabled.value = preferences.bridgeEnabled
        _diagramsFolderUri.value = preferences.diagramsFolderUri
        _diagramsFolderLabel.value = preferences.diagramsFolderLabel
        _bridgeStatus.value = BridgeStatus(port = preferences.port)
    }

    fun updateBridgeStatus(transform: (BridgeStatus) -> BridgeStatus) {
        _bridgeStatus.update(transform)
    }

    fun setBridgeEnabledFlag(enabled: Boolean) {
        preferences.bridgeEnabled = enabled
        _bridgeEnabled.value = enabled
    }

    fun setDiagramsFolder(uriString: String?, label: String) {
        preferences.diagramsFolderUri = uriString
        preferences.diagramsFolderLabel = label
        _diagramsFolderUri.value = uriString
        _diagramsFolderLabel.value = label
    }

    fun setThemeMode(mode: ThemeMode) {
        preferences.themeMode = mode
        _themeMode.value = mode
    }

    fun cycleThemeMode(): ThemeMode {
        val next = when (_themeMode.value) {
            ThemeMode.WARM_PAPER -> ThemeMode.MATTE_SLATE
            ThemeMode.MATTE_SLATE -> ThemeMode.WARM_PAPER
        }
        setThemeMode(next)
        return next
    }
}
