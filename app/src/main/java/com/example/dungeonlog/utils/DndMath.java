package com.example.dungeonlog.utils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

public final class DndMath {

    public static final int SPELL_SLOT_LEVELS = 9;
    public static final int[] SUPPORTED_DICE = {4, 6, 8, 10, 12, 20, 100};

    public enum RollMode {
        NORMAL,
        ADVANTAGE,
        DISADVANTAGE
    }

    private DndMath() {
    }

    public static int abilityModifier(int abilityScore) {
        return Math.floorDiv(abilityScore - 10, 2);
    }

    @NonNull
    public static String formatModifier(int modifier) {
        return modifier >= 0 ? "+" + modifier : String.valueOf(modifier);
    }

    public static int proficiencyBonusForLevel(int level) {
        int clamped = Math.max(1, Math.min(20, level));
        return 2 + (clamped - 1) / 4;
    }

    /**
     * Suggests the standard D&D 5e Hit Die size (d6/d8/d10/d12) based on class name, defaulting to d8.
     */
    public static int hitDieSidesForClass(@Nullable String characterClass) {
        if (characterClass == null || characterClass.trim().isEmpty()) {
            return 8;
        }
        String normalized = characterClass.trim().toLowerCase(Locale.US);
        if (normalized.contains("barbarian")) {
            return 12;
        }
        if (normalized.contains("fighter") || normalized.contains("paladin") || normalized.contains("ranger")) {
            return 10;
        }
        if (normalized.contains("sorcerer") || normalized.contains("wizard")) {
            return 6;
        }
        return 8;
    }

    /**
     * Applies damage against tempHp first, then currentHp (clamped at 0).
     * Returns int[]{newCurrentHp, newTempHp}.
     */
    @NonNull
    public static int[] applyDamage(int currentHp, int tempHp, int damageAmount) {
        int dmg = Math.max(0, damageAmount);
        int absorbed = Math.min(Math.max(0, tempHp), dmg);
        int remaining = dmg - absorbed;
        int newTemp = Math.max(0, tempHp) - absorbed;
        int newCurrent = Math.max(0, currentHp - remaining);
        return new int[]{newCurrent, newTemp};
    }

    /**
     * Applies healing clamped at maxHp.
     */
    public static int applyHealing(int currentHp, int maxHp, int healAmount) {
        int heal = Math.max(0, healAmount);
        return Math.min(Math.max(1, maxHp), Math.max(0, currentHp) + heal);
    }

    @NonNull
    public static int[] parseIntArrayCsv(@Nullable String csv, int length) {
        int[] result = new int[length];
        if (csv == null || csv.trim().isEmpty()) {
            return result;
        }
        String[] parts = csv.split(",");
        for (int i = 0; i < Math.min(parts.length, length); i++) {
            try {
                result[i] = Math.max(0, Integer.parseInt(parts[i].trim()));
            } catch (NumberFormatException ignored) {
                result[i] = 0;
            }
        }
        return result;
    }

