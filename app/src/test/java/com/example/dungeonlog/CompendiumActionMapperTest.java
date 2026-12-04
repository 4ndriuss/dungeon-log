package com.example.dungeonlog;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

import com.example.dungeonlog.data.combat.InitiativeCombatant;
import com.example.dungeonlog.data.compendium.CompendiumEntry;
import com.example.dungeonlog.data.entity.ItemEntity;
import com.example.dungeonlog.data.entity.SpellEntity;
import com.example.dungeonlog.ui.compendium.CompendiumActionMapper;

import org.junit.Test;

public class CompendiumActionMapperTest {

    @Test
    public void toItemEntity_mapsNormalPayload() {
        CompendiumEntry.ItemActionPayload payload = new CompendiumEntry.ItemActionPayload(
                "  Longsword  ",
                3.0,
                "  Versatile (1d10) slashing weapon.  "
        );

        ItemEntity item = CompendiumActionMapper.toItemEntity(7, payload);

        assertEquals(7, item.characterId);
        assertEquals("Longsword", item.name);
        assertEquals(1, item.quantity);
        assertEquals(3.0, item.weight, 0.0001);
        assertFalse(item.equipped);
        assertEquals("Versatile (1d10) slashing weapon.", item.description);
    }

    @Test
    public void toItemEntity_clampsNegativeAndNonFiniteWeights() {
        CompendiumEntry.ItemActionPayload negativeWeight =
                new CompendiumEntry.ItemActionPayload("Dart", -2.5, "Light");
        assertEquals(0.0, CompendiumActionMapper.toItemEntity(1, negativeWeight).weight, 0.0);

        CompendiumEntry.ItemActionPayload nanWeight =
                new CompendiumEntry.ItemActionPayload("Feather", Double.NaN, "");
        assertEquals(0.0, CompendiumActionMapper.toItemEntity(1, nanWeight).weight, 0.0);

        CompendiumEntry.ItemActionPayload infWeight =
                new CompendiumEntry.ItemActionPayload("Orb", Double.POSITIVE_INFINITY, "");
        assertEquals(0.0, CompendiumActionMapper.toItemEntity(1, infWeight).weight, 0.0);
    }

    @Test
    public void toItemEntity_handlesWhitespaceAndNullPayload() {
        CompendiumEntry.ItemActionPayload blankFields =
                new CompendiumEntry.ItemActionPayload("   ", 0.0, "\t\n ");

        ItemEntity blankItem = CompendiumActionMapper.toItemEntity(3, blankFields);
        assertEquals("", blankItem.name);
        assertEquals("", blankItem.description);
        assertEquals(1, blankItem.quantity);
        assertFalse(blankItem.equipped);

        ItemEntity nullItem = CompendiumActionMapper.toItemEntity(3, null);
        assertEquals(3, nullItem.characterId);
        assertEquals("", nullItem.name);
        assertEquals(1, nullItem.quantity);
        assertEquals(0.0, nullItem.weight, 0.0);
        assertFalse(nullItem.equipped);
    }

    @Test
    public void toSpellEntity_mapsNormalPayload() {
        CompendiumEntry.SpellActionPayload payload = new CompendiumEntry.SpellActionPayload(
                "  Fireball  ",
                3,
                " Evocation ",
                " 1 action ",
                " 150 feet ",
                " Instantaneous ",
                " V, S, M ",
                " A bright streak flashes from your pointing finger. "
        );

        SpellEntity spell = CompendiumActionMapper.toSpellEntity(12, payload);

        assertEquals(12, spell.characterId);
        assertEquals("Fireball", spell.name);
        assertEquals(3, spell.level);
        assertEquals("Evocation", spell.school);
        assertEquals("1 action", spell.castingTime);
        assertEquals("150 feet", spell.range);
        assertEquals("Instantaneous", spell.duration);
        assertEquals("V, S, M", spell.components);
        assertEquals("A bright streak flashes from your pointing finger.", spell.description);
        assertFalse(spell.prepared);
    }

    @Test
    public void toSpellEntity_clampsOutOfRangeLevels() {
        CompendiumEntry.SpellActionPayload tooLow = new CompendiumEntry.SpellActionPayload(
                "Minor Illusion", -4, "Illusion", "1 action", "30 ft", "1 min", "S, M", "Desc"
        );
        assertEquals(0, CompendiumActionMapper.toSpellEntity(1, tooLow).level);

        CompendiumEntry.SpellActionPayload tooHigh = new CompendiumEntry.SpellActionPayload(
                "Epic Blast", 14, "Evocation", "1 action", "1 mile", "Instantaneous", "V", "Desc"
        );
        assertEquals(9, CompendiumActionMapper.toSpellEntity(1, tooHigh).level);
    }

