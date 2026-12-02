package com.example.dungeonlog;

import com.example.dungeonlog.data.entity.ItemEntity;
import com.example.dungeonlog.data.entity.JournalEntryEntity;
import com.example.dungeonlog.data.entity.SpellEntity;
import com.example.dungeonlog.utils.DndMath;
import com.example.dungeonlog.utils.ValidationUtils;
import com.example.dungeonlog.viewmodel.InventoryViewModel;
import com.example.dungeonlog.viewmodel.JournalViewModel;
import com.example.dungeonlog.viewmodel.SpellbookViewModel;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Defensive edge-case tests verifying invalid, malformed, negative, empty,
 * whitespace, NaN/Infinity, and overflow inputs never throw unhandled exceptions.
 */
public class EdgeCaseValidationTest {

    // -------------------------------------------------------------------------
    // Whitespace & Empty Inputs
    // -------------------------------------------------------------------------

    @Test
    public void textValidation_handlesNullEmptyAndMixedWhitespace() {
        assertFalse(ValidationUtils.isNotBlank(null));
        assertFalse(ValidationUtils.isNotBlank(""));
        assertFalse(ValidationUtils.isNotBlank(" "));
        assertFalse(ValidationUtils.isNotBlank("\t\n\r   "));
        assertTrue(ValidationUtils.isNotBlank("  x  "));

        assertEquals("", ValidationUtils.safeTrim(null));
        assertEquals("", ValidationUtils.safeTrim(""));
        assertEquals("", ValidationUtils.safeTrim("   \t\r\n  "));
        assertEquals("Lyra Dawnbringer", ValidationUtils.safeTrim("  Lyra Dawnbringer \n\t "));
    }

    @Test
    public void numericParsing_handlesNullEmptyWhitespaceAndLeadingSpaces() {
        assertNull(ValidationUtils.parseIntOrNull(null));
        assertNull(ValidationUtils.parseIntOrNull(""));
        assertNull(ValidationUtils.parseIntOrNull("   \t\n "));
        assertEquals(Integer.valueOf(42), ValidationUtils.parseIntOrNull("  42  "));
        assertEquals(Integer.valueOf(12), ValidationUtils.parseIntOrNull(" +12 "));
        assertEquals(Integer.valueOf(-7), ValidationUtils.parseIntOrNull(" -7 "));

        assertNull(ValidationUtils.parseDoubleOrNull(null));
        assertNull(ValidationUtils.parseDoubleOrNull(""));
        assertNull(ValidationUtils.parseDoubleOrNull("   \t\n "));
        assertEquals(Double.valueOf(3.14), ValidationUtils.parseDoubleOrNull("  3.14  "));
        assertEquals(Double.valueOf(-0.5), ValidationUtils.parseDoubleOrNull(" -0.5 "));
    }

    // -------------------------------------------------------------------------
    // Overflow, Huge Strings & Malformed Numbers
    // -------------------------------------------------------------------------

    @Test
    public void parseInt_rejectsOverflowDecimalsAndNonNumericStringsWithoutThrowing() {
        assertEquals(Integer.valueOf(Integer.MAX_VALUE), ValidationUtils.parseIntOrNull("2147483647"));
        assertEquals(Integer.valueOf(Integer.MIN_VALUE), ValidationUtils.parseIntOrNull("-2147483648"));

        assertNull(ValidationUtils.parseIntOrNull("2147483648"));
        assertNull(ValidationUtils.parseIntOrNull("-2147483649"));
        assertNull(ValidationUtils.parseIntOrNull("999999999999999999999999999999"));
        assertNull(ValidationUtils.parseIntOrNull("-999999999999999999999999999999"));
        assertNull(ValidationUtils.parseIntOrNull("12.34"));
        assertNull(ValidationUtils.parseIntOrNull("12abc"));
        assertNull(ValidationUtils.parseIntOrNull("--5"));
        assertNull(ValidationUtils.parseIntOrNull("1,000"));

        assertEquals(10, ValidationUtils.parseIntOrDefault("99999999999999999999", 10));
        assertEquals(-1, ValidationUtils.parseIntOrDefault(null, -1));
    }

