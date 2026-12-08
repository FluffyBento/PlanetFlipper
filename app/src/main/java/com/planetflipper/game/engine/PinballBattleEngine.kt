package com.planetflipper.game.engine

import com.planetflipper.game.data.CharacterDef
import com.planetflipper.game.data.ComputedParty
import com.planetflipper.game.data.Element
import com.planetflipper.game.data.Role
import com.planetflipper.game.data.StageDef
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

data class Vec2(var x: Float, var y: Float)

enum class BattleOutcome {
    ONGOING, VICTORY, DEFEAT
}

enum class EngineEvent {
    FLIP, DASH, BUMPER, HIT_NORMAL, HIT_WEAK, POWER_FLIP_1, POWER_FLIP_2, POWER_FLIP_3, SKILL, FEVER, BREAK_DOWN
}

data class ActiveBall(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float,
    val isMainParty: Boolean,
    val element: Element,
    var ttl: Float = Float.POSITIVE_INFINITY,
    val trail: MutableList<Vec2> = mutableListOf()
)

data class BattleEnemy(
    val id: Int,
    val name: String,
    val element: Element,
    val maxHp: Int,
    var hp: Int,
    val atk: Int,
    val radius: Float,
    val isBoss: Boolean,
    var x: Float,
    var y: Float,
    var baseX: Float,
    var baseY: Float,
    var attackTimer: Float,
    val attackInterval: Float,
    val weakPointCount: Int,
    var downTimer: Float = 0f,
    var hitFlash: Float = 0f,
    var movePhase: Float = 0f
)

data class WeakPointOrb(
    val enemyId: Int,
    var x: Float,
    var y: Float,
    val radius: Float = 18f,
    var hp: Int = 2,
    val angleOffset: Float
)

data class BoardBumper(
    val x: Float,
    val y: Float,
    val radius: Float,
    val isFeverOnly: Boolean = false,
    var pulse: Float = 0f
)

data class FeverOrb(
    var x: Float,
    var y: Float,
    val radius: Float = 13f
)

data class DamagePopup(
    val text: String,
    var x: Float,
    var y: Float,
    var vy: Float = -55f,
    var life: Float = 0.85f,
    val isCritOrWeak: Boolean = false,
    val isHeal: Boolean = false,
    val colorHex: Long = 0xFFFFFFFFL
)

data class VisualEffect(
    val kind: EffectKind,
    val x: Float,
    val y: Float,
    val endX: Float = x,
    val endY: Float = y,
    val radius: Float = 60f,
    val colorHex: Long,
    var life: Float,
    val maxLife: Float
)

enum class EffectKind {
    RING, SLASH_ARC, LASER_BEAM, STAR_BURST, VORTEX
}

data class SkillSlotState(
    val slotIndex: Int,
    val main: CharacterDef,
    val unison: CharacterDef?,
    val skillWait: Float,
    var gauge: Float,
    var atkContribution: Int
) {
    val isReady: Boolean get() = gauge >= skillWait
    val progress: Float get() = (gauge / skillWait).coerceIn(0f, 1f)
}

data class SkillCutIn(
    val charName: String,
    val skillName: String,
    val element: Element,
    var timer: Float = 1.35f
)

