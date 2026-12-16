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
import com.aponanii.orbit.engine.PlayMode
import com.aponanii.orbit.engine.RunEndSummary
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
                Phase3GameplayHost(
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
private fun Phase3GameplayHost(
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

        // HUD en jeu
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Zone haute : Niveau, Gimmick, Score, Progression, Pouvoirs actifs + Pause
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        HudChip(
                            text = hud.lvlLabel,
                            accent = if (hud.isBossBar) OrbitColors.Pink else OrbitColors.Cyan
                        )
                        HudChip(text = hud.gimmickLabel, accent = OrbitColors.TextMuted)
                        if (hud.combo > 1) {
                            HudChip(text = "x${hud.combo}", accent = OrbitColors.Gold)
                        }
                    }

                    // Score + barre de progression
                    Column(
                        modifier = Modifier
                            .fillMaxWidth(0.76f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(OrbitColors.GlassSurface)
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${hud.score}",
                                color = OrbitColors.TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = hud.subMeta,
                                color = OrbitColors.Gold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.White.copy(alpha = 0.12f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(hud.progressPct / 100f)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (hud.isBossBar) OrbitColors.Pink else OrbitColors.Cyan)
                            )
                        }
                    }

                    // Pouvoirs actifs
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (hud.shieldSec > 0) HudChip("🛡 ${hud.shieldSec}s", OrbitColors.Mint)
                        if (hud.magnetSec > 0) HudChip("🧲 ${hud.magnetSec}s", OrbitColors.Violet)
                        if (hud.slowSec > 0) HudChip("⏳ ${hud.slowSec}s", Color(0xFF66B3FF))
                    }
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                        label = if (hapticsEnabled) "Vibr. ON" else "Vibr. OFF",
                        onClick = {
                            hapticsEnabled = !hapticsEnabled
                            haptics.enabled = hapticsEnabled
                        }
                    )
                    QuickTogglePill(
                        label = "∞ Infini",
                        onClick = { engine.commands.enqueue(CommandQueue.CMD_START_ENDLESS) }
                    )
                    QuickTogglePill(
                        label = "📅 Défi",
                        onClick = { engine.commands.enqueue(CommandQueue.CMD_START_DAILY) }
                    )
                }
            }
        }

        // Bannière centrale (Niveau / Boss / Événement)
        if (hud.bannerText.isNotEmpty() && hud.state == GameState.PLAYING) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(OrbitColors.GlassSurface)
                    .border(
                        1.5.dp,
                        if (hud.bannerIsBoss) OrbitColors.Pink else OrbitColors.Cyan,
                        RoundedCornerShape(16.dp)
                    )
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text(
                    text = hud.bannerText,
                    color = if (hud.bannerIsBoss) OrbitColors.Pink else OrbitColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Modale Pause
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
                    Text("PAUSE", color = OrbitColors.Cyan, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("En attente", color = OrbitColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Black)
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { engine.commands.enqueue(CommandQueue.CMD_RESUME) },
                        colors = ButtonDefaults.buttonColors(containerColor = OrbitColors.Cyan, contentColor = OrbitColors.SpaceBg),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(0.8f)
                    ) {
                        Text("REPRENDRE ▶", fontWeight = FontWeight.Black)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { engine.commands.enqueue(CommandQueue.CMD_RESTART) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0x22FFFFFF), contentColor = OrbitColors.TextPrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(0.8f)
                    ) {
                        Text("Recommencer", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Modale Fin de niveau (Victoire 3★ / Défaite)
        val endSummary = hud.endSummary
        if ((hud.state == GameState.VICTORY || hud.state == GameState.GAMEOVER) && endSummary != null) {
            EndScreenOverlay(
                summary = endSummary,
                onNextLevel = {
                    engine.commands.enqueue(CommandQueue.CMD_START_CAMPAIGN, (endSummary.levelNum + 1).coerceAtMost(100))
                },
                onReplay = { engine.commands.enqueue(CommandQueue.CMD_RESTART) }
            )
        }
    }
}

@Composable
private fun EndScreenOverlay(
    summary: RunEndSummary,
    onNextLevel: () -> Unit,
    onReplay: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBA040816)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .padding(24.dp)
                .fillMaxWidth(0.9f)
                .clip(RoundedCornerShape(24.dp))
                .background(OrbitColors.GlassSurface)
                .border(
                    1.5.dp,
                    if (summary.victory) OrbitColors.Gold else OrbitColors.Pink,
                    RoundedCornerShape(24.dp)
                )
                .padding(horizontal = 24.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val kicker = when (summary.playMode) {
                PlayMode.DAILY -> "📅 DÉFI DU JOUR • ${summary.chapterName}"
                PlayMode.ENDLESS -> "MODE INFINI"
                PlayMode.CAMPAIGN -> "NIVEAU ${summary.levelNum}/100 • ${summary.chapterName}"
            }
            Text(kicker, color = OrbitColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (summary.victory) {
                    if (summary.levelNum == 100) "Campagne terminée ! 👑" else "Niveau réussi !"
                } else "Impact !",
                color = OrbitColors.TextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Black
            )

            if (summary.playMode == PlayMode.CAMPAIGN) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (s in 1..3) {
                        val lit = summary.victory && s <= summary.starsEarned
                        Text("★", fontSize = 30.sp, color = if (lit) OrbitColors.Gold else Color.White.copy(alpha = 0.2f))
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HudChip("+${summary.gemsEarned} 💎", OrbitColors.Cyan)
                if (summary.victory && summary.streak >= 2) HudChip("🔥 Série ×${summary.streak}", OrbitColors.Gold)
                if (summary.isNewRecord) HudChip("★ Record !", OrbitColors.Mint)
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatCell("Score", "${summary.score}")
                StatCell("Combo", "x${summary.maxCombo}")
                StatCell("Frôlements", "${summary.nearMisses}")
            }

            Spacer(modifier = Modifier.height(18.dp))
            if (summary.victory && summary.hasNext) {
                Button(
                    onClick = onNextLevel,
                    colors = ButtonDefaults.buttonColors(containerColor = OrbitColors.Cyan, contentColor = OrbitColors.SpaceBg),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("NIVEAU SUIVANT →", fontWeight = FontWeight.Black)
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            Button(
                onClick = onReplay,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (summary.victory && summary.hasNext) Color(0x22FFFFFF) else OrbitColors.Cyan,
                    contentColor = if (summary.victory && summary.hasNext) OrbitColors.TextPrimary else OrbitColors.SpaceBg
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (summary.victory) "REJOUER ↻" else "RÉESSAYER ↻", fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
private fun StatCell(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = OrbitColors.TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Text(value, color = OrbitColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun HudChip(text: String, accent: Color) {
    Text(
        text = text,
        color = accent,
        fontSize = 11.sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(OrbitColors.GlassSurface)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp)
    )
}

@Composable
private fun QuickTogglePill(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        color = OrbitColors.TextMuted,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(OrbitColors.GlassSurface)
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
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
