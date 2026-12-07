package com.example.dungeonlog;

import com.example.dungeonlog.data.backup.CharacterBackupCodec;
import com.example.dungeonlog.data.backup.CharacterBackupPayload;
import com.example.dungeonlog.data.character.CharacterAttack;
import com.example.dungeonlog.data.combat.ClassFeatureCounter;
import com.example.dungeonlog.data.combat.ConcentrationState;
import com.example.dungeonlog.data.combat.DeathSaveState;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.entity.ItemEntity;
import com.example.dungeonlog.data.entity.JournalEntryEntity;
import com.example.dungeonlog.data.entity.SpellEntity;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * Pure JVM unit tests for {@link CharacterBackupCodec} covering full round-trip
 * serialization/deserialization, special characters & Unicode, numeric clamping,
 * filename sanitization, and malformed/corrupt/wrong-type JSON rejection.
 */
public class CharacterBackupCodecTest {

    @Test
    public void roundTrip_fullLyraHero_preservesAllFieldsItemsSpellsAndJournalEntries() {
        CharacterEntity lyra = new CharacterEntity();
        lyra.id = 42;
        lyra.name = "Lyra Dawnbringer";
        lyra.species = "Half-Elf";
        lyra.characterClass = "Cleric";
        lyra.background = "Acolyte";
        lyra.level = 5;
        lyra.currentHp = 34;
        lyra.maxHp = 38;
        lyra.tempHp = 5;
        lyra.armorClass = 18;
        lyra.initiative = 1;
        lyra.speed = 30;
        lyra.proficiencyBonus = 3;
        lyra.strength = 14;
        lyra.dexterity = 12;
        lyra.constitution = 14;
        lyra.intelligence = 10;
        lyra.wisdom = 18;
        lyra.charisma = 13;
        lyra.hitDiceTotal = 5;
        lyra.hitDiceUsed = 1;
        lyra.conditions = "Blessed,Concentrating";
        lyra.proficientSaves = "WIS,CHA";
        lyra.proficientSkills = "Insight,Medicine,Perception,Religion";
        lyra.spellSlotsMax = "4,3,2,0,0,0,0,0,0";
        lyra.spellSlotsUsed = "1,1,0,0,0,0,0,0,0";
        lyra.cp = 8;
        lyra.sp = 15;
        lyra.ep = 2;
        lyra.gp = 47;
        lyra.pp = 3;
        lyra.updatedAt = 1_700_000_123_456L;

        List<ItemEntity> items = Arrays.asList(
                new ItemEntity(42, "Mace of Morning", 1, 4.0, true, "Silvered flanged mace."),
                new ItemEntity(42, "Healing Draught", 3, 0.5, false, "Restores 2d4+2 HP.")
        );

        List<SpellEntity> spells = Arrays.asList(
                new SpellEntity(42, "Radiant Flame", 0, "Evocation", "1 Action", "60 ft", "Instantaneous", "V, S", "Searing beam of light.", true),
                new SpellEntity(42, "Beacon of Dawn", 3, "Evocation", "1 Action", "Self (15 ft)", "Concentration, 10 min", "V, S, M", "Radiant spirits orbit you.", false)
        );

        JournalEntryEntity session = new JournalEntryEntity(42, "Session 4 - Sunken Belltower", "Recovered the brass seal.", JournalEntryEntity.CATEGORY_SESSION, "oakhaven,quest");
        session.createdAt = 1_700_000_001_000L;
        session.updatedAt = 1_700_000_002_000L;
        JournalEntryEntity npc = new JournalEntryEntity(42, "Magistrate Vane", "Stern harbor official.", JournalEntryEntity.CATEGORY_NPC, "ally");
        npc.createdAt = 1_700_000_003_000L;
        npc.updatedAt = 1_700_000_004_000L;

        CharacterBackupPayload original = new CharacterBackupPayload(
                CharacterBackupPayload.CURRENT_SCHEMA_VERSION,
                1_700_000_555_000L,
                lyra,
                items,
                spells,
                Arrays.asList(session, npc)
        );

        String json = CharacterBackupCodec.serialize(original);
        CharacterBackupPayload restored = CharacterBackupCodec.deserialize(json);

        assertEquals(CharacterBackupPayload.CURRENT_SCHEMA_VERSION, restored.schemaVersion);
        assertEquals(1_700_000_555_000L, restored.exportedAt);

        CharacterEntity c = restored.character;
        assertEquals(0, c.id);
        assertEquals("Lyra Dawnbringer", c.name);
        assertEquals("Half-Elf", c.species);
        assertEquals("Cleric", c.characterClass);
        assertEquals("Acolyte", c.background);
        assertEquals(5, c.level);
        assertEquals(34, c.currentHp);
        assertEquals(38, c.maxHp);
        assertEquals(5, c.tempHp);
        assertEquals(18, c.armorClass);
        assertEquals(1, c.initiative);
        assertEquals(30, c.speed);
        assertEquals(3, c.proficiencyBonus);
        assertEquals(14, c.strength);
        assertEquals(12, c.dexterity);
        assertEquals(14, c.constitution);
        assertEquals(10, c.intelligence);
        assertEquals(18, c.wisdom);
        assertEquals(13, c.charisma);
        assertEquals(5, c.hitDiceTotal);
        assertEquals(1, c.hitDiceUsed);
        assertEquals("Blessed,Concentrating", c.conditions);
        assertEquals("WIS,CHA", c.proficientSaves);
        assertEquals("Insight,Medicine,Perception,Religion", c.proficientSkills);
        assertEquals("4,3,2,0,0,0,0,0,0", c.spellSlotsMax);
        assertEquals("1,1,0,0,0,0,0,0,0", c.spellSlotsUsed);
        assertEquals(8, c.cp);
        assertEquals(15, c.sp);
        assertEquals(2, c.ep);
        assertEquals(47, c.gp);
        assertEquals(3, c.pp);
        assertEquals(1_700_000_123_456L, c.updatedAt);

        assertEquals(2, restored.items.size());
        assertEquals("Mace of Morning", restored.items.get(0).name);
        assertEquals(1, restored.items.get(0).quantity);
        assertEquals(4.0, restored.items.get(0).weight, 0.0001);
        assertTrue(restored.items.get(0).equipped);
        assertEquals("Healing Draught", restored.items.get(1).name);
        assertEquals(3, restored.items.get(1).quantity);
        assertEquals(0.5, restored.items.get(1).weight, 0.0001);
        assertFalse(restored.items.get(1).equipped);

        assertEquals(2, restored.spells.size());
        assertEquals("Radiant Flame", restored.spells.get(0).name);
        assertEquals(0, restored.spells.get(0).level);
        assertTrue(restored.spells.get(0).prepared);
        assertEquals("Beacon of Dawn", restored.spells.get(1).name);
        assertEquals(3, restored.spells.get(1).level);
        assertFalse(restored.spells.get(1).prepared);

        assertEquals(2, restored.journalEntries.size());
        assertEquals("Session 4 - Sunken Belltower", restored.journalEntries.get(0).title);
        assertEquals(JournalEntryEntity.CATEGORY_SESSION, restored.journalEntries.get(0).category);
        assertEquals(1_700_000_001_000L, restored.journalEntries.get(0).createdAt);
        assertEquals(1_700_000_002_000L, restored.journalEntries.get(0).updatedAt);
        assertEquals("Magistrate Vane", restored.journalEntries.get(1).title);
        assertEquals(JournalEntryEntity.CATEGORY_NPC, restored.journalEntries.get(1).category);
    }

