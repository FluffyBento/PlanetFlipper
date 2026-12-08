package com.planetflipper.game

import com.planetflipper.game.data.CharacterDef
import com.planetflipper.game.data.ComputedParty
import com.planetflipper.game.data.ComputedSlot
import com.planetflipper.game.data.Element
import com.planetflipper.game.data.EnemyTemplate
import com.planetflipper.game.data.GameDatabase
import com.planetflipper.game.data.OwnedUnit
import com.planetflipper.game.data.PassiveBonuses
import com.planetflipper.game.data.QuestCategory
import com.planetflipper.game.data.Role
import com.planetflipper.game.data.StageDef
import com.planetflipper.game.engine.BattleOutcome
import com.planetflipper.game.engine.PinballBattleEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BattleEngineTest {

    private fun sampleChar(id: String, el: Element, role: Role, wait: Int): CharacterDef {
        return CharacterDef(
            id = id,
            nick = id,
            name = "Unit $id",
            title = "Tester",
            bio = "",
            va = "",
            element = el,
            rarity = 5,
            role = role,
            stance = "Balance",
            race = "Human",
            gender = "Male",
            maxHp = 3500,
            maxAtk = 800,
            skillName = "Test Burst",
            skillDesc = "Inflicts damage on nearby foes / Increases attack",
            skillIcon = "atk_surround",
            skillWait = wait,
            leaderName = "Test Leader",
            leaderDesc = "Party characters' ATK +50%",
            abilities = listOf("When battle begins, own skill gauge +100%")
        )
    }

    @Test
    fun elementalWheelMatchesWorldFlipperRules() {
        assertEquals(1.5f, Element.FIRE.multiplierAgainst(Element.WIND), 0.01f)
        assertEquals(0.5f, Element.FIRE.multiplierAgainst(Element.WATER), 0.01f)
        assertEquals(1.5f, Element.WATER.multiplierAgainst(Element.FIRE), 0.01f)
        assertEquals(1.5f, Element.THUNDER.multiplierAgainst(Element.WATER), 0.01f)
        assertEquals(1.5f, Element.WIND.multiplierAgainst(Element.THUNDER), 0.01f)
        assertEquals(1.5f, Element.LIGHT.multiplierAgainst(Element.DARK), 0.01f)
        assertEquals(1.5f, Element.DARK.multiplierAgainst(Element.LIGHT), 0.01f)
        assertEquals(1.0f, Element.LIGHT.multiplierAgainst(Element.FIRE), 0.01f)
    }

    @Test
    fun passiveParserExtractsBonusesAccurately() {
        val bonuses = GameDatabase.parsePassiveBonuses(
            listOf(
                "Party characters' ATK +45%",
                "When battle begins, own skill gauge +100%",
                "Power flip damage +60%",
                "Party characters' skill damage +30%"
            )
        )
        assertEquals(45f, bonuses.atkPercent, 0.1f)
        assertEquals(100f, bonuses.startingSkillGauge, 0.1f)
        assertEquals(60f, bonuses.powerFlipPercent, 0.1f)
        assertEquals(30f, bonuses.skillDamagePercent, 0.1f)
    }

    @Test
    fun battleSimulationRunsAndActivatesSkill() {
        val alk = sampleChar("1", Element.FIRE, Role.SWORD, 450)
        val party = ComputedParty(
            name = "Test Party",
            leaderElement = Element.FIRE,
            leaderRole = Role.SWORD,
            slots = listOf(
                ComputedSlot(alk, OwnedUnit("1", 50), null, null, null, 3000, 900, 450, 100f)
            ),
            totalHp = 3000,
            totalAtk = 900,
            passives = PassiveBonuses(atkPercent = 50f)
        )
        val stage = StageDef(
            id = "test_stage",
            category = QuestCategory.STORY,
            chapterNumber = 1,
            title = "Test",
            subtitle = "Test",
            element = Element.WIND,
            difficultyLabel = "Normal",
            recommendedPower = 1000,
            staminaCost = 5,
            rewardBeads = 150,
            rewardMana = 500,
            rewardExp = 100,
            waves = listOf(
                listOf(EnemyTemplate("Wind Boss", Element.WIND, 1200, 50, 40f, isBoss = true))
            )
        )

        val engine = PinballBattleEngine(stage, party, autoMode = true)
        assertTrue(engine.skillSlots.first().isReady)
        assertTrue(engine.activateSkill(0))

        for (i in 0 until 240) {
            engine.step(0.016f)
            if (engine.outcome != BattleOutcome.ONGOING) break
        }
        assertTrue(engine.elapsedSeconds > 0f)
        assertTrue(engine.enemies.first().hp < 1200 || engine.outcome == BattleOutcome.VICTORY)
    }
}
