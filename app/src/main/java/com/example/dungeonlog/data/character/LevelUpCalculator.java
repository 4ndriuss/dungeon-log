package com.example.dungeonlog.data.character;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.dungeonlog.data.combat.ShortRestResult;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.utils.DndMath;

/**
 * Pure D&D 5e Level-Up calculation engine.
 * Handles fixed-average vs rolled Hit Die HP gains (min 1 HP per level),
 * optional Ability Score Improvements (+1/+1 or +2, clamped at 30),
 * retroactive CON-modifier HP increases, automatic Proficiency Bonus and Hit Dice updates,
 * and DEX-modifier initiative adjustment.
 */
public final class LevelUpCalculator {

    public static final int MAX_LEVEL = 20;
    public static final int MAX_HP = 999;
    public static final int MAX_ABILITY_SCORE = 30;

    private LevelUpCalculator() {
    }

    public static boolean canLevelUp(int currentLevel) {
        return currentLevel < MAX_LEVEL;
    }

    /**
     * D&D 5e PHB fixed HP value per level: (hitDieSides / 2) + 1.
     * d6 -> 4, d8 -> 5, d10 -> 6, d12 -> 7.
     */
    public static int fixedAverageHpRoll(int hitDieSides) {
        int safeSides = ShortRestResult.sanitizeDieSides(hitDieSides);
        return (safeSides / 2) + 1;
    }

    /**
     * Single-level HP gain before retroactive CON increases: max(1, dieRoll + conModifier).
     */
    public static int computeSingleLevelHpGain(int dieRoll, int conModifier) {
        int safeRoll = Math.max(1, dieRoll);
        return Math.max(1, safeRoll + conModifier);
    }

    /**
     * Standard 5e ASI milestone levels (4, 8, 12, 16, 19).
     */
    public static boolean isAsiLevel(int newLevel) {
        return newLevel == 4 || newLevel == 8 || newLevel == 12 || newLevel == 16 || newLevel == 19;
    }

    @NonNull
    public static LevelUpPlan buildPlan(
            @NonNull CharacterEntity current,
            int hitDieSides,
            int rawHpRoll,
            @Nullable String asiAbility1,
            @Nullable String asiAbility2
    ) {
        int safeLevel = Math.max(1, Math.min(MAX_LEVEL, current.level));
        int newLevel = Math.min(MAX_LEVEL, safeLevel + 1);
        int safeSides = ShortRestResult.sanitizeDieSides(hitDieSides);
        int clampedRoll = Math.max(1, Math.min(safeSides, rawHpRoll));

        int newStr = current.strength;
        int newDex = current.dexterity;
        int newCon = current.constitution;
        int newInt = current.intelligence;
        int newWis = current.wisdom;
        int newCha = current.charisma;

        String[] picks = {asiAbility1, asiAbility2};
        for (String pick : picks) {
            if (pick == null) continue;
            switch (pick.trim().toUpperCase(java.util.Locale.US)) {
                case "STR":
                    newStr = Math.min(MAX_ABILITY_SCORE, newStr + 1);
                    break;
                case "DEX":
                    newDex = Math.min(MAX_ABILITY_SCORE, newDex + 1);
                    break;
                case "CON":
                    newCon = Math.min(MAX_ABILITY_SCORE, newCon + 1);
                    break;
                case "INT":
                    newInt = Math.min(MAX_ABILITY_SCORE, newInt + 1);
                    break;
                case "WIS":
                    newWis = Math.min(MAX_ABILITY_SCORE, newWis + 1);
                    break;
                case "CHA":
                    newCha = Math.min(MAX_ABILITY_SCORE, newCha + 1);
                    break;
                default:
                    break;
            }
        }

        int oldConMod = DndMath.abilityModifier(current.constitution);
        int newConMod = DndMath.abilityModifier(newCon);
        int conModDelta = Math.max(0, newConMod - oldConMod);
        int retroactiveConHp = conModDelta * safeLevel;

        int levelHpGain = computeSingleLevelHpGain(clampedRoll, newConMod);
        int totalHpGain = levelHpGain + retroactiveConHp;

        int safeCurrentMaxHp = Math.max(1, current.maxHp);
        int safeCurrentHp = Math.max(0, Math.min(safeCurrentMaxHp, current.currentHp));
        int newMaxHp = Math.min(MAX_HP, safeCurrentMaxHp + totalHpGain);
        int actualHpGain = newMaxHp - safeCurrentMaxHp;
        int newCurrentHp = Math.min(newMaxHp, safeCurrentHp + actualHpGain);

        int oldDexMod = DndMath.abilityModifier(current.dexterity);
        int newDexMod = DndMath.abilityModifier(newDex);
        int dexModDelta = newDexMod - oldDexMod;
        int newInitiative = Math.max(-20, Math.min(30, current.initiative + dexModDelta));

        int newProficiencyBonus = DndMath.proficiencyBonusForLevel(newLevel);
        int newHitDiceTotal = Math.max(Math.max(1, current.hitDiceTotal) + 1, newLevel);

        return new LevelUpPlan(
                safeLevel,
                newLevel,
                safeSides,
                clampedRoll,
                newConMod,
                retroactiveConHp,
                actualHpGain,
                safeCurrentMaxHp,
                newMaxHp,
                newCurrentHp,
                current.proficiencyBonus,
                newProficiencyBonus,
                Math.max(1, current.hitDiceTotal),
                newHitDiceTotal,
                newInitiative,
                newStr,
                newDex,
                newCon,
                newInt,
                newWis,
                newCha
        );
    }

