package com.aponanii.orbit.ui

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aponanii.orbit.engine.ControlMode
import com.aponanii.orbit.engine.EngineHudSnapshot
import com.aponanii.orbit.engine.PlayMode
import com.aponanii.orbit.engine.QualityPreset
import com.aponanii.orbit.engine.RenderMode
import com.aponanii.orbit.engine.RunEndSummary
import com.aponanii.orbit.engine.ToastNotification
import com.aponanii.orbit.ui.theme.OrbitColors

@Composable
fun InGameHudOverlay(
    hud: EngineHudSnapshot,
    muted: Boolean,
    highContrast: Boolean,
    isLandscapeTablet: Boolean,
    controlMode: ControlMode,
    onToggleMute: () -> Unit,
    onPause: () -> Unit,
    onTriggerOverdrive: () -> Unit,
    onSkipTutorial: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = if (isLandscapeTablet) 18.dp else 12.dp, vertical = 10.dp)
    ) {
        // Zone haute : Niveau/Boss, Gimmick, Score, Progression, Pouvoirs + Mute/Pause
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    OrbitPillChip(
                        text = hud.lvlLabel,
                        accent = if (hud.isBossBar) OrbitColors.Pink else OrbitColors.Cyan,
                        highContrast = highContrast
                    )
                    OrbitPillChip(
                        text = hud.gimmickLabel,
                        accent = OrbitUiStyle.mutedText(highContrast),
                        highContrast = highContrast
                    )
                    if (hud.combo > 1) {
                        OrbitPillChip("x${hud.combo}", OrbitColors.Gold, highContrast)
                    }
                }

                Column(
                    modifier = Modifier
                        .widthIn(min = 190.dp, max = if (isLandscapeTablet) 280.dp else 260.dp)
                        .fillMaxWidth(if (isLandscapeTablet) 0.36f else 0.76f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(OrbitUiStyle.glassBg(highContrast))
                        .border(1.dp, OrbitUiStyle.border(highContrast), RoundedCornerShape(14.dp))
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
                            color = if (hud.isBossBar) OrbitColors.Pink else OrbitColors.Gold,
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

                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (hud.shieldSec > 0) {
                        OrbitPillChip(
                            text = "🛡 Bouclier ${hud.shieldSec}s",
                            accent = if (hud.shieldWarn) OrbitColors.Pink else OrbitColors.Mint,
                            highContrast = highContrast
                        )
                    }
                    if (hud.magnetSec > 0) {
                        OrbitPillChip("🧲 Aimant ${hud.magnetSec}s", OrbitColors.Violet, highContrast)
                    }
                    if (hud.slowSec > 0) {
                        OrbitPillChip(
                            text = "⏳ Chrono ${hud.slowSec}s",
                            accent = if (hud.slowWarn) OrbitColors.Gold else Color(0xFF66B3FF),
                            highContrast = highContrast
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OrbitGlassIconButton(
                    label = if (muted) "🔇" else "🔊",
                    highContrast = highContrast,
                    onClick = onToggleMute
                )
                OrbitGlassIconButton(
                    label = "⏸",
                    highContrast = highContrast,
                    onClick = onPause
                )
            }
        }

        // Bannière centrale (Niveau / Boss / Événement)
        if (hud.bannerText.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(OrbitUiStyle.glassBg(highContrast))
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

        // Zone basse adaptative :
        // - Tablette Paysage : Tutoriel en bas à gauche, ⚡ SURCHARGE en bas à droite (arène centrale 100 % dégagée)
        // - Smartphone Portrait : empilés et centrés en bas
        if (isLandscapeTablet) {
            if (hud.tutorialStep in 1..3) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .widthIn(max = 370.dp)
                        .padding(bottom = 6.dp)
                ) {
                    TutorialBar(
                        step = hud.tutorialStep,
                        controlMode = controlMode,
                        highContrast = highContrast,
                        onSkip = onSkipTutorial
                    )
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 6.dp)
            ) {
                OverdriveDock(
                    hud = hud,
                    highContrast = highContrast,
                    onTrigger = onTriggerOverdrive
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (hud.tutorialStep in 1..3) {
                    TutorialBar(
                        step = hud.tutorialStep,
                        controlMode = controlMode,
                        highContrast = highContrast,
                        onSkip = onSkipTutorial
                    )
                }
                OverdriveDock(
                    hud = hud,
                    highContrast = highContrast,
                    onTrigger = onTriggerOverdrive
                )
            }
        }
    }
}

