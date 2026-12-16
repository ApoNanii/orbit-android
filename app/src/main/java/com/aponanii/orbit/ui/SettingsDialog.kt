package com.aponanii.orbit.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aponanii.orbit.engine.PlayerProfile
import com.aponanii.orbit.ui.theme.OrbitColors
import kotlin.math.roundToInt

/**
 * Modale complète Paramètres & Accessibilité (Audio, Rendu 3D/2D, Qualité,
 * Contrôles tactiles Tap/Swipe/Mixte, Sensibilité, Vibrations haptiques, Contraste, Tutoriel).
 */
@Composable
fun SettingsModalOverlay(
    profile: PlayerProfile,
    profileRev: Int,
    onMusicVolChange: (Float) -> Unit,
    onSfxVolChange: (Float) -> Unit,
    onToggleRenderMode: () -> Unit,
    onCycleQuality: () -> Unit,
    onCycleControlMode: () -> Unit,
    onCycleSwipeSensitivity: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleHighContrast: () -> Unit,
    onReplayTutorial: () -> Unit,
    onClose: () -> Unit
) {
    @Suppress("UNUSED_VARIABLE")
    val rev = profileRev
    val hc = profile.highContrast

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC4040816))
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .padding(18.dp)
                .widthIn(max = 480.dp)
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(24.dp))
                .background(OrbitUiStyle.sheetBrush(hc))
                .border(1.2.dp, OrbitColors.Cyan.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("PARAMÈTRES", color = OrbitColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text("Options & Accessibilité", color = OrbitColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Black)
            Spacer(modifier = Modifier.height(14.dp))

            VolumeSliderRow("Musique", profile.musicVol, onMusicVolChange)
            VolumeSliderRow("Effets sonores", profile.sfxVol, onSfxVolChange)

            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OptionChipButton("Rendu : ${profile.renderMode.labelFr}", hc, Modifier.weight(1f), onToggleRenderMode)
                OptionChipButton("Qualité : ${profile.quality.labelFr}", hc, Modifier.weight(1f), onCycleQuality)
            }
            Spacer(modifier = Modifier.height(8.dp))
            OptionChipButton(
                label = "Contrôles : ${profile.controlMode.labelFr}",
                highContrast = hc,
                modifier = Modifier.fillMaxWidth(),
                onClick = onCycleControlMode
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OptionChipButton("Swipe : ${profile.swipeSensitivity.labelFr}", hc, Modifier.weight(1f), onCycleSwipeSensitivity)
                OptionChipButton(
                    label = if (profile.hapticsEnabled) "Vibrations : ON" else "Vibrations : OFF",
                    highContrast = hc,
                    modifier = Modifier.weight(1f),
                    onClick = onToggleHaptics
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OptionChipButton(
                label = if (profile.highContrast) "Contraste : Élevé" else "Contraste : Standard",
                highContrast = hc,
                modifier = Modifier.fillMaxWidth(),
                onClick = onToggleHighContrast
            )

            Spacer(modifier = Modifier.height(12.dp))
            GhostModalButton("Revoir le tutoriel", hc, onReplayTutorial)
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onClose,
                colors = ButtonDefaults.buttonColors(containerColor = OrbitColors.Cyan, contentColor = OrbitColors.SpaceBg),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("FERMER ✓", fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
private fun VolumeSliderRow(label: String, value: Float, onChange: (Float) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "$label (${(value * 100f).roundToInt()}%)",
            color = OrbitColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(0.45f)
        )
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onChange,
            colors = SliderDefaults.colors(
                thumbColor = OrbitColors.Cyan,
                activeTrackColor = OrbitColors.Cyan,
                inactiveTrackColor = Color.White.copy(alpha = 0.18f)
            ),
            modifier = Modifier.weight(0.55f)
        )
    }
}
