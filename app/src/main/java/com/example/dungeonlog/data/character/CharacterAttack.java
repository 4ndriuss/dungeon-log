package com.example.dungeonlog.data.character;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.utils.DndMath;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;

/**
 * Immutable D&D 5e Weapon / Spell Attack action entry for the Character Sheet's
 * Attacks & Spellcasting block, supporting Advantage/Disadvantage to-hit rolls,
 * critical hit damage dice doubling, and automatic Spell Save DC / Attack computation.
 */
public final class CharacterAttack {

    public static final int MIN_BONUS = -10;
    public static final int MAX_BONUS = 25;
    public static final int MIN_DICE = 1;
    public static final int MAX_DICE = 20;
    public static final int[] DAMAGE_DIE_SIDES = {4, 6, 8, 10, 12, 20};

    public static final class SpellcastingStats {
        @NonNull public final String abilityKey;
        public final int spellSaveDc;
        public final int spellAttackBonus;

        public SpellcastingStats(@NonNull String abilityKey, int spellSaveDc, int spellAttackBonus) {
            this.abilityKey = abilityKey;
            this.spellSaveDc = spellSaveDc;
            this.spellAttackBonus = spellAttackBonus;
        }
    }

    @NonNull public final String id;
    @NonNull public final String name;
    public final int attackBonus;
    public final int damageCount;
    public final int damageSides;
    public final int damageBonus;
    @NonNull public final String damageType;

    public CharacterAttack(
            @NonNull String id,
            @NonNull String name,
            int attackBonus,
            int damageCount,
            int damageSides,
            int damageBonus,
            @Nullable String damageType
    ) {
        String cleanId = id.trim();
        this.id = cleanId.isEmpty() ? UUID.randomUUID().toString() : cleanId;
        String cleanName = name.trim();
        this.name = cleanName.isEmpty() ? "Attack" : cleanName;
        this.attackBonus = Math.max(MIN_BONUS, Math.min(MAX_BONUS, attackBonus));
        this.damageCount = Math.max(MIN_DICE, Math.min(MAX_DICE, damageCount));
        this.damageSides = sanitizeDamageSides(damageSides);
        this.damageBonus = Math.max(MIN_BONUS, Math.min(MAX_BONUS, damageBonus));
        this.damageType = damageType == null ? "" : damageType.trim();
    }

    @NonNull
    public static CharacterAttack create(
            @NonNull String name,
            int attackBonus,
            int damageCount,
            int damageSides,
            int damageBonus,
            @Nullable String damageType
    ) {
        return new CharacterAttack(
                UUID.randomUUID().toString(),
                name,
                attackBonus,
                damageCount,
                damageSides,
                damageBonus,
                damageType
        );
    }

    public static int sanitizeDamageSides(int sides) {
        for (int allowed : DAMAGE_DIE_SIDES) {
            if (allowed == sides) {
                return sides;
            }
        }
        return 8;
    }

    @NonNull
    public String formatDamageExpression() {
        return DndMath.formatDiceExpression(damageCount, damageSides, damageBonus);
    }

    @NonNull
    public DndMath.DiceResult rollAttack(@NonNull DndMath.RollMode mode, @NonNull Random random) {
        return DndMath.rollD20(attackBonus, mode, random);
    }

    /**
     * Rolls weapon/spell damage. On a critical hit, D&D 5e doubles the number of damage dice
     * while adding the flat damage modifier once.
     */
    @NonNull
    public DndMath.DiceResult rollDamage(boolean isCritical, @NonNull Random random) {
        int diceToRoll = isCritical ? Math.min(MAX_DICE, damageCount * 2) : damageCount;
        return DndMath.rollDice(diceToRoll, damageSides, damageBonus, random);
    }

    /**
     * Computes D&D 5e Spell Save DC (8 + proficiency + ability mod) and Spell Attack Bonus
     * (proficiency + ability mod) for spellcasting classes or heroes with configured spell slots.
     */
    @Nullable
    public static SpellcastingStats computeSpellcastingStats(@NonNull CharacterEntity c) {
        String key = inferSpellcastingAbility(c);
        if (key == null) {
            return null;
        }
        int score;
        switch (key) {
            case "INT":
                score = c.intelligence;
                break;
            case "CHA":
                score = c.charisma;
                break;
            case "WIS":
            default:
                score = c.wisdom;
                break;
        }
        int mod = DndMath.abilityModifier(score);
        int prof = Math.max(1, c.proficiencyBonus);
        return new SpellcastingStats(key, 8 + prof + mod, prof + mod);
    }

