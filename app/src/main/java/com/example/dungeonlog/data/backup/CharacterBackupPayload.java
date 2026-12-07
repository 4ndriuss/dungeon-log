package com.example.dungeonlog.data.backup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.dungeonlog.data.character.CharacterAttack;
import com.example.dungeonlog.data.combat.ClassFeatureCounter;
import com.example.dungeonlog.data.combat.ConcentrationState;
import com.example.dungeonlog.data.combat.DeathSaveState;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.entity.ItemEntity;
import com.example.dungeonlog.data.entity.JournalEntryEntity;
import com.example.dungeonlog.data.entity.SpellEntity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Immutable container representing a portable DungeonLog character backup,
 * including the character sheet, inventory items, spells, linked journal entries,
 * class feature counters, attack actions, death saves, and active concentration.
 */
public final class CharacterBackupPayload {

    public static final int MIN_SUPPORTED_SCHEMA_VERSION = 1;
    public static final int CURRENT_SCHEMA_VERSION = 2;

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

    @NonNull
    public final List<ClassFeatureCounter> classFeatures;

    @NonNull
    public final List<CharacterAttack> attacks;

    @NonNull
    public final DeathSaveState deathSaves;

    @NonNull
    public final ConcentrationState concentration;

    public CharacterBackupPayload(
            @NonNull CharacterEntity character,
            @Nullable List<ItemEntity> items,
            @Nullable List<SpellEntity> spells,
            @Nullable List<JournalEntryEntity> journalEntries
    ) {
        this(
                CURRENT_SCHEMA_VERSION,
                System.currentTimeMillis(),
                character,
                items,
                spells,
                journalEntries,
                Collections.emptyList(),
                Collections.emptyList(),
                DeathSaveState.empty(),
                ConcentrationState.empty()
        );
    }

    public CharacterBackupPayload(
            int schemaVersion,
            long exportedAt,
            @NonNull CharacterEntity character,
            @Nullable List<ItemEntity> items,
            @Nullable List<SpellEntity> spells,
            @Nullable List<JournalEntryEntity> journalEntries
    ) {
        this(
                schemaVersion,
                exportedAt,
                character,
                items,
                spells,
                journalEntries,
                Collections.emptyList(),
                Collections.emptyList(),
                DeathSaveState.empty(),
                ConcentrationState.empty()
        );
    }

    public CharacterBackupPayload(
            int schemaVersion,
            long exportedAt,
            @NonNull CharacterEntity character,
            @Nullable List<ItemEntity> items,
            @Nullable List<SpellEntity> spells,
            @Nullable List<JournalEntryEntity> journalEntries,
            @Nullable List<ClassFeatureCounter> classFeatures,
            @Nullable List<CharacterAttack> attacks,
            @Nullable DeathSaveState deathSaves,
            @Nullable ConcentrationState concentration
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
        this.classFeatures = classFeatures == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(classFeatures));
        this.attacks = attacks == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(attacks));
        this.deathSaves = deathSaves == null ? DeathSaveState.empty() : deathSaves;
        this.concentration = concentration == null ? ConcentrationState.empty() : concentration;
    }
}
