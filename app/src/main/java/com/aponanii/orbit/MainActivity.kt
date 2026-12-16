package com.aponanii.orbit

import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.aponanii.orbit.audio.SynthAudioEngine
import com.aponanii.orbit.engine.CommandQueue
import com.aponanii.orbit.engine.ControlMode
import com.aponanii.orbit.engine.CoreEngine
import com.aponanii.orbit.engine.DailyChallenge
import com.aponanii.orbit.engine.GameState
import com.aponanii.orbit.engine.QualityPreset
import com.aponanii.orbit.engine.RenderMode
import com.aponanii.orbit.engine.SwipeSensitivity
import com.aponanii.orbit.engine.ToastNotification
import com.aponanii.orbit.platform.AndroidProfileStore
import com.aponanii.orbit.platform.DeviceDisplayProfile
import com.aponanii.orbit.platform.HapticManager
import com.aponanii.orbit.platform.TouchInputController
import com.aponanii.orbit.render.FloatingTextView
import com.aponanii.orbit.render.OrbitGLSurfaceView
import com.aponanii.orbit.ui.EndScreenModalOverlay
import com.aponanii.orbit.ui.HubScreen
import com.aponanii.orbit.ui.HubTab
import com.aponanii.orbit.ui.InGameHudOverlay
import com.aponanii.orbit.ui.PauseModalOverlay
import com.aponanii.orbit.ui.SettingsModalOverlay
import com.aponanii.orbit.ui.ToastBannerOverlay
import com.aponanii.orbit.ui.theme.OrbitTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private lateinit var profileStore: AndroidProfileStore
    private lateinit var haptics: HapticManager
    private lateinit var audioEngine: SynthAudioEngine
    private lateinit var engine: CoreEngine
    private lateinit var touchController: TouchInputController
    private var glView: OrbitGLSurfaceView? = null
    private var floatView: FloatingTextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DeviceDisplayProfile.applyOptimalOrientation(this)
        configureImmersiveWindow()

        profileStore = AndroidProfileStore(this)
        val loadedProfile = profileStore.load()

        haptics = HapticManager(this).apply {
            enabled = loadedProfile.hapticsEnabled
        }
        audioEngine = SynthAudioEngine(
            initialMuted = loadedProfile.muted,
            initialMusicVol = loadedProfile.musicVol,
            initialSfxVol = loadedProfile.sfxVol
        ).apply {
            startEngine()
        }

        engine = CoreEngine(
            profile = loadedProfile,
            profileStore = profileStore,
            audio = audioEngine,
            haptics = haptics,
            initialState = GameState.MENU
        )

        touchController = TouchInputController(
            density = resources.displayMetrics.density,
            commandQueue = engine.commands
        ).apply {
            controlMode = loadedProfile.controlMode
            swipeSensitivity = loadedProfile.swipeSensitivity
        }

        val surfaceView = OrbitGLSurfaceView(
            context = this,
            engine = engine,
            touchController = touchController
        )
        val floatingTextOverlay = FloatingTextView(
            context = this,
            buffer = surfaceView.orbitRenderer.floatingTexts
        )
        glView = surfaceView
        floatView = floatingTextOverlay

        setContent {
            OrbitTheme {
                OrbitRootScreen(
                    glSurfaceView = surfaceView,
                    floatingTextView = floatingTextOverlay,
                    engine = engine,
                    audioEngine = audioEngine,
                    touchController = touchController,
                    haptics = haptics
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyImmersiveSystemBars()
        engine.reducedMotion = isSystemReducedMotion()
        engine.resetClock()
        glView?.onResume()
        floatView?.startOverlayLoop()
        audioEngine.resumeEngine()
    }

    private fun isSystemReducedMotion(): Boolean {
        return try {
            android.provider.Settings.Global.getFloat(
                contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Throwable) {
            false
        }
    }

    override fun onPause() {
        engine.onAppBackgrounded()
        engine.saveProfileNow()
        touchController.resetPointers()
        floatView?.stopOverlayLoop()
        glView?.onPause()
        audioEngine.pauseEngine()
        super.onPause()
    }

    override fun onDestroy() {
        engine.saveProfileNow()
        audioEngine.release()
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        DeviceDisplayProfile.applyOptimalOrientation(this)
        applyImmersiveSystemBars()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyImmersiveSystemBars()
        } else {
            engine.onAppBackgrounded()
        }
    }

    private fun configureImmersiveWindow() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        applyImmersiveSystemBars()
    }

    private fun applyImmersiveSystemBars() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

@Composable
private fun OrbitRootScreen(
    glSurfaceView: OrbitGLSurfaceView,
    floatingTextView: FloatingTextView,
    engine: CoreEngine,
    audioEngine: SynthAudioEngine,
    touchController: TouchInputController,
    haptics: HapticManager
) {
    val profile = engine.profile
    val hud by engine.hudState.collectAsState()
    val config = LocalConfiguration.current
    val isLandscapeTablet = config.screenWidthDp > config.screenHeightDp && config.screenWidthDp >= 600

    var profileRev by remember { mutableIntStateOf(0) }
    var activeTab by remember { mutableStateOf(HubTab.PLAY) }
    var viewChapterIdx by remember { mutableIntStateOf((profile.selectedLevel - 1) / 10) }
    var showSettings by remember { mutableStateOf(false) }
    var visibleToast by remember { mutableStateOf<ToastNotification?>(null) }

    // Synchronise le chapitre affiché lors du retour au Hub après progression
    LaunchedEffect(hud.state, profile.selectedLevel) {
        if (hud.state == GameState.MENU) {
            viewChapterIdx = ((profile.selectedLevel - 1) / 10).coerceIn(0, 9)
            profileRev++
        }
    }

    // Affichage temporaire (3 s) des toasts (succès, achats, cadeau quotidien)
    LaunchedEffect(hud.latestToast?.id) {
        val toast = hud.latestToast
        if (toast != null) {
            visibleToast = toast
            delay(3000L)
            if (visibleToast?.id == toast.id) {
                visibleToast = null
            }
        }
    }

    // Contrôle du bouton Retour Android (système / geste)
    BackHandler(enabled = showSettings || hud.state != GameState.MENU || activeTab != HubTab.PLAY) {
        when {
            showSettings -> showSettings = false
            hud.state == GameState.PLAYING -> engine.commands.enqueue(CommandQueue.CMD_PAUSE)
            hud.state == GameState.PAUSED -> engine.commands.enqueue(CommandQueue.CMD_RESUME)
            hud.state == GameState.VICTORY || hud.state == GameState.GAMEOVER ->
                engine.commands.enqueue(CommandQueue.CMD_GO_MENU)
            activeTab != HubTab.PLAY -> activeTab = HubTab.PLAY
        }
    }

    touchController.acceptGameplayInput = hud.state == GameState.PLAYING && !showSettings

    fun bumpProfile() {
        engine.saveProfileNow()
        profileRev++
    }

    fun toggleRenderMode() {
        profile.renderMode = if (profile.renderMode == RenderMode.MODE_3D) RenderMode.MODE_2D else RenderMode.MODE_3D
        audioEngine.playSwitch(1)
        bumpProfile()
    }

    fun cycleQuality() {
        val list = QualityPreset.entries
        profile.quality = list[(list.indexOf(profile.quality) + 1) % list.size]
        audioEngine.playSwitch(1)
        bumpProfile()
    }

    fun toggleMute() {
        profile.muted = !profile.muted
        audioEngine.setMuted(profile.muted)
        if (!profile.muted && hud.state == GameState.PLAYING) {
            audioEngine.startMusic()
        }
        bumpProfile()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Scène OpenGL ES 3.0 (3D ou 2D) toujours active en fond
        AndroidView(
            factory = { glSurfaceView },
            modifier = Modifier.fillMaxSize()
        )
        // Couche textes flottants projetés
        AndroidView(
            factory = { floatingTextView },
            modifier = Modifier.fillMaxSize()
        )

        // ===== HUB PRINCIPAL =====
        if (hud.state == GameState.MENU) {
            HubScreen(
                profile = profile,
                profileRev = profileRev,
                isLandscapeTablet = isLandscapeTablet,
                activeTab = activeTab,
                viewChapterIdx = viewChapterIdx,
                onTabChange = {
                    activeTab = it
                    audioEngine.playSwitch(1)
                },
                onShiftChapter = { delta ->
                    viewChapterIdx = (viewChapterIdx + delta).coerceIn(0, 9)
                    audioEngine.playSwitch(delta)
                },
                onSelectLevel = { num ->
                    engine.commands.enqueue(CommandQueue.CMD_SELECT_LEVEL, num)
                    profile.selectedLevel = num
                    audioEngine.playSwitch(1)
                    bumpProfile()
                },
                onPlaySelected = {
                    engine.commands.enqueue(CommandQueue.CMD_START_CAMPAIGN, profile.selectedLevel)
                },
                onPlayDaily = {
                    engine.commands.enqueue(CommandQueue.CMD_START_DAILY)
                },
                onPlayEndless = {
                    engine.commands.enqueue(CommandQueue.CMD_START_ENDLESS)
                },
                onClaimDailyGift = {
                    if (profile.tryClaimDailyGift(DailyChallenge.getTodayDateKey())) {
                        audioEngine.playLevelUp()
                        haptics.onStarCollect()
                        engine.showToast("🎁", "Cadeau quotidien !", "+50 💎 ajoutés à votre solde")
                        bumpProfile()
                    }
                },
                onToggleRenderMode = ::toggleRenderMode,
                onOpenSettings = { showSettings = true },
                onToggleMute = ::toggleMute,
                onBuyUpgrade = { upg ->
                    if (profile.tryBuyUpgrade(upg)) {
                        val lvl = profile.getUpgradeLevel(upg.id)
                        audioEngine.playLevelUp()
                        haptics.onStarCollect()
                        engine.showToast(upg.ico, "${upg.name} Niv.$lvl", "Amélioration permanente activée !")
                        bumpProfile()
                    }
                },
                onSkinAction = { skin ->
                    val wasOwned = profile.ownedSkins.contains(skin.id)
                    if (profile.tryEquipOrBuySkin(skin)) {
                        if (wasOwned) {
                            audioEngine.playSwitch(1)
                        } else {
                            audioEngine.playLevelUp()
                            haptics.onStarCollect()
                            engine.showToast("🚀", skin.name, "Nouveau vaisseau équipé !")
                        }
                        bumpProfile()
                    }
                },
                onThemeAction = { theme ->
                    val wasOwned = profile.ownedThemes.contains(theme.id)
                    if (profile.tryEquipOrBuyTheme(theme)) {
                        if (wasOwned) {
                            audioEngine.playSwitch(1)
                        } else {
                            audioEngine.playLevelUp()
                            haptics.onStarCollect()
                            engine.showToast("🎨", theme.name, "Ambiance 3D équipée !")
                        }
                        bumpProfile()
                    }
                },
                onClaimAchievement = { ach ->
                    if (profile.tryClaimAchievement(ach)) {
                        audioEngine.playLevelUp()
                        haptics.onStarCollect()
                        engine.showToast("💎", "+${ach.reward} Éclats reçus !", ach.title)
                        bumpProfile()
                    }
                }
            )
        }

        // ===== HUD EN JEU =====
        if (hud.state == GameState.PLAYING || hud.state == GameState.PAUSED) {
            InGameHudOverlay(
                hud = hud,
                muted = profile.muted,
                highContrast = profile.highContrast,
                isLandscapeTablet = isLandscapeTablet,
                controlMode = profile.controlMode,
                onToggleMute = ::toggleMute,
                onPause = { engine.commands.enqueue(CommandQueue.CMD_PAUSE) },
                onTriggerOverdrive = { engine.commands.enqueue(CommandQueue.CMD_TRIGGER_OVERDRIVE) },
                onSkipTutorial = { engine.commands.enqueue(CommandQueue.CMD_FINISH_TUTORIAL) }
            )
        }

        // ===== MODALE PAUSE =====
        if (hud.state == GameState.PAUSED) {
            PauseModalOverlay(
                renderMode = profile.renderMode,
                quality = profile.quality,
                highContrast = profile.highContrast,
                onToggleRenderMode = ::toggleRenderMode,
                onCycleQuality = ::cycleQuality,
                onResume = { engine.commands.enqueue(CommandQueue.CMD_RESUME) },
                onRestart = { engine.commands.enqueue(CommandQueue.CMD_RESTART) },
                onBackToHub = { engine.commands.enqueue(CommandQueue.CMD_GO_MENU) }
            )
        }

        // ===== MODALE FIN DE NIVEAU (VICTOIRE 3★ / DÉFAITE) =====
        val summary = hud.endSummary
        if ((hud.state == GameState.VICTORY || hud.state == GameState.GAMEOVER) && summary != null) {
            EndScreenModalOverlay(
                summary = summary,
                highContrast = profile.highContrast,
                onNextLevel = {
                    val next = (summary.levelNum + 1).coerceAtMost(100)
                    engine.commands.enqueue(CommandQueue.CMD_START_CAMPAIGN, next)
                },
                onReplay = { engine.commands.enqueue(CommandQueue.CMD_RESTART) },
                onBackToHub = { engine.commands.enqueue(CommandQueue.CMD_GO_MENU) }
            )
        }

        // ===== MODALE PARAMÈTRES =====
        if (showSettings) {
            SettingsModalOverlay(
                profile = profile,
                profileRev = profileRev,
                onMusicVolChange = { vol ->
                    profile.musicVol = vol
                    audioEngine.setVolumes(profile.musicVol, profile.sfxVol)
                    bumpProfile()
                },
                onSfxVolChange = { vol ->
                    profile.sfxVol = vol
                    audioEngine.setVolumes(profile.musicVol, profile.sfxVol)
                    bumpProfile()
                },
                onToggleRenderMode = ::toggleRenderMode,
                onCycleQuality = ::cycleQuality,
                onCycleControlMode = {
                    val list = ControlMode.entries
                    val next = list[(list.indexOf(profile.controlMode) + 1) % list.size]
                    profile.controlMode = next
                    touchController.controlMode = next
                    audioEngine.playSwitch(1)
                    bumpProfile()
                },
                onCycleSwipeSensitivity = {
                    val list = SwipeSensitivity.entries
                    val next = list[(list.indexOf(profile.swipeSensitivity) + 1) % list.size]
                    profile.swipeSensitivity = next
                    touchController.swipeSensitivity = next
                    audioEngine.playSwitch(1)
                    bumpProfile()
                },
                onToggleHaptics = {
                    profile.hapticsEnabled = !profile.hapticsEnabled
                    haptics.enabled = profile.hapticsEnabled
                    if (profile.hapticsEnabled) haptics.onOrbitShift()
                    audioEngine.playSwitch(1)
                    bumpProfile()
                },
                onToggleHighContrast = {
                    profile.highContrast = !profile.highContrast
                    audioEngine.playSwitch(1)
                    bumpProfile()
                },
                onReplayTutorial = {
                    showSettings = false
                    engine.commands.enqueue(CommandQueue.CMD_REPLAY_TUTORIAL)
                },
                onClose = { showSettings = false }
            )
        }

        // ===== TOAST ANIMÉ (SUCCÈS / ACHATS / CADEAU) =====
        visibleToast?.let { toast ->
            ToastBannerOverlay(toast = toast, highContrast = profile.highContrast)
        }
    }
}
