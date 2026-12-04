package com.example.dungeonlog;

import com.example.dungeonlog.data.combat.InitiativeCombatant;
import com.example.dungeonlog.data.combat.InitiativeStore;
import com.example.dungeonlog.data.combat.InitiativeTrackerState;
import com.example.dungeonlog.ui.combat.InitiativeAdapter;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * JVM unit tests covering InitiativeCombatant, InitiativeTrackerState turn/round mechanics,
 * tie-breaking sort order, HP clamping, InitiativeAdapter row mapping, and InitiativeStore
 * delimiter-safe serialization.
 */
public class InitiativeTrackerTest {

    // -------------------------------------------------------------------------
    // Empty State & Model Clamping
    // -------------------------------------------------------------------------

    @Test
    public void emptyState_startsAtRoundOneWithNegativeOneActiveIndex() {
        InitiativeTrackerState state = InitiativeTrackerState.empty();
        assertTrue(state.isEmpty());
        assertEquals(1, state.round);
        assertEquals(-1, state.activeIndex);
        assertNull(state.getActiveCombatant());
        assertNull(state.getActiveCombatantId());

        assertEquals(state, state.nextTurn());
        assertEquals(state, state.previousTurn());
    }

    @Test
    public void combatantConstructor_clampsMaxHpCurrentHpAndCharacterId() {
        InitiativeCombatant zeroMax = new InitiativeCombatant(
                "c1", "  Skeleton  ", 12, 2, 50, 0, -4, false, 0
        );
        assertEquals("Skeleton", zeroMax.name);
        assertEquals(1, zeroMax.maxHp);
        assertEquals(1, zeroMax.currentHp);
        assertEquals(0, zeroMax.armorClass);
        assertEquals(InitiativeCombatant.NO_CHARACTER_ID, zeroMax.characterId);

        InitiativeCombatant negativeCurrent = new InitiativeCombatant(
                "", "Bandit", 9, 1, -10, 22, 13, false, -5
        );
        assertFalse(negativeCurrent.id.isEmpty());
        assertEquals(0, negativeCurrent.currentHp);
        assertEquals(22, negativeCurrent.maxHp);
        assertEquals(InitiativeCombatant.NO_CHARACTER_ID, negativeCurrent.characterId);
    }

    // -------------------------------------------------------------------------
    // Sorting & Tie-Breaking
    // -------------------------------------------------------------------------

    @Test
    public void sortCombatants_ordersByInitiativeScoreDescendingIncludingNegatives() {
        InitiativeCombatant slow = npc("z1", "Zombie", -2, -2, false);
        InitiativeCombatant mid = npc("g1", "Goblin", 14, 2, false);
        InitiativeCombatant fast = npc("r1", "Rogue", 23, 4, true);

        List<InitiativeCombatant> sorted = InitiativeTrackerState.sortCombatants(
                Arrays.asList(slow, fast, mid)
        );
        assertEquals(Arrays.asList(fast, mid, slow), sorted);
    }

    @Test
    public void sortCombatants_breaksTiesByDexModifierThenPlayerFirstThenNameCaseInsensitive() {
        // Initiative 15 tie-break group:
        // 1) Higher DEX (+4) wins regardless of isPlayer
        InitiativeCombatant enemyHighDex = npc("e_dex", "Quickling", 15, 4, false);
        // 2) DEX +2, Player comes before Enemy
        InitiativeCombatant allyBeta = npc("p_beta", "bryn", 15, 2, true);
        InitiativeCombatant allyAlpha = npc("p_alpha", "Aria", 15, 2, true);
        InitiativeCombatant enemyAlpha = npc("e_alpha", "acolyte", 15, 2, false);
        InitiativeCombatant enemyBeta = npc("e_beta", "Bugbear", 15, 2, false);
        // 3) Lower DEX (-1) comes last in initiative 15 group
        InitiativeCombatant enemyLowDex = npc("e_low", "Ogre", 15, -1, false);

        List<InitiativeCombatant> sorted = InitiativeTrackerState.sortCombatants(Arrays.asList(
                enemyLowDex,
                enemyBeta,
                allyBeta,
                enemyAlpha,
                enemyHighDex,
                allyAlpha
        ));

        assertEquals(Arrays.asList(
                enemyHighDex,
                allyAlpha,
                allyBeta,
                enemyAlpha,
                enemyBeta,
                enemyLowDex
        ), sorted);
    }

    // -------------------------------------------------------------------------
    // Insert, Upsert & Active-Turn Preservation
    // -------------------------------------------------------------------------