    @Test
    public void roundTrip_specialCharactersQuotesNewlinesAndUnicode_preservedAccurately() {
        CharacterEntity hero = new CharacterEntity();
        hero.name = "Éowyn \"Shieldmaiden\" \\ Storm";
        hero.species = "Human — Rohan";
        hero.characterClass = "Fighter\t(Banneret)";
        hero.background = "Line 1\nLine 2\r\nLine 3\u0007";

        ItemEntity item = new ItemEntity(
                0,
                "Blade of 魔法 & Fire",
                1,
                3.25,
                true,
                "Engraved: \"Fear no darkness\" \\ path\\to\\runes\nEmoji: \u2694\uFE0F \uD83D\uDC09"
        );

        JournalEntryEntity note = new JournalEntryEntity(
                null,
                "Riddle — \"Speak friend\"",
                "Tabs:\tcol1\tcol2\nQuotes: \"alpha\" & 'beta'\nBackslash: C:\\Dungeon\\Map",
                JournalEntryEntity.CATEGORY_NOTE,
                "unicode,escapes"
        );

        CharacterBackupPayload payload = new CharacterBackupPayload(
                hero,
                Collections.singletonList(item),
                Collections.emptyList(),
                Collections.singletonList(note)
        );

        String json = CharacterBackupCodec.serialize(payload);
        assertTrue(json.contains("\\\"Shieldmaiden\\\""));
        assertTrue(json.contains("\\\\"));
        assertTrue(json.contains("\\n"));
        assertTrue(json.contains("\\r"));
        assertTrue(json.contains("\\t"));
        assertTrue(json.contains("\\u0007"));

        CharacterBackupPayload restored = CharacterBackupCodec.deserialize(json);
        assertEquals(hero.name, restored.character.name);
        assertEquals(hero.species, restored.character.species);
        assertEquals(hero.characterClass, restored.character.characterClass);
        assertEquals(hero.background, restored.character.background);
        assertEquals(item.name, restored.items.get(0).name);
        assertEquals(item.description, restored.items.get(0).description);
        assertEquals(note.title, restored.journalEntries.get(0).title);
        assertEquals(note.content, restored.journalEntries.get(0).content);
    }

