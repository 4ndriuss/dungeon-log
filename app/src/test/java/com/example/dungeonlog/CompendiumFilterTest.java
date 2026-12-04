package com.example.dungeonlog;

import com.example.dungeonlog.data.compendium.CompendiumCategory;
import com.example.dungeonlog.data.compendium.CompendiumSummary;
import com.example.dungeonlog.viewmodel.CompendiumViewModel;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

public class CompendiumFilterTest {

    private List<CompendiumSummary> sampleSummaries() {
        return Arrays.asList(
                new CompendiumSummary(
                        CompendiumCategory.RULES,
                        "combat",
                        "Combat Sequence",
                        "Core Rules · Turn Order",
                        true,
                        false
                ),
                new CompendiumSummary(
                        CompendiumCategory.SPELLS,
                        "fireball",
                        "Fireball",
                        "Level 3 · Evocation",
                        true,
                        true
                ),
                new CompendiumSummary(
                        CompendiumCategory.MONSTERS,
                        "aboleth",
                        "Aboleth",
                        "Large Aberration · CR 10",
                        false,
                        false
                ),
                new CompendiumSummary(
                        CompendiumCategory.MAGIC_ITEMS,
                        "bag-of-holding",
                        "Bag of Holding",
                        "Wondrous Item · Uncommon",
                        false,
                        true
                ),
                new CompendiumSummary(
                        CompendiumCategory.RACES,
                        "dragonborn",
                        "Dragonborn",
                        "Draconic Ancestry",
                        true,
                        false
                )
        );
    }

    @Test
    public void filterSummaries_handlesNullAndEmptySource() {
        assertTrue(CompendiumViewModel.filterSummaries(null, "fire").isEmpty());
        assertTrue(CompendiumViewModel.filterSummaries(Collections.emptyList(), "").isEmpty());
        assertTrue(CompendiumViewModel.filterSummaries(Collections.singletonList(null), "").isEmpty());
    }

    @Test
    public void filterSummaries_returnsAllWhenQueryIsNullOrBlank() {
        List<CompendiumSummary> source = sampleSummaries();

        List<CompendiumSummary> nullQuery = CompendiumViewModel.filterSummaries(source, null);
        assertEquals(5, nullQuery.size());
        assertNotSame(source, nullQuery);

        List<CompendiumSummary> emptyQuery = CompendiumViewModel.filterSummaries(source, "");
        assertEquals(5, emptyQuery.size());

        List<CompendiumSummary> blankQuery = CompendiumViewModel.filterSummaries(source, "   ");
        assertEquals(5, blankQuery.size());
        assertEquals("Combat Sequence", blankQuery.get(0).name);
        assertEquals("Dragonborn", blankQuery.get(4).name);
    }

    @Test
    public void filterSummaries_matchesPartialNameCaseInsensitively() {
        List<CompendiumSummary> byUpper = CompendiumViewModel.filterSummaries(sampleSummaries(), "FIRE");
        assertEquals(1, byUpper.size());
        assertEquals("fireball", byUpper.get(0).index);

        List<CompendiumSummary> bySubstringWithSpaces = CompendiumViewModel.filterSummaries(sampleSummaries(), "  holding  ");
        assertEquals(1, bySubstringWithSpaces.size());
        assertEquals("Bag of Holding", bySubstringWithSpaces.get(0).name);
    }

    @Test
    public void filterSummaries_matchesSubtitleCaseInsensitively() {
        List<CompendiumSummary> byLevel = CompendiumViewModel.filterSummaries(sampleSummaries(), "level 3");
        assertEquals(1, byLevel.size());
        assertEquals("Fireball", byLevel.get(0).name);

        List<CompendiumSummary> byCr = CompendiumViewModel.filterSummaries(sampleSummaries(), "aberration");
        assertEquals(1, byCr.size());
        assertEquals("Aboleth", byCr.get(0).name);
    }

    @Test
    public void filterSummaries_matchesCategoryDefaultLabelCaseInsensitively() {
        List<CompendiumSummary> speciesMatch = CompendiumViewModel.filterSummaries(sampleSummaries(), "SPECIES");
        assertEquals(1, speciesMatch.size());
        assertEquals("Dragonborn", speciesMatch.get(0).name);

        List<CompendiumSummary> magicItemsMatch = CompendiumViewModel.filterSummaries(sampleSummaries(), "magic items");
        assertEquals(1, magicItemsMatch.size());
        assertEquals("Bag of Holding", magicItemsMatch.get(0).name);
    }

    @Test
    public void filterSummaries_returnsEmptyWhenNoMatchesFound() {
        List<CompendiumSummary> none = CompendiumViewModel.filterSummaries(sampleSummaries(), "beholder-lich-99");
        assertTrue(none.isEmpty());
    }

    @Test
    public void filterSummaries_preservesEntryFlags() {
        List<CompendiumSummary> filtered = CompendiumViewModel.filterSummaries(sampleSummaries(), "fireball");
        assertEquals(1, filtered.size());
        CompendiumSummary fireball = filtered.get(0);
        assertTrue(fireball.cachedOffline);
        assertTrue(fireball.bookmarked);

        List<CompendiumSummary> monster = CompendiumViewModel.filterSummaries(sampleSummaries(), "aboleth");
        assertEquals(1, monster.size());
        assertFalse(monster.get(0).cachedOffline);
        assertFalse(monster.get(0).bookmarked);
    }
}