@Composable
private fun TutorialBar(
    step: Int,
    controlMode: ControlMode,
    highContrast: Boolean,
    onSkip: () -> Unit
) {
    val (title, desc) = when (step) {
        1 -> "Étape 1/3 • Changer d’orbite" to when (controlMode) {
            ControlMode.SWIPE_ONLY -> "Glissez vers le haut ou le bas (Swipe ↑↓)"
            ControlMode.TAP_ZONES -> "Touchez le haut ou le bas de l’écran"
            ControlMode.HYBRID -> "Swipe ↑↓ ou touchez haut / bas de l’écran"
        }
        2 -> "Étape 2/3 • Étoiles & Frôlements" to "Collectez une étoile ★ ou frôlez un météore pour charger ⚡"
        else -> "Étape 3/3 • Surcharge ⚡" to "Une fois à 100%, touchez le bouton ⚡ SURCHARGE !"
    }

    Row(
        modifier = Modifier
            .widthIn(max = 380.dp)
            .fillMaxWidth(0.94f)
            .clip(RoundedCornerShape(16.dp))
            .background(OrbitUiStyle.glassBg(highContrast))
            .border(1.5.dp, OrbitColors.Cyan, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = OrbitColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.Black)
            Text(desc, color = OrbitColors.TextPrimary, fontSize = 11.sp)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.12f))
                .clickable(onClick = onSkip)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(
                text = if (step == 3) "Compris !" else "Passer",
                color = OrbitColors.TextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun OverdriveDock(
    hud: EngineHudSnapshot,
    highContrast: Boolean,
    onTrigger: () -> Unit
) {
    val ready = !hud.overdriveActive && hud.overdrivePct >= 100
    val borderCol = when {
        hud.overdriveActive -> OrbitColors.Gold
        ready -> OrbitColors.Cyan
        else -> OrbitUiStyle.border(highContrast)
    }

    Column(
        modifier = Modifier
            .width(244.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(OrbitUiStyle.glassBg(highContrast))
            .border(if (ready || hud.overdriveActive) 2.dp else 1.dp, borderCol, RoundedCornerShape(18.dp))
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
        Spacer(modifier = Modifier.height(5.dp))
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
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = when {
                hud.overdriveActive -> "Phase invulnérable"
                ready -> "PRÊT ! Touchez pour déclencher"
                else -> "Étoiles & Frôlements"
            },
            color = if (ready) OrbitColors.Gold else OrbitUiStyle.mutedText(highContrast),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun PauseModalOverlay(
    renderMode: RenderMode,
    quality: QualityPreset,
    highContrast: Boolean,
    onToggleRenderMode: () -> Unit,
    onCycleQuality: () -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onBackToHub: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBA040816))
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .padding(20.dp)
                .widthIn(max = 440.dp)
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(24.dp))
                .background(OrbitUiStyle.sheetBrush(highContrast))
                .border(1.2.dp, OrbitColors.Cyan.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("PAUSE", color = OrbitColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text("En attente", color = OrbitColors.TextPrimary, fontSize = 23.sp, fontWeight = FontWeight.Black)
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OptionChipButton("Rendu : ${renderMode.labelFr}", highContrast, Modifier.weight(1f), onToggleRenderMode)
                OptionChipButton("Qualité : ${quality.labelFr}", highContrast, Modifier.weight(1f), onCycleQuality)
            }

            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onResume,
                colors = ButtonDefaults.buttonColors(containerColor = OrbitColors.Cyan, contentColor = OrbitColors.SpaceBg),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("REPRENDRE ▶", fontWeight = FontWeight.Black)
            }
            Spacer(modifier = Modifier.height(8.dp))
            GhostModalButton("Recommencer le niveau", highContrast, onRestart)
            Spacer(modifier = Modifier.height(6.dp))
            GhostModalButton("Retour à la carte", highContrast, onBackToHub)
        }
    }
}