class PinballBattleEngine(
    val stage: StageDef,
    val party: ComputedParty,
    var autoMode: Boolean = false
) {
    companion object {
        const val BOARD_W = 540f
        const val BOARD_H = 960f
        const val GRAVITY = 720f
        const val FLIPPER_Y = 826f
        const val LEFT_PIVOT_X = 148f
        const val RIGHT_PIVOT_X = 392f
        const val FLIPPER_LEN = 96f
    }

    var outcome: BattleOutcome = BattleOutcome.ONGOING
        private set
    var elapsedSeconds: Float = 0f
        private set

    val maxPartyHp: Int = party.totalHp.coerceAtLeast(500)
    var partyHp: Int = maxPartyHp
        private set

    var comboCount: Int = 0
        private set
    var maxCombo: Int = 0
        private set

    val powerFlipLevel: Int
        get() = when {
            comboCount >= 39 -> 3
            comboCount >= 15 -> 2
            comboCount >= 9 -> 1
            else -> 0
        }

    var feverGauge: Float = 0f
        private set
    var feverTimer: Float = 0f
        private set
    val isFeverActive: Boolean get() = feverTimer > 0f

    // Active Buff timers
    var atkBuffTimer: Float = 0f
    var atkBuffBonus: Float = 0f
    var skillBuffTimer: Float = 0f
    var skillBuffBonus: Float = 0f
    var pierceTimer: Float = 0f
    var levitateTimer: Float = 0f
    var dashCooldown: Float = 0f
    var canAirDash: Boolean = true
    var screenShake: Float = 0f

    // Flipper state
    var leftFlipperPressed: Boolean = false
    var rightFlipperPressed: Boolean = false
    var leftFlipperAngle: Float = 27f
    var rightFlipperAngle: Float = 153f
    private var leftPrevAngle: Float = 27f
    private var rightPrevAngle: Float = 153f

    // Wave state
    var currentWaveIndex: Int = 0
        private set
    val totalWaves: Int = stage.waves.size.coerceAtLeast(1)
    private var waveTransitionTimer: Float = 0f

    // Entities
    val mainBall = ActiveBall(
        x = BOARD_W / 2f,
        y = 700f,
        vx = (Random.nextFloat() - 0.5f) * 140f,
        vy = -660f,
        radius = 19f,
        isMainParty = true,
        element = party.leaderElement
    )
    val multiballs = mutableListOf<ActiveBall>()
    val enemies = mutableListOf<BattleEnemy>()
    val weakPoints = mutableListOf<WeakPointOrb>()
    val bumpers = mutableListOf<BoardBumper>()
    val feverOrbs = mutableListOf<FeverOrb>()
    val popups = mutableListOf<DamagePopup>()
    val effects = mutableListOf<VisualEffect>()
    var activeCutIn: SkillCutIn? = null
        private set

    val skillSlots: List<SkillSlotState> = party.slots.mapIndexed { idx, slot ->
        val wait = slot.skillWait.toFloat().coerceAtLeast(200f)
        val initial = (wait * (slot.startingGauge / 100f)).coerceIn(0f, wait)
        SkillSlotState(
            slotIndex = idx,
            main = slot.main,
            unison = slot.unison,
            skillWait = wait,
            gauge = initial,
            atkContribution = slot.atk
        )
    }

    val pendingEvents = mutableListOf<EngineEvent>()
    private var enemyIdCounter = 1
    private var homingFistTargetId: Int? = null
    private var homingFistTimer: Float = 0f
    private var enemyHitCooldowns = mutableMapOf<Int, Float>()

    init {
        setupBumpers()
        spawnWave(0)
    }

    private fun setupBumpers() {
        bumpers.clear()
        bumpers += BoardBumper(115f, 340f, 22f)
        bumpers += BoardBumper(425f, 340f, 22f)
        bumpers += BoardBumper(270f, 125f, 20f)
        bumpers += BoardBumper(95f, 520f, 18f)
        bumpers += BoardBumper(445f, 520f, 18f)
        // Fever-only bonus bumpers
        bumpers += BoardBumper(190f, 445f, 20f, isFeverOnly = true)
        bumpers += BoardBumper(350f, 445f, 20f, isFeverOnly = true)
    }

    private fun spawnWave(waveIdx: Int) {
        enemies.clear()
        weakPoints.clear()
        val templates = stage.waves.getOrNull(waveIdx) ?: return
        val count = templates.size
        templates.forEachIndexed { i, tpl ->
            val spacing = BOARD_W / (count + 1)
            val ex = spacing * (i + 1)
            val ey = if (tpl.isBoss) 235f else 220f + (i % 2) * 80f
            enemies += BattleEnemy(
                id = enemyIdCounter++,
                name = tpl.name,
                element = tpl.element,
                maxHp = tpl.maxHp,
                hp = tpl.maxHp,
                atk = tpl.atk,
                radius = tpl.radius,
                isBoss = tpl.isBoss,
                x = ex,
                y = ey,
                baseX = ex,
                baseY = ey,
                attackTimer = tpl.attackInterval,
                attackInterval = tpl.attackInterval,
                weakPointCount = tpl.weakPointCount,
                movePhase = i * 1.4f
            )
        }
    }

    fun triggerAirDash(targetX: Float? = null, targetY: Float? = null) {
        if (outcome != BattleOutcome.ONGOING) return
        if (!canAirDash && dashCooldown > 0f) return
        val nearest = enemies.filter { it.hp > 0 }.minByOrNull { hypot(it.x - mainBall.x, it.y - mainBall.y) }
        val tx = nearest?.x ?: targetX ?: (BOARD_W / 2f)
        val ty = nearest?.y ?: targetY ?: 220f
        val dx = tx - mainBall.x
        val dy = ty - mainBall.y
        val dist = hypot(dx, dy).coerceAtLeast(1f)
        val speed = 760f
        mainBall.vx = (dx / dist) * speed
        mainBall.vy = (dy / dist) * speed
        canAirDash = false
        dashCooldown = 0.45f
        effects += VisualEffect(EffectKind.RING, mainBall.x, mainBall.y, radius = 38f, colorHex = 0xFF40C4FFL, life = 0.25f, maxLife = 0.25f)
        pendingEvents += EngineEvent.DASH
    }

    fun activateSkill(slotIndex: Int): Boolean {
        if (outcome != BattleOutcome.ONGOING) return false
        val slot = skillSlots.getOrNull(slotIndex) ?: return false
        if (!slot.isReady) return false
        slot.gauge = 0f

        activeCutIn = SkillCutIn(slot.main.name, slot.main.skillName, slot.main.element)
        pendingEvents += EngineEvent.SKILL
        screenShake = 8f

        executeCharacterSkill(slot.main, slot, 1.0f)
        if (slot.unison != null) {
            executeCharacterSkill(slot.unison, slot, 0.78f)
        }
        return true
    }

    private fun executeCharacterSkill(ch: CharacterDef, slot: SkillSlotState, scale: Float) {
        val icon = ch.skillIcon.lowercase()
        val desc = ch.skillDesc.lowercase()
        val skillDamageMult = 1f + (party.passives.skillDamagePercent + if (skillBuffTimer > 0f) skillBuffBonus else 0f) / 100f
        val atkMult = 1f + (party.passives.atkPercent + if (atkBuffTimer > 0f) atkBuffBonus else 0f) / 100f
        val basePower = (party.totalAtk * 1.45f + slot.atkContribution * 1.2f) * atkMult * skillDamageMult * scale

        if (icon.contains("multi") || desc.contains("multiball") || desc.contains("crimson blades")) {
            val spawnCount = if (scale >= 0.9f) 2 else 1
            repeat(spawnCount) { idx ->
                multiballs += ActiveBall(
                    x = mainBall.x + (idx - 0.5f) * 24f,
                    y = (mainBall.y - 25f).coerceIn(140f, 750f),
                    vx = (if (idx % 2 == 0) -1f else 1f) * (260f + Random.nextFloat() * 140f),
                    vy = -520f,
                    radius = 12f,
                    isMainParty = false,
                    element = ch.element,
                    ttl = 12f
                )
            }
            popups += DamagePopup("MULTIBALL!", mainBall.x, mainBall.y - 30f, colorHex = 0xFFFFD740L)
        }

        if (icon.contains("heal") || icon.contains("regene") || desc.contains("restores") || desc.contains("hp")) {
            val healAmt = (maxPartyHp * 0.18f * scale).toInt().coerceAtLeast(120)
            partyHp = (partyHp + healAmt).coerceAtMost(maxPartyHp)
            popups += DamagePopup("+$healAmt HP", mainBall.x, mainBall.y - 20f, isHeal = true, colorHex = 0xFF69F0AEL)
            effects += VisualEffect(EffectKind.RING, mainBall.x, mainBall.y, radius = 90f, colorHex = 0xFF69F0AEL, life = 0.4f, maxLife = 0.4f)
        }

        if (icon.contains("str_up") || desc.contains("attack") || desc.contains("skill damage")) {
            atkBuffTimer = max(atkBuffTimer, 10f)
            atkBuffBonus = max(atkBuffBonus, 45f)
            if (desc.contains("skill damage")) {
                skillBuffTimer = max(skillBuffTimer, 10f)
                skillBuffBonus = max(skillBuffBonus, 40f)
            }
            popups += DamagePopup("ATK UP!", mainBall.x, mainBall.y - 46f, colorHex = 0xFFFF8A65L)
        }

        if (icon.contains("penet") || desc.contains("pierce")) {
            pierceTimer = max(pierceTimer, 7f)
            popups += DamagePopup("PIERCE!", mainBall.x, mainBall.y - 46f, colorHex = 0xFF80DEEA)
        }

        if (icon.contains("float") || desc.contains("levitate")) {
            levitateTimer = max(levitateTimer, 8f)
            popups += DamagePopup("LEVITATE!", mainBall.x, mainBall.y - 46f, colorHex = 0xFFB9F6CAL)
        }

        if (icon.contains("fever") || desc.contains("fever")) {
            addFever(32f * scale)
        }

        // Offensive impact
        val colorHex = elementHex(ch.element)
        when {
            icon.contains("field") || icon.contains("all_direction") || icon.contains("surround") -> {
                val centerX = if (icon.contains("field")) BOARD_W / 2f else mainBall.x
                val centerY = if (icon.contains("field")) 280f else mainBall.y
                val radius = if (icon.contains("field")) 340f else 220f
                effects += VisualEffect(EffectKind.STAR_BURST, centerX, centerY, radius = radius, colorHex = colorHex, life = 0.45f, maxLife = 0.45f)
                enemies.filter { it.hp > 0 }.forEach { e ->
                    if (icon.contains("field") || hypot(e.x - centerX, e.y - centerY) <= radius + e.radius) {
                        damageEnemy(e, basePower * 2.1f, ch.element, comboGain = 3)
                    }
                }
                damageWeakPointsAround(centerX, centerY, radius)
            }
            icon.contains("front") || icon.contains("four_ranges") -> {
                // Upward piercing laser beam(s)
                effects += VisualEffect(EffectKind.LASER_BEAM, mainBall.x, mainBall.y, mainBall.x, 40f, radius = 34f, colorHex = colorHex, life = 0.4f, maxLife = 0.4f)
                enemies.filter { it.hp > 0 }.forEach { e ->
                    if (kotlin.math.abs(e.x - mainBall.x) <= e.radius + 70f && e.y <= mainBall.y + 40f) {
                        damageEnemy(e, basePower * 2.5f, ch.element, comboGain = 4)
                    }
                }
                damageWeakPointsAround(mainBall.x, 240f, 140f)
            }
            else -> {
                // Nearest target lunge / burst
                val target = enemies.filter { it.hp > 0 }.minByOrNull { hypot(it.x - mainBall.x, it.y - mainBall.y) }
                if (target != null) {
                    val dx = target.x - mainBall.x
                    val dy = target.y - mainBall.y
                    val d = hypot(dx, dy).coerceAtLeast(1f)
                    mainBall.vx = (dx / d) * 650f
                    mainBall.vy = (dy / d) * 650f
                    effects += VisualEffect(EffectKind.SLASH_ARC, target.x, target.y, radius = 110f, colorHex = colorHex, life = 0.35f, maxLife = 0.35f)
                    damageEnemy(target, basePower * 2.6f, ch.element, comboGain = 5)
                    damageWeakPointsAround(target.x, target.y, 120f)
                }
            }
        }
    }

    fun step(rawDt: Float, speedMultiplier: Float = 1f) {
        if (outcome != BattleOutcome.ONGOING) return
        val dt = (rawDt * speedMultiplier).coerceAtMost(0.033f)
        elapsedSeconds += dt

        // Update timers
        if (dashCooldown > 0f) dashCooldown = (dashCooldown - dt).coerceAtLeast(0f)
        if (atkBuffTimer > 0f) atkBuffTimer = (atkBuffTimer - dt).coerceAtLeast(0f)
        if (skillBuffTimer > 0f) skillBuffTimer = (skillBuffTimer - dt).coerceAtLeast(0f)
        if (pierceTimer > 0f) pierceTimer = (pierceTimer - dt).coerceAtLeast(0f)
        if (levitateTimer > 0f) levitateTimer = (levitateTimer - dt).coerceAtLeast(0f)
        if (screenShake > 0f) screenShake = (screenShake - dt * 28f).coerceAtLeast(0f)
        if (homingFistTimer > 0f) homingFistTimer = (homingFistTimer - dt).coerceAtLeast(0f)
        activeCutIn?.let {
            it.timer -= dt
            if (it.timer <= 0f) activeCutIn = null
        }

        // Decay hit cooldowns
        val iter = enemyHitCooldowns.iterator()
        while (iter.hasNext()) {
            val entry = iter.next()
            val rem = entry.value - dt
            if (rem <= 0f) iter.remove() else entry.setValue(rem)
        }

        // Fever timer
        if (feverTimer > 0f) {
            feverTimer = (feverTimer - dt).coerceAtLeast(0f)
            if (feverTimer <= 0f) {
                feverOrbs.clear()
            }
        }

        // Auto-Battle AI
        if (autoMode) {
            runAutoAi()
        }

        // Update Flippers
        leftPrevAngle = leftFlipperAngle
        rightPrevAngle = rightFlipperAngle
        val leftTarget = if (leftFlipperPressed) -34f else 27f
        val rightTarget = if (rightFlipperPressed) 214f else 153f
        leftFlipperAngle = moveToward(leftFlipperAngle, leftTarget, 680f * dt)
        rightFlipperAngle = moveToward(rightFlipperAngle, rightTarget, 680f * dt)

        // Wave transition check
        if (waveTransitionTimer > 0f) {
            waveTransitionTimer -= dt
            if (waveTransitionTimer <= 0f) {
                currentWaveIndex++
                if (currentWaveIndex >= totalWaves) {
                    outcome = BattleOutcome.VICTORY
                    return
                } else {
                    spawnWave(currentWaveIndex)
                    popups += DamagePopup("WAVE ${currentWaveIndex + 1}!", BOARD_W / 2f, 340f, colorHex = 0xFFFFD740L)
                }
            }
        }

        // Update enemies & weak points
        updateEnemies(dt)

        // Update Balls
        updateBall(mainBall, dt, isMain = true)
        val mbIter = multiballs.iterator()
        while (mbIter.hasNext()) {
            val mb = mbIter.next()
            mb.ttl -= dt
            if (mb.ttl <= 0f) {
                mbIter.remove()
            } else {
                updateBall(mb, dt, isMain = false)
            }
        }

        // Update bumpers, popups, effects
        bumpers.forEach { if (it.pulse > 0f) it.pulse = (it.pulse - dt * 4f).coerceAtLeast(0f) }

        val popIter = popups.iterator()
        while (popIter.hasNext()) {
            val p = popIter.next()
            p.y += p.vy * dt
            p.life -= dt
            if (p.life <= 0f) popIter.remove()
        }

        val fxIter = effects.iterator()
        while (fxIter.hasNext()) {
            val fx = fxIter.next()
            fx.life -= dt
            if (fx.life <= 0f) fxIter.remove()
        }

        // Check wave clear
        if (waveTransitionTimer <= 0f && enemies.isNotEmpty() && enemies.all { it.hp <= 0 }) {
            if (currentWaveIndex + 1 >= totalWaves) {
                outcome = BattleOutcome.VICTORY
            } else {
                waveTransitionTimer = 0.75f
            }
        }
    }

    private fun runAutoAi() {
        val bx = mainBall.x
        val by = mainBall.y
        leftFlipperPressed = by > 730f && bx < BOARD_W * 0.52f && mainBall.vy > 0f
        rightFlipperPressed = by > 730f && bx >= BOARD_W * 0.48f && mainBall.vy > 0f

        if (canAirDash && dashCooldown <= 0f && by > 390f && by < 690f && mainBall.vy > 90f && enemies.any { it.hp > 0 }) {
            triggerAirDash()
        }

        for (slot in skillSlots) {
            if (slot.isReady && enemies.any { it.hp > 0 }) {
                activateSkill(slot.slotIndex)
                break
            }
        }
    }

    private fun updateEnemies(dt: Float) {
        weakPoints.clear()
        for (e in enemies) {
            if (e.hp <= 0) continue
            if (e.hitFlash > 0f) e.hitFlash = (e.hitFlash - dt * 6f).coerceAtLeast(0f)

            if (e.downTimer > 0f) {
                e.downTimer = (e.downTimer - dt).coerceAtLeast(0f)
                continue
            }

            if (e.isBoss) {
                e.movePhase += dt * 1.1f
                e.x = e.baseX + sin(e.movePhase) * 62f
                e.y = e.baseY + cos(e.movePhase * 0.7f) * 16f
            }

            e.attackTimer -= dt
            if (e.isBoss && e.weakPointCount > 0 && e.attackTimer <= 2.2f && e.attackTimer > 0f) {
                for (w in 0 until e.weakPointCount) {
                    val ang = elapsedSeconds * 1.8f + w * (2f * PI.toFloat() / e.weakPointCount)
                    weakPoints += WeakPointOrb(
                        enemyId = e.id,
                        x = e.x + cos(ang) * (e.radius + 32f),
                        y = e.y + sin(ang) * (e.radius + 32f),
                        angleOffset = ang
                    )
                }
            }

            if (e.attackTimer <= 0f) {
                e.attackTimer = e.attackInterval
                val dmg = e.atk
                partyHp = (partyHp - dmg).coerceAtLeast(0)
                screenShake = 9f
                popups += DamagePopup("-$dmg", BOARD_W / 2f, 770f, colorHex = 0xFFFF5252L)
                effects += VisualEffect(EffectKind.RING, e.x, e.y, radius = 140f, colorHex = 0xFFFF5252L, life = 0.35f, maxLife = 0.35f)
                if (partyHp <= 0) {
                    outcome = BattleOutcome.DEFEAT
                }
            }
        }
    }

    private fun updateBall(ball: ActiveBall, dt: Float, isMain: Boolean) {
        // Record trail
        ball.trail += Vec2(ball.x, ball.y)
        if (ball.trail.size > (if (isMain) 10 else 6)) {
            ball.trail.removeAt(0)
        }

        // Fist homing power flip override
        if (isMain && homingFistTimer > 0f && homingFistTargetId != null) {
            val target = enemies.firstOrNull { it.id == homingFistTargetId && it.hp > 0 }
            if (target != null) {
                val dx = target.x - ball.x
                val dy = target.y - ball.y
                val d = hypot(dx, dy).coerceAtLeast(1f)
                ball.vx = (dx / d) * 920f
                ball.vy = (dy / d) * 920f
            } else {
                homingFistTimer = 0f
            }
        } else {
            val grav = if (isMain && levitateTimer > 0f) GRAVITY * 0.42f else GRAVITY
            ball.vy += grav * dt
        }

        // Clamp speed
        val maxSpeed = 1050f
        val spd = hypot(ball.vx, ball.vy)
        if (spd > maxSpeed) {
            ball.vx = (ball.vx / spd) * maxSpeed
            ball.vy = (ball.vy / spd) * maxSpeed
        }

        val prevX = ball.x
        val prevY = ball.y
        ball.x += ball.vx * dt
        ball.y += ball.vy * dt

        if (isMain) {
            val distMoved = hypot(ball.x - prevX, ball.y - prevY)
            chargeAllSkills(distMoved * 0.055f)
        }

        // Walls
        val leftWall = 18f + ball.radius
        val rightWall = BOARD_W - 18f - ball.radius
        val topWall = 56f + ball.radius
        if (ball.x < leftWall) {
            ball.x = leftWall
            ball.vx = kotlin.math.abs(ball.vx) * 0.88f
        } else if (ball.x > rightWall) {
            ball.x = rightWall
            ball.vx = -kotlin.math.abs(ball.vx) * 0.88f
        }
        if (ball.y < topWall) {
            ball.y = topWall
            ball.vy = kotlin.math.abs(ball.vy) * 0.88f
        }

        // Top corner chamfers so ball never sticks
        collideSegment(ball, 18f, 130f, 95f, 56f, bounce = 0.9f)
        collideSegment(ball, BOARD_W - 18f, 130f, BOARD_W - 95f, 56f, bounce = 0.9f)

        // Bottom angled guide ramps leading onto flippers
        collideSegment(ball, 18f, 700f, 145f, FLIPPER_Y - 2f, bounce = 0.72f)
        collideSegment(ball, BOARD_W - 18f, 700f, BOARD_W - 145f, FLIPPER_Y - 2f, bounce = 0.72f)

        // Flipper collisions
        val hitLeft = collideFlipper(ball, LEFT_PIVOT_X, FLIPPER_Y, leftFlipperAngle, leftPrevAngle, isLeft = true)
        val hitRight = collideFlipper(ball, RIGHT_PIVOT_X, FLIPPER_Y, rightFlipperAngle, rightPrevAngle, isLeft = false)
        if (isMain && (hitLeft || hitRight)) {
            canAirDash = true
            val pfLvl = powerFlipLevel
            if (pfLvl > 0) {
                triggerPowerFlip(pfLvl)
            }
            comboCount = 0
        }

        // Bumper collisions
        for (b in bumpers) {
            if (b.isFeverOnly && !isFeverActive) continue
            val dx = ball.x - b.x
            val dy = ball.y - b.y
            val dist = hypot(dx, dy)
            val minD = ball.radius + b.radius
            if (dist < minD && dist > 0.001f) {
                val nx = dx / dist
                val ny = dy / dist
                ball.x = b.x + nx * minD
                ball.y = b.y + ny * minD
                val speed = max(hypot(ball.vx, ball.vy), 540f).coerceAtMost(820f)
                ball.vx = nx * speed
                ball.vy = ny * speed
                b.pulse = 1f
                comboCount++
                if (comboCount > maxCombo) maxCombo = comboCount
                chargeAllSkills(if (isFeverActive) 18f else 11f)
                addFever(if (b.isFeverOnly) 7f else 3.5f)
                if (isMain) pendingEvents += EngineEvent.BUMPER
            }
        }

        // Fever Star Orbs pickup
        val orbIter = feverOrbs.iterator()
        while (orbIter.hasNext()) {
            val orb = orbIter.next()
            if (hypot(ball.x - orb.x, ball.y - orb.y) <= ball.radius + orb.radius) {
                orbIter.remove()
                comboCount += 2
                if (comboCount > maxCombo) maxCombo = comboCount
                chargeAllSkills(14f)
                val heal = (maxPartyHp * 0.02f).toInt().coerceAtLeast(25)
                partyHp = (partyHp + heal).coerceAtMost(maxPartyHp)
                popups += DamagePopup("STAR +2", orb.x, orb.y, colorHex = 0xFFFFD740L)
            }
        }

        // Weak Point collisions
        val wpIter = weakPoints.iterator()
        while (wpIter.hasNext()) {
            val wp = wpIter.next()
            if (hypot(ball.x - wp.x, ball.y - wp.y) <= ball.radius + wp.radius) {
                wpIter.remove()
                val parent = enemies.firstOrNull { it.id == wp.enemyId && it.hp > 0 }
                if (parent != null) {
                    parent.downTimer = 5.5f
                    parent.attackTimer = parent.attackInterval
                    popups += DamagePopup("WEAK BREAK!!", parent.x, parent.y - 40f, isCritOrWeak = true, colorHex = 0xFF40C4FFL)
                    effects += VisualEffect(EffectKind.STAR_BURST, parent.x, parent.y, radius = 140f, colorHex = 0xFF40C4FFL, life = 0.45f, maxLife = 0.45f)
                    pendingEvents += EngineEvent.BREAK_DOWN
                    screenShake = 10f
                }
                break
            }
        }

        // Enemy collisions
        for (e in enemies) {
            if (e.hp <= 0) continue
            val dx = ball.x - e.x
            val dy = ball.y - e.y
            val dist = hypot(dx, dy)
            val minD = ball.radius + e.radius
            if (dist < minD && dist > 0.001f) {
                if (!(isMain && pierceTimer > 0f)) {
                    val nx = dx / dist
                    val ny = dy / dist
                    ball.x = e.x + nx * minD
                    ball.y = e.y + ny * minD
                    val dot = ball.vx * nx + ball.vy * ny
                    if (dot < 0f) {
                        ball.vx -= 1.85f * dot * nx
                        ball.vy -= 1.85f * dot * ny
                        val postSpd = hypot(ball.vx, ball.vy)
                        if (postSpd < 360f) {
                            ball.vx = nx * 420f
                            ball.vy = ny * 420f
                        }
                    }
                }

                if (!enemyHitCooldowns.containsKey(e.id)) {
                    enemyHitCooldowns[e.id] = if (isMain) 0.11f else 0.16f
                    val atkMult = 1f + (party.passives.atkPercent + party.passives.directAttackPercent + if (atkBuffTimer > 0f) atkBuffBonus else 0f) / 100f
                    val raw = party.totalAtk * (if (isMain) 0.65f else 0.35f) * atkMult
                    damageEnemy(e, raw, ball.element, comboGain = 1)
                    if (isMain && homingFistTimer > 0f) {
                        homingFistTimer = 0f
                        effects += VisualEffect(EffectKind.STAR_BURST, e.x, e.y, radius = 130f, colorHex = 0xFFFFAB40L, life = 0.35f, maxLife = 0.35f)
                        damageEnemy(e, party.totalAtk * 2.2f * (1f + party.passives.powerFlipPercent / 100f), ball.element, comboGain = 3)
                    }
                }
            }
        }

        // Drain check at bottom
        if (ball.y > BOARD_H - 22f) {
            if (isMain) {
                val pitDmg = (maxPartyHp * 0.06f).toInt().coerceAtLeast(40)
                partyHp = (partyHp - pitDmg).coerceAtLeast(0)
                comboCount = 0
                popups += DamagePopup("DRAIN -$pitDmg", BOARD_W / 2f, BOARD_H - 70f, colorHex = 0xFFFF5252L)
                screenShake = 7f
                if (partyHp <= 0) {
                    outcome = BattleOutcome.DEFEAT
                    return
                }
                // Rescue launch back up
                ball.x = BOARD_W / 2f + (Random.nextFloat() - 0.5f) * 60f
                ball.y = 775f
                ball.vx = (Random.nextFloat() - 0.5f) * 200f
                ball.vy = -780f
                canAirDash = true
            } else {
                ball.ttl = 0f
            }
        }
    }

    private fun triggerPowerFlip(level: Int) {
        val pfMult = (1f + party.passives.powerFlipPercent / 100f) * when (level) {
            3 -> 3.6f
            2 -> 2.3f
            else -> 1.5f
        }
        val atkMult = 1f + (party.passives.atkPercent + if (atkBuffTimer > 0f) atkBuffBonus else 0f) / 100f
        val baseDmg = party.totalAtk * atkMult * pfMult
        val colorHex = when (level) {
            3 -> 0xFF40C4FFL
            2 -> 0xFF69F0AEL
            else -> 0xFFFFD740L
        }

        popups += DamagePopup("POWER FLIP Lv.$level!", BOARD_W / 2f, 670f, isCritOrWeak = true, colorHex = colorHex)
        pendingEvents += when (level) {
            3 -> EngineEvent.POWER_FLIP_3
            2 -> EngineEvent.POWER_FLIP_2
            else -> EngineEvent.POWER_FLIP_1
        }
        screenShake = 4f + level * 2.5f
        addFever(5f + level * 3f)

        when (party.leaderRole) {
            Role.SWORD -> {
                val cy = 480f
                effects += VisualEffect(EffectKind.SLASH_ARC, BOARD_W / 2f, cy, radius = 210f + level * 35f, colorHex = colorHex, life = 0.4f, maxLife = 0.4f)
                enemies.filter { it.hp > 0 }.forEach { e ->
                    if (hypot(e.x - BOARD_W / 2f, e.y - cy) <= 250f + level * 40f) {
                        damageEnemy(e, baseDmg * 1.4f, party.leaderElement, comboGain = 0)
                    }
                }
                damageWeakPointsAround(BOARD_W / 2f, cy, 260f)
            }
            Role.FIST -> {
                val target = enemies.filter { it.hp > 0 }.minByOrNull { hypot(it.x - mainBall.x, it.y - mainBall.y) }
                if (target != null) {
                    homingFistTargetId = target.id
                    homingFistTimer = 0.65f
                }
            }
            Role.BOW -> {
                val beamCount = 1 + level * 2
                val spread = 52f
                val startX = mainBall.x - ((beamCount - 1) * spread) / 2f
                for (i in 0 until beamCount) {
                    val bx = (startX + i * spread).coerceIn(40f, BOARD_W - 40f)
                    effects += VisualEffect(EffectKind.LASER_BEAM, bx, mainBall.y, bx, 60f, radius = 18f, colorHex = colorHex, life = 0.38f, maxLife = 0.38f)
                    enemies.filter { it.hp > 0 }.forEach { e ->
                        if (kotlin.math.abs(e.x - bx) <= e.radius + 28f) {
                            damageEnemy(e, baseDmg * 0.72f, party.leaderElement, comboGain = 0)
                        }
                    }
                    damageWeakPointsAround(bx, 240f, 65f)
                }
            }
            Role.SUPPORT -> {
                val heal = (maxPartyHp * (0.04f + level * 0.03f)).toInt().coerceAtLeast(45)
                partyHp = (partyHp + heal).coerceAtMost(maxPartyHp)
                atkBuffTimer = max(atkBuffTimer, 8f)
                atkBuffBonus = max(atkBuffBonus, 20f + level * 10f)
                popups += DamagePopup("+$heal HP", mainBall.x, 735f, isHeal = true, colorHex = 0xFF69F0AEL)
                effects += VisualEffect(EffectKind.RING, mainBall.x, mainBall.y, radius = 180f, colorHex = 0xFF69F0AEL, life = 0.45f, maxLife = 0.45f)
                enemies.filter { it.hp > 0 }.forEach { e ->
                    damageEnemy(e, baseDmg * 0.9f, party.leaderElement, comboGain = 0)
                }
            }
            Role.SPECIAL -> {
                val cx = enemies.filter { it.hp > 0 }.map { it.x }.average().toFloat().takeIf { !it.isNaN() } ?: (BOARD_W / 2f)
                val cy = enemies.filter { it.hp > 0 }.map { it.y }.average().toFloat().takeIf { !it.isNaN() } ?: 250f
                effects += VisualEffect(EffectKind.VORTEX, cx, cy, radius = 170f + level * 25f, colorHex = colorHex, life = 0.55f, maxLife = 0.55f)
                enemies.filter { it.hp > 0 }.forEach { e ->
                    damageEnemy(e, baseDmg * 1.35f, party.leaderElement, comboGain = 0)
                }
                damageWeakPointsAround(cx, cy, 200f)
            }
        }
    }

    private fun damageWeakPointsAround(cx: Float, cy: Float, radius: Float) {
        val wpIter = weakPoints.iterator()
        while (wpIter.hasNext()) {
            val wp = wpIter.next()
            if (hypot(wp.x - cx, wp.y - cy) <= radius + wp.radius) {
                wpIter.remove()
                val parent = enemies.firstOrNull { it.id == wp.enemyId && it.hp > 0 }
                if (parent != null) {
                    parent.downTimer = 5.5f
                    parent.attackTimer = parent.attackInterval
                    popups += DamagePopup("WEAK BREAK!!", parent.x, parent.y - 40f, isCritOrWeak = true, colorHex = 0xFF40C4FFL)
                    pendingEvents += EngineEvent.BREAK_DOWN
                }
            }
        }
    }

    private fun damageEnemy(e: BattleEnemy, baseAmount: Float, attackElement: Element, comboGain: Int) {
        if (e.hp <= 0) return
        val elMult = attackElement.multiplierAgainst(e.element)
        val downMult = if (e.downTimer > 0f) 1.5f else 1.0f
        val feverMult = if (isFeverActive) 1.25f else 1.0f
        val variance = 0.94f + Random.nextFloat() * 0.12f
        val finalDmg = (baseAmount * elMult * downMult * feverMult * variance).toInt().coerceAtLeast(1)

        e.hp = (e.hp - finalDmg).coerceAtLeast(0)
        e.hitFlash = 1f

        if (comboGain > 0) {
            comboCount += comboGain
            if (comboCount > maxCombo) maxCombo = comboCount
        }
        chargeAllSkills(if (isFeverActive) 16f else 10f)
        addFever(if (elMult > 1f) 4.2f else 2.8f)

        val isWeak = elMult > 1.1f || e.downTimer > 0f
        val label = if (elMult > 1.1f) "$finalDmg!" else if (elMult < 0.8f) "$finalDmg" else "$finalDmg"
        val color = when {
            elMult > 1.1f -> 0xFFFFD740L
            elMult < 0.8f -> 0xFF90A4AEL
            e.downTimer > 0f -> 0xFF40C4FFL
            else -> 0xFFFFFFFFL
        }
        popups += DamagePopup(
            text = label,
            x = e.x + (Random.nextFloat() - 0.5f) * 34f,
            y = e.y - e.radius * 0.5f,
            isCritOrWeak = isWeak,
            colorHex = color
        )
        pendingEvents += if (isWeak) EngineEvent.HIT_WEAK else EngineEvent.HIT_NORMAL

        if (e.hp <= 0) {
            effects += VisualEffect(EffectKind.STAR_BURST, e.x, e.y, radius = e.radius * 2.2f, colorHex = elementHex(e.element), life = 0.45f, maxLife = 0.45f)
            addFever(10f)
        }
    }

    private fun chargeAllSkills(amount: Float) {
        for (s in skillSlots) {
            if (s.gauge < s.skillWait) {
                s.gauge = (s.gauge + amount).coerceAtMost(s.skillWait)
            }
        }
    }

    private fun addFever(amount: Float) {
        if (isFeverActive) return
        val mult = 1f + party.passives.feverGainPercent / 100f
        feverGauge = (feverGauge + amount * mult).coerceAtMost(100f)
        if (feverGauge >= 100f) {
            feverGauge = 0f
            feverTimer = 12f
            pendingEvents += EngineEvent.FEVER
            popups += DamagePopup("FEVER MODE!!", BOARD_W / 2f, 430f, isCritOrWeak = true, colorHex = 0xFFFFD740L)
            effects += VisualEffect(EffectKind.STAR_BURST, BOARD_W / 2f, BOARD_H / 2f, radius = 260f, colorHex = 0xFFFFD740L, life = 0.6f, maxLife = 0.6f)
            feverOrbs.clear()
            repeat(6) { idx ->
                feverOrbs += FeverOrb(
                    x = 90f + idx * 72f,
                    y = 395f + (idx % 2) * 75f
                )
            }
        }
    }

    private fun collideSegment(ball: ActiveBall, x1: Float, y1: Float, x2: Float, y2: Float, bounce: Float) {
        val sx = x2 - x1
        val sy = y2 - y1
        val lenSq = sx * sx + sy * sy
        if (lenSq < 0.001f) return
        val t = (((ball.x - x1) * sx + (ball.y - y1) * sy) / lenSq).coerceIn(0f, 1f)
        val cx = x1 + t * sx
        val cy = y1 + t * sy
        val dx = ball.x - cx
        val dy = ball.y - cy
        val dist = hypot(dx, dy)
        val minD = ball.radius + 5f
        if (dist < minD && dist > 0.001f) {
            val nx = dx / dist
            val ny = dy / dist
            ball.x = cx + nx * minD
            ball.y = cy + ny * minD
            val dot = ball.vx * nx + ball.vy * ny
            if (dot < 0f) {
                ball.vx -= (1f + bounce) * dot * nx
                ball.vy -= (1f + bounce) * dot * ny
            }
        }
    }

    private fun collideFlipper(
        ball: ActiveBall,
        px: Float,
        py: Float,
        angleDeg: Float,
        prevAngleDeg: Float,
        isLeft: Boolean
    ): Boolean {
        val rad = angleDeg * (PI.toFloat() / 180f)
        val ex = px + cos(rad) * FLIPPER_LEN
        val ey = py + sin(rad) * FLIPPER_LEN
        val sx = ex - px
        val sy = ey - py
        val lenSq = sx * sx + sy * sy
        val t = (((ball.x - px) * sx + (ball.y - py) * sy) / lenSq).coerceIn(0f, 1f)
        val cx = px + t * sx
        val cy = py + t * sy
        val dx = ball.x - cx
        val dy = ball.y - cy
        val dist = hypot(dx, dy)
        val flipperThickness = 10f
        val minD = ball.radius + flipperThickness

        if (dist < minD && dist > 0.001f) {
            val nx = dx / dist
            val ny = dy / dist
            ball.x = cx + nx * minD
            ball.y = cy + ny * minD

            val angVel = angleDeg - prevAngleDeg
            val flippingUp = if (isLeft) angVel < -0.5f else angVel > 0.5f
            if (flippingUp || (if (isLeft) leftFlipperPressed else rightFlipperPressed)) {
                val launchSpeed = 760f + t * 230f
                val aimX = if (isLeft) (-0.35f + t * 0.95f) else (0.35f - t * 0.95f)
                val aimLen = hypot(aimX, -1f)
                ball.vx = (aimX / aimLen) * launchSpeed
                ball.vy = (-1f / aimLen) * launchSpeed
                if (ball.isMainParty) pendingEvents += EngineEvent.FLIP
                return true
            } else {
                val dot = ball.vx * nx + ball.vy * ny
                if (dot < 0f) {
                    ball.vx -= 1.55f * dot * nx
                    ball.vy -= 1.55f * dot * ny
                }
                return true
            }
        }
        return false
    }

    private fun moveToward(current: Float, target: Float, maxDelta: Float): Float {
        return when {
            kotlin.math.abs(target - current) <= maxDelta -> target
            target > current -> current + maxDelta
            else -> current - maxDelta
        }
    }

    private fun elementHex(el: Element): Long = when (el) {
        Element.FIRE -> 0xFFFF5252L
        Element.WATER -> 0xFF448AFFL
        Element.THUNDER -> 0xFFFFD740L
        Element.WIND -> 0xFF69F0AEL
        Element.LIGHT -> 0xFFFFF59DL
        Element.DARK -> 0xFFB388FFL
    }
}
