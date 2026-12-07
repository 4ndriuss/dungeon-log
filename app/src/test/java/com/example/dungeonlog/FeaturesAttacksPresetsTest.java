package com.example.dungeonlog;

import com.example.dungeonlog.data.character.AttackStore;
import com.example.dungeonlog.data.character.CharacterAttack;
import com.example.dungeonlog.data.combat.ClassFeatureCounter;
import com.example.dungeonlog.data.combat.ClassFeatureStore;
import com.example.dungeonlog.data.combat.EncounterPreset;
import com.example.dungeonlog.data.combat.EncounterPresetStore;
import com.example.dungeonlog.data.combat.InitiativeCombatant;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.utils.DndMath;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Deterministic JVM unit tests covering:
 * 1) Class Feature Counters & Short/Long Rest auto-recharge
 * 2) Character Sheet Attacks, Critical Hit damage doubling & Spellcasting DC/Attack
 * 3) Saved DM Encounter Presets & serialization
 */
public class FeaturesAttacksPresetsTest {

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

    private static CharacterEntity createHero(
            String cls, int level, int str, int dex, int con, int intel, int wis, int cha
    ) {
        CharacterEntity c = new CharacterEntity("Hero", "Human", cls, "Soldier", level, 30, 30, 16);
        c.proficiencyBonus = DndMath.proficiencyBonusForLevel(level);
        c.strength = str;
        c.dexterity = dex;
        c.constitution = con;
        c.intelligence = intel;
        c.wisdom = wis;
        c.charisma = cha;
        return c;
    }

    // -------------------------------------------------------------------------
    // 1. Class Feature Counters & Rest Recharge
    // -------------------------------------------------------------------------

    @Test
    public void classFeatureCounter_clampsAndStepsCorrectly() {
        ClassFeatureCounter clamped = new ClassFeatureCounter(" ", "  ", 250, 999, ClassFeatureCounter.ResetType.SHORT_REST);
        assertEquals("Feature", clamped.name);
        assertEquals(99, clamped.maxUses);
        assertEquals(99, clamped.remainingUses);

        ClassFeatureCounter c = ClassFeatureCounter.create("Channel Divinity", 2, ClassFeatureCounter.ResetType.SHORT_REST);
        assertEquals(2, c.remainingUses);
        assertFalse(c.needsRecharge());

        c = c.useOne();
        assertEquals(1, c.remainingUses);
        assertTrue(c.needsRecharge());

        c = c.useOne().useOne(); // clamps at 0
        assertEquals(0, c.remainingUses);

        c = c.recoverOne();
        assertEquals(1, c.remainingUses);

        c = c.resetToMax();
        assertEquals(2, c.remainingUses);
    }

    @Test
    public void classFeatureStore_shortAndLongRestRechargeRules() {
        ClassFeatureCounter shortRestSpent = new ClassFeatureCounter("s1", "Action Surge", 1, 0, ClassFeatureCounter.ResetType.SHORT_REST);
        ClassFeatureCounter shortRestFull = new ClassFeatureCounter("s2", "Second Wind", 1, 1, ClassFeatureCounter.ResetType.SHORT_REST);
        ClassFeatureCounter longRestSpent = new ClassFeatureCounter("l1", "Rage", 3, 1, ClassFeatureCounter.ResetType.LONG_REST);
        ClassFeatureCounter manualSpent = new ClassFeatureCounter("m1", "Inspiration", 1, 0, ClassFeatureCounter.ResetType.MANUAL);

        List<ClassFeatureCounter> list = Arrays.asList(shortRestSpent, shortRestFull, longRestSpent, manualSpent);

        // Short Rest recharges ONLY spent SHORT_REST features
        ClassFeatureStore.RechargeResult sr = ClassFeatureStore.rechargeForShortRest(list);
        assertEquals(1, sr.rechargedCount);
        assertEquals(1, sr.updated.get(0).remainingUses);
        assertEquals(1, sr.updated.get(1).remainingUses);
        assertEquals(1, sr.updated.get(2).remainingUses);
        assertEquals(0, sr.updated.get(3).remainingUses);

        // Long Rest recharges spent SHORT_REST + LONG_REST features, leaving MANUAL untouched
        ClassFeatureStore.RechargeResult lr = ClassFeatureStore.rechargeForLongRest(list);
        assertEquals(2, lr.rechargedCount);
        assertEquals(1, lr.updated.get(0).remainingUses);
        assertEquals(1, lr.updated.get(1).remainingUses);
        assertEquals(3, lr.updated.get(2).remainingUses);
        assertEquals(0, lr.updated.get(3).remainingUses);
    }