    @Test
    public void deserialize_unicodeEscapesAndUtf8Bom_decodeProperly() {
        String json = "\uFEFF{\n"
                + "  \"schemaVersion\": 1,\n"
                + "  \"character\": {\n"
                + "    \"name\": \"\\u00c9lise \\u2014 \\uD83D\\uDDE1\",\n"
                + "    \"level\": 1.0e1,\n"
                + "    \"initiative\": -3\n"
                + "  },\n"
                + "  \"items\": [\n"
                + "    {\"name\": \"Feather\", \"quantity\": 2, \"weight\": 2.5e-1}\n"
                + "  ]\n"
                + "}";

        CharacterBackupPayload payload = CharacterBackupCodec.deserialize(json);
        assertEquals("Élise — \uD83D\uDDE1", payload.character.name);
        assertEquals(10, payload.character.level);
        assertEquals(-3, payload.character.initiative);
        assertEquals(1, payload.items.size());
        assertEquals(0.25, payload.items.get(0).weight, 0.0001);
    }

    @Test
    public void roundTrip_emptyListsAndMinimalPayload_succeedWithDefaults() {
        CharacterEntity minimal = new CharacterEntity();
        minimal.name = "Aiden";
        CharacterBackupPayload payload = new CharacterBackupPayload(
                minimal,
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList()
        );

        String json = CharacterBackupCodec.serialize(payload);
        CharacterBackupPayload restored = CharacterBackupCodec.deserialize(json);
        assertEquals("Aiden", restored.character.name);
        assertTrue(restored.items.isEmpty());
        assertTrue(restored.spells.isEmpty());
        assertTrue(restored.journalEntries.isEmpty());

        CharacterBackupPayload fromMinimalJson = CharacterBackupCodec.deserialize(
                "{\"character\": {\"name\": \"  Novice  \"}}"
        );
        assertEquals("Novice", fromMinimalJson.character.name);
        assertEquals(1, fromMinimalJson.character.level);
        assertEquals(10, fromMinimalJson.character.maxHp);
        assertEquals(10, fromMinimalJson.character.currentHp);
        assertEquals(10, fromMinimalJson.character.strength);
        assertEquals(2, fromMinimalJson.character.proficiencyBonus);
        assertTrue(fromMinimalJson.items.isEmpty());
        assertTrue(fromMinimalJson.spells.isEmpty());
        assertTrue(fromMinimalJson.journalEntries.isEmpty());
    }

