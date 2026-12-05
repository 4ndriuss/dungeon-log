package com.example.dungeonlog;

import com.example.dungeonlog.data.combat.DeathSaveState;
import com.example.dungeonlog.data.combat.ShortRestResult;
import com.example.dungeonlog.utils.DndMath;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/**
 * Unit tests verifying D&D 5e Death Saving Throws, Short Rest Hit Dice healing,
 * and class-based Hit Die size selection.
 */
public class ShortRestAndDeathSaveTest {

    /**
     * Deterministic Random returning predefined 1-based die rolls via nextInt(bound).
     */
    private static final class FixedDieRandom extends Random {
        private final int[] rolls;
        private int index = 0;

        FixedDieRandom(int... rolls) {
            this.rolls = rolls;
        }

        @Override
        public int nextInt(int bound) {
            int roll = rolls[index % rolls.length];
            index++;
            return Math.max(0, Math.min(bound - 1, roll - 1));
        }
    }

    // -------------------------------------------------------------------------
    // DndMath.hitDieSidesForClass
    // -------------------------------------------------------------------------

    @Test
    public void hitDieSidesForClass_mapsStandardDnd5eClassesCorrectly() {
        assertEquals(12, DndMath.hitDieSidesForClass("Barbarian"));
        assertEquals(12, DndMath.hitDieSidesForClass("Path of the Berserker Barbarian"));

        assertEquals(10, DndMath.hitDieSidesForClass("Fighter"));
        assertEquals(10, DndMath.hitDieSidesForClass("Paladin"));
        assertEquals(10, DndMath.hitDieSidesForClass("Ranger"));

        assertEquals(6, DndMath.hitDieSidesForClass("Wizard"));
        assertEquals(6, DndMath.hitDieSidesForClass("Sorcerer"));

        assertEquals(8, DndMath.hitDieSidesForClass("Cleric"));
        assertEquals(8, DndMath.hitDieSidesForClass("Rogue"));
        assertEquals(8, DndMath.hitDieSidesForClass("Bard"));
        assertEquals(8, DndMath.hitDieSidesForClass("Warlock"));
        assertEquals(8, DndMath.hitDieSidesForClass("Druid"));
        assertEquals(8, DndMath.hitDieSidesForClass("Monk"));
        assertEquals(8, DndMath.hitDieSidesForClass(""));
        assertEquals(8, DndMath.hitDieSidesForClass(null));
    }

    // -------------------------------------------------------------------------
    // DeathSaveState
    // -------------------------------------------------------------------------

    @Test
    public void deathSaveState_emptyAndClamping() {
        DeathSaveState empty = DeathSaveState.empty();
        assertEquals(0, empty.successes);
        assertEquals(0, empty.failures);
        assertFalse(empty.hasAnyMarks());
        assertFalse(empty.isStabilized());
        assertFalse(empty.isDead());

        DeathSaveState clamped = new DeathSaveState(-4, 9);
        assertEquals(0, clamped.successes);
        assertEquals(3, clamped.failures);
        assertTrue(clamped.hasAnyMarks());
        assertTrue(clamped.isDead());
        assertFalse(clamped.isStabilized());
    }

    @Test
    public void deathSaveState_deadTakesPrecedenceOverStabilized() {
        DeathSaveState bothMax = new DeathSaveState(3, 3);
        assertTrue(bothMax.isDead());
        assertFalse(bothMax.isStabilized());
    }

    @Test
    public void deathSaveState_toggleSuccessAndFailurePips() {
        DeathSaveState s = DeathSaveState.empty();

        s = s.toggleSuccessPip(2);
        assertEquals(2, s.successes);
        assertEquals(0, s.failures);

        // Tapping current highest filled pip decrements by 1
        s = s.toggleSuccessPip(2);
        assertEquals(1, s.successes);

        // Tapping pip 1 clears back to 0
        s = s.toggleSuccessPip(1);
        assertEquals(0, s.successes);

        // Tapping pip 3 fills all 3 and stabilizes
        s = s.toggleSuccessPip(3);
        assertEquals(3, s.successes);
        assertTrue(s.isStabilized());

        // Failure pips preserve successes and clamp out-of-range inputs
        s = s.toggleFailurePip(1);
        assertEquals(3, s.successes);
        assertEquals(1, s.failures);

        s = s.toggleFailurePip(99);
        assertEquals(3, s.failures);
        assertTrue(s.isDead());

        s = s.toggleFailurePip(3);
        assertEquals(2, s.failures);
    }

