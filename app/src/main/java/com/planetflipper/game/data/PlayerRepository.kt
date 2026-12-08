package com.planetflipper.game.data

import android.content.Context
import com.google.gson.Gson
import kotlin.random.Random

enum class GachaBanner(
    val id: String,
    val title: String,
    val subtitle: String,
    val featuredElement: Element?
) {
    ALL_STAR("all_star", "Starry Ark Launch Portal", "All 454 World Hoppers • 5★ Rate 5% (10-Pull Guaranteed 4★+)", null),
    FIRE_WIND("fire_wind", "Crimson & Gale Awakening", "Rate-Up for Fire & Wind 5★ Powerhouses", Element.FIRE),
    WATER_THUNDER("water_thunder", "Tide & Tempest Surge", "Rate-Up for Water & Thunder 5★ Tacticians", Element.THUNDER),
    LIGHT_DARK("light_dark", "Eclipse of Starlight", "Rate-Up for Light & Dark 5★ Legends", Element.LIGHT)
}

data class PullResult(
    val character: CharacterDef,
    val isNew: Boolean,
    val astralGemsGained: Int,
    val starSilverGained: Int
)

data class ComputedSlot(
    val main: CharacterDef,
    val mainOwned: OwnedUnit,
    val unison: CharacterDef?,
    val unisonOwned: OwnedUnit?,
    val equipment: EquipmentDef?,
    val hp: Int,
    val atk: Int,
    val skillWait: Int,
    val startingGauge: Float
)

data class ComputedParty(
    val name: String,
    val leaderElement: Element,
    val leaderRole: Role,
    val slots: List<ComputedSlot>,
    val totalHp: Int,
    val totalAtk: Int,
    val passives: PassiveBonuses
)

