package com.example.dungeonlog;

import android.content.Context;

import androidx.room.Room;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.dungeonlog.data.backup.BackupRepository;
import com.example.dungeonlog.data.character.AttackStore;
import com.example.dungeonlog.data.character.CharacterAttack;
import com.example.dungeonlog.data.combat.ClassFeatureCounter;
import com.example.dungeonlog.data.combat.ClassFeatureStore;
import com.example.dungeonlog.data.combat.ConcentrationState;
import com.example.dungeonlog.data.combat.ConcentrationStore;
import com.example.dungeonlog.data.combat.DeathSaveState;
import com.example.dungeonlog.data.combat.DeathSaveStore;
import com.example.dungeonlog.data.database.DungeonLogDatabase;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.entity.ItemEntity;
import com.example.dungeonlog.data.entity.JournalEntryEntity;
import com.example.dungeonlog.data.entity.SpellEntity;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * Instrumented Room tests verifying {@link BackupRepository} end-to-end export and
 * transactional re-import: fresh auto-generated primary keys, remapped foreign keys
 * across items, spells, and linked journal entries, and non-mutation of original rows.
 */
@RunWith(AndroidJUnit4.class)
public class CharacterBackupTest {

    private Context context;
    private DungeonLogDatabase database;
    private BackupRepository backupRepository;
    private final List<Integer> prefsCharacterIdsToCleanup = new ArrayList<>();

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        database = Room.inMemoryDatabaseBuilder(context, DungeonLogDatabase.class)
                .allowMainThreadQueries()
                .build();
        backupRepository = new BackupRepository(database);
    }

    @After
    public void tearDown() {
        for (int characterId : prefsCharacterIdsToCleanup) {
            clearStoresForCharacter(characterId);
        }
        prefsCharacterIdsToCleanup.clear();
        database.close();
    }

    private void clearStoresForCharacter(int characterId) {
        context.getApplicationContext()
                .getSharedPreferences(ClassFeatureStore.PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove("class_features_char_" + characterId)
                .remove("class_features_init_char_" + characterId)
                .commit();
        context.getApplicationContext()
                .getSharedPreferences(AttackStore.PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove("attacks_char_" + characterId)
                .remove("attacks_init_char_" + characterId)
                .commit();
        new DeathSaveStore(context).clear(characterId);
        new ConcentrationStore(context).clear(characterId);
    }

    @Test
    public void exportAndReimport_createsFreshIdsRemapsChildrenAndDoesNotMutateOriginal() {
        CharacterEntity lyra = new CharacterEntity();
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
        lyra.conditions = "Blessed";
        lyra.proficientSaves = "WIS,CHA";
        lyra.proficientSkills = "Insight,Perception";
        lyra.spellSlotsMax = "4,3,2,0,0,0,0,0,0";
        lyra.spellSlotsUsed = "1,1,0,0,0,0,0,0,0";
        lyra.cp = 8;
        lyra.sp = 15;
        lyra.ep = 1;
        lyra.gp = 47;
        lyra.pp = 2;
        lyra.updatedAt = 1_000_000L;

        int originalId = (int) database.characterDao().insert(lyra);
        int item1Id = (int) database.itemDao().insert(
                new ItemEntity(originalId, "Mace of Morning", 1, 4.0, true, "Silvered flanged mace")
        );
        int item2Id = (int) database.itemDao().insert(
                new ItemEntity(originalId, "Healing Draught", 2, 0.5, false, "Restores HP")
        );

        int spell1Id = (int) database.spellDao().insert(
                new SpellEntity(originalId, "Radiant Flame", 0, "Evocation", "1 Action", "60 ft", "Instantaneous", "V, S", "Sacred flame", true)
        );
        int spell2Id = (int) database.spellDao().insert(
                new SpellEntity(originalId, "Sanctuary Ward", 2, "Abjuration", "1 Bonus Action", "30 ft", "1 minute", "V, S, M", "Protective aura", false)
        );

        JournalEntryEntity linkedSession = new JournalEntryEntity(
                originalId, "Session 4", "Recovered the brass seal.", JournalEntryEntity.CATEGORY_SESSION, "oakhaven,quest"
        );
        linkedSession.createdAt = 10_000L;
        linkedSession.updatedAt = 20_000L;
        int journal1Id = (int) database.journalDao().insert(linkedSession);

        JournalEntryEntity linkedNpc = new JournalEntryEntity(
                originalId, "Magistrate Vane", "Harbor official.", JournalEntryEntity.CATEGORY_NPC, "ally"
        );
        linkedNpc.createdAt = 15_000L;
        linkedNpc.updatedAt = 25_000L;
        int journal2Id = (int) database.journalDao().insert(linkedNpc);

        // Insert an unlinked journal entry and another character to verify export scoping
        database.journalDao().insert(new JournalEntryEntity(
                null, "World Lore", "Unlinked campaign note.", JournalEntryEntity.CATEGORY_LOCATION, "lore"
        ));
        int otherCharId = (int) database.characterDao().insert(
                new CharacterEntity("Bram", "Dwarf", "Paladin", "Soldier", 4, 36, 36, 18)
        );
        database.itemDao().insert(new ItemEntity(otherCharId, "Warhammer", 1, 2.0, true, "Dwarven steel"));
        database.spellDao().insert(new SpellEntity(otherCharId, "Shield of Faith", 1, "Abjuration", "1 Bonus Action", "60 ft", "10 min", "V, S, M", "+2 AC", true));
        database.journalDao().insert(new JournalEntryEntity(otherCharId, "Bram's Oath", "Sworn at Ironhold.", JournalEntryEntity.CATEGORY_NOTE, "oath"));

        // Export original character and re-import into the same database
        String json = backupRepository.exportCharacterJsonSync(originalId);
        BackupRepository.ImportResult result = backupRepository.importCharacterJsonSync(json);

        assertTrue(result.characterId > 0);
        assertNotEquals(originalId, result.characterId);
        assertNotEquals(otherCharId, result.characterId);
        assertEquals("Lyra Dawnbringer", result.characterName);
        assertEquals(2, result.itemCount);
        assertEquals(2, result.spellCount);
        assertEquals(2, result.journalEntryCount);

        // Database now contains original Lyra, Bram, and the newly imported Lyra
        List<CharacterEntity> allCharacters = database.characterDao().getAllCharactersSync();
        assertEquals(3, allCharacters.size());

        // Imported character fields match original
        CharacterEntity imported = database.characterDao().getCharacterByIdSync(result.characterId);
        assertNotNull(imported);
        assertEquals("Lyra Dawnbringer", imported.name);
        assertEquals("Half-Elf", imported.species);
        assertEquals("Cleric", imported.characterClass);
        assertEquals("Acolyte", imported.background);
        assertEquals(5, imported.level);
        assertEquals(34, imported.currentHp);
        assertEquals(38, imported.maxHp);
        assertEquals(5, imported.tempHp);
        assertEquals(18, imported.armorClass);
        assertEquals(18, imported.wisdom);
        assertEquals("WIS,CHA", imported.proficientSaves);
        assertEquals("Insight,Perception", imported.proficientSkills);
        assertEquals("4,3,2,0,0,0,0,0,0", imported.spellSlotsMax);
        assertEquals("1,1,0,0,0,0,0,0,0", imported.spellSlotsUsed);
        assertEquals(47, imported.gp);
        assertEquals(2, imported.pp);

        // Imported items have fresh IDs and remapped characterId
        List<ItemEntity> importedItems = database.itemDao().getItemsForCharacterSync(result.characterId);
        assertEquals(2, importedItems.size());
        for (ItemEntity item : importedItems) {
            assertEquals(result.characterId, item.characterId);
            assertNotEquals(item1Id, item.id);
            assertNotEquals(item2Id, item.id);
        }
        assertEquals("Mace of Morning", importedItems.get(0).name);
        assertTrue(importedItems.get(0).equipped);
        assertEquals("Healing Draught", importedItems.get(1).name);
        assertEquals(2, importedItems.get(1).quantity);
        assertFalse(importedItems.get(1).equipped);

        // Imported spells have fresh IDs and remapped characterId
        List<SpellEntity> importedSpells = database.spellDao().getSpellsForCharacterSync(result.characterId);
        assertEquals(2, importedSpells.size());
        for (SpellEntity spell : importedSpells) {
            assertEquals(result.characterId, spell.characterId);
            assertNotEquals(spell1Id, spell.id);
            assertNotEquals(spell2Id, spell.id);
        }
        assertEquals("Radiant Flame", importedSpells.get(0).name);
        assertEquals(0, importedSpells.get(0).level);
        assertTrue(importedSpells.get(0).prepared);
        assertEquals("Sanctuary Ward", importedSpells.get(1).name);
        assertEquals(2, importedSpells.get(1).level);
        assertFalse(importedSpells.get(1).prepared);

        // Imported journal entries have fresh IDs and remapped characterId (excluding unlinked/other entries)
        List<JournalEntryEntity> importedJournal = database.journalDao().getEntriesForCharacterSync(result.characterId);
        assertEquals(2, importedJournal.size());
        for (JournalEntryEntity entry : importedJournal) {
            assertEquals(Integer.valueOf(result.characterId), entry.characterId);
            assertNotEquals(journal1Id, entry.id);
            assertNotEquals(journal2Id, entry.id);
        }
        assertEquals("Magistrate Vane", importedJournal.get(0).title);
        assertEquals("Session 4", importedJournal.get(1).title);

        // Original character and its children remain completely intact and unmutated
        CharacterEntity originalReloaded = database.characterDao().getCharacterByIdSync(originalId);
        assertNotNull(originalReloaded);
        assertEquals(originalId, originalReloaded.id);
        assertEquals("Lyra Dawnbringer", originalReloaded.name);
        assertEquals(1_000_000L, originalReloaded.updatedAt);

        List<ItemEntity> originalItems = database.itemDao().getItemsForCharacterSync(originalId);
        assertEquals(2, originalItems.size());
        assertEquals(item1Id, originalItems.get(0).id);
        assertEquals(item2Id, originalItems.get(1).id);

        List<SpellEntity> originalSpells = database.spellDao().getSpellsForCharacterSync(originalId);
        assertEquals(2, originalSpells.size());
        assertEquals(spell1Id, originalSpells.get(0).id);
        assertEquals(spell2Id, originalSpells.get(1).id);

        List<JournalEntryEntity> originalJournal = database.journalDao().getEntriesForCharacterSync(originalId);
        assertEquals(2, originalJournal.size());
        assertEquals(journal2Id, originalJournal.get(0).id);
        assertEquals(journal1Id, originalJournal.get(1).id);
    }

    @Test
    public void importInvalidJson_doesNotModifyDatabase() {
        int existingId = (int) database.characterDao().insert(
                new CharacterEntity("Kaelen", "Human", "Fighter", "Soldier", 3, 28, 28, 16)
        );
        database.itemDao().insert(new ItemEntity(existingId, "Longsword", 1, 3.0, true, "Steel blade"));

        try {
            backupRepository.importCharacterJsonSync("{\"schemaVersion\": 1, \"character\": {\"name\": \"\"}}");
            fail("Expected IllegalArgumentException for blank character name");
        } catch (IllegalArgumentException expected) {
            assertNotNull(expected.getMessage());
        }

        List<CharacterEntity> characters = database.characterDao().getAllCharactersSync();
        assertEquals(1, characters.size());
        assertEquals(existingId, characters.get(0).id);
        assertEquals(1, database.itemDao().getItemsForCharacterSync(existingId).size());
    }

    @Test
    public void exportMissingCharacter_throwsIllegalArgumentException() {
        try {
            backupRepository.exportCharacterJsonSync(99999);
            fail("Expected IllegalArgumentException when exporting non-existent character");
        } catch (IllegalArgumentException expected) {
            assertNotNull(expected.getMessage());
        }
    }

    @Test
    public void exportAndReimportWithContext_restoresAllV2StoresUnderRemappedCharacterId() {
        BackupRepository repoWithContext = new BackupRepository(database, context);

        CharacterEntity hero = new CharacterEntity("Seraphina", "Half-Elf", "Cleric", "Acolyte", 6, 39, 44, 18);
        int originalId = (int) database.characterDao().insert(hero);
        prefsCharacterIdsToCleanup.add(originalId);

        database.itemDao().insert(new ItemEntity(originalId, "Sunblade", 1, 3.0, true, "Radiant blade"));
        database.spellDao().insert(new SpellEntity(originalId, "Spirit Guardians", 3, "Conjuration", "1 Action", "Self", "Concentration, 10 min", "V, S, M", "Radiant spirits", true));
        database.journalDao().insert(new JournalEntryEntity(originalId, "Crypt Entry", "Cleared the lower vault.", JournalEntryEntity.CATEGORY_SESSION, "crypt"));

        List<ClassFeatureCounter> expectedFeatures = Arrays.asList(
                new ClassFeatureCounter("feat_cd", "Channel Divinity", 2, 1, ClassFeatureCounter.ResetType.SHORT_REST),
                new ClassFeatureCounter("feat_divine", "Divine Favor", 1, 0, ClassFeatureCounter.ResetType.LONG_REST)
        );
        List<CharacterAttack> expectedAttacks = Arrays.asList(
                new CharacterAttack("atk_sun", "Sunblade", 7, 1, 8, 4, "Radiant"),
                new CharacterAttack("atk_bolt", "Guiding Bolt", 7, 4, 6, 0, "Radiant")
        );
        DeathSaveState expectedDeathSaves = new DeathSaveState(2, 1);
        ConcentrationState expectedConcentration = ConcentrationState.of("Spirit Guardians");

        ClassFeatureStore featureStore = new ClassFeatureStore(context);
        AttackStore attackStore = new AttackStore(context);
        DeathSaveStore deathSaveStore = new DeathSaveStore(context);
        ConcentrationStore concentrationStore = new ConcentrationStore(context);

        featureStore.save(originalId, expectedFeatures);
        attackStore.save(originalId, expectedAttacks);
        deathSaveStore.save(originalId, expectedDeathSaves);
        concentrationStore.save(originalId, expectedConcentration);

        String json = repoWithContext.exportCharacterJsonSync(originalId);
        BackupRepository.ImportResult result = repoWithContext.importCharacterJsonSync(json);
        prefsCharacterIdsToCleanup.add(result.characterId);

        assertTrue(result.characterId > 0);
        assertNotEquals(originalId, result.characterId);
        assertEquals("Seraphina", result.characterName);
        assertEquals(1, result.itemCount);
        assertEquals(1, result.spellCount);
        assertEquals(1, result.journalEntryCount);

        // Verify all 4 v2 SharedPreferences stores were restored under the new remapped ID
        assertTrue(featureStore.isInitialized(result.characterId));
        assertEquals(expectedFeatures, featureStore.load(result.characterId));
        assertTrue(attackStore.isInitialized(result.characterId));
        assertEquals(expectedAttacks, attackStore.load(result.characterId));
        assertEquals(expectedDeathSaves, deathSaveStore.load(result.characterId));
        assertEquals(expectedConcentration, concentrationStore.load(result.characterId));

        // Verify original character's stores remain untouched
        assertEquals(expectedFeatures, featureStore.load(originalId));
        assertEquals(expectedAttacks, attackStore.load(originalId));
        assertEquals(expectedDeathSaves, deathSaveStore.load(originalId));
        assertEquals(expectedConcentration, concentrationStore.load(originalId));
    }
}