    @NonNull
    public static String toIntArrayCsv(@NonNull int[] values) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(Math.max(0, values[i]));
        }
        return sb.toString();
    }

    @NonNull
    public static Set<String> parseCsvSet(@Nullable String csv) {
        Set<String> set = new LinkedHashSet<>();
        if (csv == null || csv.trim().isEmpty()) {
            return set;
        }
        for (String token : csv.split(",")) {
            String trimmed = token.trim();
            if (!trimmed.isEmpty()) {
                set.add(trimmed);
            }
        }
        return set;
    }

    @NonNull
    public static String toCsvString(@NonNull Set<String> values) {
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (String value : values) {
            if (value == null || value.trim().isEmpty()) {
                continue;
            }
            if (!first) {
                sb.append(',');
            }
            sb.append(value.trim());
            first = false;
        }
        return sb.toString();
    }

    @NonNull
    public static String formatWeight(double weight) {
        if (Math.abs(weight - Math.rint(weight)) < 0.005) {
            return String.format(Locale.US, "%d lb", (long) Math.rint(weight));
        }
        return String.format(Locale.US, "%.1f lb", weight);
    }

    @NonNull
    public static String formatDiceExpression(int count, int sides, int modifier) {
        String base = count + "d" + sides;
        if (modifier > 0) {
            return base + " + " + modifier;
        } else if (modifier < 0) {
            return base + " - " + Math.abs(modifier);
        }
        return base;
    }

    @NonNull
    public static String formatD20Expression(int modifier, @NonNull RollMode mode) {
        String base = formatDiceExpression(1, 20, modifier);
        if (mode == RollMode.ADVANTAGE) {
            return base + " (Adv)";
        }
        if (mode == RollMode.DISADVANTAGE) {
            return base + " (Dis)";
        }
        return base;
    }

    @NonNull
    public static DiceResult rollD20(int modifier, @NonNull RollMode mode, @NonNull Random random) {
        if (mode == RollMode.NORMAL) {
            return rollDice(1, 20, modifier, random);
        }
        int first = random.nextInt(20) + 1;
        int second = random.nextInt(20) + 1;
        int kept = (mode == RollMode.ADVANTAGE) ? Math.max(first, second) : Math.min(first, second);
        int total = kept + modifier;
        String expression = formatD20Expression(modifier, mode);
        StringBuilder breakdown = new StringBuilder();
        breakdown.append('[').append(first).append(", ").append(second).append("] -> ").append(kept);
        if (modifier > 0) {
            breakdown.append(" + ").append(modifier);
        } else if (modifier < 0) {
            breakdown.append(" - ").append(Math.abs(modifier));
        }
        return new DiceResult(
                expression,
                breakdown.toString(),
                Collections.unmodifiableList(Arrays.asList(first, second)),
                modifier,
                total,
                kept == 20,
                kept == 1
        );
    }

    @NonNull
    public static DiceResult rollDice(int count, int sides, int modifier, @NonNull Random random) {
        int safeCount = Math.max(1, Math.min(20, count));
        int safeSides = Math.max(2, sides);
        List<Integer> rolls = new ArrayList<>(safeCount);
        int sum = 0;
        for (int i = 0; i < safeCount; i++) {
            int value = random.nextInt(safeSides) + 1;
            rolls.add(value);
            sum += value;
        }
        int total = sum + modifier;
        String expression = formatDiceExpression(safeCount, safeSides, modifier);
        StringBuilder breakdown = new StringBuilder();
        breakdown.append('[');
        for (int i = 0; i < rolls.size(); i++) {
            if (i > 0) {
                breakdown.append(", ");
            }
            breakdown.append(rolls.get(i));
        }
        breakdown.append(']');
        if (modifier > 0) {
            breakdown.append(" + ").append(modifier);
        } else if (modifier < 0) {
            breakdown.append(" - ").append(Math.abs(modifier));
        }
        boolean isNatural20 = safeCount == 1 && safeSides == 20 && rolls.get(0) == 20;
        boolean isNatural1 = safeCount == 1 && safeSides == 20 && rolls.get(0) == 1;
        return new DiceResult(
                expression,
                breakdown.toString(),
                Collections.unmodifiableList(rolls),
                modifier,
                total,
                isNatural20,
                isNatural1
        );
    }

    public static final class DiceResult {
        @NonNull
        public final String expression;
        @NonNull
        public final String breakdown;
        @NonNull
        public final List<Integer> rolls;
        public final int modifier;
        public final int total;
        public final boolean isNatural20;
        public final boolean isNatural1;

        public DiceResult(
                @NonNull String expression,
                @NonNull String breakdown,
                @NonNull List<Integer> rolls,
                int modifier,
                int total,
                boolean isNatural20,
                boolean isNatural1
        ) {
            this.expression = expression;
            this.breakdown = breakdown;
            this.rolls = rolls;
            this.modifier = modifier;
            this.total = total;
            this.isNatural20 = isNatural20;
            this.isNatural1 = isNatural1;
        }
    }

    public static final List<String> STANDARD_CONDITIONS = Collections.unmodifiableList(Arrays.asList(
            "Blinded",
            "Charmed",
            "Deafened",
            "Exhaustion",
            "Frightened",
            "Grappled",
            "Incapacitated",
            "Invisible",
            "Paralyzed",
            "Petrified",
            "Poisoned",
            "Prone",
            "Restrained",
            "Stunned",
            "Unconscious"
    ));

    public static final String[] ABILITY_KEYS = {"STR", "DEX", "CON", "INT", "WIS", "CHA"};

    public static final String[][] SKILLS = {
            {"Acrobatics", "DEX"},
            {"Animal Handling", "WIS"},
            {"Arcana", "INT"},
            {"Athletics", "STR"},
            {"Deception", "CHA"},
            {"History", "INT"},
            {"Insight", "WIS"},
            {"Intimidation", "CHA"},
            {"Investigation", "INT"},
            {"Medicine", "WIS"},
            {"Nature", "INT"},
            {"Perception", "WIS"},
            {"Performance", "CHA"},
            {"Persuasion", "CHA"},
            {"Religion", "INT"},
            {"Sleight of Hand", "DEX"},
            {"Stealth", "DEX"},
            {"Survival", "WIS"}
    };
}