class PlayerRepository(
    context: Context,
    private val db: GameDatabase
) {
    private val prefs = context.getSharedPreferences("planet_flipper_save_v1", Context.MODE_PRIVATE)
    private val gson = Gson()

    var state: PlayerState = loadOrCreateInitial()
        private set

    private fun loadOrCreateInitial(): PlayerState {
        val raw = prefs.getString("player_state", null)
        if (raw != null) {
            try {
                val parsed = gson.fromJson(raw, PlayerState::class.java)
                if (parsed != null && parsed.ownedUnits.isNotEmpty() && parsed.parties.isNotEmpty()) {
                    return parsed
                }
            } catch (_: Exception) {
            }
        }
        return createInitialState().also { save(it) }
    }

    private fun createInitialState(): PlayerState {
        val alk = db.findByName("Alk") ?: db.characters.first { it.element == Element.FIRE }
        val nimbus = db.findByName("Nimbus") ?: db.characters.first { it.element == Element.WIND }
        val nao = db.findByName("Nagihara Nao") ?: db.characters.first { it.role == Role.SUPPORT }
        val shasuzu = db.findByName("Sha Suzu") ?: db.characters.first { it.rarity == 3 }
        val rams = db.findByName("Rams") ?: db.characters.first { it.element == Element.THUNDER }
        val hanabi = db.findByName("Hanabi") ?: db.characters.first { it.rarity == 5 && it.element == Element.FIRE }
        val sonia = db.findByName("Sonia") ?: db.characters.first { it.rarity == 5 && it.element == Element.WATER }

        val owned = mutableMapOf<String, OwnedUnit>()
        listOf(
            alk to 12,
            nimbus to 10,
            nao to 10,
            shasuzu to 8,
            rams to 8,
            hanabi to 15,
            sonia to 12
        ).forEach { (ch, lvl) ->
            owned[ch.id] = OwnedUnit(
                characterId = ch.id,
                level = lvl,
                uncap = 0,
                manaNodes = if (ch.id == alk.id) 2 else 1
            )
        }

        val eqIds = mutableSetOf<String>()
        db.equipments.take(4).forEach { eqIds += it.id }
        val firstEq = eqIds.firstOrNull()

        val starterParty = PartyPreset(
            name = "Star Hoppers",
            slots = listOf(
                PartySlot(mainId = alk.id, unisonId = hanabi.id, equipmentId = firstEq),
                PartySlot(mainId = nimbus.id, unisonId = rams.id, equipmentId = eqIds.elementAtOrNull(1)),
                PartySlot(mainId = nao.id, unisonId = shasuzu.id, equipmentId = eqIds.elementAtOrNull(2))
            )
        )
        val presets = mutableListOf(
            starterParty,
            PartyPreset("Fire Raid", listOf(PartySlot(hanabi.id, alk.id, firstEq), PartySlot(sonia.id, rams.id), PartySlot(nao.id, shasuzu.id))),
            PartyPreset("Power Flip", listOf(PartySlot(nimbus.id, hanabi.id), PartySlot(alk.id, rams.id), PartySlot(sonia.id, shasuzu.id))),
            PartyPreset("Party 4"),
            PartyPreset("Party 5"),
            PartyPreset("Party 6")
        )

        return PlayerState(
            playerName = "Alk",
            rank = 1,
            exp = 0,
            beads = 4500,
            mana = 25000,
            starSilver = 20,
            astralGems4 = 3,
            astralGems5 = 1,
            stamina = 80,
            maxStamina = 80,
            ownedUnits = owned,
            ownedEquipments = eqIds,
            clearedStages = mutableSetOf(),
            parties = presets,
            activePartyIndex = 0
        )
    }

    fun save(newState: PlayerState = state) {
        state = newState
        prefs.edit().putString("player_state", gson.toJson(newState)).apply()
    }

    fun computeParty(preset: PartyPreset = currentParty()): ComputedParty {
        val textLines = mutableListOf<String>()
        val computedSlots = mutableListOf<ComputedSlot>()

        val validSlots = preset.slots.filter { it.mainId != null && db.getCharacter(it.mainId) != null }
        val fallbackList = if (validSlots.isEmpty()) {
            listOf(PartySlot(state.ownedUnits.keys.firstOrNull()))
        } else {
            validSlots
        }

        fallbackList.forEachIndexed { idx, slot ->
            val main = db.getCharacter(slot.mainId) ?: db.characters.first()
            val mainOwned = state.ownedUnits[main.id] ?: OwnedUnit(main.id)
            val unison = db.getCharacter(slot.unisonId)
            val unisonOwned = if (unison != null) state.ownedUnits[unison.id] ?: OwnedUnit(unison.id) else null
            val eq = db.getEquipment(slot.equipmentId)

            val mainHp = mainOwned.effectiveHp(main)
            val mainAtk = mainOwned.effectiveAtk(main)
            val uniHp = if (unison != null && unisonOwned != null) (unisonOwned.effectiveHp(unison) * 0.25f).toInt() else 0
            val uniAtk = if (unison != null && unisonOwned != null) (unisonOwned.effectiveAtk(unison) * 0.25f).toInt() else 0
            val eqHp = eq?.maxHp ?: 0
            val eqAtk = eq?.maxAtk ?: 0

            val wait = if (unison != null) (main.skillWait + unison.skillWait) / 2 else main.skillWait

            // Leader ability + unlocked mana abilities
            if (idx == 0) {
                textLines += main.leaderDesc
            }
            val mainNodeAbilities = main.abilities.take(mainOwned.manaNodes.coerceAtLeast(1))
            textLines += mainNodeAbilities
            if (unison != null && unisonOwned != null) {
                textLines += unison.abilities.take(2).filter { !it.startsWith("[Main]") }
            }
            if (eq != null && eq.weaponSkill.isNotBlank()) {
                textLines += eq.weaponSkill
            }

            val slotStart = GameDatabase.parsePassiveBonuses(
                mainNodeAbilities + (unison?.abilities?.take(2)?.filter { !it.startsWith("[Main]") } ?: emptyList())
            ).startingSkillGauge

            computedSlots += ComputedSlot(
                main = main,
                mainOwned = mainOwned,
                unison = unison,
                unisonOwned = unisonOwned,
                equipment = eq,
                hp = mainHp + uniHp + eqHp,
                atk = mainAtk + uniAtk + eqAtk,
                skillWait = wait,
                startingGauge = slotStart
            )
        }

        val passives = GameDatabase.parsePassiveBonuses(textLines)
        val rawHp = computedSlots.sumOf { it.hp }
        val rawAtk = computedSlots.sumOf { it.atk }
        val finalHp = (rawHp * (1f + passives.hpPercent / 100f)).toInt()
        val finalAtk = (rawAtk * (1f + passives.atkPercent / 100f)).toInt()
        val leader = computedSlots.first().main

        return ComputedParty(
            name = preset.name,
            leaderElement = leader.element,
            leaderRole = leader.role,
            slots = computedSlots,
            totalHp = finalHp,
            totalAtk = finalAtk,
            passives = passives
        )
    }

    fun currentParty(): PartyPreset {
        val idx = state.activePartyIndex.coerceIn(0, (state.parties.size - 1).coerceAtLeast(0))
        return state.parties[idx]
    }

    fun setActiveParty(index: Int) {
        save(state.copy(activePartyIndex = index.coerceIn(0, state.parties.lastIndex)))
    }

    fun updatePartySlot(partyIndex: Int, slotIndex: Int, newSlot: PartySlot) {
        val updatedParties = state.parties.toMutableList()
        val target = updatedParties[partyIndex]
        val slots = target.slots.toMutableList()
        slots[slotIndex] = newSlot
        updatedParties[partyIndex] = target.copy(slots = slots)
        save(state.copy(parties = updatedParties))
    }

    fun autoBuildParty(partyIndex: Int, targetElement: Element?) {
        val ownedList = state.ownedUnits.values
            .mapNotNull { owned -> db.getCharacter(owned.characterId)?.let { it to owned } }
            .sortedWith(
                compareByDescending<Pair<CharacterDef, OwnedUnit>> { (ch, _) ->
                    if (targetElement == null || ch.element == targetElement) 1 else 0
                }.thenByDescending { it.first.rarity }.thenByDescending { it.second.level }
            )

        val picked = ownedList.take(6).map { it.first }
        val eqList = state.ownedEquipments.mapNotNull { db.getEquipment(it) }
            .sortedByDescending { it.rarity }

        val slots = (0 until 3).map { i ->
            PartySlot(
                mainId = picked.getOrNull(i)?.id,
                unisonId = picked.getOrNull(i + 3)?.id,
                equipmentId = eqList.getOrNull(i)?.id
            )
        }
        val updated = state.parties.toMutableList()
        updated[partyIndex] = updated[partyIndex].copy(slots = slots)
        save(state.copy(parties = updated))
    }

    fun performPull(banner: GachaBanner, count: Int): List<PullResult>? {
        val cost = count * 150
        if (state.beads < cost) return null

        val pool5 = db.characters.filter { it.rarity == 5 }
        val pool4 = db.characters.filter { it.rarity == 4 }
        val pool3 = db.characters.filter { it.rarity <= 3 }

        val results = mutableListOf<PullResult>()
        val newOwned = state.ownedUnits.toMutableMap()
        var astral4 = state.astralGems4
        var astral5 = state.astralGems5
        var silver = state.starSilver

        for (i in 0 until count) {
            val roll = Random.nextFloat()
            val guaranteedFourPlus = (count == 10 && i == 9 && results.none { it.character.rarity >= 4 })
            val rarity = when {
                roll < 0.055f -> 5
                roll < 0.305f || guaranteedFourPlus -> 4
                else -> 3
            }

            val basePool = when (rarity) {
                5 -> pool5
                4 -> pool4
                else -> pool3
            }.ifEmpty { db.characters }

            val chosen = if (banner.featuredElement != null && Random.nextFloat() < 0.55f) {
                val elPool = basePool.filter {
                    it.element == banner.featuredElement ||
                        (banner == GachaBanner.FIRE_WIND && it.element == Element.WIND) ||
                        (banner == GachaBanner.WATER_THUNDER && it.element == Element.WATER) ||
                        (banner == GachaBanner.LIGHT_DARK && it.element == Element.DARK)
                }
                (if (elPool.isNotEmpty()) elPool else basePool).random()
            } else {
                basePool.random()
            }

            val existing = newOwned[chosen.id]
            if (existing == null) {
                newOwned[chosen.id] = OwnedUnit(characterId = chosen.id, level = 1, uncap = 0, manaNodes = 0)
                results += PullResult(chosen, isNew = true, astralGemsGained = 0, starSilverGained = 0)
            } else {
                val nextUncap = (existing.uncap + 1).coerceAtMost(4)
                val gainedGem = if (chosen.rarity >= 5) 1 else 0
                val gainedSilver = chosen.rarity * 2
                if (chosen.rarity >= 5) astral5 += 1 else if (chosen.rarity == 4) astral4 += 1
                silver += gainedSilver
                newOwned[chosen.id] = existing.copy(
                    uncap = nextUncap,
                    duplicates = existing.duplicates + 1
                )
                results += PullResult(chosen, isNew = false, astralGemsGained = gainedGem, starSilverGained = gainedSilver)
            }
        }

        save(
            state.copy(
                beads = state.beads - cost,
                ownedUnits = newOwned,
                astralGems4 = astral4,
                astralGems5 = astral5,
                starSilver = silver,
                totalPulls = state.totalPulls + count
            )
        )
        return results
    }

    fun levelUpUnit(characterId: String, levels: Int = 5): Boolean {
        val owned = state.ownedUnits[characterId] ?: return false
        val def = db.getCharacter(characterId) ?: return false
        val cap = owned.maxLevel(def.rarity)
        if (owned.level >= cap) return false
        val delta = levels.coerceAtMost(cap - owned.level)
        val cost = delta * 120
        if (state.mana < cost) return false
        val updated = state.ownedUnits.toMutableMap()
        updated[characterId] = owned.copy(level = owned.level + delta)
        save(state.copy(mana = state.mana - cost, ownedUnits = updated))
        return true
    }

    fun unlockManaNode(characterId: String): Boolean {
        val owned = state.ownedUnits[characterId] ?: return false
        if (owned.manaNodes >= 6) return false
        val cost = (owned.manaNodes + 1) * 450
        if (state.mana < cost) return false
        val updated = state.ownedUnits.toMutableMap()
        updated[characterId] = owned.copy(manaNodes = owned.manaNodes + 1)
        save(state.copy(mana = state.mana - cost, ownedUnits = updated))
        return true
    }

    fun uncapUnitWithGem(characterId: String): Boolean {
        val owned = state.ownedUnits[characterId] ?: return false
        val def = db.getCharacter(characterId) ?: return false
        if (owned.uncap >= 4) return false
        if (def.rarity >= 5) {
            if (state.astralGems5 < 1) return false
            val updated = state.ownedUnits.toMutableMap()
            updated[characterId] = owned.copy(uncap = owned.uncap + 1)
            save(state.copy(astralGems5 = state.astralGems5 - 1, ownedUnits = updated))
            return true
        } else {
            if (state.astralGems4 < 1) return false
            val updated = state.ownedUnits.toMutableMap()
            updated[characterId] = owned.copy(uncap = owned.uncap + 1)
            save(state.copy(astralGems4 = state.astralGems4 - 1, ownedUnits = updated))
            return true
        }
    }

    fun recordBattleVictory(stage: StageDef): BattleRewardSummary {
        val firstClear = !state.clearedStages.contains(stage.id)
        val beadsEarned = if (firstClear) stage.rewardBeads else (stage.rewardBeads / 5).coerceAtLeast(25)
        val manaEarned = stage.rewardMana
        val expEarned = stage.rewardExp

        val newCleared = state.clearedStages.toMutableSet().apply { add(stage.id) }
        val newEquipments = state.ownedEquipments.toMutableSet()
        var unlockedEq: EquipmentDef? = null
        if (stage.rewardEquipmentId != null && !newEquipments.contains(stage.rewardEquipmentId)) {
            newEquipments += stage.rewardEquipmentId
            unlockedEq = db.getEquipment(stage.rewardEquipmentId)
        }

        // Give active party units EXP/levels automatically too
        val newUnits = state.ownedUnits.toMutableMap()
        currentParty().slots.forEach { slot ->
            listOfNotNull(slot.mainId, slot.unisonId).forEach { uid ->
                val owned = newUnits[uid]
                val def = db.getCharacter(uid)
                if (owned != null && def != null) {
                    val cap = owned.maxLevel(def.rarity)
                    if (owned.level < cap) {
                        newUnits[uid] = owned.copy(level = (owned.level + 1).coerceAtMost(cap))
                    }
                }
            }
        }

        var newExp = state.exp + expEarned
        var newRank = state.rank
        var newMaxStam = state.maxStamina
        var newStam = state.stamina
        while (newExp >= newRank * 250) {
            newExp -= newRank * 250
            newRank++
            newMaxStam += 2
            newStam = newMaxStam
        }

        save(
            state.copy(
                beads = state.beads + beadsEarned,
                mana = state.mana + manaEarned,
                exp = newExp,
                rank = newRank,
                maxStamina = newMaxStam,
                stamina = newStam,
                ownedUnits = newUnits,
                ownedEquipments = newEquipments,
                clearedStages = newCleared,
                totalBattlesWon = state.totalBattlesWon + 1
            )
        )

        return BattleRewardSummary(
            firstClear = firstClear,
            beadsEarned = beadsEarned,
            manaEarned = manaEarned,
            expEarned = expEarned,
            unlockedEquipment = unlockedEq
        )
    }

    fun claimDailyGift(): Int {
        val bonus = 600
        save(state.copy(beads = state.beads + bonus, mana = state.mana + 3000, stamina = state.maxStamina))
        return bonus
    }

    fun toggleSound() {
        save(state.copy(soundEnabled = !state.soundEnabled))
    }

    fun toggleAutoDefault() {
        save(state.copy(autoBattleDefault = !state.autoBattleDefault))
    }
}

data class BattleRewardSummary(
    val firstClear: Boolean,
    val beadsEarned: Int,
    val manaEarned: Int,
    val expEarned: Int,
    val unlockedEquipment: EquipmentDef?
)
