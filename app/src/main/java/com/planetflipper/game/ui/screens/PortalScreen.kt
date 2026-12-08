package com.planetflipper.game.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.planetflipper.game.data.GachaBanner
import com.planetflipper.game.data.PlayerState
import com.planetflipper.game.data.PullResult
import com.planetflipper.game.ui.components.CharacterAvatar
import com.planetflipper.game.ui.theme.AccentCyan
import com.planetflipper.game.ui.theme.AccentGold
import com.planetflipper.game.ui.theme.AccentGreen
import com.planetflipper.game.ui.theme.BgCard
import com.planetflipper.game.ui.theme.BgCardElevated
import com.planetflipper.game.ui.theme.BgDeep
import com.planetflipper.game.ui.theme.TextPrimary
import com.planetflipper.game.ui.theme.TextSecondary
import com.planetflipper.game.ui.theme.rarityColor
import kotlin.math.sin

@Composable
fun PortalScreen(
    playerState: PlayerState,
    onPull: (GachaBanner, Int) -> List<PullResult>?
) {
    var selectedBanner by remember { mutableStateOf(GachaBanner.ALL_STAR) }
    var lastResults by remember { mutableStateOf<List<PullResult>?>(null) }
    var isDroppingPachinko by remember { mutableStateOf(false) }
    val dropProgress = remember { Animatable(0f) }

    LaunchedEffect(isDroppingPachinko) {
        if (isDroppingPachinko) {
            dropProgress.snapTo(0f)
            dropProgress.animateTo(1f, animationSpec = tween(durationMillis = 1250, easing = LinearEasing))
            isDroppingPachinko = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Banner selector chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GachaBanner.entries.forEach { banner ->
                val sel = banner == selectedBanner
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (sel) AccentGold else BgCard)
                        .clickable { selectedBanner = banner }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = banner.title,
                        color = if (sel) BgDeep else TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Featured Banner Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF281848),
                            selectedBanner.featuredElement?.badgeBg ?: Color(0xFF15294A),
                            Color(0xFF0E1528)
                        )
                    )
                )
                .border(1.5.dp, AccentGold, RoundedCornerShape(18.dp))
                .padding(18.dp)
        ) {
            Column {
                Text("WORLD FLIPPER PORTAL", color = AccentGold, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                Text(selectedBanner.title, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Black)
                Spacer(modifier = Modifier.height(4.dp))
                Text(selectedBanner.subtitle, color = TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Owned Beads: ✦ ${playerState.beads}  •  Total Pulls: ${playerState.totalPulls}",
                    color = AccentCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Pull Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = {
                    val res = onPull(selectedBanner, 1)
                    if (res != null) {
                        lastResults = res
                        isDroppingPachinko = true
                    }
                },
                enabled = playerState.beads >= 150 && !isDroppingPachinko,
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgDeep),
                modifier = Modifier.weight(1f)
            ) {
                Text("1x Summon (150 ✦)", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
            }
            Button(
                onClick = {
                    val res = onPull(selectedBanner, 10)
                    if (res != null) {
                        lastResults = res
                        isDroppingPachinko = true
                    }
                },
                enabled = playerState.beads >= 1500 && !isDroppingPachinko,
                colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = BgDeep),
                modifier = Modifier.weight(1f)
            ) {
                Text("10x Summon (1500 ✦)", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
            }
        }

        // Pinball Pachinko Animation OR Pull Results Grid
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = BgCard,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val results = lastResults
            if (isDroppingPachinko && results != null) {
                val hasFiveStar = results.any { it.character.rarity >= 5 }
                val hasFourStar = results.any { it.character.rarity == 4 }
                val orbColor = when {
                    hasFiveStar -> Color(0xFFEA80FC)
                    hasFourStar -> AccentGold
                    else -> AccentCyan
                }
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        // Pachinko Pegs
                        for (row in 1..6) {
                            val cols = if (row % 2 == 0) 5 else 4
                            for (col in 1..cols) {
                                val px = (w / (cols + 1)) * col
                                val py = (h / 7f) * row
                                drawCircle(Color(0xFF425A94), radius = 6f, center = Offset(px, py))
                            }
                        }
                        // Dropping Star Sphere
                        val p = dropProgress.value
                        val bx = w * 0.5f + sin(p * 18f) * (w * 0.22f) * (1f - p * 0.4f)
                        val by = h * (0.08f + p * 0.80f)
                        drawCircle(orbColor.copy(alpha = 0.35f), radius = 44f, center = Offset(bx, by))
                        drawCircle(orbColor, radius = 22f, center = Offset(bx, by))
                        drawCircle(Color.White, radius = 10f, center = Offset(bx, by))
                    }
                    Text(
                        text = if (hasFiveStar) "★ PRISMATIC RESONANCE! ★" else "FLIPPING PORTAL...",
                        color = orbColor,
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 18.dp)
                    )
                }
            } else if (results != null) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Summon Results (${results.size} Units)",
                        color = AccentGold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(results) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(BgCardElevated)
                                    .border(1.dp, rarityColor(item.character.rarity).copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CharacterAvatar(character = item.character, size = 50.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (item.isNew) "NEW!" else "UNCAP +1",
                                        color = if (item.isNew) AccentGreen else AccentCyan,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = item.character.name,
                                        color = TextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${"★".repeat(item.character.rarity)} ${item.character.element.displayName}",
                                        color = rarityColor(item.character.rarity),
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Tap 1x or 10x Summon above to launch a Star Sphere\nthrough the World Flipper Portal!",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
