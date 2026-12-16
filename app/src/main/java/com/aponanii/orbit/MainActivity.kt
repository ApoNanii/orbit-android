package com.aponanii.orbit

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.aponanii.orbit.engine.CommandQueue
import com.aponanii.orbit.engine.ControlMode
import com.aponanii.orbit.engine.CoreEngine
import com.aponanii.orbit.engine.EngineHudSnapshot
import com.aponanii.orbit.engine.GameState
import com.aponanii.orbit.platform.HapticManager
import com.aponanii.orbit.platform.TouchInputController
import com.aponanii.orbit.render.OrbitGLSurfaceView
import com.aponanii.orbit.ui.theme.OrbitColors
import com.aponanii.orbit.ui.theme.OrbitTheme

class MainActivity : ComponentActivity() {

    private lateinit var haptics: HapticManager
    private lateinit var engine: CoreEngine
    private lateinit var touchController: TouchInputController
    private var glView: OrbitGLSurfaceView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureImmersiveWindow()

        haptics = HapticManager(this)
        engine = CoreEngine(haptics = haptics)
        touchController = TouchInputController(
            density = resources.displayMetrics.density,
            commandQueue = engine.commands
        )

        val surfaceView = OrbitGLSurfaceView(
            context = this,
            engine = engine,
            touchController = touchController
        )
        glView = surfaceView

        setContent {
            OrbitTheme {
                Phase2EngineHost(
                    glSurfaceView = surfaceView,
                    engine = engine,
                    touchController = touchController,
                    haptics = haptics
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyImmersiveSystemBars()
        engine.resetClock()
        glView?.onResume()
    }

    override fun onPause() {
        // Pause automatique garantie (appel téléphonique, verrouillage, changement d'app)
        engine.onAppBackgrounded()
        touchController.resetPointers()
        glView?.onPause()
        super.onPause()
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
private fun Phase2EngineHost(
    glSurfaceView: OrbitGLSurfaceView,
    engine: CoreEngine,
    touchController: TouchInputController,
    haptics: HapticManager
) {
    val hud by engine.hudState.collectAsState()
    var controlMode by remember { mutableStateOf(touchController.controlMode) }
    var hapticsEnabled by remember { mutableStateOf(haptics.enabled) }

    touchController.acceptGameplayInput = hud.state == GameState.PLAYING

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { glSurfaceView },
            modifier = Modifier.fillMaxSize()
        )

        // HUD minimaliste de contrôle moteur (Phase 2)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Barre supérieure
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HudChip(text = "ORBITE ${hud.orbit + 1}/3", accent = OrbitColors.Cyan)
                    HudChip(text = "${hud.fps} FPS", accent = OrbitColors.Mint)
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(OrbitColors.GlassSurface)
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                        .clickable {
                            engine.commands.enqueue(
                                if (hud.state == GameState.PAUSED) CommandQueue.CMD_RESUME
                                else CommandQueue.CMD_PAUSE
                            )
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = if (hud.state == GameState.PAUSED) "▶" else "⏸",
                        color = OrbitColors.TextPrimary,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp
                    )
                }
            }

            // Dock inférieur multi-touch : bouton dédié ⚡ SURCHARGE + options rapides
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OverdriveDockButton(
                    hud = hud,
                    onTrigger = { engine.commands.enqueue(CommandQueue.CMD_TRIGGER_OVERDRIVE) }
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuickTogglePill(
                        label = controlMode.labelFr,
                        onClick = {
                            val modes = ControlMode.entries
                            val next = modes[(modes.indexOf(controlMode) + 1) % modes.size]
                            controlMode = next
                            touchController.controlMode = next
                        }
                    )
                    QuickTogglePill(
                        label = if (hapticsEnabled) "Vibrations : ON" else "Vibrations : OFF",
                        onClick = {
                            hapticsEnabled = !hapticsEnabled
                            haptics.enabled = hapticsEnabled
                        }
                    )
                }
            }
        }

        // Overlay Pause (déclenché par bouton ou automatiquement en arrière-plan)
        if (hud.state == GameState.PAUSED) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xAA040816)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(OrbitColors.GlassSurface)
                        .border(1.dp, OrbitColors.Cyan.copy(alpha = 0.4f), RoundedCornerShape(24.dp))
                        .padding(horizontal = 28.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "PAUSE",
                        color = OrbitColors.Cyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 2.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Partie en attente",
                        color = OrbitColors.TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Mode tactile : ${controlMode.labelFr}",
                        color = OrbitColors.TextMuted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = { engine.commands.enqueue(CommandQueue.CMD_RESUME) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OrbitColors.Cyan,
                            contentColor = OrbitColors.SpaceBg
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(0.75f)
                    ) {
                        Text("REPRENDRE ▶", fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}

@Composable
private fun HudChip(text: String, accent: Color) {
    Text(
        text = text,
        color = accent,
        fontSize = 12.sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(OrbitColors.GlassSurface)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    )
}

@Composable
private fun QuickTogglePill(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        color = OrbitColors.TextMuted,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(OrbitColors.GlassSurface)
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

@Composable
private fun OverdriveDockButton(
    hud: EngineHudSnapshot,
    onTrigger: () -> Unit
) {
    val ready = !hud.overdriveActive && hud.overdrivePct >= 100
    val borderCol = when {
        hud.overdriveActive -> OrbitColors.Gold
        ready -> OrbitColors.Cyan
        else -> Color.White.copy(alpha = 0.16f)
    }

    Column(
        modifier = Modifier
            .width(236.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(OrbitColors.GlassSurface)
            .border(1.5.dp, borderCol, RoundedCornerShape(18.dp))
            .clickable(enabled = ready, onClick = onTrigger)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "⚡ SURCHARGE",
                color = if (hud.overdriveActive) OrbitColors.Gold else OrbitColors.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                text = if (hud.overdriveActive) "ACTIF !" else "${hud.overdrivePct}%",
                color = if (ready || hud.overdriveActive) OrbitColors.Gold else OrbitColors.Cyan,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = 0.12f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(hud.overdrivePct / 100f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (hud.overdriveActive) OrbitColors.Gold else OrbitColors.Cyan)
            )
        }
    }
}