    @Test
    public void addCombatant_preservesCurrentlyActiveCombatantWhenInsertingAboveOrBelow() {
        InitiativeCombatant fighter = npc("id_fighter", "Fighter", 16, 1, true);
        InitiativeCombatant orc = npc("id_orc", "Orc", 12, 1, false);

        InitiativeTrackerState state = InitiativeTrackerState.empty()
                .addCombatant(orc)
                .addCombatant(fighter);

        // Order is [Fighter(16), Orc(12)]; active starts on Orc because Orc was first added!
        // Wait: when Orc was added first, Orc became active; adding Fighter(16) above Orc shifts
        // activeIndex to 1 so Orc's active turn is preserved!
        assertEquals(1, state.round);
        assertEquals(1, state.activeIndex);
        assertEquals("id_orc", state.getActiveCombatantId());

        // Advance to Round 2, Fighter's turn (index 0)
        state = state.nextTurn();
        assertEquals(2, state.round);
        assertEquals(0, state.activeIndex);
        assertEquals("id_fighter", state.getActiveCombatantId());

        // Insert Assassin(24) above Fighter -> Fighter moves to index 1 and stays active!
        InitiativeCombatant assassin = npc("id_assassin", "Assassin", 24, 4, false);
        state = state.addCombatant(assassin);
        assertEquals(2, state.round);
        assertEquals(1, state.activeIndex);
        assertEquals("id_fighter", state.getActiveCombatantId());

        // Insert Slime(3) below Fighter -> Fighter remains at index 1 and stays active!
        InitiativeCombatant slime = npc("id_slime", "Ooze", 3, -3, false);
        state = state.addCombatant(slime);
        assertEquals(2, state.round);
        assertEquals(1, state.activeIndex);
        assertEquals("id_fighter", state.getActiveCombatantId());
    }

    @Test
    public void upsertCharacterCombatant_addsOnceAndUpdatesExistingHeroWithoutDuplicating() {
        InitiativeTrackerState state = InitiativeTrackerState.empty()
                .addCombatant(npc("goblin", "Goblin", 14, 2, false))
                .upsertCharacterCombatant(7, "Lyra Dawnbringer", 11, 1, 30, 38, 18);

        assertEquals(2, state.combatants.size());
        assertEquals("goblin", state.getActiveCombatantId());

        // Re-roll hero to 19 -> hero moves to index 0, Goblin stays active at index 1, still 2 combatants
        state = state.upsertCharacterCombatant(7, "Lyra Dawnbringer", 19, 1, 28, 38, 18);
        assertEquals(2, state.combatants.size());
        assertEquals("Lyra Dawnbringer", state.combatants.get(0).name);
        assertEquals(19, state.combatants.get(0).initiativeScore);
        assertEquals(28, state.combatants.get(0).currentHp);
        assertEquals(1, state.activeIndex);
        assertEquals("goblin", state.getActiveCombatantId());

        // Now advance turn to Lyra (index 0 in Round 2) and re-roll Lyra to 8 -> Lyra stays active at index 1!
        state = state.nextTurn();
        assertEquals(2, state.round);
        assertEquals(0, state.activeIndex);
        assertEquals(7, state.getActiveCombatant().characterId);

        state = state.upsertCharacterCombatant(7, "Lyra Dawnbringer", 8, 1, 28, 38, 18);
        assertEquals(2, state.combatants.size());
        assertEquals(1, state.activeIndex);
        assertEquals(7, state.getActiveCombatant().characterId);
    }

    // -------------------------------------------------------------------------
    // Remove & Safe Active-Index Adjustment
    // -------------------------------------------------------------------------

    @Test
    public void removeCombatant_adjustsActiveIndexSafelyAcrossAllPositions() {
        InitiativeCombatant a = npc("a", "Alpha", 20, 2, true);
        InitiativeCombatant b = npc("b", "Bravo", 16, 1, false);
        InitiativeCombatant c = npc("c", "Charlie", 12, 0, true);
        InitiativeCombatant d = npc("d", "Delta", 8, -1, false);

        InitiativeTrackerState state = new InitiativeTrackerState(
                2, 2, Arrays.asList(a, b, c, d)
        );
        assertEquals("c", state.getActiveCombatantId());

        // 1) Remove 'a' (before active 'c') -> 'c' shifts from index 2 to index 1
        state = state.removeCombatant("a");
        assertEquals(3, state.combatants.size());
        assertEquals(1, state.activeIndex);
        assertEquals("c", state.getActiveCombatantId());

        // 2) Remove 'd' (after active 'c') -> 'c' remains at index 1 (now last in [b, c])
        state = state.removeCombatant("d");
        assertEquals(2, state.combatants.size());
        assertEquals(1, state.activeIndex);
        assertEquals("c", state.getActiveCombatantId());

        // 3) Remove active 'c' when 'c' is last in list -> wraps safely to index 0 ('b')
        state = state.removeCombatant("c");
        assertEquals(1, state.combatants.size());
        assertEquals(0, state.activeIndex);
        assertEquals("b", state.getActiveCombatantId());

        // 4) Remove final combatant 'b' -> resets to empty state (round 1, activeIndex -1)
        state = state.removeCombatant("b");
        assertTrue(state.isEmpty());
        assertEquals(1, state.round);
        assertEquals(-1, state.activeIndex);
    }

