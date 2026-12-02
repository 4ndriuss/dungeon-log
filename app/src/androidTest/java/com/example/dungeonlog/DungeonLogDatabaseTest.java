package com.example.dungeonlog;

import android.content.Context;

import androidx.room.Room;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.dungeonlog.data.dao.CharacterDao;
import com.example.dungeonlog.data.dao.DiceRollDao;
import com.example.dungeonlog.data.dao.ItemDao;
import com.example.dungeonlog.data.dao.JournalDao;
import com.example.dungeonlog.data.dao.SpellDao;
import com.example.dungeonlog.data.database.DungeonLogDatabase;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.entity.DiceRollEntity;
import com.example.dungeonlog.data.entity.ItemEntity;
import com.example.dungeonlog.data.entity.JournalEntryEntity;
import com.example.dungeonlog.data.entity.SpellEntity;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Instrumented Room persistence and relational integrity tests covering all five
 * entities, DAOs, SQL queries, aggregations, and foreign-key rules in
 * {@link DungeonLogDatabase}.
 */
@RunWith(AndroidJUnit4.class)
public class DungeonLogDatabaseTest {

    private DungeonLogDatabase database;
    private CharacterDao characterDao;
    private ItemDao itemDao;
    private SpellDao spellDao;
    private JournalDao journalDao;
    private DiceRollDao diceRollDao;