    @Test
    public void parseDouble_rejectsNaNInfinityOverflowAndMalformedInput() {
        assertNull(ValidationUtils.parseDoubleOrNull("NaN"));
        assertNull(ValidationUtils.parseDoubleOrNull("-NaN"));
        assertNull(ValidationUtils.parseDoubleOrNull("+NaN"));
        assertNull(ValidationUtils.parseDoubleOrNull("Infinity"));
        assertNull(ValidationUtils.parseDoubleOrNull("+Infinity"));
        assertNull(ValidationUtils.parseDoubleOrNull("-Infinity"));
        assertNull(ValidationUtils.parseDoubleOrNull("1e309"));
        assertNull(ValidationUtils.parseDoubleOrNull("-1e309"));
        assertNull(ValidationUtils.parseDoubleOrNull("12.3.4"));
        assertNull(ValidationUtils.parseDoubleOrNull("."));
        assertNull(ValidationUtils.parseDoubleOrNull("--5.0"));
        assertNull(ValidationUtils.parseDoubleOrNull("abc"));

        assertEquals(2.5, ValidationUtils.parseDoubleOrDefault("NaN", 2.5), 0.0001);
        assertEquals(2.5, ValidationUtils.parseDoubleOrDefault("Infinity", 2.5), 0.0001);
        assertEquals(2.5, ValidationUtils.parseDoubleOrDefault("-Infinity", 2.5), 0.0001);
        assertEquals(2.5, ValidationUtils.parseDoubleOrDefault("1e500", 2.5), 0.0001);
        assertEquals(0.0, ValidationUtils.parseDoubleOrDefault("   ", 0.0), 0.0001);
    }

    // -------------------------------------------------------------------------
    // Boundary Clamping & Range Checks
    // -------------------------------------------------------------------------

    @Test
    public void clampAndRange_handleExactEndpointsAndExtremeValues() {
        assertEquals(1, ValidationUtils.clamp(Integer.MIN_VALUE, 1, 20));
        assertEquals(1, ValidationUtils.clamp(0, 1, 20));
        assertEquals(1, ValidationUtils.clamp(1, 1, 20));
        assertEquals(20, ValidationUtils.clamp(20, 1, 20));
        assertEquals(20, ValidationUtils.clamp(21, 1, 20));
        assertEquals(20, ValidationUtils.clamp(Integer.MAX_VALUE, 1, 20));

        assertEquals(0.0, ValidationUtils.clamp(-100.5, 0.0, 999.9), 0.0001);
        assertEquals(0.0, ValidationUtils.clamp(0.0, 0.0, 999.9), 0.0001);
        assertEquals(42.5, ValidationUtils.clamp(42.5, 0.0, 999.9), 0.0001);
        assertEquals(999.9, ValidationUtils.clamp(1000.0, 0.0, 999.9), 0.0001);
        assertEquals(-5.0, ValidationUtils.clamp(-20.0, -5.0, -1.0), 0.0001);

        assertFalse(ValidationUtils.isInRange(0, 1, 30));
        assertTrue(ValidationUtils.isInRange(1, 1, 30));
        assertTrue(ValidationUtils.isInRange(30, 1, 30));
        assertFalse(ValidationUtils.isInRange(31, 1, 30));
        assertTrue(ValidationUtils.isInRange(5, 5, 5));
        assertFalse(ValidationUtils.isInRange(4, 5, 5));
    }

    // -------------------------------------------------------------------------
    // Malformed CSV Strings
    // -------------------------------------------------------------------------

