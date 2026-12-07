package com.example.dungeonlog;

import com.example.dungeonlog.data.character.LevelUpCalculator;
import com.example.dungeonlog.data.combat.ConcentrationState;
import com.example.dungeonlog.data.dice.DicePreset;
import com.example.dungeonlog.data.dice.DicePresetStore;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.utils.DndMath;
import com.example.dungeonlog.viewmodel.SpellbookViewModel;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Deterministic JVM unit tests covering DungeonLog's Tabletop Upgrades:
 * 1) Advantage / Disadvantage d20 rolls
 * 2) Quick Dice Presets & serialization
 * 3) D&D 5e Concentration tracking & DC rules
 * 4) Guided Level-Up calculator (HP, ASI, retroactive CON, initiative, clamping)
 */
public class TabletopUpgradesTest {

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

    private static CharacterEntity createCharacter(
            int level,
            int maxHp,
            int currentHp,
            int str,
            int dex,
            int con,
            int intel,
            int wis,
            int cha
    ) {
        CharacterEntity character = new CharacterEntity(
                "Aelar",
                "High Elf",
                "Fighter",
                "Soldier",
                level,
                currentHp,
                maxHp,
                16
        );
        character.strength = str;
        character.dexterity = dex;
        character.constitution = con;
        character.intelligence = intel;
        character.wisdom = wis;
        character.charisma = cha;
        character.proficiencyBonus = DndMath.proficiencyBonusForLevel(level);
        character.initiative = DndMath.abilityModifier(dex);
        character.hitDiceTotal = Math.max(1, level);
        return character;
    }

    // -------------------------------------------------------------------------
    // 1. Advantage / Disadvantage (DndMath.rollD20, DndMath.formatD20Expression)
    // -------------------------------------------------------------------------

    @Test
    public void formatD20Expression_matchesNormalAndAppendsModeSuffix() {
        assertEquals(DndMath.formatDiceExpression(1, 20, 0),
                DndMath.formatD20Expression(0, DndMath.RollMode.NORMAL));
        assertEquals(DndMath.formatDiceExpression(1, 20, 5),
                DndMath.formatD20Expression(5, DndMath.RollMode.NORMAL));
        assertEquals(DndMath.formatDiceExpression(1, 20, -2),
                DndMath.formatD20Expression(-2, DndMath.RollMode.NORMAL));

        assertEquals("1d20 (Adv)", DndMath.formatD20Expression(0, DndMath.RollMode.ADVANTAGE));
        assertEquals("1d20 + 5 (Adv)", DndMath.formatD20Expression(5, DndMath.RollMode.ADVANTAGE));
        assertEquals("1d20 - 2 (Adv)", DndMath.formatD20Expression(-2, DndMath.RollMode.ADVANTAGE));

        assertEquals("1d20 (Dis)", DndMath.formatD20Expression(0, DndMath.RollMode.DISADVANTAGE));
        assertEquals("1d20 + 5 (Dis)", DndMath.formatD20Expression(5, DndMath.RollMode.DISADVANTAGE));
        assertEquals("1d20 - 2 (Dis)", DndMath.formatD20Expression(-2, DndMath.RollMode.DISADVANTAGE));
    }

    @Test
    public void rollD20_normalModeRollsSingleDieAndMatchesStandardFormatting() {
        DndMath.DiceResult positive = DndMath.rollD20(5, DndMath.RollMode.NORMAL, new FixedDieRandom(14));
        assertEquals(DndMath.formatDiceExpression(1, 20, 5), positive.expression);
        assertEquals("[14] + 5", positive.breakdown);
        assertEquals(Collections.singletonList(14), positive.rolls);
        assertEquals(5, positive.modifier);
        assertEquals(19, positive.total);
        assertFalse(positive.isNatural20);
        assertFalse(positive.isNatural1);

        DndMath.DiceResult negative = DndMath.rollD20(-2, DndMath.RollMode.NORMAL, new FixedDieRandom(1));
        assertEquals(DndMath.formatDiceExpression(1, 20, -2), negative.expression);
        assertEquals("[1] - 2", negative.breakdown);
        assertEquals(Collections.singletonList(1), negative.rolls);
        assertEquals(-1, negative.total);
        assertTrue(negative.isNatural1);
        assertFalse(negative.isNatural20);

        DndMath.DiceResult zero = DndMath.rollD20(0, DndMath.RollMode.NORMAL, new FixedDieRandom(20));
        assertEquals(DndMath.formatDiceExpression(1, 20, 0), zero.expression);
        assertEquals("[20]", zero.breakdown);
        assertEquals(Collections.singletonList(20), zero.rolls);
        assertEquals(20, zero.total);
        assertTrue(zero.isNatural20);
        assertFalse(zero.isNatural1);
    }