    @Before
    public void setUp() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        database = Room.inMemoryDatabaseBuilder(context, DungeonLogDatabase.class)
                .allowMainThreadQueries()
                .build();
        characterDao = database.characterDao();
        itemDao = database.itemDao();
        spellDao = database.spellDao();
        journalDao = database.journalDao();
        diceRollDao = database.diceRollDao();
    }

    @After
    public void tearDown() {
        database.close();
    }

    // -------------------------------------------------------------------------
    // CharacterDao Tests
    // -------------------------------------------------------------------------

    @Test
    public void character_insertReadUpdateAndDelete_persistsAcrossSyncAndLiveData() throws Exception {
        CharacterEntity hero = createCharacter("Lyra Dawnbringer", "Half-Elf", "Cleric", 5, 34, 38, 18, 1_000L);
        hero.strength = 14;
        hero.dexterity = 12;
        hero.constitution = 14;
        hero.intelligence = 10;
        hero.wisdom = 18;
        hero.charisma = 13;
        hero.proficiencyBonus = 3;
        hero.proficientSaves = "WIS,CHA";
        hero.proficientSkills = "Insight,Perception";

        int id = (int) characterDao.insert(hero);
        assertTrue(id > 0);

        CharacterEntity syncLoaded = characterDao.getCharacterByIdSync(id);
        assertNotNull(syncLoaded);
        assertEquals("Lyra Dawnbringer", syncLoaded.name);
        assertEquals("Cleric", syncLoaded.characterClass);
        assertEquals(18, syncLoaded.wisdom);
        assertEquals("WIS,CHA", syncLoaded.proficientSaves);

        CharacterEntity liveLoaded = LiveDataTestUtil.getOrAwaitValue(characterDao.getCharacterById(id));
        assertNotNull(liveLoaded);
        assertEquals(id, liveLoaded.id);
        assertEquals("Lyra Dawnbringer", liveLoaded.name);
        assertEquals(Integer.valueOf(1), LiveDataTestUtil.getOrAwaitValue(characterDao.getCharacterCount()));

        // Full entity update
        syncLoaded.name = "Lyra the Radiant";
        syncLoaded.level = 6;
        syncLoaded.maxHp = 45;
        syncLoaded.updatedAt = 2_000L;
        characterDao.update(syncLoaded);

        CharacterEntity updated = characterDao.getCharacterByIdSync(id);
        assertNotNull(updated);
        assertEquals("Lyra the Radiant", updated.name);
        assertEquals(6, updated.level);
        assertEquals(45, updated.maxHp);

        // Delete
        characterDao.delete(updated);
        assertNull(characterDao.getCharacterByIdSync(id));
        assertNull(LiveDataTestUtil.getOrAwaitValue(characterDao.getCharacterById(id)));
        assertEquals(Integer.valueOf(0), LiveDataTestUtil.getOrAwaitValue(characterDao.getCharacterCount()));
    }

    @Test
    public void character_targetedDaoUpdates_modifyHpHitDiceConditionsSpellSlotsAndCurrency() throws Exception {
        CharacterEntity hero = createCharacter("Bram Ironfoot", "Dwarf", "Paladin", 5, 44, 44, 18, 1_000L);
        int id = (int) characterDao.insert(hero);

        characterDao.updateHp(id, 29, 8, 2_000L);
        characterDao.updateHitDice(id, 2, 3_000L);
        characterDao.updateConditions(id, "Poisoned,Prone", 4_000L);
        characterDao.updateSpellSlots(id, "4,2,0,0,0,0,0,0,0", "1,2,0,0,0,0,0,0,0", 5_000L);
        characterDao.updateCurrency(id, 9, 14, 2, 75, 3, 6_000L);

        CharacterEntity reloaded = LiveDataTestUtil.getOrAwaitValue(characterDao.getCharacterById(id));
        assertNotNull(reloaded);
        assertEquals(29, reloaded.currentHp);
        assertEquals(8, reloaded.tempHp);
        assertEquals(2, reloaded.hitDiceUsed);
        assertEquals("Poisoned,Prone", reloaded.conditions);
        assertEquals("4,2,0,0,0,0,0,0,0", reloaded.spellSlotsMax);
        assertEquals("1,2,0,0,0,0,0,0,0", reloaded.spellSlotsUsed);
        assertEquals(9, reloaded.cp);
        assertEquals(14, reloaded.sp);
        assertEquals(2, reloaded.ep);
        assertEquals(75, reloaded.gp);
        assertEquals(3, reloaded.pp);
        assertEquals(6_000L, reloaded.updatedAt);
    }

    @Test
    public void character_getAllCharacters_ordersByUpdatedAtDescThenIdDesc() throws Exception {
        characterDao.insert(createCharacter("Oldest", "Human", "Fighter", 1, 10, 10, 15, 1_000L));
        characterDao.insert(createCharacter("Middle", "Elf", "Ranger", 2, 18, 18, 14, 2_000L));
        characterDao.insert(createCharacter("Newest", "Tiefling", "Wizard", 3, 20, 20, 12, 3_000L));

        List<CharacterEntity> all = LiveDataTestUtil.getOrAwaitValue(characterDao.getAllCharacters());
        assertEquals(3, all.size());
        assertEquals("Newest", all.get(0).name);
        assertEquals("Middle", all.get(1).name);
        assertEquals("Oldest", all.get(2).name);
    }

    // -------------------------------------------------------------------------
    // ItemDao Tests & Foreign-Key CASCADE
    // -------------------------------------------------------------------------

    @Test
    public void item_insertUpdateWeightAggregationAndOrdering_workAccurately() throws Exception {
        int charId = (int) characterDao.insert(createCharacter("Kaelen", "Human", "Fighter", 4, 36, 36, 17, 1_000L));

        // Empty inventory returns 0.0 via COALESCE
        Double initialWeight = LiveDataTestUtil.getOrAwaitValue(itemDao.getTotalWeightForCharacter(charId));
        assertNotNull(initialWeight);
        assertEquals(0.0, initialWeight, 0.0001);

        int chainMailId = (int) itemDao.insert(new ItemEntity(charId, "Chain Mail", 1, 55.0, true, "Heavy armor"));
        int potionId = (int) itemDao.insert(new ItemEntity(charId, "Healing Draught", 4, 0.5, false, "Restores HP"));
        int shieldId = (int) itemDao.insert(new ItemEntity(charId, "Aegis Shield", 1, 6.0, true, "Polished steel"));

        assertEquals(Integer.valueOf(3), LiveDataTestUtil.getOrAwaitValue(itemDao.getItemCountForCharacter(charId)));

        // Total weight: 1*55.0 + 4*0.5 + 1*6.0 = 63.0
        assertEquals(63.0, LiveDataTestUtil.getOrAwaitValue(itemDao.getTotalWeightForCharacter(charId)), 0.0001);

        // Ordering: equipped DESC, name COLLATE NOCASE ASC -> Aegis Shield, Chain Mail, Healing Draught
        List<ItemEntity> items = LiveDataTestUtil.getOrAwaitValue(itemDao.getItemsForCharacter(charId));
        assertEquals(3, items.size());
        assertEquals("Aegis Shield", items.get(0).name);
        assertEquals("Chain Mail", items.get(1).name);
        assertEquals("Healing Draught", items.get(2).name);

        // Update equipped & quantity via targeted DAO methods
        itemDao.setEquipped(chainMailId, false);
        itemDao.setQuantity(potionId, 10);

        // Total weight: 1*55.0 + 10*0.5 + 1*6.0 = 66.0
        assertEquals(66.0, LiveDataTestUtil.getOrAwaitValue(itemDao.getTotalWeightForCharacter(charId)), 0.0001);

        List<ItemEntity> reordered = LiveDataTestUtil.getOrAwaitValue(itemDao.getItemsForCharacter(charId));
        assertEquals("Aegis Shield", reordered.get(0).name);
        assertTrue(reordered.get(0).equipped);
        assertFalse(reordered.get(1).equipped);
        assertEquals(10, findItemById(reordered, potionId).quantity);

        // Update full item entity and verify persistence
        ItemEntity potionToUpdate = findItemById(reordered, potionId);
        potionToUpdate.name = "Greater Healing Draught";
        potionToUpdate.weight = 1.0;
        itemDao.update(potionToUpdate);
        // Total weight: 1*55.0 + 10*1.0 + 1*6.0 = 71.0
        assertEquals(71.0, LiveDataTestUtil.getOrAwaitValue(itemDao.getTotalWeightForCharacter(charId)), 0.0001);
        List<ItemEntity> afterUpdate = LiveDataTestUtil.getOrAwaitValue(itemDao.getItemsForCharacter(charId));
        assertEquals("Greater Healing Draught", findItemById(afterUpdate, potionId).name);

        // Delete one item
        itemDao.delete(findItemById(afterUpdate, shieldId));
        assertEquals(Integer.valueOf(2), LiveDataTestUtil.getOrAwaitValue(itemDao.getItemCountForCharacter(charId)));
        assertEquals(65.0, LiveDataTestUtil.getOrAwaitValue(itemDao.getTotalWeightForCharacter(charId)), 0.0001);
    }

    @Test
    public void item_foreignKeyCascade_deletesChildItemsWhenCharacterDeleted() throws Exception {
        int targetCharId = (int) characterDao.insert(createCharacter("Target Hero", "Elf", "Rogue", 3, 24, 24, 15, 1_000L));
        int otherCharId = (int) characterDao.insert(createCharacter("Other Hero", "Dwarf", "Cleric", 3, 28, 28, 17, 2_000L));

        itemDao.insert(new ItemEntity(targetCharId, "Shortsword", 1, 2.0, true, "Balanced blade"));
        itemDao.insert(new ItemEntity(targetCharId, "Thieves' Tools", 1, 1.0, false, "Lockpicks"));
        itemDao.insert(new ItemEntity(otherCharId, "Warhammer", 1, 2.0, true, "Dwarven steel"));

        CharacterEntity target = characterDao.getCharacterByIdSync(targetCharId);
        assertNotNull(target);
        characterDao.delete(target);

        assertTrue(LiveDataTestUtil.getOrAwaitValue(itemDao.getItemsForCharacter(targetCharId)).isEmpty());
        assertEquals(Integer.valueOf(0), LiveDataTestUtil.getOrAwaitValue(itemDao.getItemCountForCharacter(targetCharId)));
        assertEquals(0.0, LiveDataTestUtil.getOrAwaitValue(itemDao.getTotalWeightForCharacter(targetCharId)), 0.0001);

        // Unrelated character's inventory remains untouched
        List<ItemEntity> otherItems = LiveDataTestUtil.getOrAwaitValue(itemDao.getItemsForCharacter(otherCharId));
        assertEquals(1, otherItems.size());
        assertEquals("Warhammer", otherItems.get(0).name);
    }

    // -------------------------------------------------------------------------
    // SpellDao Tests & Foreign-Key CASCADE
    // -------------------------------------------------------------------------

    @Test
    public void spell_insertPreparedToggleAndSearch_workAccurately() throws Exception {
        int casterId = (int) characterDao.insert(createCharacter("Lyra", "Half-Elf", "Cleric", 5, 38, 38, 18, 1_000L));
        int otherId = (int) characterDao.insert(createCharacter("Vex", "Gnome", "Wizard", 5, 30, 30, 13, 2_000L));

        int flameId = (int) spellDao.insert(new SpellEntity(
                casterId, "Radiant Flame", 0, "Evocation", "1 Action", "60 ft", "Instantaneous", "V, S",
                "Searing beam of sacred fire", true
        ));
        int wardId = (int) spellDao.insert(new SpellEntity(
                casterId, "Sanctuary Ward", 2, "Abjuration", "1 Bonus Action", "30 ft", "1 minute", "V, S, M",
                "Protective aura shielding an ally", false
        ));
        int mendId = (int) spellDao.insert(new SpellEntity(
                casterId, "Mending Touch", 1, "Evocation", "1 Action", "Touch", "Instantaneous", "V, S",
                "Restore vitality to a wounded companion", true
        ));
        // Spell belonging to another character should never appear in casterId queries
        spellDao.insert(new SpellEntity(
                otherId, "Radiant Nova", 3, "Evocation", "1 Action", "Self", "Instantaneous", "V, S",
                "Burst of radiant light", true
        ));

        // Ordered by level ASC, name COLLATE NOCASE ASC
        List<SpellEntity> all = LiveDataTestUtil.getOrAwaitValue(spellDao.getSpellsForCharacter(casterId));
        assertEquals(3, all.size());
        assertEquals("Radiant Flame", all.get(0).name);
        assertEquals("Mending Touch", all.get(1).name);
        assertEquals("Sanctuary Ward", all.get(2).name);

        // Initial prepared spells: Radiant Flame, Mending Touch
        List<SpellEntity> prepared = LiveDataTestUtil.getOrAwaitValue(spellDao.getPreparedSpellsForCharacter(casterId));
        assertEquals(2, prepared.size());

        // Toggle prepared flags
        spellDao.setPrepared(wardId, true);
        spellDao.setPrepared(flameId, false);
        List<SpellEntity> updatedPrepared = LiveDataTestUtil.getOrAwaitValue(spellDao.getPreparedSpellsForCharacter(casterId));
        assertEquals(2, updatedPrepared.size());
        assertEquals("Mending Touch", updatedPrepared.get(0).name);
        assertEquals("Sanctuary Ward", updatedPrepared.get(1).name);

        // Search by name (case-insensitive, scoped to casterId)
        List<SpellEntity> byName = LiveDataTestUtil.getOrAwaitValue(spellDao.searchSpells(casterId, "radiant"));
        assertEquals(1, byName.size());
        assertEquals("Radiant Flame", byName.get(0).name);

        // Search by school
        List<SpellEntity> bySchool = LiveDataTestUtil.getOrAwaitValue(spellDao.searchSpells(casterId, "abjuration"));
        assertEquals(1, bySchool.size());
        assertEquals("Sanctuary Ward", bySchool.get(0).name);

        // Search by description
        List<SpellEntity> byDescription = LiveDataTestUtil.getOrAwaitValue(spellDao.searchSpells(casterId, "vitality"));
        assertEquals(1, byDescription.size());
        assertEquals(mendId, byDescription.get(0).id);

        // Full update and delete
        SpellEntity toEdit = byDescription.get(0);
        toEdit.name = "Greater Mending Touch";
        toEdit.level = 3;
        spellDao.update(toEdit);
        List<SpellEntity> afterUpdate = LiveDataTestUtil.getOrAwaitValue(spellDao.searchSpells(casterId, "Greater Mending"));
        assertEquals(1, afterUpdate.size());
        assertEquals(3, afterUpdate.get(0).level);

        spellDao.delete(afterUpdate.get(0));
        assertEquals(2, LiveDataTestUtil.getOrAwaitValue(spellDao.getSpellsForCharacter(casterId)).size());
    }

    @Test
    public void spell_foreignKeyCascade_deletesChildSpellsWhenCharacterDeleted() throws Exception {
        int targetId = (int) characterDao.insert(createCharacter("Arcanist", "High Elf", "Wizard", 4, 24, 24, 13, 1_000L));
        int survivorId = (int) characterDao.insert(createCharacter("Druid", "Wood Elf", "Druid", 4, 30, 30, 14, 2_000L));

        spellDao.insert(new SpellEntity(targetId, "Frost Lance", 1, "Evocation", "1 Action", "60 ft", "Instant", "V, S", "Shard of ice", true));
        spellDao.insert(new SpellEntity(targetId, "Mirror Veil", 2, "Illusion", "1 Action", "Self", "1 minute", "V, S", "Decoy images", false));
        spellDao.insert(new SpellEntity(survivorId, "Briar Snare", 1, "Conjuration", "1 Action", "90 ft", "1 minute", "V, S", "Thorny vines", true));

        CharacterEntity target = characterDao.getCharacterByIdSync(targetId);
        assertNotNull(target);
        characterDao.delete(target);

        assertTrue(LiveDataTestUtil.getOrAwaitValue(spellDao.getSpellsForCharacter(targetId)).isEmpty());
        assertTrue(LiveDataTestUtil.getOrAwaitValue(spellDao.getPreparedSpellsForCharacter(targetId)).isEmpty());

        List<SpellEntity> survivorSpells = LiveDataTestUtil.getOrAwaitValue(spellDao.getSpellsForCharacter(survivorId));
        assertEquals(1, survivorSpells.size());
        assertEquals("Briar Snare", survivorSpells.get(0).name);
    }

    // -------------------------------------------------------------------------
    // JournalDao Tests & Foreign-Key SET_NULL
    // -------------------------------------------------------------------------

    @Test
    public void journal_insertCategoryFilterSearchUpdateAndDelete_workAccurately() throws Exception {
        int charId = (int) characterDao.insert(createCharacter("Lyra", "Half-Elf", "Cleric", 5, 38, 38, 18, 1_000L));

        JournalEntryEntity session = createJournalEntry(
                charId, "Session 1: Belltower", "Explored flooded crypts beneath Oakhaven.",
                JournalEntryEntity.CATEGORY_SESSION, "oakhaven,crypts", 1_000L
        );
        JournalEntryEntity npc = createJournalEntry(
                null, "Magistrate Vane", "Harbor official who hired the party.",
                JournalEntryEntity.CATEGORY_NPC, "oakhaven,ally", 2_000L
        );
        JournalEntryEntity location = createJournalEntry(
                null, "Sunken Keep", "Ruined coastal fortress filled with smugglers.",
                JournalEntryEntity.CATEGORY_LOCATION, "reef,dungeon", 3_000L
        );

        int sessionId = (int) journalDao.insert(session);
        int npcId = (int) journalDao.insert(npc);
        journalDao.insert(location);

        assertEquals(Integer.valueOf(3), LiveDataTestUtil.getOrAwaitValue(journalDao.getEntryCount()));

        // All entries ordered by updatedAt DESC
        List<JournalEntryEntity> all = LiveDataTestUtil.getOrAwaitValue(journalDao.getAllEntries());
        assertEquals(3, all.size());
        assertEquals("Sunken Keep", all.get(0).title);
        assertEquals("Magistrate Vane", all.get(1).title);
        assertEquals("Session 1: Belltower", all.get(2).title);

        // Category filter
        List<JournalEntryEntity> npcs = LiveDataTestUtil.getOrAwaitValue(
                journalDao.getEntriesByCategory(JournalEntryEntity.CATEGORY_NPC)
        );
        assertEquals(1, npcs.size());
        assertEquals(npcId, npcs.get(0).id);

        // Search across title, content, and tags
        assertEquals(2, LiveDataTestUtil.getOrAwaitValue(journalDao.searchEntries("oakhaven")).size());
        assertEquals(1, LiveDataTestUtil.getOrAwaitValue(journalDao.searchEntries("smugglers")).size());
        assertEquals(1, LiveDataTestUtil.getOrAwaitValue(journalDao.searchEntries("Belltower")).size());

        // Update and delete
        JournalEntryEntity loadedSession = LiveDataTestUtil.getOrAwaitValue(journalDao.getEntryById(sessionId));
        assertNotNull(loadedSession);
        loadedSession.title = "Session 1: Flooded Belltower";
        loadedSession.updatedAt = 4_000L;
        journalDao.update(loadedSession);

        JournalEntryEntity afterUpdate = LiveDataTestUtil.getOrAwaitValue(journalDao.getEntryById(sessionId));
        assertNotNull(afterUpdate);
        assertEquals("Session 1: Flooded Belltower", afterUpdate.title);

        journalDao.delete(afterUpdate);
        assertNull(LiveDataTestUtil.getOrAwaitValue(journalDao.getEntryById(sessionId)));
        assertEquals(Integer.valueOf(2), LiveDataTestUtil.getOrAwaitValue(journalDao.getEntryCount()));
    }

    @Test
    public void journal_foreignKeySetNull_preservesEntryAndClearsCharacterIdWhenCharacterDeleted() throws Exception {
        int charId = (int) characterDao.insert(createCharacter("Fallen Hero", "Human", "Barbarian", 6, 65, 65, 15, 1_000L));

        JournalEntryEntity linked = createJournalEntry(
                charId,
                "Final Stand at Iron Pass",
                "Held the bridge against the raiding warband.",
                JournalEntryEntity.CATEGORY_SESSION,
                "ironpass,battle",
                2_000L
        );
        int entryId = (int) journalDao.insert(linked);

        JournalEntryEntity beforeDelete = LiveDataTestUtil.getOrAwaitValue(journalDao.getEntryById(entryId));
        assertNotNull(beforeDelete);
        assertEquals(Integer.valueOf(charId), beforeDelete.characterId);

        // Deleting the linked character must SET_NULL on characterId while keeping the journal entry
        CharacterEntity hero = characterDao.getCharacterByIdSync(charId);
        assertNotNull(hero);
        characterDao.delete(hero);

        JournalEntryEntity afterDelete = LiveDataTestUtil.getOrAwaitValue(journalDao.getEntryById(entryId));
        assertNotNull(afterDelete);
        assertNull(afterDelete.characterId);
        assertEquals("Final Stand at Iron Pass", afterDelete.title);
        assertEquals("Held the bridge against the raiding warband.", afterDelete.content);
        assertEquals(JournalEntryEntity.CATEGORY_SESSION, afterDelete.category);
        assertEquals("ironpass,battle", afterDelete.tags);
        assertEquals(Integer.valueOf(1), LiveDataTestUtil.getOrAwaitValue(journalDao.getEntryCount()));
    }

    // -------------------------------------------------------------------------
    // DiceRollDao Tests
    // -------------------------------------------------------------------------

    @Test
    public void diceRoll_insertRecentOrderingLimitAndClearAll_workAccurately() throws Exception {
        diceRollDao.insert(createDiceRoll("1d20 + 3", "[11] + 3", 3, 14, 1_000L));
        diceRollDao.insert(createDiceRoll("2d6 + 2", "[4, 5] + 2", 2, 11, 2_000L));
        diceRollDao.insert(createDiceRoll("1d20", "[20]", 0, 20, 3_000L));
        diceRollDao.insert(createDiceRoll("1d12 + 1", "[9] + 1", 1, 10, 4_000L));
        diceRollDao.insert(createDiceRoll("4d8 - 1", "[3, 6, 2, 7] - 1", -1, 17, 4_000L));

        // Limit=2 returns the 2 most recent rolls, breaking same-timestamp ties by id DESC
        List<DiceRollEntity> topTwo = LiveDataTestUtil.getOrAwaitValue(diceRollDao.getRecentRolls(2));
        assertEquals(2, topTwo.size());
        assertEquals("4d8 - 1", topTwo.get(0).expression);
        assertEquals(17, topTwo.get(0).total);
        assertEquals("1d12 + 1", topTwo.get(1).expression);
        assertEquals(10, topTwo.get(1).total);

        // Full history ordered newest first (rolledAt DESC, id DESC)
        List<DiceRollEntity> all = LiveDataTestUtil.getOrAwaitValue(diceRollDao.getRecentRolls(10));
        assertEquals(5, all.size());
        assertEquals(4_000L, all.get(0).rolledAt);
        assertEquals("4d8 - 1", all.get(0).expression);
        assertEquals(4_000L, all.get(1).rolledAt);
        assertEquals("1d12 + 1", all.get(1).expression);
        assertEquals(3_000L, all.get(2).rolledAt);
        assertEquals(2_000L, all.get(3).rolledAt);
        assertEquals(1_000L, all.get(4).rolledAt);

        // clearAll removes every record
        diceRollDao.clearAll();
        List<DiceRollEntity> afterClear = LiveDataTestUtil.getOrAwaitValue(diceRollDao.getRecentRolls(10));
        assertTrue(afterClear.isEmpty());
    }

    // -------------------------------------------------------------------------
    // Test Data Builders
    // -------------------------------------------------------------------------

    private static CharacterEntity createCharacter(
            String name,
            String species,
            String characterClass,
            int level,
            int currentHp,
            int maxHp,
            int armorClass,
            long updatedAt
    ) {
        CharacterEntity c = new CharacterEntity(name, species, characterClass, "Adventurer", level, currentHp, maxHp, armorClass);
        c.updatedAt = updatedAt;
        return c;
    }

    private static JournalEntryEntity createJournalEntry(
            Integer characterId,
            String title,
            String content,
            String category,
            String tags,
            long timestamp
    ) {
        JournalEntryEntity entry = new JournalEntryEntity(characterId, title, content, category, tags);
        entry.createdAt = timestamp;
        entry.updatedAt = timestamp;
        return entry;
    }

    private static DiceRollEntity createDiceRoll(
            String expression,
            String breakdown,
            int modifier,
            int total,
            long rolledAt
    ) {
        DiceRollEntity roll = new DiceRollEntity(expression, breakdown, modifier, total);
        roll.rolledAt = rolledAt;
        return roll;
    }

    private static ItemEntity findItemById(List<ItemEntity> items, int id) {
        for (ItemEntity item : items) {
            if (item.id == id) {
                return item;
            }
        }
        throw new AssertionError("Expected item with id=" + id);
    }
}
