package com.example.dungeonlog;

import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.utils.DndMath;
import com.example.dungeonlog.utils.ValidationUtils;
import com.example.dungeonlog.viewmodel.SpellbookViewModel;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * Unit tests verifying combat tracker math, rest recovery, spell slot tracking,
 * condition CSV toggling, and saving throw / skill modifier calculations.
 */
public class CombatLogicTest {

    // -------------------------------------------------------------------------
    // Damage & Temporary HP Absorption
    // -------------------------------------------------------------------------

    @Test
    public void applyDamage_partialAbsorptionByTempHpLeavesCurrentHpUnchanged() {
        int[] result = DndMath.applyDamage(34, 10, 4);
        assertArrayEquals(new int[]{34, 6}, result);
    }

    @Test
    public void applyDamage_exactTempHpDepletionLeavesCurrentHpUnchanged() {
        int[] result = DndMath.applyDamage(34, 10, 10);
        assertArrayEquals(new int[]{34, 0}, result);
    }

    @Test
    public void applyDamage_spillsOverFromTempHpIntoCurrentHp() {
        int[] result = DndMath.applyDamage(34, 5, 12);
        assertArrayEquals(new int[]{27, 0}, result);
    }

    @Test
    public void applyDamage_withZeroTempHpDirectlyReducesCurrentHp() {
        int[] result = DndMath.applyDamage(20, 0, 7);
        assertArrayEquals(new int[]{13, 0}, result);
    }

    @Test
    public void applyDamage_overkillClampsCurrentHpAndTempHpAtZero() {
        int[] result = DndMath.applyDamage(12, 4, 100);
        assertArrayEquals(new int[]{0, 0}, result);
    }

    @Test
    public void applyDamage_zeroOrNegativeDamageDoesNotReduceHp() {
        assertArrayEquals(new int[]{25, 6}, DndMath.applyDamage(25, 6, 0));
        assertArrayEquals(new int[]{25, 6}, DndMath.applyDamage(25, 6, -15));
    }

    @Test
    public void applyDamage_negativeTempOrCurrentHpNeverProducesNegativeOutput() {
        assertArrayEquals(new int[]{15, 0}, DndMath.applyDamage(20, -5, 5));
        assertArrayEquals(new int[]{0, 0}, DndMath.applyDamage(-3, -2, 0));
    }

    // -------------------------------------------------------------------------
    // Healing & HP Clamping (0..maxHp)
    // -------------------------------------------------------------------------

    @Test
    public void applyHealing_restoresHpWithinBounds() {
        assertEquals(26, DndMath.applyHealing(18, 38, 8));
    }

    @Test
    public void applyHealing_clampsAtMaxHp() {
        assertEquals(38, DndMath.applyHealing(35, 38, 20));
        assertEquals(38, DndMath.applyHealing(38, 38, 5));
    }

    @Test
    public void applyHealing_revivesFromZeroHp() {
        assertEquals(9, DndMath.applyHealing(0, 38, 9));
    }

    @Test
    public void applyHealing_zeroOrNegativeHealAmountLeavesValidHpIntact() {
        assertEquals(20, DndMath.applyHealing(20, 38, 0));
        assertEquals(20, DndMath.applyHealing(20, 38, -10));
    }

    @Test
    public void applyHealing_handlesNegativeCurrentHpAndInvalidMaxHp() {
        assertEquals(5, DndMath.applyHealing(-4, 20, 5));
        assertEquals(1, DndMath.applyHealing(0, 0, 10));
        assertEquals(1, DndMath.applyHealing(0, -5, 10));
        assertEquals(30, DndMath.applyHealing(50, 30, 0));
    }

    // -------------------------------------------------------------------------
    // Long Rest & Hit Dice Recovery: max(1, total / 2)
    // -------------------------------------------------------------------------