    @Test
    public void classFeatureCounter_suggestedDefaultsScaleWithClassAndLevel() {
        List<ClassFeatureCounter> cleric5 = ClassFeatureCounter.suggestedDefaultsForClass("Cleric", 5);
        assertEquals(1, cleric5.size());
        assertEquals("Channel Divinity", cleric5.get(0).name);
        assertEquals(1, cleric5.get(0).maxUses);
        assertEquals(ClassFeatureCounter.ResetType.SHORT_REST, cleric5.get(0).resetType);

        List<ClassFeatureCounter> cleric6 = ClassFeatureCounter.suggestedDefaultsForClass("Cleric", 6);
        assertEquals(2, cleric6.get(0).maxUses);

        List<ClassFeatureCounter> fighter17 = ClassFeatureCounter.suggestedDefaultsForClass("Fighter", 17);
        assertEquals(2, fighter17.size());
        assertEquals("Action Surge", fighter17.get(1).name);
        assertEquals(2, fighter17.get(1).maxUses);

        List<ClassFeatureCounter> bard3 = ClassFeatureCounter.suggestedDefaultsForClass("Bard", 3);
        assertEquals(ClassFeatureCounter.ResetType.LONG_REST, bard3.get(0).resetType);
        List<ClassFeatureCounter> bard5 = ClassFeatureCounter.suggestedDefaultsForClass("Bard", 5);
        assertEquals(ClassFeatureCounter.ResetType.SHORT_REST, bard5.get(0).resetType);

        List<ClassFeatureCounter> monk7 = ClassFeatureCounter.suggestedDefaultsForClass("Monk", 7);
        assertEquals(7, monk7.get(0).maxUses);

        assertTrue(ClassFeatureCounter.suggestedDefaultsForClass("Custom Class", 5).isEmpty());
        assertTrue(ClassFeatureCounter.suggestedDefaultsForClass(null, 5).isEmpty());
    }

    @Test
    public void classFeatureStore_serializeDeserializeRoundTripAndMalformedSafety() {
        List<ClassFeatureCounter> original = Arrays.asList(
                new ClassFeatureCounter("id1", "Channel | Divinity ★", 2, 1, ClassFeatureCounter.ResetType.SHORT_REST),
                new ClassFeatureCounter("id2", "Arcane Recovery", 1, 0, ClassFeatureCounter.ResetType.LONG_REST),
                new ClassFeatureCounter("id3", "Luck Points", 3, 2, ClassFeatureCounter.ResetType.MANUAL)
        );

        String raw = ClassFeatureStore.serialize(original);
        List<ClassFeatureCounter> parsed = ClassFeatureStore.deserialize(raw);
        assertEquals(original, parsed);

        assertTrue(ClassFeatureStore.deserialize(null).isEmpty());
        assertTrue(ClassFeatureStore.deserialize("").isEmpty());
        assertTrue(ClassFeatureStore.deserialize("v99\nbad|line").isEmpty());

        List<ClassFeatureCounter> partial = ClassFeatureStore.deserialize(
                "v1\nvalid|Rage|3|2|LONG_REST\ncorrupt|only|three\nbadnum|X|abc|1|MANUAL"
        );
        assertEquals(1, partial.size());
        assertEquals("Rage", partial.get(0).name);
    }

    // -------------------------------------------------------------------------
    // 2. Character Attacks & Spellcasting
    // -------------------------------------------------------------------------

