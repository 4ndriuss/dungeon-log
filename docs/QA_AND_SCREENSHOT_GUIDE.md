# DungeonLog — Phase 5 QA Checklist & Portfolio Screenshot Guide

This guide operationalizes **Section 14 (Definition of Done)** and **Phase 5 (Polish & Portfolio Readiness)** of [DungeonLog_Project_Plan.md](../DungeonLog_Project_Plan.md). Use **Part 1** to verify release readiness across devices, orientations, themes, edge cases, and persistence, and **Part 2** to capture the 14 portfolio screenshots referenced in [README.md](../README.md).

---

## Part 1: Manual QA Verification Checklist

### 1.0 Automated Pre-Flight Checks

Run all automated checks from the repository root before starting manual device QA (use `./gradlew` on macOS/Linux or `.\gradlew.bat` on Windows PowerShell):

- [ ] `./gradlew assembleDebug` succeeds with 0 errors.
- [ ] `./gradlew testDebugUnitTest` passes all 62 local unit tests across 7 suites (`CombatLogicTest`, `DiceRollerLogicTest`, `DndMathTest`, `EdgeCaseValidationTest`, `InventorySpellbookLogicTest`, `JournalFilterTest`, `ValidationUtilsTest`).
- [ ] `./gradlew lintDebug` completes with no fatal/blocking lint issues.
- [ ] `./gradlew connectedDebugAndroidTest` passes all 11 instrumented tests (`DungeonLogDatabaseTest`, `DungeonLogAppContextTest`) on a running emulator or physical device.

---

### 1.1 Definition of Done (Section 14) Functional Matrix