    @Test
    public void longRestHitDiceRecovery_recoversHalfRoundedDownWithMinimumOfOne() {
        assertEquals(0, computeLongRestHitDiceUsed(1, 1));   // max(1, 0) = 1 -> 1 - 1 = 0
        assertEquals(1, computeLongRestHitDiceUsed(2, 2));   // max(1, 1) = 1 -> 2 - 1 = 1
        assertEquals(2, computeLongRestHitDiceUsed(3, 3));   // max(1, 1) = 1 -> 3 - 1 = 2
        assertEquals(2, computeLongRestHitDiceUsed(4, 4));   // max(1, 2) = 2 -> 4 - 2 = 2
        assertEquals(3, computeLongRestHitDiceUsed(5, 5));   // max(1, 2) = 2 -> 5 - 2 = 3
        assertEquals(5, computeLongRestHitDiceUsed(9, 9));   // max(1, 4) = 4 -> 9 - 4 = 5
        assertEquals(10, computeLongRestHitDiceUsed(20, 20)); // max(1, 10) = 10 -> 20 - 10 = 10
    }

    @Test
    public void longRestHitDiceRecovery_clampsRemainingUsedAtZero() {
        assertEquals(0, computeLongRestHitDiceUsed(6, 2));   // recover 3 from 2 used -> 0
        assertEquals(0, computeLongRestHitDiceUsed(6, 0));   // already full -> 0
        assertEquals(0, computeLongRestHitDiceUsed(0, 1));   // invalid total clamped to 1 -> recover 1 -> 0
    }

    @Test
    public void hitDiceSpendAndRecover_clampsBetweenZeroAndTotal() {
        assertEquals(1, adjustHitDiceUsed(5, 0, 1));
        assertEquals(5, adjustHitDiceUsed(5, 5, 1));   // cannot exceed total
        assertEquals(0, adjustHitDiceUsed(5, 0, -1));  // cannot drop below 0
        assertEquals(1, adjustHitDiceUsed(0, 0, 5));   // total clamped to at least 1
    }

    @Test
    public void longRest_restoresHpClearsTempHpRecoversHitDiceAndResetsSpellSlots() {
        CharacterEntity hero = createSampleCleric();
        hero.currentHp = 12;
        hero.tempHp = 7;
        hero.hitDiceTotal = 5;
        hero.hitDiceUsed = 4;
        hero.conditions = "Poisoned,Prone";
        hero.spellSlotsMax = "4,3,2,0,0,0,0,0,0";
        hero.spellSlotsUsed = "3,2,1,0,0,0,0,0,0";

        applyLongRest(hero);

        assertEquals(38, hero.currentHp);
        assertEquals(0, hero.tempHp);
        assertEquals(2, hero.hitDiceUsed); // 4 - max(1, 5/2) = 4 - 2 = 2
        assertEquals("4,3,2,0,0,0,0,0,0", hero.spellSlotsMax);
        assertEquals("0,0,0,0,0,0,0,0,0", hero.spellSlotsUsed);
        assertEquals("Poisoned,Prone", hero.conditions);
    }

    @Test
    public void characterEntityConstructor_initializesHitDiceTotalToAtLeastOne() {
        CharacterEntity lvl0 = new CharacterEntity("Novice", "Human", "Fighter", "Folk Hero", 0, 8, 8, 12);
        assertEquals(1, lvl0.hitDiceTotal);

        CharacterEntity lvl7 = new CharacterEntity("Veteran", "Dwarf", "Paladin", "Soldier", 7, 60, 60, 18);
        assertEquals(7, lvl7.hitDiceTotal);
        assertEquals("0,0,0,0,0,0,0,0,0", lvl7.spellSlotsMax);
        assertEquals("0,0,0,0,0,0,0,0,0", lvl7.spellSlotsUsed);
    }

    // -------------------------------------------------------------------------
    // Spell Slot Usage, Clamping, Reconfiguration & Reset
    // -------------------------------------------------------------------------

    @Test
    public void spellSlotUsage_clampsBetweenZeroAndMaxPerLevel() {
        assertEquals(1, SpellbookViewModel.clampSlotUsed(0, 4, 1));
        assertEquals(4, SpellbookViewModel.clampSlotUsed(4, 4, 1));
        assertEquals(4, SpellbookViewModel.clampSlotUsed(2, 4, 10));
        assertEquals(0, SpellbookViewModel.clampSlotUsed(0, 4, -1));
        assertEquals(0, SpellbookViewModel.clampSlotUsed(1, 4, -5));
        assertEquals(0, SpellbookViewModel.clampSlotUsed(2, 0, 1));
        assertEquals(0, SpellbookViewModel.clampSlotUsed(2, -3, 1));
    }

