package com.example.dungeonlog.data.dice;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.dungeonlog.utils.DndMath;

import java.util.Objects;
import java.util.Random;
import java.util.UUID;

/**
 * Immutable saved quick-roll preset (e.g., "Longsword Attack", "Fireball", "Sneak Attack").
 */
public final class DicePreset {

    public static final int MIN_COUNT = 1;
    public static final int MAX_COUNT = 20;
    public static final int MIN_MODIFIER = -20;
    public static final int MAX_MODIFIER = 20;

    @NonNull public final String id;
    @NonNull public final String name;
    public final int count;
    public final int sides;
    public final int modifier;
    @NonNull public final DndMath.RollMode rollMode;

    public DicePreset(
            @NonNull String id,
            @NonNull String name,
            int count,
            int sides,
            int modifier,
            @NonNull DndMath.RollMode rollMode
    ) {
        String cleanId = id.trim();
        this.id = cleanId.isEmpty() ? UUID.randomUUID().toString() : cleanId;
        String cleanName = name.trim();
        this.name = cleanName.isEmpty() ? "Roll" : cleanName;
        this.count = Math.max(MIN_COUNT, Math.min(MAX_COUNT, count));
        this.sides = sanitizeSides(sides);
        this.modifier = Math.max(MIN_MODIFIER, Math.min(MAX_MODIFIER, modifier));
        this.rollMode = (this.count == 1 && this.sides == 20) ? rollMode : DndMath.RollMode.NORMAL;
    }

    @NonNull
    public static DicePreset create(
            @NonNull String name,
            int count,
            int sides,
            int modifier,
            @Nullable DndMath.RollMode rollMode
    ) {
        return new DicePreset(
                UUID.randomUUID().toString(),
                name,
                count,
                sides,
                modifier,
                rollMode == null ? DndMath.RollMode.NORMAL : rollMode
        );
    }

    public static int sanitizeSides(int sides) {
        for (int supported : DndMath.SUPPORTED_DICE) {
            if (supported == sides) {
                return sides;
            }
        }
        return 20;
    }

    @NonNull
    public String formatExpression() {
        if (count == 1 && sides == 20) {
            return DndMath.formatD20Expression(modifier, rollMode);
        }
        return DndMath.formatDiceExpression(count, sides, modifier);
    }

    @NonNull
    public DndMath.DiceResult roll(@NonNull Random random) {
        if (count == 1 && sides == 20 && rollMode != DndMath.RollMode.NORMAL) {
            return DndMath.rollD20(modifier, rollMode, random);
        }
        return DndMath.rollDice(count, sides, modifier, random);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DicePreset)) return false;
        DicePreset that = (DicePreset) o;
        return count == that.count
                && sides == that.sides
                && modifier == that.modifier
                && id.equals(that.id)
                && name.equals(that.name)
                && rollMode == that.rollMode;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, count, sides, modifier, rollMode);
    }
}
