package com.example.dungeonlog.data.backup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.entity.ItemEntity;
import com.example.dungeonlog.data.entity.JournalEntryEntity;
import com.example.dungeonlog.data.entity.SpellEntity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Immutable container representing a portable DungeonLog character backup,
 * including the character sheet, inventory items, spells, and linked journal entries.
 */
public final class CharacterBackupPayload {

    public static final int CURRENT_SCHEMA_VERSION = 1;

    public final int schemaVersion;
    public final long exportedAt;

    @NonNull
    public final CharacterEntity character;

    @NonNull
    public final List<ItemEntity> items;

    @NonNull
    public final List<SpellEntity> spells;

    @NonNull
    public final List<JournalEntryEntity> journalEntries;

    public CharacterBackupPayload(
            @NonNull CharacterEntity character,
            @Nullable List<ItemEntity> items,
            @Nullable List<SpellEntity> spells,
            @Nullable List<JournalEntryEntity> journalEntries
    ) {
        this(CURRENT_SCHEMA_VERSION, System.currentTimeMillis(), character, items, spells, journalEntries);
    }

    public CharacterBackupPayload(
            int schemaVersion,
            long exportedAt,
            @NonNull CharacterEntity character,
            @Nullable List<ItemEntity> items,
            @Nullable List<SpellEntity> spells,
            @Nullable List<JournalEntryEntity> journalEntries
    ) {
        if (character == null) {
            throw new IllegalArgumentException("Character payload cannot be null");
        }
        this.schemaVersion = schemaVersion;
        this.exportedAt = exportedAt;
        this.character = character;
        this.items = items == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(items));
        this.spells = spells == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(spells));
        this.journalEntries = journalEntries == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(journalEntries));
    }
}