    @Test
    public void deathSaveState_applyRollNatural20RegainsOneHpAndResetsSaves() {
        DeathSaveState prior = new DeathSaveState(1, 2);
        DeathSaveState.RollResult result = prior.applyRoll(20);

        assertEquals(20, result.d20Roll);
        assertEquals(DeathSaveState.RollOutcome.NATURAL_20_REGAIN_HP, result.outcome);
        assertEquals(1, result.hpRegained);
        assertEquals(DeathSaveState.empty(), result.nextState);
        assertFalse(result.nextState.hasAnyMarks());
    }

    @Test
    public void deathSaveState_applyRollNatural1AddsTwoFailures() {
        DeathSaveState.RollResult fromZero = DeathSaveState.empty().applyRoll(1);
        assertEquals(1, fromZero.d20Roll);
        assertEquals(DeathSaveState.RollOutcome.NATURAL_1_DOUBLE_FAILURE, fromZero.outcome);
        assertEquals(0, fromZero.hpRegained);
        assertEquals(0, fromZero.nextState.successes);
        assertEquals(2, fromZero.nextState.failures);

        DeathSaveState.RollResult lethal = new DeathSaveState(2, 1).applyRoll(1);
        assertEquals(DeathSaveState.RollOutcome.DEAD, lethal.outcome);
        assertEquals(3, lethal.nextState.failures);
        assertTrue(lethal.nextState.isDead());
    }

    @Test
    public void deathSaveState_applyRollSuccessAndStabilizedThresholds() {
        DeathSaveState.RollResult roll10 = DeathSaveState.empty().applyRoll(10);
        assertEquals(DeathSaveState.RollOutcome.SUCCESS, roll10.outcome);
        assertEquals(1, roll10.nextState.successes);
        assertEquals(0, roll10.nextState.failures);

        DeathSaveState.RollResult roll19 = roll10.nextState.applyRoll(19);
        assertEquals(DeathSaveState.RollOutcome.SUCCESS, roll19.outcome);
        assertEquals(2, roll19.nextState.successes);

        DeathSaveState.RollResult roll15 = roll19.nextState.applyRoll(15);
        assertEquals(DeathSaveState.RollOutcome.STABILIZED, roll15.outcome);
        assertEquals(3, roll15.nextState.successes);
        assertTrue(roll15.nextState.isStabilized());
    }

    @Test
    public void deathSaveState_applyRollFailureAndDeadThresholds() {
        DeathSaveState.RollResult roll9 = DeathSaveState.empty().applyRoll(9);
        assertEquals(DeathSaveState.RollOutcome.FAILURE, roll9.outcome);
        assertEquals(1, roll9.nextState.failures);

        DeathSaveState.RollResult roll2 = roll9.nextState.applyRoll(2);
        assertEquals(DeathSaveState.RollOutcome.FAILURE, roll2.outcome);
        assertEquals(2, roll2.nextState.failures);

        DeathSaveState.RollResult roll5 = roll2.nextState.applyRoll(5);
        assertEquals(DeathSaveState.RollOutcome.DEAD, roll5.outcome);
        assertEquals(3, roll5.nextState.failures);
        assertTrue(roll5.nextState.isDead());
    }

    @Test
    public void deathSaveState_applyRollClampsOutOfRangeInputsAndChecksEquality() {
        DeathSaveState.RollResult clampedLow = DeathSaveState.empty().applyRoll(-5);
        assertEquals(1, clampedLow.d20Roll);
        assertEquals(2, clampedLow.nextState.failures);

        DeathSaveState.RollResult clampedHigh = new DeathSaveState(0, 2).applyRoll(42);
        assertEquals(20, clampedHigh.d20Roll);
        assertEquals(DeathSaveState.RollOutcome.NATURAL_20_REGAIN_HP, clampedHigh.outcome);

        DeathSaveState a = new DeathSaveState(1, 2);
        DeathSaveState b = new DeathSaveState(1, 2);
        DeathSaveState c = new DeathSaveState(2, 1);
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
    }

    // -------------------------------------------------------------------------
    // ShortRestResult
    // -------------------------------------------------------------------------