    @Test
    public void toSpellEntity_handlesWhitespaceAndNullPayload() {
        CompendiumEntry.SpellActionPayload blank = new CompendiumEntry.SpellActionPayload(
                "   ", 0, " ", "  ", "\n", "\t", "  ", "   "
        );

        SpellEntity spell = CompendiumActionMapper.toSpellEntity(5, blank);
        assertEquals(5, spell.characterId);
        assertEquals("", spell.name);
        assertEquals(0, spell.level);
        assertEquals("", spell.school);
        assertEquals("", spell.castingTime);
        assertEquals("", spell.range);
        assertEquals("", spell.duration);
        assertEquals("", spell.components);
        assertEquals("", spell.description);
        assertFalse(spell.prepared);

        SpellEntity fromNull = CompendiumActionMapper.toSpellEntity(5, null);
        assertEquals(5, fromNull.characterId);
        assertEquals(0, fromNull.level);
        assertFalse(fromNull.prepared);
    }

    @Test
    public void toMonsterCombatant_mapsNormalPayload() {
        CompendiumEntry.MonsterActionPayload payload = new CompendiumEntry.MonsterActionPayload(
                "  Goblin  ",
                15,
                7,
                2,
                "1/4"
        );

        InitiativeCombatant combatant = CompendiumActionMapper.toMonsterCombatant(payload, 16);

        assertNotNull(combatant.id);
        assertEquals("Goblin", combatant.name);
        assertEquals(16, combatant.initiativeScore);
        assertEquals(2, combatant.dexModifier);
        assertEquals(7, combatant.maxHp);
        assertEquals(7, combatant.currentHp);
        assertEquals(15, combatant.armorClass);
        assertFalse(combatant.isPlayer);
        assertEquals(InitiativeCombatant.NO_CHARACTER_ID, combatant.characterId);
    }

    @Test
    public void toMonsterCombatant_clampsZeroAndNegativeHpAndAc() {
        CompendiumEntry.MonsterActionPayload zeroStats = new CompendiumEntry.MonsterActionPayload(
                "Commoner",
                0,
                0,
                -1,
                "0"
        );

        InitiativeCombatant combatant = CompendiumActionMapper.toMonsterCombatant(zeroStats, -1);

        assertEquals(1, combatant.armorClass);
        assertEquals(1, combatant.maxHp);
        assertEquals(1, combatant.currentHp);
        assertEquals(-1, combatant.initiativeScore);
        assertEquals(-1, combatant.dexModifier);
        assertFalse(combatant.isPlayer);
        assertEquals(-1, combatant.characterId);

        CompendiumEntry.MonsterActionPayload negativeStats = new CompendiumEntry.MonsterActionPayload(
                "Shadow",
                -3,
                -10,
                2,
                "1/2"
        );
        InitiativeCombatant negCombatant = CompendiumActionMapper.toMonsterCombatant(negativeStats, 12);
        assertEquals(1, negCombatant.armorClass);
        assertEquals(1, negCombatant.maxHp);
        assertEquals(1, negCombatant.currentHp);
    }

    @Test
    public void toMonsterCombatant_handlesWhitespaceAndNullPayload() {
        CompendiumEntry.MonsterActionPayload blankName = new CompendiumEntry.MonsterActionPayload(
                "   ",
                12,
                10,
                0,
                "1/8"
        );

        InitiativeCombatant blank = CompendiumActionMapper.toMonsterCombatant(blankName, 10);
        assertEquals("", blank.name);
        assertFalse(blank.isPlayer);
        assertEquals(-1, blank.characterId);

        InitiativeCombatant fromNull = CompendiumActionMapper.toMonsterCombatant(null, 5);
        assertEquals("", fromNull.name);
        assertEquals(5, fromNull.initiativeScore);
        assertEquals(1, fromNull.armorClass);
        assertEquals(1, fromNull.maxHp);
        assertEquals(1, fromNull.currentHp);
        assertFalse(fromNull.isPlayer);
        assertEquals(-1, fromNull.characterId);
    }
}
