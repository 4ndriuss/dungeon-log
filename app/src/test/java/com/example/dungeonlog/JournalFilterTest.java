package com.example.dungeonlog;

import com.example.dungeonlog.data.entity.JournalEntryEntity;
import com.example.dungeonlog.viewmodel.JournalViewModel;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class JournalFilterTest {

    private List<JournalEntryEntity> sampleEntries() {
        return Arrays.asList(
                new JournalEntryEntity(1, "Session 1: Tavern Brawl", "Met the dwarf blacksmith.", JournalEntryEntity.CATEGORY_SESSION, "tavern,intro"),
                new JournalEntryEntity(null, "Captain Mara", "Harbor guard commander.", JournalEntryEntity.CATEGORY_NPC, "oakhaven,ally"),
                new JournalEntryEntity(null, "Sunken Keep", "Ruined fortress by the bay.", JournalEntryEntity.CATEGORY_LOCATION, "oakhaven,dungeon")
        );
    }

    @Test
    public void filterList_filtersByCategory() {
        List<JournalEntryEntity> npcs = JournalViewModel.filterList(sampleEntries(), "", JournalEntryEntity.CATEGORY_NPC);
        assertEquals(1, npcs.size());
        assertEquals("Captain Mara", npcs.get(0).title);
    }

    @Test
    public void filterList_filtersByTagAndContentCaseInsensitive() {
        List<JournalEntryEntity> byTag = JournalViewModel.filterList(sampleEntries(), "OAKHAVEN", JournalViewModel.FILTER_ALL);
        assertEquals(2, byTag.size());

        List<JournalEntryEntity> byContent = JournalViewModel.filterList(sampleEntries(), "blacksmith", JournalViewModel.FILTER_ALL);
        assertEquals(1, byContent.size());
        assertEquals("Session 1: Tavern Brawl", byContent.get(0).title);
    }

    @Test
    public void filterList_combinesCategoryAndQuery() {
        List<JournalEntryEntity> combined = JournalViewModel.filterList(sampleEntries(), "oakhaven", JournalEntryEntity.CATEGORY_LOCATION);
        assertEquals(1, combined.size());
        assertEquals("Sunken Keep", combined.get(0).title);
    }
}