    @Test
    public void characterAttack_attackAndCritDamageRules() {
        CharacterAttack mace = new CharacterAttack("a1", "Warhammer", 6, 1, 8, 3, "Bludgeoning");
        assertEquals("1d8 + 3", mace.formatDamageExpression());

        // Advantage attack with [4, 20] keeps 20 -> Natural 20, total 26
        DndMath.DiceResult hit = mace.rollAttack(DndMath.RollMode.ADVANTAGE, new FixedDieRandom(4, 20));
        assertEquals(26, hit.total);
        assertTrue(hit.isNatural20);
        assertFalse(hit.isNatural1);

        // Normal damage: 1d8 + 3 with roll [5] => 8
        DndMath.DiceResult normalDmg = mace.rollDamage(false, new FixedDieRandom(5));
        assertEquals("1d8 + 3", normalDmg.expression);
        assertEquals(8, normalDmg.total);

        // Critical damage: doubles dice to 2d8 + 3 (bonus added ONCE) with rolls [5, 7] => 15
        DndMath.DiceResult critDmg = mace.rollDamage(true, new FixedDieRandom(5, 7));
        assertEquals("2d8 + 3", critDmg.expression);
        assertEquals(Arrays.asList(5, 7), critDmg.rolls);
        assertEquals(15, critDmg.total);
    }

    @Test
    public void characterAttack_clampsBoundsAndComputesSpellcastingStats() {
        CharacterAttack clamped = new CharacterAttack("", " ", 99, 0, 7, -50, null);
        assertEquals("Attack", clamped.name);
        assertEquals(25, clamped.attackBonus);
        assertEquals(1, clamped.damageCount);
        assertEquals(8, clamped.damageSides);
        assertEquals(-10, clamped.damageBonus);
        assertEquals("", clamped.damageType);

        // Level 5 Cleric: prof +3, WIS 18 (+4) => Save DC 15, Spell Attack +7
        CharacterEntity cleric = createHero("Cleric", 5, 14, 12, 14, 10, 18, 13);
        CharacterAttack.SpellcastingStats clericStats = CharacterAttack.computeSpellcastingStats(cleric);
        assertNotNull(clericStats);
        assertEquals("WIS", clericStats.abilityKey);
        assertEquals(15, clericStats.spellSaveDc);
        assertEquals(7, clericStats.spellAttackBonus);

        // Level 5 Wizard: prof +3, INT 16 (+3) => Save DC 14, Spell Attack +6
        CharacterEntity wizard = createHero("Wizard", 5, 8, 14, 12, 16, 10, 10);
        CharacterAttack.SpellcastingStats wizardStats = CharacterAttack.computeSpellcastingStats(wizard);
        assertNotNull(wizardStats);
        assertEquals("INT", wizardStats.abilityKey);
        assertEquals(14, wizardStats.spellSaveDc);
        assertEquals(6, wizardStats.spellAttackBonus);

        // Pure Fighter with no spell slots => null
        CharacterEntity fighter = createHero("Fighter", 5, 18, 14, 16, 10, 10, 10);
        assertNull(CharacterAttack.computeSpellcastingStats(fighter));

        // Eldritch Knight Fighter with slots + INT 16 => INT spellcasting stats
        fighter.intelligence = 16;
        fighter.spellSlotsMax = "3,0,0,0,0,0,0,0,0";
        CharacterAttack.SpellcastingStats ekStats = CharacterAttack.computeSpellcastingStats(fighter);
        assertNotNull(ekStats);
        assertEquals("INT", ekStats.abilityKey);
        assertEquals(14, ekStats.spellSaveDc);
    }

