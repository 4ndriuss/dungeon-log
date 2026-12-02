# DungeonLog

## D&D Campaign Companion --- Android App Project

### 1. Project Overview

**DungeonLog** is an Android mobile application designed for Dungeons &
Dragons players and Dungeon Masters. It helps users manage characters,
spells, inventory, campaign notes, and game sessions in one place.

The app is designed as a practical companion during tabletop sessions,
with a fantasy-inspired interface and fast access to frequently used
information.

### 2. Project Goals

-   Make D&D character information easy to manage.
-   Reduce time spent searching through character sheets and notes.
-   Help players track resources during combat.
-   Give Dungeon Masters a convenient place to organize campaign
    information.
-   Build a portfolio-ready Android application using Java.

### 3. Target Users

-   D&D players
-   Dungeon Masters (DMs)
-   Beginner tabletop RPG players
-   Players who want a digital character sheet

### 4. Core Features

#### 4.1 Character Management

Users can create and manage multiple characters.

Character information: - Character name - Race / species - Class and
level - Background - Ability scores - Hit points (HP) - Armor Class
(AC) - Initiative - Speed - Proficiency bonus - Saving throws and skills

#### 4.2 Combat Tracker

A quick-access screen for tracking combat resources.

Features: - Increase or decrease current HP - Track temporary HP - Track
hit dice - Track spell slots - Track conditions (e.g. poisoned, prone,
stunned) - Optional initiative tracker

#### 4.3 Spellbook

Users can save and organize spells for their characters.

Features: - Add spells to a character - Search and filter spells - View
spell level, casting time, range, duration, and components - Mark
prepared spells - Track spell slots

For the first version, users can enter spell details manually. A future
version may use a licensed or openly available spell data source.

#### 4.4 Inventory

Manage equipment and items.

Features: - Add, edit, and remove items - Track quantity and weight -
Mark equipped items - Add item descriptions - Track currency (CP, SP,
EP, GP, PP)

#### 4.5 Campaign Journal

A journal for campaign notes and session summaries.

Features: - Create campaign entries - Record session notes - Save NPCs
and locations - Search journal entries - Add tags

#### 4.6 Dice Roller

A built-in dice roller for common D&D dice.

Supported dice: - d4 - d6 - d8 - d10 - d12 - d20 - d100

Additional options: - Roll multiple dice (e.g. 2d6) - Add modifiers
(e.g. 1d20 + 5) - View recent rolls

### 5. MVP Scope

The first release should focus on features that are useful during a
session and feasible for a solo developer.

**MVP features:** 1. Create and edit character 2. Character overview /
character sheet 3. HP and AC tracker 4. Inventory CRUD 5. Spellbook CRUD
6. Dice roller 7. Campaign journal 8. Local data persistence

**Not included in the MVP:** - Multiplayer campaign sync - Real-time
party tracking - AI Dungeon Master - Online marketplace - Complex
character builder with every rule automated

### 6. Suggested Technology Stack

  -----------------------------------------------------------------------
  Component               Technology              Purpose
  ----------------------- ----------------------- -----------------------
  Language                Java                    Android application
                                                  logic

  UI                      XML + Android Views     Layout and screens

  IDE                     Android Studio          Development environment

  Local database          Room                    Store characters,
                                                  items, spells, and
                                                  notes

  Preferences             SharedPreferences /     Store simple settings
                          DataStore               

  Navigation              Android Navigation      Move between screens
                          components or manual    
                          Activity/Fragment       
                          navigation              

  Image loading           Glide (optional)        Load character
                                                  portraits

  Cloud sync (future)     Firebase                Account and data
                          Authentication + Cloud  synchronization
                          Firestore               

  API client (future)     Retrofit                Connect to external
                                                  REST APIs
  -----------------------------------------------------------------------

**Recommended approach:** Start offline-first with Java, XML, and Room.
Add Firebase only after the core app works reliably.

### 7. App Architecture

Use a simple MVVM-style architecture to keep the project organized.

``` text
com.example.dungeonlog
├── data
│   ├── entity
│   ├── dao
│   ├── database
│   └── repository
├── ui
│   ├── character
│   ├── combat
│   ├── spellbook
│   ├── inventory
│   ├── journal
│   └── dice
├── viewmodel
├── utils
└── MainActivity.java
```

Suggested data flow:

``` text
Activity / Fragment
        |
        v
    ViewModel
        |
        v
   Repository
        |
        v
 Room Database (DAO)
```

### 8. Database Design (Initial)

