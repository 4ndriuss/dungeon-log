package com.example.dungeonlog;

import com.example.dungeonlog.utils.DndMath;

import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class DiceRollerLogicTest {

    @Test
    public void supportedDiceTypes_rollWithinTheirRanges() {
        for (int sides : DndMath.SUPPORTED_DICE) {
            DndMath.DiceResult result = DndMath.rollDice(1, sides, 0, new Random(1234L));
            assertEquals(1, result.rolls.size());
            assertTrue(result.rolls.get(0) >= 1);
            assertTrue(result.rolls.get(0) <= sides);
            assertEquals("1d" + sides, result.expression);
        }
    }

    @Test
    public void multiDicePositiveModifier_addsModifierToDiceSum() {
        DndMath.DiceResult result = DndMath.rollDice(5, 6, 7, new Random(42L));
        int sum = 0;
        for (int roll : result.rolls) {
            sum += roll;
        }
        assertEquals("5d6 + 7", result.expression);
        assertEquals(sum + 7, result.total);
    }

    @Test
    public void multiDiceNegativeModifier_subtractsModifierFromDiceSum() {
        DndMath.DiceResult result = DndMath.rollDice(4, 8, -5, new Random(42L));
        int sum = 0;
        for (int roll : result.rolls) {
            sum += roll;
        }
        assertEquals("4d8 - 5", result.expression);
        assertEquals(sum - 5, result.total);
    }

    @Test
    public void naturalTwentyIsDetectedOnlyForSingleD20() {
        DndMath.DiceResult natural = DndMath.rollDice(1, 20, 5, new Random(20L));
        Random twenty = new Random() {
            @Override
            public int nextInt(int bound) {
                return bound - 1;
            }
        };
        DndMath.DiceResult forced = DndMath.rollDice(1, 20, 5, twenty);
        assertTrue(forced.isNatural20);
        assertFalse(forced.isNatural1);

        DndMath.DiceResult twoDice = DndMath.rollDice(2, 20, 0, twenty);
        assertFalse(twoDice.isNatural20);
    }

    @Test
    public void naturalOneIsDetectedForSingleD20() {
        Random one = new Random() {
            @Override
            public int nextInt(int bound) {
                return 0;
            }
        };
        DndMath.DiceResult result = DndMath.rollDice(1, 20, -3, one);
        assertTrue(result.isNatural1);
        assertFalse(result.isNatural20);
    }
}
