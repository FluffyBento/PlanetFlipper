# PlanetFlipper — World Flipper Revival (Android)

An Android Pinball Action-RPG inspired by **World Flipper**, built with Kotlin, Jetpack Compose, a custom 60 FPS Pinball-RPG physics engine, and authentic World Flipper Global unit/equipment/world data.

## Features
- **Pinball-RPG Combat Engine:**
  - Responsive left/right **Flippers** + mid-air **Air Dash** toward targets.
  - **Combo & Power Flip System:** Build 9 / 15 / 39+ combos to charge Lv.1 / Lv.2 / Lv.3 Class Power Flips (`Sword`, `Fist`, `Bow`, `Support`, `Special`).
  - **Main + Unison Dual Skills:** Pair 3 Main units + 3 Unison (Sub) units + 3 Armaments; skill wait averages `(Main + Unison) / 2` and fires both skills together with Cut-In banners, **Multiballs**, **Pierce**, **Levitate**, heals, lasers, and AoE bursts.
  - **Boss Weak Points, BREAK & FEVER Mode:** Break boss Weak Points to cancel attacks and deal 1.5x Break damage; fill the Fever gauge to spawn Fever Bumpers & Star Orbs.
  - **Auto-Battle & 2x Speed + Procedural Arcade Audio.**
- **454 Playable Units & 393 Equipments:** Imported from Global World Flipper datasets with elemental wheel (`Fire > Wind > Thunder > Water > Fire` and `Light <-> Dark`), Mana Boards (6 unlockable ability nodes), Leveling, and Uncapping.
- **12 Story Worlds, 14 Raid Bosses (Adv/Godly), & 6 Kaleidoscope Dungeons.**
- **Portal Gacha Summon:** Animated Pinball Pachinko Sphere Drop with 1x / 10x pulls.

## Building the APK
GitHub Actions automatically builds `PlanetFlipper-debug.apk` on every push to `main` via Gradle 8.7 (`./gradlew testDebugUnitTest assembleDebug`) and publishes it under **Releases** and **Actions Artifacts**.