    @Test
    public void rollD20_advantageKeepsHigherDieAndFormatsPositiveNegativeZeroModifiers() {
        DndMath.DiceResult positive = DndMath.rollD20(5, DndMath.RollMode.ADVANTAGE, new FixedDieRandom(7, 16));
        assertEquals("1d20 + 5 (Adv)", positive.expression);
        assertEquals("[7, 16] -> 16 + 5", positive.breakdown);
        assertEquals(Arrays.asList(7, 16), positive.rolls);
        assertEquals(5, positive.modifier);
        assertEquals(21, positive.total);
        assertFalse(positive.isNatural20);
        assertFalse(positive.isNatural1);

        DndMath.DiceResult negative = DndMath.rollD20(-3, DndMath.RollMode.ADVANTAGE, new FixedDieRandom(18, 4));
        assertEquals("1d20 - 3 (Adv)", negative.expression);
        assertEquals("[18, 4] -> 18 - 3", negative.breakdown);
        assertEquals(Arrays.asList(18, 4), negative.rolls);
        assertEquals(-3, negative.modifier);
        assertEquals(15, negative.total);

        DndMath.DiceResult zero = DndMath.rollD20(0, DndMath.RollMode.ADVANTAGE, new FixedDieRandom(9, 15));
        assertEquals("1d20 (Adv)", zero.expression);
        assertEquals("[9, 15] -> 15", zero.breakdown);
        assertEquals(Arrays.asList(9, 15), zero.rolls);
        assertEquals(0, zero.modifier);
        assertEquals(15, zero.total);
    }

    @Test
    public void rollD20_disadvantageKeepsLowerDieAndFormatsPositiveNegativeZeroModifiers() {
        DndMath.DiceResult negative = DndMath.rollD20(-2, DndMath.RollMode.DISADVANTAGE, new FixedDieRandom(15, 8));
        assertEquals("1d20 - 2 (Dis)", negative.expression);
        assertEquals("[15, 8] -> 8 - 2", negative.breakdown);
        assertEquals(Arrays.asList(15, 8), negative.rolls);
        assertEquals(-2, negative.modifier);
        assertEquals(6, negative.total);
        assertFalse(negative.isNatural20);
        assertFalse(negative.isNatural1);

        DndMath.DiceResult positive = DndMath.rollD20(4, DndMath.RollMode.DISADVANTAGE, new FixedDieRandom(4, 19));
        assertEquals("1d20 + 4 (Dis)", positive.expression);
        assertEquals("[4, 19] -> 4 + 4", positive.breakdown);
        assertEquals(Arrays.asList(4, 19), positive.rolls);
        assertEquals(4, positive.modifier);
        assertEquals(8, positive.total);

        DndMath.DiceResult zero = DndMath.rollD20(0, DndMath.RollMode.DISADVANTAGE, new FixedDieRandom(12, 6));
        assertEquals("1d20 (Dis)", zero.expression);
        assertEquals("[12, 6] -> 6", zero.breakdown);
        assertEquals(Arrays.asList(12, 6), zero.rolls);
        assertEquals(0, zero.modifier);
        assertEquals(6, zero.total);
    }

    @Test
    public void rollD20_natural20AndNatural1DetectionUsesKeptDie() {
        DndMath.DiceResult advOneTwenty = DndMath.rollD20(3, DndMath.RollMode.ADVANTAGE, new FixedDieRandom(1, 20));
        assertTrue(advOneTwenty.isNatural20);
        assertFalse(advOneTwenty.isNatural1);
        assertEquals(23, advOneTwenty.total);
        assertEquals("[1, 20] -> 20 + 3", advOneTwenty.breakdown);

        DndMath.DiceResult disOneTwenty = DndMath.rollD20(3, DndMath.RollMode.DISADVANTAGE, new FixedDieRandom(1, 20));
        assertTrue(disOneTwenty.isNatural1);
        assertFalse(disOneTwenty.isNatural20);
        assertEquals(4, disOneTwenty.total);
        assertEquals("[1, 20] -> 1 + 3", disOneTwenty.breakdown);

        DndMath.DiceResult advDoubleOne = DndMath.rollD20(0, DndMath.RollMode.ADVANTAGE, new FixedDieRandom(1, 1));
        assertTrue(advDoubleOne.isNatural1);
        assertFalse(advDoubleOne.isNatural20);
        assertEquals(1, advDoubleOne.total);

        DndMath.DiceResult disDoubleTwenty = DndMath.rollD20(0, DndMath.RollMode.DISADVANTAGE, new FixedDieRandom(20, 20));
        assertTrue(disDoubleTwenty.isNatural20);
        assertFalse(disDoubleTwenty.isNatural1);
        assertEquals(20, disDoubleTwenty.total);

        // Dropped nat 1 on Advantage and dropped nat 20 on Disadvantage do not trigger flags
        DndMath.DiceResult advDroppedOne = DndMath.rollD20(2, DndMath.RollMode.ADVANTAGE, new FixedDieRandom(1, 12));
        assertFalse(advDroppedOne.isNatural1);
        assertFalse(advDroppedOne.isNatural20);

        DndMath.DiceResult disDroppedTwenty = DndMath.rollD20(2, DndMath.RollMode.DISADVANTAGE, new FixedDieRandom(20, 14));
        assertFalse(disDroppedTwenty.isNatural20);
        assertFalse(disDroppedTwenty.isNatural1);
    }