    @Test
    public void deserialize_clampsNumericBoundsSafely() {
        String highOutOfBounds = "{\n"
                + "  \"schemaVersion\": 1,\n"
                + "  \"character\": {\n"
                + "    \"name\": \"Overpowered\",\n"
                + "    \"level\": 99,\n"
                + "    \"maxHp\": 5000,\n"
                + "    \"currentHp\": 2500,\n"
                + "    \"tempHp\": 9999,\n"
                + "    \"strength\": 999999999999,\n"
                + "    \"dexterity\": 45,\n"
                + "    \"constitution\": 31,\n"
                + "    \"intelligence\": -50,\n"
                + "    \"wisdom\": 0,\n"
                + "    \"charisma\": -999999999999,\n"
                + "    \"hitDiceTotal\": 50,\n"
                + "    \"hitDiceUsed\": 40,\n"
                + "    \"cp\": -10,\n"
                + "    \"sp\": -1,\n"
                + "    \"ep\": -5,\n"
                + "    \"gp\": -100,\n"
                + "    \"pp\": -999,\n"
                + "    \"spellSlotsMax\": \"4,-2,9,0,0,0,0,0,0\"\n"
                + "  },\n"
                + "  \"items\": [\n"
                + "    {\"name\": \"Cursed Stone\", \"quantity\": -5, \"weight\": -12.5, \"equipped\": false}\n"
                + "  ],\n"
                + "  \"spells\": [\n"
                + "    {\"name\": \"Cantrip Low\", \"level\": -3},\n"
                + "    {\"name\": \"Wish High\", \"level\": 15}\n"
                + "  ],\n"
                + "  \"journalEntries\": [\n"
                + "    {\"title\": \"Strange Note\", \"category\": \"UNKNOWN_CAT\", \"createdAt\": -50}\n"
                + "  ]\n"
                + "}";

        CharacterBackupPayload p = CharacterBackupCodec.deserialize(highOutOfBounds);
        assertEquals(20, p.character.level);
        assertEquals(999, p.character.maxHp);
        assertEquals(999, p.character.currentHp);
        assertEquals(999, p.character.tempHp);
        assertEquals(30, p.character.strength);
        assertEquals(30, p.character.dexterity);
        assertEquals(30, p.character.constitution);
        assertEquals(1, p.character.intelligence);
        assertEquals(1, p.character.wisdom);
        assertEquals(1, p.character.charisma);
        assertEquals(20, p.character.hitDiceTotal);
        assertEquals(20, p.character.hitDiceUsed);
        assertEquals(0, p.character.cp);
        assertEquals(0, p.character.sp);
        assertEquals(0, p.character.ep);
        assertEquals(0, p.character.gp);
        assertEquals(0, p.character.pp);
        assertEquals("4,0,9,0,0,0,0,0,0", p.character.spellSlotsMax);

        assertEquals(0, p.items.get(0).quantity);
        assertEquals(0.0, p.items.get(0).weight, 0.0001);

        assertEquals(0, p.spells.get(0).level);
        assertEquals(9, p.spells.get(1).level);

        assertEquals(JournalEntryEntity.CATEGORY_NOTE, p.journalEntries.get(0).category);
        assertEquals(0L, p.journalEntries.get(0).createdAt);

        // Verify lower bounds for level, maxHp, currentHp, and currentHp capped by maxHp
        String lowOutOfBounds = "{\n"
                + "  \"character\": {\n"
                + "    \"name\": \"Fragile\",\n"
                + "    \"level\": 0,\n"
                + "    \"maxHp\": -20,\n"
                + "    \"currentHp\": -5\n"
                + "  }\n"
                + "}";
        CharacterBackupPayload low = CharacterBackupCodec.deserialize(lowOutOfBounds);
        assertEquals(1, low.character.level);
        assertEquals(1, low.character.maxHp);
        assertEquals(0, low.character.currentHp);

        String currentAboveMax = "{\n"
                + "  \"character\": {\n"
                + "    \"name\": \"Overhealed\",\n"
                + "    \"maxHp\": 25,\n"
                + "    \"currentHp\": 80\n"
                + "  }\n"
                + "}";
        CharacterBackupPayload over = CharacterBackupCodec.deserialize(currentAboveMax);
        assertEquals(25, over.character.maxHp);
        assertEquals(25, over.character.currentHp);
    }

