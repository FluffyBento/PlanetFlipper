package com.planetflipper.game

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import com.planetflipper.game.audio.SoundEngine
import com.planetflipper.game.data.GameDatabase
import com.planetflipper.game.data.PlayerRepository
import com.planetflipper.game.data.StageDef
import com.planetflipper.game.ui.battle.BattleScreen
import com.planetflipper.game.ui.components.TopResourceBar
import com.planetflipper.game.ui.screens.HomeScreen
import com.planetflipper.game.ui.screens.PartyScreen
import com.planetflipper.game.ui.screens.PortalScreen
import com.planetflipper.game.ui.screens.QuestsScreen
import com.planetflipper.game.ui.screens.UnitsScreen
import com.planetflipper.game.ui.theme.AccentCyan
import com.planetflipper.game.ui.theme.AccentGold
import com.planetflipper.game.ui.theme.BgCard
import com.planetflipper.game.ui.theme.BgDeep
import com.planetflipper.game.ui.theme.PlanetFlipperTheme
import com.planetflipper.game.ui.theme.TextSecondary

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = GameDatabase.load(applicationContext)
        val repo = PlayerRepository(applicationContext, db)
        val sound = SoundEngine(enabled = repo.state.soundEnabled)

        setContent {
            PlanetFlipperTheme {
                PlanetFlipperApp(db = db, repo = repo, soundEngine = sound)
            }
        }
    }
}

@Composable
fun PlanetFlipperApp(
    db: GameDatabase,
    repo: PlayerRepository,
    soundEngine: SoundEngine
) {
    var stateTick by remember { mutableIntStateOf(0) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var activeBattleStage by remember { mutableStateOf<StageDef?>(null) }

    // Reading stateTick ensures Compose recomposes when PlayerRepository mutates state
    val playerState = remember(stateTick) { repo.state }
    val computedParty = remember(stateTick) { repo.computeParty() }

    val activeStage = activeBattleStage
    if (activeStage != null) {
        BattleScreen(
            stage = activeStage,
            party = computedParty,
            initialAuto = playerState.autoBattleDefault,
            soundEngine = soundEngine,
            onVictory = { stage ->
                val summary = repo.recordBattleVictory(stage)
                stateTick++
                summary
            },
            onExit = {
                activeBattleStage = null
                stateTick++
            }
        )
        return
    }

    val navItems = listOf(
        "Home" to Icons.Default.Home,
        "Quests" to Icons.Default.Explore,
        "Party" to Icons.Default.Groups,
        "Units" to Icons.Default.Person,
        "Portal" to Icons.Default.AutoAwesome
    )

    Scaffold(
        containerColor = BgDeep,
        topBar = {
            TopResourceBar(
                playerState = playerState,
                onToggleSound = {
                    repo.toggleSound()
                    soundEngine.enabled = repo.state.soundEnabled
                    stateTick++
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = BgCard) {
                navItems.forEachIndexed { idx, (label, icon) ->
                    NavigationBarItem(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, fontSize = 10.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AccentGold,
                            selectedTextColor = AccentGold,
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary,
                            indicatorColor = AccentCyan.copy(alpha = 0.16f)
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                when (selectedTab) {
                    0 -> HomeScreen(
                        db = db,
                        playerState = playerState,
                        party = computedParty,
                        onClaimDaily = {
                            val bonus = repo.claimDailyGift()
                            stateTick++
                            bonus
                        },
                        onStartStage = { activeBattleStage = it },
                        onNavigateTab = { selectedTab = it }
                    )
                    1 -> QuestsScreen(
                        db = db,
                        playerState = playerState,
                        onStartStage = { activeBattleStage = it }
                    )
                    2 -> PartyScreen(
                        db = db,
                        playerState = playerState,
                        computedParty = computedParty,
                        onSelectPartyIndex = {
                            repo.setActiveParty(it)
                            stateTick++
                        },
                        onUpdateSlot = { pIdx, sIdx, slot ->
                            repo.updatePartySlot(pIdx, sIdx, slot)
                            stateTick++
                        },
                        onAutoBuild = { pIdx, el ->
                            repo.autoBuildParty(pIdx, el)
                            stateTick++
                        }
                    )
                    3 -> UnitsScreen(
                        db = db,
                        playerState = playerState,
                        onLevelUp = { id, lvls ->
                            val ok = repo.levelUpUnit(id, lvls)
                            if (ok) stateTick++
                            ok
                        },
                        onUnlockManaNode = { id ->
                            val ok = repo.unlockManaNode(id)
                            if (ok) stateTick++
                            ok
                        },
                        onUncap = { id ->
                            val ok = repo.uncapUnitWithGem(id)
                            if (ok) stateTick++
                            ok
                        }
                    )
                    4 -> PortalScreen(
                        playerState = playerState,
                        onPull = { banner, count ->
                            val res = repo.performPull(banner, count)
                            if (res != null) {
                                val hasFive = res.any { it.character.rarity >= 5 }
                                soundEngine.playGachaPull(hasFive)
                                stateTick++
                            }
                            res
                        }
                    )
                }
            }
        }
    }
}