    @Test
    public void parseIntArrayCsv_handlesNullEmptyShortLongOverflowAndNegativeTokens() {
        assertArrayEquals(new int[]{0, 0, 0, 0, 0, 0, 0, 0, 0}, DndMath.parseIntArrayCsv(null, 9));
        assertArrayEquals(new int[]{0, 0, 0, 0, 0, 0, 0, 0, 0}, DndMath.parseIntArrayCsv("", 9));
        assertArrayEquals(new int[]{0, 0, 0, 0, 0, 0, 0, 0, 0}, DndMath.parseIntArrayCsv("   ", 9));
        assertArrayEquals(new int[]{0, 0, 0, 0, 0}, DndMath.parseIntArrayCsv(",,,,", 5));
        assertArrayEquals(new int[]{4, 3, 0, 0, 0}, DndMath.parseIntArrayCsv("4,3", 5));
        assertArrayEquals(new int[]{1, 2, 3}, DndMath.parseIntArrayCsv("1,2,3,4,5,6", 3));
        assertArrayEquals(new int[0], DndMath.parseIntArrayCsv("1,2,3", 0));

        int[] messy = DndMath.parseIntArrayCsv("abc, 3.5, -4, 99999999999999999999, 7, -2147483649, NaN", 7);
        assertArrayEquals(new int[]{0, 0, 0, 0, 7, 0, 0}, messy);
    }

    @Test
    public void toIntArrayCsv_clampsNegativesAndHandlesEmptyArray() {
        assertEquals("", DndMath.toIntArrayCsv(new int[0]));
        assertEquals("0,0,0,5", DndMath.toIntArrayCsv(new int[]{Integer.MIN_VALUE, -5, 0, 5}));
    }

    @Test
    public void csvSetHelpers_handleNullBlankDuplicateAndWhitespaceEntries() {
        assertTrue(DndMath.parseCsvSet(null).isEmpty());
        assertTrue(DndMath.parseCsvSet("").isEmpty());
        assertTrue(DndMath.parseCsvSet(" , , \t , \n ").isEmpty());

        Set<String> parsed = DndMath.parseCsvSet(" , Alpha , Beta , Alpha , , Gamma , ");
        assertEquals(new LinkedHashSet<>(Arrays.asList("Alpha", "Beta", "Gamma")), parsed);

        Set<String> dirty = new LinkedHashSet<>(Arrays.asList(null, "", "   ", "  Blinded  ", "Prone"));
        assertEquals("Blinded,Prone", DndMath.toCsvString(dirty));
        assertEquals("", DndMath.toCsvString(Collections.emptySet()));
    }

    // -------------------------------------------------------------------------
    // DndMath Boundary & Negative Edge Cases
    // -------------------------------------------------------------------------

    @Test
    public void abilityModifierAndProficiencyBonus_handleExtremeAndNegativeInputs() {
        assertEquals(-5, DndMath.abilityModifier(0));
        assertEquals(-8, DndMath.abilityModifier(-5));
        assertEquals(10, DndMath.abilityModifier(30));

        assertEquals(2, DndMath.proficiencyBonusForLevel(Integer.MIN_VALUE));
        assertEquals(2, DndMath.proficiencyBonusForLevel(-5));
        assertEquals(2, DndMath.proficiencyBonusForLevel(0));
        assertEquals(6, DndMath.proficiencyBonusForLevel(21));
        assertEquals(6, DndMath.proficiencyBonusForLevel(Integer.MAX_VALUE));
    }

    @Test
    public void rollDice_clampsInvalidZeroNegativeAndExcessiveCountsAndSides() {
        Random fixedRng = new Random(99L);

        DndMath.DiceResult lowBounds = DndMath.rollDice(-5, -10, -2, fixedRng);
        assertEquals(1, lowBounds.rolls.size());
        assertEquals("1d2 - 2", lowBounds.expression);
        assertTrue(lowBounds.rolls.get(0) >= 1 && lowBounds.rolls.get(0) <= 2);
        assertFalse(lowBounds.isNatural20);
        assertFalse(lowBounds.isNatural1);

        DndMath.DiceResult zeroBounds = DndMath.rollDice(0, 0, 0, fixedRng);
        assertEquals(1, zeroBounds.rolls.size());
        assertEquals("1d2", zeroBounds.expression);

        DndMath.DiceResult highCount = DndMath.rollDice(500, 6, 4, fixedRng);
        assertEquals(20, highCount.rolls.size());
        assertEquals("20d6 + 4", highCount.expression);
    }