    @Nullable
    private static String inferSpellcastingAbility(@NonNull CharacterEntity c) {
        String lower = c.characterClass == null ? "" : c.characterClass.trim().toLowerCase(Locale.US);
        if (lower.contains("cleric") || lower.contains("druid") || lower.contains("ranger")) {
            return "WIS";
        }
        if (lower.contains("wizard") || lower.contains("artificer")) {
            return "INT";
        }
        if (lower.contains("bard") || lower.contains("paladin")
                || lower.contains("sorcerer") || lower.contains("warlock")) {
            return "CHA";
        }
        int[] maxSlots = DndMath.parseIntArrayCsv(c.spellSlotsMax, DndMath.SPELL_SLOT_LEVELS);
        boolean hasSlots = false;
        for (int s : maxSlots) {
            if (s > 0) {
                hasSlots = true;
                break;
            }
        }
        if (!hasSlots) {
            return null;
        }
        if (c.wisdom >= c.intelligence && c.wisdom >= c.charisma) {
            return "WIS";
        }
        return c.intelligence >= c.charisma ? "INT" : "CHA";
    }

    @NonNull
    public static List<CharacterAttack> suggestedDefaultsForCharacter(@NonNull CharacterEntity c) {
        String lower = c.characterClass == null ? "" : c.characterClass.trim().toLowerCase(Locale.US);
        int prof = Math.max(1, c.proficiencyBonus);
        int strMod = DndMath.abilityModifier(c.strength);
        int dexMod = DndMath.abilityModifier(c.dexterity);
        int cantripDice = c.level >= 17 ? 4 : (c.level >= 11 ? 3 : (c.level >= 5 ? 2 : 1));
        List<CharacterAttack> list = new ArrayList<>();

        if (lower.contains("cleric")) {
            int wisMod = DndMath.abilityModifier(c.wisdom);
            list.add(new CharacterAttack("atk_mace", "Mace", strMod + prof, 1, 6, strMod, "Bludgeoning"));
            list.add(new CharacterAttack("atk_radiant", "Guiding Star", wisMod + prof, 4, 6, 0, "Radiant"));
        } else if (lower.contains("fighter") || lower.contains("paladin") || lower.contains("barbarian")) {
            int bestMod = Math.max(strMod, dexMod);
            list.add(new CharacterAttack("atk_longsword", "Longsword", bestMod + prof, 1, 8, bestMod, "Slashing"));
            list.add(new CharacterAttack("atk_javelin", "Javelin", strMod + prof, 1, 6, strMod, "Piercing"));
        } else if (lower.contains("rogue") || lower.contains("ranger")) {
            list.add(new CharacterAttack("atk_shortsword", "Shortsword", dexMod + prof, 1, 6, dexMod, "Piercing"));
            list.add(new CharacterAttack("atk_shortbow", "Shortbow", dexMod + prof, 1, 6, dexMod, "Piercing"));
        } else if (lower.contains("wizard") || lower.contains("sorcerer")) {
            SpellcastingStats stats = computeSpellcastingStats(c);
            int spellAtk = stats != null ? stats.spellAttackBonus : prof;
            list.add(new CharacterAttack("atk_fire_bolt", "Fire Bolt", spellAtk, cantripDice, 10, 0, "Fire"));
            list.add(new CharacterAttack("atk_dagger", "Dagger", dexMod + prof, 1, 4, dexMod, "Piercing"));
        } else if (lower.contains("warlock")) {
            int chaMod = DndMath.abilityModifier(c.charisma);
            list.add(new CharacterAttack("atk_eldritch", "Eldritch Blast", chaMod + prof, 1, 10, 0, "Force"));
            list.add(new CharacterAttack("atk_dagger", "Dagger", dexMod + prof, 1, 4, dexMod, "Piercing"));
        } else {
            int bestMod = Math.max(strMod, dexMod);
            list.add(new CharacterAttack("atk_weapon", "Melee Attack", bestMod + prof, 1, 8, bestMod, "Slashing"));
        }
        return Collections.unmodifiableList(list);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CharacterAttack)) return false;
        CharacterAttack that = (CharacterAttack) o;
        return attackBonus == that.attackBonus
                && damageCount == that.damageCount
                && damageSides == that.damageSides
                && damageBonus == that.damageBonus
                && id.equals(that.id)
                && name.equals(that.name)
                && damageType.equals(that.damageType);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, attackBonus, damageCount, damageSides, damageBonus, damageType);
    }
}
