# Changelog

All notable changes to **DungeonLog** are documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.0] - 2026-12-07

First complete offline-first release of **DungeonLog**, an Android Dungeons & Dragons 5e Campaign Companion built with Java 11, XML + ViewBinding, Material 3, Room 2.8.5, MVVM, and Android Navigation Component.

### Added
- **Home Dashboard & Onboarding**: Active hero vitals card (HP bar, Temp HP pill, AC, quick links to Combat Tracker and Character Sheet), campaign character & journal counters, latest dice roll preview, and one-tap **Lyra Dawnbringer** sample cleric seeder.
- **Character Roster, Portraits & Validated Form**: Multi-character Room persistence, local 512×512 square-cropped JPEG portraits (`PortraitManager` with EXIF rotation, `LruCache`, and gold monogram fallbacks), and bounded tabletop form validation with live ability modifier previews.
- **Interactive Tap-to-Roll Character Sheet**:
  - **Normal / Advantage / Disadvantage** roll mode strip wired directly to Initiative, all 6 Ability Cards, Saving Throws (long-press to toggle proficiency), and all 18 D&D 5e Skills (tap row to roll, tap `PRO` badge to toggle proficiency), logging straight to Roll History.
  - **Attacks & Spellcasting Card**: Automatic **Spell Save DC** (`8 + prof + mod`) and one-tap **Spell Attack** rolls for spellcasters, custom weapon/spell rows with class-aware defaults, one-tap **Hit** rolls (with inline **Roll Dmg** / **Crit Dmg!** Snackbar actions), and **Damage** rolls (long-press for doubled critical hit dice).
  - **Guided Level-Up Flow**: Levels `1–20` dialog with class Hit Die auto-selection, Take Average vs Roll Hit Die HP gain (min `1 HP`), optional Ability Score Improvements (`+2` or `+1/+1`, ASI milestone highlights at `4/8/12/16/19`), retroactive CON-modifier HP scaling, DEX initiative sync, and automatic Proficiency Bonus & Hit Dice updates.
- **Combat Tracker**:
  - High-touch-target (`52dp`) HP controls (`-5`, `-1`, `+1`, `+5`) plus custom **Damage**, **Heal**, and **Temp HP** dialogs with Temp HP absorption and color-coded HP bar.
  - **Death Saving Throws**: Auto-surfaces at `0 HP` (or while marks exist) with tappable emerald Success / crimson Failure pips, Stabilized / Fallen badges, persistent per-character state, auto-reset on healing/rest, and one-tap d20 Death Save rolling (Nat 20 restores `1 HP` & resets; Nat 1 adds `2` failures).
  - **Concentration Tracker & Auto CON Saves**: Tracks active concentrating spell synced live with Spellbook, one-tap CON Save rolling, automatic **DC `max(10, floor(damage / 2))`** check prompt on taking damage, and auto-clear at `0 HP` or on Long Rest.
  - **Class Feature Counters**: Limited-use class features with class-aware defaults (*Channel Divinity*, *Action Surge*, *Rage*, *Bardic Inspiration*, *Ki Points*, etc.) and automatic recharge on **Short Rest** or **Long Rest**.
  - **Short Rest & Long Rest**: Interactive Short Rest Hit Dice dialog (`NdX + CON×N`, min `1 HP` per die, class Hit Die auto-selection) and confirmed Long Rest recovery.
  - **Encounter Initiative Tracker & Saved DM Presets**: Round/turn-order tracker with **Roll Hero**, custom combatants with d20 roller, Dex tie-breaking, quick HP steppers, and reusable **Encounter Presets** (*Goblin Ambush*, *Crypt Guardians*, plus save/load custom rosters).
  - **Conditions & Spell Slots**: Toggleable chips for all 15 standard D&D 5e conditions and configurable Level `1–9` spell slot counters.
- **Spellbook & Open-License SRD Lookup**: Full CRUD for cantrips and Levels `1–9` spells, search & filter chips, one-tap **Cast** with upcasting slot chooser and live Concentration sync, plus Retrofit `3.0.0` **Browse SRD** lookup (Open5e v1 with automatic `dnd5eapi.co` fallback) for offline Room import.
- **5e SRD Codex Compendium**: 5th bottom navigation tab covering 9 open-license 5e SRD categories (`Rules`, `Conditions`, `Monsters`, `Equipment`, `Magic Items`, `Spells`, `Classes`, `Species`, `Skills`) + offline disk cache, **Saved** bookmarks, parchment stat-block reader, and one-tap **Roll & Add to Initiative**, **Add to Pack**, and **Add to Spellbook** actions.
- **Inventory & Currency Pouch**: Equipment CRUD, inline quantity steppers, equipped toggles, live SQL total carried weight, and 5-denomination coin pouch (`PP/GP/EP/SP/CP`).
- **Campaign Journal**: Categorized `SESSION`, `NPC`, `LOCATION`, and `NOTE` entries with `#tags`, search/category filtering, and safe character linking (`ON DELETE SET NULL`).
- **Dice Roller**: Polyhedral `d4`–`d100` roller, **Normal / Advantage / Disadvantage** mode for `1d20` rolls with kept-die Nat 20/1 detection, custom **Quick Roll Presets**, animated roll totals, and persistent Room history.
- **Dual Fantasy Themes & Backup v2**: Live switching between **Dark Obsidian** and **Light Parchment**, delete-confirmation guard, and **Schema v2** portable `.json` character export/import (including Class Features, Attacks, Death Saves, and Concentration, with full v1 backward compatibility).
- **Engineering, CI & Release Hardening**: `179` JVM unit tests (`17` suites), `15` Room/Backup instrumented tests (`3` suites), **`0` Android Lint findings**, R8 code & resource shrinking (`2.59 MB` release APK), and automated GitHub Actions CI + tag-triggered Release pipeline.