    @Test
    public void deserialize_rejectsMalformedAndTruncatedJson() {
        String[] malformedSamples = {
                null,
                "",
                "   \n\t ",
                "{",
                "{\"character\": {\"name\": \"Lyra\"",
                "{\"character\": {\"name\": \"Unterminated string}}",
                "{\"character\": {\"name\": \"Bad\\qEscape\"}}",
                "{\"character\": {\"name\": \"Short\\u12\"}}",
                "{\"character\": {\"name\": \"BadHex\\u12GZ\"}}",
                "{\"character\": {\"name\": \"Lyra\",}}",
                "{\"character\": {\"name\": \"Lyra\"}} trailing",
                "{\"character\": {\"name\": \"Lyra\", \"level\": 01}}",
                "{\"character\": {\"name\": \"Lyra\", \"level\": 1.}}",
                "{\"character\": {\"name\": \"Lyra\", \"level\": 1e+}}",
                "[1, 2, 3]",
                "\"plain string\"",
                "12345",
                "true",
                "{\"character\": {\"name\": \"Unescaped\nNewline\"}}"
        };

        for (String sample : malformedSamples) {
            assertThrowsIllegalArgument(sample);
        }
    }

    @Test
    public void deserialize_rejectsMissingRequiredFieldsUnsupportedVersionAndWrongTypes() {
        String[] invalidSamples = {
                "{}",
                "{\"character\": null}",
                "{\"character\": []}",
                "{\"character\": {}}",
                "{\"character\": {\"name\": \"\"}}",
                "{\"character\": {\"name\": \"   \"}}",
                "{\"character\": {\"name\": 42}}",
                "{\"schemaVersion\": -1, \"character\": {\"name\": \"Lyra\"}}",
                "{\"schemaVersion\": 0, \"character\": {\"name\": \"Lyra\"}}",
                "{\"schemaVersion\": 3, \"character\": {\"name\": \"Lyra\"}}",
                "{\"schemaVersion\": 1.5, \"character\": {\"name\": \"Lyra\"}}",
                "{\"schemaVersion\": \"1\", \"character\": {\"name\": \"Lyra\"}}",
                "{\"character\": {\"name\": \"Lyra\", \"level\": \"five\"}}",
                "{\"character\": {\"name\": \"Lyra\", \"maxHp\": true}}",
                "{\"character\": {\"name\": \"Lyra\", \"species\": 99}}",
                "{\"character\": {\"name\": \"Lyra\"}, \"items\": {}}",
                "{\"character\": {\"name\": \"Lyra\"}, \"items\": [\"sword\"]}",
                "{\"character\": {\"name\": \"Lyra\"}, \"items\": [{\"quantity\": 1}]}",
                "{\"character\": {\"name\": \"Lyra\"}, \"items\": [{\"name\": \"Sword\", \"equipped\": \"yes\"}]}",
                "{\"character\": {\"name\": \"Lyra\"}, \"items\": [{\"name\": \"Sword\", \"weight\": \"heavy\"}]}",
                "{\"character\": {\"name\": \"Lyra\"}, \"spells\": \"none\"}",
                "{\"character\": {\"name\": \"Lyra\"}, \"spells\": [{\"level\": 1}]}",
                "{\"character\": {\"name\": \"Lyra\"}, \"spells\": [{\"name\": \"Light\", \"prepared\": 1}]}",
                "{\"character\": {\"name\": \"Lyra\"}, \"journalEntries\": 123}",
                "{\"character\": {\"name\": \"Lyra\"}, \"journalEntries\": [{\"content\": \"no title\"}]}"
        };

        for (String sample : invalidSamples) {
            assertThrowsIllegalArgument(sample);
        }
    }

    @Test
    public void buildExportFileName_sanitizesCharacterNames() {
        assertEquals("lyra_dawnbringer_dungeonlog.json", CharacterBackupCodec.buildExportFileName("Lyra Dawnbringer"));
        assertEquals("vex_ahlia_lv_5_dungeonlog.json", CharacterBackupCodec.buildExportFileName("Vex'ahlia / (Lv.5)!"));
        assertEquals("character_dungeonlog.json", CharacterBackupCodec.buildExportFileName(null));
        assertEquals("character_dungeonlog.json", CharacterBackupCodec.buildExportFileName("   "));
        assertEquals("character_dungeonlog.json", CharacterBackupCodec.buildExportFileName("!!!@@@###"));
    }

