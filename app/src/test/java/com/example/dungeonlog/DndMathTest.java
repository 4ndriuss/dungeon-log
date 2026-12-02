package com.example.dungeonlog;

import com.example.dungeonlog.utils.DndMath;

import org.junit.Test;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class DndMathTest {

    @Test
    public void abilityModifier_handlesPositiveZeroAndNegativeOddScores() {
        assertEquals(-5, DndMath.abilityModifier(1));
        assertEquals(-1, DndMath.abilityModifier(9));
        assertEquals(-1, DndMath.abilityModifier(8));
        assertEquals(0, DndMath.abilityModifier(10));
        assertEquals(0, DndMath.abilityModifier(11));
        assertEquals(2, DndMath.abilityModifier(14));
        assertEquals(2, DndMath.abilityModifier(15));
        assertEquals(5, DndMath.abilityModifier(20));
    }

    @Test
    public void formatModifier_includesPlusForZeroAndPositive() {
        assertEquals("+0", DndMath.formatModifier(0));
        assertEquals("+4", DndMath.formatModifier(4));
        assertEquals("-2", DndMath.formatModifier(-2));
    }

    @Test
    public void proficiencyBonusForLevel_matchesStandardTiers() {
        assertEquals(2, DndMath.proficiencyBonusForLevel(1));
        assertEquals(2, DndMath.proficiencyBonusForLevel(4));
        assertEquals(3, DndMath.proficiencyBonusForLevel(5));
        assertEquals(4, DndMath.proficiencyBonusForLevel(9));
        assertEquals(5, DndMath.proficiencyBonusForLevel(13));
        assertEquals(6, DndMath.proficiencyBonusForLevel(17));
        assertEquals(6, DndMath.proficiencyBonusForLevel(20));
    }

    @Test
    public void applyDamage_absorbsTempHpFirstAndClampsAtZero() {
        assertArrayEquals(new int[]{20, 2}, DndMath.applyDamage(20, 5, 3));
        assertArrayEquals(new int[]{17, 0}, DndMath.applyDamage(20, 5, 8));
        assertArrayEquals(new int[]{0, 0}, DndMath.applyDamage(10, 2, 50));
    }

    @Test
    public void applyHealing_clampsAtMaxHp() {
        assertEquals(25, DndMath.applyHealing(20, 30, 5));
        assertEquals(30, DndMath.applyHealing(28, 30, 10));
    }

    @Test
    public void csvHelpers_roundTripIntsAndStrings() {
        int[] parsed = DndMath.parseIntArrayCsv("4, 3, 2, invalid, 1", 6);
        assertArrayEquals(new int[]{4, 3, 2, 0, 1, 0}, parsed);
        assertEquals("4,3,2,0,1,0", DndMath.toIntArrayCsv(parsed));

        Set<String> set = DndMath.parseCsvSet("Poisoned, Prone, , Poisoned");
        assertEquals(new LinkedHashSet<>(Arrays.asList("Poisoned", "Prone")), set);
        assertEquals("Poisoned,Prone", DndMath.toCsvString(set));
    }

    @Test
    public void rollDice_producesInBoundsResultsAndFormattedExpression() {
        DndMath.DiceResult result = DndMath.rollDice(2, 6, 3, new Random(42L));
        assertEquals("2d6 + 3", result.expression);
        assertEquals(2, result.rolls.size());
        int sum = 0;
        for (int die : result.rolls) {
            assertTrue(die >= 1 && die <= 6);
            sum += die;
        }
        assertEquals(sum + 3, result.total);
        assertFalse(result.isNatural20);
        assertFalse(result.isNatural1);
    }
}