    @Test
    public void spellSlotCsvMutation_updatesSingleLevelAndPreservesOtherLevels() {
        int[] maxSlots = DndMath.parseIntArrayCsv("4,3,2,0,0,0,0,0,0", DndMath.SPELL_SLOT_LEVELS);
        int[] usedSlots = DndMath.parseIntArrayCsv("1,2,0,0,0,0,0,0,0", DndMath.SPELL_SLOT_LEVELS);

        // Spend a level 1 slot (index 0) and try to overspend level 2 (index 1)
        usedSlots[0] = SpellbookViewModel.clampSlotUsed(usedSlots[0], maxSlots[0], 1);
        usedSlots[1] = SpellbookViewModel.clampSlotUsed(usedSlots[1], maxSlots[1], 5);
        // Attempt to restore level 3 below zero (index 2)
        usedSlots[2] = SpellbookViewModel.clampSlotUsed(usedSlots[2], maxSlots[2], -1);

        assertEquals("2,3,0,0,0,0,0,0,0", DndMath.toIntArrayCsv(usedSlots));
    }

    @Test
    public void spellSlotReconfiguration_clampsMaxToZeroThroughNineAndClampsUsedToNewMax() {
        int[] newMax = {12, 2, -1, 4, 0, 0, 0, 0, 0};
        int[] usedSlots = DndMath.parseIntArrayCsv("4,3,1,2,0,0,0,0,0", DndMath.SPELL_SLOT_LEVELS);

        for (int i = 0; i < DndMath.SPELL_SLOT_LEVELS; i++) {
            newMax[i] = ValidationUtils.clamp(newMax[i], 0, 9);
            usedSlots[i] = Math.min(usedSlots[i], newMax[i]);
        }

        assertEquals("9,2,0,4,0,0,0,0,0", DndMath.toIntArrayCsv(newMax));
        assertEquals("4,2,0,2,0,0,0,0,0", DndMath.toIntArrayCsv(usedSlots));
    }

    @Test
    public void spellSlotReset_zeroesAllNineLevels() {
        int[] zeros = DndMath.parseIntArrayCsv("0,0,0,0,0,0,0,0,0", DndMath.SPELL_SLOT_LEVELS);
        assertEquals(DndMath.SPELL_SLOT_LEVELS, zeros.length);
        assertArrayEquals(new int[]{0, 0, 0, 0, 0, 0, 0, 0, 0}, zeros);
        assertEquals("0,0,0,0,0,0,0,0,0", DndMath.toIntArrayCsv(zeros));
    }

    // -------------------------------------------------------------------------
    // Condition CSV Toggle & Deduplication
    // -------------------------------------------------------------------------

    @Test
    public void conditionToggle_addsRemovesAndPreservesOrder() {
        String state = "";
        state = toggleCsvToken(state, "Poisoned");
        assertEquals("Poisoned", state);

        state = toggleCsvToken(state, "Prone");
        assertEquals("Poisoned,Prone", state);

        state = toggleCsvToken(state, "Blinded");
        assertEquals("Poisoned,Prone,Blinded", state);

        state = toggleCsvToken(state, "Prone");
        assertEquals("Poisoned,Blinded", state);

        state = toggleCsvToken(state, "Poisoned");
        state = toggleCsvToken(state, "Blinded");
        assertEquals("", state);
    }

    @Test
    public void conditionToggle_deduplicatesAndNormalizesMessyCsv() {
        String raw = " Poisoned , , Prone , Poisoned , Stunned , ";
        Set<String> parsed = DndMath.parseCsvSet(raw);
        assertEquals(new LinkedHashSet<>(Arrays.asList("Poisoned", "Prone", "Stunned")), parsed);

        String afterRemovingPoisoned = toggleCsvToken(raw, "Poisoned");
        assertEquals("Prone,Stunned", afterRemovingPoisoned);
    }

