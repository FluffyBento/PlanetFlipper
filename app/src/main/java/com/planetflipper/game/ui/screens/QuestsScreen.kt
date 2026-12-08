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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.planetflipper.game.data.GameDatabase
import com.planetflipper.game.data.PlayerState
import com.planetflipper.game.data.StageDef
import com.planetflipper.game.ui.theme.AccentCyan
import com.planetflipper.game.ui.theme.AccentGold
import com.planetflipper.game.ui.theme.AccentGreen
import com.planetflipper.game.ui.theme.BgCard
import com.planetflipper.game.ui.theme.BgCardElevated
import com.planetflipper.game.ui.theme.BgDeep
import com.planetflipper.game.ui.theme.TextPrimary
import com.planetflipper.game.ui.theme.TextSecondary

@Composable
fun QuestsScreen(
    db: GameDatabase,
    playerState: PlayerState,
    onStartStage: (StageDef) -> Unit
) {
    var selectedSubTab by remember { mutableIntStateOf(0) }
    val subTabs = listOf("Main Story (12)", "Boss Battles", "Kaleidoscope")

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = selectedSubTab,
            containerColor = BgCard,
            contentColor = AccentGold
        ) {
            subTabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedSubTab == idx,
                    onClick = { selectedSubTab = idx },
                    text = { Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                )
            }
        }

        when (selectedSubTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(db.worlds) { world ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = BgCard,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, world.accentColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "WORLD ${world.number}",
                                            color = world.accentColor,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = world.title,
                                            color = TextPrimary,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                        Text(
                                            text = world.subtitle,
                                            color = TextSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                    val clearedCount = world.stages.count { playerState.clearedStages.contains(it.id) }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(world.themeColor)
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "$clearedCount/${world.stages.size} Cleared",
                                            color = world.accentColor,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                world.stages.forEach { st ->
                                    StageRow(
                                        stage = st,
                                        isCleared = playerState.clearedStages.contains(st.id),
                                        onPlay = { onStartStage(st) }
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(db.bossStages) { st ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = BgCard,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, st.element.primaryColor.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        ) {
                            Box(modifier = Modifier.padding(10.dp)) {
                                StageRow(
                                    stage = st,
                                    isCleared = playerState.clearedStages.contains(st.id),
                                    onPlay = { onStartStage(st) }
                                )
                            }
                        }
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(db.kaleidoscopeStages) { st ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = BgCard,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, st.element.primaryColor.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        ) {
                            Box(modifier = Modifier.padding(10.dp)) {
                                StageRow(
                                    stage = st,
                                    isCleared = playerState.clearedStages.contains(st.id),
                                    onPlay = { onStartStage(st) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StageRow(
    stage: StageDef,
    isCleared: Boolean,
    onPlay: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(BgCardElevated)
            .clickable(onClick = onPlay)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stage.element.iconChar, fontSize = 13.sp)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stage.title,
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isCleared) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("✓", color = AccentGreen, fontWeight = FontWeight.Black, fontSize = 13.sp)
                }
            }
            Text(
                text = "${stage.subtitle} • ✦ +${stage.rewardBeads} • ◈ +${stage.rewardMana}",
                color = TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Button(
            onClick = onPlay,
            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgDeep),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text("Play", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}
