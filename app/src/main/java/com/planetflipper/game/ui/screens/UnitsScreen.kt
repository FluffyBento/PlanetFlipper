package com.planetflipper.game.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.planetflipper.game.data.CharacterDef
import com.planetflipper.game.data.Element
import com.planetflipper.game.data.GameDatabase
import com.planetflipper.game.data.PlayerState
import com.planetflipper.game.ui.components.CharacterAvatar
import com.planetflipper.game.ui.theme.AccentCyan
import com.planetflipper.game.ui.theme.AccentGold
import com.planetflipper.game.ui.theme.AccentGreen
import com.planetflipper.game.ui.theme.BgCard
import com.planetflipper.game.ui.theme.BgCardElevated
import com.planetflipper.game.ui.theme.BgDeep
import com.planetflipper.game.ui.theme.TextPrimary
import com.planetflipper.game.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnitsScreen(
    db: GameDatabase,
    playerState: PlayerState,
    onLevelUp: (String, Int) -> Boolean,
    onUnlockManaNode: (String) -> Boolean,
    onUncap: (String) -> Boolean
) {
    var showAllEncyclopedia by remember { mutableStateOf(false) }
    var elementFilter by remember { mutableStateOf<Element?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedUnitId by remember { mutableStateOf<String?>(null) }

    val list = remember(showAllEncyclopedia, elementFilter, searchQuery, playerState.ownedUnits.size) {
        val base = if (showAllEncyclopedia) {
            db.characters
        } else {
            playerState.ownedUnits.keys.mapNotNull { db.getCharacter(it) }
                .sortedWith(compareByDescending<CharacterDef> { it.rarity }.thenBy { it.name })
        }
        base.filter { ch ->
            (elementFilter == null || ch.element == elementFilter) &&
                (searchQuery.isBlank() || ch.name.contains(searchQuery, ignoreCase = true) || ch.title.contains(searchQuery, ignoreCase = true))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        // Toggle Owned vs Encyclopedia
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { showAllEncyclopedia = false },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (!showAllEncyclopedia) AccentCyan else BgCard,
                    contentColor = if (!showAllEncyclopedia) BgDeep else TextPrimary
                ),
                modifier = Modifier.weight(1f)
            ) {
                Text("Owned (${playerState.ownedUnits.size})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            Button(
                onClick = { showAllEncyclopedia = true },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (showAllEncyclopedia) AccentGold else BgCard,
                    contentColor = if (showAllEncyclopedia) BgDeep else TextPrimary
                ),
                modifier = Modifier.weight(1f)
            ) {
                Text("Encyclopedia (${db.characters.size})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search unit name or title...", fontSize = 12.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            UnitFilterChip("All", elementFilter == null) { elementFilter = null }
            Element.entries.forEach { el ->
                UnitFilterChip("${el.iconChar} ${el.displayName}", elementFilter == el) { elementFilter = el }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(list, key = { it.id }) { ch ->
                val owned = playerState.ownedUnits[ch.id]
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .alpha(if (owned != null) 1f else 0.45f)
                        .clickable { selectedUnitId = ch.id }
                ) {
                    CharacterAvatar(
                        character = ch,
                        size = 72.dp,
                        level = owned?.level
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = ch.name,
                        color = TextPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    val selId = selectedUnitId
    val selChar = selId?.let { db.getCharacter(it) }
    if (selChar != null) {
        val owned = playerState.ownedUnits[selChar.id]
        ModalBottomSheet(
            onDismissRequest = { selectedUnitId = null },
            containerColor = BgCard
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CharacterAvatar(character = selChar, size = 82.dp, level = owned?.level)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(selChar.title, color = AccentGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(selChar.name, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Black)
                        Text(
                            text = "${selChar.element.iconChar} ${selChar.element.displayName} • ${selChar.role.displayName} • ${"★".repeat(selChar.rarity)}",
                            color = AccentCyan,
                            fontSize = 12.sp
                        )
                        if (owned != null) {
                            Text(
                                text = "Lv.${owned.level}/${owned.maxLevel(selChar.rarity)} • Uncap ${owned.uncap}/4 • HP ${owned.effectiveHp(selChar)} • ATK ${owned.effectiveAtk(selChar)}",
                                color = AccentGreen,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Text(
                                text = "Max Stats: HP ${selChar.maxHp} • ATK ${selChar.maxAtk} (Locked — Summon in Portal!)",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                // Upgrade Controls if Owned
                if (owned != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onLevelUp(selChar.id, 5) },
                            enabled = owned.level < owned.maxLevel(selChar.rarity) && playerState.mana >= 120,
                            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgDeep),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Lv Up +5 (600◈)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { onUncap(selChar.id) },
                            enabled = owned.uncap < 4 && (if (selChar.rarity >= 5) playerState.astralGems5 >= 1 else playerState.astralGems4 >= 1),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Uncap (${if (selChar.rarity >= 5) "${playerState.astralGems5}★5" else "${playerState.astralGems4}★4"})", fontSize = 11.sp)
                        }
                    }

                    // Mana Board 6 Nodes
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BgCardElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Mana Board (${owned.manaNodes}/6 Unlocked)", color = AccentGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                val nextCost = (owned.manaNodes + 1) * 450
                                Button(
                                    onClick = { onUnlockManaNode(selChar.id) },
                                    enabled = owned.manaNodes < 6 && playerState.mana >= nextCost,
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = BgDeep)
                                ) {
                                    Text(if (owned.manaNodes < 6) "Unlock ($nextCost◈)" else "MAXED", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            selChar.abilities.forEachIndexed { idx, ab ->
                                val unlocked = idx < owned.manaNodes
                                Text(
                                    text = "${if (unlocked) "✓" else "🔒"} Ability ${idx + 1}: $ab",
                                    color = if (unlocked) AccentGreen else TextSecondary,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                // Skill & Leader Skill
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BgCardElevated,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Skill: ${selChar.skillName} (Wait: ${selChar.skillWait})", color = AccentCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(selChar.skillDesc, color = TextPrimary, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Leader Skill: ${selChar.leaderName}", color = AccentGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(selChar.leaderDesc, color = TextPrimary, fontSize = 12.sp)
                    }
                }

                if (selChar.bio.isNotBlank()) {
                    Text("Profile (${selChar.race} • CV: ${selChar.va})", color = AccentGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(selChar.bio, color = TextSecondary, fontSize = 12.sp)
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun UnitFilterChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) AccentCyan else BgCard)
            .border(1.dp, if (selected) AccentCyan else Color(0xFF2B3B60), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            color = if (selected) BgDeep else TextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
