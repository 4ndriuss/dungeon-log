package com.example.dungeonlog.data.combat;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Immutable D&D 5e Death Saving Throws state (0..3 successes, 0..3 failures).
 */
public final class DeathSaveState {

    public static final int MAX_MARKS = 3;

    public enum RollOutcome {
        NATURAL_20_REGAIN_HP,
        SUCCESS,
        STABILIZED,
        FAILURE,
        NATURAL_1_DOUBLE_FAILURE,
        DEAD
    }

    public static final class RollResult {
        public final int d20Roll;
        @NonNull public final RollOutcome outcome;
        @NonNull public final DeathSaveState nextState;
        public final int hpRegained;

        public RollResult(
                int d20Roll,
                @NonNull RollOutcome outcome,
                @NonNull DeathSaveState nextState,
                int hpRegained
        ) {
            this.d20Roll = d20Roll;
            this.outcome = outcome;
            this.nextState = nextState;
            this.hpRegained = hpRegained;
        }
    }

    public final int successes;
    public final int failures;

    public DeathSaveState(int successes, int failures) {
        this.successes = clamp(successes);
        this.failures = clamp(failures);
    }

    @NonNull
    public static DeathSaveState empty() {
        return new DeathSaveState(0, 0);
    }

    public boolean isStabilized() {
        return successes >= MAX_MARKS && failures < MAX_MARKS;
    }

    public boolean isDead() {
        return failures >= MAX_MARKS;
    }

    public boolean hasAnyMarks() {
        return successes > 0 || failures > 0;
    }

    /**
     * Toggles a 1-based pip index (1, 2, or 3): tapping the current highest filled pip clears it,
     * otherwise sets the count to that pip index.
     */
    @NonNull
    public DeathSaveState toggleSuccessPip(int pipIndex) {
        int clampedPip = Math.max(1, Math.min(MAX_MARKS, pipIndex));
        int next = successes == clampedPip ? clampedPip - 1 : clampedPip;
        return new DeathSaveState(next, failures);
    }

    @NonNull
    public DeathSaveState toggleFailurePip(int pipIndex) {
        int clampedPip = Math.max(1, Math.min(MAX_MARKS, pipIndex));
        int next = failures == clampedPip ? clampedPip - 1 : clampedPip;
        return new DeathSaveState(successes, next);
    }

    /**
     * Applies a d20 death saving throw according to D&D 5e rules:
     * - 20: regain 1 HP and reset death saves
     * - 10..19: +1 success (3 = stabilized)
     * - 2..9: +1 failure (3 = dead)
     * - 1: +2 failures (3 = dead)
     */
    @NonNull
    public RollResult applyRoll(int d20Roll) {
        int roll = Math.max(1, Math.min(20, d20Roll));
        if (roll == 20) {
            return new RollResult(roll, RollOutcome.NATURAL_20_REGAIN_HP, empty(), 1);
        }
        if (roll == 1) {
            DeathSaveState next = new DeathSaveState(successes, failures + 2);
            RollOutcome outcome = next.isDead() ? RollOutcome.DEAD : RollOutcome.NATURAL_1_DOUBLE_FAILURE;
            return new RollResult(roll, outcome, next, 0);
        }
        if (roll >= 10) {
            DeathSaveState next = new DeathSaveState(successes + 1, failures);
            RollOutcome outcome = next.isStabilized() ? RollOutcome.STABILIZED : RollOutcome.SUCCESS;
            return new RollResult(roll, outcome, next, 0);
        }
        DeathSaveState next = new DeathSaveState(successes, failures + 1);
        RollOutcome outcome = next.isDead() ? RollOutcome.DEAD : RollOutcome.FAILURE;
        return new RollResult(roll, outcome, next, 0);
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(MAX_MARKS, value));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DeathSaveState)) return false;
        DeathSaveState that = (DeathSaveState) o;
        return successes == that.successes && failures == that.failures;
    }

    @Override
    public int hashCode() {
        return Objects.hash(successes, failures);
    }
}