    // -------------------------------------------------------------------------
    // 2. Dice Presets (DicePreset, DicePresetStore)
    // -------------------------------------------------------------------------

    @Test
    public void dicePreset_constructorClampsBoundsSanitizesSidesAndEnforcesRollMode() {
        DicePreset lowClamped = new DicePreset("  ", "   ", 0, 7, -99, DndMath.RollMode.ADVANTAGE);
        assertFalse(lowClamped.id.isEmpty());
        assertEquals("Roll", lowClamped.name);
        assertEquals(DicePreset.MIN_COUNT, lowClamped.count);
        assertEquals(20, lowClamped.sides);
        assertEquals(DicePreset.MIN_MODIFIER, lowClamped.modifier);
        // After count=1 and invalid sides->20, this is a 1d20 preset so ADVANTAGE is preserved
        assertEquals(DndMath.RollMode.ADVANTAGE, lowClamped.rollMode);

        DicePreset highClamped = new DicePreset("p_high", "  Fireball  ", 42, 6, 99, DndMath.RollMode.ADVANTAGE);
        assertEquals("p_high", highClamped.id);
        assertEquals("Fireball", highClamped.name);
        assertEquals(DicePreset.MAX_COUNT, highClamped.count);
        assertEquals(6, highClamped.sides);
        assertEquals(DicePreset.MAX_MODIFIER, highClamped.modifier);
        assertEquals(DndMath.RollMode.NORMAL, highClamped.rollMode);

        // 2d20 forces NORMAL even though sides == 20
        DicePreset multiD20 = new DicePreset("p_2d20", "Double D20", 2, 20, 3, DndMath.RollMode.DISADVANTAGE);
        assertEquals(DndMath.RollMode.NORMAL, multiD20.rollMode);

        // 1d8 forces NORMAL even though count == 1
        DicePreset singleD8 = new DicePreset("p_1d8", "Longsword", 1, 8, 4, DndMath.RollMode.ADVANTAGE);
        assertEquals(DndMath.RollMode.NORMAL, singleD8.rollMode);

        // Factory method handles null rollMode
        DicePreset createdWithNullMode = DicePreset.create("", 1, 20, 2, null);
        assertEquals("Roll", createdWithNullMode.name);
        assertEquals(DndMath.RollMode.NORMAL, createdWithNullMode.rollMode);
        assertFalse(createdWithNullMode.id.isEmpty());

        // Supported die sizes preserved, unsupported default to 20
        for (int supported : DndMath.SUPPORTED_DICE) {
            assertEquals(supported, DicePreset.sanitizeSides(supported));
        }
        assertEquals(20, DicePreset.sanitizeSides(0));
        assertEquals(20, DicePreset.sanitizeSides(-4));
        assertEquals(20, DicePreset.sanitizeSides(3));
        assertEquals(20, DicePreset.sanitizeSides(50));
    }

