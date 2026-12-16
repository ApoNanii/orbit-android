package com.aponanii.orbit.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aponanii.orbit.engine.AchievementDef
import com.aponanii.orbit.engine.DailyChallenge
import com.aponanii.orbit.engine.OrbitCatalog
import com.aponanii.orbit.engine.PlayerProfile
import com.aponanii.orbit.engine.RenderMode
import com.aponanii.orbit.engine.SkinDef
import com.aponanii.orbit.engine.ThemeDef
import com.aponanii.orbit.engine.UpgradeDef
import com.aponanii.orbit.ui.theme.OrbitColors

enum class HubTab {
    PLAY,
    HANGAR,
    QUESTS
}

/**
 * Hub adaptatif superposé à la scène 3D/2D vivante :
 * - Smartphone Portrait : barre supérieure + arène centrale + tiroir inférieur.
 * - Tablette Paysage : écran scindé (scène 3D/2D à gauche + panneau latéral vitré à droite).
 */
@Composable
fun HubScreen(
    profile: PlayerProfile,
    profileRev: Int,
    isLandscapeTablet: Boolean,
    activeTab: HubTab,
    viewChapterIdx: Int,
    onTabChange: (HubTab) -> Unit,
    onShiftChapter: (Int) -> Unit,
    onSelectLevel: (Int) -> Unit,
    onPlaySelected: () -> Unit,
    onPlayDaily: () -> Unit,
    onPlayEndless: () -> Unit,
    onClaimDailyGift: () -> Unit,
    onToggleRenderMode: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleMute: () -> Unit,
    onBuyUpgrade: (UpgradeDef) -> Unit,
    onSkinAction: (SkinDef) -> Unit,
    onThemeAction: (ThemeDef) -> Unit,
    onClaimAchievement: (AchievementDef) -> Unit
) {
    @Suppress("UNUSED_VARIABLE")
    val rev = profileRev

    val hc = profile.highContrast
    val todayKey = DailyChallenge.getTodayDateKey()
    val canClaimGift = profile.lastDailyGiftDate != todayKey
    val totalStars = profile.getTotalCampaignStars()
    val hasClaimableAch = profile.unlockedAch.any { !profile.claimedAch.contains(it) }
    val selectedSpec = OrbitCatalog.getLevelSpec(profile.selectedLevel)

    if (isLandscapeTablet) {
        // ===== MISE EN PAGE TABLETTE PAYSAGE (2 VOLETS) =====
        Row(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Volet gauche : marque, monnaies et vitrine 3D/2D totalement dégagée
            Column(
                modifier = Modifier
                    .weight(1.05f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BrandTitle(profile.renderMode, fontSizeSp = 24)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OrbitPillChip("★ $totalStars/300", OrbitColors.Gold, hc)
                        OrbitPillChip("💎 ${profile.gems}", OrbitColors.Cyan, hc)
                        if (profile.winStreak >= 2) {
                            OrbitPillChip("🔥 ${profile.winStreak}", Color(0xFFFF8A3D), hc)
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Text(
                        text = "NIVEAU ${selectedSpec.num} • ${selectedSpec.goalText}",
                        color = OrbitColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(OrbitUiStyle.glassBg(hc))
                            .border(1.dp, OrbitColors.Cyan.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 16.dp, vertical = 7.dp)
                    )
                }
            }

            // Volet droit : panneau vitré pleine hauteur (actions, 100 Niveaux / Hangar / Défis, nav)
            Column(
                modifier = Modifier
                    .weight(0.95f)
                    .widthIn(min = 340.dp, max = 520.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(24.dp))
                    .background(OrbitUiStyle.sheetBrush(hc))
                    .border(1.dp, OrbitUiStyle.border(hc), RoundedCornerShape(24.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Actions rapides en haut du panneau
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuickActionButtonsRow(
                        profile = profile,
                        canClaimGift = canClaimGift,
                        hc = hc,
                        onClaimDailyGift = onClaimDailyGift,
                        onToggleRenderMode = onToggleRenderMode,
                        onOpenSettings = onOpenSettings,
                        onToggleMute = onToggleMute
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Contenu principal de l'onglet actif (extensible pleine hauteur)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    when (activeTab) {
                        HubTab.PLAY -> Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        ) {
                            PlayCampaignTab(
                                profile = profile,
                                viewChapterIdx = viewChapterIdx,
                                todayKey = todayKey,
                                onShiftChapter = onShiftChapter,
                                onSelectLevel = onSelectLevel,
                                onPlaySelected = onPlaySelected,
                                onPlayDaily = onPlayDaily,
                                onPlayEndless = onPlayEndless
                            )
                        }
                        HubTab.HANGAR -> HangarShopTab(
                            profile = profile,
                            expandedHeight = true,
                            onBuyUpgrade = onBuyUpgrade,
                            onSkinAction = onSkinAction,
                            onThemeAction = onThemeAction
                        )
                        HubTab.QUESTS -> QuestsAchievementsTab(
                            profile = profile,
                            expandedHeight = true,
                            onClaimAchievement = onClaimAchievement
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                HubBottomNavBar(
                    activeTab = activeTab,
                    hasClaimableAch = hasClaimableAch,
                    hc = hc,
                    onTabChange = onTabChange
                )
            }
        }
    } else {
        // ===== MISE EN PAGE SMARTPHONE PORTRAIT =====
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BrandTitle(profile.renderMode, fontSizeSp = 20)
                    QuickActionButtonsRow(
                        profile = profile,
                        canClaimGift = canClaimGift,
                        hc = hc,
                        onClaimDailyGift = onClaimDailyGift,
                        onToggleRenderMode = onToggleRenderMode,
                        onOpenSettings = onOpenSettings,
                        onToggleMute = onToggleMute
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OrbitPillChip("★ $totalStars/300", OrbitColors.Gold, hc)
                    OrbitPillChip("💎 ${profile.gems}", OrbitColors.Cyan, hc)
                    if (profile.winStreak >= 2) {
                        OrbitPillChip("🔥 ${profile.winStreak}", Color(0xFFFF8A3D), hc)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.BottomCenter
            ) {
                Text(
                    text = "NIVEAU ${selectedSpec.num} • ${selectedSpec.goalText}",
                    color = OrbitColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(OrbitUiStyle.glassBg(hc))
                        .border(1.dp, OrbitColors.Cyan.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .background(OrbitUiStyle.sheetBrush(hc))
                    .border(
                        width = 1.dp,
                        color = OrbitUiStyle.border(hc),
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                when (activeTab) {
                    HubTab.PLAY -> PlayCampaignTab(
                        profile = profile,
                        viewChapterIdx = viewChapterIdx,
                        todayKey = todayKey,
                        onShiftChapter = onShiftChapter,
                        onSelectLevel = onSelectLevel,
                        onPlaySelected = onPlaySelected,
                        onPlayDaily = onPlayDaily,
                        onPlayEndless = onPlayEndless
                    )
                    HubTab.HANGAR -> HangarShopTab(
                        profile = profile,
                        expandedHeight = false,
                        onBuyUpgrade = onBuyUpgrade,
                        onSkinAction = onSkinAction,
                        onThemeAction = onThemeAction
                    )
                    HubTab.QUESTS -> QuestsAchievementsTab(
                        profile = profile,
                        expandedHeight = false,
                        onClaimAchievement = onClaimAchievement
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                HubBottomNavBar(
                    activeTab = activeTab,
                    hasClaimableAch = hasClaimableAch,
                    hc = hc,
                    onTabChange = onTabChange
                )
            }
        }
    }
}

@Composable
private fun BrandTitle(renderMode: RenderMode, fontSizeSp: Int) {
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = OrbitColors.TextPrimary)) { append("ORBIT") }
            withStyle(SpanStyle(color = OrbitColors.Cyan)) {
                append(if (renderMode == RenderMode.MODE_3D) " 3D" else " 2D")
            }
        },
        fontSize = fontSizeSp.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = 1.5.sp
    )
}

@Composable
private fun QuickActionButtonsRow(
    profile: PlayerProfile,
    canClaimGift: Boolean,
    hc: Boolean,
    onClaimDailyGift: () -> Unit,
    onToggleRenderMode: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleMute: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (canClaimGift) {
            OrbitGlassIconButton(
                label = "🎁",
                highContrast = hc,
                highlightedBorder = OrbitColors.Gold,
                onClick = onClaimDailyGift
            )
        }
        OrbitGlassIconButton(
            label = profile.renderMode.labelFr,
            highContrast = hc,
            accent = OrbitColors.Cyan,
            highlightedBorder = OrbitColors.Cyan.copy(alpha = 0.5f),
            onClick = onToggleRenderMode
        )
        OrbitGlassIconButton(
            label = "⚙️",
            highContrast = hc,
            onClick = onOpenSettings
        )
        OrbitGlassIconButton(
            label = if (profile.muted) "🔇" else "🔊",
            highContrast = hc,
            onClick = onToggleMute
        )
    }
}

@Composable
private fun HubBottomNavBar(
    activeTab: HubTab,
    hasClaimableAch: Boolean,
    hc: Boolean,
    onTabChange: (HubTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, OrbitUiStyle.border(hc), RoundedCornerShape(16.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        BottomNavItem(
            icon = "🪐",
            label = "100 Niveaux",
            selected = activeTab == HubTab.PLAY,
            showDot = false,
            modifier = Modifier.weight(1f),
            onClick = { onTabChange(HubTab.PLAY) }
        )
        BottomNavItem(
            icon = "🚀",
            label = "Hangar",
            selected = activeTab == HubTab.HANGAR,
            showDot = false,
            modifier = Modifier.weight(1f),
            onClick = { onTabChange(HubTab.HANGAR) }
        )
        BottomNavItem(
            icon = "🏆",
            label = "Défis",
            selected = activeTab == HubTab.QUESTS,
            showDot = hasClaimableAch,
            modifier = Modifier.weight(1f),
            onClick = { onTabChange(HubTab.QUESTS) }
        )
    }
}

@Composable
private fun PlayCampaignTab(
    profile: PlayerProfile,
    viewChapterIdx: Int,
    todayKey: String,
    onShiftChapter: (Int) -> Unit,
    onSelectLevel: (Int) -> Unit,
    onPlaySelected: () -> Unit,
    onPlayDaily: () -> Unit,
    onPlayEndless: () -> Unit
) {
    val hc = profile.highContrast
    val ch = OrbitCatalog.CHAPTERS[viewChapterIdx.coerceIn(0, 9)]
    val selSpec = OrbitCatalog.getLevelSpec(profile.selectedLevel)
    val dailyBest = if (profile.dailyBestDate == todayKey) profile.dailyBestScore else 0

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        ChapterNavArrow("‹", enabled = viewChapterIdx > 0, hc = hc) { onShiftChapter(-1) }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = "CH. ${ch.id}/10",
                    color = Color(ch.orbitArgb),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black
                )
                Text("•", color = OrbitUiStyle.mutedText(hc), fontSize = 10.sp)
                Text(
                    text = ch.difficulty,
                    color = OrbitColors.Gold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                Text("•", color = OrbitUiStyle.mutedText(hc), fontSize = 10.sp)
                Text(
                    text = ch.gimmickLabel,
                    color = OrbitColors.TextPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = ch.name,
                color = OrbitColors.TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = ch.subtitle,
                color = OrbitUiStyle.mutedText(hc),
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        ChapterNavArrow("›", enabled = viewChapterIdx < 9, hc = hc) { onShiftChapter(1) }
    }

    Spacer(modifier = Modifier.height(10.dp))

    val startNum = viewChapterIdx * 10 + 1
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (row in 0..1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (col in 0..4) {
                    val num = startNum + row * 5 + col
                    val unlocked = num <= profile.highestUnlocked
                    val selected = num == profile.selectedLevel
                    val isBoss = num % 10 == 0
                    val isMini = num % 10 == 5
                    val stars = profile.levelStars[num] ?: 0

                    LevelNodeButton(
                        num = num,
                        unlocked = unlocked,
                        selected = selected,
                        isBoss = isBoss,
                        isMini = isMini,
                        stars = stars,
                        accent = Color(ch.orbitArgb),
                        hc = hc,
                        modifier = Modifier.weight(1f),
                        onClick = { if (unlocked) onSelectLevel(num) }
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(OrbitUiStyle.ctaGradient)
                .clickable(onClick = onPlaySelected)
                .padding(horizontal = 12.dp)
        ) {
            Text(
                text = if (selSpec.isBoss) "BOSS NIV.${selSpec.num} ▶" else "JOUER NIV.${selSpec.num} ▶",
                color = OrbitColors.SpaceBg,
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1
            )
        }

        SecondaryModeButton(
            icon = "📅",
            label = if (dailyBest > 0) "$dailyBest" else "Défi",
            hc = hc,
            onClick = onPlayDaily
        )
        SecondaryModeButton(
            icon = "∞",
            label = if (profile.endlessBest > 0) "${profile.endlessBest}" else "Infini",
            hc = hc,
            onClick = onPlayEndless
        )
    }
}

@Composable
private fun ChapterNavArrow(symbol: String, enabled: Boolean, hc: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(36.dp)
            .alpha(if (enabled) 1f else 0.3f)
            .clip(RoundedCornerShape(11.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, OrbitUiStyle.border(hc), RoundedCornerShape(11.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Text(symbol, color = OrbitColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun LevelNodeButton(
    num: Int,
    unlocked: Boolean,
    selected: Boolean,
    isBoss: Boolean,
    isMini: Boolean,
    stars: Int,
    accent: Color,
    hc: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val bg = when {
        selected -> accent.copy(alpha = 0.24f)
        isBoss && unlocked -> OrbitColors.Pink.copy(alpha = 0.16f)
        unlocked -> Color.White.copy(alpha = 0.06f)
        else -> Color.White.copy(alpha = 0.025f)
    }
    val borderCol = when {
        selected -> accent
        isBoss && unlocked -> OrbitColors.Pink.copy(alpha = 0.65f)
        unlocked -> OrbitUiStyle.border(hc)
        else -> Color.White.copy(alpha = 0.06f)
    }

    Column(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(if (selected) 1.8.dp else 1.dp, borderCol, RoundedCornerShape(12.dp))
            .clickable(enabled = unlocked, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = when {
                !unlocked -> "🔒"
                isBoss -> "👑$num"
                isMini -> "⚔$num"
                else -> "$num"
            },
            color = if (unlocked) OrbitColors.TextPrimary else OrbitColors.TextMuted.copy(alpha = 0.5f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Black
        )
        if (unlocked) {
            Row {
                for (s in 1..3) {
                    Text(
                        text = "★",
                        fontSize = 9.sp,
                        color = if (s <= stars) OrbitColors.Gold else Color.White.copy(alpha = 0.18f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SecondaryModeButton(icon: String, label: String, hc: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(62.dp)
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .border(1.dp, OrbitUiStyle.border(hc), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(icon, fontSize = 15.sp, color = OrbitColors.Cyan, fontWeight = FontWeight.Black)
        Text(label, fontSize = 10.sp, color = OrbitColors.TextPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun HangarShopTab(
    profile: PlayerProfile,
    expandedHeight: Boolean,
    onBuyUpgrade: (UpgradeDef) -> Unit,
    onSkinAction: (SkinDef) -> Unit,
    onThemeAction: (ThemeDef) -> Unit
) {
    val hc = profile.highContrast
    val scroll = rememberScrollState()
    val mod = if (expandedHeight) {
        Modifier.fillMaxSize().verticalScroll(scroll)
    } else {
        Modifier.fillMaxWidth().heightIn(max = 278.dp).verticalScroll(scroll)
    }

    Column(
        modifier = mod,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SectionHeader("Améliorations permanentes 💎")
        TwoColumnGrid(OrbitCatalog.UPGRADES) { u ->
            val lvl = profile.getUpgradeLevel(u.id)
            val maxed = lvl >= u.maxLvl
            val cost = OrbitCatalog.getUpgradeCost(u, lvl)
            val canBuy = !maxed && profile.gems >= cost
            ShopCard(
                title = "${u.ico} ${u.name}",
                badge = "Niv.$lvl/${u.maxLvl}",
                swatch = null,
                desc = u.desc,
                actionText = if (maxed) "✓ MAX" else "💎 $cost",
                equipped = maxed,
                canBuy = canBuy,
                hc = hc,
                onClick = { onBuyUpgrade(u) }
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        SectionHeader("Vaisseaux 3D")
        TwoColumnGrid(OrbitCatalog.SKINS) { s ->
            val owned = profile.ownedSkins.contains(s.id)
            val equipped = profile.skinId == s.id
            val canBuy = !owned && profile.gems >= s.cost
            ShopCard(
                title = s.name,
                badge = null,
                swatch = Color(s.colorArgb),
                desc = s.desc,
                actionText = when {
                    equipped -> "✓ Équipé"
                    owned -> "Équiper"
                    else -> "💎 ${s.cost}"
                },
                equipped = equipped,
                canBuy = canBuy || owned,
                hc = hc,
                onClick = { onSkinAction(s) }
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        SectionHeader("Ambiances 3D")
        TwoColumnGrid(OrbitCatalog.THEMES) { t ->
            val owned = profile.ownedThemes.contains(t.id)
            val equipped = profile.themeId == t.id
            val canBuy = !owned && profile.gems >= t.cost
            ShopCard(
                title = t.name,
                badge = null,
                swatch = Color(t.orbitArgb),
                desc = t.desc,
                actionText = when {
                    equipped -> "✓ Équipé"
                    owned -> "Équiper"
                    else -> "💎 ${t.cost}"
                },
                equipped = equipped,
                canBuy = canBuy || owned,
                hc = hc,
                onClick = { onThemeAction(t) }
            )
        }
    }
}

@Composable
private fun QuestsAchievementsTab(
    profile: PlayerProfile,
    expandedHeight: Boolean,
    onClaimAchievement: (AchievementDef) -> Unit
) {
    val hc = profile.highContrast
    val scroll = rememberScrollState()
    val mod = if (expandedHeight) {
        Modifier.fillMaxSize().verticalScroll(scroll)
    } else {
        Modifier.fillMaxWidth().heightIn(max = 278.dp).verticalScroll(scroll)
    }

    Column(
        modifier = mod,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionHeader("Succès & Récompenses 💎")
            Text(
                text = "${profile.unlockedAch.size}/${OrbitCatalog.ACHIEVEMENTS.size}",
                color = OrbitColors.Cyan,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black
            )
        }

        OrbitCatalog.ACHIEVEMENTS.forEach { ach ->
            val unlocked = profile.unlockedAch.contains(ach.id)
            val claimed = profile.claimedAch.contains(ach.id)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (unlocked) OrbitColors.Cyan.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.04f))
                    .border(
                        1.dp,
                        if (unlocked && !claimed) OrbitColors.Gold else OrbitUiStyle.border(hc),
                        RoundedCornerShape(14.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(if (unlocked) ach.ico else "🔒", fontSize = 20.sp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(ach.title, color = OrbitColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                    Text(ach.desc, color = OrbitUiStyle.mutedText(hc), fontSize = 11.sp)
                }
                when {
                    unlocked && !claimed -> {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(OrbitColors.Gold)
                                .clickable { onClaimAchievement(ach) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("+${ach.reward} 💎", color = OrbitColors.SpaceBg, fontSize = 11.sp, fontWeight = FontWeight.Black)
                        }
                    }
                    claimed -> Text("✓ Reçu", color = OrbitColors.Mint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    else -> Text("💎 ${ach.reward}", color = OrbitUiStyle.mutedText(hc), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        color = OrbitColors.Cyan,
        fontSize = 12.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = 0.6.sp
    )
}

@Composable
private fun <T> TwoColumnGrid(items: List<T>, content: @Composable (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        var i = 0
        while (i < items.size) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) { content(items[i]) }
                if (i + 1 < items.size) {
                    Box(modifier = Modifier.weight(1f)) { content(items[i + 1]) }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
            i += 2
        }
    }
}

@Composable
private fun ShopCard(
    title: String,
    badge: String?,
    swatch: Color?,
    desc: String,
    actionText: String,
    equipped: Boolean,
    canBuy: Boolean,
    hc: Boolean,
    onClick: () -> Unit
) {
    val borderCol = when {
        equipped -> OrbitColors.Mint
        canBuy -> OrbitColors.Cyan.copy(alpha = 0.55f)
        else -> OrbitUiStyle.border(hc)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (equipped || canBuy) 1f else 0.55f)
            .clip(RoundedCornerShape(14.dp))
            .background(if (equipped) OrbitColors.Mint.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.05f))
            .border(1.dp, borderCol, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = OrbitColors.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (badge != null) {
                Text(badge, color = OrbitColors.Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            if (swatch != null) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(swatch)
                        .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                )
            }
        }
        Text(
            text = desc,
            color = OrbitUiStyle.mutedText(hc),
            fontSize = 10.sp,
            maxLines = 2,
            lineHeight = 13.sp,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = actionText,
            color = if (equipped) OrbitColors.Mint else if (canBuy) OrbitColors.Gold else OrbitUiStyle.mutedText(hc),
            fontSize = 11.sp,
            fontWeight = FontWeight.Black
        )
    }
}

@Composable
private fun BottomNavItem(
    icon: String,
    label: String,
    selected: Boolean,
    showDot: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) OrbitColors.Cyan.copy(alpha = 0.18f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(icon, fontSize = 14.sp)
            Text(
                text = label,
                color = if (selected) OrbitColors.Cyan else OrbitColors.TextMuted,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold,
                maxLines = 1
            )
        }
        if (showDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 4.dp, end = 8.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(OrbitColors.Gold)
            )
        }
    }
}
