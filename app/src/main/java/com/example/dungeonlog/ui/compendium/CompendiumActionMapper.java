package com.example.dungeonlog.ui.compendium;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.dungeonlog.data.combat.InitiativeCombatant;
import com.example.dungeonlog.data.compendium.CompendiumEntry;
import com.example.dungeonlog.data.entity.ItemEntity;
import com.example.dungeonlog.data.entity.SpellEntity;

/**
 * Pure Java mapper converting Compendium action payloads into DungeonLog entities and combatants.
 */
public final class CompendiumActionMapper {

    private CompendiumActionMapper() {
    }

    @NonNull
    public static ItemEntity toItemEntity(
            int characterId,
            @Nullable CompendiumEntry.ItemActionPayload payload
    ) {
        if (payload == null) {
            return new ItemEntity(characterId, "", 1, 0.0, false, "");
        }
        double safeWeight = (Double.isNaN(payload.weight) || Double.isInfinite(payload.weight))
                ? 0.0
                : Math.max(0.0, payload.weight);
        if (safeWeight == 0.0) {
            safeWeight = 0.0;
        }
        return new ItemEntity(
                characterId,
                clean(payload.name),
                1,
                safeWeight,
                false,
                clean(payload.description)
        );
    }

    @NonNull
    public static SpellEntity toSpellEntity(
            int characterId,
            @Nullable CompendiumEntry.SpellActionPayload payload
    ) {
        if (payload == null) {
            return new SpellEntity(characterId, "", 0, "", "", "", "", "", "", false);
        }
        int safeLevel = Math.max(0, Math.min(9, payload.level));
        return new SpellEntity(
                characterId,
                clean(payload.name),
                safeLevel,
                clean(payload.school),
                clean(payload.castingTime),
                clean(payload.range),
                clean(payload.duration),
                clean(payload.components),
                clean(payload.description),
                false
        );
    }

    @NonNull
    public static InitiativeCombatant toMonsterCombatant(
            @Nullable CompendiumEntry.MonsterActionPayload payload,
            int initiativeRoll
    ) {
        if (payload == null) {
            return InitiativeCombatant.createNpc("", initiativeRoll, 0, 1, 1, false);
        }
        int safeMaxHp = Math.max(1, payload.hitPoints);
        int safeArmorClass = Math.max(1, payload.armorClass);
        return InitiativeCombatant.createNpc(
                clean(payload.name),
                initiativeRoll,
                payload.dexterityModifier,
                safeMaxHp,
                safeArmorClass,
                false
        );
    }

    @NonNull
    private static String clean(@Nullable String value) {
        return value == null ? "" : value.trim();
    }
}