@Composable
fun EndScreenModalOverlay(
    summary: RunEndSummary,
    highContrast: Boolean,
    onNextLevel: () -> Unit,
    onReplay: () -> Unit,
    onBackToHub: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC4040816))
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .padding(20.dp)
                .widthIn(max = 460.dp)
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(24.dp))
                .background(OrbitUiStyle.sheetBrush(highContrast))
                .border(
                    1.5.dp,
                    if (summary.victory) OrbitColors.Gold else OrbitColors.Pink,
                    RoundedCornerShape(24.dp)
                )
                .verticalScroll(rememberScrollState())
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
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (s in 1..3) {
                        val lit = summary.victory && s <= summary.starsEarned
                        Text("★", fontSize = 32.sp, color = if (lit) OrbitColors.Gold else Color.White.copy(alpha = 0.18f))
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OrbitPillChip("+${summary.gemsEarned} 💎", OrbitColors.Cyan, highContrast)
                if (summary.victory && summary.streak >= 2) {
                    OrbitPillChip("🔥 Série ×${summary.streak}", OrbitColors.Gold, highContrast)
                }
                if (summary.isNewRecord) {
                    OrbitPillChip("★ Record !", OrbitColors.Mint, highContrast)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .border(1.dp, OrbitUiStyle.border(highContrast), RoundedCornerShape(14.dp))
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                EndStatCell("Score", "${summary.score}", highContrast)
                EndStatCell("Temps", formatTimeMmSs(summary.elapsedSec), highContrast)
                EndStatCell("Combo", "x${summary.maxCombo}", highContrast)
                EndStatCell("Frôl.", "${summary.nearMisses}", highContrast)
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

            if (summary.victory && summary.hasNext) {
                GhostModalButton("Rejouer ce niveau ↻", highContrast, onReplay)
            } else {
                Button(
                    onClick = onReplay,
                    colors = ButtonDefaults.buttonColors(containerColor = OrbitColors.Cyan, contentColor = OrbitColors.SpaceBg),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (summary.victory) "REJOUER ↻" else "RÉESSAYER ↻", fontWeight = FontWeight.Black)
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            GhostModalButton("Carte des 100 niveaux", highContrast, onBackToHub)
        }
    }
}

@Composable
fun ToastBannerOverlay(toast: ToastNotification, highContrast: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(top = 66.dp, start = 16.dp, end = 16.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(OrbitUiStyle.glassBg(highContrast))
                .border(1.5.dp, OrbitColors.Gold, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(toast.icon, fontSize = 22.sp)
            Column {
                Text(toast.title, color = OrbitColors.Gold, fontSize = 13.sp, fontWeight = FontWeight.Black)
                if (toast.subtitle.isNotEmpty()) {
                    Text(toast.subtitle, color = OrbitColors.TextPrimary, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
internal fun OptionChipButton(
    label: String,
    highContrast: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(OrbitColors.Cyan.copy(alpha = 0.10f))
            .border(1.dp, OrbitColors.Cyan.copy(alpha = if (highContrast) 0.7f else 0.35f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            color = OrbitColors.TextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
internal fun GhostModalButton(label: String, highContrast: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, OrbitUiStyle.border(highContrast), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp)
    ) {
        Text(label, color = OrbitColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun EndStatCell(label: String, value: String, highContrast: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = OrbitUiStyle.mutedText(highContrast), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        Text(value, color = OrbitColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Black)
    }
}