    @Test
    public void dicePreset_formatExpressionAndDeterministicRoll() {
        DicePreset fireball = new DicePreset("p_fb", "Fireball", 4, 6, 2, DndMath.RollMode.NORMAL);
        assertEquals("4d6 + 2", fireball.formatExpression());
        DndMath.DiceResult fbResult = fireball.roll(new FixedDieRandom(6, 5, 4, 3));
        assertEquals("4d6 + 2", fbResult.expression);
        assertEquals("[6, 5, 4, 3] + 2", fbResult.breakdown);
        assertEquals(Arrays.asList(6, 5, 4, 3), fbResult.rolls);
        assertEquals(20, fbResult.total);
        assertFalse(fbResult.isNatural20);
        assertFalse(fbResult.isNatural1);

        DicePreset advAttack = new DicePreset("p_adv", "Reckless Attack", 1, 20, 7, DndMath.RollMode.ADVANTAGE);
        assertEquals("1d20 + 7 (Adv)", advAttack.formatExpression());
        DndMath.DiceResult advResult = advAttack.roll(new FixedDieRandom(4, 20));
        assertEquals("1d20 + 7 (Adv)", advResult.expression);
        assertEquals("[4, 20] -> 20 + 7", advResult.breakdown);
        assertEquals(Arrays.asList(4, 20), advResult.rolls);
        assertEquals(27, advResult.total);
        assertTrue(advResult.isNatural20);
        assertFalse(advResult.isNatural1);

        DicePreset disStealth = new DicePreset("p_dis", "Heavy Armor Stealth", 1, 20, -1, DndMath.RollMode.DISADVANTAGE);
        assertEquals("1d20 - 1 (Dis)", disStealth.formatExpression());
        DndMath.DiceResult disResult = disStealth.roll(new FixedDieRandom(17, 1));
        assertEquals("1d20 - 1 (Dis)", disResult.expression);
        assertEquals("[17, 1] -> 1 - 1", disResult.breakdown);
        assertEquals(Arrays.asList(17, 1), disResult.rolls);
        assertEquals(0, disResult.total);
        assertTrue(disResult.isNatural1);
        assertFalse(disResult.isNatural20);

        DicePreset normalD20 = new DicePreset("p_norm", "Initiative", 1, 20, 3, DndMath.RollMode.NORMAL);
        assertEquals("1d20 + 3", normalD20.formatExpression());
        DndMath.DiceResult normResult = normalD20.roll(new FixedDieRandom(11));
        assertEquals("1d20 + 3", normResult.expression);
        assertEquals("[11] + 3", normResult.breakdown);
        assertEquals(Collections.singletonList(11), normResult.rolls);
        assertEquals(14, normResult.total);
    }

    @Test
    public void dicePresetStore_serializeDeserializeRoundTripPreservesOrderSpecialCharsAndModes() {
        List<DicePreset> original = Arrays.asList(
                new DicePreset("id_unicode", "Épée d'Éclair ⚔️ ドラゴン", 1, 20, 8, DndMath.RollMode.ADVANTAGE),
                new DicePreset("id|pipe", "Line1\nLine2 | Boss +100% & More!", 6, 8, -3, DndMath.RollMode.NORMAL),
                new DicePreset("id_dis", "Cursed Save = (50/50)", 1, 20, 0, DndMath.RollMode.DISADVANTAGE),
                new DicePreset("id_d100", "Wild Magic Surge", 1, 100, 0, DndMath.RollMode.NORMAL)
        );

        String serialized = DicePresetStore.serialize(original);
        List<DicePreset> restored = DicePresetStore.deserialize(serialized);

        assertEquals(original, restored);
        assertEquals(4, restored.size());
        assertEquals("Épée d'Éclair ⚔️ ドラゴン", restored.get(0).name);
        assertEquals(DndMath.RollMode.ADVANTAGE, restored.get(0).rollMode);
        assertEquals("id|pipe", restored.get(1).id);
        assertEquals("Line1\nLine2 | Boss +100% & More!", restored.get(1).name);
        assertEquals(DndMath.RollMode.DISADVANTAGE, restored.get(2).rollMode);

        // Empty list round-trip
        String emptySerialized = DicePresetStore.serialize(Collections.emptyList());
        assertEquals(Collections.emptyList(), DicePresetStore.deserialize(emptySerialized));
    }

