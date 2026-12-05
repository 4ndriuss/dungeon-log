package com.example.dungeonlog.data.combat;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Pure D&D 5e Short Rest Hit Dice calculation:
 * Each spent Hit Die rolls 1d{sides} + CON modifier, healing a minimum of 1 HP per die.
 */
public final class ShortRestResult {

    public final int diceSpent;
    public final int dieSides;
    public final int conModifier;
    @NonNull public final List<Integer> rawRolls;
    public final int totalHealed;
    public final int newCurrentHp;
    public final int newHitDiceUsed;
    @NonNull public final String breakdown;

    public ShortRestResult(
            int diceSpent,
            int dieSides,
            int conModifier,
            @NonNull List<Integer> rawRolls,
            int totalHealed,
            int newCurrentHp,
            int newHitDiceUsed,
            @NonNull String breakdown
    ) {
        this.diceSpent = diceSpent;
        this.dieSides = dieSides;
        this.conModifier = conModifier;
        this.rawRolls = Collections.unmodifiableList(new ArrayList<>(rawRolls));
        this.totalHealed = totalHealed;
        this.newCurrentHp = newCurrentHp;
        this.newHitDiceUsed = newHitDiceUsed;
        this.breakdown = breakdown;
    }

    @NonNull
    public static ShortRestResult compute(
            int currentHp,
            int maxHp,
            int hitDiceTotal,
            int hitDiceUsed,
            int requestedDiceToSpend,
            int dieSides,
            int conModifier,
            @NonNull Random random
    ) {
        int safeMaxHp = Math.max(1, maxHp);
        int safeCurrentHp = Math.max(0, Math.min(safeMaxHp, currentHp));
        int safeTotalDice = Math.max(1, hitDiceTotal);
        int safeUsedDice = Math.max(0, Math.min(safeTotalDice, hitDiceUsed));
        int availableDice = Math.max(0, safeTotalDice - safeUsedDice);
        int diceToSpend = Math.max(0, Math.min(availableDice, requestedDiceToSpend));
        int safeSides = sanitizeDieSides(dieSides);

        if (diceToSpend == 0) {
            return new ShortRestResult(
                    0, safeSides, conModifier, Collections.emptyList(),
                    0, safeCurrentHp, safeUsedDice, ""
            );
        }

        List<Integer> rolls = new ArrayList<>(diceToSpend);
        int healedSum = 0;
        StringBuilder sb = new StringBuilder();
        sb.append('[');
        for (int i = 0; i < diceToSpend; i++) {
            int raw = random.nextInt(safeSides) + 1;
            rolls.add(raw);
            int perDieHeal = Math.max(1, raw + conModifier);
            healedSum += perDieHeal;
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(raw);
        }
        sb.append(']');
        if (conModifier > 0) {
            sb.append(" + ").append(conModifier * diceToSpend);
        } else if (conModifier < 0) {
            sb.append(" - ").append(Math.abs(conModifier) * diceToSpend);
        }

        int nextHp = Math.min(safeMaxHp, safeCurrentHp + healedSum);
        int actualHealed = nextHp - safeCurrentHp;
        int nextUsed = safeUsedDice + diceToSpend;

        return new ShortRestResult(
                diceToSpend,
                safeSides,
                conModifier,
                rolls,
                actualHealed,
                nextHp,
                nextUsed,
                sb.toString()
        );
    }

    public static int sanitizeDieSides(int sides) {
        if (sides == 6 || sides == 8 || sides == 10 || sides == 12) {
            return sides;
        }
        return 8;
    }
}
