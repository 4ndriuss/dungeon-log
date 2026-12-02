package com.example.dungeonlog;

import com.example.dungeonlog.data.entity.ItemEntity;
import com.example.dungeonlog.data.entity.SpellEntity;
import com.example.dungeonlog.viewmodel.InventoryViewModel;
import com.example.dungeonlog.viewmodel.SpellbookViewModel;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class InventorySpellbookLogicTest {

    @Test
    public void inventoryFilterAndWeight_calculateCorrectly() {
        List<ItemEntity> items = Arrays.asList(
                new ItemEntity(1, "Chain Mail", 1, 55.0, true, ""),
                new ItemEntity(1, "Healing Draught", 3, 0.5, false, ""),
                new ItemEntity(1, "Steel Shield", 1, 6.0, true, "")
        );

        assertEquals(62.5, InventoryViewModel.calculateTotalWeight(items), 0.001);
        assertEquals(3, InventoryViewModel.filterItems(items, false).size());

        List<ItemEntity> equipped = InventoryViewModel.filterItems(items, true);
        assertEquals(2, equipped.size());
        assertEquals("Chain Mail", equipped.get(0).name);
        assertEquals("Steel Shield", equipped.get(1).name);
    }

    @Test
    public void spellbookFilter_handlesPreparedLevelAndSearch() {
        List<SpellEntity> spells = Arrays.asList(
                new SpellEntity(1, "Radiant Flame", 0, "Evocation", "1 Action", "60 ft", "Instant", "V, S", "Searing light", true),
                new SpellEntity(1, "Mending Touch", 1, "Evocation", "1 Action", "Touch", "Instant", "V, S", "Restore health", true),
                new SpellEntity(1, "Sanctuary Ward", 2, "Abjuration", "1 Bonus", "30 ft", "1 min", "V, S", "Protective aura", false)
        );

        assertEquals(3, SpellbookViewModel.filterSpells(spells, "", SpellbookViewModel.FILTER_ALL).size());
        assertEquals(2, SpellbookViewModel.filterSpells(spells, "", SpellbookViewModel.FILTER_PREPARED).size());
        assertEquals(1, SpellbookViewModel.filterSpells(spells, "", 0).size());
        assertEquals(1, SpellbookViewModel.filterSpells(spells, "abjuration", SpellbookViewModel.FILTER_ALL).size());
        assertEquals(1, SpellbookViewModel.filterSpells(spells, "restore", SpellbookViewModel.FILTER_PREPARED).size());
    }

    @Test
    public void spellSlotBounds_clampBetweenZeroAndMax() {
        assertEquals(2, SpellbookViewModel.clampSlotUsed(1, 4, 1));
        assertEquals(4, SpellbookViewModel.clampSlotUsed(4, 4, 1));
        assertEquals(0, SpellbookViewModel.clampSlotUsed(0, 4, -1));
        assertEquals(0, SpellbookViewModel.clampSlotUsed(1, 0, 1));
    }
}