    @Test
    public void removeCombatant_whenActiveInMiddle_passesTurnToNextInOrder() {
        InitiativeCombatant a = npc("a", "Alpha", 20, 0, true);
        InitiativeCombatant b = npc("b", "Bravo", 15, 0, false);
        InitiativeCombatant c = npc("c", "Charlie", 10, 0, false);

        InitiativeTrackerState state = new InitiativeTrackerState(1, 1, Arrays.asList(a, b, c));
        assertEquals("b", state.getActiveCombatantId());

        state = state.removeCombatant("b");
        assertEquals(2, state.combatants.size());
        assertEquals(1, state.activeIndex);
        assertEquals("c", state.getActiveCombatantId());

        // Removing non-existent ID is a no-op
        assertEquals(state, state.removeCombatant("missing"));
    }

    // -------------------------------------------------------------------------
    // Turn Advancement & Rewind (Round Increment, Wrap & Floor)
    // -------------------------------------------------------------------------

    @Test
    public void nextTurnAndPreviousTurn_wrapAcrossRoundsAndFloorAtRoundOne() {
        InitiativeCombatant a = npc("a", "Paladin", 18, 0, true);
        InitiativeCombatant b = npc("b", "Cultist", 13, 1, false);
        InitiativeCombatant c = npc("c", "Dragon Wyrmling", 9, 0, false);

        InitiativeTrackerState state = new InitiativeTrackerState(1, 0, Arrays.asList(a, b, c));
        assertEquals(1, state.round);
        assertEquals(0, state.activeIndex);

        // Floor check at Round 1, index 0
        state = state.previousTurn();
        assertEquals(1, state.round);
        assertEquals(0, state.activeIndex);

        // Advance through Round 1 -> Round 2
        state = state.nextTurn(); // R1, idx 1 (b)
        assertEquals(1, state.round);
        assertEquals(1, state.activeIndex);

        state = state.nextTurn(); // R1, idx 2 (c)
        assertEquals(1, state.round);
        assertEquals(2, state.activeIndex);

        state = state.nextTurn(); // Wraps to R2, idx 0 (a)
        assertEquals(2, state.round);
        assertEquals(0, state.activeIndex);
        assertEquals("a", state.getActiveCombatantId());

        // Step backward from R2, idx 0 -> wraps to R1, idx 2 (c)
        state = state.previousTurn();
        assertEquals(1, state.round);
        assertEquals(2, state.activeIndex);
        assertEquals("c", state.getActiveCombatantId());

        // Step backward to R1, idx 1 -> R1, idx 0 -> floored at R1, idx 0
        state = state.previousTurn();
        assertEquals(1, state.round);
        assertEquals(1, state.activeIndex);

        state = state.previousTurn();
        assertEquals(1, state.round);
        assertEquals(0, state.activeIndex);

        state = state.previousTurn();
        assertEquals(1, state.round);
        assertEquals(0, state.activeIndex);
    }

    // -------------------------------------------------------------------------
    // HP Clamping & Clear Reset
    // -------------------------------------------------------------------------

    @Test
    public void adjustCombatantHp_clampsBetweenZeroAndMaxHpWithoutAlteringTurn() {
        InitiativeCombatant boss = new InitiativeCombatant(
                "boss", "Hobgoblin Captain", 17, 2, 25, 39, 17, false, -1
        );
        InitiativeCombatant hero = new InitiativeCombatant(
                "hero", "Ranger", 14, 3, 20, 28, 15, true, 1
        );

        InitiativeTrackerState state = new InitiativeTrackerState(3, 1, Arrays.asList(boss, hero));

        state = state.adjustCombatantHp("boss", -10);
        assertEquals(15, state.combatants.get(0).currentHp);

        // Overkill clamps at 0
        state = state.adjustCombatantHp("boss", -500);
        assertEquals(0, state.combatants.get(0).currentHp);

        // Revive and overheal clamps at maxHp (39)
        state = state.adjustCombatantHp("boss", 8);
        assertEquals(8, state.combatants.get(0).currentHp);
        state = state.adjustCombatantHp("boss", 999);
        assertEquals(39, state.combatants.get(0).currentHp);

        // Round and activeIndex untouched
        assertEquals(3, state.round);
        assertEquals(1, state.activeIndex);
        assertEquals("hero", state.getActiveCombatantId());

        // Clear resets everything
        InitiativeTrackerState cleared = state.clear();
        assertTrue(cleared.isEmpty());
        assertEquals(1, cleared.round);
        assertEquals(-1, cleared.activeIndex);
    }