    public static final class LevelUpPlan {
        public final int oldLevel;
        public final int newLevel;
        public final int hitDieSides;
        public final int hpRoll;
        public final int conModifier;
        public final int retroactiveConHp;
        public final int totalHpGain;
        public final int oldMaxHp;
        public final int newMaxHp;
        public final int newCurrentHp;
        public final int oldProficiencyBonus;
        public final int newProficiencyBonus;
        public final int oldHitDiceTotal;
        public final int newHitDiceTotal;
        public final int newInitiative;
        public final int newStrength;
        public final int newDexterity;
        public final int newConstitution;
        public final int newIntelligence;
        public final int newWisdom;
        public final int newCharisma;

        public LevelUpPlan(
                int oldLevel,
                int newLevel,
                int hitDieSides,
                int hpRoll,
                int conModifier,
                int retroactiveConHp,
                int totalHpGain,
                int oldMaxHp,
                int newMaxHp,
                int newCurrentHp,
                int oldProficiencyBonus,
                int newProficiencyBonus,
                int oldHitDiceTotal,
                int newHitDiceTotal,
                int newInitiative,
                int newStrength,
                int newDexterity,
                int newConstitution,
                int newIntelligence,
                int newWisdom,
                int newCharisma
        ) {
            this.oldLevel = oldLevel;
            this.newLevel = newLevel;
            this.hitDieSides = hitDieSides;
            this.hpRoll = hpRoll;
            this.conModifier = conModifier;
            this.retroactiveConHp = retroactiveConHp;
            this.totalHpGain = totalHpGain;
            this.oldMaxHp = oldMaxHp;
            this.newMaxHp = newMaxHp;
            this.newCurrentHp = newCurrentHp;
            this.oldProficiencyBonus = oldProficiencyBonus;
            this.newProficiencyBonus = newProficiencyBonus;
            this.oldHitDiceTotal = oldHitDiceTotal;
            this.newHitDiceTotal = newHitDiceTotal;
            this.newInitiative = newInitiative;
            this.newStrength = newStrength;
            this.newDexterity = newDexterity;
            this.newConstitution = newConstitution;
            this.newIntelligence = newIntelligence;
            this.newWisdom = newWisdom;
            this.newCharisma = newCharisma;
        }

        public void applyTo(@NonNull CharacterEntity character) {
            character.level = newLevel;
            character.maxHp = newMaxHp;
            character.currentHp = newCurrentHp;
            character.proficiencyBonus = newProficiencyBonus;
            character.hitDiceTotal = newHitDiceTotal;
            character.initiative = newInitiative;
            character.strength = newStrength;
            character.dexterity = newDexterity;
            character.constitution = newConstitution;
            character.intelligence = newIntelligence;
            character.wisdom = newWisdom;
            character.charisma = newCharisma;
        }
    }
}
