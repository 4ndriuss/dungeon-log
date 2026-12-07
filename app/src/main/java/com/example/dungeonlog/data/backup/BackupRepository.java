package com.example.dungeonlog.data.backup;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.dungeonlog.data.character.AttackStore;
import com.example.dungeonlog.data.character.CharacterAttack;
import com.example.dungeonlog.data.combat.ClassFeatureCounter;
import com.example.dungeonlog.data.combat.ClassFeatureStore;
import com.example.dungeonlog.data.combat.ConcentrationState;
import com.example.dungeonlog.data.combat.ConcentrationStore;
import com.example.dungeonlog.data.combat.DeathSaveState;
import com.example.dungeonlog.data.combat.DeathSaveStore;
import com.example.dungeonlog.data.database.DungeonLogDatabase;
import com.example.dungeonlog.data.entity.CharacterEntity;
import com.example.dungeonlog.data.entity.ItemEntity;
import com.example.dungeonlog.data.entity.JournalEntryEntity;
import com.example.dungeonlog.data.entity.SpellEntity;

import java.util.Collections;
import java.util.List;

/**
 * Coordinates exporting a character (plus items, spells, and linked journal entries)
 * to portable JSON and importing a {@link CharacterBackupPayload} transactionally
 * with fresh primary keys and remapped foreign keys.
 */
public class BackupRepository {

    public static final class ImportResult {
        public final int characterId;

        @NonNull
        public final String characterName;

        public final int itemCount;
        public final int spellCount;
        public final int journalEntryCount;

        public ImportResult(
                int characterId,
                @NonNull String characterName,
                int itemCount,
                int spellCount,
                int journalEntryCount
        ) {
            this.characterId = characterId;
            this.characterName = characterName;
            this.itemCount = itemCount;
            this.spellCount = spellCount;
            this.journalEntryCount = journalEntryCount;
        }
    }

    public interface LoadCharactersCallback {
        void onLoaded(@NonNull List<CharacterEntity> characters);
    }

    public interface ExportCallback {
        void onExported(@NonNull String json, @NonNull String characterName);

        void onError(@NonNull String message);
    }

    public interface ImportCallback {
        void onImported(@NonNull ImportResult result);

        void onError(@NonNull String message);
    }

    private final DungeonLogDatabase database;
    @Nullable
    private final Context appContext;
    private final Handler mainHandler;

    public BackupRepository(@NonNull Context context) {
        this(DungeonLogDatabase.getInstance(context), context);
    }

    public BackupRepository(@NonNull DungeonLogDatabase database) {
        this(database, null);
    }

    public BackupRepository(@NonNull DungeonLogDatabase database, @Nullable Context context) {
        this.database = database;
        if (context == null) {
            this.appContext = null;
        } else {
            Context app = context.getApplicationContext();
            this.appContext = app != null ? app : context;
        }
        this.mainHandler = new Handler(Looper.getMainLooper());
    }

    public void getAllCharacters(@NonNull LoadCharactersCallback callback) {
        DungeonLogDatabase.databaseWriteExecutor.execute(() -> {
            List<CharacterEntity> characters = database.characterDao().getAllCharactersSync();
            mainHandler.post(() -> callback.onLoaded(characters));
        });
    }