    @Test
    public void roundTrip_v2FullState_preservesFeaturesAttacksDeathSavesAndConcentration() {
        CharacterEntity lyra = new CharacterEntity();
        lyra.name = "Lyra Dawnbringer";
        lyra.characterClass = "Cleric";
        lyra.level = 6;

        List<ClassFeatureCounter> features = Arrays.asList(
                new ClassFeatureCounter(
                        "feat_cd",
                        "Channel Divinity — \"Radiance\"",
                        2,
                        1,
                        ClassFeatureCounter.ResetType.SHORT_REST
                ),
                new ClassFeatureCounter(
                        "feat_divine",
                        "Divine Intervention (魔法)",
                        1,
                        0,
                        ClassFeatureCounter.ResetType.LONG_REST
                ),
                new ClassFeatureCounter(
                        "feat_inspiration",
                        "Heroic Inspiration",
                        3,
                        2,
                        ClassFeatureCounter.ResetType.MANUAL
                )
        );

        List<CharacterAttack> attacks = Arrays.asList(
                new CharacterAttack("atk_mace", "Mace of \"Morning\"", 6, 1, 6, 3, "Bludgeoning"),
                new CharacterAttack("atk_star", "Guiding Star — 光", 7, 4, 6, 0, "Radiant"),
                new CharacterAttack("atk_cursed", "Cursed Touch", -2, 2, 12, -1, "Necrotic")
        );

        DeathSaveState deathSaves = new DeathSaveState(2, 1);
        ConcentrationState concentration = ConcentrationState.of("Spirit \"Guardians\" — Radiant");

        CharacterBackupPayload original = new CharacterBackupPayload(
                CharacterBackupPayload.CURRENT_SCHEMA_VERSION,
                1_700_000_999_000L,
                lyra,
                Collections.singletonList(new ItemEntity(1, "Holy Symbol", 1, 1.0, true, "Amulet")),
                Collections.singletonList(new SpellEntity(1, "Spirit Guardians", 3, "Conjuration", "1 Action", "Self", "Concentration, 10 min", "V, S, M", "Radiant aura", true)),
                Collections.singletonList(new JournalEntryEntity(1, "Session 5", "Entered the crypt.", JournalEntryEntity.CATEGORY_SESSION, "crypt")),
                features,
                attacks,
                deathSaves,
                concentration
        );

        String json = CharacterBackupCodec.serialize(original);
        assertTrue(json.contains("\"schemaVersion\": 2"));
        assertTrue(json.contains("\"classFeatures\""));
        assertTrue(json.contains("\"attacks\""));
        assertTrue(json.contains("\"deathSaves\""));
        assertTrue(json.contains("\"concentration\""));

        CharacterBackupPayload restored = CharacterBackupCodec.deserialize(json);
        assertEquals(2, restored.schemaVersion);
        assertEquals(1_700_000_999_000L, restored.exportedAt);
        assertEquals(features, restored.classFeatures);
        assertEquals(attacks, restored.attacks);
        assertEquals(deathSaves, restored.deathSaves);
        assertEquals(concentration, restored.concentration);
    }

    @Test
    public void deserialize_v1BackupWithoutV2Keys_defaultsV2StateCleanly() {
        String v1Json = "{\n"
                + "  \"schemaVersion\": 1,\n"
                + "  \"exportedAt\": 1700000111000,\n"
                + "  \"character\": {\n"
                + "    \"name\": \"Legacy Hero\",\n"
                + "    \"species\": \"Human\",\n"
                + "    \"characterClass\": \"Fighter\",\n"
                + "    \"level\": 4,\n"
                + "    \"currentHp\": 32,\n"
                + "    \"maxHp\": 36\n"
                + "  },\n"
                + "  \"items\": [\n"
                + "    {\"name\": \"Longsword\", \"quantity\": 1, \"weight\": 3.0, \"equipped\": true, \"description\": \"Steel\"}\n"
                + "  ],\n"
                + "  \"spells\": [],\n"
                + "  \"journalEntries\": [\n"
                + "    {\"title\": \"Session 1\", \"content\": \"Met in a tavern.\", \"category\": \"SESSION\", \"tags\": \"intro\"}\n"
                + "  ]\n"
                + "}";

        CharacterBackupPayload restored = CharacterBackupCodec.deserialize(v1Json);
        assertEquals(1, restored.schemaVersion);
        assertEquals(1_700_000_111_000L, restored.exportedAt);
        assertEquals("Legacy Hero", restored.character.name);
        assertEquals(1, restored.items.size());
        assertEquals(1, restored.journalEntries.size());
        assertTrue(restored.classFeatures.isEmpty());
        assertTrue(restored.attacks.isEmpty());
        assertEquals(DeathSaveState.empty(), restored.deathSaves);
        assertEquals(ConcentrationState.empty(), restored.concentration);

        // Explicit null v2 keys also default cleanly
        String nullV2Json = "{\n"
                + "  \"schemaVersion\": 1,\n"
                + "  \"character\": {\"name\": \"Null V2\"},\n"
                + "  \"classFeatures\": null,\n"
                + "  \"attacks\": null,\n"
                + "  \"deathSaves\": null,\n"
                + "  \"concentration\": null\n"
                + "}";
        CharacterBackupPayload nullRestored = CharacterBackupCodec.deserialize(nullV2Json);
        assertEquals(1, nullRestored.schemaVersion);
        assertTrue(nullRestored.classFeatures.isEmpty());
        assertTrue(nullRestored.attacks.isEmpty());
        assertEquals(DeathSaveState.empty(), nullRestored.deathSaves);
        assertEquals(ConcentrationState.empty(), nullRestored.concentration);
    }