    @Test
    public void standardConditions_containsAllFifteenDnd5eConditionsAndIsUnmodifiable() {
        assertEquals(15, DndMath.STANDARD_CONDITIONS.size());
        assertEquals(15, new HashSet<>(DndMath.STANDARD_CONDITIONS).size());
        assertTrue(DndMath.STANDARD_CONDITIONS.contains("Blinded"));
        assertTrue(DndMath.STANDARD_CONDITIONS.contains("Exhaustion"));
        assertTrue(DndMath.STANDARD_CONDITIONS.contains("Poisoned"));
        assertTrue(DndMath.STANDARD_CONDITIONS.contains("Unconscious"));

        try {
            DndMath.STANDARD_CONDITIONS.add("Custom");
            fail("STANDARD_CONDITIONS must be unmodifiable");
        } catch (UnsupportedOperationException expected) {
            // Expected
        }
    }

    // -------------------------------------------------------------------------
    // Saving Throw & Skill Modifier Calculations
    // -------------------------------------------------------------------------

    @Test
    public void savingThrowModifiers_addProficiencyOnlyWhenProficient() {
        CharacterEntity cleric = createSampleCleric();
        // STR 14 (+2), DEX 12 (+1), CON 14 (+2), INT 8 (-1), WIS 18 (+4), CHA 13 (+1), prof = +3
        // Proficient saves: WIS, CHA
        assertEquals(2, calculateSavingThrowModifier(cleric, "STR"));
        assertEquals(1, calculateSavingThrowModifier(cleric, "DEX"));
        assertEquals(2, calculateSavingThrowModifier(cleric, "CON"));
        assertEquals(-1, calculateSavingThrowModifier(cleric, "INT"));
        assertEquals(7, calculateSavingThrowModifier(cleric, "WIS")); // +4 + 3
        assertEquals(4, calculateSavingThrowModifier(cleric, "CHA")); // +1 + 3

        assertEquals("+7", DndMath.formatModifier(calculateSavingThrowModifier(cleric, "WIS")));
        assertEquals("-1", DndMath.formatModifier(calculateSavingThrowModifier(cleric, "INT")));
    }

    @Test
    public void savingThrowModifiers_negativeAbilityWithProficiencyTurnsPositive() {
        CharacterEntity cleric = createSampleCleric();
        cleric.intelligence = 8; // mod -1
        cleric.proficientSaves = toggleCsvToken(cleric.proficientSaves, "INT");

        assertEquals(2, calculateSavingThrowModifier(cleric, "INT")); // -1 + 3 = +2
        assertEquals("+2", DndMath.formatModifier(calculateSavingThrowModifier(cleric, "INT")));
    }

    @Test
    public void skillModifiers_matchAbilityPlusOptionalProficiency() {
        CharacterEntity cleric = createSampleCleric();
        // Proficient skills: Insight (WIS), Medicine (WIS), Perception (WIS), Religion (INT)
        assertEquals(7, calculateSkillModifier(cleric, "Insight", "WIS"));     // +4 + 3
        assertEquals(7, calculateSkillModifier(cleric, "Medicine", "WIS"));    // +4 + 3
        assertEquals(7, calculateSkillModifier(cleric, "Perception", "WIS"));  // +4 + 3
        assertEquals(2, calculateSkillModifier(cleric, "Religion", "INT"));    // -1 + 3

        // Non-proficient skills
        assertEquals(2, calculateSkillModifier(cleric, "Athletics", "STR"));   // +2
        assertEquals(1, calculateSkillModifier(cleric, "Stealth", "DEX"));     // +1
        assertEquals(-1, calculateSkillModifier(cleric, "Arcana", "INT"));     // -1
        assertEquals(4, calculateSkillModifier(cleric, "Survival", "WIS"));    // +4
        assertEquals(1, calculateSkillModifier(cleric, "Persuasion", "CHA"));  // +1

        // Toggling Stealth proficiency adds proficiency bonus
        cleric.proficientSkills = toggleCsvToken(cleric.proficientSkills, "Stealth");
        assertEquals(4, calculateSkillModifier(cleric, "Stealth", "DEX"));     // +1 + 3
        assertFalse(DndMath.parseCsvSet(toggleCsvToken(cleric.proficientSkills, "Stealth")).contains("Stealth"));
    }