    /**
     * Synchronously builds a {@link CharacterBackupPayload} for the specified character ID.
     * Must be called off the main thread (or on an in-memory test database).
     */
    @NonNull
    public CharacterBackupPayload buildPayloadSync(int characterId) {
        CharacterEntity character = database.characterDao().getCharacterByIdSync(characterId);
        if (character == null) {
            throw new IllegalArgumentException("Character not found (id=" + characterId + ")");
        }
        List<ItemEntity> items = database.itemDao().getItemsForCharacterSync(characterId);
        List<SpellEntity> spells = database.spellDao().getSpellsForCharacterSync(characterId);
        List<JournalEntryEntity> journalEntries = database.journalDao().getEntriesForCharacterSync(characterId);

        List<ClassFeatureCounter> classFeatures = Collections.emptyList();
        List<CharacterAttack> attacks = Collections.emptyList();
        DeathSaveState deathSaves = DeathSaveState.empty();
        ConcentrationState concentration = ConcentrationState.empty();

        if (appContext != null) {
            ClassFeatureStore featureStore = new ClassFeatureStore(appContext);
            List<ClassFeatureCounter> loadedFeatures = featureStore.load(characterId);
            if (featureStore.isInitialized(characterId) || !loadedFeatures.isEmpty()) {
                classFeatures = loadedFeatures;
            }

            AttackStore attackStore = new AttackStore(appContext);
            List<CharacterAttack> loadedAttacks = attackStore.load(characterId);
            if (attackStore.isInitialized(characterId) || !loadedAttacks.isEmpty()) {
                attacks = loadedAttacks;
            }

            deathSaves = new DeathSaveStore(appContext).load(characterId);
            concentration = new ConcentrationStore(appContext).load(characterId);
        }

        return new CharacterBackupPayload(
                CharacterBackupPayload.CURRENT_SCHEMA_VERSION,
                System.currentTimeMillis(),
                character,
                items,
                spells,
                journalEntries,
                classFeatures,
                attacks,
                deathSaves,
                concentration
        );
    }

    /**
     * Synchronously exports a character and all linked child records to formatted JSON.
     */
    @NonNull
    public String exportCharacterJsonSync(int characterId) {
        CharacterBackupPayload payload = buildPayloadSync(characterId);
        return CharacterBackupCodec.serialize(payload);
    }

    public void exportCharacter(int characterId, @NonNull ExportCallback callback) {
        DungeonLogDatabase.databaseWriteExecutor.execute(() -> {
            try {
                CharacterBackupPayload payload = buildPayloadSync(characterId);
                String json = CharacterBackupCodec.serialize(payload);
                String name = payload.character.name;
                mainHandler.post(() -> callback.onExported(json, name));
            } catch (RuntimeException e) {
                String msg = safeErrorMessage(e, "Failed to export character");
                mainHandler.post(() -> callback.onError(msg));
            }
        });
    }

    /**
     * Synchronously imports a validated {@link CharacterBackupPayload} inside a single
     * Room transaction. Primary keys are reset to {@code 0} so Room auto-generates fresh IDs,
     * and all items, spells, and journal entries are remapped to the new character ID.
     */
    @NonNull
    public ImportResult importCharacterPayloadSync(@NonNull CharacterBackupPayload payload) {
        if (payload == null) {
            throw new IllegalArgumentException("Backup payload cannot be null");
        }
        ImportResult result = database.runInTransaction(() -> {
            CharacterEntity characterCopy = copyCharacterForInsert(payload.character);
            int newCharacterId = (int) database.characterDao().insert(characterCopy);

            for (ItemEntity item : payload.items) {
                ItemEntity itemCopy = copyItemForInsert(item, newCharacterId);
                database.itemDao().insert(itemCopy);
            }

            for (SpellEntity spell : payload.spells) {
                SpellEntity spellCopy = copySpellForInsert(spell, newCharacterId);
                database.spellDao().insert(spellCopy);
            }

            for (JournalEntryEntity entry : payload.journalEntries) {
                JournalEntryEntity entryCopy = copyJournalEntryForInsert(entry, newCharacterId);
                database.journalDao().insert(entryCopy);
            }

            return new ImportResult(
                    newCharacterId,
                    characterCopy.name,
                    payload.items.size(),
                    payload.spells.size(),
                    payload.journalEntries.size()
            );
        });

        if (appContext != null) {
            if (!payload.classFeatures.isEmpty()) {
                new ClassFeatureStore(appContext).save(result.characterId, payload.classFeatures);
            }
            if (!payload.attacks.isEmpty()) {
                new AttackStore(appContext).save(result.characterId, payload.attacks);
            }
            if (payload.deathSaves.hasAnyMarks()) {
                new DeathSaveStore(appContext).save(result.characterId, payload.deathSaves);
            }
            if (payload.concentration.isActive()) {
                new ConcentrationStore(appContext).save(result.characterId, payload.concentration);
            }
        }

        return result;
    }