#### Character

  Field            Type     Description
  ---------------- -------- --------------------
  id               int      Primary key
  name             String   Character name
  species          String   Race / species
  characterClass   String   Class
  level            int      Character level
  currentHp        int      Current HP
  maxHp            int      Maximum HP
  armorClass       int      AC
  strength         int      Strength score
  dexterity        int      Dexterity score
  constitution     int      Constitution score
  intelligence     int      Intelligence score
  wisdom           int      Wisdom score
  charisma         int      Charisma score

#### Item

  Field         Type     Description
  ------------- -------- -------------------
  id            int      Primary key
  characterId   int      Related character
  name          String   Item name
  quantity      int      Item quantity
  weight        double   Item weight
  description   String   Item details

#### Spell

  Field         Type      Description
  ------------- --------- -------------------------------
  id            int       Primary key
  characterId   int       Related character
  name          String    Spell name
  level         int       Spell level
  school        String    Spell school
  castingTime   String    Casting time
  range         String    Spell range
  duration      String    Spell duration
  description   String    Spell effect
  prepared      boolean   Whether the spell is prepared

#### JournalEntry

  Field         Type     Description
  ------------- -------- ------------------------------
  id            int      Primary key
  characterId   int      Related character (optional)
  title         String   Entry title
  content       String   Session notes
  createdAt     long     Creation timestamp

### 9. Screen Flow

``` text
Splash Screen
     |
     v
Home Dashboard
     |
     +--> Characters
     |       |
     |       +--> Character List
     |       +--> Create Character
     |       +--> Character Sheet
     |                  |
     |                  +--> Combat Tracker
     |                  +--> Spellbook
     |                  +--> Inventory
     |
     +--> Campaign Journal
     |
     +--> Dice Roller
     |
     +--> Settings
```

### 10. UI / UX Direction

**Theme:** Fantasy adventure, but clean and readable.

Suggested visual direction: - Dark navy or charcoal background - Warm
parchment surfaces for character details - Gold or amber accent color -
Clear typography and strong hierarchy - Subtle fantasy icons - Large
touch targets for combat controls

Usability principles: - Keep HP controls visible and easy to tap. -
Avoid hiding important combat information behind multiple screens. - Use
confirmation for destructive actions. - Support scrolling for long
character sheets. - Make the app usable during a game with minimal
interruptions.

### 11. Development Roadmap

#### Phase 1 --- Setup

-   Create Android Studio Java project
-   Configure XML layouts
-   Set up navigation
-   Define Room entities and DAOs

#### Phase 2 --- Character Sheet

-   Build character list
-   Add create/edit character form
-   Display character sheet
-   Save data locally

#### Phase 3 --- Session Tools

-   Add HP tracker
-   Add inventory
-   Add spellbook
-   Add dice roller

#### Phase 4 --- Campaign Notes

-   Add journal entries
-   Add search and filters
-   Improve empty states and error handling

#### Phase 5 --- Polish

-   Add fantasy UI theme
-   Test different screen sizes
-   Add validation
-   Test database persistence
-   Prepare app screenshots and portfolio documentation

#### Phase 6 --- Future Enhancements

-   Firebase login and cloud sync
-   Party / campaign sharing
-   Character export and import
-   Backup and restore
-   Optional API-based spell reference

### 12. API Strategy

The MVP does not require an external API. Character sheets, inventory,
spells, journal entries, and dice rolls can all work locally.

Potential future integrations: - **Firebase Authentication:** user
accounts - **Cloud Firestore:** cloud sync - **Firebase Storage:**
character portraits or campaign images - **Retrofit:** connect to a REST
API if a suitable, licensed rules or spell data service is chosen

Do not put private API keys or server credentials directly inside the
Android application.

### 13. Portfolio Value

DungeonLog demonstrates: - Java and object-oriented programming -
Android UI development with XML - CRUD operations - Room database and
relational data modeling - MVVM-style architecture - Navigation and form
validation - Local-first application design - Potential REST API and
Firebase integration

### 14. Definition of Done (MVP)

The MVP is complete when: - Users can create, edit, and delete
characters. - Character data persists after the app is closed. - Users
can track HP during a session. - Users can manage inventory and
spells. - Users can roll common dice with modifiers. - Users can create
and search journal entries. - The app handles invalid input without
crashing. - Core screens are usable on common Android phone sizes.

### 15. Notes on D&D Content

D&D is a trademark of Wizards of the Coast. This project is an
unofficial fan-made companion and is not affiliated with or endorsed by
Wizards of the Coast. When publishing the app, use only content that you
have created yourself or that you are permitted to use under the
applicable license. Avoid copying copyrighted rulebook text or artwork
without permission.