    @Test
    public void formatWeight_formatsWholeNearWholeAndFractionalWeights() {
        assertEquals("0 lb", DndMath.formatWeight(0.0));
        assertEquals("10 lb", DndMath.formatWeight(10.0));
        assertEquals("10 lb", DndMath.formatWeight(10.004));
        assertEquals("2.5 lb", DndMath.formatWeight(2.5));
        assertEquals("0.3 lb", DndMath.formatWeight(0.25));
        assertEquals("1.2 lb", DndMath.formatWeight(1.24));
    }

    // -------------------------------------------------------------------------
    // ViewModel Filter & Calculation Null/Empty/Negative Edge Cases
    // -------------------------------------------------------------------------

    @Test
    public void inventoryHelpers_handleNullEmptyAndNegativeWeightOrQuantity() {
        assertTrue(InventoryViewModel.filterItems(null, false).isEmpty());
        assertTrue(InventoryViewModel.filterItems(null, true).isEmpty());
        assertTrue(InventoryViewModel.filterItems(Collections.emptyList(), true).isEmpty());

        assertEquals(0.0, InventoryViewModel.calculateTotalWeight(null), 0.0001);
        assertEquals(0.0, InventoryViewModel.calculateTotalWeight(Collections.emptyList()), 0.0001);

        List<ItemEntity> invalidItems = Arrays.asList(
                new ItemEntity(1, "Cursed Feather", -3, 5.0, false, ""),
                new ItemEntity(1, "Anti-Gravity Stone", 4, -2.5, true, ""),
                new ItemEntity(1, "Normal Torch", 2, 1.0, false, "")
        );
        assertEquals(2.0, InventoryViewModel.calculateTotalWeight(invalidItems), 0.0001);
    }

    @Test
    public void spellbookAndJournalFilters_handleNullEmptyAndWhitespaceQueries() {
        assertTrue(SpellbookViewModel.filterSpells(null, null, SpellbookViewModel.FILTER_ALL).isEmpty());
        assertTrue(SpellbookViewModel.filterSpells(Collections.emptyList(), "fire", SpellbookViewModel.FILTER_ALL).isEmpty());

        List<SpellEntity> spells = Collections.singletonList(
                new SpellEntity(1, "Arcane Spark", 0, "Evocation", "1 Action", "60 ft", "Instant", "V, S", "Bolt of force", true)
        );
        assertEquals(1, SpellbookViewModel.filterSpells(spells, null, SpellbookViewModel.FILTER_ALL).size());
        assertEquals(1, SpellbookViewModel.filterSpells(spells, "   \t ", SpellbookViewModel.FILTER_ALL).size());
        assertTrue(SpellbookViewModel.filterSpells(spells, "nonexistent", SpellbookViewModel.FILTER_ALL).isEmpty());
        assertTrue(SpellbookViewModel.filterSpells(spells, "", 9).isEmpty());

        assertTrue(JournalViewModel.filterList(null, null, null).isEmpty());
        assertTrue(JournalViewModel.filterList(Collections.emptyList(), "dragon", JournalViewModel.FILTER_ALL).isEmpty());

        List<JournalEntryEntity> entries = Collections.singletonList(
                new JournalEntryEntity(null, "Harbor Clues", "Found a brass key", JournalEntryEntity.CATEGORY_NOTE, "mystery")
        );
        assertEquals(1, JournalViewModel.filterList(entries, null, null).size());
        assertEquals(1, JournalViewModel.filterList(entries, "   ", JournalViewModel.FILTER_ALL).size());
        assertTrue(JournalViewModel.filterList(entries, "missing", JournalViewModel.FILTER_ALL).isEmpty());
    }
}
