package com.example.dungeonlog;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.dungeonlog.data.entity.SpellEntity;
import com.example.dungeonlog.data.remote.SrdSpellDto;
import com.example.dungeonlog.data.remote.SrdSpellMapper;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class SrdSpellMapperTest {
    @Test
    public void mapsCompleteSrdSpell() {
        SrdSpellDto dto = completeSpell();

        SpellEntity spell = SrdSpellMapper.toEntity(dto, 42);

        assertEquals(42, spell.characterId);
        assertEquals("Fire Bolt", spell.name);
        assertEquals(0, spell.level);
        assertEquals("Evocation", spell.school);
        assertEquals("1 action", spell.castingTime);
        assertEquals("120 feet", spell.range);
        assertTrue(spell.duration.contains("Concentration"));
        assertTrue(spell.components.contains("V"));
        assertTrue(spell.components.contains("S"));
        assertFalse(spell.prepared);
        assertTrue(spell.description.contains("A mote of fire"));
        assertTrue(spell.description.contains("At Higher Levels"));
    }

    @Test
    public void clampsOutOfRangeLevels() {
        SrdSpellDto high = completeSpell();
        high.levelInt = 15;
        assertEquals(9, SrdSpellMapper.toEntity(high, 1).level);

        SrdSpellDto low = completeSpell();
        low.levelInt = -3;
        assertEquals(0, SrdSpellMapper.toEntity(low, 1).level);

        SrdSpellDto missing = completeSpell();
        missing.levelInt = null;
        assertEquals(0, SrdSpellMapper.toEntity(missing, 1).level);
    }

    @Test
    public void mapsCantripAndNullFieldsSafely() {
        SrdSpellDto dto = new SrdSpellDto();
        dto.name = "  Light  ";
        dto.levelInt = 0;
        dto.desc = null;
        dto.higherLevel = null;
        dto.range = " ";
        dto.components = null;
        dto.material = null;
        dto.duration = null;
        dto.concentration = null;

        SpellEntity spell = SrdSpellMapper.toEntity(dto, 7);

        assertEquals("Light", spell.name);
        assertEquals(0, spell.level);
        assertEquals("", spell.description);
        assertEquals("", spell.range);
        assertEquals("", spell.duration);
        assertEquals("", spell.components);
        assertEquals("", spell.school);
        assertFalse(spell.prepared);
    }

    @Test
    public void formatsConcentrationDuration() {
        SrdSpellDto dto = completeSpell();
        dto.duration = "Up to 1 minute";
        dto.concentration = "yes";

        assertEquals("Up to 1 minute (Concentration)",
                SrdSpellMapper.toEntity(dto, 1).duration);

        dto.duration = "Concentration, up to 1 minute";
        assertEquals("Concentration, up to 1 minute",
                SrdSpellMapper.toEntity(dto, 1).duration);
    }

    @Test
    public void appendsHigherLevelDescription() {
        SrdSpellDto dto = completeSpell();
        dto.desc = Arrays.asList("First paragraph.", "Second paragraph.");
        dto.higherLevel = Collections.singletonList("Damage increases by 1d10.");

        SpellEntity spell = SrdSpellMapper.toEntity(dto, 1);

        assertTrue(spell.description.startsWith("First paragraph.\n\nSecond paragraph."));
        assertTrue(spell.description.contains("\n\nAt Higher Levels:\n"));
        assertTrue(spell.description.endsWith("Damage increases by 1d10."));
    }

    @Test
    public void normalizesRitualAndComponents() {
        SrdSpellDto dto = completeSpell();
        dto.components = "V,S,M";
        dto.material = "a bit of fur";
        dto.ritual = "yes";

        SpellEntity spell = SrdSpellMapper.toEntity(dto, 1);

        assertEquals("V, S, M (M: a bit of fur) · Ritual", spell.components);
    }

    @Test
    public void truncatesLongMaterialSummary() {
        SrdSpellDto dto = completeSpell();
        dto.components = "V, S, M";
        dto.material = "a deliberately long material requirement that exceeds eighty characters and should be shortened in the displayed spell component summary";

        String components = SrdSpellMapper.toEntity(dto, 1).components;

        assertTrue(components.contains("M:"));
        assertTrue(components.endsWith("...)"));
        assertTrue(components.length() < dto.material.length() + 20);
    }

    private SrdSpellDto completeSpell() {
        SrdSpellDto dto = new SrdSpellDto();
        dto.slug = "fire-bolt";
        dto.name = "Fire Bolt";
        dto.desc = Collections.singletonList("A mote of fire strikes a creature or object.");
        dto.higherLevel = Collections.singletonList("The damage increases at higher levels.");
        dto.range = "120 feet";
        dto.components = "V, S";
        dto.material = null;
        dto.ritual = "no";
        dto.duration = "Instantaneous";
        dto.concentration = "yes";
        dto.castingTime = "1 action";
        dto.levelInt = 0;
        dto.school = "Evocation";
        return dto;
    }
}