    @Test
    public void deserialize_v2Fields_clampsBoundsAndNormalizesInvalidEnumsOrDice() {
        String json = "{\n"
                + "  \"schemaVersion\": 2,\n"
                + "  \"character\": {\"name\": \"Clamped Hero\"},\n"
                + "  \"classFeatures\": [\n"
                + "    {\"id\": \"\", \"name\": \"Over Max\", \"maxUses\": 250, \"remainingUses\": 500, \"resetType\": \"UNKNOWN_RESET\"},\n"
                + "    {\"id\": \"f2\", \"name\": \"Under Min\", \"maxUses\": -5, \"remainingUses\": -10, \"resetType\": \"short_rest\"},\n"
                + "    {\"id\": \"f3\", \"name\": \"Manual Track\", \"maxUses\": 4, \"remainingUses\": 10, \"resetType\": \"manual\"}\n"
                + "  ],\n"
                + "  \"attacks\": [\n"
                + "    {\"id\": \"\", \"name\": \"Wild Swing\", \"attackBonus\": 99, \"damageCount\": 50, \"damageSides\": 7, \"damageBonus\": 99, \"damageType\": \"  Slashing  \"},\n"
                + "    {\"id\": \"a2\", \"name\": \"Feeble Jab\", \"attackBonus\": -99, \"damageCount\": 0, \"damageSides\": 999, \"damageBonus\": -50, \"damageType\": \"\"}\n"
                + "  ],\n"
                + "  \"deathSaves\": {\"successes\": 12, \"failures\": -3},\n"
                + "  \"concentration\": {\"activeSpellName\": \"   Bless   \"}\n"
                + "}";

        CharacterBackupPayload restored = CharacterBackupCodec.deserialize(json);
        assertEquals(2, restored.schemaVersion);

        assertEquals(3, restored.classFeatures.size());
        ClassFeatureCounter f0 = restored.classFeatures.get(0);
        assertFalse(f0.id.isEmpty());
        assertEquals("Over Max", f0.name);
        assertEquals(ClassFeatureCounter.MAX_MAX_USES, f0.maxUses);
        assertEquals(ClassFeatureCounter.MAX_MAX_USES, f0.remainingUses);
        assertEquals(ClassFeatureCounter.ResetType.LONG_REST, f0.resetType);

        ClassFeatureCounter f1 = restored.classFeatures.get(1);
        assertEquals("f2", f1.id);
        assertEquals(ClassFeatureCounter.MIN_MAX_USES, f1.maxUses);
        assertEquals(0, f1.remainingUses);
        assertEquals(ClassFeatureCounter.ResetType.SHORT_REST, f1.resetType);

        ClassFeatureCounter f2 = restored.classFeatures.get(2);
        assertEquals(4, f2.maxUses);
        assertEquals(4, f2.remainingUses);
        assertEquals(ClassFeatureCounter.ResetType.MANUAL, f2.resetType);

        assertEquals(2, restored.attacks.size());
        CharacterAttack a0 = restored.attacks.get(0);
        assertFalse(a0.id.isEmpty());
        assertEquals(CharacterAttack.MAX_BONUS, a0.attackBonus);
        assertEquals(CharacterAttack.MAX_DICE, a0.damageCount);
        assertEquals(8, a0.damageSides);
        assertEquals(CharacterAttack.MAX_BONUS, a0.damageBonus);
        assertEquals("Slashing", a0.damageType);

        CharacterAttack a1 = restored.attacks.get(1);
        assertEquals("a2", a1.id);
        assertEquals(CharacterAttack.MIN_BONUS, a1.attackBonus);
        assertEquals(CharacterAttack.MIN_DICE, a1.damageCount);
        assertEquals(8, a1.damageSides);
        assertEquals(CharacterAttack.MIN_BONUS, a1.damageBonus);
        assertEquals("", a1.damageType);

        assertEquals(3, restored.deathSaves.successes);
        assertEquals(0, restored.deathSaves.failures);
        assertEquals("Bless", restored.concentration.activeSpellName);
        assertTrue(restored.concentration.isActive());

        // Blank concentration string normalizes to inactive
        CharacterBackupPayload blankConc = CharacterBackupCodec.deserialize(
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Calm\"}, \"concentration\": {\"activeSpellName\": \"   \"}}"
        );
        assertFalse(blankConc.concentration.isActive());
        assertEquals("", blankConc.concentration.activeSpellName);
    }

