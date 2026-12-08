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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.planetflipper.game.data.CharacterDef
import com.planetflipper.game.data.ComputedParty
import com.planetflipper.game.data.Element
import com.planetflipper.game.data.EquipmentDef
import com.planetflipper.game.data.GameDatabase
import com.planetflipper.game.data.PartySlot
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

private enum class PickerTarget { MAIN, UNISON, EQUIPMENT }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartyScreen(
    db: GameDatabase,
    playerState: PlayerState,
    computedParty: ComputedParty,
    onSelectPartyIndex: (Int) -> Unit,
    onUpdateSlot: (partyIndex: Int, slotIndex: Int, PartySlot) -> Unit,
    onAutoBuild: (partyIndex: Int, Element?) -> Unit
) {
    var pickerSlotIndex by remember { mutableStateOf<Int?>(null) }
    var pickerTarget by remember { mutableStateOf(PickerTarget.MAIN) }
    var elementFilter by remember { mutableStateOf<Element?>(null) }

    val activeIdx = playerState.activePartyIndex
    val preset = playerState.parties[activeIdx]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Party Preset Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            playerState.parties.forEachIndexed { idx, p ->
                val selected = idx == activeIdx
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) AccentCyan else BgCard)
                        .border(1.dp, if (selected) AccentCyan else Color(0xFF2B3B60), RoundedCornerShape(10.dp))
                        .clickable { onSelectPartyIndex(idx) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = p.name,
                        color = if (selected) BgDeep else TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Party Summary Stats
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = BgCard,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, AccentGold.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Total HP: ${computedParty.totalHp}", color = AccentGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Total ATK: ${computedParty.totalAtk}", color = AccentGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("PF: ${computedParty.leaderRole.displayName}", color = AccentCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                Spacer(modifier = Modifier.height(6.dp))
                val leader = computedParty.slots.firstOrNull()?.main
                if (leader != null) {
                    Text(
                        text = "Leader Skill [${leader.leaderName}]: ${leader.leaderDesc}",
                        color = TextPrimary,
                        fontSize = 11.sp
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Passives: ATK +${computedParty.passives.atkPercent.toInt()}% • Skill +${computedParty.passives.skillDamagePercent.toInt()}% • PF +${computedParty.passives.powerFlipPercent.toInt()}%",
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }
        }

        // Auto-Build Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(onClick = { onAutoBuild(activeIdx, null) }) {
                Text("Auto Best", fontSize = 11.sp)
            }
            Element.entries.forEach { el ->
                OutlinedButton(onClick = { onAutoBuild(activeIdx, el) }) {
                    Text("${el.iconChar} ${el.displayName}", fontSize = 11.sp, color = el.primaryColor)
                }
            }
        }

        // 3 Formation Slots
        preset.slots.forEachIndexed { slotIdx, slot ->
            val main = db.getCharacter(slot.mainId)
            val unison = db.getCharacter(slot.unisonId)
            val eq = db.getEquipment(slot.equipmentId)
            val computedSlot = computedParty.slots.getOrNull(slotIdx)

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = BgCard,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (slotIdx == 0) "SLOT 1 (LEADER)" else "SLOT ${slotIdx + 1}",
                            color = if (slotIdx == 0) AccentGold else AccentCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        if (computedSlot != null) {
                            Text(
                                text = "Skill Wait: ${computedSlot.skillWait} • HP ${computedSlot.hp} • ATK ${computedSlot.atk}",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Main Picker Box
                        SlotBox(
                            label = "MAIN",
                            character = main,
                            level = slot.mainId?.let { playerState.ownedUnits[it]?.level },
                            modifier = Modifier.weight(1f),
                            onClick = {
                                pickerSlotIndex = slotIdx
                                pickerTarget = PickerTarget.MAIN
                                elementFilter = null
                            }
                        )
                        // Unison Picker Box
                        SlotBox(
                            label = "UNISON (SUB)",
                            character = unison,
                            level = slot.unisonId?.let { playerState.ownedUnits[it]?.level },
                            modifier = Modifier.weight(1f),
                            onClick = {
                                pickerSlotIndex = slotIdx
                                pickerTarget = PickerTarget.UNISON
                                elementFilter = null
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    // Weapon / Armament Picker
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(BgCardElevated)
                            .clickable {
                                pickerSlotIndex = slotIdx
                                pickerTarget = PickerTarget.EQUIPMENT
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ARMAMENT", color = AccentGold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = eq?.name ?: "Tap to equip weapon / orb",
                                color = TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (eq != null) {
                                Text(eq.weaponSkill, color = TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Text("Change", color = AccentCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // Bottom Sheet Picker
    val slotIdx = pickerSlotIndex
    if (slotIdx != null) {
        ModalBottomSheet(
            onDismissRequest = { pickerSlotIndex = null },
            containerColor = BgCard
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    text = when (pickerTarget) {
                        PickerTarget.MAIN -> "Select Main Character (Slot ${slotIdx + 1})"
                        PickerTarget.UNISON -> "Select Unison Character (Slot ${slotIdx + 1})"
                        PickerTarget.EQUIPMENT -> "Select Armament (Slot ${slotIdx + 1})"
                    },
                    color = AccentGold,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (pickerTarget == PickerTarget.EQUIPMENT) {
                    val ownedEqs: List<EquipmentDef> = playerState.ownedEquipments
                        .mapNotNull { db.getEquipment(it) }
                        .sortedByDescending { it.rarity }

                    LazyColumn(
                        modifier = Modifier.height(380.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            OutlinedButton(
                                onClick = {
                                    onUpdateSlot(activeIdx, slotIdx, preset.slots[slotIdx].copy(equipmentId = null))
                                    pickerSlotIndex = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Unequip Armament")
                            }
                        }
                        items(ownedEqs) { eq ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(BgCardElevated)
                                    .clickable {
                                        onUpdateSlot(activeIdx, slotIdx, preset.slots[slotIdx].copy(equipmentId = eq.id))
                                        pickerSlotIndex = null
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${"★".repeat(eq.rarity)} ${eq.name} (${eq.element})", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("HP +${eq.maxHp} • ATK +${eq.maxAtk} • ${eq.weaponSkill}", color = TextSecondary, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                } else {
                    // Element filter chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip("All", elementFilter == null) { elementFilter = null }
                        Element.entries.forEach { el ->
                            FilterChip("${el.iconChar} ${el.displayName}", elementFilter == el) { elementFilter = el }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    val ownedChars: List<CharacterDef> = playerState.ownedUnits.keys
                        .mapNotNull { db.getCharacter(it) }
                        .filter { elementFilter == null || it.element == elementFilter }
                        .sortedWith(compareByDescending<CharacterDef> { it.rarity }.thenBy { it.name })

                    LazyColumn(
                        modifier = Modifier.height(380.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (pickerTarget == PickerTarget.UNISON) {
                            item {
                                OutlinedButton(
                                    onClick = {
                                        onUpdateSlot(activeIdx, slotIdx, preset.slots[slotIdx].copy(unisonId = null))
                                        pickerSlotIndex = null
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Remove Unison")
                                }
                            }
                        }
                        items(ownedChars) { ch ->
                            val owned = playerState.ownedUnits[ch.id]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(BgCardElevated)
                                    .clickable {
                                        val cur = preset.slots[slotIdx]
                                        val updated = if (pickerTarget == PickerTarget.MAIN) {
                                            cur.copy(mainId = ch.id, unisonId = if (cur.unisonId == ch.id) null else cur.unisonId)
                                        } else {
                                            cur.copy(unisonId = ch.id, mainId = if (cur.mainId == ch.id) null else cur.mainId)
                                        }
                                        onUpdateSlot(activeIdx, slotIdx, updated)
                                        pickerSlotIndex = null
                                    }
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CharacterAvatar(character = ch, size = 48.dp, level = owned?.level)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${ch.name} (${ch.role.displayName})", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("${ch.skillName} (Wait ${ch.skillWait})", color = AccentCyan, fontSize = 11.sp)
                                    Text(ch.skillDesc, color = TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SlotBox(
    label: String,
    character: CharacterDef?,
    level: Int?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(BgCardElevated)
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (character != null) {
            CharacterAvatar(character = character, size = 48.dp, level = level)
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(label, color = AccentGold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text(character.name, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${character.role.displayName} • W:${character.skillWait}", color = TextSecondary, fontSize = 10.sp)
            }
        } else {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                Text(label, color = AccentGold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text("+ Tap to Assign", color = TextSecondary, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun FilterChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) AccentCyan else BgCardElevated)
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