    @Test
    public void shortRest_spendingZeroDiceLeavesHpAndHitDiceUnchanged() {
        ShortRestResult res = ShortRestResult.compute(
                14, 38, 5, 2, 0, 8, 2, new FixedDieRandom(6)
        );
        assertEquals(0, res.diceSpent);
        assertEquals(8, res.dieSides);
        assertEquals(0, res.totalHealed);
        assertEquals(14, res.newCurrentHp);
        assertEquals(2, res.newHitDiceUsed);
        assertEquals(Collections.emptyList(), res.rawRolls);
        assertEquals("", res.breakdown);
    }

    @Test
    public void shortRest_multipleDiceWithPositiveConModifierSumsAndFormatsBreakdown() {
        // 2d8 + (2 * +3 CON): raw rolls [4, 7] => (4+3) + (7+3) = 17 HP healed
        ShortRestResult res = ShortRestResult.compute(
                10, 45, 5, 1, 2, 8, 3, new FixedDieRandom(4, 7)
        );
        assertEquals(2, res.diceSpent);
        assertEquals(8, res.dieSides);
        assertEquals(Arrays.asList(4, 7), res.rawRolls);
        assertEquals(17, res.totalHealed);
        assertEquals(27, res.newCurrentHp);
        assertEquals(3, res.newHitDiceUsed);
        assertEquals("[4, 7] + 6", res.breakdown);
    }

    @Test
    public void shortRest_zeroConModifierOmitsModifierSuffixInBreakdown() {
        ShortRestResult res = ShortRestResult.compute(
                12, 30, 4, 0, 2, 10, 0, new FixedDieRandom(3, 9)
        );
        assertEquals(12, res.totalHealed);
        assertEquals(24, res.newCurrentHp);
        assertEquals(2, res.newHitDiceUsed);
        assertEquals("[3, 9]", res.breakdown);
    }

    @Test
    public void shortRest_negativeConModifierEnforcesMinimumOneHpPerDie() {
        // CON -3, raw rolls [1, 2, 5]:
        // die 1: max(1, 1 - 3) = 1
        // die 2: max(1, 2 - 3) = 1
        // die 3: max(1, 5 - 3) = 2
        // total healed = 4 HP
        ShortRestResult res = ShortRestResult.compute(
                5, 30, 4, 0, 3, 6, -3, new FixedDieRandom(1, 2, 5)
        );
        assertEquals(3, res.diceSpent);
        assertEquals(4, res.totalHealed);
        assertEquals(9, res.newCurrentHp);
        assertEquals(3, res.newHitDiceUsed);
        assertEquals("[1, 2, 5] - 9", res.breakdown);
    }

    @Test
    public void shortRest_clampsHealedHpAtMaxHpAndReportsActualHealed() {
        ShortRestResult res = ShortRestResult.compute(
                35, 38, 5, 1, 2, 12, 2, new FixedDieRandom(10, 12)
        );
        assertEquals(2, res.diceSpent);
        assertEquals(38, res.newCurrentHp);
        assertEquals(3, res.totalHealed);
        assertEquals(3, res.newHitDiceUsed);
    }

    @Test
    public void shortRest_clampsRequestedDiceToRemainingAvailableHitDice() {
        // 5 total, 4 used => only 1 remaining even if 4 requested
        ShortRestResult res = ShortRestResult.compute(
                0, 40, 5, 4, 4, 10, 1, new FixedDieRandom(8, 9, 10)
        );
        assertEquals(1, res.diceSpent);
        assertEquals(Collections.singletonList(8), res.rawRolls);
        assertEquals(9, res.totalHealed);
        assertEquals(9, res.newCurrentHp);
        assertEquals(5, res.newHitDiceUsed);
        assertEquals("[8] + 1", res.breakdown);
    }

    @Test
    public void shortRest_sanitizesUnsupportedDieSidesToD8() {
        assertEquals(6, ShortRestResult.sanitizeDieSides(6));
        assertEquals(8, ShortRestResult.sanitizeDieSides(8));
        assertEquals(10, ShortRestResult.sanitizeDieSides(10));
        assertEquals(12, ShortRestResult.sanitizeDieSides(12));
        assertEquals(8, ShortRestResult.sanitizeDieSides(4));
        assertEquals(8, ShortRestResult.sanitizeDieSides(20));
        assertEquals(8, ShortRestResult.sanitizeDieSides(-1));
    }
}