    @Test
    public void deserialize_rejectsMalformedV2FieldTypes() {
        String[] invalidV2Samples = {
                "{\"schemaVersion\": 3, \"character\": {\"name\": \"Future\"}}",
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Lyra\"}, \"classFeatures\": \"not-an-array\"}",
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Lyra\"}, \"classFeatures\": {}}",
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Lyra\"}, \"classFeatures\": [123]}",
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Lyra\"}, \"classFeatures\": [{}]}",
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Lyra\"}, \"classFeatures\": [{\"name\": \"   \"}]}",
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Lyra\"}, \"classFeatures\": [{\"name\": \"Rage\", \"id\": 12}]}",
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Lyra\"}, \"classFeatures\": [{\"name\": \"Rage\", \"maxUses\": \"two\"}]}",
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Lyra\"}, \"classFeatures\": [{\"name\": \"Rage\", \"remainingUses\": true}]}",
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Lyra\"}, \"classFeatures\": [{\"name\": \"Rage\", \"resetType\": 5}]}",
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Lyra\"}, \"attacks\": \"not-an-array\"}",
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Lyra\"}, \"attacks\": {}}",
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Lyra\"}, \"attacks\": [\"Sword\"]}",
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Lyra\"}, \"attacks\": [{}]}",
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Lyra\"}, \"attacks\": [{\"name\": \"Mace\", \"attackBonus\": \"+5\"}]}",
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Lyra\"}, \"attacks\": [{\"name\": \"Mace\", \"damageCount\": false}]}",
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Lyra\"}, \"attacks\": [{\"name\": \"Mace\", \"damageSides\": \"d8\"}]}",
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Lyra\"}, \"attacks\": [{\"name\": \"Mace\", \"damageBonus\": []}]}",
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Lyra\"}, \"attacks\": [{\"name\": \"Mace\", \"damageType\": 42}]}",
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Lyra\"}, \"deathSaves\": []}",
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Lyra\"}, \"deathSaves\": \"2/1\"}",
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Lyra\"}, \"deathSaves\": {\"successes\": \"two\"}}",
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Lyra\"}, \"deathSaves\": {\"failures\": true}}",
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Lyra\"}, \"concentration\": []}",
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Lyra\"}, \"concentration\": \"Bless\"}",
                "{\"schemaVersion\": 2, \"character\": {\"name\": \"Lyra\"}, \"concentration\": {\"activeSpellName\": 123}}"
        };

        for (String sample : invalidV2Samples) {
            assertThrowsIllegalArgument(sample);
        }
    }

    private static void assertThrowsIllegalArgument(String json) {
        try {
            CharacterBackupCodec.deserialize(json);
            fail("Expected IllegalArgumentException for input: " + json);
        } catch (IllegalArgumentException expected) {
            assertNotNull(expected.getMessage());
            assertFalse(expected.getMessage().trim().isEmpty());
        }
    }
}
