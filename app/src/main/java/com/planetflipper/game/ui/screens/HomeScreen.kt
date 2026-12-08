package com.planetflipper.game.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.planetflipper.game.data.ComputedParty
import com.planetflipper.game.data.GameDatabase
import com.planetflipper.game.data.PlayerState
import com.planetflipper.game.data.StageDef
import com.planetflipper.game.ui.components.CharacterAvatar
import com.planetflipper.game.ui.theme.AccentCyan
import com.planetflipper.game.ui.theme.AccentGold
import com.planetflipper.game.ui.theme.AccentGreen
import com.planetflipper.game.ui.theme.BgCard
import com.planetflipper.game.ui.theme.BgCardElevated
import com.planetflipper.game.ui.theme.BgDeep
import com.planetflipper.game.ui.theme.TextPrimary
import com.planetflipper.game.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    db: GameDatabase,
    playerState: PlayerState,
    party: ComputedParty,
    onClaimDaily: () -> Int,
    onStartStage: (StageDef) -> Unit,
    onNavigateTab: (Int) -> Unit
) {
    var claimBanner by remember { mutableStateOf<String?>(null) }
    val leader = party.slots.firstOrNull()?.main
    val nextStoryStage = remember(playerState.clearedStages) {
        db.worlds.flatMap { it.stages }.firstOrNull { !playerState.clearedStages.contains(it.id) }
            ?: db.worlds.first().stages.first()
    }
    val featuredBoss = remember(playerState.totalBattlesWon) {
        db.bossStages[(playerState.totalBattlesWon / 2) % db.bossStages.size]
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Starview Village Hero Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF1A2547),
                            leader?.element?.badgeBg ?: Color(0xFF1E1A3E),
                            Color(0xFF0E1528)
                        )
                    )
                )
                .border(1.5.dp, AccentGold.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (leader != null) {
                    CharacterAvatar(
                        character = leader,
                        size = 86.dp,
                        level = party.slots.first().mainOwned.level
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "STARVIEW VILLAGE",
                        color = AccentGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = leader?.let { "${it.name} — ${it.title}" } ?: "World Flipper Revival",
                        color = TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Stella: \"Welcome back! The World Flipper is ready—${playerState.ownedUnits.size}/${db.characters.size} World Hoppers collected.\"",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }

        // Daily Gift / Free Beads
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = BgCard,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, AccentCyan.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Starview Supply Crate", color = AccentCyan, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(
                        text = claimBanner ?: "Claim +600 Lodestar Beads, +3000 Mana & Full Stamina!",
                        color = if (claimBanner != null) AccentGold else TextSecondary,
                        fontSize = 11.sp
                    )
                }
                Button(
                    onClick = {
                        val got = onClaimDaily()
                        claimBanner = "Claimed +$got Beads & +3000 Mana!"
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = BgDeep)
                ) {
                    Text("Claim", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                }
            }
        }

        // Active Party Snapshot
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = BgCard,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onNavigateTab(2) }
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Active Party: ${party.name}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("HP ${party.totalHp} • ATK ${party.totalAtk}", color = AccentGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Power Flip: ${party.leaderRole.powerFlipName} (${party.leaderRole.displayName})",
                    color = AccentGold,
                    fontSize = 11.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    party.slots.forEachIndexed { idx, slot ->
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(BgCardElevated)
                                .padding(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CharacterAvatar(character = slot.main, size = 40.dp, showStars = false)
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = if (idx == 0) "LDR" else "U${idx + 1}",
                                    color = if (idx == 0) AccentGold else AccentCyan,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = slot.main.name,
                                    color = TextPrimary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = slot.unison?.name ?: "No Sub",
                                    color = TextSecondary,
                                    fontSize = 9.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Launch Story & Boss
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickActionCard(
                badge = "NEXT STORY",
                title = nextStoryStage.title,
                subtitle = "${nextStoryStage.element.iconChar} ${nextStoryStage.element.displayName} • ✦ +${nextStoryStage.rewardBeads}",
                accent = AccentCyan,
                modifier = Modifier.weight(1f),
                onClick = { onStartStage(nextStoryStage) }
            )
            QuickActionCard(
                badge = "BOSS RAID",
                title = featuredBoss.title,
                subtitle = "${featuredBoss.element.iconChar} ${featuredBoss.element.displayName} • ${featuredBoss.difficultyLabel}",
                accent = Color(0xFFFF8A65),
                modifier = Modifier.weight(1f),
                onClick = { onStartStage(featuredBoss) }
            )
        }

        // Quick Navigation Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { onNavigateTab(4) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6A1B9A), contentColor = Color.White),
                modifier = Modifier.weight(1f)
            ) {
                Text("✦ Portal Summon", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            Button(
                onClick = { onNavigateTab(3) },
                colors = ButtonDefaults.buttonColors(containerColor = BgCardElevated, contentColor = AccentCyan),
                modifier = Modifier.weight(1f)
            ) {
                Text("Mana Board (${playerState.ownedUnits.size})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }

        // Pinball Controls Guide
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = BgCard,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("World Flipper Combat Guide", color = AccentGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "• Hold Bottom-Left / Bottom-Right to swing Flippers.\n" +
                        "• Tap upper arena mid-air to Air Dash toward the nearest enemy.\n" +
                        "• Reach 9 / 15 / 39 Combos to charge Lv.1 / Lv.2 / Lv.3 Power Flips!\n" +
                        "• Tap bottom character cards when charged to fire Main + Unison Dual Skills.\n" +
                        "• Hit glowing Boss Weak Points to trigger BREAK (1.5x DMG) & fill FEVER!",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    badge: String,
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = BgCard,
        modifier = modifier
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(badge, color = accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(modifier = Modifier.height(4.dp))
            Text(subtitle, color = TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