    @Test
    public void dicePresetStore_deserializeSafelyIgnoresNullBlankWrongVersionAndMalformedLines() {
        assertTrue(DicePresetStore.deserialize(null).isEmpty());
        assertTrue(DicePresetStore.deserialize("").isEmpty());
        assertTrue(DicePresetStore.deserialize("   \n\t\n  ").isEmpty());
        assertTrue(DicePresetStore.deserialize("v2\nid1|Attack|1|20|5|NORMAL").isEmpty());
        assertTrue(DicePresetStore.deserialize("not_a_version_header").isEmpty());

        String mixedPayload = String.join("\n",
                "v1",
                "",
                "valid_1|Sneak+Attack|3|6|4|NORMAL",
                "too_few|columns|1|20|0",
                "too|many|columns|1|20|0|NORMAL",
                "bad_int|Bad+Count|NaN|20|0|NORMAL",
                "bad_encoding|%ZZInvalid|1|20|0|NORMAL",
                "unknown_mode|Fallback+Mode|1|20|2|SUPER_ADVANTAGE",
                "   ",
                "valid_2|Saving+Throw|1|20|-1|DISADVANTAGE"
        );

        List<DicePreset> parsed = DicePresetStore.deserialize(mixedPayload);
        assertEquals(3, parsed.size());

        assertEquals("valid_1", parsed.get(0).id);
        assertEquals("Sneak Attack", parsed.get(0).name);
        assertEquals(3, parsed.get(0).count);
        assertEquals(6, parsed.get(0).sides);
        assertEquals(4, parsed.get(0).modifier);
        assertEquals(DndMath.RollMode.NORMAL, parsed.get(0).rollMode);

        assertEquals("unknown_mode", parsed.get(1).id);
        assertEquals("Fallback Mode", parsed.get(1).name);
        assertEquals(DndMath.RollMode.NORMAL, parsed.get(1).rollMode);

        assertEquals("valid_2", parsed.get(2).id);
        assertEquals("Saving Throw", parsed.get(2).name);
        assertEquals(-1, parsed.get(2).modifier);
        assertEquals(DndMath.RollMode.DISADVANTAGE, parsed.get(2).rollMode);
    }

    @Test
    public void dicePresetStore_defaultPresetsReturnsThreeValidStarterPresets() {
        List<DicePreset> defaults = DicePresetStore.defaultPresets();
        assertNotNull(defaults);
        assertEquals(3, defaults.size());

        for (DicePreset preset : defaults) {
            assertFalse(preset.id.isEmpty());
            assertFalse(preset.name.isEmpty());
            assertTrue(preset.count >= DicePreset.MIN_COUNT && preset.count <= DicePreset.MAX_COUNT);
            assertEquals(preset.sides, DicePreset.sanitizeSides(preset.sides));
            assertTrue(preset.modifier >= DicePreset.MIN_MODIFIER && preset.modifier <= DicePreset.MAX_MODIFIER);
        }

        assertEquals("Attack Roll", defaults.get(0).name);
        assertEquals("1d20 + 5", defaults.get(0).formatExpression());
        assertEquals("Fireball", defaults.get(1).name);
        assertEquals("8d6", defaults.get(1).formatExpression());
        assertEquals("Healing Word", defaults.get(2).name);
        assertEquals("1d4 + 3", defaults.get(2).formatExpression());
    }

    // -------------------------------------------------------------------------
    // 3. Concentration Rules (ConcentrationState)
    // -------------------------------------------------------------------------

    @Test
    public void concentrationState_emptyOfTrimmingIsActiveAndEquality() {
        ConcentrationState empty = ConcentrationState.empty();
        assertEquals("", empty.activeSpellName);
        assertFalse(empty.isActive());

        assertEquals(empty, ConcentrationState.of(null));
        assertEquals(empty, ConcentrationState.of(""));
        assertEquals(empty, ConcentrationState.of("   \t\n  "));
        assertFalse(ConcentrationState.of("   ").isActive());

        ConcentrationState bless = ConcentrationState.of("Bless");
        ConcentrationState blessPadded = ConcentrationState.of("  Bless\t ");
        ConcentrationState haste = ConcentrationState.of("Haste");

        assertTrue(bless.isActive());
        assertEquals("Bless", bless.activeSpellName);
        assertEquals("Bless", blessPadded.activeSpellName);

        assertEquals(bless, bless);
        assertEquals(bless, blessPadded);
        assertEquals(bless.hashCode(), blessPadded.hashCode());
        assertNotEquals(bless, haste);
        assertNotEquals(bless, empty);
        assertNotEquals(bless, null);
        assertNotEquals(bless, "Bless");
    }

    @Test
    public void concentrationState_concentrationCheckDcFollows5eFormula() {
        assertEquals(0, ConcentrationState.concentrationCheckDc(-10));
        assertEquals(0, ConcentrationState.concentrationCheckDc(-1));
        assertEquals(0, ConcentrationState.concentrationCheckDc(0));

        assertEquals(10, ConcentrationState.concentrationCheckDc(1));
        assertEquals(10, ConcentrationState.concentrationCheckDc(10));
        assertEquals(10, ConcentrationState.concentrationCheckDc(20));
        assertEquals(10, ConcentrationState.concentrationCheckDc(21));

        assertEquals(11, ConcentrationState.concentrationCheckDc(22));
        assertEquals(11, ConcentrationState.concentrationCheckDc(23));
        assertEquals(15, ConcentrationState.concentrationCheckDc(30));
        assertEquals(22, ConcentrationState.concentrationCheckDc(45));
    }

