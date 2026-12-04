package com.example.dungeonlog.data.combat;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable combatant entry in an encounter initiative order.
 */
public final class InitiativeCombatant {

    public static final int NO_CHARACTER_ID = -1;

    @NonNull
    public final String id;
    @NonNull
    public final String name;
    public final int initiativeScore;
    public final int dexModifier;
    public final int currentHp;
    public final int maxHp;
    public final int armorClass;
    public final boolean isPlayer;
    public final int characterId;

    public InitiativeCombatant(
            @NonNull String id,
            @NonNull String name,
            int initiativeScore,
            int dexModifier,
            int currentHp,
            int maxHp,
            int armorClass,
            boolean isPlayer,
            int characterId
    ) {
        String trimmedId = id == null ? "" : id.trim();
        this.id = trimmedId.isEmpty() ? UUID.randomUUID().toString() : trimmedId;
        this.name = name == null ? "" : name.trim();
        this.initiativeScore = initiativeScore;
        this.dexModifier = dexModifier;
        int safeMaxHp = Math.max(1, maxHp);
        this.maxHp = safeMaxHp;
        this.currentHp = Math.max(0, Math.min(safeMaxHp, currentHp));
        this.armorClass = Math.max(0, armorClass);
        this.isPlayer = isPlayer;
        this.characterId = characterId > 0 ? characterId : NO_CHARACTER_ID;
    }

    @NonNull
    public static InitiativeCombatant createNpc(
            @NonNull String name,
            int initiativeScore,
            int dexModifier,
            int maxHp,
            int armorClass,
            boolean isPlayer
    ) {
        int safeMax = Math.max(1, maxHp);
        return new InitiativeCombatant(
                UUID.randomUUID().toString(),
                name,
                initiativeScore,
                dexModifier,
                safeMax,
                safeMax,
                armorClass,
                isPlayer,
                NO_CHARACTER_ID
        );
    }

    @NonNull
    public static InitiativeCombatant createForCharacter(
            int characterId,
            @NonNull String name,
            int initiativeScore,
            int dexModifier,
            int currentHp,
            int maxHp,
            int armorClass
    ) {
        return new InitiativeCombatant(
                UUID.randomUUID().toString(),
                name,
                initiativeScore,
                dexModifier,
                currentHp,
                maxHp,
                armorClass,
                true,
                characterId
        );
    }

    @NonNull
    public InitiativeCombatant withCurrentHp(int newCurrentHp) {
        int clamped = Math.max(0, Math.min(maxHp, newCurrentHp));
        if (clamped == this.currentHp) {
            return this;
        }
        return new InitiativeCombatant(
                id,
                name,
                initiativeScore,
                dexModifier,
                clamped,
                maxHp,
                armorClass,
                isPlayer,
                characterId
        );
    }

    @NonNull
    public InitiativeCombatant withHeroRoll(
            @NonNull String updatedName,
            int updatedInitiativeScore,
            int updatedDexModifier,
            int updatedCurrentHp,
            int updatedMaxHp,
            int updatedArmorClass
    ) {
        return new InitiativeCombatant(
                id,
                updatedName,
                updatedInitiativeScore,
                updatedDexModifier,
                updatedCurrentHp,
                updatedMaxHp,
                updatedArmorClass,
                true,
                characterId
        );
    }

    @Override
    public boolean equals(@Nullable Object o) {
        if (this == o) return true;
        if (!(o instanceof InitiativeCombatant)) return false;
        InitiativeCombatant that = (InitiativeCombatant) o;
        return initiativeScore == that.initiativeScore
                && dexModifier == that.dexModifier
                && currentHp == that.currentHp
                && maxHp == that.maxHp
                && armorClass == that.armorClass
                && isPlayer == that.isPlayer
                && characterId == that.characterId
                && id.equals(that.id)
                && name.equals(that.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                id,
                name,
                initiativeScore,
                dexModifier,
                currentHp,
                maxHp,
                armorClass,
                isPlayer,
                characterId
        );
    }
}
