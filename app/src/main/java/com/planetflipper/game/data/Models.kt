package com.planetflipper.game.data

import androidx.compose.ui.graphics.Color

enum class Element(
    val displayName: String,
    val primaryColor: Color,
    val secondaryColor: Color,
    val badgeBg: Color,
    val iconChar: String
) {
    FIRE("Fire", Color(0xFFFF5252), Color(0xFFFF9E80), Color(0xFF4A1818), "🔥"),
    WATER("Water", Color(0xFF448AFF), Color(0xFF82B1FF), Color(0xFF13294B), "💧"),
    THUNDER("Thunder", Color(0xFFFFD740), Color(0xFFFFFF8D), Color(0xFF45380E), "⚡"),
    WIND("Wind", Color(0xFF69F0AE), Color(0xFFB9F6CA), Color(0xFF123D28), "🍃"),
    LIGHT("Light", Color(0xFFFFF59D), Color(0xFFFFFFFF), Color(0xFF4A441A), "✦"),
    DARK("Dark", Color(0xFFB388FF), Color(0xFFEA80FC), Color(0xFF2E164A), "☽");

    fun multiplierAgainst(defender: Element): Float = when (this) {
        FIRE -> when (defender) {
            WIND -> 1.5f
            WATER -> 0.5f
            else -> 1.0f
        }
        WIND -> when (defender) {
            THUNDER -> 1.5f
            FIRE -> 0.5f
            else -> 1.0f
        }
        THUNDER -> when (defender) {
            WATER -> 1.5f
            WIND -> 0.5f
            else -> 1.0f
        }
        WATER -> when (defender) {
            FIRE -> 1.5f
            THUNDER -> 0.5f
            else -> 1.0f
        }
        LIGHT -> if (defender == DARK) 1.5f else 1.0f
        DARK -> if (defender == LIGHT) 1.5f else 1.0f
    }

    companion object {
        fun fromString(value: String?): Element {
            return entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: FIRE
        }
    }
}

enum class Role(val displayName: String, val powerFlipName: String, val powerFlipDesc: String) {
    SWORD("Warrior", "Crimson Crescent", "Sweeping wide slash wave in front of the flipper"),
    FIST("Bruiser", "Meteor Charge", "High-speed homing impact straight into nearest foe"),
    BOW("Deadeye", "Starlight Volley", "Piercing elemental laser barrage across the board"),
    SUPPORT("Support", "Aura Resonance", "Restores party HP, boosts ATK & launches star bolts"),
    SPECIAL("Special", "Gravity Nova", "Pulls enemies inward and triggers an arcane explosion");

    companion object {
        fun fromString(value: String?): Role {
            return when (value?.trim()?.lowercase()) {
                "sword", "warrior" -> SWORD
                "fist", "bruiser" -> FIST
                "bow", "deadeye" -> BOW
                "support" -> SUPPORT
                "special" -> SPECIAL
                else -> SWORD
            }
        }
    }
}

data class CharacterDef(
    val id: String,
    val nick: String,
    val name: String,
    val title: String,
    val bio: String,
    val va: String,
    val element: Element,
    val rarity: Int,
    val role: Role,
    val stance: String,
    val race: String,
    val gender: String,
    val maxHp: Int,
    val maxAtk: Int,
    val skillName: String,
    val skillDesc: String,
    val skillIcon: String,
    val skillWait: Int,
    val leaderName: String,
    val leaderDesc: String,
    val abilities: List<String>
)

data class EquipmentDef(
    val id: String,
    val nick: String,
    val name: String,
    val desc: String,
    val element: String,
    val rarity: Int,
    val maxHp: Int,
    val maxAtk: Int,
    val weaponSkill: String,
    val abilitySoul: String
)

data class OwnedUnit(
    val characterId: String,
    val level: Int = 1,
    val uncap: Int = 0, // 0..4
    val manaNodes: Int = 0, // 0..6 unlocked nodes
    val duplicates: Int = 0
) {
    fun maxLevel(rarity: Int): Int {
        val baseCap = when (rarity) {
            5 -> 80
            4 -> 70
            3 -> 60
            else -> 50
        }
        return baseCap + uncap * 5
    }

    fun effectiveHp(def: CharacterDef): Int {
        val cap = maxLevel(def.rarity).coerceAtLeast(1)
        val scale = 0.35f + 0.65f * (level.toFloat() / cap.toFloat())
        val manaBonus = 1f + manaNodes * 0.04f
        return (def.maxHp * scale * manaBonus).toInt().coerceAtLeast(100)
    }

    fun effectiveAtk(def: CharacterDef): Int {
        val cap = maxLevel(def.rarity).coerceAtLeast(1)
        val scale = 0.35f + 0.65f * (level.toFloat() / cap.toFloat())
        val manaBonus = 1f + manaNodes * 0.04f
        return (def.maxAtk * scale * manaBonus).toInt().coerceAtLeast(30)
    }
}

data class PartySlot(
    val mainId: String? = null,
    val unisonId: String? = null,
    val equipmentId: String? = null
)

data class PartyPreset(
    val name: String,
    val slots: List<PartySlot> = listOf(PartySlot(), PartySlot(), PartySlot())
)

enum class QuestCategory {
    STORY, BOSS, KALEIDOSCOPE
}

data class EnemyTemplate(
    val name: String,
    val element: Element,
    val maxHp: Int,
    val atk: Int,
    val radius: Float,
    val isBoss: Boolean = false,
    val attackInterval: Float = 4.5f,
    val weakPointCount: Int = 0
)

data class StageDef(
    val id: String,
    val category: QuestCategory,
    val chapterNumber: Int,
    val title: String,
    val subtitle: String,
    val element: Element,
    val difficultyLabel: String,
    val recommendedPower: Int,
    val staminaCost: Int,
    val rewardBeads: Int,
    val rewardMana: Int,
    val rewardExp: Int,
    val rewardEquipmentId: String? = null,
    val dialogueLines: List<Pair<String, String>> = emptyList(),
    val waves: List<List<EnemyTemplate>> = emptyList()
)

data class WorldChapterDef(
    val number: Int,
    val title: String,
    val subtitle: String,
    val themeColor: Color,
    val accentColor: Color,
    val stages: List<StageDef>
)

data class PlayerState(
    val playerName: String = "Alk",
    val rank: Int = 1,
    val exp: Int = 0,
    val beads: Int = 4500,
    val mana: Int = 25000,
    val starSilver: Int = 20,
    val astralGems4: Int = 3,
    val astralGems5: Int = 1,
    val stamina: Int = 80,
    val maxStamina: Int = 80,
    val ownedUnits: MutableMap<String, OwnedUnit> = mutableMapOf(),
    val ownedEquipments: MutableSet<String> = mutableSetOf(),
    val clearedStages: MutableSet<String> = mutableSetOf(),
    val parties: MutableList<PartyPreset> = mutableListOf(),
    val activePartyIndex: Int = 0,
    val soundEnabled: Boolean = true,
    val autoBattleDefault: Boolean = false,
    val totalBattlesWon: Int = 0,
    val totalPulls: Int = 0
)

data class PassiveBonuses(
    val atkPercent: Float = 0f,
    val hpPercent: Float = 0f,
    val skillDamagePercent: Float = 0f,
    val powerFlipPercent: Float = 0f,
    val directAttackPercent: Float = 0f,
    val feverGainPercent: Float = 0f,
    val startingSkillGauge: Float = 0f
)