| DoD Criterion | Verification Steps | Expected Result | Status |
| :--- | :--- | :--- | :---: |
| **Create, edit, and delete characters** | 1. Tap **Characters → FAB (+)**, fill valid stats, tap **Save**.<br>2. Re-open character via edit icon, change level/name/HP, tap **Save**.<br>3. Delete a character that owns items, spells, and a linked journal entry. | Character is created, marked active, updated on Character Sheet & List, and removed on delete. Linked items and spells cascade-delete (`ON DELETE CASCADE`); linked journal entry remains intact as campaign-wide (`ON DELETE SET NULL`). | [ ] |
| **Data persists after app closure** | Modify HP, Temp HP, Hit Dice, Conditions, Spell Slots, Inventory, Currency, Spells, Journal entries, Dice rolls, and Settings, then force-stop and relaunch (see [Section 1.5](#15-persistence-across-force-stop--cold-relaunch)). | Every database record (`dungeon_log.db`) and preference (`dungeon_log_prefs`) restores identically after cold start. | [ ] |
| **Track HP during a session** | Open **Combat Tracker** and test `-5`, `-1`, `+1`, `+5`, **Damage**, **Heal**, **Temp HP**, **Hit Dice**, **Spell Slots**, **Conditions**, and **Long Rest**. | Damage absorbs Temp HP before Current HP and clamps at `0`; healing clamps at Max HP; HP bar shifts emerald (`>50%`) → gold (`≤50%`) → crimson (`≤25%`); Long Rest prompts and restores HP to Max, clears Temp HP, resets used spell slots, and recovers `max(1, hitDiceTotal / 2)` Hit Dice. | [ ] |
| **Manage inventory and spells** | **Inventory**: Add, edit, toggle Equipped, tap `−`/`+` quantity, filter `All`/`Equipped`, edit `PP/GP/EP/SP/CP`, delete.<br>**Spellbook**: Add cantrip (`0`) and leveled spells (`1–9`), tap card to expand description, toggle Prepared, search by name/school/description, filter by chips, configure/adjust/reset slots, delete. | Live carried weight (`SUM(weight * quantity)`) and currency update immediately; spell search + chip filters combine accurately; slot changes stay synced between Spellbook and Combat Tracker. | [ ] |
| **Roll common dice with modifiers** | Open **Dice**, test every die (`d4`, `d6`, `d8`, `d10`, `d12`, `d20`, `d100`), adjust count (`1–20`), adjust modifier (`-20` to `+20`) and tap reset, roll repeatedly, clear history. | Formula preview matches controls; breakdown shows individual rolls + modifier; total animates; single `1d20` displays **Natural 20** (emerald) or **Natural 1** (crimson) badge when rolled; history persists up to 50 recent rolls and mirrors the latest roll on Home Dashboard. | [ ] |
| **Create and search journal entries** | Create entries across all 4 categories (`Session`, `NPC`, `Location`, `Note`), link one to a character and leave one `Campaign-wide`, add comma-separated tags, search by title/body/tag, combine with category chips, edit, delete. | Tags normalize and render as `#tag`; character name badge appears when linked; search + category chip filter updates in real time without lag. | [ ] |
| **Handle invalid input without crashing** | Execute all negative/empty/out-of-range cases in [Section 1.6](#16-invalid-input--boundary-validation). | Inline `TextInputLayout` errors appear and dialogs stay open until valid input is entered or canceled; app never crashes or corrupts saved rows. | [ ] |
| **Usable on common Android phone sizes** | Verify on both Compact and Standard AVDs plus rotation (Sections [1.2](#12-compact--standard-screen-sizes) and [1.3](#13-landscape--configuration-rotation)). | No clipped labels, overlapping controls, or unreachable buttons; all scrollable views reach their bottom actions cleanly. | [ ] |

---

### 1.2 Compact & Standard Screen Sizes

Test on at least **two** Android phone form factors (API 24+ minimum supported, API 34–37 recommended):

- **Compact Phone**: e.g., **Small Phone** or **Pixel 4a** (`360 × 760 dp` / `1080 × 2340 px`, `440 dpi`).
- **Standard Phone**: e.g., **Pixel 8 / Pixel 9 / Medium Phone** (`412 × 915 dp` / `1080 × 2400 px`, `420 dpi`).
- **Accessibility Font Scale Spot-Check**: Set Android **Display size and text → Font size** to **130%** on the compact device and re-check high-density screens.

Checklist across both screen sizes:
- [ ] **Bottom Navigation Bar**: All 4 tabs (**Home**, **Characters**, **Journal**, **Dice**) remain visible and labeled on top-level destinations and hide automatically on detail screens (Character Sheet, Character Form, Combat Tracker, Spellbook, Inventory, Journal Editor, Settings).
- [ ] **Dashboard**: Active hero card, HP progress bar, AC badge, stat counters, recent roll card, and quick-action buttons fit without horizontal clipping.
- [ ] **Character Form**: All 14 validated fields (including the 6 ability score inputs with live modifier readouts) scroll smoothly above the software keyboard (`adjustResize`) and keep the **Save** button reachable.
- [ ] **Character Sheet**: Vitals bar, 6 ability cards, saving throw chips, all 18 skills (each row ≥ `48dp` tall), currency line, and action buttons (Combat, Spellbook, Inventory, Edit, Delete) render cleanly without text overlap.
- [ ] **Combat Tracker**: Quick HP buttons (`-5`, `-1`, `+1`, `+5`) remain comfortably tappable (`52dp` height), Hit Dice controls, Spell Slot rows (`-1`/`+1`), 15 condition chips, and **Long Rest** button wrap cleanly without horizontal overflow.
- [ ] **Spellbook & Inventory**: Horizontal filter chip rows and spell slot tiles scroll smoothly; FAB (`+`) never permanently obscures the last list item's edit/delete buttons when scrolled to the bottom; modal dialogs (`Add Spell`, `Add Item`, `Edit Coins`, `Configure Spell Slots`) remain scrollable with the keyboard open.
- [ ] **Dice Roller**: Die selector chips (`d4`–`d100`), count/modifier steppers, large **Roll Dice** button, result readout, and recent rolls list fit cleanly on compact screens.

---

### 1.3 Landscape & Configuration Rotation

Enable auto-rotate on the test device and rotate **Portrait → Landscape → Portrait** on every screen:

- [ ] **Home Dashboard**: Active hero card, counts, and recent roll card reflow and scroll cleanly without losing hero selection.
- [ ] **Character List**: RecyclerView list and FAB remain accessible; active hero badge stays highlighted.
- [ ] **Character Form**: Unsaved text typed into inputs survives rotation; toolbar title stays accurate (`New Character` vs `Edit Character`); live ability modifiers remain displayed.
- [ ] **Character Sheet**: Scrollable parchment layout, interactive saving throw chips, and 18 skill rows remain usable in landscape.
- [ ] **Combat Tracker**: HP bar, quick damage/heal row, Hit Dice, Spell Slots, Conditions, and Long Rest remain accessible via vertical scroll.
- [ ] **Spellbook**: Current search text and selected chip filter remain applied after rotation; `Configure Spell Slots` and `Add/Edit Spell` dialogs do not crash on rotation.
- [ ] **Inventory**: `All`/`Equipped` filter selection, carried weight, coin totals, and item cards persist cleanly across rotation.
- [ ] **Campaign Journal & Journal Editor**: Active search query and category filter survive rotation; unsaved title, notes, tags, category chip, and character dropdown survive in `JournalEditorFragment`.
- [ ] **Dice Roller**: Selected die, count, modifier, and latest `DiceResult` readout remain intact (`DiceViewModel` retains state); roll history list scrolls cleanly.
- [ ] **Settings**: Selected theme radio button and confirm-delete switch state match `PreferencesManager` after rotation.

---

### 1.4 Dark Obsidian / Light Parchment Theme Switching

Open **Top App Bar → Settings (gear icon)** and test all three modes in `Appearance → Theme Mode`:

- [ ] **Dark Obsidian (Default)**: Deep navy canvas (`#111622`), slate cards (`#1F293B`), gold accent (`#E0B054`), warm parchment highlights (`#F3E8D2` with dark ink `#231A10`), light status bar icons (`windowLightStatusBar = false`).
- [ ] **Light Parchment**: Warm parchment canvas (`#EFE6D4`), ivory cards (`#FBF7EE`), bronze-gold accent (`#8E5F14`), dark ink text (`#221910`), dark status bar icons (`windowLightStatusBar = true`).
- [ ] **Follow Device System**: Matches Android system Dark Theme quick-setting toggle immediately when toggled in Android Quick Settings.
- [ ] **Live Recreation Safety**: Switching between Dark Obsidian and Light Parchment updates the UI immediately without crashes, blank screens, or lost navigation backstack.
- [ ] **Contrast Audit**: Verify text contrast on both themes across:
  - Parchment hero cards (`text_on_parchment` on `surface_parchment`)
  - Combat HP bar colors (`hp_crimson`, `accent_gold`, `heal_emerald`), Temp HP pill (`hp_temp_blue`), and Spell Slot counts (`spell_violet`)
  - Active condition chips (`hp_crimson` on `hp_crimson_container`) and proficient save chips (`accent_gold_on_container` on `accent_gold_container`)
  - Dice Roller `Natural 20` and `Natural 1` badges
- [ ] **Theme Persistence**: Force-stop the app while **Light Parchment** is active, relaunch, and confirm `MainActivity.onCreate()` applies Light Parchment immediately without flashing Dark mode.

---

### 1.5 Persistence Across Force-Stop & Cold Relaunch

1. Seed **Lyra Dawnbringer** (or create a custom hero) and make distinctive edits across every module:
   - Character: Change Current HP to `27`, Temp HP to `6`, toggle `Wisdom` save proficiency and `Stealth` skill proficiency, spend 1 Hit Die, spend 1 Level 1 spell slot, activate `Poisoned` condition.
   - Inventory: Increment `Healing Draught` quantity to `4`, toggle `Chain Mail` equipped off, add a new item (`Lantern`, qty `1`, weight `2.0`), set `GP` to `123`.
   - Spellbook: Uncheck `Prepared` on `Guiding Star`, add a new Level 2 spell (`Moonbeam`).
   - Journal: Add a new `LOCATION` entry (`Oakhaven Lighthouse`) tagged `coast,beacon` linked to the character.
   - Dice Roller: Roll `2d6 + 3` and `1d20 + 5`.
   - Settings: Switch Theme Mode to `Light Parchment` and toggle `Confirm before deleting...` to **OFF**.
2. Force-stop the app process via Android Settings or ADB:
   ```bash
   adb shell am force-stop com.example.dungeonlog
   ```
3. Relaunch DungeonLog from the launcher (or `adb shell am start -n com.example.dungeonlog/.MainActivity`).
4. Verify every single modification above is preserved:
   - [ ] Theme Mode is still **Light Parchment** and `Confirm before deleting` switch is still **OFF**.
   - [ ] Active hero on Dashboard is still the same hero with `27 / 38` HP and `+6 Temp`.
   - [ ] Character Sheet reflects updated saving throw and skill proficiencies.
   - [ ] Combat Tracker retains `27 / 38` HP, `+6` Temp HP, updated Hit Dice count, updated spell slot count, and active `Poisoned` chip.
   - [ ] Inventory retains `Lantern`, `Healing Draught` qty `4`, unequipped `Chain Mail`, recalculated total weight, and `123 GP`.
   - [ ] Spellbook retains `Moonbeam` and unprepared `Guiding Star`.
   - [ ] Campaign Journal retains `Oakhaven Lighthouse` with `#coast  #beacon` and linked character name.
   - [ ] Dice Roller history still lists the recent rolls (and Home Dashboard shows the latest roll).

---

### 1.6 Invalid Input & Boundary Validation

Test each invalid input and confirm the app blocks invalid writes gracefully without crashing:

| Screen / Dialog | Test Inputs | Expected Behavior | Status |
| :--- | :--- | :--- | :---: |
| **Character Form** (`CharacterFormFragment`) | Blank/whitespace-only Name | Shows `"This field is required"` on Name field and focuses it; does not save. | [ ] |
| **Character Form** | Level `0`, `21`, or blank | Shows `"1–20"` or `"Enter a valid number"` inline error; blocks save. | [ ] |
| **Character Form** | Max HP `0` or `1000`; Current HP `-1` or `1000` | Inline range errors (`1–999` / `0–999`); if valid Current HP > Max HP, Current HP is safely clamped to `maxHp` on save. | [ ] |
| **Character Form** | AC `0`/`51`; Initiative `-21`/`31`; Speed `-1`/`301`; Proficiency `0`/`13`; any Ability Score `0`/`31` | Shows inline range error (`1–50`, `-20–30`, `0–300`, `1–12`, `1–30`) and `--` in modifier preview for invalid ability scores. | [ ] |
| **Combat Tracker — Damage / Heal / Temp HP dialogs** | Empty input, non-numeric input, negative value (`-5`), or extreme value (`> 9999`) | Dialog stays open and displays an inline `TextInputLayout` error (`This field is required`, `Enter a valid number`, or allowed range); does not alter HP or crash. | [ ] |
| **Combat Tracker — Configure Spell Slots** | Empty input or value `> 9` (e.g., `99`) | Empty defaults to `0`; values clamp cleanly to `0–9`, and `spellSlotsUsed` clamps `≤ spellSlotsMax`. | [ ] |
| **Inventory — Add/Edit Item dialog** | Blank Name; Quantity `-1` or blank; Weight `-0.5`, `.`, or blank | Dialog stays open and displays inline errors (`This field is required`, `0 or higher`, `0.0 or higher`). | [ ] |
| **Inventory — Edit Coins dialog** | Blank or negative value in any of `PP`, `GP`, `EP`, `SP`, `CP` | Dialog stays open and flags invalid coin inputs with `"0+"`. | [ ] |
| **Spellbook — Add/Edit Spell dialog** | Blank Name; Level `-1`, `10`, or blank | Dialog stays open and displays `"This field is required"` / `"0–9"`. | [ ] |
| **Journal Editor** (`JournalEditorFragment`) | Blank/whitespace-only Title; messy tags like `"  oakhaven, , ally, oakhaven "` | Blank title shows `"This field is required"` and blocks save; messy tags deduplicate and normalize cleanly to `oakhaven,ally`. | [ ] |
| **Dice Roller** (`DiceRollerFragment`) | Repeatedly tap `−` at count `1` / modifier `-20`, or `+` at count `20` / modifier `+20` | Steppers disable at min/max bounds (`1–20` dice, `-20` to `+20` modifier); no overflow or crash. | [ ] |

---

### 1.7 Destructive-Action Confirmation Toggle

Verify **Settings → Safety & Sample Data → Confirm before deleting characters, items, spells, or notes** (`PreferencesManager.isConfirmDeleteEnabled()`, default `true`):

- **With Toggle ON (Default)**:
  - [ ] **Character List** delete icon opens `"Delete <Name>?"` confirmation dialog mentioning cascading removal of inventory & spells; tapping **Cancel** keeps the character; tapping **Delete** removes it.
  - [ ] **Character Sheet** delete button opens confirmation dialog and pops back to the list only on **Delete**.
  - [ ] **Inventory** item delete icon opens `"Delete Item?"` dialog.
  - [ ] **Spellbook** spell delete icon opens `"Delete Spell?"` dialog.
  - [ ] **Campaign Journal** delete icon (both in `JournalFragment` list and `JournalEditorFragment`) opens `"Delete Journal Entry?"` dialog.
  - [ ] **Dice Roller** **Clear History** button opens `"Clear History"` confirmation dialog.
- **With Toggle OFF**:
  - [ ] All 6 deletion actions above execute immediately without a confirmation dialog.
  - [ ] **Long Rest** in Combat Tracker still prompts `"Take a Long Rest?"` as an intentional session-reset safeguard.
- [ ] Re-enable the toggle back to **ON** before capturing final screenshots or shipping.

---

### 1.8 QA Sign-Off Log

| Device / AVD | API Level | Screen Size (dp) | Build Commit | Automated Tests | Manual QA | Notes |
| :--- | :---: | :---: | :---: | :---: | :---: | :--- |
| _e.g. Pixel 4a (AVD)_ | _34_ | _360 × 760_ | _`<sha>`_ | _PASS / FAIL_ | _PASS / FAIL_ | _Compact layout check_ |
| _e.g. Pixel 8 (AVD)_ | _35_ | _412 × 915_ | _`<sha>`_ | _PASS / FAIL_ | _PASS / FAIL_ | _Standard + screenshots_ |

---

## Part 2: Portfolio Screenshot Capture Guide

Follow these steps to generate clean, consistent, portfolio-ready PNG screenshots that plug directly into the gallery table in [README.md](../README.md).

### 2.1 Recommended Emulator Specs

| Setting | Recommended Value | Why |
| :--- | :--- | :--- |
| **Device Profile** | **Pixel 8** or **Medium Phone** | Modern `20:9` phone proportion (`412 × 915 dp`) used in portfolio showcases |
| **Resolution / Density** | `1080 × 2400 px` at `420 dpi` | Crisp retina rendering without oversized PNG files |
| **Android API Level** | API 34–36 (Android 14–16, Google APIs) | Clean Material 3 system bars and gesture navigation pill |
| **Orientation** | Portrait | Matches side-by-side Dark/Light table columns in `README.md` |
| **Font / Display Scale** | Default (`100%`) | Consistent visual baseline across all 14 captures |

### 2.2 Clean the Emulator Status Bar (Demo Mode)

Before capturing, enable Android System UI Demo Mode so every screenshot has a clean `12:00` clock, full Wi-Fi/battery, and zero stray notification icons:

```bash
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false
adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false
```

When finished capturing all screenshots, restore normal status bar behavior:

```bash
adb shell am broadcast -a com.android.systemui.demo -e command exit
```

### 2.3 Prepare Rich Demo State (`Lyra Dawnbringer`)

Start from a clean install so every screen showcases realistic D&D session data (with zero copyrighted rulebook text):

1. Clear existing app data (optional, for a fresh database):
   ```bash
   adb shell pm clear com.example.dungeonlog
   ```
2. Install and launch the debug build:
   ```bash
   ./gradlew installDebug
   adb shell am start -n com.example.dungeonlog/.MainActivity
   ```
3. On the **Home Dashboard** empty state, tap **Load Sample Character** (or go to **Settings → Add Sample Character (Lyra Dawnbringer)**).
   - This seeds **Lyra Dawnbringer** (Lv 5 Half-Elf Cleric, Acolyte; HP `34/38` + `5 Temp`, AC `18`, Hit Dice `4/5`, Spell Slots `Lv1 3/4`, `Lv2 2/3`, `Lv3 2/2`, `47 GP · 15 SP · 8 CP`), 5 items, 5 spells, and 2 journal entries.
4. Open the **Dice** tab and perform 3 quick rolls so both the **Dice Roller** history list and the **Dashboard** Recent Roll card look populated:
   - Roll `1d20 + 5` (e.g., attack or spell check)
   - Roll `2d6 + 3`
   - Roll `1d20 + 7` (keep rolling until you get a high roll—or a `Natural 20` if you want to showcase the emerald critical badge!)
5. *(Optional visual polish)* Open **Combat Tracker** and toggle one condition chip (e.g., `Poisoned` or `Prone`) so an active crimson condition chip is visible in the Combat Tracker capture; open **Spellbook** and tap one spell card (e.g., `Guiding Star`) to expand its full description.

### 2.4 Exact Screenshot Capture Matrix (`docs/screenshots/*.png`)

All 14 core screenshots below map 1-to-1 to the gallery table in [README.md](../README.md). Capture all 7 screens in **Dark Obsidian (Default)** first, then switch **Settings → Theme Mode → Light Parchment** and repeat the exact 7 captures in the same scroll positions.

| # | Screen | Navigation Path & Recommended Visual State | Dark Obsidian File | Light Parchment File |
| :-: | :--- | :--- | :--- | :--- |
| 1 | **Home Dashboard** | Bottom nav **Home** — shows *Lyra Dawnbringer* hero card (`34/38 HP`, `+5 Temp`, `AC 18`), counts (`1` hero, `2` notes), Recent Roll card, and Quick Actions | `docs/screenshots/dashboard_dark.png` | `docs/screenshots/dashboard_light.png` |
| 2 | **Character Sheet** | Tap **Character Sheet** from Dashboard (or **Characters → Lyra Dawnbringer**) — shows parchment header, vitals row, 6 ability modifiers, and saving throw chips | `docs/screenshots/character_sheet_dark.png` | `docs/screenshots/character_sheet_light.png` |
| 3 | **Combat Tracker** | Tap **Combat** from Dashboard or Character Sheet — shows `34 / 38` HP bar, `+5` Temp HP pill, `-5/-1/+1/+5` controls, Hit Dice, and Spell Slots (optionally 1 active condition) | `docs/screenshots/combat_tracker_dark.png` | `docs/screenshots/combat_tracker_light.png` |
| 4 | **Spellbook** | From Character Sheet tap **Spellbook** — shows `LV 1–3` spell slot tiles, search bar, filter chips (`All`), and *Lyra*'s 5 spells (`Radiant Flame`..`Beacon of Dawn`) with 1 card expanded | `docs/screenshots/spellbook_dark.png` | `docs/screenshots/spellbook_light.png` |
| 5 | **Inventory & Currency** | From Character Sheet tap **Inventory** — shows total weight (`76 lb`), `5 items`, coin pouch (`0 PP · 47 GP · 0 EP · 15 SP · 8 CP`), `All`/`Equipped` chips, and gear cards | `docs/screenshots/inventory_dark.png` | `docs/screenshots/inventory_light.png` |
| 6 | **Campaign Journal** | Bottom nav **Journal** — shows search bar, category filter chips, *Session 4 — The Sunken Belltower* (`SESSION`), and *Magistrate Corwin Vane* (`NPC`) with `#tags` and linked hero badge | `docs/screenshots/campaign_journal_dark.png` | `docs/screenshots/campaign_journal_light.png` |
| 7 | **Dice Roller** | Bottom nav **Dice** — shows `d4`–`d100` chips (`d20` selected), count/modifier controls, latest roll readout + breakdown, and 3+ persisted recent rolls | `docs/screenshots/dice_roller_dark.png` | `docs/screenshots/dice_roller_light.png` |

*(Optional bonus captures for blog posts or release notes—not required for `README.md`)*:
- `docs/screenshots/character_form_dark.png` / `character_form_light.png`
- `docs/screenshots/settings_dark.png` / `settings_light.png`

### 2.5 Capture Commands (ADB)

Navigate to each screen on the emulator and run the matching capture command from the repository root:

#### Windows (PowerShell 5.1 / Command Prompt)

> **Important (Windows PowerShell 5.1):** Do **not** use `adb exec-out screencap -p > file.png` directly in Windows PowerShell 5.1, because PowerShell's `>` operator re-encodes stdout as UTF-16 text and corrupts binary PNG files. Route redirection through `cmd /c` (or use Android Studio's Camera icon in **Running Devices**).

```powershell
# Dark Obsidian (Default)
cmd /c "adb exec-out screencap -p > docs\screenshots\dashboard_dark.png"
cmd /c "adb exec-out screencap -p > docs\screenshots\character_sheet_dark.png"
cmd /c "adb exec-out screencap -p > docs\screenshots\combat_tracker_dark.png"
cmd /c "adb exec-out screencap -p > docs\screenshots\spellbook_dark.png"
cmd /c "adb exec-out screencap -p > docs\screenshots\inventory_dark.png"
cmd /c "adb exec-out screencap -p > docs\screenshots\campaign_journal_dark.png"
cmd /c "adb exec-out screencap -p > docs\screenshots\dice_roller_dark.png"

# Switch Settings -> Theme Mode -> Light Parchment, then capture:
cmd /c "adb exec-out screencap -p > docs\screenshots\dashboard_light.png"
cmd /c "adb exec-out screencap -p > docs\screenshots\character_sheet_light.png"
cmd /c "adb exec-out screencap -p > docs\screenshots\combat_tracker_light.png"
cmd /c "adb exec-out screencap -p > docs\screenshots\spellbook_light.png"
cmd /c "adb exec-out screencap -p > docs\screenshots\inventory_light.png"
cmd /c "adb exec-out screencap -p > docs\screenshots\campaign_journal_light.png"
cmd /c "adb exec-out screencap -p > docs\screenshots\dice_roller_light.png"
```

#### macOS / Linux (Bash / Zsh)

```bash
# Dark Obsidian (Default)
adb exec-out screencap -p > docs/screenshots/dashboard_dark.png
adb exec-out screencap -p > docs/screenshots/character_sheet_dark.png
adb exec-out screencap -p > docs/screenshots/combat_tracker_dark.png
adb exec-out screencap -p > docs/screenshots/spellbook_dark.png
adb exec-out screencap -p > docs/screenshots/inventory_dark.png
adb exec-out screencap -p > docs/screenshots/campaign_journal_dark.png
adb exec-out screencap -p > docs/screenshots/dice_roller_dark.png

# Switch Settings -> Theme Mode -> Light Parchment, then capture:
adb exec-out screencap -p > docs/screenshots/dashboard_light.png
adb exec-out screencap -p > docs/screenshots/character_sheet_light.png
adb exec-out screencap -p > docs/screenshots/combat_tracker_light.png
adb exec-out screencap -p > docs/screenshots/spellbook_light.png
adb exec-out screencap -p > docs/screenshots/inventory_light.png
adb exec-out screencap -p > docs/screenshots/campaign_journal_light.png
adb exec-out screencap -p > docs/screenshots/dice_roller_light.png
```

#### Alternative: Android Studio Running Devices Toolbar

1. Open the **Running Devices** tool window in Android Studio.
2. Click the **Take Screenshot** (camera) icon on each target screen.
3. Choose **Rectangular** (or **Device Frame** if you want Pixel bezels) and save directly into `docs/screenshots/` using the exact filenames in [Section 2.4](#24-exact-screenshot-capture-matrix-docsscreenshotspng).

### 2.6 Post-Capture Verification

- [ ] Confirm all 14 files exist in `docs/screenshots/` and open cleanly as valid PNGs (non-zero file size).
- [ ] Verify Dark and Light pairs show matching data and scroll positions.
- [ ] Preview [README.md](../README.md) in GitHub or a Markdown viewer to confirm every image cell renders cleanly with no broken links.
- [ ] Exit Demo Mode (`adb shell am broadcast -a com.android.systemui.demo -e command exit`).
- [ ] Commit the captured screenshots:
  ```bash
  git add docs/screenshots/*.png
  git commit -m "docs: add emulator screenshots for Dark Obsidian and Light Parchment themes"
  ```