    // -------------------------------------------------------------------------
    // Adapter RowItem Diff Mapping
    // -------------------------------------------------------------------------

    @Test
    public void adapterRowItems_marksActiveCombatantAndChangesEqualityOnTurnAdvance() {
        InitiativeCombatant a = npc("a", "Wizard", 19, 2, true);
        InitiativeCombatant b = npc("b", "Imp", 14, 3, false);

        InitiativeTrackerState r1 = new InitiativeTrackerState(1, 0, Arrays.asList(a, b));
        List<InitiativeAdapter.RowItem> rowsBefore = InitiativeAdapter.toRowItems(r1);
        assertEquals(2, rowsBefore.size());
        assertTrue(rowsBefore.get(0).isActive);
        assertFalse(rowsBefore.get(1).isActive);

        List<InitiativeAdapter.RowItem> rowsAfter = InitiativeAdapter.toRowItems(r1.nextTurn());
        assertFalse(rowsAfter.get(0).isActive);
        assertTrue(rowsAfter.get(1).isActive);
        assertNotEquals(rowsBefore.get(0), rowsAfter.get(0));
        assertNotEquals(rowsBefore.get(1), rowsAfter.get(1));
    }

    // -------------------------------------------------------------------------
    // Serialization Round-Trip & Special Delimiters
    // -------------------------------------------------------------------------

    @Test
    public void serializationRoundTrip_preservesAllFieldsAndSpecialDelimitersInNames() {
        String trickyName1 = "Goblin | Boss; #1\nPhase 2\r\t, %25 +3 = \"Elite\" \\ 🐉";
        String trickyName2 = "Lyra | Dawnbringer (v1|99|0)";

        InitiativeCombatant hero = new InitiativeCombatant(
                "uuid|hero%1",
                trickyName2,
                21,
                3,
                29,
                38,
                18,
                true,
                42
        );
        InitiativeCombatant monster = new InitiativeCombatant(
                "uuid|monster\n2",
                trickyName1,
                14,
                -2,
                0,
                65,
                16,
                false,
                InitiativeCombatant.NO_CHARACTER_ID
        );

        InitiativeTrackerState original = new InitiativeTrackerState(
                4, 1, Arrays.asList(hero, monster)
        );

        String serialized = InitiativeStore.serialize(original);
        InitiativeTrackerState restored = InitiativeStore.deserialize(serialized);

        assertEquals(original, restored);
        assertEquals(4, restored.round);
        assertEquals(1, restored.activeIndex);
        assertNotNull(restored.getActiveCombatant());
        assertEquals(trickyName1, restored.getActiveCombatant().name);
        assertEquals(0, restored.getActiveCombatant().currentHp);
        assertEquals(65, restored.getActiveCombatant().maxHp);
        assertEquals(-2, restored.getActiveCombatant().dexModifier);
        assertEquals(42, restored.combatants.get(0).characterId);
    }

    @Test
    public void deserialize_handlesEmptyNullAndCorruptedStringsSafely() {
        assertEquals(InitiativeTrackerState.empty(), InitiativeStore.deserialize(null));
        assertEquals(InitiativeTrackerState.empty(), InitiativeStore.deserialize(""));
        assertEquals(InitiativeTrackerState.empty(), InitiativeStore.deserialize("   "));
        assertEquals(InitiativeTrackerState.empty(), InitiativeStore.deserialize("corrupted|payload"));
        assertEquals(InitiativeTrackerState.empty(), InitiativeStore.deserialize("v99|2|0\na|b|10|0|5|5|12|1|-1"));

        String emptySerialized = InitiativeStore.serialize(InitiativeTrackerState.empty());
        assertEquals(InitiativeTrackerState.empty(), InitiativeStore.deserialize(emptySerialized));
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private static InitiativeCombatant npc(
            String id,
            String name,
            int initiativeScore,
            int dexModifier,
            boolean isPlayer
    ) {
        return new InitiativeCombatant(
                id,
                name,
                initiativeScore,
                dexModifier,
                15,
                15,
                13,
                isPlayer,
                InitiativeCombatant.NO_CHARACTER_ID
        );
    }
}