    @Test
    public void characterAttack_defaultsAndStoreRoundTrip() {
        CharacterEntity wizard11 = createHero("Wizard", 11, 8, 14, 12, 20, 10, 10);
        List<CharacterAttack> wizDefaults = CharacterAttack.suggestedDefaultsForCharacter(wizard11);
        assertEquals(2, wizDefaults.size());
        assertEquals("Fire Bolt", wizDefaults.get(0).name);
        assertEquals(3, wizDefaults.get(0).damageCount); // Level 11 cantrip = 3d10

        List<CharacterAttack> attacks = Arrays.asList(
                new CharacterAttack("k1", "Longsword +1 | Flame", 8, 1, 8, 5, "Slashing"),
                new CharacterAttack("k2", "Sacred Flame", 7, 2, 8, 0, "Radiant")
        );
        String raw = AttackStore.serialize(attacks);
        assertEquals(attacks, AttackStore.deserialize(raw));
        assertTrue(AttackStore.deserialize(null).isEmpty());
        assertTrue(AttackStore.deserialize("v1\nbroken|line").isEmpty());
    }

    // -------------------------------------------------------------------------
    // 3. Saved Encounter Presets
    // -------------------------------------------------------------------------

    @Test
    public void encounterPreset_fromCombatantsExcludesHeroAndRollsInitiative() {
        InitiativeCombatant hero = InitiativeCombatant.createForCharacter(1, "Lyra", 15, 1, 34, 38, 18);
        InitiativeCombatant goblin = InitiativeCombatant.createNpc("Goblin", 12, 2, 7, 15, false);
        InitiativeCombatant ally = InitiativeCombatant.createNpc("Town Guard", 11, 1, 11, 16, true);

        EncounterPreset preset = EncounterPreset.fromCombatants(
                "Roadside Skirmish",
                Arrays.asList(hero, goblin, ally)
        );
        assertEquals("Roadside Skirmish", preset.name);
        assertEquals(2, preset.members.size());
        assertEquals("Goblin", preset.members.get(0).name);
        assertFalse(preset.members.get(0).isAlly);
        assertEquals("Town Guard", preset.members.get(1).name);
        assertTrue(preset.members.get(1).isAlly);

        List<InitiativeCombatant> spawned = preset.rollIntoCombatants(new FixedDieRandom(14, 9));
        assertEquals(2, spawned.size());
        assertEquals(16, spawned.get(0).initiativeScore); // 14 + 2
        assertEquals(7, spawned.get(0).maxHp);
        assertEquals(15, spawned.get(0).armorClass);
        assertEquals(10, spawned.get(1).initiativeScore); // 9 + 1
        assertTrue(spawned.get(1).isPlayer); // Ally faction preserved
    }

    @Test
    public void encounterPreset_summaryAndSerializationRoundTrip() {
        List<EncounterPreset> defaults = EncounterPreset.defaultPresets();
        assertEquals(2, defaults.size());
        assertEquals("Goblin Ambush", defaults.get(0).name);
        assertEquals("Goblin Boss, Goblin Scout 1, Goblin Scout 2", defaults.get(0).formatMemberSummary());

        EncounterPreset large = new EncounterPreset(
                "enc_big",
                "Dragon's Lair | Phase 2",
                Arrays.asList(
                        new EncounterPreset.Member("Young Red Dragon", 0, 178, 18, false),
                        new EncounterPreset.Member("Kobold 1", 2, 5, 12, false),
                        new EncounterPreset.Member("Kobold 2", 2, 5, 12, false),
                        new EncounterPreset.Member("Kobold 3", 2, 5, 12, false),
                        new EncounterPreset.Member("Captured Knight", 1, 24, 18, true)
                )
        );
        assertEquals("Young Red Dragon, Kobold 1, Kobold 2 +2", large.formatMemberSummary());

        List<EncounterPreset> saved = Arrays.asList(large, defaults.get(0));
        String serialized = EncounterPresetStore.serialize(saved);
        List<EncounterPreset> restored = EncounterPresetStore.deserialize(serialized);
        assertEquals(saved, restored);

        assertTrue(EncounterPresetStore.deserialize(null).isEmpty());
        assertTrue(EncounterPresetStore.deserialize("v2\nP|a|b").isEmpty());
        // Preset with zero members is skipped safely
        assertTrue(EncounterPresetStore.deserialize("v1\nP|empty|No Members").isEmpty());
    }
}
