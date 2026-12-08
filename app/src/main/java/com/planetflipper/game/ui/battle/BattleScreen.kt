package com.planetflipper.game.ui.battle

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.planetflipper.game.audio.SoundEngine
import com.planetflipper.game.data.BattleRewardSummary
import com.planetflipper.game.data.ComputedParty
import com.planetflipper.game.data.StageDef
import com.planetflipper.game.engine.BattleOutcome
import com.planetflipper.game.engine.EffectKind
import com.planetflipper.game.engine.EngineEvent
import com.planetflipper.game.engine.PinballBattleEngine
import com.planetflipper.game.ui.components.CharacterAvatar
import com.planetflipper.game.ui.theme.AccentCyan
import com.planetflipper.game.ui.theme.AccentGold
import com.planetflipper.game.ui.theme.AccentGreen
import com.planetflipper.game.ui.theme.BgCard
import com.planetflipper.game.ui.theme.BgDeep
import com.planetflipper.game.ui.theme.TextPrimary
import com.planetflipper.game.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun BattleScreen(
    stage: StageDef,
    party: ComputedParty,
    initialAuto: Boolean,
    soundEngine: SoundEngine,
    onVictory: (StageDef) -> BattleRewardSummary,
    onExit: () -> Unit
) {
    var battleSeed by remember { mutableIntStateOf(0) }
    val engine = remember(stage.id, battleSeed) {
        PinballBattleEngine(stage, party, autoMode = initialAuto)
    }

    var showDialogue by remember(stage.id, battleSeed) {
        mutableStateOf(stage.dialogueLines.isNotEmpty())
    }
    var autoEnabled by remember { mutableStateOf(initialAuto) }
    var speedMult by remember { mutableFloatStateOf(1f) }
    var frameTick by remember { mutableIntStateOf(0) }
    var rewardSummary by remember(stage.id, battleSeed) { mutableStateOf<BattleRewardSummary?>(null) }

    val textPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }

    LaunchedEffect(engine, showDialogue) {
        if (showDialogue) return@LaunchedEffect
        var lastNs = 0L
        while (engine.outcome == BattleOutcome.ONGOING) {
            withFrameNanos { now ->
                if (lastNs != 0L) {
                    val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    engine.autoMode = autoEnabled
                    engine.step(dt, speedMult)
                    while (engine.pendingEvents.isNotEmpty()) {
                        when (engine.pendingEvents.removeAt(0)) {
                            EngineEvent.FLIP -> soundEngine.playFlip()
                            EngineEvent.DASH -> soundEngine.playDash()
                            EngineEvent.BUMPER -> soundEngine.playBumper(engine.comboCount)
                            EngineEvent.HIT_NORMAL -> soundEngine.playHit(false)
                            EngineEvent.HIT_WEAK, EngineEvent.BREAK_DOWN -> soundEngine.playHit(true)
                            EngineEvent.POWER_FLIP_1 -> soundEngine.playPowerFlip(1)
                            EngineEvent.POWER_FLIP_2 -> soundEngine.playPowerFlip(2)
                            EngineEvent.POWER_FLIP_3 -> soundEngine.playPowerFlip(3)
                            EngineEvent.SKILL -> soundEngine.playSkill()
                            EngineEvent.FEVER -> soundEngine.playFever()
                        }
                    }
                    frameTick++
                }
                lastNs = now
            }
        }
        if (engine.outcome == BattleOutcome.VICTORY && rewardSummary == null) {
            rewardSummary = onVictory(stage)
        }
        frameTick++
    }

    // Touch tick forces compose re-read
    val tick = frameTick

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDeep)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // TOP HUD
            BattleTopHud(
                stage = stage,
                engine = engine,
                tick = tick,
                autoEnabled = autoEnabled,
                speedMult = speedMult,
                onToggleAuto = { autoEnabled = !autoEnabled },
                onToggleSpeed = { speedMult = if (speedMult < 1.5f) 2f else 1f },
                onRetreat = onExit
            )

            // PINBALL PLAYFIELD CANVAS
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(engine, showDialogue) {
                            if (showDialogue) return@pointerInput
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val h = size.height.toFloat().coerceAtLeast(1f)

                                    var leftDown = false
                                    var rightDown = false

                                    for (change in event.changes) {
                                        val px = change.position.x
                                        val py = change.position.y
                                        val isPressed = change.pressed

                                        if (py >= h * 0.62f) {
                                            if (isPressed) {
                                                if (px < w * 0.5f) leftDown = true else rightDown = true
                                            }
                                        } else if (event.type == PointerEventType.Press && change.pressed && !change.previousPressed) {
                                            val bx = (px / w) * PinballBattleEngine.BOARD_W
                                            val by = (py / h) * PinballBattleEngine.BOARD_H
                                            engine.triggerAirDash(bx, by)
                                        }
                                    }
                                    if (!autoEnabled) {
                                        engine.leftFlipperPressed = leftDown
                                        engine.rightFlipperPressed = rightDown
                                    }
                                }
                            }
                        }
                ) {
                    @Suppress("UNUSED_EXPRESSION")
                    tick
                    val sx = size.width / PinballBattleEngine.BOARD_W
                    val sy = size.height / PinballBattleEngine.BOARD_H
                    val shakeX = if (engine.screenShake > 0f) (Random.nextFloat() - 0.5f) * engine.screenShake else 0f
                    val shakeY = if (engine.screenShake > 0f) (Random.nextFloat() - 0.5f) * engine.screenShake else 0f

                    // Cosmic backdrop
                    drawRect(
                        brush = Brush.verticalGradient(
                            if (engine.isFeverActive) {
                                listOf(Color(0xFF281A45), Color(0xFF3E2452), Color(0xFF18122B))
                            } else {
                                listOf(Color(0xFF0A0F20), Color(0xFF101933), Color(0xFF090D19))
                            }
                        )
                    )

                    translate(left = shakeX, top = shakeY) {
                        // Fever Aura Border
                        if (engine.isFeverActive) {
                            drawRect(
                                color = AccentGold.copy(alpha = 0.55f),
                                topLeft = Offset(8f * sx, 8f * sy),
                                size = Size((PinballBattleEngine.BOARD_W - 16f) * sx, (PinballBattleEngine.BOARD_H - 16f) * sy),
                                style = Stroke(width = 6f)
                            )
                        }

                        // Walls & Guide Ramps
                        val railColor = if (engine.isFeverActive) AccentGold else Color(0xFF32487A)
                        drawLine(railColor, Offset(18f * sx, 130f * sy), Offset(18f * sx, 700f * sy), strokeWidth = 5f)
                        drawLine(railColor, Offset(522f * sx, 130f * sy), Offset(522f * sx, 700f * sy), strokeWidth = 5f)
                        drawLine(railColor, Offset(18f * sx, 130f * sy), Offset(95f * sx, 56f * sy), strokeWidth = 5f)
                        drawLine(railColor, Offset(522f * sx, 130f * sy), Offset(445f * sx, 56f * sy), strokeWidth = 5f)
                        drawLine(railColor, Offset(95f * sx, 56f * sy), Offset(445f * sx, 56f * sy), strokeWidth = 5f)

                        // Bottom slanted rails to flippers
                        drawLine(AccentCyan.copy(alpha = 0.75f), Offset(18f * sx, 700f * sy), Offset(145f * sx, (PinballBattleEngine.FLIPPER_Y - 2f) * sy), strokeWidth = 7f, cap = StrokeCap.Round)
                        drawLine(AccentCyan.copy(alpha = 0.75f), Offset(522f * sx, 700f * sy), Offset(395f * sx, (PinballBattleEngine.FLIPPER_Y - 2f) * sy), strokeWidth = 7f, cap = StrokeCap.Round)

                        // Bumpers
                        for (b in engine.bumpers) {
                            if (b.isFeverOnly && !engine.isFeverActive) continue
                            val r = b.radius * (1f + b.pulse * 0.25f) * sx
                            val c = if (b.isFeverOnly) AccentGold else Color(0xFF40C4FF)
                            drawCircle(c.copy(alpha = 0.22f), radius = r * 1.35f, center = Offset(b.x * sx, b.y * sy))
                            drawCircle(Color(0xFF152242), radius = r, center = Offset(b.x * sx, b.y * sy))
                            drawCircle(c, radius = r, center = Offset(b.x * sx, b.y * sy), style = Stroke(width = 4f))
                        }

                        // Fever Orbs
                        for (orb in engine.feverOrbs) {
                            drawCircle(AccentGold.copy(alpha = 0.35f), radius = orb.radius * 1.5f * sx, center = Offset(orb.x * sx, orb.y * sy))
                            drawCircle(AccentGold, radius = orb.radius * sx, center = Offset(orb.x * sx, orb.y * sy))
                        }

                        // Enemies & Bosses
                        for (e in engine.enemies) {
                            if (e.hp <= 0) continue
                            val ex = e.x * sx
                            val ey = e.y * sy
                            val er = e.radius * sx
                            val elColor = e.element.primaryColor

                            // Down / Stun Halo
                            if (e.downTimer > 0f) {
                                drawCircle(AccentCyan.copy(alpha = 0.28f), radius = er * 1.45f, center = Offset(ex, ey))
                            }

                            // Body
                            drawCircle(
                                color = if (e.hitFlash > 0f) Color.White else e.element.badgeBg,
                                radius = er,
                                center = Offset(ex, ey)
                            )
                            drawCircle(
                                color = if (e.downTimer > 0f) AccentCyan else elColor,
                                radius = er,
                                center = Offset(ex, ey),
                                style = Stroke(width = if (e.isBoss) 6f else 4f)
                            )

                            // Boss Attack Timer Arc
                            if (e.isBoss && e.downTimer <= 0f) {
                                val pct = (1f - (e.attackTimer / e.attackInterval)).coerceIn(0f, 1f)
                                drawArc(
                                    color = if (pct > 0.65f) Color(0xFFFF5252) else AccentGold,
                                    startAngle = -90f,
                                    sweepAngle = pct * 360f,
                                    useCenter = false,
                                    topLeft = Offset(ex - er * 1.18f, ey - er * 1.18f),
                                    size = Size(er * 2.36f, er * 2.36f),
                                    style = Stroke(width = 4f)
                                )
                            }

                            // Enemy Name + HP bar
                            val barW = er * 2.2f
                            val barH = 9f
                            val barLeft = ex - barW / 2f
                            val barTop = ey + er + 10f
                            drawRect(Color(0xCC000000), Offset(barLeft, barTop), Size(barW, barH))
                            val hpRatio = (e.hp.toFloat() / e.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
                            drawRect(elColor, Offset(barLeft, barTop), Size(barW * hpRatio, barH))

                            drawContext.canvas.nativeCanvas.apply {
                                textPaint.color = android.graphics.Color.WHITE
                                textPaint.textSize = (if (e.isBoss) 28f else 22f)
                                drawText(
                                    if (e.downTimer > 0f) "BREAK! ${e.name}" else "${e.element.iconChar} ${e.name}",
                                    ex,
                                    ey - er - 12f,
                                    textPaint
                                )
                            }
                        }

                        // Boss Weak Points
                        for (wp in engine.weakPoints) {
                            val wx = wp.x * sx
                            val wy = wp.y * sy
                            val wr = wp.radius * sx
                            drawCircle(Color(0xFFFF5252).copy(alpha = 0.35f), radius = wr * 1.4f, center = Offset(wx, wy))
                            drawCircle(Color(0xFFFFD54F), radius = wr, center = Offset(wx, wy), style = Stroke(width = 4f))
                            drawCircle(Color(0xFFFF5252), radius = wr * 0.45f, center = Offset(wx, wy))
                        }

                        // Visual Effects (Slashes, Lasers, Bursts, Vortex)
                        for (fx in engine.effects) {
                            val alpha = (fx.life / fx.maxLife).coerceIn(0f, 1f)
                            val c = Color(fx.colorHex).copy(alpha = alpha)
                            when (fx.kind) {
                                EffectKind.RING -> {
                                    val curR = fx.radius * (1.2f - alpha * 0.6f) * sx
                                    drawCircle(c, radius = curR, center = Offset(fx.x * sx, fx.y * sy), style = Stroke(width = 5f))
                                }
                                EffectKind.SLASH_ARC -> {
                                    val r = fx.radius * sx
                                    drawArc(
                                        color = c,
                                        startAngle = -155f,
                                        sweepAngle = 130f,
                                        useCenter = false,
                                        topLeft = Offset(fx.x * sx - r, fx.y * sy - r),
                                        size = Size(r * 2f, r * 2f),
                                        style = Stroke(width = 18f * alpha, cap = StrokeCap.Round)
                                    )
                                }
                                EffectKind.LASER_BEAM -> {
                                    drawLine(
                                        color = c,
                                        start = Offset(fx.x * sx, fx.y * sy),
                                        end = Offset(fx.endX * sx, fx.endY * sy),
                                        strokeWidth = fx.radius * sx * alpha,
                                        cap = StrokeCap.Round
                                    )
                                    drawLine(
                                        color = Color.White.copy(alpha = alpha),
                                        start = Offset(fx.x * sx, fx.y * sy),
                                        end = Offset(fx.endX * sx, fx.endY * sy),
                                        strokeWidth = (fx.radius * 0.38f) * sx * alpha,
                                        cap = StrokeCap.Round
                                    )
                                }
                                EffectKind.STAR_BURST -> {
                                    val r = fx.radius * (1.1f - alpha * 0.4f) * sx
                                    drawCircle(c.copy(alpha = alpha * 0.35f), radius = r, center = Offset(fx.x * sx, fx.y * sy))
                                    drawCircle(c, radius = r, center = Offset(fx.x * sx, fx.y * sy), style = Stroke(width = 6f))
                                }
                                EffectKind.VORTEX -> {
                                    val r = fx.radius * sx
                                    drawCircle(c.copy(alpha = alpha * 0.25f), radius = r, center = Offset(fx.x * sx, fx.y * sy))
                                    drawCircle(c, radius = r * alpha, center = Offset(fx.x * sx, fx.y * sy), style = Stroke(width = 5f))
                                    drawCircle(Color.White.copy(alpha = alpha), radius = r * 0.3f, center = Offset(fx.x * sx, fx.y * sy), style = Stroke(width = 4f))
                                }
                            }
                        }

                        // Flippers
                        val pfColor = when (engine.powerFlipLevel) {
                            3 -> AccentCyan
                            2 -> AccentGreen
                            1 -> AccentGold
                            else -> Color(0xFFE0E8FF)
                        }
                        drawFlipper(
                            px = PinballBattleEngine.LEFT_PIVOT_X * sx,
                            py = PinballBattleEngine.FLIPPER_Y * sy,
                            len = PinballBattleEngine.FLIPPER_LEN * sx,
                            angleDeg = engine.leftFlipperAngle,
                            color = pfColor
                        )
                        drawFlipper(
                            px = PinballBattleEngine.RIGHT_PIVOT_X * sx,
                            py = PinballBattleEngine.FLIPPER_Y * sy,
                            len = PinballBattleEngine.FLIPPER_LEN * sx,
                            angleDeg = engine.rightFlipperAngle,
                            color = pfColor
                        )

                        // Multiballs
                        for (mb in engine.multiballs) {
                            for (i in mb.trail.indices) {
                                val pt = mb.trail[i]
                                val a = (i + 1f) / mb.trail.size * 0.45f
                                drawCircle(mb.element.primaryColor.copy(alpha = a), radius = mb.radius * 0.65f * sx, center = Offset(pt.x * sx, pt.y * sy))
                            }
                            drawCircle(mb.element.primaryColor, radius = mb.radius * sx, center = Offset(mb.x * sx, mb.y * sy))
                            drawCircle(Color.White, radius = mb.radius * 0.45f * sx, center = Offset(mb.x * sx, mb.y * sy))
                        }

                        // Main Party Ball
                        val ball = engine.mainBall
                        for (i in ball.trail.indices) {
                            val pt = ball.trail[i]
                            val a = (i + 1f) / ball.trail.size * 0.55f
                            drawCircle(
                                color = ball.element.primaryColor.copy(alpha = a),
                                radius = ball.radius * (0.4f + 0.5f * a) * sx,
                                center = Offset(pt.x * sx, pt.y * sy)
                            )
                        }
                        if (engine.pierceTimer > 0f) {
                            drawCircle(AccentCyan.copy(alpha = 0.45f), radius = ball.radius * 1.55f * sx, center = Offset(ball.x * sx, ball.y * sy), style = Stroke(width = 4f))
                        }
                        if (engine.levitateTimer > 0f) {
                            drawCircle(AccentGreen.copy(alpha = 0.45f), radius = ball.radius * 1.35f * sx, center = Offset(ball.x * sx, ball.y * sy), style = Stroke(width = 3f))
                        }
                        drawCircle(ball.element.primaryColor, radius = ball.radius * sx, center = Offset(ball.x * sx, ball.y * sy))
                        drawCircle(Color.White, radius = ball.radius * 0.58f * sx, center = Offset(ball.x * sx, ball.y * sy))
                        drawCircle(ball.element.secondaryColor, radius = ball.radius * sx, center = Offset(ball.x * sx, ball.y * sy), style = Stroke(width = 3.5f))

                        // Damage Popups
                        for (p in engine.popups) {
                            val alpha = (p.life / 0.85f).coerceIn(0f, 1f)
                            drawContext.canvas.nativeCanvas.apply {
                                val argb = p.colorHex.toInt()
                                val aInt = (alpha * 255).toInt().coerceIn(0, 255)
                                textPaint.color = (argb and 0x00FFFFFF) or (aInt shl 24)
                                textPaint.textSize = if (p.isCritOrWeak) 36f else 28f
                                drawText(p.text, p.x * sx, p.y * sy, textPaint)
                            }
                        }
                    }
                }

                // Bottom Touch Hints (subtle)
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("◀ HOLD LEFT FLIPPER", color = TextSecondary.copy(alpha = 0.5f), fontSize = 10.sp)
                    Text("TAP ABOVE: AIR DASH", color = AccentCyan.copy(alpha = 0.55f), fontSize = 10.sp)
                    Text("HOLD RIGHT FLIPPER ▶", color = TextSecondary.copy(alpha = 0.5f), fontSize = 10.sp)
                }

                // Skill Cut-In Banner
                val cutIn = engine.activeCutIn
                androidx.compose.animation.AnimatedVisibility(
                    visible = cutIn != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                ) {
                    if (cutIn != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color.Transparent,
                                            cutIn.element.primaryColor.copy(alpha = 0.92f),
                                            Color(0xEE0D1528),
                                            Color.Transparent
                                        )
                                    )
                                )
                                .padding(vertical = 12.dp, horizontal = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${cutIn.charName.uppercase()} • SKILL ACTIVATE!",
                                    color = AccentGold,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = cutIn.skillName,
                                    color = Color.White,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                    }
                }
            }

            // BOTTOM SKILL BAR HUD
            BattleBottomSkillsHud(engine = engine, tick = tick)
        }

        // Pre-battle story dialogue dialog
        if (showDialogue) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xBB050812))
                    .clickable { showDialogue = false },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = BgCard,
                    modifier = Modifier
                        .padding(24.dp)
                        .fillMaxWidth()
                        .border(1.5.dp, AccentGold.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = stage.title,
                            color = AccentGold,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        stage.dialogueLines.forEach { (speaker, line) ->
                            Text(
                                text = "$speaker:",
                                color = AccentCyan,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = line,
                                color = TextPrimary,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { showDialogue = false },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentGold, contentColor = BgDeep),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("FLIP IN!", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }

        // Victory / Defeat Overlay
        if (engine.outcome != BattleOutcome.ONGOING) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xCC060913)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = BgCard,
                    modifier = Modifier
                        .padding(24.dp)
                        .fillMaxWidth()
                        .border(
                            2.dp,
                            if (engine.outcome == BattleOutcome.VICTORY) AccentGold else Color(0xFFFF5252),
                            RoundedCornerShape(20.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (engine.outcome == BattleOutcome.VICTORY) "STAGE CLEAR!" else "PARTY DEFEATED",
                            color = if (engine.outcome == BattleOutcome.VICTORY) AccentGold else Color(0xFFFF5252),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${stage.title} • Time ${String.format("%.1fs", engine.elapsedSeconds)} • Max Combo ${engine.maxCombo}",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        val rew = rewardSummary
                        if (rew != null && engine.outcome == BattleOutcome.VICTORY) {
                            if (rew.firstClear) {
                                Text("★ FIRST CLEAR BONUS! ★", color = AccentCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                            Text("✦ +${rew.beadsEarned} Lodestar Beads", color = AccentGold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("◈ +${rew.manaEarned} Mana   •   +${rew.expEarned} Rank EXP", color = TextPrimary, fontSize = 13.sp)
                            if (rew.unlockedEquipment != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "⚔ Unlocked Armament: ${rew.unlockedEquipment.name}!",
                                    color = AccentGreen,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else if (engine.outcome == BattleOutcome.DEFEAT) {
                            Text(
                                text = "Tip: Pair matching elements (1.5x Weakness), level up units, or break Boss Weak Points!",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }

                        Spacer(modifier = Modifier.height(18.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    rewardSummary = null
                                    battleSeed++
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Replay")
                            }
                            Button(
                                onClick = onExit,
                                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgDeep),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Continue", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFlipper(
    px: Float,
    py: Float,
    len: Float,
    angleDeg: Float,
    color: Color
) {
    val rad = angleDeg * (PI.toFloat() / 180f)
    val ex = px + cos(rad) * len
    val ey = py + sin(rad) * len
    drawLine(
        color = color.copy(alpha = 0.35f),
        start = Offset(px, py),
        end = Offset(ex, ey),
        strokeWidth = 28f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(px, py),
        end = Offset(ex, ey),
        strokeWidth = 18f,
        cap = StrokeCap.Round
    )
    drawCircle(Color.White, radius = 9f, center = Offset(px, py))
}

@Composable
private fun BattleTopHud(
    stage: StageDef,
    engine: PinballBattleEngine,
    tick: Int,
    autoEnabled: Boolean,
    speedMult: Float,
    onToggleAuto: () -> Unit,
    onToggleSpeed: () -> Unit,
    onRetreat: () -> Unit
) {
    @Suppress("UNUSED_EXPRESSION")
    tick
    Surface(color = BgCard, tonalElevation = 4.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${stage.element.iconChar} ${stage.title} (Wave ${engine.currentWaveIndex + 1}/${engine.totalWaves})",
                        color = TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    // Party HP bar
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("HP ", color = AccentGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        LinearProgressIndicator(
                            progress = { (engine.partyHp.toFloat() / engine.maxPartyHp).coerceIn(0f, 1f) },
                            color = AccentGreen,
                            trackColor = Color(0xFF1F2A44),
                            modifier = Modifier
                                .weight(1f)
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("${engine.partyHp}/${engine.maxPartyHp}", color = TextSecondary, fontSize = 10.sp)
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Combo & Power Flip Pill
                val pfLvl = engine.powerFlipLevel
                val pfColor = when (pfLvl) {
                    3 -> AccentCyan
                    2 -> AccentGreen
                    1 -> AccentGold
                    else -> TextSecondary
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF1A2540))
                        .border(1.dp, pfColor, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (pfLvl > 0) "${engine.comboCount} HIT • PF Lv.$pfLvl" else "${engine.comboCount} COMBO",
                        color = pfColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Auto & Speed & Close
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (autoEnabled) AccentGold else Color(0xFF1F2B48))
                        .clickable(onClick = onToggleAuto)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "AUTO",
                        color = if (autoEnabled) BgDeep else TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (speedMult > 1.5f) AccentCyan else Color(0xFF1F2B48))
                        .clickable(onClick = onToggleSpeed)
                        .padding(horizontal = 7.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (speedMult > 1.5f) "2x" else "1x",
                        color = if (speedMult > 1.5f) BgDeep else TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                IconButton(onClick = onRetreat, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Retreat", tint = TextSecondary, modifier = Modifier.size(16.dp))
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            // Fever bar + active buffs
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (engine.isFeverActive) "FEVER! ${String.format("%.1fs", engine.feverTimer)}" else "FEVER",
                    color = if (engine.isFeverActive) AccentGold else TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(6.dp))
                LinearProgressIndicator(
                    progress = {
                        if (engine.isFeverActive) (engine.feverTimer / 12f).coerceIn(0f, 1f)
                        else (engine.feverGauge / 100f).coerceIn(0f, 1f)
                    },
                    color = if (engine.isFeverActive) AccentGold else Color(0xFFEA80FC),
                    trackColor = Color(0xFF1C2338),
                    modifier = Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
                if (engine.atkBuffTimer > 0f || engine.pierceTimer > 0f || engine.levitateTimer > 0f) {
                    Spacer(modifier = Modifier.width(8.dp))
                    val buffs = buildList {
                        if (engine.atkBuffTimer > 0f) add("ATK↑")
                        if (engine.pierceTimer > 0f) add("PIERCE")
                        if (engine.levitateTimer > 0f) add("FLOAT")
                    }.joinToString(" ")
                    Text(buffs, color = AccentCyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun BattleBottomSkillsHud(
    engine: PinballBattleEngine,
    tick: Int
) {
    @Suppress("UNUSED_EXPRESSION")
    tick
    Surface(color = BgCard, tonalElevation = 6.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            engine.skillSlots.forEach { slot ->
                val ready = slot.isReady
                val elColor = slot.main.element.primaryColor
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (ready) elColor.copy(alpha = 0.24f) else Color(0xFF162038))
                        .border(
                            width = if (ready) 2.dp else 1.dp,
                            color = if (ready) AccentGold else Color(0xFF2B3B60),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable(enabled = ready) { engine.activateSkill(slot.slotIndex) }
                        .padding(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CharacterAvatar(character = slot.main, size = 44.dp, showStars = false)
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = slot.main.name,
                                color = TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (ready) "TAP SKILL!" else "${(slot.progress * 100).toInt()}%",
                                color = if (ready) AccentGold else TextSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            LinearProgressIndicator(
                                progress = { slot.progress },
                                color = if (ready) AccentGold else elColor,
                                trackColor = Color(0xFF0E1424),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                        }
                    }
                    if (slot.unison != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(slot.unison.element.badgeBg)
                                .border(1.dp, slot.unison.element.primaryColor, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(slot.unison.element.iconChar, fontSize = 8.sp)
                        }
                    }
                }
            }
        }
    }
}
