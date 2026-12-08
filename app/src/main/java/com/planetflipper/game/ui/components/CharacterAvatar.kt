package com.planetflipper.game.ui.components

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
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.planetflipper.game.data.CharacterDef
import com.planetflipper.game.data.PlayerState
import com.planetflipper.game.data.Role
import com.planetflipper.game.ui.theme.AccentCyan
import com.planetflipper.game.ui.theme.AccentGold
import com.planetflipper.game.ui.theme.BgCard
import com.planetflipper.game.ui.theme.BgCardElevated
import com.planetflipper.game.ui.theme.TextPrimary
import com.planetflipper.game.ui.theme.TextSecondary
import com.planetflipper.game.ui.theme.rarityColor
import kotlin.math.abs

@Composable
fun CharacterAvatar(
    character: CharacterDef,
    size: Dp = 64.dp,
    level: Int? = null,
    showStars: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    val borderColor = rarityColor(character.rarity)
    val shape = RoundedCornerShape(12.dp)
    val hash = abs(character.id.hashCode() * 31 + character.nick.hashCode())

    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        character.element.badgeBg,
                        character.element.primaryColor.copy(alpha = 0.28f),
                        Color(0xFF0E1324)
                    )
                )
            )
            .border(
                width = if (character.rarity >= 5) 2.dp else 1.5.dp,
                brush = if (character.rarity >= 5) {
                    Brush.linearGradient(listOf(AccentGold, Color(0xFFEA80FC), AccentCyan))
                } else {
                    Brush.linearGradient(listOf(borderColor, borderColor.copy(alpha = 0.6f)))
                },
                shape = shape
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        // Stylized Chibi Pixel/Vector Silhouette unique to each character
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height

            // Background crest glow
            drawCircle(
                color = character.element.primaryColor.copy(alpha = 0.25f),
                radius = w * 0.42f,
                center = Offset(w * 0.5f, h * 0.46f)
            )

            // Hair & Outfit deterministic palette
            val hairHue = ((hash % 360)).toFloat()
            val hairColor = Color.hsl(hairHue, 0.58f, 0.62f)
            val outfitColor = character.element.primaryColor.copy(alpha = 0.85f)
            val skinColor = Color(0xFFFFDFC4)

            // Cloak / shoulders
            val bodyPath = Path().apply {
                moveTo(w * 0.22f, h * 0.92f)
                quadraticBezierTo(w * 0.5f, h * 0.56f, w * 0.78f, h * 0.92f)
                close()
            }
            drawPath(bodyPath, color = outfitColor)
            drawPath(bodyPath, color = Color.White.copy(alpha = 0.22f), style = Stroke(width = w * 0.025f))

            // Back hair
            drawCircle(
                color = hairColor,
                radius = w * 0.23f,
                center = Offset(w * 0.5f, h * 0.42f)
            )

            // Face
            drawCircle(
                color = skinColor,
                radius = w * 0.17f,
                center = Offset(w * 0.5f, h * 0.44f)
            )

            // Eyes
            val eyeColor = Color(0xFF1B243B)
            drawCircle(eyeColor, radius = w * 0.026f, center = Offset(w * 0.43f, h * 0.45f))
            drawCircle(eyeColor, radius = w * 0.026f, center = Offset(w * 0.57f, h * 0.45f))
            drawCircle(Color.White, radius = w * 0.01f, center = Offset(w * 0.425f, h * 0.44f))
            drawCircle(Color.White, radius = w * 0.01f, center = Offset(w * 0.565f, h * 0.44f))

            // Front bangs
            val bangs = Path().apply {
                moveTo(w * 0.31f, h * 0.39f)
                lineTo(w * 0.42f, h * 0.28f)
                lineTo(w * 0.5f, h * 0.38f)
                lineTo(w * 0.60f, h * 0.27f)
                lineTo(w * 0.69f, h * 0.39f)
                quadraticBezierTo(w * 0.5f, h * 0.22f, w * 0.31f, h * 0.39f)
                close()
            }
            drawPath(bangs, color = hairColor)

            // Weapon / Role Crest accent
            when (character.role) {
                Role.SWORD -> {
                    drawLine(
                        color = Color.White,
                        start = Offset(w * 0.74f, h * 0.76f),
                        end = Offset(w * 0.88f, h * 0.36f),
                        strokeWidth = w * 0.05f
                    )
                    drawLine(
                        color = AccentGold,
                        start = Offset(w * 0.70f, h * 0.68f),
                        end = Offset(w * 0.82f, h * 0.73f),
                        strokeWidth = w * 0.045f
                    )
                }
                Role.FIST -> {
                    drawCircle(
                        color = character.element.secondaryColor,
                        radius = w * 0.09f,
                        center = Offset(w * 0.78f, h * 0.68f)
                    )
                }
                Role.BOW -> {
                    drawArc(
                        color = AccentGold,
                        startAngle = -75f,
                        sweepAngle = 150f,
                        useCenter = false,
                        topLeft = Offset(w * 0.66f, h * 0.36f),
                        size = Size(w * 0.24f, h * 0.44f),
                        style = Stroke(width = w * 0.04f)
                    )
                }
                Role.SUPPORT -> {
                    drawLine(
                        color = AccentGold,
                        start = Offset(w * 0.78f, h * 0.82f),
                        end = Offset(w * 0.84f, h * 0.38f),
                        strokeWidth = w * 0.035f
                    )
                    drawCircle(AccentCyan, radius = w * 0.06f, center = Offset(w * 0.84f, h * 0.36f))
                }
                Role.SPECIAL -> {
                    drawCircle(
                        color = Color(0xFFEA80FC),
                        radius = w * 0.08f,
                        center = Offset(w * 0.80f, h * 0.56f),
                        style = Stroke(width = w * 0.035f)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = w * 0.035f,
                        center = Offset(w * 0.80f, h * 0.56f)
                    )
                }
            }
        }

        // Element icon top-left
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(3.dp)
                .size(18.dp)
                .clip(CircleShape)
                .background(Color(0xCC0A0E1A))
                .border(1.dp, character.element.primaryColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(text = character.element.iconChar, fontSize = 9.sp)
        }

        // Level pill top-right
        if (level != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xCC0A0E1A))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = "Lv.$level",
                    color = TextPrimary,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Stars bottom
        if (showStars) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color(0xAA0A0E1A))
                    .padding(vertical = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "★".repeat(character.rarity),
                    color = borderColor,
                    fontSize = 8.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun TopResourceBar(
    playerState: PlayerState,
    onToggleSound: () -> Unit
) {
    Surface(
        color = BgCard,
        tonalElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Rank + Stamina
            Column {
                Text(
                    text = "Rank ${playerState.rank} • ${playerState.playerName}",
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Stamina ${playerState.stamina}/${playerState.maxStamina}",
                    color = AccentCyan,
                    fontSize = 11.sp
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                ResourceChip(label = "✦ ${playerState.beads}", color = AccentGold)
                Spacer(modifier = Modifier.width(6.dp))
                ResourceChip(label = "◈ ${formatCompact(playerState.mana)}", color = Color(0xFF80DEEA))
                Spacer(modifier = Modifier.width(2.dp))
                IconButton(onClick = onToggleSound, modifier = Modifier.size(30.dp)) {
                    Icon(
                        imageVector = if (playerState.soundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                        contentDescription = "Sound",
                        tint = if (playerState.soundEnabled) AccentCyan else TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ResourceChip(label: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(BgCardElevated)
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

fun formatCompact(n: Int): String = when {
    n >= 1_000_000 -> String.format("%.1fM", n / 1_000_000f)
    n >= 10_000 -> String.format("%.1fK", n / 1_000f)
    else -> n.toString()
}