    /**
     * Synchronously parses, validates, and imports a JSON character backup string.
     */
    @NonNull
    public ImportResult importCharacterJsonSync(@NonNull String json) {
        CharacterBackupPayload payload = CharacterBackupCodec.deserialize(json);
        return importCharacterPayloadSync(payload);
    }

    public void importCharacterJson(@NonNull String json, @NonNull ImportCallback callback) {
        DungeonLogDatabase.databaseWriteExecutor.execute(() -> {
            try {
                ImportResult result = importCharacterJsonSync(json);
                mainHandler.post(() -> callback.onImported(result));
            } catch (RuntimeException e) {
                String msg = safeErrorMessage(e, "Invalid backup file");
                mainHandler.post(() -> callback.onError(msg));
            }
        });
    }

    @NonNull
    private static CharacterEntity copyCharacterForInsert(@NonNull CharacterEntity source) {
        CharacterEntity copy = new CharacterEntity();
        copy.id = 0;
        copy.name = source.name;
        copy.species = source.species;
        copy.characterClass = source.characterClass;
        copy.background = source.background;
        copy.level = source.level;
        copy.currentHp = source.currentHp;
        copy.maxHp = source.maxHp;
        copy.tempHp = source.tempHp;
        copy.armorClass = source.armorClass;
        copy.initiative = source.initiative;
        copy.speed = source.speed;
        copy.proficiencyBonus = source.proficiencyBonus;
        copy.strength = source.strength;
        copy.dexterity = source.dexterity;
        copy.constitution = source.constitution;
        copy.intelligence = source.intelligence;
        copy.wisdom = source.wisdom;
        copy.charisma = source.charisma;
        copy.hitDiceTotal = source.hitDiceTotal;
        copy.hitDiceUsed = source.hitDiceUsed;
        copy.conditions = source.conditions;
        copy.proficientSaves = source.proficientSaves;
        copy.proficientSkills = source.proficientSkills;
        copy.spellSlotsMax = source.spellSlotsMax;
        copy.spellSlotsUsed = source.spellSlotsUsed;
        copy.cp = source.cp;
        copy.sp = source.sp;
        copy.ep = source.ep;
        copy.gp = source.gp;
        copy.pp = source.pp;
        copy.updatedAt = System.currentTimeMillis();
        return copy;
    }

    @NonNull
    private static ItemEntity copyItemForInsert(@NonNull ItemEntity source, int newCharacterId) {
        ItemEntity copy = new ItemEntity();
        copy.id = 0;
        copy.characterId = newCharacterId;
        copy.name = source.name;
        copy.quantity = source.quantity;
        copy.weight = source.weight;
        copy.equipped = source.equipped;
        copy.description = source.description;
        return copy;
    }

    @NonNull
    private static SpellEntity copySpellForInsert(@NonNull SpellEntity source, int newCharacterId) {
        SpellEntity copy = new SpellEntity();
        copy.id = 0;
        copy.characterId = newCharacterId;
        copy.name = source.name;
        copy.level = source.level;
        copy.school = source.school;
        copy.castingTime = source.castingTime;
        copy.range = source.range;
        copy.duration = source.duration;
        copy.components = source.components;
        copy.description = source.description;
        copy.prepared = source.prepared;
        return copy;
    }

    @NonNull
    private static JournalEntryEntity copyJournalEntryForInsert(
            @NonNull JournalEntryEntity source,
            int newCharacterId
    ) {
        JournalEntryEntity copy = new JournalEntryEntity();
        copy.id = 0;
        copy.characterId = newCharacterId;
        copy.title = source.title;
        copy.content = source.content;
        copy.category = source.category;
        copy.tags = source.tags;
        copy.createdAt = source.createdAt;
        copy.updatedAt = source.updatedAt;
        return copy;
    }

    @NonNull
    private static String safeErrorMessage(@Nullable Throwable t, @NonNull String fallback) {
        if (t != null && t.getMessage() != null && !t.getMessage().trim().isEmpty()) {
            return t.getMessage().trim();
        }
        return fallback;
    }
}
