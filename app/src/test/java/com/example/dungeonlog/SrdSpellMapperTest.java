package com.example.dungeonlog;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.dungeonlog.data.entity.SpellEntity;
import com.example.dungeonlog.data.remote.Dnd5eSpellDetailDto;
import com.example.dungeonlog.data.remote.SrdSpellDto;
import com.example.dungeonlog.data.remote.SrdSpellMapper;
import com.example.dungeonlog.data.remote.SrdSpellResponse;
import com.google.gson.Gson;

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

    @Test
    public void deserializesLiveOpen5eStringSchemaWithGson() {
        String open5eJson = "{\n"
                + "  \"count\": 1,\n"
                + "  \"results\": [\n"
                + "    {\n"
                + "      \"slug\": \"fireball\",\n"
                + "      \"name\": \"Fireball\",\n"
                + "      \"desc\": \"A bright streak flashes from your pointing finger to a point you choose within range.\",\n"
                + "      \"higher_level\": \"When you cast this spell using a spell slot of 4th level or higher, the damage increases by 1d6.\",\n"
                + "      \"range\": \"150 feet\",\n"
                + "      \"components\": \"V, S, M\",\n"
                + "      \"material\": \"A tiny ball of bat guano and sulfur.\",\n"
                + "      \"ritual\": \"no\",\n"
                + "      \"duration\": \"Instantaneous\",\n"
                + "      \"concentration\": \"no\",\n"
                + "      \"casting_time\": \"1 action\",\n"
                + "      \"level_int\": 3,\n"
                + "      \"school\": \"Evocation\"\n"
                + "    }\n"
                + "  ]\n"
                + "}";

        SrdSpellResponse response = new Gson().fromJson(open5eJson, SrdSpellResponse.class);
        assertEquals(1, response.count);
        assertEquals(1, response.results.size());

        SpellEntity spell = SrdSpellMapper.toEntity(response.results.get(0), 9);
        assertEquals("Fireball", spell.name);
        assertEquals(3, spell.level);
        assertEquals("Evocation", spell.school);
        assertEquals("1 action", spell.castingTime);
        assertEquals("150 feet", spell.range);
        assertEquals("Instantaneous", spell.duration);
        assertEquals("V, S, M (M: A tiny ball of bat guano and sulfur.)", spell.components);
        assertTrue(spell.description.contains("A bright streak flashes"));
        assertTrue(spell.description.contains("At Higher Levels:\nWhen you cast this spell"));
    }

    @Test
    public void deserializesArrayAndNullHigherLevelWithGson() {
        String json = "{\n"
                + "  \"slug\": \"shield\",\n"
                + "  \"name\": \"Shield\",\n"
                + "  \"desc\": [\"An invisible barrier of magical force appears.\"],\n"
                + "  \"higher_level\": null,\n"
                + "  \"level_int\": 1,\n"
                + "  \"concentration\": \"no\",\n"
                + "  \"ritual\": \"no\"\n"
                + "}";

        SrdSpellDto dto = new Gson().fromJson(json, SrdSpellDto.class);
        SpellEntity spell = SrdSpellMapper.toEntity(dto, 3);
        assertEquals("Shield", spell.name);
        assertEquals(1, spell.level);
        assertEquals("An invisible barrier of magical force appears.", spell.description);
    }

    @Test
    public void deserializesDnd5eFallbackDetailAndMapsToSpellEntity() {
        String dnd5eJson = "{\n"
                + "  \"index\": \"fireball\",\n"
                + "  \"name\": \"Fireball\",\n"
                + "  \"desc\": [\"A bright streak flashes from your pointing finger.\"],\n"
                + "  \"higher_level\": [\"The damage increases by 1d6 for each slot level above 3rd.\"],\n"
                + "  \"range\": \"150 feet\",\n"
                + "  \"components\": [\"V\", \"S\", \"M\"],\n"
                + "  \"material\": \"A tiny ball of bat guano and sulfur.\",\n"
                + "  \"ritual\": false,\n"
                + "  \"duration\": \"Instantaneous\",\n"
                + "  \"concentration\": false,\n"
                + "  \"casting_time\": \"1 action\",\n"
                + "  \"level\": 3,\n"
                + "  \"school\": {\"index\": \"evocation\", \"name\": \"Evocation\"}\n"
                + "}";

        Dnd5eSpellDetailDto detail = new Gson().fromJson(dnd5eJson, Dnd5eSpellDetailDto.class);
        SrdSpellDto dto = SrdSpellMapper.fromDnd5eDetail(detail);
        SpellEntity entity = SrdSpellMapper.toEntity(dto, 5);

        assertEquals("Fireball", entity.name);
        assertEquals(3, entity.level);
        assertEquals("Evocation", entity.school);
        assertEquals("1 action", entity.castingTime);
        assertEquals("150 feet", entity.range);
        assertEquals("V, S, M (M: A tiny ball of bat guano and sulfur.)", entity.components);
        assertTrue(entity.description.contains("At Higher Levels:\nThe damage increases by 1d6"));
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