    @Test
    public void concentrationState_requiresConcentrationParsesDurationStrings() {
        assertTrue(ConcentrationState.requiresConcentration("Concentration, up to 1 minute"));
        assertTrue(ConcentrationState.requiresConcentration("concentration, up to 10 minutes"));
        assertTrue(ConcentrationState.requiresConcentration("Conc., up to 1 hour"));
        assertTrue(ConcentrationState.requiresConcentration("  CONCENTRATION, up to 8 hours  "));

        assertFalse(ConcentrationState.requiresConcentration("Instantaneous"));
        assertFalse(ConcentrationState.requiresConcentration("1 minute"));
        assertFalse(ConcentrationState.requiresConcentration("Up to 1 hour"));
        assertFalse(ConcentrationState.requiresConcentration(""));
        assertFalse(ConcentrationState.requiresConcentration("   "));
        assertFalse(ConcentrationState.requiresConcentration(null));
    }

    // -------------------------------------------------------------------------
    // 4. Guided Level-Up (LevelUpCalculator)
    // -------------------------------------------------------------------------

    @Test
    public void levelUpCalculator_canLevelUpFixedAverageAndSingleLevelHpGain() {
        assertTrue(LevelUpCalculator.canLevelUp(1));
        assertTrue(LevelUpCalculator.canLevelUp(19));
        assertFalse(LevelUpCalculator.canLevelUp(20));
        assertFalse(LevelUpCalculator.canLevelUp(25));

        assertEquals(4, LevelUpCalculator.fixedAverageHpRoll(6));
        assertEquals(5, LevelUpCalculator.fixedAverageHpRoll(8));
        assertEquals(6, LevelUpCalculator.fixedAverageHpRoll(10));
        assertEquals(7, LevelUpCalculator.fixedAverageHpRoll(12));
        assertEquals(5, LevelUpCalculator.fixedAverageHpRoll(4));
        assertEquals(5, LevelUpCalculator.fixedAverageHpRoll(20));
        assertEquals(5, LevelUpCalculator.fixedAverageHpRoll(-1));

        assertEquals(8, LevelUpCalculator.computeSingleLevelHpGain(6, 2));
        assertEquals(5, LevelUpCalculator.computeSingleLevelHpGain(5, 0));
        assertEquals(4, LevelUpCalculator.computeSingleLevelHpGain(6, -2));
        // Minimum 1 HP per level even with harsh negative CON modifier
        assertEquals(1, LevelUpCalculator.computeSingleLevelHpGain(1, -3));
        assertEquals(1, LevelUpCalculator.computeSingleLevelHpGain(3, -3));
        assertEquals(1, LevelUpCalculator.computeSingleLevelHpGain(2, -5));
        assertEquals(1, LevelUpCalculator.computeSingleLevelHpGain(0, -2));
    }

    @Test
    public void levelUpCalculator_isAsiLevelMatchesStandard5eMilestones() {
        assertTrue(LevelUpCalculator.isAsiLevel(4));
        assertTrue(LevelUpCalculator.isAsiLevel(8));
        assertTrue(LevelUpCalculator.isAsiLevel(12));
        assertTrue(LevelUpCalculator.isAsiLevel(16));
        assertTrue(LevelUpCalculator.isAsiLevel(19));

        int[] nonAsiLevels = {0, 1, 2, 3, 5, 6, 7, 9, 10, 11, 13, 14, 15, 17, 18, 20, 21};
        for (int level : nonAsiLevels) {
            assertFalse("Expected level " + level + " not to be an ASI level",
                    LevelUpCalculator.isAsiLevel(level));
        }
    }

    @Test
    public void levelUpCalculator_standardLevel4To5UpdatesCoreStatsAndHpExactly() {
        CharacterEntity hero = createCharacter(4, 34, 21, 16, 12, 14, 10, 12, 10);
        // Deterministic rolled d10 = 8; CON 14 (+2) => +10 HP
        int rolledHp = DndMath.rollDice(1, 10, 0, new FixedDieRandom(8)).total;

        LevelUpCalculator.LevelUpPlan plan = LevelUpCalculator.buildPlan(hero, 10, rolledHp, null, null);
        assertEquals(4, plan.oldLevel);
        assertEquals(5, plan.newLevel);
        assertEquals(10, plan.hitDieSides);
        assertEquals(8, plan.hpRoll);
        assertEquals(2, plan.conModifier);
        assertEquals(0, plan.retroactiveConHp);
        assertEquals(10, plan.totalHpGain);
        assertEquals(34, plan.oldMaxHp);
        assertEquals(44, plan.newMaxHp);
        assertEquals(31, plan.newCurrentHp);
        assertEquals(2, plan.oldProficiencyBonus);
        assertEquals(3, plan.newProficiencyBonus);
        assertEquals(4, plan.oldHitDiceTotal);
        assertEquals(5, plan.newHitDiceTotal);
        assertEquals(1, plan.newInitiative);

        plan.applyTo(hero);
        assertEquals(5, hero.level);
        assertEquals(3, hero.proficiencyBonus);
        assertEquals(5, hero.hitDiceTotal);
        assertEquals(44, hero.maxHp);
        assertEquals(31, hero.currentHp);
        assertEquals(1, hero.initiative);
    }

