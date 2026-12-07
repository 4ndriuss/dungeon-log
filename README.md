# DungeonLog

**An offline-first Dungeons & Dragons 5e Campaign Companion for Android** — built with Java 11, XML + ViewBinding, Material 3, Room, MVVM, and Android Navigation Component.

[![Android CI](https://github.com/4ndriuss/dungeon-log/actions/workflows/android-ci.yml/badge.svg)](https://github.com/4ndriuss/dungeon-log/actions/workflows/android-ci.yml)
[![Release](https://img.shields.io/github/v/release/4ndriuss/dungeon-log?color=E0B054&label=Release)](https://github.com/4ndriuss/dungeon-log/releases)
[![License: MIT](https://img.shields.io/badge/License-MIT-E0B054.svg)](LICENSE)
[![Java 11](https://img.shields.io/badge/Java-11-ED8B00?logo=openjdk&logoColor=white)](app/build.gradle.kts)
[![Android API 24–37](https://img.shields.io/badge/Android-minSdk%2024%20%7C%20targetSdk%2037-3DDC84?logo=android&logoColor=white)](app/build.gradle.kts)
[![Material 3](https://img.shields.io/badge/Material%203-1.14.0-6750A4?logo=materialdesign&logoColor=white)](gradle/libs.versions.toml)
[![Room 2.8.5](https://img.shields.io/badge/Room-2.8.5-4285F4?logo=sqlite&logoColor=white)](gradle/libs.versions.toml)
[![Architecture MVVM](https://img.shields.io/badge/Architecture-MVVM-1F293B)](app/src/main/java/com/example/dungeonlog)
[![Offline First](https://img.shields.io/badge/Storage-Offline--First-E0B054)](app/src/main/java/com/example/dungeonlog/data/database/DungeonLogDatabase.java)

DungeonLog keeps everything players and Dungeon Masters need at the gaming table—character sheets, HP and combat resources, spellbooks, inventory and currency, campaign notes, and polyhedral dice rolling—fast, readable, and 100% functional without an internet connection.

---

## Table of Contents

- [Key Features](#key-features)
- [Screenshots](#screenshots)
- [Architecture](#architecture)
  - [MVVM Data Flow](#mvvm-data-flow)
  - [Room Database Schema](#room-database-schema)
  - [Package Structure](#package-structure)
- [Tech Stack](#tech-stack)
- [Getting Started](#getting-started)
  - [Prerequisites](#prerequisites)
  - [Build, Test & Lint Commands](#build-test--lint-commands)
- [Testing & QA](#testing--qa)
- [Roadmap](#roadmap)
- [Disclaimer](#disclaimer)
- [License](#license)

---

## Key Features

### Home Dashboard (`DashboardFragment`)
- **Active Hero Overview**: Displays the active character's level, species, class, Armor Class, HP progress bar, and Temporary HP pill, with one-tap navigation into **Combat Tracker** and **Character Sheet**.
- **Campaign Snapshot**: Live counters for total saved characters and campaign journal entries, plus a card surfacing the most recent dice roll expression, breakdown, and total.
- **Quick Actions & Onboarding**: Fast shortcuts to create a character, write a journal note, or jump to the dice roller—plus a one-tap empty-state action to seed the pre-built sample hero (**Lyra Dawnbringer**).

### Character Management & Character Sheet (`CharacterListFragment`, `CharacterFormFragment`, `CharacterSheetFragment`)
- **Multi-Character Roster & Local Portraits**: Create, edit, switch active hero, and delete characters with Room-backed persistence, `ListAdapter` diffing, and local character portraits (`PortraitManager`, 512×512 center-cropped JPEG with EXIF handling, `LruCache`, and gold monogram fallbacks across Form, Sheet, List, and Dashboard).
- **Validated Character Form**: Enforces tabletop bounds on Level (`1–20`, auto-calculating proficiency bonus on creation), Max HP (`1–999`), Current HP (`0–999`, clamped to Max HP), AC (`1–50`), Initiative (`-20–30`), Speed (`0–300`), Proficiency Bonus (`1–12`), and all six Ability Scores (`1–30`) with live modifier previews.
- **Interactive Tap-to-Roll Character Sheet**: Parchment-styled sheet displaying vitals, ability modifiers (`floorDiv(score - 10, 2)`), a **Normal / Adv / Dis** roll-mode strip, tap-to-roll Initiative, Ability Checks, Saving Throws (long-press to toggle proficiency), and all 18 D&D 5e Skills (tap row to roll, tap `PRO` badge to toggle proficiency) logging directly into Roll History, plus a 5-denomination coin readout and direct links to Combat, Spellbook, and Inventory.
- **Attacks & Spellcasting Card**: Displays automatic **Spell Save DC** (`8 + prof + mod`) and one-tap **Spell Attack** rolls for spellcasters alongside custom weapon/spell rows (`AttackStore`, with class-aware starter defaults), one-tap **Hit** rolls (respecting Normal/Adv/Dis with inline **Roll Dmg** / **Crit Dmg!** Snackbar actions), and **Damage** rolls (long-press for doubled critical hit dice).
- **Guided Level-Up Flow**: One-tap **Level Up** dialog (`Levels 1–20`) with class Hit Die auto-selection, **Take Average** (`die/2 + 1`) vs **Roll Hit Die** HP gain (`min 1 HP`), optional Ability Score Improvements (`+2` or `+1/+1` with ASI milestone highlights at levels `4/8/12/16/19`), retroactive CON-modifier HP scaling, DEX initiative sync, and automatic Proficiency Bonus & Hit Dice updates.

### Combat Tracker (`CombatTrackerFragment`)
- **Tabletop-Sized HP Controls**: High-touch-target (`52dp`) quick adjustment buttons (`-5`, `-1`, `+1`, `+5`) alongside custom **Damage**, **Heal**, and **Temp HP** dialogs. Damage absorbs Temporary HP first before reducing Current HP (clamped at `0`), and healing clamps at Max HP.
- **Dynamic Status Feedback**: Color-coded HP bar transitions between emerald (`> 50%`), gold (`≤ 50%`), and crimson (`≤ 25%`).
- **Session Resources**: Hit Dice spend/recover counters, configurable Level `1–9` Spell Slot counters (`-1`/`+1`), and toggleable chips for all 15 standard D&D 5e conditions (`Blinded`, `Charmed`, `Deafened`, `Exhaustion`, `Frightened`, `Grappled`, `Incapacitated`, `Invisible`, `Paralyzed`, `Petrified`, `Poisoned`, `Prone`, `Restrained`, `Stunned`, `Unconscious`).
- **Class Feature Counters**: Tracks limited-use class abilities (`ClassFeatureStore` — e.g., *Channel Divinity*, *Action Surge*, *Rage*, *Bardic Inspiration*, *Ki Points*, *Arcane Recovery*, with class-aware defaults) featuring inline `−`/`+` charges and automatic recharge on **Short Rest** or **Long Rest**.
- **Short Rest & Long Rest**:
  - **Short Rest**: Interactive Hit Dice dialog that auto-selects your class Hit Die (`d6`/`d8`/`d10`/`d12`, with manual override), lets you spend `0..remaining` Hit Dice with a live rolling formula preview (`NdX + CON×N`), enforces D&D 5e's minimum `1 HP` per die, clamps HP at Max HP, clears Death Saves on recovery, recharges Short Rest class features, and reports the per-die roll breakdown.
  - **Long Rest**: Confirmed one-tap recovery that restores HP to Max HP, clears Temporary HP, resets all used spell slots, Concentration, and Death Saves, recharges Short & Long Rest class features, and recovers half of total Hit Dice (minimum `1`).
- **Death Saving Throws**: Automatically surfaces at `0 HP` (or while marks exist) with tappable `3` emerald Success pips and `3` crimson Failure pips, **Stabilized** / **Fallen** badges, persistent per-character state (`DeathSaveStore`), auto-reset on healing or rest, and a one-tap **Roll Death Save (d20)** button handling D&D 5e Natural 20 (`+1 HP` & reset), Natural 1 (`+2` failures), `10–19` (`+1` success), and `2–9` (`+1` failure).
- **Concentration Tracker & Auto CON Saves**: Tracks the active concentrating spell (`ConcentrationStore`, synced live with Spellbook), provides one-tap **CON Save** rolling (`1d20 + CON save mod`), automatically prompts a **DC `max(10, floor(damage / 2))`** Concentration check when taking damage, and auto-clears Concentration at `0 HP` or on Long Rest.
- **Encounter Initiative Tracker & Saved DM Presets**: Integrated round & turn-order tracker with **Roll Hero** (`1d20 + initiative`), custom combatant dialog with built-in d20 roller, automatic initiative + Dex tie-breaking, active-turn highlighting, **Prev / Next Turn** round cycling, quick combatant HP adjustments, reusable **Encounter Presets** (`EncounterPresetStore` — save current NPCs or **Roll & Load** saved monster rosters in one tap), and persistent encounter state (`InitiativeStore`).

### Spellbook (`SpellbookFragment`)
- **Full Spell CRUD & One-Tap Casting**: Add, edit, and delete cantrips (`Level 0`) and leveled spells (`Levels 1–9`) with school, casting time, range, duration, components, description, `CONC` / `CONCENTRATING` badges, and prepared status. Tap **Cast** to spend a slot (with an instant upcasting slot chooser when higher-level slots are available) and automatically activate Concentration for concentration spells.
- **Search, Filter & Expand**: Real-time filtering by name, school, or description combined with chip filters (`All`, `Prepared`, `Cantrips`, and `Level 1`–`Level 9`), plus tap-to-expand spell descriptions.
- **Synced Spell Slots**: Compact Level `1–9` slot tiles with inline `−`/`+`, **Configure**, and **Reset Used** controls shared with the Combat Tracker.
- **Open5e / 5e SRD Spell Lookup (Retrofit)**: Optional **Browse SRD** dialog powered by Retrofit + Gson targeting the open-licensed Open5e v1 SRD API (`wotc-srd`) with automatic fallback to the 5e SRD API (`dnd5eapi.co`), supporting search, level filtering, offline/retry handling, and one-tap offline import into Room.

### Inventory & Currency (`InventoryFragment`)
- **Equipment & Weight Tracking**: Add, edit, and delete items with quantity, unit weight, description, and equipped state. Inline `−`/`+` quantity steppers and equipped switches persist immediately, while Room computes total carried weight (`SUM(weight * quantity)`).
- **Loadout Filtering**: Switch between **All** and **Equipped** items.
- **Currency Pouch**: Tracks Platinum (`PP`), Gold (`GP`), Electrum (`EP`), Silver (`SP`), and Copper (`CP`) with a validated coin editor dialog.

### Campaign Journal (`JournalFragment`, `JournalEditorFragment`)
- **Categorized Notes**: Record **Session** recaps, **NPC** profiles, **Location** entries, and general **Note** items with comma-separated `#tags`.
- **Character Linking**: Optionally link an entry to a specific character or keep it campaign-wide; linked notes survive character deletion safely via `ON DELETE SET NULL`.
- **Instant Search & Filtering**: Filter by category chips while searching across title, body content, and tags simultaneously.

### Dice Roller (`DiceRollerFragment`)
- **Polyhedral Dice Set & Advantage / Disadvantage**: Roll `d4`, `d6`, `d8`, `d10`, `d12`, `d20`, and `d100` with dice count (`1–20`), modifier (`-20` to `+20`, with one-tap reset), and **Normal / Advantage / Disadvantage** roll modes for single `1d20` checks.
- **Quick Roll Presets**: Pin custom named presets (`DicePresetStore`, e.g., *Attack Roll*, *Fireball*, *Healing Word*) as one-tap chips that roll immediately and log labeled entries into Roll History.
- **Animated Breakdown & Criticals**: Displays individual die results alongside the total with scale animation, highlighting **Natural 20** (emerald) and **Natural 1** (crimson) on single `1d20` (and Adv/Dis kept-die) rolls.
- **Persistent Roll History**: Stores recent rolls in Room (displaying the latest 50 with relative timestamps) with an optional confirmation dialog before clearing history.

### 5e SRD Compendium — Codex (`CompendiumFragment`, `CompendiumDetailFragment`)
- **5th Bottom Navigation Tab (`Codex`)**: Unified search across **9 open-license 5e SRD categories** (`Rules`, `Conditions`, `Monsters`, `Equipment`, `Magic Items`, `Spells`, `Classes`, `Species`, `Skills`) plus a **Saved** bookmarks tab, backed by `dnd5eapi.co` (`api/2014`) with automatic disk caching (`filesDir/compendium_cache/`) so opened and bookmarked entries stay readable offline at the table.
- **Parchment Stat-Block & Rule Reader**: Full-screen warm parchment reader displaying formatted rules with tappable child sub-rule chips, condition effects, complete Monster stat blocks (AC, HP, Speed, 6 Ability Scores + modifiers, Senses, Languages, Resistances/Immunities, Special Abilities, Actions, Legendary Actions), and gear/spell stats.
- **One-Tap Tabletop Actions**:
  - **Monsters → Roll & Add to Initiative**: Rolls `1d20 + DEX mod` and inserts the monster with its real HP & AC directly into the active hero's **Initiative Tracker**.
  - **Equipment & Magic Items → Add to Pack**: Adds the item (weight & description) straight into the active hero's Room **Inventory**.
  - **Spells → Add to Spellbook**: Saves the spell straight into the active hero's offline Room **Spellbook**.

### Fantasy Dual-Mode Theme & Settings (`SettingsFragment`, `PreferencesManager`, `SampleDataSeeder`)
- **Dual Fantasy Palettes**: Switch live between **Dark Obsidian** (`#111622` obsidian navy canvas, `#1F293B` slate cards, `#E0B054` gold accent, `#F3E8D2` warm parchment accents — default), **Light Parchment** (`#EFE6D4` daylight parchment canvas, `#FBF7EE` cards, `#8E5F14` bronze-gold accent), or **Follow Device System**.
- **Destructive-Action Safeguard**: Toggleable *"Confirm before deleting characters, items, spells, or notes"* switch (enabled by default) respected across Characters, Inventory, Spellbook, Journal, and Dice History.
- **Starter Hero Seeder**: One-tap insertion of **Lyra Dawnbringer** (Level 5 Half-Elf Cleric, Acolyte) preloaded with 5 inventory items, 5 spells, and 2 campaign journal entries for instant exploration or portfolio demos.
- **Portable JSON Export & Import (Schema v2)**: Export any character—including items, spells, linked journal notes, **Class Feature Counters**, **Attacks**, **Death Saves**, and **Concentration**—to a portable `.json` file via Android Storage Access Framework (`CreateDocument`), and import v1 or v2 `.json` backups (`OpenDocument`) transactionally with validated schema bounds and automatic ID remapping.

---

## Screenshots

> [!TIP]
> All 18 views below were captured on a **Pixel 9 (Android 17 / API 37)** emulator using the built-in *Lyra Dawnbringer* sample hero and live 5e SRD data. See [docs/QA_AND_SCREENSHOT_GUIDE.md](docs/QA_AND_SCREENSHOT_GUIDE.md) for the full QA checklist and capture workflow.

| Screen | Dark Obsidian Navy (Default) | Light Parchment |
| :--- | :---: | :---: |
| **Home Dashboard** | ![Dashboard Dark](docs/screenshots/dashboard_dark.png) | ![Dashboard Light](docs/screenshots/dashboard_light.png) |
| **Character Sheet** | ![Character Sheet Dark](docs/screenshots/character_sheet_dark.png) | ![Character Sheet Light](docs/screenshots/character_sheet_light.png) |
| **Combat Tracker** | ![Combat Tracker Dark](docs/screenshots/combat_tracker_dark.png) | ![Combat Tracker Light](docs/screenshots/combat_tracker_light.png) |
| **Spellbook** | ![Spellbook Dark](docs/screenshots/spellbook_dark.png) | ![Spellbook Light](docs/screenshots/spellbook_light.png) |
| **Inventory & Currency** | ![Inventory Dark](docs/screenshots/inventory_dark.png) | ![Inventory Light](docs/screenshots/inventory_light.png) |
| **Campaign Journal** | ![Campaign Journal Dark](docs/screenshots/campaign_journal_dark.png) | ![Campaign Journal Light](docs/screenshots/campaign_journal_light.png) |
| **Dice Roller** | ![Dice Roller Dark](docs/screenshots/dice_roller_dark.png) | ![Dice Roller Light](docs/screenshots/dice_roller_light.png) |
| **5e SRD Codex** | ![Codex Dark](docs/screenshots/codex_dark.png) | ![Codex Light](docs/screenshots/codex_light.png) |
| **Codex Monster Stat Block** | ![Codex Monster Dark](docs/screenshots/codex_monster_dark.png) | ![Codex Monster Light](docs/screenshots/codex_monster_light.png) |

---

## Architecture

DungeonLog uses a single-activity **MVVM** architecture hosted by `MainActivity` (`NavHostFragment` + `MaterialToolbar` + `BottomNavigationView` for the 5 top-level tabs: Home, Characters, Journal, Dice, and Codex, plus a global Settings action in the top app bar).

### MVVM Data Flow

```mermaid
flowchart LR
    UI["UI Layer - Fragments, Adapters, ViewBinding"]
    VM["ViewModel Layer - AndroidViewModel and LiveData"]
    REPO["Repository Layer - 4-Thread ExecutorService"]
    DAO["Room DAOs - SQL Queries and Mutations"]
    DB[("Room SQLite - dungeon_log.db")]
    PREFS[("PreferencesManager - dungeon_log_prefs")]

    UI -- "User actions and form saves" --> VM
    VM -- "LiveData state updates" --> UI
    VM -- "Async writes and queries" --> REPO
    REPO -- "Background DB ops" --> DAO
    DAO -- "Read / Write" --> DB
    DB -- "Reactive LiveData" --> VM
    UI -- "Theme, active hero, delete guard" --> PREFS
    VM -- "Active hero ID" --> PREFS
```

### Room Database Schema

`DungeonLogDatabase` (`version = 1`, `dungeon_log.db`) defines 5 Room entities with explicit relational integrity and indexed foreign keys:

- `items.characterId` → `characters.id` (`ON DELETE CASCADE`, indexed)
- `spells.characterId` → `characters.id` (`ON DELETE CASCADE`, indexed)
- `journal_entries.characterId` → `characters.id` (`ON DELETE SET NULL`, nullable, indexed)
- `dice_rolls` is a standalone roll history table.

```mermaid
erDiagram
    characters {
        int id PK
        string name
        string species
        string characterClass
        string background
        int level
        int currentHp
        int maxHp
        int tempHp
        int armorClass
        int initiative
        int speed
        int proficiencyBonus
        int strength
        int dexterity
        int constitution
        int intelligence
        int wisdom
        int charisma
        int hitDiceTotal
        int hitDiceUsed
        string conditions
        string proficientSaves
        string proficientSkills
        string spellSlotsMax
        string spellSlotsUsed
        int cp
        int sp
        int ep
        int gp
        int pp
        long updatedAt
    }

    items {
        int id PK
        int characterId FK
        string name
        int quantity
        double weight
        boolean equipped
        string description
    }

    spells {
        int id PK
        int characterId FK
        string name
        int level
        string school
        string castingTime
        string range
        string duration
        string components
        string description
        boolean prepared
    }

    journal_entries {
        int id PK
        int characterId FK "nullable"
        string title
        string content
        string category
        string tags
        long createdAt
        long updatedAt
    }

    dice_rolls {
        int id PK
        string expression
        string breakdown
        int modifier
        int total
        long rolledAt
    }

    characters ||--o{ items : "ON DELETE CASCADE"
    characters ||--o{ spells : "ON DELETE CASCADE"
    characters |o--o{ journal_entries : "ON DELETE SET NULL"
```

### Package Structure

```text
app/src/main/java/com/example/dungeonlog/
├── MainActivity.java
├── data/
│   ├── dao/
│   │   ├── CharacterDao.java
│   │   ├── DiceRollDao.java
│   │   ├── ItemDao.java
│   │   ├── JournalDao.java
│   │   └── SpellDao.java
│   ├── database/
│   │   └── DungeonLogDatabase.java
│   ├── entity/
│   │   ├── CharacterEntity.java
│   │   ├── DiceRollEntity.java
│   │   ├── ItemEntity.java
│   │   ├── JournalEntryEntity.java
│   │   └── SpellEntity.java
│   └── repository/
│       ├── CharacterRepository.java
│       ├── DiceRepository.java
│       ├── InventoryRepository.java
│       ├── JournalRepository.java
│       └── SpellbookRepository.java
├── ui/
│   ├── character/
│   │   ├── CharacterAdapter.java
│   │   ├── CharacterFormFragment.java
│   │   ├── CharacterListFragment.java
│   │   └── CharacterSheetFragment.java
│   ├── combat/
│   │   └── CombatTrackerFragment.java
│   ├── dashboard/
│   │   └── DashboardFragment.java
│   ├── dice/
│   │   ├── DiceRollAdapter.java
│   │   └── DiceRollerFragment.java
│   ├── inventory/
│   │   ├── InventoryFragment.java
│   │   └── ItemAdapter.java
│   ├── journal/
│   │   ├── JournalAdapter.java
│   │   ├── JournalEditorFragment.java
│   │   └── JournalFragment.java
│   ├── settings/
│   │   └── SettingsFragment.java
│   └── spellbook/
│       ├── SpellAdapter.java
│       └── SpellbookFragment.java
├── utils/
│   ├── DndMath.java
│   ├── NavArgs.java
│   ├── PreferencesManager.java
│   ├── SampleDataSeeder.java
│   └── ValidationUtils.java
└── viewmodel/
    ├── CharacterViewModel.java
    ├── CombatViewModel.java
    ├── DashboardViewModel.java
    ├── DiceViewModel.java
    ├── InventoryViewModel.java
    ├── JournalViewModel.java
    └── SpellbookViewModel.java
```

---

## Tech Stack

| Layer | Technology | Version |
| :--- | :--- | :--- |
| Language & Bytecode | Java | 11 (`sourceCompatibility` / `targetCompatibility`) |
| Android SDK | `minSdk` / `targetSdk` / `compileSdk` | `24` / `37` / `37` |
| Build Tooling | Android Gradle Plugin / Gradle | `9.3.3` / `9.5.0` |
| UI & Styling | XML + ViewBinding, Material Components, ConstraintLayout, RecyclerView | `1.14.0` / `2.2.2` / `1.4.0` |
| Core AndroidX | AppCompat, Core SplashScreen | `1.8.0` / `1.2.0` |
| Persistence | Room (`room-runtime`, `room-compiler`), SharedPreferences | `2.8.5` |
| Architecture | Lifecycle (`viewmodel`, `livedata`, `common-java8`) | `2.11.1` |
| Navigation | Navigation Component (`navigation-fragment`, `navigation-ui`) | `2.10.2` |
| Networking (Optional SRD) | Retrofit + Gson Converter | `3.0.0` |
| Testing | JUnit 4, AndroidX Test Ext JUnit, Espresso Core | `4.13.2` / `1.3.0` / `3.7.0` |

---

## Getting Started

### Prerequisites

- **Android Studio** with **Android SDK Platform 37** installed.
- **Android Emulator** or physical Android device running **Android 7.0 (API 24) or higher**.
- **Gradle Daemon JDK**: Configured via Foojay toolchain provisioning (`gradle/gradle-daemon-jvm.properties` targeting JDK 25), while application bytecode compiles to **Java 11**.

### Clone & Run

```bash
git clone https://github.com/4ndriuss/dungeon-log.git
cd dungeon-log
```

1. Open the repository root in **Android Studio** and allow Gradle Sync to finish.
2. Select an Android emulator or connected device (API 24+).
3. Click **Run (`app`)**, or build from the command line below.
4. On first launch, tap **Load Sample Character** on the Home Dashboard (or open **Settings → Add Sample Character (Lyra Dawnbringer)**) to populate a complete Level 5 Cleric with gear, spells, and journal entries.

### Build, Test & Lint Commands

Use `./gradlew` on macOS/Linux or `.\gradlew.bat` on Windows PowerShell:

```bash
# Build the debug APK
./gradlew assembleDebug

# Run local JVM unit tests
./gradlew testDebugUnitTest

# Run instrumented tests on a connected device or emulator
./gradlew connectedDebugAndroidTest

# Run Android Lint static analysis
./gradlew lintDebug

# Build the R8-minified & resource-shrunk release APK
./gradlew assembleRelease
```

> [!NOTE]
> Every push and pull request targeting `main` automatically runs `assembleDebug`, `testDebugUnitTest`, `lintDebug`, and minified `assembleRelease` via [`.github/workflows/android-ci.yml`](.github/workflows/android-ci.yml), archiving JUnit, Lint (HTML + SARIF), and R8 mapping artifacts. Pushing a `v*` tag triggers [`.github/workflows/release.yml`](.github/workflows/release.yml) to publish a verified GitHub Release with sideloadable & R8 APKs, mapping file, and SHA-256 checksums. See [CHANGELOG.md](CHANGELOG.md) for release history.

---

## Testing & QA

Local unit tests (`179` tests across `17` suites under `app/src/test/java/com/example/dungeonlog/`) and instrumented Room persistence tests (`15` tests across `3` suites under `app/src/androidTest/java/com/example/dungeonlog/`) verify core tabletop math, validation, filtering, v1/v2 JSON backup, initiative ordering, Short Rest & Death Saves, Class Feature recharge, Attacks & Spellcasting, Saved Encounter Presets, Advantage/Disadvantage & presets, Concentration & spell casting, Level-Up rules, SRD mapping, Compendium parsing/filtering/actions, portrait helpers, and database integrity:

- `CharacterBackupCodecTest` — pure-Java Schema v2 JSON round-trip serialization/deserialization (including Class Features, Attacks, Death Saves, Concentration), v1 backward compatibility, Unicode/escape handling, numeric clamping, and malformed payload rejection.
- `CombatLogicTest` — damage/Temp HP absorption, healing clamping, Long Rest Hit Dice recovery and spell slot reset, condition toggling, and saving throw / skill modifier calculations.
- `CompendiumActionMapperTest` — Monster → `InitiativeCombatant`, Item → `ItemEntity`, and Spell → `SpellEntity` mapping and clamping.
- `CompendiumFilterTest` — case-insensitive search filtering across Compendium names, subtitles, and category labels.
- `CompendiumJsonParserTest` — parsing all 9 live `dnd5eapi.co` SRD schemas (Rules, Conditions, Monsters, Equipment, Magic Items, Spells, Classes, Species, Skills), fractional CR formatting, and null-field safety.
- `DiceRollerLogicTest` — bounds for `d4`–`d100`, multi-dice positive/negative modifiers, and single-`d20` Natural 20 / Natural 1 detection.
- `DndMathTest` — ability modifiers (including odd/negative scores), modifier formatting, proficiency tiers, damage/Temp HP absorption, healing clamping, CSV round-trips, and dice rolls.
- `EdgeCaseValidationTest` — whitespace, negative/overflow numeric strings, `NaN`/`Infinity` doubles, malformed CSV inputs, and boundary clamping.
- `FeaturesAttacksPresetsTest` — Class Feature Counter clamping, class defaults & Short/Long Rest recharge, Weapon Attack / Critical Hit dice doubling / Spell Save DC calculation, Saved DM Encounter Preset initiative rolling, and store serialization round-trips.
- `InitiativeTrackerTest` — initiative sorting & tie-breaking, active-turn preservation on insert/delete, round wrapping, HP clamping, and persistence round-trips.
- `InventorySpellbookLogicTest` — carried weight calculation, equipped filtering, spell filtering (prepared, level, search), and spell slot clamping.
- `JournalFilterTest` — category filtering, case-insensitive title/content/tag search, and combined filters.
- `PortraitManagerTest` — monogram initials generation, image downsample sizing, and deterministic portrait filenames.
- `ShortRestAndDeathSaveTest` — class-based Hit Die selection, Death Saving Throw pip toggling, d20 Natural 20 / Natural 1 / threshold rules, Short Rest multi-die healing with minimum `1 HP` per die, HP clamping, and Hit Dice spending bounds.
- `SrdSpellMapperTest` — Open5e SRD DTO mapping, level clamping, concentration/ritual formatting, higher-level text merging, and null safety.
- `TabletopUpgradesTest` — Advantage/Disadvantage d20 rolls & kept-die criticals, Quick Dice Presets clamping & serialization, D&D 5e Concentration DC & duration detection, Guided Level-Up calculations (HP, ASI, retroactive CON HP, initiative delta, bounds), and Spellbook slot/upcast eligibility.
- `ValidationUtilsTest` — blank checks, integer/double parsing (`NaN`/invalid input safety), clamping, and inclusive range validation.
- `CharacterBackupTest`, `DungeonLogDatabaseTest` & `DungeonLogAppContextTest` (`androidTest`) — live Room persistence for all 5 entities, SQL carried-weight totals, foreign-key `CASCADE` / `SET NULL` integrity, dice roll ordering, and transactional JSON export/re-import with fresh ID remapping.

For the full manual QA verification matrix (screen sizes, landscape rotation, theme switching, persistence across force-stop, invalid inputs, and delete confirmations) and portfolio screenshot capture workflow, see [docs/QA_AND_SCREENSHOT_GUIDE.md](docs/QA_AND_SCREENSHOT_GUIDE.md).

---

## Roadmap

### MVP (Phases 1–5)
- [x] **Phase 1 — Foundation**: Android Java 11 project setup, Material 3 dual theme, Navigation graph (`nav_graph.xml`), 5-table Room schema (`DungeonLogDatabase`), DAOs, and repositories.
- [x] **Phase 2 — Character Sheet**: Multi-character roster, validated Create/Edit character form with live modifier previews, and scrollable Character Sheet with interactive saves and skills.
- [x] **Phase 3 — Session Tools**: Combat Tracker (HP/Temp HP, Hit Dice, Conditions, Spell Slots, Long Rest), Inventory & 5-coin currency pouch, Spellbook with search/filters/slots, and Dice Roller with persisted history.
- [x] **Phase 4 — Campaign Notes**: Categorized Campaign Journal (`SESSION`, `NPC`, `LOCATION`, `NOTE`), character association (`SET_NULL`), tag normalization, search/filter chips, and empty states.
- [x] **Phase 5 — Polish & Portfolio Readiness**: Custom fantasy adaptive app icon & AndroidX Splash Screen, Dark Obsidian & Light Parchment themes, hardened dialog/form validation, modular string resources & Android Lint cleanup, expanded unit & Room persistence instrumented tests, QA checklist, and portfolio documentation.

### Phase 6 — Enhancements
- [x] **Export / Import & Local Backup**: Portable JSON character sheet export/import via Android Storage Access Framework with transactional Room import and ID remapping.
- [x] **Encounter Initiative Tracker**: Turn-order tracker inside Combat Tracker with Hero auto-roll, custom combatants, tie-breaking, round cycling, and local persistence.
- [x] **Open-License SRD Spell Reference & Actionable Compendium (Codex)**: 5th bottom tab (`Codex`) with searchable Rules, Conditions, Bestiary, Equipment, Magic Items, Spells, Classes, Species, and Skills powered by Retrofit + local offline cache + bookmarks + one-tap **Add to Initiative**, **Add to Pack**, and **Add to Spellbook**.
- [x] **Local Character Portraits**: Local image picker with safe downsampling, 512×512 square cropping, EXIF handling, `LruCache`, and gold monogram fallbacks.
- [ ] **Cloud Sync & Accounts**: Firebase Authentication and Cloud Firestore multi-device synchronization.
- [ ] **Party & Campaign Sharing**: Shared party rosters and DM-managed campaign boards.

---

## Disclaimer

> **Dungeons & Dragons** (D&D) is a trademark of **Wizards of the Coast LLC**. DungeonLog is an unofficial, fan-made companion application and is not affiliated with, endorsed, sponsored, or specifically approved by Wizards of the Coast. All bundled sample data (including *Lyra Dawnbringer*, sample gear, spells, and campaign notes) is original placeholder content created specifically for demonstration; no copyrighted rulebook text or artwork is included.

---

## License

This project is licensed under the **MIT License** — see the [LICENSE](LICENSE) file for details.
