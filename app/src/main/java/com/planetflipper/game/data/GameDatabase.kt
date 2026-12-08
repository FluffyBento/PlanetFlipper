package com.planetflipper.game.data

import android.content.Context
import androidx.compose.ui.graphics.Color
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.InputStreamReader

class GameDatabase(
    val characters: List<CharacterDef>,
    val equipments: List<EquipmentDef>
) {
    private val charMap: Map<String, CharacterDef> = characters.associateBy { it.id }
    private val eqMap: Map<String, EquipmentDef> = equipments.associateBy { it.id }

    fun getCharacter(id: String?): CharacterDef? = if (id == null) null else charMap[id]
    fun getEquipment(id: String?): EquipmentDef? = if (id == null) null else eqMap[id]

    fun findByName(name: String): CharacterDef? =
        characters.firstOrNull { it.name.equals(name, ignoreCase = true) }

    val worlds: List<WorldChapterDef> by lazy { buildWorlds() }
    val bossStages: List<StageDef> by lazy { buildBossStages() }
    val kaleidoscopeStages: List<StageDef> by lazy { buildKaleidoscopeStages() }

    fun allStages(): List<StageDef> =
        worlds.flatMap { it.stages } + bossStages + kaleidoscopeStages

    fun getStage(stageId: String): StageDef? = allStages().firstOrNull { it.id == stageId }

    private fun buildWorlds(): List<WorldChapterDef> {
        val worldSpecs = listOf(
            WorldSpec(1, "Garden of the Sprites", "World Tree & Starview Village", Element.WIND, Color(0xFF1A3A2A), Color(0xFF69F0AE), "Viento Solas", "Wind Sprite Guardian",
                listOf("Stella" to "Welcome to Starview Village, Alk! The World Flipper is resonating—a portal has opened to the Garden of the Sprites!", "Alk" to "Everyone's counting on us. Let's bounce in and clear the way!")),
            WorldSpec(2, "Kingdom of Sand", "Dunes of the Mirage", Element.FIRE, Color(0xFF3E2214), Color(0xFFFF8A65), "Ignis Cryptkeeper", "Desert Sentinel",
                listOf("Light" to "Careful! The scorching winds here hide ancient golems beneath the sand.", "Alk" to "We've got Nimbus with us—nothing can stop this team!")),
            WorldSpec(3, "Endless Blue", "Azure Archipelago", Element.WATER, Color(0xFF102A43), Color(0xFF4FC3F7), "Tidal Kraken", "Abyssal Leviathan",
                listOf("Marina" to "Ahoy, landlubbers! Ready to ride the waves with the Crimson Blades?", "Stella" to "Sea monsters spotted ahead! Charge your Power Flips!")),
            WorldSpec(4, "Fang Canyon", "Land of the Beastfolk", Element.THUNDER, Color(0xFF362B10), Color(0xFFFFD740), "Whitetail", "Phantom Beast Sovereign",
                listOf("Nimbus" to "These canyons echo with fierce roars. Stay sharp!", "Light" to "Break its Weak Points before it unleashes a Thunder Burst!")),
            WorldSpec(5, "Mecha Metropolis", "Neon Skyline", Element.THUNDER, Color(0xFF14243B), Color(0xFF00E5FF), "The Administrator", "Core Mainframe",
                listOf("Stella" to "Detecting massive energy spikes across the steel towers!", "Alk" to "Time to overload its circuits with a Lv.3 Power Flip!")),
            WorldSpec(6, "Yamato", "Blossoms & Yokai", Element.DARK, Color(0xFF2B1336), Color(0xFFCE93D8), "Orochi", "Eight-Headed Calamity",
                listOf("Hanabi" to "Let's light up the night sky with some explosive fireworks!", "Stella" to "Orochi's heads are awakening—aim for the Weak Points!")),
            WorldSpec(7, "The Wastelands", "Ruins of Radiance", Element.LIGHT, Color(0xFF3A3516), Color(0xFFFFF59D), "Arch Guardian", "Celestial Warden",
                listOf("Light" to "I remember these shattered spires... Stay close, everyone.", "Alk" to "No matter the world, we'll forge a path forward!")),
            WorldSpec(8, "Realm of Ruin", "Abyssal Eclipse", Element.DARK, Color(0xFF240B29), Color(0xFFEA80FC), "Arch Accursed", "Demon Overlord",
                listOf("Stella" to "Dark miasma surrounds the World Flipper! Our Fever Gauge will be vital!", "Alk" to "Unleash everything we've learned!")),
            WorldSpec(9, "The Shifting City", "Labyrinth of Mirrors", Element.WATER, Color(0xFF0F2C38), Color(0xFF80DEEA), "Azure Queen", "Mirror Sovereign",
                listOf("Stella" to "Gravity shifts strangely inside these crystalline streets...", "Alk" to "Air Dash will keep us on target!")),
            WorldSpec(10, "Origin's End", "Edge of Starlight", Element.FIRE, Color(0xFF3D1318), Color(0xFFFF5252), "Flamewing Serpent", "Primordial Wyrm",
                listOf("Light" to "The threads of every world converge right here.", "Stella" to "One final push to stabilize the Starry Ark!")),
            WorldSpec(11, "The Brink of Ascension", "Celestial Spire", Element.LIGHT, Color(0xFF2B2D42), Color(0xFFFFE082), "Lightcrest Serpent", "Astral Dragon",
                listOf("Stella" to "The Starry Ark is ascending beyond the horizon!", "Alk" to "All worlds stand behind us—let's flip the stars!")),
            WorldSpec(12, "One Last Farewell", "Horizon of New Beginnings", Element.DARK, Color(0xFF141829), Color(0xFFB388FF), "Darkbane Serpent", "Eternity's End",
                listOf("Alk" to "Whatever awaits beyond this portal, our adventure will never fade!", "Stella" to "Together, as World Hoppers—launch!"))
        )

        return worldSpecs.map { spec ->
            val scale = 1f + (spec.number - 1) * 0.42f
            val stage1 = StageDef(
                id = "story_${spec.number}_1",
                category = QuestCategory.STORY,
                chapterNumber = spec.number,
                title = "${spec.number}-1: ${spec.title} Gate",
                subtitle = "Clear the dimensional scouting vanguard",
                element = spec.element,
                difficultyLabel = "Normal",
                recommendedPower = (1400 * scale).toInt(),
                staminaCost = 5,
                rewardBeads = 150,
                rewardMana = (450 * scale).toInt(),
                rewardExp = (120 * scale).toInt(),
                dialogueLines = spec.dialogue,
                waves = listOf(
                    listOf(
                        EnemyTemplate("${spec.element.displayName} Slime", spec.element, (900 * scale).toInt(), (45 * scale).toInt(), 24f),
                        EnemyTemplate("${spec.element.displayName} Wisp", spec.element, (850 * scale).toInt(), (45 * scale).toInt(), 24f),
                        EnemyTemplate("${spec.element.displayName} Slime", spec.element, (900 * scale).toInt(), (45 * scale).toInt(), 24f)
                    ),
                    listOf(
                        EnemyTemplate("${spec.element.displayName} Golem", spec.element, (1800 * scale).toInt(), (75 * scale).toInt(), 32f),
                        EnemyTemplate("${spec.element.displayName} Sentinel", spec.element, (1400 * scale).toInt(), (60 * scale).toInt(), 28f)
                    )
                )
            )
            val stage2 = StageDef(
                id = "story_${spec.number}_2",
                category = QuestCategory.STORY,
                chapterNumber = spec.number,
                title = "${spec.number}-2: Heart of ${spec.title}",
                subtitle = "Defeat the guardian elites",
                element = spec.element,
                difficultyLabel = "Normal",
                recommendedPower = (1800 * scale).toInt(),
                staminaCost = 7,
                rewardBeads = 150,
                rewardMana = (650 * scale).toInt(),
                rewardExp = (170 * scale).toInt(),
                waves = listOf(
                    listOf(
                        EnemyTemplate("Elite ${spec.element.displayName} Sprite", spec.element, (1300 * scale).toInt(), (65 * scale).toInt(), 26f),
                        EnemyTemplate("Elite ${spec.element.displayName} Sprite", spec.element, (1300 * scale).toInt(), (65 * scale).toInt(), 26f)
                    ),
                    listOf(
                        EnemyTemplate("${spec.title} Warden", spec.element, (3400 * scale).toInt(), (95 * scale).toInt(), 42f, isBoss = true, attackInterval = 5.5f, weakPointCount = 2)
                    )
                )
            )
            val orbId = (100000 + spec.number).toString()
            val stage3 = StageDef(
                id = "story_${spec.number}_3",
                category = QuestCategory.STORY,
                chapterNumber = spec.number,
                title = "${spec.number}-3: VS. ${spec.bossName}",
                subtitle = "${spec.bossTitle} • Chapter Boss",
                element = spec.element,
                difficultyLabel = "Boss",
                recommendedPower = (2300 * scale).toInt(),
                staminaCost = 10,
                rewardBeads = 300,
                rewardMana = (1200 * scale).toInt(),
                rewardExp = (280 * scale).toInt(),
                rewardEquipmentId = if (eqMap.containsKey(orbId)) orbId else null,
                dialogueLines = listOf(
                    "Stella" to "Warning! ${spec.bossName} (${spec.element.displayName}) detected ahead!",
                    "Alk" to "Watch for its Weak Points when it charges up!"
                ),
                waves = listOf(
                    listOf(
                        EnemyTemplate("Vanguard Drone", spec.element, (1400 * scale).toInt(), (60 * scale).toInt(), 25f),
                        EnemyTemplate("Vanguard Drone", spec.element, (1400 * scale).toInt(), (60 * scale).toInt(), 25f)
                    ),
                    listOf(
                        EnemyTemplate(spec.bossName, spec.element, (5600 * scale).toInt(), (115 * scale).toInt(), 52f, isBoss = true, attackInterval = 5.0f, weakPointCount = 3)
                    )
                )
            )
            WorldChapterDef(
                number = spec.number,
                title = spec.title,
                subtitle = spec.subtitle,
                themeColor = spec.themeColor,
                accentColor = spec.accentColor,
                stages = listOf(stage1, stage2, stage3)
            )
        }
    }

    private fun buildBossStages(): List<StageDef> {
        data class BossSpec(val key: String, val name: String, val element: Element, val baseHp: Int, val atk: Int, val equipHint: String?)
        val bosses = listOf(
            BossSpec("owl", "VS. Viento Solas", Element.WIND, 4800, 90, null),
            BossSpec("treant", "VS. Lightning Hollow", Element.THUNDER, 6200, 110, null),
            BossSpec("lich", "VS. Regitare, Undead Lord", Element.DARK, 7800, 130, null),
            BossSpec("totem", "VS. Ignis Cryptkeeper", Element.FIRE, 9000, 145, null),
            BossSpec("golem", "VS. Ancient Golem", Element.FIRE, 10800, 165, null),
            BossSpec("kraken", "VS. Tidal Kraken", Element.WATER, 12000, 180, null),
            BossSpec("crab", "VS. Hermit King", Element.WATER, 13500, 195, null),
            BossSpec("whitetail", "VS. Whitetail", Element.THUNDER, 15500, 215, null),
            BossSpec("admin", "VS. The Administrator", Element.LIGHT, 18000, 240, null),
            BossSpec("orochi", "VS. Orochi", Element.DARK, 22000, 270, null),
            BossSpec("dragon_fire", "Flamewing Serpent", Element.FIRE, 25000, 290, null),
            BossSpec("dragon_water", "Seafang Serpent", Element.WATER, 25000, 290, null),
            BossSpec("dragon_light", "Lightcrest Serpent", Element.LIGHT, 27000, 310, null),
            BossSpec("dragon_dark", "Darkbane Serpent", Element.DARK, 27000, 310, null)
        )

        val tiers = listOf(
            Triple("Adv", 1.0f, 10),
            Triple("Godly", 2.4f, 18)
        )

        val list = mutableListOf<StageDef>()
        bosses.forEachIndexed { idx, b ->
            tiers.forEach { (tierName, mult, stam) ->
                val hp = (b.baseHp * mult).toInt()
                val atk = (b.atk * (0.85f + mult * 0.35f)).toInt()
                val wpCount = if (tierName == "Godly") 3 else 2
                val dropEq = equipments.filter {
                    it.element.equals(b.element.displayName, ignoreCase = true) || it.element == "All"
                }.let { pool -> if (pool.isNotEmpty()) pool[(idx * 7 + if (tierName == "Godly") 3 else 0) % pool.size].id else null }

                list += StageDef(
                    id = "boss_${b.key}_${tierName.lowercase()}",
                    category = QuestCategory.BOSS,
                    chapterNumber = idx + 1,
                    title = "${b.name} [$tierName]",
                    subtitle = "${b.element.displayName} Boss Raid • Break Weak Points!",
                    element = b.element,
                    difficultyLabel = tierName,
                    recommendedPower = (hp / 2.2f).toInt(),
                    staminaCost = stam,
                    rewardBeads = if (tierName == "Godly") 300 else 150,
                    rewardMana = if (tierName == "Godly") 3200 else 1400,
                    rewardExp = if (tierName == "Godly") 650 else 300,
                    rewardEquipmentId = dropEq,
                    waves = listOf(
                        listOf(
                            EnemyTemplate(b.name.removePrefix("VS. "), b.element, hp, atk, 56f, isBoss = true, attackInterval = if (tierName == "Godly") 4.2f else 5.2f, weakPointCount = wpCount)
                        )
                    )
                )
            }
        }
        return list
    }

    private fun buildKaleidoscopeStages(): List<StageDef> {
        return Element.entries.mapIndexed { idx, el ->
            StageDef(
                id = "kaleido_${el.name.lowercase()}",
                category = QuestCategory.KALEIDOSCOPE,
                chapterNumber = idx + 1,
                title = "Kaleidoscope: ${el.displayName} Trial",
                subtitle = "Farm Mana & ${el.displayName} Upgrade Power",
                element = el,
                difficultyLabel = "Farming",
                recommendedPower = 2600,
                staminaCost = 8,
                rewardBeads = 100,
                rewardMana = 4500,
                rewardExp = 400,
                waves = listOf(
                    listOf(
                        EnemyTemplate("${el.displayName} Crystal", el, 1800, 60, 28f),
                        EnemyTemplate("${el.displayName} Crystal", el, 1800, 60, 28f),
                        EnemyTemplate("${el.displayName} Crystal", el, 1800, 60, 28f)
                    ),
                    listOf(
                        EnemyTemplate("${el.displayName} Prism Core", el, 5500, 120, 44f, isBoss = true, attackInterval = 5.0f, weakPointCount = 2)
                    )
                )
            )
        }
    }

    private data class WorldSpec(
        val number: Int,
        val title: String,
        val subtitle: String,
        val element: Element,
        val themeColor: Color,
        val accentColor: Color,
        val bossName: String,
        val bossTitle: String,
        val dialogue: List<Pair<String, String>>
    )

    companion object {
        fun load(context: Context): GameDatabase {
            val gson = Gson()
            val rawChars: List<RawChar> = context.assets.open("characters.json").use { stream ->
                InputStreamReader(stream, Charsets.UTF_8).use { reader ->
                    gson.fromJson(reader, object : TypeToken<List<RawChar>>() {}.type)
                }
            }
            val rawEqs: List<RawEq> = context.assets.open("equipments.json").use { stream ->
                InputStreamReader(stream, Charsets.UTF_8).use { reader ->
                    gson.fromJson(reader, object : TypeToken<List<RawEq>>() {}.type)
                }
            }

            val chars = rawChars.map {
                CharacterDef(
                    id = it.id,
                    nick = it.nick.orEmpty(),
                    name = it.name,
                    title = it.title.orEmpty(),
                    bio = it.bio.orEmpty(),
                    va = it.va.orEmpty(),
                    element = Element.fromString(it.element),
                    rarity = it.rarity.coerceIn(1, 5),
                    role = Role.fromString(it.role),
                    stance = it.stance.orEmpty(),
                    race = it.race.orEmpty(),
                    gender = it.gender.orEmpty(),
                    maxHp = it.maxHp.coerceAtLeast(500),
                    maxAtk = it.maxAtk.coerceAtLeast(100),
                    skillName = it.skillName.ifBlank { "Star Burst" },
                    skillDesc = it.skillDesc.ifBlank { "Deals elemental damage to nearby enemies." },
                    skillIcon = it.skillIcon.ifBlank { "atk_surround" },
                    skillWait = it.skillWait.coerceIn(220, 750),
                    leaderName = it.leaderName.ifBlank { "Leader Aura" },
                    leaderDesc = it.leaderDesc.ifBlank { "Increases party ATK." },
                    abilities = it.abilities ?: emptyList()
                )
            }.sortedWith(compareByDescending<CharacterDef> { it.rarity }.thenBy { it.name })

            val eqs = rawEqs.map {
                EquipmentDef(
                    id = it.id,
                    nick = it.nick.orEmpty(),
                    name = it.name,
                    desc = it.desc.orEmpty(),
                    element = it.element.ifBlank { "All" },
                    rarity = it.rarity.coerceIn(1, 5),
                    maxHp = it.maxHp.coerceAtLeast(20),
                    maxAtk = it.maxAtk.coerceAtLeast(10),
                    weaponSkill = it.weaponSkill.orEmpty(),
                    abilitySoul = it.abilitySoul.orEmpty()
                )
            }.sortedWith(compareByDescending<EquipmentDef> { it.rarity }.thenBy { it.name })

            return GameDatabase(chars, eqs)
        }

        fun parsePassiveBonuses(textLines: List<String>): PassiveBonuses {
            var atk = 0f
            var hp = 0f
            var skill = 0f
            var pf = 0f
            var direct = 0f
            var fever = 0f
            var startGauge = 0f

            val regex = Regex("\\+(\\d+(?:\\.\\d+)?)%")
            for (line in textLines) {
                val lower = line.lowercase()
                val matches = regex.findAll(line).toList()
                val pct = matches.firstOrNull()?.groupValues?.get(1)?.toFloatOrNull() ?: continue
                when {
                    lower.contains("skill gauge") && (lower.contains("begins") || lower.contains("start")) ->
                        startGauge += pct
                    lower.contains("power flip damage") -> pf += pct
                    lower.contains("skill damage") -> skill += pct
                    lower.contains("direct attack") -> direct += pct
                    lower.contains("fever") -> fever += pct
                    lower.contains("hp") -> hp += pct
                    lower.contains("atk") -> atk += pct
                }
            }
            return PassiveBonuses(
                atkPercent = atk.coerceAtMost(300f),
                hpPercent = hp.coerceAtMost(200f),
                skillDamagePercent = skill.coerceAtMost(350f),
                powerFlipPercent = pf.coerceAtMost(350f),
                directAttackPercent = direct.coerceAtMost(250f),
                feverGainPercent = fever.coerceAtMost(150f),
                startingSkillGauge = startGauge.coerceAtMost(100f)
            )
        }
    }

    private data class RawChar(
        val id: String,
        val nick: String?,
        val name: String,
        val title: String?,
        val bio: String?,
        val va: String?,
        val element: String?,
        val rarity: Int,
        val role: String?,
        val stance: String?,
        val race: String?,
        val gender: String?,
        val maxHp: Int,
        val maxAtk: Int,
        val skillName: String,
        val skillDesc: String,
        val skillIcon: String,
        val skillWait: Int,
        val leaderName: String,
        val leaderDesc: String,
        val abilities: List<String>?
    )

    private data class RawEq(
        val id: String,
        val nick: String?,
        val name: String,
        val desc: String?,
        val element: String,
        val rarity: Int,
        val maxHp: Int,
        val maxAtk: Int,
        val weaponSkill: String?,
        val abilitySoul: String?
    )
}