    @Test
    public void levelUpCalculator_asiPlusTwoAndPlusOnePlusOneClampAt30() {
        // +2 to single ability ("WIS", "WIS")
        CharacterEntity cleric = createCharacter(3, 24, 24, 10, 12, 14, 10, 16, 12);
        LevelUpCalculator.LevelUpPlan wisPlan = LevelUpCalculator.buildPlan(cleric, 8, 5, "WIS", "WIS");
        assertEquals(18, wisPlan.newWisdom);
        assertEquals(10, wisPlan.newStrength);
        wisPlan.applyTo(cleric);
        assertEquals(18, cleric.wisdom);

        // +1 / +1 to two abilities ("STR", "DEX")
        CharacterEntity ranger = createCharacter(7, 55, 50, 15, 13, 14, 10, 14, 10);
        LevelUpCalculator.LevelUpPlan strDexPlan = LevelUpCalculator.buildPlan(ranger, 10, 6, "STR", "DEX");
        assertEquals(16, strDexPlan.newStrength);
        assertEquals(14, strDexPlan.newDexterity);
        assertEquals(14, strDexPlan.newConstitution);
        strDexPlan.applyTo(ranger);
        assertEquals(16, ranger.strength);
        assertEquals(14, ranger.dexterity);

        // Clamping at 30 for +2 on 29 and +1/+1 on 30/29
        CharacterEntity demigod = createCharacter(18, 180, 180, 30, 29, 16, 10, 29, 10);
        LevelUpCalculator.LevelUpPlan wisCapPlan = LevelUpCalculator.buildPlan(demigod, 10, 6, "WIS", "WIS");
        assertEquals(LevelUpCalculator.MAX_ABILITY_SCORE, wisCapPlan.newWisdom);
        wisCapPlan.applyTo(demigod);
        assertEquals(30, demigod.wisdom);

        LevelUpCalculator.LevelUpPlan strDexCapPlan = LevelUpCalculator.buildPlan(demigod, 10, 6, "STR", "DEX");
        assertEquals(LevelUpCalculator.MAX_ABILITY_SCORE, strDexCapPlan.newStrength);
        assertEquals(LevelUpCalculator.MAX_ABILITY_SCORE, strDexCapPlan.newDexterity);
    }

    @Test
    public void levelUpCalculator_retroactiveConHpGainAppliesForPriorLevels() {
        // Level 3 -> 4 raising CON from 13 (+1) to 14 (+2)
        CharacterEntity hero = createCharacter(3, 25, 19, 14, 12, 13, 10, 10, 10);
        int hpRoll = LevelUpCalculator.fixedAverageHpRoll(8); // 5

        LevelUpCalculator.LevelUpPlan plan = LevelUpCalculator.buildPlan(hero, 8, hpRoll, "CON", "STR");
        int expectedSingleLevelGain = LevelUpCalculator.computeSingleLevelHpGain(hpRoll, 2); // 5 + 2 = 7
        int expectedRetroactive = 1 * 3; // +1 CON mod * 3 prior levels = 3
        int expectedTotalGain = expectedSingleLevelGain + expectedRetroactive; // 10

        assertEquals(14, plan.newConstitution);
        assertEquals(15, plan.newStrength);
        assertEquals(2, plan.conModifier);
        assertEquals(expectedRetroactive, plan.retroactiveConHp);
        assertEquals(expectedTotalGain, plan.totalHpGain);
        assertEquals(25 + expectedTotalGain, plan.newMaxHp);
        assertEquals(19 + expectedTotalGain, plan.newCurrentHp);

        plan.applyTo(hero);
        assertEquals(4, hero.level);
        assertEquals(14, hero.constitution);
        assertEquals(35, hero.maxHp);
        assertEquals(29, hero.currentHp);
    }