    @Test
    public void abilityKeysAndSkillsMetadata_areCompleteAndConsistent() {
        assertEquals(6, DndMath.ABILITY_KEYS.length);
        Set<String> validKeys = new HashSet<>(Arrays.asList(DndMath.ABILITY_KEYS));
        assertEquals(6, validKeys.size());

        assertEquals(18, DndMath.SKILLS.length);
        Set<String> uniqueSkills = new HashSet<>();
        for (String[] skill : DndMath.SKILLS) {
            assertEquals(2, skill.length);
            assertTrue("Skill name should be non-blank", ValidationUtils.isNotBlank(skill[0]));
            assertTrue("Skill ability key must be valid: " + skill[1], validKeys.contains(skill[1]));
            assertTrue("Duplicate skill found: " + skill[0], uniqueSkills.add(skill[0]));
        }
    }

    // -------------------------------------------------------------------------
    // Helpers mirroring CombatViewModel / CharacterSheetFragment formulas
    // -------------------------------------------------------------------------

    private static int computeLongRestHitDiceUsed(int hitDiceTotal, int hitDiceUsed) {
        int totalDice = Math.max(1, hitDiceTotal);
        int recoverDice = Math.max(1, totalDice / 2);
        return Math.max(0, hitDiceUsed - recoverDice);
    }

    private static int adjustHitDiceUsed(int hitDiceTotal, int hitDiceUsed, int delta) {
        int total = Math.max(1, hitDiceTotal);
        return Math.max(0, Math.min(total, hitDiceUsed + delta));
    }

    private static void applyLongRest(CharacterEntity c) {
        c.currentHp = Math.max(1, c.maxHp);
        c.tempHp = 0;
        c.hitDiceUsed = computeLongRestHitDiceUsed(c.hitDiceTotal, c.hitDiceUsed);
        c.spellSlotsUsed = "0,0,0,0,0,0,0,0,0";
    }

    private static String toggleCsvToken(String csv, String token) {
        Set<String> active = DndMath.parseCsvSet(csv);
        if (active.contains(token)) {
            active.remove(token);
        } else {
            active.add(token);
        }
        return DndMath.toCsvString(active);
    }

    private static int calculateSavingThrowModifier(CharacterEntity c, String abilityKey) {
        Set<String> profSaves = DndMath.parseCsvSet(c.proficientSaves);
        boolean proficient = profSaves.contains(abilityKey);
        return DndMath.abilityModifier(getAbilityScore(c, abilityKey)) + (proficient ? c.proficiencyBonus : 0);
    }

    private static int calculateSkillModifier(CharacterEntity c, String skillName, String abilityKey) {
        Set<String> profSkills = DndMath.parseCsvSet(c.proficientSkills);
        boolean proficient = profSkills.contains(skillName);
        return DndMath.abilityModifier(getAbilityScore(c, abilityKey)) + (proficient ? c.proficiencyBonus : 0);
    }

    private static int getAbilityScore(CharacterEntity c, String key) {
        switch (key) {
            case "STR":
                return c.strength;
            case "DEX":
                return c.dexterity;
            case "CON":
                return c.constitution;
            case "INT":
                return c.intelligence;
            case "WIS":
                return c.wisdom;
            case "CHA":
                return c.charisma;
            default:
                return 10;
        }
    }

    private static CharacterEntity createSampleCleric() {
        CharacterEntity hero = new CharacterEntity("Lyra Dawnbringer", "Half-Elf", "Cleric", "Acolyte", 5, 34, 38, 18);
        hero.proficiencyBonus = DndMath.proficiencyBonusForLevel(hero.level);
        hero.strength = 14;
        hero.dexterity = 12;
        hero.constitution = 14;
        hero.intelligence = 8;
        hero.wisdom = 18;
        hero.charisma = 13;
        hero.proficientSaves = "WIS,CHA";
        hero.proficientSkills = "Insight,Medicine,Perception,Religion";
        return hero;
    }
}
