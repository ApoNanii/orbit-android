package com.aponanii.orbit.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aponanii.orbit.ui.theme.OrbitColors

object OrbitUiStyle {
    fun glassBg(highContrast: Boolean): Color =
        if (highContrast) Color(0xF0020510) else Color(0xBD0B122A)

    fun sheetBrush(highContrast: Boolean): Brush = Brush.verticalGradient(
        colors = if (highContrast) {
            listOf(Color(0xF5040818), Color(0xFA02040E))
        } else {
            listOf(Color(0xE00E1634), Color(0xF5080D20))
        }
    )

    fun border(highContrast: Boolean): Color =
        if (highContrast) Color.White.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.14f)

    fun mutedText(highContrast: Boolean): Color =
        if (highContrast) Color(0xFFDBE6FF) else OrbitColors.TextMuted

    val ctaGradient = Brush.horizontalGradient(
        colors = listOf(Color(0xFF00E5FF), Color(0xFF5388FF))
    )
}

@Composable
fun OrbitPillChip(
    text: String,
    accent: Color,
    highContrast: Boolean,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        color = accent,
        fontSize = 11.sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(OrbitUiStyle.glassBg(highContrast))
            .border(
                width = if (highContrast) 1.5.dp else 1.dp,
                color = accent.copy(alpha = if (highContrast) 0.72f else 0.45f),
                shape = RoundedCornerShape(999.dp)
            )
            .padding(horizontal = 9.dp, vertical = 4.dp)
    )
}

@Composable
fun OrbitGlassIconButton(
    label: String,
    highContrast: Boolean,
    accent: Color = OrbitColors.TextPrimary,
    highlightedBorder: Color? = null,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(OrbitUiStyle.glassBg(highContrast))
            .border(
                width = if (highlightedBorder != null || highContrast) 1.4.dp else 1.dp,
                color = highlightedBorder ?: OrbitUiStyle.border(highContrast),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            color = accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

fun formatTimeMmSs(sec: Float): String {
    val total = sec.toInt().coerceAtLeast(0)
    val mm = total / 60
    val ss = total % 60
    return "%02d:%02d".format(mm, ss)
}