    @Test
    public void levelUpCalculator_dexModifierIncreaseAdjustsInitiativeByMatchingDelta() {
        // Starting initiative includes a custom +5 feat bonus on top of DEX 13 (+1) => 6
        CharacterEntity rogue = createCharacter(3, 22, 22, 10, 13, 12, 12, 10, 14);
        rogue.initiative = 6;

        // Raising DEX 13 (+1) -> 14 (+2) adds +1 to initiative (6 -> 7)
        LevelUpCalculator.LevelUpPlan plusOneMod = LevelUpCalculator.buildPlan(rogue, 8, 5, "DEX", "INT");
        assertEquals(14, plusOneMod.newDexterity);
        assertEquals(13, plusOneMod.newIntelligence);
        assertEquals(7, plusOneMod.newInitiative);
        plusOneMod.applyTo(rogue);
        assertEquals(14, rogue.dexterity);
        assertEquals(7, rogue.initiative);

        // Raising DEX 14 (+2) -> 15 (+2) causes no modifier delta, initiative stays 7
        LevelUpCalculator.LevelUpPlan zeroDelta = LevelUpCalculator.buildPlan(rogue, 8, 5, "DEX", "CHA");
        assertEquals(15, zeroDelta.newDexterity);
        assertEquals(15, zeroDelta.newCharisma);
        assertEquals(7, zeroDelta.newInitiative);
    }

    @Test
    public void levelUpCalculator_clampsMaxHpAt999AndLevelAt20() {
        CharacterEntity titan = createCharacter(19, 995, 990, 20, 14, 16, 10, 10, 10);
        // Roll 12 on d12 + CON +3 = 15 raw gain, clamped by MAX_HP 999 -> actual gain 4
        LevelUpCalculator.LevelUpPlan planTo20 = LevelUpCalculator.buildPlan(titan, 12, 12, null, null);
        assertEquals(19, planTo20.oldLevel);
        assertEquals(20, planTo20.newLevel);
        assertEquals(6, planTo20.newProficiencyBonus);
        assertEquals(20, planTo20.newHitDiceTotal);
        assertEquals(LevelUpCalculator.MAX_HP, planTo20.newMaxHp);
        assertEquals(4, planTo20.totalHpGain);
        assertEquals(994, planTo20.newCurrentHp);

        planTo20.applyTo(titan);
        assertEquals(20, titan.level);
        assertEquals(999, titan.maxHp);
        assertEquals(994, titan.currentHp);

        // Building another plan at level 20 still clamps level at 20 and maxHp at 999
        LevelUpCalculator.LevelUpPlan cappedPlan = LevelUpCalculator.buildPlan(titan, 12, 99, null, null);
        assertEquals(20, cappedPlan.oldLevel);
        assertEquals(LevelUpCalculator.MAX_LEVEL, cappedPlan.newLevel);
        assertEquals(12, cappedPlan.hpRoll);
        assertEquals(LevelUpCalculator.MAX_HP, cappedPlan.newMaxHp);
        assertEquals(0, cappedPlan.totalHpGain);
        assertEquals(994, cappedPlan.newCurrentHp);
    }

    // -------------------------------------------------------------------------
    // 5. Spellbook One-Tap Cast Slot Eligibility & Upcasting
    // -------------------------------------------------------------------------

    @Test
    public void availableSlotLevelsForSpell_handlesCantripsUpcastingAndExhaustedSlots() {
        CharacterEntity cleric = createCharacter(5, 38, 38, 14, 12, 14, 8, 18, 13);
        cleric.spellSlotsMax = "4,3,2,0,0,0,0,0,0";
        cleric.spellSlotsUsed = "4,1,0,0,0,0,0,0,0";

        // Cantrips require no spell slots
        assertTrue(SpellbookViewModel.availableSlotLevelsForSpell(cleric, 0).isEmpty());
        assertTrue(SpellbookViewModel.availableSlotLevelsForSpell(cleric, -1).isEmpty());

        // Level 1 slots exhausted -> can still upcast with Level 2 or Level 3
        assertEquals(Arrays.asList(2, 3), SpellbookViewModel.availableSlotLevelsForSpell(cleric, 1));

        // Level 3 spell -> only Level 3 slot available
        assertEquals(Collections.singletonList(3), SpellbookViewModel.availableSlotLevelsForSpell(cleric, 3));

        // Level 4 spell -> no slots available
        assertTrue(SpellbookViewModel.availableSlotLevelsForSpell(cleric, 4).isEmpty());
        assertTrue(SpellbookViewModel.availableSlotLevelsForSpell(cleric, 10).isEmpty());
    }
}
